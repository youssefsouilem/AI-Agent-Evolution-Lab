import { useEffect, useState } from 'react';
import { getActiveVersion, getAgents, getTools, saveAgentTools } from '../../services/mcpSecurityApi';
import '../../components/mcp-security/mcp-security.css';

export default function AgentToolsPage() {
  const [agents, setAgents] = useState([]);
  const [agentId, setAgentId] = useState(null);
  const [version, setVersion] = useState(null);
  const [tools, setTools] = useState([]);
  const [selected, setSelected] = useState(new Set());
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    getAgents()
      .then((list) => { setAgents(list); if (list.length) setAgentId(list[0].id); })
      .catch((e) => setError(e.message));
  }, []);

  const agent = agents.find((a) => a.id === agentId);

  useEffect(() => {
    if (!agentId) return undefined;
    let current = true; // ignore une réponse arrivée après un changement d'agent
    setMessage('');
    setError('');
    setVersion(null);
    Promise.all([getTools({ agentId }), getActiveVersion(agentId)])
      .then(([list, active]) => {
        if (!current) return;
        setTools(list);
        setVersion(active);
        setSelected(new Set(active?.configuration?.allowedToolIds ?? []));
        if (!active) setError('Cet agent n’a pas de version active : activez-en une dans « Agents ».');
      })
      .catch((e) => { if (current) setError(e.message); });
    return () => { current = false; };
  }, [agentId]);

  const toggle = (id) =>
    setSelected((prev) => {
      const next = new Set(prev);
      next.has(id) ? next.delete(id) : next.add(id);
      return next;
    });

  const handleSave = async () => {
    setSaving(true);
    setMessage('');
    setError('');
    try {
      setVersion(await saveAgentTools(agent.id, version, [...selected]));
      setMessage('Outils enregistrés.');
    } catch (e) {
      setError(e.message);
    } finally {
      setSaving(false);
    }
  };

  const statusOf = (t) => {
    if (!t.actif) return { text: 'Désactivé par l’administrateur', locked: true };
    if (!t.autorisePourAgent) return { text: 'Non autorisé pour cet agent', locked: true };
    return { text: selected.has(t.id) ? 'Associé' : 'Non associé', locked: false };
  };

  return (
    <div className="m2">
      <p className="m2-crumb">Sécurité MCP / Outils de mes agents</p>
      <header className="m2-header">
        <div>
          <h1>Outils de mes agents</h1>
          <p className="m2-sub">Choisissez les outils autorisés pour chaque agent.</p>
        </div>
      </header>

      {error && <p className="m2-error" role="alert">{error}</p>}

      {!error && agents.length === 0 && <div className="m2-card m2-empty">Vous n’avez pas encore d’agent. Créez-en un dans « Agents ».</div>}
      {agent && version === null && !error && <p className="m2-muted">Chargement de la version active…</p>}

      <div className="m2-pills" role="tablist" aria-label="Agents">
        {agents.map((a) => (
          <button key={a.id} role="tab" aria-selected={a.id === agentId} className={`m2-pill${a.id === agentId ? ' active' : ''}`} onClick={() => setAgentId(a.id)}>
            {a.name}
          </button>
        ))}
      </div>

      <div className="m2-split">
        <div className="m2-card m2-grow2">
          <p className="m2-muted">Outils disponibles</p>
          {tools.length === 0 && <p className="m2-muted">Aucun outil pour le moment : l’administrateur doit d’abord connecter un serveur.</p>}
          {tools.map((t) => {
            const { text, locked } = statusOf(t);
            return (
              <label className="m2-line m2-check" key={t.id}>
                <input type="checkbox" checked={selected.has(t.id)} disabled={!version || (locked && !selected.has(t.id))} onChange={() => toggle(t.id)} />
                <span className="m2-mono m2-grow1">{t.nom}</span>
                <span className="m2-muted">{text}</span>
              </label>
            );
          })}
        </div>

        <aside className="m2-card m2-grow1">
          <h2>Résumé</h2>
          <p className="m2-sub">{selected.size} outil(s) associé(s) à {agent?.name ?? '…'}</p>
          <button className="m2-btn m2-full" disabled={saving || !version} onClick={handleSave}>
            {saving ? 'Enregistrement…' : 'Enregistrer'}
          </button>
          {message && <p className="m2-success" role="status">{message}</p>}
        </aside>
      </div>
    </div>
  );
}
