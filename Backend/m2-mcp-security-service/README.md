# M2 – MCP & Security

M2 est le gardien des outils des agents IA. L'administrateur connecte des serveurs MCP, M2 découvre leurs outils,
puis l'administrateur active les outils et choisit les agents autorisés. **Tout ce qui n'est pas autorisé est refusé.**

- Port **8082**, nom Eureka `m2-mcp-security-service`, base MySQL `m2_mcp_security_db`
- Spring Boot 4, Java 17, OpenFeign, RabbitMQ, Keycloak (realm `ai-lab`), protocole MCP (HTTP)

## Lancer

**Avec Docker**, depuis la racine du projet (Keycloak, RabbitMQ et M1 déjà lancés sur le PC) :

```
docker compose --env-file .env -f Infrastructure/compose.m5.yml -f Infrastructure/compose.gateway.yml -f Infrastructure/compose.config.yml -f Infrastructure/compose.m2.yml up -d --build
```

Le fichier `.env` à la racine doit contenir au moins :

```
M5_CLIENT_SECRET=m5-secret-change-me
EUREKA_INSTANCE_PREFERIPADDRESS=true
```

**Sans Docker** : `start-all.ps1` lance M2 avec les autres services. Le serveur MCP de démonstration se lance à part :
`python Infrastructure/mcp-demo-server/mcp_demo_server.py`

| Où tourne M2 ? | Adresse du serveur de démonstration |
|---|---|
| Docker | `http://mcp-demo-server:8094` |
| Sur le PC | `http://localhost:8094` |

## API (par la Gateway, http://localhost:8089)

| Méthode | Adresse | Rôle | Description |
|---|---|---|---|
| GET, POST | `/api/tool-connections` | ADMIN | Lister, ajouter un serveur MCP |
| GET, PUT, DELETE | `/api/tool-connections/{id}` | ADMIN | Lire, modifier, supprimer un serveur |
| POST | `/api/tool-connections/{id}/discover` | ADMIN | Découvrir les outils du serveur |
| GET | `/api/tools?agentId=` | USER, ADMIN | Catalogue des outils |
| GET | `/api/tools/{id}` | USER, ADMIN | Lire un outil |
| PUT | `/api/tools/{id}` | ADMIN | Activer ou désactiver un outil |
| GET, POST | `/api/tools/{id}/permissions` | ADMIN | Lire, enregistrer les agents autorisés |
| POST | `/api/tools/authorize` | USER, ADMIN | Cet agent a-t-il droit à cet outil ? |
| POST | `/api/tools/{id}/execute` | USER, ADMIN | Exécuter un outil (appelé par M1) |
| GET, POST | `/api/policies` | ADMIN | Lister, créer une politique d'accès |
| GET, PUT, DELETE | `/api/policies/{id}` | ADMIN | Lire, modifier, supprimer une politique |
| GET, POST | `/api/connectors`, `/{id}/test`, `/{id}/connect` | ADMIN | Galerie de connecteurs |

Swagger : http://localhost:8089/swagger-ui.html, choisir **M2**. Les erreurs sont au format Problem Details.

## Communication avec les autres services

- **M1 → M2 (REST)** : M1 lit `GET /api/tools` et appelle `POST /api/tools/{id}/execute` avec `agentVersionId` et `arguments`.
- **M2 → M1 (OpenFeign, par Eureka)** : M2 vérifie que l'agent existe et qu'il appartient à l'utilisateur.
  M1 arrêté : l'exécution est refusée (503).
- **M2 → M7 (RabbitMQ)** : exchange `m2.events`, queue `m7.tools`. Événements : `MCP_SERVER_REGISTERED`,
  `MCP_SERVER_DELETED`, `TOOLS_DISCOVERED`, `TOOL_PERMISSIONS_UPDATED`, `TOOL_ACCESS_DENIED`, `TOOL_EXECUTED`.
  RabbitMQ arrêté : M2 continue, mais les événements de cette période ne sont pas renvoyés.
- **M2 → serveurs MCP** : JSON-RPC sur HTTP (`initialize`, `tools/list`, `tools/call`), réponses JSON ou SSE.

## Qui décide ? L'ordre des contrôles à l'exécution

1. Jeton Keycloak valide, sinon **401**
2. L'agent appartient à l'utilisateur (vérifié dans M1), sinon **403**
3. L'outil est actif (`TOOL_DISABLED`) et son serveur aussi (`SERVER_UNAVAILABLE`)
4. L'agent est autorisé (`AGENT_NOT_ALLOWED`) et sa politique est active (`POLICY_INACTIVE`)
5. M2 appelle le serveur MCP, puis envoie `TOOL_EXECUTED` à M7

Les jetons des connecteurs sont chiffrés en base (AES-256-GCM) et jamais renvoyés. Changer `M2_SECRET_KEY` hors développement.

## Tests

Importer `postman/M2-MCP-Security.postman_collection.json` (65 tests). Il faut le serveur de démonstration et au moins
un agent dans M1 pour l'utilisateur. Si M2 tourne dans Docker, mettre la variable `serveurMcp` à `http://mcp-demo-server:8094`.

## Limites

- Transport STDIO non géré, seulement HTTP.
- Connecteurs : le serveur de démonstration et GitHub ont une adresse prête (GitHub demande un jeton personnel).
  Pour les autres, il faut donner l'adresse d'un serveur MCP ; ceux qui exigent une connexion OAuth ne sont pas gérés.
