# Stage 4 · Spring Boot + MongoDB: Pagination, Search, Filter, Sort

**Course:** Java Full Stack (Spring Boot · MongoDB · React), see [../ROADMAP.md](../ROADMAP.md)
**Days:** D7–D8 · **Builds on:** Stage 3 (the user API, unchanged), Stage 2 (queries, indexes, aggregation)
**Stack:** Java 21 · Spring Boot 4.1 · Spring Data MongoDB 5.1 · MongoDB 7.0+

> **Same API, real database.** This is the Stage 3 user API with the in-memory map replaced by MongoDB. The controller, the envelope, the error handling, the validation and the email rule are the same code. Data now survives restarts, and the list endpoint learns paging, search and sorting.

---

## Learning goals

By the end of this stage you can:

1. Map a Java class to a MongoDB collection (`@Document`, `@Id`, auditing, `@Version`).
2. Keep the connection string out of the code (`MONGODB_URI`, `.env`, `.env.example`).
3. Use `MongoRepository` and derived queries (`findByEmail`) for simple access.
4. Use `MongoTemplate` + `Criteria` for a search with optional filters, and add pagination and safe sorting.
5. Back a business rule with a unique index, and turn database errors into clean API errors.
6. Write a Stage 2 aggregation pipeline in Java.

## The API

The five Stage 3 endpoints, plus one:

| Method | URL | New in Stage 4 |
|---|---|---|
| `GET` | `/api/users?role=&active=&q=&page=0&size=10&sort=name,asc` | returns a **page**; `q` searches name and email; `sort` on name, email, role, createdAt |
| `GET` | `/api/users/stats` | **new**: total and active users per role (an aggregation) |
| `POST`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}` | | unchanged; responses now include `version` |

## What is in this folder

```
stage-04-springboot-mongodb/
├── README.md                          ← this lab sheet
├── backend/
│   ├── .env.example                   copy to .env (git-ignored)
│   ├── api-tests.http                 28 ready-made calls (1–19 = Stage 3, 20–28 = new)
│   └── src/main/
│       ├── java/.../common/database/   DatabaseInitializer (sample users + indexes), SeedProperties
│       ├── java/.../common/paging/     PageResponse
│       ├── java/.../user/repository/   UserRepository (MongoRepository) + UserSearchRepositoryImpl (Criteria, Aggregation)
│       └── resources/sample-data/      users.json, loaded on first start
├── docs/
│   ├── 01-from-memory-to-mongodb.md    what changed, mapping, @Version, config, startup
│   ├── 02-search-filter-sort-paging.md parameters, Criteria, sort allow-list, paging
│   ├── 03-aggregation-in-spring.md     the stats pipeline, mongosh vs Java
│   └── 04-testing-and-troubleshooting.md live demo, automated tests, 18-row checklist, common errors
├── exercises/practice.md               7 exercises + "apply to your FSD-xx"
└── TRAINER-NOTES.md                    timing, prompts, solutions (remove before sharing)
```

---

## Run it

1. Start MongoDB (as in Stage 2), then check it responds:

```bash
mongosh --eval 'db.runCommand({ ping: 1 })'
```

2. From `backend/`, create your settings file (the default values work for a local MongoDB):

```bash
cp .env.example .env
```

3. Start the app:

```bash
./mvnw spring-boot:run
```

The log should show:
```
Loaded sample data into 'approval_workflow_stage4' (7 users)
Indexes ready on 'users': [_id_, uk_users_email, ix_users_role_active]
```

4. Open http://localhost:8080/swagger-ui.html, and in Compass open the `approval_workflow_stage4` database → `users`.

**Why its own database?** `approval_workflow_stage4` keeps this stage's users apart from the Stage 2 data in `approval_workflow`, so you can practise freely without breaking the Stage 2 scripts.

**Reset the data to the samples at any time:** set `SEED_MODE=ALWAYS` in `.env`, restart, then set it back to `IF_EMPTY`.

**Run the tests** (they need MongoDB and use their own `approval_workflow_stage4_test` database):

```bash
./mvnw test
```

---

## Lab steps

### Day 7: Persistence

| Step | Do this | Read |
|---|---|---|
| 1 | Compare Stage 3 and Stage 4 file by file. Which files did not change at all? | [01 table](docs/01-from-memory-to-mongodb.md#what-changed-file-by-file) |
| 2 | Run the app. In Compass, find the 7 users and the two indexes the startup created. | [01 startup](docs/01-from-memory-to-mongodb.md#startup-databaseinitializer) |
| 3 | Create a user in Swagger, restart the app, and get it again. Compare with Stage 3, checklist row 18. | |
| 4 | In Compass, look at the new document: `_id` (ObjectId), `createdAt`, `version`, `_class`. | [01 mapping](docs/01-from-memory-to-mongodb.md#mapping-annotations) |
| 5 | In Compass, insert a user with an existing email. Which index stops it? Now remove the email check from `UserService` and do the same through the API: what comes back? Put the check back. | [01 unique index](docs/01-from-memory-to-mongodb.md#the-email-rule-twice) |
| 6 | Run `MongoMappingTest.staleSaveIsRejectedByVersion` and connect it to the Stage 2 guarded update with `version`. | [01 @Version](docs/01-from-memory-to-mongodb.md#optimistic-locking-with-version) |
| 7 | Stop MongoDB, call the API (503), start it, call again (200). | [04](docs/04-testing-and-troubleshooting.md) |
| 8 | Exercises E1–E3. | [practice](exercises/practice.md) |

### Day 8: Search, sort, paging, stats

| Step | Do this | Read |
|---|---|---|
| 9 | Run calls 20–26 in `api-tests.http`. For each, write the Stage 2 mongosh query it becomes. | [02](docs/02-search-filter-sort-paging.md) |
| 10 | Turn on MongoTemplate DEBUG logging (in `application.yml`) and watch the query for `?q=ra&role=USER&sort=createdAt,desc`. | `application.yml` |
| 11 | Explain why `_id` is always added to the sort, and why `sort=passwordHash` is refused. | [02 sorting](docs/02-search-filter-sort-paging.md#sorting) |
| 12 | Compare `GET /api/users/stats` with the same pipeline in mongosh. | [03](docs/03-aggregation-in-spring.md) |
| 13 | Work through the 18-row checklist. | [04 checklist](docs/04-testing-and-troubleshooting.md#manual-checklist-swagger-or-api-teststhttp) |
| 14 | Exercises E4–E7. | [practice](exercises/practice.md) |

---

## Key ideas to remember

- **Interfaces paid off.** `UserRepository` changed implementation and `UserService` barely noticed.
- **Let the framework own the bookkeeping.** Auditing sets the dates; `@Version` counts changes and rejects stale saves.
- **A rule in the service, backed by the database.** The service check gives a clear message; the unique index makes it impossible to break, even under load.
- **One search method, optional pieces.** Add a Criteria only when its parameter is present.
- **Never trust sort fields.** Use an allow-list and add a tie-breaker.
- **Database problems are API errors too:** 409 for a conflict or duplicate, 503 when the database is unreachable, never a raw 500 with a stack trace.

---

## Exit checklist

- [ ] App runs against MongoDB; data survives a restart
- [ ] Can explain every annotation on `User`
- [ ] `MONGODB_URI` comes from `.env`; `.env` is not committed
- [ ] Every row of the 18-row checklist passes
- [ ] Can show, with `explain()`, which index a list query uses (E3)
- [ ] `./mvnw test` passes (24 tests)
- [ ] Your own FSD-xx stores its main record in MongoDB with paged search (E7)

---

## Next: Stage 5 · Security (JWT)

Registration, login with BCrypt and JWT, an HttpOnly cookie, role checks on every endpoint, logout with a token blacklist (TTL index), and 401/403 in the same envelope.
