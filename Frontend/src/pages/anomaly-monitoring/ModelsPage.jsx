import { useCallback, useEffect, useState } from 'react'
import { RefreshCw } from 'lucide-react'
import { modelVersionsApi } from '../../services/monitoringApi'
import { useEngineStatus } from '../../hooks/useEngineStatus'
import { ConfirmDialog, CreateCard, EmptyState, EngineChip, ErrorBanner, Field, Loading, Modal, ModelCard, PageHeader, Stats, TextareaField, Toast } from '../../components/anomaly-monitoring/ui'
import '../../components/anomaly-monitoring/anomaly-monitoring.css'

const blank = { name: '', algorithm: 'IsolationForest', contamination: 0.05, thresholdScore: 0.6, features: 'durationMs,tokensUsed,retryCount', active: false }
const toPayload = (form) => ({
  name: form.name, algorithm: form.algorithm,
  contamination: Number(form.contamination), thresholdScore: Number(form.thresholdScore),
  features: form.features, active: Boolean(form.active),
})

export default function ModelsPage() {
  const engine = useEngineStatus()
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [modal, setModal] = useState(null)
  const [remove, setRemove] = useState(null)
  const [syncing, setSyncing] = useState(false)
  const [toast, setToast] = useState('')

  const load = useCallback(async () => {
    setLoading(true)
    try { setItems(await modelVersionsApi.list()); setError(null) } catch (e) { setError(e) } finally { setLoading(false) }
  }, [])
  useEffect(() => { load() }, [load])

  const save = async () => {
    try {
      const payload = toPayload(modal.form)
      const result = modal.item ? await modelVersionsApi.update(modal.item.id, payload) : await modelVersionsApi.create(payload)
      setModal(null)
      setToast('Modèle enregistré')
      // activating a model deactivates the others on the backend, so reload the whole list
      if (result.active) await load(); else setItems((old) => modal.item ? old.map((x) => x.id === result.id ? result : x) : [result, ...old])
    } catch (e) { setToast(e.message) }
  }
  const toggle = async (item) => {
    const activating = !item.active
    try {
      if (activating) await modelVersionsApi.activate(item.id); else await modelVersionsApi.deactivate(item.id)
      setToast(activating ? 'Modèle activé' : 'Modèle désactivé')
      await load()
    } catch (e) { setToast(e.message) }
  }
  const sync = async () => {
    setSyncing(true)
    try {
      const model = await modelVersionsApi.sync()
      setToast(`Modèle « ${model.name} » synchronisé et activé`)
      await load()
    } catch (e) { setToast(e.message) } finally { setSyncing(false); engine.refresh() }
  }
  const removeItem = async () => {
    try {
      await modelVersionsApi.remove(remove.id)
      setItems((old) => old.filter((x) => x.id !== remove.id))
      setToast('Modèle supprimé')
    } catch (e) {
      setToast(e.status >= 500 ? 'Suppression impossible : ce modèle est probablement lié à des vérifications. Désactivez-le plutôt.' : e.message)
    }
    setRemove(null)
  }

  const latest = items.filter((x) => x.trainedAt).sort((a, b) => new Date(b.trainedAt) - new Date(a.trainedAt))[0]
  return (
    <div>
      <PageHeader crumb="Modèles" title="Modèles de détection" subtitle="Gérez les versions de modèles utilisées pour détecter les anomalies." action="Nouveau modèle" onAction={() => setModal({ item: null, form: { ...blank } })}
        extra={<>
          <EngineChip status={engine.status} />
          <button className="m6-ghost" onClick={sync} disabled={syncing || engine.status !== 'up'} title={engine.status === 'up' ? 'Enregistrer le modèle chargé par le moteur Python' : 'Le moteur Python doit être en ligne'}>
            <RefreshCw size={14} />{syncing ? 'Synchronisation…' : 'Synchroniser avec le moteur'}
          </button>
        </>} />
      <Stats items={[
        { label: 'Total des modèles', value: items.length },
        { label: 'Modèle(s) actif(s)', value: items.filter((x) => x.active).length },
        { label: 'Dernier entraînement', value: latest?.trainedAt ? new Date(latest.trainedAt).toLocaleDateString('fr-FR') : '—' },
      ]} />
      {error && <ErrorBanner error={error} retry={load} />}
      {loading ? <Loading /> : (
        <div className="m6-card-grid">
          <CreateCard label="Créer un modèle" onClick={() => setModal({ item: null, form: { ...blank } })} />
          {items.length ? items.map((item) => <ModelCard key={item.id} item={item} onToggle={() => toggle(item)} onEdit={() => setModal({ item, form: { ...blank, ...item, features: item.features ?? '' } })} onDelete={() => setRemove(item)} />) : <EmptyState text="Aucun modèle disponible." />}
        </div>
      )}
      {modal && (
        <Modal title={modal.item ? 'Modifier le modèle' : 'Créer un modèle'} onClose={() => setModal(null)} onSubmit={save}>
          <ModelForm form={modal.form} onChange={(form) => setModal((old) => ({ ...old, form }))} />
        </Modal>
      )}
      {remove && <ConfirmDialog title="Supprimer ce modèle ?" onCancel={() => setRemove(null)} onConfirm={removeItem} />}
      <Toast message={toast} onDone={() => setToast('')} />
    </div>
  )
}

function ModelForm({ form, onChange }) {
  const set = (name) => (e) => onChange({ ...form, [name]: e.target.value })
  return (
    <div className="m6-form-grid">
      <Field label="Nom" required value={form.name} onChange={set('name')} />
      <Field label="Algorithme" required value={form.algorithm} onChange={set('algorithm')} />
      <Field label="Contamination" type="number" min="0" max="1" step="0.01" value={form.contamination} onChange={set('contamination')} hint="Part d’exécutions attendues comme atypiques (0,05 = 5 %)." />
      <Field label="Seuil de score" type="number" step="0.01" value={form.thresholdScore} onChange={set('thresholdScore')} hint="Au-dessus de ce score (0 à 1), une exécution est signalée." />
      <TextareaField label="Features (séparées par des virgules)" className="m6-full" value={form.features} onChange={set('features')} />
      <p className="m6-hint m6-full">Astuce : plutôt que de saisir ces valeurs à la main, « Synchroniser avec le moteur » importe celles du modèle réellement chargé en Python.</p>
      <label className="m6-switch m6-full"><input type="checkbox" checked={Boolean(form.active)} onChange={(e) => onChange({ ...form, active: e.target.checked })} /> Modèle actif</label>
    </div>
  )
}
