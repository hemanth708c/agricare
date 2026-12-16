# Builds target/agricare.war and starts local Apache Tomcat 10.1
$ErrorActionPreference = "Stop"

$Root = Resolve-Path (Join-Path $PSScriptRoot "..")
$TomcatHome = Join-Path $Root ".tools\apache-tomcat-10.1.63"
$MvnCmd = "$env:USERPROFILE\.m2\wrapper\dists\apache-maven-3.8.4-bin\52ccbt68d252mdldqsfsn03jlf\apache-maven-3.8.4\bin\mvn.cmd"

if (-not (Test-Path $MvnCmd)) {
    $FoundMvn = Get-Command mvn -ErrorAction SilentlyContinue
    if ($FoundMvn) { $MvnCmd = $FoundMvn.Source }
    else { Write-Error "Maven not found. Install Maven or add mvn to PATH." }
}

if (-not (Test-Path $TomcatHome)) {
    Write-Error "Tomcat 10.1 not found at $TomcatHome."
}

Push-Location $Root
try {
    & $MvnCmd clean package
    if ($LASTEXITCODE -ne 0) { throw "Maven build failed." }

    $WarSrc = Join-Path $Root "target\agricare.war"
    $WebappsDir = Join-Path $TomcatHome "webapps"
    $ExplodedDir = Join-Path $WebappsDir "agricare"
    $WarDest = Join-Path $WebappsDir "agricare.war"

    if (Test-Path $ExplodedDir) { Remove-Item -Recurse -Force $ExplodedDir }
    Copy-Item -Force $WarSrc $WarDest

    $env:CATALINA_HOME = $TomcatHome
    $env:CATALINA_BASE = $TomcatHome
    $env:AGRICARE_MODEL_DIR = Join-Path $Root "models"
    $env:AGRICARE_UPLOAD_DIR = Join-Path $Root "uploads"

    $StartupBat = Join-Path $TomcatHome "bin\startup.bat"
    Write-Host "Starting Apache Tomcat 10.1 at http://localhost:8080/agricare/"
    & cmd.exe /c "`"$StartupBat`""
} finally {
    Pop-Location
}
