export const blankCheck = { executionId: '', agentId: '', agentVersionId: '', durationMs: 0, tokensUsed: 0, retryCount: 0, executionStatus: 'SUCCESS', modelVersionId: '' };
export const toCheckForm = item => Object.fromEntries(Object.keys(blankCheck).map(key => [key, item[key] ?? blankCheck[key]]));
export function toCheckPayload(form) {
  const payload = { executionStatus: form.executionStatus };
  for (const key of ['executionId', 'agentId', 'agentVersionId', 'durationMs', 'tokensUsed', 'retryCount', 'modelVersionId']) {
    const value = form[key];
    if ((value === '' || value == null) && ['agentVersionId', 'modelVersionId'].includes(key)) { payload[key] = null; continue; }
    if (value === '' || value == null || !Number.isSafeInteger(Number(value)) || Number(value) < (key.endsWith('Id') ? 1 : 0)) throw new Error(`Valeur invalide pour ${key}.`);
    payload[key] = Number(value);
  }
  return payload;
}
