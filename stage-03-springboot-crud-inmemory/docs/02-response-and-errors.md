# 02 · Common Response and Centralized Error Handling

## One shape for everything
```json
{ "success": true,  "status": 200, "code": null, "message": "User fetched", "data": { "id": "6744b0a1f1a2b3c4d5e6f001", "name": "Priya Sharma", ... }, "errors": null, "timestamp": "...", "path": "/api/users/6744b0a1f1a2b3c4d5e6f001" }
{ "success": false, "status": 409, "code": "EMAIL_EXISTS", "message": "Email asha@approvalflow.test is already registered", "data": null, "errors": null, "timestamp": "...", "path": "/api/users" }
```
The frontend (Stage 9) writes **one** Axios interceptor: `success` says which branch, `message` goes in a toast, `code` drives special handling, and `errors` goes next to the form fields.

| Field | Success | Error |
|---|---|---|
| `success` | `true` | `false` |
| `status` | 200 / 201 | 400 / 404 / 405 / 409 / 415 / 500 |
| `code` | `null` | an `ErrorCode` name |
| `message` | what happened | why it failed, in a sentence a user can read |
| `data` | the result | `null` |
| `errors` | `null` | list of `{field, message}` for 400 VALIDATION_FAILED, otherwise `null` |
| `timestamp`, `path` | when and where | when and where |

Controllers create it with `ApiResponse.ok(message, data)` or `ApiResponse.created(...)` (paired with `@ResponseStatus(HttpStatus.CREATED)`).

## Error codes live in one enum
`ErrorCode` holds every code from the Stage 1 contract with its HTTP status, including the ones later stages need. A service never picks a status number: it picks a code, and the code knows its status.

```java
// UserService
throw new BusinessRuleException(ErrorCode.EMAIL_EXISTS, "Email " + normalized + " is already registered");   // → 409
throw new ResourceNotFoundException("User", id);                                                            // → 404 NOT_FOUND
```

The codes this stage uses: `VALIDATION_FAILED`, `MALFORMED_REQUEST` (400), `NOT_FOUND` (404), `METHOD_NOT_ALLOWED` (405), `EMAIL_EXISTS` (409), `UNSUPPORTED_MEDIA_TYPE` (415), `INTERNAL_ERROR` (500). The others are used from Stage 5 on.

## Exception hierarchy
```
RuntimeException
└── ApiException (ErrorCode + message)
    ├── ResourceNotFoundException   404 NOT_FOUND
    ├── ForbiddenException          403 FORBIDDEN_ACTION / NOT_OWNER ...   (used from Stage 5)
    └── BusinessRuleException       409 EMAIL_EXISTS, and every later BR-xx rule
```
The subclasses only make the code easier to read; the handler treats them all as `ApiException`.

## What the handler maps
| Exception | Thrown when | Response |
|---|---|---|
| `ApiException` (and subclasses) | our services decide | its `ErrorCode` |
| `MethodArgumentNotValidException` | `@Valid @RequestBody` fails | 400 `VALIDATION_FAILED` + `errors[]` |
| `HandlerMethodValidationException` | constraints on `@RequestParam` / `@PathVariable` fail | 400 `VALIDATION_FAILED` + `errors[]` |
| `ConstraintViolationException` | `@Validated` beans outside controllers | 400 `VALIDATION_FAILED` |
| `HttpMessageNotReadableException` | missing body, broken JSON, wrong JSON type | 400 `MALFORMED_REQUEST` |
| `MethodArgumentTypeMismatchException` | `?page=abc` for an `int` | 400 `MALFORMED_REQUEST` |
| `MissingServletRequestParameterException` | required parameter missing | 400 `MALFORMED_REQUEST` |
| `NoResourceFoundException` | URL matches no controller | 404 `NOT_FOUND` |
| `HttpRequestMethodNotSupportedException` | e.g. `PATCH /api/users` | 405 `METHOD_NOT_ALLOWED` |
| `HttpMediaTypeNotSupportedException` | body not `application/json` | 415 `UNSUPPORTED_MEDIA_TYPE` |
| `Exception` (anything else) | a bug | 500 `INTERNAL_ERROR` + reference id; details in the server log only |

## Design decisions worth discussing
- **Why not `try/catch` in controllers?** Every controller would repeat the same code, and someone would eventually forget one. One `@RestControllerAdvice` covers every endpoint, including ones written next month.
- **Why not extend `ResponseEntityExceptionHandler`?** It returns Spring's `ProblemDetail` format (RFC 9457). That is a fine standard, but we want *our* envelope everywhere, so each case is handled explicitly. Mention `ProblemDetail` to students as the alternative they may see in other projects.
- **Why hide the 500 message?** `ex.getMessage()` can contain class names, SQL or file paths. The client gets a reference id; the log holds the stack trace under the same id.
- **Why `server.error.include-stacktrace: never`?** It protects errors that never reach our handler (for example, errors inside filters, from Stage 5).
- **Security errors (Stage 5)** are thrown in filters *before* a controller runs, so `@RestControllerAdvice` never sees them. Stage 5 adds an `AuthenticationEntryPoint` and an `AccessDeniedHandler` that write the same envelope.
