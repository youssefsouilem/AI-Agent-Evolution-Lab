# Gateway commune et M7

La Gateway existante du dépôt est dans Backend/api-gateway, port 8089.
Ne pas créer une seconde Gateway ou un second Eureka.

Dans ApiGatewayApplication.java, la route M7 est :

```java
.route("m7-analytics", r -> r.path("/m7/**")
    .filters(f -> f.stripPrefix(1))
    .uri("lb://m7-analytics-service"))
```

Le client Python s'enregistre avec ce nom dans Eureka sur 8761.
La Gateway valide le JWT ai-lab avant de transférer la requête ; M7 vérifie aussi les rôles et l'audience.
Autoriser http://localhost:5177 et http://127.0.0.1:5177 dans la configuration CORS de la Gateway.
Le frontend utilise M7_PROXY_TARGET=http://127.0.0.1:8089, puis ajoute le préfixe /m7 via le proxy Vite.

Test : GET http://localhost:8089/m7/api/history avec Authorization: Bearer <access_token>.
Sans jeton : 401. Avec USER : historique privé. Avec ADMIN et scope=platform : traces de la plateforme.
Un accès direct sur 8087 reste protégé par Keycloak.
