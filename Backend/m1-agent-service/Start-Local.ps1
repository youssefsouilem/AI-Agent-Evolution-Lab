$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

# Charger les clés locales sans les afficher et sans remplacer l'environnement fourni.
$dotenv = Join-Path $PSScriptRoot '.env'
if (Test-Path -LiteralPath $dotenv) {
    foreach ($line in Get-Content -LiteralPath $dotenv) {
        if ($line -match '^\s*(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
            $key = $Matches[1]
            $value = $Matches[2].Trim()
            if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or
                    ($value.StartsWith("'") -and $value.EndsWith("'")))) {
                $value = $value.Substring(1, $value.Length - 2)
            }
            if (-not [Environment]::GetEnvironmentVariable($key, 'Process')) {
                [Environment]::SetEnvironmentVariable($key, $value, 'Process')
            }
        }
    }
}
if (-not $env:M1_CORS_ALLOWED_ORIGINS) {
    $env:M1_CORS_ALLOWED_ORIGINS = 'http://localhost:5173,http://localhost:5174,http://127.0.0.1:5173,http://127.0.0.1:5174'
}
$env:EUREKA_ENABLED = 'true'
$maven = Get-Command mvn.cmd -ErrorAction SilentlyContinue
if ($maven) {
    $executable = $maven.Source
} else {
    $candidates = @(Get-ChildItem "$env:ProgramFiles/JetBrains/IntelliJ IDEA */plugins/maven-plugin/lib/maven3/bin/mvn.cmd" -ErrorAction SilentlyContinue)
    if (-not $candidates.Count) { throw 'Maven introuvable : ajoutez Maven au PATH.' }
    $executable = ($candidates | Sort-Object FullName -Descending | Select-Object -First 1).FullName
}
# Le profil prod conserve la vérification JWT ; ne pas activer dev pour contourner CORS.
& $executable -q spring-boot:run '-Dspring-boot.run.profiles=prod' '-Dspring-boot.run.jvmArguments=-Xmx384m' '-Dspring-boot.run.arguments=--spring.jpa.show-sql=false --eureka.instance.ip-address=127.0.0.1 --eureka.instance.hostname=localhost'
exit $LASTEXITCODE
