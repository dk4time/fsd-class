import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { requests } from '../api/endpoints.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { PriorityBadge, SlaBadge, StatusBadge } from '../components/Badges.jsx';
import Pagination from '../components/Pagination.jsx';
import Spinner from '../components/Spinner.jsx';
import { CATEGORIES, PRIORITIES, STATUSES, formatDateTime, titleCase } from '../utils/format.js';

const TITLES = { USER: 'My requests', REVIEWER: 'Assigned to me', ADMIN: 'All requests' };
const SORTS = [
  ['createdAt,desc', 'Newest first'],
  ['createdAt,asc', 'Oldest first'],
  ['priority,desc', 'Priority (critical first)'],
  ['sla.dueAt,asc', 'SLA due soonest'],
  ['updatedAt,desc', 'Recently updated'],
];

/**
 * Server-side search, filter, sort and paging (Stage 4). All filters live in the URL
 * (?status=PENDING&page=1…), so a filtered list can be bookmarked, shared and survives refresh.
 */
export default function RequestListPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const [page, setPage] = useState(null);
  const [error, setError] = useState(null);
  const [q, setQ] = useState(params.get('q') || '');

  // Update one URL parameter; any filter change goes back to the first page
  const update = (key, value) => {
    const next = new URLSearchParams(params);
    if (value === '' || value == null || value === false) next.delete(key); else next.set(key, value);
    if (key !== 'page') next.delete('page');
    setParams(next);
  };

  // Debounce the keyword box: search 400 ms after the user stops typing
  useEffect(() => {
    const t = setTimeout(() => { if ((params.get('q') || '') !== q) update('q', q.trim()); }, 400);
    return () => clearTimeout(t);
  }, [q]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    setError(null);
    const query = Object.fromEntries(params.entries());
    requests.search({ size: 10, sort: 'createdAt,desc', ...query })
      .then((res) => setPage(res.data))
      .catch((err) => setError(err.message));
  }, [params]);

  return (
    <div>
      <div className="page-head">
        <h1>{TITLES[user.role]}</h1>
        {user.role === 'USER' && <Link className="btn btn-primary" to="/requests/new">+ New request</Link>}
      </div>

      <div className="card filters">
        <input className="grow" placeholder="Search title / description, or REQ-2026-000003" value={q} onChange={(e) => setQ(e.target.value)} />
        <select value={params.get('status') || ''} onChange={(e) => update('status', e.target.value)}>
          <option value="">Any status</option>
          <option value="PENDING,ESCALATED">Active (pending + escalated)</option>
          {STATUSES.map((s) => <option key={s} value={s}>{titleCase(s)}</option>)}
        </select>
        <select value={params.get('priority') || ''} onChange={(e) => update('priority', e.target.value)}>
          <option value="">Any priority</option>
          {PRIORITIES.map((p) => <option key={p} value={p}>{titleCase(p)}</option>)}
        </select>
        <select value={params.get('category') || ''} onChange={(e) => update('category', e.target.value)}>
          <option value="">Any category</option>
          {CATEGORIES.map((c) => <option key={c} value={c}>{titleCase(c)}</option>)}
        </select>
        <select value={params.get('sort') || 'createdAt,desc'} onChange={(e) => update('sort', e.target.value)}>
          {SORTS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
        </select>
        <label className="check"><input type="checkbox" checked={params.get('breached') === 'true'} onChange={(e) => update('breached', e.target.checked ? 'true' : '')} /> SLA breached</label>
        <label className="check"><input type="checkbox" checked={params.get('archived') === 'true'} onChange={(e) => update('archived', e.target.checked ? 'true' : '')} /> Archived</label>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {!page && !error && <Spinner />}
      {page && (
        <div className="card table-card">
          {page.content.length === 0 ? (
            <div className="empty"><p>No requests match these filters.</p></div>
          ) : (
            <table className="table clickable">
              <thead>
                <tr>
                  <th>Number</th><th>Title</th><th>Status</th><th>Priority</th>
                  {user.role !== 'USER' && <th>Requested by</th>}
                  {user.role !== 'REVIEWER' && <th>Reviewer</th>}
                  <th>SLA</th><th>Created</th>
                </tr>
              </thead>
              <tbody>
                {page.content.map((r) => (
                  <tr key={r.id} onClick={() => navigate(`/requests/${r.id}`)}>
                    <td className="mono">{r.requestNo}</td>
                    <td>
                      {r.title}
                      {r.allowedActions.length > 0 && <span className="todo" title={r.allowedActions.join(', ')}>action needed</span>}
                    </td>
                    <td><StatusBadge status={r.status} /></td>
                    <td><PriorityBadge priority={r.priority} /></td>
                    {user.role !== 'USER' && <td>{r.createdBy.name}</td>}
                    {user.role !== 'REVIEWER' && <td>{r.assignedReviewer?.name || '—'}</td>}
                    <td><SlaBadge sla={r.sla} status={r.status} /></td>
                    <td className="muted nowrap">{formatDateTime(r.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <Pagination page={page} onChange={(p) => update('page', p)} />
        </div>
      )}
    </div>
  );
}
