# Stage 5 · Practice Exercises

Work in your own copy of `backend/`. After each exercise, `./mvnw test` must still pass. Add at least one test for every exercise that changes behaviour.

---

## Day 9

**E1 · Change password.** `POST /api/auth/change-password` with `{ currentPassword, newPassword }`, for any logged-in user.
- Wrong current password → 400 `VALIDATION_FAILED` on field `currentPassword` (not 401: the user *is* logged in).
- The new password follows the register rule and must differ from the current one.
- After success, log the user out: revoke the current token and clear the cookie.

**E2 · Lock after failed logins.** After 5 wrong passwords in a row, the account is locked for 15 minutes.
- Store `failedLoginCount` and `lockedUntil` on the user. A successful login resets the count.
- While locked → **423** with a new `ErrorCode.ACCOUNT_LOCKED`, even with the right password. Use server time.
- Keep the "same answer for unknown email" rule: unknown emails never lock and never reveal anything.

**E3 · Log out everywhere.** `POST /api/auth/logout-all` ends *every* session of the current user (all devices), not just this token.
*Hint: you cannot list all issued tokens. Store `tokensValidAfter` on the user and reject tokens whose `iat` is older.*

## Day 10

**E4 · Activate / deactivate.** `PATCH /api/users/{id}/status` with `{ "active": false }` (ADMIN). Protect it with *both* a URL rule and `@PreAuthorize`. An ADMIN may not deactivate themselves (`SELF_MODIFICATION`). Show that a deactivated user's existing token stops working at once. Test it as USER (403) and ADMIN (200).

**E5 · Who is allowed?** For each call, write which layer rejects it (URL rule, `@PreAuthorize`, or service) and the response code. Then check your answers with `api-tests.http`.

| # | Caller | Call |
|---|---|---|
| a | anonymous | `GET /api/users/stats` |
| b | Asha | `GET /api/users/stats` |
| c | Asha | `GET /api/users` |
| d | Ravi | `GET /api/users/6744b0a1f1a2b3c4d5e6f003` |
| e | Ravi | `GET /api/users/6744b0a1f1a2b3c4d5e6f002` |
| f | Priya | `DELETE /api/users/6744b0a1f1a2b3c4d5e6f001` |

**E6 · Short tokens + refresh (design only).** Write half a page: how would access tokens of 15 minutes plus a refresh token of 7 days work? Where is each stored, what does `/api/auth/refresh` check, and how does logout change? What does it gain compared to our 60-minute token plus a per-request database check?

**E7 · Your own FSD-xx.** Add Stage 5 to your project:
- register (fixed role), login (JWT + HttpOnly cookie), logout (blacklist + TTL), `/me`
- the role names exactly as your sheet gives them
- URL rules + `@PreAuthorize` for every endpoint, matching your Stage 1 role–permission matrix
- 401/403 in the common envelope; `JWT_SECRET` in `.env`, with `.env.example` committed
