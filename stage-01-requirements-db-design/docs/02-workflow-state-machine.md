# 02 · Workflow State Machine

A request is always in exactly **one** of six statuses. The backend decides which changes are allowed, by whom, and rejects everything else.

---

## 1. Statuses

| Status | Meaning | Who sees it in their queue | Editable? |
|---|---|---|---|
| `DRAFT` | Created, not yet submitted | USER (owner) | Yes, by owner |
| `PENDING` | Submitted, waiting for the assigned reviewer | REVIEWER (assigned), ADMIN | No |
| `ESCALATED` | SLA passed while PENDING; moved to ADMIN | ADMIN | No |
| `APPROVED` | Decision: approved | USER, REVIEWER, ADMIN | No |
| `REJECTED` | Decision: rejected (with reason) | USER, REVIEWER, ADMIN | No |
| `CLOSED` | Lifecycle complete, final and read-only | USER, REVIEWER, ADMIN | Never |

Two **flags** sit beside the status. They are not statuses:
- `archived`: only on a CLOSED request; read-only forever (BR-11)
- `deleted`: soft-deleted DRAFT; hidden from all lists

---

## 2. Diagram

```mermaid
stateDiagram-v2
    [*] --> DRAFT : CREATE (USER)
    DRAFT --> DRAFT : EDIT (USER, owner)
    DRAFT --> PENDING : SUBMIT (USER, owner)
    PENDING --> APPROVED : APPROVE (REVIEWER, assigned)
    PENDING --> REJECTED : REJECT (REVIEWER, assigned, reason)
    PENDING --> ESCALATED : ESCALATE (SYSTEM, now > sla.dueAt)
    ESCALATED --> APPROVED : APPROVE (ADMIN)
    ESCALATED --> REJECTED : REJECT (ADMIN, reason)
    APPROVED --> CLOSED : CLOSE (ADMIN / SYSTEM)
    REJECTED --> CLOSED : CLOSE (ADMIN / SYSTEM)
    CLOSED --> [*]
```

---

## 3. Transition table (the source of truth)

| # | From | Action | Allowed actor | To | Conditions | Side effects |
|---|---|---|---|---|---|---|
| T1 | — | `CREATE` | USER | DRAFT | valid input | `requestNo` generated, history `CREATED` |
| T2 | DRAFT | `EDIT` | USER (owner) | DRAFT | not deleted | `updatedAt` refreshed (audit only, no history entry) |
| T3 | DRAFT | `SUBMIT` | USER (owner) | PENDING | active requests < limit (BR-06); an active REVIEWER exists | reviewer auto-assigned; `submittedAt`, `sla.dueAt` set from server time; active count +1 |
| T4 | PENDING | `APPROVE` | REVIEWER (assigned) | APPROVED | — | `decision` set; active count −1 |
| T5 | PENDING | `REJECT` | REVIEWER (assigned) | REJECTED | reason ≥ 10 chars (BR-04) | `decision` set; active count −1 |
| T6 | PENDING | `ESCALATE` | SYSTEM | ESCALATED | server time > `sla.dueAt` | `sla.breached = true` (permanent), `escalatedAt` set |
| T7 | ESCALATED | `APPROVE` | ADMIN | APPROVED | — | `decision` set; active count −1 |
| T8 | ESCALATED | `REJECT` | ADMIN | REJECTED | reason ≥ 10 chars | `decision` set; active count −1 |
| T9 | APPROVED | `CLOSE` | ADMIN, SYSTEM | CLOSED | SYSTEM only after `autoCloseAfterDays` | `closedAt` set |
| T10 | REJECTED | `CLOSE` | ADMIN, SYSTEM | CLOSED | same as T9 | `closedAt` set |

Non-status actions:

| Action | Allowed actor | Allowed when | Effect |
|---|---|---|---|
| `DELETE` | USER (owner) | DRAFT | `deleted = true`, `deletedAt` set (soft delete) |
| `REASSIGN` | ADMIN | PENDING | `assignedReviewer` changed (audit entry) |
| `ARCHIVE` | ADMIN, SYSTEM | CLOSED, not archived | `archived = true`, `archivedAt` set; history `ARCHIVED` |

---

## 4. Transitions that must always be rejected

Every pair below returns **409 `INVALID_TRANSITION`** and saves nothing.

| Attempt | Why it is blocked |
|---|---|
| DRAFT → APPROVED / REJECTED | Skips review |
| DRAFT → ESCALATED / CLOSED | Skips review |
| PENDING → CLOSED | Closed without a decision |
| PENDING → DRAFT | No edits after submission |
| APPROVED → PENDING / REJECTED | A decision is final |
| REJECTED → PENDING / APPROVED | A decision is final (no resubmission in this system) |
| ESCALATED → PENDING | An escalation is permanent |
| CLOSED → anything | Final state |

Quick check: 6 statuses × 6 statuses = 36 pairs. Only **9** distinct pairs are allowed (T2's DRAFT→DRAFT included). Everything else is rejected.

---

## 5. Order of checks for every action

The service runs these checks in this order. The first failure stops everything and nothing is saved.

| Step | Check | Failure |
|---|---|---|
| 1 | Is the caller logged in (valid, non-blacklisted JWT)? | 401 `UNAUTHORIZED` |
| 2 | Is the caller's **role** allowed this action at all? | 403 `FORBIDDEN_ACTION` |
| 3 | Does the request exist (and is it not soft-deleted)? | 404 `NOT_FOUND` |
| 4 | Is it **theirs**? (owner for USER, assigned for REVIEWER) | 403 `NOT_OWNER` / `NOT_ASSIGNED` |
| 5 | Is it archived? | 409 `REQUEST_ARCHIVED` |
| 6 | Is `currentStatus → action` in the transition table? | 409 `INVALID_TRANSITION` |
| 7 | Business rule for this transition (limit, reason, SLA time) | 409 / 400 |
| 8 | Save with version check (nobody else changed it meanwhile) | 409 `CONCURRENT_MODIFICATION` |
| 9 | Append history entry + audit entry | — |

The role and the user id always come from the **JWT**, never from the request body or a header the client controls (BR-12).

---

## 6. Store the transitions as data, not as `if` chains

Students tend to write:

```text
if (status == DRAFT && action == SUBMIT) ...
else if (status == PENDING && action == APPROVE && role == REVIEWER) ...
else if ...                       // 15 branches later, nobody can review it
```

Instead, keep the table from section 3 as a lookup (built in Stage 6 as a Java `enum` + `Map`):

```text
(DRAFT,     SUBMIT)   -> to PENDING,   actors [USER]
(PENDING,   APPROVE)  -> to APPROVED,  actors [REVIEWER]
(PENDING,   REJECT)   -> to REJECTED,  actors [REVIEWER]
(PENDING,   ESCALATE) -> to ESCALATED, actors [SYSTEM]
(ESCALATED, APPROVE)  -> to APPROVED,  actors [ADMIN]
(ESCALATED, REJECT)   -> to REJECTED,  actors [ADMIN]
(APPROVED,  CLOSE)    -> to CLOSED,    actors [ADMIN, SYSTEM]
(REJECTED,  CLOSE)    -> to CLOSED,    actors [ADMIN, SYSTEM]
```

One lookup answers "is this allowed, and who may do it?". The same table produces `allowedActions` for the UI (FR-WF-04).

---

## 7. Worked scenarios

Use these as a whiteboard exercise: students say the result before you reveal it.

| # | Scenario | Result |
|---|---|---|
| S1 | Asha (USER) submits her DRAFT while she already has 1 PENDING request; limit is 1 | 409 `ACTIVE_REQUEST_LIMIT` |
| S2 | Ravi (REVIEWER) approves a PENDING request assigned to Meena (REVIEWER) | 403 `NOT_ASSIGNED` |
| S3 | Ravi approves his assigned request that was ESCALATED an hour ago | 403 `FORBIDDEN_ACTION` (only ADMIN after escalation) |
| S4 | ADMIN tries to close a PENDING request | 409 `INVALID_TRANSITION` |
| S5 | Reviewer rejects with reason "no" | 400 `VALIDATION_FAILED` (reason < 10 chars) |
| S6 | Client sends `"status": "APPROVED"` in the edit body of a DRAFT | Status is ignored; edits never change status |
| S7 | ESCALATED request is approved by ADMIN. Is `sla.breached` now false? | No. A breach is permanent (BR-09) |
| S8 | USER edits a request that a REVIEWER rejected yesterday | 409 `NOT_EDITABLE` |
| S9 | ADMIN unarchives an archived request | No such API exists (BR-11) |
| S10 | The assigned reviewer has the same PENDING request open in two tabs and clicks Approve in one and Reject in the other at the same moment | One succeeds; the other gets 409 (`CONCURRENT_MODIFICATION` if both loaded the old version, `INVALID_TRANSITION` if it reloads first) |
