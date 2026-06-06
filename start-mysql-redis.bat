@echo off
chcp 65001 >nul
REM ============================================================
REM  启动 MySQL + Redis 依赖（最小开发模式）
REM  - 后端 BackendApplication 也会自动检测并启动它们
REM  - 本脚本仅作为显式启动的备选
REM ============================================================
setlocal

set "PROJECT_ROOT=%~dp0"
cd /d "%PROJECT_ROOT%"

echo.
echo [1/3] 检查 Docker...
docker info >nul 2>&1
if errorlevel 1 (
    echo [错误] Docker 未运行，请先启动 Docker Desktop
    pause
    exit /b 1
)
echo    OK - Docker 运行中

echo.
echo [2/3] 创建共享网络...
docker network create exam-project_exam-network >nul 2>&1
echo    OK

echo.
echo [3/3] 启动 MySQL 和 Redis...
docker compose up -d mysql redis
if errorlevel 1 (
    echo [错误] 启动失败
    pause
    exit /b 1
)

echo.
echo ============================================================
echo  MySQL:  localhost:13307   (root/root123456, db: exam_platform)
echo  Redis:  localhost:16379
echo ============================================================
echo.
echo  接下来请：
echo    1) 在 IDE 中运行 BackendApplication.java
echo    2) 在 frontend 目录运行: npm run dev
echo.
echo  如果需要判题功能，请额外执行: start-judge0.bat
echo ============================================================
echo.
pause
