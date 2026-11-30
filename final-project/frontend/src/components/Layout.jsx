import { Link, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { titleCase } from '../utils/format.js';

const NAV = {
  USER: [
    { to: '/', label: 'Dashboard', end: true },
    { to: '/requests', label: 'My requests' },
    { to: '/requests/new', label: 'New request' },
  ],
  REVIEWER: [
    { to: '/', label: 'Dashboard', end: true },
    { to: '/requests?status=PENDING&sort=sla.dueAt,asc', label: 'My queue' },
    { to: '/requests', label: 'All assigned' },
  ],
  ADMIN: [
    { to: '/', label: 'Dashboard', end: true },
    { to: '/requests?status=ESCALATED', label: 'Escalated' },
    { to: '/requests', label: 'All requests' },
    { to: '/admin/users', label: 'Users' },
    { to: '/admin/settings', label: 'Settings' },
    { to: '/admin/audit', label: 'Audit log' },
  ],
};

/** Links with a query string ("My queue") are active only for that exact query. */
function isActive(item, location) {
  const [path, query = ''] = item.to.split('?');
  if (item.end) return location.pathname === path;
  if (query) return location.pathname === path && location.search === `?${query}`;
  return location.pathname === path && (location.search === '' || !NAV_QUERIES.has(location.search));
}

const NAV_QUERIES = new Set(Object.values(NAV).flat().filter((i) => i.to.includes('?')).map((i) => `?${i.to.split('?')[1]}`));

export default function Layout() {
  const { user, logout } = useAuth();
  const location = useLocation();
  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">Approval<span>Flow</span></div>
        <nav>
          {NAV[user.role].map((item) => (
            <Link key={item.label} to={item.to} className={isActive(item, location) ? 'active' : ''}>
              {item.label}
            </Link>
          ))}
        </nav>
        <div className="who">
          <span className={`role-chip role-${user.role.toLowerCase()}`}>{titleCase(user.role)}</span>
          <span className="who-name">{user.name}</span>
          <button className="btn btn-ghost" onClick={logout}>Log out</button>
        </div>
      </header>
      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}
