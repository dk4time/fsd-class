# Day 1 Demo Script: "This is what you will build"

**Length:** 25–30 minutes, at the start of Stage 1.
**Goal:** students see the finished system working before they design it. Each step names the stage that builds it.
**Show, don't share:** run it on your screen only. Students never get `final-project/`.

---

## Before class (10 minutes)
1. MongoDB is running:

```bash
brew services start mongodb-community@7.0
```

2. Start the demo from the `final-project` folder (first run: a few minutes for downloads):

```bash
./start-demo.sh
```

3. The browser opens http://localhost:5173. Keep the terminal visible: you'll want it if something fails.
4. Open a second browser window in **private/incognito** mode. You'll log in as a second person there, so you can switch roles without logging out.
5. Optional: open Postman for step 7.

The demo runs on its **own database** (`approval_workflow_demo`), reset to the sample data on every start. The sample dates are moved so the data looks current on the day you run it. Nothing you click affects the class data, so restart for a fresh demo.

Demo mode makes **SLA numbers minutes instead of hours** (CRITICAL = 8 minutes), so an escalation can happen during class.

---

## 1 · Three roles, one system (3 min)
On the login page, point at the demo accounts:

> "There are three kinds of people: **users** ask, **reviewers** decide, **admins** govern. And one invisible actor: the **system**, which watches the clock."

Click **Asha Nair** → **Log in**. Show the **Dashboard**: her numbers only.

> 🔧 *Login and roles: Stage 5. Dashboard numbers: Stage 4.*

## 2 · Create and submit (4 min)
**New request** → title *"Projector for the training room"*, priority **Low** → **Save as draft**.

- Point at the badge **Draft** and the note *"Nobody can see it until you submit it."*
- Click **Submit for approval**. A red message appears: *"You already have 1 active request(s), the maximum allowed…"*

> "The rule is: one active request per person. Who stopped her? Not the screen: the **server**. Even if someone bypasses the screen, the server says no."

> 🔧 *Business rule BR-06: designed today (Stage 1), enforced with an atomic database update (Stages 2 and 6).*

## 3 · The reviewer decides (4 min)
In the **private window**, log in as **Ravi Kumar** (reviewer). Click **My queue**: one PENDING request from Asha, with its SLA due time.

- Open it, then **Approve**, with the note *"Within budget"*.
- Show the **History** timeline: Created → Submitted → Approved, with who and when.
- Point out that the Approve and Reject buttons are now gone.

> "Buttons come from the server: it sends `allowedActions` for *this* person and *this* status."

Back in Asha's window: open the draft and **Submit** again. Now it works, and the reviewer with the fewest open requests is assigned automatically (usually Ravi; note the name shown).

> 🔧 *State machine and history: Stage 6. Reviewer auto-assignment: Stage 6 (built from a Stage 2 aggregation).*

## 4 · Reject needs a reason (2 min)
As **the reviewer shown on the request** (Ravi or Meena, so log in as that one): open it → **Reject** → type *"no"* → *"Please write at least 10 characters"*. Type a proper reason and reject.

> 🔧 *Validation: Stage 3. Rule BR-04: Stage 6.*

## 5 · The clock escalates (5 min, start early)
In a **third** login, as **Priya Sharma** (admin): **Settings** → set **Critical** SLA to **1** (demo mode: minutes) → **Save settings**.
As **Asha** (her slot is free again after step 4): **New request**, priority **Critical** → save → **Submit**.

Talk for a minute (explain the SLA badge and its due time), then refresh. The status becomes **Escalated** with **SLA breached**, done by **System** (see the history timeline).

As its **assigned reviewer**: open it. The yellow note says only an administrator can decide now, and there are no buttons.
As **Priya**: **Escalated** menu → open it → **Approve**. The badge still says **SLA breached**:

> "Approving later doesn't erase the fact that it was late. A breach is permanent."

If you're short on time, use **Settings → Run jobs now** instead of waiting.

> 🔧 *Scheduled jobs, server time, permanent breach (BR-08, BR-09): Stage 7.*

## 6 · The admin's view (4 min)
As **Priya**:
- **All requests**: filter by status and priority, search *"laptop"*, sort by priority. Point at the URL: the filters are in it.
- **Users**: deactivate Karthik. In another window, Karthik is logged out on his very next click.
- **Audit log**: every login, submit, approval, escalation (by *System*), settings change and deactivation, newest first.

> "Nobody, not even the admin, can edit or delete the audit log. There is simply no API for it."

> 🔧 *Search, filters, paging: Stage 4. Admin and audit: Stage 7. Frontend: Stages 9–11.*

## 7 · "Can't I just call the API?" (3 min, optional)
In Postman, or in Swagger at http://localhost:8080/swagger-ui.html:
1. Log in as Asha (`POST /api/auth/login`).
2. Call `POST /api/requests/{id}/approve` on her own request → **403**.

> "Hiding buttons is not security. Every rule is checked on the server, for every call."

> 🔧 *Stage 5.*

## 8 · Close: the plan (2 min)
Show [../ROADMAP.md](../ROADMAP.md): 13 stages over 20 days. Then:

> "Today, Stage 1: we design exactly this, on paper, before writing any code. Then you design **your own** FSD assignment the same way."

---

## If something goes wrong
| Problem | Fix |
|---|---|
| `MongoDB is not reachable` | `brew services start mongodb-community@7.0` |
| `Port 8080 is already in use` | another app (or an old demo) is running. Stop it, or run `lsof -i :8080` to find it. |
| Backend did not start | read `final-project/.demo-logs/backend.log` (most often: wrong Java version, or no internet on the first run) |
| A page shows "Cannot reach the server" | the backend stopped; check the terminal |
| You want a clean start | Ctrl+C, then run `./start-demo.sh` again (the data resets) |
