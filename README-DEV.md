# 开发环境快速启动指南

> 目标：**开 Docker → 跑 `start-dev.bat` → 跑 BackendApplication → npm run dev → 完事。**
>
> 后端进程只负责业务逻辑，不再负责拉起 MySQL/Redis/Judge0，全部交给 `start-dev.bat` 一键搞定。

---

## 🚀 三步启动（推荐流程）

### 第 1 步：启动 Docker Desktop
打开 Docker Desktop，等右下角图标变绿。

### 第 2 步：执行 `start-dev.bat` 拉起所有依赖
双击运行项目根目录下的 [start-dev.bat](start-dev.bat)。

**它会自动**：
- 检查 Docker 守护进程
- 创建 `exam-project_exam-network` 共享网络
- 启动 `exam-mysql` (端口 13307)
- 启动 `exam-redis` (端口 16379)
- 启动 Judge0 集群 3 个实例 (端口 2358/2359/2360)，共 12 个容器
- 最后打印容器状态总览

> 💡 第二次运行会秒开，因为容器已存在且配置了 `restart: always`。
> 容器只要启动过一次，重启电脑后 Docker Desktop 起来时它们也会自动启动。

### 第 3 步：在 IDE 中运行 BackendApplication
打开 [BackendApplication.java](backend/src/main/java/com/example/backend/BackendApplication.java)，点击 ▶ 运行。

后端只会做一件事：连接 `localhost:13307/16379/2358/2359/2360` 并启动 Spring 容器。

### 第 4 步：启动前端
```powershell
cd exam-frontend
npm install      # 仅首次需要
npm run dev
```

启动后浏览器自动打开 http://localhost:3000

---

## 📋 完整工作流一览

```
┌──────────────────────────────────────────────────────────┐
│  1. 启动 Docker Desktop                                  │
│  2. 双击 start-dev.bat                                  │
│     ├─ 启动 exam-mysql (13307)                           │
│     ├─ 启动 exam-redis (16379)                           │
│     └─ 启动 Judge0 集群 (2358/2359/2360)                 │
│  3. 在 IDE 中运行 BackendApplication（只跑业务，不拉依赖）│
│  4. cd exam-frontend && npm run dev                      │
└──────────────────────────────────────────────────────────┘
```

---

## 📜 脚本清单

| 脚本 | 作用 | 何时使用 |
|------|------|---------|
| **`start-dev.bat`** | **一键启动 MySQL + Redis + Judge0** | **每次开机后跑一次** |
| `start-mysql-redis.bat` | 仅启动 MySQL + Redis | 不需要判题功能时 |
| `start-judge0.bat` | 仅启动 Judge0 集群 | 已有 MySQL+Redis 时补拉判题 |
| `stop-dev.bat` | 停止全部 Docker 依赖 | 下班关机 |
| `stop-judge0.bat` | 仅停止 Judge0 集群 | 关闭判题功能、释放内存 |
| `judge0-manager.bat` | 旧版 Judge0 启停脚本 | 兼容旧流程 |

---

## 🔄 启停策略

### 容器自启动
- 所有容器都配置了 `restart: always`
- **Docker Desktop 启动后**，这些容器会自动恢复运行
- 所以日常开发只需要：
  1. 开 Docker
  2. （如果容器意外停止）跑 `start-dev.bat` 一次
  3. 跑 BackendApplication
  4. 跑 npm run dev

### 何时需要跑 `start-dev.bat`？
- ✅ 第一次运行项目
- ✅ 重启电脑后容器没起来
- ✅ 改了 `docker-compose.yml` / `docker-compose-judge0.yml`
- ❌ 日常使用（容器一直在跑）

### 何时需要跑 `stop-dev.bat`？
- 长时间不用项目（释放内存）
- 想彻底清理容器状态

---

## 🔧 Judge0 相关说明

### Judge0 是什么？
开源的代码在线评测引擎，本项目的"编程题"模块依赖它。详见 [PROJECT_REPORT.md 3.3.5 节](PROJECT_REPORT.md)。

### 什么时候需要 Judge0？
- ✅ 教师创建/编辑"编程题" → 学生在编辑器里跑代码 → 判题
- ❌ 仅管理用户/题库（不含编程题）/考试（不含编程题）/作业（不含编程题） → 不需要

### Judge0 占用资源
- 内存：每个实例约 500MB-1GB，3 实例合计 1.5-3GB
- 磁盘：每实例约 1.5GB
- 端口：2358、2359、2360

**如果电脑内存 ≤ 8GB**，可以编辑 [start-dev.bat](start-dev.bat) 把第 4 步（Judge0 集群）注释掉，仅用其他模块。

### 单独管理 Judge0
```powershell
start-judge0.bat   # 启动
stop-judge0.bat    # 停止
judge0-manager.bat status   # 查看状态
```

---

## 🐛 常见问题

### Q1: BackendApplication 启动失败，提示"端口被占用"
A: 检查是否已有 `java` 进程在跑：
```powershell
Get-Process -Name "java"
Stop-Process -Name "java" -Force
```

### Q2: 启动 BackendApplication 报错"无法连接 MySQL/Redis"
A: 依赖没拉起来，先跑 `start-dev.bat`。

### Q3: MySQL 容器一直重启
A: 查看日志：
```powershell
docker logs exam-mysql
```
通常是数据卷损坏或端口被占用。修复：
```powershell
docker rm -f exam-mysql
docker volume rm exam-project_mysql-data
# 重新跑 start-dev.bat
```

### Q4: 前端 npm run dev 报"无法连接到后端"
A: 检查后端是否真正启动：
```powershell
curl http://localhost:18081/api/users/me
# 应该返回 401（需要登录）或 200（已登录）
```

### Q5: Judge0 提交代码报 422
A: 检查 Judge0 服务是否全部启动：
```powershell
curl http://localhost:2358/about
curl http://localhost:2359/about
curl http://localhost:2360/about
```
如果某个端口无响应，查看对应容器日志：
```powershell
docker logs judge0-server-1
```

### Q6: Judge0 提交后一直 "In Queue"
A: Worker 进程没起来。检查：
```powershell
docker ps | findstr judge0-worker
docker logs judge0-worker-1
```

---

## 🔄 与 Docker Compose 全栈部署的区别

| 模式 | 后端 | 前端 | MySQL/Redis | Judge0 |
|------|------|------|------------|--------|
| **本指南（开发模式）** | IDE 直接运行 `BackendApplication` | `npm run dev` | `start-dev.bat` 拉起 | `start-dev.bat` 拉起 |
| **Docker 全栈** | 容器内运行（`docker compose up -d backend`） | 容器内 Nginx 服务 | 容器内运行 | 容器内运行 |
| 命令 | `start-dev.bat` + IDE 运行 | `npm run dev` | (在 start-dev.bat 内) | (在 start-dev.bat 内) |

**开发模式**的优势：
- 改 Java 代码无需重建 Docker 镜像，秒级生效
- 改前端代码 Vite HMR 立即热更新
- 调试更方便，断点/日志/Profiler 都直接可用

**Docker 全栈**的优势：
- 一次启动全套服务
- 与生产环境完全一致

---

## 📂 关键文件位置

| 文件 | 作用 |
|------|------|
| [BackendApplication.java](backend/src/main/java/com/example/backend/BackendApplication.java) | 后端入口（**只跑业务，不再拉依赖**） |
| [application.yml](backend/src/main/main/resources/application.yml) | 后端配置（端口、DB、Redis、Judge0） |
| [start-dev.bat](start-dev.bat) | **一键启动 MySQL + Redis + Judge0** |
| [stop-dev.bat](stop-dev.bat) | 一键停止所有 Docker 依赖 |
| [docker-compose.yml](docker-compose.yml) | MySQL/Redis/后端/前端的 Docker 全栈编排 |
| [docker-compose-judge0.yml](docker-compose-judge0.yml) | Judge0 集群编排 |
| [vite.config.js](exam-frontend/vite.config.js) | 前端配置（代理到后端 18081） |
| [package.json](exam-frontend/package.json) | 前端依赖与脚本 |

---

## 🎯 一句话总结

> **"开 Docker → 跑 start-dev.bat → 跑 BackendApplication → npm run dev → 完事"**
>
> 全部基础设施由 `start-dev.bat` 拉起，后端只跑业务。
