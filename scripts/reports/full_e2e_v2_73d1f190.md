# Comprehensive Functional Test Report

**Test Time**: 2026-06-06 14:18:46  
**Test Tag**: 73d1f190  
**Backend**: http://localhost:18081

## 1. Summary

| Metric | Value |
|------|------|
| Total Cases | 56 |
| Passed | 47 (83.9%) |
| Failed | 9 (16.1%) |
| Total Elapsed | 2182ms |
| Avg Elapsed | 39ms/case |

## 2. Module Statistics

| Module | Cases | Pass | Fail | Pass Rate |
|------|------|------|------|------|
| Other | 9 | 9 | 0 | 100% |
| Auth & Permission | 10 | 10 | 0 | 100% |
| User Mgmt | 7 | 6 | 1 | 86% |
| Course/Class | 10 | 6 | 4 | 60% |
| Question Bank | 9 | 7 | 2 | 78% |
| Wrong Question | 10 | 8 | 2 | 80% |
| Exam | 1 | 1 | 0 | 100% |

## 3. Detailed Results

| ID | Test Case | Steps | Expected | HTTP | Actual | Time(ms) | Status | Notes |
|----|------|------|------|------|------|------|------|------|
| TC-001 | Student login (yangchanglin/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 124.1 | PASS |  |
| TC-002 | Teacher login (zhanghao/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 98.8 | PASS |  |
| TC-003 | Wrong password rejected | POST /api/auth/login (wrong pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 93.7 | PASS |  |
| TC-004 | Nonexistent user rejected | POST /api/auth/login (no user) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 42.2 | PASS |  |
| TC-005 | Empty body rejected | POST /api/auth/login (empty) | HTTP 400 | 400 | {"success":false,"code":400,"message":"password: 不能为空; username: 不能为空","data":nu | 3.2 | PASS |  |
| TC-006 | Student self-registration | POST /api/auth/register | HTTP 200 | 200 | {"success":true,"code":200,"message":"注册成功","data":{"id":438,"username":"test_re | 76.3 | PASS |  |
| TC-007 | Short password registration rejected | POST /api/auth/register (short pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"password: 密码至少6位，需包含字母和数字","data":null} | 4.1 | PASS |  |
| TC-008 | Invalid token rejected | GET /api/users/me (bad token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 2.2 | PASS |  |
| TC-009 | Missing token rejected | GET /api/users/me (no token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 14.1 | PASS |  |
| TC-010 | Valid token returns user | GET /api/users/me | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":7,"username":"yangchang | 15.1 | PASS |  |
| TC-011 | User logout | POST /api/auth/logout | HTTP 200 | 200 | {"success":true,"code":200,"message":"登出成功","data":null} | 15.3 | PASS |  |
| TC-012 | Token invalid after logout | GET /api/users/me (after logout) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 3.9 | PASS |  |
| TC-013 | Student access admin endpoint -> 403 | GET /api/admin/users (student) | HTTP 403 | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 11.7 | PASS |  |
| TC-014 | Student update own profile | PUT /api/users/me | HTTP 200 | 200 | {"success":true,"code":200,"message":"更新成功","data":{"id":7,"username":"yangchang | 41.0 | PASS |  |
| TC-015 | Teacher access admin endpoint -> 403 | GET /api/admin/users (teacher) | HTTP 403 | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 18.0 | PASS |  |
| TC-016 | Teacher create course | POST /api/courses | HTTP 200 + course | 200 | {"success":true,"code":200,"message":"课程创建成功","data":{"id":170,"name":"TestCours | 59.5 | PASS |  |
| TC-017 | List courses | GET /api/courses | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":170,"name":"TestCourse | 21.1 | PASS |  |
| TC-018 | Get course detail | GET /api/courses/170 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":170,"name":"TestCourse_ | 20.3 | PASS |  |
| TC-019 | Update course | PUT /api/courses/170 | HTTP 200 | 200 | {"success":true,"code":200,"message":"课程更新成功","data":{"id":170,"name":"TestCours | 32.2 | PASS |  |
| TC-020 | Teacher create class | POST /api/classes | HTTP 200 + class | 200 | {"success":true,"code":200,"message":"班级创建成功","data":{"id":126,"name":"TestClass | 40.8 | PASS | data: {'id': 126, 'name': 'TestClass_73d1f190', 'code': 'CL7 |
| TC-021 | List classes | GET /api/classes | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":126,"name":"TestClass_ | 21.4 | PASS |  |
| TC-022 | Delete course (cleanup) | DELETE /api/courses/170 | HTTP 200 | 200 | {"success":true,"code":200,"message":"课程删除成功","data":null} | 70.9 | PASS |  |
| TC-023 | List questions (paginated) | GET /api/questions?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":169,"type":"PROGRAMMIN | 32.2 | PASS |  |
| TC-024 | Teacher create question | POST /api/questions | HTTP 200 + question | 400 | {"success":false,"code":400,"message":"选择题必须提供选项","data":null} | 51.4 | FAIL | data: None |
| TC-027 | Student favorite question | POST /api/questions/162/favorite | HTTP 200 | 200 | {"success":true,"code":200,"message":"题目收藏成功","data":null} | 41.0 | PASS |  |
| TC-028 | List favorite questions | GET /api/questions/favorites | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":162,"type":"MULTIPLE_C | 16.9 | PASS |  |
| TC-030 | Student wrong-question list | GET /api/wrong-questions/list | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":169,"type":"PROGRAMMIN | 33.5 | PASS |  |
| TC-031 | Student wrong-question count | GET /api/wrong-questions/count | HTTP 200 + count | 200 | {"success":true,"code":200,"message":"操作成功","data":{"count":35}} | 33.4 | PASS |  |
| TC-032 | Knowledge point analysis | GET /api/wrong-questions/knowledge-point-analysis | HTTP 200 + analysis | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"wrongCount":4,"priority":4 | 25.7 | PASS |  |
| TC-033 | Teacher create exam | POST /api/exams | HTTP 200 + exam | 200 | {"success":true,"code":200,"message":"考试创建成功","data":{"id":179,"name":"TestExam_ | 64.7 | PASS | data: {'id': 179, 'name': 'TestExam_73d1f190', 'mode': 'FIXE |
| TC-034 | List exams | GET /api/exams?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":179,"name":"TestExam_7 | 28.3 | PASS |  |
| TC-035 | Get exam detail | GET /api/exams/179 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":179,"name":"TestExam_73 | 28.1 | PASS |  |
| TC-036 | Add question to exam | POST /api/exams/179/questions | HTTP 200 | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 19.1 | FAIL |  |
| TC-037 | Add student to exam | POST /api/exams/179/students | HTTP 200 | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 27.4 | FAIL |  |
| TC-038 | Publish exam | POST /api/exams/179/publish | HTTP 200 | 400 | {"success":false,"code":400,"message":"固定组卷必须先选题","data":null} | 30.7 | FAIL | {"success":false,"code":400,"message":"固定组卷必须先选题","data":nul |
| TC-039 | Teacher create homework | POST /api/homework | HTTP 200 + homework | 400 | {"success":false,"code":400,"message":"endAt: 结束时间不能为空; startAt: 开始时间不能为空; name: | 32.5 | FAIL | data: None |
| TC-040 | List homework | GET /api/homework?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":90,"name":"111","cours | 22.8 | PASS |  |
| TC-042 | Run code (Java Hello) | POST /api/practice/run | HTTP 200 + result | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 25.6 | FAIL | data: None |
| TC-043 | Submit code | POST /api/practice/submit | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"success":true,"status":"答案错 | 88.2 | PASS |  |
| TC-044 | Compile error handling | POST /api/practice/run (bad code) | HTTP 200/400 | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 45.0 | FAIL |  |
| TC-045 | Student notification list | GET /api/notifications/messages?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":1003,"title":"成绩发布通知", | 31.5 | PASS |  |
| TC-046 | Unread count | GET /api/notifications/unread-count | HTTP 200 + count | 200 | {"success":true,"code":200,"message":"操作成功","data":{"count":0}} | 18.8 | PASS |  |
| TC-047 | Mark all read | POST /api/notifications/messages/read-all | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":null} | 43.3 | PASS |  |
| TC-048 | System announcements | GET /api/notifications/announcements | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[]} | 17.2 | PASS |  |
| TC-049 | Student personal report | GET /api/analytics/student/report | HTTP 200 + report | 200 | {"success":true,"code":200,"message":"获取学习报告成功","data":{"userId":7,"username":"y | 161.6 | PASS |  |
| TC-050 | Teacher overview | GET /api/analytics/overview | HTTP 200 + overview | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 36.7 | FAIL |  |
| TC-051 | Score trend | GET /api/analytics/score-trend | HTTP 200 + trend | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"date":"2026-05-08","score" | 25.6 | PASS |  |
| TC-052 | Difficulty distribution | GET /api/analytics/difficulty-distribution | HTTP 200 + dist | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 34.3 | FAIL |  |
| TC-053 | Weekly activity | GET /api/analytics/weekly-activity | HTTP 200 + activity | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"date":"2026-05-31","count" | 26.7 | PASS |  |
| TC-054 | Personalized recommendation | GET /api/recommendations/personalized | HTTP 200 + recs | 200 | {"success":true,"code":200,"message":"操作成功","data":{"weakKnowledgePoints":[{"kno | 117.4 | PASS |  |
| TC-055 | Practice paper recommendation | GET /api/recommendations/practice-paper | HTTP 200 + paper | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":1,"type":"PROGRAMMING" | 48.2 | PASS |  |
| TC-056 | Non-existent path -> 404 | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 16.8 | PASS |  |
| TC-057 | Rate limit 10/min | POST /api/auth/login x 11 | first 10: 400, 11th: 429 | 429 | {"success":false,"code":429,"message":"请求过于频繁，请稍后再试","data":null} | 5.5 | PASS | sequence: [400, 400, 400, 400, 400, 400, 400, 400, 400, 400, |
| TC-058 | 5 wrong passwords -> account lock | POST /api/auth/login x 5 | 5x400 + locked | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 81.3 | PASS | fail_count=5 locked_until=2026-06-06 14:48:47 |
| TC-059 | Business exception HTTP status | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 38.1 | PASS |  |
| TC-060 | Unauthorized -> 401 | GET /api/users/me (no token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 2.8 | PASS |  |

## 4. Failed Cases Analysis

### TC-024 Teacher create question

- **Steps**: POST /api/questions
- **Expected**: HTTP 200 + question
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"选择题必须提供选项","data":null}`
- **Elapsed**: 51.4ms
- **Issue**: data: None

### TC-036 Add question to exam

- **Steps**: POST /api/exams/179/questions
- **Expected**: HTTP 200
- **HTTP Status**: 500
- **Actual Response**: `{"success":false,"code":500,"message":"服务器内部错误","data":null}`
- **Elapsed**: 19.1ms

### TC-037 Add student to exam

- **Steps**: POST /api/exams/179/students
- **Expected**: HTTP 200
- **HTTP Status**: 500
- **Actual Response**: `{"success":false,"code":500,"message":"服务器内部错误","data":null}`
- **Elapsed**: 27.4ms

### TC-038 Publish exam

- **Steps**: POST /api/exams/179/publish
- **Expected**: HTTP 200
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"固定组卷必须先选题","data":null}`
- **Elapsed**: 30.7ms
- **Issue**: {"success":false,"code":400,"message":"固定组卷必须先选题","data":null}

### TC-039 Teacher create homework

- **Steps**: POST /api/homework
- **Expected**: HTTP 200 + homework
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"endAt: 结束时间不能为空; startAt: 开始时间不能为空; name: 作业名称不能为空","data":null}`
- **Elapsed**: 32.5ms
- **Issue**: data: None

### TC-042 Run code (Java Hello)

- **Steps**: POST /api/practice/run
- **Expected**: HTTP 200 + result
- **HTTP Status**: 500
- **Actual Response**: `{"success":false,"code":500,"message":"服务器内部错误","data":null}`
- **Elapsed**: 25.6ms
- **Issue**: data: None

### TC-044 Compile error handling

- **Steps**: POST /api/practice/run (bad code)
- **Expected**: HTTP 200/400
- **HTTP Status**: 500
- **Actual Response**: `{"success":false,"code":500,"message":"服务器内部错误","data":null}`
- **Elapsed**: 45.0ms

### TC-050 Teacher overview

- **Steps**: GET /api/analytics/overview
- **Expected**: HTTP 200 + overview
- **HTTP Status**: 403
- **Actual Response**: `{"success":false,"code":403,"message":"权限不足","data":null}`
- **Elapsed**: 36.7ms

### TC-052 Difficulty distribution

- **Steps**: GET /api/analytics/difficulty-distribution
- **Expected**: HTTP 200 + dist
- **HTTP Status**: 403
- **Actual Response**: `{"success":false,"code":403,"message":"权限不足","data":null}`
- **Elapsed**: 34.3ms

