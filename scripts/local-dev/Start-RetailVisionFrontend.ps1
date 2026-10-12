[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$repoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$frontendRoot = Join-Path $repoRoot 'frontend'
$packageFile = Join-Path $frontendRoot 'package.json'

if (-not (Test-Path -LiteralPath $packageFile)) {
    throw 'Frontend package.json is missing.'
}

Push-Location $frontendRoot
try {
    if (-not (Test-Path -LiteralPath 'node_modules')) {
        throw 'Frontend dependencies are missing. Run npm install from the frontend directory.'
    }
    & npm run dev
    if ($LASTEXITCODE -ne 0) { throw 'Frontend exited with an error.' }
} finally {
    Pop-Location
}
