// M2 can register an async provider that refreshes its Keycloak access token.
// Tokens stay in memory; this module does not store credentials in browser storage.
let tokenProvider = async () => null;

export function configureAccessTokenProvider(provider) {
  tokenProvider = typeof provider === 'function' ? provider : async () => null;
}

// minValidity : durée de validité minimale voulue, en secondes (-1 = toujours un jeton neuf).
export function getAccessToken(minValidity) {
  return tokenProvider(minValidity);
}

export async function authorizedFetch(url, options = {}) {
  const token = await tokenProvider();
  const headers = new Headers(options.headers || {});
  if (token) headers.set('Authorization', `Bearer ${token}`);
  return fetch(url, { ...options, headers });
}
