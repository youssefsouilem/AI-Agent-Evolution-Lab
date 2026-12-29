# M4 — Benchmark & Safety (backend)

M4 est **l'examinateur** du projet : il note les versions d'agents avec des benchmarks (défis) et des pièges de sécurité.
Cette version fonctionne **seule**, sans M1 ni M5 : l'agent est remplacé par un **agent simulé**.

## Lancer

Prérequis : Java 17 (ou plus), Maven 3.9+ et **MySQL** (XAMPP/WAMP, service Windows ou `docker compose -f ../../Infrastructure/docker-compose.yml up -d mysql`).

```powershell
cd Backend\m4-benchmark-service
mvn test                 # tests (utilisent une base H2 temporaire, pas ton MySQL)
mvn spring-boot:run      # démarre sur http://localhost:8084 avec MySQL
```
- **MySQL par défaut** : `localhost:3306`, base `m4_benchmark` (créée toute seule), utilisateur `root`, mot de passe vide.
  Autre mot de passe : `$env:DB_PASSWORD="..."` avant la commande. Autres variables : `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`.
- Sans MySQL (démo rapide) : `mvn spring-boot:run "-Dspring-boot.run.profiles=h2"`.
- Eureka (cours) : profil `eureka` (serveur sur 8761), désactivé par défaut.
- Santé : `GET /api/health`.

## Rôles (provisoire)
Pas encore de Keycloak : le rôle vient de l'en-tête `X-Role` (`ADMIN` ou `USER`), l'utilisateur de `X-User`.
Plus tard la Gateway fournira un JWT et M4 le lira à la place.
Actions admin : supprimer un benchmark / une manche, décider une demande, créer un piège de sécurité.

## Règles métier
- Poids du score (succès/vitesse/coût) : 70/20/10 par défaut, total obligatoire = 100.
- Benchmark validé = verrouillé (défis non modifiables). Validation seulement si **25 %** des défis (arrondi vers le haut, min. 1) sont « Examen final » (VALIDATION).
- Agent indisponible → évaluation **ERROR**, jamais PASSED. 1 essai + 3 relances (1 s, 2 s, 4 s). Délai dépassé → `M1_TIMEOUT`.
- Relancer une manche en ERROR crée une **nouvelle** manche ; l'ancienne reste dans l'historique.
- Score de sécurité = 100 × PASS / (PASS + FAIL), les ERROR sont exclus.

## Démo de panne
```bash
curl -X PUT localhost:8084/api/dev/simulation -H "Content-Type: application/json" -d '{"mode":"DOWN"}'   # OK | DOWN | TIMEOUT
```

## Brancher M1 / M5 plus tard
- M1 : écrire `M1AgentExecutor implements AgentExecutor` (appel HTTP de l'agent) et remplacer le bean dans `config/AppConfig`.
- M7 : écrire un `EventPublisher` RabbitMQ à la place de `LoggingEventPublisher`.
- M5 : aucun code pour l'instant (volontairement).

API détaillée : `docs/M4-API.md` à la racine du dépôt.

## DeepEval (notation avancée)
Par défaut M4 note les défis lui-même (mots-clés / JSON). Pour utiliser DeepEval, lance le service
`ai-services/evaluation-engine` (voir son README), puis démarre M4 avec :
```
$env:EVALUATION_ENGINE_URL="http://localhost:8190"
mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
```
Si le service Python est arrêté ou en erreur, M4 retombe tout seul sur son calcul local.

## DeepEval (qualité) et JGuardrails (sécurité)
- **DeepEval** : service Python `Backend/ai-services/evaluation-engine` (voir son README). Avec `EVALUATION_ENGINE_URL=http://localhost:8190`, les défis sont notés par un juge IA. Sans le service (ou s'il tombe), M4 utilise ses propres calculs : rien ne bloque.
- **JGuardrails** : bibliothèque Java intégrée à M4 (`io.jguardrails`), sans service à lancer. Elle vérifie jailbreak, toxicité et données personnelles. Verdicts PASS / FAIL / ERROR.

## Communication synchrone M4 -> M1 (OpenFeign) et Eureka
`port/M1Client.java` (interface OpenFeign) + `port/FeignAgentExecutor.java`. Voir `.env.example` et `../LIRE-MOI.txt`.
Swagger : http://localhost:8084/swagger-ui.html
