# FSD Course Roadmap: Enterprise Approval Workflow (Java Full Stack)

**Reference project:** FSD-MASTER, Enterprise Approval Workflow Management System
**Stack:** Java 21 · Spring Boot 4.1.x · MongoDB 7.0+ (8.x recommended) · React 19 (Vite) · Node 22 LTS
**Duration:** 20 days
**Format:** every stage is a separate, self-contained project folder. Each stage starts from the previous stage's finished state and ends with something that runs.

> The Master PDF names MERN as the stack. This course builds the same system with Spring Boot instead of Node/Express. The General Instructions allow students to choose their own stack, so this is within the rules.

---

## Stage map

| Stage | Folder | Topic | Days |
|---|---|---|---|
| 1 | `stage-01-requirements-db-design` | Requirement analysis, workflow state machine, MongoDB schema design, index plan, API contract | D1–D2 |
| 2 | `stage-02-mongodb-crud-aggregation-indexing` | mongosh CRUD, update operators, aggregation pipelines, indexes and `explain()` | D3–D4 |
| 3 | `stage-03-springboot-crud-inmemory` | Layered Spring Boot API for one model (users with USER/REVIEWER/ADMIN roles) with temporary in-memory storage, common response, custom exceptions, `@RestControllerAdvice`, Bean Validation, Swagger | D5–D6 |
| 4 | `stage-04-springboot-mongodb` | The same user API on Spring Data MongoDB: auditing, unique index, `MongoTemplate` + `Criteria`, pagination, search, filter, sort, one aggregation endpoint | D7–D8 |
| 5 | `stage-05-security-jwt` | Spring Security, BCrypt, JWT, HttpOnly cookie, roles, 401/403 handlers, logout + token blacklist (TTL) | D9–D10 |
| 6 | `stage-06-workflow-business-rules` | State machine, transition endpoints, history, business rules, configurable active-request limit, optimistic locking | D11–D12 |
| 7 | `stage-07-sla-escalation-audit` | Server-time SLA, `@Scheduled` escalation and auto-close, immutable audit log, archival | D13 |
| 8 | `stage-08-backend-testing` | JUnit 5, Mockito, `@WebMvcTest`, Testcontainers, Postman collection, logging, Actuator | D14 |
| 9 | `stage-09-react-foundations-auth` | Vite, routing, Axios client, AuthContext, protected and role-based routes, login/register | D15 |
| 10 | `stage-10-react-dashboards-records` | Role dashboards, server-side pagination/search/filter/sort, forms with server field errors | D16 |
| 11 | `stage-11-react-workflow-admin` | Workflow actions from `allowedActions`, history timeline, SLA badges, admin users/config/audit, charts | D17 |
| 12 | `stage-12-deployment` | MongoDB Atlas, Docker, Render/Railway, Vercel/Netlify, CORS, cross-site cookies, README | D18 |
| 13 | `stage-13-capstone-patterns` | Pattern guide mapping FSD-01 to FSD-50, plus a 3-hour mock assignment | D19–D20 |

Security comes **before** workflow on purpose. Students build JWT and roles first in the 3-hour exam too, and the workflow rules (who may approve, `createdBy`, audit actor) then get the logged-in user from a trusted source from the start.

---

## What every stage folder contains

```
stage-NN-<topic>/
├── README.md            lab sheet: goals, concepts, steps, exit checklist
├── docs/                concept notes and diagrams for the stage
├── exercises/           practice tasks + "apply to your FSD-xx" task
├── TRAINER-NOTES.md     timing, discussion prompts, answer key (remove before sharing)
└── <code>               the runnable project for the stage (from Stage 2 onward)
```

## Classroom setup (install before Day 3)

| Tool | Needed from | Check |
|---|---|---|
| MongoDB Community 7.0+ (8.x recommended) + **mongosh** | Stage 2 | `mongosh --version` |
| MongoDB Compass | Stage 2 | GUI |
| JDK 21 | Stage 3 | `java -version` |
| Maven 3.9+ (or the wrapper in each project) | Stage 3 | `mvn -v` |
| IntelliJ IDEA / VS Code with Java extensions | Stage 3 | |
| Postman | Stage 3 | |
| Node 22 LTS | Stage 9 | `node -v` |
| Git + GitHub account | Day 1 | `git --version` |
| MongoDB Atlas, Render/Railway, Vercel/Netlify accounts | Stage 12 | |
