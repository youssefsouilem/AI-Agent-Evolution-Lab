import { STATUS } from './format.js';

export default function StatusBadge({ status }) {
  const s = STATUS[status] || { label: status, tone: 'neutral' };
  return <span className={`ui-badge tone-${s.tone}`}>{s.label}</span>;
}
