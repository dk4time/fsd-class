# 01 · Authentication Flow: Register, Login, Token, Logout

## The whole picture
```mermaid
sequenceDiagram
    participant B as Browser / Swagger / Postman
    participant F as JwtAuthenticationFilter
    participant A as AuthController + AuthService
    participant C as Any other controller
    participant DB as MongoDB

    B->>A: POST /api/auth/register {name, email, password}
    A->>DB: unique email? save {passwordHash: BCrypt, role: USER}
    A-->>B: 201 user (no hash)

    B->>A: POST /api/auth/login {email, password}
    A->>DB: find user by email
    A->>A: BCrypt.matches? active?
    A-->>B: 200 {user, accessToken, expiresAt} + Set-Cookie: access_token=…; HttpOnly

    B->>F: GET /api/users/{id} (cookie or Authorization: Bearer)
    F->>F: verify signature + expiry
    F->>DB: jti revoked? user exists and active? role?
    F->>C: SecurityContext = Asha, ROLE_USER
    C-->>B: 200 (scoped to Asha, as in Stage 4)

    B->>A: POST /api/auth/logout
    A->>DB: insert revoked_tokens {jti, expiresAt} (TTL index cleans it up later)
    A-->>B: 200 + Set-Cookie: access_token=; Max-Age=0
```

## Passwords: BCrypt
- Never stored, never logged, never returned. Only `passwordHash` (e.g. `$2a$10$…`) is in MongoDB.
- BCrypt adds a random **salt**, so two users with the same password get different hashes.
- It is **slow on purpose** (cost 10 ≈ 50–100 ms) so guessing millions of passwords is impractical.
- Checking uses `passwordEncoder.matches(plain, hash)`. You can never "decrypt" a hash.
- Login takes the same time and returns the same message whether the email is unknown or the password is wrong. Otherwise attackers could find out which emails have accounts.

## JWT anatomy
`eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiI2NzQ0….ZN2o7PqZ…` is three Base64URL parts:

| Part | Content (decoded) | Notes |
|---|---|---|
| Header | `{"alg":"HS512"}` | algorithm (from the key length: 32+ bytes HS256, 48+ HS384, 64+ HS512) |
| Payload | `{"sub":"6744…f004","jti":"45f0…","iss":"approval-workflow-api","iat":…,"exp":…,"name":"Asha Nair","email":"…","role":"USER"}` | **anyone can read this.** Paste a token into jwt.io. No secrets here. |
| Signature | HMAC(header + payload, `JWT_SECRET`) | changing one character of the payload breaks it |

| Claim | Why |
|---|---|
| `sub` | user id: who this token belongs to |
| `jti` | unique token id: logout blocks exactly this token |
| `iss` | issuer: we reject tokens from other systems |
| `iat`, `exp` | issued at / expires at: checked with the **server** clock |
| `name`, `email`, `role` | convenience for the frontend. **The server re-reads the role from MongoDB on every request.** |

## Stateless, but not blind
A JWT means the server keeps no session: any instance of the app can verify any token with the shared secret. Pure JWT has two weaknesses, and this design closes both:

| Weakness | Fix here | Cost |
|---|---|---|
| Logout cannot "delete" a token: it stays valid until `exp` | `revoked_tokens` blacklist by `jti`, cleaned up by a TTL index | one indexed lookup per request |
| A deactivated user or changed role keeps working until `exp` | the filter loads the user on every request: must exist, be active; the role comes from the DB | one indexed lookup per request |

Two small lookups per request is a good trade for a business system. High-traffic systems use short-lived tokens plus refresh tokens instead (see exercise E6).

## Where the token travels
| Option | Used by | Risk |
|---|---|---|
| **HttpOnly cookie** (set by login) | browser apps (Stage 9), Swagger on the same origin | JavaScript cannot read it, so XSS cannot steal it. CSRF is blocked by `SameSite=Lax`. |
| `Authorization: Bearer <token>` header | Swagger *Authorize*, Postman, mobile apps, tests | the client must store it somewhere safe |
| Token in `localStorage` | ❌ not in this course | any XSS bug can read it and send it anywhere |

The filter accepts both: the header first, then the cookie.

## Cookie attributes
`Set-Cookie: access_token=…; Path=/; Max-Age=3600; Expires=…; HttpOnly; SameSite=Lax` (plus `Secure` in production)

| Attribute | Meaning | Setting |
|---|---|---|
| `HttpOnly` | invisible to JavaScript | always |
| `Secure` | only sent over HTTPS | `COOKIE_SECURE=true` in production; `false` for http://localhost |
| `SameSite=Lax` | not sent with cross-site POST/PUT/DELETE | dev and same-site deployments |
| `SameSite=None` | sent cross-site (frontend on another domain) | Stage 12, needs `Secure` |
| `Max-Age` | the browser drops it when the token expires | = `JWT_EXPIRATION` |

## Error responses you will see
| Situation | Status | `code` | `message` |
|---|---|---|---|
| No token, protected URL | 401 | `UNAUTHORIZED` | Please log in to use this API. |
| Expired token | 401 | `UNAUTHORIZED` | Your session has expired. Please log in again. |
| Tampered or foreign token | 401 | `UNAUTHORIZED` | Invalid token. |
| After logout | 401 | `UNAUTHORIZED` | You have logged out. Please log in again. |
| User deactivated or deleted | 401 | `UNAUTHORIZED` | This account is inactive or no longer exists. |
| Wrong email or password | 401 | `BAD_CREDENTIALS` | Invalid email or password |
| Login of an inactive account | 403 | `ACCOUNT_INACTIVE` | This account is inactive. Contact an administrator. |
| Wrong role (URL rule or `@PreAuthorize`) | 403 | `FORBIDDEN_ACTION` | Your role is not allowed … |
| Right role, wrong record | 403 | `NOT_OWNER` / `NOT_ASSIGNED` | (service rules, unchanged since Stage 3) |
