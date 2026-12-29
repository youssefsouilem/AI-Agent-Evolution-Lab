<#
.SYNOPSIS
  Stops everything started by start-all.ps1.
  -WithInfra also stops the Docker containers (Keycloak, RabbitMQ, MongoDB, ...). Data volumes are kept.
#>
param([switch]$WithInfra)

$Root    = $PSScriptRoot
$PidFile = Join-Path $Root 'logs\pids.txt'

# 1. close the service windows (and every process they started)
if (Test-Path -LiteralPath $PidFile) {
    foreach ($line in Get-Content -LiteralPath $PidFile) {
        if (-not $line.Trim()) { continue }
        $parts = $line.Split(';')
        $procId = [int]$parts[0]
        if (Get-Process -Id $procId -ErrorAction SilentlyContinue) {
            cmd.exe /d /c "taskkill /PID $procId /T /F >nul 2>&1"
            Write-Host "stopped $($parts[1]) (port $($parts[2]))" -ForegroundColor Green
        }
    }
    Set-Content -LiteralPath $PidFile -Value '' -NoNewline
}

# 2. anything still listening on the platform ports (e.g. apps forked by a Gradle daemon)
$ports = 8888, 8761, 8081, 8082, 8083, 8084, 8085, 8086, 8087, 8089, 5173, 8090, 8093, 8190
foreach ($c in Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object { $ports -contains $_.LocalPort }) {
    $p = Get-Process -Id $c.OwningProcess -ErrorAction SilentlyContinue
    if ($p -and $p.ProcessName -match '^(java|javaw|node|python|pythonw|uvicorn)$') {
        Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue
        Write-Host "stopped $($p.ProcessName) on port $($c.LocalPort)" -ForegroundColor Green
    }
}

# 3. Gradle daemons started for M2, M7
foreach ($dir in 'Backend\MCPAndSecurite', 'Backend\EventLogging') {
    $gw = Join-Path $Root "$dir\gradlew.bat"
    if (Test-Path -LiteralPath $gw) { Push-Location (Join-Path $Root $dir); cmd.exe /d /c ".\gradlew.bat --stop >nul 2>&1"; Pop-Location; break }
}

if ($WithInfra) {
    docker compose -p ai-lab-infra -f (Join-Path $Root 'Infrastructure\compose.infra.yml') --profile mysql --profile postgres stop
}
Write-Host 'done.'
