# Stage 3 · Trainer Notes

> Remove this file before sharing the folder with students. It holds the solutions.

## Why one model
The earlier version of this stage built request CRUD with history, SLA, decisions, owners and reviewers. Beginners got lost in the workflow fields before they understood the layers. This version has **one** model, `User`, with a role enum. Every layer is still there (controller, DTO, mapper, service, repository, model, `common/`), and every error path can be shown live, but each class fits on one screen.

## Live coding the project
To build `backend/` in front of the class from an empty folder, follow **[TRAINER-BUILD-GUIDE.md](TRAINER-BUILD-GUIDE.md)**: 13 steps, the complete code for every file in teaching order, what to say, and a runnable checkpoint after each step. Its Day 5 / Day 6 split matches the session plan below.

## Before Day 5
- Every machine: `java -version` must say **21** (17+ compiles but the project targets 21). Students on a newer JDK are fine; this project avoids Lombok, so new JDKs don't break the build.
- Run `./mvnw -q -DskipTests package` once on the lab network: the first run downloads Maven and about 60 MB of dependencies. If the lab has no internet, copy a filled `~/.m2` folder onto each machine.
- Port 8080 busy? `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`.

## Session plan
Timings assume about 3 hours per day.

### Day 5
| Min | Block | Notes |
|---|---|---|
| 20 | Run + Swagger tour | Live demo script rows 1–3 in docs/04. |
| 30 | Layers | Draw the flowchart from docs/01. Students name a forbidden thing for each layer. |
| 25 | Debugger walk-through | Breakpoint in `UserService.update`; step into the repository and back out. |
| 30 | Envelope + ErrorCode | Show how the frontend will read it (one interceptor). |
| 30 | GlobalExceptionHandler | Trigger every handler live (`api-tests.http` 15–19). 405 and the URL typo surprise students: Spring's own errors use our envelope too. |
| 15 | The `.copy()` experiment (step 6) | With the copies removed, `findById` hands the service the *stored* object. Once the email check runs after `applyPayload`, a 409 is returned but the stored user's name has already changed, with no `save()`. A database never shares memory with your code, so it cannot happen there. |
| 30 | E1–E3 | |

### Day 6
| Min | Block | Notes |
|---|---|---|
| 30 | Validation | Remove `@Valid` live: a user with a 1-letter name and no email is accepted. That bug is common. |
| 20 | Custom constraint | Why `String` + `@ValueOfEnum` instead of the enum type (field-level message vs vague 400). |
| 30 | The service rule | `EMAIL_EXISTS`: why the service and not an annotation (it needs stored data). Ask: "Two people register with the same email at the same millisecond. Does our check stop it?" (No: both checks pass before either saves. Stage 4's unique index does.) |
| 40 | Checklist (docs/04) | In pairs. Row 18 (restart → data gone) is the bridge to Stage 4. |
| 15 | Tests | Run, remove the email check, see red, fix. Full testing comes in Stage 8. |
| 45 | E4–E8 | E8 (own FSD-xx) can continue as homework. |

## Discussion prompts
- "The client sends `id` and `createdAt` and gets 201 with other values. Is ignoring better than rejecting?" Both are defensible. Ignoring is the Spring default; strict mode is one property (`spring.jackson.deserialization.fail-on-unknown-properties: true`). Rejecting helps catch client bugs.
- "Why is `DELETE` a hard delete here, when Stage 1 says users are deactivated?" To keep the first CRUD simple. E4 adds deactivation; in the real project a deleted user would leave requests and audit entries pointing at nobody.
- "Anyone can create an ADMIN right now. Is that OK?" No. There is no login yet. Stage 5 adds JWT, and then only an ADMIN may call these endpoints.
- "Should `User` have Lombok?" It saves typing but hides code, and needs IDE and JDK support. Students may use it in their own projects; this reference avoids it so nothing is hidden.

## Common mistakes
- Forgetting `@Valid` → constraints silently ignored.
- `@Size` or `@Email` without `@NotBlank` → `null` passes.
- The email check in the controller instead of the service.
- Returning the `User` model from the controller (in Stage 5 that leaks `passwordHash`).
- Catching exceptions in the controller and returning `ResponseEntity.badRequest()`: the envelope and code get lost.
- `@ResponseStatus(CREATED)` missing, so the body says 201 but HTTP says 200.
- Comparing emails with `equals` without normalising: `Asha@X.test` and `asha@x.test` become two accounts.
- In-memory `HashMap` instead of `ConcurrentHashMap`: works in class, fails under load.

## Known quirks
- springdoc logs two WARN lines that `/v3/api-docs` and Swagger UI are enabled. Expected; Stage 12 turns them off in production.
- On JDK 24+, Maven itself prints `sun.misc.Unsafe` warnings. These come from Maven, not the project.
- `@Email` rejects `" asha@x.test "` (spaces) with "Email must be a valid email address". The mapper's trim never runs for it. That is fine: it is a client mistake.
- IDs in Stage 3 are generated by `IdGenerator` in ObjectId format; from Stage 4, MongoDB creates them.

---

## Solutions

All solution code below (E1, E3, E4, E5) was applied to a copy of this project together: it compiles, the results shown were checked against the running app, and the 15 existing tests pass except the one change noted under E5.

### E1 · Search by name
```java
// UserController.list: one more parameter
@Parameter(description = "Optional text the name must contain", example = "ra")
@RequestParam(required = false) String q,
// ... and pass it on
service.list(role == null ? null : Role.valueOf(role), active, q);

// UserService.list(Role role, Boolean active, String q): one more filter
.filter(u -> q == null || q.isBlank() || u.getName().toLowerCase(Locale.ROOT).contains(q.trim().toLowerCase(Locale.ROOT)))
```
`?q=ra` → Karthik Raj, Ravi Kumar. `?q=ra&role=REVIEWER` → Ravi Kumar. `?q=RA` gives the same (case is ignored).

### E2 · `phone`
```java
// UserPayload: new component (last)
@Schema(example = "9876543210")
@Pattern(regexp = "^\\d{10}$", message = "Phone must be exactly 10 digits")
String phone

// User: field + getter/setter + one line in copy()
private String phone;
c.phone = phone;

// UserMapper.applyPayload
target.setPhone(payload.phone());
// UserMapper.toResponse: pass u.getPhone(); UserResponse gets a String phone component
```
`"phone": "12345"` → `{ "field": "phone", "message": "Phone must be exactly 10 digits" }`. `null` passes (optional).
**Watch the tests:** every `new UserPayload(...)` call (none in the reference tests, which send JSON) would need the extra argument.

### E3 · Keep one active ADMIN
```java
// ErrorCode, in the 409 block
LAST_ADMIN(HttpStatus.CONFLICT, "The last active ADMIN cannot be removed, demoted or deactivated"),

// UserService
private void requireAnotherActiveAdmin(User current) {
    boolean isActiveAdmin = current.getRole() == Role.ADMIN && current.isActive();
    if (!isActiveAdmin) {
        return;
    }
    long otherActiveAdmins = repository.findAll().stream()
            .filter(u -> u.getRole() == Role.ADMIN && u.isActive() && !u.getId().equals(current.getId()))
            .count();
    if (otherActiveAdmins == 0) {
        throw new BusinessRuleException(ErrorCode.LAST_ADMIN, current.getName() + " is the last active ADMIN");
    }
}

// delete(): after load(id)
User user = load(id);
requireAnotherActiveAdmin(user);

// update(): before applyPayload, only when the change removes admin rights
boolean staysActiveAdmin = Role.valueOf(payload.role()) == Role.ADMIN
        && (payload.active() == null ? user.isActive() : payload.active());
if (!staysActiveAdmin) {
    requireAnotherActiveAdmin(user);
}
```
`DELETE …f001` → 409 `LAST_ADMIN` "Priya Sharma is the last active ADMIN". `PUT …f001` with `"role": "USER"` → 409. `PUT …f001` changing only her name → 200. Create a second ADMIN, then deleting Priya works.
**Stage 4 note:** in MongoDB, replace the `findAll().stream()` with `repository.countByRoleAndActiveAndIdNot(Role.ADMIN, true, id)`.

### E4 · `PATCH /api/users/{id}/status`
```java
// user/dto/StatusPayload.java
public record StatusPayload(@NotNull(message = "active is required") Boolean active) { }

// UserController
@Operation(summary = "Activate or deactivate a user")
@PatchMapping("/{id}/status")
public ApiResponse<UserResponse> changeStatus(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id,
                                              @Valid @RequestBody StatusPayload payload) {
    return ApiResponse.ok("User status changed", service.changeStatus(id, payload.active()));
}

// UserService
public UserResponse changeStatus(String id, boolean active) {
    User user = load(id);
    user.setActive(active);
    user.setUpdatedAt(clock.instant());
    return mapper.toResponse(repository.save(user));
}
```
`{}` → 400 with `field: "active"`. **Why prefer it:** the user's old requests, decisions and audit entries still point to a real record; the account can be re-activated; login simply refuses inactive accounts (`ACCOUNT_INACTIVE`, Stage 5).

### E5 · `@CompanyEmail`
```java
@Documented
@Constraint(validatedBy = CompanyEmailValidator.class)
@Target({FIELD, PARAMETER})
@Retention(RUNTIME)
public @interface CompanyEmail {
    String message() default "must be an @approvalflow.test address";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}

public class CompanyEmailValidator implements ConstraintValidator<CompanyEmail, String> {
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || value.trim().toLowerCase(Locale.ROOT).endsWith("@approvalflow.test");
    }
}
// UserPayload.email: add @CompanyEmail
```
`"email": "x@gmail.com"` → `{ "field": "email", "message": "must be an @approvalflow.test address" }`.
**Watch the tests:** `createWithInvalidFieldsReturnsEveryFieldError` now gets **4** errors, because `"not-an-email"` fails both `@Email` and `@CompanyEmail`. Good teaching moment: one field can have several errors; update the expected count to 4.

### E6 · 200 vs 204
- **204** has no body, so the frontend has nothing to show and must make up its own message. It is the "pure REST" choice.
- **200 + envelope** keeps one response shape for every call: the interceptor always finds `success` and `message`, and a later version can return data (e.g. the deleted id) without breaking clients.
- This project values one consistent envelope, so 200.

### E7 · Swagger responses
```java
@io.swagger.v3.oas.annotations.responses.ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED: invalid body or id"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "NOT_FOUND"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "EMAIL_EXISTS")
})
```

### E8 · Own FSD-xx: what to check
- `common/` copied unchanged; the envelope appears on every response, errors included
- Ids and dates are set by the server; the payload DTO has no id field
- One filter on the list, and one business rule in the service with its own `ErrorCode`
- Swagger checklist covers 400, 404, 409 for their endpoints
