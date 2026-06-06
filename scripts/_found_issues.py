"""缺陷记录"""
issues = [
    {
        "id": "BUG-001",
        "title": "Invalid token 返回 500 而非 401",
        "severity": "HIGH",
        "module": "认证模块",
        "details": "GET /api/auth/me with token='invalid.token.xxxx' 返回 HTTP 500 with body '服务期内部错误'。正确应返回 401。",
        "repro": "curl -H 'Authorization: Bearer invalid.token.xxxx' http://localhost:18081/api/auth/me",
        "expected": "HTTP 401 + body 提示无效 token",
        "actual": "HTTP 500 + body '服务期内部错误'",
        "fix": "JWT 解析异常应在 GlobalExceptionHandler / SecurityFilterChain 中转换为 AuthenticationException → 401",
    },
    {
        "id": "BUG-002",
        "title": "exam_results 存在 20+ 孤儿记录（exam_id 引用已删除考试）",
        "severity": "HIGH",
        "module": "数据一致性",
        "details": "exam_results 中至少 20+ 条记录引用的 exam_id 在 exams 表中已删除（deleted=1）或不存在。FIX-03 已修复 API 容错（getByIdOrNull），但脏数据本身需要清理。",
        "repro": "SELECT er.id, er.exam_id FROM exam_results er LEFT JOIN exams e ON er.exam_id = e.id WHERE e.id IS NULL OR e.deleted = 1",
        "fix": "提供清理脚本：DELETE FROM exam_results WHERE exam_id NOT IN (SELECT id FROM exams WHERE deleted=0)",
    },
    {
        "id": "BUG-003",
        "title": "exam_students 存在 79 条孤儿记录（exam_id 或 student_id 引用已删除）",
        "severity": "HIGH",
        "module": "数据一致性",
        "details": "exam_students 中至少 79 条记录引用的 exam_id 或 student_id 已删除。",
        "repro": "SELECT es.id FROM exam_students es LEFT JOIN exams e ON es.exam_id = e.id LEFT JOIN users u ON es.student_id = u.id WHERE e.id IS NULL OR u.id IS NULL",
        "fix": "需要清理：DELETE FROM exam_students WHERE exam_id NOT IN (SELECT id FROM exams) OR student_id NOT IN (SELECT id FROM users)",
    },
    {
        "id": "BUG-004",
        "title": "登录限流触发频繁，影响正常用户登录",
        "severity": "MEDIUM",
        "module": "认证模块",
        "details": "5 次错误密码后即触发 IP 级限流（429），导致同一 IP 后续正确密码的登录也失败。",
        "repro": "见 _test_auth.py 中 6+ 次连续登录测试",
        "fix": "考虑：(1) 限流分账号+IP 二维度；(2) 失败计数不同时，限流策略需区分用户/匿名 IP；(3) 限流 TTL 是否过短",
    },
]
import json
print(json.dumps(issues, ensure_ascii=False, indent=2))
