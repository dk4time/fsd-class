// =============================================================================
// Stage 2 · 08 · EXPLAIN: prove that each index works, on 50,000 generated requests
//   8.1 no index            -> COLLSCAN + in-memory SORT
//   8.2 single-field index  -> better, still SORT
//   8.3 ESR compound index  -> keys examined ≈ documents returned, no SORT
//   8.4 E-R-S vs E-S-R      -> the range/sort trade-off
//   8.5 covered query       -> 0 documents examined
//   8.6 regex and indexes   -> prefix regex uses the index, /i regex does not
//   8.7 the cost of indexes -> slower inserts
// Works on its own collection (requests_perf), so it does not need a reset.
// Run:  mongosh scripts/08-explain-performance.js          (takes ~10–30 seconds)
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (title) => print(`\n=== ${title} ===`);
const N = 50000;

// -----------------------------------------------------------------------------
// Helper: one line per explain() with the numbers that matter
// -----------------------------------------------------------------------------
function planStages(node, out = []) {
  if (!node || typeof node !== "object") return out;
  if (node.stage) out.push(node.indexName ? `${node.stage}(${node.indexName})` : node.stage);
  if (node.queryPlan) planStages(node.queryPlan, out);
  if (node.inputStage) planStages(node.inputStage, out);
  if (node.inputStages) node.inputStages.forEach((s) => planStages(s, out));
  return out;
}
function report(label, explained) {
  const s = explained.executionStats;
  print(`  ${label}`);
  print(`     plan: ${planStages(explained.queryPlanner.winningPlan).join(" <- ")}`);
  print(`     returned=${s.nReturned}  keysExamined=${s.totalKeysExamined}  docsExamined=${s.totalDocsExamined}  ms=${s.executionTimeMillis}`);
}
// How to read it:
//   COLLSCAN       read every document            -> missing index
//   IXSCAN         walked an index                -> good
//   FETCH          loaded documents after IXSCAN  -> normal (absent in a covered query)
//   SORT           sorted in memory               -> the index does not match the sort
//   docsExamined ≫ returned                       -> index is not selective enough

// -----------------------------------------------------------------------------
h(`8.0 Generate ${N} requests into requests_perf (deterministic, same data every run)`);
let seed = 42; // mulberry32: small seeded random generator, same numbers every run
const rand = () => {
  seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
};
const pick = (arr) => arr[Math.floor(rand() * arr.length)];

const users = Array.from({ length: 500 }, () => new ObjectId());
const reviewers = Array.from({ length: 20 }, () => new ObjectId());
const STATUSES = ["DRAFT", "PENDING", "PENDING", "ESCALATED", "APPROVED", "APPROVED", "REJECTED", "CLOSED", "CLOSED", "CLOSED"];
const PRIORITIES = ["LOW", "LOW", "MEDIUM", "MEDIUM", "MEDIUM", "HIGH", "HIGH", "CRITICAL"];
const CATEGORIES = ["FINANCE", "IT", "HR", "PROCUREMENT", "GENERAL"];
const WORDS = ["laptop", "travel", "licence", "chairs", "server", "training", "vendor", "payment", "monitor", "venue"];
const start = ISODate("2025-12-01T00:00:00Z").getTime();
const YEAR_MS = 365 * 24 * 3600 * 1000;

function makeDocs(count, offset) {
  const docs = [];
  for (let i = 0; i < count; i++) {
    const status = pick(STATUSES);
    const createdAt = new Date(start + Math.floor(rand() * YEAR_MS));
    const submitted = status !== "DRAFT";
    docs.push({
      requestNo: "PERF-" + String(offset + i + 1).padStart(6, "0"),
      title: `${pick(WORDS)} ${pick(WORDS)} request`,
      category: pick(CATEGORIES),
      priority: pick(PRIORITIES),
      status,
      createdBy: { userId: pick(users), name: "Perf User" },
      assignedReviewer: submitted ? { userId: pick(reviewers), name: "Perf Reviewer" } : null,
      sla: submitted ? { dueAt: new Date(createdAt.getTime() + 48 * 3600 * 1000), breached: status === "ESCALATED" } : null,
      deleted: false,
      createdAt,
    });
  }
  return docs;
}

db.requests_perf.drop();
const t0 = Date.now();
for (let done = 0; done < N; done += 5000) db.requests_perf.insertMany(makeDocs(5000, done), { ordered: false });
print(`  inserted ${db.requests_perf.countDocuments()} documents in ${Date.now() - t0} ms`);

const someUser = users[7];
const someReviewer = reviewers[3];

// The query of the USER "my requests" page (FR-REQ-04), first page:
const myQuery = { "createdBy.userId": someUser, status: { $in: ["PENDING", "ESCALATED"] } };
const mySort = { createdAt: -1 };
const runMine = () => db.requests_perf.find(myQuery).sort(mySort).limit(10).explain("executionStats");

// -----------------------------------------------------------------------------
h("8.1 No index");
report("find(owner + status).sort(createdAt desc).limit(10)", runMine());

// -----------------------------------------------------------------------------
h("8.2 Single-field index on status (a common first guess)");
db.requests_perf.createIndex({ status: 1 }, { name: "ix_status" });
report("same query", runMine());
print("  -> uses the index but still examines thousands of documents and sorts in memory");

// -----------------------------------------------------------------------------
h("8.3 Compound index in ESR order: Equality, Sort, Range");
db.requests_perf.dropIndexes();
db.requests_perf.createIndex({ "createdBy.userId": 1, status: 1, createdAt: -1 }, { name: "ix_owner_status_created" });
report("same query", runMine());
print("  -> keys ≈ documents ≈ returned, and no blocking SORT.");
print("     SORT_MERGE is not an in-memory sort: $in [PENDING, ESCALATED] becomes two index ranges,");
print("     each already ordered by createdAt, and MongoDB merges them.");

// -----------------------------------------------------------------------------
h("8.4 Range + sort on different fields: E-R-S vs E-S-R");
// Reviewer queue, overdue only, newest created first.
const qQuery = { "assignedReviewer.userId": someReviewer, "sla.dueAt": { $lt: ISODate("2026-06-01T00:00:00Z") } };
const runQueue = () => db.requests_perf.find(qQuery).sort({ createdAt: -1 }).limit(10).explain("executionStats");

db.requests_perf.dropIndexes();
db.requests_perf.createIndex({ "assignedReviewer.userId": 1, "sla.dueAt": 1, createdAt: -1 }, { name: "ix_E_R_S" });
report("E-R-S index { reviewer, sla.dueAt, createdAt }", runQueue());

db.requests_perf.dropIndexes();
db.requests_perf.createIndex({ "assignedReviewer.userId": 1, createdAt: -1, "sla.dueAt": 1 }, { name: "ix_E_S_R" });
report("E-S-R index { reviewer, createdAt, sla.dueAt }", runQueue());
print("  -> E-R-S must collect every match and SORT them in memory (memory limit, slow on big results).");
print("     E-S-R reads the index already in createdAt order and stops after 10 matches: no SORT.");
print("     With a very selective range E-R-S can examine fewer keys, so measure; but ESR is the default.");

// -----------------------------------------------------------------------------
h("8.5 Covered query: everything comes from the index");
db.requests_perf.dropIndexes();
db.requests_perf.createIndex({ "createdBy.userId": 1, status: 1, createdAt: -1 }, { name: "ix_owner_status_created" });
const covered = db.requests_perf
  .find({ "createdBy.userId": someUser, status: "PENDING" }, { _id: 0, status: 1, createdAt: 1 })
  .explain("executionStats");
report("project only indexed fields, _id excluded", covered);
print("  -> docsExamined=0: no FETCH stage. Including _id or any other field breaks this.");

// -----------------------------------------------------------------------------
h("8.6 Regex: anchored prefix uses the index, case-insensitive does not");
db.requests_perf.createIndex({ requestNo: 1 }, { unique: true, name: "uk_requestNo" });
report("requestNo /^PERF-0123/  (prefix)", db.requests_perf.find({ requestNo: /^PERF-0123/ }).explain("executionStats"));
report("requestNo /0123/i       (anywhere, any case)", db.requests_perf.find({ requestNo: /0123/i }).explain("executionStats"));
print("  -> the second one scans every index key. Use a text index for word search (script 07).");

// -----------------------------------------------------------------------------
h("8.7 Indexes are not free: insert 10,000 documents with 1 vs 7 indexes");
const timeInserts = (label) => {
  const docs = makeDocs(10000, 900000);
  const t = Date.now();
  db.idx_cost.insertMany(docs, { ordered: false });
  print(`  ${label.padEnd(12)} ${Date.now() - t} ms`);
};
db.idx_cost.drop();
timeInserts("_id only");
db.idx_cost.drop();
db.idx_cost.createIndex({ requestNo: 1 });
db.idx_cost.createIndex({ status: 1 });
db.idx_cost.createIndex({ priority: 1 });
db.idx_cost.createIndex({ category: 1 });
db.idx_cost.createIndex({ createdAt: -1 });
db.idx_cost.createIndex({ title: "text" });
timeInserts("7 indexes");
db.idx_cost.drop();
print("  -> every write updates every index. Create the ones your queries need, not one per field.");

print("\nrequests_perf is kept so you can experiment. Remove it with: db.requests_perf.drop()");
print("Next: mongosh scripts/09-schema-validation.js");
