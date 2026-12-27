import Keycloak from 'keycloak-js'
import { configureAccessTokenProvider } from './authToken.js'

// Mode démonstration (VITE_USE_MOCK=true) : pas de backend, donc pas de connexion Keycloak.
export const AUTH_ENABLED = import.meta.env.VITE_USE_MOCK !== 'true'

const KEYCLOAK_URL = import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8180'
const REALM = import.meta.env.VITE_KEYCLOAK_REALM || 'ai-lab'

const keycloak = new Keycloak({
  url: KEYCLOAK_URL,
  realm: REALM,
  clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID || 'ai-lab-frontend',
})

/** À appeler une seule fois, avant d'afficher le site : sans session, redirige vers la page de connexion Keycloak. */
export async function startAuth() {
  if (!AUTH_ENABLED) return
  // Keycloak arrêté : erreur ici, pour afficher un message clair au lieu d'une page vide du navigateur.
  await fetch(`${KEYCLOAK_URL}/realms/${REALM}/.well-known/openid-configuration`)
  await keycloak.init({ onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false })
  configureAccessTokenProvider(getAccessToken)
}

/** Jeton valable au moins minValidity secondes (renouvelé si besoin). Session expirée : retour à la page de connexion. */
async function getAccessToken(minValidity = 30) {
  try {
    await keycloak.updateToken(minValidity)
  } catch {
    await keycloak.login()
  }
  return keycloak.token
}

/** Utilisateur connecté, lu dans le jeton Keycloak. */
export function getKeycloakUser() {
  const token = keycloak.tokenParsed || {}
  const roles = (token.realm_access?.roles || []).map((role) => role.toLowerCase())
  return {
    id: token.sub,
    name: token.name || token.preferred_username || 'Utilisateur',
    role: roles.includes('admin') ? 'ADMIN' : 'USER',
  }
}

export function logoutKeycloak() {
  return keycloak.logout({ redirectUri: window.location.origin + '/' })
}
