<#
.SYNOPSIS
  Starts the whole AI Agent Evolution Lab platform: infrastructure (Docker), Python AI engines,
  config-server, eureka-server, M1..M7, api-gateway and the React frontend.

.DESCRIPTION
  Every service runs in its own PowerShell window (titled "<service> :<port>") and its output is
  also written to logs\<service>.log. A service whose port is already in use is skipped, so the
  script can be re-run safely. Stop everything with .\stop-all.ps1

  Secrets / credentials are read from a ".env" file at the repository root (git-ignored), see
  .env.example. Missing MySQL / PostgreSQL credentials are asked once at start-up.

.EXAMPLE
  .\start-all.ps1
  .\start-all.ps1 -Skip m4,m5 -SkipInfra
  .\start-all.ps1 -RealAgents -WithEvaluationEngine
#>
param(
    # Service keys to skip: infra, config, eureka, m1..m7, gateway, frontend, m3-engine, m5-engine, m4-engine
    [string[]]$Skip = @(),
    # Do not start the Docker containers (Keycloak, RabbitMQ, MongoDB, and MySQL/PostgreSQL if needed)
    [switch]$SkipInfra,
    # M3 LangGraph engine calls the real M1 agents (needs LLM API keys in M1) instead of mock agents
    [switch]$RealAgents,
    # Also start the M4 DeepEval evaluation engine (port 8190; heavy first install, needs a judge key)
    [switch]$WithEvaluationEngine,
    # Seconds to wait for config-server / eureka-server to come up (first run downloads dependencies)
    [int]$StartupTimeout = 420
)

$ErrorActionPreference = 'Continue'
$Root    = $PSScriptRoot
$Backend = Join-Path $Root 'Backend'
$LogDir  = Join-Path $Root 'logs'
$PidFile = Join-Path $LogDir 'pids.txt'
New-Item -ItemType Directory -Force -Path $LogDir | Out-Null

function Write-Step($msg) { Write-Host "`n==> $msg" -ForegroundColor Cyan }
function Write-Ok($msg)   { Write-Host "    [ok] $msg" -ForegroundColor Green }
function Write-Warn($msg) { Write-Host "    [!]  $msg" -ForegroundColor Yellow }
function Write-Info($msg) { Write-Host "    $msg" -ForegroundColor Gray }

function Test-Port([int]$Port) {
    $listeners = [System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    return [bool]($listeners | Where-Object { $_.Port -eq $Port })
}

function Wait-Port([int]$Port, [string]$Name, [int]$TimeoutSec) {
    Write-Info "waiting for $Name on port $Port (max ${TimeoutSec}s)..."
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        if (Test-Port $Port) { Write-Ok "$Name is up on port $Port"; return $true }
        Start-Sleep -Seconds 3
    }
    Write-Warn "$Name did not open port $Port in ${TimeoutSec}s - continuing anyway (check logs\$Name.log)"
    return $false
}

function Read-Secret([string]$Prompt) {
    $secure = Read-Host -Prompt $Prompt -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
}

function Skipped([string]$Key) { return $Skip -contains $Key }

# ---------------------------------------------------------------- .env
$DotEnv = [ordered]@{}
$envFile = Join-Path $Root '.env'
if (Test-Path -LiteralPath $envFile) {
    foreach ($line in Get-Content -LiteralPath $envFile) {
        $t = $line.Trim()
        if ($t -eq '' -or $t.StartsWith('#') -or -not $t.Contains('=')) { continue }
        $i = $t.IndexOf('=')
        $k = $t.Substring(0, $i).Trim()
        $v = $t.Substring($i + 1).Trim().Trim('"').Trim("'")
        $DotEnv[$k] = $v
    }
}
function Get-Setting([string]$Key, [string]$Default = $null) {
    if ($DotEnv.Contains($Key)) { return $DotEnv[$Key] }
    $fromEnv = [Environment]::GetEnvironmentVariable($Key)
    if ($null -ne $fromEnv) { return $fromEnv }
    return $Default
}

# ---------------------------------------------------------------- launcher
# Each service: new PowerShell window, env vars set inside it, output tee'd to logs\<name>.log
function Start-ServiceWindow {
    param(
        [string]$Name, [int]$Port, [string]$Dir,
        [string]$Run,            # command line executed through cmd.exe (no quotes needed)
        [hashtable]$Vars = @{},
        [string]$Prepare = ''    # optional PowerShell executed before $Run (e.g. venv setup)
    )
    if (Test-Port $Port) { Write-Warn "$Name : port $Port already in use -> not started (already running?)"; return }
    if (-not (Test-Path -LiteralPath $Dir)) { Write-Warn "$Name : folder not found: $Dir"; return }

    $log = Join-Path $LogDir "$Name.log"
    $q = { param($s) "'" + ([string]$s -replace "'", "''") + "'" }
    $lines = New-Object System.Collections.Generic.List[string]
    $lines.Add("`$Host.UI.RawUI.WindowTitle = " + (& $q "$Name :$Port"))
    # shared settings first (.env), then service specific ones override them
    foreach ($k in $DotEnv.Keys)  { $lines.Add("`$env:$k = " + (& $q $DotEnv[$k])) }
    foreach ($k in $Common.Keys)  { $lines.Add("`$env:$k = " + (& $q $Common[$k])) }
    foreach ($k in $Vars.Keys)    { $lines.Add("`$env:$k = " + (& $q $Vars[$k])) }
    $lines.Add("Set-Location -LiteralPath " + (& $q $Dir))
    if ($Prepare) { $lines.Add($Prepare) }
    $lines.Add("Write-Host " + (& $q "[$Name] $Run   (log: $log)") + " -ForegroundColor Cyan")
    $lines.Add("cmd.exe /d /c " + (& $q "$Run 2>&1") + " | Tee-Object -FilePath " + (& $q $log))
    $lines.Add("Write-Host `"[$Name] stopped (exit code `$LASTEXITCODE). Close this window when done.`" -ForegroundColor Yellow")

    $script = [string]::Join("`r`n", $lines)
    $encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($script))
    $p = Start-Process -FilePath 'powershell.exe' -PassThru `
        -ArgumentList '-NoExit', '-NoProfile', '-ExecutionPolicy', 'Bypass', '-EncodedCommand', $encoded
    Add-Content -LiteralPath $PidFile -Value "$($p.Id);$Name;$Port"
    Write-Ok "$Name started (port $Port, window pid $($p.Id))"
}

# ---------------------------------------------------------------- tools
Write-Step 'Checking tools'
if (-not (Get-Command java -ErrorAction SilentlyContinue)) { Write-Warn 'java not found on PATH: Java 17+ is required.'; exit 1 }
Write-Ok ("java: " + (Get-Command java).Source)

# Maven: service mvnw.cmd > mvn on PATH > Maven cached by a wrapper in ~/.m2
$MavenBin = $null
$mvnOnPath = Get-Command mvn.cmd -ErrorAction SilentlyContinue
if ($mvnOnPath) { $MavenBin = Split-Path $mvnOnPath.Source }
else {
    $cached = Get-ChildItem -Path (Join-Path $HOME '.m2\wrapper\dists') -Recurse -Filter 'mvn.cmd' -ErrorAction SilentlyContinue |
        Sort-Object { $_.FullName } -Descending | Select-Object -First 1
    if ($cached) { $MavenBin = $cached.DirectoryName }
}
if ($MavenBin) { Write-Ok "maven: $MavenBin" } else { Write-Warn 'No Maven found (only services with mvnw.cmd can start).' }

function Get-MavenRun([string]$Dir) {
    if (Test-Path -LiteralPath (Join-Path $Dir 'mvnw.cmd')) { return '.\mvnw.cmd spring-boot:run' }
    return 'mvn.cmd spring-boot:run'
}
$MavenPathEnv = @{}
if ($MavenBin) { $MavenPathEnv = @{ Path = "$MavenBin;$env:Path" } }

# Python launcher used to create missing venvs (M3 engine wants 3.12)
$PyCreate = $null
if (Get-Command py -ErrorAction SilentlyContinue) {
    $versions = (& py -0p 2>$null) -join "`n"
    if ($versions -match '3\.12') { $PyCreate = 'py -3.12' } else { $PyCreate = 'py -3' }
} elseif (Get-Command python -ErrorAction SilentlyContinue) { $PyCreate = 'python' }
if ($PyCreate) { Write-Ok "python (for new venvs): $PyCreate" } else { Write-Warn 'Python not found: AI engines will not start.' }

$NpmOk = [bool](Get-Command npm.cmd -ErrorAction SilentlyContinue)
if ($NpmOk) { Write-Ok 'npm found' } else { Write-Warn 'npm not found: frontend will not start.' }

# Fresh pid file for this run (old entries of stopped processes are useless)
Set-Content -LiteralPath $PidFile -Value '' -NoNewline

# ---------------------------------------------------------------- databases / credentials
$LocalMySql    = Test-Port 3306
$LocalPostgres = Test-Port 5432

$MySqlUser = Get-Setting 'MYSQL_USER' 'root'
$MySqlPassword = Get-Setting 'MYSQL_PASSWORD'
if (-not $LocalMySql) {
    if ($null -eq $MySqlPassword) { $MySqlPassword = 'root' }   # password of the Docker MySQL container
    $MySqlUser = 'root'
} elseif ($null -eq $MySqlPassword -and -not ((Skipped 'm2') -and (Skipped 'm3') -and (Skipped 'm4'))) {
    Write-Step "Local MySQL detected on 3306 (used by M2, M3, M4)"
    Write-Info "Tip: put MYSQL_USER / MYSQL_PASSWORD in .env to skip this question."
    $MySqlPassword = Read-Secret "Password of MySQL user '$MySqlUser' (Enter = empty)"
}

# ---------------------------------------------------------------- infrastructure (Docker)
if (-not $SkipInfra -and -not (Skipped 'infra')) {
    Write-Step 'Infrastructure: Keycloak 8180, RabbitMQ 5672/15672, MongoDB 27017 (Docker)'
    $dockerUp = $false
    if (Get-Command docker -ErrorAction SilentlyContinue) {
        cmd.exe /d /c "docker info >nul 2>&1"
        if ($LASTEXITCODE -eq 0) { $dockerUp = $true }
        else {
            $dd = @("$env:ProgramFiles\Docker\Docker\Docker Desktop.exe",
                    "$env:LOCALAPPDATA\Programs\DockerDesktop\Docker Desktop.exe") |
                  Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
            if ($dd) {
                Write-Info 'Docker Desktop is not running - starting it (can take a minute)...'
                Start-Process -FilePath $dd | Out-Null
                $deadline = (Get-Date).AddSeconds(240)
                while ((Get-Date) -lt $deadline) {
                    Start-Sleep -Seconds 5
                    cmd.exe /d /c "docker info >nul 2>&1"
                    if ($LASTEXITCODE -eq 0) { $dockerUp = $true; break }
                }
            }
        }
    }
    if ($dockerUp) {
        $compose = Join-Path $Root 'Infrastructure\compose.infra.yml'
        $profiles = @()
        if (-not $LocalMySql)    { $profiles += '--profile', 'mysql';    Write-Info 'no local MySQL -> MySQL container on 3306 (root / root unless MYSQL_PASSWORD is set)' }
        if (-not $LocalPostgres) { $profiles += '--profile', 'postgres'; Write-Info 'no local PostgreSQL -> PostgreSQL container on 5432 (m5 / m5)' }
        $env:MYSQL_PASSWORD = $MySqlPassword
        & docker compose -p ai-lab-infra -f $compose @profiles up -d
        if ($LASTEXITCODE -eq 0) { Write-Ok 'containers started' } else { Write-Warn 'docker compose failed (see output above)' }
        if (-not $LocalMySql)    { [void](Wait-Port 3306 'mysql' 120) }
        if (-not $LocalPostgres) { [void](Wait-Port 5432 'postgres' 120) }
    } else {
        Write-Warn 'Docker is not available: Keycloak, RabbitMQ and MongoDB will NOT run.'
        Write-Warn 'M7 needs MongoDB; JWT login needs Keycloak. Start Docker Desktop and re-run.'
    }
}

# ---------------------------------------------------------------- PostgreSQL database for M5
if ($LocalPostgres -and -not (Skipped 'm5')) {
    Write-Step 'PostgreSQL: checking database "m5" / user "m5" for M5'
    $psql = Get-Command psql.exe -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -First 1
    if (-not $psql) {
        $psql = Get-ChildItem "$env:ProgramFiles\PostgreSQL\*\bin\psql.exe" -ErrorAction SilentlyContinue |
                Sort-Object FullName -Descending | Select-Object -ExpandProperty FullName -First 1
    }
    if (-not $psql) { Write-Warn 'psql not found: make sure database m5 (user m5 / password m5) exists.' }
    else {
        $env:PGPASSWORD = 'm5'
        $ok = (& $psql -h localhost -U m5 -d m5 -tAc 'select 1' 2>$null) -join ''
        if ($ok.Trim() -eq '1') { Write-Ok 'database m5 is reachable' }
        else {
            $pgPass = Get-Setting 'POSTGRES_PASSWORD'
            if ($null -eq $pgPass) { $pgPass = Read-Secret "Password of PostgreSQL superuser 'postgres' to create db m5 (Enter = skip)" }
            if ($pgPass) {
                $env:PGPASSWORD = $pgPass
                $hasRole = ((& $psql -h localhost -U postgres -d postgres -tAc "SELECT 1 FROM pg_roles WHERE rolname='m5'") -join '').Trim()
                if ($hasRole -ne '1') { & $psql -h localhost -U postgres -d postgres -c "CREATE ROLE m5 LOGIN PASSWORD 'm5'" | Out-Null }
                $hasDb = ((& $psql -h localhost -U postgres -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname='m5'") -join '').Trim()
                if ($hasDb -ne '1') { & $psql -h localhost -U postgres -d postgres -c "CREATE DATABASE m5 OWNER m5" | Out-Null }
                $env:PGPASSWORD = 'm5'
                $ok = (& $psql -h localhost -U m5 -d m5 -tAc 'select 1' 2>$null) -join ''
                if ($ok.Trim() -eq '1') { Write-Ok 'database m5 created' } else { Write-Warn 'could not create database m5 - M5 will fail to start' }
            } else { Write-Warn 'skipped: M5 needs database m5 (user m5 / password m5)' }
        }
        Remove-Item Env:\PGPASSWORD -ErrorAction SilentlyContinue
    }
}

# ---------------------------------------------------------------- settings shared by all services
$Keycloak = 'http://localhost:8180/realms/ai-lab'
$OrchestratorToken = [guid]::NewGuid().ToString('N')
$Common = [ordered]@{
    EUREKA_ENABLED      = 'true'
    EUREKA_SERVER_URL   = 'http://localhost:8761/eureka/'
    EUREKA_URL          = 'http://localhost:8761/eureka/'
    CONFIG_SERVER_URL   = 'http://localhost:8888'
    RABBITMQ_HOST       = 'localhost'
    KEYCLOAK_ISSUER_URI = $Keycloak
}
if ($null -eq $MySqlPassword) { $MySqlPassword = '' }

# ---------------------------------------------------------------- Python AI engines
function Get-VenvPrepare([string]$ImportCheck, [string]$Requirements) {
    # creates .venv if needed and installs requirements when the import check fails
    return @"
if (-not (Test-Path '.venv\Scripts\python.exe')) { Write-Host 'Creating .venv ...'; $PyCreate -m venv .venv }
& .venv\Scripts\python.exe -c '$ImportCheck' 2>`$null | Out-Null
if (`$LASTEXITCODE -ne 0) {
  Write-Host 'Installing Python dependencies (first run only, can take a few minutes)...'
  foreach (`$r in @($Requirements)) { if (Test-Path `$r) { .venv\Scripts\python.exe -m pip install -r `$r; if (`$LASTEXITCODE -eq 0) { break } } }
}
"@
}

if ($PyCreate) {
    Write-Step 'Python AI engines'
    if (-not (Skipped 'm3-engine')) {
        $m1Mode = 'mock'; if ($RealAgents) { $m1Mode = 'real' }
        Start-ServiceWindow -Name 'm3-langgraph-engine' -Port 8093 -Dir (Join-Path $Backend 'm3-mission-service\ai-engine') `
            -Prepare (Get-VenvPrepare 'import fastapi, uvicorn, langgraph, httpx' "'requirements.lock.txt','requirements.txt'") `
            -Run '.venv\Scripts\python.exe -m uvicorn main:app --host 127.0.0.1 --port 8093' `
            -Vars @{ M1_MODE = $m1Mode; M1_BASE_URL = 'http://localhost:8081'; ORCHESTRATOR_TOKEN = $OrchestratorToken }
    }
    if (-not (Skipped 'm5-engine')) {
        Start-ServiceWindow -Name 'm5-optuna-engine' -Port 8090 -Dir (Join-Path $Backend 'ai-services\optimization-engine') `
            -Prepare (Get-VenvPrepare 'import optuna, fastapi, uvicorn' "'requirements.txt'") `
            -Run '.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8090'
    }
    if ($WithEvaluationEngine -and -not (Skipped 'm4-engine')) {
        Start-ServiceWindow -Name 'm4-deepeval-engine' -Port 8190 -Dir (Join-Path $Backend 'ai-services\evaluation-engine') `
            -Prepare (Get-VenvPrepare 'import deepeval, fastapi, uvicorn' "'requirements.txt'") `
            -Run '.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8190'
    }
}

# ---------------------------------------------------------------- config-server, eureka
Write-Step 'Spring Cloud: config-server 8888 -> eureka-server 8761'
if (-not (Skipped 'config')) {
    $d = Join-Path $Backend 'config-server'
    Start-ServiceWindow -Name 'config-server' -Port 8888 -Dir $d -Run (Get-MavenRun $d) -Vars $MavenPathEnv
    [void](Wait-Port 8888 'config-server' $StartupTimeout)
}
if (-not (Skipped 'eureka')) {
    $d = Join-Path $Backend 'eureka-server'
    Start-ServiceWindow -Name 'eureka-server' -Port 8761 -Dir $d -Run (Get-MavenRun $d) -Vars $MavenPathEnv
    [void](Wait-Port 8761 'eureka-server' $StartupTimeout)
}

# ---------------------------------------------------------------- M1..M7 (all at once)
Write-Step 'Microservices M1..M7'
$mysqlEnv = @{ DB_USERNAME = $MySqlUser; DB_USER = $MySqlUser; DB_PASSWORD = $MySqlPassword }

if (-not (Skipped 'm1')) {
    $d = Join-Path $Backend 'm1-agent-service'
    Start-ServiceWindow -Name 'm1-agent-service' -Port 8081 -Dir $d -Run (Get-MavenRun $d) `
        -Vars ($MavenPathEnv + @{ TOOLS_SERVICE_URL = 'http://localhost:8082' })
}
if (-not (Skipped 'm2')) {
    $d = Join-Path $Backend 'm2-mcp-security-service'
    Start-ServiceWindow -Name 'm2-mcp-security-service' -Port 8082 -Dir $d -Run (Get-MavenRun $d) `
        -Vars ($MavenPathEnv + $mysqlEnv)
}
if (-not (Skipped 'm3')) {
    $d = Join-Path $Backend 'm3-mission-service'
    Start-ServiceWindow -Name 'm3-mission-service' -Port 8083 -Dir $d -Run (Get-MavenRun $d) `
        -Vars ($MavenPathEnv + $mysqlEnv + @{
            M1_ENABLED = 'true'; M1_BASE_URL = 'http://localhost:8081'
            M6_ENABLED = 'true'; M6_BASE_URL = 'http://localhost:8086'
            ORCHESTRATOR_ENABLED = 'true'; ORCHESTRATOR_BASE_URL = 'http://127.0.0.1:8093'
            ORCHESTRATOR_TOKEN = $OrchestratorToken })
}
if (-not (Skipped 'm4')) {
    $d = Join-Path $Backend 'm4-benchmark-service'
    $m4Env = @{}
    if ($WithEvaluationEngine) { $m4Env.EVALUATION_ENGINE_URL = 'http://localhost:8190' }
    Start-ServiceWindow -Name 'm4-benchmark-service' -Port 8084 -Dir $d -Run (Get-MavenRun $d) `
        -Vars ($MavenPathEnv + $mysqlEnv + $m4Env)
}
if (-not (Skipped 'm5')) {
    $d = Join-Path $Backend 'm5-optimization-service'
    Start-ServiceWindow -Name 'm5-optimization-service' -Port 8085 -Dir $d -Run (Get-MavenRun $d) -Vars $MavenPathEnv
}
if (-not (Skipped 'm6')) {
    $d = Join-Path $Backend 'm6-anomaly-detection'
    Start-ServiceWindow -Name 'm6-anomaly-service' -Port 8086 -Dir $d -Run (Get-MavenRun $d) -Vars $MavenPathEnv
}
if (-not (Skipped 'm7')) {
    Start-ServiceWindow -Name 'm7-event-logging-service' -Port 8087 -Dir (Join-Path $Backend 'EventLogging') `
        -Run '.\gradlew.bat bootRun --console=plain'
}

# ---------------------------------------------------------------- gateway + frontend
Write-Step 'API gateway 8089 + frontend 5173'
if (-not (Skipped 'gateway')) {
    $d = Join-Path $Backend 'api-gateway'
    Start-ServiceWindow -Name 'api-gateway' -Port 8089 -Dir $d -Run (Get-MavenRun $d) -Vars ($MavenPathEnv + @{ GATEWAY_PORT = '8089' })
}
if ($NpmOk -and -not (Skipped 'frontend')) {
    Start-ServiceWindow -Name 'frontend' -Port 5173 -Dir (Join-Path $Root 'Frontend') `
        -Prepare "if (-not (Test-Path 'node_modules')) { npm.cmd install }" `
        -Run 'npm.cmd run dev -- --port 5173 --strictPort' `
        -Vars @{ VITE_USE_MOCK = 'false'; VITE_USE_API = 'true' }
}

# ---------------------------------------------------------------- summary
Write-Host ''
Write-Host '=================================================================' -ForegroundColor Cyan
Write-Host ' All start commands sent. Java services need 30-90 s to be ready' -ForegroundColor Cyan
Write-Host ' (several minutes on the very first run: Maven/Gradle downloads).' -ForegroundColor Cyan
Write-Host '=================================================================' -ForegroundColor Cyan
@(
    'Frontend                 http://localhost:5173'
    'API gateway              http://localhost:8089   (moved from 8080: Oracle TNS listener uses 8080)'
    'Eureka dashboard         http://localhost:8761'
    'Config server            http://localhost:8888/m3-mission-service/default'
    'M1 agent-service         http://localhost:8081   (H2 console /h2-console)'
    'M2 mcp-security          http://localhost:8082'
    'M3 mission-service       http://localhost:8083/swagger-ui.html'
    'M4 benchmark-service     http://localhost:8084/swagger-ui.html'
    'M5 optimization-service  http://localhost:8085/swagger-ui.html'
    'M6 anomaly-service       http://localhost:8086/swagger-ui.html'
    'M7 event-logging         http://localhost:8087'
    'M3 LangGraph engine      http://localhost:8093/health'
    'M5 Optuna engine         http://localhost:8090'
    'Keycloak                 http://localhost:8180   (admin / admin-change-me, realm ai-lab)'
    'RabbitMQ UI              http://localhost:15672  (guest / guest)'
    'MongoDB                  mongodb://localhost:27017'
) | ForEach-Object { Write-Host "  $_" }
Write-Host ''
Write-Host "  Logs: $LogDir     Stop everything: .\stop-all.ps1" -ForegroundColor Gray
