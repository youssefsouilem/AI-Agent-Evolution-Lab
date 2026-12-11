import { useEffect, useRef, useState } from 'react'
import { AlertTriangle, ArrowRight, Bell, Check, CheckCircle2, ChevronDown, CircleHelp, Copy, Cpu, Database, Edit3, Ellipsis, Home, MinusCircle, Plus, Search, ShieldCheck, Sparkles, Trash2, X, XCircle } from 'lucide-react'
import { Link } from 'react-router-dom'
import { alertMessage, badgeClass, formatDate, reasonLabel, shortDate, statusLabel } from './constants'

export const Icon = ({ name, ...props }) => {
  const icons = { alert: AlertTriangle, bell: Bell, cpu: Cpu, database: Database, shield: ShieldCheck, sparkle: Sparkles, search: Search, home: Home, plus: Plus, edit: Edit3 }
  const Component = icons[name] || CircleHelp
  return <Component {...props} />
}

export function PageHeader({ crumb, title, subtitle, action, onAction, extra }) {
  return (
    <>
      <div className="m6-breadcrumb">Monitoring <span>/</span> {crumb}</div>
      <div className="m6-page-head">
        <div><h1>{title}</h1><p>{subtitle}</p></div>
        <div className="m6-page-actions">
          {extra}
          {action && <button className="m6-primary" onClick={onAction}><Plus size={16} />{action}</button>}
        </div>
      </div>
    </>
  )
}

export const StatCard = ({ label: name, value, caption }) => <div className="m6-stat"><span>{name}</span><strong>{value ?? '—'}</strong>{caption && <small>{caption}</small>}</div>
export const Stats = ({ items }) => <div className="m6-stats">{items.map((item) => <StatCard key={item.label} {...item} />)}</div>
export const ErrorBanner = ({ error, retry }) => <div className="m6-error"><strong>{error?.message || 'Une erreur est survenue.'}</strong><button onClick={retry}>Réessayer</button></div>
export const EmptyState = ({ text = 'Aucun résultat trouvé.' }) => <div className="m6-empty"><Database size={25} /><strong>{text}</strong></div>
export const Loading = () => <div className="m6-loading"><span /><span /><span /></div>
export const StatusBadge = ({ value }) => <span className={badgeClass(value)}>{statusLabel(value) || 'Inconnu'}</span>
export const SeverityBadge = ({ value }) => <StatusBadge value={value} />
export const SourceBadge = ({ value }) => (
  <span className={`m6-badge ${value === 'ISOLATION_FOREST' ? 'm6-badge-ai' : ''}`} title={value === 'ISOLATION_FOREST' ? 'Détecté par le moteur Isolation Forest (Python)' : 'Règle déterministe'}>
    {value === 'ISOLATION_FOREST' ? 'IA' : 'Règle'}
  </span>
)
export const SectionHeader = ({ title, count }) => <div className="m6-section-head"><h2>{title}</h2>{count !== undefined && <span>{count}</span>}</div>
export const SearchInput = ({ value, onChange, placeholder = 'Rechercher…' }) => <label className="m6-search"><Search size={16} /><input value={value} onChange={(e) => onChange(e.target.value)} placeholder={placeholder} /></label>
export const InfoBanner = () => <div className="m6-info-banner"><div className="m6-info-icon"><Sparkles size={22} /></div><div><strong>Gardez un œil sur vos agents, en temps réel.</strong><p>Consultez les anomalies détectées, traitez les alertes et gérez vos modèles de détection.</p></div><Link to="/monitoring/checks">Commencer <ArrowRight size={15} /></Link></div>
export const CreateCard = ({ label: text, onClick }) => <button className="m6-create-card" onClick={onClick}><span><Plus size={24} /></span><strong>{text}</strong><small>À partir de zéro ou avec un scénario de test</small></button>
export const ListCard = ({ children }) => <div className="m6-list-card">{children}</div>
export const Hint = ({ children }) => <p className="m6-hint">{children}</p>

const ENGINE_TEXT = {
  checking: 'Moteur IA : vérification…',
  up: 'Moteur IA en ligne',
  down: 'Moteur IA hors ligne · règles seules',
  unreachable: 'Service Monitoring injoignable',
}
const ENGINE_HELP = {
  checking: 'Vérification de la connexion au moteur…',
  up: 'Le moteur Python répond : règles et Isolation Forest sont appliquées.',
  down: 'Le service Java répond mais pas le moteur Python : seules les règles déterministes sont appliquées.',
  unreachable: 'Le service Java (port 8086) ne répond pas.',
}
export const EngineChip = ({ status }) => <span className={`m6-engine m6-engine-${status}`} role="status" title={ENGINE_HELP[status] || ENGINE_HELP.checking}><Cpu size={13} />{ENGINE_TEXT[status] || ENGINE_TEXT.checking}</span>

// Score bar (0 → 1) with the model's decision threshold marker.
export function ScoreGauge({ score, threshold }) {
  const value = Math.min(Math.max(Number(score) || 0, 0), 1)
  const limit = threshold == null || Number.isNaN(Number(threshold)) ? null : Math.min(Math.max(Number(threshold), 0), 1)
  const over = limit !== null && value > limit
  return (
    <div className="m6-gauge" role="img" aria-label={`Score ${value.toFixed(2)}${limit !== null ? `, seuil ${limit.toFixed(2)}` : ''}`}>
      <div className="m6-gauge-track">
        <div className={`m6-gauge-fill ${over ? 'over' : ''}`} style={{ width: `${value * 100}%` }} />
        {limit !== null && <span className="m6-gauge-marker" style={{ left: `${limit * 100}%` }} />}
      </div>
      <div className="m6-gauge-legend"><span>Score {value.toFixed(2)}</span>{limit !== null && <span>Seuil {limit.toFixed(2)}</span>}</div>
    </div>
  )
}

// Expandable block for secondary information (technical details, advanced options).
export const Collapsible = ({ title, children, defaultOpen = false }) => (
  <details className="m6-collapsible" open={defaultOpen}>
    <summary><span>{title}</span><ChevronDown size={15} /></summary>
    <div className="m6-collapsible-body">{children}</div>
  </details>
)

export function JsonBlock({ data }) {
  const [copied, setCopied] = useState(false)
  const text = JSON.stringify(data ?? null, null, 2)
  const copy = async () => {
    try { await navigator.clipboard.writeText(text); setCopied(true); setTimeout(() => setCopied(false), 1500) } catch { /* clipboard unavailable */ }
  }
  return (
    <div className="m6-jsonblock">
      <button type="button" className="m6-chip-button" onClick={copy}>{copied ? <Check size={12} /> : <Copy size={12} />} {copied ? 'Copié' : 'Copier'}</button>
      <pre>{text}</pre>
    </div>
  )
}

// level: 'ok' | 'warn' | 'critical' | 'neutral'
const VERDICT_ICONS = { ok: ShieldCheck, warn: AlertTriangle, critical: AlertTriangle, neutral: Cpu }
export function VerdictCard({ level = 'neutral', title, subtitle, badges, children }) {
  const VerdictIcon = VERDICT_ICONS[level] || Cpu
  return (
    <div className={`m6-verdict m6-verdict-${level}`}>
      <div className="m6-verdict-icon"><VerdictIcon size={24} /></div>
      <div className="m6-verdict-body">
        <div className="m6-verdict-head"><h3>{title}</h3>{badges && <div className="m6-verdict-badges">{badges}</div>}</div>
        {subtitle && <p>{subtitle}</p>}
        {children}
      </div>
    </div>
  )
}

// steps: [{ state: 'pass' | 'fail' | 'skip', label, detail }]
const STEP_ICONS = { pass: CheckCircle2, fail: XCircle, skip: MinusCircle }
export const DecisionSteps = ({ steps }) => (
  <ol className="m6-steps">
    {steps.map((step) => {
      const StepIcon = STEP_ICONS[step.state] || MinusCircle
      return <li key={step.label} className={`m6-step m6-step-${step.state}`}><StepIcon size={18} /><div><strong>{step.label}</strong><small>{step.detail}</small></div></li>
    })}
  </ol>
)

export function Toast({ message, onDone, duration = 3500 }) {
  const done = useRef(onDone)
  useEffect(() => { done.current = onDone })
  useEffect(() => {
    if (!message) return undefined
    const timer = setTimeout(() => done.current?.(), duration)
    return () => clearTimeout(timer)
  }, [message, duration])
  return message ? <div className="m6-toast" role="status">{message}</div> : null
}

export const ConfirmDialog = ({ title, onCancel, onConfirm, confirmLabel = 'Supprimer' }) => <div className="m6-modal-backdrop"><div className="m6-dialog"><button className="m6-icon-button m6-dialog-close" onClick={onCancel} aria-label="Fermer"><X size={17} /></button><h2>{title}</h2><p>Cette action est irréversible.</p><div className="m6-modal-actions"><button className="m6-ghost" onClick={onCancel}>Annuler</button><button className="m6-danger" onClick={onConfirm}>{confirmLabel}</button></div></div></div>

export function Modal({ title, children, onClose, onSubmit, submitLabel = 'Enregistrer' }) {
  useEffect(() => { const handler = (e) => e.key === 'Escape' && onClose(); window.addEventListener('keydown', handler); return () => window.removeEventListener('keydown', handler) }, [onClose])
  return <div className="m6-modal-backdrop"><div className="m6-modal"><div className="m6-modal-title"><h2>{title}</h2><button className="m6-icon-button" onClick={onClose} aria-label="Fermer"><X size={18} /></button></div><form onSubmit={(e) => { e.preventDefault(); onSubmit() }}>{children}<div className="m6-modal-actions"><button type="button" className="m6-ghost" onClick={onClose}>Annuler</button><button className="m6-primary" type="submit">{submitLabel}</button></div></form></div></div>
}

// `hint` explains the field in plain words; `error` replaces it with a validation message.
const FieldNote = ({ hint, error }) => error ? <small className="m6-field-error" role="alert">{error}</small> : hint ? <small className="m6-field-hint">{hint}</small> : null
export const Field = ({ label: text, hint, error, ...props }) => <label className={`m6-field ${error ? 'has-error' : ''}`}><span>{text}</span><input aria-invalid={error ? true : undefined} {...props} /><FieldNote hint={hint} error={error} /></label>
export const SelectField = ({ label: text, hint, error, children, ...props }) => <label className={`m6-field ${error ? 'has-error' : ''}`}><span>{text}</span><select aria-invalid={error ? true : undefined} {...props}>{children}</select><FieldNote hint={hint} error={error} /></label>
export const TextareaField = ({ label: text, className = '', ...props }) => <label className={`m6-field ${className}`}><span>{text}</span><textarea {...props} /></label>

export const CheckCard = ({ item, onEdit, onDelete }) => (
  <div className="m6-entity-card">
    <div className="m6-card-top">
      <div className={`m6-card-icon ${item.anomalyDetected ? 'm6-icon-red' : ''}`}><Icon name={item.anomalyDetected ? 'alert' : 'shield'} size={19} /></div>
      <button className="m6-icon-button" aria-label="Modifier" onClick={onEdit}><Ellipsis size={19} /></button>
    </div>
    <div className="m6-card-title">
      <strong>Agent #{item.agentId} · Exécution #{item.executionId}</strong>
      <div><SeverityBadge value={item.severity} />{item.blocking && <span className="m6-badge m6-badge-dark">Bloquant</span>}<SourceBadge value={item.source} /></div>
    </div>
    <p>{reasonLabel(item.reason)}</p>
    <div className="m6-card-meta"><span>Score {Number(item.anomalyScore || 0).toFixed(2)} · {statusLabel(item.executionStatus)}</span><span>{shortDate(item.checkedAt)}</span></div>
    <div className="m6-card-footer"><span className={item.anomalyDetected ? 'm6-dot m6-dot-red' : 'm6-dot'} />{item.anomalyDetected ? 'Anomalie' : 'Normal'}<Link to={`/monitoring/checks/${item.id}`}>Ouvrir <ArrowRight size={14} /></Link></div>
    <button className="m6-card-delete" onClick={onDelete} aria-label="Supprimer"><Trash2 size={14} /></button>
  </div>
)

// Action buttons are only rendered when their handler is provided (read-only rows on the dashboard).
export const AlertRow = ({ item, onAcknowledge, onResolve, onEdit, onDelete }) => {
  const status = String(item.status).toUpperCase()
  return (
    <div className="m6-list-row">
      <div className="m6-card-icon m6-icon-red"><Bell size={18} /></div>
      <div className="m6-row-content">
        <strong>{alertMessage(item.message)}</strong>
        <small>
          Créée le {formatDate(item.createdAt)} · Vérification {item.anomalyCheckId ? <Link to={`/monitoring/checks/${item.anomalyCheckId}`}>#{item.anomalyCheckId}</Link> : '—'}
          {item.acknowledgedAt && ` · Acquittée le ${formatDate(item.acknowledgedAt)}`}
          {item.resolvedAt && ` · Résolue le ${formatDate(item.resolvedAt)}`}
        </small>
      </div>
      <SeverityBadge value={item.severity} />
      <StatusBadge value={item.status} />
      <div className="m6-row-actions">
        {onAcknowledge && status === 'OPEN' && <button className="m6-small-action" onClick={onAcknowledge}>Acquitter</button>}
        {onResolve && status !== 'RESOLVED' && <button className="m6-small-action" onClick={onResolve}>Résoudre</button>}
        {onEdit && <button className="m6-icon-button" onClick={onEdit} aria-label="Modifier"><Edit3 size={15} /></button>}
        {onDelete && <button className="m6-icon-button" onClick={onDelete} aria-label="Supprimer"><Trash2 size={15} /></button>}
      </div>
    </div>
  )
}

export const ModelCard = ({ item, onToggle, onEdit, onDelete }) => (
  <div className="m6-entity-card">
    <div className="m6-card-top">
      <div className="m6-card-icon"><Cpu size={19} /></div>
      <button className="m6-icon-button" onClick={onEdit} aria-label="Modifier"><Ellipsis size={19} /></button>
    </div>
    <strong className="m6-model-name">{item.name}</strong>
    <p>{item.algorithm}</p>
    <div className="m6-chips">{String(item.features || '').split(',').filter(Boolean).map((feature) => <span key={feature}>{feature.trim()}</span>)}</div>
    <div className="m6-card-meta"><span>contamination {item.contamination ?? '—'} · seuil {item.thresholdScore ?? '—'}</span><span>{shortDate(item.trainedAt)}</span></div>
    <div className="m6-card-footer"><span className={`m6-dot ${item.active ? 'm6-dot-green' : 'm6-dot-gray'}`} />{item.active ? 'Actif' : 'Inactif'}<button className="m6-link-button" onClick={onToggle}>{item.active ? 'Désactiver' : 'Activer'} <ArrowRight size={14} /></button></div>
    <button className="m6-card-delete" onClick={onDelete} aria-label="Supprimer"><Trash2 size={14} /></button>
  </div>
)
