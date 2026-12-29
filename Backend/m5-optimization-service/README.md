# M5 - Optimisation des agents (Optuna)

[![M5 - Integration continue](https://github.com/youssefsouilem/AI-Agent-Evolution-Lab/actions/workflows/m5-ci.yml/badge.svg?branch=develop)](https://github.com/youssefsouilem/AI-Agent-Evolution-Lab/actions/workflows/m5-ci.yml)

M5 cherche automatiquement les meilleurs réglages d'un agent (créativité, longueur, style…). Il propose des réglages avec
**Optuna**, les fait noter par **M4**, puis vérifie le gagnant sur des questions jamais vues.

Responsable : Roua Ouerfelli

## En bref

| Élément | Valeur |
|---|---|
| Port | **8085** |
| Nom Eureka | `m5-optimization-service` |
| Base de données | **PostgreSQL** `m5` (tables créées par Flyway) |
| Moteur de recherche | **Optuna** (Python, FastAPI), port 8090 : `Backend/ai-services/optimization-engine` |
| API par la Gateway | http://localhost:8089/api/optimizations |
| Swagger par la Gateway | http://localhost:8089/swagger-ui.html, choisir **M5** |
| Technologies | Java 17, Spring Boot 3.3, OpenFeign, RabbitMQ, Keycloak, Config Server |

## Comment se passe une optimisation

1. L'utilisateur choisit un agent, une version de départ, un benchmark et les réglages à tester.
2. L'essai n°0 mesure les **réglages de départ** : c'est la référence.
3. Optuna propose de nouveaux réglages, M4 les note, et ainsi de suite. Un essai dont la sécurité est trop basse est rejeté.
4. **Vérification finale** : le meilleur essai et le départ sont testés 3 fois sur des questions jamais vues.
5. Le gain est dit **significatif** s'il dépasse 2 fois la variation normale entre les tests.
6. L'utilisateur peut appliquer le résultat : M5 crée une nouvelle version de l'agent dans M1.

La même **graine** donne les mêmes réglages proposés : la recherche est reproductible.

## Communication

| Avec | Comment | Pourquoi |
|---|---|---|
| M1 (`agent-service`) | OpenFeign, par son nom Eureka | agents, versions, réglages possibles, création d'une version |
| M4 (`m4-benchmark-service`) | OpenFeign, par son nom Eureka | benchmarks, lancer un test et lire sa note |
| Moteur Optuna | HTTP | demander des réglages (`ask`) et donner la note (`tell`) |
| M7 | RabbitMQ, exchange `m5.events` | journal des événements |

- **M1 ou M4 en panne** : l'essai est marqué en échec et l'étude continue. Après 3 échecs de suite, l'étude s'arrête et peut être relancée.
- **RabbitMQ en panne** : l'événement est gardé en base (table `event_outbox`) et envoyé plus tard.
- Événements : `OPTIMIZATION_CREATED`, `OPTIMIZATION_COMPLETED`, `OPTIMIZATION_FAILED`, `OPTIMIZATION_CANCELLED`, `OPTIMIZATION_APPLIED`.

## API

Toutes les routes demandent un jeton Keycloak (rôle `USER` ou `ADMIN`). Un utilisateur voit seulement ses optimisations.

| Méthode | Route | Rôle |
|---|---|---|
| POST | `/api/optimizations` | créer (elle démarre toute seule) |
| GET | `/api/optimizations` | lister |
| GET | `/api/optimizations/{id}` | détail |
| PUT | `/api/optimizations/{id}` | modifier, avant le démarrage seulement |
| PATCH | `/api/optimizations/{id}` | renommer |
| DELETE | `/api/optimizations/{id}` | supprimer |
| GET | `/api/optimizations/{id}/trials` | les essais |
| GET | `/api/optimizations/{id}/best` | la meilleure configuration |
| GET | `/api/optimizations/{id}/importance` | l'importance de chaque réglage (10 essais minimum) |
| POST | `/api/optimizations/{id}/apply` | appliquer le résultat dans M1 |
| POST | `/api/optimizations/{id}/cancel` | arrêter et garder les résultats |
| POST | `/api/optimizations/{id}/restart` | relancer une étude en échec |
| GET | `/api/optimizations/parameters` | réglages optimisables d'une version |
| GET | `/api/optimizations/refs/...` | listes des agents, versions et benchmarks |
| GET | `/api/optimizations/stats`, `/health`, `/outbox` | **ADMIN** seulement |

Erreurs au format **Problem Details** : 400 (champs refusés), 401 (pas de jeton), 403 (rôle insuffisant), 404, 409 (action
impossible dans cet état), 503 (service indisponible).

## Lancer avec Docker (conseillé)

Dans le fichier `.env` à la racine du projet (jamais sur Git), ajouter `M5_CLIENT_SECRET`. Puis, depuis la racine :

```powershell
docker compose --env-file .env -f Infrastructure/compose.m5.yml -f Infrastructure/compose.gateway.yml -f Infrastructure/compose.keycloak.yml -f Infrastructure/compose.config.yml up -d --build
```

Cette commande lance M5, son moteur Optuna, PostgreSQL, Eureka, la Gateway, Keycloak et le Config Server. RabbitMQ, M1 et M4
doivent aussi tourner pour lancer une optimisation.

## Configuration

Les réglages viennent du **Config Server** (`Backend/config-server/src/main/resources/config/m5-optimization-service.properties`).
S'il est arrêté, M5 démarre avec ceux de `application.properties`.

- http://localhost:8085/welcome affiche le message lu dans le Config Server.
- `POST /actuator/refresh` (ADMIN) relit la configuration sans redémarrer M5.

## Monitoring (Prometheus et Grafana)

1. M5 publie ses mesures sur `/actuator/prometheus` : requêtes, temps de réponse, mémoire, connexions PostgreSQL.
2. `config/MetricsConfig.java` ajoute deux mesures propres à M5 : `m5_studies` (études par statut) et `m5_events_waiting` (événements qui attendent RabbitMQ).
3. **Prometheus** lit ces mesures toutes les 5 secondes : http://localhost:9090.
4. **Grafana** les affiche dans le tableau « M5 - Optimisation » : http://localhost:3000.

Pour voir le tableau bouger : arrêter M4 (`docker compose stop m4-benchmark-service`), puis demander la liste des benchmarks. Des réponses 503 apparaissent.
Les fichiers sont dans `Infrastructure/compose.monitoring.yml` et `Infrastructure/monitoring/`.

## Tests

| Quoi | Comment |
|---|---|
| Règles de validation (Java) | `mvn verify` dans ce dossier |
| Moteur, avec le vrai Optuna | `python -m pytest -v` dans `Backend/ai-services/optimization-engine` |
| API complète (41 vérifications) | collection `postman/M5-Optimisation.postman_collection.json` |

À chaque push, **GitHub Actions** compile M5, lance les tests et démarre M5 dans Docker (`.github/workflows/m5-ci.yml`).

## Organisation du code

| Dossier | Contenu |
|---|---|
| `web` | contrôleurs, DTO et gestion des erreurs |
| `service` | règles métier : `StudyService` (CRUD), `RunnerService` (boucle des essais), `BestService` (vérification finale) |
| `repo`, `domain` | accès à la base et entités |
| `client` | appels à M1, M4 et au moteur Optuna |
| `messaging` | producteur et consommateur RabbitMQ |
| `security`, `config` | jetons Keycloak, OpenFeign, RabbitMQ, Swagger |
