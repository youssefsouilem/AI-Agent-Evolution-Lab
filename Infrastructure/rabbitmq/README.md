# RabbitMQ commun - atelier de notifications

Un seul broker sert les microservices de l'équipe. Ce dossier contient sa configuration et ses commandes de démarrage, pas un nouveau microservice Spring Boot.

## Correspondance avec le workshop

| Workshop Job / Candidat | Projet AI-Agent-Evolution-Lab |
| --- | --- |
| `JobService.create()` sauvegarde puis envoie | `MissionService.create()` sauvegarde puis envoie |
| `producer/JobProducer.java` | `Backend/m3-mission-service/src/main/java/tn/esprit/mission/producer/MissionProducer.java` |
| `convertAndSend("jobQueue", message)` | `convertAndSend("missionQueue", message)` |
| `config/RabbitMQConfig.java` dans Candidat | `Backend/EventLogging/src/main/java/com/example/eventlogging/config/RabbitMQConfig.java` |
| Queue durable `jobQueue` | Queue durable `missionQueue` |
| `consumer/JobConsumer.java` | `Backend/EventLogging/src/main/java/com/example/eventlogging/consumer/MissionConsumer.java` |
| `recevoirNotification(String message)` | Même méthode et notification console |

La dépendance `spring-boot-starter-amqp` est présente dans les deux `pom.xml`, sans version explicite. Le message est du texte : aucun DTO RabbitMQ, convertisseur JSON personnalisé ou contrôleur REST supplémentaire n'est ajouté. La création passe par le contrôleur de missions existant, `POST /api/missions`. Les entités et DTO REST restent inchangés.

Seuls les noms métier et packages sont adaptés. Le profil `rabbitmq` active l'appel dans M3 (`notifications.enabled=true`) ; sans activation, les essais isolés de M3 continuent sans broker. Ce drapeau n'est pas une étape du workshop : il permet de conserver les autres modes du projet.

## Démarrer sur ce PC Windows

Erlang est installé dans `C:\Program Files\Erlang OTP`. RabbitMQ 4.4.2 est installé hors du dépôt, dans `%LOCALAPPDATA%\Programs\RabbitMQ\rabbitmq_server-4.4.2`. Ses données et journaux se trouvent dans `%LOCALAPPDATA%\EvolutionLab\RabbitMQ`. Les deux scripts utilisent des variables de processus et ne modifient pas le PATH Windows.

Depuis la racine du dépôt :

```powershell
# 1. Broker commun avec plugin de gestion activé.
.\Infrastructure\rabbitmq\Start-RabbitMQ.ps1
```

Le script détecte automatiquement les versions installées sous `C:\Program Files\RabbitMQ Server` ou `%LOCALAPPDATA%\Programs\RabbitMQ`. Pour indiquer un autre emplacement, ajouter `-RabbitHome "C:\chemin\rabbitmq_server-x.y.z"`. Si le service Windows RabbitMQ tourne déjà sans l'interface web, le script active le plugin de gestion et redémarre le service ; dans ce cas, lancer PowerShell en administrateur.

Dans un deuxième terminal, démarrer le consommateur en premier pour déclarer la queue :

```powershell
# 2. EventLogging, consommateur de notifications, port 8097.
.\Backend\m3-mission-service\mvnw.cmd -f Backend/EventLogging/pom.xml spring-boot:run "-Dspring-boot.run.profiles=rabbitmq"
```

Puis, dans un troisième terminal :

```powershell
# 3. M3 producteur : ajouter rabbitmq aux profils d'intégration existants.
cd Backend/m3-mission-service
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=m1,eureka,m6,rabbitmq"
```

Eureka, M1, M6 et le moteur LangGraph se démarrent comme décrit dans `docs/m3/INTEGRATION-M6.md`. Le profil d'atelier EventLogging ne nécessite pas MongoDB, car il affiche seulement le texte dans sa console. Son projet Gradle existant est conservé ; le `pom.xml` permet aussi le lancement Maven demandé dans le workshop.

Le workshop utilise un service Windows (`rabbitmq-service start`). Ici, le script lance le même broker en mode détaché, sans installer de service Windows. Pour l'arrêter :

```powershell
.\Infrastructure\rabbitmq\Stop-RabbitMQ.ps1
```

Interface RabbitMQ : http://localhost:15672 ; identifiants de démonstration locale de l'atelier : `guest` / `guest`. Le port 5672 est AMQP, pas une page web : l'ouvrir dans le navigateur affiche une réponse invalide, ce qui est normal. La configuration Windows écoute uniquement sur `127.0.0.1`.

Sur un autre PC, installer Erlang et RabbitMQ depuis les liens officiels ci-dessous, puis adapter `-RabbitHome` et `-ErlangHome` si les dossiers diffèrent. Ne pas copier les binaires dans Git.

## Tester depuis le frontend ou Postman

Créer une mission dans http://localhost:5174/missions/new, ou utiliser le POST existant :

```powershell
$mission = @{
    name = 'QA atelier RabbitMQ'
    objective = 'Rediger un rapport de test'
    selectionMode = 'MANUAL'
    maxAttempts = 1
    ownerId = 'dev-user'
} | ConvertTo-Json
Invoke-RestMethod http://localhost:8083/api/missions -Method Post -ContentType application/json -Body $mission
```

Console M3 : `Notification envoyée à RabbitMQ : Nouvelle mission disponible : QA atelier RabbitMQ`.
Console EventLogging : `NOUVELLE NOTIFICATION`, puis le même texte.
RabbitMQ → Queues and Streams → `missionQueue` : un consommateur connecté ; le compteur Ready peut rester à zéro après réception.

Pour le test asynchrone du workshop, arrêter uniquement EventLogging après sa première connexion, créer une autre mission et constater un message Ready. Redémarrer EventLogging : le texte apparaît et Ready revient à zéro.

Comme dans le workshop, l'envoi est appelé après `save()` pendant le traitement REST. La transaction MySQL et RabbitMQ ne sont pas atomiques. Une queue durable conserve sa définition ; elle ne constitue pas seule une garantie de livraison. Démarrer le consommateur avant de publier pour que la queue existe.

## Docker pour l'équipe

Le service unique `rabbitmq` est déclaré dans `Infrastructure/docker-compose.yml`. `compose.m3.yml` réutilise ce broker et ne crée plus de `m3-rabbitmq`.

```powershell
cd Infrastructure
docker compose --profile notifications -f docker-compose.yml up -d --build rabbitmq event-logging
```

Pour M3 en conteneur, utiliser ensemble `docker-compose.yml` et `compose.m3.yml` dans le même projet Compose ; définir `M3_NOTIFICATIONS_ENABLED=true` dans `.env.m3`. Le nom d'hôte interne est `rabbitmq`. Le profil Compose `notifications` démarre EventLogging. Les deux ports hôtes RabbitMQ restent limités à `127.0.0.1`. L'installation Windows et le conteneur sont deux modes alternatifs : un seul doit occuper les ports 5672 et 15672.

Les notifications texte de cet atelier sont distinctes de l'outbox JSON de fin d'exécution déjà présente dans M3 (`EVENTS_ENABLED`). Il n'est pas nécessaire d'activer cette outbox pour tester `missionQueue`.

Sources d'installation : https://www.rabbitmq.com/docs/install-windows-manual et https://www.rabbitmq.com/docs/which-erlang.
