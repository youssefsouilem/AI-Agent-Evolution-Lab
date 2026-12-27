export default function ProgressBar({ value, tone = '', label }) {
  return (
    <div className={`ui-bar ${tone}`} role="progressbar" aria-valuenow={value} aria-valuemin={0} aria-valuemax={100} aria-label={label || 'Progression'}>
      <span style={{ width: `${value}%` }} />
    </div>
  );
}
export const barTone = (status) => ({ COMPLETED: 'tone-success-bar', FAILED: 'tone-danger-bar', CANCELLED: 'tone-cancel-bar', PENDING: 'tone-neutral-bar' }[status] || '');
