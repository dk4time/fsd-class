# Stage 1 · Requirement Analysis & Database Design

**Course:** Java Full Stack (Spring Boot · MongoDB · React), see [../ROADMAP.md](../ROADMAP.md)
**Days:** D1–D2 · **Reference project:** FSD-MASTER, Enterprise Approval Workflow Management System
**Code in this stage:** none. You design first, so that every later stage only *implements* decisions already made here.

---

## Learning goals

By the end of this stage you can:

1. Read an assignment sheet in the right order: business rule → roles → records and statuses → time → everything else.
2. Write a role–permission matrix and a numbered list of business rules.
3. Draw a workflow state machine and list every transition that must be rejected.
4. Design MongoDB collections and decide, with a reason, what to **embed** and what to **reference**.
5. Plan indexes from the queries, using the ESR rule.
6. Say how each business rule is backed by the database, not only by code.
7. Write a draft API contract with a common response format and correct status codes.

## What is in this folder

```
stage-01-requirements-db-design/
├── README.md                          ← this lab sheet
├── docs/
│   ├── 01-requirement-analysis.md     actors, permissions, FRs, business rules, assumptions
│   ├── 02-workflow-state-machine.md   statuses, diagram, transition table, check order, scenarios
│   ├── 03-database-design.md          collections, embed vs reference, index plan, rule backing
│   └── 04-api-contract.md             response envelope, error codes, endpoints
├── sample-data/                       JSON for every collection (imported in Stage 2)
├── exercises/
│   ├── practice.md                    7 exercises using other FSD assignments
│   └── design-template.md             fill this in for YOUR FSD-xx
└── TRAINER-NOTES.md                   timing, prompts, answer key (remove before sharing)
```

The `.md` files use **Mermaid** diagrams. They render on GitHub, and in VS Code with the "Markdown Preview Mermaid Support" extension.

---

## Lab steps

### Day 1: Requirements and workflow

| Step | Do this | Read |
|---|---|---|
| 1 | Read the FSD-MASTER sheet once without taking notes. Then answer: what is the one thing this system must never get wrong? | Master PDF |
| 2 | List the actors. Notice that SYSTEM is an actor even though nobody logs in as it. | [01 §3](docs/01-requirement-analysis.md#3-actors) |
| 3 | Fill in the role–permission matrix yourself, then compare with ours. Look for the 🔸 conditions you missed. | [01 §4](docs/01-requirement-analysis.md#4-rolepermission-matrix) |
| 4 | Number the business rules (BR-01…). Next to each, write the HTTP code you would return. | [01 §6](docs/01-requirement-analysis.md#6-business-rules-critical) |
| 5 | Write down every question the sheet leaves open, and your decision for each. | [01 §8](docs/01-requirement-analysis.md#8-assumptions-and-decisions) |
| 6 | Draw the state machine on paper. Then build the transition table with columns: from, action, actor, to, conditions, side effects. | [02 §2–3](docs/02-workflow-state-machine.md#2-diagram) |
| 7 | List every transition that must be rejected. Check that the allowed ones add up to 9 of the 36 pairs. | [02 §4](docs/02-workflow-state-machine.md#4-transitions-that-must-always-be-rejected) |
| 8 | Walk through scenarios S1–S10 and say the result of each before you look. | [02 §7](docs/02-workflow-state-machine.md#7-worked-scenarios) |

### Day 2: Database and API design

| Step | Do this | Read |
|---|---|---|
| 9 | List the entities. For each relationship, decide embed or reference and write **why** in one line. | [03 §3](docs/03-database-design.md#3-embed-or-reference-the-decisions-with-reasons) |
| 10 | Write the field table for `users` and `requests`: type, required, rules. | [03 §4](docs/03-database-design.md#4-collections) |
| 11 | Write the 6 most frequent queries in plain English, then design one index for each with the ESR rule. | [03 §5](docs/03-database-design.md#5-index-plan) |
| 12 | For each business rule, write how the database backs it (unique index, atomic conditional update, TTL…). | [03 §6](docs/03-database-design.md#6-where-each-business-rule-is-backed-by-the-database) |
| 13 | Open `sample-data/requests.json`. Find the escalated request that was later approved. Is `sla.breached` still `true`? Why must it be? | [sample-data](sample-data/README.md) |
| 14 | Draft the API contract: envelope, error codes, endpoints with role and stage. | [04](docs/04-api-contract.md) |
| 15 | Do the exercises, then fill in the design template for **your own** FSD-xx assignment. | [exercises](exercises/practice.md) |

---

## Key ideas to remember

- **Business rule first.** It decides the schema. "One active request per user" became a counter field on `users`, a config value and an index.
- **Rules live in the backend and are backed by the database.** A rule checked only in the UI, or only by a read-then-write in code, will eventually be broken.
- **Statuses are a table, not a pile of `if`s.** The transition table is data; the same table produces `allowedActions` for the UI.
- **Embed what is read together and bounded; reference what grows or is shared.** History (≤ 6 entries) is embedded; audit logs (unbounded, immutable) are separate.
- **Index for queries, in ESR order.** Equality, then sort, then range. Every index has a cost on writes.
- **Server time and server identity only.** Dates, user id and role come from the server and the JWT, never from the request body.

---

## Exit checklist (show before moving to Stage 2)

- [ ] Role–permission matrix with conditions
- [ ] Numbered business rules, each with an HTTP status and error code
- [ ] State diagram + transition table + list of rejected transitions
- [ ] Collection field tables with an embed/reference reason for each relationship
- [ ] Index plan: each index names the query it serves
- [ ] Rule → database backing table
- [ ] Draft API contract (method, path, role, request/response shape)
- [ ] `exercises/design-template.md` filled in for **your** FSD-xx

---

## Next: Stage 2 · MongoDB CRUD, aggregation, indexing

You will import `sample-data/` into a local MongoDB and use mongosh to:
- write CRUD queries, including the atomic counter and the conditional "active request limit" update
- build dashboard aggregations
- create the indexes from the index plan, and prove each one works with `explain()`

**Install before Day 3:** MongoDB Community 8.x, **mongosh**, MongoDB Compass.
