"""Diagnose the 401 issue after re-login"""
import sys
import json
import time
import urllib.request
import urllib.error
import pymysql
import redis

sys.stdout.reconfigure(encoding='utf-8')

BASE = 'http://localhost:18081'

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

# Clean Redis first
r = redis.Redis(host='localhost', port=16379, decode_responses=True)
for p in ['rate_limit:*', 'login:*', 'password:reset:*', 'user:password:changed:*', 'token:blacklist:*']:
    keys = r.keys(p)
    if keys:
        r.delete(*keys)
print("[OK] Redis cleaned")

# Unlock users
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456',
                       database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0 WHERE enabled=1")
conn.commit()
print(f"[OK] Users unlocked")

# Step 1: Login as student
code, body, ms = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
print(f"\n1. Login: HTTP {code}, {ms:.0f}ms")
d = json.loads(body)
token1 = d['data']['token'] if d.get('success') else None
print(f"   token1: {token1[:30] if token1 else 'NONE'}...")

# Step 2: Verify token
code, body, ms = call('/api/users/me', token=token1)
print(f"\n2. Verify token1: HTTP {code}, {ms:.0f}ms")
print(f"   Body: {body[:150]}")

# Step 3: Logout
code, body, ms = call('/api/auth/logout', 'POST', token=token1)
print(f"\n3. Logout: HTTP {code}, {ms:.0f}ms")
print(f"   Body: {body[:150]}")

# Step 4: Verify token invalid
code, body, ms = call('/api/users/me', token=token1)
print(f"\n4. Token1 after logout: HTTP {code}, {ms:.0f}ms")

# Check blacklist
blacklist_keys = r.keys('token:blacklist:*')
print(f"   Blacklist keys: {len(blacklist_keys)}")
for k in blacklist_keys[:3]:
    print(f"     {k[:80]}...")

# Step 5: Re-login
code, body, ms = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
print(f"\n5. Re-login: HTTP {code}, {ms:.0f}ms")
d = json.loads(body) if code == 200 else None
token2 = d['data']['token'] if d and d.get('success') else None
print(f"   token2: {token2[:30] if token2 else 'NONE'}...")
print(f"   Same as token1: {token1 == token2}")
print(f"   Body: {body[:300]}")

# Step 6: Verify token2 immediately
if token2:
    code, body, ms = call('/api/users/me', token=token2)
    print(f"\n6. Verify token2: HTTP {code}, {ms:.0f}ms")
    print(f"   Body: {body[:200]}")

# Step 7: Try admin endpoint with token2
if token2:
    code, body, ms = call('/api/admin/users', token=token2)
    print(f"\n7. Admin endpoint with token2: HTTP {code}, {ms:.0f}ms")
    print(f"   Body: {body[:200]}")

# Step 8: Try wrong-questions with token2
if token2:
    code, body, ms = call('/api/wrong-questions/list', token=token2)
    print(f"\n8. Wrong questions with token2: HTTP {code}, {ms:.0f}ms")
    print(f"   Body: {body[:200]}")

# Step 9: Try analytics with token2
if token2:
    code, body, ms = call('/api/analytics/student/report', token=token2)
    print(f"\n9. Analytics with token2: HTTP {code}, {ms:.0f}ms")
    print(f"   Body: {body[:200]}")

# Step 10: Try notifications with token2
if token2:
    code, body, ms = call('/api/notifications/messages', token=token2)
    print(f"\n10. Notifications with token2: HTTP {code}, {ms:.0f}ms")
    print(f"   Body: {body[:200]}")

# Cleanup
conn.close()
