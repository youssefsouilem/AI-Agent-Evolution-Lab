import { useLocation, useNavigate } from 'react-router-dom'
import { useRole } from '../common/RoleContext'
import { useM4 } from './M4Provider.jsx'

// Bandeau visible seulement pour l'administrateur quand des demandes attendent
export default function AdminBanner() {
  const { isAdmin } = useRole()
  const { pendingCount } = useM4()
  const { pathname } = useLocation()
  const navigate = useNavigate()
  if (!isAdmin || !pendingCount || pathname.endsWith('/administration')) return null
  return (
    <div className="ban">
      <div><b>{pendingCount} demande(s) en attente d’autorisation</b><br /><span className="mu">Validation ou suppression de benchmark.</span></div>
      <button className="bt" onClick={() => navigate('/benchmark-safety/administration')}>Ouvrir Administration →</button>
    </div>
  )
}
