#Requires -Version 7.0
<#
.SYNOPSIS
Starts one local component in the current terminal. Does not install tools/services or initialize MySQL.
.EXAMPLE
./scripts/start-local.ps1 -Component Backend -DataRoot $env:YIRI_DATA_ROOT
.EXAMPLE
./scripts/start-local.ps1 -Component Frontend -DataRoot $env:YIRI_DATA_ROOT -BackendPort 8080
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [ValidateSet('Backend', 'Frontend')]
    [string]$Component,
    [Parameter(Mandatory)]
    [string]$DataRoot,
    [ValidateRange(1, 65535)]
    [int]$BackendPort = 8080,
    [ValidateRange(1, 65535)]
    [int]$FrontendPort = 5173,
    [string]$MavenCommand = 'mvn',
    [switch]$SkipBuild
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
if (-not [IO.Path]::IsPathRooted($DataRoot)) {
    throw 'DataRoot must be an explicit absolute path on your chosen data drive.'
}
$taskDataRoot = [IO.Path]::GetFullPath($DataRoot)
$taskTemp = Join-Path $taskDataRoot 'temp'
$mavenCache = Join-Path $taskDataRoot 'cache/maven'
$npmCache = Join-Path $taskDataRoot 'cache/npm'
foreach ($directory in @($taskTemp, $mavenCache, $npmCache)) {
    New-Item -ItemType Directory -Path $directory -Force | Out-Null
}
# Current process only. No machine/user-wide environment changes are made.
$env:TEMP = $taskTemp
$env:TMP = $taskTemp
$env:NPM_CONFIG_CACHE = $npmCache

function Resolve-Application([string]$Name) {
    $command = Get-Command $Name -CommandType Application -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if (-not $command) {
        throw "Cannot find $Name. Configure the tool in this terminal first; see docs/local-startup.md."
    }
    return $command.Source
}

if ($Component -eq 'Backend') {
    if ($env:JAVA_HOME) {
        $javaCommand = Resolve-Application (Join-Path $env:JAVA_HOME 'bin/java')
    } else {
        $javaCommand = Resolve-Application 'java'
    }
    $javaInfo = (& $javaCommand '-XshowSettings:properties' '-version' 2>&1 | Out-String)
    if ($LASTEXITCODE -ne 0 -or $javaInfo -notmatch '(?m)^\s*java\.specification\.version\s*=\s*21\s*$') {
        throw 'This course project requires Java 21. Set JAVA_HOME to a JDK 21 installation.'
    }
    foreach ($name in @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'JWT_SECRET')) {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name, 'Process'))) {
            throw "Missing environment variable: $name. No secret values are printed."
        }
    }
    if ([Text.Encoding]::UTF8.GetByteCount($env:JWT_SECRET) -lt 32) {
        throw 'JWT_SECRET requires at least 32 UTF-8 bytes.'
    }
    if (-not $env:SPRING_PROFILES_ACTIVE) { $env:SPRING_PROFILES_ACTIVE = 'dev' }
    if (-not $env:FILE_STORAGE_ROOT) { $env:FILE_STORAGE_ROOT = Join-Path $projectRoot 'backend/storage' }
    if (-not (Test-Path -LiteralPath $env:FILE_STORAGE_ROOT -PathType Container)) {
        throw 'FILE_STORAGE_ROOT does not exist. Preserve backend/storage/demo when copying the project.'
    }
    $env:SERVER_PORT = [string]$BackendPort
    $env:MAVEN_BASEDIR = Join-Path $projectRoot 'backend'
    $env:MAVEN_SKIP_RC = '1'
    $jar = Join-Path $projectRoot 'backend/target/exhibition-backend-1.0.0.jar'
    Push-Location (Join-Path $projectRoot 'backend')
    try {
        if (-not $SkipBuild) {
            $maven = Resolve-Application $MavenCommand
            & $maven '-s' (Join-Path $PSScriptRoot 'maven-settings.xml') "-Dmaven.repo.local=$mavenCache" 'package'
            if ($LASTEXITCODE -ne 0) { throw 'Backend build failed; the server was not started.' }
        }
        if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) { throw 'Build the backend before using -SkipBuild.' }
        Write-Host "Starting backend in this terminal. Health: http://127.0.0.1:$BackendPort/api/health"
        & $javaCommand "-Djava.io.tmpdir=$taskTemp" '-jar' $jar
        if ($LASTEXITCODE -ne 0) { throw "Backend exited with code $LASTEXITCODE." }
    } finally {
        Pop-Location
    }
} else {
    $node = Resolve-Application 'node'
    $npm = Resolve-Application 'npm'
    $nodeText = (& $node '--version').TrimStart('v')
    $nodeVersion = [Version]$nodeText
    if (-not (($nodeVersion -ge [Version]'20.19.0' -and $nodeVersion -lt [Version]'21.0.0') -or $nodeVersion -ge [Version]'22.12.0')) {
        throw 'Vite requires Node ^20.19.0 or >=22.12.0.'
    }
    if (-not (Test-Path -LiteralPath (Join-Path $projectRoot 'frontend/node_modules') -PathType Container)) {
        throw 'Frontend dependencies are missing. Run npm ci --ignore-scripts in frontend first; use the configured data-drive cache.'
    }
    if (-not $env:API_TARGET) { $env:API_TARGET = "http://127.0.0.1:$BackendPort" }
    Push-Location (Join-Path $projectRoot 'frontend')
    try {
        if (-not $SkipBuild) {
            & $npm 'run' 'build'
            if ($LASTEXITCODE -ne 0) { throw 'Frontend build failed; the dev server was not started.' }
        }
        Write-Host "Starting local frontend: http://127.0.0.1:$FrontendPort"
        & $npm 'run' 'dev' '--' '--port' ([string]$FrontendPort)
        if ($LASTEXITCODE -ne 0) { throw "Frontend exited with code $LASTEXITCODE." }
    } finally {
        Pop-Location
    }
}
