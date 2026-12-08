# Quick demo on one computer: opens two Tree Community windows that sign in and connect by themselves.
#   Left window:  "Demo Edo"    hosts the garden
#   Right window: "Demo Friend" joins it on 127.0.0.1
# Both profiles use the password demo1234.
# Needs Java 21, Maven and PostgreSQL with the database tree_community (see README).
# Run:  .\demo.ps1          (or double-click demo.cmd)
#       .\demo.ps1 -Build   (rebuild the jar first)
param([switch]$Build)
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

$jar = "target\tree-community-app.jar"
$newest = Get-ChildItem src, pom.xml -Recurse -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($Build -or -not (Test-Path $jar) -or $newest.LastWriteTime -gt (Get-Item $jar).LastWriteTime) {
    Write-Host "Building the app (about a minute the first time)..."
    mvn -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw "Build failed - see the messages above." }
}

Write-Host "Starting Demo Edo (host)..."
Start-Process java -ArgumentList "-jar", $jar, "--demo=host"
Start-Sleep -Seconds 2
Write-Host "Starting Demo Friend (joins the host)..."
Start-Process java -ArgumentList "-jar", $jar, "--demo=guest"
Write-Host "Done. Close both windows to stop the demo."
