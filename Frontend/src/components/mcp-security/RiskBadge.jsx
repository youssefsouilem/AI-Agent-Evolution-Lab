const RISK = {
  LECTURE: { label: 'Lecture', cls: 'ok' },
  ECRITURE: { label: 'Écriture', cls: 'warn' },
  SENSIBLE: { label: 'Sensible', cls: 'err' },
};

export default function RiskBadge({ level }) {
  const { label, cls } = RISK[level] ?? RISK.LECTURE;
  return <span className={`m2-badge ${cls}`}>{label}</span>;
}
