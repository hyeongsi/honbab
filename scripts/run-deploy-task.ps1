[CmdletBinding()]
param(
    [string]$TokenFile = 'D:\services\honbab-deploy\github-token.dpapi',
    [string]$TomcatHome = 'D:\services\apache-tomcat-11.0.30',
    [string]$StateDir = 'D:\services\honbab-deploy'
)
$ErrorActionPreference = 'Stop'
$secure = Get-Content -Raw -LiteralPath $TokenFile | ConvertTo-SecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try {
    $env:GH_TOKEN = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    & (Join-Path $PSScriptRoot 'deploy-windows.ps1') -TomcatHome $TomcatHome -StateDir $StateDir
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
    Remove-Item Env:GH_TOKEN -ErrorAction SilentlyContinue
}
