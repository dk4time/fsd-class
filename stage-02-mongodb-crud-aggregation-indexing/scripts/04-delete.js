// =============================================================================
// Stage 2 · 04 · DELETE: soft delete (what this project uses) vs hard delete
// Run after a reset:  mongosh scripts/00-reset-data.js && mongosh scripts/04-delete.js
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (title) => print(`\n=== ${title} ===`);
const result = (r) => print(`  matched=${r.matchedCount ?? "-"} modified=${r.modifiedCount ?? "-"} deleted=${r.deletedCount ?? "-"}`);

const divya = db.users.findOne({ email: "divya@approvalflow.test" });

// -----------------------------------------------------------------------------
h("4.1 Soft delete a DRAFT (FR-REQ-05): it is an UPDATE, not a delete");
const now = new Date();
let r = db.requests.updateOne(
  { requestNo: "REQ-2026-000010", status: "DRAFT", deleted: false, "createdBy.userId": divya._id },
  { $set: { deleted: true, deletedAt: now, updatedAt: now }, $inc: { version: 1 } }
);
result(r);
db.audit_logs.insertOne({
  action: "REQUEST_DELETED",
  actor: { userId: divya._id, email: divya.email, role: divya.role },
  entityType: "REQUEST", entityId: "REQ-2026-000010", details: { requestNo: "REQ-2026-000010" }, at: now,
});

// -----------------------------------------------------------------------------
h("4.2 Lists must now hide it: every list query includes deleted: false");
print(`  all documents:        ${db.requests.countDocuments()}`);
print(`  visible (not deleted): ${db.requests.countDocuments({ deleted: false })}`);
print(`  Divya's visible:       ${db.requests.countDocuments({ "createdBy.userId": divya._id, deleted: false })}`);

// -----------------------------------------------------------------------------
h("4.3 Soft delete of a PENDING request is blocked by the filter");
result(
  db.requests.updateOne(
    { requestNo: "REQ-2026-000009", status: "DRAFT", deleted: false, "createdBy.userId": divya._id },
    { $set: { deleted: true, deletedAt: now } }
  )
); // matched=0 -> 409 NOT_EDITABLE

// -----------------------------------------------------------------------------
h("4.4 Hard delete: deleteOne, deleteMany, findOneAndDelete (scratch collection)");
db.demo_sessions.drop();
db.demo_sessions.insertMany([
  { _id: 1, user: "asha", expired: true },
  { _id: 2, user: "asha", expired: true },
  { _id: 3, user: "ravi", expired: false },
  { _id: 4, user: "meena", expired: true },
]);
result(db.demo_sessions.deleteOne({ user: "asha" }));     // removes only the FIRST match
result(db.demo_sessions.deleteMany({ expired: true }));   // removes all matches
printjson(db.demo_sessions.findOneAndDelete({ _id: 3 })); // returns what it removed
print(`  left: ${db.demo_sessions.countDocuments()}`);

// -----------------------------------------------------------------------------
h("4.5 deleteMany({}) vs drop()");
db.demo_sessions.insertOne({ _id: 9 });
db.demo_sessions.createIndex({ user: 1 });
db.demo_sessions.deleteMany({});
print(`  after deleteMany({}): ${db.demo_sessions.countDocuments()} docs, ${db.demo_sessions.getIndexes().length} indexes kept`);
db.demo_sessions.drop();
print(`  after drop(): collection exists? ${db.getCollectionNames().includes("demo_sessions")}`);

// -----------------------------------------------------------------------------
// 4.6 What we NEVER delete
//   requests    -> soft delete (DRAFT) or archive (CLOSED). History must survive.
//   audit_logs  -> never edited, never deleted (BR-10). The app's repository has no
//                  delete method, and Stage 7 shows a database user without the
//                  update/remove privileges on this collection.
//   users       -> deactivate (active: false) instead of deleting, so old requests
//                  and audit entries still point to a real user.
// The only collection where hard delete is normal is revoked_tokens, and the TTL
// index does it for us (script 07).

print("\nNext: mongosh scripts/05-atomic-patterns.js");
