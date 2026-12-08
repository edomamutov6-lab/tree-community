@echo off
rem Double-click to start the two-window demo (see demo.ps1).
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0demo.ps1" %*
if errorlevel 1 pause
