# M7 — Analyse, audit et KAG

Service Python FastAPI autonome. Architecture : DTO, contrôleurs, services, repositories, entités et configuration.
Le frontend React M7 est intégré au frontend commun (`Frontend/`, page `/analytics`). Le projet séparé `M7-Frontend` peut rester une version autonome de développement.

## Connexions

| Élément | Adresse locale |
|---|---|
| Frontend M7 | http://localhost:5177 |
| API M7 | http://localhost:8087 |
| Gateway commune | http://localhost:8089/m7/api/history |
| Eureka commun | http://localhost:8761 |
| Keycloak commun | http://localhost:8180/realms/ai-lab |
| MongoDB | base `m7_event_logging` (collections `audit_event`, `battle_result`, `safety_result`, `source_config`, `knowledge_node`, `knowledge_edge`, `analysis_report`), port 27017 |
| RabbitMQ (optionnel) | file `benchmarkQueue` de M4, port 5672 |

## Ce qui fonctionne

- JWT Keycloak : signature RS256, expiration, issuer et audience `m7-analytics-service` vérifiés.
- Rôles USER/ADMIN provenant du jeton ; les en-têtes de développement sont ignorés en mode Keycloak.
- Données utilisateur filtrées par `sub`. Les traces sans propriétaire sont réservées au périmètre plateforme ADMIN.
- Enregistrement Eureka sous `m7-analytics-service`, arrêt propre et route Gateway `/m7/**` avec suppression du préfixe.
- Atelier Eureka/Actuator : `/health` vérifie la base, `/info` expose le nom et la version ; `health_check_url` et `status_page_url` sont déclarés dans le lifespan Eureka. Un test vérifie aussi l'arrêt du client.
- Réception REST `/api/events`, validation, dédoublonnage, historique, comparaisons, alertes, sources, relations et rapports.
- Écoute asynchrone de M4 par RabbitMQ (voir plus bas), en plus de la collecte REST.
- Collecte périodique en lecture seule des API M1 à M6 configurées, avec statut visible pour chaque source.
- Graphe de connaissances persistant dans MongoDB : événements, missions, exécutions, agents, versions et liens justifiés.
- KAG personnalisé : recherche d'entités dans la question, parcours du graphe jusqu'à quatre arêtes, sélection des preuves autorisées puis synthèse par un vrai LLM.
- Les citations du LLM sont contrôlées contre les preuves sélectionnées. Les rapports sont enregistrés avec leurs preuves.

Il ne s'agit pas du framework OpenSPG KAG : c'est une implémentation de génération augmentée par graphe adaptée au schéma M7, sans entraînement.
La validité des citations ne garantit pas que toutes les interprétations du LLM soient exactes ; une relecture reste nécessaire.

## Lancer avec Docker (conseillé)

Depuis la racine du projet, avec le fichier `.env` de l'équipe :

```powershell
docker compose --env-file .env -f Infrastructure/compose.m5.yml -f Infrastructure/compose.gateway.yml -f Infrastructure/compose.keycloak.yml -f Infrastructure/compose.config.yml -f Infrastructure/compose.m2.yml -f Infrastructure/compose.m7.yml up -d --build
```

- M7 : http://localhost:8087/health, et par la Gateway http://localhost:8089/m7/api/history (jeton demandé).
- MongoDB : `mongodb://localhost:27018` (port 27018 pour ne pas gêner un MongoDB déjà installé sur le PC).
- RabbitMQ doit tourner sur le PC. M7 écoute M1 (`agent.events`), M2 (`m2.events`), M4 (`benchmarkQueue`) et M5 (`m5.events`).
- « Poser une question » utilise `GEMINI_API_KEY` du fichier `.env`.

## Installation et démarrage sans Docker

1. Créer un environnement Python et installer les dépendances :

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.lock.txt
```

2. Démarrer MongoDB (service Windows, ou `docker compose -f Infrastructure/compose.infra.yml up -d mongo`), port 27017. Rien à créer : la base `m7_event_logging` et ses collections apparaissent au premier enregistrement. MongoDB Compass permet de les voir (`mongodb://localhost:27017`).
3. Copier `.env.example` vers `.env`, puis configurer MONGODB_URI, SERVICE_CLIENT_SECRET et le fournisseur LLM. Encoder les caractères spéciaux dans l'URL MongoDB. Ne jamais committer `.env`.
4. Démarrer le Keycloak, l'Eureka et la Gateway communs de l'équipe.
5. Dans le realm `ai-lab`, créer/importer le client public décrit dans `integration/m7-frontend-client.json`. Le scope par défaut `basic` est nécessaire au claim `sub` ; conserver aussi `roles`, `profile`, `email`, `web-origins` et `acr`.
6. Configurer un client confidentiel `m7-collector` avec comptes de service. Il utilise `client_credentials` pour la collecte. Les API globales M1/M3 exigent actuellement ADMIN : attribuer seulement les droits effectivement nécessaires et réserver ce client au backend. Aucun secret dans le frontend.
7. Dans `.env`, indiquer SERVICE_CLIENT_ID et SERVICE_CLIENT_SECRET. Les audiences et rôles attendus par chaque service doivent être confirmés avec l'équipe.
8. Lancer :

```powershell
.\Start-Integration.ps1
```

Ce script active Keycloak et Eureka, et lit MongoDB depuis `.env`. Il ne bascule jamais en silence sur une autre base.
`Start-Local.ps1` reste un mode d'apprentissage explicite sans Keycloak, avec le MongoDB local et accès local uniquement ; ne pas le confondre avec l'intégration sécurisée.

## Communication asynchrone M4 → M7 (RabbitMQ)

M4 publie `BATTLE_EVALUATED` et `SAFETY_TEST_COMPLETED` dans la file `benchmarkQueue` (format inchangé : `{"type":…,"payload":…}`).
Avec `RABBITMQ_ENABLED=true`, M7 lit cette file et enregistre chaque événement dans MongoDB, sans doublon (`battle:<runId>` ou `eventId`).

- Mettre `RABBITMQ_TEST_CONSUMER=false` dans M4 pour que son consommateur de test ne lise pas les messages avant M7.
- Statut `ERROR` de M4 → `FAILED` dans M7. Le moteur de sécurité (`engine`), absent du message M4, reçoit la valeur `m4-safety`.
- Sans `ownerId` dans le message, seul l'administrateur voit l'événement (périmètre plateforme).
- Un message invalide est ignoré (journal), jamais rejoué. La collecte REST des autres modules continue en parallèle.
- MongoDB (installation simple) n'a pas de transaction multi-documents : l'ingestion est idempotente, un message rejoué ne crée pas de doublon.

## Fournisseur IA

Configurer LLM_BASE_URL, LLM_API_KEY et LLM_MODEL côté serveur avec un modèle réellement accessible au compte fournisseur.
Le protocole est compatible `/chat/completions` et requiert une réponse JSON. Aucun modèle n'est entraîné.
Les données sélectionnées sont envoyées à ce fournisseur : ne collecter que les métadonnées nécessaires et autorisées.
Les clés API, secrets client et prompts système ne sont jamais inclus dans les instantanés de collecte.

## Collecte et limites

`COLLECTION_ENABLED=true` lance un traitement périodique. `/api/collection/status` et `/api/collection/sync` sont réservés à ADMIN.
Les endpoints sont fixes dans `collection_service.py` et les adresses ne peuvent être modifiées que par la configuration serveur UPSTREAM_URLS.
La collecte lit au maximum 100 éléments principaux par service et 30 exécutions/versions par parent. Elle ne constitue pas un export exhaustif.
Les données collectées sont des **instantanés REST observés**, marqués `REST_SNAPSHOT`, pas des événements historiques inventés.
M4/M5/M2 arrêtés restent UNAVAILABLE. La présence du code dans Git ne signifie pas que leurs serveurs sont démarrés.
Les événements BATTLE_EVALUATED et SAFETY_TEST_COMPLETED reçus par REST gardent leurs contrats et validations spécifiques.

Le KAG travaille sur les 2000 dernières traces autorisées et transmet au maximum 50 preuves au LLM. Une entité inconnue provoque une réponse explicite, sans inventer de données.
Le graphe est stocké dans MySQL, sans dépendance Neo4j. SQLite est utilisé par les tests isolés uniquement, sauf choix explicite du mode local.
M7 n'ajoute pas RabbitMQ : la réception REST et la collecte en tâche de fond sont conservées pour ce module.

## Fichiers importants

- `app/config/security.py` : validation JWT et droits.
- `app/main.py` : FastAPI, cycle de vie, Eureka et collecte périodique.
- `app/services/collection_service.py` : API des modules, instantanés et dédoublonnage.
- `app/services/graph_service.py` : projection du graphe et relations.
- `app/services/kag_service.py` : sélection de preuves par parcours du graphe.
- `app/services/analysis_service.py` : appel LLM, validation des citations et réponse.
- `app/controllers/analytics_controller.py` : routes REST et contrôle d'accès.
- `app/entities/models.py` : tables MySQL.

## Vérification

```powershell
.\.venv\Scripts\python.exe -m pytest -q
```

Sans jeton, GET /api/history donne 401. USER ne peut pas lire /api/audit (403). ADMIN peut consulter la plateforme.
Dans le frontend, synchroniser les services, rechercher une mission existante dans l'assistant, lire les chemins et les preuves, puis enregistrer le rapport.
Un utilisateur neuf peut avoir un historique vide : il ne récupère pas les données d'un autre propriétaire.
Les comptes locaux de validation sont stockés hors Git dans LOCALAPPDATA/EvolutionLab/keycloak-verification ; ils ne sont pas livrés dans les sources.

## Docker et partage Git

Le Dockerfile installe les dépendances verrouillées. Fournir la configuration par variables d'environnement ; adapter les noms d'hôtes aux services Docker.
Ne jamais embarquer `.env`, `.venv`, les bases locales, les jetons ou les comptes de validation dans une image ou une archive Git.
Le dossier `.venv` et `node_modules` du frontend sont des installations locales, pas du code métier à partager.

Référence Keycloak pour le scope basic : https://www.keycloak.org/docs/latest/upgrading/index.html

## Documentation via la Gateway

Le portail `http://localhost:8089/swagger-ui.html` propose M7 ; son schéma est `/docs/m7`. La page native est `http://localhost:8089/m7/docs`. Le schéma déclare un jeton Bearer Keycloak et utilise `/m7` pour les essais. `API_ROOT_PATH` permet de configurer ce préfixe. Les routes de santé et d’information restent distinctes des données protégées.
