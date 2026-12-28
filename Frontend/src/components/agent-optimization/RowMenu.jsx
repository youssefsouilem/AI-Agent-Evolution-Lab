import { useEffect, useRef, useState } from 'react';
import { MoreHorizontal, Eye, Pencil, Settings2, Square, RotateCcw, Trash2 } from 'lucide-react';

const ITEMS = [
  { action: 'view', label: 'Voir le détail', icon: Eye },
  { action: 'rename', label: 'Renommer', icon: Pencil },
  { action: 'edit', label: 'Modifier la configuration', icon: Settings2 },
  { action: 'cancel', label: "Arrêter l'optimisation", icon: Square },
  { action: 'restart', label: 'Relancer', icon: RotateCcw },
  { action: 'delete', label: 'Supprimer', icon: Trash2, danger: true },
];

export default function RowMenu({ study, onAction, isAllowed }) {
  const [pos, setPos] = useState(null);
  const ref = useRef(null);
  useEffect(() => {
    if (!pos) return undefined;
    const close = () => setPos(null);
    const onKey = (e) => { if (e.key === 'Escape') close(); };
    const onDown = (e) => { if (!ref.current?.contains(e.target)) close(); };
    window.addEventListener('mousedown', onDown);
    window.addEventListener('scroll', close, true);
    window.addEventListener('keydown', onKey);
    return () => { window.removeEventListener('mousedown', onDown); window.removeEventListener('scroll', close, true); window.removeEventListener('keydown', onKey); };
  }, [pos]);

  return (
    <>
      <button className="ui-icon-btn" aria-label={`Plus d'actions pour ${study.name}`} aria-haspopup="menu" style={{ width: 40, height: 40 }}
        onClick={(e) => { const r = e.currentTarget.getBoundingClientRect(); setPos({ top: Math.min(r.bottom + 4, window.innerHeight - 290), left: Math.max(8, r.right - 240) }); }}>
        <MoreHorizontal size={18} />
      </button>
      {pos && (
        <div className="ui-menu" role="menu" ref={ref} style={{ top: pos.top, left: pos.left }}>
          {ITEMS.map((it) => {
            const allowed = it.action === 'view' || isAllowed(it.action, study.status);
            return (
              <div key={it.action}>
                {it.action === 'delete' && <hr />}
                <button role="menuitem" className={it.danger ? 'danger' : ''} aria-disabled={!allowed} onClick={() => { setPos(null); onAction(it.action, study); }}>
                  <it.icon size={16} />{it.label}
                </button>
              </div>
            );
          })}
        </div>
      )}
    </>
  );
}
