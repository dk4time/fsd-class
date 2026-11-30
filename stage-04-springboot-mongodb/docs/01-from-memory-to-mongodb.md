# 01 · From In-Memory to MongoDB

## What changed, file by file
| File | Stage 3 | Stage 4 |
|---|---|---|
| `pom.xml` | — | `spring-boot-starter-data-mongodb` |
| `application.yml` | — | `spring.mongodb.uri: ${MONGODB_URI:...}`, `.env` import, paging limits, `app.seed.mode` |
| `UserRepository` | our interface + `InMemoryUserRepository` | `extends MongoRepository<User, String>` + `findByEmail`, plus a custom part for search and stats |
| `User` | plain class + `copy()` | `@Document`, `@Id`, `@CreatedDate`, `@LastModifiedDate`, `@Version`; `copy()` removed |
| `UserSeeder`, `IdGenerator` | in-memory demo data, fake ObjectIds | **deleted**: `DatabaseInitializer` loads `users.json`; MongoDB creates ids |
| `UserService` | sets dates with a `Clock`; filters the list in Java | auditing sets the dates; `list()` searches, sorts and pages in MongoDB; new `stats()` |
| `UserController` | list returns `List<UserResponse>` | list takes `q`, `page`, `size`, `sort` and returns a page; new `/stats` |
| `UserPayload`, `UserMapper`, `ApiResponse`, `GlobalExceptionHandler`, `@ValueOfEnum` | | **unchanged** (the mapper and response only gained `version`; the handler already knew the database errors) |

The email rule in the service did not change. That is what the Stage 3 interface was for.

## Mapping annotations
```java
@Document(collection = "users")
public class User {
    @Id               private String id;          // _id: String in Java, ObjectId in MongoDB
                      private String name;
                      private String email;
                      private Role role;           // stored as its name: "REVIEWER"
                      private boolean active;
    @CreatedDate      private Instant createdAt;   // set on the first save
    @LastModifiedDate private Instant updatedAt;   // set on every save
    @Version          private Long version;        // 0 on insert, +1 on every save
}
```

| Annotation | Meaning |
|---|---|
| `@Document(collection = "users")` | stored in this collection |
| `@Id` | maps to `_id`. A `String` that looks like an ObjectId is stored as an ObjectId, and MongoDB creates one on insert. |
| `@CreatedDate` / `@LastModifiedDate` | filled in on `save()` by auditing (`MongoConfig`), from our `Clock`, so server time |
| `@Version` | optimistic locking (below) |

What you see in Compass for a new user:

```js
{ _id: ObjectId('...'), name: 'Lakshmi Rao', email: 'lakshmi@approvalflow.test', role: 'USER', active: true,
  createdAt: ISODate('...'), updatedAt: ISODate('...'), version: 0,
  _class: 'com.fsd.approvalworkflow.user.model.User' }
```
`_class` is written by Spring Data so it knows which Java class to read the document back into. It is harmless; you can ignore it.

## The email rule, twice
| Where | How | Message |
|---|---|---|
| `UserService.requireEmailFree` | `findByEmail` before saving | 409 `EMAIL_EXISTS` "Email asha@… is already registered" |
| unique index `uk_users_email` | MongoDB refuses the insert (error 11000) | 409 `DUPLICATE_KEY` from `GlobalExceptionHandler` |

The service check covers the normal case with a clear message. The index covers two requests arriving at the same moment (both checks pass, only one insert wins) and anyone writing to the database without the API (Compass, a script). This is the Stage 2 lesson "each rule needs the right tool".

## Optimistic locking with `@Version`
```
Tab A loads Divya (version 0)                 Tab B loads Divya (version 0)
Tab A saves → update where _id=… and version=0 → matched, now version 1
                                              Tab B saves → update where _id=… and version=0 → matched 0
                                              → OptimisticLockingFailureException → 409 CONCURRENT_MODIFICATION
```
This is the Stage 2 guarded update with `version` in the filter, done by Spring Data for you. `MongoMappingTest.staleSaveIsRejectedByVersion` shows it.

## Repository: three kinds of methods
| Kind | Example | Who writes the query |
|---|---|---|
| Inherited from `MongoRepository` | `save`, `findById`, `findAll`, `deleteById`, `count` | Spring Data |
| Derived from the method name | `Optional<User> findByEmail(String email)` → `{ email: ? }` | Spring Data, from the name |
| Custom (`UserSearchRepositoryImpl`) | `search(filter, pageable)`, `countByRole()` | you, with `MongoTemplate` |

Spring Data finds the class named `<Interface>Impl` (`UserSearchRepositoryImpl`) and adds its methods to `UserRepository`, so the service still calls one repository.

## Configuration and secrets
- The connection string comes from the `MONGODB_URI` environment variable, with a local default.
- `spring.config.import: optional:file:.env[.properties]` reads `backend/.env` if it exists. Copy `.env.example` to `.env`. `.env` is in `.gitignore`; `.env.example` is committed (General Instructions, rule 5).
- The database name is part of the URI (`/approval_workflow_stage4`).
- `serverSelectionTimeoutMS=5000`: when MongoDB is down, requests fail with 503 after 5 seconds instead of 30.

## Startup: `DatabaseInitializer`
1. **Sample data** by `app.seed.mode` (env `SEED_MODE`): `IF_EMPTY` (default), `ALWAYS` (reset on every start, used by the tests), `OFF` (production). It reads `sample-data/users.json` (Extended JSON: `{"$oid": ...}`, `{"$date": ...}`) with `Document.parse`.
2. **Indexes** I-1 and I-2 from the Stage 1 plan, with the same names as Stage 2:
   ```js
   db.users.createIndex({ email: 1 }, { unique: true, name: "uk_users_email" })
   db.users.createIndex({ role: 1, active: 1 }, { name: "ix_users_role_active" })
   ```
   `createIndex` is idempotent, so it is safe on every start.

Why not `@Indexed` on fields plus `auto-index-creation: true`? That works for simple indexes, but keeping every index in one class next to the plan is easier to review, and it is what you will do for compound and text indexes later.
