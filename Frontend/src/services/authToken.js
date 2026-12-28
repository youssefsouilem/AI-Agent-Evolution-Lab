import Keycloak from 'keycloak-js';

export const keycloakMode = (import.meta.env.VITE_AUTH_MODE || 'keycloak') === 'keycloak';
let client;
let initialization;
export function initializeAuthentication() {
  if (!keycloakMode) return Promise.resolve(null);
  if (!initialization) {
    client = new Keycloak({url: import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8180',
      realm: import.meta.env.VITE_KEYCLOAK_REALM || 'ai-lab',
      clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID || 'ai-lab-frontend'});
    initialization = client.init({onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false}).then(() => client);
  }
  return initialization;
}
export function logout() { return client?.logout({redirectUri: window.location.origin}); }

// Un fournisseur externe peut être branché par le module d'authentification commun.
let tokenProvider;
export function configureAccessTokenProvider(provider) { tokenProvider = provider; }

// minValidity : durée de validité minimale voulue, en secondes (-1 = toujours un jeton neuf).
export async function getAccessToken(minValidity = 30) {
  if (tokenProvider) return tokenProvider(minValidity);
  if (!keycloakMode) return null;
  const session = await initializeAuthentication();
  if (!session?.authenticated) throw new Error('Connexion Keycloak requise.');
  await session.updateToken(minValidity);
  return session.token;
}
export async function authorizedFetch(url, options = {}) {
  const headers = new Headers(options.headers || {});
  const token = await getAccessToken();
  if (token) headers.set('Authorization', `Bearer ${token}`);
  return fetch(url, {...options, headers});
}
