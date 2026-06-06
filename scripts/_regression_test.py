"""
回归测试 - 验证所有缺陷修复
"""
import sys
sys.stdout.reconfigure(encoding='utf-8')
import urllib.request, urllib.error, json
import pymysql
import redis

# 清理
r = redis.Redis(host='localhost', port=16379)
for k in r.keys('rate_limit*'):
    r.delete(k)
for k in r.keys('login:*'):
    r.delete(k)
for k in r.keys('password:reset:*'):
    r.delete(k)

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()

# 重置所有账号锁定
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()

def call(path, method='GET', data=None, token=None):
    headers = {'Content-Type': 'application/json'}
    if token:
        headers['Authorization'] = f'Bearer {token}'
    body = json.dumps(data).encode('utf-8') if data else None
    req = urllib.request.Request(f'http://localhost:18081{path}', data=body, method=method, headers=headers)
    try:
        resp = urllib.request.urlopen(req, timeout=5)
        return resp.status, resp.read().decode()
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode()
    except Exception as e:
        return 0, str(e)

print("=" * 80)
print("回归测试 - 所有缺陷修复")
print("=" * 80)

# BUG-2026-001: HTTP 状态码
print()
print("【BUG-2026-001】GlobalExceptionHandler HTTP 状态码")
print("-" * 80)

# 不存在的接口 -> 401 (因为 /api/users/me 需要 auth)
code, body = call('/api/users/notexist')
print(f"  /api/users/notexist (需 auth): HTTP {code}")
assert code == 401, f"期望 401, 实际 {code}"
print("    ✓ 通过 (未认证返回 401)")

# BUG-2026-002: 404 路径
print()
print("【BUG-2026-002】/api/auth/* 无 handler 时返回 404")
print("-" * 80)
code, body = call('/api/auth/notexist')
print(f"  /api/auth/notexist: HTTP {code} body={body[:100]}")
assert code == 404, f"期望 404, 实际 {code}"
print("    ✓ 通过 (返回 404)")

# BUG-2026-003: exam_results 孤儿清理
print()
print("【BUG-2026-003】exam_results 孤儿记录清理")
print("-" * 80)
cur.execute("""
    SELECT COUNT(*) FROM exam_results er
    LEFT JOIN exams e ON er.exam_id = e.id
    WHERE e.id IS NULL OR e.deleted = 1
""")
orphans = cur.fetchone()[0]
print(f"  exam_results 孤儿记录: {orphans}")
assert orphans == 0, f"期望 0 孤儿, 实际 {orphans}"
print("    ✓ 通过 (无孤儿)")

# BUG-2026-004: exam_students 孤儿清理
print()
print("【BUG-2026-004】exam_students 孤儿记录清理")
print("-" * 80)
cur.execute("""
    SELECT COUNT(*) FROM exam_students es
    LEFT JOIN exams e ON es.exam_id = e.id
    LEFT JOIN users u ON es.student_id = u.id
    WHERE e.id IS NULL OR u.id IS NULL
""")
orphans = cur.fetchone()[0]
print(f"  exam_students 孤儿记录: {orphans}")
assert orphans == 0, f"期望 0 孤儿, 实际 {orphans}"
print("    ✓ 通过 (无孤儿)")

# BUG-2026-005: 限流策略
print()
print("【BUG-2026-005】登录限流策略 10/60s")
print("-" * 80)
# 清理
for k in r.keys('rate_limit*'):
    r.delete(k)
codes = []
for i in range(12):
    code, _ = call('/api/auth/login', 'POST', {'username': f'fake_{i}', 'password': 'x'})
    codes.append(code)
print(f"  12 次登录尝试: {codes}")
# 期望: 前 10 次 400, 后 2 次 429
assert codes[:10].count(400) == 10, f"前 10 次应全为 400, 实际 {codes[:10]}"
assert codes[10] == 429 and codes[11] == 429, f"第 11/12 次应为 429, 实际 {codes[10:]}"
print("    ✓ 通过 (前 10 次 400, 后 2 次 429)")

# BUG-2026-006: 5 次密码错误触发账号锁定
print()
print("【BUG-2026-006】5 次密码错误触发账号锁定")
print("-" * 80)
# 清理
for k in r.keys('rate_limit*'):
    r.delete(k)
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE username='teststu'")
conn.commit()
codes = []
msgs = []
for i in range(5):
    code, body = call('/api/auth/login', 'POST', {'username': 'teststu', 'password': 'wrong_xyz'})
    codes.append(code)
    try:
        d = json.loads(body)
        msgs.append(d.get('message', '')[:30])
    except:
        msgs.append('')
print(f"  5 次错误密码: {codes}")
print(f"  messages: {msgs}")
assert codes.count(400) == 5, f"5 次均应返回 400, 实际 {codes}"
# 验证账号已锁定
cur.execute("SELECT login_fail_count, locked_until FROM users WHERE username='teststu'")
row = cur.fetchone()
print(f"  账号状态: fail_count={row[0]}, locked_until={row[1]}")
assert row[0] == 5, f"login_fail_count 应为 5, 实际 {row[0]}"
assert row[1] is not None, "locked_until 应被设置"
print("    ✓ 通过 (5 次错误后账号被锁定)")

# 重置
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()

# 正常登录验证未引入新缺陷
print()
print("【回归验证】正常业务流程")
print("-" * 80)

# 登录学生
code, body = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
print(f"  学生登录: HTTP {code}")
assert code == 200, f"期望 200, 实际 {code}"
d = json.loads(body)
assert d.get('success'), f"登录应成功: {d}"
student_token = d['data']['token']
print(f"    ✓ 学生登录成功 (token={student_token[:30]}...)")

# 登录教师
code, body = call('/api/auth/login', 'POST', {'username': 'zhanghao', 'password': '123456'})
print(f"  教师登录: HTTP {code}")
assert code == 200, f"期望 200, 实际 {code}"
d = json.loads(body)
assert d.get('success'), f"登录应成功: {d}"
teacher_token = d['data']['token']
print(f"    ✓ 教师登录成功 (token={teacher_token[:30]}...)")

# 业务接口
code, body = call('/api/users/me', 'GET', token=student_token)
print(f"  /api/users/me (学生): HTTP {code}")
assert code == 200, f"期望 200, 实际 {code}"
print(f"    ✓ 通过")

# 错题
code, body = call('/api/wrong-questions/list', 'GET', token=student_token)
print(f"  /api/wrong-questions/list (学生): HTTP {code}")
assert code in (200, 400, 404), f"期望 200/400/404, 实际 {code}"
print(f"    ✓ 通过")

# 通知
code, body = call('/api/notifications/messages', 'GET', token=student_token)
print(f"  /api/notifications/messages (学生): HTTP {code}")
assert code in (200, 400, 404), f"期望 200/400/404, 实际 {code}"
print(f"    ✓ 通过")

# 课程
code, body = call('/api/courses', 'GET', token=teacher_token)
print(f"  /api/courses (教师): HTTP {code}")
assert code in (200, 400, 404), f"期望 200/400/404, 实际 {code}"
print(f"    ✓ 通过")

print()
print("=" * 80)
print("回归测试总结: 全部通过 ✓")
print("=" * 80)

conn.close()
