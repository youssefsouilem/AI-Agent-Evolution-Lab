# Liaison réelle M3–M6

## Démarrage local

Depuis la racine du dépôt, lancer chaque commande dans un terminal distinct.
Eureka doit déjà être disponible sur `http://localhost:8761` et M1 sur `http://localhost:8081`.

```powershell
cd Backend/AnomalyDetection
.\mvnw.cmd spring-boot:run
```

```powershell
cd Backend/m3-mission-service/ai-engine
.\Start-M1Integration.ps1
```

```powershell
cd Backend/m3-mission-service
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=m1,eureka,m6"
```

```powershell
cd Frontend
npm run dev -- --port 5174
```

M6 écoute sur 8086 et M3 sur 8083. Le frontend local passe par les proxys Vite.
Pour une autre machine M6, définir `M6_BASE_URL` avant le démarrage de M3.
Le profil `m6` active les appels réels. Le profil réel `m1` les active également par défaut ; `M6_ENABLED=false` reste une désactivation explicite pour un essai isolé. Le profil de démonstration conserve la simulation.

## Contrat et fichiers

- `client/M6Client.java` : interface OpenFeign pour `POST /api/anomaly-checks`.
- `dto/M6CheckRequest.java` et `dto/M6CheckResponse.java` : contrat natif de M6.
- `service/M6MonitoringClient.java` : métriques lues dans la base M3, contrôle de chaque étape exécutée et agrégation.
- `service/MonitoringService.java` : distinction entre M6 réel et simulation explicite.
- `service/PublicationService.java` : contrôle automatique après exécution réelle, approbation/blocage/attente.
- `application-m6.properties` : activation et délais OpenFeign.
- `Frontend/.../ExecutionDiagnostic.jsx` : diagnostic, nombre d'étapes et méthode de contrôle.
- `Frontend/.../EnginePage.jsx` : disponibilité et test du moteur Python lorsque celui-ci est présent.

La première tentative équivaut à zéro reprise. M3 traduit `COMPLETED` en `SUCCESS` et M6 traduit sa gravité `NONE` en `NORMAL` côté M3. Les étapes de contrôle, ignorées et annulées ne produisent pas de mesure d'agent. Les métriques envoyées par le navigateur ne remplacent jamais celles enregistrées en base. Un diagnostic incomplet, incohérent ou indisponible n'autorise pas la publication.

## Vérification

1. Ouvrir `http://localhost:5174`, créer ou ouvrir une mission avec de vrais agents M1, puis lancer Run.
2. Attendre « Résultat approuvé par M6 » ou le diagnostic de blocage.
3. Ouvrir Monitoring → Vérifications : chaque étape d'agent contrôlée apparaît avec l'identifiant d'exécution M3.
4. `POST http://localhost:8083/api/executions/{id}/evaluate` relance explicitement le contrôle.
5. Si M6 est arrêté, le résultat reste `PENDING_MONITORING`. Redémarrer M6 puis utiliser « Vérifier avec M6 ».

## Limite actuelle du moteur IA M6

Le code Python et le modèle Isolation Forest n'ont pas été trouvés dans `origin/develop` ni dans les copies locales examinées. M6 reste opérationnel avec ses règles ; son diagnostic porte alors `assessmentSource=RULE`. Cela contrôle les métriques techniques, pas la justesse du contenu produit par le LLM.

Récupérer le moteur et son modèle auprès du responsable M6, le démarrer, puis définir `ANOMALY_ENGINE_URL` pour M6. Le client de l'équipe attend notamment `GET /health`, `GET /model/info` et `POST /score`. Ne pas remplacer ce moteur par des réponses fictives. La page « Moteur de détection » signale son absence.

## Gateway commune

La route M6 vise `lb://AnomalyDetection` et accepte `/api/anomaly-checks/**`, `/api/anomaly-engine/**`, `/api/alerts/**` et `/api/model-versions/**`. La sécurité JWT existante reste active. Un appel à la Gateway doit fournir un jeton accepté par sa configuration Keycloak. La liaison locale M3–M6 utilise directement l'API M6 ; elle ne dépend pas du jeton de la Gateway.

## Tests

```powershell
cd Backend/m3-mission-service
.\mvnw.cmd test
```

Les tests couvrent le contrat HTTP OpenFeign, les métriques réellement persistées, les états de réussite/échec, le nombre de reprises, les étapes ignorées, l'agrégation de plusieurs diagnostics, les réponses incompatibles, les erreurs M6 et le retrait d'une ancienne approbation après un contrôle échoué.
