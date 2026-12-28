# Comparaison du projet avec les ateliers de la prof

## Corrections appliquées après cet audit

Les constats ci-dessous décrivent l'état observé avant correction. Depuis : les réponses REST M3 utilisent des DTO et des Mapper, le profil Gateway `tp-random` et son test ont été ajoutés, la collection Postman contient un dossier Client Credentials et M7 expose `/info` déclaré dans Eureka. Consulter [le guide de démonstration](ATELIERS-DEMONSTRATION.md) pour l'état corrigé et les preuves réalisées. Les captures multi-instances du TP ne sont pas produites automatiquement par ces changements.

## Périmètre et conclusion

Comparaison des documents transmis avec le code local de M3 et de l'infrastructure commune : REST/ZIP JobBoard, Eureka, Actuator, Gateway, OpenFeign, RabbitMQ et Keycloak. Les autres ateliers présents dans Downloads, concernant d'autres matières, ne font pas partie de ce contrôle. Docker est exclu conformément à la demande de l'étudiante.

Le projet reprend les mécanismes principaux des TP. Il n'est pas une reproduction exacte de tous leurs fichiers et livrables. Ce contrôle est une lecture du code et des consignes ; il ne remplace pas une nouvelle exécution de chaque manipulation du TP. Les captures intégrées aux documents Word ne sont pas toutes décrites par leur texte extrait ; leurs réglages visuels ne sont donc pas certifiés ici.

## 1. API REST et ZIP fourni

Sources : Workshop1_API_REST_JobBoard (1).pdf, pages 1–5 ; BackEndRestFul_SpringBoot (1).zip, JobController, JobService et JobMapper.

**Respecté :** packages controller, service, repository, entity, dto, exception ; injection par constructeur ; JpaRepository ; @RestController, @RequestMapping, @Valid ; POST 201 avec Location, GET/PUT 200, DELETE 204 ; erreurs 400/404/409 avec ProblemDetail et gestion centralisée. Fichiers : MissionController.java, MissionService.java, MissionRepository.java, MissionRequest.java, ApiExceptionHandler.java.

**Écart réel de structure :** dans le ZIP, JobService renvoie JobResponse et utilise JobMapper. Dans M3, MissionController et MissionService renvoient encore Mission ou Page<Mission> ; le mapping entrant est une méthode apply() du service. Un DTO d'entrée existe, mais le schéma Response DTO + Mapper n'est pas appliqué partout.

Pour reproduire cette structure, créer MissionResponse et MissionMapper, conserver les mêmes champs JSON nécessaires au frontend et convertir les réponses aux frontières de l'API. Inventorier aussi les réponses d'exécution et de workflow avant de refactoriser. Le TP REST lui-même demande d'explorer le backend fourni, pas de recopier toutes les ressources JobBoard dans le projet métier.

## 2. Eureka

Source : Atelier_Eureka_server_Part1 (2).pdf, pages 2–7.

**Respecté pour Java :** Backend/eureka-server possède @EnableEurekaServer, port 8761 et register-with-eureka=false/fetch-registry=false. M3 possède le starter client, @EnableDiscoveryClient, spring.application.name et defaultZone ; le profil eureka active l'enregistrement et la lecture du registre. Le TP précise que l'annotation client est facultative sur les versions récentes, mais M3 la conserve.

**Démonstrations non prouvées par cette lecture :** plusieurs instances et captures README demandées dans l'atelier. Un nom ou un port adapté au projet n'est pas un écart de méthode.

**Python :** M7 utilise py-eureka-client, le lifespan FastAPI, health_check_url et stop_async. Il ne fournit pas explicitement status_page_url ni de route /info dans app/main.py : écart par rapport à la combinaison des ateliers Eureka et Actuator. Le moteur Python interne de M3 découvre M1 mais n'est pas lui-même enregistré ; ne pas le présenter comme un microservice Python autonome conforme à toutes les tâches du TP Eureka.

## 3. Actuator

Source : Atelier_Observabilite_Actuator_Part2.pdf, pages 2–5.

**Respecté dans M3 :** starter Actuator, exposition health/info/metrics/loggers, management.info.env.enabled, info.app.*, eureka.client.healthcheck.enabled dans le profil eureka, URLs /actuator/info et /actuator/health. OrchestratorHealthIndicator contrôle réellement la disponibilité du moteur.

**Adaptation :** les détails de santé sont réservés au rôle ADMIN au lieu de show-details=always, et l'indicateur composite de découverte est exclu pour éviter la réinjection du statut distant dans sa propre santé. Les contrôles DB, RabbitMQ lorsque activé, et moteur restent présents.

**À démontrer séparément :** changement de niveau des logs, lecture des métriques et passage DOWN puis UP lors d'une panne. Leur présence dans la configuration ne prouve pas la réalisation de toutes les manipulations du TP.

## 4. Gateway

Source : Implementation_API_Gateway (3).docx, parties 2, 3 et 4.

**Même méthode autorisée :** ApiGatewayApplication.gatewayRoutes(RouteLocatorBuilder) est un @Bean RouteLocator dans la classe principale, comme la méthode 1 du TP. Les routes M3 utilisent lb://m3-mission-service et Eureka. Le filtre StripPrefix adapte /m3/api/... à /api/... et évite les collisions entre modules. Le portail Swagger commun et la documentation M3 sont configurés.

**Manque si le rendu de cet atelier doit être reproduit entièrement :** aucune configuration RandomLoadBalancer/@LoadBalancerClient trouvée dans la Gateway ; pas de preuve nouvellement produite de l'algorithme par défaut avec plusieurs instances, ni du test Random demandé pour un seul service. Ces exercices ne sont pas des prérequis techniques pour que M3 fonctionne ; ils sont bien demandés comme livrables dans ce TP.

**Hors M3, attention :** l'ancienne route /api/events reste en URL fixe, et Vite envoie encore certains appels M4/M6 directement à leurs ports. On ne peut donc pas certifier « toute l'application passe déjà par la Gateway ». Les routes M3 corrigées y passent.

Le Circuit Breaker est explicitement un bonus facultatif non noté dans le document ; son absence n'est pas un manque obligatoire du TP.

## 5. OpenFeign

Source : Atelier_OpenFeign_structure_originale (2).pdf, pages 3–6.

**Structure du TP conservée pour le catalogue M1 :** @EnableFeignClients dans MissionApplication ; AgentDTO simple sans @Entity ni repository M1 ; AgentClient dans client avec findAll()/findById(), @FeignClient et mappings REST ; injection @Autowired dans AgentCatalogService ; exposition dans AgentCatalogController. La liste des versions est un ajout métier.

**Adaptation expressément prévue page 4 :** une URL explicite n'est pas obligatoire avec Eureka/LoadBalancer. Les noms agent-service et AnomalyDetection correspondent au projet. Les configurations JWT et les erreurs d'indisponibilité sont des ajouts.

**Différence à savoir expliquer :** l'exécution des agents passe par Python avec HTTP, pas par Java/Feign. Seuls les appels Java concernés suivent Feign. Ne pas dire que toute la chaîne M3–M1 utilise OpenFeign. Les favoris JobBoard ne sont pas une fonctionnalité à recopier : M3 conserve les identifiants des agents/versions dans ses étapes, sans lire la base M1.

## 6. RabbitMQ

Source : Atelier_RabbitMQ (2).pdf, pages 3–8.

**Très proche du code fourni :** spring-boot-starter-amqp dans M3 et EventLogging ; mêmes propriétés de connexion ; MissionProducer @Service avec RabbitTemplate injecté par constructeur ; envoyerNotification(String) appelle convertAndSend("missionQueue", message) ; MissionService.create() sauvegarde puis publie le texte. EventLogging/config/RabbitMQConfig déclare une Queue durable et consumer/MissionConsumer écoute avec @RabbitListener et recevoirNotification(String), puis affiche la notification.

Les noms Job/jobQueue deviennent Mission/missionQueue ; EventLogging joue le rôle du consommateur Candidat du TP. Aucun DTO JSON supplémentaire n'est nécessaire pour cette notification texte. Les paramètres sont externalisés et l'activation dépend du profil rabbitmq.

**Distinction importante :** EventLogging Java n'est pas M7 Python/KAG. Cette notification console ne prouve pas une ingestion RabbitMQ par M7. Le TP demande aussi de montrer Ready lorsque le consommateur est arrêté puis la consommation à son retour ; conserver une preuve de cette démonstration pour le rendu.

## 7. Keycloak

Source : Atelier_Keycloak_Gateway_ (1).docx, SecurityConfig et test Postman.

**Même méthode de sécurité :** Gateway/SecurityConfig avec @Configuration, @EnableWebFluxSecurity, SecurityWebFilterChain, csrf désactivé et oauth2ResourceServer(...jwt...). issuer-uri pointe sur le realm commun ai-lab. Le nom du realm et les ports adaptés au projet ne sont pas des erreurs de méthode.

**Différence réelle du test :** le TP demande OAuth2 Client Credentials dans Postman avec client confidentiel et authentification Basic. La collection M3 préparée utilise password pour obtenir un JWT USER/ADMIN. Le frontend utilise un flux navigateur avec PKCE. Le test Postman n'est donc pas identique à celui de la prof. Le code M6AccessTokenProvider prévoit client_credentials pour un compte technique, ce qui ne constitue pas une démonstration Postman réalisée.

Pour un rendu strict, ajouter un test Client Credentials séparé, avec un client de service et ses rôles, sans remplacer l'identité utilisateur du frontend. Aucun secret n'est à exporter avec la collection. Les dépendances du document ciblent Spring Boot 4 ; les noms de starters de la Gateway Boot 3 doivent rester compatibles avec sa version, sans recopier les doublons du document Word.

## Priorités pour une conformité plus stricte

1. Généraliser Response DTO + Mapper aux réponses M3 pour suivre le ZIP de référence.
2. Ajouter la démonstration Postman Client Credentials demandée dans le TP Keycloak.
3. Préparer les preuves multi-instances, algorithme par défaut et Random si les livrables complets du TP Gateway sont exigés.
4. Compléter M7 avec /info et status_page_url si M7 est utilisé pour démontrer le TP Python/Eureka/Actuator.
5. Préparer les captures et manipulations demandées ; distinguer présence du code, test réalisé et livrable remis.

Ce rapport ne change aucun code applicatif. Il ne certifie pas la conformité de M1, M4, M5 et M6 ligne par ligne ; ils appartiennent à d'autres modules de l'équipe. Il indique les écarts communs observés qui affectent une affirmation globale de conformité.
