# Comprehensive Functional Test Report

**Test Time**: 2026-06-06 14:25:48  
**Test Tag**: f323ebc6  
**Backend**: http://localhost:18081

## 1. Summary

| Metric | Value |
|------|------|
| Total Cases | 56 |
| Passed | 50 (89.3%) |
| Failed | 6 (10.7%) |
| Total Elapsed | 1987ms |
| Avg Elapsed | 35ms/case |

## 2. Module Statistics

| Module | Cases | Pass | Fail | Pass Rate |
|------|------|------|------|------|
| Other | 9 | 9 | 0 | 100% |
| Auth & Permission | 10 | 10 | 0 | 100% |
| User Mgmt | 7 | 6 | 1 | 86% |
| Course/Class | 10 | 7 | 3 | 70% |
| Question Bank | 9 | 7 | 2 | 78% |
| Wrong Question | 10 | 10 | 0 | 100% |
| Exam | 1 | 1 | 0 | 100% |

## 3. Detailed Results

| ID | Test Case | Steps | Expected | HTTP | Actual | Time(ms) | Status | Notes |
|----|------|------|------|------|------|------|------|------|
| TC-001 | Student login (yangchanglin/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 138.7 | PASS |  |
| TC-002 | Teacher login (zhanghao/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 88.8 | PASS |  |
| TC-003 | Wrong password rejected | POST /api/auth/login (wrong pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 90.2 | PASS |  |
| TC-004 | Nonexistent user rejected | POST /api/auth/login (no user) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 17.6 | PASS |  |
| TC-005 | Empty body rejected | POST /api/auth/login (empty) | HTTP 400 | 400 | {"success":false,"code":400,"message":"password: 不能为空; username: 不能为空","data":nu | 21.1 | PASS |  |
| TC-006 | Student self-registration | POST /api/auth/register | HTTP 200 | 200 | {"success":true,"code":200,"message":"注册成功","data":{"id":441,"username":"test_re | 85.6 | PASS |  |
| TC-007 | Short password registration rejected | POST /api/auth/register (short pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"password: 密码至少6位，需包含字母和数字","data":null} | 3.0 | PASS |  |
| TC-008 | Invalid token rejected | GET /api/users/me (bad token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 14.2 | PASS |  |
| TC-009 | Missing token rejected | GET /api/users/me (no token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 1.6 | PASS |  |
| TC-010 | Valid token returns user | GET /api/users/me | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":7,"username":"yangchang | 16.0 | PASS |  |
| TC-011 | User logout | POST /api/auth/logout | HTTP 200 | 200 | {"success":true,"code":200,"message":"登出成功","data":null} | 23.4 | PASS |  |
| TC-012 | Token invalid after logout | GET /api/users/me (after logout) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 3.2 | PASS |  |
| TC-013 | Student access admin endpoint -> 403 | GET /api/admin/users (student) | HTTP 403 | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 35.2 | PASS |  |
| TC-014 | Student update own profile | PUT /api/users/me | HTTP 200 | 200 | {"success":true,"code":200,"message":"更新成功","data":{"id":7,"username":"yangchang | 27.8 | PASS |  |
| TC-015 | Teacher access admin endpoint -> 403 | GET /api/admin/users (teacher) | HTTP 403 | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 14.9 | PASS |  |
| TC-016 | Teacher create course | POST /api/courses | HTTP 200 + course | 200 | {"success":true,"code":200,"message":"课程创建成功","data":{"id":173,"name":"TestCours | 39.6 | PASS |  |
| TC-017 | List courses | GET /api/courses | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":173,"name":"TestCourse | 27.3 | PASS |  |
| TC-018 | Get course detail | GET /api/courses/173 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":173,"name":"TestCourse_ | 19.3 | PASS |  |
| TC-019 | Update course | PUT /api/courses/173 | HTTP 200 | 200 | {"success":true,"code":200,"message":"课程更新成功","data":{"id":173,"name":"TestCours | 29.8 | PASS |  |
| TC-020 | Teacher create class | POST /api/classes | HTTP 200 + class | 200 | {"success":true,"code":200,"message":"班级创建成功","data":{"id":129,"name":"TestClass | 53.7 | PASS | data: {'id': 129, 'name': 'TestClass_f323ebc6', 'code': 'CLF |
| TC-021 | List classes | GET /api/classes | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":129,"name":"TestClass_ | 27.9 | PASS |  |
| TC-022 | Delete course (cleanup) | DELETE /api/courses/173 | HTTP 200 | 200 | {"success":true,"code":200,"message":"课程删除成功","data":null} | 88.1 | PASS |  |
| TC-023 | List questions (paginated) | GET /api/questions?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":169,"type":"PROGRAMMIN | 36.5 | PASS |  |
| TC-024 | Teacher create question | POST /api/questions | HTTP 200 + question | 400 | {"success":false,"code":400,"message":"选择题必须提供选项","data":null} | 24.3 | FAIL | data: None |
| TC-027 | Student favorite question | POST /api/questions/162/favorite | HTTP 200 | 200 | {"success":true,"code":200,"message":"题目收藏成功","data":null} | 37.9 | PASS |  |
| TC-028 | List favorite questions | GET /api/questions/favorites | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":162,"type":"MULTIPLE_C | 13.8 | PASS |  |
| TC-030 | Student wrong-question list | GET /api/wrong-questions/list | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":169,"type":"PROGRAMMIN | 22.9 | PASS |  |
| TC-031 | Student wrong-question count | GET /api/wrong-questions/count | HTTP 200 + count | 200 | {"success":true,"code":200,"message":"操作成功","data":{"count":35}} | 21.3 | PASS |  |
| TC-032 | Knowledge point analysis | GET /api/wrong-questions/knowledge-point-analysis | HTTP 200 + analysis | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"wrongCount":4,"priority":4 | 44.4 | PASS |  |
| TC-033 | Teacher create exam | POST /api/exams | HTTP 200 + exam | 200 | {"success":true,"code":200,"message":"考试创建成功","data":{"id":182,"name":"TestExam_ | 26.4 | PASS | data: {'id': 182, 'name': 'TestExam_f323ebc6', 'mode': 'FIXE |
| TC-034 | List exams | GET /api/exams?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":182,"name":"TestExam_f | 18.6 | PASS |  |
| TC-035 | Get exam detail | GET /api/exams/182 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":182,"name":"TestExam_f3 | 19.3 | PASS |  |
| TC-036 | Add question to exam | PUT /api/exams/182/questions | HTTP 200 | 400 | {"success":false,"code":400,"message":"questions: 不能为空","data":null} | 31.7 | FAIL |  |
| TC-037 | Add student to exam | PUT /api/exams/182/students | HTTP 200 | 200 | {"success":true,"code":200,"message":"学生设置成功","data":null} | 31.9 | PASS |  |
| TC-038 | Publish exam | POST /api/exams/182/publish | HTTP 200 | 400 | {"success":false,"code":400,"message":"固定组卷必须先选题","data":null} | 44.7 | FAIL | {"success":false,"code":400,"message":"固定组卷必须先选题","data":nul |
| TC-039 | Teacher create homework | POST /api/homework | HTTP 200 + homework | 400 | {"success":false,"code":400,"message":"请求体格式错误","data":null} | 11.9 | FAIL | data: None |
| TC-040 | List homework | GET /api/homework?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":90,"name":"111","cours | 14.8 | PASS |  |
| TC-042 | Run code (Java Hello) | POST /api/practice/run | HTTP 200 + result | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 53.4 | FAIL | data: None |
| TC-043 | Submit code | POST /api/practice/submit | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"success":true,"status":"答案错 | 62.1 | PASS |  |
| TC-044 | Compile error handling | POST /api/practice/run (bad code) | HTTP 200/400 | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 17.5 | FAIL |  |
| TC-045 | Student notification list | GET /api/notifications/messages?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":1003,"title":"成绩发布通知", | 38.5 | PASS |  |
| TC-046 | Unread count | GET /api/notifications/unread-count | HTTP 200 + count | 200 | {"success":true,"code":200,"message":"操作成功","data":{"count":0}} | 14.3 | PASS |  |
| TC-047 | Mark all read | POST /api/notifications/messages/read-all | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":null} | 15.5 | PASS |  |
| TC-048 | System announcements | GET /api/notifications/announcements | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[]} | 28.9 | PASS |  |
| TC-049 | Student personal report | GET /api/analytics/student/report | HTTP 200 + report | 200 | {"success":true,"code":200,"message":"获取学习报告成功","data":{"userId":7,"username":"y | 110.4 | PASS |  |
| TC-050 | Student overview | GET /api/analytics/overview | HTTP 200 + overview | 200 | {"success":true,"code":200,"message":"操作成功","data":{"totalQuestions":163,"todayS | 47.7 | PASS |  |
| TC-051 | Score trend | GET /api/analytics/score-trend | HTTP 200 + trend | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"date":"2026-05-08","score" | 11.9 | PASS |  |
| TC-052 | Difficulty distribution | GET /api/analytics/difficulty-distribution | HTTP 200 + dist | 200 | {"success":true,"code":200,"message":"操作成功","data":{"total":{"EASY":99,"MEDIUM": | 41.3 | PASS |  |
| TC-053 | Weekly activity | GET /api/analytics/weekly-activity | HTTP 200 + activity | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"date":"2026-05-31","count" | 35.6 | PASS |  |
| TC-054 | Personalized recommendation | GET /api/recommendations/personalized | HTTP 200 + recs | 200 | {"success":true,"code":200,"message":"操作成功","data":{"weakKnowledgePoints":[{"kno | 58.6 | PASS |  |
| TC-055 | Practice paper recommendation | GET /api/recommendations/practice-paper | HTTP 200 + paper | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":1,"type":"PROGRAMMING" | 16.9 | PASS |  |
| TC-056 | Non-existent path -> 404 | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 27.6 | PASS |  |
| TC-057 | Rate limit 10/min | POST /api/auth/login x 11 | first 10: 400, 11th: 429 | 429 | {"success":false,"code":429,"message":"请求过于频繁，请稍后再试","data":null} | 22.4 | PASS | sequence: [400, 400, 400, 400, 400, 400, 400, 400, 400, 400, |
| TC-058 | 5 wrong passwords -> account lock | POST /api/auth/login x 5 | 5x400 + locked | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 79.3 | PASS | fail_count=5 locked_until=2026-06-06 14:55:48 |
| TC-059 | Business exception HTTP status | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 11.5 | PASS |  |
| TC-060 | Unauthorized -> 401 | GET /api/users/me (no token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 26.3 | PASS |  |

## 4. Failed Cases Analysis

### TC-024 Teacher create question

- **Steps**: POST /api/questions
- **Expected**: HTTP 200 + question
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"选择题必须提供选项","data":null}`
- **Elapsed**: 24.3ms
- **Issue**: data: None

### TC-036 Add question to exam

- **Steps**: PUT /api/exams/182/questions
- **Expected**: HTTP 200
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"questions: 不能为空","data":null}`
- **Elapsed**: 31.7ms

### TC-038 Publish exam

- **Steps**: POST /api/exams/182/publish
- **Expected**: HTTP 200
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"固定组卷必须先选题","data":null}`
- **Elapsed**: 44.7ms
- **Issue**: {"success":false,"code":400,"message":"固定组卷必须先选题","data":null}

### TC-039 Teacher create homework

- **Steps**: POST /api/homework
- **Expected**: HTTP 200 + homework
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"请求体格式错误","data":null}`
- **Elapsed**: 11.9ms
- **Issue**: data: None

### TC-042 Run code (Java Hello)

- **Steps**: POST /api/practice/run
- **Expected**: HTTP 200 + result
- **HTTP Status**: 500
- **Actual Response**: `{"success":false,"code":500,"message":"服务器内部错误","data":null}`
- **Elapsed**: 53.4ms
- **Issue**: data: None

### TC-044 Compile error handling

- **Steps**: POST /api/practice/run (bad code)
- **Expected**: HTTP 200/400
- **HTTP Status**: 500
- **Actual Response**: `{"success":false,"code":500,"message":"服务器内部错误","data":null}`
- **Elapsed**: 17.5ms

