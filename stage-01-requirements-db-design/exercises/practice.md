# Stage 1 · Practice Exercises

Each exercise uses a different FSD assignment from the General Instructions, so you practise the method rather than memorise one design. Write answers in a new file `exercises/answers-<your-name>.md`.

---

## E1 · Role–permission matrix (FSD-22 Leave Management)
**Roles:** EMPLOYEE, MANAGER · **Rule:** reject leave when the balance is insufficient.

1. List 8 capabilities (apply, cancel, view own, view team, approve, reject, view balance, adjust balance…).
2. Fill ✅ / ❌ / 🔸 for each role. For every 🔸, write the condition.
3. Which capability is the business rule attached to, and what HTTP status does it return?

---

## E2 · State machine (FSD-03 Internal Issue Tracking)
**Rule:** status must go OPEN → IN_PROGRESS → RESOLVED, with no skipping and no reverting.

1. Draw the state diagram (Mermaid or paper).
2. Write the transition table: from, action, actor, to.
3. How many of the 9 possible (from, to) pairs are allowed? List every rejected pair.
4. A client sends `PATCH /issues/7 { "status": "RESOLVED" }` on an OPEN issue. What should the API return, and why is a dedicated `/start` and `/resolve` action endpoint safer than a generic status update?

---

## E3 · Embed or reference?
For each case, answer **embed** or **reference**, with a one-line reason.

| # | Case |
|---|---|
| a | The delivery address on an order (FSD-06 inventory) |
| b | All votes on a poll that 5,000 employees can vote on (FSD-13) |
| c | The three most recent comments shown on a ticket card (FSD-24) |
| d | The room name shown in every booking row (FSD-12) |
| e | Every version of a record in a version-controlled system (FSD-43) |
| f | Audit entries for a document access system (FSD-16) |

---

## E4 · Index design (ESR)
Write one compound index for each query, in ESR order.

| # | Query |
|---|---|
| a | A REVIEWER's PENDING requests, oldest SLA due date first |
| b | All bookings for room R between 10:00 and 18:00 today, by start time (FSD-12) |
| c | A user's tickets with status OPEN or IN_PROGRESS, newest first (FSD-24) |
| d | Audit entries for a given user in the last 7 days, newest first |
| e | Count of active subscriptions per plan (FSD-29) |

Bonus: for (c), why is `{status: 1, userId: 1, createdAt: -1}` worse than putting `userId` first?

---

## E5 · Back the rule with the database
For each rule, describe (1) the service check and (2) the database mechanism that keeps the rule true under concurrent requests.

| # | Assignment | Rule |
|---|---|---|
| a | FSD-13 Polling | One vote per user per poll |
| b | FSD-07 Event Registration | Registration closes at maximum capacity |
| c | FSD-12 Room Booking | No overlapping bookings for the same room |
| d | FSD-45 Audit Log | Entries can never be edited or deleted |
| e | FSD-47 Conflict-Resolved Update | Reject updates to a record changed since it was last read |

---

## E6 · Spot the problems
A student submitted this design for the Approval Workflow. Find **at least 8 problems** and say how to fix each.

```json
// users
{ "_id": 1, "email": "Asha@Mail.com", "password": "asha123", "role": "user" }

// requests
{
  "_id": 1,
  "title": "Laptop",
  "status": "pending",
  "userRole": "USER",
  "approvedBy": "Ravi",
  "createdAt": "29/11/2026",
  "slaBreached": false,
  "history": [
    { "event": "viewed", "by": "Ravi", "when": "29/11 10:02" },
    { "event": "viewed", "by": "Ravi", "when": "29/11 10:05" },
    { "event": "edited", "by": "Asha", "when": "29/11 10:09" }
  ],
  "auditLogs": [ { "action": "approve", "user": "Ravi" } ]
}
```

---

## E7 · Your own assignment
Copy [design-template.md](design-template.md) to `exercises/design-<FSD-xx>.md` and fill in every section for the assignment you were given. Keep it: you will build it, stage by stage, alongside the master project.
