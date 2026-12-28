import { useState } from 'react';
import { Bell, BellOff } from 'lucide-react';
import { isWatched, setWatched } from './format.js';
import { useNotifications } from './NotificationProvider.jsx';

// Bouton « Me prévenir » : active les alertes (cloche + notification du navigateur si autorisée) pour une étude.
export default function NotifyToggle({ studyId }) {
  const [on, setOn] = useState(() => isWatched(studyId));
  const { notify } = useNotifications();

  async function toggle() {
    const next = !on;
    if (next && typeof Notification !== 'undefined' && Notification.permission === 'default') {
      try { await Notification.requestPermission(); } catch { /* ignore */ }
    }
    setWatched(studyId, next);
    setOn(next);
    notify({ type: 'info', title: next ? 'Vous serez prévenu(e)' : 'Alerte désactivée', message: next ? 'Nous vous avertirons à la fin de cette optimisation.' : '', persist: false });
  }
  return (
    <button className="ui-btn ui-btn-ghost" onClick={toggle} aria-pressed={on}>
      {on ? <BellOff size={18} /> : <Bell size={18} />}{on ? 'Ne plus me prévenir' : 'Me prévenir à la fin'}
    </button>
  );
}
