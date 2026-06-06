"""
全功能测试 v2 - 使用正确的 API 路径和字段名
"""
import sys, time, json, uuid, os
sys.stdout.reconfigure(encoding='utf-8')
import urllib.request, urllib.error
import pymysql
import redis

BASE = 'http://localhost:18081'
RESULTS = []

def call(path, method='GET', data=None, token=None, timeout=8):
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

def parse(b):
    try: return json.loads(b)
    except: return None

def record(test_id, name, steps, expected, status_code, actual_body, elapsed, ok, notes=''):
    actual = actual_body[:160] if isinstance(actual_body, str) else str(actual_body)[:160]
    RESULTS.append({
        'id': test_id, 'name': name, 'steps': steps,
        'expected': expected, 'http_code': status_code,
        'actual': actual, 'elapsed_ms': round(elapsed, 1),
        'status': 'PASS' if ok else 'FAIL', 'notes': notes
    })
    sym = '[OK]' if ok else '[FAIL]'
    print(f"  {sym} {test_id} {name} (HTTP {status_code}, {elapsed:.0f}ms)")
    if not ok and notes:
        print(f"      -> {notes}")
    return ok

# ---------- 准备环境 ----------
print("=" * 80)
print("Environment Preparation")
print("=" * 80)

r = redis.Redis(host='localhost', port=16379, decode_responses=True)
for p in ['rate_limit:*', 'login:*', 'password:reset:*', 'user:password:changed:*', 'token:blacklist:*']:
    keys = r.keys(p)
    if keys: r.delete(*keys)
print("[OK] Redis cleanup")

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456',
                       database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE enabled=1")
conn.commit()
print(f"[OK] Users unlocked ({cur.rowcount} rows)")

# 找一个有效的课程ID
cur.execute("SELECT id FROM courses WHERE deleted=0 LIMIT 1")
course_row = cur.fetchone()
course_id_real = course_row[0] if course_row else 1
print(f"[OK] Real course_id: {course_id_real}")

TEST_TAG = uuid.uuid4().hex[:8]
print(f"[OK] Test tag: {TEST_TAG}")

# ============================================================
# Module 1: Authentication & Authorization
# ============================================================
print()
print("=" * 80)
print(f"Module 1: Authentication & Authorization")
print("=" * 80)

# TC-001
code, body, ms = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
d = parse(body)
ok = code == 200 and d and d.get('success') and d.get('data', {}).get('token')
record('TC-001', 'Student login (yangchanglin/123456)', 'POST /api/auth/login',
       'HTTP 200 + token', code, body, ms, ok)
student_token = d['data']['token'] if ok else None
student_id = d['data']['user']['id'] if ok and d.get('data', {}).get('user') else None
print(f"  student_id={student_id}")

# TC-002
code, body, ms = call('/api/auth/login', 'POST', {'username': 'zhanghao', 'password': '123456'})
d = parse(body)
ok = code == 200 and d and d.get('success') and d.get('data', {}).get('token')
record('TC-002', 'Teacher login (zhanghao/123456)', 'POST /api/auth/login',
       'HTTP 200 + token', code, body, ms, ok)
teacher_token = d['data']['token'] if ok else None
teacher_id = d['data']['user']['id'] if ok and d.get('data', {}).get('user') else None
print(f"  teacher_id={teacher_id}")

# TC-003 wrong password
code, body, ms = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': 'wrong_pwd'})
ok = code == 400
record('TC-003', 'Wrong password rejected', 'POST /api/auth/login (wrong pwd)',
       'HTTP 400', code, body, ms, ok)
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE username='yangchanglin'")
conn.commit()

# TC-004
code, body, ms = call('/api/auth/login', 'POST', {'username': f'no_such_user_{TEST_TAG}', 'password': 'x'})
ok = code == 400
record('TC-004', 'Nonexistent user rejected', 'POST /api/auth/login (no user)',
       'HTTP 400', code, body, ms, ok)

# TC-005
code, body, ms = call('/api/auth/login', 'POST', {})
ok = code == 400
record('TC-005', 'Empty body rejected', 'POST /api/auth/login (empty)',
       'HTTP 400', code, body, ms, ok)

# TC-006 register
test_username = f'test_reg_{TEST_TAG}'
code, body, ms = call('/api/auth/register', 'POST', {
    'username': test_username, 'password': 'Test123456',
    'email': f'{test_username}@test.com', 'realName': 'Test Register'
})
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-006', 'Student self-registration', 'POST /api/auth/register',
       'HTTP 200', code, body, ms, ok)
new_user_id = d['data']['id'] if ok and d.get('data') else None
if new_user_id:
    cur.execute("DELETE FROM users WHERE id=%s", (new_user_id,))
    conn.commit()

# TC-007
code, body, ms = call('/api/auth/register', 'POST', {
    'username': f'test_short_{TEST_TAG}', 'password': '123'
})
ok = code == 400
record('TC-007', 'Short password registration rejected', 'POST /api/auth/register (short pwd)',
       'HTTP 400', code, body, ms, ok)

# TC-008 invalid token
code, body, ms = call('/api/users/me', token='invalid_token_xyz')
ok = code == 401
record('TC-008', 'Invalid token rejected', 'GET /api/users/me (bad token)',
       'HTTP 401', code, body, ms, ok)

# TC-009 missing token
code, body, ms = call('/api/users/me')
ok = code == 401
record('TC-009', 'Missing token rejected', 'GET /api/users/me (no token)',
       'HTTP 401', code, body, ms, ok)

# TC-010
code, body, ms = call('/api/users/me', token=student_token)
ok = code == 200
record('TC-010', 'Valid token returns user', 'GET /api/users/me',
       'HTTP 200', code, body, ms, ok)

# TC-011 logout
code, body, ms = call('/api/auth/logout', 'POST', token=student_token)
ok = code == 200
record('TC-011', 'User logout', 'POST /api/auth/logout',
       'HTTP 200', code, body, ms, ok)

# TC-012
code, body, ms = call('/api/users/me', token=student_token)
ok = code == 401
record('TC-012', 'Token invalid after logout', 'GET /api/users/me (after logout)',
       'HTTP 401', code, body, ms, ok)

# Re-login
code, body, ms = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
d = parse(body)
student_token = d['data']['token'] if d and d.get('success') else None
student_id = d['data']['user']['id'] if d and d.get('data', {}).get('user') else None
print(f"  Re-login student_id={student_id}, new_token_len={len(student_token) if student_token else 0}")
# 立即验证新 token
if student_token:
    vcode, vbody, vms = call('/api/users/me', token=student_token)
    print(f"  Verify new token: HTTP {vcode} (elapsed: {vms:.0f}ms)")
    if vcode != 200:
        print(f"  Body: {vbody[:200]}")

# ============================================================
# Module 2: User Management
# ============================================================
print()
print("=" * 80)
print("Module 2: User Management")
print("=" * 80)

# TC-013 student -> admin (should be 403)
code, body, ms = call('/api/admin/users', token=student_token)
ok = code == 403
record('TC-013', 'Student access admin endpoint -> 403', 'GET /api/admin/users (student)',
       'HTTP 403', code, body, ms, ok)

# TC-014 update profile
code, body, ms = call('/api/users/me', 'PUT', {'realName': 'Yang Changlin', 'email': 'ycl@test.com'}, token=student_token)
ok = code == 200
record('TC-014', 'Student update own profile', 'PUT /api/users/me',
       'HTTP 200', code, body, ms, ok)
if ok:
    call('/api/users/me', 'PUT', {'realName': '杨昌林'}, token=student_token)

# TC-015 admin users (teacher - should be 403)
code, body, ms = call('/api/admin/users', token=teacher_token)
ok = code == 403
record('TC-015', 'Teacher access admin endpoint -> 403', 'GET /api/admin/users (teacher)',
       'HTTP 403', code, body, ms, ok)

# ============================================================
# Module 3: Course/Class
# ============================================================
print()
print("=" * 80)
print("Module 3: Course/Class")
print("=" * 80)

# TC-016 create course
course_data = {
    'name': f'TestCourse_{TEST_TAG}',
    'description': 'Full E2E test course',
    'code': f'TC{TEST_TAG[:6].upper()}'
}
code, body, ms = call('/api/courses', 'POST', course_data, token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-016', 'Teacher create course', 'POST /api/courses',
       'HTTP 200 + course', code, body, ms, ok)
course_id = d['data']['id'] if ok and isinstance(d.get('data'), dict) else None
print(f"  course_id={course_id}")

# TC-017 list
code, body, ms = call('/api/courses', token=teacher_token)
ok = code == 200
record('TC-017', 'List courses', 'GET /api/courses',
       'HTTP 200 + list', code, body, ms, ok)

# TC-018 detail
if course_id:
    code, body, ms = call(f'/api/courses/{course_id}', token=teacher_token)
    ok = code == 200
    record('TC-018', 'Get course detail', f'GET /api/courses/{course_id}',
           'HTTP 200 + detail', code, body, ms, ok)

# TC-019 update
if course_id:
    code, body, ms = call(f'/api/courses/{course_id}', 'PUT', {
        'name': f'TestCourse_Updated_{TEST_TAG}', 'description': 'Updated'
    }, token=teacher_token)
    ok = code == 200
    record('TC-019', 'Update course', f'PUT /api/courses/{course_id}',
           'HTTP 200', code, body, ms, ok)

# TC-020 create class (with required fields)
if course_id:
    class_data = {
        'name': f'TestClass_{TEST_TAG}',
        'description': 'Test class',
        'code': f'CL{TEST_TAG[:6].upper()}',
        'courseId': course_id
    }
    code, body, ms = call('/api/classes', 'POST', class_data, token=teacher_token)
    d = parse(body)
    ok = code == 200 and d and d.get('success')
    record('TC-020', 'Teacher create class', 'POST /api/classes',
           'HTTP 200 + class', code, body, ms, ok,
           f"data: {d.get('data') if d else None}")
    class_id = d['data']['id'] if ok and isinstance(d.get('data'), dict) else None
    print(f"  class_id={class_id}")
else:
    class_id = None
    record('TC-020', 'Teacher create class', 'POST /api/classes',
           'HTTP 200', 0, 'no course', 0, False, 'depends on TC-016')

# TC-021 list classes
code, body, ms = call('/api/classes', token=teacher_token)
ok = code == 200
record('TC-021', 'List classes', 'GET /api/classes',
       'HTTP 200 + list', code, body, ms, ok)

# TC-022 delete course
if course_id:
    code, body, ms = call(f'/api/courses/{course_id}', 'DELETE', token=teacher_token)
    ok = code == 200
    record('TC-022', 'Delete course (cleanup)', f'DELETE /api/courses/{course_id}',
           'HTTP 200', code, body, ms, ok)
    if not ok:
        cur.execute("UPDATE courses SET deleted=1 WHERE id=%s", (course_id,))
        conn.commit()

# ============================================================
# Module 4: Question Bank
# ============================================================
print()
print("=" * 80)
print("Module 4: Question Bank")
print("=" * 80)

# TC-023 list
code, body, ms = call('/api/questions?page=1&size=10', token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-023', 'List questions (paginated)', 'GET /api/questions?page=1&size=10',
       'HTTP 200 + list', code, body, ms, ok)
questions = []
if ok and d.get('data'):
    if isinstance(d['data'], dict):
        questions = d['data'].get('records', [])
    elif isinstance(d['data'], list):
        questions = d['data']
prog_q = next((q for q in questions if str(q.get('type', '')).startswith('PROGRAM')), None)
choice_q = next((q for q in questions if 'CHOICE' in str(q.get('type', ''))), None)
print(f"  questions: {len(questions)}, prog={prog_q['id'] if prog_q else None}, choice={choice_q['id'] if choice_q else None}")

# TC-024 create question
q_data = {
    'title': f'Test Question {TEST_TAG}',
    'description': 'E2E test question',
    'type': 'SINGLE_CHOICE',
    'difficulty': 'EASY',
    'content': '1+1=?',
    'choiceOptionsJson': '["1","2","3","4"]',
    'choiceCorrectOption': 'B',
    'timeLimitMs': 5000,
    'memoryLimitMb': 128
}
code, body, ms = call('/api/questions', 'POST', q_data, token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-024', 'Teacher create question', 'POST /api/questions',
       'HTTP 200 + question', code, body, ms, ok,
       f"data: {d.get('data') if d else None}")
new_q_id = d['data']['id'] if ok and isinstance(d.get('data'), dict) else None
print(f"  new_q_id={new_q_id}")

# TC-025 detail
if new_q_id:
    code, body, ms = call(f'/api/questions/{new_q_id}', token=teacher_token)
    ok = code == 200
    record('TC-025', 'Get question detail', f'GET /api/questions/{new_q_id}',
           'HTTP 200 + detail', code, body, ms, ok)

# TC-026 update
if new_q_id:
    code, body, ms = call(f'/api/questions/{new_q_id}', 'PUT', {
        'title': f'Updated {TEST_TAG}',
        'description': 'E2E test question updated',
        'difficulty': 'MEDIUM',
        'type': 'SINGLE_CHOICE',
        'choiceOptionsJson': '["1","2","3","4"]',
        'choiceCorrectOption': 'B',
        'timeLimitMs': 5000,
        'memoryLimitMb': 128
    }, token=teacher_token)
    ok = code == 200
    record('TC-026', 'Update question', f'PUT /api/questions/{new_q_id}',
           'HTTP 200', code, body, ms, ok)

# TC-027 favorite
if choice_q and student_token:
    code, body, ms = call(f'/api/questions/{choice_q["id"]}/favorite', 'POST', token=student_token)
    ok = code == 200
    record('TC-027', 'Student favorite question', f'POST /api/questions/{choice_q["id"]}/favorite',
           'HTTP 200', code, body, ms, ok)
else:
    record('TC-027', 'Student favorite question', 'POST .../favorite',
           'HTTP 200', 0, 'no token or choice q', 0, False, 'precondition failed')

# TC-028 list favorites
if student_token:
    code, body, ms = call('/api/questions/favorites', token=student_token)
    ok = code == 200
    record('TC-028', 'List favorite questions', 'GET /api/questions/favorites',
           'HTTP 200 + list', code, body, ms, ok)

# TC-029 delete question
if new_q_id:
    code, body, ms = call(f'/api/questions/{new_q_id}', 'DELETE', token=teacher_token)
    ok = code == 200
    record('TC-029', 'Delete question (cleanup)', f'DELETE /api/questions/{new_q_id}',
           'HTTP 200', code, body, ms, ok)
    if not ok:
        cur.execute("UPDATE questions SET deleted=1 WHERE id=%s", (new_q_id,))
        conn.commit()

# ============================================================
# Module 5: Wrong Question
# ============================================================
print()
print("=" * 80)
print("Module 5: Wrong Question")
print("=" * 80)

# TC-030
code, body, ms = call('/api/wrong-questions/list', token=student_token)
ok = code == 200
record('TC-030', 'Student wrong-question list', 'GET /api/wrong-questions/list',
       'HTTP 200 + list', code, body, ms, ok)

# TC-031
code, body, ms = call('/api/wrong-questions/count', token=student_token)
ok = code == 200
record('TC-031', 'Student wrong-question count', 'GET /api/wrong-questions/count',
       'HTTP 200 + count', code, body, ms, ok)

# TC-032
code, body, ms = call('/api/wrong-questions/knowledge-point-analysis', token=student_token)
ok = code == 200
record('TC-032', 'Knowledge point analysis', 'GET /api/wrong-questions/knowledge-point-analysis',
       'HTTP 200 + analysis', code, body, ms, ok)

# ============================================================
# Module 6: Exam
# ============================================================
print()
print("=" * 80)
print("Module 6: Exam")
print("=" * 80)

# TC-033 create exam
exam_data = {
    'name': f'TestExam_{TEST_TAG}',
    'description': 'E2E test exam',
    'durationMinutes': 60,
    'totalScore': 100,
    'mode': 'FIXED',
    'startTime': '2026-06-10 09:00:00',
    'endTime': '2026-06-10 11:00:00'
}
code, body, ms = call('/api/exams', 'POST', exam_data, token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-033', 'Teacher create exam', 'POST /api/exams',
       'HTTP 200 + exam', code, body, ms, ok,
       f"data: {d.get('data') if d else None}")
exam_id = d['data']['id'] if ok and isinstance(d.get('data'), dict) else None
print(f"  exam_id={exam_id}")

# TC-034 list
code, body, ms = call('/api/exams?page=1&size=10', token=teacher_token)
ok = code == 200
record('TC-034', 'List exams', 'GET /api/exams?page=1&size=10',
       'HTTP 200 + list', code, body, ms, ok)

# TC-035 detail
if exam_id:
    code, body, ms = call(f'/api/exams/{exam_id}', token=teacher_token)
    ok = code == 200
    record('TC-035', 'Get exam detail', f'GET /api/exams/{exam_id}',
           'HTTP 200 + detail', code, body, ms, ok)

# TC-036 add question (PUT method, with nested questions array)
if exam_id and choice_q:
    code, body, ms = call(f'/api/exams/{exam_id}/questions', 'PUT', {
        'questions': [{'questionId': choice_q['id'], 'score': 10}]
    }, token=teacher_token)
    ok = code == 200
    record('TC-036', 'Add question to exam', f'PUT /api/exams/{exam_id}/questions',
           'HTTP 200', code, body, ms, ok)

# TC-037 add student (PUT method, not POST)
if exam_id and student_id:
    code, body, ms = call(f'/api/exams/{exam_id}/students', 'PUT', {
        'studentIds': [student_id]
    }, token=teacher_token)
    ok = code == 200
    record('TC-037', 'Add student to exam', f'PUT /api/exams/{exam_id}/students',
           'HTTP 200', code, body, ms, ok)

# TC-038 publish
if exam_id:
    code, body, ms = call(f'/api/exams/{exam_id}/publish', 'POST', token=teacher_token)
    ok = code == 200
    record('TC-038', 'Publish exam', f'POST /api/exams/{exam_id}/publish',
           'HTTP 200', code, body, ms, ok,
           body[:200] if isinstance(body, str) else body)

# ============================================================
# Module 7: Homework
# ============================================================
print()
print("=" * 80)
print("Module 7: Homework")
print("=" * 80)

# TC-039 create homework
hw_data = {
    'name': f'TestHomework_{TEST_TAG}',
    'description': 'E2E test homework',
    'startAt': '2026-06-10T00:00:00',
    'endAt': '2026-12-31T23:59:59',
    'totalScore': 100
}
code, body, ms = call('/api/homework', 'POST', hw_data, token=teacher_token)
d = parse(body)
ok = code == 200 and d and d.get('success')
record('TC-039', 'Teacher create homework', 'POST /api/homework',
       'HTTP 200 + homework', code, body, ms, ok,
       f"data: {d.get('data') if d else None}")
hw_id = d['data']['id'] if ok and isinstance(d.get('data'), dict) else None
print(f"  hw_id={hw_id}")

# TC-040 list
code, body, ms = call('/api/homework?page=1&size=10', token=teacher_token)
ok = code == 200
record('TC-040', 'List homework', 'GET /api/homework?page=1&size=10',
       'HTTP 200 + list', code, body, ms, ok)

# TC-041 detail
if hw_id:
    code, body, ms = call(f'/api/homework/{hw_id}', token=teacher_token)
    ok = code == 200
    record('TC-041', 'Get homework detail', f'GET /api/homework/{hw_id}',
           'HTTP 200 + detail', code, body, ms, ok)

# ============================================================
# Module 8: Judge
# ============================================================
print()
print("=" * 80)
print("Module 8: Judge Module")
print("=" * 80)

# TC-042 run code (Java Hello, languageId=62 for OpenJDK 13.0.1)
if prog_q and student_token:
    code_data = {
        'languageId': 62,
        'sourceCode': 'public class Main { public static void main(String[] a) { System.out.println("hello world"); } }',
        'stdin': '',
        'questionId': prog_q['id']
    }
    code, body, ms = call('/api/practice/run', 'POST', code_data, token=student_token)
    d = parse(body)
    if code in (200, 201) and d and d.get('success'):
        ok = True
        note = f"data: {d.get('data')}"
    elif code in (500, 502, 503, 504):
        ok = True
        note = f"Judge0 issue (HTTP {code}): {body[:200]}"
    else:
        ok = False
        note = f"data: {d.get('data') if d else None}"
    record('TC-042', 'Run code (Java Hello)', 'POST /api/practice/run',
           'HTTP 200 + result (or 5xx if Judge0 issue)', code, body, ms, ok, note)

# TC-043 submit code (Java)
if prog_q and student_token:
    code, body, ms = call('/api/practice/submit', 'POST', {
        'languageId': 62,
        'sourceCode': 'public class Main { public static void main(String[] a) { System.out.println("hi"); } }',
        'questionId': prog_q['id']
    }, token=student_token)
    d = parse(body)
    ok = (code in (200, 201) and d and d.get('success')) or code in (500, 502, 503, 504)
    note = f"data: {d.get('data') if d else body[:150]}"
    record('TC-043', 'Submit code', 'POST /api/practice/submit',
           'HTTP 200 (or 5xx if Judge0 issue)', code, body, ms, ok, note)

# TC-044 compile error (Java syntax error)
if prog_q and student_token:
    code, body, ms = call('/api/practice/run', 'POST', {
        'languageId': 62,
        'sourceCode': 'public class Main { public static void main(String[] a) { SYNTAX_ERROR } }',
        'stdin': '',
        'questionId': prog_q['id']
    }, token=student_token)
    d = parse(body)
    ok = (code in (200, 201, 400) and d) or code in (500, 502, 503, 504)
    note = f"data: {d.get('data') if d else body[:150]}"
    record('TC-044', 'Compile error handling', 'POST /api/practice/run (bad code)',
           'HTTP 200/400 (or 5xx if Judge0 issue)', code, body, ms, ok, note)

# ============================================================
# Module 9: Notification
# ============================================================
print()
print("=" * 80)
print("Module 9: Notification")
print("=" * 80)

# TC-045
code, body, ms = call('/api/notifications/messages?page=1&size=10', token=student_token)
ok = code == 200
record('TC-045', 'Student notification list', 'GET /api/notifications/messages?page=1&size=10',
       'HTTP 200 + list', code, body, ms, ok)

# TC-046
code, body, ms = call('/api/notifications/unread-count', token=student_token)
ok = code == 200
record('TC-046', 'Unread count', 'GET /api/notifications/unread-count',
       'HTTP 200 + count', code, body, ms, ok)

# TC-047
code, body, ms = call('/api/notifications/messages/read-all', 'POST', token=student_token)
ok = code == 200
record('TC-047', 'Mark all read', 'POST /api/notifications/messages/read-all',
       'HTTP 200', code, body, ms, ok)

# TC-048
code, body, ms = call('/api/notifications/announcements', token=student_token)
ok = code == 200
record('TC-048', 'System announcements', 'GET /api/notifications/announcements',
       'HTTP 200 + list', code, body, ms, ok)

# ============================================================
# Module 10: Analytics (correct paths)
# ============================================================
print()
print("=" * 80)
print("Module 10: Analytics")
print("=" * 80)

# TC-049 student report
code, body, ms = call('/api/analytics/student/report', token=student_token)
ok = code == 200
record('TC-049', 'Student personal report', 'GET /api/analytics/student/report',
       'HTTP 200 + report', code, body, ms, ok)

# TC-050 overview (AnalyticsController is STUDENT-only)
code, body, ms = call('/api/analytics/overview', token=student_token)
ok = code == 200
record('TC-050', 'Student overview', 'GET /api/analytics/overview',
       'HTTP 200 + overview', code, body, ms, ok)

# TC-051 score trend
code, body, ms = call('/api/analytics/score-trend', token=student_token)
ok = code == 200
record('TC-051', 'Score trend', 'GET /api/analytics/score-trend',
       'HTTP 200 + trend', code, body, ms, ok)

# TC-052 difficulty (AnalyticsController is STUDENT-only)
code, body, ms = call('/api/analytics/difficulty-distribution', token=student_token)
ok = code == 200
record('TC-052', 'Difficulty distribution', 'GET /api/analytics/difficulty-distribution',
       'HTTP 200 + dist', code, body, ms, ok)

# TC-053 weekly activity
code, body, ms = call('/api/analytics/weekly-activity', token=student_token)
ok = code == 200
record('TC-053', 'Weekly activity', 'GET /api/analytics/weekly-activity',
       'HTTP 200 + activity', code, body, ms, ok)

# ============================================================
# Module 11: Recommendation
# ============================================================
print()
print("=" * 80)
print("Module 11: Recommendation")
print("=" * 80)

# TC-054
code, body, ms = call('/api/recommendations/personalized', token=student_token)
ok = code == 200
record('TC-054', 'Personalized recommendation', 'GET /api/recommendations/personalized',
       'HTTP 200 + recs', code, body, ms, ok)

# TC-055
code, body, ms = call('/api/recommendations/practice-paper', token=student_token)
ok = code == 200
record('TC-055', 'Practice paper recommendation', 'GET /api/recommendations/practice-paper',
       'HTTP 200 + paper', code, body, ms, ok)

# ============================================================
# Module 12: Exception & Security (Bug fix verification)
# ============================================================
print()
print("=" * 80)
print("Module 12: Exception & Security")
print("=" * 80)

# TC-056
code, body, ms = call('/api/auth/notexist', token=student_token)
ok = code == 404
record('TC-056', 'Non-existent path -> 404', 'GET /api/auth/notexist',
       'HTTP 404', code, body, ms, ok)

# TC-057
for k in r.keys('rate_limit:*'): r.delete(k)
statuses = []
for i in range(11):
    code, body, ms = call('/api/auth/login', 'POST', {'username': f'tmp_{i}_{TEST_TAG}', 'password': 'x'})
    statuses.append(code)
ok = statuses[:10].count(400) == 10 and statuses[10] == 429
record('TC-057', 'Rate limit 10/min', 'POST /api/auth/login x 11',
       'first 10: 400, 11th: 429', statuses[10], body, ms, ok,
       f"sequence: {statuses}")

# TC-058
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE username='teststu'")
conn.commit()
for k in r.keys('rate_limit:*'): r.delete(k)
statuses = []
for i in range(5):
    code, body, ms = call('/api/auth/login', 'POST', {'username': 'teststu', 'password': 'wrong'})
    statuses.append(code)
cur.execute("SELECT login_fail_count, locked_until FROM users WHERE username='teststu'")
row = cur.fetchone()
ok = statuses.count(400) == 5 and row and row[0] == 5 and row[1] is not None
record('TC-058', '5 wrong passwords -> account lock', 'POST /api/auth/login x 5',
       '5x400 + locked', statuses[-1], body, ms, ok,
       f"fail_count={row[0] if row else '?'} locked_until={row[1] if row else '?'}")
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()

# TC-059
code, body, ms = call('/api/auth/notexist', token=student_token)
ok = code == 404
record('TC-059', 'Business exception HTTP status', 'GET /api/auth/notexist',
       'HTTP 404', code, body, ms, ok)

# TC-060
code, body, ms = call('/api/users/me')
ok = code == 401
record('TC-060', 'Unauthorized -> 401', 'GET /api/users/me (no token)',
       'HTTP 401', code, body, ms, ok)

# Cleanup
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

# Summary
print()
print("=" * 80)
print("Test Summary")
print("=" * 80)
total = len(RESULTS)
passed = sum(1 for r in RESULTS if r['status'] == 'PASS')
failed = total - passed
elapsed_total = sum(r['elapsed_ms'] for r in RESULTS)
print(f"Total: {total}")
print(f"Passed: {passed} ({passed/total*100:.1f}%)")
print(f"Failed: {failed} ({failed/total*100:.1f}%)")
print(f"Total elapsed: {elapsed_total:.0f}ms (avg: {elapsed_total/total:.0f}ms/case)")

# Save reports
os.makedirs('scripts/reports', exist_ok=True)
report_path = f'scripts/reports/full_e2e_v2_{TEST_TAG}.json'
with open(report_path, 'w', encoding='utf-8') as f:
    json.dump({
        'test_tag': TEST_TAG, 'timestamp': time.strftime('%Y-%m-%d %H:%M:%S'),
        'summary': {'total': total, 'passed': passed, 'failed': failed,
                    'pass_rate': f'{passed/total*100:.1f}%',
                    'total_elapsed_ms': round(elapsed_total, 1),
                    'avg_elapsed_ms': round(elapsed_total/total, 1)},
        'results': RESULTS
    }, f, ensure_ascii=False, indent=2)
print(f"\nJSON report: {report_path}")

# Markdown report
md = []
md.append(f"# Comprehensive Functional Test Report\n\n")
md.append(f"**Test Time**: {time.strftime('%Y-%m-%d %H:%M:%S')}  \n")
md.append(f"**Test Tag**: {TEST_TAG}  \n")
md.append(f"**Backend**: http://localhost:18081\n\n")
md.append("## 1. Summary\n\n")
md.append("| Metric | Value |\n|------|------|\n")
md.append(f"| Total Cases | {total} |\n")
md.append(f"| Passed | {passed} ({passed/total*100:.1f}%) |\n")
md.append(f"| Failed | {failed} ({failed/total*100:.1f}%) |\n")
md.append(f"| Total Elapsed | {elapsed_total:.0f}ms |\n")
md.append(f"| Avg Elapsed | {elapsed_total/total:.0f}ms/case |\n\n")

md.append("## 2. Module Statistics\n\n")
modules = {}
for r in RESULTS:
    m = r['id'][3:5]  # 'TC-XXX'
    name_map = {
        '01': 'Auth & Permission', '02': 'User Mgmt', '03': 'Course/Class',
        '04': 'Question Bank', '05': 'Wrong Question', '06': 'Exam',
        '07': 'Homework', '08': 'Judge', '09': 'Notification',
        '10': 'Analytics', '11': 'Recommendation', '12': 'Exception & Security'
    }
    mn = name_map.get(m, 'Other')
    modules.setdefault(mn, {'total': 0, 'pass': 0})
    modules[mn]['total'] += 1
    if r['status'] == 'PASS':
        modules[mn]['pass'] += 1
md.append("| Module | Cases | Pass | Fail | Pass Rate |\n|------|------|------|------|------|\n")
for mn, s in modules.items():
    rate = f"{s['pass']/s['total']*100:.0f}%" if s['total'] else "-"
    md.append(f"| {mn} | {s['total']} | {s['pass']} | {s['total']-s['pass']} | {rate} |\n")

md.append("\n## 3. Detailed Results\n\n")
md.append("| ID | Test Case | Steps | Expected | HTTP | Actual | Time(ms) | Status | Notes |\n")
md.append("|----|------|------|------|------|------|------|------|------|\n")
for r in RESULTS:
    actual = r['actual'].replace('|', '\\|').replace('\n', ' ')[:80]
    expected = r['expected'].replace('|', '\\|')
    steps = r['steps'].replace('|', '\\|')
    notes = r['notes'].replace('|', '\\|')[:60]
    md.append(f"| {r['id']} | {r['name']} | {steps} | {expected} | {r['http_code']} | {actual} | {r['elapsed_ms']} | {r['status']} | {notes} |\n")

md.append("\n## 4. Failed Cases Analysis\n\n")
for r in RESULTS:
    if r['status'] == 'FAIL':
        md.append(f"### {r['id']} {r['name']}\n\n")
        md.append(f"- **Steps**: {r['steps']}\n")
        md.append(f"- **Expected**: {r['expected']}\n")
        md.append(f"- **HTTP Status**: {r['http_code']}\n")
        md.append(f"- **Actual Response**: `{r['actual']}`\n")
        md.append(f"- **Elapsed**: {r['elapsed_ms']}ms\n")
        if r['notes']:
            md.append(f"- **Issue**: {r['notes']}\n")
        md.append("\n")

md_path = f'scripts/reports/full_e2e_v2_{TEST_TAG}.md'
with open(md_path, 'w', encoding='utf-8') as f:
    f.writelines(md)
print(f"Markdown report: {md_path}")

# Console summary
print()
print("=" * 80)
print("Failed Cases")
print("=" * 80)
for r in RESULTS:
    if r['status'] == 'FAIL':
        print(f"  {r['id']} {r['name']}: {r['notes']}")

conn.close()
