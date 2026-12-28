// Courbe de convergence : points = score de chaque essai, ligne = meilleur score jusque-là, pointillés = départ.
export default function ConvergenceChart({ trials, baseline }) {
  const pts = trials.filter((t) => t.score != null && t.status !== 'REJECTED').slice().sort((a, b) => a.number - b.number);
  if (pts.length < 2) return <p className="ui-muted">La courbe apparaîtra après quelques essais.</p>;
  const W = 720, H = 260, L = 44, R = 16, T = 14, B = 30;
  const maxN = Math.max(...pts.map((t) => t.number), 1);
  const vals = pts.map((t) => t.score).concat(baseline ?? []);
  const lo = Math.max(0, Math.floor((Math.min(...vals) - 5) / 5) * 5);
  const hi = Math.min(100, Math.ceil((Math.max(...vals) + 3) / 5) * 5);
  const x = (n) => L + (n / maxN) * (W - L - R);
  const y = (v) => T + (1 - (v - lo) / (hi - lo || 1)) * (H - T - B);
  let best = -Infinity;
  const line = pts.map((t) => { best = Math.max(best, t.score); return `${x(t.number)},${y(best)}`; }).join(' ');
  const ticks = [lo, lo + (hi - lo) / 2, hi];
  return (
    <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label="Courbe d'évolution du score au fil des essais" style={{ width: '100%', height: 'auto' }}>
      {ticks.map((v) => (
        <g key={v}>
          <line x1={L} x2={W - R} y1={y(v)} y2={y(v)} stroke="var(--border)" />
          <text x={L - 8} y={y(v) + 4} textAnchor="end" fontSize="11" fill="var(--muted)">{Math.round(v)}</text>
        </g>
      ))}
      {baseline != null && <line x1={L} x2={W - R} y1={y(baseline)} y2={y(baseline)} stroke="var(--muted)" strokeDasharray="5 5" />}
      <polyline points={line} fill="none" stroke="var(--primary)" strokeWidth="2.5" strokeLinejoin="round" />
      {pts.map((t) => <circle key={t.number} cx={x(t.number)} cy={y(t.score)} r="3.5" fill={t.number === 0 ? 'var(--muted)' : 'var(--primary)'} opacity="0.75" />)}
      <text x={L} y={H - 8} fontSize="11" fill="var(--muted)">Essai 0</text>
      <text x={W - R} y={H - 8} textAnchor="end" fontSize="11" fill="var(--muted)">Essai {maxN}</text>
    </svg>
  );
}
