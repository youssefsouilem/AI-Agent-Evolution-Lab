import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { Navigate, useLocation } from 'react-router-dom'
import { clearCapabilitiesCache, getMe } from '../../services/agentApi'
import { initializeAuthentication, keycloakMode, logout as closeSession } from '../../services/authToken'
const AuthContext = createContext(null)
export function AuthProvider({children}) {
  const [identity, setIdentity] = useState(null)
  const [role, setRoleState] = useState('USER')
  const [profile, setProfile] = useState(null)
  const [toast, setToast] = useState(null)
  const [error, setError] = useState('')
  const refreshProfile = useCallback(async () => {
    try { setProfile(await getMe()) } catch { /* Les autres modules restent accessibles si M1 est indisponible. */ }
  }, [])
  useEffect(() => {
    let active = true
    initializeAuthentication().then(session => {
      if (!active) return
      const claims = session?.tokenParsed || {}
      const canAdmin = keycloakMode
        ? (claims.realm_access?.roles || []).some(r => ['ADMIN', 'ROLE_ADMIN'].includes(r.toUpperCase()))
        : true
      setIdentity({id: claims.sub || 'dev-user', name: claims.preferred_username || 'Utilisateur local', canAdmin})
      setRoleState(canAdmin && keycloakMode ? 'ADMIN' : 'USER')
      refreshProfile()
    }).catch(() => {if (active) setError('Connexion Keycloak impossible. Vérifiez le serveur 8180 et le client ai-lab-frontend.')})
    return () => { active = false }
  }, [refreshProfile])
  useEffect(() => {
    const refresh = () => { if (identity && document.visibilityState === 'visible') refreshProfile() }
    window.addEventListener('focus', refresh)
    return () => window.removeEventListener('focus', refresh)
  }, [identity, refreshProfile])
  const setRole = value => {
    const next = value === 'ADMIN' && identity?.canAdmin ? 'ADMIN' : 'USER'
    setRoleState(next)
    if (!keycloakMode) localStorage.setItem('evolution-lab-role', next)
    clearCapabilitiesCache()
  }
  if (!identity) return <main style={{padding:32}}><h1>Evolution Lab</h1><p role="status">{error || 'Connexion sécurisée à Keycloak…'}</p>{error && <button onClick={() => window.location.reload()}>Réessayer</button>}</main>
  return <AuthContext.Provider value={{
    user: {...identity, role}, role, isAdmin: role === 'ADMIN', canAdmin: identity.canAdmin,
    secured: keycloakMode, limits: profile?.limits || {maxAgents: null}, usage: profile?.usage || {agents: 0},
    capabilities: profile?.capabilities || {}, refreshProfile, setRole,
    toggleRole: () => setRole(role === 'ADMIN' ? 'USER' : 'ADMIN'),
    logout: () => keycloakMode ? closeSession() : window.location.reload(),
    toast, setToast, clearToast: () => setToast(null),
  }}>{children}</AuthContext.Provider>
}
export const useAuth = () => useContext(AuthContext)
export function RequireRole({ role = 'ADMIN', children }) {
  const { user } = useAuth()
  const location = useLocation()

  if (role === 'ADMIN' && user.role !== 'ADMIN') {
    return (
      <Navigate
        to="/agents"
        replace
        state={{
          flashMessage: 'Accès réservé aux administrateurs',
          from: location.pathname,
        }}
      />
    )
  }

  return children
}
