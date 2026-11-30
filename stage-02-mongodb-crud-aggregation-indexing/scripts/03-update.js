// =============================================================================
// Stage 2 · 03 · UPDATE: guarded updates, $set/$inc/$push/$unset/$currentDate,
//                         pipeline updates, upsert, findOneAndUpdate, arrays
// Run after a reset:  mongosh scripts/00-reset-data.js && mongosh scripts/03-update.js
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (title) => print(`\n=== ${title} ===`);
const result = (r) => print(`  matched=${r.matchedCount} modified=${r.modifiedCount}` + (r.upsertedCount ? ` upserted=${r.upsertedCount} (new _id ${r.insertedId ?? r.upsertedId})` : ""));

const asha = db.users.findOne({ email: "asha@approvalflow.test" });
const ravi = db.users.findOne({ email: "ravi.reviewer@approvalflow.test" });

// -----------------------------------------------------------------------------
h("3.1 Edit a DRAFT: the filter IS the business rule (BR-03)");
// Owner + DRAFT + not deleted are all in the filter. If any is false, nothing changes.
let r = db.requests.updateOne(
  { requestNo: "REQ-2026-000004", status: "DRAFT", deleted: false, "createdBy.userId": asha._id },
  {
    $set: { title: "Ergonomic chairs for support and sales desks", priority: "MEDIUM" },
    $currentDate: { updatedAt: true }, // server time
    $inc: { version: 1 },
  }
);
result(r); // matched=1 modified=1

// -----------------------------------------------------------------------------
h("3.2 Same edit on a REJECTED request: matched = 0");
r = db.requests.updateOne(
  { requestNo: "REQ-2026-000002", status: "DRAFT", deleted: false, "createdBy.userId": asha._id },
  { $set: { title: "Trying to change a decided request" }, $currentDate: { updatedAt: true }, $inc: { version: 1 } }
);
result(r); // matched=0
// matched=0 means "some condition failed". The service then reads the document once
// to choose the right error: 404 NOT_FOUND, 403 NOT_OWNER or 409 NOT_EDITABLE.
const why = db.requests.findOne({ requestNo: "REQ-2026-000002" }, { status: 1 });
print(`  -> current status is ${why.status}, so the API returns 409 NOT_EDITABLE`);

// -----------------------------------------------------------------------------
h("3.3 A status transition in ONE atomic update: $set + $push + $inc");
// Ravi approves REQ-2026-000003 (PENDING, assigned to him). T4 in the transition table.
const req3 = db.requests.findOne({ requestNo: "REQ-2026-000003" });
const now = new Date();
r = db.requests.updateOne(
  {
    _id: req3._id,
    status: "PENDING",                    // BR-01: only from PENDING
    "assignedReviewer.userId": ravi._id,  // BR-07: only the assigned reviewer
    version: req3.version,                // nobody changed it since we read it
  },
  {
    $set: {
      status: "APPROVED",
      decision: { outcome: "APPROVED", by: { userId: ravi._id, name: ravi.name, role: "REVIEWER" }, reason: "Within IT budget", at: now },
      updatedAt: now,
    },
    $push: {
      history: { action: "APPROVED", fromStatus: "PENDING", toStatus: "APPROVED",
                 performedBy: { userId: ravi._id, name: ravi.name, role: "REVIEWER" }, remarks: "Within IT budget", at: now },
    },
    $inc: { version: 1 },
  }
);
result(r);
// The request is no longer active, so free the creator's slot (BR-06).
result(db.users.updateOne({ _id: req3.createdBy.userId }, { $inc: { activeRequestCount: -1 } }));
printjson(db.requests.findOne({ _id: req3._id }, { _id: 0, status: 1, version: 1, "decision.by.name": 1, history: { $slice: -1 } }));

// -----------------------------------------------------------------------------
h("3.4 $unset removes a field");
db.users.updateOne({ email: "suresh@approvalflow.test" }, { $set: { tempNote: "to be removed" } });
result(db.users.updateOne({ email: "suresh@approvalflow.test" }, { $unset: { tempNote: "" } }));
print(`  tempNote still there? ${db.users.countDocuments({ tempNote: { $exists: true } }) > 0}`);

// -----------------------------------------------------------------------------
h("3.5 updateMany with an aggregation pipeline: normalise every email to lowercase");
// Pipeline updates (the [ ... ] form) can read other fields of the same document.
db.users.updateOne({ email: "karthik@approvalflow.test" }, { $set: { email: "Karthik@ApprovalFlow.test" } }); // simulate bad data
r = db.users.updateMany({}, [{ $set: { email: { $toLower: "$email" } } }]);
result(r); // matched = all users, modified = 1
print(`  karthik's email is now ${db.users.findOne({ name: "Karthik Raj" }).email}`);

// -----------------------------------------------------------------------------
h("3.6 Upsert: create the config only if it does not exist yet ($setOnInsert)");
db.workflow_config.deleteOne({ _id: "WORKFLOW" }); // simulate a fresh database
const defaults = {
  slaHours: { CRITICAL: 8, HIGH: 24, MEDIUM: 48, LOW: 72 },
  maxActiveRequestsPerUser: 1, autoCloseAfterDays: 7, archiveAfterDays: 30, escalationCheckMinutes: 5,
  updatedBy: null, updatedAt: new Date(), version: 0,
};
result(db.workflow_config.updateOne({ _id: "WORKFLOW" }, { $setOnInsert: defaults }, { upsert: true })); // upserted
result(db.workflow_config.updateOne({ _id: "WORKFLOW" }, { $setOnInsert: defaults }, { upsert: true })); // matched, nothing changed
// Stage 4 runs this at startup so the app always has a config document.

// -----------------------------------------------------------------------------
h("3.7 findOneAndUpdate: get the document back, before or after the change");
const before = db.workflow_config.findOneAndUpdate(
  { _id: "WORKFLOW" }, { $set: { "slaHours.CRITICAL": 6 }, $inc: { version: 1 } }, { returnDocument: "before" }
);
const after = db.workflow_config.findOne({ _id: "WORKFLOW" });
print(`  CRITICAL SLA: before=${before.slaHours.CRITICAL}h after=${after.slaHours.CRITICAL}h`);
// The before/after pair is exactly what the CONFIG_UPDATED audit entry stores in `details`.
db.workflow_config.updateOne({ _id: "WORKFLOW" }, { $set: { "slaHours.CRITICAL": 8 } }); // put it back

// -----------------------------------------------------------------------------
h("3.8 Updating array elements: $ (first match) and $[name] with arrayFilters");
// Scratch collection: our history is append-only, so we practise on a cart instead.
db.demo_carts.drop();
db.demo_carts.insertOne({ _id: "cart-1", items: [{ sku: "PEN", qty: 2 }, { sku: "PAD", qty: 1 }, { sku: "INK", qty: 5 }] });
db.demo_carts.updateOne({ _id: "cart-1", "items.sku": "PAD" }, { $inc: { "items.$.qty": 3 } });           // first matching element
db.demo_carts.updateOne({ _id: "cart-1" }, { $set: { "items.$[big].bulk": true } }, { arrayFilters: [{ "big.qty": { $gte: 4 } }] }); // all matching
db.demo_carts.updateOne({ _id: "cart-1" }, { $pull: { items: { sku: "PEN" } } });                         // remove matching
db.demo_carts.updateOne({ _id: "cart-1" }, { $addToSet: { tags: "office" } });                            // add if absent
db.demo_carts.updateOne({ _id: "cart-1" }, { $addToSet: { tags: "office" } });                            // no duplicate
printjson(db.demo_carts.findOne());
db.demo_carts.drop();

// -----------------------------------------------------------------------------
h("3.9 replaceOne replaces the WHOLE document (careful)");
db.demo_carts.insertOne({ _id: "cart-2", owner: "asha", items: [{ sku: "PEN", qty: 1 }] });
db.demo_carts.replaceOne({ _id: "cart-2" }, { items: [] }); // owner is gone now
printjson(db.demo_carts.findOne({ _id: "cart-2" }));
db.demo_carts.drop();
// Spring Data's repository.save() does a full replace too. For partial changes use
// MongoTemplate.updateFirst with Update.set(...) (Stage 4).

print("\nNext: mongosh scripts/04-delete.js");
