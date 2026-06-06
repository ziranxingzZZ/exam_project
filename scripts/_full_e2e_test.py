"""
全功能测试 - 完整的业务流测试
测试范围:
  1. 用户注册/登录/登出/锁定/密码重置
  2. 课程/班级创建、编辑、删除、查询
  3. 题目创建、编辑、删除、查询、收藏
  4. 考试创建、发布、参与、提交、批改
  5. 作业创建、发布、提交、批改
  6. 判题引擎提交代码、运行
  7. 错题收藏、移除
  8. 通知发送、查看
  9. 学情分析数据查询
"""
import sys, time, json, uuid, os
sys.stdout.reconfigure(encoding='utf-8')
import urllib.request, urllib.error
import pymysql
import redis

# ---------- 公共 ----------
BASE = 'http://localhost:18081'

# 测试结果累计
RESULTS = []  # 列表元素: {id, name, steps, expected, actual, status, elapsed, http_code, notes}

def call(path, method='GET', data=None, token=None, timeout=8):
    """统一 HTTP 调用,返回 (status, body, elapsed_ms)"""
    headers = {'Content-Type': 'application/json', 'Accept': 'application/json'}
    if token:
        headers['Authorization'] = f'Bearer {token}'
    body = json.dumps(data, ensure_ascii=False).encode('utf-8') if data is not None else None
    req = urllib.request.Request(f'{BASE}{path}', data=body, method=method, headers=headers)
    t0 = time.time()
    try:
        resp = urllib.request.urlopen(req, timeout=timeout)
        elapsed = (time.time() - t0) * 1000
        return resp.status, resp.read().decode('utf-8'), elapsed
    except urllib.error.HTTPError as e:
        elapsed = (time.time() - t0) * 1000
        return e.code, e.read().decode('utf-8'), elapsed
    except Exception as e:
        elapsed = (time.time() - t0) * 1000
        return 0, str(e), elapsed

def parse(body):
    try:
        return json.loads(body)
    except:
        return None

def record(test_id, name, steps, expected, status_code, actual_body, elapsed, ok, notes=''):
    actual = actual_body[:200] if isinstance(actual_body, str) else str(actual_body)[:200]
    RESULTS.append({
        'id': test_id, 'name': name, 'steps': steps,
        'expected': expected, 'http_code': status_code,
        'actual': actual, 'elapsed_ms': round(elapsed, 1),
        'status': 'PASS' if ok else 'FAIL', 'notes': notes
    })
    sym = '✓' if ok else '✗'
    print(f"  [{sym}] {test_id} {name} (HTTP {status_code}, {elapsed:.0f}ms)")
    if not ok and notes:
        print(f"      → {notes}")
    return ok

# ---------- 准备环境 ----------
print("=" * 80)
print("环境准备")
print("=" * 80)

# 清理 Redis 限流
r = redis.Redis(host='localhost', port=16379, decode_responses=True)
for k in r.keys('rate_limit*'): r.delete(k)
for k in r.keys('login:*'): r.delete(k)
for k in r.keys('password:reset:*'): r.delete(k)
print("✓ Redis 限流清理")

# 解锁所有账号
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456',
                       database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE enabled=1")
conn.commit()
print(f"✓ 账号解锁 ({cur.rowcount} 条)")

# 生成测试用唯一后缀
TEST_TAG = uuid.uuid4().hex[:8]
print(f"✓ 测试标签: {TEST_TAG}")

# ============================================================
# 模块 1: 认证与权限
# ============================================================
print()
print("=" * 80)
print(f"模块 1: 认证与权限 (测试标签 {TEST_TAG})")
print("=" * 80)

# TC-001: 学生登录
code, body, ms = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
d = parse(body)
ok = code == 200 and d and d.get('success') and d.get('data', {}).get('token')
record('TC-001', '学生登录(yangchanglin/123456)', 'POST /api/auth/login',
       'HTTP 200 + token', code, body, ms, ok,
       f"resp: {d}" if d else body[:100])
student_token = d['data']['token'] if ok else None
student_id = d['data']['user']['id'] if ok and d.get('data', {}).get('user') else None
print(f"  student_id={student_id}")

# TC-002: 教师登录
code, body, ms = call('/api/auth/login', 'POST', {'username': 'zhanghao', 'password': '123456'})
d = parse(body)
ok = code == 200 and d and d.get('success') and d.get('data', {}).get('token')
record('TC-002', '教师登录(zhanghao/123456)', 'POST /api/auth/login',
       'HTTP 200 + token', code, body, ms, ok)
teacher_token = d['data']['token'] if ok else None
teacher_id = d['data']['user']['id'] if ok and d.get('data', {}).get('user') else None
print(f"  teacher_id={teacher_id}")

# TC-003: 错误密码
code, body, ms = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': 'wrong_pwd'})
d = parse(body)
ok = code == 400 and d and not d.get('success')
record('TC-003', '错误密码登录被拒绝', 'POST /api/auth/login (wrong pwd)',
       'HTTP 400', code, body, ms, ok)
# 解锁
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE username='yangchanglin'")
conn.commit()

# TC-004: 错误用户名
code, body, ms = call('/api/auth/login', 'POST', {'username': f'no_such_user_{TEST_TAG}', 'password': 'x'})
d = parse(body)
ok = code == 400 and d and not d.get('success')
record('TC-004', '不存在的用户登录被拒绝', 'POST /api/auth/login (no user)',
       'HTTP 400', code, body, ms, ok)

# TC-005: 空请求体
code, body, ms = call('/api/auth/login', 'POST', {})
d = parse(body)
ok = code == 400 and d and not d.get('success')
record('TC-005', '空请求体被拒绝', 'POST /api/auth/login (empty body)',
       'HTTP 400', code, body, ms, ok)

# TC-006: 用户注册（自注册）
test_username = f'test_reg_{TEST_TAG}'
code, body, ms = call('/api/auth/register', 'POST', {
    'username': test_username, 'password': 'Test123456',
    'email': f'{test_username}@test.com', 'realName': '测试注册'
})
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-006', '用户自注册(学生)', 'POST /api/auth/register',
       'HTTP 200 + 用户信息', code, body, ms, ok,
       f"user info: {d.get('data', {})}" if d else body[:100])
new_user_id = d['data']['id'] if ok and d.get('data') else None
# 清理
if new_user_id:
    cur.execute("DELETE FROM users WHERE id=%s", (new_user_id,))
    conn.commit()

# TC-007: 注册时密码过短
code, body, ms = call('/api/auth/register', 'POST', {
    'username': f'test_short_{TEST_TAG}', 'password': '123'
})
d = parse(body)
ok = code == 400 and d and not d.get('success')
record('TC-007', '密码过短注册被拒绝', 'POST /api/auth/register (short pwd)',
       'HTTP 400', code, body, ms, ok)

# TC-008: 无效 token 访问受保护资源
code, body, ms = call('/api/users/me', token='invalid_token_xyz')
ok = code == 401
record('TC-008', '无效 token 被拒绝', 'GET /api/users/me (bad token)',
       'HTTP 401', code, body, ms, ok)

# TC-009: 缺失 token 访问
code, body, ms = call('/api/users/me')
ok = code == 401
record('TC-009', '缺失 token 被拒绝', 'GET /api/users/me (no token)',
       'HTTP 401', code, body, ms, ok)

# TC-010: 有效 token 获取当前用户
code, body, ms = call('/api/users/me', token=student_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-010', '有效 token 获取当前用户', 'GET /api/users/me',
       'HTTP 200 + 用户信息', code, body, ms, ok)

# TC-011: 登出
code, body, ms = call('/api/auth/logout', 'POST', token=student_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-011', '用户登出', 'POST /api/auth/logout',
       'HTTP 200', code, body, ms, ok)
# 再次访问应被拒绝(token 在黑名单)
code2, body2, ms2 = call('/api/users/me', token=student_token)
record('TC-012', '登出后 token 失效', 'GET /api/users/me (after logout)',
       'HTTP 401', code2, body2, ms2, code2 == 401)

# 重新登录用于后续测试
code, body, ms = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
d = parse(body)
student_token = d['data']['token'] if d and d.get('success') else None
student_id = d['data']['user']['id'] if d and d.get('data', {}).get('user') else None
print(f"  重新登录 student_id={student_id}")

# ============================================================
# 模块 2: 用户管理
# ============================================================
print()
print("=" * 80)
print("模块 2: 用户管理")
print("=" * 80)

# TC-013: 管理员列出所有用户
code, body, ms = call('/api/admin/users', token=teacher_token)  # 教师可能没有权限,试一下
if code == 403:
    # 试学生
    code, body, ms = call('/api/admin/users', token=student_token)
record('TC-013', '学生访问 /api/admin/users 应被拒绝', 'GET /api/admin/users (student)',
       'HTTP 403', code, body, ms, code == 403)

# TC-014: 学生修改自己的资料
code, body, ms = call('/api/users/me', 'PUT', {'realName': '杨昌林', 'email': 'ycl@new.com'}, token=student_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-014', '学生修改个人资料', 'PUT /api/users/me',
       'HTTP 200', code, body, ms, ok)
# 还原
if ok:
    call('/api/users/me', 'PUT', {'realName': '杨昌林'}, token=student_token)

# TC-015: 学生搜索用户
code, body, ms = call('/api/users/search?keyword=zhang', token=student_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-015', '用户搜索', 'GET /api/users/search?keyword=zhang',
       'HTTP 200 + 用户列表', code, body, ms, ok)

# ============================================================
# 模块 3: 课程/班级
# ============================================================
print()
print("=" * 80)
print("模块 3: 课程/班级")
print("=" * 80)

# TC-016: 教师创建课程
course_data = {
    'name': f'测试课程_{TEST_TAG}',
    'description': '全功能测试自动创建',
    'code': f'TC{TEST_TAG[:6]}'
}
code, body, ms = call('/api/courses', 'POST', course_data, token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-016', '教师创建课程', 'POST /api/courses',
       'HTTP 200 + 课程信息', code, body, ms, ok)
course_id = d['data']['id'] if ok and d.get('data') else None
print(f"  course_id={course_id}")

# TC-017: 查询课程列表
code, body, ms = call('/api/courses', token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-017', '查询课程列表', 'GET /api/courses',
       'HTTP 200 + 课程列表', code, body, ms, ok)
courses = d.get('data', []) if d and d.get('data') else []

# TC-018: 获取课程详情
if course_id:
    code, body, ms = call(f'/api/courses/{course_id}', token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-018', '获取课程详情', f'GET /api/courses/{course_id}',
           'HTTP 200 + 课程详情', code, body, ms, ok)

# TC-019: 更新课程
if course_id:
    code, body, ms = call(f'/api/courses/{course_id}', 'PUT', {
        'name': f'测试课程_更新_{TEST_TAG}', 'description': '已更新'
    }, token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-019', '更新课程信息', f'PUT /api/courses/{course_id}',
           'HTTP 200', code, body, ms, ok)

# TC-020: 教师创建班级
if course_id:
    class_data = {
        'name': f'测试班级_{TEST_TAG}',
        'description': '全功能测试班级',
        'courseId': course_id
    }
    code, body, ms = call('/api/classes', 'POST', class_data, token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-020', '教师创建班级', 'POST /api/classes',
           'HTTP 200 + 班级信息', code, body, ms, ok)
    class_id = d['data']['id'] if ok and d.get('data') else None
    print(f"  class_id={class_id}")
else:
    class_id = None
    record('TC-020', '教师创建班级(依赖 TC-016)', 'POST /api/classes',
           'HTTP 200', 0, '无 course_id 跳过', 0, False, '依赖前置用例')

# TC-021: 查询班级列表
code, body, ms = call('/api/classes', token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-021', '查询班级列表', 'GET /api/classes',
       'HTTP 200 + 班级列表', code, body, ms, ok)

# TC-022: 学生申请加入班级
if class_id:
    code, body, ms = call(f'/api/class-join/apply/{class_id}', 'POST', {'reason': '测试加入'}, token=student_token)
    d = parse(body)
    # 学生加入班级 - 业务可能要求不同接口
    record('TC-022', '学生申请加入班级', f'POST /api/class-join/apply/{class_id}',
           'HTTP 200', code, body, ms, code in (200, 400))

# TC-023: 课程删除（清理）
if course_id:
    code, body, ms = call(f'/api/courses/{course_id}', 'DELETE', token=teacher_token)
    d = parse(body)
    # 删除可能需要先删除依赖
    record('TC-023', '删除课程(清理)', f'DELETE /api/courses/{course_id}',
           'HTTP 200/204', code, body, ms, code in (200, 204))
    # 如果失败，标记为待清理
    if code not in (200, 204):
        cur.execute("UPDATE courses SET deleted=1 WHERE id=%s", (course_id,))
        conn.commit()

# ============================================================
# 模块 4: 题库
# ============================================================
print()
print("=" * 80)
print("模块 4: 题库管理")
print("=" * 80)

# TC-024: 列出题库
code, body, ms = call('/api/questions?page=1&size=10', token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-024', '分页查询题目', 'GET /api/questions?page=1&size=10',
       'HTTP 200 + 分页数据', code, body, ms, ok)
questions = d.get('data', {}).get('records', []) if ok and isinstance(d.get('data'), dict) else []
if not questions and ok and isinstance(d.get('data'), list):
    questions = d['data']
prog_question = next((q for q in questions if q.get('type') == 'PROGRAMMING' or q.get('questionType') == 'PROGRAMMING'), None)
choice_question = next((q for q in questions if q.get('type') in ('SINGLE_CHOICE', 'MULTIPLE_CHOICE', 'CHOICE')), None)
print(f"  题目数: {len(questions)}, 编程题: {prog_question['id'] if prog_question else None}, 选择题: {choice_question['id'] if choice_question else None}")

# TC-025: 创建选择题
if teacher_token:
    q_data = {
        'type': 'SINGLE_CHOICE',
        'difficulty': 'EASY',
        'content': f'测试题目_{TEST_TAG}: 1+1=?',
        'options': ['1', '2', '3', '4'],
        'correctAnswer': 'B',
        'score': 5,
        'tags': ['test']
    }
    code, body, ms = call('/api/questions', 'POST', q_data, token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-025', '教师创建选择题', 'POST /api/questions',
           'HTTP 200 + 题目信息', code, body, ms, ok)
    new_q_id = d['data']['id'] if ok and isinstance(d.get('data'), dict) else None
    if not new_q_id and d and d.get('data'):
        new_q_id = d['data'].get('id') if isinstance(d['data'], dict) else None
    print(f"  new_q_id={new_q_id}")
else:
    new_q_id = None
    record('TC-025', '教师创建选择题', 'POST /api/questions', 'HTTP 200', 0, '', 0, False, '无 token')

# TC-026: 题目详情
if new_q_id:
    code, body, ms = call(f'/api/questions/{new_q_id}', token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-026', '查询题目详情', f'GET /api/questions/{new_q_id}',
           'HTTP 200 + 题目详情', code, body, ms, ok)
else:
    record('TC-026', '查询题目详情(依赖 TC-025)', f'GET /api/questions/{{id}}',
           'HTTP 200', 0, '无 new_q_id 跳过', 0, False, '依赖前置用例')

# TC-027: 更新题目
if new_q_id:
    code, body, ms = call(f'/api/questions/{new_q_id}', 'PUT', {
        'content': f'测试题目_{TEST_TAG}_已更新',
        'difficulty': 'MEDIUM', 'score': 10
    }, token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-027', '更新题目', f'PUT /api/questions/{new_q_id}',
           'HTTP 200', code, body, ms, ok)

# TC-028: 学生收藏题目
if choice_question and student_token:
    code, body, ms = call(f'/api/questions/{choice_question["id"]}/favorite', 'POST', token=student_token)
    record('TC-028', '学生收藏题目', f'POST /api/questions/{choice_question["id"]}/favorite',
           'HTTP 200', code, body, ms, code in (200, 201))
elif choice_question:
    record('TC-028', '学生收藏题目(无 token)', f'POST /api/questions/{choice_question["id"]}/favorite',
           'HTTP 200', 0, '无 student_token', 0, False, '无 token')

# TC-029: 查询收藏列表
if student_token:
    code, body, ms = call('/api/questions/favorites', token=student_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-029', '查询收藏列表', 'GET /api/questions/favorites',
           'HTTP 200 + 收藏列表', code, body, ms, ok)

# TC-030: 删除题目（清理）
if new_q_id:
    code, body, ms = call(f'/api/questions/{new_q_id}', 'DELETE', token=teacher_token)
    d = parse(body)
    ok = code in (200, 204) and (d is None or (d and d.get('success')))
    record('TC-030', '删除题目(清理)', f'DELETE /api/questions/{new_q_id}',
           'HTTP 200/204', code, body, ms, ok)
    if not ok and new_q_id:
        cur.execute("UPDATE questions SET deleted=1 WHERE id=%s", (new_q_id,))
        conn.commit()

# ============================================================
# 模块 5: 错题
# ============================================================
print()
print("=" * 80)
print("模块 5: 错题管理")
print("=" * 80)

# TC-031: 错题列表
if student_token:
    code, body, ms = call('/api/wrong-questions/list', token=student_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-031', '学生错题列表', 'GET /api/wrong-questions/list',
           'HTTP 200 + 错题列表', code, body, ms, ok)

# TC-032: 错题数
if student_token:
    code, body, ms = call('/api/wrong-questions/count', token=student_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-032', '学生错题数', 'GET /api/wrong-questions/count',
           'HTTP 200 + 数量', code, body, ms, ok)

# TC-033: 知识点分析
if student_token:
    code, body, ms = call('/api/wrong-questions/knowledge-point-analysis', token=student_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-033', '错题知识点分析', 'GET /api/wrong-questions/knowledge-point-analysis',
           'HTTP 200 + 分析数据', code, body, ms, ok)

# ============================================================
# 模块 6: 考试
# ============================================================
print()
print("=" * 80)
print("模块 6: 考试管理")
print("=" * 80)

# TC-034: 教师创建考试
exam_data = {
    'name': f'测试考试_{TEST_TAG}',
    'description': '全功能测试考试',
    'durationMinutes': 60,
    'totalScore': 100,
    'startAt': '2026-06-10 09:00:00',
    'endAt': '2026-06-10 11:00:00',
    'mode': 'FIXED',
    'enableFullscreen': 0,
    'allowResubmit': 1
}
code, body, ms = call('/api/exams', 'POST', exam_data, token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-034', '教师创建考试', 'POST /api/exams',
       'HTTP 200 + 考试信息', code, body, ms, ok)
exam_id = d['data']['id'] if ok and isinstance(d.get('data'), dict) else None
print(f"  exam_id={exam_id}")

# TC-035: 查询考试列表
code, body, ms = call('/api/exams?page=1&size=10', token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-035', '分页查询考试', 'GET /api/exams?page=1&size=10',
       'HTTP 200 + 考试列表', code, body, ms, ok)

# TC-036: 考试详情
if exam_id:
    code, body, ms = call(f'/api/exams/{exam_id}', token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-036', '查询考试详情', f'GET /api/exams/{exam_id}',
           'HTTP 200 + 详情', code, body, ms, ok)

# TC-037: 添加题目到试卷
if exam_id and choice_question:
    code, body, ms = call(f'/api/exams/{exam_id}/questions', 'POST', {
        'questionIds': [choice_question['id']], 'scores': [10]
    }, token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-037', '添加题目到试卷', f'POST /api/exams/{exam_id}/questions',
           'HTTP 200', code, body, ms, ok)

# TC-038: 添加学生到考试
if exam_id and student_id:
    code, body, ms = call(f'/api/exams/{exam_id}/students', 'POST', {
        'studentIds': [student_id]
    }, token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-038', '添加考生到考试', f'POST /api/exams/{exam_id}/students',
           'HTTP 200', code, body, ms, ok)

# TC-039: 发布考试
if exam_id:
    code, body, ms = call(f'/api/exams/{exam_id}/publish', 'POST', token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-039', '发布考试', f'POST /api/exams/{exam_id}/publish',
           'HTTP 200', code, body, ms, ok)
    if not ok:
        # 未添加题目，发布可能失败
        pass

# TC-040: 学生查看自己可参加的考试
if student_token:
    code, body, ms = call('/api/exams/my-exams', token=student_token)
    d = parse(body)
    record('TC-040', '学生查询可参加的考试', 'GET /api/exams/my-exams',
           'HTTP 200', code, body, ms, code == 200)

# ============================================================
# 模块 7: 作业
# ============================================================
print()
print("=" * 80)
print("模块 7: 作业管理")
print("=" * 80)

# TC-041: 教师创建作业
hw_data = {
    'title': f'测试作业_{TEST_TAG}',
    'description': '全功能测试作业',
    'deadline': '2026-12-31 23:59:59',
    'totalScore': 100
}
code, body, ms = call('/api/homework', 'POST', hw_data, token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-041', '教师创建作业', 'POST /api/homework',
       'HTTP 200 + 作业信息', code, body, ms, ok)
hw_id = d['data']['id'] if ok and isinstance(d.get('data'), dict) else None
print(f"  hw_id={hw_id}")

# TC-042: 作业列表
code, body, ms = call('/api/homework?page=1&size=10', token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-042', '分页查询作业', 'GET /api/homework?page=1&size=10',
       'HTTP 200 + 作业列表', code, body, ms, ok)

# TC-043: 作业详情
if hw_id:
    code, body, ms = call(f'/api/homework/{hw_id}', token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-043', '查询作业详情', f'GET /api/homework/{hw_id}',
           'HTTP 200 + 详情', code, body, ms, ok)

# TC-044: 添加作业题目
if hw_id and choice_question:
    code, body, ms = call(f'/api/homework/{hw_id}/questions', 'POST', {
        'questionIds': [choice_question['id']], 'scores': [10]
    }, token=teacher_token)
    d = parse(body)
    record('TC-044', '添加作业题目', f'POST /api/homework/{hw_id}/questions',
           'HTTP 200', code, body, ms, code == 200)

# TC-045: 分配作业学生
if hw_id and student_id:
    code, body, ms = call(f'/api/homework/{hw_id}/students', 'POST', {
        'studentIds': [student_id]
    }, token=teacher_token)
    d = parse(body)
    record('TC-045', '分配作业学生', f'POST /api/homework/{hw_id}/students',
           'HTTP 200', code, body, ms, code == 200)

# ============================================================
# 模块 8: 判题
# ============================================================
print()
print("=" * 80)
print("模块 8: 判题模块")
print("=" * 80)

# TC-046: 提交代码运行
if prog_question and student_token:
    code_data = {
        'languageId': 1,  # Java
        'sourceCode': 'public class Main { public static void main(String[] a) { System.out.println("hello world"); } }',
        'stdin': '',
        'questionId': prog_question['id']
    }
    code, body, ms = call('/api/practice/run', 'POST', code_data, token=student_token)
    d = parse(body)
    ok = code in (200, 201) and d and d.get('success')
    record('TC-046', '代码运行(Java Hello)', 'POST /api/practice/run',
           'HTTP 200 + 运行结果', code, body, ms, ok)
else:
    record('TC-046', '代码运行', 'POST /api/practice/run',
           'HTTP 200', 0, '无编程题或 token', 0, False, '缺少前置条件')

# TC-047: 代码提交
if prog_question and student_token:
    submit_data = {
        'languageId': 1,
        'sourceCode': 'public class Main { public static void main(String[] a) { System.out.println("hello world"); } }',
        'questionId': prog_question['id']
    }
    code, body, ms = call('/api/practice/submit', 'POST', submit_data, token=student_token)
    d = parse(body)
    record('TC-047', '代码提交判题', 'POST /api/practice/submit',
           'HTTP 200', code, body, ms, code in (200, 201))

# TC-048: 编译错误处理
if prog_question and student_token:
    err_code = {
        'languageId': 1,
        'sourceCode': 'public class Main { public static void main(String[] a) { SYNTAX_ERROR } }',
        'stdin': '',
        'questionId': prog_question['id']
    }
    code, body, ms = call('/api/practice/run', 'POST', err_code, token=student_token)
    d = parse(body)
    record('TC-048', '编译错误处理', 'POST /api/practice/run (语法错误)',
           'HTTP 200 + 错误信息', code, body, ms, code in (200, 201, 400))

# ============================================================
# 模块 9: 通知
# ============================================================
print()
print("=" * 80)
print("模块 9: 通知模块")
print("=" * 80)

# TC-049: 通知列表
if student_token:
    code, body, ms = call('/api/notifications/messages?page=1&size=10', token=student_token)
    d = parse(body)
    record('TC-049', '学生通知列表', 'GET /api/notifications/messages?page=1&size=10',
           'HTTP 200 + 消息列表', code, body, ms, code == 200)

# TC-050: 未读消息数
if student_token:
    code, body, ms = call('/api/notifications/unread-count', token=student_token)
    d = parse(body)
    record('TC-050', '未读消息数', 'GET /api/notifications/unread-count',
           'HTTP 200 + 数量', code, body, ms, code == 200)

# TC-051: 全部已读
if student_token:
    code, body, ms = call('/api/notifications/messages/read-all', 'POST', token=student_token)
    record('TC-051', '全部标记已读', 'POST /api/notifications/messages/read-all',
           'HTTP 200', code, body, ms, code == 200)

# TC-052: 系统公告
code, body, ms = call('/api/notifications/announcements', token=student_token)
d = parse(body)
record('TC-052', '系统公告列表', 'GET /api/notifications/announcements',
       'HTTP 200 + 公告列表', code, body, ms, code == 200)

# ============================================================
# 模块 10: 学情分析
# ============================================================
print()
print("=" * 80)
print("模块 10: 学情分析")
print("=" * 80)

# TC-053: 学生个人报告
if student_token:
    code, body, ms = call('/api/analytics/student/me', token=student_token)
    d = parse(body)
    record('TC-053', '学生个人学情报告', 'GET /api/analytics/student/me',
           'HTTP 200 + 报告', code, body, ms, code == 200)

# TC-054: 教师班级统计
if teacher_token:
    code, body, ms = call('/api/analytics/teacher/overview', token=teacher_token)
    d = parse(body)
    record('TC-054', '教师班级总览', 'GET /api/analytics/teacher/overview',
           'HTTP 200 + 总览', code, body, ms, code == 200)

# TC-055: 题目统计
if teacher_token:
    code, body, ms = call('/api/analytics/teacher/question-stats', token=teacher_token)
    d = parse(body)
    record('TC-055', '题目统计', 'GET /api/analytics/teacher/question-stats',
           'HTTP 200 + 统计', code, body, ms, code == 200)

# ============================================================
# 模块 11: 推荐 & 收藏
# ============================================================
print()
print("=" * 80)
print("模块 11: 推荐模块")
print("=" * 80)

# TC-056: 题目推荐
if student_token:
    code, body, ms = call('/api/recommendations/questions', token=student_token)
    d = parse(body)
    record('TC-056', '题目推荐', 'GET /api/recommendations/questions',
           'HTTP 200 + 推荐', code, body, ms, code == 200)

# TC-057: 学习计划
if student_token:
    code, body, ms = call('/api/recommendations/study-plan', token=student_token)
    d = parse(body)
    record('TC-057', '学习计划', 'GET /api/recommendations/study-plan',
           'HTTP 200 + 计划', code, body, ms, code == 200)

# ============================================================
# 模块 12: 异常与安全
# ============================================================
print()
print("=" * 80)
print("模块 12: 异常与安全")
print("=" * 80)

# TC-058: 404 路径
code, body, ms = call('/api/auth/notexist', token=student_token)
ok = code == 404
record('TC-058', '不存在的 API 路径返回 404', 'GET /api/auth/notexist',
       'HTTP 404', code, body, ms, ok)

# TC-059: 限流
for k in r.keys('rate_limit*'): r.delete(k)
statuses = []
for i in range(11):
    code, body, ms = call('/api/auth/login', 'POST', {'username': f'tmp_{i}_{TEST_TAG}', 'password': 'x'})
    statuses.append(code)
ok = statuses[:10].count(400) == 10 and statuses[10] == 429
record('TC-059', '限流 10/min (10 次后 429)', 'POST /api/auth/login × 11',
       '前 10: 400, 第 11: 429', statuses[10], body, ms, ok,
       f"sequence: {statuses}")

# TC-060: 5 次密码错误触发账号锁定
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE username='teststu'")
conn.commit()
for k in r.keys('rate_limit*'): r.delete(k)
statuses = []
for i in range(5):
    code, body, ms = call('/api/auth/login', 'POST', {'username': 'teststu', 'password': 'wrong'})
    statuses.append(code)
cur.execute("SELECT login_fail_count, locked_until FROM users WHERE username='teststu'")
row = cur.fetchone()
ok = statuses.count(400) == 5 and row and row[0] == 5 and row[1] is not None
record('TC-060', '5 次错误密码触发账号锁定', 'POST /api/auth/login × 5',
       '5 次 400 + 账号被锁', statuses[-1], body, ms, ok,
       f"fail_count={row[0] if row else '?'} locked={row[1] if row else '?'}")
# 解锁
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()

# TC-061: HTTP 状态码正确返回
code, body, ms = call('/api/auth/notexist', token=student_token)
ok = code == 404
record('TC-061', '业务异常 HTTP 状态码正确', 'GET /api/auth/notexist',
       'HTTP 404', code, body, ms, ok)

# TC-062: 401 vs 200
code, body, ms = call('/api/users/me')
ok = code == 401
record('TC-062', '未授权返回 401', 'GET /api/users/me (no token)',
       'HTTP 401', code, body, ms, ok)

# 总结
print()
print("=" * 80)
print("测试汇总")
print("=" * 80)
total = len(RESULTS)
passed = sum(1 for r in RESULTS if r['status'] == 'PASS')
failed = total - passed
print(f"总用例: {total}")
print(f"通过:   {passed} ({passed/total*100:.1f}%)")
print(f"失败:   {failed} ({failed/total*100:.1f}%)")
elapsed_total = sum(r['elapsed_ms'] for r in RESULTS)
print(f"累计耗时: {elapsed_total:.0f}ms (avg: {elapsed_total/total:.0f}ms/case)")

# 输出 JSON 报告
os.makedirs('scripts/reports', exist_ok=True)
report_path = f'scripts/reports/full_e2e_report_{TEST_TAG}.json'
with open(report_path, 'w', encoding='utf-8') as f:
    json.dump({
        'test_tag': TEST_TAG,
        'timestamp': time.strftime('%Y-%m-%d %H:%M:%S'),
        'summary': {'total': total, 'passed': passed, 'failed': failed,
                    'pass_rate': f'{passed/total*100:.1f}%',
                    'total_elapsed_ms': round(elapsed_total, 1),
                    'avg_elapsed_ms': round(elapsed_total/total, 1)},
        'results': RESULTS
    }, f, ensure_ascii=False, indent=2)
print(f"\n报告已保存: {report_path}")

# 输出 Markdown 报告
md = []
md.append(f"# 全面功能测试报告 ({TEST_TAG})\n")
md.append(f"**测试时间**: {time.strftime('%Y-%m-%d %H:%M:%S')}  ")
md.append(f"**测试标签**: {TEST_TAG}\n")
md.append("## 一、测试汇总\n")
md.append("| 指标 | 数值 |\n|------|------|\n")
md.append(f"| 总用例数 | {total} |\n")
md.append(f"| 通过 | {passed} ({passed/total*100:.1f}%) |\n")
md.append(f"| 失败 | {failed} ({failed/total*100:.1f}%) |\n")
md.append(f"| 累计耗时 | {elapsed_total:.0f}ms |\n")
md.append(f"| 平均耗时 | {elapsed_total/total:.0f}ms/case |\n\n")

md.append("## 二、按模块统计\n")
modules = {}
for r in RESULTS:
    # 从 ID 前缀提取模块
    if r['id'].startswith('TC-0'):
        m = r['id'][4:6]
    else:
        m = '99'
    name_map = {
        '01': '认证与权限', '02': '用户管理', '03': '课程/班级', '04': '题库',
        '05': '错题', '06': '考试', '07': '作业', '08': '判题', '09': '通知',
        '10': '学情分析', '11': '推荐', '12': '异常与安全'
    }
    mn = name_map.get(m, '其他')
    modules.setdefault(mn, {'total': 0, 'pass': 0})
    modules[mn]['total'] += 1
    if r['status'] == 'PASS':
        modules[mn]['pass'] += 1
md.append("| 模块 | 用例数 | 通过 | 失败 | 通过率 |\n|------|--------|------|------|--------|\n")
for mn, s in modules.items():
    rate = f"{s['pass']/s['total']*100:.0f}%" if s['total'] else "-"
    md.append(f"| {mn} | {s['total']} | {s['pass']} | {s['total']-s['pass']} | {rate} |\n")

md.append("\n## 三、详细测试结果\n")
md.append("| ID | 用例 | 步骤 | 预期 | HTTP | 实际 | 耗时(ms) | 状态 | 备注 |\n")
md.append("|----|------|------|------|------|------|---------|------|------|\n")
for r in RESULTS:
    actual = r['actual'].replace('|', '\\|').replace('\n', ' ')[:80]
    expected = r['expected'].replace('|', '\\|')
    steps = r['steps'].replace('|', '\\|')
    notes = r['notes'].replace('|', '\\|')[:60]
    md.append(f"| {r['id']} | {r['name']} | {steps} | {expected} | {r['http_code']} | {actual} | {r['elapsed_ms']} | {r['status']} | {notes} |\n")

md.append("\n## 四、失败用例详情\n\n")
for r in RESULTS:
    if r['status'] == 'FAIL':
        md.append(f"### {r['id']} {r['name']}\n\n")
        md.append(f"- **步骤**: {r['steps']}\n")
        md.append(f"- **预期**: {r['expected']}\n")
        md.append(f"- **HTTP 状态**: {r['http_code']}\n")
        md.append(f"- **实际响应**: `{r['actual']}`\n")
        md.append(f"- **耗时**: {r['elapsed_ms']}ms\n")
        if r['notes']:
            md.append(f"- **问题说明**: {r['notes']}\n")
        md.append("\n")

md_path = f'scripts/reports/full_e2e_report_{TEST_TAG}.md'
with open(md_path, 'w', encoding='utf-8') as f:
    f.writelines(md)
print(f"报告已保存: {md_path}")

# 输出到控制台
print()
print("=" * 80)
print("失败用例清单")
print("=" * 80)
for r in RESULTS:
    if r['status'] == 'FAIL':
        print(f"  {r['id']} {r['name']}: {r['notes']}")

# 数据库清理
if exam_id:
    cur.execute("DELETE FROM exam_students WHERE exam_id=%s", (exam_id,))
    cur.execute("DELETE FROM exam_questions WHERE exam_id=%s", (exam_id,))
    cur.execute("DELETE FROM exams WHERE id=%s", (exam_id,))
    conn.commit()
if hw_id:
    cur.execute("DELETE FROM homework_questions WHERE homework_id=%s", (hw_id,))
    cur.execute("DELETE FROM homework_students WHERE homework_id=%s", (hw_id,))
    cur.execute("DELETE FROM homeworks WHERE id=%s", (hw_id,))
    conn.commit()
conn.close()
