# 02 · Spring Security Setup

## Where security sits
```mermaid
flowchart LR
    R[HTTP request] --> CORS[CORS check]
    CORS --> JWT[JwtAuthenticationFilter<br/>token → SecurityContext]
    JWT --> AUTHZ[URL rules<br/>authorizeHttpRequests]
    AUTHZ -->|anonymous on protected URL| EP[RestAuthenticationEntryPoint<br/>401 envelope]
    AUTHZ -->|wrong role for URL| DH[RestAccessDeniedHandler<br/>403 envelope]
    AUTHZ --> DS[DispatcherServlet]
    DS --> PRE["@PreAuthorize on controller"]
    PRE -->|denied| GEH[GlobalExceptionHandler<br/>403 envelope]
    PRE --> CTRL[Controller → Service<br/>owner / assigned / status checks]
```

Everything left of `DispatcherServlet` is a **servlet filter**. It runs before Spring MVC picks a controller, so `@RestControllerAdvice` never sees its errors. That is why there are separate 401/403 writers (`SecurityErrorWriter`). Without them, a missing token returns an empty 401 with no envelope.

## Three layers of authorization
| Layer | Where | Example | Answers |
|---|---|---|---|
| 1. URL rules | `SecurityConfig.authorizeHttpRequests` | `/api/users/stats` → `hasRole("ADMIN")`; `/api/auth/login` → `permitAll()`; everything else → `authenticated()` | public? logged in? ADMIN-only URL? |
| 2. Method rules | `@PreAuthorize("hasRole('ADMIN')")` on `UserController` methods | only an ADMIN may list, create, update or delete users | may this role call this endpoint? |
| 3. Record rules | `UserService` | a USER/REVIEWER may read only their **own** account (`NOT_OWNER`); an ADMIN may not demote or delete **themselves** (`SELF_MODIFICATION`) | may this user touch this record? |

Layers 1 and 2 cannot know whose record it is; only the service can. `GET /api/users/{id}` shows it best: layer 2 lets every logged-in user in, and layer 3 then compares the id with the caller.

How to tell the layers apart in a response:

| Response | Produced by |
|---|---|
| 401 `UNAUTHORIZED` | no or bad token (the filter, then `RestAuthenticationEntryPoint`) |
| 403 "Your role is not allowed to **access this resource**." | layer 1 (`RestAccessDeniedHandler`) |
| 403 "Your role is not allowed to **perform this action**" | layer 2 (`GlobalExceptionHandler`, `AccessDeniedException`) |
| 403 `NOT_OWNER`, 409 `SELF_MODIFICATION` | layer 3 (`UserService`) |

`hasRole('ADMIN')` checks for the authority `ROLE_ADMIN`. The filter adds the `ROLE_` prefix: `"ROLE_" + role`.

## `SecurityConfig`, line by line
| Setting | Why |
|---|---|
| `sessionCreationPolicy(STATELESS)` | no `JSESSIONID`; every request brings its token |
| `csrf.disable()` | CSRF tokens protect session cookies from cross-site forms. Our cookie is `SameSite=Lax` (not sent on cross-site POST/PUT/DELETE), and Bearer headers are never sent automatically. |
| `cors(withDefaults())` | uses the `CorsConfigurationSource` bean: allowed origins from `CORS_ALLOWED_ORIGINS`, `allowCredentials(true)` |
| `formLogin`, `httpBasic`, `logout` disabled | no HTML login page, no browser password pop-up; our own `/api/auth/logout` |
| `permitAll` for register, login, Swagger, `/error` | everything else needs a valid token |
| `exceptionHandling(...)` | 401/403 in the common envelope |
| `addFilterBefore(new JwtAuthenticationFilter(...), UsernamePasswordAuthenticationFilter.class)` | our filter runs early in the chain |
| `@EnableMethodSecurity` | turns on `@PreAuthorize` |
| `PasswordEncoder` bean | `BCryptPasswordEncoder(10)` |
| `UserDetailsService` bean that always throws | stops Boot from creating a default user and printing a generated password at startup |

## Pitfalls this code avoids (ask students why)
1. **The filter is not a `@Component`.** Spring Boot registers every `Filter` bean as a servlet filter too, so it would run twice: once inside the security chain and once outside it. `SecurityConfig` creates it with `new`.
2. **`AccessDeniedException` from `@PreAuthorize` is handled in `GlobalExceptionHandler`.** It is thrown inside the controller call, after the filters, so it arrives at the advice. Without a handler it would hit `@ExceptionHandler(Exception.class)` and become a 500.
3. **Database down inside the filter → 503.** The filter catches `DataAccessException` and writes the envelope itself, because advice cannot help there.
4. **The secret is checked in `JwtService`, not with `@NotBlank`/`@Size` on the properties.** Spring Boot's "failed to bind" report prints the property's **value**, which would put a weak secret into the log.
5. **CORS with cookies cannot use `*`.** `allowCredentials(true)` requires exact origins.

## The current user
`CurrentUserProvider` is still the only way services learn who is calling:

| Stage | Implementation |
|---|---|
| 3–4 | none: nobody asked who was calling, so anyone could call every endpoint |
| 5+ | `SecurityCurrentUserProvider` reads the `CurrentUser` the filter stored in the `SecurityContext` |

`UserService` asks it for the two layer-3 checks. The search, the stats pipeline and the mapper are the Stage 4 code, unchanged.

## Configuration (environment variables)
| Variable | Default | Notes |
|---|---|---|
| `JWT_SECRET` | none: startup fails | ≥ 32 characters; `openssl rand -base64 48` |
| `JWT_EXPIRATION` | `60m` | `30m`, `8h`, … |
| `COOKIE_SECURE` | `false` | `true` in production |
| `COOKIE_SAME_SITE` | `Lax` | `None` when frontend and API are on different sites (Stage 12) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | comma-separated |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` | empty | creates the first ADMIN if none exists |

Changing `JWT_SECRET` invalidates every issued token: everyone is logged out.
