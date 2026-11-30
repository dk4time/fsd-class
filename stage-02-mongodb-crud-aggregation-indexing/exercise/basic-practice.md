# Stage 2 · Basic Practice: CRUD, Aggregation, Indexes, Transactions

Short exercises on the approval-workflow sample data, one topic at a time. Do these **before** [practice.md](practice.md), which has longer, harder exercises on the same data.

- Syntax help: [docs/00-crud-basics.md](../docs/00-crud-basics.md) (CRUD), [02](../docs/02-aggregation-guide.md) (aggregation), [03](../docs/03-indexing-and-explain.md) (indexes), [04](../docs/04-transactions-optional.md) (transactions). Each part below also starts with a short syntax reminder.
- Run the answers in **mongosh** (`use approval_workflow`) or the **`>_ MONGOSH`** panel in Compass.
- Try each question first, then open **Answer** to check. Every answer was run on the sample data, and its result is shown.
- Keep a chain like `.sort(...).limit(...)` on the **same line** as `find(...)` when you paste.

## Setup (before each part)

The data is the JSON in this stage's **`data/`** folder. From the `stage-02-mongodb-crud-aggregation-indexing` folder:

```bash
mongosh scripts/00-reset-data.js
```

**Result:** 7 users, 13 requests, 61 audit_logs, 1 workflow_config, 1 counters. Run it again **before each part** (A, B, C, D) so your results match the ones shown. (Compass only? Import the five `data/*.json` files into the `approval_workflow` database: see docs/00, section 2.)

| Name | Role | `_id` |
|---|---|---|
| Priya Sharma | ADMIN | `ObjectId("6744b0a1f1a2b3c4d5e6f001")` |
| Ravi Kumar | REVIEWER | `ObjectId("6744b0a1f1a2b3c4d5e6f002")` |
| Meena Iyer | REVIEWER | `ObjectId("6744b0a1f1a2b3c4d5e6f003")` |
| Asha Nair | USER | `ObjectId("6744b0a1f1a2b3c4d5e6f004")` |
| Karthik Raj | USER | `ObjectId("6744b0a1f1a2b3c4d5e6f005")` |
| Divya Menon | USER | `ObjectId("6744b0a1f1a2b3c4d5e6f006")` |
| Suresh Babu | USER (inactive) | `ObjectId("6744b0a1f1a2b3c4d5e6f007")` |

| Request | Owner | Category | Priority | Status | Reviewer |
|---|---|---|---|---|---|
| 000001 | Asha | IT | MEDIUM | CLOSED (archived) | Ravi |
| 000002 | Asha | HR | LOW | REJECTED | Meena |
| 000003 | Asha | IT | MEDIUM | PENDING | Ravi |
| 000004 | Asha | PROCUREMENT | LOW | DRAFT | — |
| 000005 | Karthik | IT | CRITICAL | ESCALATED | Meena |
| 000006 | Karthik | GENERAL | MEDIUM | APPROVED | Meena |
| 000007 | Karthik | PROCUREMENT | LOW | DRAFT (deleted) | — |
| 000008 | Divya | FINANCE | HIGH | CLOSED | Ravi |
| 000009 | Divya | HR | HIGH | PENDING | Meena |
| 000010 | Divya | FINANCE | MEDIUM | DRAFT | — |
| 000011 | Suresh | FINANCE | LOW | CLOSED | Ravi |
| 000012 | Asha | GENERAL | HIGH | CLOSED | Meena |
| 000013 | Karthik | IT | LOW | REJECTED | Ravi |

---

## Part A · CRUD

**Syntax reminder**

```text
insertOne(doc)              insertMany([doc, doc])
find(filter, projection).sort({ f: 1 }).skip(n).limit(n)        countDocuments(filter)
updateOne(filter, { $set: {...}, $inc: {...}, $push: {...} })   updateMany(...)   { upsert: true }
deleteOne(filter)           deleteMany(filter)
operators: $eq $ne $gt $gte $lt $lte $in $nin · $and $or $not · $exists · $all $size $elemMatch · $regex
```

Reset, then do A1–A12 **in order** (some answers build on the one before).

**A1.** Karthik creates a DRAFT: `REQ-2026-000014`, "Ergonomic keyboard", category HR, priority LOW, not deleted, version 0, created now. Insert it, then read it back by its request number.
<details><summary>Answer</summary>

```js
db.requests.insertOne({
  requestNo: "REQ-2026-000014", title: "Ergonomic keyboard", category: "HR", priority: "LOW", status: "DRAFT",
  createdBy: { userId: ObjectId("6744b0a1f1a2b3c4d5e6f005"), name: "Karthik Raj" },
  deleted: false, archived: false, createdAt: new Date(), updatedAt: new Date(), version: 0
})
db.requests.findOne({ requestNo: "REQ-2026-000014" }, { _id: 0, requestNo: 1, title: 1, status: 1, "createdBy.name": 1 })
```
**Result:** `{ acknowledged: true, insertedId: ObjectId('...') }`, then `{ requestNo: 'REQ-2026-000014', title: 'Ergonomic keyboard', status: 'DRAFT', createdBy: { name: 'Karthik Raj' } }`.
</details>

**A2.** Add two users in one call: Nisha Pillai (`nisha.reviewer@approvalflow.test`, REVIEWER) and Rahul Verma (`rahul@approvalflow.test`, USER). Both active, `activeRequestCount: 0`. How many users are there now?
<details><summary>Answer</summary>

```js
db.users.insertMany([
  { name: "Nisha Pillai", email: "nisha.reviewer@approvalflow.test", role: "REVIEWER", active: true, activeRequestCount: 0, createdAt: new Date() },
  { name: "Rahul Verma",  email: "rahul@approvalflow.test",          role: "USER",     active: true, activeRequestCount: 0, createdAt: new Date() }
])
db.users.countDocuments()
```
**Result:** two new `insertedIds`, then `9`.
</details>

**A3.** Requests **submitted** in October 2026: request number and submission date, oldest first.
<details><summary>Answer</summary>

```js
db.requests.find({ submittedAt: { $gte: ISODate("2026-10-01"), $lt: ISODate("2026-11-01") } }, { _id: 0, requestNo: 1, submittedAt: 1 }).sort({ submittedAt: 1 })
```
**Result:** 000001 (Oct 5), 000011 (Oct 8), 000002 (Oct 20), 000013 (Oct 25).
</details>

**A4.** HIGH or CRITICAL requests that are **not** CLOSED.
<details><summary>Answer</summary>

```js
db.requests.find({ priority: { $in: ["HIGH", "CRITICAL"] }, status: { $ne: "CLOSED" } }, { _id: 0, requestNo: 1, priority: 1, status: 1 })
```
**Result:** 000005 CRITICAL ESCALATED, 000009 HIGH PENDING. (000008 and 000012 are HIGH but CLOSED.)
</details>

**A5.** Asha's requests (by her user id) that have left DRAFT: titles only.
<details><summary>Answer</summary>

```js
db.requests.find({ "createdBy.userId": ObjectId("6744b0a1f1a2b3c4d5e6f004"), status: { $ne: "DRAFT" } }, { _id: 0, title: 1 })
```
**Result:** "Annual licence renewal for design tools", "Conference travel to Bengaluru", "New laptop for data team", "Access card for new joiner". (Her DRAFT 000004 is left out.)
</details>

**A6.** Page 2 of the users list sorted by email, 4 per page. Name and email only, no `_id`.
<details><summary>Answer</summary>

```js
db.users.find({}, { _id: 0, name: 1, email: 1 }).sort({ email: 1 }).skip(4).limit(4)
```
**Result:** Meena Iyer, Nisha Pillai, Rahul Verma, Ravi Kumar. (Page 1 is admin@, asha@, divya@, karthik@. Nisha and Rahul are the users from A2.)
</details>

**A7.** Asha moves her DRAFT 000004 to category GENERAL. Write it as a **guarded update**: only her own request, only a DRAFT, only if not deleted; add 1 to `version` and set `updatedAt` from the server. Then run the same update on Karthik's **deleted** draft 000007 (with his id). Compare `matchedCount`.
<details><summary>Answer</summary>

```js
db.requests.updateOne(
  { requestNo: "REQ-2026-000004", "createdBy.userId": ObjectId("6744b0a1f1a2b3c4d5e6f004"), status: "DRAFT", deleted: false },
  { $set: { category: "GENERAL" }, $inc: { version: 1 }, $currentDate: { updatedAt: true } }
)
db.requests.updateOne(
  { requestNo: "REQ-2026-000007", "createdBy.userId": ObjectId("6744b0a1f1a2b3c4d5e6f005"), status: "DRAFT", deleted: false },
  { $set: { category: "GENERAL" }, $inc: { version: 1 }, $currentDate: { updatedAt: true } }
)
```
**Result:** first `matchedCount: 1, modifiedCount: 1`; second `matchedCount: 0`. 000007 is a DRAFT owned by Karthik, but it is **deleted**, so the `deleted: false` condition fails and nothing changes. The API would answer 404: a deleted request looks like it does not exist.
</details>

**A8.** Flag every request that breached its SLA with `needsReview: true`. How many changed?
<details><summary>Answer</summary>

```js
db.requests.updateMany({ "sla.breached": true }, { $set: { needsReview: true } })
```
**Result:** `matchedCount: 2, modifiedCount: 2` (000005 and 000008).
</details>

**A9.** The admin re-activates Suresh: set `active` to true, add 1 to `version`, and set `updatedAt` from the server, in one update. Read back `active` and `version`.
<details><summary>Answer</summary>

```js
db.users.updateOne({ email: "suresh@approvalflow.test" }, { $set: { active: true }, $inc: { version: 1 }, $currentDate: { updatedAt: true } })
db.users.findOne({ email: "suresh@approvalflow.test" }, { _id: 0, active: 1, version: 1 })
```
**Result:** `{ active: true, version: 2 }`.
</details>

**A10.** Tag every IT request with `it-budget` (never twice: run it twice). Then remove the tag again from the IT requests that are CLOSED.
<details><summary>Answer</summary>

```js
db.requests.updateMany({ category: "IT" }, { $addToSet: { tags: "it-budget" } })
db.requests.updateMany({ category: "IT" }, { $addToSet: { tags: "it-budget" } })
db.requests.updateMany({ category: "IT", status: "CLOSED" }, { $pull: { tags: "it-budget" } })
db.requests.find({ tags: "it-budget" }, { _id: 0, requestNo: 1 })
```
**Result:** first run `matchedCount: 4, modifiedCount: 4`; second run `modifiedCount: 0` (already tagged); the `$pull` changes 1 (000001, the only CLOSED IT request). Still tagged: 000003, 000005, 000013.
</details>

**A11.** Notification settings should live in `workflow_config` with `_id: "NOTIFICATIONS"` and `emailEnabled: true`. Write **one** command that creates the document if it is missing and only sets the flag if it exists. Run it twice.
<details><summary>Answer</summary>

```js
db.workflow_config.updateOne({ _id: "NOTIFICATIONS" }, { $set: { emailEnabled: true } }, { upsert: true })
db.workflow_config.updateOne({ _id: "NOTIFICATIONS" }, { $set: { emailEnabled: true } }, { upsert: true })
db.workflow_config.find({}, { _id: 1 })
```
**Result:** first run `insertedId: 'NOTIFICATIONS', upsertedCount: 1` (created); second run `matchedCount: 1, modifiedCount: 0` (already true). The collection now has `WORKFLOW` and `NOTIFICATIONS`.
</details>

**A12.** The yearly clean-up job permanently removes soft-deleted requests. Delete them, then count the requests left.
<details><summary>Answer</summary>

```js
db.requests.deleteMany({ deleted: true })
db.requests.countDocuments()
```
**Result:** `deletedCount: 1` (000007), then `13` (13 + 1 from A1 − 1).
</details>

---

## Part B · Aggregation

**Syntax reminder**

```text
db.coll.aggregate([ stage, stage, ... ])        each stage hands its output to the next
{ $match: filter }                              WHERE
{ $group: { _id: "$field", n: { $sum: 1 }, total: { $sum: "$x" }, avg: { $avg: "$x" }, first: { $min: "$x" }, last: { $max: "$x" } } }
{ $project: { _id: 0, name: 1, newField: { $size: "$array" } } }
{ $sort: { n: -1 } }   { $limit: 3 }   { $count: "name" }   { $unwind: "$arrayField" }
{ $lookup: { from: "other", localField: "a", foreignField: "b", as: "joined" } }
{ $cond: [condition, valueIfTrue, valueIfFalse] }   inside $sum to count only some documents
```

Reset first. These exercises change no data.

**B1.** How many users are there per role?
<details><summary>Answer</summary>

```js
db.users.aggregate([
  { $group: { _id: "$role", users: { $sum: 1 } } },
  { $sort: { _id: 1 } }
])
```
**Result:** ADMIN 1, REVIEWER 2, USER 4.
SQL: `SELECT role, COUNT(*) FROM users GROUP BY role`.
</details>

**B2.** Per category: total requests (not deleted) and how many are still **open** (PENDING or ESCALATED). Most requests first.
<details><summary>Answer</summary>

```js
db.requests.aggregate([
  { $match: { deleted: false } },
  { $group: {
      _id: "$category",
      total: { $sum: 1 },
      open: { $sum: { $cond: [{ $in: ["$status", ["PENDING", "ESCALATED"]] }, 1, 0] } } } },
  { $sort: { total: -1, _id: 1 } }
])
```
**Result:** 
```text
{ _id: 'IT',          total: 4, open: 2 }
{ _id: 'FINANCE',     total: 3, open: 0 }
{ _id: 'GENERAL',     total: 2, open: 0 }
{ _id: 'HR',          total: 2, open: 1 }
{ _id: 'PROCUREMENT', total: 1, open: 0 }
```
(PROCUREMENT has 1 because the deleted draft 000007 is filtered out.)
`$cond` inside `$sum` counts only the documents where the condition is true.
</details>

**B3.** Per priority: how many requests, and the first and last date one was created.
<details><summary>Answer</summary>

```js
db.requests.aggregate([
  { $group: { _id: "$priority", requests: { $sum: 1 }, first: { $min: "$createdAt" }, last: { $max: "$createdAt" } } },
  { $sort: { _id: 1 } }
])
```
**Result:** 
```text
{ _id: 'CRITICAL', requests: 1, first: 2026-11-26, last: 2026-11-26 }
{ _id: 'HIGH',     requests: 3, first: 2026-11-02, last: 2026-11-28 }
{ _id: 'LOW',      requests: 5, first: 2026-10-08, last: 2026-11-28 }
{ _id: 'MEDIUM',   requests: 4, first: 2026-10-05, last: 2026-11-29 }
```
(Dates shortened; the shell shows full `ISODate(...)` values.)
</details>

**B4.** In `audit_logs`, how many entries are there for each `entityType`?
<details><summary>Answer</summary>

```js
db.audit_logs.aggregate([
  { $group: { _id: "$entityType", entries: { $sum: 1 } } },
  { $sort: { entries: -1 } }
])
```
**Result:** REQUEST 41, USER 10, AUTH 9, CONFIG 1.
</details>

**B5.** Who performed the most workflow steps? Unwind `history` and count entries per person (name), top 3.
<details><summary>Answer</summary>

```js
db.requests.aggregate([
  { $unwind: "$history" },
  { $group: { _id: "$history.performedBy.name", steps: { $sum: 1 } } },
  { $sort: { steps: -1, _id: 1 } },
  { $limit: 3 }
])
```
**Result:** Asha Nair 9, Karthik Raj 7, Divya Menon 5. (The users create and submit requests, so they have the most steps.)
`$unwind` turns one request with 5 history entries into 5 documents. Run only the first stage to see it.
</details>

**B6.** Open DRAFTs (not deleted) with the **email** of their creator, which is stored in `users`, not in the request.
<details><summary>Answer</summary>

```js
db.requests.aggregate([
  { $match: { status: "DRAFT", deleted: false } },
  { $lookup: { from: "users", localField: "createdBy.userId", foreignField: "_id", as: "creator" } },
  { $unwind: "$creator" },
  { $project: { _id: 0, requestNo: 1, title: 1, creatorEmail: "$creator.email" } }
])
```
**Result:** 000004 "Ergonomic chairs for support desk" → asha@approvalflow.test; 000010 "Training budget for cloud certification" → divya@approvalflow.test.
`$lookup` returns an **array** (`creator: [ {...} ]`); `$unwind` turns it into one object so `$creator.email` works.
</details>

**B7.** Per reviewer: how many of their requests were approved and how many rejected (use `decision.outcome`).
<details><summary>Answer</summary>

```js
db.requests.aggregate([
  { $match: { "decision.outcome": { $exists: true } } },
  { $group: {
      _id: "$assignedReviewer.name",
      approved: { $sum: { $cond: [{ $eq: ["$decision.outcome", "APPROVED"] }, 1, 0] } },
      rejected: { $sum: { $cond: [{ $eq: ["$decision.outcome", "REJECTED"] }, 1, 0] } } } },
  { $sort: { _id: 1 } }
])
```
**Result:** Meena Iyer: approved 2, rejected 1. Ravi Kumar: approved 2, rejected 2. (000008 is counted under Ravi as its assigned reviewer, although Priya made the decision.)
</details>

**B8.** Audit entries per month (`2026-10`, `2026-11`, ...), oldest first.
<details><summary>Answer</summary>

```js
db.audit_logs.aggregate([
  { $group: { _id: { $dateToString: { date: "$at", format: "%Y-%m" } }, entries: { $sum: 1 } } },
  { $sort: { _id: 1 } }
])
```
**Result:** `2026-10` → 26, `2026-11` → 35.
</details>

**B9.** How many requests have **more than 3** history entries? Use `$count`.
<details><summary>Answer</summary>

```js
db.requests.aggregate([
  { $match: { $expr: { $gt: [{ $size: "$history" }, 3] } } },
  { $count: "longHistories" }
])
```
**Result:** `{ longHistories: 4 }` (000001 and 000008 with 5 entries, 000011 and 000012 with 4).
`$expr` lets a filter use an expression (here the array's size) instead of a stored value.
</details>

---

## Part C · Indexes

**Syntax reminder**

```text
db.coll.createIndex({ field: 1 })                     single field (1 = ascending, -1 = descending)
db.coll.createIndex({ a: 1, b: -1 })                  compound: order matters (Equality, Sort, Range)
db.coll.createIndex({ f: 1 }, { unique: true })       no two documents with the same value
db.coll.createIndex({ at: 1 }, { expireAfterSeconds: 0 })    TTL: delete documents when "at" is reached
db.coll.createIndex({ title: "text" })                keyword search with $text
db.coll.getIndexes()     db.coll.dropIndex("status_1")
db.coll.find(...).explain("executionStats")           how MongoDB ran the query
```

Reset first (it drops the collections, so it also removes any indexes you made). Then paste this helper once; it prints the important parts of `explain()` on one line:

```js
const planOf = (e) => { const out = []; const walk = (n) => { if (!n || typeof n !== "object") return; if (n.stage) out.push(n.indexName ? n.stage + "(" + n.indexName + ")" : n.stage); [n.queryPlan, n.inputStage].forEach(walk); (n.inputStages || []).forEach(walk); }; walk(e.queryPlanner.winningPlan); const s = e.executionStats; return { plan: out.join(" <- "), returned: s.nReturned, keysExamined: s.totalKeysExamined, docsExamined: s.totalDocsExamined }; };
```

How to read it: `COLLSCAN` = read every document (no index used). `IXSCAN` = used an index. `SORT` = sorted in memory. Good queries have `docsExamined` close to `returned`.

Do C1–C7 **in order**.

**C1.** Find the PENDING requests and look at the plan **before** any index exists.
<details><summary>Answer</summary>

```js
planOf(db.requests.find({ status: "PENDING" }).explain("executionStats"))
```
**Result:** `{ plan: 'COLLSCAN', returned: 2, keysExamined: 0, docsExamined: 13 }`
All 13 documents were read to return 2.
</details>

**C2.** Create an index on `status` and run the same query again.
<details><summary>Answer</summary>

```js
db.requests.createIndex({ status: 1 })
planOf(db.requests.find({ status: "PENDING" }).explain("executionStats"))
```
**Result:** `status_1` (the name MongoDB chose), then `{ plan: 'FETCH <- IXSCAN(status_1)', returned: 2, keysExamined: 2, docsExamined: 2 }`: only the 2 matching documents were read.
</details>

**C3.** Make sure two users can never have the same email (rule BR-13). Prove it by inserting a second account for `asha@approvalflow.test`.
<details><summary>Answer</summary>

```js
db.users.createIndex({ email: 1 }, { unique: true })
db.users.insertOne({ name: "Asha Again", email: "asha@approvalflow.test", role: "USER", active: true })
```
**Result:** `email_1`, then `MongoServerError: E11000 duplicate key error ... index: email_1 dup key: { email: "asha@approvalflow.test" }`. The database refuses it, whatever the application code does.
</details>

**C4.** Ravi's work list shows his requests, newest first. Run the query, create the right compound index, and run it again. What disappears from the plan?
<details><summary>Answer</summary>

```js
planOf(db.requests.find({ "assignedReviewer.userId": ObjectId("6744b0a1f1a2b3c4d5e6f002") }).sort({ createdAt: -1 }).explain("executionStats"))
db.requests.createIndex({ "assignedReviewer.userId": 1, createdAt: -1 })
planOf(db.requests.find({ "assignedReviewer.userId": ObjectId("6744b0a1f1a2b3c4d5e6f002") }).sort({ createdAt: -1 }).explain("executionStats"))
```
**Result:** before: `{ plan: 'SORT <- COLLSCAN', returned: 5, keysExamined: 0, docsExamined: 13 }`. After: `{ plan: 'FETCH <- IXSCAN(assignedReviewer.userId_1_createdAt_-1)', returned: 5, keysExamined: 5, docsExamined: 5 }`.
The **SORT** stage is gone: the index keeps each reviewer's requests already ordered by `createdAt` descending. Rule: equality field first (`assignedReviewer.userId`), then the sort field.
</details>

**C5.** List the indexes on `requests`. Does the compound index from C4 help a query on `assignedReviewer.userId` **alone**? And a query on `createdAt` alone? Then drop `status_1`.
<details><summary>Answer</summary>

```js
db.requests.getIndexes().map(i => i.name)
planOf(db.requests.find({ "assignedReviewer.userId": ObjectId("6744b0a1f1a2b3c4d5e6f003") }).explain("executionStats"))
planOf(db.requests.find({ createdAt: { $gte: ISODate("2026-11-01") } }).explain("executionStats"))
db.requests.dropIndex("status_1")
```
**Result:** `[ '_id_', 'status_1', 'assignedReviewer.userId_1_createdAt_-1' ]`; then for Meena's requests: `{ plan: 'FETCH <- IXSCAN(assignedReviewer.userId_1_createdAt_-1)', returned: 5, ... }` (yes, it helps); then for `createdAt` alone: `{ plan: 'COLLSCAN', returned: 9, docsExamined: 13 }` (no: `createdAt` is not the first field); then `{ nIndexesWas: 3, ok: 1 }`.
The **prefix rule**: an index on `{ a, b }` serves queries on `a`, and on `a` + `b`, but not on `b` alone.
</details>

**C6.** Logged-out tokens (`revoked_tokens`) must delete themselves when they expire. Create the TTL index, insert one token that expired a minute ago and one that expires in an hour, and check.
<details><summary>Answer</summary>

```js
db.revoked_tokens.createIndex({ expiresAt: 1 }, { expireAfterSeconds: 0 })
db.revoked_tokens.insertMany([
  { jti: "old-token", userId: ObjectId("6744b0a1f1a2b3c4d5e6f004"), revokedAt: new Date(), expiresAt: new Date(Date.now() - 60 * 1000) },
  { jti: "new-token", userId: ObjectId("6744b0a1f1a2b3c4d5e6f004"), revokedAt: new Date(), expiresAt: new Date(Date.now() + 3600 * 1000) }
])
db.revoked_tokens.find({}, { _id: 0, jti: 1 })
```
**Result:** `expiresAt_1`, the insert, then both tokens. Wait about a minute (the database checks once a minute) and run the last line again: only `new-token` is left. `expireAfterSeconds: 0` means "delete at the time stored in `expiresAt`".
</details>

**C7.** A search box for requests: create a text index on `title` and `description`, and search for "cloud".
<details><summary>Answer</summary>

```js
db.requests.createIndex({ title: "text", description: "text" })
db.requests.find({ $text: { $search: "cloud" } }, { _id: 0, requestNo: 1, title: 1 })
```
**Result:** `title_text_description_text`, then 000008 "Vendor payment for cloud credits", 000010 "Training budget for cloud certification".
A text index matches **whole words**, ignoring case and simple plurals ("credits" also finds "credit"). For "contains these letters" use `$regex`, which cannot use an index well.
</details>

---

## Part D · Transactions

**Syntax reminder**

```text
const session = db.getMongo().startSession()
session.withTransaction(() => {
  const coll = session.getDatabase("approval_workflow").coll    // use the SESSION's collections inside
  ... writes ...
  if (problem) throw new Error("WHY")                            // throwing undoes every write in the block
})
session.endSession()
```

A transaction needs a **replica set** (MongoDB Atlas always has one). Check with `rs.status().ok`: it must print `1`. If you get an error, see [docs/04](../docs/04-transactions-optional.md) to start a one-node replica set.

Reset first. Then paste this function once. A reviewer approves a request, and the audit log must record it: **both writes or neither**.

```js
function approveRequest(requestNo, reviewerId, reviewerName) {
  const session = db.getMongo().startSession();
  try {
    session.withTransaction(() => {
      const requests = session.getDatabase("approval_workflow").requests;
      const audit = session.getDatabase("approval_workflow").audit_logs;

      // write 1: the audit entry
      audit.insertOne({ action: "REQUEST_APPROVED", actor: { userId: reviewerId, role: "REVIEWER" },
                        entityType: "REQUEST", entityId: requestNo, details: { by: reviewerName }, at: new Date() });

      // write 2: the guarded status change (only PENDING, only the assigned reviewer)
      const r = requests.updateOne(
        { requestNo, status: "PENDING", "assignedReviewer.userId": reviewerId },
        { $set: { status: "APPROVED", decision: { outcome: "APPROVED", by: { userId: reviewerId, name: reviewerName, role: "REVIEWER" }, at: new Date() } },
          $push: { history: { action: "APPROVED", fromStatus: "PENDING", toStatus: "APPROVED",
                              performedBy: { userId: reviewerId, name: reviewerName, role: "REVIEWER" }, at: new Date() } },
          $inc: { version: 1 } });
      if (r.modifiedCount === 0) throw new Error("NOT_ALLOWED");
    });
    return "APPROVED " + requestNo;
  } catch (e) {
    return "REFUSED: " + e.message;
  } finally {
    session.endSession();
  }
}
```

**D1.** Ravi approves REQ-2026-000003 (assigned to him). Check the request and count the `REQUEST_APPROVED` audit entries.
<details><summary>Answer</summary>

```js
db.audit_logs.countDocuments({ action: "REQUEST_APPROVED" })
approveRequest("REQ-2026-000003", ObjectId("6744b0a1f1a2b3c4d5e6f002"), "Ravi Kumar")
db.requests.findOne({ requestNo: "REQ-2026-000003" }, { _id: 0, status: 1, "decision.by.name": 1 })
db.audit_logs.countDocuments({ action: "REQUEST_APPROVED" })
```
**Result:** `4`, `APPROVED REQ-2026-000003`, `{ status: 'APPROVED', decision: { by: { name: 'Ravi Kumar' } } }`, `5`: the request and the audit log changed together.
</details>

**D2.** Ravi now tries to approve REQ-2026-000009, which is assigned to **Meena**. The audit entry is written **before** the check fails. Is it still there afterwards?
<details><summary>Answer</summary>

```js
approveRequest("REQ-2026-000009", ObjectId("6744b0a1f1a2b3c4d5e6f002"), "Ravi Kumar")
db.requests.findOne({ requestNo: "REQ-2026-000009" }, { _id: 0, status: 1 })
db.audit_logs.countDocuments({ action: "REQUEST_APPROVED", entityId: "REQ-2026-000009" })
```
**Result:** `REFUSED: NOT_ALLOWED`, `{ status: 'PENDING' }`, and `0`: no audit entry for 000009.
The `throw` rolled back the whole transaction, including the audit entry from write 1. Without a transaction the audit log would claim an approval that never happened.
</details>

**D3.** Start a transaction **by hand**: close Karthik's APPROVED request 000006 and lower his `activeRequestCount` by 1. Read the status **inside** and **outside** the transaction, then **abort**. Did anything change?
<details><summary>Answer</summary>

```js
const s = db.getMongo().startSession()
s.startTransaction()
s.getDatabase("approval_workflow").requests.updateOne({ requestNo: "REQ-2026-000006" }, { $set: { status: "CLOSED" } })
s.getDatabase("approval_workflow").users.updateOne({ email: "karthik@approvalflow.test" }, { $inc: { activeRequestCount: -1 } })
s.getDatabase("approval_workflow").requests.findOne({ requestNo: "REQ-2026-000006" }).status
db.requests.findOne({ requestNo: "REQ-2026-000006" }).status
s.abortTransaction()
s.endSession()
db.requests.findOne({ requestNo: "REQ-2026-000006" }).status
db.users.findOne({ email: "karthik@approvalflow.test" }).activeRequestCount
```
**Result:** inside: `CLOSED`; outside, before the abort: `APPROVED`; after the abort: `APPROVED` and Karthik's `activeRequestCount` is still `1`. Nothing changed.
Inside the transaction you see your own changes; outside, nobody sees them until a commit. `abortTransaction()` throws them away; `commitTransaction()` would have made both visible at once.
</details>

**D4.** (Discussion) Could `approveRequest` work **without** a transaction? In which order would you do the two writes, and what would you do if the second one failed?
<details><summary>Answer</summary>

Yes, with care: do the **guarded update first**. If it matches nothing, stop: nothing was written. If it succeeds, insert the audit entry. If that insert fails, either retry it or undo the status change with a second update (a *compensating* update). This is how the project's SUBMIT works without a transaction (docs/04 and script 05). A transaction is simpler to reason about, but needs a replica set.
</details>
