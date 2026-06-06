@echo off
chcp 65001 >nul
REM ============================================================
REM  停止所有 Docker 依赖（MySQL + Redis + Judge0）
REM  - 不删除数据卷，下次启动数据不丢失
REM  - 不影响后端 Java 进程和前端 dev server（需手动关）
REM ============================================================
setlocal

set "PROJECT_ROOT=%~dp0"
cd /d "%PROJECT_ROOT%"

echo.
echo [1/2] 停止 Judge0 集群...
docker compose -f docker-compose-judge0.yml down
echo.

echo [2/2] 停止 MySQL + Redis...
docker compose down
echo.

echo ============================================================
echo  所有 Docker 依赖已停止（数据卷保留）
echo.
echo  如果后端 Java 进程还在运行，请到 IDE 中停止
echo  如果前端 dev server 还在运行，请在终端按 Ctrl+C
echo ============================================================
echo.
pause
