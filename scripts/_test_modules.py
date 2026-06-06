"""判题 + 分析 + 错题 + 通知模块测试"""
import urllib.request, urllib.error, json
import pymysql
import sys
sys.stdout.reconfigure(encoding='utf-8')

BASE = 'http://localhost:18081'

def call(path, method='GET', data=None, token=None, timeout=15):
    headers = {'Content-Type': 'application/json', 'Accept': 'application/json'}
    if token:
        headers['Authorization'] = f'Bearer {token}'
    body = json.dumps(data).encode('utf-8') if data else None
    req = urllib.request.Request(f'{BASE}{path}', data=body, method=method, headers=headers)
    try:
        r = urllib.request.urlopen(req, timeout=timeout)
        return r.status, r.read().decode('utf-8', errors='replace')
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode('utf-8', errors='replace')
    except Exception as e:
        return -1, str(e)

# 登录
import redis
r = redis.Redis(host='localhost', port=16379)
for p in ['rate_limit*', 'login:*']:
    for k in r.keys(p):
        r.delete(k)

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()
conn.close()

code, body = call('/api/auth/login', 'POST', {'username': 'admin', 'password': 'admin123456'})
admin_token = json.loads(body)['data']['token'] if json.loads(body).get('success') else None
print(f'admin: {"OK" if admin_token else "FAIL"}')

code, body = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
student_token = json.loads(body)['data']['token'] if json.loads(body).get('success') else None
print(f'学生: {"OK" if student_token else "FAIL"}')

code, body = call('/api/auth/login', 'POST', {'username': 'zhanghao', 'password': '123456'})
teacher_token = json.loads(body)['data']['token'] if json.loads(body).get('success') else None
print(f'教师: {"OK" if teacher_token else "FAIL"}')

print('=' * 80)
print('【判题 + 分析 + 错题 + 通知 模块测试】')
print('=' * 80)

results = {'passed': 0, 'failed': 0, 'issues': []}
def expect(name, cond, detail=''):
    if cond:
        results['passed'] += 1
        print(f'  ✓ {name}')
    else:
        results['failed'] += 1
        results['issues'].append((name, detail))
        print(f'  ✗ {name}  [{detail}]')

# ==================== 判题 ====================
print('\n[判题]')
# 找一个真实存在的编程题
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("SHOW TABLES LIKE '%lang%'")
for r in cur.fetchall(): print(r)
cur.execute("SELECT id FROM questions WHERE type='PROGRAMMING' AND deleted=0 LIMIT 1")
prog_q = cur.fetchone()
conn.close()
prog_q_id = prog_q[0] if prog_q else None
print(f'  编程题 ID: {prog_q_id}')

# 1. 提交代码运行
if student_token and prog_q_id:
    code, body = call('/api/practice/run', 'POST', {
        'languageId': 1,
        'sourceCode': 'public class Main { public static void main(String[] a) { System.out.println("hello"); } }',
        'stdin': '',
        'questionId': prog_q_id
    }, token=student_token)
    print(f'  /api/practice/run: HTTP {code}: {body[:200]}')
    expect('代码运行请求成功', code in (200, 201, 202), f'HTTP {code}')

# 2. 提交选择
if student_token and prog_q_id:
    code, body = call('/api/practice/submit-choice', 'POST', {
        'questionId': prog_q_id, 'answer': 'A'
    }, token=student_token)
    print(f'  /api/practice/submit-choice: HTTP {code}: {body[:200]}')
    expect('选择题提交', code in (200, 400), f'HTTP {code}')  # 400 可能是题型不符

# ==================== 分析 ====================
print('\n[分析]')
if student_token:
    endpoints = [
        ('/api/analytics/overview', '总览'),
        ('/api/analytics/score-distribution', '分数分布'),
        ('/api/analytics/weak-points', '薄弱点'),
        ('/api/analytics/trends', '趋势'),
        ('/api/analytics/weekly-activity', '每周活动'),
    ]
    for path, name in endpoints:
        code, body = call(path, token=student_token)
        expect(f'学生分析 - {name}', code == 200, f'HTTP {code}')

# 教师分析
if teacher_token:
    endpoints = [
        ('/api/teacher/analytics/classes', '班级分析'),
        ('/api/teacher/analytics/overview', '教师总览'),
    ]
    for path, name in endpoints:
        code, body = call(path, token=teacher_token)
        expect(f'教师分析 - {name}', code == 200, f'HTTP {code}')

# ==================== 错题 ====================
print('\n[错题]')
if student_token:
    endpoints = [
        ('/api/wrong-questions', '错题列表'),
        ('/api/wrong-questions/practice', '错题练习'),
        ('/api/wrong-questions/stats', '错题统计'),
    ]
    for path, name in endpoints:
        code, body = call(path, token=student_token)
        expect(f'学生 - {name}', code == 200, f'HTTP {code}')

# ==================== 通知 ====================
print('\n[通知]')
if student_token:
    endpoints = [
        ('/api/notifications/messages', '消息列表'),
        ('/api/notifications/announcements', '公告'),
        ('/api/notifications/unread-count', '未读数'),
    ]
    for path, name in endpoints:
        code, body = call(path, token=student_token)
        expect(f'学生 - {name}', code == 200, f'HTTP {code}')

# ==================== 课程大纲/知识点 ====================
print('\n[课程]')
if student_token:
    code, body = call('/api/knowledge-points', token=student_token)
    expect('知识点列表', code == 200, f'HTTP {code}')

# ==================== 推荐 ====================
print('\n[推荐]')
if student_token:
    code, body = call('/api/recommendations/personalized', token=student_token)
    expect('个性化推荐', code == 200, f'HTTP {code}')

# ==================== 班级/学生管理 ====================
print('\n[班级/学生]')
if teacher_token:
    code, body = call('/api/classes', token=teacher_token)
    expect('班级列表', code == 200, f'HTTP {code}')

# ==================== 课程 ====================
print('\n[课程]')
if student_token:
    code, body = call('/api/courses', token=student_token)
    expect('课程列表（学生）', code == 200, f'HTTP {code}')

if teacher_token:
    code, body = call('/api/courses', token=teacher_token)
    expect('课程列表（教师）', code == 200, f'HTTP {code}')

# ==================== 收藏 ====================
print('\n[收藏]')
if student_token:
    code, body = call('/api/questions/favorites', token=student_token)
    expect('收藏列表', code == 200, f'HTTP {code}')

print('\n' + '=' * 80)
print(f'  通过: {results["passed"]}  失败: {results["failed"]}')
if results['issues']:
    print('问题列表:')
    for n, d in results['issues']:
        print(f'  - {n}: {d}')
print('=' * 80)
