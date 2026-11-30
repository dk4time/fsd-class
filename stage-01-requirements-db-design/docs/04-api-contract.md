# 04 · API Contract (draft)

Written **before** any code, so backend and frontend agree on paths, roles and JSON shapes. The **Stage** column says when each endpoint is built.

Base path: `/api` · JSON only · times in ISO-8601 UTC (`2026-11-03T09:15:00Z`)

---

## 1. Common response envelope (every response, NFR-04)

**Success**
```json
{
  "success": true,
  "status": 200,
  "message": "Request fetched successfully",
  "data": { "...": "..." },
  "errors": null,
  "timestamp": "2026-11-03T09:15:00Z",
  "path": "/api/requests/6744c0a1f1a2b3c4d5e6f701"
}
```

**Error**
```json
{
  "success": false,
  "status": 409,
  "code": "ACTIVE_REQUEST_LIMIT",
  "message": "You already have 1 active request. Limit is 1.",
  "data": null,
  "errors": null,
  "timestamp": "2026-11-03T09:15:00Z",
  "path": "/api/requests/6744c0a1f1a2b3c4d5e6f705/submit"
}
```

**Validation error** (`errors` lists each bad field)
```json
{
  "success": false,
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Validation failed",
  "data": null,
  "errors": [
    { "field": "title", "message": "Title must be 5 to 120 characters" },
    { "field": "priority", "message": "Priority must be one of LOW, MEDIUM, HIGH, CRITICAL" }
  ],
  "timestamp": "2026-11-03T09:15:00Z",
  "path": "/api/requests"
}
```

**Paged data** (inside `data`)
```json
{
  "content": [ { "...": "..." } ],
  "page": 0,
  "size": 10,
  "totalElements": 42,
  "totalPages": 5,
  "first": true,
  "last": false,
  "sort": "createdAt,desc"
}
```

---

## 2. Status codes and error codes

| HTTP | `code` | When |
|---|---|---|
| 200 | — | read, update, action succeeded |
| 201 | — | created (register, create request) |
| 400 | `VALIDATION_FAILED` | invalid body or query parameter |
| 400 | `MALFORMED_REQUEST` | unreadable JSON, wrong type, bad id format |
| 401 | `UNAUTHORIZED` | no token, expired token, blacklisted token |
| 401 | `BAD_CREDENTIALS` | wrong email or password (same message for both) |
| 403 | `FORBIDDEN_ACTION` | role not allowed this action (BR-02, BR-08) |
| 403 | `NOT_OWNER` / `NOT_ASSIGNED` | record outside the caller's scope (BR-03, BR-07) |
| 403 | `ACCOUNT_INACTIVE` | login by a deactivated user |
| 404 | `NOT_FOUND` | id does not exist, or is soft-deleted |
| 409 | `INVALID_TRANSITION` | transition not in the table (BR-01) |
| 409 | `NOT_EDITABLE` / `REQUEST_FINALIZED` | edit outside DRAFT (BR-03, BR-05) |
| 409 | `ACTIVE_REQUEST_LIMIT` | BR-06 |
| 409 | `REQUEST_ARCHIVED` | BR-11 |
| 409 | `EMAIL_EXISTS` | BR-13 |
| 409 | `SELF_MODIFICATION` | BR-14 |
| 409 | `NO_REVIEWER_AVAILABLE` | submit when no active reviewer exists |
| 409 | `CONCURRENT_MODIFICATION` | version check failed |
| 500 | `INTERNAL_ERROR` | anything unexpected (no stack trace in the response) |

---

## 3. Endpoints

Role key: **P** public · **U** USER · **R** REVIEWER · **A** ADMIN · **★** any logged-in user

### 3.1 Auth (Stage 5)

| Method | Path | Role | Body | Returns |
|---|---|---|---|---|
| POST | `/api/auth/register` | P | `{ name, email, password }` | 201, user (role USER) |
| POST | `/api/auth/login` | P | `{ email, password }` | 200, `{ user, accessToken, expiresAt }` + `Set-Cookie` (HttpOnly) |
| POST | `/api/auth/logout` | ★ | — | 200; token blacklisted, cookie cleared |
| GET | `/api/auth/me` | ★ | — | current user |

Password rule: 8–64 chars, at least one letter and one digit.

### 3.2 Requests

| Method | Path | Role | Stage | Notes |
|---|---|---|---|---|
| POST | `/api/requests` | U | 3 | body `{ title, description, category, priority }` → 201, DRAFT |
| GET | `/api/requests` | ★ | 3 → 4 | paged list, scoped by role (FR-REQ-04); query params below |
| GET | `/api/requests/{id}` | ★ | 3 | scoped; includes `history` and `allowedActions` (Stage 6) |
| PUT | `/api/requests/{id}` | U | 3 | owner, DRAFT only (BR-03); same body as create |
| DELETE | `/api/requests/{id}` | U | 3 | owner, DRAFT only; soft delete |
| POST | `/api/requests/{id}/submit` | U | 6 | T3 |
| POST | `/api/requests/{id}/approve` | R, A | 6 | body `{ remarks? }`; T4 / T7 |
| POST | `/api/requests/{id}/reject` | R, A | 6 | body `{ reason }` required; T5 / T8 |
| POST | `/api/requests/{id}/close` | A | 7 | T9 / T10 |
| POST | `/api/requests/{id}/archive` | A | 7 | CLOSED only |
| PATCH | `/api/requests/{id}/reviewer` | A | 6 | body `{ reviewerId }`; PENDING only |
| GET | `/api/requests/{id}/history` | ★ | 6 | scoped |

**List query parameters** (`GET /api/requests`, Stage 4)

| Param | Example | Notes |
|---|---|---|
| `page` | `0` | zero-based, default 0 |
| `size` | `10` | default 10, max 100 |
| `sort` | `createdAt,desc` | allowed fields: `createdAt`, `updatedAt`, `priority`, `status`, `sla.dueAt`, `requestNo` |
| `q` | `laptop` | keyword search: title, description, request number |
| `status` | `PENDING,ESCALATED` | comma-separated |
| `priority` | `HIGH` | comma-separated |
| `category` | `IT` | comma-separated |
| `from`, `to` | `2026-11-01`, `2026-11-30` | `createdAt` range, inclusive |
| `breached` | `true` | only SLA-breached requests |
| `archived` | `false` | default `false` |

Example: `GET /api/requests?status=PENDING&priority=HIGH,CRITICAL&q=laptop&sort=sla.dueAt,asc&page=0&size=10`

**Request response (`data`)**
```json
{
  "id": "6744c0a1f1a2b3c4d5e6f703",
  "requestNo": "REQ-2026-000003",
  "title": "New laptop for data team",
  "description": "Replace two laptops older than five years.",
  "category": "IT",
  "priority": "HIGH",
  "status": "PENDING",
  "createdBy": { "userId": "6744b0a1f1a2b3c4d5e6f004", "name": "Asha Nair" },
  "assignedReviewer": { "userId": "6744b0a1f1a2b3c4d5e6f002", "name": "Ravi Kumar" },
  "submittedAt": "2026-11-20T10:00:00Z",
  "sla": { "dueAt": "2026-11-21T10:00:00Z", "breached": false, "breachedAt": null },
  "decision": null,
  "archived": false,
  "createdAt": "2026-11-20T09:30:00Z",
  "updatedAt": "2026-11-20T10:00:00Z",
  "version": 1,
  "allowedActions": ["APPROVE", "REJECT"]
}
```

`allowedActions` is computed for the **caller**: the same request returns `["APPROVE","REJECT"]` to its assigned reviewer and `[]` to its creator.

### 3.3 Dashboard (Stage 4 aggregation, scoped by role)

| Method | Path | Role | Returns |
|---|---|---|---|
| GET | `/api/dashboard/stats` | ★ | counts by status, by priority, breached count, average decision hours; USER = own, REVIEWER = assigned, ADMIN = all |

### 3.4 Admin

| Method | Path | Role | Stage | Notes |
|---|---|---|---|---|
| GET | `/api/admin/users` | A | 5 | paged; filter `role`, `active`, `q` |
| PATCH | `/api/admin/users/{id}/role` | A | 7 | `{ role }`; not self (BR-14) |
| PATCH | `/api/admin/users/{id}/status` | A | 7 | `{ active }`; not self (BR-14) |
| GET | `/api/admin/config` | A | 7 | workflow config |
| PUT | `/api/admin/config` | A | 7 | `{ slaHours, maxActiveRequestsPerUser, autoCloseAfterDays, archiveAfterDays }` |
| GET | `/api/admin/audit-logs` | A | 7 | paged; filter `action`, `actorId`, `entityType`, `entityId`, `from`, `to` |

There is **no** `PUT`, `PATCH` or `DELETE` on `/api/admin/audit-logs`. The endpoint that does not exist is the strongest guarantee of BR-10.

---

## 4. README endpoint table (copy into the final README)

The submission checklist asks for method, path and role for every endpoint. The tables above are already in that shape; Stage 12 copies them into the README.
