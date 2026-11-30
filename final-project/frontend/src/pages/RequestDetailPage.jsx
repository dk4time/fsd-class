import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { admin, requests } from '../api/endpoints.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { PriorityBadge, SlaBadge, StatusBadge } from '../components/Badges.jsx';
import Field from '../components/Field.jsx';
import Modal from '../components/Modal.jsx';
import Spinner from '../components/Spinner.jsx';
import { useToast } from '../components/Toast.jsx';
import { formatDateTime, relativeTime, titleCase } from '../utils/format.js';

/**
 * One request. The buttons come ONLY from data.allowedActions, computed by the server for
 * this user and this status. The UI never decides who may approve; it shows what the API allows,
 * and any 403/409 the API still returns is shown as a message.
 */
export default function RequestDetailPage() {
  const { id } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const toast = useToast();
  const [request, setRequest] = useState(null);
  const [error, setError] = useState(null);
  const [dialog, setDialog] = useState(null); // 'approve' | 'reject' | 'reassign' | 'delete'
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    requests.get(id).then((res) => setRequest(res.data)).catch((err) => setError(err));
  }, [id]);

  useEffect(load, [load]);

  async function run(action, label) {
    setBusy(true);
    try {
      const res = await action();
      toast.show(res.message || label);
      setDialog(null);
      if (res.data) setRequest(res.data); else navigate('/requests');
    } catch (err) {
      toast.show(err.message, 'error'); // e.g. 409 ACTIVE_REQUEST_LIMIT, shown exactly as the server words it
      if (err.code === 'CONCURRENT_MODIFICATION' || err.code === 'INVALID_TRANSITION') load();
      return err;
    } finally {
      setBusy(false);
    }
    return null;
  }

  if (error) {
    return (
      <div className="card empty">
        <h2>{error.status === 403 ? 'Not yours to see' : error.status === 404 ? 'Request not found' : 'Something went wrong'}</h2>
        <p className="muted">{error.message}</p>
        <Link to="/requests">Back to the list</Link>
      </div>
    );
  }
  if (!request) return <Spinner />;

  const can = (action) => request.allowedActions.includes(action);

  return (
    <div>
      <div className="page-head">
        <div>
          <div className="mono muted">{request.requestNo}</div>
          <h1>{request.title}</h1>
          <div className="badges">
            <StatusBadge status={request.status} />
            <PriorityBadge priority={request.priority} />
            <span className="badge">{titleCase(request.category)}</span>
            {request.archived && <span className="badge status-archived">Archived · read-only</span>}
          </div>
        </div>
        <div className="actions">
          {can('EDIT') && <Link className="btn btn-ghost" to={`/requests/${id}/edit`}>Edit</Link>}
          {can('DELETE') && <button className="btn btn-ghost danger" onClick={() => setDialog('delete')}>Delete</button>}
          {can('SUBMIT') && <button className="btn btn-primary" disabled={busy} onClick={() => run(() => requests.submit(id), 'Submitted')}>Submit for approval</button>}
          {can('APPROVE') && <button className="btn btn-success" onClick={() => setDialog('approve')}>Approve</button>}
          {can('REJECT') && <button className="btn btn-danger" onClick={() => setDialog('reject')}>Reject</button>}
          {can('REASSIGN') && <button className="btn btn-ghost" onClick={() => setDialog('reassign')}>Reassign</button>}
          {can('CLOSE') && <button className="btn btn-primary" disabled={busy} onClick={() => run(() => requests.close(id), 'Closed')}>Close</button>}
          {can('ARCHIVE') && <button className="btn btn-ghost" disabled={busy} onClick={() => run(() => requests.archive(id), 'Archived')}>Archive</button>}
        </div>
      </div>

      {request.status === 'ESCALATED' && user.role === 'REVIEWER' && (
        <div className="alert alert-warn">This request passed its SLA and was escalated. Only an administrator can decide it now.</div>
      )}
      {request.status === 'DRAFT' && can('SUBMIT') && (
        <div className="alert alert-info">This is a draft. Nobody can see it until you submit it.</div>
      )}

      <div className="grid-detail">
        <div className="card">
          <h3>Details</h3>
          <p className="pre">{request.description}</p>
          <dl className="facts">
            <dt>Requested by</dt><dd>{request.createdBy.name}</dd>
            <dt>Reviewer</dt><dd>{request.assignedReviewer?.name || 'Assigned on submit'}</dd>
            <dt>Created</dt><dd>{formatDateTime(request.createdAt)}</dd>
            <dt>Submitted</dt><dd>{formatDateTime(request.submittedAt)}</dd>
            <dt>SLA</dt>
            <dd>
              <SlaBadge sla={request.sla} status={request.status} />
              {request.sla && request.status === 'PENDING' && <span className="muted small"> ({relativeTime(request.sla.dueAt)})</span>}
            </dd>
          </dl>
          {request.decision && (
            <div className={`decision decision-${request.decision.outcome.toLowerCase()}`}>
              <strong>{titleCase(request.decision.outcome)}</strong> by {request.decision.by.name} ({titleCase(request.decision.by.role)}) · {formatDateTime(request.decision.at)}
              {request.decision.reason && <p>“{request.decision.reason}”</p>}
            </div>
          )}
        </div>

        <div className="card">
          <h3>History</h3>
          <ol className="timeline">
            {request.history.map((h, i) => (
              <li key={i} className={`tl-${h.action.toLowerCase()}`}>
                <div className="tl-title">{titleCase(h.action)}{h.fromStatus && <span className="muted"> · {titleCase(h.fromStatus)} → {titleCase(h.toStatus)}</span>}</div>
                <div className="muted small">{h.performedBy.name} ({titleCase(h.performedBy.role)}) · {formatDateTime(h.at)}</div>
                {h.remarks && <div className="small">“{h.remarks}”</div>}
              </li>
            ))}
          </ol>
        </div>
      </div>

      {dialog === 'approve' && (
        <TextDialog title={`Approve ${request.requestNo}`} label="Note (optional)" confirm="Approve" tone="btn-success" busy={busy}
          onClose={() => setDialog(null)} onConfirm={(text) => run(() => requests.approve(id, text), 'Approved')} />
      )}
      {dialog === 'reject' && (
        <TextDialog title={`Reject ${request.requestNo}`} label="Reason (required, 10+ characters)" confirm="Reject" tone="btn-danger" busy={busy} minLength={10}
          onClose={() => setDialog(null)} onConfirm={(text) => run(() => requests.reject(id, text), 'Rejected')} />
      )}
      {dialog === 'reassign' && (
        <ReassignDialog request={request} busy={busy} onClose={() => setDialog(null)}
          onConfirm={(reviewerId) => run(() => requests.reassign(id, reviewerId), 'Reassigned')} />
      )}
      {dialog === 'delete' && (
        <Modal title={`Delete ${request.requestNo}?`} onClose={() => setDialog(null)}
          footer={<>
            <button className="btn btn-ghost" onClick={() => setDialog(null)}>Cancel</button>
            <button className="btn btn-danger" disabled={busy} onClick={() => run(() => requests.remove(id), 'Draft deleted')}>Delete draft</button>
          </>}>
          <p>The draft disappears from every list. (It is kept in the database, marked as deleted.)</p>
        </Modal>
      )}
    </div>
  );
}

function TextDialog({ title, label, confirm, tone, minLength = 0, busy, onClose, onConfirm }) {
  const [text, setText] = useState('');
  const [error, setError] = useState(null);
  async function submit() {
    if (text.trim().length < minLength) { setError(`Please write at least ${minLength} characters`); return; }
    const err = await onConfirm(text.trim());
    if (err?.errors?.length) setError(err.errors[0].message); // server-side validation message
  }
  return (
    <Modal title={title} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancel</button><button className={`btn ${tone}`} disabled={busy} onClick={submit}>{confirm}</button></>}>
      <Field label={label} error={error}><textarea rows={3} value={text} onChange={(e) => setText(e.target.value)} autoFocus /></Field>
    </Modal>
  );
}

function ReassignDialog({ request, busy, onClose, onConfirm }) {
  const [reviewers, setReviewers] = useState([]);
  const [choice, setChoice] = useState('');
  useEffect(() => {
    admin.users({ role: 'REVIEWER', active: true, size: 100 }).then((res) => {
      const others = res.data.content.filter((u) => u.id !== request.assignedReviewer?.userId);
      setReviewers(others);
      setChoice(others[0]?.id || '');
    });
  }, [request]);
  return (
    <Modal title={`Reassign ${request.requestNo}`} onClose={onClose}
      footer={<><button className="btn btn-ghost" onClick={onClose}>Cancel</button><button className="btn btn-primary" disabled={busy || !choice} onClick={() => onConfirm(choice)}>Reassign</button></>}>
      <p className="muted">Currently: {request.assignedReviewer?.name}</p>
      <Field label="New reviewer">
        <select value={choice} onChange={(e) => setChoice(e.target.value)}>
          {reviewers.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
        </select>
      </Field>
    </Modal>
  );
}
