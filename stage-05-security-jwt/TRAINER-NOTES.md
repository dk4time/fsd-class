# Stage 5 · Trainer Notes

> Remove this file before sharing the folder with students. It holds the solutions.

## Before Day 9
- Each student needs a `.env` with their **own** `JWT_SECRET`. Do this together in the first 10 minutes. Windows students without `openssl` use the PowerShell line in `.env.example`.
- The app uses its own database, `approval_workflow_stage5`, with the same 7 users as Stage 4, now with password hashes (password `Password@123`). Start once with `SEED_MODE=ALWAYS` so every machine has the same data.
- What students should notice: the user API is exactly Stage 4's. This stage only adds `passwordHash`/`lastLoginAt` to `User`, a `password` field to the payload, `@PreAuthorize` on the controller and two checks in `UserService`.
- Have jwt.io open on the projector for the tampering demo.
- Tests need MongoDB; they carry their own test secret.

## Session plan
Timings assume about 3 hours per day.

### Day 9: Authentication
| Min | Block | Notes |
|---|---|---|
| 10 | `.env` + secret | Ask: why is there no default secret? (A default would end up in production.) |
| 15 | Fake-header demo (docs/03 part 1) | Write the ❌ controller on the board, then "hack" it with curl. Students remember this. |
| 20 | jwt.io demo (docs/03 part 2) | Decode → edit role → 401. "Readable, not changeable." |
| 30 | Register + BCrypt | Same password, two different hashes (salt). Why slow is good. |
| 30 | Login, token, cookie | Show `Set-Cookie`. Compare cookie vs Bearer vs localStorage. |
| 30 | The filter | Read it line by line. Why load the user on every request? Run `roleComesFromTheDatabaseNotFromTheToken`. |
| 15 | Logout + TTL | Compass: `revoked_tokens` row + TTL index (back to Stage 2, 7.4). |
| 30 | E1–E3 | E3 is the hardest; give the `tokensValidAfter` hint early. |

### Day 10: Authorization and hardening
| Min | Block | Notes |
|---|---|---|
| 25 | Filter chain diagram | Mark where each 401/403 comes from. Why advice can't see filter errors. |
| 25 | Three layers | Run `api-tests.http` 2.4–2.6 and read the three different 403s. Then remove `@PreAuthorize` from `delete`, log in as Asha and delete Karthik: **it works**, because layer 3 only checks "not yourself". Ask: where should the role check live? (Both: keep layer 2, and a service that can be called from elsewhere checks the role too.) Put it back. |
| 25 | Pitfalls (docs/02) | Live: add `@Component` to the filter → it runs twice (add a log line to show it). |
| 15 | CORS | curl preflight; why `*` cannot be used with cookies. |
| 15 | Secrets in logs | Startup with a short secret: the value is not printed (and why that needed a code change). |
| 30 | Checklist + `api-tests.http` | Pairs, all roles. |
| 45 | E4–E7 | E7 (own FSD) can continue as homework. |

## Discussion prompts
- "Why not put the role only in the token and skip the DB lookup?" Speed vs. instant revocation. Ask which matters more for an approval system.
- "Login says 'Invalid email or password' for both cases. Isn't a precise message friendlier?" User enumeration. Registration still reveals existing emails (409). Ask how big sites handle that (they send an email instead of saying "taken").
- "SameSite=Lax replaces CSRF tokens here. When would we need CSRF tokens again?" Cookies with `SameSite=None` (cross-site frontend, Stage 12), or old browsers.
- "The token lives 60 minutes. Is that long?" Trade-off: re-login annoyance vs. damage from a stolen token. Leads into E6.

## Common mistakes
- Hard-coding the secret in `application.yml` ("just for now"), then committing it.
- Returning the `User` document from a controller, which leaks `passwordHash`.
- `hasRole('ROLE_USER')`: `hasRole` adds `ROLE_` itself (use `hasAuthority` for the full name).
- Making the JWT filter a `@Component` (runs twice).
- Expecting `@RestControllerAdvice` to handle 401s from the filter.
- `CorsConfiguration.setAllowedOrigins("*")` with credentials: the browser rejects it.
- Checking `isActive` only at login, so deactivated users keep working until their token expires.
- Storing the token in `localStorage` in the frontend (Stage 9 will insist on the cookie).

## Known quirks
- jjwt picks the HMAC algorithm from the key length: our 48-byte `openssl` secret gives **HS512**, a 32-byte one HS256. Both are fine.
- Spring Boot's "failed to bind" report prints property **values**. That is why the secret is checked in `JwtService`, not with `@Size` on `JwtProperties`.
- Boot 4 uses Jackson 3: the JSON writer is `tools.jackson.databind.json.JsonMapper`. jjwt-jackson brings Jackson 2 for itself; both coexist.
- Swagger UI with `try-it-out-enabled: true` shows **Execute** directly, with no "Try it out" button.
- JWT `iat` has whole seconds only (matters for E3).

---

## Solutions

E1–E3 change only the auth code, which is the same as in the earlier request-based version of this stage, where they were applied and checked. E4 and E5 were checked against this version: the 26 tests still pass and each behaviour below was checked against the running app.

### E1 · Change password
```java
public record ChangePasswordRequest(
        @NotBlank(message = "Current password is required") String currentPassword,
        @NotBlank(message = "New password is required")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,64}$",
                 message = "Password must be 8 to 64 characters with at least one letter and one digit") String newPassword) { }

// AuthService
public void changePassword(ChangePasswordRequest request, VerifiedToken token) {
    User user = users.findById(currentUser.get().id()).orElseThrow(...);
    if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash()))
        throw new ValidationException("currentPassword", "Current password is incorrect");
    if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash()))
        throw new ValidationException("newPassword", "New password must be different from the current one");
    mongo.updateFirst(query(where("_id").is(user.getId())),
            new Update().set("passwordHash", passwordEncoder.encode(request.newPassword())), User.class);
    logout(token);
}
// AuthController: POST /change-password, takes Authentication, returns cookies.cleared()
```
Checked: wrong current → 400 `currentPassword`; same password → 400 `newPassword`; success → 200, then the old token → 401 "You have logged out", the old password → 401, the new password → 200.

### E2 · Lock after 5 failures
```java
// User: int failedLoginCount; Instant lockedUntil
// ErrorCode: ACCOUNT_LOCKED(HttpStatus.LOCKED, "Too many failed logins; try again later")

// AuthService.login, right after findByEmail:
if (found.isPresent() && found.get().getLockedUntil() != null && found.get().getLockedUntil().isAfter(now))
    throw new ApiException(ErrorCode.ACCOUNT_LOCKED, "Too many failed logins. Try again after " + found.get().getLockedUntil());
// after the password check:
if (found.isPresent() && !passwordOk) registerFailure(found.get().getId(), now);
// on success: set lastLoginAt, failedLoginCount = 0, unset lockedUntil

private void registerFailure(String userId, Instant now) {
    User after = mongo.findAndModify(query(where("_id").is(userId)), new Update().inc("failedLoginCount", 1),
            options().returnNew(true), User.class);                       // atomic, like Stage 2's counter
    if (after != null && after.getFailedLoginCount() >= 5)
        mongo.updateFirst(query(where("_id").is(userId)),
                new Update().set("lockedUntil", now.plus(Duration.ofMinutes(15))).set("failedLoginCount", 0), User.class);
}
```
Checked: 5 wrong passwords, then the right one → 423 `ACCOUNT_LOCKED`; unknown email → still the plain 401.
Discuss: the 423 does reveal that the account exists. The alternative is to keep answering 401 while locked. This is the same pattern as FSD-46 (rate limiting).

### E3 · Log out everywhere
```java
// User: Instant tokensValidAfter
// VerifiedToken gets an issuedAt component; JwtService.verify passes claims.getIssuedAt().toInstant()
// JwtAuthenticationFilter, after loading the user:
Instant validAfter = user.get().getTokensValidAfter();
if (validAfter != null && verified.issuedAt().isBefore(validAfter)) {
    request.setAttribute(AUTH_ERROR, "You signed out on all devices. Please log in again.");
    return;
}
// AuthService
public void logoutAll(VerifiedToken token) {
    // iat has whole seconds: round the cutoff UP so every token from this second is included
    Instant cutoff = clock.instant().truncatedTo(ChronoUnit.SECONDS).plusSeconds(1);
    mongo.updateFirst(query(where("_id").is(currentUser.get().id())), new Update().set("tokensValidAfter", cutoff), User.class);
    logout(token);
}
```
Checked: two tokens, logout-all with one → the other gets 401; a new login 2 s later → 200.
Trade-off: a login within the same second as logout-all is also rejected. The user just logs in again, which is harmless.

### E4 · Activate / deactivate
```java
// user/dto/StatusPayload.java
public record StatusPayload(@NotNull(message = "active is required") Boolean active) { }

// UserController
@Operation(summary = "Activate or deactivate a user (ADMIN)")
@PreAuthorize("hasRole('ADMIN')")
@PatchMapping("/{id}/status")
public ApiResponse<UserResponse> changeStatus(@PathVariable @Pattern(regexp = ID_PATTERN, message = ID_MESSAGE) String id,
                                              @Valid @RequestBody StatusPayload payload) {
    return ApiResponse.ok("User status changed", service.changeStatus(id, payload.active()));
}

// UserService
public UserResponse changeStatus(String id, boolean active) {
    User user = load(id);
    if (isMe(id) && !active) {
        throw new BusinessRuleException(ErrorCode.SELF_MODIFICATION, "You cannot deactivate yourself");
    }
    user.setActive(active);
    return mapper.toResponse(repository.save(user));
}

// SecurityConfig, next to the stats rule
.requestMatchers(HttpMethod.PATCH, "/api/users/*/status").hasRole("ADMIN")
```
Checked: Asha → 403 "access this resource." (the URL rule answers first); Priya deactivating Karthik → 200, and Karthik's existing token → 401 on the next call (the filter reloads him); Priya deactivating herself → 409 `SELF_MODIFICATION`; `{}` → 400 field `active`.

### E5 · Who is allowed? (checked against the running app)
| # | Rejected by | Response |
|---|---|---|
| a anonymous → stats | no token (filter + `RestAuthenticationEntryPoint`) | 401 `UNAUTHORIZED` |
| b Asha → stats | URL rule (`/api/users/stats` ADMIN) | 403 `FORBIDDEN_ACTION` "…access this resource." |
| c Asha → list | `@PreAuthorize("hasRole('ADMIN')")` | 403 `FORBIDDEN_ACTION` "…perform this action" |
| d Ravi → Meena's account | service (own account only) | 403 `NOT_OWNER` |
| e Ravi → his own account | nobody | 200 |
| f Priya → delete herself | service (self-modification) | 409 `SELF_MODIFICATION` |

The two 403 messages differ ("access this resource" vs "perform this action"), which tells you which layer answered.

### E6 · Refresh tokens: points a good answer contains
- Access token 15 min, in memory or cookie; refresh token 7 days, HttpOnly cookie with `Path=/api/auth/refresh` only.
- Refresh tokens are stored server-side (hashed) so they can be revoked; each refresh **rotates** them (old one invalidated, reuse detected).
- Logout deletes the refresh token, and access tokens die within 15 min, so no per-request DB check is needed.
- Gain: no DB lookup on every request, and a short window for stolen access tokens. Cost: more moving parts. For a classroom-size approval system, our design is simpler and revokes instantly.

### E7 · Own FSD-xx: what to check
- Register can never create a privileged role; role names match the sheet exactly
- Every endpoint is covered by a URL rule or `@PreAuthorize` matching their Stage 1 matrix; record-level checks (own record only) stay in services
- 401/403 come back in their envelope; no secret in git; `.env.example` present
- Deactivation or a role change takes effect without waiting for token expiry (or they can explain their trade-off)
