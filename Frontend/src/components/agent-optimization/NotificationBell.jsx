import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, CheckCheck, Trash2 } from 'lucide-react';
import { NotifIcon, useNotifications } from './NotificationProvider.jsx';

export function timeAgo(ts) {
  const s = Math.max(0, Math.round((Date.now() - ts) / 1000));
  if (s < 60) return "À l'instant";
  if (s < 3600) return `Il y a ${Math.floor(s / 60)} min`;
  if (s < 86400) return `Il y a ${Math.floor(s / 3600)} h`;
  return `Il y a ${Math.floor(s / 86400)} j`;
}

export default function NotificationBell() {
  const { items, unread, markRead, markAllRead, clear } = useNotifications();
  const [open, setOpen] = useState(false);
  const ref = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    const onDoc = (e) => { if (ref.current && !ref.current.contains(e.target)) setOpen(false); };
    const onKey = (e) => { if (e.key === 'Escape') setOpen(false); };
    document.addEventListener('mousedown', onDoc);
    document.addEventListener('keydown', onKey);
    return () => { document.removeEventListener('mousedown', onDoc); document.removeEventListener('keydown', onKey); };
  }, [open]);

  const body = (n) => (
    <>
      <span className="ui-notif-icon"><NotifIcon type={n.type} /></span>
      <span>
        <div className="ui-notif-title">{n.title}</div>
        {n.message && <div className="ui-notif-msg">{n.message}</div>}
        <div className="ui-notif-time">{timeAgo(n.at)}</div>
      </span>
    </>
  );

  return (
    <div ref={ref} style={{ position: 'relative' }}>
      <button className="ui-icon-btn" onClick={() => setOpen((o) => !o)} aria-label={`Notifications${unread ? `, ${unread} non lues` : ''}`} aria-expanded={open}>
        <Bell size={20} />
        {unread > 0 && <span className="ui-bell-badge">{unread > 9 ? '9+' : unread}</span>}
      </button>
      {open && (
        <div className="ui-popover" role="dialog" aria-label="Notifications">
          <div className="ui-popover-head">
            <span>Notifications</span>
            <span className="ui-popover-actions">
              <button className="ui-icon-btn" style={{ width: 36, height: 36, border: 0 }} onClick={markAllRead} title="Tout marquer comme lu" aria-label="Tout marquer comme lu"><CheckCheck size={18} /></button>
              <button className="ui-icon-btn" style={{ width: 36, height: 36, border: 0 }} onClick={clear} title="Tout effacer" aria-label="Tout effacer"><Trash2 size={18} /></button>
            </span>
          </div>
          <div className="ui-popover-list">
            {items.length === 0 && <div className="ui-empty"><span className="ui-muted">Aucune notification pour le moment.</span></div>}
            {items.map((n) => (n.link
              ? <Link key={n.id} to={n.link} className={`ui-notif ${n.read ? '' : 'unread'}`} onClick={() => { markRead(n.id); setOpen(false); }}>{body(n)}</Link>
              : <button key={n.id} className={`ui-notif ${n.read ? '' : 'unread'}`} onClick={() => markRead(n.id)}>{body(n)}</button>))}
          </div>
        </div>
      )}
    </div>
  );
}
