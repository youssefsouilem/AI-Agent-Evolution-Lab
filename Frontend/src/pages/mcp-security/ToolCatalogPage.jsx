import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { getTools } from '../../services/mcpSecurityApi';
import { useAuth } from '../../components/common/AuthContext';
import ToolCard from '../../components/mcp-security/ToolCard';
import '../../components/mcp-security/mcp-security.css';

// Outils disponibles pour l'utilisateur : seulement ceux activés par l'administrateur, groupés par fournisseur.
export default function ToolCatalogPage() {
  const { isAdmin } = useAuth();
  const [tools, setTools] = useState([]);
  const [provider, setProvider] = useState('all');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    getTools()
      .then((list) => setTools(list.filter((t) => t.actif)))
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, []);

  const providers = useMemo(() => {
    const counts = new Map();
    tools.forEach((t) => counts.set(t.serveurNom, (counts.get(t.serveurNom) ?? 0) + 1));
    return [...counts.entries()];
  }, [tools]);

  const visible = tools.filter(
    (t) => (provider === 'all' || t.serveurNom === provider) && t.nom.toLowerCase().includes(query.toLowerCase()),
  );

  return (
    <div className="m2">
      <p className="m2-crumb">Sécurité MCP / Outils disponibles</p>
      <header className="m2-header">
        <div>
          <h1>Outils disponibles</h1>
          <p className="m2-sub">Seuls les outils activés par l’administrateur apparaissent ici.</p>
        </div>
      </header>
      <input className="m2-input" placeholder="Rechercher un outil…" value={query} onChange={(e) => setQuery(e.target.value)} aria-label="Rechercher un outil" />
      {error && <p className="m2-error" role="alert">{error}</p>}

      {loading ? (
        <p className="m2-muted">Chargement du catalogue…</p>
      ) : (
        <div className="m2-split">
          <nav className="m2-sidebar" aria-label="Fournisseurs">
            <span className="m2-muted">Fournisseurs</span>
            <button className={provider === 'all' ? 'active' : ''} onClick={() => setProvider('all')}>Tous ({tools.length})</button>
            {providers.map(([name, n]) => (
              <button key={name} className={provider === name ? 'active' : ''} onClick={() => setProvider(name)}>{name} ({n})</button>
            ))}
          </nav>
          {visible.length === 0 ? (
            <div className="m2-card m2-empty m2-grow1">Aucun outil disponible pour le moment.</div>
          ) : (
            <div className="m2-grid m2-grow1">
              {visible.map((t) => (
                <ToolCard key={t.id} tool={t}>
                  {!isAdmin && <Link className="m2-btn-small" to="/mcp-security/my-agents">Ajouter à un agent</Link>}
                </ToolCard>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
