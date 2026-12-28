param([int]$Port = 8087, [ValidateSet('keycloak', 'dev')][string]$AuthMode = 'keycloak')
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
# DATABASE_URL est lue dans .env ; aucune substitution silencieuse par SQLite.
$env:AUTH_MODE = $AuthMode
$env:EUREKA_ENABLED = 'true'
$env:EUREKA_SERVER_URL = 'http://127.0.0.1:8761/eureka/'
$env:SERVICE_HOST = '127.0.0.1'
$env:SERVICE_PORT = "$Port"
& "$PSScriptRoot\.venv\Scripts\python.exe" -m uvicorn app.main:app --host 127.0.0.1 --port $Port --no-use-colors
