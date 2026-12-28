import { useEffect, useMemo, useState } from 'react';
import {
  getTools, setToolActive, getPolicies, getPermissions, savePermissions, getAgents,
} from '../../services/mcpSecurityApi';
import ToggleSwitch from '../../components/mcp-security/ToggleSwitch';
import '../../components/mcp-security/mcp-security.css';

// M2 ne connaît que les identifiants d'agents : on affiche tous les agents de M1 avec leur droit actuel.
function buildPerm(raw, agents) {
  const byId = new Map(raw.autorisations.map((a) => [String(a.identifiantAgent), a.autorisee]));
  return {
    politiqueId: raw.politiqueId,
    autorisations: agents.map((a) => ({
      identifiantAgent: String(a.id),
      nomAgent: a.name,
      autorisee: byId.get(String(a.id)) ?? false,
    })),
  };
}

export default function ToolPermissionsPage() {
  const [agents, setAgents] = useState([]);
  const [tools, setTools] = useState([]);
  const [policies, setPolicies] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [perm, setPerm] = useState(null);
  const [query, setQuery] = useState('');
  const [server, setServer] = useState('all');
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    (async () => {
      try {
        const [t, p, a] = await Promise.all([getTools(), getPolicies(), getAgents({ all: true })]);
        setTools(t);
        setPolicies(p);
        setAgents(a);
        if (t.length) setSelectedId(t[0].id);
      } catch (e) {
        setError(e.message);
      }
    })();
  }, []);

  useEffect(() => {
    if (selectedId == null) return undefined;
    let current = true;
    setMessage('');
    setPerm(null);
    getPermissions(selectedId)
      .then((raw) => { if (current) setPerm(buildPerm(raw, agents)); })
      .catch((e) => { if (current) setError(e.message); });
    return () => { current = false; };
  }, [selectedId, agents]);

  const servers = useMemo(() => [...new Set(tools.map((t) => t.serveurNom))], [tools]);
  const visible = tools.filter(
    (t) => t.nom.toLowerCase().includes(query.toLowerCase()) && (server === 'all' || t.serveurNom === server),
  );
  const selected = tools.find((t) => t.id === selectedId);

  const toggleActive = async (tool, actif) => {
    setTools((list) => list.map((t) => (t.id === tool.id ? { ...t, actif } : t)));
    try {
      await setToolActive(tool.id, actif);
    } catch (e) {
      setTools((list) => list.map((t) => (t.id === tool.id ? { ...t, actif: !actif } : t)));
      setError(e.message);
    }
  };

  const toggleAgent = (identifiantAgent, autorisee) =>
    setPerm((p) => ({
      ...p,
      autorisations: p.autorisations.map((a) => (a.identifiantAgent === identifiantAgent ? { ...a, autorisee } : a)),
    }));

  const handleSave = async () => {
    setSaving(true);
    setMessage('');
    setError('');
    try {
      await savePermissions(selectedId, perm);
      setMessage('Permissions enregistrées.');
    } catch (e) {
      setError(e.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="m2">
      <p className="m2-crumb">Administration / Catalogue d’outils</p>
      <header className="m2-header">
        <div>
          <h1>Catalogue d’outils</h1>
          <p className="m2-sub">Activez les outils et choisissez quels agents peuvent les utiliser.</p>
        </div>
      </header>

      <div className="m2-filters">
        <input className="m2-input" placeholder="Rechercher un outil…" value={query} onChange={(e) => setQuery(e.target.value)} aria-label="Rechercher un outil" />
        <select className="m2-input" value={server} onChange={(e) => setServer(e.target.value)} aria-label="Filtrer par serveur">
          <option value="all">Tous les serveurs</option>
          {servers.map((s) => <option key={s} value={s}>{s}</option>)}
        </select>
      </div>

      {error && <p className="m2-error" role="alert">{error}</p>}

      <div className="m2-split">
        <div className="m2-card m2-grow2">
          <table className="m2-table">
            <thead><tr><th>Outil</th><th>Serveur</th><th>Actif</th></tr></thead>
            <tbody>
              {visible.map((t) => (
                <tr key={t.id} className={t.id === selectedId ? 'selected' : ''}>
                  <td>
                    <button className="m2-link m2-mono" onClick={() => setSelectedId(t.id)}>{t.nom}</button>
                  </td>
                  <td>{t.serveurNom}</td>
                  <td><ToggleSwitch checked={t.actif} label={`Activer ${t.nom}`} onChange={(v) => toggleActive(t, v)} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <p className="m2-muted m2-foot">{visible.length} outil(s) affiché(s) sur {tools.length}</p>
        </div>

        <aside className="m2-card m2-grow1">
          <h2>Permissions</h2>
          {!selected || !perm ? (
            <p className="m2-muted">Sélectionnez un outil.</p>
          ) : (
            <>
              <p className="m2-mono m2-accent">{selected.nom}</p>
              <label className="m2-field">
                Politique d’accès
                <select value={perm.politiqueId ?? ''} onChange={(e) => setPerm({ ...perm, politiqueId: Number(e.target.value) })}>
                  {policies.map((p) => <option key={p.id} value={p.id}>{p.nom}{p.active ? '' : ' (inactive : accès refusé)'}</option>)}
                </select>
              </label>
              <p className="m2-muted">Agents autorisés</p>
              {perm.autorisations.length === 0 && <p className="m2-muted">Aucun agent dans M1.</p>}
              {perm.autorisations.map((a) => (
                <div className="m2-line" key={a.identifiantAgent}>
                  <span>{a.nomAgent}</span>
                  <ToggleSwitch checked={a.autorisee} label={`Autoriser ${a.nomAgent}`} onChange={(v) => toggleAgent(a.identifiantAgent, v)} />
                </div>
              ))}
              <button className="m2-btn m2-full" disabled={saving} onClick={handleSave}>
                {saving ? 'Enregistrement…' : 'Enregistrer les permissions'}
              </button>
              {message && <p className="m2-success" role="status">{message}</p>}
            </>
          )}
        </aside>
      </div>
    </div>
  );
}
