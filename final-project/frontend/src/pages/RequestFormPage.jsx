import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { requests } from '../api/endpoints.js';
import Field from '../components/Field.jsx';
import Spinner from '../components/Spinner.jsx';
import { useToast } from '../components/Toast.jsx';
import { CATEGORIES, PRIORITIES, titleCase } from '../utils/format.js';

const EMPTY = { title: '', description: '', category: 'GENERAL', priority: 'MEDIUM' };

/** Same rules as the server's RequestPayload, checked early for a quicker message. The server checks again. */
function validate(form) {
  const e = {};
  const title = form.title.trim();
  const description = form.description.trim();
  if (title.length < 5 || title.length > 120) e.title = 'Title must be 5 to 120 characters';
  if (description.length < 10 || description.length > 2000) e.description = 'Description must be 10 to 2000 characters';
  return e;
}

export default function RequestFormPage() {
  const { id } = useParams();
  const editing = Boolean(id);
  const navigate = useNavigate();
  const toast = useToast();
  const [form, setForm] = useState(EMPTY);
  const [version, setVersion] = useState(null);
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(editing);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!editing) return;
    requests.get(id)
      .then(({ data }) => {
        setForm({ title: data.title, description: data.description, category: data.category, priority: data.priority });
        setVersion(data.version); // sent back on save: the server refuses it if someone changed the request meanwhile
      })
      .catch((err) => { toast.show(err.message, 'error'); navigate('/requests'); })
      .finally(() => setLoading(false));
  }, [id, editing, navigate, toast]);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  async function onSubmit(e) {
    e.preventDefault();
    const clientErrors = validate(form);
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length) return;
    setBusy(true);
    try {
      const res = editing ? await requests.update(id, { ...form, version }) : await requests.create(form);
      toast.show(editing ? 'Changes saved' : `Draft ${res.data.requestNo} created. Submit it when ready.`);
      navigate(`/requests/${res.data.id}`);
    } catch (err) {
      setErrors(err.fieldErrors());
      if (!err.errors.length) toast.show(err.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  if (loading) return <Spinner />;

  return (
    <div className="narrow">
      <div className="page-head"><h1>{editing ? 'Edit draft' : 'New request'}</h1></div>
      <form className="card form" onSubmit={onSubmit} noValidate>
        <Field label="Title" error={errors.title}><input value={form.title} onChange={set('title')} maxLength={120} autoFocus /></Field>
        <Field label="Description" error={errors.description} hint={`${form.description.trim().length}/2000`}>
          <textarea rows={5} value={form.description} onChange={set('description')} maxLength={2000} />
        </Field>
        <div className="row-2">
          <Field label="Category" error={errors.category}>
            <select value={form.category} onChange={set('category')}>{CATEGORIES.map((c) => <option key={c} value={c}>{titleCase(c)}</option>)}</select>
          </Field>
          <Field label="Priority" error={errors.priority} hint="Decides the SLA: critical gets the shortest time">
            <select value={form.priority} onChange={set('priority')}>{PRIORITIES.map((p) => <option key={p} value={p}>{titleCase(p)}</option>)}</select>
          </Field>
        </div>
        <div className="form-actions">
          <Link className="btn btn-ghost" to={editing ? `/requests/${id}` : '/requests'}>Cancel</Link>
          <button className="btn btn-primary" disabled={busy}>{busy ? 'Saving…' : editing ? 'Save changes' : 'Save as draft'}</button>
        </div>
      </form>
    </div>
  );
}
