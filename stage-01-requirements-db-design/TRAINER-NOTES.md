# Stage 1 · Trainer Notes

> Remove this file (or keep it in a private branch) before sharing the folder with students. It holds the answer key.

## Session plan

Timings assume about 3 hours of teaching per day. Scale the blocks if your day is longer; the order matters more than the minutes.

### Day 1: Requirements and workflow
| Min | Block | Notes |
|---|---|---|
| 15 | Why design first | Show a 3-hour assignment that failed because the rule was checked only in the UI. Ask: "Where would you check BR-06?" |
| 20 | Reading order (rule → roles → records → time → rest) | Do it live on the Master PDF. Students call out each part. |
| 30 | Role–permission matrix | Students fill it alone for 10 minutes first. Then reveal ours; focus on the 🔸 cells. |
| 30 | Business rules + HTTP codes | Drill: 400 vs 401 vs 403 vs 404 vs 409. Every rule gets a number and a code. |
| 15 | Assumptions | Ask "who assigns the reviewer?" The sheet does not say. Writing A-3 down is the correct answer. |
| 40 | State machine + transition table | Draw on the board. Count the 36 pairs and the 9 allowed ones together. |
| 30 | Scenarios S1–S10 | Students say the answer first. S3, S7 and S10 cause the best arguments. |

### Day 2: Database and API
| Min | Block | Notes |
|---|---|---|
| 15 | SQL vs MongoDB | Show the same design both ways (03 §1 and §8). Both are acceptable in the assignment. |
| 35 | Embed vs reference | Main question: is it read together, and is it bounded? Do E3 live. |
| 30 | Collection field tables | Go through `requests` in `sample-data/requests.json` field by field. |
| 30 | Index plan + ESR | Write queries first, then indexes. Explain why we do *not* index everything. |
| 20 | Rule → DB backing | The conditional `$inc` for BR-06 is the key moment: it is the same pattern as FSD-06/07/32/38. |
| 20 | API contract | Envelope, error codes, endpoint table with roles. Tell them it goes straight into the README. |
| 30 | E6 + start E7 | E6 in pairs, then everyone starts the template for their own FSD-xx. |

## Discussion prompts
- "If the frontend hides the Approve button, is BR-07 enforced?" (No, Postman doesn't care about buttons.)
- "Why does `activeRequestCount` exist when we could just count requests?" (A count-then-insert has a race window; a conditional `$inc` does not.)
- "Why is ARCHIVED a flag and not a seventh status?" (A-7: it keeps the sheet's lifecycle intact, and archive applies only to CLOSED.)
- "History and audit both record 'approved'. Isn't that duplication?" (Different readers, different rules: history is shown to users; audit is for ADMIN and is immutable and system-wide.)
- "Why does a USER viewing someone else's request get 403 and not 404?" Both are defensible: 404 hides that the record exists. We use 403 + a specific code for clarity; mention the trade-off.

## Common mistakes to watch for
- Starting with the login page instead of the business rule.
- Storing `role` or `userId` from the request body.
- Dates as strings, or set by the client.
- Lowercase or inconsistent enum values (`pending`, `Pending`, `PENDING`).
- One generic `PATCH /status` endpoint instead of action endpoints (`/submit`, `/approve`), which makes BR-01 hard to enforce.
- Unbounded embedded arrays (comments, votes, views, audit).
- An index on every field.

---

## Answer key

### E1 · FSD-22 Leave Management
| Capability | EMPLOYEE | MANAGER |
|---|---|---|
| Apply for leave | ✅ | ❌ (or 🔸 if managers are also employees; state the assumption) |
| Cancel leave | 🔸 own, PENDING only | ❌ |
| View own leaves | ✅ | ✅ |
| View team leaves | ❌ | 🔸 own team only |
| Approve | ❌ | 🔸 team member, PENDING, balance still sufficient |
| Reject | ❌ | 🔸 team member, PENDING, reason required |
| View balance | 🔸 own | 🔸 team |
| Adjust balance | ❌ | ❌ (ADMIN or system only) |

The rule applies on **apply** *and again on approve*: the balance may have changed in between (another leave approved). Return 409 `INSUFFICIENT_BALANCE`. Deduct the balance on approval with a conditional update: `updateOne({_id: empId, balance: {$gte: days}}, {$inc: {balance: -days}})`.

### E2 · FSD-03 Issue Tracking
- Allowed: OPEN → IN_PROGRESS (`start`), IN_PROGRESS → RESOLVED (`resolve`). That is 2 of the 6 pairs between different statuses (the 3 same-status pairs are not transitions).
- Rejected: OPEN → RESOLVED, IN_PROGRESS → OPEN, RESOLVED → OPEN, RESOLVED → IN_PROGRESS.
- `PATCH {status: "RESOLVED"}` on OPEN → 409 `INVALID_TRANSITION`. Action endpoints are safer because each endpoint has one allowed source status and one role, so there is nothing for the client to choose. A generic status field invites skipping.

### E3 · Embed or reference
| # | Answer | Reason |
|---|---|---|
| a | Embed | Snapshot at order time; must not change if the user edits their address later |
| b | Reference (separate `votes` collection) | Unbounded; needs a unique index per (poll, user) |
| c | Embed a **subset** + separate collection | Keep the latest 3 on the ticket for the card; all comments in `comments` |
| d | Extended reference `{roomId, name}` | Shown in every row; avoids a lookup |
| e | Separate `versions` collection | Unbounded; the main doc holds only the latest version |
| f | Separate collection | Unbounded, immutable, queried system-wide |

### E4 · Indexes
| # | Index | Note |
|---|---|---|
| a | `{ "assignedReviewer.userId": 1, status: 1, "sla.dueAt": 1 }` | E, E, S |
| b | `{ roomId: 1, startAt: 1 }` | E, then startAt serves both the sort and the range |
| c | `{ userId: 1, status: 1, createdAt: -1 }` | `$in` on a few statuses works like equality (MongoDB merges the sorted ranges) |
| d | `{ "actor.userId": 1, at: -1 }` | E, then `at` serves sort and range |
| e | `{ status: 1, planId: 1 }` | `$match` on status, `$group` on planId; can be covered by the index |

Bonus: both are equality fields, so either order works for *this* query. With `userId` first, the same index also serves "all tickets of a user" (index prefix). `status` has very few distinct values, so on its own it narrows little.

### E5 · Back the rule with the database
| # | Service check | Database mechanism |
|---|---|---|
| a | `existsByPollIdAndUserId` for a friendly message | Unique index `{pollId: 1, userId: 1}` on `votes`; catch the duplicate-key error → 409 |
| b | Read event, compare count with capacity | `updateOne({_id, status: "OPEN", $expr: {$lt: ["$registeredCount", "$capacity"]}}, {$inc: {registeredCount: 1}})`; 0 matched → 409 `EVENT_FULL`; plus unique `{eventId, userId}` on registrations |
| c | Overlap query: same room, `startAt < newEnd AND endAt > newStart`, not cancelled | Check-then-insert alone has a race. Options: a transaction (replica set / Atlas); serialise per room with an atomic version bump on the room document; or, with fixed slots, a unique index `{roomId, slotStart}` |
| d | No update/delete methods or endpoints | Insert-only repository; a DB user with only `insert` + `find` on the collection; optional hash chain (each entry stores the previous entry's hash) |
| e | Client sends the `version` it read | Update filter includes `version`; 0 matched → 409. Spring Data `@Version` does this for you. |

### E6 · Problems in the student design
1. `email` not lowercased and no unique index → duplicate accounts.
2. `password` stored in plain text → BCrypt hash in `passwordHash`.
3. `role: "user"` lowercase → fixed `UPPER_CASE` enum.
4. `status: "pending"` lowercase → enum `PENDING`.
5. `userRole` stored on the request → the role belongs to the user and comes from the JWT; storing it invites trusting it.
6. No `createdBy` → nobody owns the request, so BR-03 can't be checked.
7. `approvedBy: "Ravi"` (a name only) → `{userId, name}`; names are not unique.
8. `approvedBy` is set while status is `pending` → inconsistent; `decision` is set only by the approve/reject transition.
9. `createdAt` as a client-formatted string → server-set UTC `Date`.
10. `history` records views → unbounded; history holds status changes only.
11. `history.when` strings with no year or time zone → `Date`.
12. `auditLogs` embedded → unbounded, deleted with the request, not searchable system-wide; must be a separate append-only collection.
13. `slaBreached` with no `dueAt` → the breach cannot be computed; store `sla: {dueAt, breached, breachedAt}`.
14. No `version` → lost updates when two people act at once.
15. Integer `_id`s chosen by hand → collisions; use ObjectId, plus a separate human `requestNo` from a counter.

Any 8 of these is a pass.
