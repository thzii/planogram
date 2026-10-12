[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$repoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$backendRoot = Join-Path $repoRoot 'backend\planogram-backend'
$envFile = Join-Path $backendRoot '.env'

if (-not (Test-Path -LiteralPath $envFile)) {
    throw 'Backend .env is missing. Run Initialize-RetailVisionLocal.ps1 first.'
}

foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line -match '^([^#=]+)=(.*)$') {
        $name = $matches[1].Trim()
        $value = $matches[2].Trim()
        if ($value.StartsWith('<')) { throw "Backend setting $name still contains a placeholder." }
        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
    }
}

# A machine-level DEBUG variable makes Spring log response bodies, including a
# truncated access token. Local startup is intentionally quiet and secret-safe.
Remove-Item Env:DEBUG -ErrorAction SilentlyContinue

Push-Location $backendRoot
try {
    & '.\mvnw.cmd' spring-boot:run
    if ($LASTEXITCODE -ne 0) { throw 'Backend exited with an error.' }
} finally {
    Pop-Location
}
