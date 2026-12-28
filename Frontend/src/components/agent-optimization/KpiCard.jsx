export default function KpiCard({ icon: Icon, label, value, hint, tone }) {
  return (
    <div className="opt-kpi">
      <div className={`opt-kpi-icon ${tone ? `tone-${tone}` : ''}`}>{Icon && <Icon size={20} />}</div>
      <div>
        <div className="opt-kpi-label">{label}</div>
        <div className="opt-kpi-value">{value}</div>
        {hint && <div className="opt-kpi-hint">{hint}</div>}
      </div>
    </div>
  );
}
