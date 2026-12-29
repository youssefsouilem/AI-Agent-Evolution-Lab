# Shared infrastructure

This folder is shared by all team members. Service-specific Compose files are additive: do not replace the shared Compose file with a personal one.

- `compose.*.yml`: un fichier par service, réunis par `docker-compose.yml` à la racine du projet.
- `docker-compose.yml`: ancienne pile (M1, Keycloak, RabbitMQ, EventLogging avec le profil `notifications`), à ne pas lancer en même temps que celle de la racine.
- `compose.m3.yml`: M3 Spring Boot, sa base MySQL et LangGraph ; réutilise les services communs.
- `rabbitmq/`: configuration Windows, démarrage/arrêt et guide adapté à l'atelier de notifications.
- `.env.m3.example`: non-secret example for the M3 Compose variables; copy only the lines you need to `.env`, which is never committed.
- `config-repository/m3-mission-service.properties`: M3 sample for the team's Config Server repository; its presence here does not start Config Server.
- `keycloak/`: existing shared realm and instructions, preserved unchanged.

## Start everything

From the project root, after copying `.env.example` to `.env`:

```powershell
docker compose up -d --build
```

The root `docker-compose.yml` gathers the files of this folder. To start one service with what it needs, add its name, for example `docker compose up -d --build m3`.

## M3 in Docker

M3 API: http://localhost:8083. MySQL: localhost:3307. LangGraph is internal to Docker. By default M3 uses the real M1 agents, Eureka, Config Server and Keycloak. The container database is separate from a local MySQL database; no data is migrated.

Every `M3_...` variable has a default value. To change one, add only that line to `.env` (names in `.env.m3.example`, whose values are for a standalone run with simulated agents).

M3 waits for the M6 check before it publishes a result: without M6, the execution stays in `PENDING_MONITORING`.

Pour l'atelier texte M3 → EventLogging, voir [rabbitmq/README.md](rabbitmq/README.md) et définir `M3_NOTIFICATIONS_ENABLED=true`. `M3_EVENTS_ENABLED` concerne l'outbox JSON et reste distinct.

## Adding another member's work

Add `compose.mX.yml` with unique service and volume names, `.env.mX.example` with example values, and a service-specific configuration under `config-repository/` when needed. Document the run command and required ports here. Reuse shared Keycloak, discovery, Config Server and message broker rather than overwriting them or silently creating conflicting copies. No Eureka or Config Server implementation is added by this migration.

Docker n'est pas installé sur ce poste : les fichiers Compose sont contrôlés statiquement. Le guide `rabbitmq/` fournit aussi le démarrage Windows natif avec Erlang, sans Docker.
