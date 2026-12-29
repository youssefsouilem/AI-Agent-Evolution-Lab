# M3 : communication et démonstration finale

## Parcours réel

```mermaid
sequenceDiagram
    actor U as Utilisateur
    participant F as React
    participant K as Keycloak
    participant G as Gateway 8089
    participant E as Eureka 8761
    participant M as M3 Java 8083
    participant P as Moteur Python 8093
    participant A as M1 agent-service
    participant C as M6 AnomalyDetection
    participant R as RabbitMQ
    participant L as EventLogging
    U->>F: Connexion
    F->>K: Authorization Code + PKCE
    K-->>F: JWT (mémoire navigateur)
    F->>G: POST /m3/api/missions + JWT
    G->>E: Trouver m3-mission-service
    G->>M: POST /api/missions
    M->>R: Notification missionQueue
    R-->>L: Consommation de la notification
    M-->>F: 201 Mission créée
    F->>G: GET /m3/api/missions/agent-catalog
    G->>M: Catalogue + JWT
    M->>E: Trouver agent-service
    M->>A: Feign GET /api/agents + JWT utilisateur
    A-->>M: Agents et versions JSON
    M-->>F: Catalogue autorisé
    F->>G: POST /m3/api/missions/{id}/execute
    G->>M: Lancer + JWT
    M-->>F: 202 Exécution acceptée
    M->>P: Workflow + secret du pont + JWT délégué en en-tête
    P->>E: Trouver une instance M1 UP
    P->>A: POST /api/agents/{id}/execute + JWT utilisateur
    A-->>P: Résultat réel et métriques
    P-->>M: État LangGraph
    M->>E: Trouver AnomalyDetection
    M->>C: Feign POST /api/anomaly-checks + JWT
    C-->>M: Diagnostic RULE ou ISOLATION_FOREST
    M-->>F: Résultat publié ou en attente/bloqué selon diagnostic
```

## Où regarder dans le code

- src/main/java/tn/esprit/mission/client : AgentClient et M1ProvisioningApi utilisent agent-service ; M6Client utilise AnomalyDetection.
- Les propriétés m1.base-url et m6.base-url sont vides par défaut. Un override explicite reste possible pour les tests ; ne pas le définir en démonstration Eureka.
- config/OrchestrationExecutorConfig conserve l'identité sur le worker asynchrone puis la nettoie.
- service/OrchestratorClient transmet le secret technique dans Authorization et le JWT utilisateur dans X-M1-Authorization.
- ai-engine/main.py vérifie le pont ; m1_access.py garde le JWT dans un ContextVar limité à l'appel, recherche M1 dans Eureka ; workflow.py exécute les étapes. Aucun JWT utilisateur dans la base, le corps du workflow ou les checkpoints.
- producer/MissionProducer publie la notification à la création ; le consommateur est dans Backend/EventLogging.
- Gateway : /m3/** et /m1/** retirent le premier segment, afin de distinguer leurs /api/executions. Les routes historiques M3 sont conservées.
- Frontend : les API M3 utilisent /m3, proxy vers Gateway 8089. Les accès M1 utiles à la session passent également par Gateway ; les exécutions M1 utilisent le préfixe /m1.

## Démarrage local sans Docker

Démarrer MySQL, Keycloak, Eureka, RabbitMQ et la Gateway. Démarrer aussi M1 et M6 pour les appels réels.
Depuis Backend/m3-mission-service :

```powershell
./Start-M3.ps1
# Pour recharger uniquement les processus M3 / Python identifiés sur leurs ports :
./Start-M3.ps1 -Restart
```

Le lanceur utilise Maven du PATH ou celui d'IntelliJ, et ai-engine/.venv. Il lance le moteur en mode réel, active les profils m1,eureka,rabbitmq,keycloak et partage un secret aléatoire conservé hors Git dans LOCALAPPDATA/EvolutionLab/m3/bridge.json.
Les journaux sont dans Backend/m3-mission-service/logs. L'adresse /actuator/health ne donne UP que si les dépendances surveillées, dont le moteur, sont disponibles. Le statut distant Eureka est exclu du calcul pour éviter une autoréférence DOWN.
Les identifiants MySQL restent dans l'environnement ou le fichier application-local.properties ignoré par Git.
Pour préparer un autre PC : créer ai-engine/.venv et installer requirements.lock.txt ; aucun dossier .venv n'est livré dans Git.

## Vérifications pour la prof

1. Eureka : M3, M1 et M6 UP.
2. Swagger : http://localhost:8089/swagger-ui.html, choisir M3 ; document http://localhost:8089/docs/m3. Le schéma est accessible avant connexion ; les API métier restent protégées. Serveur API `/m3`. Dans Authorize, utiliser `keycloakLogin` (Authorization Code avec PKCE, client public `ai-lab-frontend`, scope `openid`) ou coller un JWT valide dans `keycloakBearer`, sans le préfixe Bearer. Le navigateur doit autoriser la fenêtre de connexion. Le callback déclaré dans Keycloak est `http://localhost:8089/swagger-ui/oauth2-redirect.html`.
3. Importer M3-Validation.postman_collection.json, saisir les variables privées uniquement localement et choisir les dossiers.
4. Démontrer 200 sur le schéma, 401 sans JWT sur `/api/missions`, 403 avec USER sur `PUT /api/orchestration-settings`, puis le CRUD et le catalogue M1 avec un JWT USER.
5. Démontrer Run avec un agent et une version actifs possédés par le compte utilisateur. 202 signifie accepté, pas terminé. Vérifier status, metricsSource, finalResult et publicationStatus.
6. EventLogging : notification contenant le nom de la mission créée. La consommation de missionQueue ne signifie pas ingestion dans le KAG Python M7.
7. Panne M1/M6 : échec explicite ou publication en attente, jamais de résultat simulé de remplacement.

## Limites et responsabilités

- Un contrôle M6 source RULE est un contrôle par règles réel, pas une exécution Isolation Forest. Le modèle avancé dépend du moteur propre à M6.
- Sans identité utilisateur après un redémarrage, les contrôles automatiques M6 requièrent un client OAuth2 technique explicitement configuré ; ils restent en attente sinon.
- Le mode automatique nécessite un routeur M1 actif, accessible au compte appelant, configuré par ai.router-agent-id / ai.router-version-id. Les comptes, quotas et clés des fournisseurs restent gérés par M1.
- Les fichiers Docker n'ont pas été modifiés dans cette correction.
