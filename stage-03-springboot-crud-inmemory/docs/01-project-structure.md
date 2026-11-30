# 01 · Project Structure and Layers

## Package layout (package by feature, layers inside)

```
com.fsd.approvalworkflow
├── ApprovalWorkflowApplication.java     entry point
├── config/                              Clock bean, OpenAPI (Swagger) info
├── common/                              shared by every feature, copied unchanged into every later stage
│   ├── response/   ApiResponse, FieldErrorDetail          the common envelope
│   ├── exception/  ErrorCode, ApiException + 3 subclasses, GlobalExceptionHandler
│   ├── validation/ @ValueOfEnum + validator               custom constraint
│   └── util/       IdGenerator                            (Stage 3 only)
└── user/                                the "users" feature
    ├── controller/  UserController       HTTP in/out
    ├── dto/         UserPayload, UserResponse
    ├── mapper/      UserMapper           DTO ↔ model
    ├── model/       User, Role
    ├── service/     UserService          the business rules
    ├── repository/  UserRepository (interface), InMemoryUserRepository (Stage 3 only)
    └── seed/        UserSeeder           (Stage 3 only)
```

**Why package by feature?** Everything about users sits in one folder. Later stages add `auth/` (login) and `request/` (the approval workflow), each as its own folder with the same seven sub-packages, and none of them touches the others' files.

## The layers and their rules

```mermaid
flowchart LR
    C[Client<br/>Swagger / Postman / React] -->|JSON| CT[Controller]
    CT -->|UserPayload| S[Service]
    S -->|User| R[Repository]
    R --> DB[(In-memory map<br/>→ MongoDB in Stage 4)]
    S -.->|throws ApiException| H[GlobalExceptionHandler]
    CT -.->|validation errors| H
    H -->|ApiResponse error| C
    CT -->|ApiResponse ok| C
```

| Layer | Class | Does | Must NOT |
|---|---|---|---|
| Controller | `UserController` | map URL + method, `@Valid` the body, call one service method, wrap the result in `ApiResponse` | contain business rules, touch the repository, catch exceptions |
| DTO | `UserPayload`, `UserResponse` | define what the API accepts and returns | be stored |
| Service | `UserService` | business rules (unique email), server-owned values (id, dates) | know about HTTP (no `HttpServletRequest`, no `ResponseEntity`) |
| Mapper | `UserMapper` | copy fields between DTO and model, trim, lower-case the email | make decisions |
| Repository | `UserRepository` | save, load, delete | contain rules |
| Model | `User` | the stored shape | be returned directly to clients |

## Every request, step by step

Every call takes the same path: **Controller** (check the input's shape) → **Service** (rules) → **Repository** (storage) → back up as an `ApiResponse`. If anything fails, an exception goes to **GlobalExceptionHandler**, which sends the error in the same envelope. The sections below follow each HTTP method through the code.

| Method | URL | Controller method | Service method | Success |
|---|---|---|---|---|
| `POST` | `/api/users` | `create` | `create` | 201 "User created" |
| `GET` | `/api/users?role=&active=` | `list` | `list` | 200 "N user(s) found" |
| `GET` | `/api/users/{id}` | `get` | `get` | 200 "User fetched" |
| `PUT` | `/api/users/{id}` | `update` | `update` | 200 "User updated" |
| `DELETE` | `/api/users/{id}` | `delete` | `delete` | 200 "User deleted" |
| `PATCH` | `/api/users/{id}/status` | (exercise E4) | (exercise E4) | 200 "User status changed" |

A good debugger exercise: put a breakpoint in the service method, send the call from Swagger, and step through each arrow below.

### 1. `POST /api/users`: create a user

```mermaid
sequenceDiagram
    participant Client
    participant Controller as UserController
    participant Service as UserService
    participant Mapper as UserMapper
    participant Repository as InMemoryUserRepository
    participant Handler as GlobalExceptionHandler
    Client->>Controller: POST /api/users + JSON body
    Controller->>Controller: @Valid on UserPayload (name, email, role)
    alt invalid body
        Controller-->>Handler: MethodArgumentNotValidException
        Handler-->>Client: 400 VALIDATION_FAILED + errors[]
    end
    Controller->>Service: create(payload)
    Service->>Repository: findByEmail("lakshmi@approvalflow.test")
    alt email already used
        Service-->>Handler: BusinessRuleException(EMAIL_EXISTS)
        Handler-->>Client: 409 EMAIL_EXISTS
    end
    Service->>Service: new User(), active = true
    Service->>Mapper: applyPayload(payload, user)
    Mapper-->>Service: name trimmed, email lower-cased, role = Role.USER
    Service->>Service: createdAt = updatedAt = clock.instant()
    Service->>Repository: save(user)
    Repository->>Repository: id is null → IdGenerator.newId(), store a copy
    Repository-->>Service: saved copy (with id)
    Service->>Mapper: toResponse(saved)
    Service-->>Controller: UserResponse
    Controller-->>Client: 201 ApiResponse.created("User created", data)
```

| | Example |
|---|---|
| Request | `POST /api/users` with `{ "name": "  Lakshmi Rao ", "email": "Lakshmi@ApprovalFlow.test", "role": "USER" }` |
| Success | **201** `{ "success": true, "status": 201, "message": "User created", "data": { "id": "6b0cc02d00000000007f6547", "name": "Lakshmi Rao", "email": "lakshmi@approvalflow.test", "role": "USER", "active": true, "createdAt": "…", "updatedAt": "…" } }` |
| Errors | 400 `VALIDATION_FAILED` (bad body) · 400 `MALFORMED_REQUEST` (broken JSON) · 409 `EMAIL_EXISTS` · 415 (not JSON) |

**Points to notice:** the server makes the `id` and the dates; `"id"` or `"createdAt"` in the body are ignored. `@ResponseStatus(HttpStatus.CREATED)` makes the HTTP status 201, matching `status` in the body.

### 2. `GET /api/users`: list users (optional filters)

```mermaid
sequenceDiagram
    participant Client
    participant Controller as UserController
    participant Service as UserService
    participant Repository as InMemoryUserRepository
    participant Handler as GlobalExceptionHandler
    Client->>Controller: GET /api/users?role=REVIEWER&active=true
    Controller->>Controller: @ValueOfEnum on role, convert active to Boolean
    alt role=MANAGER
        Controller-->>Handler: HandlerMethodValidationException
        Handler-->>Client: 400 VALIDATION_FAILED, field "role"
    else active=maybe
        Controller-->>Handler: MethodArgumentTypeMismatchException
        Handler-->>Client: 400 MALFORMED_REQUEST
    end
    Controller->>Service: list(Role.REVIEWER, true)
    Service->>Repository: findAll()
    Repository-->>Service: copies of all users
    Service->>Service: filter by role, filter by active, sort by name
    Service-->>Controller: List of UserResponse
    Controller-->>Client: 200 ApiResponse.ok("2 user(s) found", data)
```

| | Example |
|---|---|
| Request | `GET /api/users?role=REVIEWER` (both parameters are optional; none = all users) |
| Success | **200** `{ "message": "2 user(s) found", "data": [ { "name": "Meena Iyer", "role": "REVIEWER", … }, { "name": "Ravi Kumar", … } ] }` |
| Errors | 400 `VALIDATION_FAILED` (`role=MANAGER`) · 400 `MALFORMED_REQUEST` (`active=maybe`) |

**Points to notice:** a filter that is `null` is skipped. An empty result is still **200** with `data: []`, not a 404. Filtering a whole list in Java is fine for 7 users; Stage 4 moves it into the MongoDB query.

### 3. `GET /api/users/{id}`: one user

```mermaid
sequenceDiagram
    participant Client
    participant Controller as UserController
    participant Service as UserService
    participant Repository as InMemoryUserRepository
    participant Handler as GlobalExceptionHandler
    Client->>Controller: GET /api/users/6744b0a1f1a2b3c4d5e6f001
    Controller->>Controller: @Pattern on id (24 hex characters)
    alt id = "abc"
        Controller-->>Handler: HandlerMethodValidationException
        Handler-->>Client: 400 VALIDATION_FAILED, field "id"
    end
    Controller->>Service: get(id)
    Service->>Repository: findById(id)
    alt not found
        Service-->>Handler: ResourceNotFoundException("User", id)
        Handler-->>Client: 404 NOT_FOUND "User not found: …"
    end
    Repository-->>Service: copy of the stored user
    Service-->>Controller: UserResponse
    Controller-->>Client: 200 ApiResponse.ok("User fetched", data)
```

| | Example |
|---|---|
| Request | `GET /api/users/6744b0a1f1a2b3c4d5e6f001` |
| Success | **200** `{ "message": "User fetched", "data": { "id": "6744b0a1f1a2b3c4d5e6f001", "name": "Priya Sharma", "role": "ADMIN", "active": true, … } }` |
| Errors | 400 `VALIDATION_FAILED` (`/abc`) · 404 `NOT_FOUND` (`/aaaaaaaaaaaaaaaaaaaaaaaa`: right format, no such user) |

**Points to notice:** "badly formed id" (400) and "no such user" (404) are different answers. The 400 comes from the controller before the service runs.

### 4. `PUT /api/users/{id}`: update a user

```mermaid
sequenceDiagram
    participant Client
    participant Controller as UserController
    participant Service as UserService
    participant Repository as InMemoryUserRepository
    participant Handler as GlobalExceptionHandler
    Client->>Controller: PUT /api/users/6744…f005 + JSON
    Controller->>Controller: @Pattern on id, @Valid on body
    alt invalid input
        Controller-->>Handler: validation exception
        Handler-->>Client: 400 VALIDATION_FAILED + errors[]
    end
    Controller->>Service: update(id, payload)
    Service->>Repository: findById(id)
    Repository-->>Service: copy of the stored user (or empty → 404)
    Service->>Repository: findByEmail(new email)
    Repository-->>Service: someone else has it? → 409 EMAIL_EXISTS
    Service->>Service: mapper.applyPayload, set updatedAt
    Service->>Repository: save(user)
    Service-->>Controller: UserResponse
    Controller-->>Client: 200 ApiResponse.ok("User updated", data)
```

| | Example |
|---|---|
| Request | `PUT /api/users/6744b0a1f1a2b3c4d5e6f005` with `{ "name": "Karthik Raj", "email": "karthik@approvalflow.test", "role": "REVIEWER" }` |
| Success | **200** `{ "message": "User updated", "data": { "name": "Karthik Raj", "role": "REVIEWER", "active": true, "updatedAt": "…" } }` |
| Errors | 400 `VALIDATION_FAILED` · 404 `NOT_FOUND` · 409 `EMAIL_EXISTS` (the new email belongs to someone else) |

**Points to notice:** `PUT` sends the **whole** editable record (name, email and role are all required). `active` is the exception: if it is missing, it stays as it was. Keeping your own email is fine: the check skips your own id. `createdAt` never changes; `updatedAt` does.

### 5. `DELETE /api/users/{id}`: remove a user

```mermaid
sequenceDiagram
    participant Client
    participant Controller as UserController
    participant Service as UserService
    participant Repository as InMemoryUserRepository
    participant Handler as GlobalExceptionHandler
    Client->>Controller: DELETE /api/users/6744b0a1f1a2b3c4d5e6f007
    Controller->>Controller: @Pattern on id
    Controller->>Service: delete(id)
    Service->>Repository: findById(id)
    alt not found
        Service-->>Handler: ResourceNotFoundException
        Handler-->>Client: 404 NOT_FOUND
    end
    Service->>Repository: deleteById(id)
    Repository->>Repository: store.remove(id)
    Service-->>Controller: (nothing)
    Controller-->>Client: 200 ApiResponse.ok("User deleted", null)
```

| | Example |
|---|---|
| Request | `DELETE /api/users/6744b0a1f1a2b3c4d5e6f007` (no body) |
| Success | **200** `{ "success": true, "status": 200, "message": "User deleted", "data": null }` |
| Errors | 400 `VALIDATION_FAILED` (bad id) · 404 `NOT_FOUND` (no such user, including a second `DELETE` of the same id) |

**Points to notice:** the service loads the user first, so a missing user gives a clear 404 instead of silently doing nothing. This stage deletes for real (hard delete); the real project deactivates users instead (exercise E4). Why 200 with a body and not 204? See exercise E6.

### 6. `PATCH`: change one part of a user

**There is no `PATCH` endpoint in this stage yet.** Calling one shows how Spring answers in the envelope:

| Call | Response | Why |
|---|---|---|
| `PATCH /api/users` | 405 `METHOD_NOT_ALLOWED` "Method PATCH is not supported for /api/users" | the URL exists (GET, POST), but not with PATCH |
| `PATCH /api/users/6744…f005` | 405 `METHOD_NOT_ALLOWED` | the URL exists (GET, PUT, DELETE), but not with PATCH |
| `PATCH /api/users/6744…f005/status` | 404 `NOT_FOUND` "No endpoint PATCH /api/users/…/status" | no controller has this URL at all |

**`PUT` vs `PATCH`:** `PUT` replaces the whole editable record, so the client sends every field. `PATCH` changes **one part** and the client sends only that part, for example `{ "active": false }`.

Exercise **E4** adds `PATCH /api/users/{id}/status`. After E4 the flow is:

```mermaid
sequenceDiagram
    participant Client
    participant Controller as UserController
    participant Service as UserService
    participant Repository as InMemoryUserRepository
    participant Handler as GlobalExceptionHandler
    Client->>Controller: PATCH /api/users/6744…f005/status + { "active": false }
    Controller->>Controller: @Pattern on id, @Valid on StatusPayload (@NotNull active)
    alt body is {}
        Controller-->>Handler: MethodArgumentNotValidException
        Handler-->>Client: 400 VALIDATION_FAILED, field "active"
    end
    Controller->>Service: changeStatus(id, false)
    Service->>Repository: findById(id)
    Repository-->>Service: copy of the stored user (or empty → 404)
    Service->>Service: user.setActive(false), set updatedAt
    Service->>Repository: save(user)
    Service-->>Controller: UserResponse
    Controller-->>Client: 200 ApiResponse.ok("User status changed", data)
```

| | Example (after E4) |
|---|---|
| Request | `PATCH /api/users/6744b0a1f1a2b3c4d5e6f005/status` with `{ "active": false }` |
| Success | **200** `{ "message": "User status changed", "data": { "name": "Karthik Raj", "active": false, … } }` |
| Errors | 400 `VALIDATION_FAILED` (`{}`) · 404 `NOT_FOUND` |

**Points to notice:** the name, email and role are not sent and do not change. The body DTO is a separate, tiny `StatusPayload`, because a PATCH has its own contract.

### What every flow has in common

| Step | Where | Fails with |
|---|---|---|
| 1. Is the input well formed? (`@Valid`, `@Pattern`, `@ValueOfEnum`, JSON) | Controller (Spring does it) | 400 `VALIDATION_FAILED` / `MALFORMED_REQUEST`, 415 |
| 2. Does the record exist? | Service → `load(id)` | 404 `NOT_FOUND` |
| 3. Do the business rules allow it? | Service → `requireEmailFree` | 409 `EMAIL_EXISTS` |
| 4. Save and answer | Repository, then `ApiResponse.ok/created` | — |

The controller never catches an exception and never builds an error itself. That is the job of `GlobalExceptionHandler`, which keeps every error in the same envelope.

## Why DTOs instead of returning the model?
1. **Security:** the payload has only `name, email, role, active`. A client cannot set `id` or `createdAt`, because those fields do not exist in the DTO. Extra JSON fields are ignored.
2. **Freedom to change:** in Stage 5 the model gets a `passwordHash`. It will never appear in a response, because `UserResponse` does not have it.
3. **Clear contract:** Swagger documents the DTOs, which is exactly what clients send and receive.

## What changes in later stages (and what doesn't)
| Stage | Replaced | Unchanged |
|---|---|---|
| 4 | `InMemoryUserRepository` → `MongoRepository`; `IdGenerator` and `UserSeeder` removed | controller, DTOs, mapper, service rules, envelope, errors |
| 5 | users get a password, login and JWT | `common/`, the user CRUD structure |
| 6 | adds the approval `request/` feature with the same seven sub-packages | `common/`, `user/` |
