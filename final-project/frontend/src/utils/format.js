export const STATUSES = ['DRAFT', 'PENDING', 'ESCALATED', 'APPROVED', 'REJECTED', 'CLOSED'];
export const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
export const CATEGORIES = ['FINANCE', 'IT', 'HR', 'PROCUREMENT', 'GENERAL'];
export const ROLES = ['USER', 'REVIEWER', 'ADMIN'];

export function formatDateTime(iso) {
  if (!iso) return '—';
  return new Date(iso).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
}

/** "in 3h 20m" / "2d 4h ago", relative to the browser clock (display only; the server decides). */
export function relativeTime(iso) {
  if (!iso) return '';
  const diffMs = new Date(iso).getTime() - Date.now();
  const abs = Math.abs(diffMs);
  const minutes = Math.round(abs / 60000);
  const days = Math.floor(minutes / 1440);
  const hours = Math.floor((minutes % 1440) / 60);
  const mins = minutes % 60;
  const text = days > 0 ? `${days}d ${hours}h` : hours > 0 ? `${hours}h ${mins}m` : `${mins}m`;
  return diffMs >= 0 ? `in ${text}` : `${text} ago`;
}

export function titleCase(value) {
  return value ? value.charAt(0) + value.slice(1).toLowerCase() : '';
}
