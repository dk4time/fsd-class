import { useEffect, useState } from 'react';
import { admin } from '../../api/endpoints.js';
import Pagination from '../../components/Pagination.jsx';
import Spinner from '../../components/Spinner.jsx';
import { useToast } from '../../components/Toast.jsx';
import { formatDateTime, titleCase } from '../../utils/format.js';

const ACTIONS = ['LOGIN_SUCCESS', 'LOGIN_FAILED', 'LOGOUT', 'USER_REGISTERED', 'REQUEST_CREATED', 'REQUEST_UPDATED', 'REQUEST_DELETED',
  'REQUEST_SUBMITTED', 'REQUEST_APPROVED', 'REQUEST_REJECTED', 'REQUEST_ESCALATED', 'REQUEST_REASSIGNED', 'REQUEST_CLOSED',
  'REQUEST_ARCHIVED', 'USER_ROLE_CHANGED', 'USER_STATUS_CHANGED', 'CONFIG_UPDATED'];

/** { before: {role: "USER"}, after: {role: "REVIEWER"} } -> "before: role USER · after: role REVIEWER" */
function describe(details) {
  if (!details) return '';
  const show = (v) => (v && typeof v === 'object' ? Object.entries(v).map(([k, x]) => `${k} ${show(x)}`).join(', ') : String(v));
  return Object.entries(details).map(([k, v]) => `${k}: ${show(v)}`).join(' · ');
}

/** Read-only by design (BR-10): there is no edit or delete anywhere in the API. */
export default function AuditPage() {
  const toast = useToast();
  const [filters, setFilters] = useState({ action: '', entityId: '', from: '', to: '', page: 0 });
  const [page, setPage] = useState(null);

  useEffect(() => {
    const params = { page: filters.page, size: 20 };
    for (const k of ['action', 'entityId', 'from', 'to']) if (filters[k]) params[k] = filters[k];
    admin.audit(params).then((res) => setPage(res.data)).catch((err) => toast.show(err.message, 'error'));
  }, [filters, toast]);

  const set = (k) => (e) => setFilters({ ...filters, [k]: e.target.value, page: 0 });

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Audit log</h1>
          <p className="muted">Every critical action, newest first. Entries can never be edited or deleted.</p>
        </div>
      </div>
      <div className="card filters">
        <select value={filters.action} onChange={set('action')}>
          <option value="">Any action</option>
          {ACTIONS.map((a) => <option key={a} value={a}>{a}</option>)}
        </select>
        <input placeholder="Entity, e.g. REQ-2026-000003" value={filters.entityId} onChange={set('entityId')} />
        <label className="check">From <input type="date" value={filters.from} onChange={set('from')} /></label>
        <label className="check">To <input type="date" value={filters.to} onChange={set('to')} /></label>
      </div>
      {!page ? <Spinner /> : (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>When</th><th>Action</th><th>Who</th><th>Entity</th><th>Details</th></tr></thead>
            <tbody>
              {page.content.map((e) => (
                <tr key={e.id}>
                  <td className="nowrap muted">{formatDateTime(e.at)}</td>
                  <td><span className={`badge audit-${e.action.split('_')[0].toLowerCase()}`}>{e.action}</span></td>
                  <td>{e.actor.role === 'SYSTEM' ? <em>System</em> : <>{e.actor.email || '—'}{e.actor.role && <span className="muted"> · {titleCase(e.actor.role)}</span>}</>}</td>
                  <td className="mono" title={e.entityId || ''}>{/^[0-9a-f]{24}$/.test(e.entityId || '') ? `…${e.entityId.slice(-6)}` : e.entityId || '—'}</td>
                  <td className="details">{describe(e.details)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pagination page={page} onChange={(p) => setFilters({ ...filters, page: p })} />
        </div>
      )}
    </div>
  );
}
