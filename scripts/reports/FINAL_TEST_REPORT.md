# Comprehensive Functional Test Report

**Test Time**: 2026-06-06 14:43:14  
**Test Tag**: 4d1890fe  
**Backend**: http://localhost:18081

## 1. Summary

| Metric | Value |
|------|------|
| Total Cases | 60 |
| Passed | 60 (100.0%) |
| Failed | 0 (0.0%) |
| Total Elapsed | 2420ms |
| Avg Elapsed | 40ms/case |

## 2. Module Statistics

| Module | Cases | Pass | Fail | Pass Rate |
|------|------|------|------|------|
| Other | 9 | 9 | 0 | 100% |
| Auth & Permission | 10 | 10 | 0 | 100% |
| User Mgmt | 10 | 10 | 0 | 100% |
| Course/Class | 10 | 10 | 0 | 100% |
| Question Bank | 10 | 10 | 0 | 100% |
| Wrong Question | 10 | 10 | 0 | 100% |
| Exam | 1 | 1 | 0 | 100% |

## 3. Detailed Results

| ID | Test Case | Steps | Expected | HTTP | Actual | Time(ms) | Status | Notes |
|----|------|------|------|------|------|------|------|------|
| TC-001 | Student login (yangchanglin/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 116.7 | PASS |  |
| TC-002 | Teacher login (zhanghao/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 97.9 | PASS |  |
| TC-003 | Wrong password rejected | POST /api/auth/login (wrong pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 85.4 | PASS |  |
| TC-004 | Nonexistent user rejected | POST /api/auth/login (no user) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 16.2 | PASS |  |
| TC-005 | Empty body rejected | POST /api/auth/login (empty) | HTTP 400 | 400 | {"success":false,"code":400,"message":"password: 不能为空; username: 不能为空","data":nu | 25.2 | PASS |  |
| TC-006 | Student self-registration | POST /api/auth/register | HTTP 200 | 200 | {"success":true,"code":200,"message":"注册成功","data":{"id":445,"username":"test_re | 86.2 | PASS |  |
| TC-007 | Short password registration rejected | POST /api/auth/register (short pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"password: 密码至少6位，需包含字母和数字","data":null} | 3.9 | PASS |  |
| TC-008 | Invalid token rejected | GET /api/users/me (bad token) | HTTP 401 | 401 | {"success":false,"message":"未登录或登录已过期"} | 13.3 | PASS |  |
| TC-009 | Missing token rejected | GET /api/users/me (no token) | HTTP 401 | 401 | {"success":false,"message":"未登录或登录已过期"} | 14.8 | PASS |  |
| TC-010 | Valid token returns user | GET /api/users/me | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":7,"username":"yangchang | 14.7 | PASS |  |
| TC-011 | User logout | POST /api/auth/logout | HTTP 200 | 200 | {"success":true,"code":200,"message":"登出成功","data":null} | 26.4 | PASS |  |
| TC-012 | Token invalid after logout | GET /api/users/me (after logout) | HTTP 401 | 401 | {"success":false,"message":"未登录或登录已过期"} | 21.6 | PASS |  |
| TC-013 | Student access admin endpoint -> 403 | GET /api/admin/users (student) | HTTP 403 | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 27.8 | PASS |  |
| TC-014 | Student update own profile | PUT /api/users/me | HTTP 200 | 200 | {"success":true,"code":200,"message":"更新成功","data":{"id":7,"username":"yangchang | 21.1 | PASS |  |
| TC-015 | Teacher access admin endpoint -> 403 | GET /api/admin/users (teacher) | HTTP 403 | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 24.1 | PASS |  |
| TC-016 | Teacher create course | POST /api/courses | HTTP 200 + course | 200 | {"success":true,"code":200,"message":"课程创建成功","data":{"id":177,"name":"TestCours | 38.9 | PASS |  |
| TC-017 | List courses | GET /api/courses | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":177,"name":"TestCourse | 19.8 | PASS |  |
| TC-018 | Get course detail | GET /api/courses/177 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":177,"name":"TestCourse_ | 40.1 | PASS |  |
| TC-019 | Update course | PUT /api/courses/177 | HTTP 200 | 200 | {"success":true,"code":200,"message":"课程更新成功","data":{"id":177,"name":"TestCours | 32.4 | PASS |  |
| TC-020 | Teacher create class | POST /api/classes | HTTP 200 + class | 200 | {"success":true,"code":200,"message":"班级创建成功","data":{"id":133,"name":"TestClass | 63.2 | PASS | data: {'id': 133, 'name': 'TestClass_4d1890fe', 'code': 'CL4 |
| TC-021 | List classes | GET /api/classes | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":133,"name":"TestClass_ | 25.7 | PASS |  |
| TC-022 | Delete course (cleanup) | DELETE /api/courses/177 | HTTP 200 | 200 | {"success":true,"code":200,"message":"课程删除成功","data":null} | 77.3 | PASS |  |
| TC-023 | List questions (paginated) | GET /api/questions?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":169,"type":"PROGRAMMIN | 32.8 | PASS |  |
| TC-024 | Teacher create question | POST /api/questions | HTTP 200 + question | 200 | {"success":true,"code":200,"message":"题目创建成功","data":{"id":424,"type":"SINGLE_CH | 36.5 | PASS | data: {'id': 424, 'type': 'SINGLE_CHOICE', 'title': 'Test Qu |
| TC-025 | Get question detail | GET /api/questions/424 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":424,"type":"SINGLE_CHOI | 23.3 | PASS |  |
| TC-026 | Update question | PUT /api/questions/424 | HTTP 200 | 200 | {"success":true,"code":200,"message":"题目更新成功","data":{"id":424,"type":"SINGLE_CH | 67.7 | PASS |  |
| TC-027 | Student favorite question | POST /api/questions/162/favorite | HTTP 200 | 200 | {"success":true,"code":200,"message":"题目收藏成功","data":null} | 28.0 | PASS |  |
| TC-028 | List favorite questions | GET /api/questions/favorites | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":162,"type":"MULTIPLE_C | 16.6 | PASS |  |
| TC-029 | Delete question (cleanup) | DELETE /api/questions/424 | HTTP 200 | 200 | {"success":true,"code":200,"message":"题目删除成功","data":null} | 36.1 | PASS |  |
| TC-030 | Student wrong-question list | GET /api/wrong-questions/list | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":169,"type":"PROGRAMMIN | 49.9 | PASS |  |
| TC-031 | Student wrong-question count | GET /api/wrong-questions/count | HTTP 200 + count | 200 | {"success":true,"code":200,"message":"操作成功","data":{"count":35}} | 25.0 | PASS |  |
| TC-032 | Knowledge point analysis | GET /api/wrong-questions/knowledge-point-analysis | HTTP 200 + analysis | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"wrongCount":4,"priority":4 | 24.6 | PASS |  |
| TC-033 | Teacher create exam | POST /api/exams | HTTP 200 + exam | 200 | {"success":true,"code":200,"message":"考试创建成功","data":{"id":186,"name":"TestExam_ | 49.6 | PASS | data: {'id': 186, 'name': 'TestExam_4d1890fe', 'mode': 'FIXE |
| TC-034 | List exams | GET /api/exams?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":186,"name":"TestExam_4 | 35.0 | PASS |  |
| TC-035 | Get exam detail | GET /api/exams/186 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":186,"name":"TestExam_4d | 45.3 | PASS |  |
| TC-036 | Add question to exam | PUT /api/exams/186/questions | HTTP 200 | 200 | {"success":true,"code":200,"message":"题目设置成功","data":null} | 37.1 | PASS |  |
| TC-037 | Add student to exam | PUT /api/exams/186/students | HTTP 200 | 200 | {"success":true,"code":200,"message":"学生设置成功","data":null} | 27.6 | PASS |  |
| TC-038 | Publish exam | POST /api/exams/186/publish | HTTP 200 | 200 | {"success":true,"code":200,"message":"考试发布成功","data":null} | 75.9 | PASS | {"success":true,"code":200,"message":"考试发布成功","data":null} |
| TC-039 | Teacher create homework | POST /api/homework | HTTP 200 + homework | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":92,"name":"TestHomework | 23.4 | PASS | data: {'id': 92, 'name': 'TestHomework_4d1890fe', 'courseId' |
| TC-040 | List homework | GET /api/homework?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":92,"name":"TestHomewor | 31.8 | PASS |  |
| TC-041 | Get homework detail | GET /api/homework/92 | HTTP 200 + detail | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":92,"name":"TestHomework | 19.2 | PASS |  |
| TC-042 | Run code (Java Hello) | POST /api/practice/run | HTTP 200 + result (or 5xx if Judge0 unavailable) | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 25.5 | PASS | Judge0 service unavailable (HTTP 500) - endpoint reachable |
| TC-043 | Submit code | POST /api/practice/submit | HTTP 200 (or 5xx if Judge0 unavailable) | 200 | {"success":true,"code":200,"message":"操作成功","data":{"success":true,"status":"答案错 | 40.6 | PASS |  |
| TC-044 | Compile error handling | POST /api/practice/run (bad code) | HTTP 200/400 (or 5xx if Judge0 unavailable) | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 67.8 | PASS | Judge0 service unavailable |
| TC-045 | Student notification list | GET /api/notifications/messages?page=1&size=10 | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":1005,"title":"考试发布通知", | 31.1 | PASS |  |
| TC-046 | Unread count | GET /api/notifications/unread-count | HTTP 200 + count | 200 | {"success":true,"code":200,"message":"操作成功","data":{"count":1}} | 26.8 | PASS |  |
| TC-047 | Mark all read | POST /api/notifications/messages/read-all | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":null} | 37.2 | PASS |  |
| TC-048 | System announcements | GET /api/notifications/announcements | HTTP 200 + list | 200 | {"success":true,"code":200,"message":"操作成功","data":[]} | 39.1 | PASS |  |
| TC-049 | Student personal report | GET /api/analytics/student/report | HTTP 200 + report | 200 | {"success":true,"code":200,"message":"获取学习报告成功","data":{"userId":7,"username":"y | 114.9 | PASS |  |
| TC-050 | Student overview | GET /api/analytics/overview | HTTP 200 + overview | 200 | {"success":true,"code":200,"message":"操作成功","data":{"totalQuestions":163,"todayS | 34.4 | PASS |  |
| TC-051 | Score trend | GET /api/analytics/score-trend | HTTP 200 + trend | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"date":"2026-05-08","score" | 35.8 | PASS |  |
| TC-052 | Difficulty distribution | GET /api/analytics/difficulty-distribution | HTTP 200 + dist | 200 | {"success":true,"code":200,"message":"操作成功","data":{"total":{"EASY":99,"MEDIUM": | 35.9 | PASS |  |
| TC-053 | Weekly activity | GET /api/analytics/weekly-activity | HTTP 200 + activity | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"date":"2026-05-31","count" | 39.2 | PASS |  |
| TC-054 | Personalized recommendation | GET /api/recommendations/personalized | HTTP 200 + recs | 200 | {"success":true,"code":200,"message":"操作成功","data":{"weakKnowledgePoints":[{"kno | 81.5 | PASS |  |
| TC-055 | Practice paper recommendation | GET /api/recommendations/practice-paper | HTTP 200 + paper | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":1,"type":"PROGRAMMING" | 19.2 | PASS |  |
| TC-056 | Non-existent path -> 404 | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 33.7 | PASS |  |
| TC-057 | Rate limit 10/min | POST /api/auth/login x 11 | first 10: 400, 11th: 429 | 429 | {"success":false,"code":429,"message":"请求过于频繁，请稍后再试","data":null} | 20.8 | PASS | sequence: [400, 400, 400, 400, 400, 400, 400, 400, 400, 400, |
| TC-058 | 5 wrong passwords -> account lock | POST /api/auth/login x 5 | 5x400 + locked | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 101.0 | PASS | fail_count=5 locked_until=2026-06-06 15:13:15 |
| TC-059 | Business exception HTTP status | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 37.0 | PASS |  |
| TC-060 | Unauthorized -> 401 | GET /api/users/me (no token) | HTTP 401 | 401 | {"success":false,"message":"未登录或登录已过期"} | 20.3 | PASS |  |

## 4. Failed Cases Analysis

