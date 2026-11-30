# Collections and Relations (the project's "ER diagram")

The approval workflow stores everything in **6 collections** in the `approval_workflow` database. This page shows each collection's fields, what is **embedded** inside a document, and how collections **refer** to each other. It is the MongoDB version of an ER diagram. The design and the reasons behind it are in Stage 1, [03-database-design.md](../../stage-01-requirements-db-design/docs/03-database-design.md).

| Collection | Sample documents | Loaded from | What it holds |
|---|---|---|---|
| `users` | 7 | `data/users.json` | accounts: 1 ADMIN, 2 REVIEWERs, 4 USERs |
| `requests` | 13 | `data/requests.json` | approval requests, each with its own history |
| `audit_logs` | 61 | `data/audit_logs.json` | who did what and when (append-only) |
| `workflow_config` | 1 | `data/workflow_config.json` | settings: SLA hours, limits, auto-close days |
| `counters` | 1 | `data/counters.json` | the last request number used per year |
| `revoked_tokens` | 0 | (none) | logged-out login tokens; filled at logout (Stage 5), deleted automatically by a TTL index |

`revoked_tokens` has no sample file on purpose: it starts empty. Stage 2 creates it in `scripts/07-indexes.js` (its indexes) and in the delete examples of [00-crud-basics.md](00-crud-basics.md).

---

## The diagram

**How to read it**

- A **box** is a collection (UPPER CASE) or an object embedded inside a document (lower case, e.g. `request_history_entry`).
- A **solid line** means **embedded**: the data is stored *inside* the parent document. No join is needed.
- A **dashed line** means **reference**: a field holds the `_id` (or another key) of a document in another collection. Reading the other side needs a second query or a `$lookup`.
- The symbols at the line ends are the counts: `||` exactly one, `o|` zero or one, `|{` one or more, `o{` zero or more.
- `PK` = primary key (`_id`), `FK` = holds a reference, `UK` = unique index.

```mermaid
erDiagram
    USERS {
        ObjectId _id PK
        string name
        string email UK "stored lowercase"
        string passwordHash "BCrypt, never returned"
        string role "USER, REVIEWER, ADMIN"
        bool active
        int activeRequestCount "PENDING + ESCALATED"
        date lastLoginAt
        date createdAt
        date updatedAt
        long version
    }

    REQUESTS {
        ObjectId _id PK
        string requestNo UK "REQ-2026-000001"
        string title
        string description
        string category "FINANCE, IT, HR, PROCUREMENT, GENERAL"
        string priority "LOW, MEDIUM, HIGH, CRITICAL"
        string status "DRAFT ... CLOSED"
        object createdBy FK "embedded user_ref"
        object assignedReviewer FK "embedded user_ref, null for DRAFT"
        date submittedAt
        object sla "embedded"
        date escalatedAt
        object decision "embedded, null until decided"
        date closedAt
        bool archived
        date archivedAt
        bool deleted "soft delete"
        date deletedAt
        array history "embedded entries"
        date createdAt
        date updatedAt
        long version
    }

    user_ref {
        ObjectId userId FK "users._id"
        string name "copy of users.name"
    }

    request_sla {
        date dueAt "submittedAt + slaHours"
        bool breached
        date breachedAt
    }

    request_decision {
        string outcome "APPROVED, REJECTED"
        object by FK "userId, name, role"
        string reason
        date at
    }

    request_history_entry {
        string action "CREATED, SUBMITTED, APPROVED ..."
        string fromStatus
        string toStatus
        object performedBy FK "userId, name, role; userId null for SYSTEM"
        string remarks
        date at
    }

    AUDIT_LOGS {
        ObjectId _id PK
        string action "REQUEST_APPROVED, LOGIN_SUCCESS ..."
        object actor FK "userId, email, role"
        string entityType "USER, REQUEST, CONFIG, AUTH"
        string entityId "requestNo, user id or WORKFLOW"
        object details "free-form"
        date at
    }

    WORKFLOW_CONFIG {
        string _id PK "WORKFLOW"
        object slaHours "CRITICAL 8, HIGH 24, MEDIUM 48, LOW 72"
        int maxActiveRequestsPerUser
        int autoCloseAfterDays
        int archiveAfterDays
        int escalationCheckMinutes
        object updatedBy FK "userId, name"
        date updatedAt
        long version
    }

    COUNTERS {
        string _id PK "requestNo-2026"
        long seq "last number used"
    }

    REVOKED_TOKENS {
        ObjectId _id PK
        string jti UK "token id"
        ObjectId userId FK "users._id"
        date revokedAt
        date expiresAt "TTL index deletes the row"
    }

    REQUESTS ||--|| user_ref : "createdBy (embedded)"
    REQUESTS ||--o| user_ref : "assignedReviewer (embedded)"
    REQUESTS ||--o| request_sla : "sla (embedded)"
    REQUESTS ||--o| request_decision : "decision (embedded)"
    REQUESTS ||--|{ request_history_entry : "history[] (embedded)"

    USERS ||..o{ user_ref : "referenced by userId"
    USERS |o..o{ request_decision : "by.userId"
    USERS |o..o{ request_history_entry : "performedBy.userId"
    USERS |o..o{ AUDIT_LOGS : "actor.userId"
    REQUESTS ||..o{ AUDIT_LOGS : "entityId = requestNo"
    USERS ||..o{ REVOKED_TOKENS : "userId"
    USERS |o..o{ WORKFLOW_CONFIG : "updatedBy.userId"
    WORKFLOW_CONFIG ||..o{ REQUESTS : "slaHours read at SUBMIT"
    COUNTERS ||..o{ REQUESTS : "seq gives requestNo"
```

The diagram renders in GitHub, in VS Code's Markdown preview (with the "Markdown Preview Mermaid Support" extension) and in IntelliJ's Markdown preview. To view it anywhere else, paste the block into https://mermaid.live.

---

## Every relation, one row each

| From | Field | To | Kind | Count | Example in the data |
|---|---|---|---|---|---|
| `requests` | `createdBy` `{ userId, name }` | `users._id` | **extended reference** (id + a copy of the name) | each request has 1 creator; a user has 0..many requests | Asha created 5 requests |
| `requests` | `assignedReviewer` `{ userId, name }` | `users._id` | extended reference, `null` while DRAFT | 0..1 reviewer per request | Ravi 5, Meena 5; the 3 DRAFTs have none |
| `requests` | `decision.by.userId` | `users._id` | reference inside an embedded object | 0..1 | 000008 was decided by Priya (ADMIN) |
| `requests` | `history[].performedBy.userId` | `users._id` | reference inside an embedded array; `null` for SYSTEM | 1..many entries per request | 000001 has 5 entries, 2 by SYSTEM |
| `requests` | `sla`, `decision`, `history` | (inside the request) | **embedded** | | never read without their request |
| `audit_logs` | `actor.userId` | `users._id` | reference; `null` for SYSTEM and failed logins | 0..1 | |
| `audit_logs` | `entityType` + `entityId` | `requests.requestNo`, `users._id` (as text) or `workflow_config._id` | **polymorphic** link: `entityType` says which collection | 0..1 | `REQUEST` + `"REQ-2026-000003"`, `USER` + `"6744b0a1f1a2b3c4d5e6f004"`, `CONFIG` + `"WORKFLOW"` |
| `revoked_tokens` | `userId` | `users._id` | reference | a user has 0..many | (empty until Stage 5) |
| `workflow_config` | `updatedBy.userId` | `users._id` | extended reference | 0..1 | last changed by Priya |
| `requests` | `sla.dueAt` | `workflow_config.slaHours` | **value copied** at SUBMIT, no stored link | | changing the config later does not move existing deadlines |
| `requests` | `requestNo` | `counters.seq` | **value generated** by an atomic `$inc`, no stored link | | counter at 13 = last number REQ-2026-000013 |

---

## Embed or reference: why each choice

| Data | Choice | Why |
|---|---|---|
| a request's `history` | **embed** | small (at most 6 entries), always shown with the request, changes together with the status in one atomic update |
| a request's `sla` and `decision` | **embed** | one per request, part of its state |
| the creator and the reviewer | **extended reference** (`userId` + `name`) | lists show the name without a join; the `userId` is the real link, used for filters ("my requests") and joins |
| audit entries | **separate collection** | they grow forever, cover users, logins and config too, and must never change: embedding them would make request documents grow without limit |
| revoked tokens | **separate collection with a TTL index** | they must disappear by themselves when the token expires |
| the request-number sequence | **counters collection** | MongoDB has no auto-increment; one document with `$inc` gives unique, ordered numbers |

**SQL comparison.** In SQL the same design needs 7 tables (`users`, `requests`, a separate `request_history` with a foreign key to `requests`, `audit_logs`, `workflow_config`, `counters`, `revoked_tokens`) and joins to show one request with its history and people. In MongoDB, one `findOne` on `requests` returns the request **with** its SLA, decision, history and the people's names.

---

## Check the relations yourself

Load the data (`mongosh scripts/00-reset-data.js`), then `use approval_workflow`.

**Follow a reference by hand** (two queries): a request, then its creator's account.
```js
const r = db.requests.findOne({ requestNo: "REQ-2026-000003" }, { createdBy: 1 })
db.users.findOne({ _id: r.createdBy.userId }, { _id: 0, name: 1, email: 1, active: 1 })
```
**Result:** `{ name: 'Asha Nair', email: 'asha@approvalflow.test', active: true }`

**Follow it with `$lookup`** (one query, the "join"):
```js
db.requests.aggregate([
  { $match: { requestNo: "REQ-2026-000003" } },
  { $lookup: { from: "users", localField: "assignedReviewer.userId", foreignField: "_id", as: "reviewer" } },
  { $project: { _id: 0, requestNo: 1, reviewerEmail: { $first: "$reviewer.email" } } }
])
```
**Result:** `{ requestNo: 'REQ-2026-000003', reviewerEmail: 'ravi.reviewer@approvalflow.test' }`

**One-to-many, from the "one" side:** how many requests each user created (users with none show 0).
```js
db.users.aggregate([
  { $lookup: { from: "requests", localField: "_id", foreignField: "createdBy.userId", as: "created" } },
  { $project: { _id: 0, name: 1, role: 1, requests: { $size: "$created" } } },
  { $sort: { requests: -1, name: 1 } }
])
```
**Result:** Asha Nair 5, Karthik Raj 4, Divya Menon 3, Suresh Babu 1, then Meena Iyer, Priya Sharma and Ravi Kumar with 0 (they review; they do not create).

**The polymorphic audit link:** the audit trail of one request, matched by `requestNo`.
```js
db.audit_logs.find({ entityType: "REQUEST", entityId: "REQ-2026-000003" }, { _id: 0, action: 1, "actor.email": 1, at: 1 }).sort({ at: 1 })
```
**Result:** `REQUEST_CREATED` and `REQUEST_SUBMITTED`, both by asha@approvalflow.test.

**Integrity check: no broken references.** Every `createdBy.userId` must exist in `users`:
```js
db.requests.aggregate([
  { $lookup: { from: "users", localField: "createdBy.userId", foreignField: "_id", as: "u" } },
  { $match: { u: { $size: 0 } } },
  { $count: "brokenCreatorLinks" }
])
```
**Result:** no output: there are no broken links. (MongoDB does not enforce foreign keys like SQL does, so this kind of check, and careful application code, is how references stay correct. That is also why users are **deactivated**, never deleted: deleting Asha would break 5 requests.)
