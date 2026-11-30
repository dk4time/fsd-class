// =============================================================================
// Stage 2 · 05 · ATOMIC PATTERNS: enforcing business rules inside the database
//   5.1 Submit with the configurable active-request limit (BR-06)
//   5.2 Optimistic locking: two tabs act on the same request
//   5.3 Escalation job with server time (BR-09: breach is permanent)
//   5.4 Closing and archiving with guarded filters (BR-05, BR-11)
// These are the exact operations the Spring services perform in Stages 6 and 7.
// Run after a reset:  mongosh scripts/00-reset-data.js && mongosh scripts/05-atomic-patterns.js
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (title) => print(`\n=== ${title} ===`);

// A fixed "server clock" so the demo gives the same result on any day.
// In Spring this is an injected java.time.Clock (Stage 6).
let NOW = ISODate("2026-11-29T12:00:00Z");

const SYSTEM = { userId: null, name: "System", role: "SYSTEM" };
const who = (u) => ({ userId: u._id, name: u.name, role: u.role });
const audit = (action, actor, requestNo, details = {}) =>
  db.audit_logs.insertOne({
    action,
    actor: actor.role === "SYSTEM" ? { userId: null, email: null, role: "SYSTEM" } : { userId: actor._id, email: actor.email, role: actor.role },
    entityType: "REQUEST", entityId: requestNo, details: { requestNo, ...details }, at: NOW,
  });

// Least-loaded active reviewer (FR-WF-02). Script 06 explains this pipeline.
function pickReviewer() {
  return db.users.aggregate([
    { $match: { role: "REVIEWER", active: true } },
    { $lookup: {
        from: "requests",
        let: { rid: "$_id" },
        pipeline: [{ $match: { $expr: { $eq: ["$assignedReviewer.userId", "$$rid"] }, status: "PENDING" } }],
        as: "open" } },
    { $project: { name: 1, openCount: { $size: "$open" } } },
    { $sort: { openCount: 1, name: 1 } },
    { $limit: 1 },
  ]).toArray()[0];
}

// -----------------------------------------------------------------------------
// 5.1 SUBMIT (transition T3) with the active-request limit (BR-06)
// -----------------------------------------------------------------------------
function submit(requestNo, email) {
  const user = db.users.findOne({ email });
  const config = db.workflow_config.findOne({ _id: "WORKFLOW" });
  const req = db.requests.findOne({ requestNo, deleted: false });
  if (!req) return print(`  404 NOT_FOUND ${requestNo}`);
  if (!req.createdBy.userId.equals(user._id)) return print("  403 NOT_OWNER");

  // Step 1: reserve a slot. The condition and the increment happen in ONE operation,
  // so two simultaneous submits can never both pass when only one slot is left.
  const slot = db.users.updateOne(
    { _id: user._id, activeRequestCount: { $lt: config.maxActiveRequestsPerUser } },
    { $inc: { activeRequestCount: 1 } }
  );
  if (slot.modifiedCount === 0) {
    return print(`  409 ACTIVE_REQUEST_LIMIT: ${user.name} already has ${user.activeRequestCount} active (limit ${config.maxActiveRequestsPerUser})`);
  }

  // Step 2: choose the reviewer and compute the SLA from SERVER time.
  const reviewer = pickReviewer();
  if (!reviewer) {
    db.users.updateOne({ _id: user._id }, { $inc: { activeRequestCount: -1 } }); // undo step 1
    return print("  409 NO_REVIEWER_AVAILABLE");
  }
  const dueAt = new Date(NOW.getTime() + config.slaHours[req.priority] * 3600 * 1000);

  // Step 3: the transition itself, guarded by status + version.
  const moved = db.requests.updateOne(
    { _id: req._id, status: "DRAFT", deleted: false, version: req.version },
    {
      $set: {
        status: "PENDING", submittedAt: NOW, updatedAt: NOW,
        assignedReviewer: { userId: reviewer._id, name: reviewer.name },
        sla: { dueAt, breached: false, breachedAt: null },
      },
      $push: { history: { action: "SUBMITTED", fromStatus: "DRAFT", toStatus: "PENDING", performedBy: who(user), remarks: null, at: NOW } },
      $inc: { version: 1 },
    }
  );
  if (moved.modifiedCount === 0) {
    // Compensation: give the slot back, because the request did not move.
    db.users.updateOne({ _id: user._id }, { $inc: { activeRequestCount: -1 } });
    return print(`  409 INVALID_TRANSITION: ${requestNo} is ${req.status}, not DRAFT (or it changed meanwhile)`);
  }
  audit("REQUEST_SUBMITTED", user, requestNo, { assignedReviewer: reviewer.name, slaDueAt: dueAt });
  print(`  200 OK: ${requestNo} -> PENDING, reviewer ${reviewer.name}, due ${dueAt.toISOString()}`);
}

h("5.1a Asha submits her DRAFT while she already has 1 PENDING (limit 1)");
submit("REQ-2026-000004", "asha@approvalflow.test");

h("5.1b ADMIN raises the limit to 2 (audited), Asha tries again");
const priya = db.users.findOne({ email: "admin@approvalflow.test" });
const oldCfg = db.workflow_config.findOneAndUpdate(
  { _id: "WORKFLOW" },
  { $set: { maxActiveRequestsPerUser: 2, updatedAt: NOW, updatedBy: { userId: priya._id, name: priya.name } }, $inc: { version: 1 } },
  { returnDocument: "before" }
);
db.audit_logs.insertOne({
  action: "CONFIG_UPDATED", actor: { userId: priya._id, email: priya.email, role: priya.role },
  entityType: "CONFIG", entityId: "WORKFLOW",
  details: { before: { maxActiveRequestsPerUser: oldCfg.maxActiveRequestsPerUser }, after: { maxActiveRequestsPerUser: 2 } }, at: NOW,
});
submit("REQ-2026-000004", "asha@approvalflow.test");

h("5.1c Submitting the same request again");
submit("REQ-2026-000004", "asha@approvalflow.test"); // limit hit first (now 2 of 2)

h("5.1d Karthik submits someone else's request");
submit("REQ-2026-000010", "karthik@approvalflow.test");

h("5.1e Divya submits her DRAFT (she has 1 active, limit is now 2)");
submit("REQ-2026-000010", "divya@approvalflow.test");

// -----------------------------------------------------------------------------
// 5.2 OPTIMISTIC LOCKING: same request open in two browser tabs
// -----------------------------------------------------------------------------
h("5.2 Ravi opens REQ-2026-000003 in two tabs, approves in A and rejects in B");
const ravi = db.users.findOne({ email: "ravi.reviewer@approvalflow.test" });
const tabA = db.requests.findOne({ requestNo: "REQ-2026-000003" });
const tabB = db.requests.findOne({ requestNo: "REQ-2026-000003" }); // same version as A

function decide(snapshot, reviewer, outcome, reason) {
  const r = db.requests.updateOne(
    { _id: snapshot._id, status: "PENDING", "assignedReviewer.userId": reviewer._id, version: snapshot.version },
    {
      $set: { status: outcome, updatedAt: NOW, decision: { outcome, by: who(reviewer), reason, at: NOW } },
      $push: { history: { action: outcome, fromStatus: "PENDING", toStatus: outcome, performedBy: who(reviewer), remarks: reason, at: NOW } },
      $inc: { version: 1 },
    }
  );
  if (r.modifiedCount === 0) return print(`  409 CONCURRENT_MODIFICATION: version ${snapshot.version} is stale, reload the request`);
  db.users.updateOne({ _id: snapshot.createdBy.userId }, { $inc: { activeRequestCount: -1 } }); // slot freed
  audit(`REQUEST_${outcome}`, reviewer, snapshot.requestNo, reason ? { reason } : {});
  print(`  200 OK: ${snapshot.requestNo} -> ${outcome} (version ${snapshot.version} -> ${snapshot.version + 1})`);
}
decide(tabA, ravi, "APPROVED", "Within IT budget");
decide(tabB, ravi, "REJECTED", "Changed my mind in the other tab");

// -----------------------------------------------------------------------------
// 5.3 ESCALATION JOB (FR-SLA-02, BR-09)
// -----------------------------------------------------------------------------
h("5.3 Escalation job runs on 1 Dec 2026 00:00 (server time)");
NOW = ISODate("2026-12-01T00:00:00Z");

// Find the candidates first so each one can get its own audit entry...
const overdue = db.requests
  .find({ status: "PENDING", "sla.dueAt": { $lt: NOW } }, { requestNo: 1, "sla.dueAt": 1 })
  .toArray();
print(`  overdue: ${overdue.map((r) => r.requestNo).join(", ") || "none"}`);

// ...then update them with the SAME guard, in case one was decided in between.
const esc = db.requests.updateMany(
  { _id: { $in: overdue.map((r) => r._id) }, status: "PENDING", "sla.dueAt": { $lt: NOW } },
  {
    $set: { status: "ESCALATED", escalatedAt: NOW, updatedAt: NOW, "sla.breached": true, "sla.breachedAt": NOW },
    $push: { history: { action: "ESCALATED", fromStatus: "PENDING", toStatus: "ESCALATED", performedBy: SYSTEM, remarks: "SLA exceeded", at: NOW } },
    $inc: { version: 1 },
  }
);
print(`  escalated ${esc.modifiedCount}`);
overdue.forEach((r) => audit("REQUEST_ESCALATED", SYSTEM, r.requestNo, { slaDueAt: r.sla.dueAt }));
// activeRequestCount does not change: ESCALATED still counts as active (A-4).

h("5.3b ADMIN approves the escalated REQ-2026-000005: breach stays true");
const req5 = db.requests.findOne({ requestNo: "REQ-2026-000005" });
db.requests.updateOne(
  { _id: req5._id, status: "ESCALATED", version: req5.version }, // only ADMIN may act on ESCALATED (BR-08)
  {
    $set: { status: "APPROVED", updatedAt: NOW, decision: { outcome: "APPROVED", by: who(priya), reason: "Approved on escalation", at: NOW } },
    $push: { history: { action: "APPROVED", fromStatus: "ESCALATED", toStatus: "APPROVED", performedBy: who(priya), remarks: "Approved on escalation", at: NOW } },
    $inc: { version: 1 },
  }
);
db.users.updateOne({ _id: req5.createdBy.userId }, { $inc: { activeRequestCount: -1 } });
printjson(db.requests.findOne({ _id: req5._id }, { _id: 0, requestNo: 1, status: 1, sla: 1 }));
// No code path anywhere sets sla.breached back to false. That IS the rule.

// -----------------------------------------------------------------------------
// 5.4 CLOSE and ARCHIVE with guarded filters
// -----------------------------------------------------------------------------
h("5.4 Close / archive: the filter lists the only statuses allowed");
const close = (no) => {
  const r = db.requests.updateOne(
    { requestNo: no, status: { $in: ["APPROVED", "REJECTED"] } },
    { $set: { status: "CLOSED", closedAt: NOW, updatedAt: NOW },
      $push: { history: { action: "CLOSED", fromStatus: db.requests.findOne({ requestNo: no }).status, toStatus: "CLOSED", performedBy: who(priya), remarks: null, at: NOW } },
      $inc: { version: 1 } }
  );
  print(`  close ${no}: ${r.modifiedCount ? "200 OK" : "409 INVALID_TRANSITION"}`);
};
close("REQ-2026-000006"); // APPROVED -> CLOSED
close("REQ-2026-000004"); // PENDING  -> blocked

const archive = (no) => {
  const r = db.requests.updateOne(
    { requestNo: no, status: "CLOSED", archived: false },
    { $set: { archived: true, archivedAt: NOW, updatedAt: NOW },
      $push: { history: { action: "ARCHIVED", fromStatus: "CLOSED", toStatus: "CLOSED", performedBy: who(priya), remarks: null, at: NOW } },
      $inc: { version: 1 } }
  );
  print(`  archive ${no}: ${r.modifiedCount ? "200 OK" : "409 (not CLOSED, or already archived)"}`);
};
archive("REQ-2026-000006"); // just closed -> OK
archive("REQ-2026-000001"); // already archived -> blocked

// -----------------------------------------------------------------------------
h("Final check: does activeRequestCount match the real number of active requests?");
db.users.find({ role: "USER" }).forEach((u) => {
  const real = db.requests.countDocuments({ "createdBy.userId": u._id, status: { $in: ["PENDING", "ESCALATED"] } });
  print(`  ${u.name.padEnd(12)} counter=${u.activeRequestCount} real=${real} ${u.activeRequestCount === real ? "OK" : "MISMATCH"}`);
});

print("\nNext: mongosh scripts/06-aggregation.js");
