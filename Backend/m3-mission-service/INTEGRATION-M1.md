# Connexion locale M1–M3

## Circuit

React → M3 (8083) → catalogue M1 (8081).
M3 → LangGraph (8093) → POST M1 /api/agents/{id}/execute.

M1 conserve ses agents dans H2 ; M3 conserve les missions et les références agent/version dans MySQL. Aucune lecture de la base H2 par M3.

## Démarrage

1. Démarrer M1 selon son propre README sur 8081. Sur le poste actuel, M1 expose son catalogue et des fournisseurs configurés. Les versions doivent être actives et accessibles à l’identité utilisée.
2. Depuis `Backend/m3-mission-service/ai-engine` :

```powershell
.\Start-M1Integration.ps1
```

Le script utilise la `.venv` propre au clone et active les appels réels. Installation initiale : voir le README Python.

3. Ouvrir `Backend/m3-mission-service` dans IntelliJ. Choisir la classe principale `tn.esprit.mission.MissionApplication` et le profil actif **m1**, plutôt que demo. Les identifiants MySQL restent dans la configuration locale ignorée par Git.

Depuis un terminal avec Maven :

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=m1"
```

Ou, après compilation :

```powershell
java -jar target/m3-mission-service-0.0.1-SNAPSHOT.jar --spring.profiles.active=m1
```

Arrêter une ancienne instance sur les mêmes ports avant de démarrer. Le profil m1 active le vrai catalogue et désactive les clients Eureka/Config pour ce lancement local ; M6, événements et sécurité restent réglés par leurs paramètres existants.

4. Ouvrir le frontend partagé, actuellement http://localhost:5174. Il transmet les appels M3 par `/m3-api` vers 8083.

## Adresse et authentification

Sur le même PC : `M1_BASE_URL=http://localhost:8081` pour Java et Python. Sur deux PC : utiliser l’adresse réseau de M1, qui doit être joignable sur 8081.

Quand M1 exige un JWT, fournir `M1_BEARER_TOKEN` au backend M3 ET au moteur Python, avec une identité autorisée à lire et exécuter les agents choisis. Ne pas mettre le token dans Git. Le mode dev actuel de M1 utilise son identité de développement existante ; ce n’est pas une intégration Keycloak de production et ce changement n’ajoute pas de propagation multi-utilisateur des JWT.

En Compose, utiliser les variables `M3_M1_ENABLED=true`, `M3_M1_MODE=real`, `M3_M1_BASE_URL` et éventuellement `M3_M1_BEARER_TOKEN` de `.env.m3`. Le token est transmis aux deux composants. Dans un réseau Compose commun, M1 est joignable par `http://agent-service:8081`.

## Contrat

- GET /api/agents : liste visible pour l’identité appelante.
- GET /api/agents/{id}/versions : versions, lorsque non imbriquées dans le catalogue.
- POST /api/agents/{id}/execute : `versionId`, `input` texte et `context` objet.
- M1 renvoie `COMPLETED`, `output`, `versionId`, les tokens et la durée. M3 normalise `COMPLETED` en `SUCCESS` à l’intérieur du graphe ; le statut M1 original est conservé sous `m1Status`.
- Un échec HTTP, une sortie vide ou une version différente produit FAILED. Pas de faux résultat mock en mode réel.

## Vérification du 25 novembre 2026

- 35 tests Python réussis.
- 49 tests Java réussis ; JAR construit après sélection explicite de la classe principale dans le pom.xml, car une ancienne classe principale reste présente dans le projet.
- Catalogue M1 réel lu par M3 : 9 agents, versions récupérées par HTTP.
- Mission de vérification 37 : agent 87, version 317, un seul appel. Exécution 1 COMPLETED, sortie OK, source des métriques MEASURED.
- Résultat réel affiché dans Chrome sur `/executions/37?run=1`, sans erreur JavaScript.

La publication finale reste PENDING_MONITORING tant que le contrôle réel M6 n’est pas activé/validé. La génération automatique libre exige un AI Router M1 configuré via AI_ROUTER_AGENT_ID et AI_ROUTER_VERSION_ID ; aucun agent ordinaire n’a été déclaré arbitrairement AI Router. Les anciens workflows utilisant les IDs du catalogue mock doivent être adaptés aux vrais agents/versions.

Aucun code M1 ou M6 n’a été modifié. La mission de test est conservée dans l’historique. Aucun secret n’est inclus dans ce guide.
