# Final Project: Enterprise Approval Workflow (Trainer Reference)

> **Trainer only. Do not share this folder with students.** It is the finished system that stages 1–13 build step by step. Show it running on Day 1 ([DEMO-SCRIPT.md](DEMO-SCRIPT.md)); students build their own version stage by stage.

## Run the demo
```bash
./start-demo.sh
```
Then open http://localhost:5173 and click a demo account (password `Password@123`). Ctrl+C stops everything.

On Windows use `start-demo.cmd` (create `backend\.env` first: see the comment in `backend\.env.example`).

| The script | |
|---|---|
| checks | Java, Node, MongoDB on `localhost:27017`, free ports 8080 / 5173 |
| creates | `backend/.env` with a random `JWT_SECRET` on the first run |
| uses | its own database `approval_workflow_demo`, **reset to the sample data on every start**, with sample dates moved to "now" |
| sets | SLA unit = **minutes** (live escalation demo); jobs every 20 s |
| logs | `.demo-logs/backend.log`, `.demo-logs/frontend.log` |

To point it at another MongoDB, set `DEMO_MONGODB_URI=...` before running the script.

**See the whole system at a glance:** [WORKFLOW.md](WORKFLOW.md) draws the request lifecycle, who may do what, one request end to end, the SYSTEM jobs, login, the backend layers and the screens.

## What it contains
```
final-project/
├── backend/            Spring Boot 4.1 · Java 21 · MongoDB · JWT  (Stages 1–8)
├── frontend/           React 19 · Vite · React Router · Axios     (Stages 9–11)
├── start-demo.sh/.cmd  one-command local demo (no Docker; Docker arrives in Stage 12)
├── DEMO-SCRIPT.md      the 25-minute Day 1 walkthrough
└── WORKFLOW.md         the complete workflow as diagrams: lifecycle, roles, each action, jobs, security, screens
```

### Backend: everything in the Master PDF
| Area | Where | Stage |
|---|---|---|
| Common envelope, error codes, validation, Swagger | `common/`, `config/` | 3 |
| MongoDB, search / filter / sort / paging, dashboard | `request/`, `dashboard/` | 4 |
| Register, login (JWT + HttpOnly cookie), logout (blacklist + TTL), roles | `auth/`, `security/`, `user/` | 5 |
| State machine as a table, `allowedActions`, submit / approve / reject / close / archive / reassign, active-request limit, auto-assignment, optimistic locking | `workflow/policy`, `workflow/service` | 6 |
| Workflow settings (SLA per priority, limits), escalation / auto-close / auto-archive jobs, append-only audit log, admin user management | `workflow/config`, `workflow/jobs`, `audit/`, `user/` | 7 |
| 58 automated tests (need MongoDB) | `src/test` | 8 |

Business rules BR-01 … BR-14 from Stage 1 are all enforced on the server. Test names refer to them.

### Frontend
| Screen | Role |
|---|---|
| Login (with demo accounts), Register | everyone |
| Dashboard (scoped numbers + bars) | everyone |
| Request list: search, filters and sort in the URL, paging | everyone (own / assigned / all) |
| New / edit draft (client + server validation) | USER |
| Request detail: buttons from `allowedActions`, approve/reject dialogs, history timeline, SLA badge | everyone |
| Users (role, activate/deactivate), Settings (+ run jobs now), Audit log | ADMIN |

The Vite dev server proxies `/api` to `localhost:8080`, so the browser sees one origin and the HttpOnly cookie just works.

## Running the parts by hand
Backend (needs `backend/.env` with `JWT_SECRET`):

```bash
cd backend && ./mvnw spring-boot:run
```

Frontend:

```bash
cd frontend && npm install && npm run dev
```

Tests (MongoDB on localhost; they use the database `approval_workflow_test`):

```bash
cd backend && ./mvnw test
```

## Differences from the stage folders
The stages are cut from this project, so later stages may still change a detail here. In particular:
- `RequestPayload` has an optional `version` (Stage 4, exercise E6) to protect edits made from an old screen.
- An extra index for the default "my requests" sort (Stage 4, exercise E3) is created at startup.
- `app.workflow.sla-unit` (HOURS / MINUTES) and `app.seed.shift-dates-to-now` exist only for the classroom demo.
