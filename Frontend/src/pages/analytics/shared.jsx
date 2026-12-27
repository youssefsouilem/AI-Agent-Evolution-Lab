import { useEffect, useRef } from 'react';
import { Database, X } from 'lucide-react';
export const SOURCES = [{ id: 'M1', label: 'Agents' }, { id: 'M2', label: 'Sécurité & outils' }, { id: 'M3', label: 'Missions' }, { id: 'M4', label: 'Benchmark & Safety' }, { id: 'M5', label: 'Optimisation' }, { id: 'M6', label: 'Monitoring' }, { id: 'M7', label: 'Analyse & Audit' }];
export const date = value => value && Number.isFinite(Date.parse(value)) ? new Date(value).toLocaleString('fr-FR') : 'Non renseignée';
export function exportJSON(filename, data) {
  const url = URL.createObjectURL(new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' }));
  const anchor = document.createElement('a'); anchor.href = url; anchor.download = filename; anchor.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
export function Empty({ text }) { return <div className="m7-empty"><Database size={30} /><p>{text || 'Aucune donnée pour cette sélection.'}</p></div>; }
export function ErrorNotice({ message, retry }) { return message ? <div className="m7-error" role="alert"><span>{message}</span>{retry && <button onClick={retry}>Réessayer</button>}</div> : null; }
export function Modal({ title, children, close }) {
  const ref = useRef(null);
  useEffect(() => { const dialog = ref.current; dialog.showModal(); return () => dialog.close(); }, []);
  return <dialog ref={ref} className="m7-native-dialog" onCancel={close}><div className="m7-section-head"><h2>{title}</h2><button onClick={close} aria-label="Fermer"><X size={18} /></button></div>{children}</dialog>;
}
