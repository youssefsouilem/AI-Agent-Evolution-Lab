import { paramLabel } from './format.js';

export default function ImportanceBars({ items }) {
  if (!items?.length) return <p className="ui-muted">Pas assez d'essais pour mesurer l'importance des réglages.</p>;
  const max = Math.max(...items.map((i) => i.importance));
  return (
    <div className="opt-imp">
      {items.map((i) => (
        <div key={i.param} className="opt-imp-row">
          <span>{paramLabel(i.param)}</span>
          <div className="ui-bar"><span style={{ width: `${(i.importance / max) * 100}%` }} /></div>
          <strong>{Math.round(i.importance * 100)} %</strong>
        </div>
      ))}
    </div>
  );
}
