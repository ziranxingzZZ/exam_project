@echo off
chcp 65001 >nul
echo ============================================
echo   Judge0 多实例负载均衡 - 管理脚本
echo ============================================
echo.

if "%1"=="start" goto :start
if "%1"=="stop" goto :stop
if "%1"=="restart" goto :restart
if "%1"=="status" goto :status
if "%1"=="scale" goto :scale
goto :usage

:start
echo [1/3] 创建共享网络...
docker network create exam-project_exam-network 2>nul

echo [2/3] 启动3个独立Judge0实例...
docker compose -f docker-compose-judge0.yml up -d

echo [3/3] 等待实例就绪...
timeout /t 15 /nobreak >nul

echo.
echo 检查实例状态:
echo.
curl -s http://localhost:2358/about 2>nul | findstr "version" >nul && echo [OK] Judge0实例1 (端口2358) - 运行中 || echo [..] Judge0实例1 (端口2358) - 启动中...
curl -s http://localhost:2359/about 2>nul | findstr "version" >nul && echo [OK] Judge0实例2 (端口2359) - 运行中 || echo [..] Judge0实例2 (端口2359) - 启动中...
curl -s http://localhost:2360/about 2>nul | findstr "version" >nul && echo [OK] Judge0实例3 (端口2360) - 运行中 || echo [..] Judge0实例3 (端口2360) - 启动中...

echo.
echo Judge0多实例已启动!
echo   实例1: http://localhost:2358
echo   实例2: http://localhost:2359
echo   实例3: http://localhost:2360
echo.
echo 后端应用将自动轮询分配请求到这3个实例
goto :end

:stop
echo 停止所有Judge0实例...
docker compose -f docker-compose-judge0.yml down
echo Judge0多实例已停止
goto :end

:restart
call :stop
call :start
goto :end

:status
echo Judge0实例状态:
echo.
docker compose -f docker-compose-judge0.yml ps
echo.
echo 健康检查:
curl -s http://localhost:2358/about 2>nul | findstr "version" >nul && echo [OK] 实例1 (端口2358) || echo [FAIL] 实例1 (端口2358)
curl -s http://localhost:2359/about 2>nul | findstr "version" >nul && echo [OK] 实例2 (端口2359) || echo [FAIL] 实例2 (端口2359)
curl -s http://localhost:2360/about 2>nul | findstr "version" >nul && echo [OK] 实例3 (端口2360) || echo [FAIL] 实例3 (端口2360)
goto :end

:scale
echo 当前实例数: 3
echo.
echo 如需调整实例数量:
echo   1. 编辑 docker-compose-judge0.yml 增减实例定义
echo   2. 编辑 .env 更新 JUDGE0_BASE_URL_x 配置
echo   3. 编辑 application.yml 更新 base-urls 列表
echo   4. 运行 judge0-manager.bat restart
goto :end

:usage
echo 用法: judge0-manager.bat [命令]
echo.
echo 命令:
echo   start    - 启动3个独立Judge0实例
echo   stop     - 停止所有Judge0实例
echo   restart  - 重启所有Judge0实例
echo   status   - 查看实例运行状态
echo   scale    - 查看扩缩容说明
echo.

:end
