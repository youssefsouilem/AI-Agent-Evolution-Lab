const rows = [
  ['Consulter ses missions', 'Utilisateur', 'Propriétaire de la mission'],
  ['Créer, modifier, exécuter', 'Utilisateur', 'Propriétaire de la mission'],
  ['Inspecter toutes les missions', 'Administrateur', 'Rôle ADMIN'],
  ['Paramètres globaux M3', 'Administrateur', 'Rôle ADMIN']
];
export default function AutorisationsM3() {
  return (
    <div className="page">
      <div className="page-heading">
        <div>
          <div className="breadcrumb">M3 / Administration</div>
          <h1>Autorisations M3</h1>
          <p>
            Droits appliqués par le backend M3 à partir du jeton Keycloak.
          </p>
        </div>
      </div>
      <section className="m3-panel">
        <h2>Matrice des droits</h2>
        <table className="m3-table">
          <thead>
            <tr>
              <th>Permission</th>
              <th>Rôle</th>
              <th>Contrôle</th>
            </tr>
          </thead>
          <tbody>
            {rows.map(([a, b, c]) => (
              <tr key={a}>
                <td>{a}</td>
                <td>{b}</td>
                <td>{c}</td>
              </tr>
            ))}
          </tbody>
        </table>
        <p className="muted">
          Sans jeton, M3 répond 401. Sans le bon rôle, il répond 403.
        </p>
      </section>
    </div>
  );
}
