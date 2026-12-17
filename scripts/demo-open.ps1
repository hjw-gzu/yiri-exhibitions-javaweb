#Requires -Version 7.0
[CmdletBinding()]
param([ValidateSet('Start','Stop','Status','Run')][string]$Action='Start',
      [string]$ConfigPath=$env:YIRI_LOCAL_CONFIG,[switch]$NoBrowser)
$ErrorActionPreference='Stop'
$control=Join-Path $PSScriptRoot 'demo-control.ps1'
if (!$ConfigPath) { $ConfigPath = 'E:/CodexData/work/yiri-local/local-settings.json' }
if (!(Test-Path -LiteralPath $ConfigPath -PathType Leaf)) {throw '找不到本机配置，请参考 docs/local-demo-launcher.md。'}
$ConfigPath=(Resolve-Path -LiteralPath $ConfigPath).Path
$cfg=Get-Content -Raw -LiteralPath $ConfigPath | ConvertFrom-Json
$port=[int]$cfg.FrontendPort
$root=$cfg.RuntimeRoot
$env:TMP=$env:TEMP=Join-Path $root temp
New-Item -ItemType Directory -Path $env:TEMP -Force | Out-Null
$base="http://127.0.0.1:$port/"
$halt=Join-Path $root 'manual-stop.flag'
$log=Join-Path $root 'launcher.log'
function Get-DemoState { & $control -Action Status -NoBrowser -ConfigPath $ConfigPath }
function Test-DemoReady {
    try {
        if ((Invoke-RestMethod -Uri ($base+'api/health') -NoProxy -TimeoutSec 3).data.status -ne 'UP') {return $false}
        $page=(Invoke-WebRequest -Uri $base -NoProxy -TimeoutSec 3).Content
        if ($page -notmatch 'src="(/assets/index-[a-zA-Z0-9_-]+\.js)"') {return $false}
        $bundle=$Matches[1]
        $dist=Join-Path (Split-Path -Parent $PSScriptRoot) 'frontend/dist/index.html'
        if (!(Get-Content -Raw -LiteralPath $dist).Contains($bundle)) {return $false}
        $res=Invoke-RestMethod -Uri ($base+'api/public/exhibitions?page=1&pageSize=1') -NoProxy -TimeoutSec 3
        return $null -ne $res.data.records
    } catch {return $false}
}
if ($Action -eq 'Status') {Get-DemoState;return}
if ($Action -eq 'Run') {
    for ($attempt=0; $attempt -lt 3; $attempt++) {
        if (Test-Path -LiteralPath $halt) {return}
        try {
            & $control -Action Start -NoBrowser -ConfigPath $ConfigPath
            return
        } catch {
            Add-Content -LiteralPath $log -Value "$(Get-Date -Format s) 运行中断 $($_.Exception.Message)"
            if ($_.Exception.Message -notmatch '服务意外停止|进程已退出' -or $attempt -eq 2) {throw}
            Start-Sleep -Seconds (2 + $attempt*3)
        }
    }
    return
}
$gate=[Threading.Mutex]::new($false,"Local\YiriOpen_$port")
$owned=$false
try {
    try {$owned=$gate.WaitOne(130000)} catch [Threading.AbandonedMutexException] {$owned=$true}
    if (!$owned) {throw '另一启动请求仍在运行，请稍后重试。'}
    if ($Action -eq 'Stop') {
        Set-Content -LiteralPath $halt -Value 'manual'
        & $control -Action Stop -NoBrowser -ConfigPath $ConfigPath
        return
    }
    & $control -Action Check -NoBrowser -ConfigPath $ConfigPath
    if (Test-Path -LiteralPath $halt) {Remove-Item -LiteralPath $halt}
    $state=Get-DemoState
    $healthy=$state.Managed -and $state.Frontend -and (Test-DemoReady)
    if ($state.Managed -and !$healthy) {
        $limit=(Get-Date).AddSeconds($(if ($state.Frontend) {8} else {85}))
        while ((Get-Date) -lt $limit -and (Get-DemoState).Managed) {
            if (Test-DemoReady) {$healthy=$true;break}
            Start-Sleep -Milliseconds 750
        }
        if (!$healthy -and (Get-DemoState).Managed) {& $control -Action Stop -NoBrowser -ConfigPath $ConfigPath}
    }
    if (!$healthy) {
        $state=Get-DemoState
        if (!$state.Managed -and ($state.Frontend -or $state.Backend)) {throw '端口已被其他程序占用。为保护其他项目，未结束占用进程。'}
        Write-Host '正在后台启动一日策展，保留现有数据。检查通过后会自动打开。'
        $argsList=@('-NoLogo','-NoProfile','-NonInteractive','-File',('"'+$PSCommandPath+'"'),'-Action','Run','-ConfigPath',('"'+$ConfigPath+'"'),'-NoBrowser')
        $worker=Start-Process -WindowStyle Hidden -FilePath (Join-Path $PSHOME 'pwsh.exe') -WorkingDirectory (Split-Path -Parent $PSScriptRoot) -ArgumentList $argsList -PassThru -RedirectStandardOutput (Join-Path $root 'background.log') -RedirectStandardError (Join-Path $root 'background-error.log')
        for ($i=0; $i -lt 160; $i++) {
            Start-Sleep -Milliseconds 850
            if ($worker.HasExited -and !(Get-DemoState).Managed) {break}
            if ((Get-DemoState).Frontend -and (Test-DemoReady)) {$healthy=$true;break}
        }
    }
    if (!$healthy) {throw "服务未就绪，请检查 $root 下的 launcher.log 及各服务日志。"}
    Write-Host "一日策展已就绪 $base  关闭启动窗口后仍可访问。"
    if (!$NoBrowser) {
        [Diagnostics.Process]::Start([Diagnostics.ProcessStartInfo]@{FileName=$base+'?v=curation-1217'; UseShellExecute=$true}) | Out-Null
    }
} finally {
    if ($owned) {$gate.ReleaseMutex()}
    $gate.Dispose()
}
