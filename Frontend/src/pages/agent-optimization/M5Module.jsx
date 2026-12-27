import { Outlet } from 'react-router-dom'
import { useAuth } from '../../components/common/AuthContext'
import NotificationProvider from '../../components/agent-optimization/NotificationProvider.jsx'
import NotificationBell from '../../components/agent-optimization/NotificationBell.jsx'
import StudyWatcher from '../../components/agent-optimization/StudyWatcher.jsx'
import '../../components/agent-optimization/agent-optimization.css'

// Cadre commun des pages M5 : styles, notifications et suivi des études.
export default function M5Module() {
  const { user } = useAuth()
  return (
    <div className="m5-root" key={user.id}>
      <NotificationProvider>
        <div className="m5-topbar"><NotificationBell /></div>
        <Outlet />
        <StudyWatcher />
      </NotificationProvider>
    </div>
  )
}
