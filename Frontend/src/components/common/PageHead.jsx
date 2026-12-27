// Titre de page + sous-titre + bouton d'action à droite (optionnel)
export default function PageHead({ title, subtitle, action }) {
  return (
    <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12, flexWrap: 'wrap', alignItems: 'flex-start', marginBottom: 14 }}>
      <div>
        <h1>{title}</h1>
        <p className="mu">{subtitle}</p>
      </div>
      {action}
    </div>
  )
}
