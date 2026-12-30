@echo off
rem ============================================================================
rem  群岛（Isles）一键启动 / 停止脚本
rem  用法：
rem    isles.bat                 打开菜单
rem    isles.bat start           启动后端 + 前端（默认 8081 / 5173）
rem    isles.bat start 8082 5174 指定端口启动
rem    isles.bat stop            停止（默认端口）
rem    isles.bat stop 8082 5174 停止指定端口
rem    isles.bat lan             以局域网模式启动（手机连热点/同一 WiFi 时用）
rem    isles.bat public          启动公网体验（后端 + 生产预览 + Cloudflare Tunnel）
rem    isles.bat restart         重启
rem    isles.bat status          查看状态
rem    isles.bat admin <用户名>  将账号设为平台管理员（平台后台入口 /admin）
rem  说明：
rem    - 自动读取项目根目录 .env.local（DB/JWT 等），无需手动设环境变量
rem    - 日志写入 .run\backend.log、.run\frontend.log
rem    - 进程 PID 写入 .run\*.pid，停止时按 PID + 端口双重清理
rem    - 设 ISLES_NO_BROWSER=1 可禁止启动后自动打开浏览器
rem    - 注意：stop 会结束占用指定端口的进程（默认 8081/5173），请确认端口归属
rem    - 公网模式：构建后端 jar 与前端、原子发布到 .run\public-dist，再启动 jar 后端、vite preview 与 cloudflared（配置在 .run\cloudflared-config.yml）
rem    - 平台后台入口：http://127.0.0.1:5173/admin（需平台管理员账号）
rem ============================================================================
chcp 936 >nul
setlocal EnableExtensions
cd /d "%~dp0"

set "ROOT=%CD%"
set "RUNDIR=%ROOT%\.run"
if not exist "%RUNDIR%" mkdir "%RUNDIR%" >nul 2>&1

set "ACTION=%~1"
set "BACKEND_PORT=%~2"
set "FRONTEND_PORT=%~3"
if "%BACKEND_PORT%"=="" set "BACKEND_PORT=8081"
if "%FRONTEND_PORT%"=="" set "FRONTEND_PORT=5173"

rem ---- 读取 .env.local（KEY=VALUE，# 开头为注释）----
if exist "%ROOT%\.env.local" (
  for /f "usebackq eol=# tokens=1* delims==" %%A in ("%ROOT%\.env.local") do (
    if not "%%~A"=="" if not "%%~B"=="" set "%%~A=%%~B"
  )
)

setlocal EnableDelayedExpansion

rem ---- 公网体验默认配置（可在 .env.local 覆盖）----
if not defined ISLES_PREVIEW_PORT set "ISLES_PREVIEW_PORT=4173"
if not defined ISLES_PUBLIC_HOST set "ISLES_PUBLIC_HOST=isles.mistalcry.dpdns.org"
if not defined ISLES_PUBLIC_ORIGIN set "ISLES_PUBLIC_ORIGIN=https://%ISLES_PUBLIC_HOST%"
if not defined ISLES_TUNNEL_NAME set "ISLES_TUNNEL_NAME=isles-demo"
rem 公网版本校验默认直连；若 .env.local 配了本机代理端口，则自动走代理（直连 Cloudflare 偶发 TLS 握手失败）。
if defined ISLES_COVER_PROXY_PORT set "ISLES_VERIFY_PROXY=http://127.0.0.1:%ISLES_COVER_PROXY_PORT%"

if /i "%ACTION%"=="lan" goto run_lan
if /i "%ACTION%"=="public" goto run_public
if /i "%ACTION%"=="start" goto run_start
if /i "%ACTION%"=="stop" goto run_stop
if /i "%ACTION%"=="restart" goto run_restart
if /i "%ACTION%"=="status" goto run_status
if /i "%ACTION%"=="admin" goto run_admin
if "%ACTION%"=="" goto menu
echo [错误] 未知参数：%ACTION%
goto usage

rem 局域网模式：手机/平板连同一 WiFi 或电脑热点时访问 http://<本机IP>:%FRONTEND_PORT%
:run_lan
set "ISLES_LAN=1"
echo [提示] 局域网模式：请用本机 IP 访问（ipconfig 查看），手机不要用 localhost
goto run_start

:run_public
set "ISLES_PUBLIC=1"
set "FRONTEND_PORT=%ISLES_PREVIEW_PORT%"
goto run_start

rem ============================================================================
rem  菜单
rem ============================================================================
:menu
echo.
echo ==========================================
echo   群岛 Isles - 一键启动 / 停止
echo ==========================================
echo   1. 启动本地（后端 %BACKEND_PORT% / 前端 %FRONTEND_PORT%）
echo   2. 停止
echo   3. 重启
echo   4. 查看状态
echo   5. 设为平台管理员（后台 /admin）
echo   6. 启动公网体验（含 Cloudflare Tunnel）
echo   0. 退出
echo.
set "CHOICE="
set /p "CHOICE=请输入序号后回车: "
if "%CHOICE%"=="1" goto run_start
if "%CHOICE%"=="2" goto run_stop
if "%CHOICE%"=="3" goto run_restart
if "%CHOICE%"=="4" goto run_status
if "%CHOICE%"=="5" goto admin_prompt
if "%CHOICE%"=="6" goto run_public
if "%CHOICE%"=="0" goto done
echo 无效选择，请重试。
goto menu

rem ============================================================================
rem  启动
rem ============================================================================
:run_start
call :start_stack
if errorlevel 1 (
  echo.
  echo [失败] 启动未完成，请查看 .run\backend.log / .run\frontend.log / .run\frontend-build.log / .run\frontend-preview.log
)
goto pause_end

:start_stack
call :check_prereq
if errorlevel 1 exit /b 1

call :port_listening %BACKEND_PORT%
if not errorlevel 1 (
  echo [提示] 端口 %BACKEND_PORT% 已在监听，可能已有后端在运行。
  echo        如需重启请先执行：isles.bat stop %BACKEND_PORT% %FRONTEND_PORT%
  exit /b 1
)
call :port_listening %FRONTEND_PORT%
if not errorlevel 1 (
  echo [提示] 端口 %FRONTEND_PORT% 已在监听，可能已有前端在运行。
  echo        如需重启请先执行：isles.bat stop %BACKEND_PORT% %FRONTEND_PORT%
  exit /b 1
)

call :port_listening 3306
if errorlevel 1 (
  echo [警告] MySQL 3306 未监听，后端可能启动失败（请先启动 MySQL）。
)
call :port_listening 1234
if errorlevel 1 (
  echo [提示] 本机模型端口 1234 未监听；如已使用阿里云百炼 API 可忽略，本地 LM Studio 才需要。
)

rem SearXNG (AI web search) must be up before backend serves agent tasks.
if defined ISLES_PUBLIC call :ensure_searxng

if defined ISLES_PUBLIC (
  echo.
  echo [0/4] 构建后端 jar 与前端候选，并发布到 .run\public-dist ...
  pushd "%ROOT%"
  node tools\dev\build-release.mjs > "%RUNDIR%\release-build.log" 2>&1
  if errorlevel 1 (
    popd
    echo [错误] 构建或发布失败，日志末尾：
    powershell -NoProfile -Command "if (Test-Path '.run\release-build.log') { Get-Content '.run\release-build.log' -Tail 35 }"
    exit /b 1
  )
  popd
  echo       构建与发布完成：
  node tools\dev\publish-preview.mjs brief
)

if defined ISLES_PUBLIC (
  echo.
  echo [1/4] 启动后端（端口 %BACKEND_PORT%）...
) else (
  echo.
  echo [1/3] 启动后端（端口 %BACKEND_PORT%）...
)
set "SERVER_PORT=%BACKEND_PORT%"
set "VITE_API_TARGET=http://127.0.0.1:%BACKEND_PORT%"
rem 浏览器用 localhost 或 127.0.0.1 访问属不同 Origin，必须同时放行，否则后端 CORS 返回 403
rem 公网模式还需要放行 Cloudflare 域名；隧道经本机代理转发，WebSocket 握手同样校验 Origin
set "CORS_ALLOWED_ORIGINS=http://localhost:%FRONTEND_PORT%,http://127.0.0.1:%FRONTEND_PORT%,http://localhost:*,http://127.0.0.1:*,http://192.168.*:*,http://10.*:*,http://172.*:*,%ISLES_PUBLIC_ORIGIN%"
if defined ISLES_PUBLIC (
  start "isles-backend" /min cmd /c "%ROOT%\tools\dev\run-backend-jar.cmd"
) else (
  start "isles-backend" /min cmd /c "%ROOT%\tools\dev\run-backend.cmd"
)
echo       等待健康检查 http://127.0.0.1:%BACKEND_PORT%/actuator/health ...
call :wait_http "http://127.0.0.1:%BACKEND_PORT%/actuator/health" 150
if errorlevel 1 (
  echo [错误] 后端 300 秒内未就绪，日志末尾：
  powershell -NoProfile -Command "if (Test-Path '.run\backend.log') { Get-Content '.run\backend.log' -Tail 25 }"
  exit /b 1
)
call :capture_pid %BACKEND_PORT% "%RUNDIR%\backend.pid"
echo       后端已就绪。

if defined ISLES_PUBLIC goto start_public_frontend

echo.
echo [2/3] 启动前端（端口 %FRONTEND_PORT%）...
if not exist "%ROOT%\frontend\node_modules" (
  echo       首次运行，安装前端依赖（pnpm install）...
  pushd "%ROOT%\frontend"
  call pnpm install
  popd
)
start "isles-frontend" /min cmd /c "%ROOT%\tools\dev\run-frontend.cmd" %FRONTEND_PORT%
echo       等待前端 http://127.0.0.1:%FRONTEND_PORT%/ ...
call :wait_http "http://127.0.0.1:%FRONTEND_PORT%/" 90
if errorlevel 1 (
  echo [错误] 前端 180 秒内未就绪，日志末尾：
  powershell -NoProfile -Command "if (Test-Path '.run\frontend.log') { Get-Content '.run\frontend.log' -Tail 25 }"
  exit /b 1
)
call :capture_pid %FRONTEND_PORT% "%RUNDIR%\frontend.pid"
echo       前端已就绪。

echo.
echo [3/3] 打开浏览器 ...
if not defined ISLES_NO_BROWSER start "" "http://127.0.0.1:%FRONTEND_PORT%"
echo.
echo ==========================================
echo   启动完成（本地开发）
echo   前端：http://127.0.0.1:%FRONTEND_PORT%
echo   后端：http://127.0.0.1:%BACKEND_PORT%/actuator/health
echo   后台：http://127.0.0.1:%FRONTEND_PORT%/admin
if not defined PLATFORM_ADMIN_USERNAMES echo   提示：未配置平台管理员，执行 isles.bat admin 你的用户名
echo   日志：.run\backend.log / .run\frontend.log
echo   停止：isles.bat stop %BACKEND_PORT% %FRONTEND_PORT%
echo ==========================================
exit /b 0

:start_public_frontend
echo.
echo [2/4] 启动已发布的前端预览（端口 %FRONTEND_PORT%）...
set "ISLES_PREVIEW_ALLOWED_HOSTS=%ISLES_PUBLIC_HOST%"
start "isles-frontend-preview" /min cmd /c "%ROOT%\tools\dev\run-frontend-preview.cmd" %FRONTEND_PORT%
echo       等待前端预览 http://127.0.0.1:%FRONTEND_PORT%/ ...
call :wait_http "http://127.0.0.1:%FRONTEND_PORT%/" 120
if errorlevel 1 (
  echo [错误] 前端预览 240 秒内未就绪，日志末尾：
  powershell -NoProfile -Command "if (Test-Path '.run\frontend-preview.log') { Get-Content '.run\frontend-preview.log' -Tail 25 }"
  exit /b 1
)
call :capture_pid %FRONTEND_PORT% "%RUNDIR%\frontend-preview.pid"
echo       前端预览已就绪。

echo.
echo [3/4] 启动 Cloudflare 隧道 ...
set "ISLES_TUNNEL_FAILED="
call :start_public_tunnel
if errorlevel 1 (
  set "ISLES_TUNNEL_FAILED=1"
  echo [警告] Cloudflare 隧道未启动，公网地址暂不可用；本地预览仍可使用。
)

echo.
echo [3.5/4] 校验本地与公网构建版本 ...
node tools\dev\publish-preview.mjs verify http://127.0.0.1:%FRONTEND_PORT% > "%RUNDIR%\release-verify-local.log" 2>&1
if errorlevel 1 (
  echo [错误] 本地版本校验失败，日志末尾：
  powershell -NoProfile -Command "if (Test-Path '.run\release-verify-local.log') { Get-Content '.run\release-verify-local.log' -Tail 20 }"
  exit /b 1
)
echo       本地版本校验通过。
if not defined ISLES_TUNNEL_FAILED (
  node tools\dev\publish-preview.mjs verify %ISLES_PUBLIC_ORIGIN% > "%RUNDIR%\release-verify-public.log" 2>&1
  if errorlevel 1 (
    echo [警告] 公网版本校验暂未通过，日志见 .run\release-verify-public.log
  ) else (
    echo       公网版本校验通过：%ISLES_PUBLIC_ORIGIN%/build.json
  )
)

echo.
echo [4/4] 打开浏览器 ...
if not defined ISLES_NO_BROWSER start "" "http://127.0.0.1:%FRONTEND_PORT%"
echo.
echo ==========================================
echo   启动完成（公网体验）
echo   本地：http://127.0.0.1:%FRONTEND_PORT%
echo   后端：http://127.0.0.1:%BACKEND_PORT%/actuator/health
echo   后台：http://127.0.0.1:%FRONTEND_PORT%/admin
if not defined ISLES_TUNNEL_FAILED (
  echo   公网：%ISLES_PUBLIC_ORIGIN%
) else (
  echo   公网：未启动（查看 .run\cloudflared.log）
)
if not defined PLATFORM_ADMIN_USERNAMES echo   提示：未配置平台管理员，执行 isles.bat admin 你的用户名
echo   版本：.run\public-dist\build.json
echo   日志：.run\backend.log / .run\release-build.log / .run\frontend-preview.log / .run\cloudflared.log
echo   停止：isles.bat stop
echo   提示：公网体验期间请保持本机开机、后端/预览/隧道不要关闭
echo ==========================================
exit /b 0

rem ============================================================================
rem  停止
rem ============================================================================
:run_stop
call :stop_stack
goto pause_end

:stop_stack
echo.
echo 正在停止后端（端口 %BACKEND_PORT%）...
call :kill_pid_file "%RUNDIR%\backend.pid"
call :kill_port %BACKEND_PORT%
echo 正在停止前端（端口 %FRONTEND_PORT%）...
call :kill_pid_file "%RUNDIR%\frontend.pid"
call :kill_port %FRONTEND_PORT%

set "HAD_PREVIEW="
if exist "%RUNDIR%\frontend-preview.pid" set "HAD_PREVIEW=1"
if defined HAD_PREVIEW (
  echo 正在停止前端预览（端口 %ISLES_PREVIEW_PORT%）...
  call :kill_pid_file "%RUNDIR%\frontend-preview.pid"
  call :kill_port %ISLES_PREVIEW_PORT%
)
echo 正在停止 Cloudflare 隧道...
call :kill_pid_file "%RUNDIR%\cloudflared.pid"
taskkill /FI "WINDOWTITLE eq isles-cloudflared*" /T /F >nul 2>&1

rem 兜底：按启动时的窗口标题清理残留进程树
taskkill /FI "WINDOWTITLE eq isles-backend*" /T /F >nul 2>&1
taskkill /FI "WINDOWTITLE eq isles-frontend*" /T /F >nul 2>&1

call :port_listening %BACKEND_PORT%
if errorlevel 1 (echo       后端已停止。) else (echo [警告] 端口 %BACKEND_PORT% 仍在监听。)
call :port_listening %FRONTEND_PORT%
if errorlevel 1 (echo       前端已停止。) else (echo [警告] 端口 %FRONTEND_PORT% 仍在监听。)
if defined HAD_PREVIEW (
  call :port_listening %ISLES_PREVIEW_PORT%
  if errorlevel 1 (echo       前端预览已停止。) else (echo [警告] 前端预览端口 %ISLES_PREVIEW_PORT% 仍在监听。)
)
tasklist /FI "IMAGENAME eq cloudflared.exe" 2>nul | find /I "cloudflared.exe" >nul
if errorlevel 1 (echo       Cloudflare 隧道已停止。) else (echo [警告] 仍有 cloudflared.exe 在运行。)
exit /b 0

rem ============================================================================
rem  设为平台管理员（后台 /admin 的准入）
rem ============================================================================
:run_admin
set "ADMIN_USER=%~2"
if "%ADMIN_USER%"=="" goto admin_help
call :promote_admin "%ADMIN_USER%"
goto pause_end

:admin_prompt
set "ADMIN_INPUT="
set /p "ADMIN_INPUT=请输入要设为平台管理员的用户名: "
if not "%ADMIN_INPUT%"=="" call :promote_admin "%ADMIN_INPUT%"
goto menu

:admin_help
echo.
echo 用法：isles.bat admin ^<用户名^>
echo   将指定账号设为平台管理员（等价于 UPDATE users SET platform_role='ADMIN'）
echo   也可在 .env.local 设置 PLATFORM_ADMIN_USERNAMES=用户名1,用户名2 后重启
echo   设置后进入后台：http://127.0.0.1:%FRONTEND_PORT%/admin
goto pause_end


rem ============================================================================
rem  重启 / 状态
rem ============================================================================
:run_restart
set "WAS_PUBLIC="
if exist "%RUNDIR%\cloudflared.pid" set "WAS_PUBLIC=1"
call :stop_stack
if defined WAS_PUBLIC set "ISLES_PUBLIC=1"
if defined WAS_PUBLIC set "FRONTEND_PORT=%ISLES_PREVIEW_PORT%"
call :start_stack
if errorlevel 1 (
  echo [失败] 重启未完成，请查看日志。
)
goto pause_end

:run_status
echo.
echo ---- 服务状态 ----
call :port_listening 3306
if errorlevel 1 (echo   MySQL       : 未监听 3306) else (echo   MySQL       : 正常 3306)
call :port_listening 1234
if errorlevel 1 (echo   本机模型    : 未监听 1234) else (echo   本机模型    : 正常 1234)
call :port_listening %BACKEND_PORT%
if errorlevel 1 (echo   后端        : 未启动 %BACKEND_PORT%) else (echo   后端        : 监听中 %BACKEND_PORT%)
curl -s -f -m 3 "http://127.0.0.1:%BACKEND_PORT%/actuator/health" >nul 2>&1
if errorlevel 1 (echo   后端健康    : 不可用) else (echo   后端健康    : UP)
call :port_listening %FRONTEND_PORT%
if errorlevel 1 (echo   前端        : 未启动 %FRONTEND_PORT%) else (echo   前端        : 监听中 %FRONTEND_PORT%)
call :port_listening %ISLES_PREVIEW_PORT%
if errorlevel 1 (echo   前端预览    : 未启动 %ISLES_PREVIEW_PORT%) else (echo   前端预览    : 监听中 %ISLES_PREVIEW_PORT%)
tasklist /FI "IMAGENAME eq cloudflared.exe" 2>nul | find /I "cloudflared.exe" >nul
if errorlevel 1 (echo   Cloudflare  : 未运行) else (echo   Cloudflare  : 运行中)
if exist "%RUNDIR%\cloudflared-config.yml" echo   公网地址    : %ISLES_PUBLIC_ORIGIN%
echo   后台入口    : http://127.0.0.1:%FRONTEND_PORT%/admin
if not "%FRONTEND_PORT%"=="%ISLES_PREVIEW_PORT%" echo   后台入口(预览): http://127.0.0.1:%ISLES_PREVIEW_PORT%/admin
if defined PLATFORM_ADMIN_USERNAMES (echo   管理员白名单: %PLATFORM_ADMIN_USERNAMES%) else (echo   管理员白名单: 未配置（isles.bat admin 用户名）)
if exist "%RUNDIR%\public-dist\build.json" (
  echo   线上构建版本:
  node tools\dev\publish-preview.mjs brief
)
echo ------------------
goto pause_end

rem ============================================================================
rem  子过程
rem ============================================================================

rem 前置工具检查
:check_prereq
where mvn >nul 2>&1
if errorlevel 1 (
  echo [错误] 未找到 mvn，请安装 Maven 并加入 PATH。
  exit /b 1
)
where java >nul 2>&1
if errorlevel 1 (
  echo [错误] 未找到 java，请安装 JDK 17 并加入 PATH。
  exit /b 1
)
where pnpm >nul 2>&1
if errorlevel 1 (
  echo [错误] 未找到 pnpm，请先安装：npm install -g pnpm
  exit /b 1
)
where curl >nul 2>&1
if errorlevel 1 (
  echo [错误] 未找到 curl（Windows 10 1803+ 自带），无法做健康检查。
  exit /b 1
)
where node >nul 2>&1
if errorlevel 1 (
  echo [错误] 未找到 node，请安装 Node.js 20+。
  exit /b 1
)
if not exist "%ROOT%\tools\dev\run-backend.cmd" (
  echo [错误] 缺少 tools\dev\run-backend.cmd，请检查仓库完整性。
  exit /b 1
)
exit /b 0

rem 查找 mysql 客户端（PATH 或默认安装目录），结果写入 MYSQL_EXE
:find_mysql
set "MYSQL_EXE="
for /f "delims=" %%M in ('where mysql 2^>nul') do if not defined MYSQL_EXE set "MYSQL_EXE=%%M"
if not defined MYSQL_EXE (
  for /d %%D in ("C://Program Files//MySQL//MySQL Server *") do (
    if not defined MYSQL_EXE if exist "%%~fD\bin\mysql.exe" set "MYSQL_EXE=%%~fD\bin\mysql.exe"
  )
)
exit /b 0

rem 将账号设为平台管理员：%1=用户名
:promote_admin
set "PA_USER=%~1"
call :find_mysql
if not defined MYSQL_EXE (
  echo [提示] 未找到 mysql 客户端，请手动在数据库中执行：
  echo        UPDATE users SET platform_role='ADMIN' WHERE username='%PA_USER%';
  exit /b 1
)
if not defined ISLES_DB_HOST set "ISLES_DB_HOST=127.0.0.1"
if not defined ISLES_DB_PORT set "ISLES_DB_PORT=3306"
if not defined ISLES_DB_NAME set "ISLES_DB_NAME=my_social_channel"
echo.
echo [执行] 将 %PA_USER% 设为平台管理员（%ISLES_DB_HOST%:%ISLES_DB_PORT%/%ISLES_DB_NAME%）...
set "MYSQL_PWD=%DB_PASSWORD%"
"%MYSQL_EXE%" -h%ISLES_DB_HOST% -P%ISLES_DB_PORT% -u%DB_USERNAME% %ISLES_DB_NAME% -e "UPDATE users SET platform_role='ADMIN' WHERE username='%PA_USER%'; SELECT username, platform_role FROM users WHERE username='%PA_USER%';"
set "MYSQL_ERR=%ERRORLEVEL%"
set "MYSQL_PWD="
if not "%MYSQL_ERR%"=="0" (
  echo [失败] 执行失败：请检查 .env.local 的 DB_USERNAME / DB_PASSWORD，或用 ISLES_DB_NAME 指定库名。
  exit /b 1
)
echo [完成] 已设置；回到浏览器重新登录后台即可（角色缓存最多 60 秒）。
exit /b 0


rem 判断端口是否被监听：监听返回 0，否则 1
:port_listening
netstat -ano | findstr /R /C:":%~1 .*LISTENING" >nul 2>&1
if errorlevel 1 exit /b 1
exit /b 0

rem 轮询 HTTP：%1=url %2=最大尝试次数（每次间隔 2s）
:wait_http
set /a WAIT_TRY=0
:wait_http_loop
curl -s -f -m 2 "%~1" >nul 2>&1
if not errorlevel 1 exit /b 0
set /a WAIT_TRY+=1
if !WAIT_TRY! GEQ %~2 exit /b 1
ping -n 3 127.0.0.1 >nul
goto wait_http_loop

rem Ensure SearXNG (WSL distro Isles-Search, 127.0.0.1:8888) is running.
rem Idempotent: probe first, start via scheduled task only if down.
rem Warn-only on failure so the public stack still comes up without search.
:ensure_searxng
curl -s -f -m 2 "http://127.0.0.1:8888/" >nul 2>&1
if not errorlevel 1 (
  echo [info] SearXNG already running on 127.0.0.1:8888, skipping start.
  exit /b 0
)
echo [info] SearXNG not responding, starting via scheduled task Isles-Search-WSL ...
schtasks /run /tn "Isles-Search-WSL" >nul 2>&1
call :wait_http "http://127.0.0.1:8888/" 15
if errorlevel 1 (
  echo [warn] SearXNG did not become ready in time; continuing without web search.
  exit /b 0
)
echo [ok] SearXNG ready on 127.0.0.1:8888.
exit /b 0

rem 记录端口监听进程 PID：%1=端口 %2=PID 文件
:capture_pid
set "CPID="
for /f "tokens=5" %%P in ('netstat -ano ^| findstr /R /C:":%~1 .*LISTENING"') do (
  if not defined CPID set "CPID=%%P"
)
if defined CPID >"%~2" echo !CPID!
exit /b 0

rem 按 PID 文件结束进程树
:kill_pid_file
if not exist "%~1" exit /b 0
set "KILL_PID="
set /p KILL_PID=<"%~1"
if defined KILL_PID taskkill /PID !KILL_PID! /T /F >nul 2>&1
del /q "%~1" >nul 2>&1
exit /b 0

rem 按端口结束监听进程树（兜底）
:kill_port
for /f "tokens=5" %%P in ('netstat -ano ^| findstr /R /C:":%~1 .*LISTENING"') do (
  taskkill /PID %%P /T /F >nul 2>&1
)
exit /b 0

rem 查找 cloudflared：优先项目 .run、PATH、用户目录
:find_cloudflared
set "CLOUDFLARED_EXE="
if exist "%ROOT%\.run\cloudflared.exe" set "CLOUDFLARED_EXE=%ROOT%\.run\cloudflared.exe"
if not defined CLOUDFLARED_EXE (
  for /f "delims=" %%C in ('where cloudflared 2^>nul') do if not defined CLOUDFLARED_EXE set "CLOUDFLARED_EXE=%%C"
)
if not defined CLOUDFLARED_EXE if exist "%USERPROFILE%\.cloudflared\cloudflared.exe" set "CLOUDFLARED_EXE=%USERPROFILE%\.cloudflared\cloudflared.exe"
exit /b 0

rem 记录当前 cloudflared 进程 PID
:capture_cloudflared_pid
powershell -NoProfile -Command "Get-Process cloudflared -ErrorAction SilentlyContinue | Sort-Object StartTime -Descending | Select-Object -First 1 -ExpandProperty Id" > "%RUNDIR%\cloudflared.pid" 2>nul
exit /b 0

rem 等待隧道连接成功（最多约 30 秒）
:wait_tunnel
for /l %%I in (1,1,30) do (
  if exist "%RUNDIR%\cloudflared.log" (
    findstr /C:"Registered tunnel connection" "%RUNDIR%\cloudflared.log" >nul 2>&1
    if not errorlevel 1 exit /b 0
  )
  ping -n 2 127.0.0.1 >nul
)
exit /b 1

rem 启动公网 Cloudflare 隧道
:start_public_tunnel
call :find_cloudflared
if not defined CLOUDFLARED_EXE (
  echo [错误] 未找到 cloudflared.exe；请放到 .run\cloudflared.exe 或加入 PATH。
  exit /b 1
)
if not exist "%RUNDIR%\cloudflared-config.yml" (
  echo [错误] 缺少 .run\cloudflared-config.yml；请先按 docs/09 §11 配置隧道。
  exit /b 1
)
tasklist /FI "IMAGENAME eq cloudflared.exe" 2>nul | find /I "cloudflared.exe" >nul
if not errorlevel 1 (
  echo [提示] Cloudflare 隧道已在运行，跳过启动。
  call :capture_cloudflared_pid
  exit /b 0
)
if not exist "%ROOT%\tools\dev\run-tunnel.cmd" (
  echo [错误] 缺少 tools\dev\run-tunnel.cmd，请检查仓库完整性。
  exit /b 1
)
if exist "%RUNDIR%\cloudflared.log" del /q "%RUNDIR%\cloudflared.log" >nul 2>&1
start "isles-cloudflared" /min cmd /c "%ROOT%\tools\dev\run-tunnel.cmd"
echo       等待隧道连接（最长约 30 秒）...
call :wait_tunnel
if errorlevel 1 (
  echo [警告] 30 秒内未看到隧道连接成功日志，稍后可能自动连上。
  powershell -NoProfile -Command "if (Test-Path '.run\cloudflared.log') { Get-Content '.run\cloudflared.log' -Tail 10 }"
)
call :capture_cloudflared_pid
echo       隧道进程已启动；公网地址：%ISLES_PUBLIC_ORIGIN%
exit /b 0

rem ============================================================================
:usage
echo.
echo 用法：isles.bat [start^|stop^|restart^|status^|lan^|public^|admin] [参数]
echo   start/stop/restart/status 可带 [后端端口] [前端端口]
echo   public          启动公网体验（后端 + 生产预览 4173 + Cloudflare Tunnel）
echo   admin ^<用户名^>  将账号设为平台管理员（后台入口 /admin）
goto pause_end

:pause_end
rem 仅菜单/双击（无参数）时暂停；命令行带参数执行完直接返回，便于脚本/CI 调用
if "%ACTION%"=="" pause
goto done

:done
endlocal
endlocal
exit /b 0
