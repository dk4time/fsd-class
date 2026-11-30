# 03 · Validation

## Three places, three jobs
| Where | Checks | Example | Error |
|---|---|---|---|
| **DTO** (Bean Validation) | shape of the input, without looking anything up | name 2–60 chars, email looks like an email, role is one of the enum values | 400 `VALIDATION_FAILED` |
| **Service** | rules that need stored data | the email is not already used by another account | 404 / 409 |
| **Database** (Stage 4 unique index) | last line of defence | unique email, even if two requests arrive at the same moment | duplicate key → 409 |

The frontend validates too (Stage 10), but only for a quicker user experience. It is never the only check.

**Why is "email already used" not an annotation?** An annotation sees only the JSON it is given. To know whether the email is taken, you must look in the stored data, and that is the service's job.

## Annotations used on `UserPayload`
| Field | Annotations | Message when it fails |
|---|---|---|
| `name` | `@NotBlank`, `@Size(min = 2, max = 60)` | "Name is required", "Name must be 2 to 60 characters" |
| `email` | `@NotBlank`, `@Email`, `@Size(max = 100)` | "Email is required", "Email must be a valid email address" |
| `role` | `@NotBlank`, `@ValueOfEnum(enumClass = Role.class)` | "Role is required", "must be one of USER, REVIEWER, ADMIN" |
| `active` | none (optional `Boolean`) | — |

| Annotation | Meaning | Note |
|---|---|---|
| `@NotBlank` | not null, not empty, not only spaces | for Strings; use `@NotNull` for other types |
| `@Size(min, max)` | length range | `null` passes, so pair it with `@NotBlank` |
| `@Email` | looks like `name@domain` | `null` passes; spaces around the address fail |
| `@ValueOfEnum(enumClass)` | custom: one of the enum's names | see below |

Others you will use soon: `@Pattern(regexp)`, `@Min/@Max`, `@Positive`, `@PositiveOrZero`, `@Digits`, `@Future`, `@Past`, `@NotEmpty` (collections), `@Valid` (nested objects).

**Every annotation has its own `message`.** Write messages for the user ("Name must be 2 to 60 characters"), not for the developer ("size must be between 2 and 60").

## Turning validation on
| Input | How | Exception on failure |
|---|---|---|
| JSON body | `@Valid @RequestBody UserPayload payload` | `MethodArgumentNotValidException` |
| Path / query parameter | put the constraint on the parameter: `@PathVariable @Pattern(...) String id`, `@RequestParam @ValueOfEnum(...) String role` | `HandlerMethodValidationException` (Spring 6.1+ does this automatically for controllers) |

Without `@Valid` the annotations on the DTO do nothing. This is the most common Stage 3 bug.

## The custom constraint `@ValueOfEnum`
A custom constraint has two parts:

1. **The annotation** (`ValueOfEnum.java`): `@Constraint(validatedBy = ...)`, plus the three required members `message`, `groups` and `payload`, plus our own `enumClass`.
2. **The validator** (`ValueOfEnumValidator.java`): `initialize()` reads the annotation once; `isValid()` runs for every value.

**Why not make the DTO field type `Role`?** With `Role role`, Jackson fails while reading the JSON for `"role": "MANAGER"`, before validation runs. The client gets 400 `MALFORMED_REQUEST` with no field name. With `String` + `@ValueOfEnum`, the client gets `{ "field": "role", "message": "must be one of USER, REVIEWER, ADMIN" }`, together with every other field error in the same response.

The same annotation works on the query parameter: `GET /api/users?role=MANAGER` → 400 with `field: "role"`.

## What validation does not do
- **Unknown fields are ignored.** `"id": "fff..."` or `"createdAt": ...` in a create body does nothing, because `UserPayload` has no such field. That is the point: the server owns those values. To *reject* unknown fields instead, set `spring.jackson.deserialization.fail-on-unknown-properties: true`.
- **Clean-up is the mapper's job:** `@NotBlank` rejects `"   "`, but `"  Lakshmi  "` passes. `UserMapper` trims the name and lower-cases the email before saving, so `Asha@ApprovalFlow.TEST` and `asha@approvalflow.test` are the same account.
- **Cross-field rules** (e.g. "an ADMIN must use a company email") need a class-level constraint or a service check.
