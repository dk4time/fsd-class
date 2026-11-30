# Stage 4 · Practice Exercises

Work in your own copy of `backend/`. After each exercise: `./mvnw test` must still pass.

---

## Day 7

**E1 · A derived query.** Add `GET /api/users/by-email?email=...` that returns one user, or 404 if nobody has that email. Use the existing `findByEmail`, and normalise the email the same way as create does (`ASHA@approvalflow.test` must find Asha).

**E2 · The Stage 3 rule on MongoDB.** Bring back the Stage 3 exercise "keep at least one active ADMIN" (`LAST_ADMIN`, 409). This time do **not** load every user: add a derived query to `UserRepository` that counts the other active ADMINs, and write down the mongosh query Spring runs for it.

**E3 · Prove the index.** In mongosh (`use approval_workflow_stage4`), run `explain("executionStats")` for the query behind `GET /api/users?role=USER&active=true`. Which index does it use? Then do the same for `?q=ra`. Explain the difference. *Hint: Stage 2 doc 03.*

## Day 8

**E4 · A date-range filter.** Add optional `createdFrom` and `createdTo` parameters (dates such as `2026-10-02`) to `GET /api/users`. `createdFrom` is inclusive, `createdTo` includes the whole day. `?createdFrom=2026-10-02&createdTo=2026-10-02` returns Asha and Karthik.
- `createdFrom=abc` must give 400 with the parameter name.
- `createdFrom` after `createdTo` must give 400 `VALIDATION_FAILED` with field `createdFrom`.

**E5 · A second aggregation.** Add `GET /api/users/stats/monthly`: how many users were created per month, as `[{ "month": "2026-10", "count": 7 }, ...]`, oldest first. Write the mongosh pipeline first, then the Java.

**E6 · Discussion: two codes for one rule.** A duplicate email gives `EMAIL_EXISTS` from the service check, but `DUPLICATE_KEY` when the unique index catches it. Should the client see two different codes for the same problem? Change `UserService` so that both cases return `EMAIL_EXISTS`, and say in two lines why the service check is still worth keeping.

**E7 · Your own FSD-xx.** Move your Stage 3 project to MongoDB:
- your main record is a `@Document` with auditing, stored in its own database
- one unique (or partial unique) index that backs your critical rule, created at startup
- the list endpoint has at least two optional filters, a keyword search, paging and an allow-listed sort
- one aggregation endpoint your dashboard will need
