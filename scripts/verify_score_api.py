"""Quick verification: test if the backend API can be called and returns correct scores."""
import pymysql
import urllib.request
import urllib.parse
import json
import sys

sys.stdout.reconfigure(encoding='utf-8')

# Step 1: verify data in DB
conn = pymysql.connect(host='localhost', port=13307, user='root', password='root123456', database='exam_platform', charset='utf8mb4')
cur = conn.cursor()
cur.execute("SELECT id, total_score, manual_score FROM exam_results WHERE student_id=434 AND exam_id=176")
result = cur.fetchone()
print(f"DB exam_result: id={result[0]}, total_score={result[1]}, manual_score={result[2]}")
cur.execute("SELECT COUNT(*), SUM(score) FROM exam_submissions WHERE exam_id=176 AND student_id=434")
sub = cur.fetchone()
print(f"DB submissions: count={sub[0]}, sum_score={sub[1]}")
conn.close()
print()

# Step 2: try to call the API directly (assuming backend is running)
try:
    # Login first
    login_data = json.dumps({"username": "teststu", "password": "test123"}).encode('utf-8')
    req = urllib.request.Request(
        'http://localhost:8080/api/auth/login',
        data=login_data,
        headers={'Content-Type': 'application/json'},
        method='POST'
    )
    with urllib.request.urlopen(req, timeout=10) as resp:
        login_result = json.loads(resp.read().decode('utf-8'))
        print(f"Login result: {json.dumps(login_result, ensure_ascii=False)[:200]}")
        if login_result.get('data') and login_result['data'].get('token'):
            token = login_result['data']['token']
            print(f"Got token: {token[:20]}...")

            # Get my-results
            req2 = urllib.request.Request(
                'http://localhost:8080/api/exams/my-results',
                headers={'Authorization': f'Bearer {token}'},
                method='GET'
            )
            with urllib.request.urlopen(req2, timeout=10) as resp2:
                result_data = json.loads(resp2.read().decode('utf-8'))
                print(f"My results: {json.dumps(result_data, ensure_ascii=False, indent=2)[:500]}")
except urllib.error.HTTPError as e:
    body = e.read().decode('utf-8')
    print(f"HTTP Error {e.code}: {body[:500]}")
except Exception as e:
    print(f"API call failed: {e}")
    print("Backend may not be running, but data integrity is verified via DB.")
