@echo off
rem Backend launcher for isles.bat public mode: runs the packaged, hash-verified jar.
setlocal
cd /d "%~dp0..\..\backend"
if exist "%~dp0..\..\.env.local" (
  for /f "usebackq eol=# tokens=1* delims==" %%A in ("%~dp0..\..\.env.local") do (
    if not "%%~A"=="" if not "%%~B"=="" set "%%~A=%%~B"
  )
)
if not defined SERVER_PORT set "SERVER_PORT=8081"
if not defined UPLOAD_DIR set "UPLOAD_DIR=%~dp0..\..\uploads"
if not defined CORS_ALLOWED_ORIGINS set "CORS_ALLOWED_ORIGINS=http://localhost:5173,http://127.0.0.1:5173,http://localhost:*,http://127.0.0.1:*,https://isles.mistalcry.dpdns.org"
set "ISLES_JAR=%~dp0..\..\backend\target\isles-backend-0.1.0-SNAPSHOT.jar"
if not exist "%ISLES_JAR%" (
  echo [error] Missing backend jar: %ISLES_JAR%
  echo         Run: node tools\dev\build-release.mjs
  exit /b 1
)
java -Dfile.encoding=UTF-8 -jar "%ISLES_JAR%" > "%~dp0..\..\.run\backend.log" 2>&1
