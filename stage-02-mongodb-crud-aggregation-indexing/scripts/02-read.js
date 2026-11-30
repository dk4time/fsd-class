// =============================================================================
// Stage 2 · 02 · READ: filters, operators, nested fields, arrays, projection,
//                       sort, pagination, counting, dynamic filters
// Run after a reset:  mongosh scripts/00-reset-data.js && mongosh scripts/02-read.js
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (title) => print(`\n=== ${title} ===`);
const rows = (cursor) => cursor.forEach((r) => print("  " + JSON.stringify(r)));

const asha = db.users.findOne({ email: "asha@approvalflow.test" });
const ravi = db.users.findOne({ email: "ravi.reviewer@approvalflow.test" });

// -----------------------------------------------------------------------------
h("2.1 findOne by a unique field");
printjson(db.requests.findOne({ requestNo: "REQ-2026-000003" }, { requestNo: 1, title: 1, status: 1 }));

// -----------------------------------------------------------------------------
h("2.2 Equality + projection (only the fields you need, no _id)");
// SQL: SELECT requestNo, title FROM requests WHERE status = 'PENDING'
rows(db.requests.find({ status: "PENDING" }, { _id: 0, requestNo: 1, title: 1 }));

// -----------------------------------------------------------------------------
h("2.3 $in: active requests (PENDING or ESCALATED)");
rows(db.requests.find({ status: { $in: ["PENDING", "ESCALATED"] } }, { _id: 0, requestNo: 1, status: 1 }));

// -----------------------------------------------------------------------------
h("2.4 $ne / $nin: everything still open (not CLOSED) and not soft-deleted");
rows(
  db.requests.find(
    { status: { $nin: ["CLOSED"] }, deleted: { $ne: true } },
    { _id: 0, requestNo: 1, status: 1 }
  )
);

// -----------------------------------------------------------------------------
h("2.5 Nested field (dot notation): USER scope = 'my requests', newest first");
// This is exactly the USER list in FR-REQ-04. Index I-4 will serve it.
rows(
  db.requests
    .find({ "createdBy.userId": asha._id, deleted: false }, { _id: 0, requestNo: 1, status: 1, createdAt: 1 })
    .sort({ createdAt: -1 })
);

// -----------------------------------------------------------------------------
h("2.6 REVIEWER scope: my PENDING queue, most urgent SLA first");
rows(
  db.requests
    .find({ "assignedReviewer.userId": ravi._id, status: "PENDING" }, { _id: 0, requestNo: 1, "sla.dueAt": 1 })
    .sort({ "sla.dueAt": 1 })
);

// -----------------------------------------------------------------------------
h("2.7 Date range: created in November 2026 (half-open interval)");
// Use >= start AND < next start. Never compare dates as strings.
rows(
  db.requests.find(
    { createdAt: { $gte: ISODate("2026-11-01T00:00:00Z"), $lt: ISODate("2026-12-01T00:00:00Z") } },
    { _id: 0, requestNo: 1, createdAt: 1 }
  )
);

// -----------------------------------------------------------------------------
h("2.8 $or inside $and: (HIGH or CRITICAL) and (FINANCE or IT)");
rows(
  db.requests.find(
    {
      $and: [
        { $or: [{ priority: "HIGH" }, { priority: "CRITICAL" }] },
        { category: { $in: ["FINANCE", "IT"] } },
      ],
    },
    { _id: 0, requestNo: 1, priority: 1, category: 1 }
  )
);
// The first $or could also be written { priority: { $in: ["HIGH", "CRITICAL"] } }: simpler, and index-friendly.

// -----------------------------------------------------------------------------
h("2.9 null vs missing: { field: null } matches BOTH");
print(`decision: null              -> ${db.requests.countDocuments({ decision: null })}  (no decision yet)`);
print(`decision: {$exists: false}  -> ${db.requests.countDocuments({ decision: { $exists: false } })}  (field missing: none, our schema always writes it)`);
print(`decision: {$type: "object"} -> ${db.requests.countDocuments({ decision: { $type: "object" } })}  (decided)`);

// -----------------------------------------------------------------------------
h("2.10 Arrays: any element, $elemMatch, $size");
// Any history entry has action ESCALATED (still escalated OR escalated earlier):
rows(db.requests.find({ "history.action": "ESCALATED" }, { _id: 0, requestNo: 1, status: 1 }));

// ONE history entry that is both APPROVED and done by an ADMIN:
print("  -- approved by ADMIN ($elemMatch: both conditions on the same element)");
rows(
  db.requests.find(
    { history: { $elemMatch: { action: "APPROVED", "performedBy.role": "ADMIN" } } },
    { _id: 0, requestNo: 1 }
  )
);
print("  -- requests with exactly 5 history entries");
rows(db.requests.find({ history: { $size: 5 } }, { _id: 0, requestNo: 1 }));

// -----------------------------------------------------------------------------
h("2.11 Case-insensitive search with $regex");
rows(db.requests.find({ title: { $regex: "laptop", $options: "i" } }, { _id: 0, requestNo: 1, title: 1 }));
// Works, but a case-insensitive regex cannot use an index efficiently.
// Script 07 creates a text index for keyword search instead.

// -----------------------------------------------------------------------------
h("2.12 Projection on arrays: only the latest history entry");
printjson(
  db.requests.findOne(
    { requestNo: "REQ-2026-000008" },
    { _id: 0, requestNo: 1, status: 1, history: { $slice: -1 } }
  )
);

// -----------------------------------------------------------------------------
h("2.13 Pagination: sort + skip + limit, plus total count");
// What Spring's Pageable does for you in Stage 4.
const page = 1; // zero-based: second page
const size = 5;
const filter = { deleted: false };
const total = db.requests.countDocuments(filter);
print(`page index ${page} (page ${page + 1} of ${Math.ceil(total / size)}), ${total} matching documents`);
rows(
  db.requests
    .find(filter, { _id: 0, requestNo: 1, createdAt: 1 })
    .sort({ createdAt: -1, _id: -1 }) // tie-breaker keeps pages stable
    .skip(page * size)
    .limit(size)
);
// Large skip values get slow (the server still walks the skipped entries).
// For "load more" feeds, use range pagination: createdAt < lastSeenCreatedAt.

// -----------------------------------------------------------------------------
h("2.14 countDocuments and distinct");
print(`ESCALATED: ${db.requests.countDocuments({ status: "ESCALATED" })}`);
print(`categories in use: ${db.requests.distinct("category").join(", ")}`);
print(`reviewers who decided something: ${db.requests.distinct("decision.by.name", { "decision.by.role": "REVIEWER" }).join(", ")}`);

// -----------------------------------------------------------------------------
h("2.15 $expr: compare two fields of the same document (decided after the SLA)");
rows(
  db.requests.find(
    { decision: { $ne: null }, $expr: { $gt: ["$decision.at", "$sla.dueAt"] } },
    { _id: 0, requestNo: 1, "sla.dueAt": 1, "decision.at": 1 }
  )
);

// -----------------------------------------------------------------------------
h("2.16 Build the filter from query parameters (what the Stage 4 service does)");
// Pretend the API received: ?status=PENDING,ESCALATED&priority=HIGH,CRITICAL&from=2026-11-01
const params = { status: "PENDING,ESCALATED", priority: "HIGH,CRITICAL", from: "2026-11-01", q: null };

const dyn = { deleted: false };
if (params.status) dyn.status = { $in: params.status.split(",") };
if (params.priority) dyn.priority = { $in: params.priority.split(",") };
if (params.from) dyn.createdAt = { $gte: new Date(params.from + "T00:00:00Z") };
if (params.q) dyn.title = { $regex: params.q, $options: "i" };

print("  filter: " + JSON.stringify(dyn));
rows(db.requests.find(dyn, { _id: 0, requestNo: 1, status: 1, priority: 1 }));
// Only add a condition when the parameter is present. Never pass the client's JSON
// straight into find(): a client could send { "$where": ... } or { "createdBy.userId": <someone else> }.

print("\nNext: mongosh scripts/03-update.js");
