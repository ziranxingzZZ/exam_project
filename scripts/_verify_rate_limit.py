"""
测试 BUG-2026-005/006 修复效果 - 限流策略与账号锁定
"""
import sys
sys.stdout.reconfigure(encoding='utf-8')
import urllib.request, urllib.error, json
import pymysql

# 清理限流和账号锁定状态
import redis
r = redis.Redis(host='localhost', port=16379)
for k in r.keys('rate_limit*'):
    r.delete(k)

conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE username IN ('teststu', 'yycl')")
conn.commit()
print("已重置测试账号状态")

# 测试: 5 次错误密码是否触发账号锁定
print()
print("=" * 80)
print("测试 5 次错误密码是否触发账号锁定 (BUG-2026-006)")
print("=" * 80)

USERNAME = 'teststu'  # 真实存在但密码是错的
WRONG_PWD = 'wrong_password_xyz'

# 先用一个真账号然后用错密码
for i in range(7):
    body = json.dumps({'username': USERNAME, 'password': WRONG_PWD}).encode('utf-8')
    req = urllib.request.Request('http://localhost:18081/api/auth/login', data=body, method='POST',
                                  headers={'Content-Type': 'application/json'})
    try:
        resp = urllib.request.urlopen(req, timeout=3)
        status = resp.status
        body = resp.read().decode()
        try:
            d = json.loads(body)
            print(f"  第{i+1}次: HTTP {status} (code={d.get('code', 'N/A')}, message={d.get('message', 'N/A')[:50]})")
        except:
            print(f"  第{i+1}次: HTTP {status} (body: {body[:100]})")
    except urllib.error.HTTPError as e:
        body = e.read().decode()
        try:
            d = json.loads(body)
            print(f"  第{i+1}次: HTTP {e.code} (code={d.get('code', 'N/A')}, message={d.get('message', 'N/A')[:50]})")
        except:
            print(f"  第{i+1}次: HTTP {e.code} (body: {body[:100]})")

# 检查账号是否被锁定
cur.execute("SELECT id, username, login_fail_count, locked_until FROM users WHERE username=%s", (USERNAME,))
row = cur.fetchone()
print()
print(f"账号状态: id={row[0]}, username={row[1]}, login_fail_count={row[2]}, locked_until={row[3]}")

# 重置
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE username=%s", (USERNAME,))
conn.commit()
print("已重置账号状态")

# 测试: 正确密码是否仍然能登录
print()
print("=" * 80)
print("测试正确密码登录 (yangchanglin/123456)")
print("=" * 80)
body = json.dumps({'username': 'yangchanglin', 'password': '123456'}).encode('utf-8')
req = urllib.request.Request('http://localhost:18081/api/auth/login', data=body, method='POST',
                              headers={'Content-Type': 'application/json'})
try:
    resp = urllib.request.urlopen(req, timeout=3)
    status = resp.status
    body = resp.read().decode()
    d = json.loads(body)
    print(f"  HTTP {status} (code={d.get('code', 'N/A')}, success={d.get('success')}, msg={d.get('message', 'N/A')[:50]})")
    if d.get('success'):
        print(f"  ✓ 正确密码可以登录")
    else:
        print(f"  ✗ 正确密码登录失败")
except urllib.error.HTTPError as e:
    print(f"  HTTP {e.code}")
    print(f"  Body: {e.read().decode()[:200]}")
