import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { Navigate, useLocation } from 'react-router-dom'
import { clearCapabilitiesCache, getMe } from '../../services/agentApi'
import { initializeAuthentication, keycloakMode, logout as closeSession } from '../../services/authToken'
const AuthContext = createContext(null)
const USE_MOCK = import.meta.env.VITE_USE_MOCK === 'true'

export function AuthProvider({children}) {
  const [identity, setIdentity] = useState(null)
  const [role, setRoleState] = useState('USER')
  const [profile, setProfile] = useState(null)
  const [toast, setToast] = useState(null)
  const [error, setError] = useState('')
  const refreshProfile = useCallback(async () => {
    try {
      const nextProfile = await getMe()
      setProfile(nextProfile)
      setRoleState(String(nextProfile?.role).toUpperCase() === 'ADMIN' ? 'ADMIN' : 'USER')
    } catch {
      setProfile(null)
      setRoleState('USER')
    }
  }, [])
  useEffect(() => {
    let active = true
    const authentication = USE_MOCK ? Promise.resolve(null) : initializeAuthentication()
    authentication.then(session => {
      if (!active) return
      const claims = session?.tokenParsed || {}
      setIdentity({
        id: claims.sub || (USE_MOCK ? 'demo-user' : 'local-user'),
        name: claims.preferred_username || (USE_MOCK ? 'Utilisateur démo' : 'Utilisateur local'),
      })
      setRoleState('USER')
      void refreshProfile()
    }).catch(() => {if (active) setError('Connexion Keycloak impossible. Vérifiez le serveur 8180 et le client ai-lab-frontend.')})
    return () => { active = false }
  }, [refreshProfile])
  useEffect(() => {
    const refresh = () => { if (identity && document.visibilityState === 'visible') void refreshProfile() }
    window.addEventListener('focus', refresh)
    return () => window.removeEventListener('focus', refresh)
  }, [identity, refreshProfile])
  const setRole = value => {
    if (!USE_MOCK) return
    const next = String(value).toUpperCase() === 'ADMIN' ? 'ADMIN' : 'USER'
    setRoleState(next)
    localStorage.setItem('evolution-lab-role', next)
    clearCapabilitiesCache()
    void refreshProfile()
  }
  if (!identity) return <main style={{padding:32}}><h1>Evolution Lab</h1><p role="status">{error || 'Connexion sécurisée à Keycloak…'}</p>{error && <button onClick={() => window.location.reload()}>Réessayer</button>}</main>
  return <AuthContext.Provider value={{
    user: {...identity, role}, role, isAdmin: role === 'ADMIN', canAdmin: USE_MOCK && role === 'ADMIN',
    secured: keycloakMode && !USE_MOCK, limits: profile?.limits || {maxAgents: null}, usage: profile?.usage || {agents: 0},
    capabilities: profile?.capabilities || {}, refreshProfile, setRole,
    toggleRole: () => setRole(role === 'ADMIN' ? 'USER' : 'ADMIN'),
    logout: () => keycloakMode && !USE_MOCK ? closeSession() : window.location.reload(),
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
