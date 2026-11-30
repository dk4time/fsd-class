# Stage 2 · Trainer Notes

> Remove this file and `TRAINER-SOLUTIONS.js` before sharing the folder with students.

## Before Day 3
- Every student machine: `mongosh --version` (2.x) and `mongosh --eval 'db.runCommand({ping:1})'` must work. Most lost time on Day 3 is installation.
- Windows: mongosh is a separate download from the MongoDB server. Add it to PATH.
- If a lab has no local MongoDB, use a free Atlas cluster: every script takes the URI as the first argument.
- Run every script once yourself on the projector machine. Script 08 takes about 10–30 seconds.

## Session plan
Timings assume about 3 hours per day.

### Day 3: CRUD and atomic patterns
| Min | Block | Notes |
|---|---|---|
| 15 | Setup + reset | Everyone runs `00`. Open one request in Compass and point to `history`, `createdBy`, `sla`, `version`. |
| 15 | Create (`01`) | Ask: "Why not `countDocuments()+1` for the request number?" (Two clients get the same number.) |
| 45 | Read (`02`) | Students type queries live. Spend time on 2.9 (null vs missing) and 2.10 (`$elemMatch`). End with 2.16: never pass client JSON into `find()`. |
| 30 | Update (`03`) | **Main idea of the stage:** in 3.1/3.2 the filter is the rule. Write the guarded update on the board. |
| 10 | Delete (`04`) | Soft delete vs archive vs deactivate. Why audit is never deleted. |
| 45 | Atomic patterns (`05`) | Draw the three SUBMIT steps on the board. Then show the two-tab race. Ask what happens if step 3 fails and there is no compensation (the counter leaks a slot forever). |
| 20 | E1–E7 | In pairs. |

### Day 4: Aggregation and indexing
| Min | Block | Notes |
|---|---|---|
| 40 | Aggregation basics (`06` 6.1–6.3, 6.8–6.12) | Write the SQL for 6.1 first. Then show `$cond` inside `$sum`. |
| 20 | Dashboard + paging (`06` 6.4, 6.5) | One pipeline, three roles: only the first `$match` changes. |
| 10 | Workload (`06` 6.7) | Starting from `requests` loses reviewers with zero open work. Demo: insert a third REVIEWER with no requests, then run a version that starts from `requests` and this one. |
| 30 | Indexes (`07`) | Unique and partial unique are the ones students reuse most in their FSD-xx. Start the TTL demo, then come back to it after 60 seconds. |
| 40 | Explain (`08`) | Read every line aloud: plan, returned, keys, docs. Have students predict the numbers before each block. |
| 15 | Validation (`09`) | Last slide: what a validator *cannot* do, and which tool covers each rule. |
| 25 | E8–E14 + start E15 | |

## Discussion prompts
- "We already have a validator. Why do we still need the service check?" (Better error messages, and rules a validator can't express.)
- "Why does ESCALATED still count as active in `activeRequestCount`?" (Assumption A-4: it still needs a decision.)
- "The escalation job finds candidates and then updates with the same filter again. Why both?" (Something may have been decided between the two steps. The guard makes the update safe; the find gives one audit entry per request.)
- "Name one rule from your own FSD-xx and the tool that backs it." (Go round the room.)

## Common mistakes
- Running a script on data a previous script already changed. Reset first.
- `find({ status: "pending" })`: case matters. Enum values are UPPER_CASE.
- Comparing dates as strings, or building dates without `Z` (local time zone).
- `$elemMatch` missing, so two conditions match *different* array elements.
- Creating an index per field and expecting compound queries to be fast.
- Reading `explain()` without `"executionStats"`: they only see the plan, not the numbers.

## Known quirks
- **mongosh and `?.[0]`:** mongosh 2.x throws "Cannot convert undefined or null to object" for optional chaining on an array index when the value is undefined (e.g. `x?.list?.[0]`). Use plain checks. Script 09 does.
- **`PROJECTION_DEFAULT` vs `PROJECTION_COVERED`:** a covered query that projects a dotted field shows `PROJECTION_DEFAULT`. `totalDocsExamined: 0` is the real proof.
- **TTL timing:** the TTL monitor runs every 60 seconds, so a document can live up to about a minute past `expiresAt`. Never use TTL for something that must disappear at an exact second.
- **Explain numbers** differ a little between MongoDB versions; the stage names and the pattern stay the same. Tested on MongoDB 7.0 with mongosh 2.14.

## Answer key
Run `TRAINER-SOLUTIONS.js` (after a reset and after script 08) for E1–E14 with output.

Notes on answers that students often get wrong:
- **E4:** `{ "history.action": "ESCALATED", status: "CLOSED" }` is enough (only REQ-2026-000008). No `$elemMatch`: the two conditions are on different fields.
- **E5:** zero-based page index 1 = the second page. 12 visible requests / 4 = 3 pages.
- **E9:** `$lookup` with `localField`/`foreignField` works on a dotted foreign field (`createdBy.userId`). The counters must always match the real count.
- **E13:** `{ status: 1, priority: 1, createdAt: -1 }`. A `{ status, createdAt }` index also avoids the SORT but examines more keys (it reads LOW/MEDIUM entries too).
- **E14:** both the projection (`_id: 0`) and the index (add `requestNo`, `sla.dueAt`) must change.
- **E15 (own FSD-xx)** by rule type:
  - Duplicates (FSD-04, 13, 14): compound unique index
  - Fixed "one active" (FSD-05, 27, 29): partial unique index
  - Capacity, quota or stock (FSD-06, 07, 32, 38): conditional `$inc` with `$expr` or a stored limit
  - Workflow (FSD-03, 10, 28, 41): guarded update on `status`
  - Overlaps (FSD-02, 09, 12, 19, 33): overlap query `start < newEnd && end > newStart`, plus an index on `{ resourceId, start }`
