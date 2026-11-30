# 04 · Testing with Swagger UI

Swagger UI is generated from the code by **springdoc-openapi**: the controllers, the DTOs and their annotations. Nothing is written by hand, so it stays up to date.

| URL | What |
|---|---|
| http://localhost:8080/swagger-ui.html | interactive UI (redirects to `/swagger-ui/index.html`) |
| http://localhost:8080/v3/api-docs | the raw OpenAPI 3.1 JSON (Postman can import it) |

## Using it
1. Open an endpoint, then click **Try it out**.
2. Edit the example body (it comes from `@Schema(example = ...)` on `UserPayload`).
3. Click **Execute**, then read the **Response body**, the **status code** and the **curl** command it shows.

## Live demo script (about 15 minutes)

Start the app fresh: `./mvnw spring-boot:run`. Do these in order in Swagger and say the point out loud.

| # | Do | Point to make |
|---|---|---|
| 1 | `GET /api/users` | The envelope: `success`, `status`, `message`, `data`. 7 users sorted by name. |
| 2 | `GET /api/users?role=REVIEWER` | An optional filter. Only Meena and Ravi. |
| 3 | `POST /api/users` with the example body | 201. The server made the `id` and the dates. Copy the `id`. |
| 4 | `POST` the same body again | 409 `EMAIL_EXISTS`: a **business rule** from the service. |
| 5 | `POST {"name":"A","email":"x","role":"BOSS"}` | 400 with 3 entries in `errors`: **validation** in the DTO, before the service runs. |
| 6 | `PUT /api/users/{id from 3}` with `"role": "REVIEWER"` | 200, the role changed and `updatedAt` moved. |
| 7 | `DELETE /api/users/{id from 3}`, then `GET` it | 200, then 404 `NOT_FOUND`. |
| 8 | `GET /api/users/abc` | 400 with `field: "id"`: path variables are validated too. |
| 9 | Stop and start the app, `GET /api/users` | 7 users again: the one you created is gone. That is why Stage 4 exists. |

## Test checklist: fill in the "Got" column
Start the app fresh (seed data). Ids are the Stage 1 sample ids (`6744b0a1f1a2b3c4d5e6f001` … `f007`).

| # | Call | Expect | Got |
|---|---|---|---|
| 1 | `GET /api/users` | 200, 7 users, first is Asha Nair (sorted by name) | |
| 2 | `GET /api/users?role=REVIEWER` | 200, Meena Iyer and Ravi Kumar | |
| 3 | `GET /api/users?active=false` | 200, only Suresh Babu | |
| 4 | `GET /api/users?role=MANAGER` | 400, `errors[0].field = role` | |
| 5 | `GET /api/users/6744b0a1f1a2b3c4d5e6f001` | 200, Priya Sharma, ADMIN | |
| 6 | `GET /api/users/aaaaaaaaaaaaaaaaaaaaaaaa` | 404 `NOT_FOUND` | |
| 7 | `GET /api/users/abc` | 400, field `id` | |
| 8 | `POST` valid body | 201, new 24-character id, `active: true` | |
| 9 | `POST` with `"id"` and `"createdAt"` added | 201, your id and date are ignored | |
| 10 | `POST {"name":"A","email":"x","role":"BOSS"}` | 400, 3 field errors | |
| 11 | `POST` with email `ASHA@approvalflow.test` | 409 `EMAIL_EXISTS` (case does not matter) | |
| 12 | `PUT …f005` with role `REVIEWER` | 200, Karthik is now a REVIEWER, still active | |
| 13 | `PUT …f005` with email `asha@approvalflow.test` | 409 `EMAIL_EXISTS` | |
| 14 | `DELETE …f007` then `GET …f007` | 200, then 404 | |
| 15 | `POST` with body `{ "name": ` | 400 `MALFORMED_REQUEST` | |
| 16 | `POST` with `Content-Type: text/plain` (use `api-tests.http`) | 415 `UNSUPPORTED_MEDIA_TYPE` | |
| 17 | `PATCH /api/users` (use `api-tests.http`) | 405 `METHOD_NOT_ALLOWED` | |
| 18 | restart the app, `GET` the user you created in #8 | 404: in-memory data is gone | |

Row 18 is the reason Stage 4 exists.

## Other ways to call the API
- `backend/api-tests.http`: the same calls, clickable in IntelliJ or VS Code (REST Client extension).
- `curl` (Swagger shows the exact command for each call).
- Postman: *Import → Link →* `http://localhost:8080/v3/api-docs`. Stage 8 builds a full Postman collection.

## Turning Swagger off in production
springdoc logs a warning that the endpoints are on by default. Stage 12 sets `springdoc.api-docs.enabled=false` and `springdoc.swagger-ui.enabled=false` in the production profile.
