<#
.SYNOPSIS
Securely configures DeepSeek in this PowerShell process. No key is written to the project.
.EXAMPLE
. ./scripts/configure-assistant.ps1
#>
param([string]$SecretFile = 'E:/CodexData/work/javaweb-assistant/deepseek-key.local.xml', [switch]$LoadOnly)
$ErrorActionPreference = 'Stop'
if ($LoadOnly) {
    if (-not (Test-Path -LiteralPath $SecretFile)) { return }
    $credential = Import-Clixml -LiteralPath $SecretFile
} else {
    $secureKey = Read-Host '输入 DeepSeek 官方 API 密钥（输入不回显，不会发送到聊天）' -AsSecureString
    if ($secureKey.Length -lt 12) { throw '密钥长度不完整，未保存。' }
    $credential = New-Object System.Management.Automation.PSCredential('deepseek', $secureKey)
    $secretDirectory = Split-Path -Parent $SecretFile
    if (-not (Test-Path -LiteralPath $secretDirectory)) { New-Item -ItemType Directory -Path $secretDirectory -Force | Out-Null }
    # Windows DPAPI: readable only by this Windows user on this machine.
    $credential | Export-Clixml -LiteralPath $SecretFile
    Write-Host '密钥已在本机加密保存。请在这个终端启动后端，或重启当前项目预览。'
}
$env:DEEPSEEK_API_KEY = $credential.GetNetworkCredential().Password
$env:DEEPSEEK_BASE_URL = 'https://api.deepseek.com'
$env:DEEPSEEK_MODEL = 'deepseek-v4-pro'
