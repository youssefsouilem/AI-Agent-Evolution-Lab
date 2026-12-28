import { useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { ArrowLeft, Copy, Download, Play, RefreshCw } from 'lucide-react';
import { useMissions } from '../../context/MissionContext';
import WorkflowCanvas from './WorkflowCanvas';
import ExecutionTimeline from './ExecutionTimeline';
import ExecutionDiagnostic from './ExecutionDiagnostic';
import { downloadJson } from '../../utils/workflow';
import { getMissionExecutions } from '../../api/missionApi';
import {
  activeExecutionStatuses,
  executionDuration
} from '../../utils/execution';

function AnswerCode({ language, code }) {
  const [copied, setCopied] = useState(false);
  const [copyError, setCopyError] = useState(false);
  return <div className="execution-answer-code">
    <div><span>{language ? `Code ${language}` : 'Code généré'}</span>
      <button type="button" className="btn btn-outline" onClick={async () => {
        try { await navigator.clipboard.writeText(code); setCopied(true); setCopyError(false); }
        catch { setCopyError(true); }
      }}><Copy size={14} /> {copied ? 'Copié' : 'Copier le code'}</button>
    </div>
    <pre><code>{code}</code></pre>
    {copyError && <p role="status">Sélectionnez le code pour le copier manuellement.</p>}
  </div>;
}

function AnswerContent({ text }) {
  return text.split(/(```[\s\S]*?```)/g).filter(Boolean).map((part, index) => {
    const fenced = part.match(/^```([^\n]*)\n([\s\S]*?)```$/);
    return fenced
      ? <AnswerCode key={index} language={fenced[1].trim()} code={fenced[2].trimEnd()} />
      : <p className="execution-answer-text" key={index}>{part.trim()}</p>;
  });
}

export default function ExecutionDetail() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const {
    missions,
    executions,
    loading,
    startExecution,
    resumeExecution,
    refreshExecution,
    evaluateExecution,
    updateExecution,
    updateMission,
    executionError
  } = useMissions();
  const [tab, setTab] = useState('run');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const lock = useRef(false);
  const mission = missions.find((item) => String(item.id) === id);
  const [objective, setObjective] = useState('');
  const objectiveDefined = (value) => {
    const text = (value || '').trim().toLowerCase();
    return !!text && !['mission à définir', 'mission a definir', 'objectif à définir'].includes(text)
      && !/^\p{L}+$/u.test(text) && !/^(\p{L})\1+$/u.test(text);
  };
  useEffect(() => { setObjective(objectiveDefined(mission?.description) ? mission.description : ''); }, [id, mission?.description]);
  const ready = objectiveDefined(mission?.description);
  const workflowReviewed = !!mission?.workflowObjective && mission.workflowObjective.trim() === mission?.description?.trim();
  const records = executions.filter((item) => String(item.missionId) === id);
  const runId = params.get('run');
  const [loadingRun, setLoadingRun] = useState(true);
  useEffect(() => {
    if (!mission) return;
    let cancelled = false;
    setLoadingRun(true);
    setError('');
    (async () => {
      try {
        const records = await getMissionExecutions(mission.id);
        const selected = runId
          ? records.find((record) => String(record.id) === runId)
          : [...records].sort((a, b) => Number(b.id) - Number(a.id))[0];
        if (runId && !selected) throw new Error('Cette exécution est introuvable pour cette mission.');
        if (selected && !cancelled) await refreshExecution(selected.id, mission);
      } catch (err) {
        if (!cancelled) setError(`Chargement de l’exécution impossible : ${err.message}`);
      } finally {
        if (!cancelled) setLoadingRun(false);
      }
    })();
    return () => { cancelled = true; };
  }, [mission, runId, refreshExecution]);
  const current = runId
    ? records.find((item) => String(item.id) === runId)
    : records[0];
  const ordered = useMemo(
    () =>
      [...(mission?.nodes || [])].sort(
        (a, b) => (a.data.order || 0) - (b.data.order || 0)
      ),
    [mission]
  );
  const active = records.some((item) =>
    activeExecutionStatuses.includes(item.status)
  );
  const status = current?.status || 'PENDING';
  const answer = current?.publicationStatus === 'BLOCKED' ? null : current?.finalResult || current?.candidateResult;
  const simulated = current?.metricsSource === 'SIMULATED';
  const duration =
    current?.durationMs ??
    executionDuration(current?.startedAt, new Date().toISOString());

  const perform = async (action) => {
    if (lock.current) return;
    lock.current = true;
    setBusy(true);
    setError('');
    try {
      await action();
    } catch (err) {
      setError(err.message);
    } finally {
      lock.current = false;
      setBusy(false);
    }
  };
  const start = () =>
    perform(async () => {
      // Execute the saved workflow. Never replace it implicitly after prior runs.
      if (mission.workflowNeedsSave)
        throw new Error('Enregistrez le workflow dans Studio avant de lancer.');
      const execution = await startExecution(mission);
      navigate(`/executions/${id}?run=${execution.id}`, { replace: true });
    });

  if (loading) return <div className="page">Chargement de la mission…</div>;
  if (!mission) return <div className="page">Mission introuvable.</div>;
  if (loadingRun && !current) return <div className="page" role="status">Chargement de l’exécution…</div>;
  return (
    <div className="studio-page">
      <div className="studio-header">
        <div className="studio-title">
          <button
            className="icon-button"
            aria-label="Retour aux exécutions"
            onClick={() => navigate('/executions')}
          >
            <ArrowLeft size={18} />
          </button>
          <span className="studio-icon">
            <Play size={19} />
          </span>
          <div>
            <div className="studio-breadcrumb">Missions / Exécutions</div>
            <strong>{mission.name}</strong>
          </div>
        </div>
        <div className="studio-actions">
          <button
            className="btn btn-outline"
            disabled={!current || busy}
            onClick={() => perform(() => refreshExecution(current.id, mission))}
          >
            <RefreshCw size={16} />
            Actualiser
          </button>
          <button
            className="btn btn-outline"
            disabled={!current}
            onClick={() =>
              downloadJson(`execution-${current.id}.json`, current)
            }
          >
            <Download size={16} />
            Journal JSON
          </button>
          <button
            className="btn btn-primary"
            disabled={busy || active || !!mission.workflowError || !ready || !workflowReviewed}
            onClick={start}
          >
            <Play size={16} />
            {busy ? 'Envoi…' : 'Lancer l’exécution'}
          </button>
        </div>
      </div>
      <details className="m3-panel execution-objective-form" open={!ready}>
        <summary>Objectif de la mission{!ready ? ' · à compléter avant Run' : ''}</summary>
        <form onSubmit={(event) => { event.preventDefault(); perform(async () => {
          if (!objectiveDefined(objective)) throw new Error('Décrivez une tâche ou une question précise à traiter.');
          await updateMission(id, { description: objective.trim() });
        }); }}>
          <label htmlFor="run-objective">Que doivent réaliser les agents ?</label>
          <textarea id="run-objective" className="input" rows={3} maxLength={4000} value={objective}
            placeholder="Décrivez la tâche, les données utiles et le résultat attendu."
            onChange={(event) => setObjective(event.target.value)} style={{ width: '100%', margin: '10px 0' }} />
          <button className="btn btn-outline" disabled={busy || active || !objectiveDefined(objective)}>Enregistrer l’objectif</button>
        </form>
      </details>
      {ready && !workflowReviewed && <div className="m3-panel" role="alert">
        <p>Vérifiez que les agents et leurs instructions correspondent à cet objectif, puis enregistrez le workflow dans Studio.</p>
        <button className="btn btn-outline" onClick={() => navigate(`/studio/${id}`)}>Revoir le workflow</button>
      </div>}
      <div className="studio-tabs">
        {['canvas', 'run'].map((name) => (
          <button
            key={name}
            className={tab === name ? 'tab-active' : ''}
            onClick={() => setTab(name)}
          >
            {name === 'run' ? 'Run' : 'Canvas'}
          </button>
        ))}
      </div>
      {(error || executionError || mission.workflowError) && (
        <div className="m3-panel" role="alert">
          {error || executionError || mission.workflowError}
        </div>
      )}
      {tab === 'canvas' ? (
        <div className="execution-canvas">
          <WorkflowCanvas
            nodes={mission.nodes}
            edges={mission.edges}
            readOnly
            activeNodeId={current?.activeNodeId}
          />
        </div>
      ) : (
        <div className="run-page">
          <section className="run-box execution-primary-answer" aria-label="Réponse à la mission">
            <div className="execution-answer-heading">
              <h2>Réponse à la mission</h2>
              {answer && <span className="muted">{simulated ? 'Réponse simulée' : current?.finalResult ? 'Validée' : 'Validation M6 en attente'}</span>}
            </div>
            {current?.publicationStatus === 'BLOCKED'
              ? <p>La validation M6 a bloqué la publication de ce résultat.</p>
              : answer
                ? <>
                  {simulated && <p className="execution-code-note">Simulation : aucun modèle IA réel n’a été appelé.</p>}
                  {/```/.test(answer) && <p className="execution-code-note">Le code a été généré et relu par les agents. Il n’a pas été exécuté dans un interpréteur.</p>}
                  <AnswerContent text={answer} />
                </>
                : <p role="status">{status === 'COMPLETED' ? 'Les appels sont terminés mais aucune réponse exploitable n’a été reçue.' : current ? 'Les agents préparent leur réponse…' : 'Lancez le workflow pour obtenir une réponse ici.'}</p>}
          </section>
          <div className="run-summary">
            <div>
              <span className="eyebrow">
                {simulated
                  ? 'EXÉCUTION SERVEUR · AGENTS SIMULÉS'
                  : 'SUIVI DE L’EXÉCUTION'}
              </span>
              <h2>{mission.name}</h2>
              <p>
                {simulated
                  ? 'Le moteur utilise des réponses simulées, sans appel à un modèle IA réel.'
                  : 'Le workflow enregistré est exécuté par le backend. Le suivi s’actualise automatiquement.'}
              </p>
              {current && <small>ID : {current.id}</small>}
            </div>
            <span className={`status-pill ${status.toLowerCase()}`} title={`Statut technique : ${status}`}>
              {current ? status === 'COMPLETED' ? 'Appels terminés' : status : 'Non lancée'}
            </span>
          </div>
          {runId && !current && (
            <p role="status">
              Chargement de l’exécution {runId}… Vérifiez l’identifiant si elle
              n’apparaît pas.
            </p>
          )}
          {current?.errorMessage && (
            <div className="m3-panel" role="alert">
              {current.errorMessage}
            </div>
          )}
          {status === 'RECOVERY_REQUIRED' && (
            <p role="alert">
              La communication avec le moteur est incertaine. Le suivi recherche
              son état sans relancer les agents.
            </p>
          )}
          {status === 'PAUSED' && (
            <section className="run-box">
              <h3>Validation requise</h3>
              <p>Le moteur attend votre décision.</p>
              <button
                className="btn btn-primary"
                disabled={busy}
                onClick={() =>
                  perform(() => resumeExecution(current.id, true, mission))
                }
              >
                Approuver et continuer
              </button>{' '}
              <button
                className="btn btn-outline"
                disabled={busy}
                onClick={() =>
                  perform(() => resumeExecution(current.id, false, mission))
                }
              >
                Refuser
              </button>
            </section>
          )}
          <div
            className="m3-run-progress"
            role="progressbar"
            aria-label="Étapes terminées"
            aria-valuenow={current?.progress || 0}
            aria-valuemin={0}
            aria-valuemax={100}
          >
            <div style={{ width: `${current?.progress || 0}%` }} />
          </div>
          <div className="execution-metric-cards">
            <div>
              <span>Durée {current?.finishedAt ? 'totale' : 'écoulée'}</span>
              <strong>
                {duration == null
                  ? '—'
                  : `${(duration / 1000).toLocaleString('fr-FR', { maximumFractionDigits: 1 })} s`}
              </strong>
            </div>
            <div>
              <span>{simulated ? 'Tokens simulés' : 'Tokens utilisés'}</span>
              <strong>
                {current?.tokensUsed == null
                  ? '—'
                  : current.tokensUsed.toLocaleString('fr-FR')}
              </strong>
            </div>
            <div>
              <span>Appels aux agents</span>
              <strong>{current?.attempts ?? '—'}</strong>
            </div>
            <div>
              <span>Étapes de ce workflow</span>
              <strong>
                {current?.steps.filter((step) =>
                  ['COMPLETED', 'SKIPPED'].includes(step.status)
                ).length || 0}{' '}
                / {current?.stepCount || ordered.length}
              </strong>
            </div>
          </div>
          <div className="run-columns">
            <section className="run-box">
              <h3>Suivi des étapes</h3>
              <ExecutionTimeline
                nodes={ordered}
                steps={current?.steps || []}
                activeId={current?.activeNodeId}
                status={status}
              />
            </section>
            <div className="execution-result-column">
              {current?.status === 'COMPLETED' && current?.metricsSource === 'MEASURED' && <section className="run-box">
                <h3>Validation serveur M6</h3>
                <p>{current.publicationStatus === 'APPROVED' ? 'Résultat approuvé par M6'
                  : current.publicationStatus === 'BLOCKED' ? 'Résultat bloqué par M6' : 'En attente du contrôle M6'}</p>
                {current.monitoringError && <p role="alert">{current.monitoringError}</p>}
                <button className="btn btn-outline" disabled={busy} onClick={() => perform(() => evaluateExecution(current.id, mission))}>Vérifier avec M6</button>
              </section>}
              <ExecutionDiagnostic
                key={current?.id || 'not-started'}
                execution={current}
                onDiagnostic={(diagnostic, failure) =>
                  current &&
                  updateExecution(current.id, {
                    monitoring: diagnostic,
                    monitoringError: failure
                  })
                }
              />
              <section className="run-box">
                <h3>Détails des réponses</h3>
                <details className="run-log">
                  <summary>
                    Sorties intermédiaires{simulated ? ' simulées' : ''}
                  </summary>
                  {(current?.steps || []).map((step) => (
                    <div key={step.nodeId}>
                      <strong>{step.name}</strong>
                      <p style={{ whiteSpace: 'pre-wrap' }}>
                        {step.errorMessage ||
                          step.result ||
                          'Aucune sortie disponible.'}
                      </p>
                    </div>
                  ))}
                </details>
                <details>
                  <summary>Historique des tentatives ({current?.attemptHistory?.length || 0})</summary>
                  {(current?.attemptHistory || []).map(attempt => <div key={attempt.id} className="run-log">
                    <strong>{attempt.name} — tentative {attempt.attemptNumber} · {attempt.status}</strong>
                    <small>Version : {attempt.agentVersionId} · Tokens : {attempt.tokensUsed ?? '—'}</small>
                    <pre style={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{attempt.errorMessage || attempt.output || 'Aucune sortie'}</pre>
                  </div>)}
                </details>
                <button
                  className="btn btn-outline"
                  onClick={() => navigate(`/studio/${id}`)}
                >
                  Revenir au workflow
                </button>
              </section>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
