@echo off
REM Starts the Approval Workflow demo on Windows: two windows (backend + frontend).
REM Needs MongoDB running on localhost:27017, JDK 21+, Node 20.19+.
REM First run: copy backend\.env.example to backend\.env and set JWT_SECRET (see the comment in that file).
cd /d "%~dp0"
if not exist backend\.env (
  echo Create backend\.env first: copy backend\.env.example backend\.env  and fill in JWT_SECRET.
  exit /b 1
)
set MONGODB_URI=mongodb://localhost:27017/approval_workflow_demo?serverSelectionTimeoutMS=5000
set SEED_MODE=ALWAYS
set SEED_SHIFT_DATES=true
set SLA_UNIT=MINUTES
set JOBS_INTERVAL_MS=20000
start "Approval backend" cmd /k "cd backend && mvnw.cmd spring-boot:run"
if not exist frontend\node_modules (cd frontend && call npm install && cd ..)
start "Approval frontend" cmd /k "cd frontend && npm run dev -- --strictPort"
echo.
echo Wait until the backend window says "Started ApprovalWorkflowApplication", then open http://localhost:5173
echo Close both windows to stop.
