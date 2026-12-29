@echo off
rem Cloudflare Tunnel launcher for isles.bat public mode.
rem Paths are fixed to the project .run directory; override via env if needed.
setlocal
cd /d "%~dp0..\.."
set "ROOT=%CD%"
if not defined ISLES_TUNNEL_NAME set "ISLES_TUNNEL_NAME=isles-demo"
if not defined CLOUDFLARED_EXE set "CLOUDFLARED_EXE=%ROOT%\.run\cloudflared.exe"
if not defined CLOUDFLARED_CONFIG set "CLOUDFLARED_CONFIG=%ROOT%\.run\cloudflared-config.yml"
"%CLOUDFLARED_EXE%" tunnel --config "%CLOUDFLARED_CONFIG%" run %ISLES_TUNNEL_NAME% > "%ROOT%\.run\cloudflared.log" 2>&1
