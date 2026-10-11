[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$repoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$workerRoot = Join-Path $repoRoot 'be\ai-worker'
$envFile = Join-Path $workerRoot '.env'
$python = Join-Path $workerRoot '.venv\Scripts\python.exe'

if (-not (Test-Path -LiteralPath $envFile)) {
    throw 'Worker .env is missing. Run Initialize-RetailVisionLocal.ps1 first.'
}
if (-not (Test-Path -LiteralPath $python)) {
    throw 'Worker virtual environment is missing. Follow RETAILVISION_LOCAL_DEPLOYMENT.md first-time setup.'
}

foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line -match '^([^#=]+)=(.*)$') {
        $name = $matches[1].Trim()
        $value = $matches[2].Trim()
        if ($value.StartsWith('<')) { throw "Worker setting $name still contains a placeholder." }
        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
    }
}

Push-Location $workerRoot
try {
    & $python worker.py
    if ($LASTEXITCODE -ne 0) { throw 'AI worker exited with an error.' }
} finally {
    Pop-Location
}
