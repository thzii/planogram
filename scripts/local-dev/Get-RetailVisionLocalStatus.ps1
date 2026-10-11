[CmdletBinding()]
param()

$names = @(
    'retailvision-mariadb-canonical',
    'retailvision-mongodb-dev',
    'retail-vision-kafka',
    'retail-vision-minio'
)

foreach ($name in $names) {
    docker container inspect $name *> $null
    if ($LASTEXITCODE -ne 0) {
        Write-Output "$name | MISSING"
        continue
    }
    $status = docker inspect --format '{{.State.Status}}' $name
    $health = docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}n/a{{end}}' $name
    Write-Output "$name | status=$status | health=$health"
}

Get-NetTCPConnection -State Listen -LocalPort 33307,37018,9092,9000,8080,5173 -ErrorAction SilentlyContinue |
    Sort-Object LocalPort |
    Select-Object LocalAddress, LocalPort, OwningProcess
