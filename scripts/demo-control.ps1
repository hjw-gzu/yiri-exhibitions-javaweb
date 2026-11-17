#Requires -Version 7.0
<# Runs the existing local demo in this terminal; never initializes or resets a database. #>
[CmdletBinding()]
param(
    [ValidateSet('Start', 'Stop', 'Status', 'Check')][string]$Action = 'Start',
    [string]$ConfigPath = $env:YIRI_LOCAL_CONFIG,
    [switch]$NoBrowser
)
$ErrorActionPreference = 'Stop'
if (-not $ConfigPath) { $ConfigPath = 'E:/CodexData/work/yiri-local/local-settings.json' }
if (-not (Test-Path -LiteralPath $ConfigPath -PathType Leaf)) {
    throw '找不到本机启动配置，请参照 docs/local-demo-launcher.md 配置；不会自动创建或清空数据库。'
}
$config = Get-Content -LiteralPath $ConfigPath -Raw | ConvertFrom-Json
$projectRoot = Split-Path -Parent $PSScriptRoot
$runtimeRoot = [IO.Path]::GetFullPath($config.RuntimeRoot)
if (-not [IO.Path]::IsPathRooted($config.RuntimeRoot)) { throw 'RuntimeRoot 必须是绝对路径。' }
$env:TEMP = Join-Path $runtimeRoot 'temp'; $env:TMP = $env:TEMP
New-Item -ItemType Directory -Path $runtimeRoot, $env:TEMP -Force | Out-Null
$stateFile = Join-Path $runtimeRoot 'manager.json'
$stopFile = Join-Path $runtimeRoot 'stop-request.txt'
$url = "http://127.0.0.1:$($config.FrontendPort)/"

function Read-Manager {
    if (-not (Test-Path -LiteralPath $stateFile)) { return $null }
    $saved = Get-Content -LiteralPath $stateFile -Raw | ConvertFrom-Json
    $owner = Get-Process -Id $saved.ProcessId -ErrorAction SilentlyContinue
    if (-not $owner -or $owner.StartTime.ToUniversalTime().Ticks.ToString() -ne $saved.StartTicks) { return $null }
    return $saved
}
function Test-Port([int]$Port) {
    $client = [Net.Sockets.TcpClient]::new()
    try { return $client.ConnectAsync('127.0.0.1', $Port).Wait(500) -and $client.Connected }
    catch { return $false } finally { $client.Dispose() }
}
function Wait-Ready([scriptblock]$Probe, [int]$Seconds, [string]$Message) {
    $until = [DateTime]::UtcNow.AddSeconds($Seconds)
    while ([DateTime]::UtcNow -lt $until) {
        if (& $Probe) { return }
        foreach ($child in $script:children) { if ($child.Process.HasExited) { throw "$Message（进程已退出，请查看 $runtimeRoot 中的日志）" } }
        Start-Sleep -Milliseconds 500
    }
    throw "$Message（启动超时，请查看 $runtimeRoot 中的日志）"
}
function Open-Page {
    if (-not $NoBrowser) {
        $info = [Diagnostics.ProcessStartInfo]::new($url); $info.UseShellExecute = $true
        [Diagnostics.Process]::Start($info) | Out-Null
    }
}
if ($Action -eq 'Status') {
    [pscustomobject]@{ Managed = [bool](Read-Manager); Database = Test-Port $config.DatabasePort; Backend = Test-Port $config.BackendPort; Frontend = Test-Port $config.FrontendPort; Url = $url }
    return
}
if ($Action -eq 'Stop') {
    $manager = Read-Manager
    if (-not $manager) { Write-Host '没有找到独立启动窗口；不会关闭其他应用。'; return }
    Set-Content -LiteralPath $stopFile -Value $manager.RunId -Encoding utf8
    for ($i = 0; $i -lt 60; $i++) { if (-not (Read-Manager)) { Write-Host '一日策展已停止。'; return }; Start-Sleep -Milliseconds 500 }
    throw '停止请求已发出，启动窗口仍在清理，请查看该窗口。'
}
foreach ($name in @('Java', 'Node', 'MySqlServer', 'MySqlClient', 'MySqlAdmin', 'DatabaseDirectory', 'DatabaseClientConfig', 'DatabaseCredential', 'JwtCredential', 'StorageRoot')) {
    if (-not $config.$name -or -not (Test-Path -LiteralPath $config.$name)) { throw "本机配置中的 $name 不存在。" }
}
$sourceJar = Join-Path $projectRoot 'backend/target/exhibition-backend-1.0.0.jar'
$preview = Join-Path $PSScriptRoot 'preview-local.cjs'
if (-not (Test-Path -LiteralPath $sourceJar) -or -not (Test-Path -LiteralPath (Join-Path $projectRoot 'frontend/dist/index.html'))) {
    throw '缺少前后端构建产物，请先构建项目。'
}
if ($Action -eq 'Check') { Write-Host '本机配置、工具、数据库目录、图片目录与构建产物均存在。'; return }

$mutex = [Threading.Mutex]::new($false, "Local\YiriDemo_$($config.FrontendPort)")
$locked = $false
try { $locked = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $locked = $true }
if (-not $locked) { Write-Host "一日策展已在另一个启动窗口运行：$url"; Open-Page; $mutex.Dispose(); return }
$script:children = [Collections.Generic.List[object]]::new()
$runId = [Guid]::NewGuid().ToString()
$ownedDatabase = $false
try {
    foreach ($port in @($config.BackendPort, $config.FrontendPort)) {
        if (Test-Port $port) { throw "端口 $port 已被占用；请先停止之前的启动窗口，不会自动结束其他进程。" }
    }
    # Pure .NET handlers forward logs without PowerShell callbacks or a detached helper.
    if (-not ('YiriDemoChild' -as [type])) {
        Add-Type -TypeDefinition @'
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Text;
public sealed class YiriDemoChild : IDisposable {
    public Process Process { get; private set; }
    private readonly StreamWriter log;
    private readonly object gate = new object();
    public YiriDemoChild(string file, string[] args, string cwd, string logPath, Dictionary<string,string> env) {
        log = new StreamWriter(logPath, true, new UTF8Encoding(false)) { AutoFlush = true };
        var info = new ProcessStartInfo(file) { WorkingDirectory = cwd, UseShellExecute = false, CreateNoWindow = true, RedirectStandardOutput = true, RedirectStandardError = true };
        foreach (var arg in args) info.ArgumentList.Add(arg);
        foreach (var pair in env) info.Environment[pair.Key] = pair.Value;
        Process = new Process { StartInfo = info };
        Process.OutputDataReceived += (_, e) => Write(e.Data);
        Process.ErrorDataReceived += (_, e) => Write(e.Data);
        try { Process.Start(); Process.BeginOutputReadLine(); Process.BeginErrorReadLine(); }
        catch { log.Dispose(); Process.Dispose(); throw; }
    }
    private void Write(string line) { if (line != null) lock (gate) log.WriteLine(line); }
    public void Dispose() {
        try { if (!Process.HasExited) Process.Kill(); Process.WaitForExit(); }
        finally { lock (gate) log.Dispose(); Process.Dispose(); }
    }
}
'@
    }
    function Start-Child([string]$File, [string[]]$Arguments, [string]$Name, [hashtable]$Environment = @{}) {
        $values = [Collections.Generic.Dictionary[string,string]]::new()
        foreach ($key in $Environment.Keys) { $values.Add($key, [string]$Environment[$key]) }
        $child = [YiriDemoChild]::new($File, $Arguments, $projectRoot, (Join-Path $runtimeRoot "$Name.log"), $values)
        $script:children.Add($child)
    }
    function Save-Manager([string]$Phase) {
        [pscustomobject]@{ RunId = $runId; ProcessId = $PID; StartTicks = (Get-Process -Id $PID).StartTime.ToUniversalTime().Ticks.ToString(); Phase = $Phase; Url = $url } |
            ConvertTo-Json | Set-Content -LiteralPath $stateFile -Encoding utf8
    }
    Save-Manager 'STARTING'
    Write-Host '正在启动一日策展，保留现有数据…'
    if (-not (Test-Port $config.DatabasePort)) {
        Start-Child $config.MySqlServer @('--no-defaults', "--basedir=$([IO.Path]::GetFullPath((Join-Path (Split-Path $config.MySqlServer -Parent) '..')))", "--datadir=$($config.DatabaseDirectory)", "--port=$($config.DatabasePort)", '--bind-address=127.0.0.1', '--mysqlx=0', '--console') 'database'
        $ownedDatabase = $true
    }
    Wait-Ready { Test-Port $config.DatabasePort } 45 '数据库启动失败'
    $actualDirectory = (& $config.MySqlClient "--defaults-extra-file=$($config.DatabaseClientConfig)" '--batch' '--skip-column-names' '--execute=SELECT @@datadir;' 2>$null | Out-String).Trim()
    if ($LASTEXITCODE -ne 0 -or [IO.Path]::GetFullPath($actualDirectory).TrimEnd('\','/') -ne [IO.Path]::GetFullPath($config.DatabaseDirectory).TrimEnd('\','/')) {
        throw '数据库连接或数据目录核对失败，未启动后端。'
    }
    $databaseKey = Import-Clixml -LiteralPath $config.DatabaseCredential
    $jwtKey = Import-Clixml -LiteralPath $config.JwtCredential
    $serverEnv = @{
        DB_URL = "jdbc:mysql://127.0.0.1:$($config.DatabasePort)/$($config.DatabaseName)?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
        DB_USERNAME = $databaseKey.UserName; DB_PASSWORD = $databaseKey.GetNetworkCredential().Password
        JWT_SECRET = $jwtKey.GetNetworkCredential().Password; SERVER_ADDRESS = '127.0.0.1'; SERVER_PORT = [string]$config.BackendPort
        FILE_STORAGE_ROOT = $config.StorageRoot; SPRING_PROFILES_ACTIVE = 'dev'; API_DOCS_ENABLED = 'true'
        CORS_ALLOWED_ORIGINS = $url.TrimEnd('/'); DEEPSEEK_API_KEY = ''; DEEPSEEK_BASE_URL = 'https://api.deepseek.com'; DEEPSEEK_MODEL = 'deepseek-v4-pro'
    }
    if ($config.AssistantCredential -and (Test-Path -LiteralPath $config.AssistantCredential)) {
        $serverEnv.DEEPSEEK_API_KEY = (Import-Clixml -LiteralPath $config.AssistantCredential).GetNetworkCredential().Password
    }
    $runtimeJar = Join-Path $runtimeRoot 'application.jar'; Copy-Item -LiteralPath $sourceJar -Destination $runtimeJar
    Start-Child $config.Java @("-Djava.io.tmpdir=$env:TEMP", '-Duser.timezone=Asia/Shanghai', '-jar', $runtimeJar) 'backend' $serverEnv
    $serverEnv.Clear(); $databaseKey = $null; $jwtKey = $null
    Wait-Ready {
        try { (Invoke-RestMethod -Uri "http://127.0.0.1:$($config.BackendPort)/api/health" -TimeoutSec 2).data.status -eq 'UP' } catch { $false }
    } 75 '后端与数据库健康检查失败'
    Start-Child $config.Node @($preview) 'frontend' @{ PREVIEW_PORT = [string]$config.FrontendPort; API_TARGET = "http://127.0.0.1:$($config.BackendPort)" }
    Wait-Ready { try { (Invoke-WebRequest -Uri $url -TimeoutSec 2).StatusCode -eq 200 } catch { $false } } 20 '页面启动失败'
    Save-Manager 'READY'
    Write-Host "`n一日策展已启动：$url" -ForegroundColor Green
    Write-Host '请保留这个运行窗口；可以最小化。关闭后网页将停止。'
    Write-Host '需要停止时，双击「停止一日策展.cmd」，或在本窗口按 Ctrl+C。'
    Open-Page
    while ($true) {
        if ((Test-Path -LiteralPath $stopFile) -and (Get-Content -LiteralPath $stopFile -Raw).Trim() -eq $runId) { break }
        foreach ($child in $script:children) { if ($child.Process.HasExited) { throw "服务意外停止，请查看 $runtimeRoot 中的日志后重新启动。" } }
        Start-Sleep -Seconds 1
    }
} finally {
    Write-Host '正在停止本次启动的服务…'
    for ($index = $script:children.Count - 1; $index -ge 0; $index--) {
        # Stop clients before clean database shutdown. An existing external MySQL is left alone.
        if ($ownedDatabase -and $index -eq 0) {
            & $config.MySqlAdmin "--defaults-extra-file=$($config.DatabaseClientConfig)" '--connect-timeout=5' shutdown 2>$null | Out-Null
        }
        $script:children[$index].Dispose()
    }
    foreach ($file in @($stateFile, $stopFile)) { if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file } }
    if ($locked) { $mutex.ReleaseMutex() }; $mutex.Dispose()
}
