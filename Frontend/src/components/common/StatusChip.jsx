const KIND = { PASSED: 'ok', PASS: 'ok', COMPLETED: 'ok', ACCEPTED: 'ok', ERROR: 'wr', PENDING: 'pn', RUNNING: 'pn', FAILED: 'rd', FAIL: 'rd', REFUSED: 'rd' }
const ICON = { ok: '✓', wr: '!', pn: '⟳', rd: '✕' }

// Pastille de statut (vert = réussi, orange = ERROR, violet = en cours, rouge = échec)
export default function StatusChip({ status, label }) {
  const k = KIND[status] || 'pn'
  return <span className={`ch ${k}`}>{ICON[k]} {label || status}</span>
}
