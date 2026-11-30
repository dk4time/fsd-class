import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import Field from '../components/Field.jsx';

// Classroom demo accounts (sample data). All use the password Password@123.
const DEMO_ACCOUNTS = [
  { email: 'asha@approvalflow.test', label: 'Asha Nair', role: 'USER' },
  { email: 'karthik@approvalflow.test', label: 'Karthik Raj', role: 'USER' },
  { email: 'ravi.reviewer@approvalflow.test', label: 'Ravi Kumar', role: 'REVIEWER' },
  { email: 'meena.reviewer@approvalflow.test', label: 'Meena Iyer', role: 'REVIEWER' },
  { email: 'admin@approvalflow.test', label: 'Priya Sharma', role: 'ADMIN' },
  { email: 'suresh@approvalflow.test', label: 'Suresh Babu', role: 'inactive' },
];

export default function LoginPage() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);

  if (user) return <Navigate to="/" replace />;

  async function onSubmit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      await login(email, password);
      navigate(location.state?.from || '/', { replace: true });
    } catch (err) {
      setError(err.message);          // "Invalid email or password" / "This account is inactive…"
      setFieldErrors(err.fieldErrors?.() || {});
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth-page">
      <form className="card auth-card" onSubmit={onSubmit} noValidate>
        <div className="brand brand-lg">Approval<span>Flow</span></div>
        <p className="muted">Enterprise Approval Workflow</p>
        {error && <div className="alert alert-error">{error}</div>}
        <Field label="Email" error={fieldErrors.email}>
          <input type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} autoFocus />
        </Field>
        <Field label="Password" error={fieldErrors.password}>
          <input type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
        </Field>
        <button className="btn btn-primary btn-block" disabled={busy}>{busy ? 'Signing in…' : 'Log in'}</button>
        <p className="muted small">No account? <Link to="/register">Register</Link></p>

        <div className="demo-accounts">
          <div className="small muted">Classroom demo accounts (password <code>Password@123</code>)</div>
          {DEMO_ACCOUNTS.map((a) => (
            <button type="button" key={a.email} className="chip" onClick={() => { setEmail(a.email); setPassword('Password@123'); }}>
              {a.label} <span className="muted">· {a.role}</span>
            </button>
          ))}
        </div>
      </form>
    </div>
  );
}
