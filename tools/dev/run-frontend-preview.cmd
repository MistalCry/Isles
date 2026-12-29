@echo off
rem Frontend production preview launcher for isles.bat public mode.
rem Usage: run-frontend-preview.cmd [port]
cd /d "%~dp0..\..\frontend"
set "PORT=%~1"
if "%PORT%"=="" set "PORT=4173"
pnpm run preview -- --port %PORT% --host 127.0.0.1 > "%~dp0..\..\.run\frontend-preview.log" 2>&1
