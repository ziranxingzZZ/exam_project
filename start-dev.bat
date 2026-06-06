@echo off
chcp 65001 >nul
REM ============================================================
REM  一键启动所有 Docker 依赖（MySQL + Redis + Judge0）
REM  - 后端和前端保持手动启动（IDE + npm run dev）
REM  - 本脚本只负责把所有基础设施拉起
REM  - 已运行的容器会被复用，不会重启
REM ============================================================
setlocal enabledelayedexpansion

set "PROJECT_ROOT=%~dp0"
cd /d "%PROJECT_ROOT%"

echo.
echo ============================================================
echo  Exam Platform - 一键启动开发环境
echo ============================================================
echo.

REM ---- 1. Docker 守护进程检查 ----
echo [1/4] 检查 Docker...
docker info >nul 2>&1
if errorlevel 1 (
    echo.
    echo [错误] Docker 未运行，请先启动 Docker Desktop
    echo        等右下角图标变绿后再重试本脚本
    echo.
    pause
    exit /b 1
)
echo    OK - Docker 运行中

REM ---- 2. 共享网络准备 ----
echo.
echo [2/4] 创建共享网络 exam-project_exam-network ...
docker network create exam-project_exam-network >nul 2>&1
echo    OK

REM ---- 3. 启动 MySQL + Redis（基础依赖） ----
echo.
echo [3/4] 启动 MySQL + Redis ...
docker compose up -d mysql redis
if errorlevel 1 (
    echo.
    echo [错误] MySQL / Redis 启动失败
    pause
    exit /b 1
)

REM ---- 4. 启动 Judge0 集群（判题功能，可选但推荐） ----
echo.
echo [4/4] 启动 Judge0 集群（3 实例 * 4 容器）...
echo       首次启动会拉取 judge0/judge0 镜像，约 1-2 分钟
echo       如果不需要判题功能，可注释掉本段后再运行
echo.
docker compose -f docker-compose-judge0.yml up -d
if errorlevel 1 (
    echo.
    echo [警告] Judge0 集群启动失败，判题功能将不可用
    echo        其它模块（用户/题库/考试/作业）不受影响
) else (
    echo    OK - Judge0 集群启动命令已下发
)

echo.
echo ============================================================
echo  所有 Docker 依赖启动完成
echo.
echo  容器状态总览:
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}" | findstr /v "CONTAINER"
echo.
echo  接下来请：
echo    1) 在 IDE 中运行 BackendApplication.java
echo       （后端会连接到本机 localhost:13307 / 16379 / 2358 等端口）
echo    2) 在 exam-frontend 目录执行:  npm run dev
echo.
echo  停止所有依赖:  stop-dev.bat
echo ============================================================
echo.
pause
