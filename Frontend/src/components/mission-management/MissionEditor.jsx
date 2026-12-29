import { saveWorkflow, proposeAutomaticWorkflow, applyAutomaticWorkflow } from '../../api/missionApi';
import {
  fromWorkflowResponse,
  toWorkflowRequest,
  assertWorkflowDocument,
  workflowDocument
} from '../../utils/workflowApi';
import WorkflowCodeEditor from './WorkflowCodeEditor';

import { useEffect, useRef, useState } from 'react';

import { useNavigate, useParams } from 'react-router-dom';

import {
  ArrowLeft,
  Check,
  Download,
  FileUp,
  Play,
  Redo2,
  PanelRightClose,
  PanelRightOpen,
  Save,
  Undo2,
  Workflow,
  Sparkles
} from 'lucide-react';

import { useMissions } from '../../context/MissionContext';

import { useAgentCatalog } from '../../context/AgentCatalogContext';
import { getAgents } from '../../services/missionAgentApi';

import AgentSelector from './AgentSelector';
import WorkflowCanvas from './WorkflowCanvas';
import StepInspector from './StepInspector';

import {
  demoGenerateWorkflow,
  resolveAgentRole,
  downloadJson,
  makeNode,
  uuid
} from '../../utils/workflow';

import {
  validateWorkflow,
  validateOrchestration
} from '../../utils/validation';

import { useWorkflowHistory } from '../../hooks/useWorkflowHistory';

import ConfirmDialog from '../common/ConfirmDialog';
import RenameMissionDialog from './RenameMissionDialog';
import Modal from '../common/Modal';
import { useAuth } from '../common/AuthContext';

import {
  loadSettings,
  readSettings,
  validateAttemptLimits
} from '../../services/missionApi';

export default function MissionEditor({ mode }) {
  const { refreshProfile } = useAuth();
  const {
    agents: mockAgents,
    loading: agentsLoading,
    error: agentsError,
    retry: refreshCatalogue
  } = useAgentCatalog();
  const { id } = useParams();

  const navigate = useNavigate();
  const generationLock = useRef(false);
  const [generating, setGenerating] = useState(false);
  const [applying, setApplying] = useState(false);
  const applyLock = useRef(false);

  const { missions, executions, duplicateMission, updateMission, loading } = useMissions();
  const [copying, setCopying] = useState(false);

  const mission = missions.find((m) => String(m.id) === String(id));

  const { graph, commit, undo, redo, replace, canUndo, canRedo } =
    useWorkflowHistory(mission?.nodes || [], mission?.edges || []);

  const { nodes, edges } = graph;
  const liveGraph = useRef(graph);
  liveGraph.current = graph;

  const [selectedId, setSelectedId] = useState(null);

  const [saved, setSaved] = useState(true);
  const [saving, setSaving] = useState(false);
  const saveLock = useRef(false);
  const [view, setView] = useState('canvas');
  const chatInput = useRef(null);
  const [canvasCollapsed, setCanvasCollapsed] = useState(false);
  const [revealedCount, setRevealedCount] = useState(null);
  const revealing = revealedCount !== null;
  useEffect(() => {
    if (revealedCount === null) return;
    if (revealedCount >= nodes.length || window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      setRevealedCount(null);
      return;
    }
    const timer = setTimeout(() => setRevealedCount(count => count === null ? null : count + 1), 450);
    return () => clearTimeout(timer);
  }, [revealedCount, nodes.length]);
  const savedGraph = useRef(
    JSON.stringify(workflowDocument(graph.nodes, graph.edges))
  );
  const dirty =
    JSON.stringify(workflowDocument(graph.nodes, graph.edges)) !==
    savedGraph.current;

  const [messages, setMessages] = useState(mission?.chatHistory || []);
  const [chatMissionId, setChatMissionId] = useState(null);
  const savedChat = useRef('');

  const [draft, setDraft] = useState('');
  const [desiredAgents, setDesiredAgents] = useState('');

  const [pending, setPending] = useState(null);


  const [issues, setIssues] = useState([]);

  const [tab, setTab] = useState('canvas');

  const [confirm, setConfirm] = useState(null);

  const [renameOpen, setRenameOpen] = useState(false);

  const [errorMessage, setErrorMessage] = useState('');

  const upload = useRef(null);

  const initializedMission = useRef(null);

  // Initialiser le canvas lorsqu'une mission est chargée

  useEffect(() => {
    if (!mission || !mission.workflowLoaded) {
      return;
    }

    if (initializedMission.current === String(mission.id)) {
      return;
    }

    initializedMission.current = String(mission.id);

    replace({
      nodes: mission.nodes || [],
      edges: mission.edges || []
    });

    savedGraph.current = mission.workflowNeedsSave
      ? ''
      : JSON.stringify(
          workflowDocument(mission.nodes || [], mission.edges || [])
        );
    setRevealedCount(null);

    setMessages(mission.chatHistory || []);
    setChatMissionId(String(mission.id));
    savedChat.current = JSON.stringify(mission.chatHistory || []);

    setSelectedId(null);

    setIssues([]);
  }, [mission, replace]);

  useEffect(() => {
    if (chatMissionId !== String(id)) return;
    const serialized = JSON.stringify(messages);
    if (serialized === savedChat.current) return;
    savedChat.current = serialized;
    updateMission(id, { chatHistory: messages }).catch(() => { savedChat.current = ''; });
  }, [messages, chatMissionId, id, updateMission]);

  useEffect(() => {
    const warn = (event) => {
      if (dirty) {
        event.preventDefault();
        event.returnValue = '';
      }
    };
    window.addEventListener('beforeunload', warn);
    return () => window.removeEventListener('beforeunload', warn);
  }, [dirty]);

  // Modifier les noeuds

  const setNodes = (updater) => {
    commit((g) => ({
      ...g,
      nodes: typeof updater === 'function' ? updater(g.nodes) : updater
    }));

    setSaved(false);
  };

  // Modifier les connexions

  const setEdges = (updater) => {
    commit((g) => ({
      ...g,
      edges: typeof updater === 'function' ? updater(g.edges) : updater
    }));

    setSaved(false);
  };

  // Selectionner un noeud

  const selectNode = (nodeId) => {
    setSelectedId(nodeId);
  };

  // Ajouter un agent

  const addAgent = (agentId) => {
    const node = {
      ...makeNode(
        agentId,
        nodes.length,
        {
          x: 95 + nodes.length * 260,
          y: 150 + (nodes.length % 3) * 75
        },
        mockAgents,
        { allowDraft: true }
      ),

      id: `node-${uuid()}`
    };

    setNodes((previous) => [...previous, node]);

    setSelectedId(node.id);
  };

  // Ajouter un noeud logique

  const addLogic = (type, afterId = null) => {
    if (nodes.length >= readSettings().maxSteps) {
      setErrorMessage(`Limite administrateur : ${readSettings().maxSteps} blocs maximum.`);
      return;
    }
    const nodeId = `node-${uuid()}`;
    const source = nodes.find(node => node.id === afterId);
    const agentBlock = type === 'agentNode' || type === 'llmNode';
    const labels = { agentNode: 'Agent', llmNode: 'LLM', startNode: 'Début', endNode: 'Sortie finale', conditionNode: 'Condition If / Else' };
    const node = {
      id: nodeId,
      type: agentBlock ? 'agentNode' : type,
      position: source ? { x: source.position.x + 340, y: source.position.y } : {
        x: 120 + (nodes.length % 3) * 340, y: 130 + Math.floor(nodes.length / 3) * 200
      },
      data: {
        label: `${labels[type]}${agentBlock ? ' ' + (nodes.filter(n => n.type === 'agentNode').length + 1) : ''}`,
        order: nodes.length + 1, role: type === 'llmNode' ? 'LLM' : '',
        agentId: '', agentVersionId: '', instruction: '', inputMapping: '', expectedOutput: '',
        ...(type === 'conditionNode' ? { variable: 'score', operator: '>=', expected: 0.8, sampleValue: 0.85 } : {})
      }
    };
    commit(g => ({
      nodes: [...g.nodes, node],
      edges: afterId ? [
        ...g.edges.map(edge => edge.source === afterId ? { ...edge, source: nodeId } : edge),
        { id: uuid(), source: afterId, target: nodeId, animated: true }
      ] : g.edges
    }));
    setSelectedId(nodeId);
  };

  // Modifier une etape

  const updateStep = (nodeId, patch) => {
    setNodes((previous) =>
      previous.map((node) =>
        node.id === nodeId
          ? {
              ...node,
              data: {
                ...node.data,
                ...patch
              }
            }
          : node
      )
    );
  };

  // Supprimer une etape

  const removeStep = (nodeId) => {
    commit((g) => ({
      nodes: g.nodes.filter((node) => node.id !== nodeId),

      edges: g.edges.filter(
        (edge) => edge.source !== nodeId && edge.target !== nodeId
      )
    }));

    setSelectedId(null);

    setSaved(false);
  };

  // Dupliquer une etape

  const duplicateStep = (nodeId) => {
    const old = nodes.find((node) => node.id === nodeId);

    if (!old) {
      return;
    }

    const node = {
      ...structuredClone(old),

      id: `node-${uuid()}`,

      position: {
        x: old.position.x + 75,
        y: old.position.y + 110
      },

      data: {
        ...old.data,
        label: `${old.data.label} (copie)`
      }
    };

    setNodes((previous) => [...previous, node]);

    setSelectedId(node.id);
  };

  // Enregistrer le workflow local

  const save = async () => {
    setSaved(false);
    setErrorMessage('');
    if (saveLock.current) return false;
    saveLock.current = true;
    setSaving(true);
    try {
      const settings = await loadSettings();
      const attemptIssues = validateOrchestration(nodes, edges, settings);
      if (attemptIssues.length) {
        setIssues(attemptIssues);
        setTab('canvas');
        return false;
      }
      const workflow = toWorkflowRequest(nodes, edges, settings);

      const persisted = await saveWorkflow(id, workflow);
      const confirmed = fromWorkflowResponse(persisted, {
        chatHistory: messages
      });

      const versions = [
        ...(mission.versions || []),
        {
          id: uuid(),
          date: new Date().toISOString(),
          nodes: structuredClone(confirmed.nodes),
          edges: structuredClone(confirmed.edges)
        }
      ].slice(-12);

      await updateMission(id, {
        nodes: confirmed.nodes,
        edges: confirmed.edges,
        versions,
        chatHistory: messages,
        // Le serveur vient de valider ce workflow pour cet objectif : sans cela, Run reste bloqué jusqu'au rechargement
        workflowObjective: mission.description,
        workflowNeedsSave: false,
        workflowNotice: ''
      });

      replace({ nodes: confirmed.nodes, edges: confirmed.edges });
      setSelectedId(null);
      savedGraph.current = JSON.stringify(
        workflowDocument(confirmed.nodes, confirmed.edges)
      );
      setSaved(true);

      return true;
    } catch (error) {
      console.error('Erreur sauvegarde workflow :', error);

      setErrorMessage(`Impossible d'enregistrer : ${error.message}`);

      return false;
    } finally {
      saveLock.current = false;
      setSaving(false);
    }
  };

  // Préparer le workflow enregistré pour une exécution serveur

  const run = async () => {
    let settings;
    let currentCatalogue;
    try {
      [settings, currentCatalogue] = await Promise.all([loadSettings(), getAgents()]);
    } catch (error) {
      setErrorMessage(
        `Impossible de vérifier les paramètres : ${error.message}`
      );
      return;
    }

    const errors = [
      ...validateWorkflow(nodes, edges, currentCatalogue, { server: true }),
      ...validateOrchestration(nodes, edges, settings)
    ];

    setIssues(errors);

    if (errors.length > 0) {
      setTab('canvas');

      return;
    }

    const success = !dirty || (await save());

    if (success) {
      navigate(`/executions/${id}`);
    }
  };

  // Envoyer une commande au simulateur

  const request = async (text) => {
    if (generationLock.current) return;
    if (agentsLoading || agentsError) {
      setErrorMessage(agentsError || 'Chargement du catalogue…');
      return;
    }
    setErrorMessage('');
    try {
      const trimmed = text.trim();

      if (!trimmed) {
        return;
      }

      setDraft('');


      setMessages((previous) => [
        ...previous,
        {
          role: 'user',
          text: trimmed
        }
      ]);

      if (mode !== 'manual') {
        setCanvasCollapsed(false);
        generationLock.current = true;
        setGenerating(true);
        try {
          const canvas = toWorkflowRequest(nodes, edges, readSettings());
          const fingerprint = JSON.stringify(workflowDocument(nodes, edges));
          const history = messages.filter(turn => ['user', 'assistant'].includes(turn.role) && turn.text?.trim())
            .slice(-12).map(turn => ({role: turn.role, content: turn.text.slice(0,4000)}));
          const instruction = desiredAgents ? `${trimmed}\n\nNombre d'agents souhaité : ${desiredAgents}. Utilise exactement ce nombre de rôles distincts et utiles pour ce workflow.` : trimmed;
          const proposal = await proposeAutomaticWorkflow(id, instruction, canvas, history);
          if (proposal.requiresClarification) {
            setMessages(previous => [...previous, {role: 'assistant', text: proposal.reply}]);
            return;
          }
          const count = proposal.plan.newAgents.length;
          const change = {
            kind: 'automaticProposal', payload: proposal,
            canvasFingerprint: fingerprint,
            label: count ? `Créer ${count} agent(s) dans M1 et appliquer les ${proposal.plan.steps.length} étapes proposées`
              : `Réutiliser les agents existants et appliquer les ${proposal.plan.steps.length} étapes proposées`
          };
          try { await applyAutomaticProposal(change); }
          catch (error) { setPending(change); throw error; }
        } finally {
          generationLock.current = false;
          setGenerating(false);
        }
        return;
      }
      let change = null;

      const low = trimmed.toLowerCase();

      if (!nodes.length) {
        change = {
          kind: 'generate',

          label:
            'Proposer un workflow séquentiel de démonstration à partir de mots-clés (sans IA)',

          payload: demoGenerateWorkflow(trimmed, mockAgents)
        };
      } else if (/ajout|ins[eè]re|cr[eé]e/.test(low)) {
        const agentId = /v[eé]rifi|contr[oô]le|qualit[eé]/.test(low)
          ? 'reviewer'
          : /rapport|r[eé]dig|conclus/.test(low)
            ? 'writer'
            : /recherch/.test(low)
              ? 'research'
              : null;

        if (agentId) {
          const agent = resolveAgentRole(agentId, mockAgents);

          change = {
            kind: 'add',

            label: `Ajouter une étape « ${agent?.name || agentId} »`,

            agentId: agent.id
          };
        }
      } else if (/supprim|retir/.test(low) && /recherch/.test(low)) {
        const target = nodes.find((node) =>
          /recherch/i.test(node.data?.role || '')
        );

        if (target) {
          change = {
            kind: 'remove',

            label: `Supprimer l'étape « ${target.data.label} » et ses connexions`,

            nodeId: target.id
          };
        }
      }

      setPending(change);

      if (!change) {
        setMessages((previous) => [
          ...previous,

          {
            role: 'assistant',
            text: 'Commande non reconnue par la simulation. Exemples : « Ajoute un agent vérificateur », « Supprime l’étape de recherche », « Ajoute un rapport final ». Aucune IA réelle n’est connectée.'
          }
        ]);
      }
    } catch (error) {
      setDraft(text);
      setMessages((previous) => [
        ...previous,
        { role: 'assistant', text: error.message }
      ]);
      if (mode === 'manual') setErrorMessage(error.message);
    }
  };

  // Appliquer une proposition simulee

  const applyLocalPending = () => {
    if (!pending) {
      return;
    }

    if (pending.kind === 'generate') {
      commit(pending.payload);
    } else if (pending.kind === 'add') {
      const node = {
        ...makeNode(
          pending.agentId,
          nodes.length,
          {
            x: 120 + nodes.length * 290,
            y: 155
          },
          mockAgents
        ),

        id: `node-${uuid()}`
      };

      commit((g) => ({
        ...g,

        nodes: [...g.nodes, node],

        edges: g.nodes.length
          ? [
              ...g.edges,
              {
                id: uuid(),
                source: g.nodes[g.nodes.length - 1].id,
                target: node.id
              }
            ]
          : g.edges
      }));
    } else if (pending.kind === 'remove') {
      removeStep(pending.nodeId);
    }

    setMessages((previous) => [
      ...previous,

      {
        role: 'assistant',
        text: `Modification confirmée : ${pending.label}. Vérifiez le canvas avant toute exécution.`
      }
    ]);

    setPending(null);

    setSaved(false);
  };

  const applyAutomaticProposal = async (change) => {
    if (applyLock.current) return;
    if (change.canvasFingerprint !== JSON.stringify(workflowDocument(liveGraph.current.nodes, liveGraph.current.edges))) {
      throw new Error('Le canvas a changé pendant la génération. Renvoyez votre demande pour conserver vos modifications.');
    }
    applyLock.current = true; setApplying(true);
    try {
      const response = await applyAutomaticWorkflow(id, change.payload.proposalId);
      const confirmed = fromWorkflowResponse(response, { chatHistory: messages });
      await updateMission(id, { ...confirmed, description: change.payload.plan.missionObjective || mission.description, workflowNeedsSave: false });
      setRevealedCount(0);
      replace({ nodes: confirmed.nodes, edges: confirmed.edges });
      savedGraph.current = JSON.stringify(workflowDocument(confirmed.nodes, confirmed.edges));
      setSelectedId(null); setSaved(true); refreshCatalogue();
      await refreshProfile();
      setIssues([]);
      const roles = change.payload.plan.steps.map(step => step.name).join(' → ');
      const createdCount = change.payload.plan.newAgents.length;
      const reusedCount = change.payload.plan.steps.filter(step => !step.agentKey).length;
      setMessages(previous => [...previous, { role: 'assistant', text: `Votre workflow est prêt : ${roles}. ${createdCount} nouvel${createdCount > 1 ? 's' : ''} agent${createdCount > 1 ? 's' : ''} créé${createdCount > 1 ? 's' : ''} dans M1${reusedCount ? ` et ${reusedCount} étape(s) utilisant des agents existants` : ''}. Le quota est actualisé et le workflow est enregistré. Vous pouvez lancer Run.` }]);
      setPending(null);
    } finally { applyLock.current = false; setApplying(false); }
  };
  const applyPending = async () => {
    if (!pending || applyLock.current) return;
    if (pending.kind !== 'automaticProposal') return applyLocalPending();
    try { await applyAutomaticProposal(pending); }
    catch (error) { setMessages(previous => [...previous, {role: 'assistant', text: error.message}]); }
  };

  // Importer un workflow JSON

  const importJson = async (event) => {
    const file = event.target.files?.[0];

    event.target.value = '';

    if (!file) {
      return;
    }

    try {
      const obj = JSON.parse(await file.text());

      assertWorkflowDocument(obj);

      setConfirm({
        title: 'Importer un workflow ?',

        message: 'Le canvas actuel sera remplacé par le contenu JSON validé.',

        action: () => {
          commit({
            nodes: obj.nodes,
            edges: obj.edges
          });

          setSaved(false);

          setSelectedId(null);

          setIssues([]);
        }
      });
    } catch (error) {
      setErrorMessage(`Import refusé : ${error.message}`);
    }
  };

  // Restaurer une version

  const restore = (version) => {
    setConfirm({
      title: 'Restaurer cette version ?',

      message: 'Le canvas actuel sera remplacé par cette version locale.',

      action: () => {
        commit({
          nodes: version.nodes,
          edges: version.edges
        });

        setSaved(false);

        setIssues([]);
      }
    });
  };

  // Affichage pendant chargement

  if (loading) {
    return (
      <div className="page">
        <h2>Chargement de la mission...</h2>
      </div>
    );
  }

  if (mission?.workflowError)
    return (
      <div className="page">
        <h2>Workflow indisponible</h2>
        <p role="alert">{mission.workflowError}</p>
        <button
          className="btn btn-outline"
          onClick={() => window.location.reload()}
        >
          Réessayer
        </button>
      </div>
    );

  // Mission inexistante

  if (!mission) {
    return (
      <div className="page">
        <h2>Mission introuvable</h2>

        <button
          className="btn btn-primary"
          onClick={() => navigate('/missions')}
        >
          Retour
        </button>
      </div>
    );
  }

  // Editeur visuel

  const visibleNodes = revealing ? nodes.slice(0, revealedCount) : nodes;
  const visibleIds = new Set(visibleNodes.map(node => node.id));
  const editor = (
    <div
      className={`studio-layout m3-editor-layout ${
        mode === 'automatic' ? 'm3-editor-automatic' : ''
      }`}
    >
      {mode === 'manual' && (
        <AgentSelector onAdd={addAgent} onAddLogic={addLogic} />
      )}

      <WorkflowCanvas
        nodes={visibleNodes}
        edges={revealing ? edges.filter(edge => visibleIds.has(edge.source) && visibleIds.has(edge.target)) : edges}
        setNodes={setNodes}
        setEdges={setEdges}
        onSelectNode={selectNode}
        onAddNode={addLogic}
        onReset={() => {
          setConfirm({
            title: 'Réinitialiser le canvas ?',

            message:
              'Les étapes et connexions seront retirées de votre éditeur. Pensez à enregistrer si nécessaire.',

            action: () => {
              commit({
                nodes: [],
                edges: []
              });

              setSelectedId(null);

              setSaved(false);
            }
          });
        }}
      />

      {selectedId && (
        <aside className="settings-panel">
          <StepInspector
            selectedNode={nodes.find((node) => node.id === selectedId)}
            onUpdate={updateStep}
            onRemove={removeStep}
            onDuplicate={duplicateStep}
            onClose={() => setSelectedId(null)}
          />
        </aside>
      )}
    </div>
  );

  return (
    <div className="studio-page">
      <div className="studio-header">
        <div className="studio-title">
          <button className="icon-button" onClick={() => navigate('/missions')}>
            <ArrowLeft size={19} />
          </button>

          <span className="studio-icon">
            {mode === 'manual' ? (
              <Workflow size={19} />
            ) : (
              <Sparkles size={19} />
            )}
          </span>

          <div>
            <div className="studio-breadcrumb">
              Mission Studio /
              {mode === 'manual'
                ? ' Flux de travail'
                : ' Automatique IA'}
            </div>

            <strong>{mission.name}</strong>
          </div>
        </div>

        <div className="studio-actions">
          <button
            className="btn btn-outline"
            title="Renommer"
            onClick={() => setRenameOpen(true)}
          >
            Renommer
          </button>

          <button
            className="btn btn-outline"
            onClick={undo}
            disabled={!canUndo || saving}
          >
            <Undo2 size={16} />
            Annuler
          </button>

          <button
            className="btn btn-outline"
            onClick={redo}
            disabled={!canRedo || saving}
          >
            <Redo2 size={16} />
            Rétablir
          </button>

          <button
            className="btn btn-outline"
            onClick={() => upload.current?.click()}
          >
            <FileUp size={16} />
            Importer
          </button>

          <input
            ref={upload}
            type="file"
            accept="application/json,.json"
            hidden
            onChange={importJson}
          />

          <button
            className="btn btn-outline"
            onClick={() => {
              downloadJson(`${mission.name.replaceAll(' ', '-')}.json`, {
                name: mission.name,
                mode,
                nodes,
                edges
              });
            }}
          >
            <Download size={16} />
            JSON
          </button>

          <button className="btn btn-outline" onClick={save} disabled={saving}>
            {!dirty ? <Check size={16} /> : <Save size={16} />}
            {saving
              ? 'Enregistrement…'
              : dirty
                ? 'Enregistrer les modifications'
                : 'Enregistrer'}
          </button>

          <button className="btn btn-primary" onClick={run} disabled={saving || generating || applying || revealing}>
            <Play size={16} />
            Run
          </button>
        </div>
      </div>

      <div className="studio-tabs">
        {mode === 'automatic' && <button
          className={tab === 'canvas' ? 'tab-active' : ''}
          onClick={() => { setTab('canvas'); setView('canvas'); chatInput.current?.focus(); }}
        >Studio Chat</button>}
        <button
          className={tab === 'canvas' ? 'tab-active' : ''}
          onClick={() => { setTab('canvas'); }}
        >
          Canvas
        </button>

        <button onClick={run} disabled={generating || applying || revealing}>Run</button>

        <button
          className={tab === 'versions' ? 'tab-active' : ''}
          onClick={() => setTab('versions')}
        >
          Versions ({(mission.versions || []).length})
        </button>
      </div>

      {executions.some(run => String(run.missionId) === String(id)) && (
        <div className="m3-storage-notice" role="status">
          <p>Cette mission a déjà été exécutée. Dupliquez-la pour modifier ses étapes tout en conservant son historique.</p>
          <button className="btn btn-outline" disabled={copying} onClick={async () => {
            if (copying) return;
            setCopying(true);
            try {
              const copy = await duplicateMission(mission);
              navigate(`/studio/${copy.id}`);
            } catch (error) { setErrorMessage('Impossible de dupliquer cette mission. Réessayez.'); }
            finally { setCopying(false); }
          }}>{copying ? 'Duplication…' : 'Dupliquer pour modifier'}</button>
        </div>
      )}
      <p className="muted m3-storage-notice">
        Workflow et configuration des étapes enregistrés sur le serveur. Les
        versions et le chat restent dans ce navigateur.
      </p>
      {mission.workflowNotice && (
        <p role="status" className="m3-storage-notice">
          {mission.workflowNotice}
        </p>
      )}
      {tab === 'canvas' && (
        <div className="studio-tabs" aria-label="Vue du workflow">
          {['canvas', 'code', 'split'].map((option) => (
            <button
              key={option}
              className={view === option ? 'tab-active' : ''}
              onClick={() => setView(option)}
            >
              {option === 'canvas'
                ? 'Canvas'
                : option === 'code'
                  ? 'Code JSON'
                  : 'Canvas + Code'}
            </button>
          ))}
        </div>
      )}
      {issues.length > 0 && (
        <div className="m3-errors">
          <strong>Validation impossible : {issues.length} problème(s)</strong>

          {issues.map((issue, index) => (
            <button
              key={index}
              onClick={() => {
                setTab('canvas');

                setSelectedId(issue.nodeId);
              }}
            >
              {issue.message}
            </button>
          ))}
        </div>
      )}

      {tab === 'versions' ? (
        <div className="page">
          <h2>Versions enregistrées localement</h2>

          {(mission.versions || [])
            .slice()
            .reverse()
            .map((version) => (
              <div className="m3-list-row" key={version.id}>
                <span>
                  {new Date(version.date).toLocaleString('fr-FR')}
                  {' · '}
                  {version.nodes.length} étapes
                </span>

                <button
                  className="btn btn-outline"
                  onClick={() => restore(version)}
                >
                  Restaurer
                </button>
              </div>
            ))}

          {!(mission.versions || []).length && (
            <p className="muted">
              Enregistrez votre mission pour créer une version locale.
            </p>
          )}
        </div>
      ) : view !== 'canvas' ? (
        <div className={view === 'split' ? 'm3-code-split' : 'm3-code-only'}>
          {view === 'split' && editor}
          <WorkflowCodeEditor
            nodes={nodes}
            edges={edges}
            onApply={(next) => {
              commit(next);
              setSaved(false);
              setSelectedId(null);
              setIssues([]);
            }}
          />
        </div>
      ) : mode === 'manual' ? (
        editor
      ) : (
        <div className={`m3-automatic-split m3-automatic-live ${canvasCollapsed ? 'm3-chat-expanded' : ''}`}>
          <section className="m3-studio-chat" aria-label="Discussion de création de mission">
            <div className="m3-studio-chat-header">
              <div className="m3-chat-heading-row">
                <strong>Studio Chat</strong>
                <button type="button" className="icon-button" title={canvasCollapsed ? 'Afficher le workflow' : 'Replier le workflow'} aria-label={canvasCollapsed ? 'Afficher le workflow' : 'Replier le workflow'} aria-controls="automatic-workflow-canvas" aria-expanded={!canvasCollapsed} onClick={() => setCanvasCollapsed(value => !value)}>
                  {canvasCollapsed ? <PanelRightOpen size={18} /> : <PanelRightClose size={18} />}
                </button>
              </div>

              <small>IA · création et configuration automatiques des agents</small>
              <label>Nombre d’agents{' '}
                <select className="field" value={desiredAgents} onChange={event => setDesiredAgents(event.target.value)} disabled={generating || applying}>
                  <option value="">Automatique selon la mission</option>
                  {Array.from({length:10}, (_, index) => index + 1).map(count => <option key={count} value={count}>{count} agent{count > 1 ? 's' : ''}</option>)}
                </select>
              </label>
            </div>

            <div className="m3-studio-chat-messages">
              {!messages.length && <div className="m3-chat-bubble assistant"><p>Que souhaitez-vous accomplir ? Décrivez votre objectif : je proposerai les étapes et configurerai les agents nécessaires.</p></div>}
              {messages.map((message, index) => (
                <div key={index} className={`m3-chat-bubble ${message.role}`}>
                  <small>
                    {message.role === 'user' ? 'Vous' : 'Assistant'}
                  </small>

                  <p>{message.text}</p>
                </div>
              ))}

              {(generating || revealing) && <p role="status" aria-live="polite">{revealing ? `Affichage du workflow enregistré : ${revealedCount} / ${nodes.length} étapes` : applying ? 'Création des agents et enregistrement du workflow…' : 'Analyse de votre demande et choix des agents…'}</p>}

            </div>

              {pending && (
                <div className="m3-change-preview">
                  <strong>Aperçu du changement</strong>

                  <p>{pending.label}</p>
                  {pending.kind === 'automaticProposal' && <div className="m3-proposal-summary">
                    <p>La création n’a pas pu se terminer. Réessayez ce même plan sans créer de doublons.</p>
                    {pending.payload.plan.newAgents.length > 0 && <>
                      <strong>Nouveaux agents proposés · {pending.payload.model}</strong>
                      {pending.payload.plan.newAgents.map(agent => <details key={agent.key}>
                        <summary>{agent.name}</summary><p>{agent.description}</p><pre>{agent.systemPrompt}</pre>
                      </details>)}
                    </>}
                    <strong>Étapes du workflow</strong>
                    <ol>{pending.payload.plan.steps.map((step, index) => <li key={index}>{step.name}<small>{step.agentKey ? 'Nouvel agent proposé' : `Agent M1 ${step.agentId}`} · {step.instruction}</small></li>)}</ol>
                    <p>La création respecte le quota M1. Annuler ne crée aucun agent.</p>
                  </div>}

                  <div>
                    <button className="btn btn-primary" disabled={applying} onClick={applyPending}>
                      {applying ? 'Création et enregistrement…' : pending.kind === 'automaticProposal' ? 'Réessayer la création' : 'Confirmer'}
                    </button>

                    <button
                      className="btn btn-outline"
                      disabled={applying}
                      onClick={() => {
                        setPending(null);

                        setMessages((previous) => [
                          ...previous,

                          {
                            role: 'assistant',
                            text: 'Modification annulée.'
                          }
                        ]);
                      }}
                    >
                      Annuler
                    </button>
                  </div>
                </div>
              )}

            <form
              className="m3-studio-chat-input"
              onSubmit={(event) => {
                event.preventDefault();

                request(draft);
              }}
            >
              <textarea
                ref={chatInput}
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                placeholder="Ex. Ajoute un agent vérificateur..."
                rows={3}
              />

              <button
                className="btn btn-primary"
                disabled={!draft.trim() || !!pending || generating || applying || revealing}
                type="submit"
              >
                Envoyer
              </button>
            </form>
          </section>

          <div id="automatic-workflow-canvas" hidden={canvasCollapsed} className={`m3-live-canvas ${revealing ? 'm3-live-revealing' : ''}`} aria-busy={generating || applying || revealing}>
            {(generating || applying) && !revealing && <div className="m3-live-progress" role="status">{applying ? 'Configuration des agents dans M1…' : 'L’IA prépare les étapes de votre mission…'}</div>}
            {editor}
          </div>
        </div>
      )}

      <RenameMissionDialog
        mission={renameOpen ? mission : null}
        onClose={() => setRenameOpen(false)}
        onSave={async (name) => {
          try {
            await updateMission(id, { name });

            setRenameOpen(false);
          } catch (error) {
            setErrorMessage(`Impossible de renommer : ${error.message}`);
          }
        }}
      />

      <ConfirmDialog
        open={!!confirm}
        title={confirm?.title}
        message={confirm?.message}
        confirmLabel="Confirmer"
        danger={false}
        onCancel={() => setConfirm(null)}
        onConfirm={() => {
          confirm?.action();

          setConfirm(null);
        }}
      />

      <Modal
        open={!!errorMessage}
        title="Information"
        onClose={() => setErrorMessage('')}
      >
        <p className="m3-error">{errorMessage}</p>

        <button className="btn btn-outline" onClick={() => setErrorMessage('')}>
          Fermer
        </button>
      </Modal>
    </div>
  );
}
