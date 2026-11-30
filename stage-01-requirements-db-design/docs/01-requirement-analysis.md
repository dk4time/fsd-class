# 01 · Requirement Analysis

**Source:** FSD-MASTER, Enterprise Approval Workflow Management System
**Goal of this document:** turn the assignment sheet into a precise list of actors, permissions and rules *before* any table, collection or class is created.

---

## 1. How to read an assignment sheet (use this order every time)

1. **Business rule first.** It decides your schema and your APIs. Everything else is routine.
2. **Roles.** Who uses the system, and what is each one allowed to do?
3. **Records and statuses.** What is the main record? What statuses can it be in?
4. **Time.** Is anything decided by a deadline, window or duration? (Use server time.)
5. **Everything else:** auth, lists, dashboards, reports.

> Exam habit: spend the first 15 minutes of a 3-hour assignment on these five steps, on paper.

---

## 2. One-line objective

USERs raise approval requests, REVIEWERs approve or reject them, ADMINs govern users, rules and escalations. The backend enforces the workflow, the business rules and the time limits, and records every action.

---

## 3. Actors

| Actor | Type | Description |
|---|---|---|
| USER | Human | Employee who raises requests |
| REVIEWER | Human | Approves or rejects requests assigned to them |
| ADMIN | Human | Manages users, roles, configuration; decides escalated requests; views audit logs |
| SYSTEM | Scheduler | Background job: escalates overdue requests, auto-closes decided requests, archives old closed requests |

`SYSTEM` is not a login role. It is the actor recorded in history and audit entries made by scheduled jobs.

---

## 4. Role–permission matrix

✅ allowed · ❌ rejected by the API (not just hidden in the UI) · 🔸 allowed with a condition

| Capability | USER | REVIEWER | ADMIN |
|---|---|---|---|
| Register (public) | ✅ (always becomes USER) | ❌ | ❌ |
| Log in / log out / view own profile | ✅ | ✅ | ✅ |
| Create a request (DRAFT) | ✅ | ❌ | ❌ |
| Edit a request | 🔸 own, DRAFT only | ❌ | ❌ |
| Delete a request (soft delete) | 🔸 own, DRAFT only | ❌ | ❌ |
| Submit a request | 🔸 own, DRAFT only, within active-request limit | ❌ | ❌ |
| View requests | 🔸 own only | 🔸 assigned to them only | ✅ all |
| Approve / reject | ❌ | 🔸 assigned to them, status PENDING | 🔸 status ESCALATED only |
| Reassign reviewer | ❌ | ❌ | 🔸 status PENDING |
| Close a request | ❌ | ❌ | 🔸 status APPROVED or REJECTED |
| Archive a request | ❌ | ❌ | 🔸 status CLOSED |
| View request history | 🔸 own | 🔸 assigned | ✅ |
| Manage users (role, active flag) | ❌ | ❌ | ✅ (cannot deactivate or demote self) |
| View / update workflow configuration | ❌ | ❌ | ✅ |
| View audit logs | ❌ | ❌ | ✅ (read-only: no edit or delete exists) |
| Dashboard statistics | 🔸 own numbers | 🔸 own queue numbers | ✅ system-wide |

---

## 5. Functional requirements

IDs are used later in code comments, tests and commit messages.

### Authentication & session (built in Stage 5)
| ID | Requirement |
|---|---|
| FR-AUTH-01 | A visitor can register with name, email and password. The new account always gets role USER. |
| FR-AUTH-02 | A registered user can log in with email and password and receives a JWT. |
| FR-AUTH-03 | The JWT is sent in an HttpOnly, Secure cookie (and is also accepted as a Bearer header for Swagger/Postman). |
| FR-AUTH-04 | Logout invalidates the token: it is added to a blacklist until it expires. |
| FR-AUTH-05 | Every API except register and login requires a valid, non-blacklisted JWT. |
| FR-AUTH-06 | An inactive user cannot log in, and their existing tokens are rejected. |

### Request management (Stages 3, 4)
| ID | Requirement |
|---|---|
| FR-REQ-01 | USER creates a request with title, description, category and priority. It starts in DRAFT. |
| FR-REQ-02 | Every request gets a human-readable unique number, e.g. `REQ-2026-000014`. |
| FR-REQ-03 | Request lists support pagination, keyword search (title, description, number), filters (status, priority, category, date range) and sorting. |
| FR-REQ-04 | Lists are scoped by role: USER sees own, REVIEWER sees assigned, ADMIN sees all. |
| FR-REQ-05 | Deleting a DRAFT is a soft delete: the record stays in the database, flagged `deleted`. |

### Workflow (Stage 6)
| ID | Requirement |
|---|---|
| FR-WF-01 | Requests follow the lifecycle in [02-workflow-state-machine.md](02-workflow-state-machine.md). Invalid transitions are rejected with a clear error. |
| FR-WF-02 | On submit, the system assigns the active REVIEWER with the fewest open requests. |
| FR-WF-03 | Every status change is stored in the request's history with who, when, from, to and remarks. |
| FR-WF-04 | Each request returned by the API includes `allowedActions` for the current user, so the UI never re-implements the rules. |

### Time, SLA, escalation (Stage 7)
| ID | Requirement |
|---|---|
| FR-SLA-01 | On submit, the server sets `sla.dueAt = submittedAt + slaHours[priority]` (from configuration). |
| FR-SLA-02 | A scheduled job escalates PENDING requests whose `sla.dueAt` has passed, and marks the SLA as breached. |
| FR-SLA-03 | APPROVED/REJECTED requests are auto-closed by SYSTEM after `autoCloseAfterDays`. |
| FR-SLA-04 | CLOSED requests can be archived by ADMIN, or by SYSTEM after `archiveAfterDays`. |

### Audit & administration (Stages 5–7)
| ID | Requirement |
|---|---|
| FR-AUD-01 | Every critical action writes an audit entry: actor, action, entity, timestamp, details. |
| FR-AUD-02 | ADMIN can search audit logs by action, actor, entity and date range. |
| FR-ADM-01 | ADMIN can change a user's role and active flag. |
| FR-ADM-02 | ADMIN can view and update workflow configuration. Every change is audited. |

---

## 6. Business rules (critical)

Each rule is enforced **in the backend, against the database, before saving**.

| ID | Rule | Rejected with | Enforced in |
|---|---|---|---|
| BR-01 | Workflow stages must be followed in sequence. Only transitions in the transition table are allowed. | 409 `INVALID_TRANSITION` | Stage 6 |
| BR-02 | Only the role named for a transition may perform it. | 403 `FORBIDDEN_ACTION` | Stage 5/6 |
| BR-03 | A request can be edited or deleted only by its creator and only while DRAFT. | 403 / 409 `NOT_EDITABLE` | Stage 6 |
| BR-04 | Rejection requires a reason of at least 10 characters. | 400 `VALIDATION_FAILED` | Stage 3/6 |
| BR-05 | APPROVED, REJECTED and CLOSED requests are never modified, except for the next allowed transition. CLOSED is final. | 409 `REQUEST_FINALIZED` | Stage 6 |
| BR-06 | A USER may have at most `maxActiveRequestsPerUser` active requests (PENDING or ESCALATED). Default 1, ADMIN-configurable. | 409 `ACTIVE_REQUEST_LIMIT` | Stage 6 |
| BR-07 | A REVIEWER may act only on requests assigned to them. | 403 `NOT_ASSIGNED` | Stage 6 |
| BR-08 | Once ESCALATED, only ADMIN may approve or reject. | 403 `FORBIDDEN_ACTION` | Stage 6/7 |
| BR-09 | An SLA breach is permanent: `sla.breached` never goes back to `false`, even after approval. | (no API can change it) | Stage 7 |
| BR-10 | Audit log entries are never edited or deleted. | (no API exists) | Stage 7 |
| BR-11 | Archived records stay readable but can never be edited or restored. | 409 `REQUEST_ARCHIVED` | Stage 7 |
| BR-12 | All timestamps and deadlines use server time. Client-sent dates and roles are ignored. | (ignored) | All stages |
| BR-13 | Email is unique (case-insensitive). | 409 `EMAIL_EXISTS` | Stage 4/5 |
| BR-14 | ADMIN cannot deactivate or demote their own account (prevents locking the system). | 409 `SELF_MODIFICATION` | Stage 7 |

---

## 7. Non-functional requirements

| ID | Requirement |
|---|---|
| NFR-01 | All data persists in MongoDB. No in-memory, JSON-file or array storage in the final system. |
| NFR-02 | A refresh or server restart shows the same data. |
| NFR-03 | Secrets (DB URI, JWT secret, admin seed password) come from environment variables. `.env.example` is committed, `.env` is not. |
| NFR-04 | Every response, success or error, uses one common JSON envelope (see [04-api-contract.md](04-api-contract.md)). |
| NFR-05 | Correct HTTP codes: 400 invalid input, 401 not logged in, 403 wrong role, 404 not found, 409 rule violation. |
| NFR-06 | Passwords are stored only as BCrypt hashes. |
| NFR-07 | Common list queries are backed by indexes (see the index plan). |

---

## 8. Assumptions and decisions

The sheet leaves these open. A good answer writes them down instead of guessing silently.

| # | Decision | Why |
|---|---|---|
| A-1 | Each user has exactly one role. | Sheet lists three disjoint roles. |
| A-2 | Only USERs create requests. | Sheet lists "create approval requests" only under USER. |
| A-3 | Reviewer is auto-assigned on submit (least open requests); ADMIN can reassign while PENDING. | Sheet says "view assigned requests" but not who assigns. |
| A-4 | "Active" request = PENDING or ESCALATED. DRAFTs do not count. | Lets users prepare drafts without blocking. |
| A-5 | SLA hours depend on priority: CRITICAL 8, HIGH 24, MEDIUM 48, LOW 72 (configurable). | Makes escalation testable and realistic. |
| A-6 | ESCALATED requests leave the reviewer's queue and appear in the ADMIN queue. | "Escalated requests may change workflow ownership or visibility." |
| A-7 | Archive is a flag on a CLOSED request, not a seventh status. | Keeps the six-state lifecycle from the sheet intact. |
| A-8 | The first ADMIN account is created at startup from environment variables. | Registration always creates USER, so an admin must come from somewhere. |
