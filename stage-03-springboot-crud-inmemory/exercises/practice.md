# Stage 3 · Practice Exercises

Work in your own copy of `backend/`. After each exercise: `./mvnw test` must still pass, and Swagger must show your change.

---

## Day 5

**E1 · Search by name.** Add an optional `q` query parameter to `GET /api/users`. `?q=ra` returns every user whose name contains "ra", ignoring case (Karthik Raj, Ravi Kumar). It must work together with `role` and `active`.
*Hint: one more `.filter(...)` in `UserService.list`.*

**E2 · A new field, end to end.** Users get an optional `phone`.
- Rules: optional; if present it must be exactly 10 digits (`9876543210`).
- Change the payload, the model (including `copy()`), the mapper and the response.
- Show the error message in Swagger for `"phone": "12345"`.

**E3 · A new business rule with its own error code.** The system must always keep at least one active ADMIN.
- Add `LAST_ADMIN` (409) to `ErrorCode`.
- `DELETE` of the last active ADMIN → 409.
- `PUT` that changes the last active ADMIN's role, or sets `active: false` → 409.
- Try it on Priya (`…f001`), the only ADMIN in the sample data.

## Day 6

**E4 · Deactivate instead of delete.** Add `PATCH /api/users/{id}/status` with the body `{ "active": false }`. It changes only `active` and `updatedAt`. Validate that `active` is present (`@NotNull`). Why do real systems prefer this to `DELETE`?

**E5 · Your own constraint.** Write `@CompanyEmail`: the email must end with `@approvalflow.test`. Put it on `email`, and show it in the error list like any other field error.

**E6 · Discussion: 200 or 204 for DELETE?** `DELETE` returns `200` with `{ success, message: "User deleted", data: null }`. Many APIs return `204 No Content` instead. Write 3–4 lines: what does each choice give the frontend, and why does this project prefer 200?

**E7 · Swagger polish.** For `PUT /api/users/{id}`, make Swagger list the possible responses: 200, 400, 404, 409.
*Hint: `@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "...")`. Write the full package name, because our envelope class is also called `ApiResponse`.*

**E8 · Your own FSD-xx.** Create a new Spring Boot project for your assignment with the same structure:
- `common/` copied from this stage (envelope, error codes, handler, `@ValueOfEnum`)
- one feature package for your main record: payload DTO, response DTO, model, mapper, service, in-memory repository, controller
- create, list (with one filter), get, update and delete, plus one business rule with its own error code
- Swagger working, and a filled-in test checklist like docs/04 for your endpoints
