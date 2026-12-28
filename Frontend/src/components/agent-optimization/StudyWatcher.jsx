import { useEffect, useRef } from 'react';
import { useAuth } from '../common/AuthContext';
import { useNotifications } from './NotificationProvider.jsx';
import { getHealth, listStudies } from '../../services/optimizationApi.js';
import { isWatched } from './format.js';

// Surveille discrètement les études (toutes les 5 s) et prévient l'utilisateur quand quelque chose change.
export default function StudyWatcher() {
  const { isAdmin } = useAuth();
  const { notify } = useNotifications();
  const seen = useRef(null);
  const health = useRef(null);

  useEffect(() => {
    let alive = true;
    const browser = (title, body) => {
      if (typeof Notification !== 'undefined' && Notification.permission === 'granted' && document.hidden) new Notification(title, { body });
    };

    async function poll() {
      try {
        const res = await listStudies({ size: 100, mine: !isAdmin ? true : undefined });
        if (!alive) return;
        const prev = seen.current;
        const next = new Map(res.content.map((s) => [s.id, s.status]));
        if (prev) {
          res.content.forEach((s) => {
            const before = prev.get(s.id);
            if (before === s.status) return;
            const link = `/optimizations/${s.id}`;
            if (isAdmin) {
              if (s.status === 'FAILED') notify({ type: 'error', title: `Étude en échec : ${s.name}`, message: `Propriétaire : ${s.ownerName}`, link: '/optimizations/admin/studies' });
              return;
            }
            if (s.status === 'COMPLETED') { notify({ type: 'success', title: 'Optimisation terminée', message: `« ${s.name} » est prête. Voyez le résultat.`, link }); if (isWatched(s.id)) browser('Optimisation terminée', s.name); }
            else if (s.status === 'FAILED') { notify({ type: 'error', title: 'Optimisation en échec', message: `« ${s.name} » n'a pas pu aller au bout.`, link }); if (isWatched(s.id)) browser('Optimisation en échec', s.name); }
            else if (s.status === 'RUNNING' && before === 'PENDING') notify({ type: 'info', title: 'Optimisation démarrée', message: `« ${s.name} » vient de démarrer.`, link, toast: false });
          });
        }
        seen.current = next;
        if (isAdmin) {
          const h = await getHealth();
          const bad = h.services.filter((x) => x.status !== 'UP').map((x) => `${x.key}:${x.status}`).sort().join(',');
          if (health.current !== null && bad !== health.current && bad) {
            const names = h.services.filter((x) => x.status !== 'UP').map((x) => x.name).join(', ');
            notify({ type: 'warning', title: 'Un service est perturbé', message: names, link: '/optimizations/admin/services' });
          }
          health.current = bad;
        }
      } catch { /* silencieux : le prochain passage réessaiera */ }
    }
    poll();
    const t = setInterval(poll, 5000);
    return () => { alive = false; clearInterval(t); };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isAdmin]);
  return null;
}
