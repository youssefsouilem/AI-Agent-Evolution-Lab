param(
    [string]$RabbitHome = (Join-Path $env:LOCALAPPDATA 'Programs/RabbitMQ/rabbitmq_server-4.4.2'),
    [string]$ErlangHome = (Join-Path $env:ProgramFiles 'Erlang OTP')
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath (Join-Path $ErlangHome 'bin/erl.exe'))) {
    throw 'Erlang introuvable : indiquez son dossier avec -ErlangHome.'
}
$rabbitServer = Join-Path $RabbitHome 'sbin/rabbitmq-server.bat'
if (-not (Test-Path -LiteralPath $rabbitServer)) {
    throw 'RabbitMQ introuvable : voir README.md ou indiquer son dossier avec -RabbitHome.'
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
$managementHeaders = @{ Authorization = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes('guest:guest')) }
try {
    $existing = Invoke-RestMethod 'http://127.0.0.1:15672/api/overview' -Headers $managementHeaders -TimeoutSec 2
    if ($existing.node -eq 'ailab@localhost') {
        Write-Output 'Le broker commun ailab@localhost est déjà démarré : http://localhost:15672.'
        return
    }
    throw 'Le port 15672 est utilisé par un autre broker. Ne démarrez pas une deuxième instance.'
} catch {
    if ($_.Exception.Message -like 'Le port 15672*') { throw }
}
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
throw 'RabbitMQ pas encore prêt. Consultez les journaux sous LOCALAPPDATA/EvolutionLab/RabbitMQ/log.'
