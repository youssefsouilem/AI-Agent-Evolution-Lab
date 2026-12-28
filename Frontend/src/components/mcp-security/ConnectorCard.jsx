import StatusBadge from './StatusBadge';

const initials = (nom) => {
  const words = nom.split(' ');
  return (words.length > 1 ? words[0][0] + words[1][0] : nom.slice(0, 2)).toUpperCase();
};

export default function ConnectorCard({ connector, onOpen }) {
  const c = connector;
  return (
    <article className="m2-card m2-conn" onClick={onOpen}>
      <div className="m2-row">
        <div className="m2-tile" aria-hidden="true">{initials(c.nom)}</div>
        <div>
          <strong>{c.nom}</strong>
          <div className="m2-muted">{c.categorie}</div>
        </div>
      </div>
      <p>{c.description}</p>
      {c.connecte ? (
        <div className="m2-between">
          {c.etat === 'ACTIF'
            ? <span className="m2-badge ok">Connecté · {c.nbOutils} outils</span>
            : <StatusBadge status={c.etat} />}
          <button className="m2-btn-small" onClick={(e) => { e.stopPropagation(); onOpen(); }}>Gérer</button>
        </div>
      ) : (
        <div>
          <button className="m2-btn-small" onClick={(e) => { e.stopPropagation(); onOpen(); }}>Connecter</button>
        </div>
      )}
    </article>
  );
}
