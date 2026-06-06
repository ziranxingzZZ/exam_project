"""完整 E2E 测试：登录 → 调用新增的 homework/students 接口"""
import urllib.request, urllib.error, json

def call(url, data=None, token=None):
    headers = {'Content-Type': 'application/json'}
    if token:
        headers['Authorization'] = f'Bearer {token}'
    body = json.dumps(data).encode('utf-8') if data else None
    req = urllib.request.Request(url, data=body, method='POST' if data else 'GET', headers=headers)
    try:
        r = urllib.request.urlopen(req, timeout=8)
        return r.status, r.read().decode('utf-8')
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode('utf-8')

# 1. 管理员登录（admin / 通用密码由 AdminBootstrap 生成）
status, body = call('http://localhost:18081/api/auth/login',
                    {'username': 'admin', 'password': 'admin123456'})
print(f'admin 登录: HTTP {status}')
data = json.loads(body)
if data.get('success'):
    token = data.get('data', {}).get('token') or data.get('token')
    print(f'  token 长度: {len(token)}')
    # 2. 列出作业 1 的学生
    status, body = call('http://localhost:18081/api/homework/1/students', token=token)
    print(f'GET /api/homework/1/students: HTTP {status}')
    print(f'  body: {body[:500]}')
else:
    print(f'  失败: {data}')
