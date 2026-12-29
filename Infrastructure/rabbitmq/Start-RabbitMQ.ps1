param(
    [string]$RabbitHome,
    [string]$ErlangHome = (Join-Path $env:ProgramFiles 'Erlang OTP')
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath (Join-Path $ErlangHome 'bin/erl.exe'))) {
    throw 'Erlang introuvable : indiquez son dossier avec -ErlangHome.'
}
if ([string]::IsNullOrWhiteSpace($RabbitHome)) {
    $rabbitHomes = @()
    $programFilesRabbit = Join-Path $env:ProgramFiles 'RabbitMQ Server'
    if (Test-Path -LiteralPath $programFilesRabbit) {
        $rabbitHomes += Get-ChildItem -LiteralPath $programFilesRabbit -Directory -Filter 'rabbitmq_server-*' |
            Sort-Object { try { [version]($_.Name -replace '^rabbitmq_server-', '') } catch { [version]'0.0' } } -Descending |
            Select-Object -ExpandProperty FullName
    }
    $localRabbit = Join-Path $env:LOCALAPPDATA 'Programs/RabbitMQ'
    if (Test-Path -LiteralPath $localRabbit) {
        $rabbitHomes += Get-ChildItem -LiteralPath $localRabbit -Directory -Filter 'rabbitmq_server-*' |
            Sort-Object { try { [version]($_.Name -replace '^rabbitmq_server-', '') } catch { [version]'0.0' } } -Descending |
            Select-Object -ExpandProperty FullName
    }
    $RabbitHome = $rabbitHomes | Where-Object {
        Test-Path -LiteralPath (Join-Path $_ 'sbin/rabbitmq-server.bat')
    } | Select-Object -First 1
}
if ([string]::IsNullOrWhiteSpace($RabbitHome)) {
    throw 'RabbitMQ introuvable : installez-le, ou indiquez son dossier avec -RabbitHome.'
}
$rabbitServer = Join-Path $RabbitHome 'sbin/rabbitmq-server.bat'
if (-not (Test-Path -LiteralPath $rabbitServer)) {
    throw 'RabbitMQ introuvable : installez-le, ou indiquez son dossier avec -RabbitHome.'
}
$managementHeaders = @{ Authorization = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes('guest:guest')) }
try {
    $existing = Invoke-RestMethod 'http://127.0.0.1:15672/api/overview' -Headers $managementHeaders -TimeoutSec 2
    Write-Output "RabbitMQ is ready. Node: $($existing.node). Management: http://localhost:15672."
    return
} catch {
    Write-Verbose "RabbitMQ Management is not reachable yet: $($_.Exception.Message)"
}
$rabbitService = Get-Service -Name 'RabbitMQ' -ErrorAction SilentlyContinue
$amqpListener = Get-NetTCPConnection -State Listen -LocalPort 5672 -ErrorAction SilentlyContinue |
    Select-Object -First 1
if ($amqpListener -and $rabbitService -and $rabbitService.Status -eq 'Running') {
    $env:ERLANG_HOME = $ErlangHome
    & (Join-Path $RabbitHome 'sbin/rabbitmq-plugins.bat') enable rabbitmq_management
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not enable rabbitmq_management. Check the RabbitMQ log.'
    }
    try {
        Restart-Service -Name 'RabbitMQ' -Force -ErrorAction Stop
    } catch {
        throw 'Plugin enabled. Run PowerShell as Administrator, execute Restart-Service RabbitMQ, then rerun this script.'
    }
    $deadline = (Get-Date).AddSeconds(75)
    do {
        try {
            $overview = Invoke-RestMethod 'http://127.0.0.1:15672/api/overview' -Headers $managementHeaders -TimeoutSec 2
            Write-Output "RabbitMQ is ready. Node: $($overview.node). Management: http://localhost:15672; AMQP: localhost:5672."
            return
        } catch {
            Write-Verbose "Waiting for RabbitMQ Management: $($_.Exception.Message)"
        }
        Start-Sleep -Seconds 2
    } while ((Get-Date) -lt $deadline)
    throw 'RabbitMQ restarted but its management UI did not respond. Check the RabbitMQ log.'
}
if ($amqpListener) {
    throw 'AMQP port 5672 is already in use by another broker, but the management UI on 15672 is unavailable. Do not start a second broker.'
}
# Ces variables sont limitées à ce terminal et à ses processus enfants.
$env:ERLANG_HOME = $ErlangHome
$env:RABBITMQ_BASE = Join-Path $env:LOCALAPPDATA 'EvolutionLab/RabbitMQ'
$env:RABBITMQ_CONFIG_FILE = Join-Path $PSScriptRoot 'rabbitmq.conf'
$env:RABBITMQ_ENABLED_PLUGINS_FILE = Join-Path $PSScriptRoot 'enabled_plugins'
$env:RABBITMQ_NODENAME = 'ailab@localhost'
$env:RABBITMQ_SERVER_ADDITIONAL_ERL_ARGS = '+S 2:2'
$env:RABBITMQ_CTL_ERL_ARGS = '+S 1:1'
New-Item -ItemType Directory -Path $env:RABBITMQ_BASE -Force | Out-Null
& $rabbitServer -detached
if ($LASTEXITCODE -ne 0) { throw 'RabbitMQ ne peut pas démarrer. Consultez les journaux sous LOCALAPPDATA/EvolutionLab/RabbitMQ/log.' }
$deadline = (Get-Date).AddSeconds(75)
do {
    try {
        $overview = Invoke-RestMethod 'http://127.0.0.1:15672/api/overview' -Headers $managementHeaders -TimeoutSec 2
        if ($overview.node -eq 'ailab@localhost') {
            Write-Output 'RabbitMQ prêt : http://localhost:15672 ; AMQP : localhost:5672.'
            return
        }
    } catch { }
    Start-Sleep -Seconds 2
} while ((Get-Date) -lt $deadline)
throw 'RabbitMQ is not ready yet. Check logs under LOCALAPPDATA/EvolutionLab/RabbitMQ/log.'
