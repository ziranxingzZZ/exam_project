"""
调试 - 测试创建接口的实际请求格式
"""
import sys, json, urllib.request, urllib.error
sys.stdout.reconfigure(encoding='utf-8')

# 登录教师
body = json.dumps({'username': 'zhanghao', 'password': '123456'}).encode()
req = urllib.request.Request('http://localhost:18081/api/auth/login', data=body, headers={'Content-Type': 'application/json'})
d = json.loads(urllib.request.urlopen(req).read())
teacher_token = d['data']['token']

def try_post(path, data, name):
    body = json.dumps(data).encode()
    req = urllib.request.Request(f'http://localhost:18081{path}', data=body, method='POST',
                                  headers={'Content-Type': 'application/json', 'Authorization': 'Bearer ' + teacher_token})
    try:
        r = urllib.request.urlopen(req)
        print(f'{name}: {r.status} {r.read().decode()[:200]}')
    except urllib.error.HTTPError as e:
        print(f'{name}: {e.code} {e.read().decode()[:300]}')

# 试创建班级（不同格式）
print("=== 创建班级 ===")
try_post('/api/classes', {'name': 'TestClass', 'description': 'desc'}, 'Class basic')
try_post('/api/classes', {'name': 'TestClass', 'description': 'desc', 'courseId': 168}, 'Class with courseId')
try_post('/api/classes', {'name': 'TestClass', 'description': 'desc', 'courseId': 1}, 'Class with courseId=1')

# 试创建选择题
print("\n=== 创建选择题 ===")
try_post('/api/questions', {
    'type': 'SINGLE_CHOICE', 'difficulty': 'EASY',
    'content': '1+1=?', 'options': '["1","2","3","4"]',
    'correctAnswer': 'B', 'score': 5
}, 'Question v1')
try_post('/api/questions', {
    'type': 'SINGLE_CHOICE', 'difficulty': 'EASY',
    'content': '1+1=?', 'options': ['1', '2', '3', '4'],
    'correctAnswer': 'B', 'score': 5
}, 'Question v2 (list)')
try_post('/api/questions', {
    'questionType': 'SINGLE_CHOICE', 'difficulty': 'EASY',
    'content': '1+1=?', 'options': ['1', '2', '3', '4'],
    'correctAnswer': 'B', 'score': 5
}, 'Question v3 (questionType)')

# 试创建考试
print("\n=== 创建考试 ===")
try_post('/api/exams', {
    'name': 'Test Exam', 'durationMinutes': 60, 'totalScore': 100
}, 'Exam basic')
try_post('/api/exams', {
    'name': 'Test Exam', 'durationMinutes': 60, 'totalScore': 100,
    'startTime': '2026-06-10 09:00:00', 'endTime': '2026-06-10 11:00:00'
}, 'Exam with times')

# 查询班级
print("\n=== 查询班级列表（看实际结构）===")
req = urllib.request.Request('http://localhost:18081/api/classes',
                              headers={'Authorization': 'Bearer ' + teacher_token})
r = urllib.request.urlopen(req)
d = json.loads(r.read())
print(d)
