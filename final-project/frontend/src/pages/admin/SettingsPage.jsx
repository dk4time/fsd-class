import { useEffect, useState } from 'react';
import { admin } from '../../api/endpoints.js';
import Field from '../../components/Field.jsx';
import Spinner from '../../components/Spinner.jsx';
import { useToast } from '../../components/Toast.jsx';
import { formatDateTime } from '../../utils/format.js';

const PRIORITY_KEYS = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];

/** FR-ADM-02: business rules are data the ADMIN can change, not constants in the code. */
export default function SettingsPage() {
  const toast = useToast();
  const [config, setConfig] = useState(null);
  const [form, setForm] = useState(null);
  const [errors, setErrors] = useState({});
  const [report, setReport] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = () => admin.config().then((res) => {
    setConfig(res.data);
    setForm({ ...res.data, slaHours: { ...res.data.slaHours } });
  });
  useEffect(() => { load(); }, []);

  if (!form) return <Spinner />;
  const unit = config.slaUnit === 'MINUTES' ? 'minutes' : 'hours';

  async function save(e) {
    e.preventDefault();
    setBusy(true);
    setErrors({});
    try {
      const body = {
        slaHours: Object.fromEntries(PRIORITY_KEYS.map((k) => [k, Number(form.slaHours[k])])),
        maxActiveRequestsPerUser: Number(form.maxActiveRequestsPerUser),
        autoCloseAfterDays: Number(form.autoCloseAfterDays),
        archiveAfterDays: Number(form.archiveAfterDays),
        version: config.version,
      };
      const res = await admin.saveConfig(body);
      toast.show('Settings saved. They apply to the next submission.');
      setConfig(res.data);
    } catch (err) {
      setErrors(err.fieldErrors());
      toast.show(err.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  async function runJobs() {
    const res = await admin.runJobs();
    setReport(res.data);
    toast.show('Jobs finished');
  }

  return (
    <div className="narrow">
      <div className="page-head"><h1>Workflow settings</h1></div>
      <form className="card form" onSubmit={save} noValidate>
        <h3>SLA per priority ({unit})</h3>
        {config.slaUnit === 'MINUTES' && <div className="alert alert-info">Demo mode: SLA numbers are minutes so an escalation can be watched live.</div>}
        <div className="row-4">
          {PRIORITY_KEYS.map((k) => (
            <Field key={k} label={k.charAt(0) + k.slice(1).toLowerCase()} error={errors[`slaHours.${k}`]}>
              <input type="number" min="1" value={form.slaHours[k]} onChange={(e) => setForm({ ...form, slaHours: { ...form.slaHours, [k]: e.target.value } })} />
            </Field>
          ))}
        </div>
        {errors.slaHours && <div className="field-message">{errors.slaHours}</div>}
        <div className="row-3">
          <Field label="Max active requests per user" error={errors.maxActiveRequestsPerUser} hint="Pending + escalated (BR-06)">
            <input type="number" min="1" max="10" value={form.maxActiveRequestsPerUser} onChange={(e) => setForm({ ...form, maxActiveRequestsPerUser: e.target.value })} />
          </Field>
          <Field label="Auto-close after (days)" error={errors.autoCloseAfterDays}>
            <input type="number" min="1" value={form.autoCloseAfterDays} onChange={(e) => setForm({ ...form, autoCloseAfterDays: e.target.value })} />
          </Field>
          <Field label="Archive after (days)" error={errors.archiveAfterDays}>
            <input type="number" min="1" value={form.archiveAfterDays} onChange={(e) => setForm({ ...form, archiveAfterDays: e.target.value })} />
          </Field>
        </div>
        <div className="form-actions">
          <span className="muted small">Last changed {formatDateTime(config.updatedAt)}{config.updatedBy && ` by ${config.updatedBy.name}`}</span>
          <button className="btn btn-primary" disabled={busy}>Save settings</button>
        </div>
      </form>

      <div className="card">
        <h3>Scheduled jobs</h3>
        <p className="muted">Escalation, auto-close and auto-archive run automatically on the server. Run them now to see the effect at once.</p>
        <button className="btn btn-ghost" onClick={runJobs}>Run jobs now</button>
        {report && (
          <ul className="small">
            <li>Escalated: {report.escalated.join(', ') || 'none'}</li>
            <li>Auto-closed: {report.autoClosed.join(', ') || 'none'}</li>
            <li>Auto-archived: {report.autoArchived.join(', ') || 'none'}</li>
          </ul>
        )}
      </div>
    </div>
  );
}
