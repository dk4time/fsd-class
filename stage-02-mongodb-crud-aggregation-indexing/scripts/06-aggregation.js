// =============================================================================
// Stage 2 · 06 · AGGREGATION: reports and dashboards for the approval workflow
// Every pipeline here becomes a Spring endpoint later (Stage 4 dashboard, Stage 7 admin).
// Run after a reset:  mongosh scripts/00-reset-data.js && mongosh scripts/06-aggregation.js
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (title) => print(`\n=== ${title} ===`);
const show = (cursor) => cursor.forEach((d) => print("  " + JSON.stringify(d)));

const PRIORITY_ORDER = ["CRITICAL", "HIGH", "MEDIUM", "LOW"];
const asha = db.users.findOne({ email: "asha@approvalflow.test" });
const ravi = db.users.findOne({ email: "ravi.reviewer@approvalflow.test" });

// -----------------------------------------------------------------------------
h("6.1 $group: requests per status");
// SQL: SELECT status, COUNT(*) FROM requests WHERE deleted = false GROUP BY status ORDER BY count DESC
show(
  db.requests.aggregate([
    { $match: { deleted: false } },
    { $group: { _id: "$status", count: { $sum: 1 } } },
    { $sort: { count: -1, _id: 1 } },
  ])
);

// -----------------------------------------------------------------------------
h("6.2 Group by two fields + $project to reshape the output");
show(
  db.requests.aggregate([
    { $match: { deleted: false } },
    { $group: { _id: { status: "$status", priority: "$priority" }, count: { $sum: 1 } } },
    { $project: { _id: 0, status: "$_id.status", priority: "$_id.priority", count: 1 } },
    { $sort: { status: 1, priority: 1 } },
  ])
);

// -----------------------------------------------------------------------------
h("6.3 Custom sort order: priorities CRITICAL > HIGH > MEDIUM > LOW, not alphabetical");
show(
  db.requests.aggregate([
    { $match: { deleted: false } },
    { $group: { _id: "$priority", count: { $sum: 1 } } },
    { $addFields: { rank: { $indexOfArray: [PRIORITY_ORDER, "$_id"] } } },
    { $sort: { rank: 1 } },
    { $project: { _id: 0, priority: "$_id", count: 1 } },
  ])
);

// -----------------------------------------------------------------------------
h("6.4 Role-scoped dashboard with $facet (GET /api/dashboard/stats)");
// One query, several results. The only thing that changes per role is the first $match.
function dashboard(scope) {
  return db.requests.aggregate([
    { $match: { deleted: false, ...scope } },
    {
      $facet: {
        total: [{ $count: "n" }],
        byStatus: [{ $group: { _id: "$status", n: { $sum: 1 } } }, { $sort: { _id: 1 } }],
        byPriority: [{ $group: { _id: "$priority", n: { $sum: 1 } } }, { $sort: { _id: 1 } }],
        breached: [{ $match: { "sla.breached": true } }, { $count: "n" }],
        avgDecisionHours: [
          { $match: { decision: { $ne: null } } },
          { $group: { _id: null, h: { $avg: { $divide: [{ $subtract: ["$decision.at", "$submittedAt"] }, 3600000] } } } },
        ],
      },
    },
    {
      $project: {
        total: { $ifNull: [{ $first: "$total.n" }, 0] },
        breached: { $ifNull: [{ $first: "$breached.n" }, 0] },
        avgDecisionHours: { $round: [{ $ifNull: [{ $first: "$avgDecisionHours.h" }, 0] }, 1] },
        byStatus: { $arrayToObject: { $map: { input: "$byStatus", in: { k: "$$this._id", v: "$$this.n" } } } },
        byPriority: { $arrayToObject: { $map: { input: "$byPriority", in: { k: "$$this._id", v: "$$this.n" } } } },
      },
    },
  ]).toArray()[0];
}
print("  USER (Asha):");      printjson(dashboard({ "createdBy.userId": asha._id }));
print("  REVIEWER (Ravi):");  printjson(dashboard({ "assignedReviewer.userId": ravi._id }));
print("  ADMIN (all):");      printjson(dashboard({}));

// -----------------------------------------------------------------------------
h("6.5 Paged list + total in ONE round trip ($facet), what Spring's Page holds");
const page = 0, size = 5;
const paged = db.requests.aggregate([
  { $match: { deleted: false, status: { $ne: "DRAFT" } } },
  { $sort: { createdAt: -1, _id: -1 } },
  {
    $facet: {
      meta: [{ $count: "totalElements" }],
      content: [{ $skip: page * size }, { $limit: size }, { $project: { _id: 0, requestNo: 1, status: 1, createdAt: 1 } }],
    },
  },
]).toArray()[0];
const totalElements = paged.meta[0]?.totalElements ?? 0;
printjson({ page, size, totalElements, totalPages: Math.ceil(totalElements / size), content: paged.content });

// -----------------------------------------------------------------------------
h("6.6 $lookup: join each active request with its creator's account (email, active)");
// Our extended reference already holds the name. $lookup is needed only for OTHER user fields.
show(
  db.requests.aggregate([
    { $match: { status: { $in: ["PENDING", "ESCALATED"] } } },
    { $lookup: { from: "users", localField: "createdBy.userId", foreignField: "_id", as: "creator" } },
    { $unwind: "$creator" },
    { $project: { _id: 0, requestNo: 1, status: 1, creatorEmail: "$creator.email", creatorActive: "$creator.active" } },
  ])
);

// -----------------------------------------------------------------------------
h("6.7 Reviewer workload, INCLUDING reviewers with zero (start from users, not requests)");
// Used by auto-assignment on submit (FR-WF-02): pick the first row.
show(
  db.users.aggregate([
    { $match: { role: "REVIEWER", active: true } },
    {
      $lookup: {
        from: "requests",
        let: { rid: "$_id" },
        pipeline: [
          { $match: { $expr: { $eq: ["$assignedReviewer.userId", "$$rid"] }, status: "PENDING" } },
          { $project: { _id: 1 } },
        ],
        as: "open",
      },
    },
    { $project: { _id: 0, name: 1, openCount: { $size: "$open" } } },
    { $sort: { openCount: 1, name: 1 } },
  ])
);

// -----------------------------------------------------------------------------
h("6.8 Average and maximum decision time per priority (hours)");
show(
  db.requests.aggregate([
    { $match: { decision: { $ne: null } } },
    { $project: { priority: 1, hours: { $divide: [{ $subtract: ["$decision.at", "$submittedAt"] }, 3600000] } } },
    { $group: { _id: "$priority", decided: { $sum: 1 }, avgHours: { $avg: "$hours" }, maxHours: { $max: "$hours" } } },
    { $addFields: { rank: { $indexOfArray: [PRIORITY_ORDER, "$_id"] } } },
    { $sort: { rank: 1 } },
    { $project: { _id: 0, priority: "$_id", decided: 1, avgHours: { $round: ["$avgHours", 1] }, maxHours: { $round: ["$maxHours", 1] } } },
  ])
);

// -----------------------------------------------------------------------------
h("6.9 SLA compliance per reviewer ($cond inside $sum)");
show(
  db.requests.aggregate([
    { $match: { submittedAt: { $ne: null } } },
    {
      $group: {
        _id: "$assignedReviewer.name",
        submitted: { $sum: 1 },
        breached: { $sum: { $cond: ["$sla.breached", 1, 0] } },
        approved: { $sum: { $cond: [{ $eq: ["$decision.outcome", "APPROVED"] }, 1, 0] } },
        rejected: { $sum: { $cond: [{ $eq: ["$decision.outcome", "REJECTED"] }, 1, 0] } },
      },
    },
    { $addFields: { breachPct: { $round: [{ $multiply: [{ $divide: ["$breached", "$submitted"] }, 100] }, 0] } } },
    { $sort: { breachPct: -1 } },
    { $project: { _id: 0, reviewer: "$_id", submitted: 1, approved: 1, rejected: 1, breached: 1, breachPct: 1 } },
  ])
);

// -----------------------------------------------------------------------------
h("6.10 $unwind the embedded history: who performs which actions");
show(
  db.requests.aggregate([
    { $unwind: "$history" },
    { $group: { _id: { role: "$history.performedBy.role", action: "$history.action" }, count: { $sum: 1 } } },
    { $sort: { "_id.role": 1, count: -1 } },
    { $project: { _id: 0, role: "$_id.role", action: "$_id.action", count: 1 } },
  ])
);

// -----------------------------------------------------------------------------
h("6.11 Trend: requests created per month ($dateTrunc)");
show(
  db.requests.aggregate([
    { $group: { _id: { $dateTrunc: { date: "$createdAt", unit: "month" } }, created: { $sum: 1 } } },
    { $sort: { _id: 1 } },
    { $project: { _id: 0, month: { $dateToString: { date: "$_id", format: "%Y-%m" } }, created: 1 } },
  ])
);

// -----------------------------------------------------------------------------
h("6.12 Audit: failed logins and actions per user in November");
show(
  db.audit_logs.aggregate([
    { $match: { action: "LOGIN_FAILED" } },
    { $group: { _id: { email: "$actor.email", reason: "$details.reason" }, attempts: { $sum: 1 }, last: { $max: "$at" } } },
    { $project: { _id: 0, email: "$_id.email", reason: "$_id.reason", attempts: 1, last: 1 } },
  ])
);
show(
  db.audit_logs.aggregate([
    { $match: { at: { $gte: ISODate("2026-11-01"), $lt: ISODate("2026-12-01") }, "actor.userId": { $ne: null } } },
    { $group: { _id: "$actor.email", actions: { $sum: 1 }, kinds: { $addToSet: "$action" } } },
    { $sort: { actions: -1 } },
    { $limit: 3 },
    { $project: { _id: 0, user: "$_id", actions: 1, kinds: { $size: "$kinds" } } },
  ])
);

// -----------------------------------------------------------------------------
h("6.13 Data-consistency check: users.activeRequestCount vs the real count");
// Good to run after any bug fix. Should return NO rows.
show(
  db.users.aggregate([
    { $match: { role: "USER" } },
    {
      $lookup: {
        from: "requests",
        let: { uid: "$_id" },
        pipeline: [{ $match: { $expr: { $eq: ["$createdBy.userId", "$$uid"] }, status: { $in: ["PENDING", "ESCALATED"] } } }],
        as: "active",
      },
    },
    { $project: { _id: 0, name: 1, stored: "$activeRequestCount", real: { $size: "$active" } } },
    { $match: { $expr: { $ne: ["$stored", "$real"] } } },
  ])
);
print("  (no rows above = counters are consistent)");

// -----------------------------------------------------------------------------
h("6.14 Save a report into a collection with $merge (re-runnable)");
db.requests.aggregate([
  { $match: { deleted: false } },
  { $group: { _id: "$status", count: { $sum: 1 } } },
  { $project: { status: "$_id", count: 1, generatedAt: "$$NOW" } },
  { $merge: { into: "report_status_counts", on: "_id", whenMatched: "replace", whenNotMatched: "insert" } },
]);
show(db.report_status_counts.find({}, { _id: 0 }).sort({ status: 1 }));
db.report_status_counts.drop();
// $$NOW is the SERVER's clock: the same rule as BR-12.

print("\nNext: mongosh scripts/07-indexes.js");
