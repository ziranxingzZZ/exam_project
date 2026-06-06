# Comprehensive Functional Test Report

**Test Time**: 2026-06-06 14:24:09  
**Test Tag**: 117d566a  
**Backend**: http://localhost:18081

## 1. Summary

| Metric | Value |
|------|------|
| Total Cases | 56 |
| Passed | 31 (55.4%) |
| Failed | 25 (44.6%) |
| Total Elapsed | 1334ms |
| Avg Elapsed | 24ms/case |

## 2. Module Statistics

| Module | Cases | Pass | Fail | Pass Rate |
|------|------|------|------|------|
| Other | 9 | 9 | 0 | 100% |
| Auth & Permission | 10 | 8 | 2 | 80% |
| User Mgmt | 7 | 4 | 3 | 57% |
| Course/Class | 10 | 4 | 6 | 40% |
| Question Bank | 9 | 1 | 8 | 11% |
| Wrong Question | 10 | 4 | 6 | 40% |
| Exam | 1 | 1 | 0 | 100% |

## 3. Detailed Results

| ID | Test Case | Steps | Expected | HTTP | Actual | Time(ms) | Status | Notes |
|----|------|------|------|------|------|------|------|------|
| TC-001 | Student login (yangchanglin/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 123.7 | PASS |  |
| TC-002 | Teacher login (zhanghao/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 84.2 | PASS |  |
| TC-003 | Wrong password rejected | POST /api/auth/login (wrong pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 84.2 | PASS |  |
| TC-004 | Nonexistent user rejected | POST /api/auth/login (no user) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 15.6 | PASS |  |
| TC-005 | Empty body rejected | POST /api/auth/login (empty) | HTTP 400 | 400 | {"success":false,"code":400,"message":"username: 不能为空; password: 不能为空","data":nu | 22.9 | PASS |  |
| TC-006 | Student self-registration | POST /api/auth/register | HTTP 200 | 200 | {"success":true,"code":200,"message":"注册成功","data":{"id":440,"username":"test_re | 85.8 | PASS |  |
| TC-007 | Short password registration rejected | POST /api/auth/register (short pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"password: 密码至少6位，需包含字母和数字","data":null} | 3.4 | PASS |  |
| TC-008 | Invalid token rejected | GET /api/users/me (bad token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 26.9 | PASS |  |
| TC-009 | Missing token rejected | GET /api/users/me (no token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 1.5 | PASS |  |
| TC-010 | Valid token returns user | GET /api/users/me | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":7,"username":"yangchang | 27.8 | PASS |  |
| TC-011 | User logout | POST /api/auth/logout | HTTP 200 | 200 | {"success":true,"code":200,"message":"登出成功","data":null} | 13.6 | PASS |  |
| TC-012 | Token invalid after logout | GET /api/users/me (after logout) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 4.0 | PASS |  |
| TC-013 | Student access admin endpoint -> 403 | GET /api/admin/users (student) | HTTP 403 | 401 | {"message":"未登录或登录已过期","success":false} | 3.3 | FAIL |  |
| TC-014 | Student update own profile | PUT /api/users/me | HTTP 200 | 401 | {"message":"未登录或登录已过期","success":false} | 18.5 | FAIL |  |
| TC-015 | Teacher access admin endpoint -> 403 | GET /api/admin/users (teacher) | HTTP 403 | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 25.2 | PASS |  |
| TC-016 | Teacher create course | POST /api/courses | HTTP 200 + course | 200 | {"success":true,"code":200,"message":"课程创建成功","data":{"id":172,"name":"TestCours | 36.4 | PASS |  |
| TC-017 | List courses | GET /api/courses | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":172,"name":"TestCourse | 16.6 | PASS |  |
| TC-018 | Get course detail | GET /api/courses/172 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":172,"name":"TestCourse_ | 18.3 | PASS |  |
| TC-019 | Update course | PUT /api/courses/172 | HTTP 200 | 200 | {"success":true,"code":200,"message":"课程更新成功","data":{"id":172,"name":"TestCours | 28.7 | PASS |  |
| TC-020 | Teacher create class | POST /api/classes | HTTP 200 + class | 200 | {"success":true,"code":200,"message":"班级创建成功","data":{"id":128,"name":"TestClass | 32.6 | PASS | data: {'id': 128, 'name': 'TestClass_117d566a', 'code': 'CL1 |
| TC-021 | List classes | GET /api/classes | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":128,"name":"TestClass_ | 20.1 | PASS |  |
| TC-022 | Delete course (cleanup) | DELETE /api/courses/172 | HTTP 200 | 200 | {"success":true,"code":200,"message":"课程删除成功","data":null} | 67.9 | PASS |  |
| TC-023 | List questions (paginated) | GET /api/questions?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":169,"type":"PROGRAMMIN | 25.6 | PASS |  |
| TC-024 | Teacher create question | POST /api/questions | HTTP 200 + question | 400 | {"success":false,"code":400,"message":"选择题必须提供选项","data":null} | 23.8 | FAIL | data: None |
| TC-027 | Student favorite question | POST /api/questions/162/favorite | HTTP 200 | 401 | {"message":"未登录或登录已过期","success":false} | 3.4 | FAIL |  |
| TC-028 | List favorite questions | GET /api/questions/favorites | HTTP 200 + list | 401 | {"message":"未登录或登录已过期","success":false} | 3.6 | FAIL |  |
| TC-030 | Student wrong-question list | GET /api/wrong-questions/list | HTTP 200 + list | 401 | {"message":"未登录或登录已过期","success":false} | 3.0 | FAIL |  |
| TC-031 | Student wrong-question count | GET /api/wrong-questions/count | HTTP 200 + count | 401 | {"message":"未登录或登录已过期","success":false} | 13.7 | FAIL |  |
| TC-032 | Knowledge point analysis | GET /api/wrong-questions/knowledge-point-analysis | HTTP 200 + analysis | 401 | {"message":"未登录或登录已过期","success":false} | 15.3 | FAIL |  |
| TC-033 | Teacher create exam | POST /api/exams | HTTP 200 + exam | 200 | {"success":true,"code":200,"message":"考试创建成功","data":{"id":181,"name":"TestExam_ | 41.5 | PASS | data: {'id': 181, 'name': 'TestExam_117d566a', 'mode': 'FIXE |
| TC-034 | List exams | GET /api/exams?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":181,"name":"TestExam_1 | 18.7 | PASS |  |
| TC-035 | Get exam detail | GET /api/exams/181 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":181,"name":"TestExam_11 | 30.6 | PASS |  |
| TC-036 | Add question to exam | PUT /api/exams/181/questions | HTTP 200 | 400 | {"success":false,"code":400,"message":"questions: 不能为空","data":null} | 11.6 | FAIL |  |
| TC-037 | Add student to exam | PUT /api/exams/181/students | HTTP 200 | 200 | {"success":true,"code":200,"message":"学生设置成功","data":null} | 26.4 | PASS |  |
| TC-038 | Publish exam | POST /api/exams/181/publish | HTTP 200 | 400 | {"success":false,"code":400,"message":"固定组卷必须先选题","data":null} | 30.7 | FAIL | {"success":false,"code":400,"message":"固定组卷必须先选题","data":nul |
| TC-039 | Teacher create homework | POST /api/homework | HTTP 200 + homework | 400 | {"success":false,"code":400,"message":"请求体格式错误","data":null} | 13.9 | FAIL | data: None |
| TC-040 | List homework | GET /api/homework?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":90,"name":"111","cours | 36.3 | PASS |  |
| TC-042 | Run code (Java Hello) | POST /api/practice/run | HTTP 200 + result | 401 | {"message":"未登录或登录已过期","success":false} | 3.1 | FAIL | data: None |
| TC-043 | Submit code | POST /api/practice/submit | HTTP 200 | 401 | {"message":"未登录或登录已过期","success":false} | 3.5 | FAIL |  |
| TC-044 | Compile error handling | POST /api/practice/run (bad code) | HTTP 200/400 | 401 | {"message":"未登录或登录已过期","success":false} | 2.6 | FAIL |  |
| TC-045 | Student notification list | GET /api/notifications/messages?page=1&size=10 | HTTP 200 + list | 401 | {"message":"未登录或登录已过期","success":false} | 3.0 | FAIL |  |
| TC-046 | Unread count | GET /api/notifications/unread-count | HTTP 200 + count | 401 | {"message":"未登录或登录已过期","success":false} | 2.9 | FAIL |  |
| TC-047 | Mark all read | POST /api/notifications/messages/read-all | HTTP 200 | 401 | {"message":"未登录或登录已过期","success":false} | 3.4 | FAIL |  |
| TC-048 | System announcements | GET /api/notifications/announcements | HTTP 200 + list | 401 | {"message":"未登录或登录已过期","success":false} | 2.7 | FAIL |  |
| TC-049 | Student personal report | GET /api/analytics/student/report | HTTP 200 + report | 401 | {"message":"未登录或登录已过期","success":false} | 2.5 | FAIL |  |
| TC-050 | Student overview | GET /api/analytics/overview | HTTP 200 + overview | 401 | {"message":"未登录或登录已过期","success":false} | 25.6 | FAIL |  |
| TC-051 | Score trend | GET /api/analytics/score-trend | HTTP 200 + trend | 401 | {"message":"未登录或登录已过期","success":false} | 3.5 | FAIL |  |
| TC-052 | Difficulty distribution | GET /api/analytics/difficulty-distribution | HTTP 200 + dist | 401 | {"message":"未登录或登录已过期","success":false} | 27.2 | FAIL |  |
| TC-053 | Weekly activity | GET /api/analytics/weekly-activity | HTTP 200 + activity | 401 | {"message":"未登录或登录已过期","success":false} | 3.2 | FAIL |  |
| TC-054 | Personalized recommendation | GET /api/recommendations/personalized | HTTP 200 + recs | 401 | {"message":"未登录或登录已过期","success":false} | 26.9 | FAIL |  |
| TC-055 | Practice paper recommendation | GET /api/recommendations/practice-paper | HTTP 200 + paper | 401 | {"message":"未登录或登录已过期","success":false} | 4.4 | FAIL |  |
| TC-056 | Non-existent path -> 404 | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 26.3 | PASS |  |
| TC-057 | Rate limit 10/min | POST /api/auth/login x 11 | first 10: 400, 11th: 429 | 429 | {"success":false,"code":429,"message":"请求过于频繁，请稍后再试","data":null} | 20.0 | PASS | sequence: [400, 400, 400, 400, 400, 400, 400, 400, 400, 400, |
| TC-058 | 5 wrong passwords -> account lock | POST /api/auth/login x 5 | 5x400 + locked | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 106.1 | PASS | fail_count=5 locked_until=2026-06-06 14:54:09 |
| TC-059 | Business exception HTTP status | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 5.7 | PASS |  |
| TC-060 | Unauthorized -> 401 | GET /api/users/me (no token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 2.0 | PASS |  |

## 4. Failed Cases Analysis

### TC-013 Student access admin endpoint -> 403

- **Steps**: GET /api/admin/users (student)
- **Expected**: HTTP 403
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.3ms

### TC-014 Student update own profile

- **Steps**: PUT /api/users/me
- **Expected**: HTTP 200
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 18.5ms

### TC-024 Teacher create question

- **Steps**: POST /api/questions
- **Expected**: HTTP 200 + question
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"选择题必须提供选项","data":null}`
- **Elapsed**: 23.8ms
- **Issue**: data: None

### TC-027 Student favorite question

- **Steps**: POST /api/questions/162/favorite
- **Expected**: HTTP 200
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.4ms

### TC-028 List favorite questions

- **Steps**: GET /api/questions/favorites
- **Expected**: HTTP 200 + list
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.6ms

### TC-030 Student wrong-question list

- **Steps**: GET /api/wrong-questions/list
- **Expected**: HTTP 200 + list
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.0ms

### TC-031 Student wrong-question count

- **Steps**: GET /api/wrong-questions/count
- **Expected**: HTTP 200 + count
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 13.7ms

### TC-032 Knowledge point analysis

- **Steps**: GET /api/wrong-questions/knowledge-point-analysis
- **Expected**: HTTP 200 + analysis
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 15.3ms

### TC-036 Add question to exam

- **Steps**: PUT /api/exams/181/questions
- **Expected**: HTTP 200
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"questions: 不能为空","data":null}`
- **Elapsed**: 11.6ms

### TC-038 Publish exam

- **Steps**: POST /api/exams/181/publish
- **Expected**: HTTP 200
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"固定组卷必须先选题","data":null}`
- **Elapsed**: 30.7ms
- **Issue**: {"success":false,"code":400,"message":"固定组卷必须先选题","data":null}

### TC-039 Teacher create homework

- **Steps**: POST /api/homework
- **Expected**: HTTP 200 + homework
- **HTTP Status**: 400
- **Actual Response**: `{"success":false,"code":400,"message":"请求体格式错误","data":null}`
- **Elapsed**: 13.9ms
- **Issue**: data: None

### TC-042 Run code (Java Hello)

- **Steps**: POST /api/practice/run
- **Expected**: HTTP 200 + result
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.1ms
- **Issue**: data: None

### TC-043 Submit code

- **Steps**: POST /api/practice/submit
- **Expected**: HTTP 200
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.5ms

### TC-044 Compile error handling

- **Steps**: POST /api/practice/run (bad code)
- **Expected**: HTTP 200/400
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 2.6ms

### TC-045 Student notification list

- **Steps**: GET /api/notifications/messages?page=1&size=10
- **Expected**: HTTP 200 + list
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.0ms

### TC-046 Unread count

- **Steps**: GET /api/notifications/unread-count
- **Expected**: HTTP 200 + count
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 2.9ms

### TC-047 Mark all read

- **Steps**: POST /api/notifications/messages/read-all
- **Expected**: HTTP 200
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.4ms

### TC-048 System announcements

- **Steps**: GET /api/notifications/announcements
- **Expected**: HTTP 200 + list
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 2.7ms

### TC-049 Student personal report

- **Steps**: GET /api/analytics/student/report
- **Expected**: HTTP 200 + report
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 2.5ms

### TC-050 Student overview

- **Steps**: GET /api/analytics/overview
- **Expected**: HTTP 200 + overview
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 25.6ms

### TC-051 Score trend

- **Steps**: GET /api/analytics/score-trend
- **Expected**: HTTP 200 + trend
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.5ms

### TC-052 Difficulty distribution

- **Steps**: GET /api/analytics/difficulty-distribution
- **Expected**: HTTP 200 + dist
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 27.2ms

### TC-053 Weekly activity

- **Steps**: GET /api/analytics/weekly-activity
- **Expected**: HTTP 200 + activity
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 3.2ms

### TC-054 Personalized recommendation

- **Steps**: GET /api/recommendations/personalized
- **Expected**: HTTP 200 + recs
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 26.9ms

### TC-055 Practice paper recommendation

- **Steps**: GET /api/recommendations/practice-paper
- **Expected**: HTTP 200 + paper
- **HTTP Status**: 401
- **Actual Response**: `{"message":"未登录或登录已过期","success":false}`
- **Elapsed**: 4.4ms

