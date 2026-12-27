import { useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Background, Controls, MarkerType, MiniMap, ReactFlow } from '@xyflow/react';
import '@xyflow/react/dist/style.css';
import { Download, Expand, Focus, Pencil, Plus, RefreshCw, Search, Trash2 } from 'lucide-react';
import { analyticsRequest } from '../../services/analyticsApi';
import { Empty, ErrorNotice, exportJSON, Modal, SOURCES } from './shared';

export function RelationsView({ isAdmin, scope, root }) {
  const [graph, setGraph] = useState({ nodes: [], edges: [] });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [revision, setRevision] = useState(0);
  const [query, setQuery] = useState('');
  const [source, setSource] = useState('');
  const [selection, setSelection] = useState(null);
  const [neighbors, setNeighbors] = useState(false);
  const [labels, setLabels] = useState(true);
  const [vertical, setVertical] = useState(false);
  const [edit, setEdit] = useState(null);
  const [busy, setBusy] = useState(false);
  const [nodeLimit, setNodeLimit] = useState(40);
  const flow = useRef(null);
  const container = useRef(null);
  useEffect(() => {
    const controller = new AbortController();
    setLoading(true); setError(''); setSelection(null);
    analyticsRequest(`/api/relations?scope=${scope}`, { signal: controller.signal }).then(data => {
      if (!Array.isArray(data.nodes) || !Array.isArray(data.edges)) throw new Error('Les relations reçues sont invalides.');
      if (!controller.signal.aborted) setGraph(data);
    }).catch(e => { if (!controller.signal.aborted) setError(e.message); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [scope, revision]);

  const visible = useMemo(() => {
    const neighborIds = new Set(selection?.kind === 'node' ? [selection.value.id] : []);
    if (neighbors && selection?.kind === 'node') graph.edges.forEach(e => {
      if (e.source === selection.value.id || e.target === selection.value.id) { neighborIds.add(e.source); neighborIds.add(e.target); }
    });
    let candidates = graph.nodes.filter(n => (!source || n.data?.source === source)
      && (!neighbors || selection?.kind !== 'node' || neighborIds.has(n.id)));
    if (query.trim()) {
      const matched = new Set(candidates.filter(n => `${n.id} ${n.data?.label || ''}`.toLowerCase().includes(query.trim().toLowerCase())).map(n => n.id));
      const context = new Set(matched);
      graph.edges.forEach(edge => { if (matched.has(edge.source) || matched.has(edge.target)) {context.add(edge.source);context.add(edge.target);} });
      candidates = candidates.filter(node => context.has(node.id));
    }
    const nodes = candidates.slice(0, nodeLimit);
    const ids = new Set(nodes.map(n => n.id));
    return { nodes, edges: graph.edges.filter(e => ids.has(e.source) && ids.has(e.target)) };
  }, [graph, source, query, neighbors, selection, nodeLimit]);

  async function save(event) {
    event.preventDefault(); setBusy(true); setError('');
    if (edit.source === edit.target) { setError('Choisissez deux entités différentes.'); setBusy(false); return; }
    try {
      await analyticsRequest(`/api/relations${edit.id ? `/${encodeURIComponent(edit.id)}` : ''}`, {
        method: edit.id ? 'PUT' : 'POST', body: { source: edit.source, target: edit.target, label: edit.label.trim(), evidenceId: edit.evidenceId.trim(), provenance: 'manual' },
      });
      setEdit(null); setRevision(v => v + 1);
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }

  async function remove() {
    if (!window.confirm('Supprimer cette relation du graphe ? Les événements d’origine seront conservés.')) return;
    setBusy(true); setError('');
    try { await analyticsRequest(`/api/relations/${encodeURIComponent(selection.value.id)}`, { method: 'DELETE' }); setSelection(null); setRevision(v => v + 1); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }

  async function rebuild() {
    if (!window.confirm('Demander à M7 de reconstruire le graphe depuis les événements enregistrés ?')) return;
    setBusy(true); setError('');
    try { await analyticsRequest('/api/relations/rebuild', { method: 'POST', body: {} }); setRevision(v => v + 1); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }

  function reset() { setSource(''); setQuery(''); setNeighbors(false); setSelection(null); setTimeout(() => flow.current?.fitView({ padding: 0.25 }), 50); }
  const data = selection?.value.data || selection?.value;
  const positions = visible.nodes.map((node, index) => ({ ...node, position: {x: (index % 4) * 300, y: Math.floor(index / 4) * 160} }));
  return <>
    <div className="m7-graph-actions">
      {isAdmin && <><button className="m7-primary" disabled={!graph.nodes.length || busy} onClick={() => setEdit({ source: '', target: '', label: '', evidenceId: '' })}><Plus size={16} /> Ajouter une relation</button><button disabled={busy} onClick={rebuild}><RefreshCw size={16} /> Reconstruire depuis les événements</button></>}
      <button disabled={!graph.nodes.length} onClick={() => exportJSON('graphe-m7.json', graph)}><Download size={16} /> Exporter le graphe</button>
    </div>
    <ErrorNotice message={error} retry={() => setRevision(v => v + 1)} />
    <div className="m7-panel m7-section-head"><p>{graph.nodes.length} entités au total. La vue est limitée pour garder le graphe lisible. Recherchez une mission ou une version pour afficher son contexte.</p><label>Entités affichées <select aria-label="Limite des entités" value={nodeLimit} onChange={e => setNodeLimit(Number(e.target.value))}><option value={40}>40</option><option value={100}>100</option><option value={2000}>Toutes</option></select></label></div>
    <div className="m7-panel m7-graph-tools"><label><Search size={16} /><input placeholder="Rechercher une entité…" aria-label="Rechercher une entité" value={query} onChange={e => setQuery(e.target.value)} /></label><select aria-label="Service du graphe" value={source} onChange={e => setSource(e.target.value)}><option value="">Tous les services</option>{SOURCES.map(s => <option key={s.id} value={s.id}>{s.id} · {s.label}</option>)}</select><button onClick={reset}>Réinitialiser</button><button onClick={() => flow.current?.fitView({ padding: 0.25 })}><Focus size={16} /> Centrer</button><button onClick={() => setVertical(v => !v)}>{vertical ? 'Disposition horizontale' : 'Disposition verticale'}</button><label><input type="checkbox" checked={labels} onChange={e => setLabels(e.target.checked)} /> Libellés</label></div>
    <div className="m7-graph-layout">
      <div className="m7-graph-frame" ref={container}><div className="m7-graph-status"><span>{visible.nodes.length} entités · {visible.edges.length} relations</span><button onClick={() => container.current?.requestFullscreen?.().catch(() => setError('Le plein écran est indisponible dans ce navigateur.'))}><Expand size={15} /> Agrandir</button></div>
        <section className="m7-graph">{loading ? <div className="m7-empty" role="status">Chargement du graphe…</div> : visible.nodes.length ? <ReactFlow onInit={instance => { flow.current = instance; }} nodes={positions.map(n => ({ ...n, position: vertical ? { x: n.position.y, y: n.position.x } : n.position, style: { background: 'white', border: `2px solid ${selection?.value.id === n.id ? '#7750e9' : '#e5ddf4'}`, borderRadius: 14, padding: 20, width: 235, color: '#332744' }, selected: selection?.value.id === n.id }))} edges={visible.edges.map(e => ({ ...e, type: 'smoothstep', label: labels ? e.label : undefined, markerEnd: { type: MarkerType.ArrowClosed, color: '#8864df' }, style: { stroke: '#9978df', strokeWidth: 2 } }))} onNodeClick={(_, node) => { setNeighbors(false); setSelection({ kind: 'node', value: node }); }} onEdgeClick={(_, edge) => setSelection({ kind: 'edge', value: edge })} nodesDraggable={false} nodesConnectable={false} fitView minZoom={0.1} fitViewOptions={{ padding: 0.3 }}><Background gap={24} color="#e3dcef" /><Controls showInteractive={false} /><MiniMap pannable zoomable nodeColor="#bcaae7" /></ReactFlow> : <Empty text={graph.nodes.length ? 'Aucun résultat pour ces filtres.' : 'Aucune relation reçue. Connectez M7 et ses événements corrélés pour alimenter ce graphe.'} />}</section>
      </div>
      <aside className="m7-panel m7-inspector"><h2>{selection ? selection.kind === 'node' ? 'Entité sélectionnée' : 'Relation sélectionnée' : isAdmin ? 'Inspection et corrections' : 'Comprendre un lien'}</h2>{selection ? <><h3>{data.label || selection.value.id}</h3><dl><dt>Identifiant</dt><dd>{selection.value.id}</dd><dt>Service</dt><dd>{data.source || 'Non renseigné'}</dd><dt>Preuve</dt><dd>{data.evidenceId || selection.value.data?.evidenceId || 'Non renseignée'}</dd></dl>
        {selection.kind === 'node' ? <button onClick={() => setNeighbors(v => !v)}>{neighbors ? 'Afficher tout le graphe' : 'Voir les voisins directs'}</button> : isAdmin && <div className="m7-stacked-actions"><button onClick={() => setEdit({ ...selection.value, evidenceId: selection.value.evidenceId || selection.value.data?.evidenceId || '' })}><Pencil size={15} /> Modifier la relation</button><button className="m7-delete" disabled={busy} onClick={remove}><Trash2 size={15} /> Supprimer la relation</button></div>}
        <button onClick={() => exportJSON('preuve-relation.json', selection.value)}>Exporter les détails</button><Link to={`${root}/history`}>Ouvrir les événements →</Link>
      </> : <p>{isAdmin ? 'Inspectez une entité ou un lien. Les corrections doivent être associées à un événement de preuve.' : 'Cliquez sur une entité pour voir ses voisins, ou sur un lien pour consulter ses preuves.'}</p>}</aside>
    </div>
    {edit && <Modal title={edit.id ? 'Modifier la relation' : 'Ajouter une relation justifiée'} close={() => !busy && setEdit(null)}><form onSubmit={save}><p>Cette correction manuelle doit être vérifiée et enregistrée par M7. Elle ne crée aucun agent ni workflow.</p>{[['source', 'Entité de départ'], ['target', 'Entité d’arrivée']].map(([key, label]) => <label key={key}>{label}<select required value={edit[key]} onChange={e => setEdit({ ...edit, [key]: e.target.value })}><option value="">Sélectionner une entité</option>{graph.nodes.map(n => <option key={n.id} value={n.id}>{n.data?.label || n.id}</option>)}</select></label>)}<label>Type de relation<input required maxLength={120} placeholder="Ex. évalué par" value={edit.label} onChange={e => setEdit({ ...edit, label: e.target.value })} /></label><label>Identifiant de l’événement de preuve<input required value={edit.evidenceId} onChange={e => setEdit({ ...edit, evidenceId: e.target.value })} /></label><ErrorNotice message={error} /><button className="m7-primary" disabled={busy || !edit.label.trim() || !edit.evidenceId.trim()}>{busy ? 'Enregistrement…' : 'Enregistrer la relation'}</button></form></Modal>}
  </>;
}
