# Stage 5 · Security: JWT, Roles, Login, Logout

**Course:** Java Full Stack (Spring Boot · MongoDB · React), see [../ROADMAP.md](../ROADMAP.md)
**Days:** D9–D10 · **Builds on:** Stage 4 (the user API on MongoDB), Stage 1 (roles, revoked_tokens, BR-13, A-8)
**Stack:** Java 21 · Spring Boot 4.1 · Spring Security 7 · JJWT 0.13 · MongoDB 7.0+

> In Stages 3–4 anyone could call `DELETE /api/users/{id}`. Now every call needs a real login, and the role decides what you may do. The user API is the Stage 4 code: users get a password, the controller gets `@PreAuthorize`, and the service learns who is calling from a verified JWT.

---

## Learning goals

By the end of this stage you can:

1. Register users with BCrypt-hashed passwords and a server-assigned role.
2. Issue a signed JWT on login and explain each claim.
3. Send it as an HttpOnly cookie *and* accept it as a Bearer header.
4. Verify it in a filter, load the user from the database, and fill the `SecurityContext`.
5. Protect endpoints in three layers: URL rules, `@PreAuthorize`, and service checks ("is this your own account?").
6. Return 401 and 403 in the common envelope, including errors raised in filters.
7. Log out with a token blacklist that cleans itself up (TTL index).
8. Keep secrets out of code and logs, and configure CORS for the frontend.

## The API

| Method | URL | Who |
|---|---|---|
| `POST` | `/api/auth/register` | public: creates a **USER** (a `role` in the body is ignored) |
| `POST` | `/api/auth/login` | public: token in the body + HttpOnly cookie |
| `POST` | `/api/auth/logout`, `GET /api/auth/me` | any logged-in user |
| `GET` | `/api/users/{id}` | any logged-in user, **own account only** (ADMIN: anyone) |
| `GET` | `/api/users`, `/api/users/stats` | ADMIN (the Stage 4 search, paging, sort and stats) |
| `POST`, `PUT`, `DELETE` | `/api/users`, `/api/users/{id}` | ADMIN; `POST` needs a `password`, `PUT` may reset it; an ADMIN cannot demote, deactivate or delete themselves |

## What is new in this folder

```
stage-05-security-jwt/
├── backend/
│   ├── .env.example                        JWT_SECRET (required), cookie, CORS, first admin
│   ├── api-tests.http                      log in as each role; cookies are kept between calls
│   └── src/main/java/com/fsd/approvalworkflow/
│       ├── auth/                           register, login, logout, me; AdminBootstrap
│       ├── user/                           the Stage 4 user API + passwordHash, @PreAuthorize, own-account and self-modification checks
│       └── security/
│           ├── SecurityConfig.java         the rules: URLs, filter, CORS, BCrypt
│           ├── SecurityCurrentUserProvider "who is calling?" from the verified JWT
│           ├── RestAuthenticationEntryPoint / RestAccessDeniedHandler / SecurityErrorWriter   401/403 envelope
│           └── jwt/                        JwtService, JwtAuthenticationFilter, AuthCookies, RevokedToken(+Repository), JwtProperties
├── docs/
│   ├── 01-authentication-flow.md           sequence, BCrypt, JWT anatomy, cookie vs header, error table
│   ├── 02-spring-security-setup.md         filter chain, three layers, config line by line, pitfalls
│   ├── 03-why-not-trust-the-client.md      the 5-minute "fake header" demo + jwt.io tampering
│   └── 04-testing-and-troubleshooting.md   26 tests, 15-row checklist, common errors
├── exercises/practice.md                   7 exercises + "apply to your FSD-xx"
└── TRAINER-NOTES.md                        timing, prompts, verified solutions (remove before sharing)
```

Changed from Stage 4: `User` (+`passwordHash`, `lastLoginAt`), `UserPayload` (+`password`), `UserResponse` (+`lastLoginAt`), `UserController` (+`@PreAuthorize`), `UserService` (+hashing, own-account and self-modification checks), `DatabaseInitializer` (+`revoked_tokens` indexes). Search, sort, paging and the stats pipeline are unchanged.

The app uses its own database, `approval_workflow_stage5`.

---

## Run it

1. MongoDB running (as in Stage 4).
2. In `backend/`, create `.env`:

```bash
cp .env.example .env
```

3. Generate a secret and paste it after `JWT_SECRET=` in `.env`. (Windows PowerShell: see the comment in `.env.example`.)

```bash
openssl rand -base64 48
```

4. Start the app:

```bash
./mvnw spring-boot:run
```

5. Open http://localhost:8080/swagger-ui.html and run `POST /api/auth/login` with the pre-filled example (`asha@approvalflow.test` / `Password@123`). Every other call on that page is now logged in, through the cookie.

**Sample accounts** (password `Password@123`):

| Email | Role |
|---|---|
| admin@approvalflow.test | ADMIN |
| ravi.reviewer@approvalflow.test, meena.reviewer@approvalflow.test | REVIEWER |
| asha@, karthik@, divya@approvalflow.test | USER |
| suresh@approvalflow.test | USER, **inactive** |

**Tests** (need MongoDB; a test secret is built in):

```bash
./mvnw test
```

---

## Lab steps

### Day 9: Authentication

| Step | Do this | Read |
|---|---|---|
| 1 | Run the 5-minute "fake header" demo, then the jwt.io tampering demo. | [03](docs/03-why-not-trust-the-client.md) |
| 2 | Follow the sequence diagram. Find each arrow in the code. | [01](docs/01-authentication-flow.md#the-whole-picture) |
| 3 | Register a user in Swagger. In Compass (`approval_workflow_stage5` → `users`), look at `passwordHash`. Register a second user with the same password and compare the hashes. | [01 BCrypt](docs/01-authentication-flow.md#passwords-bcrypt) |
| 4 | Log in. Look at the `Set-Cookie` header and decode the token. Name every claim. | [01 JWT](docs/01-authentication-flow.md#jwt-anatomy) |
| 5 | Read `JwtAuthenticationFilter` top to bottom. Which DB lookups happen on every request, and why are they worth it? | [01 stateless](docs/01-authentication-flow.md#stateless-but-not-blind) |
| 6 | Log out, then reuse the token. Find the row in `revoked_tokens` and its TTL index. | |
| 7 | Start the app without `JWT_SECRET`. Read the message. Why does the log not show the bad value? | [02 pitfall 4](docs/02-spring-security-setup.md#pitfalls-this-code-avoids-ask-students-why) |
| 8 | Exercises E1–E3. | [practice](exercises/practice.md) |

### Day 10: Authorization and hardening

| Step | Do this | Read |
|---|---|---|
| 9 | Draw the filter chain diagram. Mark where a 401, a URL 403 and a `@PreAuthorize` 403 are produced. | [02](docs/02-spring-security-setup.md#where-security-sits) |
| 10 | As Asha, call `GET /api/users/stats`, `GET /api/users` and `GET /api/users/{Karthik's id}`. Which layer answers each? Then remove `@PreAuthorize` from `delete` and delete Karthik as Asha: what stops it now? Put it back. | [02 layers](docs/02-spring-security-setup.md#three-layers-of-authorization) |
| 11 | Explain the 5 pitfalls in docs/02. Break pitfall 1 (add `@Component` to the filter) and watch the log. Put it back. | [02 pitfalls](docs/02-spring-security-setup.md#pitfalls-this-code-avoids-ask-students-why) |
| 12 | CORS: run the preflight curl for an allowed and a blocked origin. | [04](docs/04-testing-and-troubleshooting.md) |
| 13 | Work through `api-tests.http` sections 1–5 and the 15-row checklist. | [04](docs/04-testing-and-troubleshooting.md#manual-checklist) |
| 14 | Exercises E4–E7. | [practice](exercises/practice.md) |

---

## Key ideas to remember

- **Identity comes from a signature, not from what the client says.** Headers, body fields and hidden buttons can all be faked; a JWT signed with a server secret cannot.
- **The token is readable, not secret.** Keep personal data and secrets out of it.
- **Trust the database for live facts.** Role and active flag are re-read on every request, so changes take effect at once.
- **Stateless needs a blacklist for logout.** `jti` + `revoked_tokens` + a TTL index.
- **Cookie for browsers, Bearer for tools:** HttpOnly + SameSite=Lax (+ Secure on HTTPS).
- **Three layers:** URL rules, `@PreAuthorize`, service checks. Only the service knows whose record it is.
- **Filters are outside `@RestControllerAdvice`.** Security errors need their own envelope writer.
- **Secrets live in the environment**, are validated at startup, and are never logged.

---

## Exit checklist

- [ ] App starts only with `JWT_SECRET`; `.env` is not committed
- [ ] Can register, log in, call, log out with cookie and with Bearer
- [ ] Can explain each JWT claim and why the role is reloaded from MongoDB
- [ ] 401 vs the two 403 messages vs `NOT_OWNER`: can say which layer produced each
- [ ] The 15-row checklist passes; `./mvnw test` passes (26 tests)
- [ ] Your own FSD-xx has register/login/JWT and role checks on every endpoint (E7)

---

## Next: Stage 6 · Workflow Engine and Business Rules

Approval requests arrive, built with the same seven layers as `user/`: create and edit drafts, then submit, approve and reject with the state machine from Stage 1, `allowedActions` in every response, auto-assignment of reviewers, the configurable active-request limit with the atomic counter from Stage 2, history entries, and the rules BR-01 … BR-08. The logged-in user from this stage decides who may do what.
