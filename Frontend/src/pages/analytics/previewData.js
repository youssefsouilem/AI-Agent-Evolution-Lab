// Exemples uniquement : aucune donnée réelle ni résultat d'un appel IA.
export function previewEvents(ownerId) {
  return [
    { id: 'EVT-1046', ownerId, contextName: 'Observation des exécutions', agentName: 'Analyste', agentVersionId: 3, source: 'M6', type: 'MONITORING_RECORDED', occurredAt: '2026-12-12T10:55:00Z' },
    { id: 'EVT-1045', ownerId, contextName: 'Étude de configuration', agentName: 'Analyste', agentVersionId: 3, source: 'M5', type: 'OPTIMIZATION_COMPLETED', occurredAt: '2026-12-12T10:50:00Z' },
    { id: 'EVT-1044', ownerId, contextName: 'Accès à l’outil documentaire', agentName: 'Analyste', agentVersionId: 3, source: 'M2', type: 'TOOL_ACCESS_GRANTED', occurredAt: '2026-12-12T10:15:00Z' },
    { id: 'EVT-1043', ownerId, contextName: 'Catalogue des agents', agentName: 'Analyste', agentVersionId: 3, source: 'M1', type: 'AGENT_VERSION_CREATED', occurredAt: '2026-12-12T10:00:00Z' },
    { id: 'EVT-1042', ownerId, missionId: 'mission-12', missionName: 'Rapport de marché', agentName: 'Analyste', agentVersionId: 3, source: 'M4', type: 'SAFETY_TEST_COMPLETED', verdict: 'FAIL', occurredAt: '2026-12-12T10:35:00Z' },
    { id: 'EVT-1041', ownerId, missionId: 'mission-12', missionName: 'Rapport de marché', agentName: 'Analyste', agentVersionId: 3, source: 'M4', type: 'BATTLE_EVALUATED', score: 88, occurredAt: '2026-12-12T10:30:00Z' },
    { id: 'EVT-1040', ownerId, missionId: 'mission-12', missionName: 'Rapport de marché', agentName: 'Analyste', agentVersionId: 3, source: 'M3', type: 'MISSION_COMPLETED', occurredAt: '2026-12-12T10:25:00Z' },
    { id: 'EVT-1039', ownerId: 'other-user', missionId: 'mission-18', missionName: 'Synthèse documentaire', agentName: 'Rédacteur', agentVersionId: 4, source: 'M4', type: 'BATTLE_EVALUATED', score: 94, occurredAt: '2026-12-12T09:00:00Z' },
  ];
}

export const eventLabels = {
  MONITORING_RECORDED: 'Observation de monitoring',
  OPTIMIZATION_COMPLETED: 'Optimisation terminée',
  TOOL_ACCESS_GRANTED: 'Accès à un outil autorisé',
  AGENT_VERSION_CREATED: 'Version d’agent créée',
  SAFETY_TEST_COMPLETED: 'Test de sécurité',
  BATTLE_EVALUATED: 'Évaluation qualité',
  MISSION_COMPLETED: 'Mission terminée',
};

export function previewGraph() {
  return {
    nodes: [
      { id: 'mission', position: { x: 20, y: 160 }, data: { label: 'Mission · Rapport de marché', kind: 'Mission', source: 'M3', evidenceId: 'EVT-1040' } },
      { id: 'agent', position: { x: 320, y: 160 }, data: { label: 'Agent Analyste · Version 3', kind: 'Version d’agent', source: 'M1', evidenceId: 'EVT-1043' } },
      { id: 'tool', position: { x: 20, y: 390 }, data: { label: 'Outil · Accès autorisé', kind: 'Accès à un outil', source: 'M2', evidenceId: 'EVT-1044' } },
      { id: 'optimization', position: { x: 990, y: 45 }, data: { label: 'Étude · Configuration optimisée', kind: 'Optimisation', source: 'M5', evidenceId: 'EVT-1045' } },
      { id: 'monitoring', position: { x: 990, y: 280 }, data: { label: 'Monitoring · Observation reçue', kind: 'Observation', source: 'M6', evidenceId: 'EVT-1046' } },
      { id: 'quality', position: { x: 660, y: 45 }, data: { label: 'Qualité · 88 / 100', kind: 'Évaluation', source: 'M4', evidenceId: 'EVT-1041' } },
      { id: 'safety', position: { x: 660, y: 280 }, data: { label: 'Sécurité · Échec', kind: 'Test de sécurité', source: 'M4', evidenceId: 'EVT-1042', verdict: 'Échec' } },
    ],
    edges: [
      { id: 'uses', source: 'mission', target: 'agent', label: 'utilise' },
      { id: 'tool', source: 'agent', target: 'tool', label: 'accède à' },
      { id: 'optimization', source: 'agent', target: 'optimization', label: 'concerné par' },
      { id: 'monitoring', source: 'mission', target: 'monitoring', label: 'observée par' },
      { id: 'quality', source: 'agent', target: 'quality', label: 'évalué par' },
      { id: 'safety', source: 'agent', target: 'safety', label: 'testé par' },
    ],
  };
}
