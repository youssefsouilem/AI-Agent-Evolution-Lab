param(
    [switch]$Restart,
    [ValidateSet('All', 'Engine', 'Backend')][string]$Component = 'All'
)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$python = Join-Path $PSScriptRoot 'ai-engine/.venv/Scripts/python.exe'
function Find-Maven {
    $command = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }
    $candidates = @(Get-ChildItem -Path "$env:ProgramFiles/JetBrains/IntelliJ IDEA */plugins/maven-plugin/lib/maven3/bin/mvn.cmd" -ErrorAction SilentlyContinue)
    if ($candidates.Count) { return ($candidates | Sort-Object FullName -Descending | Select-Object -First 1).FullName }
    throw 'Maven introuvable. Installez Maven ou ajoutez son dossier bin au PATH.'
}
if ($Component -eq 'Engine') {
    Set-Location -LiteralPath (Join-Path $PSScriptRoot 'ai-engine')
    & $python -m uvicorn main:app --host 127.0.0.1 --port 8093 --no-use-colors
    exit $LASTEXITCODE
}
if ($Component -eq 'Backend') {
    # Tous les composants de ce lanceur tournent sur ce PC : ne pas annoncer une IP Wi-Fi changeante.
    & (Find-Maven) spring-boot:run -q '-Dspring-boot.run.profiles=m1,eureka,rabbitmq,keycloak' '-Dspring-boot.run.jvmArguments=-Xmx384m' '-Dspring-boot.run.arguments=--eureka.instance.ip-address=127.0.0.1 --eureka.instance.hostname=localhost'
    exit $LASTEXITCODE
}
if (-not (Test-Path -LiteralPath $python)) { throw 'Installez les dépendances Python dans ai-engine/.venv avec requirements.lock.txt.' }
[void](Find-Maven)
function Port-Open([int]$Port) {
    $client = New-Object Net.Sockets.TcpClient
    try { $task = $client.ConnectAsync('127.0.0.1', $Port); return ($task.Wait(700) -and $client.Connected) }
    catch { return $false } finally { $client.Dispose() }
}
foreach ($dependency in @(@('Eureka',8761), @('Keycloak',8180), @('RabbitMQ',5672), @('MySQL',3306))) {
    if (-not (Port-Open $dependency[1])) { throw "$($dependency[0]) doit être démarré sur le port $($dependency[1])." }
}
foreach ($dependency in @(@('M1',8081), @('M6',8086))) {
    if (-not (Port-Open $dependency[1])) { Write-Warning "$($dependency[0]) est arrêté : les appels concernés échoueront explicitement." }
}
if ($Restart) {
    foreach ($port in @(8083,8093)) {
        $lines = @(netstat -ano | Select-String ":$port\s+.*LISTENING\s+(\d+)$")
        $processIds = @($lines | ForEach-Object { [int]$_.Matches[0].Groups[1].Value } | Sort-Object -Unique)
        foreach ($processId in $processIds) {
            $process = Get-CimInstance Win32_Process -Filter "ProcessId=$processId"
            if (-not $process) { continue }
            $expected = ($port -eq 8083 -and $process.CommandLine -match 'tn\.esprit\.mission\.MissionApplication') -or
                        ($port -eq 8093 -and $process.Name -match '^python' -and $process.CommandLine -match 'uvicorn')
            if (-not $expected) { throw "Le port $port est occupé par un autre processus ; arrêt automatique refusé." }
            Stop-Process -Id $processId
        }
    }
}
# Secret du pont Java/Python conservé hors dépôt ; aucun JWT utilisateur n'est enregistré.
$privateDirectory = Join-Path $env:LOCALAPPDATA 'EvolutionLab/m3'
New-Item -ItemType Directory -Path $privateDirectory -Force | Out-Null
$credentialFile = Join-Path $privateDirectory 'bridge.json'
if (-not $env:ORCHESTRATOR_TOKEN) {
    if (Test-Path -LiteralPath $credentialFile) {
        $env:ORCHESTRATOR_TOKEN = (Get-Content -LiteralPath $credentialFile -Raw | ConvertFrom-Json).token
    } else {
        $bytes = New-Object byte[] 32
        $random = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $random.GetBytes($bytes) } finally { $random.Dispose() }
        $env:ORCHESTRATOR_TOKEN = [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
        @{token=$env:ORCHESTRATOR_TOKEN} | ConvertTo-Json | Set-Content -LiteralPath $credentialFile
    }
}
$env:M1_MODE = 'real'
$env:M1_BASE_URL = ''
$env:M6_BASE_URL = ''
$env:M1_SERVICE_ID = 'agent-service'
$env:M6_SERVICE_ID = 'AnomalyDetection'
$env:EUREKA_ENABLED = 'true'
$env:EUREKA_SERVER_URL = 'http://localhost:8761/eureka/'
$env:SECURITY_ENABLED = 'true'
if (Test-Path -LiteralPath (Join-Path $PSScriptRoot 'application-local.properties')) {
    $env:SPRING_CONFIG_ADDITIONAL_LOCATION = 'optional:file:./application-local.properties'
}
$logs = Join-Path $PSScriptRoot 'logs'
New-Item -ItemType Directory -Path $logs -Force | Out-Null
$shell = (Get-Process -Id $PID).Path
foreach ($entry in @(@('Engine',8093), @('Backend',8083))) {
    if (-not (Port-Open $entry[1])) {
        Start-Process -FilePath $shell -WindowStyle Hidden -ArgumentList @('-NoProfile','-File',('"'+$PSCommandPath+'"'),'-Component',$entry[0]) `
            -RedirectStandardOutput (Join-Path $logs "$($entry[0]).out.log") -RedirectStandardError (Join-Path $logs "$($entry[0]).err.log") | Out-Null
    }
    $deadline = (Get-Date).AddSeconds(120)
    while (-not (Port-Open $entry[1]) -and (Get-Date) -lt $deadline) { Start-Sleep -Seconds 2 }
    if (-not (Port-Open $entry[1])) { throw "$($entry[0]) n'a pas démarré : consultez $logs." }
}
try {
    $health = Invoke-RestMethod 'http://localhost:8083/actuator/health' -TimeoutSec 5
    Write-Output "M3 : $($health.status). Moteur réel : http://localhost:8093/health. API publique : http://localhost:8089/m3/api/missions"
} catch { throw 'M3 écoute mais son contrôle de santé échoue. Consultez les journaux et /actuator/health avec un compte ADMIN.' }
