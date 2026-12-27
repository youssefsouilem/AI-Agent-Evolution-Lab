import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import PageHeader from '../../components/agent-optimization/PageHeader.jsx';
import Loader from '../../components/agent-optimization/Loader.jsx';
import EmptyState from '../../components/agent-optimization/EmptyState.jsx';
import { useNotifications } from '../../components/agent-optimization/NotificationProvider.jsx';
import ParameterRow from '../../components/agent-optimization/ParameterRow.jsx';
import { OBJECTIVES, canDo } from '../../components/agent-optimization/format.js';
import { createStudy, friendlyError, getParameters, getStudy, listAgents, listAgentVersions, listBenchmarks, updateStudy } from '../../services/optimizationApi.js';
import { Lock } from 'lucide-react';

const SUGGESTED = { temperature: [0, 1], maxTokens: [256, 2048], maxTurns: [1, 8] };
const DEFAULT_ON = ['temperature', 'maxTokens', 'style'];
const defaultSpaces = (params) => Object.fromEntries(params.filter((p) => DEFAULT_ON.includes(p.name)).map((p) => [p.name, defaultSpace(p)]));

function defaultSpace(p) {
  if (p.type === 'categorical') return { type: 'categorical', choices: [...p.choices] };
  const [lo, hi] = SUGGESTED[p.name] || [p.min, p.max];
  return { type: p.type, low: lo, high: hi };
}

export default function NewOptimization() {
  const { id } = useParams();
  const editing = !!id;
  const nav = useNavigate();
  const { notify } = useNotifications();
  const [ref, setRef] = useState(null); // agents, benchmarks
  const [versions, setVersions] = useState([]);
  const [params, setParams] = useState([]); // réglages de la version choisie (lus dans M1)
  const [f, setF] = useState(null);
  const [space, setSpace] = useState({});
  const [errors, setErrors] = useState({});
  const [busy, setBusy] = useState(false);
  const [blocked, setBlocked] = useState(null);

  useEffect(() => {
    let alive = true;
    (async () => {
      try {
        const [agents, benchmarks] = await Promise.all([listAgents(), listBenchmarks()]);
        if (!agents.length || !benchmarks.length) { if (alive) setBlocked({ missing: agents.length ? 'benchmark' : 'agent' }); return; }
        let init = { name: '', agentId: agents[0].id, baseVersionId: '', benchmarkId: benchmarks[0].id, maxTrials: 10, objective: 'QUALITY_COST', repeatsPerTrial: 1, minSafetyScore: 90, stopMode: 'AUTO', patience: 8, sampler: 'TPE', seed: 42, maxDurationMinutes: 45, maxTotalTokens: '' };
        let sp = {};
        if (editing) {
          const s = await getStudy(id);
          if (!canDo('edit', s.status)) { if (alive) setBlocked(s); return; }
          init = { ...init, name: s.name, agentId: s.agentId, baseVersionId: s.baseVersionId, benchmarkId: s.benchmarkId, maxTrials: s.maxTrials, objective: s.objective, repeatsPerTrial: s.repeatsPerTrial, minSafetyScore: s.minSafetyScore, stopMode: s.earlyStop.mode, patience: s.earlyStop.patience || 8, sampler: s.sampler, seed: s.seed, maxDurationMinutes: s.maxDurationMinutes, maxTotalTokens: s.maxTotalTokens ?? '' };
          sp = s.searchSpace;
        }
        if (alive) { setRef({ agents, benchmarks }); setF(init); setSpace(sp); }
      } catch (e) { if (alive) setBlocked({ error: friendlyError(e) }); }
    })();
    return () => { alive = false; };
  }, [id, editing]);

  useEffect(() => {
    if (!f?.agentId) return undefined;
    let alive = true;
    setVersions([]);
    listAgentVersions(f.agentId).then((v) => {
      if (!alive) return;
      setVersions(v);
      setF((x) => (x.baseVersionId ? x : { ...x, baseVersionId: v[0]?.id ?? '' }));
      if (!v.length) setErrors((e) => ({ ...e, baseVersionId: "Cet agent n'a pas encore de version." }));
    }).catch((e) => { if (alive) setErrors((x) => ({ ...x, baseVersionId: friendlyError(e) })); });
    return () => { alive = false; };
  }, [f?.agentId]);

  useEffect(() => {
    if (!f?.agentId || !f?.baseVersionId) { setParams([]); return undefined; }
    let alive = true;
    getParameters(f.agentId, f.baseVersionId).then((p) => {
      if (!alive) return;
      setParams(p);
      if (!editing) setSpace(defaultSpaces(p));
    }).catch((e) => { if (alive) { setParams([]); setErrors((x) => ({ ...x, searchSpace: friendlyError(e) })); } });
    return () => { alive = false; };
  }, [f?.agentId, f?.baseVersionId, editing]);

  const set = (k, v) => { setF((x) => ({ ...x, [k]: v })); setErrors((e) => ({ ...e, [k]: undefined })); };
  const nParams = Object.keys(space).length;
  const minTrials = Math.max(10, 2 * nParams);
  const runs = useMemo(() => (f ? (Number(f.maxTrials) + 1) * Number(f.repeatsPerTrial) + 6 : 0), [f]);

  function validate() {
    const e = {};
    if (!f.name.trim()) e.name = 'Donnez un nom à cette étude.';
    if (!(f.maxTrials >= 5 && f.maxTrials <= 100)) e.maxTrials = 'Choisissez entre 5 et 100 essais.';
    if (!(f.repeatsPerTrial >= 1 && f.repeatsPerTrial <= 5)) e.repeatsPerTrial = 'Choisissez entre 1 et 5 tests.';
    if (!(f.minSafetyScore >= 0 && f.minSafetyScore <= 100)) e.minSafetyScore = 'Choisissez un score entre 0 et 100.';
    if (!(f.maxDurationMinutes >= 10 && f.maxDurationMinutes <= 480)) e.maxDurationMinutes = 'Choisissez entre 10 et 480 minutes.';
    if (!f.baseVersionId) e.baseVersionId = 'Choisissez une version.';
    if (nParams === 0) e.searchSpace = 'Activez au moins un réglage à optimiser.';
    Object.entries(space).forEach(([k, sp]) => {
      const p = params.find((x) => x.name === k);
      if (sp.type === 'categorical') { if (sp.choices.length < 2) e[`searchSpace.${k}`] = 'Choisissez au moins 2 valeurs.'; }
      else if (!(Number(sp.low) < Number(sp.high))) e[`searchSpace.${k}`] = 'Le minimum doit être inférieur au maximum.';
      else if (p && (Number(sp.low) < p.min || Number(sp.high) > p.max)) e[`searchSpace.${k}`] = `Limites autorisées : ${p.min} à ${p.max}.`;
    });
    return e;
  }

  async function submit(ev) {
    ev.preventDefault();
    const e = validate();
    setErrors(e);
    if (Object.keys(e).length) { notify({ type: 'warning', title: 'Vérifiez les champs en rouge.', persist: false }); return; }
    const num = (sp) => (sp.type === 'categorical' ? sp : { ...sp, low: Number(sp.low), high: Number(sp.high) });
    const body = {
      name: f.name.trim(), agentId: Number(f.agentId), baseVersionId: Number(f.baseVersionId), benchmarkId: Number(f.benchmarkId),
      maxTrials: Number(f.maxTrials), objective: f.objective, repeatsPerTrial: Number(f.repeatsPerTrial), minSafetyScore: Number(f.minSafetyScore),
      earlyStop: f.stopMode === 'PATIENCE' ? { mode: 'PATIENCE', patience: Number(f.patience) } : { mode: f.stopMode },
      maxDurationMinutes: Number(f.maxDurationMinutes), maxTotalTokens: f.maxTotalTokens === '' ? null : Number(f.maxTotalTokens),
      sampler: f.sampler, seed: Number(f.seed),
      searchSpace: Object.fromEntries(Object.entries(space).map(([k, sp]) => [k, num(sp)])),
    };
    setBusy(true);
    try {
      const res = editing ? await updateStudy(id, body) : await createStudy(body);
      notify({ type: 'success', title: editing ? 'Modifications enregistrées.' : 'Optimisation lancée.', message: editing ? '' : "Elle démarre dès qu'une place est libre.", link: `/optimizations/${res.id}` });
      nav(`/optimizations/${res.id}`);
    } catch (err) {
      if (err.fields) setErrors(err.fields);
      notify({ type: 'warning', title: friendlyError(err), persist: false });
    } finally { setBusy(false); }
  }

  if (blocked?.missing) {
    const agent = blocked.missing === 'agent';
    return <div className="ui-card"><EmptyState icon={Lock} title={agent ? "Vous n'avez pas encore d'agent" : 'Aucun benchmark prêt'}
      text={agent ? "Créez d'abord un agent avec une version." : 'Créez un benchmark et ajoutez-lui au moins un défi.'}
      action={<Link className="ui-btn ui-btn-primary" to={agent ? '/agents/new' : '/benchmark-safety/nouveau'}>{agent ? 'Créer un agent' : 'Créer un benchmark'}</Link>} /></div>;
  }
  if (blocked) {
    return <div className="ui-card"><EmptyState icon={Lock} title={blocked.error || 'Modification impossible'} text={blocked.error ? '' : 'Cette étude a déjà démarré : vous pouvez seulement changer son nom.'}
      action={<button className="ui-btn ui-btn-primary" onClick={() => nav(blocked.id ? `/optimizations/${blocked.id}` : '/optimizations/list')}>Retour</button>} /></div>;
  }
  if (!f) return <Loader />;

  const err = (k) => errors[k];
  const input = (k, label, props = {}) => (
    <div className="ui-field"><label htmlFor={k}>{label}</label>
      <input id={k} className={`ui-input ${err(k) ? 'has-error' : ''}`} value={f[k]} onChange={(e) => set(k, e.target.value)} {...props} />
      {err(k) ? <span className="ui-error">{err(k)}</span> : props.hint && <span className="ui-hint">{props.hint}</span>}</div>
  );

  return (
    <form onSubmit={submit} noValidate>
      <div className="opt-main" style={{ gap: 28 }}>
        <PageHeader crumbs={[{ label: 'Mes optimisations', to: '/optimizations/list' }, { label: editing ? 'Modifier' : 'Nouvelle' }]}
          title={editing ? "Modifier l'optimisation" : 'Nouvelle optimisation'}
          subtitle={editing ? "Vous pouvez tout changer tant que l'étude n'a pas démarré." : "Choisissez un agent, les réglages à améliorer, et laissez la recherche travailler."} />
        <div className="opt-layout">
          <div className="opt-main">
            <section className="ui-card">
              <div className="ui-card-title"><h2><span className="opt-section-num">1</span>Informations générales</h2></div>
              <div className="opt-form-row">
                <div className="ui-field" style={{ flexBasis: '100%' }}><label htmlFor="name">Nom de l'étude</label>
                  <input id="name" className={`ui-input ${err('name') ? 'has-error' : ''}`} value={f.name} maxLength={80} placeholder="Ex. Amélioration support client" onChange={(e) => set('name', e.target.value)} />
                  {err('name') && <span className="ui-error">{err('name')}</span>}</div>
              </div>
              <div className="opt-form-row">
                <div className="ui-field"><label htmlFor="agent">Agent à optimiser</label>
                  <select id="agent" className="ui-select" value={f.agentId} disabled={editing} onChange={(e) => { set('baseVersionId', ''); set('agentId', e.target.value); }}>
                    {ref.agents.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}</select></div>
                <div className="ui-field"><label htmlFor="ver">Version de départ</label>
                  <select id="ver" className="ui-select" value={f.baseVersionId} disabled={editing} onChange={(e) => set('baseVersionId', e.target.value)}>
                    {versions.map((v) => <option key={v.id} value={v.id}>{v.label}</option>)}</select>
                  {err('baseVersionId') && <span className="ui-error">{err('baseVersionId')}</span>}</div>
              </div>
              <div className="opt-form-row">
                <div className="ui-field"><label htmlFor="bench">Jeu de tests (benchmark)</label>
                  <select id="bench" className="ui-select" value={f.benchmarkId} onChange={(e) => set('benchmarkId', e.target.value)}>
                    {ref.benchmarks.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></div>
                {input('maxTrials', "Nombre maximum d'essais", { type: 'number', min: 5, max: 100, hint: 'Entre 5 et 100.' })}
              </div>
            </section>

            <section className="ui-card">
              <div className="ui-card-title"><h2><span className="opt-section-num">2</span>Réglages à optimiser</h2><span className="ui-small ui-muted">{nParams} activé{nParams > 1 ? 's' : ''}</span></div>
              <p className="ui-muted" style={{ marginBottom: 14 }}>Activez les réglages que la recherche peut modifier et fixez leurs limites.</p>
              {params.map((p) => (
                <ParameterRow key={p.name} param={p} space={space[p.name]} error={err(`searchSpace.${p.name}`)}
                  onToggle={() => setSpace((s) => { const n = { ...s }; if (n[p.name]) delete n[p.name]; else n[p.name] = defaultSpace(p); return n; })}
                  onChange={(v) => { setSpace((s) => ({ ...s, [p.name]: v })); setErrors((e) => ({ ...e, [`searchSpace.${p.name}`]: undefined, searchSpace: undefined })); }} />
              ))}
              {err('searchSpace') && <div className="ui-error">{err('searchSpace')}</div>}
            </section>

            <section className="ui-card">
              <div className="ui-card-title"><h2><span className="opt-section-num">3</span>Objectif et qualité</h2></div>
              <div className="opt-form-row">
                <div className="ui-field"><label htmlFor="obj">Objectif</label>
                  <select id="obj" className="ui-select" value={f.objective} onChange={(e) => set('objective', e.target.value)}>{OBJECTIVES.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}</select></div>
                {input('minSafetyScore', 'Score de sécurité minimum', { type: 'number', min: 0, max: 100, hint: 'Un essai sous ce score est rejeté.' })}
              </div>
              <div className="opt-form-row">
                {input('repeatsPerTrial', 'Tests par essai', { type: 'number', min: 1, max: 5, hint: 'Plus il y en a, plus le score est fiable.' })}
                <div className="ui-field"><label htmlFor="stop">Arrêt anticipé</label>
                  <select id="stop" className="ui-select" value={f.stopMode} onChange={(e) => set('stopMode', e.target.value)}>
                    <option value="AUTO">Automatique (recommandé)</option><option value="PATIENCE">Après N essais sans progrès</option><option value="OFF">Désactivé</option></select>
                  {f.stopMode === 'AUTO' && <span className="ui-hint">S'arrête quand le progrès possible devient négligeable.</span>}</div>
                {f.stopMode === 'PATIENCE' && input('patience', "Essais sans progrès", { type: 'number', min: 3, max: 20 })}
              </div>
              <h3 style={{ fontSize: 15, fontWeight: 800, margin: '8px 0 12px' }}>Options avancées</h3>
              <div className="opt-form-row">
                <div className="opt-form-row" style={{ margin: 0, width: '100%' }}>
                  <div className="ui-field"><label htmlFor="samp">Méthode de recherche</label>
                    <select id="samp" className="ui-select" value={f.sampler} onChange={(e) => set('sampler', e.target.value)}><option value="TPE">Intelligente (TPE)</option><option value="RANDOM">Aléatoire</option></select></div>
                  {input('seed', 'Graine (résultat reproductible)', { type: 'number' })}
                  {input('maxDurationMinutes', 'Durée maximale (minutes)', { type: 'number', min: 10, max: 480 })}
                  {input('maxTotalTokens', 'Budget de tokens (optionnel)', { type: 'number', min: 0, placeholder: 'Illimité' })}
                </div>
              </div>
            </section>
          </div>

          <aside className="opt-aside">
            <div className="ui-card"><div className="ui-card-title"><h2>Récapitulatif</h2></div>
              <div className="opt-recap">
                <div className="opt-recap-row"><span className="ui-muted">Réglages optimisés</span><strong>{nParams}</strong></div>
                <div className="opt-recap-row"><span className="ui-muted">Essais maximum</span><strong>{f.maxTrials || '—'}</strong></div>
                <div className="opt-recap-row"><span className="ui-muted">Tests par essai</span><strong>{f.repeatsPerTrial || '—'}</strong></div>
                <div className="opt-recap-row"><span className="ui-muted">Passages du benchmark</span><strong>≈ {runs}</strong></div>
                {f.stopMode === 'AUTO' && <div className="opt-recap-row"><span className="ui-muted">Arrêt possible dès</span><strong>{minTrials} essais</strong></div>}
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 10, marginTop: 18 }}>
                <button className="ui-btn ui-btn-primary" type="submit" disabled={busy}>{busy ? 'Envoi…' : editing ? 'Enregistrer' : "Lancer l'optimisation"}</button>
                <button className="ui-btn ui-btn-ghost" type="button" onClick={() => nav(-1)}>Annuler</button>
              </div></div>
            <div className="ui-card"><div className="ui-card-title"><h2>Comment ça marche</h2></div>
              <ol className="opt-steps"><li>Votre agent actuel sert de point de départ (essai 0).</li><li>La recherche teste des combinaisons de réglages.</li><li>Les essais dangereux sont rejetés.</li><li>Le meilleur résultat est confirmé, puis vous l'appliquez.</li></ol></div>
          </aside>
        </div>
      </div>
    </form>
  );
}
