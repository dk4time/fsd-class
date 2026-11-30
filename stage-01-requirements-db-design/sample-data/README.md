# Sample data

One JSON array per collection, in MongoDB Extended JSON (`$oid`, `$date`, `$numberLong`). Stage 2 imports these files and builds every query on them.

| File | Docs | What it covers |
|---|---|---|
| `users.json` | 7 | 1 ADMIN, 2 REVIEWERs, 4 USERs (one inactive) |
| `requests.json` | 13 | every status, one escalated with breach, one escalated then approved by ADMIN, one archived, one soft-deleted draft |
| `audit_logs.json` | 61 | registrations, role and status changes, logins (incl. failed), every request action, one config change |
| `workflow_config.json` | 1 | default rules |
| `counters.json` | 1 | `requestNo-2026` at 13 |

Reference date for the data: **29 Nov 2026**. The two PENDING requests have SLA due dates on 30 Nov 2026. If you run the Stage 7 escalation job later than that, they will escalate, which is correct.

## Test accounts

All accounts use the password `Password@123` (stored as a BCrypt hash). These are test values for this training project only.

| Name | Email | Role | Notes |
|---|---|---|---|
| Priya Sharma | admin@approvalflow.test | ADMIN | |
| Ravi Kumar | ravi.reviewer@approvalflow.test | REVIEWER | 1 PENDING in queue (REQ-2026-000003) |
| Meena Iyer | meena.reviewer@approvalflow.test | REVIEWER | 1 PENDING (REQ-2026-000009); REQ-2026-000005 escalated away from her |
| Asha Nair | asha@approvalflow.test | USER | active count 1, so submitting her DRAFT fails (BR-06) |
| Karthik Raj | karthik@approvalflow.test | USER | active count 1 (ESCALATED request) |
| Divya Menon | divya@approvalflow.test | USER | active count 1, has a DRAFT |
| Suresh Babu | suresh@approvalflow.test | USER | **inactive**: login must fail |

## Requests at a glance

| No | Owner | Priority | Status | Notes |
|---|---|---|---|---|
| 000001 | Asha | MEDIUM | CLOSED | approved, auto-closed, **archived** |
| 000002 | Asha | LOW | REJECTED | not yet closed |
| 000003 | Asha | MEDIUM | PENDING | reviewer Ravi |
| 000004 | Asha | LOW | DRAFT | edited twice |
| 000005 | Karthik | CRITICAL | ESCALATED | **breached**, waiting for ADMIN |
| 000006 | Karthik | MEDIUM | APPROVED | not yet closed |
| 000007 | Karthik | LOW | DRAFT | **soft-deleted** |
| 000008 | Divya | HIGH | CLOSED | escalated → approved by ADMIN; breach stays `true` |
| 000009 | Divya | HIGH | PENDING | reviewer Meena |
| 000010 | Divya | MEDIUM | DRAFT | |
| 000011 | Suresh | LOW | CLOSED | rejected, auto-closed |
| 000012 | Asha | HIGH | CLOSED | approved, closed by ADMIN |
| 000013 | Karthik | LOW | REJECTED | |

## Import (Stage 2)

```bash
cd stage-01-requirements-db-design/sample-data
```

```bash
for c in users requests audit_logs workflow_config counters; do mongoimport --db approval_workflow --collection $c --drop --jsonArray --file $c.json; done
```

`--drop` replaces the collection each time, so you can reset the data whenever an exercise goes wrong.
