import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../common/AuthContext';
import Modal from './Modal.jsx';
import { useNotifications } from './NotificationProvider.jsx';
import { cancelStudy, deleteStudy, friendlyError, renameStudy, restartStudy } from '../../services/optimizationApi.js';
import { blockedMessage, canDo } from './format.js';

function RenameDialog({ study, onClose, onSave }) {
  const [name, setName] = useState(study.name);
  const [busy, setBusy] = useState(false);
  return (
    <Modal title="Renommer l'étude" onClose={onClose} footer={<>
      <button className="ui-btn ui-btn-ghost" onClick={onClose}>Annuler</button>
      <button className="ui-btn ui-btn-primary" disabled={busy || !name.trim()} onClick={async () => { setBusy(true); await onSave(name); setBusy(false); }}>Enregistrer</button>
    </>}>
      <div className="ui-field"><label htmlFor="rename">Nouveau nom</label>
        <input id="rename" className="ui-input" value={name} onChange={(e) => setName(e.target.value)} maxLength={80} /></div>
    </Modal>
  );
}

// Regroupe toutes les actions possibles sur une étude (arrêter, supprimer, relancer, renommer, modifier).
export default function useStudyActions({ onChanged, onDeleted } = {}) {
  const { notify } = useNotifications();
  const navigate = useNavigate();
  const { isAdmin } = useAuth();
  const [dialog, setDialog] = useState(null);

  const ok = (title, message) => notify({ type: 'success', title, message, persist: false });
  const fail = (e) => notify({ type: 'warning', title: friendlyError(e), persist: false });

  async function run(fn, successTitle, after) {
    try { await fn(); ok(successTitle); after?.(); } catch (e) { fail(e); }
  }

  function request(action, study) {
    if (action === 'view') return navigate(`/optimizations/${study.id}`);
    if (action === 'result') return navigate(`/optimizations/${study.id}?view=result`);
    if (!canDo(action, study.status)) {
      return notify({ type: 'warning', title: blockedMessage(action, study.status), persist: false });
    }
    // M1 n'exécute un agent que pour son propriétaire : l'admin ne peut pas relancer l'étude à sa place.
    if (action === 'restart' && isAdmin) return notify({ type: 'warning', title: 'Seul le propriétaire peut relancer cette étude.', persist: false });
    if (action === 'edit') return navigate(`/optimizations/${study.id}/edit`);
    if (action === 'restart') return run(() => restartStudy(study.id), 'Étude relancée.', onChanged);
    if (action === 'rename') return setDialog({ action, study });
    if (action === 'cancel' || action === 'delete') return setDialog({ action, study });
    return undefined;
  }

  const close = () => setDialog(null);
  let dialogs = null;
  if (dialog?.action === 'rename') {
    dialogs = <RenameDialog study={dialog.study} onClose={close} onSave={async (name) => { await run(() => renameStudy(dialog.study.id, name), 'Nom modifié.', onChanged); close(); }} />;
  } else if (dialog?.action === 'cancel') {
    dialogs = (
      <Modal title="Arrêter cette étude ?" onClose={close} footer={<>
        <button className="ui-btn ui-btn-ghost" onClick={close}>Continuer l'optimisation</button>
        <button className="ui-btn ui-btn-danger" onClick={async () => { const s = dialog.study; close(); await run(() => cancelStudy(s.id), 'Étude arrêtée. Les meilleurs résultats sont conservés.', onChanged); }}>Arrêter</button>
      </>}>« {dialog.study.name} » sera arrêtée. Les meilleurs résultats déjà trouvés restent disponibles.</Modal>
    );
  } else if (dialog?.action === 'delete') {
    dialogs = (
      <Modal title="Supprimer cette étude ?" onClose={close} footer={<>
        <button className="ui-btn ui-btn-ghost" onClick={close}>Annuler</button>
        <button className="ui-btn ui-btn-danger" onClick={async () => { const s = dialog.study; close(); await run(() => deleteStudy(s.id), 'Étude supprimée.', () => { onChanged?.(); onDeleted?.(s); }); }}>Supprimer</button>
      </>}>« {dialog.study.name} » et tous ses essais seront supprimés définitivement.</Modal>
    );
  }
  return { request, dialogs };
}
