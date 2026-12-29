# Config Server — guide de l'équipe

Le Config Server (port **8888**) garde la configuration de tous les microservices au même endroit :
`Backend/config-server/src/main/resources/config/`

| Fichier | Lu par |
|---|---|
| `application.properties` | tous les microservices |
| `agent-service.properties` | M1 |
| `m2-mcp-security-service.properties` | M2 |
| `m3-mission-service.properties` | M3 |
| `m4-benchmark-service.properties` | M4 |
| `m5-optimization-service.properties` | M5 |
| `AnomalyDetection.properties` | M6 |

Le nom du fichier = `spring.application.name` du microservice. M7 (Python) n'est pas un client Spring.

**Jamais de mot de passe ni de clé dans ces fichiers : ils sont sur Git.**

## Ce qui est ajouté dans chaque microservice (M1 à M6)

Chacun peut ensuite mettre ses propres réglages dans son fichier du tableau ci-dessus.

### 1. Dépendance dans `pom.xml`
```xml
<dependency>
  <groupId>org.springframework.cloud</groupId>
  <artifactId>spring-cloud-starter-config</artifactId>
</dependency>
```

### 2. Activer le client

**M2, M5 et M6**, dans `application.properties` :
```properties
spring.cloud.config.enabled=true
spring.config.import=optional:configserver:${CONFIG_SERVER_URL:http://localhost:8888}
```

**M4** avait déjà une ligne `spring.config.import` (fichier `.env`). Ajouté à la **fin de cette ligne** :
```properties
,optional:configserver:${CONFIG_SERVER_URL:http://localhost:8888}
```

**M1**, dans `application.yml` : `spring.cloud.config.enabled: true`.

**M3**, dans `application.properties` : `spring.cloud.config.enabled=${CONFIG_CLIENT_ENABLED:true}`

`optional:` = si le Config Server est arrêté, le microservice démarre quand même avec ses valeurs locales.

### 3. Message de l'atelier
Dans la configuration locale : `welcome.message=Welcome to Mx` (en YAML pour M1), puis dans un contrôleur :
```java
@RestController
@RefreshScope
public class WelcomeController {
    @Value("${welcome.message}")
    private String welcomeMessage;

    @GetMapping("/welcome")
    public String welcome() { return welcomeMessage; }
}
```
`/welcome` est autorisé sans jeton dans la configuration de sécurité de chaque microservice.

### 4. Rafraîchir sans redémarrer
```properties
management.endpoints.web.exposure.include=health,info,refresh
```
`POST /actuator/refresh` est réservé au rôle ADMIN (M6 n'a pas encore de sécurité Keycloak).

## Tester
1. http://localhost:8888/m5-optimization-service/default : la configuration servie à M5
2. http://localhost:8085/welcome : le message vient du Config Server
3. Changer le message dans `config/m5-optimization-service.properties`, reconstruire et relancer le Config Server
4. `POST http://localhost:8085/actuator/refresh` avec un jeton ADMIN, puis revoir `/welcome`

## Dans Docker
Ajouter `-f Infrastructure/compose.config.yml` à la commande `docker compose`. Chaque microservice reçoit
`CONFIG_SERVER_URL=http://config-server:8888` et attend `config-server: condition: service_healthy`.
