param([int]$Port = 8087)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
# Base locale réelle pour apprendre sans configurer MySQL. Aucune donnée fictive injectée.
$env:DATABASE_URL = 'sqlite+pysqlite:///./data/m7-local.db'
$env:AUTH_MODE = 'dev'
$env:EUREKA_ENABLED = 'false'
# En local : en-têtes X-Dev-User et X-Dev-Role ; ne pas utiliser ce mode en production.
& "$PSScriptRoot\.venv\Scripts\python.exe" -m uvicorn app.main:app --host 127.0.0.1 --port $Port --no-use-colors
