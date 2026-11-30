# 04 · Testing and Troubleshooting

## Live demo script (about 15 minutes)

Start with fresh data and have Compass open on `approval_workflow_stage4` → `users`:

```bash
SEED_MODE=ALWAYS ./mvnw spring-boot:run
```

| # | Do | Point to make |
|---|---|---|
| 1 | `GET /api/users` in Swagger | Same users as Stage 3, but `data` is now a page: `content`, `page`, `totalElements` ... |
| 2 | `POST /api/users` with the example body | 201, `version: 0`. Refresh Compass: the document is there with an ObjectId `_id` and `createdAt`. |
| 3 | Stop the app (Ctrl+C), start it again (without `SEED_MODE=ALWAYS`), `GET` the new id | **Still there.** In Stage 3 it was gone. |
| 4 | `PUT` the same user twice | `version` 1, then 2. `updatedAt` moves; `createdAt` does not. |
| 5 | In Compass, **Add Data → Insert Document** with `{ "name": "Twin", "email": "asha@approvalflow.test", "role": "USER" }` | Refused: `E11000 duplicate key ... uk_users_email`. The database itself protects the rule. |
| 6 | `GET /api/users?q=ra&size=1`, then `&page=1` | Search + paging. Read the `totalPages`. |
| 7 | `GET /api/users?sort=createdAt,desc` | The user from step 2 comes first. |
| 8 | `GET /api/users?sort=passwordHash` | 400: the sort allow-list. |
| 9 | `GET /api/users/stats`, then run the pipeline from doc 03 in mongosh | Same numbers: the Java is the Stage 2 pipeline. |

## Automated tests
`./mvnw test` needs a running MongoDB. The tests use **their own database**, `approval_workflow_stage4_test`, never your class data:

```yaml
# src/test/resources/config/application.yml
spring.mongodb.uri: ${MONGODB_TEST_URI:mongodb://localhost:27017/approval_workflow_stage4_test?...}
app.seed.mode: ALWAYS      # reload the sample users whenever a test context starts
```

| Class | Tests | Checks |
|---|---|---|
| `UserApiTest` | 20 | the 15 Stage 3 tests (CRUD, envelope, validation, 404/409/405/415) plus paging, search, sort, unknown sort field, stats |
| `MongoMappingTest` | 4 | `_id` stored as ObjectId, auditing dates, the unique index without the service, `@Version` rejects a stale save, `findByEmail` |

The 15 Stage 3 tests pass against MongoDB with one change: the list is read from `data.content` instead of `data`. Stage 8 replaces "needs a running MongoDB" with Testcontainers.

## Manual checklist (Swagger or `api-tests.http`)
Start with fresh data (`SEED_MODE=ALWAYS`).

| # | Call | Expect | Got |
|---|---|---|---|
| 1 | `GET /api/users` | 200, `totalElements` 7, page 0 of 1, first is Asha Nair | |
| 2 | `?size=3` | 3 users, `totalPages` 3 | |
| 3 | `?size=3&page=1` | Meena Iyer, Priya Sharma, Ravi Kumar | |
| 4 | `?sort=role,asc&sort=name,asc&size=3` | Priya Sharma (ADMIN), Meena Iyer, Ravi Kumar | |
| 5 | `?q=RA` | Karthik Raj, Ravi Kumar | |
| 6 | `?q=reviewer&role=REVIEWER&size=1` | Meena Iyer, `totalElements` 2 | |
| 7 | `?role=USER&active=false` | Suresh Babu | |
| 8 | `?sort=passwordHash` | 400, field `sort` | |
| 9 | `?role=MANAGER` | 400, field `role` | |
| 10 | `GET /api/users/stats` | ADMIN 1/1, REVIEWER 2/2, USER 4/3 | |
| 11 | `POST` valid body | 201, real ObjectId, `createdAt` set, `version` 0 | |
| 12 | restart the app, `GET` the new id | **200: still there** (compare Stage 3, row 18) | |
| 13 | `PUT` the new user | 200, `version` 1 | |
| 14 | `POST` with email `ASHA@approvalflow.test` | 409 `EMAIL_EXISTS` | |
| 15 | Compass: insert a document with `email: "asha@approvalflow.test"` | `E11000 duplicate key` on `uk_users_email` | |
| 16 | `DELETE` the new user, then `GET` it | 200, then 404 | |
| 17 | stop MongoDB, any call | 503 `DATABASE_UNAVAILABLE` after ~5 s | |
| 18 | start MongoDB, same call | 200 without restarting the app | |

## Troubleshooting
| Symptom | Cause | Fix |
|---|---|---|
| Startup fails: `Timed out after 5000 ms while waiting for a server` | MongoDB not running, or wrong host/port | start MongoDB; check `MONGODB_URI` |
| `Command failed with error 18 (AuthenticationFailed)` | wrong user or password in the URI | fix `.env`; URL-encode special characters in the password (`@` → `%40`) |
| Atlas: `connection timed out` | your IP is not in Atlas *Network Access* | add your IP (Stage 12) |
| The list is empty after the first start | `SEED_MODE=OFF`, or the database already had an empty `users` collection | restart with `SEED_MODE=ALWAYS` |
| Startup fails with `E11000` while creating `uk_users_email` | two documents with the same email were inserted before the index existed | delete one in Compass, or restart with `SEED_MODE=ALWAYS` |
| `IndexOptionsConflict` at startup | an index with the same keys but a different name or options exists | drop it in mongosh: `db.users.dropIndex("<name>")` |
| `409 CONCURRENT_MODIFICATION` on a save | someone (or another tab) saved first | reload, then edit again |
| `409 DUPLICATE_KEY` instead of `EMAIL_EXISTS` | the unique index caught a duplicate that the service check did not see (two requests at once, or the check was removed) | this is the safety net working |
