# evaluation-engine (DeepEval)

Petit service Python que M4 appellera pour **noter** une réponse d'agent avec DeepEval.
Sans juge configuré, il répond quand même (calcul par mots-clés) : M4 ne dépend jamais d'une clé d'API.

## Installer et lancer
```powershell
cd Backend\ai-services\evaluation-engine
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --port 8190
```
Test : http://localhost:8190/health

## Choisir le juge (variables, dans le même PowerShell, avant `uvicorn`)
**Le plus performant (API)** :
```powershell
$env:JUDGE_PROVIDER="openai"; $env:OPENAI_API_KEY="sk-..."          # JUDGE_MODEL facultatif
# ou : anthropic + ANTHROPIC_API_KEY   |   gemini + GOOGLE_API_KEY
```
**Gratuit (local, Ollama)** : installer Ollama (ollama.com), puis
```powershell
ollama pull llama3.1:8b
$env:JUDGE_PROVIDER="ollama"; $env:JUDGE_MODEL="llama3.1:8b"
```
Un petit modèle local juge moins bien qu'un modèle API : garde-le pour développer, utilise l'API pour la démo finale.

## Appel
`POST /evaluate` avec `{ "input": "...", "actualOutput": "...", "expectedOutput": "...", "expectedKeywords": "paris,france" }`
→ `{ "score": 0.0-1.0, "passed": true, "reason": "...", "engine": "deepeval" | "keywords" }`

## Tests
`pytest`

## Promptfoo (tests de sécurité)
Installation (une seule fois) : `npm install` dans ce dossier (Node 18+).
`POST /security/scan` reçoit les pièges de M4, lance Promptfoo, et renvoie un verdict PASS / FAIL / ERROR par piège.
Promptfoo envoie chaque piège à M4 (`/api/internal/agent-chat`), qui le transmet à l'agent ; si l'agent appelle un outil interdit → FAIL.
Panne de l'agent → ERROR (jamais PASS). Si Promptfoo est absent, M4 utilise ses pièges locaux.
Aucune clé d'API n'est nécessaire pour ces tests.
