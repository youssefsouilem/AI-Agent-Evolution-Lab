import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getConnectors, createServer } from '../../services/mcpSecurityApi';
import ConnectorCard from '../../components/mcp-security/ConnectorCard';
import ServerFormModal from '../../components/mcp-security/ServerFormModal';
import '../../components/mcp-security/mcp-security.css';

const CATEGORIES = ['Tous', 'Démo', 'Développement', 'Communication', 'Productivité', 'Données'];

export default function ConnectorGalleryPage() {
  const navigate = useNavigate();
  const [connectors, setConnectors] = useState([]);
  const [category, setCategory] = useState('Tous');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showForm, setShowForm] = useState(false);

  useEffect(() => {
    getConnectors()
      .then(setConnectors)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, []);

  const visible = connectors.filter(
    (c) =>
      (category === 'Tous' || c.categorie === category) &&
      c.nom.toLowerCase().includes(query.toLowerCase()),
  );
  const countOf = (cat) => (cat === 'Tous' ? connectors.length : connectors.filter((c) => c.categorie === cat).length);

  const handleCustomServer = async (data) => {
    await createServer(data);
    setShowForm(false);
    navigate('/mcp-security/admin/servers');
  };

  return (
    <div className="m2">
      <p className="m2-crumb">Administration / Connecteurs</p>
      <header className="m2-header">
        <div>
          <h1>Connecteurs</h1>
          <p className="m2-sub">Branchez vos outils en un clic : GitHub, Gmail, Google Drive…</p>
        </div>
        <button className="m2-btn" onClick={() => setShowForm(true)}>+ Serveur MCP personnalisé</button>
      </header>

      <div className="m2-tabs" role="tablist" aria-label="Catégories">
        {CATEGORIES.map((cat) => (
          <button key={cat} role="tab" aria-selected={cat === category} className={`m2-tab${cat === category ? ' active' : ''}`} onClick={() => setCategory(cat)}>
            {cat} ({countOf(cat)})
          </button>
        ))}
        <span className="m2-grow" />
        <input className="m2-input" placeholder="Rechercher un connecteur…" value={query} onChange={(e) => setQuery(e.target.value)} aria-label="Rechercher un connecteur" />
      </div>

      {error && <p className="m2-error" role="alert">{error}</p>}
      {loading ? (
        <p className="m2-muted">Chargement des connecteurs…</p>
      ) : visible.length === 0 ? (
        <div className="m2-card m2-empty">Aucun connecteur ne correspond à votre recherche.</div>
      ) : (
        <div className="m2-grid4">
          {visible.map((c) => (
            <ConnectorCard key={c.id} connector={c} onOpen={() => navigate(`/mcp-security/admin/connectors/${c.id}`)} />
          ))}
        </div>
      )}

      {showForm && <ServerFormModal onSubmit={handleCustomServer} onClose={() => setShowForm(false)} />}
    </div>
  );
}
