# Démonstration réelle M3 → RabbitMQ → M7 → MongoDB

## Parcours

1. Swagger appelle `POST http://localhost:8089/m3/api/missions` avec un JWT Keycloak.
2. `MissionService.createEntity()` sauvegarde la mission et appelle `MissionEventPublisher.enqueueCreated()` dans la même transaction MySQL.
3. L'événement `MISSION_CREATED` est conservé dans `mission_event_outbox` avec un identifiant stable, le propriétaire et `mission:<id>` comme corrélation. L'objectif de la mission n'est pas copié dans le message.
4. `MissionEventPublisher.publishPending()` publie un message persistant dans l'exchange topic `mission.events`, clé `mission.lifecycle`. Il marque l'outbox publiée uniquement après confirmation du broker et absence de retour non routé. Un échec conserve l'événement pour une nouvelle tentative.
5. La file durable `m7.mission.events`, liée avec `mission.#`, appartient à M7. Elle ne concurrence pas `missionQueue`.
6. `app/services/rabbit_consumer.py` valide le message, appelle `EventService.ingest()` et confirme sa réception seulement après écriture MongoDB. Les messages invalides de la file M3 vont dans `m7.dead`; une panne MongoDB déclenche une reconnexion et une relivraison.
7. MongoDB contient l'événement dans `m7_event_logging.audit_event`, et ses relations dans `knowledge_node` et `knowledge_edge`.
8. Le propriétaire consulte `/m7/api/history`; l'administrateur consulte `/m7/api/audit`. Le KAG utilise ces preuves.

La notification texte du TP reste distincte : `MissionProducer` → `missionQueue` → `EventLogging/MissionConsumer`. Elle est envoyée après validation de la transaction et sa panne ne supprime pas la mission. Le journal structuré passe par l'outbox.

La collecte REST périodique de M7 reste disponible. Ses `MISSION_SNAPSHOT` sont des instantanés et ne remplacent pas les événements réels `MISSION_CREATED` reçus par RabbitMQ.

## Configuration

- M3 : profil `rabbitmq`, `events.enabled=true`, `spring.rabbitmq.*`. `Start-M3.ps1` démarre aussi le moteur Python nécessaire à la santé de M3 et à son statut Eureka.
- M3 Docker : `Infrastructure/compose.m3.yml` active `EVENTS_ENABLED`. Le compte du producteur doit pouvoir écrire dans `mission.events` (et dans `amq.default` pour l'ancienne notification). Le consommateur M7 déclare sa propre topologie.
- M7 : `.env` privé avec `RABBITMQ_ENABLED=true`, `RABBITMQ_HOST=localhost`, `RABBITMQ_PORT=5672`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD`, `MONGODB_URI=mongodb://localhost:27017`, `MONGODB_DATABASE=m7_event_logging`. Les noms de l'exchange et de la file sont documentés dans `.env.example`.
- Démarrage M7 : depuis `Backend/m7-analytics-service`, `./Start-Integration.ps1`.
- La migration idempotente `MissionOutboxSchemaMigration` rend `execution_id` nullable dans les anciennes tables MySQL : une création de mission précède son exécution. Aucune donnée n'est supprimée.
- `/health` M7 affiche `storage: MongoDB`, `ingestion: REST + RABBITMQ` et `rabbitmq: UP`. Une écoute indisponible donne `status: DEGRADED`.

## Refaire la démonstration

1. Démarrer MongoDB, RabbitMQ, Keycloak, Eureka, la Gateway, le moteur Python M3, M3 et M7.
2. Dans Swagger via la Gateway, choisir M3 et se connecter avec un compte utilisateur.
3. Créer une mission avec un nom reconnaissable; attendre `201` et noter son `id`.
4. Dans RabbitMQ, ouvrir `Queues and Streams` → `m7.mission.events`. `Consumers = 1`. Un compteur `Ready = 0` est normal si M7 a déjà traité le message.
5. Dans Compass, connexion `mongodb://localhost:27017`, ouvrir `m7_event_logging` → `audit_event` et filtrer :

   ```json
   {"source":"M3","type":"MISSION_CREATED","payload.missionId":97}
   ```

   Remplacer `97` par l'identifiant obtenu. L'événement doit contenir `owner_id`, `correlation_id` et `payload.missionId` corrects.

6. Dans Swagger M7, appeler `GET /api/history` avec le même utilisateur : réponse `200` contenant cet événement. `GET /api/audit` est réservé à ADMIN : USER reçoit `403`.
7. Poser au KAG : « Quels événements prouvent la création de la mission 97 ? ». Vérifier les preuves citées, pas seulement le texte de la réponse. Un fournisseur LLM disponible est nécessaire.

## Vérifications effectuées le 29 décembre 2026

- Mission **97** créée via Gateway : `201`, événement réel retrouvé dans MongoDB, propriétaire et corrélation conservés, graphe projeté, historique et audit ADMIN `200`, audit USER `403`, absence de jeton `401`.
- Relivraison AMQP du même événement : un seul document d'audit.
- Mission **98** créée pendant l'arrêt de M7 : `Consumers = 0`, `Ready = 1`, événement absent de MongoDB. Après redémarrage : `Consumers = 1`, `Ready = 0`, événement enregistré. Le KAG a répondu `200` en citant `MISSION_CREATED`.
- Résultats machine sans jetons ni mots de passe : `M3-M7-RABBITMQ-resultats.json`.

Ces essais ont été faits avec les services natifs sur Windows. La stack Docker n'a pas été relancée pendant cette validation. M1 et M6 étaient arrêtés : l'exécution complète d'agents et leur diagnostic M6 ne font pas partie de cette preuve de livraison.
