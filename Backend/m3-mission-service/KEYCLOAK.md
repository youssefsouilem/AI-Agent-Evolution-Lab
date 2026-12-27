# M3 et le Keycloak commun

M3 utilise le realm partagé `ai-lab`, comme M4. Aucun serveur Keycloak supplémentaire n'est créé.

## Activer la sécurité

Dans IntelliJ, configuration de lancement de `MissionApplication`, renseigner les profils actifs :

```text
m1,eureka,keycloak
```

Le profil `keycloak` doit être placé après les autres profils. Il active par défaut la vérification JWT.
La variable `SECURITY_ENABLED` permet de choisir explicitement le mode, comme dans M4.
Le mode sans sécurité doit rester réservé au développement local.

Variables de configuration (aucun secret nécessaire pour vérifier les signatures) :

```text
SECURITY_ENABLED=true
KEYCLOAK_ISSUER_URI=http://localhost:8180/realms/ai-lab
KEYCLOAK_AUDIENCE=m3-mission-service
```

## Fichiers concernés

- `pom.xml` : dépendance OAuth2 Resource Server déjà présente.
- `config/SecurityConfig.java` : signature, expiration, issuer, audience et rôles du JWT.
- `service/MissionAccess.java` : identité issue du jeton et accès aux missions du propriétaire.
- `application-keycloak.properties` : activation de l'intégration sécurisée.

Les rôles `user` et `admin` du realm deviennent `ROLE_USER` et `ROLE_ADMIN`.
Les routes d'administration exigent ADMIN. Un utilisateur ne peut pas usurper l'identité d'un autre en envoyant des en-têtes de développement.

## Tester dans Postman

1. Obtenir un nouveau jeton du realm `ai-lab` contenant le rôle `user` ou `admin` et l'audience `m3-mission-service`.
2. Appeler `GET http://localhost:8083/api/missions` sans jeton : 401 attendu.
3. Ajouter `Authorization: Bearer <access_token>` : 200 attendu (seules les missions accessibles à cette identité sont listées).
4. Refaire l'appel via `http://localhost:8089/api/missions` : même protection.
5. Avec USER, appeler une route d'administration : 403 attendu.

Le client commun `ai-lab-frontend` doit inclure l'audience M3 dans les jetons ; le fichier de realm du projet contient ce mapper.
Le client technique de vérification permet les tests d'API, mais ne remplace pas la connexion d'un utilisateur dans le frontend.
Les anciennes missions du compte de développement ne sont pas automatiquement transférées au compte Keycloak.

Le frontend doit envoyer son jeton avant d'activer ce profil sur le serveur qu'il utilise : des appels sans jeton seront refusés.

## Appels de M3 vers M1

Le client Feign du catalogue transmet le JWT authentifié de l'appelant pour la liste des agents, le détail et les versions.
Le JWT de l'utilisateur est prioritaire sur `m1.bearer-token`. Sans utilisateur authentifié, le jeton technique configuré reste utilisable.
Le client de création automatique transmet déjà explicitement le JWT de l'appelant.
Les jetons ne sont pas ajoutés aux entités ou aux journaux.

Le moteur Python possède un mécanisme séparé : ses appels vers M1 utilisent `M1_BEARER_TOKEN`.
Cette configuration doit être fournie et renouvelée si M1 exige une authentification ; la transmission Feign ne couvre pas les appels Python.

## Swagger

Avec un jeton ADMIN valide, ouvrir `/swagger-ui/index.html`, cliquer sur **Authorize** et coller uniquement la valeur du jeton JWT.
Swagger ajoute alors l'en-tête Bearer aux requêtes. Les pages Swagger sont réservées au rôle ADMIN lorsque la sécurité M3 est active.

## Appels sécurisés M3 vers M6

Le client Feign `M6Client` possède un intercepteur limité à M6.

- Contrôle manuel avec une identité authentifiée : transmet le JWT utilisateur. Ce jeton doit contenir l'audience et les rôles demandés par M6.
- Contrôle automatique dans le worker ou après redémarrage : obtient un jeton `client_credentials`, conservé uniquement en mémoire et renouvelé avant expiration. Il ne dépend pas de la session du navigateur.
- Client technique non configuré en mode sécurisé ou Keycloak indisponible : aucun appel anonyme ; le résultat reste `PENDING_MONITORING`.
- Réponse 401/403 de M6 : le résultat n'est pas approuvé, il reste en attente de contrôle.

Configurer ces variables dans la configuration de lancement locale (jamais dans Git) :

```text
M6_OAUTH2_TOKEN_URI=http://localhost:8180/realms/ai-lab/protocol/openid-connect/token
M6_OAUTH2_CLIENT_ID=<client-technique-autorise-par-M6>
M6_OAUTH2_CLIENT_SECRET=<secret-local>
```

Le client technique doit avoir les comptes de service activés, uniquement les rôles nécessaires à `POST /api/anomaly-checks`, et l'audience attendue par M6. Ces valeurs sont à confirmer avec le responsable M6.
Il ne faut pas utiliser le compte de récupération administrateur pour les communications entre services.

La copie M6 disponible dans ce dépôt ne déclare pas encore de sécurité JWT. Les tests M3 couvrent un endpoint HTTP M6 exigeant un jeton, un appel depuis un worker sans session, le cache du jeton et les erreurs d'authentification. Cela ne remplace pas la validation avec la version sécurisée de M6 de l'équipe.
