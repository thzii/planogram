[CmdletBinding(SupportsShouldProcess)]
param(
    [Parameter(Mandatory)]
    [ValidatePattern('^[A-Za-z0-9._-]{3,100}$')]
    [string]$Username,

    [Parameter(Mandatory)]
    [ValidatePattern('^[^@\s]+@[^@\s]+\.[^@\s]+$')]
    [string]$Email,

    [Parameter(Mandatory)]
    [ValidateLength(2, 200)]
    [string]$FullName,

    [ValidatePattern('^[0-9+(). -]{0,30}$')]
    [string]$Phone = '',

    [string]$BackendEnv = '',

    [string]$ContainerName = 'retailvision-mariadb-canonical'
)

$ErrorActionPreference = 'Stop'

if (-not $BackendEnv) {
    $BackendEnv = Join-Path $PSScriptRoot '..\..\backend\planogram-backend\.env'
}

function Read-DotEnvValue([string]$Path, [string]$Key) {
    $line = Get-Content -LiteralPath $Path | Where-Object {
        $_ -match ('^\s*' + [regex]::Escape($Key) + '\s*=')
    } | Select-Object -First 1
    if (-not $line) { throw "Missing $Key in $Path" }
    return (($line -split '=', 2)[1].Trim().Trim('"').Trim("'"))
}

function ConvertTo-SqlLiteral([string]$Value) {
    return $Value.Replace("'", "''")
}

if (-not (Test-Path -LiteralPath $BackendEnv)) { throw "Backend .env not found: $BackendEnv" }
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw 'Docker CLI was not found.' }
if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Java was not found.' }

$cryptoJar = Get-ChildItem -LiteralPath (Join-Path $env:USERPROFILE '.m2\repository\org\springframework\security\spring-security-crypto') `
    -Filter 'spring-security-crypto-*.jar' -Recurse -File | Where-Object { $_.Name -notmatch '-(sources|javadoc|tests)\.jar$' } `
    | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $cryptoJar) { throw 'spring-security-crypto JAR was not found. Compile the backend first.' }

$securePassword = Read-Host 'New SYSTEM_ADMIN password (minimum 8 characters)' -AsSecureString
$plainPassword = [System.Net.NetworkCredential]::new('', $securePassword).Password
if ($plainPassword.Length -lt 8) { throw 'Password must contain at least 8 characters.' }

$startInfo = [System.Diagnostics.ProcessStartInfo]::new()
$startInfo.FileName = (Get-Command java).Source
$helperPath = Join-Path $PSScriptRoot 'SystemAdminPasswordHasher.java'
$startInfo.Arguments = '--class-path "' + $cryptoJar.FullName.Replace('"', '\"') + '" "' + $helperPath.Replace('"', '\"') + '"'
$startInfo.RedirectStandardInput = $true
$startInfo.RedirectStandardOutput = $true
$startInfo.RedirectStandardError = $true
$startInfo.UseShellExecute = $false
$hasher = [System.Diagnostics.Process]::Start($startInfo)
$hasher.StandardInput.WriteLine($plainPassword)
$hasher.StandardInput.Close()
$plainPassword = $null
$passwordHash = $hasher.StandardOutput.ReadToEnd().Trim()
$hashError = $hasher.StandardError.ReadToEnd()
$hasher.WaitForExit()
if ($hasher.ExitCode -ne 0 -or -not $passwordHash.StartsWith('$2')) {
    throw "BCrypt generation failed: $hashError"
}

$rootPassword = Read-DotEnvValue $BackendEnv 'CANONICAL_MARIADB_ROOT_PASSWORD'
$database = Read-DotEnvValue $BackendEnv 'MARIADB_DATABASE'
$safeUsername = ConvertTo-SqlLiteral $Username.Trim().ToLowerInvariant()
$safeEmail = ConvertTo-SqlLiteral $Email.Trim().ToLowerInvariant()
$safeName = ConvertTo-SqlLiteral $FullName.Trim()
$safePhone = ConvertTo-SqlLiteral $Phone.Trim()
$safeHash = ConvertTo-SqlLiteral $passwordHash
$userId = [guid]::NewGuid().ToString()

$exists = docker exec -e "MYSQL_PWD=$rootPassword" $ContainerName mariadb -uroot -N $database `
    -e "SELECT COUNT(*) FROM ``user`` WHERE Username='$safeUsername' OR LOWER(Email)='$safeEmail';"
if ($LASTEXITCODE -ne 0) { throw 'Could not query MariaDB.' }
if ([int]$exists -gt 0) { throw 'A user with this username or email already exists.' }

$sql = "INSERT INTO ``user`` (UserID, OrgID, Role, Username, PasswordHash, FullName, Email, Phone, IsActive, CreatedAt, UpdatedAt) VALUES ('$userId', NULL, 'SYSTEM_ADMIN', '$safeUsername', '$safeHash', '$safeName', '$safeEmail', NULLIF('$safePhone',''), TRUE, NOW(), NOW());"
if ($PSCmdlet.ShouldProcess("$safeUsername ($safeEmail)", 'Create SYSTEM_ADMIN account')) {
    docker exec -e "MYSQL_PWD=$rootPassword" $ContainerName mariadb -uroot $database -e $sql
    if ($LASTEXITCODE -ne 0) { throw 'SYSTEM_ADMIN creation failed.' }
    Write-Output "SYSTEM_ADMIN created: username=$safeUsername, email=$safeEmail, userId=$userId"
}
