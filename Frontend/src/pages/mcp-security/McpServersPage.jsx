import { useEffect, useState } from 'react';
import { getServers, createServer, updateServer, deleteServer, discoverTools } from '../../services/mcpSecurityApi';
import StatusBadge from '../../components/mcp-security/StatusBadge';
import ServerFormModal from '../../components/mcp-security/ServerFormModal';
import '../../components/mcp-security/mcp-security.css';

export default function McpServersPage() {
  const [servers, setServers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [editing, setEditing] = useState(null); // serveur en cours de modification
  const [toDelete, setToDelete] = useState(null); // serveur à confirmer avant suppression
  const [busyId, setBusyId] = useState(null);

  const load = async () => {
    try {
      setError('');
      setServers(await getServers());
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  };
  useEffect(() => { load(); }, []);

  const handleCreate = async (data) => {
    await createServer(data);
    setShowForm(false);
    await load();
  };

  const handleUpdate = async (data) => {
    await updateServer(editing.id, data);
    setEditing(null);
    await load();
  };

  const handleDelete = async () => {
    setBusyId(toDelete.id);
    try {
      await deleteServer(toDelete.id);
      await load();
    } catch (e) {
      setError(e.message);
    } finally {
      setToDelete(null);
      setBusyId(null);
    }
  };

  const handleDiscover = async (id) => {
    setBusyId(id);
    try {
      await discoverTools(id);
      await load();
    } catch (e) {
      await load(); // le serveur est maintenant « Hors ligne »
      setError(e.message);
    } finally {
      setBusyId(null);
    }
  };

  const activeCount = servers.filter((s) => s.etat === 'ACTIF').length;
  const offlineCount = servers.filter((s) => s.etat === 'HORS_LIGNE').length;
  const toolCount = servers.reduce((sum, s) => sum + (s.nbOutils ?? 0), 0);

  return (
    <div className="m2">
      <p className="m2-crumb">Administration / Serveurs MCP</p>
      <header className="m2-header">
        <div>
          <h1>Serveurs MCP</h1>
          <p className="m2-sub">Connectez des serveurs MCP et découvrez les outils qu’ils exposent.</p>
        </div>
        <button className="m2-btn" onClick={() => setShowForm(true)}>+ Ajouter un serveur MCP</button>
      </header>

      <div className="m2-stats">
        <div className="m2-card"><span className="m2-muted">Serveurs actifs</span><strong>{activeCount}</strong></div>
        <div className="m2-card"><span className="m2-muted">Outils découverts</span><strong>{toolCount}</strong></div>
        <div className="m2-card"><span className="m2-muted">Serveurs hors ligne</span><strong>{offlineCount}</strong></div>
      </div>

      {error && <p className="m2-error" role="alert">{error}</p>}
      {loading ? (
        <p className="m2-muted">Chargement des serveurs…</p>
      ) : servers.length === 0 ? (
        <div className="m2-card m2-empty">Aucun serveur connecté. Ajoutez un serveur MCP pour récupérer des outils.</div>
      ) : (
        <div className="m2-card">
          <table className="m2-table">
            <thead>
              <tr><th>Nom</th><th>Adresse</th><th>Transport</th><th>État</th><th>Outils</th><th>Actions</th></tr>
            </thead>
            <tbody>
              {servers.map((s) => (
                <tr key={s.id}>
                  <td><strong>{s.nom}</strong></td>
                  <td className="m2-mono">{s.adresse}</td>
                  <td>{s.typeTransport}</td>
                  <td><StatusBadge status={s.etat} /></td>
                  <td>{s.nbOutils ?? 0}</td>
                  <td className="m2-actions-cell">
                    <button className="m2-btn-small" disabled={busyId === s.id} onClick={() => handleDiscover(s.id)}>
                      {busyId === s.id ? 'En cours…' : 'Découvrir les outils'}
                    </button>
                    <button className="m2-btn-small" disabled={busyId === s.id} onClick={() => setEditing(s)}>Modifier</button>
                    <button className="m2-btn-small danger" disabled={busyId === s.id} onClick={() => setToDelete(s)}>Supprimer</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {showForm && <ServerFormModal onSubmit={handleCreate} onClose={() => setShowForm(false)} />}
      {editing && <ServerFormModal server={editing} onSubmit={handleUpdate} onClose={() => setEditing(null)} />}
      {toDelete && (
        <div className="m2-overlay" onClick={() => setToDelete(null)}>
          <div className="m2-modal" role="alertdialog" aria-label="Supprimer le serveur" onClick={(e) => e.stopPropagation()}>
            <h2>Supprimer « {toDelete.nom} » ?</h2>
            <p className="m2-sub">Ses {toDelete.nbOutils} outil(s) et leurs autorisations seront aussi supprimés.</p>
            <div className="m2-actions">
              <button className="m2-btn-ghost" onClick={() => setToDelete(null)}>Annuler</button>
              <button className="m2-btn danger" disabled={busyId !== null} onClick={handleDelete}>Supprimer</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
