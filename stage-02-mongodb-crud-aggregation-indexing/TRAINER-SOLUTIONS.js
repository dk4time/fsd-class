// =============================================================================
// Stage 2 · Exercise solutions (trainer copy: remove before sharing the folder)
// Run:  mongosh scripts/00-reset-data.js && mongosh scripts/08-explain-performance.js && mongosh TRAINER-SOLUTIONS.js
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (t) => print(`\n=== ${t} ===`);
const rows = (c) => c.forEach((d) => print("  " + JSON.stringify(d)));
const u = (email) => db.users.findOne({ email });

// ---------------------------------------------------------------- Part A · CRUD
h("E1 Karthik's requests, newest first");
rows(db.requests.find({ "createdBy.userId": u("karthik@approvalflow.test")._id }, { _id: 0, requestNo: 1, status: 1 }).sort({ createdAt: -1 }));

h("E2 PENDING assigned to Meena");
print("  " + db.requests.countDocuments({ "assignedReviewer.userId": u("meena.reviewer@approvalflow.test")._id, status: "PENDING" }));

h("E3 Decided by an ADMIN");
rows(db.requests.find({ "decision.by.role": "ADMIN" }, { _id: 0, requestNo: 1, "decision.reason": 1 }));

h("E4 Escalated at some point and now CLOSED");
rows(db.requests.find({ "history.action": "ESCALATED", status: "CLOSED" }, { _id: 0, requestNo: 1 }));

h("E5 Second page, size 4");
const size = 4, pageIndex = 1, f5 = { deleted: false };
const total = db.requests.countDocuments(f5);
print(`  totalElements=${total} totalPages=${Math.ceil(total / size)}`);
rows(db.requests.find(f5, { _id: 0, requestNo: 1, createdAt: 1 }).sort({ createdAt: -1, _id: -1 }).skip(pageIndex * size).limit(size));

h("E6 Guarded edit: DRAFT vs PENDING");
const divya = u("divya@approvalflow.test");
const edit = (no) => db.requests.updateOne(
  { requestNo: no, "createdBy.userId": divya._id, status: "DRAFT", deleted: false },
  { $set: { title: "Cloud certification budget for three engineers" }, $currentDate: { updatedAt: true }, $inc: { version: 1 } }
);
print(`  REQ-2026-000010 matched=${edit("REQ-2026-000010").matchedCount}`);
print(`  REQ-2026-000009 matched=${edit("REQ-2026-000009").matchedCount}  -> 409 NOT_EDITABLE (status is PENDING)`);

h("E7 Deactivate Karthik with an audit entry");
const priya = u("admin@approvalflow.test");
const beforeK = db.users.findOneAndUpdate(
  { email: "karthik@approvalflow.test" },
  { $set: { active: false }, $currentDate: { updatedAt: true }, $inc: { version: 1 } },
  { returnDocument: "before" }
);
db.audit_logs.insertOne({
  action: "USER_STATUS_CHANGED", actor: { userId: priya._id, email: priya.email, role: priya.role },
  entityType: "USER", entityId: String(beforeK._id),
  details: { before: { active: beforeK.active }, after: { active: false } }, at: new Date(),
});
print(`  Karthik active=${u("karthik@approvalflow.test").active}; audit entries for him: ${db.audit_logs.countDocuments({ entityId: String(beforeK._id), action: "USER_STATUS_CHANGED" })}`);

// --------------------------------------------------------- Part B · Aggregation
h("E8 Per category: total, approved, rejected");
rows(db.requests.aggregate([
  { $group: {
      _id: "$category", total: { $sum: 1 },
      approved: { $sum: { $cond: [{ $eq: ["$decision.outcome", "APPROVED"] }, 1, 0] } },
      rejected: { $sum: { $cond: [{ $eq: ["$decision.outcome", "REJECTED"] }, 1, 0] } } } },
  { $sort: { total: -1, _id: 1 } },
  { $project: { _id: 0, category: "$_id", total: 1, approved: 1, rejected: 1 } },
]));

h("E9 Per USER: total, real active, stored counter");
rows(db.users.aggregate([
  { $match: { role: "USER" } },
  { $lookup: { from: "requests", localField: "_id", foreignField: "createdBy.userId", as: "reqs" } },
  { $project: {
      _id: 0, name: 1, total: { $size: "$reqs" }, stored: "$activeRequestCount",
      realActive: { $size: { $filter: { input: "$reqs", cond: { $in: ["$$this.status", ["PENDING", "ESCALATED"]] } } } } } },
]));
print("  They must never differ. A difference means a code path changed status without updating the counter.");

h("E10 Average hours from created to submitted, per priority");
rows(db.requests.aggregate([
  { $match: { submittedAt: { $ne: null } } },
  { $group: { _id: "$priority", avgHours: { $avg: { $divide: [{ $subtract: ["$submittedAt", "$createdAt"] }, 3600000] } } } },
  { $project: { _id: 0, priority: "$_id", avgHours: { $round: ["$avgHours", 1] } } },
  { $sort: { priority: 1 } },
]));

h("E11 Top 3 users by audit actions in November 2026");
rows(db.audit_logs.aggregate([
  { $match: { at: { $gte: ISODate("2026-11-01"), $lt: ISODate("2026-12-01") }, "actor.userId": { $ne: null } } },
  { $group: { _id: "$actor.email", actions: { $sum: 1 }, kinds: { $addToSet: "$action" } } },
  { $sort: { actions: -1, _id: 1 } },
  { $limit: 3 },
  { $project: { _id: 0, user: "$_id", actions: 1, kinds: { $sortArray: { input: "$kinds", sortBy: 1 } } } },
]));

h("E12 Breach % per priority, CRITICAL first");
rows(db.requests.aggregate([
  { $match: { submittedAt: { $ne: null } } },
  { $group: { _id: "$priority", submitted: { $sum: 1 }, breached: { $sum: { $cond: ["$sla.breached", 1, 0] } } } },
  { $addFields: { rank: { $indexOfArray: [["CRITICAL", "HIGH", "MEDIUM", "LOW"], "$_id"] },
                  breachPct: { $round: [{ $multiply: [{ $divide: ["$breached", "$submitted"] }, 100] }, 1] } } },
  { $sort: { rank: 1 } },
  { $project: { _id: 0, priority: "$_id", submitted: 1, breached: 1, breachPct: 1 } },
]));

// ------------------------------------------------------------ Part C · Indexing
const planStages = (n, out = []) => {
  if (!n || typeof n !== "object") return out;
  if (n.stage) out.push(n.indexName ? `${n.stage}(${n.indexName})` : n.stage);
  [n.queryPlan, n.inputStage].forEach((c) => planStages(c, out));
  (n.inputStages || []).forEach((c) => planStages(c, out));
  return out;
};
const report = (e) => {
  const s = e.executionStats;
  print(`  plan: ${planStages(e.queryPlanner.winningPlan).join(" <- ")}`);
  print(`  returned=${s.nReturned} keys=${s.totalKeysExamined} docs=${s.totalDocsExamined}`);
};

if (db.requests_perf.estimatedDocumentCount() === 0) {
  print("\nE13/E14 skipped: run scripts/08-explain-performance.js first.");
} else {
  h("E13 ADMIN list: status = PENDING, priority in (HIGH, CRITICAL), newest first");
  db.requests_perf.dropIndexes();
  db.requests_perf.createIndex({ status: 1, priority: 1, createdAt: -1 }, { name: "ix_status_priority_created" });
  report(db.requests_perf.find({ status: "PENDING", priority: { $in: ["HIGH", "CRITICAL"] } }).sort({ createdAt: -1 }).limit(20).explain("executionStats"));
  print("  E, E($in), S: SORT_MERGE of two ranges, no blocking SORT, docs ≈ 20");

  h("E14 Covered reviewer query");
  const rev = db.requests_perf.findOne({ status: "PENDING" }).assignedReviewer.userId;
  db.requests_perf.createIndex({ "assignedReviewer.userId": 1, status: 1, "sla.dueAt": 1, requestNo: 1 }, { name: "ix_reviewer_status_due_no" });
  report(db.requests_perf.find({ "assignedReviewer.userId": rev, status: "PENDING" }, { _id: 0, requestNo: 1, "sla.dueAt": 1 }).explain("executionStats"));
  print("  Two changes: _id: 0 in the projection, and requestNo + sla.dueAt added to the index.");
  print("  docs=0 is the proof. With a dotted field (sla.dueAt) the stage is named PROJECTION_DEFAULT, not PROJECTION_COVERED.");
}
