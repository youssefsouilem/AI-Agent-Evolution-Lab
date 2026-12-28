param(
    [string]$GatewayUrl = 'http://localhost:8089',
    [string]$EurekaUrl = 'http://localhost:8761',
    [string]$Issuer = 'http://localhost:8180/realms/ai-lab',
    [string]$ClientCredentialsFile = (Join-Path $env:LOCALAPPDATA 'EvolutionLab/keycloak-verification/client-credentials.json')
)
$ErrorActionPreference = 'Stop'
function Test-HttpStatus([string]$Name, [string]$Url, [int]$Expected, [hashtable]$Headers = @{}) {
    try {
        $status = [int](Invoke-WebRequest -Uri $Url -Headers $Headers -UseBasicParsing -TimeoutSec 15).StatusCode
    } catch {
        if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
        else { throw "$Name : service injoignable." }
    }
    if ($status -ne $Expected) { throw "$Name : HTTP $status, attendu $Expected." }
    Write-Output "$Name : HTTP $status OK"
}

$discovery = Invoke-RestMethod "$Issuer/.well-known/openid-configuration" -TimeoutSec 10
if ($discovery.issuer -ne $Issuer) { throw 'Issuer Keycloak incompatible avec la configuration attendue.' }
Write-Output 'Realm Keycloak : disponible, issuer correct.'
$registry = Invoke-RestMethod "$EurekaUrl/eureka/apps" -Headers @{ Accept = 'application/json' } -TimeoutSec 10
foreach ($name in @('API-GATEWAY', 'M1-AGENT-SERVICE', 'M3-MISSION-SERVICE', 'ANOMALYDETECTION')) {
    $app = @($registry.applications.application | Where-Object { $_.name -eq $name })
    if (-not ($app.instance | Where-Object { $_.status -eq 'UP' })) { throw "$name absent ou DOWN dans Eureka." }
    Write-Output "Eureka : $name UP"
}
Test-HttpStatus 'Gateway sans jeton' "$GatewayUrl/api/missions" 401
if (-not (Test-Path -LiteralPath $ClientCredentialsFile)) {
    throw 'Client de vérification absent. Fournissez un fichier privé contenant clientId et clientSecret. Aucun secret ne doit être enregistré dans Git.'
}
$credentials = Get-Content -LiteralPath $ClientCredentialsFile -Raw | ConvertFrom-Json
$token = Invoke-RestMethod $discovery.token_endpoint -Method Post -ContentType 'application/x-www-form-urlencoded' -Body @{
    grant_type = 'client_credentials'
    client_id = $credentials.clientId
    client_secret = $credentials.clientSecret
} -TimeoutSec 15
if (-not $token.access_token) { throw 'Aucun jeton reçu de Keycloak.' }
$headers = @{ Authorization = 'Bearer ' + $token.access_token }
Test-HttpStatus 'Gateway vers M3 avec jeton Keycloak' "$GatewayUrl/api/missions?page=0&size=1" 200 $headers
Test-HttpStatus 'Gateway vers M6 avec jeton Keycloak' "$GatewayUrl/api/anomaly-checks/summary" 200 $headers
Test-HttpStatus 'Gateway vers M1 avec jeton Keycloak' "$GatewayUrl/api/agents" 200 $headers
$parts = $token.access_token.Split('.')
$replacement = if ($parts[2].StartsWith('A')) { 'B' } else { 'A' }
$parts[2] = $replacement + $parts[2].Substring(1)
Test-HttpStatus 'Gateway rejette une signature modifiée' "$GatewayUrl/api/missions" 401 @{ Authorization = 'Bearer ' + ($parts -join '.') }
Write-Output 'Vérification terminée : découverte, routage et contrôle JWT fonctionnent ensemble.'
