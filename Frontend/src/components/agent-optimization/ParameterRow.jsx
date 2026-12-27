import { fmtParam, paramLabel } from './format.js';

// Une ligne de réglage : interrupteur, valeur actuelle, puis min/max (nombres) ou choix (listes).
export default function ParameterRow({ param, space, onToggle, onChange, error, disabled }) {
  const on = !!space;
  return (
    <div className={`opt-param ${on ? 'on' : ''}`}>
      <div className="opt-param-head">
        <button type="button" className="ui-switch" role="switch" aria-checked={on} aria-label={`Optimiser ${paramLabel(param.name)}`} onClick={onToggle} disabled={disabled} />
        <div style={{ flex: 1, minWidth: 0 }}>
          <div style={{ fontWeight: 700 }}>{paramLabel(param.name)}</div>
          <div className="ui-small ui-muted">{param.description}</div>
        </div>
        <div className="ui-small ui-muted" style={{ textAlign: 'right' }}>Actuel<br /><strong style={{ color: 'var(--text)' }}>{fmtParam(param.current)}</strong></div>
      </div>
      {on && param.type === 'categorical' && (
        <div className="opt-chips">
          {param.choices.map((c) => {
            const sel = space.choices.includes(c);
            return (
              <button type="button" key={c} className={`opt-chip ${sel ? 'sel' : ''}`} aria-pressed={sel} disabled={disabled}
                onClick={() => onChange({ ...space, choices: sel ? space.choices.filter((x) => x !== c) : [...space.choices, c] })}>{c}</button>
            );
          })}
        </div>
      )}
      {on && param.type !== 'categorical' && (
        <div className="opt-range">
          <label>Min <input className={`ui-input ${error ? 'has-error' : ''}`} type="number" step={param.type === 'int' ? 1 : 0.1} value={space.low} disabled={disabled}
            onChange={(e) => onChange({ ...space, low: e.target.value })} /></label>
          <label>Max <input className={`ui-input ${error ? 'has-error' : ''}`} type="number" step={param.type === 'int' ? 1 : 0.1} value={space.high} disabled={disabled}
            onChange={(e) => onChange({ ...space, high: e.target.value })} /></label>
          <span className="ui-small ui-muted">Autorisé : {param.min} à {param.max}</span>
        </div>
      )}
      {on && error && <div className="ui-error">{error}</div>}
    </div>
  );
}
