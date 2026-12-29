// Form helpers for anomaly checks (kept out of the .jsx file so it only exports components).
export const blankCheck = {
  executionId: '', agentId: '', agentVersionId: '', durationMs: '', tokensUsed: '',
  retryCount: 0, executionStatus: 'SUCCESS', modelVersionId: '',
}

// Quick-fill scenarios to try the rules and the Isolation Forest engine.
export const PRESETS = [
  { label: 'Normal', values: { durationMs: 2400, tokensUsed: 850, retryCount: 0, executionStatus: 'SUCCESS' } },
  { label: 'Lent (12 s)', values: { durationMs: 12000, tokensUsed: 900, retryCount: 0, executionStatus: 'SUCCESS' } },
  { label: 'Combinaison inhabituelle', values: { durationMs: 9500, tokensUsed: 3500, retryCount: 2, executionStatus: 'SUCCESS' } },
  { label: 'Trop de tentatives', values: { durationMs: 2500, tokensUsed: 900, retryCount: 3, executionStatus: 'SUCCESS' } },
  { label: 'Échec', values: { durationMs: 3000, tokensUsed: 1000, retryCount: 0, executionStatus: 'FAILED' } },
]

const num = (value) => (value === '' || value == null ? null : Number(value))

export const toCheckForm = (item) => ({
  ...blankCheck,
  executionId: item.executionId ?? '',
  agentId: item.agentId ?? '',
  agentVersionId: item.agentVersionId ?? '',
  durationMs: item.durationMs ?? '',
  tokensUsed: item.tokensUsed ?? '',
  retryCount: item.retryCount ?? 0,
  executionStatus: item.executionStatus || 'SUCCESS',
  modelVersionId: item.modelVersionId ?? '',
})

// Matches the AnomalyCheckRequest record: metrics are never null, optional ids are null when empty.
export const toCheckPayload = (form) => ({
  executionId: num(form.executionId),
  agentId: num(form.agentId),
  agentVersionId: num(form.agentVersionId),
  durationMs: num(form.durationMs) ?? 0,
  tokensUsed: num(form.tokensUsed) ?? 0,
  retryCount: num(form.retryCount) ?? 0,
  executionStatus: form.executionStatus,
  modelVersionId: num(form.modelVersionId),
})
