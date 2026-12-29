import { AlertTriangle, Cpu, Database, FlaskConical, Gauge, ListChecks, RotateCw, Send } from 'lucide-react'
import { explain, formatDate, formatDuration, reasonLabel } from './constants'
import {
  DETECT_STATUSES, SCENARIOS, VERDICT_TITLES, decisionSteps, describeEngineError, detectStatusLabel,
  detectionLevel, humanDuration, readDetection, readScore,
} from './engineUtils'
import { Collapsible, DecisionSteps, Field, Hint, JsonBlock, ScoreGauge, SelectField, SeverityBadge, SourceBadge, VerdictCard } from './ui'

// ------------------------------------------------------------------ status
const HERO = {
  checking: { level: 'neutral', title: 'Vérification du moteur…', text: 'Connexion au service de détection en cours.' },
  up: { level: 'ok', title: 'Le moteur est prêt', text: 'Chaque test applique les règles déterministes puis le score Isolation Forest.' },
  noModel: { level: 'warn', title: 'Le moteur répond, mais aucun modèle n’est chargé', text: 'Rechargez le modèle ou relancez l’entraînement côté Python : sans modèle, seules les règles s’appliquent.' },
  down: { level: 'warn', title: 'Le moteur Python est hors ligne', text: 'La détection complète fonctionne avec les règles seules. Le score IA est indisponible tant que FastAPI n’est pas démarré.' },
  unreachable: { level: 'critical', title: 'Service Monitoring injoignable', text: 'Le backend Java (port 8086) ne répond pas. Démarrez-le, puis actualisez l’état.' },
}

const sameNumber = (a, b) => a !== null && a !== undefined && b !== null && b !== undefined && Math.abs(Number(a) - Number(b)) < 1e-6

export function EngineStatusPanel({ engine, model, onSync, syncing }) {
  const key = engine.status === 'up' && engine.modelLoaded === false ? 'noModel' : engine.status
  const hero = HERO[key] || HERO.checking
  const info = model.info
  const registry = model.registry
  const registryMissing = registry === null
  const thresholdDrift = Boolean(info && registry && info.threshold !== null && registry.thresholdScore !== undefined && !sameNumber(info.threshold, registry.thresholdScore))
  return (
    <section className={`m6-status-hero m6-status-${hero.level}`}>
      <div className="m6-status-main">
        <div className="m6-status-icon"><Cpu size={22} /></div>
        <div>
          <h2>{hero.title}</h2>
          <p>{hero.text}</p>
          {engine.checkedAt && engine.status !== 'checking' && <small>Dernière vérification à {engine.checkedAt.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit', second: '2-digit' })}</small>}
        </div>
      </div>

      {info ? (
        <div className="m6-model-facts">
          <div><span>Modèle chargé</span><strong>{info.name || '—'}</strong></div>
          <div><span>Algorithme</span><strong>{info.algorithm || '—'}</strong></div>
          <div><span>Seuil d’anomalie</span><strong>{info.threshold ?? '—'}</strong></div>
          {info.contamination !== null && <div><span>Contamination</span><strong>{info.contamination}</strong></div>}
          {info.trainedAt && <div><span>Entraîné le</span><strong>{formatDate(info.trainedAt)}</strong></div>}
          <div className="m6-model-features"><span>Variables analysées</span><div className="m6-chips">{info.features.length ? info.features.map((f) => <span key={f}>{f}</span>) : <span>—</span>}</div></div>
        </div>
      ) : engine.status === 'up' && !model.loading && <Hint>Les métadonnées du modèle n’ont pas pu être lues{model.infoError ? ` : ${model.infoError.message}` : '.'}</Hint>}

      {(registryMissing || thresholdDrift) && engine.status === 'up' && (
        <div className="m6-sync-note">
          <AlertTriangle size={16} />
          <span>{registryMissing ? 'Aucun modèle actif dans le registre Java : les nouvelles vérifications ne pourront pas être rattachées à un modèle.' : 'Le seuil du registre Java diffère de celui du moteur Python : le registre n’est probablement pas à jour.'}</span>
          <button className="m6-small-action" onClick={onSync} disabled={syncing}>{syncing ? 'Synchronisation…' : 'Synchroniser maintenant'}</button>
        </div>
      )}
      {registry && !registryMissing && !thresholdDrift && <p className="m6-registry-ok">Registre Java à jour · modèle actif « {registry.name} »</p>}
    </section>
  )
}

// ------------------------------------------------------------------ maintenance
export function MaintenancePanel({ engine, busy, notice, onReload, onSync }) {
  const engineUp = engine.status === 'up'
  const rows = [
    { key: 'reload', icon: <RotateCw size={18} />, title: 'Recharger le modèle', text: 'À utiliser après un réentraînement : le moteur relit le fichier du modèle sans redémarrer.', needs: 'Le moteur Python doit être en ligne.', action: onReload, label: 'Recharger', busyLabel: 'Rechargement…' },
    { key: 'sync', icon: <Database size={18} />, title: 'Synchroniser avec le registre Java', text: 'Copie les informations du modèle chargé (nom, seuil, variables) dans la liste des modèles et l’active.', needs: 'Le moteur Python doit être en ligne.', action: onSync, label: 'Synchroniser', busyLabel: 'Synchronisation…' },
  ]
  return (
    <section className="m6-panel">
      <header className="m6-panel-head"><span className="m6-step-no"><RotateCw size={14} /></span><div><h2>Maintenance du modèle</h2><p>Deux actions à lancer après chaque réentraînement, dans cet ordre.</p></div></header>
      <div className="m6-maint-list">
        {rows.map((row, index) => (
          <div className="m6-maint-row" key={row.key}>
            <div className="m6-card-icon">{row.icon}</div>
            <div className="m6-maint-text"><strong>{index + 1}. {row.title}</strong><small>{row.text}</small></div>
            <button className="m6-ghost" onClick={row.action} disabled={!engineUp || Boolean(busy)} title={engineUp ? undefined : row.needs}>{busy === row.key ? row.busyLabel : row.label}</button>
          </div>
        ))}
      </div>
      {notice && (
        <div className={`m6-notice ${notice.ok ? 'is-success' : 'is-error'}`} role="status">
          <strong>{notice.ok ? notice.text : notice.title}</strong>
          {!notice.ok && <p>{notice.text}{notice.help ? ` ${notice.help}` : ''}</p>}
        </div>
      )}
    </section>
  )
}

// ------------------------------------------------------------------ analyzer
const MODES = [
  { id: 'detect', icon: <ListChecks size={16} />, title: 'Détection complète', text: 'Règles + Isolation Forest : le verdict réel d’une vérification.' },
  { id: 'score', icon: <Gauge size={16} />, title: 'Score IA seul', text: 'Uniquement le score statistique, sans les règles.' },
]

export function AnalyzerPanel({ mode, onMode, form, onForm, errors, scenario, onScenario, onRun, running, engine }) {
  const set = (name) => (event) => onForm({ ...form, [name]: event.target.value })
  const scoreBlocked = mode === 'score' && engine.status !== 'up'
  const runBlocked = running || engine.status === 'unreachable' || scoreBlocked
  const blockedReason = engine.status === 'unreachable' ? 'Le service Monitoring est injoignable.' : scoreBlocked ? 'Le score IA nécessite le moteur Python en ligne.' : undefined
  return (
    <section className="m6-panel">
      <header className="m6-panel-head"><span className="m6-step-no">1</span><div><h2>Décrivez une exécution à tester</h2><p>Aucune donnée n’est enregistrée : c’est un essai sans conséquence.</p></div></header>

      <div className="m6-mode" role="radiogroup" aria-label="Type d’analyse">
        {MODES.map((item) => (
          <button type="button" key={item.id} role="radio" aria-checked={mode === item.id} className={mode === item.id ? 'active' : ''} onClick={() => onMode(item.id)}>
            <span>{item.icon}{item.title}</span><small>{item.text}</small>
          </button>
        ))}
      </div>

      <div className="m6-scenarios">
        <span>Partir d’un scénario</span>
        <div>
          {SCENARIOS.map((item) => (
            <button type="button" key={item.id} className={`m6-chip-button ${scenario === item.id ? 'is-active' : ''}`} title={item.hint} onClick={() => onScenario(item)}>{item.label}</button>
          ))}
        </div>
        {scenario && <small>{SCENARIOS.find((item) => item.id === scenario)?.hint}</small>}
      </div>

      <div className="m6-analyzer-fields">
        <Field label="Durée d’exécution (ms)" type="number" min="0" step="1" value={form.durationMs} onChange={set('durationMs')} error={errors.durationMs} hint={humanDuration(form.durationMs) || 'Temps total mis par l’agent.'} />
        <Field label="Tokens consommés" type="number" min="0" step="1" value={form.tokensUsed} onChange={set('tokensUsed')} error={errors.tokensUsed} hint="Volume de texte traité par le modèle de langage." />
        <Field label="Nombre de tentatives" type="number" min="0" step="1" value={form.retryCount} onChange={set('retryCount')} error={errors.retryCount} hint="Relances automatiques (0 = réussi du premier coup)." />
        {mode === 'detect' && <>
          <SelectField label="Statut de l’exécution" value={form.status} onChange={set('status')} hint="Un échec ou un délai dépassé déclenche une règle.">
            {DETECT_STATUSES.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
          </SelectField>
        </>}
      </div>

      {mode === 'detect' && (
        <Collapsible title="Options avancées">
          <div className="m6-analyzer-fields">
            <Field label="N° d’exécution" type="number" min="1" step="1" value={form.executionId} onChange={set('executionId')} error={errors.executionId} hint="Identifiant libre : rien n’est enregistré." />
            <Field label="Tentatives max. autorisées" type="number" min="0" step="1" value={form.maxAttempts} onChange={set('maxAttempts')} error={errors.maxAttempts} hint="Laissez vide pour la valeur par défaut du moteur." />
            <Field label="Délai limite (ms)" type="number" min="0" step="1" value={form.timeoutMs} onChange={set('timeoutMs')} error={errors.timeoutMs} hint="Laissez vide pour la valeur par défaut du moteur." />
          </div>
        </Collapsible>
      )}

      <div className="m6-analyzer-actions">
        {blockedReason && <small>{blockedReason}</small>}
        <button className="m6-primary" onClick={onRun} disabled={runBlocked}><Send size={14} />{running ? 'Analyse en cours…' : mode === 'detect' ? 'Lancer la détection' : 'Calculer le score'}</button>
      </div>
    </section>
  )
}

// ------------------------------------------------------------------ result
const inputSummary = (form, mode) => [
  humanDuration(form.durationMs) ? formatDuration(form.durationMs) : '—',
  `${form.tokensUsed} tokens`,
  `${form.retryCount} tentative${Number(form.retryCount) > 1 ? 's' : ''}`,
  ...(mode === 'detect' ? [detectStatusLabel(form.status)] : []),
]

export function ResultPanel({ entry, engine, modelThreshold, onCreateCheck }) {
  if (!entry) {
    return (
      <section className="m6-panel m6-result-empty">
        <header className="m6-panel-head"><span className="m6-step-no">2</span><div><h2>Résultat</h2><p>Le verdict s’affiche ici, expliqué en clair.</p></div></header>
        <div className="m6-empty-guide">
          <FlaskConical size={26} />
          <strong>Aucun test lancé</strong>
          <ul>
            <li>Choisissez un scénario ou saisissez vos propres valeurs.</li>
            <li>Lancez l’analyse : vous verrez le verdict, le score et les étapes de décision.</li>
            <li>Si le résultat vous convient, créez une vérification pré-remplie en un clic.</li>
          </ul>
        </div>
      </section>
    )
  }

  const { form, mode } = entry
  return (
    <section className="m6-panel" aria-live="polite">
      <header className="m6-panel-head"><span className="m6-step-no">2</span><div><h2>Résultat · {mode === 'detect' ? 'détection complète' : 'score IA seul'}</h2><p>Testé avec : {inputSummary(form, mode).join(' · ')}</p></div></header>
      {!entry.ok ? <ErrorResult entry={entry} /> : mode === 'detect' ? <DetectionResult entry={entry} engine={engine} modelThreshold={modelThreshold} onCreateCheck={onCreateCheck} /> : <ScoreResult entry={entry} modelThreshold={modelThreshold} />}
      <Collapsible title={entry.ok ? 'Détails techniques (réponse JSON)' : 'Détails techniques de l’erreur'}>
        <JsonBlock data={entry.ok ? entry.data : { status: entry.error?.status, message: entry.error?.message, ...entry.error?.fields }} />
      </Collapsible>
    </section>
  )
}

function DetectionResult({ entry, engine, modelThreshold, onCreateCheck }) {
  const d = readDetection(entry.data)
  const level = detectionLevel(d)
  const ruleHit = d.anomalyDetected && d.source !== 'ISOLATION_FOREST'
  const showGauge = d.score !== null && !ruleHit
  return (
    <>
      <VerdictCard level={level} title={VERDICT_TITLES[level]} subtitle={reasonLabel(d.reason)}
        badges={<><SeverityBadge value={d.severity} />{d.source && <SourceBadge value={d.source} />}{d.blocking && <span className="m6-badge m6-badge-dark">Bloquant</span>}</>}>
        <p className="m6-verdict-text">{explain(d)}</p>
        {showGauge ? <ScoreGauge score={d.score} threshold={d.threshold ?? modelThreshold} /> : ruleHit && <p className="m6-hint">Score fixe attribué par la règle déclenchée : il n’est pas comparable au score Isolation Forest.</p>}
      </VerdictCard>
      <h3 className="m6-subtitle">Comment le moteur a décidé</h3>
      <DecisionSteps steps={decisionSteps(d, engine.status === 'up')} />
      <div className="m6-result-actions">
        <button className="m6-ghost" onClick={onCreateCheck}>Créer une vérification avec ces valeurs</button>
        <small>Ouvre le formulaire de vérification pré-rempli ; il ne reste qu’à indiquer l’agent.</small>
      </div>
    </>
  )
}

function ScoreResult({ entry, modelThreshold }) {
  const s = readScore(entry.data, modelThreshold)
  if (s.score === null) {
    return <VerdictCard level="neutral" title="Réponse reçue" subtitle="Le service n’a pas renvoyé de score lisible. Consultez les détails techniques ci-dessous." />
  }
  const level = s.over === undefined ? 'neutral' : s.over ? 'warn' : 'ok'
  const title = s.over === undefined ? `Score calculé : ${s.score.toFixed(2)}` : s.over ? 'Score au-dessus du seuil' : 'Score dans la norme'
  const subtitle = s.over === undefined
    ? 'Le seuil du modèle n’est pas connu : impossible de conclure.'
    : s.over ? 'Ce profil s’écarte de ce que le modèle a appris : à vérifier.' : 'Ce profil ressemble aux exécutions habituelles.'
  return (
    <>
      <VerdictCard level={level} title={title} subtitle={subtitle}>
        <ScoreGauge score={s.score} threshold={s.threshold} />
        <p className="m6-hint">Plus le score est proche de 1, plus l’exécution est atypique. Ce test n’applique pas les règles (échec, tentatives, latence) : utilisez la détection complète pour obtenir le verdict final.</p>
      </VerdictCard>
    </>
  )
}

function ErrorResult({ entry }) {
  const { title, help } = describeEngineError(entry.error)
  const fieldMessages = Object.entries(entry.error?.fields || {}).filter(([, value]) => typeof value === 'string')
  return (
    <div className="m6-notice is-error">
      <strong>{title}</strong>
      <p>{entry.error?.message}</p>
      {fieldMessages.length > 1 && <ul>{fieldMessages.map(([field, value]) => <li key={field}><code>{field}</code> : {value}</li>)}</ul>}
      <p>{help}</p>
    </div>
  )
}

// ------------------------------------------------------------------ history
export function HistoryPanel({ items, activeId, onOpen }) {
  if (!items.length) return null
  const label = (entry) => {
    if (!entry.ok) return 'Erreur'
    if (entry.mode === 'detect') return VERDICT_TITLES[detectionLevel(readDetection(entry.data))]
    const score = readScore(entry.data)
    return score.score === null ? 'Score' : `Score ${score.score.toFixed(2)}`
  }
  return (
    <section className="m6-panel m6-history">
      <header className="m6-panel-head"><span className="m6-step-no"><ListChecks size={14} /></span><div><h2>Derniers tests</h2><p>Cliquez pour rejouer un essai (conservé pendant la session).</p></div></header>
      <ul>
        {items.map((entry) => (
          <li key={entry.id}>
            <button type="button" className={activeId === entry.id ? 'active' : ''} onClick={() => onOpen(entry)}>
              <strong>{label(entry)}</strong>
              <small>{entry.mode === 'detect' ? 'Détection' : 'Score'} · {inputSummary(entry.form, entry.mode).join(' · ')} · {entry.at.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' })}</small>
            </button>
          </li>
        ))}
      </ul>
    </section>
  )
}

// ------------------------------------------------------------------ developers
const ENDPOINTS = [
  ['GET', '/api/anomaly-engine/health', 'État du moteur'],
  ['GET', '/api/anomaly-engine/model/info', 'Métadonnées du modèle chargé'],
  ['POST', '/api/anomaly-engine/model/reload', 'Rechargement du modèle'],
  ['POST', '/api/model-versions/sync', 'Synchronisation avec le registre Java'],
  ['POST', '/api/anomaly-engine/score', 'Score Isolation Forest seul'],
  ['POST', '/api/anomaly-engine/detect', 'Détection complète (règles + IA), sans enregistrement'],
]

export function DeveloperPanel() {
  return (
    <Collapsible title="Pour les développeurs : appels réellement effectués">
      <p className="m6-hint">Cette console relaie ses appels via le backend Java (<code>/api</code>, port 8086), qui interroge ensuite le moteur FastAPI.</p>
      <ul className="m6-endpoint-list">
        {ENDPOINTS.map(([method, path, text]) => (
          <li key={path}><span className={`m6-method m6-method-${method.toLowerCase()}`}>{method}</span><code>{path}</code><small>{text}</small></li>
        ))}
      </ul>
    </Collapsible>
  )
}
