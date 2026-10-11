[CmdletBinding()]
param(
    [switch]$IncludeShared
)

$targets = @('retailvision-mariadb-canonical', 'retailvision-mongodb-dev')
if ($IncludeShared) {
    $targets += @('retail-vision-kafka', 'retail-vision-minio')
}

foreach ($name in $targets) {
    docker container inspect $name *> $null
    if ($LASTEXITCODE -eq 0) {
        docker stop $name
        if ($LASTEXITCODE -ne 0) { throw "Unable to stop $name" }
    }
}

Write-Output 'Containers stopped without removing containers or volumes.'
