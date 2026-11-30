# Stage 2 · Exercise Answers (trainer copy: remove before sharing the folder)

The same answers as `TRAINER-SOLUTIONS.js`, written as **queries you paste one at a time** into mongosh or the Compass shell (`>_ MONGOSH`), so you can solve each exercise live in front of the class.

**Before you start:**

```bash
mongosh scripts/00-reset-data.js
```

Then in the shell:

```js
use approval_workflow
```

Part A and B change only what the exercise asks for (E6, E7). Part C needs `mongosh scripts/08-explain-performance.js` first.

**Sample ids** (from `data/users.json`):

| Name | Role | `_id` |
|---|---|---|
| Priya Sharma | ADMIN | `ObjectId("6744b0a1f1a2b3c4d5e6f001")` |
| Ravi Kumar | REVIEWER | `ObjectId("6744b0a1f1a2b3c4d5e6f002")` |
| Meena Iyer | REVIEWER | `ObjectId("6744b0a1f1a2b3c4d5e6f003")` |
| Asha Nair | USER | `ObjectId("6744b0a1f1a2b3c4d5e6f004")` |
| Karthik Raj | USER | `ObjectId("6744b0a1f1a2b3c4d5e6f005")` |
| Divya Menon | USER | `ObjectId("6744b0a1f1a2b3c4d5e6f006")` |
| Suresh Babu | USER (inactive) | `ObjectId("6744b0a1f1a2b3c4d5e6f007")` |

---

## Part A · CRUD

### E1 · Karthik's requests, newest first, only `requestNo` and `status`

**Step 1:** find Karthik's `_id` from his email.
```js
db.users.findOne({ email: "karthik@approvalflow.test" }, { _id: 1, name: 1 })
```
→ `{ _id: ObjectId('6744b0a1f1a2b3c4d5e6f005'), name: 'Karthik Raj' }`

**Step 2:** use it on the embedded `createdBy.userId`.
```js
db.requests.find(
  { "createdBy.userId": ObjectId("6744b0a1f1a2b3c4d5e6f005") },
  { _id: 0, requestNo: 1, status: 1 }
).sort({ createdAt: -1 })
```
**Compass** (`requests` → Documents): Filter `{ "createdBy.userId": ObjectId("6744b0a1f1a2b3c4d5e6f005") }` · Project `{ _id: 0, requestNo: 1, status: 1 }` · Sort `{ createdAt: -1 }`

**Expect:**
```
{ requestNo: 'REQ-2026-000005', status: 'ESCALATED' }
{ requestNo: 'REQ-2026-000007', status: 'DRAFT' }
{ requestNo: 'REQ-2026-000006', status: 'APPROVED' }
{ requestNo: 'REQ-2026-000013', status: 'REJECTED' }
```
**Talking point:** 000007 is a soft-deleted draft. Should "My requests" show it? Add `deleted: false` to the filter and it disappears.

---

### E2 · How many PENDING requests are assigned to Meena?

```js
db.requests.countDocuments({
  "assignedReviewer.userId": ObjectId("6744b0a1f1a2b3c4d5e6f003"),
  status: "PENDING"
})
```
**Expect:** `1` (REQ-2026-000009). Her ESCALATED 000005 is not PENDING.

---

### E3 · Requests whose decision was made by an ADMIN

```js
db.requests.find(
  { "decision.by.role": "ADMIN" },
  { _id: 0, requestNo: 1, "decision.reason": 1 }
)
```
**Compass:** Filter `{ "decision.by.role": "ADMIN" }` · Project `{ _id: 0, requestNo: 1, "decision.reason": 1 }`

**Expect:** 1 document:
```
{ requestNo: 'REQ-2026-000008', decision: { reason: 'Escalation override: payment is time critical' } }
```

---

### E4 · Escalated at some point **and** now CLOSED

`history.action` matches if **any** history entry has that action.
```js
db.requests.find(
  { "history.action": "ESCALATED", status: "CLOSED" },
  { _id: 0, requestNo: 1 }
)
```
**Expect:** `{ requestNo: 'REQ-2026-000008' }`

---

### E5 · Page 2 (size 4) of non-deleted requests, newest first, with `totalPages`

**Step 1:** total and number of pages.
```js
const total = db.requests.countDocuments({ deleted: false });
({ totalElements: total, totalPages: Math.ceil(total / 4) })
```
**Expect:** `{ totalElements: 12, totalPages: 3 }`

**Step 2:** page 2 = skip the first 4. `_id` breaks ties so no row appears on two pages.
```js
db.requests.find({ deleted: false }, { _id: 0, requestNo: 1, createdAt: 1 }).sort({ createdAt: -1, _id: -1 }).skip(4).limit(4)
```
**Compass:** Filter `{ deleted: false }` · Sort `{ createdAt: -1, _id: -1 }` · Skip `4` · Limit `4`

**Expect:** REQ-2026-000005, 000006, 000012, 000008.

---

### E6 · Guarded edit: DRAFT vs PENDING

The filter **is** the rule: Divya's own request, still DRAFT, not deleted.

**Step 1:** the DRAFT (`REQ-2026-000010`).
```js
db.requests.updateOne(
  { requestNo: "REQ-2026-000010", "createdBy.userId": ObjectId("6744b0a1f1a2b3c4d5e6f006"), status: "DRAFT", deleted: false },
  { $set: { title: "Cloud certification budget for three engineers" },
    $currentDate: { updatedAt: true },
    $inc: { version: 1 } }
)
```
**Expect:** `matchedCount: 1, modifiedCount: 1`

**Step 2:** the **same** update on her PENDING request (`REQ-2026-000009`).
```js
db.requests.updateOne(
  { requestNo: "REQ-2026-000009", "createdBy.userId": ObjectId("6744b0a1f1a2b3c4d5e6f006"), status: "DRAFT", deleted: false },
  { $set: { title: "Cloud certification budget for three engineers" },
    $currentDate: { updatedAt: true },
    $inc: { version: 1 } }
)
```
**Expect:** `matchedCount: 0, modifiedCount: 0`. The request exists and is hers, but it is not a DRAFT, so the API returns **409 NOT_EDITABLE**.

**Step 3 (check):**
```js
db.requests.find({ requestNo: { $in: ["REQ-2026-000009", "REQ-2026-000010"] } }, { _id: 0, requestNo: 1, title: 1, version: 1 })
```
**Expect:** 000010 has the new title and `version: 2`; 000009 is unchanged.

---

### E7 · ADMIN deactivates Karthik, with an audit entry

**Step 1:** deactivate and get the value **before** the change.
```js
db.users.findOneAndUpdate(
  { email: "karthik@approvalflow.test" },
  { $set: { active: false }, $currentDate: { updatedAt: true }, $inc: { version: 1 } },
  { returnDocument: "before", projection: { _id: 1, email: 1, active: 1 } }
)
```
**Expect:** `{ _id: ObjectId('6744b0a1f1a2b3c4d5e6f005'), email: 'karthik@approvalflow.test', active: true }`: the old value.

**Step 2:** write the audit entry with before/after. The actor is Priya (ADMIN).
```js
db.audit_logs.insertOne({
  action: "USER_STATUS_CHANGED",
  actor: { userId: ObjectId("6744b0a1f1a2b3c4d5e6f001"), email: "admin@approvalflow.test", role: "ADMIN" },
  entityType: "USER",
  entityId: "6744b0a1f1a2b3c4d5e6f005",
  details: { before: { active: true }, after: { active: false } },
  at: new Date()
})
```

**Step 3 (check):**
```js
db.users.findOne({ email: "karthik@approvalflow.test" }, { _id: 0, active: 1 })
db.audit_logs.find({ action: "USER_STATUS_CHANGED", entityId: "6744b0a1f1a2b3c4d5e6f005" }, { _id: 0, details: 1 })
```
**Expect:** `{ active: false }` and one audit entry with `before: { active: true }, after: { active: false }`.
**Talking point:** why `findOneAndUpdate` and not `findOne` + `updateOne`? Between the two calls, someone else could change the value, and the audit would record the wrong "before".

---

## Part B · Aggregation

**In Compass:** `requests` (or `users`, `audit_logs`) → **Aggregations** → **`</>` Text** → paste only the `[ ... ]` array.

### E8 · Per category: total, approved and rejected

```js
db.requests.aggregate([
  { $group: {
      _id: "$category",
      total:    { $sum: 1 },
      approved: { $sum: { $cond: [{ $eq: ["$decision.outcome", "APPROVED"] }, 1, 0] } },
      rejected: { $sum: { $cond: [{ $eq: ["$decision.outcome", "REJECTED"] }, 1, 0] } } } },
  { $sort: { total: -1, _id: 1 } },
  { $project: { _id: 0, category: "$_id", total: 1, approved: 1, rejected: 1 } }
])
```
**Expect:**
```
{ total: 4, approved: 1, rejected: 1, category: 'IT' }
{ total: 3, approved: 1, rejected: 1, category: 'FINANCE' }
{ total: 2, approved: 2, rejected: 0, category: 'GENERAL' }
{ total: 2, approved: 0, rejected: 1, category: 'HR' }
{ total: 2, approved: 0, rejected: 0, category: 'PROCUREMENT' }
```

---

### E9 · Per USER: total, real active count, stored counter

Start from `users` so a user with zero requests still appears.
```js
db.users.aggregate([
  { $match: { role: "USER" } },
  { $lookup: { from: "requests", localField: "_id", foreignField: "createdBy.userId", as: "reqs" } },
  { $project: {
      _id: 0, name: 1,
      total: { $size: "$reqs" },
      realActive: { $size: { $filter: { input: "$reqs", cond: { $in: ["$$this.status", ["PENDING", "ESCALATED"]] } } } },
      stored: "$activeRequestCount" } }
])
```
**Expect:**
```
{ name: 'Asha Nair',   total: 5, realActive: 1, stored: 1 }
{ name: 'Karthik Raj', total: 4, realActive: 1, stored: 1 }
{ name: 'Divya Menon', total: 3, realActive: 1, stored: 1 }
{ name: 'Suresh Babu', total: 1, realActive: 0, stored: 0 }
```
**Answer to "should they ever differ?":** never. A difference means some code path changed a status without updating the counter (or forgot the compensation step in script 05).

---

### E10 · Average hours from created to submitted, per priority

```js
db.requests.aggregate([
  { $match: { submittedAt: { $ne: null } } },
  { $group: { _id: "$priority", avgHours: { $avg: { $divide: [{ $subtract: ["$submittedAt", "$createdAt"] }, 3600000] } } } },
  { $project: { _id: 0, priority: "$_id", avgHours: { $round: ["$avgHours", 1] } } },
  { $sort: { priority: 1 } }
])
```
**Expect:**
```
{ priority: 'CRITICAL', avgHours: 0.2 }
{ priority: 'HIGH',     avgHours: 5.9 }
{ priority: 'LOW',      avgHours: 0.1 }
{ priority: 'MEDIUM',   avgHours: 8.4 }
```

---

### E11 · Top 3 users by audit actions in November 2026

```js
db.audit_logs.aggregate([
  { $match: { at: { $gte: ISODate("2026-11-01"), $lt: ISODate("2026-12-01") }, "actor.userId": { $ne: null } } },
  { $group: { _id: "$actor.email", actions: { $sum: 1 }, kinds: { $addToSet: "$action" } } },
  { $sort: { actions: -1, _id: 1 } },
  { $limit: 3 },
  { $project: { _id: 0, user: "$_id", actions: 1, kinds: { $sortArray: { input: "$kinds", sortBy: 1 } } } }
])
```
**Expect:**
```
{ actions: 8, user: 'asha@approvalflow.test',    kinds: [ 'LOGIN_SUCCESS', 'REQUEST_CREATED', 'REQUEST_SUBMITTED', 'REQUEST_UPDATED' ] }
{ actions: 7, user: 'divya@approvalflow.test',   kinds: [ 'LOGIN_SUCCESS', 'REQUEST_CREATED', 'REQUEST_SUBMITTED', 'REQUEST_UPDATED' ] }
{ actions: 7, user: 'karthik@approvalflow.test', kinds: [ 'LOGIN_SUCCESS', 'REQUEST_CREATED', 'REQUEST_DELETED', 'REQUEST_SUBMITTED' ] }
```
`actor.userId: { $ne: null }` leaves out SYSTEM entries. `_id: 1` in `$sort` breaks the 7–7 tie the same way every time.

---

### E12 · SLA breach % per priority, CRITICAL first

```js
db.requests.aggregate([
  { $match: { submittedAt: { $ne: null } } },
  { $group: { _id: "$priority", submitted: { $sum: 1 }, breached: { $sum: { $cond: ["$sla.breached", 1, 0] } } } },
  { $addFields: {
      rank: { $indexOfArray: [["CRITICAL", "HIGH", "MEDIUM", "LOW"], "$_id"] },
      breachPct: { $round: [{ $multiply: [{ $divide: ["$breached", "$submitted"] }, 100] }, 1] } } },
  { $sort: { rank: 1 } },
  { $project: { _id: 0, priority: "$_id", submitted: 1, breached: 1, breachPct: 1 } }
])
```
**Expect:**
```
{ submitted: 1, breached: 1, breachPct: 100,  priority: 'CRITICAL' }
{ submitted: 3, breached: 1, breachPct: 33.3, priority: 'HIGH' }
{ submitted: 3, breached: 0, breachPct: 0,    priority: 'MEDIUM' }
{ submitted: 3, breached: 0, breachPct: 0,    priority: 'LOW' }
```
**Talking point:** sorting on `_id` would give CRITICAL, HIGH, LOW, MEDIUM. `$indexOfArray` gives a business order.

---

## Part C · Indexing

Run `mongosh scripts/08-explain-performance.js` once (it fills `requests_perf` with 50,000 documents). Then paste this helper **once per shell session**; it prints one line instead of a page of JSON:
```js
const planOf = (e) => { const out = []; const walk = (n) => { if (!n || typeof n !== "object") return; if (n.stage) out.push(n.indexName ? n.stage + "(" + n.indexName + ")" : n.stage); [n.queryPlan, n.inputStage].forEach(walk); (n.inputStages || []).forEach(walk); }; walk(e.queryPlanner.winningPlan); const s = e.executionStats; return { plan: out.join(" <- "), returned: s.nReturned, keysExamined: s.totalKeysExamined, docsExamined: s.totalDocsExamined }; };
```
**In Compass:** `requests_perf` → Documents → type the Filter/Sort → **Explain** shows the same plan as a diagram.

### E13 · Best index for the ADMIN list

`status = PENDING` (Equality), `priority IN (HIGH, CRITICAL)` (an `$in` on a few values behaves like Equality), sort `createdAt` (Sort).

**Step 1:** start clean and see the problem.
```js
db.requests_perf.dropIndexes()
planOf(db.requests_perf.find({ status: "PENDING", priority: { $in: ["HIGH", "CRITICAL"] } }).sort({ createdAt: -1 }).limit(20).explain("executionStats"))
```
**Expect:** `plan: 'SORT <- COLLSCAN'`, `docsExamined: 50000`.

**Step 2:** create the E-E-S index and run again.
```js
db.requests_perf.createIndex({ status: 1, priority: 1, createdAt: -1 }, { name: "ix_status_priority_created" })
planOf(db.requests_perf.find({ status: "PENDING", priority: { $in: ["HIGH", "CRITICAL"] } }).sort({ createdAt: -1 }).limit(20).explain("executionStats"))
```
**Expect:** `plan: 'LIMIT <- FETCH <- SORT_MERGE <- IXSCAN(...) <- IXSCAN(...)'`, `returned: 20`, `docsExamined: 20`. `SORT_MERGE` merges two ranges that are each already sorted: it is **not** a blocking `SORT`.

---

### E14 · Make the reviewer query covered

**Step 1:** pick a reviewer id and run the query as given.
```js
const rev = db.requests_perf.findOne({ status: "PENDING" }).assignedReviewer.userId;
db.requests_perf.createIndex({ "assignedReviewer.userId": 1, status: 1, "sla.dueAt": 1 }, { name: "ix_reviewer_status_due" })
planOf(db.requests_perf.find({ "assignedReviewer.userId": rev, status: "PENDING" }, { requestNo: 1, "sla.dueAt": 1 }).explain("executionStats"))
```
**Expect:** `docsExamined` equals `returned` (a `FETCH` stage): `requestNo` is not in the index and `_id` is returned by default.

**Step 2:** two changes: add `requestNo` to the index, and hide `_id` in the projection.
```js
db.requests_perf.createIndex({ "assignedReviewer.userId": 1, status: 1, "sla.dueAt": 1, requestNo: 1 }, { name: "ix_reviewer_status_due_no" })
planOf(db.requests_perf.find({ "assignedReviewer.userId": rev, status: "PENDING" }, { _id: 0, requestNo: 1, "sla.dueAt": 1 }).hint("ix_reviewer_status_due_no").explain("executionStats"))
```
**Expect:** `docsExamined: 0`. That is the proof the query is covered. With a dotted field (`sla.dueAt`) the stage is called `PROJECTION_DEFAULT` instead of `PROJECTION_COVERED`; the `0` is what counts.
(`hint` only makes sure the demo uses the new index, since the older one from step 1 is still there. In real code, drop the old one: `db.requests_perf.dropIndex("ix_reviewer_status_due")`.)

---

## Part D · E15 (student's own FSD-xx)

No fixed answer. Check that each student shows, live:
1. three queries that their screens need, run on documents they inserted;
2. their critical rule **rejecting** a violation (E11000 from a unique or partial unique index, or `matchedCount: 0` from a guarded update / conditional `$inc`);
3. one `explain()` with `IXSCAN` and `docsExamined` close to `returned`.
