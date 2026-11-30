// =============================================================================
// Stage 2 · 07 · INDEXES: create the Stage 1 index plan and see what each type does
//   unique · compound · text · TTL · partial unique · hidden · usage stats
// Run after a reset:  mongosh scripts/00-reset-data.js && mongosh scripts/07-indexes.js
// Script 08 measures the performance difference with explain() on 50,000 documents.
// =============================================================================
db = db.getSiblingDB("approval_workflow");
const h = (title) => print(`\n=== ${title} ===`);

// -----------------------------------------------------------------------------
h("7.1 Create every index from the Stage 1 index plan (I-1 … I-13)");
// Name every index: the name appears in explain() output and in error messages.
db.users.createIndex({ email: 1 }, { unique: true, name: "uk_users_email" });                                       // I-1
db.users.createIndex({ role: 1, active: 1 }, { name: "ix_users_role_active" });                                     // I-2
db.requests.createIndex({ requestNo: 1 }, { unique: true, name: "uk_requests_requestNo" });                         // I-3
db.requests.createIndex({ "createdBy.userId": 1, status: 1, createdAt: -1 }, { name: "ix_requests_owner_status_created" });      // I-4
db.requests.createIndex({ "assignedReviewer.userId": 1, status: 1, "sla.dueAt": 1 }, { name: "ix_requests_reviewer_status_due" }); // I-5
db.requests.createIndex({ status: 1, "sla.dueAt": 1 }, { name: "ix_requests_status_due" });                         // I-6
db.requests.createIndex({ status: 1, priority: 1, createdAt: -1 }, { name: "ix_requests_status_priority_created" }); // I-7
db.requests.createIndex(
  { title: "text", description: "text" },
  { name: "tx_requests_title_description", weights: { title: 3, description: 1 }, default_language: "english" }
);                                                                                                                   // I-8
db.audit_logs.createIndex({ at: -1 }, { name: "ix_audit_at" });                                                     // I-9
db.audit_logs.createIndex({ entityType: 1, entityId: 1, at: -1 }, { name: "ix_audit_entity_at" });                 // I-10
db.audit_logs.createIndex({ "actor.userId": 1, at: -1 }, { name: "ix_audit_actor_at" });                           // I-11
db.revoked_tokens.createIndex({ jti: 1 }, { unique: true, name: "uk_revoked_jti" });                                // I-12
db.revoked_tokens.createIndex({ expiresAt: 1 }, { expireAfterSeconds: 0, name: "ttl_revoked_expiresAt" });          // I-13

for (const c of ["users", "requests", "audit_logs", "revoked_tokens"]) {
  print(`  ${c.padEnd(15)} ${db.getCollection(c).getIndexes().map((i) => i.name).join(", ")}`);
}

// -----------------------------------------------------------------------------
h("7.2 Unique index: a second account with the same email is rejected (BR-13)");
const hash = db.users.findOne().passwordHash;
try {
  db.users.insertOne({ name: "Asha Duplicate", email: "asha@approvalflow.test", passwordHash: hash, role: "USER",
                       active: true, activeRequestCount: 0, createdAt: new Date(), updatedAt: new Date(), version: 0 });
} catch (e) {
  print(`  rejected: code ${e.code} (duplicate key) on ${JSON.stringify(e.keyValue ?? e.errInfo ?? "")}`);
}
// Always lowercase the email in the service BEFORE saving: the index compares exact bytes,
// so "Asha@approvalflow.test" would otherwise be accepted as a different account.

// -----------------------------------------------------------------------------
h("7.3 Text index: keyword search ranked by relevance (FR-REQ-03)");
db.requests
  .find({ $text: { $search: "laptop payment" } }, { _id: 0, requestNo: 1, title: 1, score: { $meta: "textScore" } })
  .sort({ score: { $meta: "textScore" } })
  .forEach((r) => print(`  ${r.score.toFixed(2)}  ${r.requestNo}  ${r.title}`));
// Text search matches word stems: "payments" finds "payment". A phrase needs quotes: "\"cloud credits\"".
print("  -- exact phrase:");
db.requests.find({ $text: { $search: '"cloud credits"' } }, { _id: 0, requestNo: 1, title: 1 }).forEach((r) => print(`  ${r.requestNo}  ${r.title}`));
// Limits: one text index per collection; no partial-word matches ("lap" does not find "laptop").
// For search-as-you-type on Atlas, use Atlas Search instead.

// -----------------------------------------------------------------------------
h("7.4 TTL index: expired revoked tokens disappear by themselves (FR-AUTH-04)");
const now = new Date();
db.revoked_tokens.insertMany([
  { jti: "demo-expired", userId: db.users.findOne({ role: "USER" })._id, revokedAt: now, expiresAt: new Date(now.getTime() - 1000) },
  { jti: "demo-valid",   userId: db.users.findOne({ role: "USER" })._id, revokedAt: now, expiresAt: new Date(now.getTime() + 3600 * 1000) },
]);
print(`  now: ${db.revoked_tokens.countDocuments()} tokens. The TTL monitor runs every 60 seconds.`);
print('  Wait a minute, then run:  db.revoked_tokens.find({}, {jti: 1, _id: 0})   -> only "demo-valid" is left');
// Never put a TTL index on audit_logs: it would delete audit entries (BR-10).

// -----------------------------------------------------------------------------
h("7.5 Partial unique index: 'only one active request per user' inside the database");
// Our project's limit is configurable, so it uses the counter (script 05). Many student
// assignments have a FIXED limit of one (FSD-05, FSD-27, FSD-29): this index is the answer.
// We practise on a copy so the real collection stays as designed.
db.requests_fixed_limit.drop();
db.requests.aggregate([{ $out: "requests_fixed_limit" }]);
db.requests_fixed_limit.createIndex(
  { "createdBy.userId": 1 },
  { unique: true, name: "uk_one_active_request_per_user",
    partialFilterExpression: { status: { $in: ["PENDING", "ESCALATED"] } } }
);
// Only documents matching the filter are in the index, so DRAFTs and CLOSED ones never clash.
try {
  // Asha already has REQ-2026-000003 PENDING. Submitting her DRAFT must fail.
  db.requests_fixed_limit.updateOne({ requestNo: "REQ-2026-000004" }, { $set: { status: "PENDING" } });
  print("  (unexpected) update succeeded");
} catch (e) {
  print(`  submit blocked by the database: code ${e.code} duplicate key`);
}
const ok = db.requests_fixed_limit.updateOne({ requestNo: "REQ-2026-000004" }, { $set: { title: "Edits to a DRAFT are fine" } });
print(`  editing the DRAFT is still allowed: modified=${ok.modifiedCount}`);
db.requests_fixed_limit.drop();

// -----------------------------------------------------------------------------
h("7.6 Compound unique index: one vote per user per poll (FSD-13 pattern)");
db.demo_votes.drop();
db.demo_votes.createIndex({ pollId: 1, userId: 1 }, { unique: true, name: "uk_vote_poll_user" });
db.demo_votes.insertOne({ pollId: "P1", userId: "asha", option: "A" });
db.demo_votes.insertOne({ pollId: "P2", userId: "asha", option: "B" }); // different poll: fine
try {
  db.demo_votes.insertOne({ pollId: "P1", userId: "asha", option: "C" });
} catch (e) {
  print(`  second vote on P1 rejected: code ${e.code}`);
}
db.demo_votes.drop();

// -----------------------------------------------------------------------------
h("7.7 Hide an index to test what happens without it (safer than dropping)");
db.requests.hideIndex("ix_requests_status_due");
const hidden = db.requests.getIndexes().find((i) => i.name === "ix_requests_status_due").hidden;
print(`  hidden: ${hidden}. Queries ignore it, but it is still maintained, so unhiding is instant.`);
db.requests.unhideIndex("ix_requests_status_due");

// -----------------------------------------------------------------------------
h("7.8 Which indexes are actually used? ($indexStats)");
db.requests.find({ "createdBy.userId": db.users.findOne({ email: "asha@approvalflow.test" })._id, status: "DRAFT" }).toArray();
db.requests.aggregate([{ $indexStats: {} }, { $project: { _id: 0, name: 1, ops: "$accesses.ops" } }, { $sort: { ops: -1 } }])
  .forEach((s) => print(`  ${String(s.ops).padStart(3)}  ${s.name}`));
// An index with 0 ops after weeks in production is a candidate to drop: it only slows writes.

print("\nNext: mongosh scripts/08-explain-performance.js");
