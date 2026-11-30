# 04 · Testing and Troubleshooting Security

## Automated tests
`./mvnw test` (MongoDB running; uses `approval_workflow_stage5_test`; a test-only `JWT_SECRET` is in `src/test/resources/config/application.yml`). There are 26 tests:

| Class | Logs in as | Covers |
|---|---|---|
| `AuthApiTest` (15) | real login per test | register rules, login, same 401 for unknown email/wrong password, inactive, header vs cookie, tampered / foreign / expired tokens, logout, deactivation, role from DB, Swagger public |
| `UserApiTest` (11) | Asha (USER), Priya (ADMIN) | each of the three layers; own account only; the Stage 4 list/search/sort/stats as ADMIN; create a user with a password who can then log in; password reset; no self-demotion or self-delete |

`TestAuth.as(ctx, email)` logs in through `POST /api/auth/login` (no shortcut) and builds a MockMvc that sends the Bearer token with every request. Each test reloads the sample data first, so the order does not matter.

## Manual checklist
Use `api-tests.http` (cookies are kept between requests) or Swagger (log in with `POST /api/auth/login`; the cookie works for the rest of the page).

| # | Do | Expect | Got |
|---|---|---|---|
| 1 | any request without logging in | 401 `UNAUTHORIZED`, envelope | |
| 2 | register with `"role": "ADMIN"` | 201, role USER | |
| 3 | register the same email in capitals | 409 `EMAIL_EXISTS` | |
| 4 | log in, wrong password / unknown email | the same 401 message for both | |
| 5 | log in as Suresh | 403 `ACCOUNT_INACTIVE` | |
| 6 | log in as Asha; look at the response headers | `Set-Cookie: access_token=…; HttpOnly; SameSite=Lax` | |
| 7 | decode the token at jwt.io | `sub`, `jti`, `role`, `exp`… readable | |
| 8 | as Asha: `GET /api/users` / `GET /api/users/stats` / `GET /api/users/{Karthik}` | 403 "perform this action" / 403 "access this resource." / 403 `NOT_OWNER` | |
| 9 | edit the token's payload, send it | 401 `Invalid token.` | |
| 10 | log out, then reuse the old token in a Bearer header | 401 `You have logged out…` | |
| 11 | Compass: `revoked_tokens` | one row per logout, TTL index on `expiresAt` | |
| 12 | `JWT_EXPIRATION=1m`, wait 61 s | 401 `Your session has expired…` | |
| 13 | as ADMIN: `GET /api/users?role=REVIEWER`; then `POST /api/users` a REVIEWER with a password and log in as them | Meena, Ravi, no `passwordHash`; the new reviewer can log in | |
| 14 | start the app without `JWT_SECRET` | refuses to start with a clear message, secret not printed | |
| 15 | CORS preflight from `http://localhost:5173` vs another origin | 200 with `Access-Control-Allow-Origin` vs 403 | |

Row 15 with curl:

```bash
curl -i -X OPTIONS http://localhost:8080/api/users -H "Origin: http://localhost:5173" -H "Access-Control-Request-Method: GET"
```

## Troubleshooting
| Symptom | Cause | Fix |
|---|---|---|
| App will not start: `JWT_SECRET is not set` | no `.env`, or it has no value | `cp .env.example .env`, then generate a secret |
| `JWT_SECRET must be at least 32 characters` | short secret | generate a longer one |
| Everyone suddenly gets 401 `Invalid token.` | the secret changed (new `.env`, restart with a different value) | log in again; keep the secret stable per environment |
| 401 in the browser app but 200 in Postman | the cookie is not sent: different site, missing `credentials: 'include'`, or `Secure` cookie over http | Stage 9/12: `withCredentials`, `SameSite=None; Secure` on HTTPS |
| Browser console: `CORS policy … not allowed` | the frontend origin is not in `CORS_ALLOWED_ORIGINS` | add the exact origin (scheme + host + port) |
| 403 on everything for one user | wrong role in MongoDB | check `users.role`; it is UPPER_CASE |
| 500 instead of 403 on `@PreAuthorize` | `AccessDeniedException` not handled | see the handler in `GlobalExceptionHandler` |
| Log shows `Using generated security password` | Boot's default user is active | keep the `UserDetailsService` bean in `SecurityConfig` |
| Expired tokens accepted / fresh tokens rejected | wrong server clock | sync the machine's time; the server clock decides |
