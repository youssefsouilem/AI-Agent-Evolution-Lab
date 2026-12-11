import { Bot, BrainCircuit, GitBranch, Flag, Play } from 'lucide-react';
import { useOrchestrationSettings } from '../../hooks/useOrchestrationSettings';

export default function NodePalette({ onAdd, allowStart = true }) {
  const settings = useOrchestrationSettings();
  const blocks = [
    ['agentNode', 'Agent', Bot, 'Choisir un agent du catalogue M1'],
    ['llmNode', 'LLM', BrainCircuit, 'Choisir un modèle via une version active M1'],
    ['startNode', 'Début', Play, 'Consigne et données initiales'],
    ['conditionNode', 'Condition If / Else', GitBranch, 'Brancher selon le résultat JSON'],
    ['endNode', 'Sortie finale', Flag, 'Définir le format de la réponse']
  ].filter(([type]) => allowStart || type !== 'startNode');
  return (
    <div className="m3-node-palette">
      <p className="muted">AJOUTER UN BLOC</p>
      {blocks.map(([type, label, Icon, help]) => (
        <button key={type} type="button" disabled={type === 'conditionNode' && !settings.allowConditions}
          onClick={() => onAdd(type)} title={help}>
          <Icon size={18} /><span><strong>{label}</strong><small>{help}</small></span>
        </button>
      ))}
      <small>Les résultats des agents précédents sont transmis aux suivants. Les limites administrateur restent appliquées.</small>
    </div>
  );
}
