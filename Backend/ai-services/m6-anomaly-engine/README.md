# M6 — Anomaly Engine (FastAPI + Isolation Forest)

Moteur de scoring du microservice **M6 Monitoring & Anomaly Detection**.
Spring Boot (M6) garde la logique métier : CRUD, table `AnomalyCheck`, `Alert`, publication
`ANOMALY_DETECTED` vers RabbitMQ. Ce moteur Python ne fait que **calculer le score**.

## Installation
```bash
python -m venv .venv && source .venv/bin/activate   # Windows : .venv\Scripts\activate
pip install -r requirements.txt
```

## 1. Jeu de données + entraînement
```bash
python training/generate_dataset.py          # data/normal_executions.csv (500 lignes synthétiques)
python training/train.py                     # models/model.pkl + models/model_meta.json
python training/sanity_check.py              # tableau de démo (normal / lent / pic tokens / combo)
```
`model_meta.json` correspond à la table `ModelVersion` (name, algorithm, contamination,
thresholdScore, features, active, trainedAt).

Pour réentraîner sur de vraies exécutions M3 : exporter un CSV avec les colonnes
`durationMs,tokensUsed,retryCount[,executionStatus]` puis
`python training/train.py --data mon_export.csv --source real_m3`.

## 2. Lancer l'API
```bash
uvicorn app.main:app --port 8000 --reload
```
Docs interactives : http://localhost:8000/docs

| Méthode | URI | Rôle |
|---|---|---|
| GET | /health | État + modèle chargé ? |
| GET | /model/info | Métadonnées du modèle actif (→ ModelVersion) |
| POST | /model/reload | Recharger le modèle après réentraînement |
| POST | /score | Score Isolation Forest seul (appelé par Spring Boot) |
| POST | /detect | Pipeline complet règles + ML (pratique pour tester) |

## 3. Tester via le backend Java
Le backend Java écoute par défaut sur `http://localhost:8086` et relaie les appels vers ce moteur,
configuré par défaut sur `http://localhost:8000`. Les deux services doivent être démarrés.
Si Java tourne dans un conteneur Docker, définissez `ANOMALY_ENGINE_URL` sur l'adresse du moteur
joignable depuis ce conteneur (par exemple `http://host.docker.internal:8000`).

| Méthode | URI Java | Appel moteur |
|---|---|---|
| GET | `/api/anomaly-engine/health` | `/health` |
| GET | `/api/anomaly-engine/model/info` | `/model/info` |
| POST | `/api/anomaly-engine/model/reload` | `/model/reload` |
| POST | `/api/anomaly-engine/score` | `/score` |
| POST | `/api/anomaly-engine/detect` | `/detect` |
| POST | `/api/model-versions/sync` | Synchronise les métadonnées du modèle dans Java |

Postman requests (base URL `http://localhost:8086`):

```http
POST /api/anomaly-engine/score
Content-Type: application/json

{"durationMs":2400,"tokensUsed":850,"retryCount":0}
```

```http
POST /api/anomaly-engine/detect
Content-Type: application/json

{"executionId":31,"durationMs":2400,"tokensUsed":850,"retryCount":0,"status":"COMPLETED"}
```

`/model/info`, `/model/reload`, `/score` and model sync require an available trained model.
The Java persistence API is also available under `/api/anomaly-checks`, `/api/alerts` and
`/api/model-versions`.

Exemple :
```bash
curl -X POST localhost:8000/detect -H "Content-Type: application/json" \
  -d '{"executionId":31,"durationMs":2400,"tokensUsed":850,"retryCount":0,"status":"COMPLETED"}'
# {"severity":"NONE","blocking":false,...}
```

## Logique de décision
1. Règles (source `RULE`) : FAILED ou retries > max → **CRITICAL**, bloquant.
   Latence > timeout ou tokens > seuil → **MINOR**.
2. Isolation Forest (source `ISOLATION_FOREST`) : outlier → **MINOR**, jamais bloquant.
3. Sinon **NONE**.

Si le modèle est absent, `/score` répond 503 et `/detect` fonctionne en règles seules
(cf. tableau 7.17 du rapport).

## Tests et Docker
```bash
pytest -q
docker build -t m6-anomaly-engine . && docker run -p 8000:8000 m6-anomaly-engine
```
Seuils réglables par variables d'environnement : `M6_MAX_ATTEMPTS`, `M6_TIMEOUT_MS`, `M6_MAX_TOKENS`.

> Note : le modèle est entraîné sur des données **synthétiques** ; aucune mesure de précision
> n'est revendiquée (pas d'anomalies étiquetées).
