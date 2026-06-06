@echo off
chcp 65001 >nul
REM ============================================================
REM  启动 Judge0 判题集群（3 实例，共 12 个容器）
REM  说明：
REM    - 此脚本仅在需要"代码判题"功能时才需要运行
REM    - 不影响用户管理、题库、考试、作业等模块
REM    - 首次启动会拉取 judge0/judge0 镜像（约 1-2 GB），
REM      请确保网络通畅
REM    - 启动后 3 个实例监听端口: 2358 / 2359 / 2360
REM ============================================================
setlocal

set "PROJECT_ROOT=%~dp0"
cd /d "%PROJECT_ROOT%"

echo.
echo [1/4] 检查 Docker...
docker info >nul 2>&1
if errorlevel 1 (
    echo [错误] Docker 未运行，请先启动 Docker Desktop
    pause
    exit /b 1
)
echo    OK

echo.
echo [2/4] 确保共享网络存在...
docker network create exam-project_exam-network >nul 2>&1
echo    OK

echo.
echo [3/4] 启动 Judge0 集群（3 实例 * 4 容器 = 12 容器）...
echo       首次启动会拉取镜像，请耐心等待...
docker compose -f docker-compose-judge0.yml up -d
if errorlevel 1 (
    echo [错误] 启动失败
    pause
    exit /b 1
)

echo.
echo [4/4] 等待所有 Judge0 实例就绪（最多 90 秒）...
set "READY=0"
for /L %%i in (1, 1, 18) do (
    set "ALLUP=1"
    for %%p in (2358 2359 2360) do (
        netstat -an | findstr "%%p" | findstr "LISTENING" >nul 2>&1
        if errorlevel 1 set "ALLUP=0"
    )
    if "!ALLUP!"=="1" (
        set "READY=1"
        goto :ready
    )
    echo    等待中... %%i/18
    timeout /t 5 /nobreak >nul
)

:ready
if "%READY%"=="1" (
    echo    全部就绪！
) else (
    echo [警告] 部分端口未就绪，Judge0 可能仍在启动中
    echo        可以通过 docker logs judge0-server-1 查看状态
)

echo.
echo ============================================================
echo  Judge0 集群已启动
echo    - judge0-server-1: http://localhost:2358
echo    - judge0-server-2: http://localhost:2359
echo    - judge0-server-3: http://localhost:2360
echo.
echo  停止集群: stop-judge0.bat
echo  查看日志: docker logs -f judge0-server-1
echo ============================================================
echo.
pause
