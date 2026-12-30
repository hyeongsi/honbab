[CmdletBinding()]
param(
    [string]$TomcatHome = 'D:\services\apache-tomcat-11.0.30',
    [string]$StateDir = 'D:\services\honbab-deploy',
    [string]$Domain = 'hyeongsi.co.kr',
    [int]$HttpsPort = 8443,
    [int]$ProbeTimeoutSeconds = 120
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

# 이 스크립트는 develop에서 성공한 신뢰 가능한 빌드만 사용한다. GitHub 토큰은 환경에서 제공한다.
$mutex = [System.Threading.Mutex]::new($false, 'Global\HonbabTomcatDeployment')
if (-not $mutex.WaitOne(0)) { Write-Host 'Another deployment is running'; return }
try {
    if (-not $env:GH_TOKEN) { throw 'GH_TOKEN is required for GitHub Actions artifact download' }
    $tomcat = (Resolve-Path -LiteralPath $TomcatHome).Path
    # shutdown/startup must operate on the same instance even if the account has other Tomcat variables.
    $env:CATALINA_HOME = $tomcat
    $env:CATALINA_BASE = $tomcat
    $webapps = (Resolve-Path -LiteralPath (Join-Path $tomcat 'webapps')).Path
    $startup = Join-Path $tomcat 'bin\startup.bat'
    $shutdown = Join-Path $tomcat 'bin\shutdown.bat'
    if (-not (Test-Path -LiteralPath $startup) -or -not (Test-Path -LiteralPath $shutdown)) { throw 'Tomcat scripts missing' }
    New-Item -ItemType Directory -Force -Path $StateDir | Out-Null
    $state = (Resolve-Path -LiteralPath $StateDir).Path
    $journalPath = Join-Path $state 'active-deployment.json'
    $rootWar = Join-Path $webapps 'ROOT.war'
    $rootDir = Join-Path $webapps 'ROOT'
    $appliedPath = Join-Path $state 'applied.json'

    function Invoke-GhJson([string]$Path) {
        $result = & gh api $Path
        if ($LASTEXITCODE -ne 0) { throw "GitHub API failed: $Path" }
        return ($result | ConvertFrom-Json)
    }
    function Stop-Tomcat {
        & cmd.exe /c "`"$shutdown`"" | Out-Host
        if ($LASTEXITCODE -ne 0) { throw 'Tomcat shutdown command failed' }
        $deadline = (Get-Date).AddSeconds(45)
        do {
            $listening = Get-NetTCPConnection -LocalPort $HttpsPort -State Listen -ErrorAction SilentlyContinue
            if (-not $listening) { return }
            Start-Sleep -Seconds 1
        } while ((Get-Date) -lt $deadline)
        throw 'HTTPS port is still listening; deployment stopped without moving files'
    }
    function Start-Tomcat {
        & cmd.exe /c "`"$startup`"" | Out-Host
        if ($LASTEXITCODE -ne 0) { throw 'Tomcat startup command failed' }
    }
    function Probe([string]$Path) {
        $url = "https://${Domain}:${HttpsPort}${Path}"
        $result = & curl.exe --silent --show-error --fail --max-time 5 --resolve "${Domain}:${HttpsPort}:127.0.0.1" $url
        if ($LASTEXITCODE -ne 0) { return $null }
        return ($result -join "`n")
    }
    function Wait-Probe([string]$Path, [string]$ExpectedRun) {
        $deadline = (Get-Date).AddSeconds($ProbeTimeoutSeconds)
        do {
            $body = Probe $Path
            if ($body) {
                if (-not $ExpectedRun) { return $true }
                try { if (($body | ConvertFrom-Json).run -eq $ExpectedRun) { return $true } } catch { }
            }
            Start-Sleep -Seconds 2
        } while ((Get-Date) -lt $deadline)
        return $false
    }
    function Restore-Previous($journal) {
        Write-Warning 'Recovering the previous ROOT deployment'
        if ($journal.phase -eq 'preparing') {
            if (-not (Get-NetTCPConnection -LocalPort $HttpsPort -State Listen -ErrorAction SilentlyContinue)) { Start-Tomcat }
            if (-not (Wait-Probe '/' '')) { throw 'Previous ROOT did not restart; manual recovery required' }
            Remove-Item -LiteralPath $journalPath
            return
        }
        if ($journal.phase -ne 'ready') { throw 'Invalid journal phase; manual recovery required' }
        if (Get-NetTCPConnection -LocalPort $HttpsPort -State Listen -ErrorAction SilentlyContinue) { Stop-Tomcat }
        $backup = Join-Path $state $journal.backupName
        if (-not (Test-Path -LiteralPath $backup -PathType Container)) { throw 'Backup missing; manual recovery required' }
        $failed = Join-Path $backup ('failed-' + [guid]::NewGuid().ToString('N'))
        New-Item -ItemType Directory -Path $failed | Out-Null
        # ROOT 경로만 같은 webapps 디렉터리에서 이동한다. 다른 앱이나 사용자 데이터는 건드리지 않는다.
        if (Test-Path -LiteralPath $rootWar) { Move-Item -LiteralPath $rootWar -Destination (Join-Path $failed 'ROOT.war') }
        if (Test-Path -LiteralPath $rootDir) { Move-Item -LiteralPath $rootDir -Destination (Join-Path $failed 'ROOT') }
        if ($journal.hadWar) { Copy-Item -LiteralPath (Join-Path $backup 'ROOT.war') -Destination $rootWar }
        if ($journal.hadRoot) { Copy-Item -LiteralPath (Join-Path $backup 'ROOT') -Destination $rootDir -Recurse }
        Start-Tomcat
        if (-not (Wait-Probe '/' '')) { throw "Previous ROOT restored but health check failed; backup: $backup" }
        Remove-Item -LiteralPath $journalPath
    }

    if (Test-Path -LiteralPath $journalPath) {
        $journal = Get-Content -Raw -LiteralPath $journalPath | ConvertFrom-Json
        if ($journal.backupName -notmatch '^backup-[0-9a-f]{32}$') { throw 'Invalid journal; manual recovery required' }
        Restore-Previous $journal
    }
    $backendHead = (Invoke-GhJson 'repos/hyeongsi/honbab/commits/develop').sha
    $frontendHead = (Invoke-GhJson 'repos/hyeongsi/honbab-frontend/commits/develop').sha
    $runs = (Invoke-GhJson 'repos/hyeongsi/honbab/actions/workflows/build-war.yml/runs?branch=develop&status=success&per_page=30').workflow_runs
    $candidate = $null
    foreach ($run in $runs) {
        if ($run.head_sha -ne $backendHead -or $run.event -notin @('push','workflow_dispatch')) { continue }
        $download = Join-Path $state ('candidate-' + $run.id + '-' + [guid]::NewGuid().ToString('N'))
        New-Item -ItemType Directory -Force -Path $download | Out-Null
        & gh run download $run.id --repo hyeongsi/honbab --name backend-war --dir $download
        if ($LASTEXITCODE -ne 0) { continue }
        $wars = @(Get-ChildItem -LiteralPath $download -Filter '*.war' -File)
        if ($wars.Count -ne 1) { continue }
        Add-Type -AssemblyName System.IO.Compression
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        $zip = [System.IO.Compression.ZipFile]::OpenRead($wars[0].FullName)
        try {
            $entry = $zip.GetEntry('WEB-INF/classes/static/deployment-build.json')
            if (-not $entry) { continue }
            $reader = [IO.StreamReader]::new($entry.Open())
            try { $manifest = $reader.ReadToEnd() | ConvertFrom-Json } finally { $reader.Dispose() }
        } finally { $zip.Dispose() }
        if ($manifest.backend -eq $backendHead -and $manifest.frontend -eq $frontendHead -and $manifest.run -eq "$($run.id)") {
            $candidate = @{ War = $wars[0].FullName; Run = "$($run.id)"; Backend = $backendHead; Frontend = $frontendHead }
            break
        }
    }
    if (-not $candidate) { Write-Host 'No successful integrated build for the current develop commits'; return }
    if (Test-Path -LiteralPath $appliedPath) {
        $applied = Get-Content -Raw -LiteralPath $appliedPath | ConvertFrom-Json
        if ($applied.Run -eq $candidate.Run) { Write-Host 'Already deployed'; return }
    }
    if (-not (Probe '/')) { throw 'Current site is not healthy; refusing to change it' }
    if ((Invoke-GhJson 'repos/hyeongsi/honbab/commits/develop').sha -ne $backendHead -or
        (Invoke-GhJson 'repos/hyeongsi/honbab-frontend/commits/develop').sha -ne $frontendHead) { throw 'Develop advanced; retry later' }

    $backupName = 'backup-' + [guid]::NewGuid().ToString('N')
    $backup = Join-Path $state $backupName
    New-Item -ItemType Directory -Path $backup | Out-Null
    $hadWar = Test-Path -LiteralPath $rootWar -PathType Leaf
    $hadRoot = Test-Path -LiteralPath $rootDir -PathType Container
    if (-not $hadWar -and -not $hadRoot) { throw 'No existing ROOT application to restore; initial setup required' }
    $journal = @{ backupName=$backupName; hadWar=$hadWar; hadRoot=$hadRoot; phase='preparing' }
    $journal | ConvertTo-Json | Set-Content -LiteralPath $journalPath -Encoding UTF8
    Stop-Tomcat
    try {
        if ($hadWar) { Copy-Item -LiteralPath $rootWar -Destination (Join-Path $backup 'ROOT.war') }
        if ($hadRoot) { Copy-Item -LiteralPath $rootDir -Destination (Join-Path $backup 'ROOT') -Recurse }
    } catch { Start-Tomcat; throw }
    $journal.phase = 'ready'
    $journalTemp = Join-Path $state 'active-deployment.tmp'
    $journal | ConvertTo-Json | Set-Content -LiteralPath $journalTemp -Encoding UTF8
    Move-Item -LiteralPath $journalTemp -Destination $journalPath -Force
    try {
        if ($hadWar) { Move-Item -LiteralPath $rootWar -Destination (Join-Path $backup 'original-ROOT.war') }
        if ($hadRoot) { Move-Item -LiteralPath $rootDir -Destination (Join-Path $backup 'original-ROOT') }
        Copy-Item -LiteralPath $candidate.War -Destination $rootWar
        Start-Tomcat
        if (-not (Wait-Probe '/deployment-build.json' $candidate.Run)) { throw 'New WAR did not pass the health check' }
        $candidate | ConvertTo-Json | Set-Content -LiteralPath $appliedPath -Encoding UTF8
        Remove-Item -LiteralPath $journalPath
        Write-Host "Deployment succeeded: run $($candidate.Run)"
    } catch {
        $failure = $_
        Restore-Previous (Get-Content -Raw -LiteralPath $journalPath | ConvertFrom-Json)
        throw $failure
    }
} finally {
    $mutex.ReleaseMutex()
    $mutex.Dispose()
}
