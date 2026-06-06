import urllib.request, json
attempts = [
    ('admin', 'admin123456'),
    ('admin', 'admin123'),
    ('admin', 'admin'),
    ('teststu', 'test123'),
    ('teststu', '123456'),
    ('teststu', 'teststu123'),
    ('yycl', '123456'),
    ('yycl', 'yycl123'),
    ('teacher', '123456'),
]
for u, p in attempts:
    body = json.dumps({'username': u, 'password': p}).encode('utf-8')
    req = urllib.request.Request(
        'http://localhost:18081/api/auth/login',
        data=body, method='POST',
        headers={'Content-Type': 'application/json'}
    )
    try:
        r = urllib.request.urlopen(req, timeout=3)
        data = json.loads(r.read().decode())
        if data.get('success'):
            print(f'{u}/{p}: OK token-len={len(data["data"]["token"])}')
        else:
            msg = data.get('message', '?')
            print(f'{u}/{p}: FAIL - {msg}')
    except Exception as e:
        print(f'{u}/{p}: ERR - {e}')
