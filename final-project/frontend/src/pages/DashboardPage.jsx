import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { dashboard } from '../api/endpoints.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Spinner from '../components/Spinner.jsx';
import { PRIORITIES, STATUSES, titleCase } from '../utils/format.js';

const SCOPE = {
  USER: 'Your requests',
  REVIEWER: 'Requests assigned to you',
  ADMIN: 'All requests in the system',
};

/** GET /api/dashboard/stats: the same endpoint for every role; the server scopes the numbers. */
export default function DashboardPage() {
  const { user } = useAuth();
  const [stats, setStats] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    dashboard.stats().then((res) => setStats(res.data)).catch((err) => setError(err.message));
  }, []);

  if (error) return <div className="alert alert-error">{error}</div>;
  if (!stats) return <Spinner />;

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Hello, {user.name.split(' ')[0]}</h1>
          <p className="muted">{SCOPE[user.role]} · archived requests are not counted</p>
        </div>
        <div className="actions">
          {user.role === 'USER' && <Link className="btn btn-primary" to="/requests/new">+ New request</Link>}
          {user.role === 'REVIEWER' && <Link className="btn btn-primary" to="/requests?status=PENDING&sort=sla.dueAt,asc">Open my queue</Link>}
          {user.role === 'ADMIN' && <Link className="btn btn-primary" to="/requests?status=ESCALATED">Escalated requests</Link>}
        </div>
      </div>

      <div className="tiles">
        <Tile label="Total" value={stats.total} />
        <Tile label="Waiting for decision" value={(stats.byStatus.PENDING || 0) + (stats.byStatus.ESCALATED || 0)} />
        <Tile label="SLA breached" value={stats.breached} tone={stats.breached ? 'danger' : undefined} />
        <Tile label="Avg. decision time" value={`${stats.avgDecisionHours} h`} />
      </div>

      <div className="grid-2">
        <Bars title="By status" data={stats.byStatus} order={STATUSES} link={(k) => `/requests?status=${k}`} kind="status" />
        <Bars title="By priority" data={stats.byPriority} order={[...PRIORITIES].reverse()} link={(k) => `/requests?priority=${k}`} kind="priority" />
      </div>
    </div>
  );
}

function Tile({ label, value, tone }) {
  return (
    <div className={`card tile${tone ? ` tile-${tone}` : ''}`}>
      <div className="tile-value">{value}</div>
      <div className="tile-label">{label}</div>
    </div>
  );
}

function Bars({ title, data, order, link, kind }) {
  const max = Math.max(1, ...Object.values(data));
  return (
    <div className="card">
      <h3>{title}</h3>
      {order.map((key) => (
        <Link key={key} to={link(key)} className="bar-row">
          <span className="bar-label">{titleCase(key)}</span>
          <span className="bar-track"><span className={`bar-fill ${kind}-${key.toLowerCase()}`} style={{ width: `${((data[key] || 0) / max) * 100}%` }} /></span>
          <span className="bar-value">{data[key] || 0}</span>
        </Link>
      ))}
    </div>
  );
}
