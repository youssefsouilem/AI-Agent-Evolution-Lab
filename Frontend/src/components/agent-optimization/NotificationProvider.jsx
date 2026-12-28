import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { CheckCircle2, AlertTriangle, XCircle, Info, X } from 'lucide-react';
import { useAuth } from '../common/AuthContext';

const Ctx = createContext(null);
export const useNotifications = () => useContext(Ctx);

const ICONS = { success: CheckCircle2, warning: AlertTriangle, error: XCircle, info: Info };
const COLORS = { success: 'var(--success-dot)', warning: 'var(--warning)', error: 'var(--danger-dot)', info: 'var(--info-dot)' };
export const NotifIcon = ({ type, size = 18 }) => {
  const I = ICONS[type] || Info;
  return <I size={size} color={COLORS[type] || COLORS.info} />;
};

function Inner({ userId, children }) {
  const key = `m5_notifs_${userId}`;
  const [items, setItems] = useState(() => { try { return JSON.parse(localStorage.getItem(key)) || []; } catch { return []; } });
  const [toasts, setToasts] = useState([]);
  const seq = useRef(0);

  useEffect(() => { try { localStorage.setItem(key, JSON.stringify(items.slice(0, 40))); } catch { /* ignore */ } }, [items, key]);

  const dismiss = useCallback((id) => setToasts((t) => t.filter((x) => x.id !== id)), []);

  const notify = useCallback(({ type = 'info', title, message = '', link = null, toast = true, persist = true }) => {
    const id = `${Date.now()}-${seq.current++}`;
    if (persist) setItems((l) => [{ id, type, title, message, link, at: Date.now(), read: false }, ...l]);
    if (toast) {
      setToasts((t) => [...t.slice(-3), { id, type, title, message }]);
      setTimeout(() => dismiss(id), type === 'error' ? 8000 : 6000);
    }
  }, [dismiss]);

  const value = useMemo(() => ({
    items, notify,
    unread: items.filter((i) => !i.read).length,
    markRead: (id) => setItems((l) => l.map((i) => (i.id === id ? { ...i, read: true } : i))),
    markAllRead: () => setItems((l) => l.map((i) => ({ ...i, read: true }))),
    clear: () => setItems([]),
  }), [items, notify]);

  return (
    <Ctx.Provider value={value}>
      {children}
      <div className="ui-toasts" aria-live="polite">
        {toasts.map((t) => (
          <div key={t.id} className={`ui-toast t-${t.type}`} role="status">
            <NotifIcon type={t.type} />
            <div className="ui-toast-body">
              <div className="ui-toast-title">{t.title}</div>
              {t.message && <div className="ui-toast-msg">{t.message}</div>}
            </div>
            <button className="ui-icon-btn" style={{ width: 32, height: 32, border: 0 }} onClick={() => dismiss(t.id)} aria-label="Fermer"><X size={16} /></button>
          </div>
        ))}
      </div>
    </Ctx.Provider>
  );
}

export default function NotificationProvider({ children }) {
  const { user } = useAuth();
  return <Inner key={user.id} userId={user.id}>{children}</Inner>;
}
