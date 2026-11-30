# 03 · Database Design (MongoDB)

**Database name:** `approval_workflow`
**Conventions:** collections are `snake_case` plural · fields are `camelCase` · enum values are `UPPER_CASE` · all dates are stored as UTC `Date` (ISODate) set by the server · every collection has `createdAt`.

---

## 1. Why MongoDB here, and what changes in SQL

| Concern | MongoDB choice | SQL equivalent |
|---|---|---|
| A request and its short status history are always read together | Embed `history[]` inside the request | `request_history` table + JOIN |
| Show the creator's name in every list without a lookup | Copy `{userId, name}` into the request (extended reference) | JOIN `users` |
| Rules like "email unique", "token expires" | Unique index, TTL index | `UNIQUE` constraint, scheduled cleanup |
| Configurable SLA per priority | One config document with a nested object | `workflow_config` + `sla_policy` rows |

Both are valid. Students who pick SQL for their own FSD-xx use the same entities as tables: see section 8.

---

## 2. Entities and relationships

```mermaid
erDiagram
    USERS ||--o{ REQUESTS : "creates (createdBy.userId)"
    USERS ||--o{ REQUESTS : "reviews (assignedReviewer.userId)"
    REQUESTS ||--|{ HISTORY_ENTRY : "embeds history[]"
    USERS ||--o{ AUDIT_LOGS : "actor.userId"
    REQUESTS ||--o{ AUDIT_LOGS : "entityId"
    USERS ||--o{ REVOKED_TOKENS : "userId"
    WORKFLOW_CONFIG ||--o{ REQUESTS : "slaHours used at submit"
    COUNTERS ||--o{ REQUESTS : "generates requestNo"

    USERS {
        ObjectId _id
        string name
        string email UK
        string passwordHash
        string role
        bool active
        int activeRequestCount
    }
    REQUESTS {
        ObjectId _id
        string requestNo UK
        string title
        string status
        string priority
        object createdBy
        object assignedReviewer
        object sla
        array history
        bool archived
        bool deleted
        long version
    }
    HISTORY_ENTRY {
        string action
        string fromStatus
        string toStatus
        object performedBy
        string remarks
        date at
    }
    AUDIT_LOGS {
        ObjectId _id
        string action
        object actor
        string entityType
        string entityId
        object details
        date at
    }
    WORKFLOW_CONFIG {
        string _id
        object slaHours
        int maxActiveRequestsPerUser
        int autoCloseAfterDays
        int archiveAfterDays
    }
    COUNTERS {
        string _id
        long seq
    }
    REVOKED_TOKENS {
        ObjectId _id
        string jti UK
        ObjectId userId
        date expiresAt
    }
```

---

## 3. Embed or reference? (the decisions, with reasons)

The rule of thumb: **embed what is read together and is bounded in size; reference what grows without limit or is shared.**

| Data | Decision | Reason |
|---|---|---|
| Request history | **Embed** `requests.history[]` | Always shown with the request. Bounded: at most 6 entries (CREATED, SUBMITTED, ESCALATED, APPROVED/REJECTED, CLOSED, ARCHIVED) because edits are not history entries. |
| Creator / reviewer | **Extended reference**: `{userId, name}` copied into the request | Lists show names without a `$lookup`. Trade-off: if a user renames themselves, old requests keep the old name. Acceptable: it was their name at the time. |
| Decision (who approved / rejected, why) | **Embed** `requests.decision` | One per request, read with it. |
| Audit logs | **Separate collection** | Unbounded, system-wide (also logins, config changes), admin-only, and must be immutable. Embedding would grow request documents forever. |
| Workflow config | **Single document** `_id: "WORKFLOW"` | One set of rules for the system; read on every submit; updated rarely. |
| Revoked tokens | **Separate collection with TTL** | Rows should disappear by themselves once the token expires. |
| Request number sequence | **Counters collection** | MongoDB has no auto-increment. An atomic `$inc` on one document gives unique, ordered numbers. |

**History vs audit: why both?**
- *History* answers "what happened to **this request**?" It is shown to USER/REVIEWER on the request page and only holds status changes.
- *Audit* answers "**who did what** in the system?" It is ADMIN-only, covers every critical action (logins, edits, role changes, config changes) and can never change.

---

## 4. Collections

### 4.1 `users`

| Field | Type | Required | Rules / notes |
|---|---|---|---|
| `_id` | ObjectId | ✅ | |
| `name` | string | ✅ | 2–60 chars |
| `email` | string | ✅ | stored lowercase, **unique** (BR-13) |
| `passwordHash` | string | ✅ | BCrypt hash, never returned by the API |
| `role` | string | ✅ | `USER` · `REVIEWER` · `ADMIN` (A-1: exactly one) |
| `active` | bool | ✅ | `false` blocks login (FR-AUTH-06) |
| `activeRequestCount` | int | ✅ | USERs only: number of PENDING + ESCALATED requests. Changed only with atomic `$inc` (BR-06). |
| `lastLoginAt` | Date | | set on successful login |
| `createdAt`, `updatedAt` | Date | ✅ | server time |
| `version` | long | ✅ | optimistic locking |

### 4.2 `requests`

| Field | Type | Required | Rules / notes |
|---|---|---|---|
| `_id` | ObjectId | ✅ | |
| `requestNo` | string | ✅ | `REQ-<year>-<6-digit seq>`, **unique** (FR-REQ-02) |
| `title` | string | ✅ | 5–120 chars |
| `description` | string | ✅ | 10–2000 chars |
| `category` | string | ✅ | `FINANCE` · `IT` · `HR` · `PROCUREMENT` · `GENERAL` |
| `priority` | string | ✅ | `LOW` · `MEDIUM` · `HIGH` · `CRITICAL` |
| `status` | string | ✅ | `DRAFT` · `PENDING` · `ESCALATED` · `APPROVED` · `REJECTED` · `CLOSED` |
| `createdBy` | object | ✅ | `{ userId: ObjectId, name: string }` |
| `assignedReviewer` | object \| null | | `{ userId, name }`, set on submit (A-3) |
| `submittedAt` | Date \| null | | set on SUBMIT |
| `sla` | object \| null | | `{ dueAt: Date, breached: bool, breachedAt: Date\|null }`, set on SUBMIT. `breached` never goes back to false (BR-09). |
| `escalatedAt` | Date \| null | | set on ESCALATE |
| `decision` | object \| null | | `{ outcome: "APPROVED"\|"REJECTED", by: {userId, name, role}, reason: string\|null, at: Date }` |
| `closedAt` | Date \| null | | |
| `archived` | bool | ✅ | default `false`; only when CLOSED (A-7, BR-11) |
| `archivedAt` | Date \| null | | |
| `deleted` | bool | ✅ | default `false`; soft delete of DRAFT (FR-REQ-05) |
| `deletedAt` | Date \| null | | |
| `history` | array | ✅ | ≤ 6 entries, see below |
| `createdAt`, `updatedAt` | Date | ✅ | server time |
| `version` | long | ✅ | incremented on every save; a stale save is rejected (409) |

`history[]` entry:

| Field | Type | Notes |
|---|---|---|
| `action` | string | `CREATED` · `SUBMITTED` · `ESCALATED` · `APPROVED` · `REJECTED` · `CLOSED` · `ARCHIVED` |
| `fromStatus` | string \| null | `null` for CREATED |
| `toStatus` | string | for ARCHIVED, stays `CLOSED` |
| `performedBy` | object | `{ userId: ObjectId\|null, name, role }`; for scheduled jobs `{ userId: null, name: "System", role: "SYSTEM" }` |
| `remarks` | string \| null | rejection reason, approval note, "SLA exceeded" |
| `at` | Date | server time |

### 4.3 `audit_logs` (append-only, BR-10)

| Field | Type | Notes |
|---|---|---|
| `_id` | ObjectId | |
| `action` | string | `USER_REGISTERED` · `LOGIN_SUCCESS` · `LOGIN_FAILED` · `LOGOUT` · `REQUEST_CREATED` · `REQUEST_UPDATED` · `REQUEST_DELETED` · `REQUEST_SUBMITTED` · `REQUEST_APPROVED` · `REQUEST_REJECTED` · `REQUEST_ESCALATED` · `REQUEST_REASSIGNED` · `REQUEST_CLOSED` · `REQUEST_ARCHIVED` · `USER_ROLE_CHANGED` · `USER_STATUS_CHANGED` · `CONFIG_UPDATED` |
| `actor` | object | `{ userId: ObjectId\|null, email: string\|null, role }` (`SYSTEM` for jobs; `null` user for failed logins) |
| `entityType` | string | `USER` · `REQUEST` · `CONFIG` · `AUTH` |
| `entityId` | string \| null | id or `requestNo` of the affected record |
| `details` | object | free-form: `{ before, after }`, `{ reason }`, `{ requestNo }` |
| `at` | Date | server time |

There is **no `updatedAt` and no `version`**. Nothing ever updates these documents.

### 4.4 `workflow_config` (single document)

| Field | Type | Default | Notes |
|---|---|---|---|
| `_id` | string | `"WORKFLOW"` | fixed id |
| `slaHours` | object | `{ CRITICAL: 8, HIGH: 24, MEDIUM: 48, LOW: 72 }` | used at SUBMIT (A-5) |
| `maxActiveRequestsPerUser` | int | `1` | BR-06, range 1–10 |
| `autoCloseAfterDays` | int | `7` | FR-SLA-03 |
| `archiveAfterDays` | int | `30` | FR-SLA-04 |
| `escalationCheckMinutes` | int | `5` | how often the job runs |
| `updatedBy` | object | | `{ userId, name }` |
| `updatedAt` | Date | | |
| `version` | long | | optimistic locking |

### 4.5 `counters`

| Field | Type | Notes |
|---|---|---|
| `_id` | string | `"requestNo-2026"` (one counter per year) |
| `seq` | long | last number used |

Next number, atomically (Stage 2):
`findOneAndUpdate({_id: "requestNo-2026"}, {$inc: {seq: 1}}, {upsert: true, returnDocument: "after"})`

### 4.6 `revoked_tokens`

| Field | Type | Notes |
|---|---|---|
| `_id` | ObjectId | |
| `jti` | string | JWT id claim, **unique** |
| `userId` | ObjectId | |
| `revokedAt` | Date | |
| `expiresAt` | Date | the token's own expiry; **TTL index** deletes the row afterwards |

---

## 5. Index plan

Design indexes from the **queries**, not from the fields. For compound indexes use the **ESR** order: **E**quality fields first, then **S**ort fields, then **R**ange fields.

| # | Collection | Index | Options | Serves query |
|---|---|---|---|---|
| I-1 | users | `{ email: 1 }` | unique | login, register duplicate check (BR-13) |
| I-2 | users | `{ role: 1, active: 1 }` | | find active reviewers for auto-assign; admin user list |
| I-3 | requests | `{ requestNo: 1 }` | unique | lookup by number, search by number |
| I-4 | requests | `{ "createdBy.userId": 1, status: 1, createdAt: -1 }` | | USER "my requests", filter by status, newest first (E, E, S) |
| I-5 | requests | `{ "assignedReviewer.userId": 1, status: 1, "sla.dueAt": 1 }` | | REVIEWER queue, most urgent first (E, E, S) |
| I-6 | requests | `{ status: 1, "sla.dueAt": 1 }` | | escalation job: `status = PENDING AND sla.dueAt < now` (E, R) |
| I-7 | requests | `{ status: 1, priority: 1, createdAt: -1 }` | | ADMIN list with status + priority filter (E, E, S) |
| I-8 | requests | `{ title: "text", description: "text" }` | weights `{title: 3, description: 1}` | keyword search (FR-REQ-03) |
| I-9 | audit_logs | `{ at: -1 }` | | latest audit entries |
| I-10 | audit_logs | `{ entityType: 1, entityId: 1, at: -1 }` | | "everything that happened to REQ-2026-000014" |
| I-11 | audit_logs | `{ "actor.userId": 1, at: -1 }` | | "everything this user did" |
| I-12 | revoked_tokens | `{ jti: 1 }` | unique | blacklist check on every request |
| I-13 | revoked_tokens | `{ expiresAt: 1 }` | `expireAfterSeconds: 0` (TTL) | automatic cleanup |

**Indexes we deliberately do not create:**
- One index per field "just in case": each index slows down every write and costs memory.
- An index on `history.action`: no query needs it.
- A TTL index on `audit_logs`: that would delete audit data and break BR-10.

**Alternative for "exactly one active request" (used by many student assignments):**
If the limit is fixed at 1 (FSD-05, FSD-27, FSD-29), a **partial unique index** enforces it inside the database:
`{ "createdBy.userId": 1 }` with `unique: true, partialFilterExpression: { status: { $in: ["PENDING", "ESCALATED"] } }`.
This project's limit is configurable (BR-06), so a unique index cannot express it, and the counter on `users` is used instead. Stage 2 demonstrates both.

---

## 6. Where each business rule is backed by the database

| Rule | Service check (always) | Database backing |
|---|---|---|
| BR-01 Workflow order | transition table | conditional update: `updateOne({_id, status: "PENDING", version: v}, {...})` matches 0 if the status changed |
| BR-06 Active-request limit | read config, check count | atomic `updateOne({_id: userId, activeRequestCount: {$lt: max}}, {$inc: {activeRequestCount: 1}})`: 0 matched means limit reached, with no race window |
| BR-09 Breach permanent | no code path sets `false` | escalation update only ever `$set: {"sla.breached": true}` |
| BR-10 Audit immutable | repository exposes insert + find only | (optional, Stage 7) a database user with only `insert`/`find` on `audit_logs` |
| BR-13 Unique email | `existsByEmail` for a clean message | unique index I-1 (catches the race) |
| Concurrent edits | `@Version` (Stage 6) | `version` field in the update filter |
| Unique request number | — | atomic `$inc` on `counters` + unique index I-3 |

The service check gives a clear error message. The database backing makes the rule hold even when two requests arrive at the same millisecond.

---

## 7. Data lifecycle

| Event | Effect in the database |
|---|---|
| Register | insert `users` (role USER) + audit `USER_REGISTERED` |
| Create request | `$inc` counter → insert `requests` (DRAFT, history CREATED) + audit |
| Submit | atomic `$inc` on `users.activeRequestCount` → update request (PENDING, reviewer, sla, history) + audit. If the request update fails, `$inc: -1` to undo (compensation). |
| Approve / reject | update request (decision, history) → `$inc: -1` on creator's `activeRequestCount` + audit |
| Escalate (job) | update request (ESCALATED, `sla.breached: true`, history) + audit |
| Close / archive | update request + audit |
| Logout | insert `revoked_tokens`; TTL deletes it after `expiresAt` |

> Multi-document transactions need a replica set (Atlas has one; a default local `mongod` does not). This design stays correct without them by using atomic single-document updates plus a compensating step. Transactions are shown as an optional extra in Stage 6.

---

## 8. The same design in SQL (for students who choose SQL)

| Table | Key columns |
|---|---|
| `users` | `id PK`, `email UNIQUE`, `password_hash`, `role`, `active`, `active_request_count` |
| `requests` | `id PK`, `request_no UNIQUE`, `created_by FK→users`, `assigned_reviewer FK→users NULL`, `status`, `priority`, `sla_due_at`, `sla_breached`, `archived`, `deleted`, `version` |
| `request_history` | `id PK`, `request_id FK→requests`, `action`, `from_status`, `to_status`, `performed_by FK→users NULL`, `remarks`, `at` |
| `request_decision` | or columns on `requests`: `decision_outcome`, `decision_by`, `decision_reason`, `decided_at` |
| `audit_logs` | `id PK`, `action`, `actor_id NULL`, `entity_type`, `entity_id`, `details JSON`, `at` (revoke UPDATE/DELETE grants) |
| `workflow_config` + `sla_policy` | `sla_policy(priority PK, hours)` |
| `revoked_tokens` | `jti PK`, `user_id`, `expires_at` + a scheduled cleanup |

---

## 9. Sample data

`sample-data/` holds one JSON array per collection, in MongoDB Extended JSON, ready for `mongoimport --jsonArray` in Stage 2. See [../sample-data/README.md](../sample-data/README.md).
