#!/usr/bin/env bash
# =============================================================================
# Starts the complete Approval Workflow demo: backend (8080) + frontend (5173).
#   ./start-demo.sh          then open http://localhost:5173   (Ctrl+C stops everything)
#
# Demo settings (only for this script, the class projects are not affected):
#   - its own database "approval_workflow_demo", reset to the sample data on every start,
#     with all sample dates moved so that the data looks "current" on the day you run it
#   - SLA numbers are MINUTES (CRITICAL = 8 minutes) so an escalation can be shown live
#   - the escalation job checks every 20 seconds
# Needs: MongoDB running on localhost:27017, JDK 21+, Node 20.19+.
# =============================================================================
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$(pwd)"

say() { printf '\033[1;34m==>\033[0m %s\n' "$1"; }
fail() { printf '\033[1;31mERROR:\033[0m %s\n' "$1"; exit 1; }

# ---- 1. prerequisites --------------------------------------------------------
command -v java >/dev/null || fail "Java is not installed (JDK 21 or newer)."
command -v node >/dev/null || fail "Node.js is not installed (20.19 or newer)."
DEMO_DB_URI="${DEMO_MONGODB_URI:-mongodb://localhost:27017/approval_workflow_demo?serverSelectionTimeoutMS=5000}"
if command -v mongosh >/dev/null; then
  mongosh "$DEMO_DB_URI" --quiet --eval 'db.runCommand({ping: 1}).ok' >/dev/null 2>&1 || fail "MongoDB is not reachable ($DEMO_DB_URI). macOS: brew services start mongodb-community@7.0"
else
  nc -z localhost 27017 2>/dev/null || fail "MongoDB is not running on localhost:27017."
fi
for port in 8080 5173; do
  if lsof -iTCP:$port -sTCP:LISTEN >/dev/null 2>&1; then fail "Port $port is already in use. Stop whatever runs there first."; fi
done

# ---- 2. backend settings -----------------------------------------------------
if [ ! -f backend/.env ]; then
  say "Creating backend/.env with a new random JWT secret (first run only)"
  sed "s|^JWT_SECRET=.*|JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')|" backend/.env.example > backend/.env
fi
export MONGODB_URI="$DEMO_DB_URI"   # override with DEMO_MONGODB_URI=... if needed
export SEED_MODE=ALWAYS
export SEED_SHIFT_DATES=true   # sample dates move to "now", so the demo works on any day
export SLA_UNIT=MINUTES
export JOBS_INTERVAL_MS=20000

# ---- 3. start both, stop both on Ctrl+C --------------------------------------
LOGS="$ROOT/.demo-logs"; mkdir -p "$LOGS"
cleanup() {
  say "Stopping..."
  [ -n "${BACK_PID:-}" ] && kill "$BACK_PID" 2>/dev/null || true
  [ -n "${FRONT_PID:-}" ] && kill "$FRONT_PID" 2>/dev/null || true
  pkill -f "approval-workflow-api" 2>/dev/null || true
}
trap cleanup EXIT INT TERM

say "Starting the backend (first run downloads dependencies, can take a few minutes)..."
(cd backend && ./mvnw -q spring-boot:run > "$LOGS/backend.log" 2>&1) &
BACK_PID=$!

if [ ! -d frontend/node_modules ]; then
  say "Installing frontend packages (first run only)..."
  (cd frontend && npm install --silent)
fi
say "Starting the frontend..."
(cd frontend && npm run dev -- --strictPort > "$LOGS/frontend.log" 2>&1) &
FRONT_PID=$!

say "Waiting for the backend..."
for i in $(seq 1 180); do
  curl -s -o /dev/null http://localhost:8080/v3/api-docs && break
  kill -0 "$BACK_PID" 2>/dev/null || fail "The backend stopped. See $LOGS/backend.log"
  sleep 2
done
curl -s -o /dev/null http://localhost:8080/v3/api-docs || fail "The backend did not start in time. See $LOGS/backend.log"

cat <<INFO

  Demo is running
  ---------------------------------------------------------------
  App       http://localhost:5173
  Swagger   http://localhost:8080/swagger-ui.html
  Logs      $LOGS
  Accounts  password Password@123 (click a name on the login page)
  ---------------------------------------------------------------
  Press Ctrl+C to stop.

INFO
if [ -z "${NO_BROWSER:-}" ] && command -v open >/dev/null; then open http://localhost:5173; fi
wait "$BACK_PID"
