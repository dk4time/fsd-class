# Stage 3 · Spring Boot CRUD (In-Memory)

**Course:** Java Full Stack (Spring Boot · MongoDB · React), see [../ROADMAP.md](../ROADMAP.md)
**Days:** D5–D6 · **Builds on:** Stage 1 (users and roles, error codes), Stage 2 (CRUD thinking)
**Stack:** Java 21 · Spring Boot 4.1 · springdoc-openapi 3.2 · Maven (wrapper included)

> **One model, every layer.** This stage builds a complete REST API for **one** thing: users, with the three roles `USER`, `REVIEWER` and `ADMIN`. One small model lets you see every layer clearly, from the URL to storage and back, without workflow rules getting in the way. Approval requests and the workflow come back in the later stages, built on exactly this structure.

> **Storage is a temporary in-memory map.** Data is lost on every restart, and the final project must not store data this way (General Instructions, rule 2). Stage 4 swaps the storage for MongoDB without touching the controller or the rules.

---

## Learning goals

By the end of this stage you can:

1. Structure a Spring Boot API in layers (controller → service → repository) and say what belongs in each.
2. Separate DTOs (what the API accepts and returns) from the model (what is stored).
3. Return one common response envelope for every success and every error.
4. Throw meaningful exceptions from services and turn them into the right HTTP status in **one** `@RestControllerAdvice`.
5. Validate bodies, path variables and query parameters with Bean Validation, including a custom constraint.
6. Enforce a business rule in the service (one account per email) with its own error code.
7. Document and test every endpoint in Swagger UI.

## The API

| Method | URL | Does | Success |
|---|---|---|---|
| `POST` | `/api/users` | create a user | 201 |
| `GET` | `/api/users?role=REVIEWER&active=true` | list users, optional filters, sorted by name | 200 |
| `GET` | `/api/users/{id}` | one user | 200 |
| `PUT` | `/api/users/{id}` | change name, email, role (and optionally `active`) | 200 |
| `DELETE` | `/api/users/{id}` | remove a user | 200 |

Body for `POST` and `PUT`:

```json
{ "name": "Lakshmi Rao", "email": "lakshmi@approvalflow.test", "role": "USER", "active": true }
```

## What is in this folder

```
stage-03-springboot-crud-inmemory/
├── README.md                       ← this lab sheet
├── backend/                        the Spring Boot project (open this folder in your IDE)
│   ├── pom.xml, mvnw, mvnw.cmd     Maven + wrapper (no Maven install needed)
│   ├── api-tests.http              19 ready-made calls (IntelliJ / VS Code REST Client)
│   └── src/
│       ├── main/java/com/fsd/approvalworkflow/   see docs/01-project-structure.md
│       │   ├── common/   envelope, error codes, exception handler, @ValueOfEnum   (shared, reused in every stage)
│       │   ├── config/   Clock, Swagger info
│       │   └── user/     controller · dto · mapper · model · repository · service · seed
│       ├── main/resources/application.yml
│       └── test/java/...                         15 API tests
├── docs/
│   ├── 01-project-structure.md     packages, layers, every HTTP method step by step, DTO vs model
│   ├── 02-response-and-errors.md   envelope, ErrorCode, exception handler mapping
│   ├── 03-validation.md            Bean Validation, custom constraint, where checks belong
│   └── 04-swagger-testing.md       live demo script + an 18-row checklist
├── exercises/practice.md           8 exercises + "apply to your FSD-xx"
├── TRAINER-NOTES.md                timing, prompts, solutions (remove before sharing)
└── TRAINER-BUILD-GUIDE.md          build backend/ from an empty folder, file by file, with checkpoints (trainer copy)
```

---

## Run it

Requires **JDK 21** (`java -version`). From the `backend` folder:

```bash
./mvnw spring-boot:run
```

On Windows use `mvnw.cmd spring-boot:run`. The first run downloads Maven and the dependencies, which takes a few minutes.

Then open **http://localhost:8080/swagger-ui.html**.

The log should show:
```
INFO  UserSeeder : Seeded 7 sample users in memory (Stage 3)
```

Run the tests:

```bash
./mvnw test
```

---

## Lab steps

### Day 5: Structure, response envelope, errors

| Step | Do this | Read |
|---|---|---|
| 1 | Run the app, open Swagger, call `GET /api/users`. Name each field of the envelope. | [04](docs/04-swagger-testing.md) |
| 2 | Open the project in the IDE. For each package under `user/`, say which layer it is and what it must not do. | [01](docs/01-project-structure.md) |
| 3 | Follow `PUT /api/users/{id}` from controller to repository and back, using the debugger with a breakpoint in `UserService.update`. | [01 step by step](docs/01-project-structure.md#4-put-apiusersid-update-a-user) |
| 4 | Read `ApiResponse` and `ErrorCode`. Why does a service pick a *code* and never a status number? | [02](docs/02-response-and-errors.md) |
| 5 | Read `GlobalExceptionHandler` top to bottom. Trigger each handler from Swagger or `api-tests.http` (404, 405, 415, malformed JSON). | [02 mapping table](docs/02-response-and-errors.md#what-the-handler-maps) |
| 6 | In `InMemoryUserRepository`, delete the `.copy()` calls. In `UserService.update`, move `requireEmailFree(...)` below `mapper.applyPayload(...)`. Now `PUT` Karthik with a new name and Asha's email: you get 409, but `GET` Karthik shows the new name. Why? Undo both changes. | code comments |
| 7 | Exercises E1–E3. | [practice](exercises/practice.md) |

### Day 6: Validation, rules, Swagger testing

| Step | Do this | Read |
|---|---|---|
| 8 | Send `{"name":"A"}` and read the 3 field errors. Remove `@Valid` from `create()`, try again, explain the result, then put it back. | [03](docs/03-validation.md) |
| 9 | Read `@ValueOfEnum` and its validator. Why is `role` a `String` in the DTO but a `Role` in the model? | [03 custom constraint](docs/03-validation.md#the-custom-constraint-valueofenum) |
| 10 | Read `UserService`. Find the one business rule. Why is it checked in the service and not with a Bean Validation annotation? | [03](docs/03-validation.md#three-places-three-jobs) |
| 11 | Work through the 18-row checklist. Fill in the "Got" column. | [04 checklist](docs/04-swagger-testing.md#test-checklist-fill-in-the-got-column) |
| 12 | Run `./mvnw test`, then break the rule on purpose (remove the email check) and watch a test fail. | `src/test` |
| 13 | Exercises E4–E8. | [practice](exercises/practice.md) |

---

## Key ideas to remember

- **Thin controller, rich service.** The controller reads input and wraps output. Every rule lives in the service, so every caller is checked the same way.
- **DTO in, DTO out.** The client can only send what the DTO has; the server sets the id and the dates.
- **Throw, don't return error objects.** Services throw `ApiException` subclasses with an `ErrorCode`; one handler builds every error response.
- **Same envelope for everything,** including Spring's own errors (404 for a bad URL, 405, 415) and unexpected 500s.
- **Validate the shape at the edge, the rules in the service.** `@Valid` for format; the service for anything that needs to look at stored data (is the email taken?).
- **Program to an interface.** `UserRepository` is an interface, so Stage 4 swaps the in-memory map for MongoDB without touching the service.

---

## Exit checklist

- [ ] App runs; Swagger shows 5 endpoints with examples
- [ ] Can explain each layer's job and what it must not do
- [ ] Every error in the 18-row checklist returns the envelope with the right `status` and `code`
- [ ] Can add a new validated field from DTO to model to response (E2)
- [ ] Can add a new business rule with its own error code (E3)
- [ ] `./mvnw test` passes
- [ ] Your own FSD-xx main record has the same CRUD structure (E8)

---

## Next: Stage 4 · Spring Boot + MongoDB

`InMemoryUserRepository` is replaced by Spring Data MongoDB. The list endpoint gains pagination, keyword search and sorting, the email rule is backed by a unique index, and a small statistics endpoint runs a Stage 2 aggregation. The controller, the envelope and the error handling stay as they are.

**Before Day 7:** MongoDB running locally (from Stage 2).
