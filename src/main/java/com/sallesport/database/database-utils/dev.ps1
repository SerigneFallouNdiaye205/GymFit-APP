$ErrorActionPreference = 'Stop'

$envFile = Join-Path $PSScriptRoot '.env'
if (-not (Test-Path -LiteralPath $envFile)) {
    throw "Fichier de configuration absent. Copiez database/.env.example vers database/.env puis adaptez les mots de passe."
}

foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)\s*$') {
        $name = $Matches[1]
        $value = $Matches[2].Trim()
        if ($value.Length -ge 2 -and $value.StartsWith('"') -and $value.EndsWith('"')) {
            $value = $value.Substring(1, $value.Length - 2)
        }
        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
    }
}

$composeFile = Join-Path $PSScriptRoot 'compose.yaml'
& docker compose --env-file $envFile -f $composeFile up -d
if ($LASTEXITCODE -ne 0) {
    throw "Impossible de demarrer MySQL avec Docker Compose (code $LASTEXITCODE)."
}

$databaseReady = $false
for ($attempt = 0; $attempt -lt 60; $attempt++) {
    & docker compose --env-file $envFile -f $composeFile exec -T mysql `
        mysqladmin ping -h 127.0.0.1 -u root "--password=$env:MYSQL_ROOT_PASSWORD" --silent *> $null
    if ($LASTEXITCODE -eq 0) {
        $databaseReady = $true
        break
    }
    Start-Sleep -Seconds 2
}
if (-not $databaseReady) {
    throw "MySQL n'est pas pret apres 120 secondes. Consultez les journaux avec docker compose --env-file database/.env -f database/compose.yaml logs mysql."
}

$projectRoot = Resolve-Path (Join-Path $PSScriptRoot '..')
Push-Location $projectRoot
try {
    & mvn javafx:run
    if ($LASTEXITCODE -ne 0) {
        throw "L'application s'est arretee avec le code $LASTEXITCODE."
    }
}
finally {
    Pop-Location
}
