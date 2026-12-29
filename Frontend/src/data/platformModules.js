import {
  Bot,
  ShieldCheck,
  Workflow,
  FlaskConical,
  SlidersHorizontal,
  Activity,
  ScrollText
} from 'lucide-react';

export const platformModules = [
  {
    key: 'agents',
    label: 'Agents',
    Icon: Bot,
    description: 'Agents, versions et configurations.'
  },
  {
    key: 'security',
    label: 'Sécurité MCP',
    Icon: ShieldCheck,
    description: 'Accès aux outils et règles de sécurité.'
  },
  {
    key: 'missions',
    label: 'Missions',
    Icon: Workflow,
    description: 'Création de workflows et suivi des exécutions.'
  },
  {
    key: 'benchmark',
    label: 'Benchmark & Safety',
    Icon: FlaskConical,
    description: 'Évaluation des agents et tests de sécurité.'
  },
  {
    key: 'optimization',
    label: 'Optimisation',
    Icon: SlidersHorizontal,
    description: 'Études et amélioration des configurations.'
  },
  {
    key: 'monitoring',
    label: 'Monitoring',
    Icon: Activity,
    description: 'Métriques, diagnostics et alertes.'
  },
  {
    key: 'logging',
    label: 'Journalisation',
    Icon: ScrollText,
    description: 'Événements et traces de la plateforme.'
  }
];
export const modulePath = (module, role = 'user') =>
  module.key === 'logging'
    ? role === 'admin' ? '/admin/analytics' : '/analytics'
    : module.key === 'missions'
    ? role === 'admin'
      ? '/admin'
      : '/missions/overview'
    : `/modules/${module.key}`;
