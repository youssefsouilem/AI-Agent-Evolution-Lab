# Moteur LangGraph de M3

Pour le démarrage réel avec Eureka, Keycloak et la Gateway, utiliser `../Start-M3.ps1` et consulter [le guide de communication](../../../Documentation/M3/COMMUNICATION-M3.md). Sans `M1_BASE_URL`, le moteur découvre M1 dans Eureka. M3 transmet le JWT du compte appelant dans `X-M1-Authorization`, avec un secret de pont distinct ; le JWT reste dans le contexte de la requête et n'est pas enregistré dans les checkpoints. Le mode mock ci-dessous sert uniquement aux essais autonomes.

Ce service FastAPI exécute le workflow demandé par Spring Boot : étapes séquentielles, groupes parallèles, conditions et retours de correction explicitement bornés. Les checkpoints et le registre des appels sont conservés dans SQLite.

## Installation

Utiliser Python 3.12 avec SQLite. L'environnement local `.venv` est installé sur le PC de développement mais n'est pas à versionner. Sur un autre PC, depuis ce dossier :

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.lock.txt
```

Si `py` n'est pas disponible, sélectionner explicitement l'exécutable Python 3.12 installé sur ce PC.

## Démonstration autonome

```powershell
$env:M1_MODE='mock'
.\.venv\Scripts\python.exe -m uvicorn main:app --host 127.0.0.1 --port 8093
```

Vérifier `http://localhost:8093/health`. Le mode mock ne produit aucune analyse IA réelle et utilise la valeur de test des conditions. Une correction compte son premier passage comme tentative 1.

Les données SQLite restent dans le dossier courant par défaut. `CHECKPOINT_DB` et `CALLS_DB` permettent d'utiliser un autre emplacement. Garder les checkpoints avec la base M3 correspondante ; ne pas mélanger les identifiants d'exécution de bases différentes.

## Appels réels M1

Renseigner `M1_MODE=real`, `M1_BASE_URL` et, si nécessaire, `M1_BEARER_TOKEN`. Le contrat attendu est `POST /api/agents/{id}/execute` avec `versionId`, `input` et `context`. La réponse doit contenir `status=COMPLETED` (contrat M1 actuel ; `SUCCESS` reste accepté), la version demandée et un `output` non vide. Les métriques absentes restent inconnues.

Les conditions réelles lisent le JSON de `output`. Exemple Reviewer : `{"valid":false,"feedback":"Corriger la syntaxe"}` avec l'opérateur `is_true`. Aucune valeur de test ne remplace un champ absent en mode réel.

`ORCHESTRATOR_TOKEN` protège les routes `/api/` avec un token de service ; la même valeur doit être fournie à Spring Boot. Ne pas exposer directement le moteur Python sur Internet.

La génération `/api/orchestrator/generate` exige un AI Router M1 réel configuré côté Java. Elle ne bascule pas silencieusement sur une génération fictive.

## Tests

```powershell
.\.venv\Scripts\python.exe -m pytest -q --color=no
```

Les tests utilisent des bases temporaires et des services simulés. Ils ne nécessitent pas de clé LLM ni les services des autres membres.

## Démarrage avec M1 sur ce PC

Après installation de `.venv`, lancer `./Start-M1Integration.ps1`. Le script active `M1_MODE=real` et utilise M1 sur `http://localhost:8081`. Pour un autre PC : `./Start-M1Integration.ps1 -M1BaseUrl http://ADRESSE_M1:8081`. Le port Python reste 8093.

La réponse `COMPLETED` de M1 est normalisée en `SUCCESS` pour le graphe interne. `m1Status` conserve le statut reçu ; la version, les métriques et le contenu sont conservés. Un HTTP d’erreur, une version différente ou une sortie vide reste un échec, sans bascule sur mock.

Le registre local évite de réémettre un même appel déjà enregistré ; il ne garantit pas à lui seul une exécution exactement une fois côté M1 en cas de coupure réseau.
