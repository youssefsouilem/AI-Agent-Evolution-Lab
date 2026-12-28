import { useCallback, useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { RefreshCw } from 'lucide-react'
import { anomalyEngineApi, modelVersionsApi } from '../../services/monitoringApi'
import { useEngineStatus } from '../../hooks/useEngineStatus'
import {
  blankAnalysis, buildDetectPayload, buildScorePayload, describeEngineError, readModelInfo, toCheckPrefill, validateAnalysis,
} from '../../components/anomaly-monitoring/engineUtils'
import { AnalyzerPanel, DeveloperPanel, EngineStatusPanel, HistoryPanel, MaintenancePanel, ResultPanel } from '../../components/anomaly-monitoring/EnginePanels'
import { EngineChip, PageHeader, Toast } from '../../components/anomaly-monitoring/ui'
import '../../components/anomaly-monitoring/anomaly-monitoring.css'

const firstOf = (value) => (Array.isArray(value) ? value[0] : value) ?? null

export default function EnginePage() {
  const navigate = useNavigate()
  const engine = useEngineStatus()
  const resultRef = useRef(null)

  // Model currently loaded by the Python engine + model marked active in the Java registry.
  const [model, setModel] = useState({ loading: true, info: null, infoError: null, registry: undefined })
  // Analyzer
  const [mode, setMode] = useState('detect')
  const [form, setForm] = useState(blankAnalysis)
  const [scenario, setScenario] = useState('normal')
  const [errors, setErrors] = useState({})
  const [running, setRunning] = useState(false)
  const [entry, setEntry] = useState(null)
  const [history, setHistory] = useState([])
  // Maintenance
  const [busy, setBusy] = useState('')
  const [notice, setNotice] = useState(null)
  const [toast, setToast] = useState('')

  const loadModel = useCallback(async (engineUp) => {
    setModel((old) => ({ ...old, loading: true }))
    const [info, registry] = await Promise.allSettled([
      engineUp ? anomalyEngineApi.modelInfo() : Promise.resolve(null),
      modelVersionsApi.active(),
    ])
    setModel({
      loading: false,
      info: info.status === 'fulfilled' ? readModelInfo(info.value) : null,
      infoError: info.status === 'rejected' ? info.reason : null,
      registry: registry.status === 'fulfilled' ? firstOf(registry.value) : undefined,
    })
  }, [])

  // Re-read the model every time the engine state settles (first load, refresh, after maintenance).
  useEffect(() => {
    if (engine.status !== 'checking') loadModel(engine.status === 'up')
  }, [engine.status, engine.checkedAt, loadModel])

  const changeForm = (next) => { setForm(next); setScenario(null); setErrors({}) }
  const pickScenario = (item) => { setForm((old) => ({ ...old, ...item.values })); setScenario(item.id); setErrors({}) }
  const changeMode = (next) => { setMode(next); setErrors({}) }

  const run = async () => {
    const found = validateAnalysis(form, mode)
    setErrors(found)
    if (Object.keys(found).length) return
    setRunning(true)
    const base = { id: Date.now(), mode, form: { ...form }, at: new Date() }
    let result
    try {
      const data = mode === 'detect' ? await anomalyEngineApi.detect(buildDetectPayload(form)) : await anomalyEngineApi.score(buildScorePayload(form))
      result = { ...base, ok: true, data }
    } catch (error) {
      result = { ...base, ok: false, error }
      if (!error.status || error.status >= 500) engine.refresh() // the engine state may have changed
    } finally {
      setRunning(false)
    }
    setEntry(result)
    setHistory((old) => [result, ...old].slice(0, 5))
  }

  // Bring the verdict into view on small screens, where it sits below the form.
  useEffect(() => {
    if (entry && typeof resultRef.current?.scrollIntoView === 'function' && window.matchMedia?.('(max-width: 900px)').matches) {
      resultRef.current.scrollIntoView({ behavior: 'smooth', block: 'start' })
    }
  }, [entry])

  const openHistory = (item) => { setMode(item.mode); setForm(item.form); setScenario(null); setErrors({}); setEntry(item) }

  const maintenance = (key, call, success) => async () => {
    setBusy(key); setNotice(null)
    try {
      const data = await call()
      const text = success(data)
      setNotice({ ok: true, text })
      setToast(text)
    } catch (error) {
      setNotice({ ok: false, text: error.message, ...describeEngineError(error) })
    } finally {
      setBusy('')
      engine.refresh()
    }
  }
  const reload = maintenance('reload', anomalyEngineApi.reloadModel, () => 'Modèle rechargé depuis le fichier du moteur')
  const sync = maintenance('sync', modelVersionsApi.sync, (saved) => `Modèle « ${saved?.name ?? 'actif'} » synchronisé et activé dans le registre Java`)

  return (
    <div>
      <PageHeader
        crumb="Moteur IA"
        title="Tester le moteur de détection"
        subtitle="Simulez une exécution d’agent et découvrez, en langage clair, si le moteur la jugerait normale, à vérifier ou critique."
        extra={<><EngineChip status={engine.status} /><button className="m6-ghost" onClick={engine.refresh} disabled={engine.status === 'checking'}><RefreshCw size={14} />Actualiser l’état</button></>}
      />

      <EngineStatusPanel engine={engine} model={model} onSync={sync} syncing={busy === 'sync'} />

      <div className="m6-console">
        <AnalyzerPanel mode={mode} onMode={changeMode} form={form} onForm={changeForm} errors={errors} scenario={scenario} onScenario={pickScenario} onRun={run} running={running} engine={engine} />
        <div className="m6-console-side" ref={resultRef}>
          <ResultPanel entry={entry} engine={engine} modelThreshold={model.info?.threshold ?? null} onCreateCheck={() => navigate('/monitoring/checks?new=1', { state: { prefill: toCheckPrefill(entry.form) } })} />
          <HistoryPanel items={history} activeId={entry?.id} onOpen={openHistory} />
        </div>
      </div>

      <MaintenancePanel engine={engine} busy={busy} notice={notice} onReload={reload} onSync={sync} />
      <DeveloperPanel />
      <Toast message={toast} onDone={() => setToast('')} />
    </div>
  )
}
