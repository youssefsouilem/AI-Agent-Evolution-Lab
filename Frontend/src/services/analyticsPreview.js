import { previewEvents, previewGraph } from '../pages/analytics/previewData.js';

const KEY = 'm7-local-preview-v2';
let memory;
function initial() {
  return {
    events: previewEvents('demo-user').map(event => ({ ...event, correlationId: event.ownerId === 'other-user' ? 'TRACE-018' : 'TRACE-012' })),
    graph: previewGraph(),
    sources: ['M1', 'M2', 'M3', 'M4', 'M5', 'M6'].map(service => ({ id: service, service, endpoint: '/api/events', eventTypes: ['PREVIEW_EVENT'], enabled: true })),
    reports: [],
  };
}
function read() {
  if (memory) return memory;
  try { memory = JSON.parse(localStorage.getItem(KEY)) || initial(); }
  catch { memory = initial(); }
  return memory;
}
function write(state) {
  memory = state;
  try { localStorage.setItem(KEY, JSON.stringify(state)); }
  catch { /* L'aperçu reste utilisable en mémoire si le stockage est indisponible. */ }
}
const id = () => crypto.randomUUID();

// Adaptateur d'aperçu explicite : aucune connexion SQL ou IA.
export async function previewRequest(path, { method, body, signal } = {}) {
  if (signal?.aborted) throw new DOMException('Aborted', 'AbortError');
  const state = read();
  const url = new URL(path, 'http://preview.local');
  const route = url.pathname;
  const verb = method || (body ? 'POST' : 'GET');
  const scope = url.searchParams.get('scope') || body?.scope;
  let result;
  if (verb === 'GET' && ['/api/history', '/api/audit'].includes(route)) {
    result = state.events.filter(e => scope === 'platform' || e.ownerId === 'demo-user');
  } else if (verb === 'DELETE' && route === '/api/history') {
    state.events = state.events.filter(e => !body.eventIds.includes(e.id));
  } else if (verb === 'PATCH' && route.startsWith('/api/audit/')) {
    const event = state.events.find(e => e.id === decodeURIComponent(route.split('/')[3]));
    if (!event) throw new Error('Événement introuvable dans l’aperçu.');
    event.annotation = body.annotation;
  } else if (verb === 'GET' && route === '/api/relations') {
    result = state.graph;
  } else if (verb === 'POST' && route === '/api/relations/rebuild') {
    state.graph = previewGraph();
  } else if (verb === 'POST' && route === '/api/relations') {
    if (!state.graph.nodes.some(n => n.id === body.source) || !state.graph.nodes.some(n => n.id === body.target)) throw new Error('Entité introuvable.');
    if (!state.events.some(e => e.id === body.evidenceId)) throw new Error('Choisissez un identifiant de preuve présent dans l’historique.');
    state.graph.edges.push({ id: id(), ...body });
  } else if (route.startsWith('/api/relations/')) {
    const edgeId = decodeURIComponent(route.split('/').at(-1));
    if (verb === 'DELETE') state.graph.edges = state.graph.edges.filter(e => e.id !== edgeId);
    else if (verb === 'PUT') {
      if (!state.events.some(e => e.id === body.evidenceId)) throw new Error('Événement de preuve introuvable.');
      state.graph.edges = state.graph.edges.map(e => e.id === edgeId ? { ...e, ...body } : e);
    }
  } else if (verb === 'GET' && route === '/api/sources') result = state.sources;
  else if (verb === 'POST' && route === '/api/sources') {
    if (state.sources.some(source => source.service === body.service && source.endpoint === body.endpoint)) throw new Error('Cette source existe déjà.');
    state.sources.push({ id: id(), ...body });
  } else if (route.startsWith('/api/sources/')) {
    const sourceId = decodeURIComponent(route.split('/').at(-1));
    if (verb === 'PUT') state.sources = state.sources.map(s => s.id === sourceId ? { ...s, ...body } : s);
    else if (verb === 'DELETE') state.sources = state.sources.filter(s => s.id !== sourceId);
  } else if (verb === 'POST' && route === '/api/analysis') {
    const events = state.events.filter(e => body.scope === 'platform' || e.ownerId === 'demo-user');
    const scores = events.filter(e => Number.isFinite(e.score));
    const average = scores.length ? (scores.reduce((sum, e) => sum + e.score, 0) / scores.length).toFixed(1) : 'indisponible';
    result = {
      id: id(), localPreview: true,
      answer: `Synthèse locale d’aperçu — sans appel à un LLM.\n\nVotre question : ${body.question}\n\nLe périmètre contient ${events.length} événements provenant de ${new Set(events.map(e => e.source)).size} services. Le score moyen disponible est ${average}. ${events.filter(e => e.verdict === 'FAIL').length} test(s) de sécurité ont un verdict d’échec.\n\nCes calculs portent uniquement sur les exemples chargés. Une réponse sémantique à votre question nécessite le moteur IA du backend M7.`,
      evidence: events.map(e => ({ eventId: e.id, summary: `${e.source} · ${e.type}` })),
    };
  } else if (verb === 'GET' && route === '/api/reports') result = state.reports.filter(r => scope === 'platform' || r.ownerId === 'demo-user');
  else if (verb === 'POST' && route === '/api/reports') state.reports.push({ id: id(), ...body, ownerId: 'demo-user', createdAt: new Date().toISOString() });
  else if (verb === 'DELETE' && route.startsWith('/api/reports/')) state.reports = state.reports.filter(r => r.id !== decodeURIComponent(route.split('/').at(-1)));
  else throw new Error('Action indisponible dans l’aperçu local.');
  write(state);
  return result ? structuredClone(result) : null;
}
