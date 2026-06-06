"""Quick connectivity test"""
import sys
import json
import urllib.request
import urllib.error

sys.stdout.reconfigure(encoding='utf-8')

BASE = 'http://localhost:18081'

def call(path, method='GET', data=None, token=None, timeout=8):
    headers = {'Content-Type': 'application/json', 'Accept': 'application/json'}
    if token:
        headers['Authorization'] = f'Bearer {token}'
    body = json.dumps(data, ensure_ascii=False).encode('utf-8') if data is not None else None
    req = urllib.request.Request(f'{BASE}{path}', data=body, method=method, headers=headers)
    try:
        resp = urllib.request.urlopen(req, timeout=timeout)
        return resp.status, resp.read().decode('utf-8')
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode('utf-8')
    except Exception as e:
        return 0, str(e)

# 1. Login
code, body = call('/api/auth/login', 'POST', {'username': 'yangchanglin', 'password': '123456'})
print(f"Login: HTTP {code}")
data = json.loads(body)
token = data.get('data', {}).get('token') if data.get('success') else None
print(f"Token: {token[:30] if token else 'NONE'}...")
print(f"User: {data.get('data', {}).get('user', {}).get('username') if data.get('success') else 'NONE'}")

# 2. Use token
if token:
    code, body = call('/api/users/me', token=token)
    print(f"\n/users/me: HTTP {code}")
    print(f"Body: {body[:300]}")

    # 3. Wrong questions
    code, body = call('/api/wrong-questions/list', token=token)
    print(f"\nwrong-questions/list: HTTP {code}")
    print(f"Body: {body[:300]}")

    # 4. Analytics
    code, body = call('/api/analytics/student/report', token=token)
    print(f"\nanalytics/student/report: HTTP {code}")
    print(f"Body: {body[:300]}")

    # 5. Notifications
    code, body = call('/api/notifications/messages', token=token)
    print(f"\nnotifications/messages: HTTP {code}")
    print(f"Body: {body[:300]}")
