param([int]$Port = 8087)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
# MongoDB local (service Windows ou Docker, port 27017). Aucune donnée fictive injectée.
$env:MONGODB_URI = 'mongodb://localhost:27017'
$env:AUTH_MODE = 'dev'
$env:EUREKA_ENABLED = 'false'
# En local : en-têtes X-Dev-User et X-Dev-Role ; ne pas utiliser ce mode en production.
& "$PSScriptRoot\.venv\Scripts\python.exe" -m uvicorn app.main:app --host 127.0.0.1 --port $Port --no-use-colors
