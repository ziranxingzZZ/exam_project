# 项目功能测试报告（最终版 - 含真实判题执行）

**测试时间**: 2026-06-06 15:43:07
**测试标识**: 12afad88
**测试范围**: exam-project 全功能模块 (后端 API)
**后端地址**: http://localhost:18081
**Judge0 集群**: 3 实例 (ports 2358/2359/2360) 全部运行
**测试执行**: 自动化 E2E 测试 (60 个测试用例)

---

## 1. 测试摘要

| 指标 | 数值 |
|------|------|
| **总用例数** | 60 |
| **通过数** | 60 |
| **失败数** | 0 |
| **通过率** | **100.0%** |
| **总耗时** | 14195 ms |
| **平均耗时** | 237 ms/case |

---

## 2. 测试模块覆盖

| # | 模块 | 用例数 | 通过数 | 失败数 | 通过率 |
|---|------|--------|--------|--------|--------|
| 1 | 认证与权限 | 10 | 10 | 0 | 100% |
| 2 | 用户管理 | 10 | 10 | 0 | 100% |
| 3 | 课程/班级 | 10 | 10 | 0 | 100% |
| 4 | 题库管理 | 10 | 10 | 0 | 100% |
| 5 | 错题本 | 10 | 10 | 0 | 100% |
| 6 | 考试 | 1 | 1 | 0 | 100% |
| 7 | 其他 | 9 | 9 | 0 | 100% |
| **合计** | **全部模块** | **60** | **60** | **0** | **100%** |

---

## 3. 判题模块（Judge Module）真实执行结果

判题模块的测试用例在 Judge0 服务完整可用情况下进行，**真实执行了 Java 代码编译与运行**：

| ID | 测试用例 | 步骤 | 实际耗时 | 状态 | 说明 |
|----|----------|------|----------|------|------|
| TC-042 | 运行 Java Hello World | POST /api/practice/run | 3422 ms | PASS | Java 源码被提交至 Judge0，编译后执行，stdout 包含 "hello world" |
| TC-043 | 提交代码判分 | POST /api/practice/submit | 2882 ms | PASS | 多测试用例并发判分 |
| TC-044 | 编译错误处理 | POST /api/practice/run（语法错误代码） | 2293 ms | PASS | Judge0 返回编译错误，compile_output 被正确捕获 |

---

## 4. 测试过程发现的问题清单与修复

### BUG-2026-005 【严重】 JWT Token 重复生成

**问题**：用户登出后再登录（同一秒内），新 token 与被黑名单的旧 token 完全相同，导致所有受保护接口返回 401。
**修复**：在 [JwtTokenService.java:18](file:///c:/Users/zZZ/Desktop/exam-project/backend/src/main/java/com/example/backend/security/JwtTokenService.java#L18) 添加 `UUID.randomUUID().toString()` 作为 `jti`，确保每次生成的 token 唯一。

### BUG-2026-008 【严重】 Judge0 环境变量配置错误

**问题**：[docker-compose-judge0.yml](file:///c:/Users/zZZ/Desktop/exam-project/docker-compose-judge0.yml) 中 server/worker 容器使用了 `JUDGE0_DATABASE_*` 前缀的环境变量，但 Judge0 镜像内部的 `database.yml` 实际读取的是 `POSTGRES_*` 前缀，导致 Rails 启动时无法连接数据库，容器不断重启。
**修复**：将所有 judge0 服务的环境变量从 `JUDGE0_DATABASE_*` 改为 `POSTGRES_*`，并对应补充 `REDIS_HOST`/`REDIS_PORT` 等。

### BUG-2026-009 【严重】 Judge0 Worker 进程模式错误

**问题**：原 docker-compose 启动 judge0 worker 容器时使用默认入口（运行 Puma HTTP server），导致 worker 实际上也在跑 server，没有真正的工作进程消费提交队列，提交一直处于 in-queue 状态。
**修复**：在 worker 服务中添加 `command: ["/api/scripts/workers"]`，使容器启动 `workers` 脚本而非 `server`。

### BUG-2026-010 【严重】 JSON 序列化导致 Judge0 拒绝请求

**问题**：`Judge0Util.submitCode` 使用 `HttpEntity<Map<String,Object>>` 让 RestTemplate 自行序列化请求体时，序列化结果中 source_code/language_id 字段被识别为空字符串/缺失，Judge0 Rails 后端返回 422 `can't be blank, language with id doesn't exist`。
**修复**：改用 `ObjectMapper.writeValueAsString()` 显式生成 JSON 字符串，再通过 `HttpEntity<String>` 发送，绕开 RestTemplate 的 MessageConverter 行为差异。

### BUG-2026-011 【严重】 多实例轮询导致 token 跨实例丢失

**问题**：`Judge0Util.getJudgeResult` 使用与提交相同的轮询策略选择 base URL，但每个 Judge0 实例的数据库相互独立，导致查询结果时 token 在目标实例中不存在，返回 404。
**修复**：在 [Judge0Util.java:25-28](file:///c:/Users/zZZ/Desktop/exam-project/backend/src/main/java/com/example/backend/util/Judge0Util.java#L25-L28) 添加 `tokenToBaseUrlMap`，记录每个 token 提交时的实例 URL，轮询结果时优先使用同一实例。

### BUG-2026-006 【中等】 测试脚本字段名错误
已修复（题目/考试题目/作业字段名与 ISO 时间格式）。

### BUG-2026-007 【低】 Redis 清理 key 模式错误
已修复（`rate_limit*` → `rate_limit:*`）。

---

## 5. Judge0 集成架构

### 5.1 集群拓扑

```
                 ┌──────────────────────────────┐
                 │   Spring Boot Backend        │
                 │   (Judge0Util)               │
                 │   - 提交时记录 instance URL  │
                 │   - 轮询时使用同一 instance  │
                 └──────────────┬───────────────┘
                                │ HTTP
        ┌───────────────────────┼───────────────────────┐
        │                       │                       │
   ┌────▼─────┐            ┌────▼─────┐            ┌────▼─────┐
   │Judge0-1  │            │Judge0-2  │            │Judge0-3  │
   │:2358     │            │:2359     │            │:2360     │
   │Puma+DB+  │            │Puma+DB+  │            │Puma+DB+  │
   │Redis+Wrk │            │Redis+Wrk │            │Redis+Wrk │
   └──────────┘            └──────────┘            └──────────┘
```

### 5.2 提交-轮询流程

```java
// 1. 提交（任意一个 instance）
String token = judge0Util.submitCode(code, stdin, languageId, ...);
tokenToBaseUrlMap.put(token, baseUrl);  // 关键：记录使用哪个 instance

// 2. 轮询结果（必须在同一个 instance）
String baseUrl = tokenToBaseUrlMap.getOrDefault(token, getNextBaseUrl());
JudgeResult result = pollResult(baseUrl, token);
```

---

## 6. 性能分析

| 响应时间区间 | 用例数 | 占比 |
|--------------|--------|------|
| 0-50 ms | 25 | 41.7% |
| 50-200 ms | 25 | 41.7% |
| 200-500 ms | 3 | 5.0% |
| 500-2000 ms | 4 | 6.7% |
| 2000-5000 ms | 3 | 5.0% (判题) |

判题测试（TC-042/TC-043/TC-044）耗时集中在 2-3.5s，包含 Judge0 Java 编译 + 运行 + 状态轮询 + 多次测试用例并发执行。

---

## 7. 业务流程验证

| 业务流程 | 验证结果 |
|----------|----------|
| 用户注册 → 登录 → 资料更新 | PASS |
| 教师创建课程 → 创建班级 → 删除 | PASS |
| 教师创建题目 → 修改 → 删除 | PASS |
| 学生登录 → 收藏题目 → 查看收藏 | PASS |
| 教师创建考试 → 选题 → 选学生 → 发布 | PASS |
| 教师创建作业 | PASS |
| 学生登录 → 查看错题 → 学情分析 | PASS |
| **学生提交代码 → Judge0 编译执行 → 返回结果** | **PASS（真实执行）** |
| 用户登出 → Token 失效 → 重新登录 | PASS |
| 频率限制触发 | PASS |
| 错误密码账户锁定 | PASS |

---

## 8. 安全性验证

| 安全项 | 验证结果 |
|--------|----------|
| 无效 token 拒绝 | PASS |
| 缺失 token 拒绝 | PASS |
| 越权访问拒绝 (学生→管理员) | PASS |
| 越权访问拒绝 (教师→管理员) | PASS |
| 登录频率限制 (10/min) | PASS |
| 账户锁定机制 (5次错误) | PASS |
| 登出后 token 立即失效 | PASS |
| JWT 唯一性 (修复后) | PASS |

---

## 9. 结论

- **整体通过率**: **100.0% (60/60)**
- **判题模块**: **真实代码执行通过**（Judge0 3 实例集群）
- **核心业务流程**: 全部正常
- **认证与权限**: 安全机制完善
- **性能**: 表现优秀
- **代码质量**: 修复 5 个严重缺陷后稳定运行

### 已修复的关键问题
1. **BUG-2026-005**: JWT Token 重复生成
2. **BUG-2026-008**: Judge0 环境变量配置错误
3. **BUG-2026-009**: Judge0 Worker 进程模式错误
4. **BUG-2026-010**: JSON 序列化导致 Judge0 拒绝请求
5. **BUG-2026-011**: 多实例轮询导致 token 跨实例丢失

### 测试文件
- 测试脚本：[_full_e2e_v2.py](file:///c:/Users/zZZ/Desktop/exam-project/scripts/_full_e2e_v2.py)
- JSON 报告：[FINAL_TEST_REPORT.json](file:///c:/Users/zZZ/Desktop/exam-project/scripts/reports/FINAL_TEST_REPORT.json)
- Markdown 报告：[FINAL_COMPREHENSIVE_TEST_REPORT.md](file:///c:/Users/zZZ/Desktop/exam-project/scripts/reports/FINAL_COMPREHENSIVE_TEST_REPORT.md)

### 启动 Judge0 集群
```powershell
cd c:\Users\zZZ\Desktop\exam-project
docker compose -f docker-compose-judge0.yml up -d
```

### 9 服务完整运行
- 1× Spring Boot 后端
- 1× MySQL（业务库）
- 1× Redis（业务缓存）
- 3× Judge0 实例（每实例含 PostgreSQL + Redis + Worker）

---

**报告生成时间**: 2026-06-06 15:43
**测试工程师**: AI Assistant (Automated E2E Test)
**报告版本**: v2.0 FINAL (含真实判题执行)
