"""专门的 invalid token 测试 - 用正确的路径"""
import urllib.request, urllib.error, json
import sys
sys.stdout.reconfigure(encoding='utf-8')

def call(path, method='GET', data=None, token=None, timeout=8):
    headers = {'Content-Type': 'application/json', 'Accept': 'application/json'}
    if token:
        headers['Authorization'] = f'Bearer {token}'
    body = json.dumps(data).encode('utf-8') if data else None
    req = urllib.request.Request(f'http://localhost:18081{path}', data=body, method=method, headers=headers)
    try:
        r = urllib.request.urlopen(req, timeout=timeout)
        return r.status, r.read().decode('utf-8', errors='replace')
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode('utf-8', errors='replace')

# 1. 正确 token
import pymysql
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()
conn.close()

code, body = call('/api/auth/login', 'POST', {'username': 'admin', 'password': 'admin123456'})
print(f'admin 登录: HTTP {code}')
token = json.loads(body)['data']['token'] if json.loads(body).get('success') else None

print()
print('--- 各种 token 测试 /api/users/me ---')
test_tokens = [
    ('正确 token', token),
    ('乱写的 token', 'invalid.token.xxxx'),
    ('空 token', ''),
    ('格式错误 token', '12345'),
    ('JWT 格式但乱写', 'eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ4eHgifQ.fake'),
    ('None token', None),
]
for name, t in test_tokens:
    code, body = call('/api/users/me', token=t)
    short_body = body[:120] if body else ''
    print(f'  {name:<20} -> HTTP {code:3d}  {short_body}')

# 测试 404 路径
print()
print('--- 404 路径测试 ---')
for path in ['/api/nonexistent', '/api/auth/notexist', '/random/path']:
    code, body = call(path)
    print(f'  {path:<25} -> HTTP {code:3d}  {body[:120]}')
