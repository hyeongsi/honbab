[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$TestRoot,
    [Parameter(Mandatory)][string]$H2Jar,
    [string]$TomcatHome = 'D:\services\apache-tomcat-11.0.30',
    [int]$Port = 19089
)
$ErrorActionPreference = 'Stop'
if (Test-Path -LiteralPath $TestRoot) { throw 'Provide a new test directory' }
if (Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue) { throw 'Test port already in use' }
$base = [IO.Path]::GetFullPath($TestRoot)
New-Item -ItemType Directory -Force -Path "$base\conf","$base\logs","$base\temp","$base\work","$base\webapps","$base\lib" | Out-Null
Copy-Item -LiteralPath (Join-Path $TomcatHome 'conf\web.xml') -Destination "$base\conf\web.xml"
Copy-Item -LiteralPath $H2Jar -Destination "$base\lib\h2.jar"
Copy-Item -LiteralPath (Join-Path $PSScriptRoot '..\build\libs\johbab-0.0.1-SNAPSHOT.war') -Destination "$base\webapps\ROOT.war"
@"
<Server port="-1"><Service name="Catalina"><Connector port="$Port" address="127.0.0.1" protocol="HTTP/1.1"/><Engine name="Catalina" defaultHost="localhost"><Host name="localhost" appBase="webapps" unpackWARs="true" autoDeploy="false"/></Engine></Service></Server>
"@ | Set-Content -LiteralPath "$base\conf\server.xml" -Encoding UTF8
$env:SPRING_DATASOURCE_URL = 'jdbc:h2:mem:external_war;MODE=MySQL;DB_CLOSE_DELAY=-1'
$env:SPRING_DATASOURCE_USERNAME = 'sa'
$env:SPRING_DATASOURCE_PASSWORD = ''
$env:SPRING_DATASOURCE_DRIVER_CLASS_NAME = 'org.h2.Driver'
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'create-drop'
$classpath = "$TomcatHome\bin\bootstrap.jar;$TomcatHome\bin\tomcat-juli.jar"
$arguments = @("-Dcatalina.home=$TomcatHome", "-Dcatalina.base=$base", '-classpath', $classpath, 'org.apache.catalina.startup.Bootstrap', 'start')
$process = Start-Process -FilePath java -ArgumentList $arguments -PassThru -WindowStyle Hidden -RedirectStandardOutput "$base\stdout.log" -RedirectStandardError "$base\stderr.log"
try {
    $deadline = (Get-Date).AddSeconds(90)
    do {
        Start-Sleep -Seconds 2
        $status = & curl.exe --silent --max-time 2 --output NUL --write-out '%{http_code}' "http://127.0.0.1:$Port/"
        if ($status -eq '200') { break }
        $process.Refresh()
        if ($process.HasExited) { throw "Tomcat exited: inspect $base\stderr.log and logs" }
    } while ((Get-Date) -lt $deadline)
    if ($status -ne '200') { throw "External Tomcat did not start; inspect $base\logs" }
    foreach ($path in @('/matching','/meal/1')) {
        $status = & curl.exe --silent --max-time 5 --output NUL --write-out '%{http_code}' "http://127.0.0.1:$Port$path"
        if ($status -ne '200') { throw "SPA route $path returned $status" }
    }
    $status = & curl.exe --silent --max-time 5 --output NUL --write-out '%{http_code}' "http://127.0.0.1:$Port/api/v1/me/appointments"
    if ($status -notin @('401','403')) { throw "Unauthenticated API returned $status" }
    Write-Host 'External Tomcat WAR: SPA and protected API verified using isolated H2'
} finally {
    if (-not $process.HasExited) { Stop-Process -Id $process.Id -Force }
}
