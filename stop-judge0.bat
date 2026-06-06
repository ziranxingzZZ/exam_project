@echo off
chcp 65001 >nul
REM ============================================================
REM  停止 Judge0 判题集群
REM ============================================================
setlocal

set "PROJECT_ROOT=%~dp0"
cd /d "%PROJECT_ROOT%"

echo.
echo 正在停止 Judge0 集群...
docker compose -f docker-compose-judge0.yml down
if errorlevel 1 (
    echo [错误] 停止失败
    pause
    exit /b 1
)
echo.
echo  Judge0 集群已停止（数据卷保留，下次启动数据不丢失）
echo.
pause
