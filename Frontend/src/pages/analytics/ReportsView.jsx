import { useEffect, useRef, useState } from 'react';
import { Download, Save, Send, Sparkles, Trash2 } from 'lucide-react';
import { analyticsRequest } from '../../services/analyticsApi';
import { date, Empty, ErrorNotice, exportJSON } from './shared';

export function AssistantView({ isAdmin, scope }) {
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState(null);
  const [busy, setBusy] = useState(false);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const active = useRef(null);
  useEffect(() => () => active.current?.abort(), []);
  async function ask(e) {
    e.preventDefault(); setBusy(true); setError(''); setAnswer(null); setMessage('');
    const controller = new AbortController(); active.current = controller;
    try {
      const data = await analyticsRequest('/api/analysis', { body: { question: question.trim(), scope }, signal: controller.signal });
      if (typeof data.answer !== 'string' || !Array.isArray(data.evidence)) throw new Error('La réponse ne contient pas les preuves attendues.');
      if (!controller.signal.aborted) setAnswer({ ...data, question: question.trim() });
    } catch (e) { if (!controller.signal.aborted) setError(e.message); }
    finally { if (!controller.signal.aborted) setBusy(false); }
  }
  async function save() {
    setSaving(true); setMessage(''); setError('');
    try { await analyticsRequest('/api/reports', { body: { title: answer.question.slice(0, 120), analysisId: answer.id, question: answer.question, answer: answer.answer, evidence: answer.evidence } }); setMessage('Rapport enregistré. Retrouvez-le dans la rubrique Rapports.'); }
    catch (e) { setError(e.message); } finally { setSaving(false); }
  }
  const suggestions = isAdmin ? ['Quels services ont produit des événements sans corrélation ?', 'Quels résultats sont liés aux versions ayant échoué aux tests de sécurité ?', 'Compare les événements des différents services cette semaine.'] : ['Explique mes derniers résultats.', 'Quels événements sont liés à cette version d’agent ?', 'Retrouve les preuves des résultats auxquels j’ai accès.'];
  return <section className="m7-panel m7-assistant"><span className="m7-ai-icon"><Sparkles size={28} /></span><h2>{isAdmin ? 'Analyser toute la plateforme' : 'Une question sur vos résultats ?'}</h2><p>{isAdmin ? 'Explorez les événements et leurs relations entre tous les services.' : 'L’analyse reste limitée aux données autorisées par votre compte.'}</p><ErrorNotice message={error} />{message && <p role="status">{message}</p>}<div className="m7-suggestions">{suggestions.map(q => <button key={q} onClick={() => setQuestion(q)}>{q}</button>)}</div><form onSubmit={ask}><textarea required maxLength={2000} aria-label="Question d’analyse" placeholder="Décrivez ce que vous souhaitez comprendre…" value={question} onChange={e => setQuestion(e.target.value)} /><div className="m7-section-head"><small>Le KAG recherche les entités et leurs relations avant de demander une réponse au LLM.</small><div className="m7-actions"><button type="button" disabled={busy} onClick={() => { setQuestion(''); setAnswer(null); setError(''); }}>Nouvelle analyse</button>{busy ? <button type="button" onClick={() => { active.current?.abort(); setBusy(false); }}>Annuler</button> : <button className="m7-primary" disabled={!question.trim()}><Send size={16} /> Analyser</button>}</div></div></form>{answer && <article className="m7-answer"><h3>Analyse</h3><p style={{whiteSpace:'pre-wrap'}}>{answer.answer}</p>{answer.retrieval && <p><strong>KAG</strong> · {answer.retrieval.eventCount} preuves sélectionnées · {answer.retrieval.maxHops} sauts maximum dans le graphe. Recherche limitée aux {answer.retrieval.boundedToLatest} dernières traces autorisées.</p>}{Boolean(answer.paths?.length) && <><h3>Relations utilisées</h3><ul>{answer.paths.slice(0, 12).map((path, index) => <li key={index}>{path.source} → {path.relation} → {path.target}</li>)}</ul></>}<h3>Preuves</h3>{answer.evidence.length ? <ul>{answer.evidence.map((e, index) => <li key={index}>{typeof e === 'string' ? e : `${e.eventId || 'Événement'} — ${e.summary || ''}`}</li>)}</ul> : <p>Aucune preuve fournie : conclusion non vérifiée.</p>}<div className="m7-actions"><button disabled={saving} onClick={save}><Save size={16} /> Enregistrer le rapport</button><button onClick={() => exportJSON('rapport-analyse.json', answer)}><Download size={16} /> Exporter</button></div></article>}</section>;
}

export function ReportsView({ scope, isAdmin }) {
  const [items, setItems] = useState([]);
  const [error, setError] = useState('');
  const [revision, setRevision] = useState(0);
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    const controller = new AbortController(); setError('');
    analyticsRequest(`/api/reports?scope=${scope}`, { signal: controller.signal }).then(data => {
      const list = Array.isArray(data) ? data : data.items;
      if (!Array.isArray(list)) throw new Error('Liste de rapports invalide.');
      if (!controller.signal.aborted) setItems(list);
    }).catch(e => { if (!controller.signal.aborted) setError(e.message); });
    return () => controller.abort();
  }, [scope, revision]);
  async function remove(item) {
    if (!window.confirm(`Supprimer le rapport « ${item.title} » ? Les événements d’origine seront conservés.`)) return;
    setBusy(true); setError('');
    try { await analyticsRequest(`/api/reports/${encodeURIComponent(item.id)}`, { method: 'DELETE' }); setRevision(v => v + 1); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <section className="m7-panel"><h2>{isAdmin ? 'Rapports enregistrés de la plateforme' : 'Mes analyses enregistrées'}</h2><ErrorNotice message={error} retry={() => setRevision(v => v + 1)} />{!items.length ? <Empty text="Aucun rapport enregistré. Lancez une analyse puis enregistrez son résultat." /> : <div className="m7-report-grid">{items.map(item => <article key={item.id}><h3>{item.title}</h3><small>{date(item.createdAt)}</small><p>{item.answer || item.summary}</p><div className="m7-actions"><button onClick={() => exportJSON('rapport-m7.json', item)}><Download size={16} /> Exporter</button><button disabled={busy} className="m7-delete" onClick={() => remove(item)}><Trash2 size={16} /> Supprimer</button></div></article>)}</div>}</section>;
}
