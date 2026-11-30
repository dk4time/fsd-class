import { useEffect, useState } from 'react';
import { admin } from '../../api/endpoints.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import Pagination from '../../components/Pagination.jsx';
import Spinner from '../../components/Spinner.jsx';
import { useToast } from '../../components/Toast.jsx';
import { ROLES, formatDateTime, titleCase } from '../../utils/format.js';

/** FR-ADM-01. Changes take effect on the user's next request (the server re-reads role and status). */
export default function UsersPage() {
  const { user: me } = useAuth();
  const toast = useToast();
  const [filters, setFilters] = useState({ q: '', role: '', page: 0 });
  const [page, setPage] = useState(null);

  const load = () => {
    const params = { page: filters.page, size: 20, sort: 'name,asc' };
    if (filters.q) params.q = filters.q;
    if (filters.role) params.role = filters.role;
    admin.users(params).then((res) => setPage(res.data)).catch((err) => toast.show(err.message, 'error'));
  };
  useEffect(load, [filters]); // eslint-disable-line react-hooks/exhaustive-deps

  async function change(action) {
    try {
      const res = await action();
      toast.show(`${res.message}: ${res.data.name}`);
      load();
    } catch (err) {
      toast.show(err.message, 'error'); // e.g. SELF_MODIFICATION
    }
  }

  return (
    <div>
      <div className="page-head"><h1>Users</h1></div>
      <div className="card filters">
        <input className="grow" placeholder="Search name or email" value={filters.q} onChange={(e) => setFilters({ ...filters, q: e.target.value, page: 0 })} />
        <select value={filters.role} onChange={(e) => setFilters({ ...filters, role: e.target.value, page: 0 })}>
          <option value="">Any role</option>
          {ROLES.map((r) => <option key={r} value={r}>{titleCase(r)}</option>)}
        </select>
      </div>
      {!page ? <Spinner /> : (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Status</th><th>Last login</th></tr></thead>
            <tbody>
              {page.content.map((u) => {
                const self = u.id === me.id;
                return (
                  <tr key={u.id}>
                    <td>{u.name}{self && <span className="muted"> (you)</span>}</td>
                    <td className="muted">{u.email}</td>
                    <td>
                      <select value={u.role} disabled={self} title={self ? 'You cannot change your own role' : ''}
                        onChange={(e) => change(() => admin.changeRole(u.id, e.target.value))}>
                        {ROLES.map((r) => <option key={r} value={r}>{titleCase(r)}</option>)}
                      </select>
                    </td>
                    <td>
                      <button className={`btn btn-small ${u.active ? 'btn-ghost' : 'btn-danger'}`} disabled={self}
                        onClick={() => change(() => admin.changeStatus(u.id, !u.active))}>
                        {u.active ? 'Active · deactivate' : 'Inactive · activate'}
                      </button>
                    </td>
                    <td className="muted nowrap">{formatDateTime(u.lastLoginAt)}</td>
                  </tr>
                );
              })}
            </tbody>
          </table>
          <Pagination page={page} onChange={(p) => setFilters({ ...filters, page: p })} />
        </div>
      )}
    </div>
  );
}
