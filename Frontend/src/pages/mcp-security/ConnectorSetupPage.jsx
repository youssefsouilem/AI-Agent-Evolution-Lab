import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  getConnectors, getServers, getTools, testConnector, connectConnector, setToolActive,
} from '../../services/mcpSecurityApi';
import ToggleSwitch from '../../components/mcp-security/ToggleSwitch';
import RiskBadge from '../../components/mcp-security/RiskBadge';
import StatusBadge from '../../components/mcp-security/StatusBadge';
import '../../components/mcp-security/mcp-security.css';

export default function ConnectorSetupPage() {
  const { id } = useParams();
  const [connector, setConnector] = useState(null);
  const [adresse, setAdresse] = useState('');
  const [secret, setSecret] = useState('');
  const [tools, setTools] = useState([]);
  const [testResult, setTestResult] = useState(null);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');

  const load = async () => {
    try {
      const list = await getConnectors();
      const c = list.find((x) => x.id === id);
      if (!c) throw new Error('Connecteur inconnu.');
      setConnector(c);
      setAdresse(c?.adresseModele ?? '');
      if (c?.connecte) {
        const [servers, allTools] = await Promise.all([getServers(), getTools()]);
        setAdresse(servers.find((s) => s.id === c.serveurId)?.adresse ?? c.adresseModele);
        setTools(allTools.filter((t) => t.serveurId === c.serveurId));
      }
    } catch (e) {
      setError(e.message);
    }
  };
  useEffect(() => { load(); }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  const handleTest = async () => {
    setBusy('test'); setError(''); setTestResult(null);
    try {
      setTestResult(await testConnector(id, { adresse, secret }));
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy('');
    }
  };

  const handleConnect = async () => {
    setBusy('connect'); setError(''); setTestResult(null);
    try {
      const res = await connectConnector(id, { adresse, secret });
      setTools(res.outils);
      setSecret('');
      await load();
    } catch (e) {
      await load();
      setError(e.message);
    } finally {
      setBusy('');
    }
  };

  const toggle = async (tool, actif) => {
    setTools((list) => list.map((t) => (t.id === tool.id ? { ...t, actif } : t)));
    try {
      await setToolActive(tool.id, actif);
    } catch (e) {
      setTools((list) => list.map((t) => (t.id === tool.id ? { ...t, actif: !actif } : t)));
      setError(e.message);
    }
  };

  if (!connector) return <div className="m2"><p className="m2-muted">{error || 'Chargement…'}</p></div>;

  const activeCount = tools.filter((t) => t.actif).length;

  return (
    <div className="m2">
      <Link className="m2-back" to="/mcp-security/admin/connectors">← Connecteurs</Link>
      <header className="m2-header">
        <div>
          <h1>{connector.nom}</h1>
          <p className="m2-sub">{connector.categorie} · {connector.description}</p>
        </div>
        {connector.connecte ? <StatusBadge status={connector.etat} /> : <span className="m2-badge off">Non connecté</span>}
      </header>

      {error && <p className="m2-error" role="alert">{error}</p>}

      <div className="m2-split">
        <section className="m2-card m2-grow1">
          <h2>Connexion</h2>
          <label className="m2-field">
            Adresse du serveur MCP
            <input className="m2-mono" value={adresse} onChange={(e) => setAdresse(e.target.value)} placeholder="https://votre-serveur-mcp/…" />
          </label>
          {connector.authentificationParJeton && (
            <label className="m2-field">
              Jeton d’accès
              <input type="password" autoComplete="off" value={secret} onChange={(e) => setSecret(e.target.value)}
                placeholder={connector.connecte ? 'Laisser vide pour conserver le jeton actuel' : 'Collez votre jeton'} />
            </label>
          )}
          <p className="m2-muted">Le jeton est stocké chiffré et n’est jamais réaffiché.</p>
          <div className="m2-row" style={{ marginTop: 16 }}>
            <button className="m2-btn-ghost" disabled={busy !== ''} onClick={handleTest}>
              {busy === 'test' ? 'Test en cours…' : 'Tester la connexion'}
            </button>
            <button className="m2-btn" disabled={busy !== ''} onClick={handleConnect}>
              {busy === 'connect' ? 'Connexion…' : connector.connecte ? 'Mettre à jour et redécouvrir' : 'Connecter et découvrir'}
            </button>
          </div>
          {testResult && <p className={testResult.ok ? 'm2-test-ok' : 'm2-test-ko'} role="status">{testResult.message}</p>}
        </section>

        <section className="m2-card m2-grow2">
          <div className="m2-between">
            <h2>Outils découverts ({tools.length})</h2>
            <span className="m2-muted">{activeCount} activé(s)</span>
          </div>
          {tools.length === 0 ? (
            <p className="m2-muted">Aucun outil pour le moment. Connectez le serveur pour les découvrir.</p>
          ) : (
            <>
              <p className="m2-muted">Les outils découverts sont désactivés par défaut : activez seulement ceux dont vous avez besoin.</p>
              {tools.map((t) => (
                <div className="m2-line" key={t.id}>
                  <div className="m2-grow">
                    <div className="m2-mono">{t.nom}</div>
                    <div className="m2-muted">{t.description}</div>
                  </div>
                  <RiskBadge level={t.niveauRisque} />
                  <ToggleSwitch checked={t.actif} label={`Activer ${t.nom}`} onChange={(v) => toggle(t, v)} />
                </div>
              ))}
            </>
          )}
        </section>
      </div>
    </div>
  );
}
