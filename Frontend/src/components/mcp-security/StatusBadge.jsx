const STATUS = {
  ACTIF: { label: 'Actif', cls: 'ok' },
  HORS_LIGNE: { label: 'Hors ligne', cls: 'err' },
  NON_VERIFIE: { label: 'Non vérifié', cls: 'off' },
  DISPONIBLE: { label: 'Disponible', cls: 'ok' },
  DESACTIVE: { label: 'Désactivé', cls: 'off' },
};

export default function StatusBadge({ status }) {
  const { label, cls } = STATUS[status] ?? { label: status, cls: 'off' };
  return <span className={`m2-badge ${cls}`}>{label}</span>;
}
