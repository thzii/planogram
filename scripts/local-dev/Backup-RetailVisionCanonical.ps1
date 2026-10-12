[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$repoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$backendRoot = Join-Path $repoRoot 'backend\planogram-backend'
$envFile = Join-Path $backendRoot '.env'
$backupRoot = Join-Path $backendRoot 'backups'
$passwordLine = Get-Content -LiteralPath $envFile | Where-Object { $_.StartsWith('CANONICAL_MARIADB_ROOT_PASSWORD=') } | Select-Object -First 1
if (-not $passwordLine) { throw 'CANONICAL_MARIADB_ROOT_PASSWORD is missing from the local backend .env' }
$password = $passwordLine.Substring('CANONICAL_MARIADB_ROOT_PASSWORD='.Length)
New-Item -ItemType Directory -Path $backupRoot -Force | Out-Null
$output = Join-Path $backupRoot ("retailvision_dev_{0}.sql" -f (Get-Date -Format 'yyyyMMdd_HHmmss'))

docker exec -e "MYSQL_PWD=$password" retailvision-mariadb-canonical `
    mariadb-dump -uroot --single-transaction --routines --triggers retailvision_dev |
    Set-Content -LiteralPath $output -Encoding utf8
if ($LASTEXITCODE -ne 0) { throw 'Canonical database backup failed' }

Write-Output "Canonical backup created: $output"
