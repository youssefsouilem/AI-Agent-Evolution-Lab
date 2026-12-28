// API du microservice M2 (MCP & Security), par la Gateway (voir vite.config.js).
// Le jeton Keycloak est ajouté par authorizedFetch (connexion commune de l'équipe).
import { authorizedFetch } from './authToken.js'
import { listAgents, listVersions, updateConfiguration } from './agentApi.js'

const MESSAGES = {
  401: 'Votre session a expiré. Reconnectez-vous.',
  403: 'Vous n’avez pas le droit d’effectuer cette action.',
  404: 'Élément introuvable.',
  502: 'Le serveur MCP ne répond pas.',
  503: 'Le service Sécurité MCP (M2) n’est pas disponible.',
}

async function request(path, { method = 'GET', body } = {}) {
  let response
  try {
    response = await authorizedFetch(path, {
      method,
      headers: body ? { 'Content-Type': 'application/json' } : {},
      body: body ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new Error('Connexion au serveur impossible.')
  }
  const text = await response.text()
  let data = null
  try {
    data = text ? JSON.parse(text) : null
  } catch {
    // réponse non JSON : le message par défaut est utilisé
  }
  if (!response.ok) {
    throw new Error(data?.detail || data?.message || MESSAGES[response.status] || `Erreur ${response.status}`)
  }
  return data
}

// ---------- Administrateur : serveurs MCP ----------
export const getServers = () => request('/api/tool-connections')
export const createServer = (server) => request('/api/tool-connections', { method: 'POST', body: server })
export const updateServer = (id, server) => request(`/api/tool-connections/${id}`, { method: 'PUT', body: server })
export const deleteServer = (id) => request(`/api/tool-connections/${id}`, { method: 'DELETE' })
export const discoverTools = (id) => request(`/api/tool-connections/${id}/discover`, { method: 'POST' })

// ---------- Administrateur : galerie de connecteurs ----------
export const getConnectors = () => request('/api/connectors')
export const testConnector = (id, { adresse, secret }) =>
  request(`/api/connectors/${id}/test`, { method: 'POST', body: { adresse, secret } })
export const connectConnector = (id, { adresse, secret }) =>
  request(`/api/connectors/${id}/connect`, { method: 'POST', body: { adresse, secret } })

// ---------- Outils : agentId (facultatif) ajoute « autorisePourAgent » à chaque outil ----------
export const getTools = ({ agentId } = {}) => request(`/api/tools${agentId ? `?agentId=${agentId}` : ''}`)
export const setToolActive = (id, actif) => request(`/api/tools/${id}`, { method: 'PUT', body: { actif } })

// ---------- Administrateur : permissions ----------
export const getPolicies = () => request('/api/policies')
export const getPermissions = (toolId) => request(`/api/tools/${toolId}/permissions`)
export const savePermissions = (toolId, { politiqueId, autorisations }) =>
  request(`/api/tools/${toolId}/permissions`, {
    method: 'POST',
    body: {
      politiqueId,
      autorisations: autorisations.map(({ identifiantAgent, autorisee }) => ({ identifiantAgent, autorisee })),
    },
  })

// ---------- Agents (M1) ----------
/** Administrateur : tous les agents. Utilisateur : ses agents seulement (règle de M1). */
export const getAgents = ({ all = false } = {}) => listAgents({ all })

/** Version active de l'agent : c'est elle qui contient la liste des outils choisis (allowedToolIds). */
export async function getActiveVersion(agentId) {
  const versions = await listVersions(agentId)
  return versions.find((version) => version.active) || null
}

/** M1 remplace toute la configuration : on renvoie donc les réglages actuels avec la nouvelle liste d'outils. */
export const saveAgentTools = (agentId, version, toolIds) =>
  updateConfiguration(agentId, version.id, { ...version.configuration, allowedToolIds: toolIds })
