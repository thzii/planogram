[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$repoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$backendRoot = Join-Path $repoRoot 'backend\planogram-backend'
$workerRoot = Join-Path $repoRoot 'backend\ai-worker'
$backendEnv = Join-Path $backendRoot '.env'
$workerEnv = Join-Path $workerRoot '.env'
$composeFile = Join-Path $backendRoot 'docker-compose.yml'
$schemaFile = Join-Path $backendRoot 'database\schema.sql'

function New-LocalSecret {
    $bytes = New-Object byte[] 32
    $generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $generator.GetBytes($bytes) } finally { $generator.Dispose() }
    return -join ($bytes | ForEach-Object { $_.ToString('x2') })
}

function Read-EnvValue([string]$path, [string]$name) {
    if (-not (Test-Path -LiteralPath $path)) { return $null }
    $prefix = "$name="
    $line = Get-Content -LiteralPath $path | Where-Object { $_.StartsWith($prefix) } | Select-Object -First 1
    if ($null -eq $line) { return $null }
    return $line.Substring($prefix.Length).Trim()
}

function Set-EnvValue([string]$path, [string]$name, [string]$value) {
    $lines = [System.Collections.Generic.List[string]]::new()
    if (Test-Path -LiteralPath $path) {
        Get-Content -LiteralPath $path | ForEach-Object { $lines.Add($_) }
    }
    $prefix = "$name="
    $index = -1
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i].StartsWith($prefix)) { $index = $i; break }
    }
    if ($index -ge 0) { $lines[$index] = "$name=$value" } else { $lines.Add("$name=$value") }
    Set-Content -LiteralPath $path -Value $lines -Encoding utf8
}

function Ensure-Secret([string]$path, [string]$name) {
    $value = Read-EnvValue $path $name
    if ([string]::IsNullOrWhiteSpace($value) -or $value.StartsWith('<') -or $value.Length -lt 32) {
        $value = New-LocalSecret
        Set-EnvValue $path $name $value
    }
    return $value
}

function Test-ContainerExists([string]$name) {
    $found = docker ps -a --filter "name=^/$name$" --format '{{.Names}}'
    return $found -eq $name
}

function Read-ContainerEnvValue([string]$containerName, [string]$name) {
    $prefix = "$name="
    $lines = docker inspect --format '{{range .Config.Env}}{{println .}}{{end}}' $containerName
    if ($LASTEXITCODE -ne 0) { throw "Unable to inspect $containerName configuration" }
    $line = $lines | Where-Object { $_.StartsWith($prefix) } | Select-Object -First 1
    if ($null -eq $line) { return $null }
    return $line.Substring($prefix.Length)
}

function Assert-PortAvailable([int]$port, [string]$containerName) {
    if (Test-ContainerExists $containerName) { return }
    $listener = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue
    if ($listener) { throw "Port $port is already in use; refusing to create $containerName." }
}

function Wait-Healthy([string]$name, [int]$attempts = 60) {
    for ($i = 0; $i -lt $attempts; $i++) {
        $state = docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' $name
        if ($LASTEXITCODE -eq 0 -and $state -eq 'healthy') { return }
        if ($state -eq 'unhealthy' -or $state -eq 'exited') { throw "$name entered state $state" }
        Start-Sleep -Seconds 2
    }
    throw "$name did not become healthy in time"
}

function Wait-TcpPort([int]$port, [int]$attempts = 30) {
    for ($i = 0; $i -lt $attempts; $i++) {
        $client = New-Object System.Net.Sockets.TcpClient
        try {
            $async = $client.BeginConnect('127.0.0.1', $port, $null, $null)
            if ($async.AsyncWaitHandle.WaitOne(1000) -and $client.Connected) {
                $client.EndConnect($async)
                return
            }
        } catch { } finally { $client.Dispose() }
        Start-Sleep -Seconds 1
    }
    throw "127.0.0.1:$port did not become reachable"
}

function Invoke-MariaQuery([string]$password, [string]$sql) {
    $result = docker exec -e "MYSQL_PWD=$password" retailvision-mariadb-canonical `
        mariadb -uroot -N -s -e $sql
    if ($LASTEXITCODE -ne 0) { throw 'Canonical MariaDB query failed' }
    return ($result | Out-String).Trim()
}

if (-not (Test-Path -LiteralPath $backendEnv)) {
    Copy-Item -LiteralPath (Join-Path $backendRoot '.env.example') -Destination $backendEnv
}
if (-not (Test-Path -LiteralPath $workerEnv)) {
    Copy-Item -LiteralPath (Join-Path $workerRoot '.env.example') -Destination $workerEnv
}
if (-not (Test-Path -LiteralPath "$backendEnv.pre-p0-007")) {
    Copy-Item -LiteralPath $backendEnv -Destination "$backendEnv.pre-p0-007"
}
if (-not (Test-Path -LiteralPath "$workerEnv.pre-p0-007")) {
    Copy-Item -LiteralPath $workerEnv -Destination "$workerEnv.pre-p0-007"
}

$rootPassword = Ensure-Secret $backendEnv 'CANONICAL_MARIADB_ROOT_PASSWORD'
$databasePassword = Ensure-Secret $backendEnv 'CANONICAL_MARIADB_PASSWORD'
$adminPassword = Ensure-Secret $backendEnv 'DEV_SEED_ADMIN_PASSWORD'
$callbackSecret = Ensure-Secret $backendEnv 'AI_CALLBACK_SECRET'
$jwtSecret = Ensure-Secret $backendEnv 'JWT_SECRET'
$minioRootPassword = Ensure-Secret $backendEnv 'MINIO_ROOT_PASSWORD'
$minioRootUser = Read-EnvValue $backendEnv 'MINIO_ROOT_USER'
if ([string]::IsNullOrWhiteSpace($minioRootUser) -or $minioRootUser.StartsWith('<')) {
    $minioRootUser = 'retailvision-dev'
    Set-EnvValue $backendEnv 'MINIO_ROOT_USER' $minioRootUser
}

$backendSettings = [ordered]@{
    MARIADB_HOST = '127.0.0.1'
    MARIADB_PORT = '33307'
    MARIADB_DATABASE = 'retailvision_dev'
    MARIADB_USERNAME = 'rv_dev'
    MARIADB_PASSWORD = $databasePassword
    MONGODB_URI = 'mongodb://127.0.0.1:37018/retailvision_dev'
    MINIO_ENDPOINT = 'http://127.0.0.1:9000'
    MINIO_ACCESS_KEY = $minioRootUser
    MINIO_SECRET_KEY = $minioRootPassword
    MINIO_BUCKET = 'retailvision-legacy'
    MINIO_PRIVATE_BUCKET = 'retailvision-dev-private'
    MINIO_PORT = '9000'
    MINIO_CONSOLE_PORT = '9001'
    KAFKA_BOOTSTRAP_SERVERS = 'localhost:9092'
    INSPECTION_KAFKA_TOPIC = 'retailvision.dev.inspection.requests'
    EMBEDDING_KAFKA_TOPIC = 'retailvision.dev.product-embedding.requests'
    DEV_SEED_ENABLED = 'true'
    DEV_SEED_ADMIN_USERNAME = 'dev.admin'
    JWT_SECRET = $jwtSecret
}
foreach ($entry in $backendSettings.GetEnumerator()) {
    Set-EnvValue $backendEnv $entry.Key $entry.Value
}

$workerSettings = [ordered]@{
    BACKEND_BASE_URL = 'http://localhost:8080'
    BACKEND_API_URL = 'http://localhost:8080/api/inspections/ai-callback'
    BACKEND_JWT_TOKEN = ''
    BACKEND_USERNAME = 'dev.admin'
    BACKEND_PASSWORD = $adminPassword
    AI_CALLBACK_SECRET = $callbackSecret
    KAFKA_BROKER = 'localhost:9092'
    KAFKA_TOPIC = 'retailvision.dev.inspection.requests'
    KAFKA_EMBEDDING_TOPIC = 'retailvision.dev.product-embedding.requests'
    KAFKA_CONSUMER_GROUP = 'planogram-ai-worker-dev'
}
foreach ($entry in $workerSettings.GetEnumerator()) {
    Set-EnvValue $workerEnv $entry.Key $entry.Value
}

$sharedServices = @(
    @('retail-vision-kafka', 'kafka', 9092),
    @('retail-vision-minio', 'minio', 9000)
)
Push-Location $backendRoot
try {
    foreach ($service in $sharedServices) {
        if (Test-ContainerExists $service[0]) {
            if ($service[1] -eq 'minio') {
                $containerUser = Read-ContainerEnvValue $service[0] 'MINIO_ROOT_USER'
                $containerPassword = Read-ContainerEnvValue $service[0] 'MINIO_ROOT_PASSWORD'
                if ($containerUser -ne $minioRootUser -or $containerPassword -ne $minioRootPassword) {
                    throw 'Existing MinIO credentials do not match the ignored backend .env. Reconcile the container configuration while preserving its data volume before starting RetailVision.'
                }
            }
            docker start $service[0] *> $null
            if ($LASTEXITCODE -ne 0) { throw "Unable to start $($service[0])" }
        } else {
            Assert-PortAvailable $service[2] $service[0]
            if ($service[1] -eq 'minio') { Assert-PortAvailable 9001 $service[0] }
            docker compose --env-file $backendEnv -f $composeFile up -d $service[1]
            if ($LASTEXITCODE -ne 0) { throw "Unable to create $($service[0])" }
        }
    }
} finally {
    Pop-Location
}
Wait-TcpPort 9092
Wait-TcpPort 9000

Assert-PortAvailable 33307 'retailvision-mariadb-canonical'
Assert-PortAvailable 37018 'retailvision-mongodb-dev'

Push-Location $backendRoot
try {
    foreach ($service in @(@('retailvision-mariadb-canonical', 'mariadb-canonical'), @('retailvision-mongodb-dev', 'mongodb-dev'))) {
        if (Test-ContainerExists $service[0]) {
            docker start $service[0] *> $null
            if ($LASTEXITCODE -ne 0) { throw "Unable to start $($service[0])" }
        } else {
            docker compose --env-file $backendEnv -f $composeFile up -d $service[1]
            if ($LASTEXITCODE -ne 0) { throw "Unable to create $($service[0])" }
        }
    }
} finally {
    Pop-Location
}

Wait-Healthy 'retailvision-mariadb-canonical'
Wait-Healthy 'retailvision-mongodb-dev'

$tableCountText = Invoke-MariaQuery $rootPassword "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='retailvision_dev';"
$tableCount = [int]$tableCountText
if ($tableCount -eq 0) {
    $canonicalSql = [System.IO.File]::ReadAllText($schemaFile)
    $occurrences = [regex]::Matches($canonicalSql, '\bretailvision_db\b').Count
    if ($occurrences -ne 3) {
        throw "Expected exactly three canonical database-name references, found $occurrences; schema was not imported."
    }
    $developmentSql = [regex]::Replace($canonicalSql, '\bretailvision_db\b', 'retailvision_dev')
    $developmentSql | docker exec -i -e "MYSQL_PWD=$rootPassword" retailvision-mariadb-canonical mariadb -uroot
    if ($LASTEXITCODE -ne 0) { throw 'Canonical schema import failed' }
    $tableCount = [int](Invoke-MariaQuery $rootPassword "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='retailvision_dev';")
} elseif ($tableCount -ne 13) {
    throw "Canonical database has $tableCount tables; refusing partial/repeated import."
}

if ($tableCount -ne 13) { throw "Expected 13 canonical tables, found $tableCount." }

Write-Output 'RetailVision local infrastructure is ready.'
Write-Output 'Canonical MariaDB: healthy, 13 tables, 127.0.0.1:33307/retailvision_dev'
Write-Output 'Development MongoDB: healthy, 127.0.0.1:37018/retailvision_dev'
Write-Output 'Kafka and MinIO: reachable; existing containers were reused or missing containers were created.'
Write-Output 'Local secrets were written only to ignored .env files; no secret value was printed.'
