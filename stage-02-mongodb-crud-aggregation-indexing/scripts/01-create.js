// =============================================================================
// Stage 2 · 01 · CREATE: insertOne, insertMany, ordered vs unordered, ObjectId
// Run after a reset:  mongosh scripts/00-reset-data.js && mongosh scripts/01-create.js
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (title) => print(`\n=== ${title} ===`);

// -----------------------------------------------------------------------------
h("1.1 Next request number from the counters collection (atomic $inc)");
// MongoDB has no auto-increment. One document per year holds the last number.
// findOneAndUpdate is atomic: two clients can never get the same number.
const counter = db.counters.findOneAndUpdate(
  { _id: "requestNo-2026" },
  { $inc: { seq: 1 } },
  { upsert: true, returnDocument: "after" }
);
const requestNo = "REQ-2026-" + String(counter.seq).padStart(6, "0");
print(`Generated ${requestNo}`);

// -----------------------------------------------------------------------------
h("1.2 insertOne: a new DRAFT request (FR-REQ-01)");
// Every value the server owns is set here, never taken from the client:
// status, createdBy, dates, version, history (BR-12).
const asha = db.users.findOne({ email: "asha@approvalflow.test" });
const now = new Date(); // server time

const newRequest = {
  requestNo,
  title: "Projector for training room",
  description: "Ceiling projector for the 30-seat training room on floor 3.",
  category: "GENERAL",
  priority: "LOW",
  status: "DRAFT",
  createdBy: { userId: asha._id, name: asha.name },
  assignedReviewer: null,
  submittedAt: null,
  sla: null,
  escalatedAt: null,
  decision: null,
  closedAt: null,
  archived: false,
  archivedAt: null,
  deleted: false,
  deletedAt: null,
  history: [
    {
      action: "CREATED",
      fromStatus: null,
      toStatus: "DRAFT",
      performedBy: { userId: asha._id, name: asha.name, role: asha.role },
      remarks: null,
      at: now,
    },
  ],
  createdAt: now,
  updatedAt: now,
  version: 0,
};

const insertResult = db.requests.insertOne(newRequest);
printjson(insertResult); // { acknowledged: true, insertedId: ObjectId(...) }

// Every critical action also writes an audit entry (FR-AUD-01).
db.audit_logs.insertOne({
  action: "REQUEST_CREATED",
  actor: { userId: asha._id, email: asha.email, role: asha.role },
  entityType: "REQUEST",
  entityId: requestNo,
  details: { requestNo },
  at: now,
});
print(`requests now: ${db.requests.countDocuments()}, audit_logs now: ${db.audit_logs.countDocuments()}`);

// -----------------------------------------------------------------------------
h("1.3 ObjectId carries its creation time");
const id = insertResult.insertedId;
print(`${id} was created at ${id.getTimestamp().toISOString()}`);
// Do not rely on this for business logic: use createdAt. It is handy for debugging.

// -----------------------------------------------------------------------------
h("1.4 insertMany: register two new users");
// passwordHash is the BCrypt hash of Password@123 (same test password as the sample data).
const hash = db.users.findOne({}, { passwordHash: 1 }).passwordHash;
const many = db.users.insertMany([
  { name: "Lakshmi Rao", email: "lakshmi@approvalflow.test", passwordHash: hash, role: "USER",
    active: true, activeRequestCount: 0, lastLoginAt: null, createdAt: now, updatedAt: now, version: 0 },
  { name: "Imran Khan", email: "imran@approvalflow.test", passwordHash: hash, role: "USER",
    active: true, activeRequestCount: 0, lastLoginAt: null, createdAt: now, updatedAt: now, version: 0 },
]);
printjson(many.insertedIds);

// -----------------------------------------------------------------------------
h("1.5 Ordered vs unordered insertMany when one document fails");
// demo_inserts is a scratch collection. The second document reuses _id 2.
db.demo_inserts.drop();
const docs = [{ _id: 1 }, { _id: 2 }, { _id: 2 }, { _id: 3 }];

try {
  db.demo_inserts.insertMany(docs); // ordered: true is the default
} catch (e) {
  print(`ordered:   stopped at the duplicate. Inserted ${e.result.insertedCount} of 4 (code ${e.code})`);
}

db.demo_inserts.drop();
try {
  db.demo_inserts.insertMany(docs, { ordered: false });
} catch (e) {
  print(`unordered: skipped the duplicate.   Inserted ${e.result.insertedCount} of 4 (code ${e.code})`);
}
db.demo_inserts.drop();
// Code 11000 = duplicate key. Spring turns it into DuplicateKeyException (Stage 4).

print("\nNext: mongosh scripts/02-read.js");
