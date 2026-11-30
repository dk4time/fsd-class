import { titleCase } from '../utils/format.js';

export function StatusBadge({ status }) {
  return <span className={`badge status-${status?.toLowerCase()}`}>{titleCase(status)}</span>;
}

export function PriorityBadge({ priority }) {
  return <span className={`badge priority-${priority?.toLowerCase()}`}>{titleCase(priority)}</span>;
}

export function SlaBadge({ sla, status }) {
  if (!sla) return <span className="muted">—</span>;
  if (sla.breached) return <span className="badge sla-breached" title="A breach is permanent (BR-09)">SLA breached</span>;
  if (status === 'PENDING') return <span className="badge sla-ok">due {new Date(sla.dueAt).toLocaleString('en-IN', { dateStyle: 'short', timeStyle: 'short' })}</span>;
  return <span className="badge sla-met">SLA met</span>;
}
