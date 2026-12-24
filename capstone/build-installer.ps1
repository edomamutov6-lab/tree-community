# Garden Registry: builds the Windows installer target\installer\Garden Registry-<version>.exe
#
# Needs on this PC: JDK 25 (with jpackage) and WiX Toolset 3.14 (https://wixtoolset.org) for the .exe.
# Maven is not needed: mvnw.cmd (the Maven wrapper) downloads the right version once.
# The installer contains its own Java runtime, so the PC where it is installed does not need Java.
#
# Usage (PowerShell, in the capstone folder):
#   .\build-installer.ps1            # runs the tests, then builds the installer
#   .\build-installer.ps1 -SkipTests # faster, without the tests
param([switch]$SkipTests)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

foreach ($tool in 'jpackage') {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) {
        throw "$tool was not found on PATH. Install JDK 25 (see README.md)."
    }
}

# 1. the runnable jar (JavaFX and the SQLite driver inside)
$mvnArgs = @('-q', 'clean', 'package')
if ($SkipTests) { $mvnArgs += '-DskipTests' }
& .\mvnw.cmd @mvnArgs
if ($LASTEXITCODE -ne 0) { throw 'Maven build failed.' }

# 2. the version comes from pom.xml, e.g. 1.0.0
$version = ([xml](Get-Content pom.xml)).project.version
$inputDir = 'target\installer-input'
New-Item -ItemType Directory -Force $inputDir | Out-Null
Copy-Item target\garden-registry-app.jar $inputDir -Force

# 3. jpackage: a per-user install (no administrator needed), Start menu entry and desktop shortcut.
#    The same upgrade UUID in every version lets a newer installer replace an older one.
jpackage --type exe `
    --name 'Garden Registry' `
    --app-version $version `
    --vendor 'Garden Registry' `
    --description 'Garden Registry: members, trees and waterings (JavaFX + SQLite)' `
    --icon installer\garden.ico `
    --input $inputDir `
    --main-jar garden-registry-app.jar `
    --main-class kg.ecla.garden.Launcher `
    --java-options '--enable-native-access=ALL-UNNAMED' `
    --win-per-user-install `
    --win-dir-chooser `
    --win-menu --win-menu-group 'Garden Registry' `
    --win-shortcut `
    --add-launcher 'Garden Registry Second Account=installer\second-account.properties' `
    --win-upgrade-uuid 422c4088-3e12-46c2-af67-c0495b7c2497 `
    --dest target\installer
if ($LASTEXITCODE -ne 0) { throw 'jpackage failed. Is WiX Toolset 3.14 installed and on PATH?' }

Get-ChildItem target\installer\*.exe | ForEach-Object { "Installer: $($_.FullName) ($([math]::Round($_.Length / 1MB)) MB)" }
