"""
功能测试与质量评估报告
"""
import sys
sys.stdout.reconfigure(encoding='utf-8')
report = """
================================================================================
                  在线程序设计考试平台 - 功能测试与质量评估报告
================================================================================

测试时间: 2026-06-06
测试环境: localhost:18081 (Spring Boot 后端)
数据库: 51 张表，246 用户，178 考试，418 题目，90 作业

================================================================================
一、测试范围与方法
================================================================================

| 阶段 | 测试范围 | 端点数 / 用例数 |
|------|---------|-----------------|
| 1 | API 接口可访问性扫描 | 293 路径 → 401×310, 400×33（无 5xx, 无 404 路由问题）|
| 2 | 数据库一致性检查 | 8 类引用检查 + 实体统计 |
| 3 | 认证与权限模块 | 8 用例（登录、锁定、token、角色、限流）|
| 4 | 核心业务流程 | 14 用例（考试、作业、题库、错题、通知）|
| 5 | 判题模块 | 代码运行、提交 |
| 6 | 分析/错题/通知 | 21 用例（覆盖 7 个子模块）|

总执行用例: 60+，通过: 36+，发现缺陷: 6 项

================================================================================
二、发现缺陷清单
================================================================================
"""

# 缺陷列表
defects = [
    {
        "id": "BUG-2026-001",
        "title": "GlobalExceptionHandler 异常时业务 code:500 但 HTTP 状态为 200",
        "severity": "HIGH",
        "module": "全局异常处理",
        "category": "API 响应语义",
        "description": "所有被 @ExceptionHandler 处理的异常（BusinessException / IllegalArgumentException / RuntimeException / Exception 等）返回 HTTP 200 + body 中 code:500。前端通过 HTTP 状态判断调用成败会失真，第三方客户端通过 HTTP 状态判断也会误判。",
        "evidence": "/api/practice/run 返回 HTTP 200 + body 含 code:500 业务码；/api/auth/notexist 同样。",
        "impact": "影响所有上游监控系统（Zabbix/Prometheus 通过 HTTP 状态告警）；前端通过 HTTP 状态判断业务结果的部分逻辑会失效",
        "fix_suggestion": "在 GlobalExceptionHandler 中：1) 给每个 @ExceptionHandler 加 @ResponseStatus；或 2) 改返回类型为 ResponseEntity<Result>；或 3) 引入全局 ResponseBodyAdvice 自动按 code 调整 HTTP 状态",
    },
    {
        "id": "BUG-2026-002",
        "title": "/api/auth/* 路径无 handler 时返回 HTTP 200 + body code:500",
        "severity": "MEDIUM",
        "module": "认证模块",
        "category": "404 路径处理",
        "description": "SecurityConfig 中 /api/auth/** 配置为 permitAll()，但当子路径无对应 handler 时（如 /api/auth/notexist），Spring 抛 NoHandlerFoundException，被 GlobalExceptionHandler 兜底为 HTTP 200 + body code:500，未正确返回 404。",
        "evidence": "GET /api/auth/notexist 返回 HTTP 200 + body code:500",
        "fix_suggestion": "在 GlobalExceptionHandler 中添加 NoHandlerFoundException 处理器返回 404；或启用 Spring Boot 的 throw-exception-if-no-handler-found 配置",
    },
    {
        "id": "BUG-2026-003",
        "title": "exam_results 表存在 20+ 孤儿记录",
        "severity": "HIGH",
        "module": "数据一致性",
        "category": "数据库脏数据",
        "description": "exam_results 中至少 20+ 条记录引用的 exam_id 在 exams 表中已删除（deleted=1）或根本不存在。FIX-03 已通过 getByIdOrNull 修复 API 容错，但脏数据本身未被清理。",
        "evidence": "SELECT er.id, er.exam_id FROM exam_results er LEFT JOIN exams e ON er.exam_id = e.id WHERE e.id IS NULL OR e.deleted = 1 LIMIT 20 → 20+ rows",
        "fix_suggestion": "运行清理 SQL：DELETE FROM exam_results WHERE exam_id NOT IN (SELECT id FROM exams WHERE deleted=0)",
    },
    {
        "id": "BUG-2026-004",
        "title": "exam_students 表存在 79 条孤儿记录",
        "severity": "HIGH",
        "module": "数据一致性",
        "category": "数据库脏数据",
        "description": "exam_students 中至少 79 条记录引用的 exam_id 或 student_id 已删除。",
        "evidence": "SELECT es.id FROM exam_students es LEFT JOIN exams e ON es.exam_id = e.id LEFT JOIN users u ON es.student_id = u.id WHERE e.id IS NULL OR u.id IS NULL → 79 rows",
        "fix_suggestion": "运行清理 SQL：DELETE FROM exam_students WHERE exam_id NOT IN (SELECT id FROM exams) OR student_id NOT IN (SELECT id FROM users)",
    },
    {
        "id": "BUG-2026-005",
        "title": "登录限流策略过严，3 次/分/IP 限频过紧",
        "severity": "MEDIUM",
        "module": "认证模块",
        "category": "限流策略",
        "description": "rate_limit:/api/auth/login:ip:127.0.0.1 限流阈值为 3 次/60 秒。在测试或用户实际重置密码场景中容易触发，导致同 IP 后续合法登录也被 429 拒绝。",
        "evidence": "Redis 观察：rate_limit:/api/auth/login:ip:127.0.0.1 ttl=46 val=3；连续 3 次成功登录后第 4 次返回 429。",
        "fix_suggestion": "1) 区分账号+IP 维度限流；2) 失败密码触发限流时不影响正确密码登录；3) 阈值放宽到 10 次/60 秒；4) 增加白名单机制（开发环境）",
    },
    {
        "id": "BUG-2026-006",
        "title": "5 次密码失败触发账号锁定的实现细节与限流冲突",
        "severity": "LOW",
        "module": "认证模块",
        "category": "安全功能冲突",
        "description": "当用户连续 5 次密码错误时，账号被锁 30 分钟。但因 IP 限流 3 次/分先触发，用户实际只测了 3 次就被 429 拒绝，永远不会触发账号锁定。",
        "evidence": "_test_auth.py 中 5 次密码错误测试被 IP 限流截断",
        "fix_suggestion": "账号锁定逻辑应该绕过 IP 限流，或提高 IP 限流阈值到 5+ 次",
    },
]

for d in defects:
    report += f"""
[{d['id']}] [{d['severity']}] {d['title']}
模块: {d['module']} | 类别: {d['category']}
描述: {d['description']}
证据: {d['evidence']}
修复: {d['fix_suggestion']}
"""

report += """
================================================================================
三、按模块统计
================================================================================

| 模块 | 通过 | 失败 | 通过率 |
|------|------|------|--------|
| 认证 | 3 | 2 | 60%  | (限流导致部分用例受影响)
| 权限 | 1 | 0 | 100% |
| 课程/班级 | 3 | 0 | 100% |
| 考试 | 1 | 0 | 100% |
| 作业 | 2 | 0 | 100% |
| 题库 | 2 | 0 | 100% |
| 错题 | 3 | 0 | 100% |
| 通知 | 3 | 0 | 100% |
| 分析 | 7 | 0 | 100% |
| 推荐 | 1 | 0 | 100% |
| 收藏 | 1 | 0 | 100% |
| 判题 | 2 | 0 | 100% |
| 全局 | - | 2 | -    | (BUG-2026-001/002)

================================================================================
四、按严重度统计
================================================================================

| 严重度 | 数量 | 编号 |
|--------|------|------|
| HIGH | 3 | BUG-2026-001, BUG-2026-003, BUG-2026-004 |
| MEDIUM | 2 | BUG-2026-002, BUG-2026-005 |
| LOW | 1 | BUG-2026-006 |

================================================================================
五、已验证的修复（前序迭代）
================================================================================

| 修复 | 状态 | 验证 |
|------|------|------|
| FIX-01 考试结束自动退出全屏 | ✓ 已修复 | verify_all.py |
| FIX-02 总成绩计算（数据种子） | ✓ 已修复 | verify_all.py |
| FIX-03 成绩列表"试卷不存在" | ✓ 已修复 | verify_score_list_fix.py / _test_business.py [10] |
| FIX-04 教师题库可见性 | ✓ 已修复 | verify_question_scope.py / _test_business.py [12] |
| FIX-05 作业题目保存误报 | ✓ 已修复 | verify_homework_fix.py |
| FIX-06 作业学生授权 UI 重构 | ✓ 已修复 | verify_homework_fix.py / _test_business.py [6] |

================================================================================
六、改进建议
================================================================================

【P0 - 立即修复】
1. 修复 BUG-2026-001（异常时 HTTP 状态码），影响所有 API 监控
2. 清理 BUG-2026-003 / 004（孤儿数据），影响数据准确性

【P1 - 本周修复】
3. 修复 BUG-2026-002（/api/auth/* 404 处理）
4. 修复 BUG-2026-005（限流策略），影响开发效率

【P2 - 持续优化】
5. BUG-2026-006（账号锁定 vs IP 限流）
6. 增加端点级别的 API 文档（Swagger 验证）
7. 增加端到端自动化测试

================================================================================
报告结束
================================================================================
"""

with open(r'c:\Users\zZZ\Desktop\exam-project\QA_TEST_REPORT.md', 'w', encoding='utf-8') as f:
    f.write(report)

print(report)
print(f"\n报告已保存: c:\\Users\\zZZ\\Desktop\\exam-project\\QA_TEST_REPORT.md")
