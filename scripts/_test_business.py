"""核心业务流程测试 - 考试、作业全流程"""
import urllib.request, urllib.error, json
import pymysql
import sys
sys.stdout.reconfigure(encoding='utf-8')
import time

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

# 解锁 + 限流清理
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()
conn.close()
import redis
r = redis.Redis(host='localhost', port=16379)
for p in ['rate_limit*', 'login:*']:
    for k in r.keys(p):
        r.delete(k)

# 登录 admin
code, body = call('/api/auth/login', 'POST', {'username': 'admin', 'password': 'admin123456'})
admin_token = json.loads(body)['data']['token'] if json.loads(body).get('success') else None
print(f'admin 登录: {"OK" if admin_token else "FAIL"}')

# 登录学生
code, body = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
print(f'学生登录: HTTP {code}: {body[:200]}')
student_token = json.loads(body)['data']['token'] if json.loads(body).get('success') else None
print(f'学生登录: {"OK" if student_token else "FAIL"}')

# 登录教师
code, body = call('/api/auth/login', 'POST', {'username': 'zhanghao', 'password': '123456'})
print(f'教师登录: HTTP {code}: {body[:200]}')
teacher_token = json.loads(body)['data']['token'] if json.loads(body).get('success') else None
print(f'教师登录: {"OK" if teacher_token else "FAIL"}')

print('=' * 80)
print('【核心业务流程测试】')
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

# 1. 考试列表（教师）
print('\n[1] 考试列表 - 教师端')
if teacher_token:
    code, body = call('/api/exam/list', token=teacher_token)
    expect('教师获取考试列表', code == 200, f'HTTP {code}')
    if code == 200:
        data = json.loads(body).get('data') or []
        print(f'    返回 {len(data)} 个考试')
        # 取一个 ID 用于后续测试
        exam_id = data[0].get('id') if data else None
    else:
        exam_id = None
else:
    exam_id = None

# 2. 课程列表（学生）
print('\n[2] 课程列表 - 学生端')
if student_token:
    code, body = call('/api/student/courses', token=student_token)
    expect('学生获取课程', code == 200, f'HTTP {code}')

# 3. 题目列表（学生可访问）
print('\n[3] 题目列表')
if student_token:
    code, body = call('/api/questions/search', token=student_token)
    expect('学生获取题目列表', code == 200, f'HTTP {code}')
    if code == 200:
        d = json.loads(body).get('data') or []
        print(f'    返回 {len(d)} 道题')

# 4. 班级列表
print('\n[4] 班级列表')
if teacher_token:
    code, body = call('/api/classes/my', token=teacher_token)
    expect('教师获取班级', code == 200, f'HTTP {code}')

# 5. 作业列表
print('\n[5] 作业列表')
if teacher_token:
    code, body = call('/api/homework/paged', token=teacher_token)
    expect('教师作业列表', code == 200, f'HTTP {code}')
    if code == 200:
        d = json.loads(body).get('data') or []
        items = d.get('records', d) if isinstance(d, dict) else d
        print(f'    返回 {len(items) if isinstance(items, list) else "?"} 个作业')
        hw_id = items[0].get('id') if isinstance(items, list) and items else None
    else:
        hw_id = None
else:
    hw_id = None

# 6. 作业学生列表（新加的接口）
print('\n[6] GET /api/homework/{id}/students - 验证新增接口')
if teacher_token and hw_id:
    code, body = call(f'/api/homework/{hw_id}/students', token=teacher_token)
    expect(f'获取作业 {hw_id} 学生列表', code == 200, f'HTTP {code}: {body[:200]}')

# 7. 错题列表
print('\n[7] 错题本')
if student_token:
    code, body = call('/api/wrong-questions', token=student_token)
    expect('学生获取错题', code == 200, f'HTTP {code}')

# 8. 通知消息
print('\n[8] 通知消息')
if student_token:
    code, body = call('/api/notifications/messages', token=student_token)
    expect('学生获取通知', code == 200, f'HTTP {code}')
    if code == 200:
        d = json.loads(body).get('data') or []
        print(f'    返回 {len(d)} 条消息')

# 9. 公告列表
print('\n[9] 公告列表')
if student_token:
    code, body = call('/api/notifications/announcements', token=student_token)
    expect('学生获取公告', code == 200, f'HTTP {code}')

# 10. 学生成绩列表（FIX-03 验证）
print('\n[10] 学生成绩列表 - FIX-03 验证')
if student_token:
    code, body = call('/api/exam/student/my-results', token=student_token)
    expect('学生成绩列表', code == 200, f'HTTP {code}: {body[:200]}')

# 11. 学生作业结果
print('\n[11] 学生作业结果')
if student_token:
    code, body = call('/api/homework/my-results', token=student_token)
    expect('学生作业结果', code == 200, f'HTTP {code}: {body[:200]}')

# 12. 教师题库可见性
print('\n[12] 教师题库可见性 - FIX-04 验证')
if teacher_token:
    code, body = call('/api/questions/list', token=teacher_token)
    expect('教师题库列表', code == 200, f'HTTP {code}')

# 13. 仪表盘
print('\n[13] 仪表盘统计')
if student_token:
    code, body = call('/api/analytics/overview', token=student_token)
    expect('学生仪表盘', code == 200, f'HTTP {code}')

# 14. 代码运行（如果有 Judge0）
print('\n[14] 代码运行')
if student_token:
    code, body = call('/api/practice/run', 'POST', {
        'languageId': 1,  # Java
        'sourceCode': 'public class Main { public static void main(String[] a) { System.out.println("hello"); } }',
        'stdin': ''
    }, token=student_token)
    print(f'    HTTP {code}: {body[:200]}')

print('\n' + '=' * 80)
print(f'  通过: {results["passed"]}  失败: {results["failed"]}')
if results['issues']:
    print('问题列表:')
    for n, d in results['issues']:
        print(f'  - {n}: {d}')
print('=' * 80)
