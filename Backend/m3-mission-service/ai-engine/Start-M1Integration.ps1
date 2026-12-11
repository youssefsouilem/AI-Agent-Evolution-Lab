param(
    [string]$M1BaseUrl = "http://localhost:8081",
    [int]$Port = 8093
)
$ErrorActionPreference = 'Stop'
$pythonPath = Join-Path $PSScriptRoot '.venv/Scripts/python.exe'
if (-not (Test-Path -LiteralPath $pythonPath)) {
    throw 'Create .venv and install requirements.lock.txt first; see README.md.'
}
$env:M1_MODE = 'real'
$env:M1_BASE_URL = $M1BaseUrl.TrimEnd('/')
# Inherited M1_BEARER_TOKEN and ORCHESTRATOR_TOKEN are kept private.
Push-Location -LiteralPath $PSScriptRoot
try {
    & $pythonPath -m uvicorn main:app --host 127.0.0.1 --port $Port --no-use-colors
} finally {
    Pop-Location
}
