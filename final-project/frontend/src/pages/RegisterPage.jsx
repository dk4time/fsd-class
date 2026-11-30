import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { auth } from '../api/endpoints.js';
import Field from '../components/Field.jsx';
import { useToast } from '../components/Toast.jsx';

export default function RegisterPage() {
  const navigate = useNavigate();
  const toast = useToast();
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  async function onSubmit(e) {
    e.preventDefault();
    setBusy(true);
    setErrors({});
    setError(null);
    try {
      const res = await auth.register(form); // the server always creates a USER
      toast.show(res.message);
      navigate('/login');
    } catch (err) {
      setErrors(err.fieldErrors());
      if (!err.errors.length) setError(err.message); // e.g. "An account with this email already exists"
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth-page">
      <form className="card auth-card" onSubmit={onSubmit} noValidate>
        <h2>Create an account</h2>
        <p className="muted">New accounts are regular users. An administrator can change roles.</p>
        {error && <div className="alert alert-error">{error}</div>}
        <Field label="Name" error={errors.name}><input value={form.name} onChange={set('name')} autoFocus /></Field>
        <Field label="Email" error={errors.email}><input type="email" value={form.email} onChange={set('email')} /></Field>
        <Field label="Password" error={errors.password} hint="8+ characters with a letter and a digit">
          <input type="password" value={form.password} onChange={set('password')} />
        </Field>
        <button className="btn btn-primary btn-block" disabled={busy}>{busy ? 'Creating…' : 'Register'}</button>
        <p className="muted small">Already registered? <Link to="/login">Log in</Link></p>
      </form>
    </div>
  );
}
