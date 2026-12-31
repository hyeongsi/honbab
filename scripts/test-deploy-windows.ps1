[CmdletBinding()]
param([Parameter(Mandatory)][string]$TestRoot)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if (Test-Path -LiteralPath $TestRoot) { throw 'Provide a new, empty test directory' }
New-Item -ItemType Directory -Path $TestRoot | Out-Null
$global:testBase = (Resolve-Path -LiteralPath $TestRoot).Path
$global:serverOn = $true
$global:failCandidate = $false
$global:noBuild = $false
$global:backendSha = 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa'
$global:frontendSha = 'bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb'
$env:GH_TOKEN = 'test-only'

function global:gh {
    $global:LASTEXITCODE = 0
    if ($args[0] -eq 'api') {
        if ($args[1] -like '*/honbab/commits/*') { return (@{sha=$global:backendSha} | ConvertTo-Json) }
        if ($args[1] -like '*/honbab-frontend/commits/*') { return (@{sha=$global:frontendSha} | ConvertTo-Json) }
        if ($global:noBuild) { return '{"workflow_runs":[]}' }
        return (@{workflow_runs=@(@{id=42; head_sha=$global:backendSha; event='push'})} | ConvertTo-Json -Depth 4)
    }
    if ($args[0] -eq 'run' -and $args[1] -eq 'download') {
        $target = $args[[array]::IndexOf($args, '--dir') + 1]
        Copy-Item -LiteralPath (Join-Path $global:testBase 'fixture.war') -Destination (Join-Path $target 'candidate.war')
        return
    }
    throw 'Unexpected gh command'
}
function global:cmd.exe {
    $global:LASTEXITCODE = 0
    if (($args -join ' ') -match 'shutdown\.bat') { $global:serverOn = $false }
    elseif (($args -join ' ') -match 'startup\.bat') { $global:serverOn = $true }
    else { throw 'Unexpected cmd command' }
}
function global:Get-NetTCPConnection {
    param($LocalPort, $State)
    if ($global:serverOn) { return @{LocalPort=$LocalPort} }
}
function global:curl.exe {
    $global:LASTEXITCODE = 0
    if (-not $global:serverOn) { $global:LASTEXITCODE = 7; return }
    if (($args -join ' ') -match 'deployment-build.json') {
        if ($global:failCandidate) { $global:LASTEXITCODE = 22; return }
        return '{"run":"42"}'
    }
    return '<html>old or new</html>'
}
function global:Start-Sleep { param($Seconds) [System.Threading.Thread]::Sleep(10) }

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$fixture = Join-Path $global:testBase 'fixture.war'
$zip = [System.IO.Compression.ZipFile]::Open($fixture, [System.IO.Compression.ZipArchiveMode]::Create)
try {
    $entry = $zip.CreateEntry('WEB-INF/classes/static/deployment-build.json')
    $writer = [IO.StreamWriter]::new($entry.Open())
    try { $writer.Write('{"backend":"'+$global:backendSha+'","frontend":"'+$global:frontendSha+'","run":"42"}') } finally { $writer.Dispose() }
} finally { $zip.Dispose() }

function New-TestServer([string]$Name) {
    $base = Join-Path $global:testBase $Name
    New-Item -ItemType Directory -Path (Join-Path $base 'tomcat\bin'),(Join-Path $base 'tomcat\webapps\ROOT') -Force | Out-Null
    Set-Content -LiteralPath (Join-Path $base 'tomcat\bin\startup.bat') -Value 'test'
    Set-Content -LiteralPath (Join-Path $base 'tomcat\bin\shutdown.bat') -Value 'test'
    Set-Content -LiteralPath (Join-Path $base 'tomcat\webapps\ROOT\old.txt') -Value 'previous'
    return $base
}
$deploy = Join-Path $PSScriptRoot 'deploy-windows.ps1'
$success = New-TestServer 'success'
& $deploy -TomcatHome (Join-Path $success 'tomcat') -StateDir (Join-Path $success 'state') -Domain 'example.test' -ProbeTimeoutSeconds 1
if (-not (Test-Path -LiteralPath (Join-Path $success 'tomcat\webapps\ROOT.war'))) { throw 'Success did not install WAR' }
if (-not (Test-Path -LiteralPath (Join-Path $success 'state\applied.json'))) { throw 'Success did not record deployment' }

$global:serverOn = $true
$global:failCandidate = $true
$failure = New-TestServer 'failure'
$thrown = $false
try { & $deploy -TomcatHome (Join-Path $failure 'tomcat') -StateDir (Join-Path $failure 'state') -Domain 'example.test' -ProbeTimeoutSeconds 1 } catch { $thrown = $true }
if (-not $thrown) { throw 'Failure did not surface' }
if (-not (Test-Path -LiteralPath (Join-Path $failure 'tomcat\webapps\ROOT\old.txt'))) { throw 'Previous ROOT was not restored' }
if (Test-Path -LiteralPath (Join-Path $failure 'state\active-deployment.json')) { throw 'Recovery journal was not cleared' }

$global:serverOn = $false
$global:failCandidate = $false
$global:noBuild = $true
$interrupted = New-TestServer 'interrupted'
$state = Join-Path $interrupted 'state'
$backupName = 'backup-' + ('a' * 32)
$backup = Join-Path $state $backupName
New-Item -ItemType Directory -Path $backup -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $interrupted 'tomcat\webapps\ROOT') -Destination (Join-Path $backup 'ROOT') -Recurse
Copy-Item -LiteralPath (Join-Path $global:testBase 'fixture.war') -Destination (Join-Path $interrupted 'tomcat\webapps\ROOT.war')
@{backupName=$backupName;hadWar=$false;hadRoot=$true;phase='ready'} | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $state 'active-deployment.json')
& $deploy -TomcatHome (Join-Path $interrupted 'tomcat') -StateDir $state -Domain 'example.test' -ProbeTimeoutSeconds 1
if (-not (Test-Path -LiteralPath (Join-Path $interrupted 'tomcat\webapps\ROOT\old.txt'))) { throw 'Interrupted deployment was not restored' }
if (Test-Path -LiteralPath (Join-Path $state 'active-deployment.json')) { throw 'Interrupted journal was not cleared' }
Write-Host 'Success, failed-health rollback, and interrupted-deployment recovery passed with mocked GitHub and Tomcat'
