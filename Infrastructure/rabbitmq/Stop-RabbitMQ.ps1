param(
    [string]$RabbitHome = (Join-Path $env:LOCALAPPDATA 'Programs/RabbitMQ/rabbitmq_server-4.4.2'),
    [string]$ErlangHome = (Join-Path $env:ProgramFiles 'Erlang OTP')
)
$ErrorActionPreference = 'Stop'
$env:ERLANG_HOME = $ErlangHome
$env:RABBITMQ_CTL_ERL_ARGS = '+S 1:1'
$rabbitCtl = Join-Path $RabbitHome 'sbin/rabbitmqctl.bat'
if (-not (Test-Path -LiteralPath $rabbitCtl)) { throw 'Outil rabbitmqctl introuvable.' }
& $rabbitCtl -n ailab@localhost stop
if ($LASTEXITCODE -ne 0) { throw 'Arrêt du broker non confirmé.' }
