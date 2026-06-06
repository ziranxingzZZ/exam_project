"""
测试 BUG-2026-001 修复效果 - HTTP 状态码
"""
import sys
sys.stdout.reconfigure(encoding='utf-8')
import urllib.request, urllib.error, json

# 清理 Redis rate limit
import redis
r = redis.Redis(host='localhost', port=16379)
for k in r.keys('rate_limit*'):
    r.delete(k)

# 测试 1: 不存在的路径 - 应该返回 404
print("=" * 80)
print("测试 1: GET /api/auth/notexist - 应该返回 404")
print("=" * 80)
try:
    resp = urllib.request.urlopen('http://localhost:18081/api/auth/notexist', timeout=3)
    print(f"HTTP {resp.status} (期望 404)")
    body = resp.read().decode()
    print(f"Body: {body[:300]}")
except urllib.error.HTTPError as e:
    print(f"HTTP {e.code} (期望 404) ✓")
    print(f"Body: {e.read().decode()[:300]}")
except Exception as e:
    print(f"异常: {e}")

# 测试 2: 不存在的接口 - 应该返回 404
print()
print("=" * 80)
print("测试 2: GET /api/practice/notexist - 应该返回 404")
print("=" * 80)
try:
    resp = urllib.request.urlopen('http://localhost:18081/api/practice/notexist', timeout=3)
    print(f"HTTP {resp.status} (期望 404)")
    body = resp.read().decode()
    print(f"Body: {body[:300]}")
except urllib.error.HTTPError as e:
    print(f"HTTP {e.code} (期望 404) ✓")
    print(f"Body: {e.read().decode()[:300]}")
except Exception as e:
    print(f"异常: {e}")

# 测试 3: 登录失败 - 应该返回 400
print()
print("=" * 80)
print("测试 3: 错误密码登录 - 应该返回 400")
print("=" * 80)
body = json.dumps({'username': 'nonexistent_user_xyz', 'password': 'wrong'}).encode('utf-8')
req = urllib.request.Request('http://localhost:18081/api/auth/login', data=body, method='POST',
                              headers={'Content-Type': 'application/json'})
try:
    resp = urllib.request.urlopen(req, timeout=3)
    print(f"HTTP {resp.status} (期望 400)")
    body = resp.read().decode()
    print(f"Body: {body[:300]}")
except urllib.error.HTTPError as e:
    print(f"HTTP {e.code} (期望 400) ✓")
    print(f"Body: {e.read().decode()[:300]}")
except Exception as e:
    print(f"异常: {e}")

# 测试 4: 限流 - 第 11 次应该返回 429
print()
print("=" * 80)
print("测试 4: 限流测试 - 11 次登录尝试")
print("=" * 80)
# 清理限流
for k in r.keys('rate_limit*'):
    r.delete(k)

for i in range(11):
    body = json.dumps({'username': f'test_user_{i}', 'password': 'x'}).encode('utf-8')
    req = urllib.request.Request('http://localhost:18081/api/auth/login', data=body, method='POST',
                                  headers={'Content-Type': 'application/json'})
    try:
        resp = urllib.request.urlopen(req, timeout=3)
        status = resp.status
        body = resp.read().decode()
        code_in_body = json.loads(body).get('code', 'N/A') if body else 'N/A'
        print(f"  第{i+1:2d}次: HTTP {status} (body code: {code_in_body})")
    except urllib.error.HTTPError as e:
        body = e.read().decode()
        try:
            code_in_body = json.loads(body).get('code', 'N/A')
        except:
            code_in_body = 'N/A'
        print(f"  第{i+1:2d}次: HTTP {e.code} (body code: {code_in_body})")
    except Exception as e:
        print(f"  第{i+1:2d}次: 异常: {e}")
