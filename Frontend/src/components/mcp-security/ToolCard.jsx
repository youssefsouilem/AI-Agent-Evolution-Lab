import RiskBadge from './RiskBadge';

// Carte d'un outil. `children` : action éventuelle (ex. « Ajouter à un agent »).
export default function ToolCard({ tool, children }) {
  return (
    <article className="m2-card m2-tool-card">
      <div className="m2-between">
        <span className="m2-mono m2-accent">{tool.nom}</span>
        <RiskBadge level={tool.niveauRisque} />
      </div>
      <p className="m2-tool-desc">{tool.description}</p>
      <div className="m2-between">
        <span className="m2-muted">{tool.serveurNom}</span>
        {children}
      </div>
    </article>
  );
}
