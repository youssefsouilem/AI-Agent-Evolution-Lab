# Structure des TP et démonstration

## M3 : mêmes couches que le ZIP de la prof

```text
tn/esprit/mission/
  controller/   MissionController, MissionExecutionController, MissionWorkflowController
  service/      MissionService, WorkflowService, MissionExecutionService
  repository/   MissionRepository et repositories des autres entités
  entity/       Mission, MissionStep, MissionExecution...
  dto/          MissionRequest, MissionResponse, MissionStepResponse...
  mapper/       MissionMapper, MissionStepMapper, MissionExecutionMapper...
  client/       AgentClient, M1ProvisioningApi, M6Client
  producer/     MissionProducer
  config/       SecurityConfig, OpenApiConfig, OrchestratorHealthIndicator...
  exception/    ApiExceptionHandler
```

Le contrôleur reçoit un DTO validé et appelle le service. Le service gère les règles et utilise le repository pour sa propre base. Le Mapper convertit l'entité en DTO de réponse. Les réponses de workflow utilisent aussi des DTO pour les étapes et les connexions. Les opérations internes d'orchestration peuvent conserver les entités ; elles ne sont plus retournées directement par les contrôleurs concernés. Les noms JSON utilisés par le frontend sont conservés et vérifiés par ResponseContractTest.

Pour la communication Feign : ouvrir `AgentDTO`, `AgentClient`, `AgentCatalogService`, puis `AgentCatalogController`, dans cet ordre. Pour RabbitMQ : ouvrir `MissionService.createEntity`, `producer/MissionProducer`, puis `Backend/EventLogging/.../config/RabbitMQConfig` et `consumer/MissionConsumer`. Le producteur publie toujours un String, comme le TP.

## M7 : correction Eureka et Actuator Python

Fichier : `Backend/m7-analytics-service/app/main.py`.

- Au démarrage : `eureka.init_async`, port de l'instance, URL `/health` et URL `/info`.
- À l'arrêt : `eureka.stop_async`.
- `GET http://localhost:8087/info` : nom, version et description, sans identifiants ni clés.
- `GET http://localhost:8089/m7/info` : même endpoint via la Gateway.
- Le lien M7 dans Eureka ouvre `/info`.
- Swagger commun propose M7 via `/docs/m7`. Le schéma déclare `/m7` comme base et un jeton Bearer Keycloak pour les routes protégées. La page native `/m7/docs` utilise aussi le bon chemin de schéma.

Sur une installation préparée avec `.venv` et `.env`, `Start-Integration.ps1 -Port 8087` démarre le service avec le Keycloak commun et Eureka. Pour une seconde instance de démonstration, le paramètre `-Port` change également le port déclaré dans Eureka. Ne pas lancer deux serveurs sur le même port.

## Test Postman identique au flux du TP Keycloak

Importer `M3-Validation.postman_collection.json`. Le dossier **5 - TP Keycloak : Client Credentials** contient les deux requêtes :

1. POST au token endpoint du realm `ai-lab`, formulaire `grant_type=client_credentials`, authentification HTTP Basic.
2. GET `/m3/api/missions` via la Gateway avec le jeton obtenu.

Renseigner `service_client_id` et `service_client_secret` uniquement dans l'environnement local de Postman. Le client confidentiel doit autoriser les comptes de service et avoir les rôles/audiences nécessaires. Ne jamais exporter les secrets et jetons. Les dossiers USER/ADMIN restent distincts : un compte technique n'est pas l'utilisateur du frontend. Une réponse 200 à ces deux requêtes a été constatée avec le compte technique local existant.

## Atelier Gateway : Round Robin et Random

Par défaut, la Gateway conserve Round Robin. Pour l'exercice uniquement, depuis `Backend/api-gateway`, arrêter l'instance existante puis lancer :

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=tp-random"
```

Le profil active `TpLoadBalancerConfig` : `@LoadBalancerClient` vise uniquement `m3-mission-service`. `M3RandomLoadBalancerConfig`, placé hors du scan principal, fournit `RandomLoadBalancer` dans le contexte enfant de M3. Les autres services gardent leur stratégie par défaut.

Pour observer une répartition réelle, lancer deux instances M3 sur des ports distincts, avec le même nom de service, et attendre qu'elles soient visibles `UP` dans Eureka. Effectuer une série de GET authentifiés via la Gateway et relever les destinations dans les logs. Une instance seule ne permet pas d'observer une répartition. Le test automatisé `TpLoadBalancerTest` vérifie le choix des stratégies avec et sans profil ; il ne remplace pas la capture de la manipulation multi-instances demandée dans le TP.

## Vérifications réalisées après correction

- 103 tests Java M3 réussis (suite complète de 102 tests puis vérification ciblée après ajout du contrôle de date), dont compatibilité JSON des DTO et notification après sauvegarde.
- 8 tests Gateway réussis, dont isolation de Random au seul service M3.
- 32 tests Python M7 réussis, dont URLs Eureka et arrêt du client.
- M7 `/info` : 200 ; registre Eureka : M7 `UP`, lien `/info` et santé `/health` corrects.
- Client Credentials : jeton 200, accès M3 via Gateway 200.
- KAG M7 réel via Gateway, question sur la mission 83 : 200, six preuves, parcours de graphe identifié ; aucune réponse de démonstration substituée.

Les captures de présentation restent à réaliser pendant la démonstration. Le moteur interne Python M3 n'est pas transformé en microservice Eureka autonome. Les adaptations de noms, ports, ressources métier et flux de connexion navigateur sont expliquées ; le projet n'est pas une copie du domaine JobBoard. Aucun fichier Docker n'a été changé. Ces corrections sont regroupées sur la branche dédiée feat/m3-m7-conformite-tp ; leur intégration passe par une pull request.
