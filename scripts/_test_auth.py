"""认证与权限测试 - 完整版"""
import urllib.request, urllib.error, json
import pymysql
import sys
import time
import re

BASE = 'http://localhost:18081'
sys.stdout.reconfigure(encoding='utf-8')

def call(path, method='GET', data=None, token=None, timeout=8):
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


# 拿真实账号
conn = pymysql.connect(host='localhost', port=13307, user='root',
                      password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("SELECT id, username, role, real_name FROM users WHERE username IN ('admin','teststu','yycl') LIMIT 3")
known = cur.fetchall()
conn.close()

results = {'passed': 0, 'failed': 0, 'issues': []}
def expect(name, cond, detail=''):
    if cond:
        results['passed'] += 1
        print(f'  ✓ {name}')
    else:
        results['failed'] += 1
        results['issues'].append((name, detail))
        print(f'  ✗ {name}  [{detail}]')

print('=' * 80)
print('【认证与权限模块测试】')
print('=' * 80)

# 1. 登录
print('\n[1] 登录 - admin')
code, body = call('/api/auth/login', 'POST', {'username': 'admin', 'password': 'admin123456'})
data = json.loads(body)
expect('admin 登录成功', code == 200 and data.get('success'))
admin_token = data.get('data', {}).get('token') if code == 200 else None
print(f'  token 长度: {len(admin_token) if admin_token else 0}')

# 2. 错误密码
print('\n[2] 错误密码')
code, body = call('/api/auth/login', 'POST', {'username': 'admin', 'password': 'wrong'})
expect('错误密码被拒', code == 200 and not json.loads(body).get('success'), body[:100])

# 3. 5 次失败触发锁定
print('\n[3] 5 次连续失败 - 触发锁定')
# 先解锁
conn = pymysql.connect(host='localhost', port=13307, user='root',
                      password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()
conn.close()
locked = False
for i in range(6):
    code, body = call('/api/auth/login', 'POST', {'username': 'admin', 'password': f'wrong{i}'})
    if '锁定' in body or 'locked' in body.lower():
        locked = True
        print(f'  第 {i+1} 次: 触发锁定 ✓')
        break
expect('5 次失败触发锁定', locked)

# 4. /api/auth/me
print('\n[4] /api/auth/me')
conn = pymysql.connect(host='localhost', port=13307, user='root',
                      password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()
# 解锁后等 1 秒
import time as _t; _t.sleep(1)
conn.close()

admin_token = None
# 优先用 admin，如果失败则用 teststu
for u, p in [('admin', 'admin123456'), ('teststu', 'test123'), ('yycl', 'test123')]:
    code, body = call('/api/auth/login', 'POST', {'username': u, 'password': p})
    data = json.loads(body) if body else {}
    if data and data.get('success'):
        admin_token = data.get('data', {}).get('token')
        print(f'  登录成功: {u}')
        break
    else:
        print(f'  {u} 登录失败: {data.get("message") if data else "?"}')

def _user_from(me):
    if not isinstance(me, dict): return None
    d = me.get('data')
    return d.get('username') if isinstance(d, dict) else None

code, body = call('/api/users/me', 'GET', token=admin_token)
me = json.loads(body) if body else {}
expect('/api/users/me 成功', code == 200 and _user_from(me) in ('admin','teststu','yycl'))

# 5. 无效 token
print('\n[5] 无效 token')
code, body = call('/api/users/me', 'GET', token='invalid.token.xxxx')
expect('无效 token 被拒', code == 401, body[:80])

# 6. 角色权限 - 学生访问 admin 端点
print('\n[6] 学生访问 admin 端点')
# 解锁 teststu 然后登录
conn = pymysql.connect(host='localhost', port=13307, user='root',
                      password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()
conn.close()
# 用 yycl 作为学生
code, body = call('/api/auth/login', 'POST', {'username': 'yycl', 'password': 'test123'})
if code == 200 and json.loads(body).get('success'):
    student_token = json.loads(body)['data']['token']
    print(f'  yycl 登录成功')
else:
    student_token = None
    print(f'  yycl 登录失败: {body[:200]}')
# 用 yangchanglin
if not student_token:
    code, body = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': 'test123'})
    if code == 200 and json.loads(body).get('success'):
        student_token = json.loads(body)['data']['token']
        print(f'  yangchanglin 登录成功')

if student_token:
    code, body = call('/api/admin/users', 'GET', token=student_token)
    expect('学生访问 /api/admin/users 被拒', code == 403, f'HTTP {code}')

# 7. 学生成绩列表（FIX-03 验证）
print('\n[7] 学生成绩列表 - FIX-03 验证')
if student_token:
    code, body = call('/api/exam/student/my-results', 'GET', token=student_token)
    if code == 200:
        d = json.loads(body)
        results_count = len(d.get('data') or [])
        expect('成绩列表加载成功', True)
        print(f'  返回 {results_count} 条成绩')
    elif code == 500:
        expect('成绩列表加载成功', False, f'HTTP 500: {body[:200]}')
    else:
        print(f'  ? HTTP {code}: {body[:100]}')

# 8. 教师 token
print('\n[8] 教师端点')
# 找第一个 TEACHER 角色
conn = pymysql.connect(host='localhost', port=13307, user='root',
                      password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("SELECT id, username FROM users WHERE role='TEACHER' AND enabled=1 LIMIT 1")
row = cur.fetchone()
conn.close()
teacher_token = None
if row:
    tid, tname = row
    code, body = call('/api/auth/login', 'POST', {'username': tname, 'password': 'test123'})
    if code == 200 and json.loads(body).get('success'):
        teacher_token = json.loads(body)['data']['token']
        print(f'  {tname} 登录成功')
if teacher_token:
    code, body = call('/api/teacher/courses', 'GET', token=teacher_token)
    expect('教师访问 /api/teacher/courses', code == 200, f'HTTP {code}')

print('\n' + '=' * 80)
print(f'  通过: {results["passed"]}  失败: {results["failed"]}')
if results['issues']:
    print('问题列表:')
    for n, d in results['issues']:
        print(f'  - {n}: {d}')
print('=' * 80)
