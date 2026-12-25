import { createContext, useContext, useMemo } from 'react'
import { useAuth } from './AuthContext'

const RoleContext = createContext({ isAdmin: false })
export const useRole = () => useContext(RoleContext)

// M4 lit le rôle du site principal (AuthContext). Plus tard : jeton Keycloak (realm_access.roles).
export function RoleProvider({ children }) {
  const { isAdmin } = useAuth()
  const value = useMemo(() => ({ isAdmin }), [isAdmin])
  return <RoleContext.Provider value={value}>{children}</RoleContext.Provider>
}
