# Stage 4 · Trainer Notes

> Remove this file before sharing the folder with students. It holds the solutions.

## Before Day 7
- MongoDB from Stage 2 must be running on every machine. `mongosh --eval 'db.runCommand({ping:1})'` should print `ok: 1`.
- The app uses its **own** database, `approval_workflow_stage4`, and loads the 7 sample users on first start (`IF_EMPTY`). The Stage 2 database `approval_workflow` is never touched, so Stage 2 scripts keep working.
- `./mvnw test` writes only to `approval_workflow_stage4_test`.
- Atlas works too: put the `mongodb+srv://` URI in `.env`.

## Session plan
Timings assume about 3 hours per day.

### Day 7
| Min | Block | Notes |
|---|---|---|
| 20 | Stage 3 → 4 diff | Show docs/01's table. Unchanged: payload, mapper (one field), envelope, handler, validation, the email rule. That is the payoff of the interface. |
| 25 | Mapping annotations | Open a document in Compass next to `User.java`. Point at `_class`. |
| 20 | Repository: three kinds of methods | Inherited, derived (`findByEmail`), custom (`UserSearchRepositoryImpl`). Turn on MongoTemplate DEBUG and show the query `findByEmail` sends. |
| 20 | The email rule, twice (step 5) | Insert a duplicate in Compass: E11000. Then remove the service check and POST a duplicate: 409 `DUPLICATE_KEY`. The best "aha" of the day: the index is the real guarantee. |
| 20 | Config and secrets | `.env` vs `.env.example`; why the URI is never hard-coded for real deployments. |
| 25 | Auditing + `@Version` | Run `MongoMappingTest`; connect it to the Stage 2 guarded update with `version` in the filter. |
| 15 | DB down → 503 → up → 200 | `brew services stop mongodb-community@7.0` live. |
| 40 | E1–E3 | E3 is the important one. |

### Day 8
| Min | Block | Notes |
|---|---|---|
| 30 | Parameters → `UserFilter` + `Pageable` | `page` starts at 0. `@PageableDefault`. `max-page-size`. |
| 30 | Criteria building | Put the mongosh query from docs/02 next to `search()`. Same idea, Java syntax. `Pattern.quote`: try `?q=.*` with and without it. |
| 20 | Sorting | Allow-list and `_id` tie-breaker. Ask: "What goes wrong in paging without the tie-breaker?" (Ties come back in any order; a row can appear on two pages or none.) |
| 15 | `PageResponse` | Why not return Spring's `Page`. |
| 25 | Stats aggregation | docs/03: mongosh first, then Java, line by line. |
| 20 | Checklist (docs/04) | Pairs. |
| 40 | E4–E7 | E6 starts a good discussion about error codes as a contract. |

## Discussion prompts
- "Why does this stage use its own database?" `save()` replaces the whole document. The Stage 2 users have `passwordHash` and `activeRequestCount`, which this `User` class does not know; saving one through this API would silently remove those fields. Lesson: a class must map every field of the documents it saves, or use `$set` updates.
- "Why does `save()` replace the whole document, and when is that a problem?" Two people changing different fields: the last save wins on both, unless `@Version` stops it. Later stages use `$set` updates for status changes.
- "`IF_EMPTY` seeding in production?" No: `OFF`. Seeding is for dev, class and tests.
- "Anyone can call `DELETE /api/users/{id}`." Yes, until Stage 5 adds login and roles.

## Common mistakes
- Forgetting that pages start at 0 (`page=1` is the *second* page).
- Building the regex from the raw user text (no `Pattern.quote`).
- Sorting by any field the client sends.
- Counting with `findAll().size()` instead of `count()` / a derived `countBy...`.
- Returning `Page<User>` from the controller: internal JSON fields and the model leak out.
- Expecting `@Indexed` to create the index: auto-index creation is off by default in Spring Boot.

---

## Solutions

All solution code below (E1, E2, E4, E5, E6) was applied to a copy of this project together: it compiles, the 24 existing tests pass, and the results shown were checked against the running app.

### E1 · `GET /api/users/by-email`
```java
// UserController: put it ABOVE @GetMapping("/{id}") for readability (Spring prefers the literal path anyway)
@Operation(summary = "Find a user by email")
@GetMapping("/by-email")
public ApiResponse<UserResponse> byEmail(@RequestParam @NotBlank @Email String email) {
    return ApiResponse.ok("User fetched", service.getByEmail(email));
}

// UserService
public UserResponse getByEmail(String email) {
    String normalized = UserMapper.normalizeEmail(email);
    return repository.findByEmail(normalized).map(mapper::toResponse)
            .orElseThrow(() -> new ResourceNotFoundException("User", normalized));
}
```
`?email=ASHA@approvalflow.test` → Asha. `?email=nobody@approvalflow.test` → 404 "User not found: nobody@approvalflow.test". `?email=x` → 400, field `email`.

### E2 · `LAST_ADMIN` with a derived count
```java
// ErrorCode, 409 block
LAST_ADMIN(HttpStatus.CONFLICT, "The last active ADMIN cannot be removed, demoted or deactivated"),

// UserRepository
long countByRoleAndActiveAndIdNot(Role role, boolean active, String id);
//  mongosh: db.users.countDocuments({ role: "ADMIN", active: true, _id: { $ne: ObjectId("...") } })

// UserService
private void requireAnotherActiveAdmin(User current) {
    if (current.getRole() == Role.ADMIN && current.isActive()
            && repository.countByRoleAndActiveAndIdNot(Role.ADMIN, true, current.getId()) == 0) {
        throw new BusinessRuleException(ErrorCode.LAST_ADMIN, current.getName() + " is the last active ADMIN");
    }
}
// delete():  User user = load(id); requireAnotherActiveAdmin(user);
// update():  before applyPayload
boolean staysActiveAdmin = Role.valueOf(payload.role()) == Role.ADMIN
        && (payload.active() == null ? user.isActive() : payload.active());
if (!staysActiveAdmin) {
    requireAnotherActiveAdmin(user);
}
```
`DELETE …f001` → 409 "Priya Sharma is the last active ADMIN". Create a second ADMIN, then the delete works.

### E3 · `explain()`
```js
use approval_workflow_stage4
db.users.find({ role: "USER", active: true }).sort({ name: 1, _id: 1 }).explain("executionStats").queryPlanner.winningPlan
db.users.find({ $or: [{ name: /ra/i }, { email: /ra/i }] }).explain("executionStats").executionStats.totalDocsExamined
```
- `role + active` → `IXSCAN` on `ix_users_role_active` (then a `SORT` on name, fine for a handful of rows; `{ role: 1, active: 1, name: 1 }` would remove it: ESR).
- `q` → `SUBPLAN` (one plan per `$or` branch) with no `IXSCAN` inside, and `totalDocsExamined: 7`: every document was read. A case-insensitive regex not anchored with `^` cannot use an index range. Fine for small collections; big ones need a text index or a stored lower-case prefix.

### E4 · Date range
```java
// UserFilter: two more components
public record UserFilter(Role role, Boolean active, String q, LocalDate createdFrom, LocalDate createdTo) { }

// UserController.list: two more parameters
@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo,
// ...
if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo)) {
    throw new ValidationException("createdFrom", "must not be after createdTo");
}
UserFilter filter = new UserFilter(..., createdFrom, createdTo);

// UserSearchRepositoryImpl.search
if (f.createdFrom() != null || f.createdTo() != null) {
    Criteria created = where("createdAt");
    if (f.createdFrom() != null) created = created.gte(f.createdFrom().atStartOfDay(ZoneOffset.UTC).toInstant());
    if (f.createdTo() != null)   created = created.lt(f.createdTo().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
    query.addCriteria(created);
}
```
`?createdFrom=2026-10-02&createdTo=2026-10-02` → Asha Nair, Karthik Raj. `?createdFrom=abc` → 400 `MALFORMED_REQUEST` "Parameter 'createdFrom' has an invalid value: abc". From after to → 400, field `createdFrom`.
(The cross-field check could live in the service too; it is in the controller here because it is about the shape of the request, not about stored data.)

### E5 · Users per month
```js
db.users.aggregate([
  { $group: { _id: { $dateToString: { date: "$createdAt", format: "%Y-%m" } }, count: { $sum: 1 } } },
  { $project: { _id: 0, month: "$_id", count: 1 } },
  { $sort: { month: 1 } }
])
```
```java
// user/dto/MonthCount.java
public record MonthCount(String month, long count) { }

// UserSearchRepository + Impl
@Override
public List<MonthCount> countByMonth() {
    TypedAggregation<User> aggregation = newAggregation(User.class,
            project().and(DateOperators.DateToString.dateOf("createdAt").toString("%Y-%m")).as("month"),
            group("month").count().as("count"),
            project("count").and("_id").as("month").andExclude("_id"),
            sort(Sort.by("month")));
    return mongo.aggregate(aggregation, MonthCount.class).getMappedResults();
}

// UserController: @GetMapping("/stats/monthly") ... service.monthly()
```
Fresh data → `[{ "month": "2026-10", "count": 7 }]`. Create a user today → a second row for the current month.

### E6 · One code for one rule
```java
// UserService: wrap the two saves
private User saveUnique(User user) {
    try {
        return repository.save(user);
    } catch (DuplicateKeyException e) {
        // The unique index caught what the check above missed (two requests at the same moment)
        throw new BusinessRuleException(ErrorCode.EMAIL_EXISTS, "Email " + user.getEmail() + " is already registered");
    }
}
// create(): return mapper.toResponse(saveUnique(user));
// update(): return mapper.toResponse(saveUnique(user));
```
One code: the frontend shows the same message next to the email field in both cases. **Keep the check anyway:** it avoids a failed write in the normal case, and if `users` ever gets a second unique index, a blind `DuplicateKeyException → EMAIL_EXISTS` would report the wrong field. (A stricter version reads `e.getMessage()` for `uk_users_email` before translating.)

### E7 · Own FSD-xx: what to check
- Own database name in `MONGODB_URI`; `.env` not committed, `.env.example` present
- `@Document` + auditing; ids are ObjectIds in Compass
- The index for the critical rule exists (Compass → Indexes) and rejects a violation from Compass, not only through the API
- List: two filters + `q` + paging + sort allow-list + `_id` tie-breaker
- One aggregation endpoint with the matching mongosh pipeline written in a comment
