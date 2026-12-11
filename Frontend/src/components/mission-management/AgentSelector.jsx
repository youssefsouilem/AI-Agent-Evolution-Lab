import { Search, Plus, Bot, RefreshCw } from 'lucide-react';
import { useState } from 'react';
import { useAgentCatalog } from '../../context/AgentCatalogContext';
import NodePalette from './NodePalette';

export default function AgentSelector({ onAdd, onAddLogic }) {
  const { agents, loading, error, retry } = useAgentCatalog();
  const unavailableReason = (agent) => agent.status !== 'ACTIVE'
    ? 'Agent inactif : activez-le dans M1.'
    : !agent.versions.some(v => v.active)
      ? 'Aucune version active : créez ou activez une version dans M1.'
      : '';
  const mockAgents = agents;
  const [query, setQuery] = useState('');
  const filtered = mockAgents.filter((a) =>
    `${a.name} ${a.role}`.toLowerCase().includes(query.toLowerCase())
  );
  return (
    <section className="agents-panel">
      {onAddLogic && <NodePalette onAdd={onAddLogic} />}
      <div className="panel-head">
        <div>
          <strong>Agents disponibles</strong>
          <small>Catalogue fourni par M3</small>
        </div>
        <span className="count">{mockAgents.length}</span>
        <button type="button" className="icon-button" onClick={retry} disabled={loading} aria-label="Actualiser les agents" title="Actualiser depuis M1">
          <RefreshCw size={16} />
        </button>
      </div>
      <label className="search-box compact">
        <Search size={16} />
        <input
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Rechercher un agent..."
        />
      </label>
      <div className="agent-list">
        {loading && <p>Chargement des agents…</p>}
        {error && <div role="alert"><p>{error}</p><button onClick={retry}>Réessayer</button></div>}
        {filtered.map((agent) => (
          <button
            key={agent.id}
            className="agent-choice"
            onClick={() => onAdd(agent.id)}
            title={`Ajouter ${agent.name}`}
          >
            <span className="agent-icon" style={{ background: agent.color }}>
              <Bot size={18} />
            </span>
            <span className="agent-choice-text">
              <strong>{agent.name}</strong>
              <small>{unavailableReason(agent) || agent.role}</small>
            </span>
            <Plus size={16} className="plus-icon" />
          </button>
        ))}
        {!loading && !error && !filtered.length && <p className="empty-mini">Aucun agent trouvé.</p>}
      </div>
      <div className="panel-note">
        Tous les agents du catalogue sont affichés. Vous pouvez tous les ajouter pour préparer leurs instructions. Une activation et une version active dans M1 sont nécessaires avant exécution. Actualisez la liste après une modification dans M1.
      </div>
    </section>
  );
}
