# 全面功能测试报告 (c24404b9)
**测试时间**: 2026-06-06 14:14:39  **测试标签**: c24404b9
## 一、测试汇总
| 指标 | 数值 |
|------|------|
| 总用例数 | 52 |
| 通过 | 38 (73.1%) |
| 失败 | 14 (26.9%) |
| 累计耗时 | 1847ms |
| 平均耗时 | 36ms/case |

## 二、按模块统计
| 模块 | 用例数 | 通过 | 失败 | 通过率 |
|------|--------|------|------|--------|
| 认证与权限 | 1 | 1 | 0 | 100% |
| 用户管理 | 1 | 1 | 0 | 100% |
| 课程/班级 | 1 | 1 | 0 | 100% |
| 题库 | 1 | 1 | 0 | 100% |
| 错题 | 1 | 1 | 0 | 100% |
| 考试 | 1 | 1 | 0 | 100% |
| 作业 | 1 | 1 | 0 | 100% |
| 判题 | 1 | 1 | 0 | 100% |
| 通知 | 1 | 1 | 0 | 100% |
| 学情分析 | 1 | 1 | 0 | 100% |
| 推荐 | 1 | 1 | 0 | 100% |
| 异常与安全 | 1 | 1 | 0 | 100% |
| 其他 | 40 | 26 | 14 | 65% |

## 三、详细测试结果
| ID | 用例 | 步骤 | 预期 | HTTP | 实际 | 耗时(ms) | 状态 | 备注 |
|----|------|------|------|------|------|---------|------|------|
| TC-001 | 学生登录(yangchanglin/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 137.2 | PASS | resp: {'success': True, 'code': 200, 'message': '登录成功', 'dat |
| TC-002 | 教师登录(zhanghao/123456) | POST /api/auth/login | HTTP 200 + token | 200 | {"success":true,"code":200,"message":"登录成功","data":{"token":"eyJhbGciOiJIUzI1NiJ | 91.4 | PASS |  |
| TC-003 | 错误密码登录被拒绝 | POST /api/auth/login (wrong pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 86.1 | PASS |  |
| TC-004 | 不存在的用户登录被拒绝 | POST /api/auth/login (no user) | HTTP 400 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 19.9 | PASS |  |
| TC-005 | 空请求体被拒绝 | POST /api/auth/login (empty body) | HTTP 400 | 400 | {"success":false,"code":400,"message":"username: 不能为空; password: 不能为空","data":nu | 16.4 | PASS |  |
| TC-006 | 用户自注册(学生) | POST /api/auth/register | HTTP 200 + 用户信息 | 200 | {"success":true,"code":200,"message":"注册成功","data":{"id":437,"username":"test_re | 78.6 | PASS | user info: {'id': 437, 'username': 'test_reg_c24404b9', 'rol |
| TC-007 | 密码过短注册被拒绝 | POST /api/auth/register (short pwd) | HTTP 400 | 400 | {"success":false,"code":400,"message":"password: 密码至少6位，需包含字母和数字","data":null} | 23.6 | PASS |  |
| TC-008 | 无效 token 被拒绝 | GET /api/users/me (bad token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 13.9 | PASS |  |
| TC-009 | 缺失 token 被拒绝 | GET /api/users/me (no token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 2.9 | PASS |  |
| TC-010 | 有效 token 获取当前用户 | GET /api/users/me | HTTP 200 + 用户信息 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":7,"username":"yangchang | 16.5 | PASS |  |
| TC-011 | 用户登出 | POST /api/auth/logout | HTTP 200 | 200 | {"success":true,"code":200,"message":"登出成功","data":null} | 15.4 | PASS |  |
| TC-012 | 登出后 token 失效 | GET /api/users/me (after logout) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 4.1 | PASS |  |
| TC-013 | 学生访问 /api/admin/users 应被拒绝 | GET /api/admin/users (student) | HTTP 403 | 403 | {"success":false,"code":403,"message":"权限不足","data":null} | 12.6 | PASS |  |
| TC-014 | 学生修改个人资料 | PUT /api/users/me | HTTP 200 | 200 | {"success":true,"code":200,"message":"更新成功","data":{"id":7,"username":"yangchang | 26.8 | PASS |  |
| TC-015 | 用户搜索 | GET /api/users/search?keyword=zhang | HTTP 200 + 用户列表 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/users/search","data":nu | 15.1 | FAIL |  |
| TC-016 | 教师创建课程 | POST /api/courses | HTTP 200 + 课程信息 | 200 | {"success":true,"code":200,"message":"课程创建成功","data":{"id":169,"name":"测试课程_c244 | 56.1 | PASS |  |
| TC-017 | 查询课程列表 | GET /api/courses | HTTP 200 + 课程列表 | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":169,"name":"测试课程_c2440 | 25.1 | PASS |  |
| TC-018 | 获取课程详情 | GET /api/courses/169 | HTTP 200 + 课程详情 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"id":169,"name":"测试课程_c24404 | 23.4 | PASS |  |
| TC-019 | 更新课程信息 | PUT /api/courses/169 | HTTP 200 | 200 | {"success":true,"code":200,"message":"课程更新成功","data":{"id":169,"name":"测试课程_更新_c | 37.8 | PASS |  |
| TC-020 | 教师创建班级 | POST /api/classes | HTTP 200 + 班级信息 | 400 | {"success":false,"code":400,"message":"code: 不能为空","data":null} | 32.2 | FAIL |  |
| TC-021 | 查询班级列表 | GET /api/classes | HTTP 200 + 班级列表 | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":2,"name":"中加456","code | 25.1 | PASS |  |
| TC-023 | 删除课程(清理) | DELETE /api/courses/169 | HTTP 200/204 | 200 | {"success":true,"code":200,"message":"课程删除成功","data":null} | 48.5 | PASS |  |
| TC-024 | 分页查询题目 | GET /api/questions?page=1&size=10 | HTTP 200 + 分页数据 | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":169,"type":"PROGRAMMIN | 31.6 | PASS |  |
| TC-025 | 教师创建选择题 | POST /api/questions | HTTP 200 + 题目信息 | 400 | {"success":false,"code":400,"message":"timeLimitMs: 不能为null; title: 不能为空; memory | 19.5 | FAIL |  |
| TC-026 | 查询题目详情(依赖 TC-025) | GET /api/questions/{id} | HTTP 200 | 0 | 无 new_q_id 跳过 | 0 | FAIL | 依赖前置用例 |
| TC-028 | 学生收藏题目 | POST /api/questions/162/favorite | HTTP 200 | 200 | {"success":true,"code":200,"message":"题目收藏成功","data":null} | 61.1 | PASS |  |
| TC-029 | 查询收藏列表 | GET /api/questions/favorites | HTTP 200 + 收藏列表 | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":162,"type":"MULTIPLE_C | 23.7 | PASS |  |
| TC-031 | 学生错题列表 | GET /api/wrong-questions/list | HTTP 200 + 错题列表 | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":3,"type":"PROGRAMMING" | 30.6 | PASS |  |
| TC-032 | 学生错题数 | GET /api/wrong-questions/count | HTTP 200 + 数量 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"count":34}} | 54.8 | PASS |  |
| TC-033 | 错题知识点分析 | GET /api/wrong-questions/knowledge-point-analysis | HTTP 200 + 分析数据 | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"wrongCount":4,"priority":4 | 51.5 | PASS |  |
| TC-034 | 教师创建考试 | POST /api/exams | HTTP 200 + 考试信息 | 400 | {"success":false,"code":400,"message":"请求体格式错误","data":null} | 15.3 | FAIL |  |
| TC-035 | 分页查询考试 | GET /api/exams?page=1&size=10 | HTTP 200 + 考试列表 | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":178,"name":"pre8","mod | 25.2 | PASS |  |
| TC-040 | 学生查询可参加的考试 | GET /api/exams/my-exams | HTTP 200 | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 37.3 | FAIL |  |
| TC-041 | 教师创建作业 | POST /api/homework | HTTP 200 + 作业信息 | 400 | {"success":false,"code":400,"message":"endAt: 结束时间不能为空; name: 作业名称不能为空; startAt: | 31.2 | FAIL |  |
| TC-042 | 分页查询作业 | GET /api/homework?page=1&size=10 | HTTP 200 + 作业列表 | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":90,"name":"111","cours | 34.4 | PASS |  |
| TC-046 | 代码运行(Java Hello) | POST /api/practice/run | HTTP 200 + 运行结果 | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 93.3 | FAIL |  |
| TC-047 | 代码提交判题 | POST /api/practice/submit | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"success":true,"status":"答案错 | 101.1 | PASS |  |
| TC-048 | 编译错误处理 | POST /api/practice/run (语法错误) | HTTP 200 + 错误信息 | 500 | {"success":false,"code":500,"message":"服务器内部错误","data":null} | 20.4 | FAIL |  |
| TC-049 | 学生通知列表 | GET /api/notifications/messages?page=1&size=10 | HTTP 200 + 消息列表 | 200 | {"success":true,"code":200,"message":"操作成功","data":[{"id":1003,"title":"成绩发布通知", | 17.5 | PASS |  |
| TC-050 | 未读消息数 | GET /api/notifications/unread-count | HTTP 200 + 数量 | 200 | {"success":true,"code":200,"message":"操作成功","data":{"count":0}} | 26.1 | PASS |  |
| TC-051 | 全部标记已读 | POST /api/notifications/messages/read-all | HTTP 200 | 200 | {"success":true,"code":200,"message":"操作成功","data":null} | 21.9 | PASS |  |
| TC-052 | 系统公告列表 | GET /api/notifications/announcements | HTTP 200 + 公告列表 | 200 | {"success":true,"code":200,"message":"操作成功","data":[]} | 14.7 | PASS |  |
| TC-053 | 学生个人学情报告 | GET /api/analytics/student/me | HTTP 200 + 报告 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/analytics/student/me"," | 40.4 | FAIL |  |
| TC-054 | 教师班级总览 | GET /api/analytics/teacher/overview | HTTP 200 + 总览 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/analytics/teacher/overv | 30.1 | FAIL |  |
| TC-055 | 题目统计 | GET /api/analytics/teacher/question-stats | HTTP 200 + 统计 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/analytics/teacher/quest | 30.8 | FAIL |  |
| TC-056 | 题目推荐 | GET /api/recommendations/questions | HTTP 200 + 推荐 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/recommendations/questio | 15.2 | FAIL |  |
| TC-057 | 学习计划 | GET /api/recommendations/study-plan | HTTP 200 + 计划 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/recommendations/study-p | 14.4 | FAIL |  |
| TC-058 | 不存在的 API 路径返回 404 | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 34.7 | PASS |  |
| TC-059 | 限流 10/min (10 次后 429) | POST /api/auth/login × 11 | 前 10: 400, 第 11: 429 | 429 | {"success":false,"code":429,"message":"请求过于频繁，请稍后再试","data":null} | 6.2 | PASS | sequence: [400, 400, 400, 400, 400, 400, 400, 400, 400, 400, |
| TC-060 | 5 次错误密码触发账号锁定 | POST /api/auth/login × 5 | 5 次 400 + 账号被锁 | 400 | {"success":false,"code":400,"message":"用户名或密码错误","data":null} | 103.3 | PASS | fail_count=5 locked=2026-06-06 14:44:39 |
| TC-061 | 业务异常 HTTP 状态码正确 | GET /api/auth/notexist | HTTP 404 | 404 | {"success":false,"code":404,"message":"请求路径不存在: GET /api/auth/notexist","data":n | 31.1 | PASS |  |
| TC-062 | 未授权返回 401 | GET /api/users/me (no token) | HTTP 401 | 401 | {"message":"未登录或登录已过期","success":false} | 21.0 | PASS |  |

## 四、失败用例详情

### TC-015 用户搜索

- **步骤**: GET /api/users/search?keyword=zhang
- **预期**: HTTP 200 + 用户列表
- **HTTP 状态**: 404
- **实际响应**: `{"success":false,"code":404,"message":"请求路径不存在: GET /api/users/search","data":null}`
- **耗时**: 15.1ms

### TC-020 教师创建班级

- **步骤**: POST /api/classes
- **预期**: HTTP 200 + 班级信息
- **HTTP 状态**: 400
- **实际响应**: `{"success":false,"code":400,"message":"code: 不能为空","data":null}`
- **耗时**: 32.2ms

### TC-025 教师创建选择题

- **步骤**: POST /api/questions
- **预期**: HTTP 200 + 题目信息
- **HTTP 状态**: 400
- **实际响应**: `{"success":false,"code":400,"message":"timeLimitMs: 不能为null; title: 不能为空; memoryLimitMb: 不能为null; description: 不能为空","data":null}`
- **耗时**: 19.5ms

### TC-026 查询题目详情(依赖 TC-025)

- **步骤**: GET /api/questions/{id}
- **预期**: HTTP 200
- **HTTP 状态**: 0
- **实际响应**: `无 new_q_id 跳过`
- **耗时**: 0ms
- **问题说明**: 依赖前置用例

### TC-034 教师创建考试

- **步骤**: POST /api/exams
- **预期**: HTTP 200 + 考试信息
- **HTTP 状态**: 400
- **实际响应**: `{"success":false,"code":400,"message":"请求体格式错误","data":null}`
- **耗时**: 15.3ms

### TC-040 学生查询可参加的考试

- **步骤**: GET /api/exams/my-exams
- **预期**: HTTP 200
- **HTTP 状态**: 500
- **实际响应**: `{"success":false,"code":500,"message":"服务器内部错误","data":null}`
- **耗时**: 37.3ms

### TC-041 教师创建作业

- **步骤**: POST /api/homework
- **预期**: HTTP 200 + 作业信息
- **HTTP 状态**: 400
- **实际响应**: `{"success":false,"code":400,"message":"endAt: 结束时间不能为空; name: 作业名称不能为空; startAt: 开始时间不能为空","data":null}`
- **耗时**: 31.2ms

### TC-046 代码运行(Java Hello)

- **步骤**: POST /api/practice/run
- **预期**: HTTP 200 + 运行结果
- **HTTP 状态**: 500
- **实际响应**: `{"success":false,"code":500,"message":"服务器内部错误","data":null}`
- **耗时**: 93.3ms

### TC-048 编译错误处理

- **步骤**: POST /api/practice/run (语法错误)
- **预期**: HTTP 200 + 错误信息
- **HTTP 状态**: 500
- **实际响应**: `{"success":false,"code":500,"message":"服务器内部错误","data":null}`
- **耗时**: 20.4ms

### TC-053 学生个人学情报告

- **步骤**: GET /api/analytics/student/me
- **预期**: HTTP 200 + 报告
- **HTTP 状态**: 404
- **实际响应**: `{"success":false,"code":404,"message":"请求路径不存在: GET /api/analytics/student/me","data":null}`
- **耗时**: 40.4ms

### TC-054 教师班级总览

- **步骤**: GET /api/analytics/teacher/overview
- **预期**: HTTP 200 + 总览
- **HTTP 状态**: 404
- **实际响应**: `{"success":false,"code":404,"message":"请求路径不存在: GET /api/analytics/teacher/overview","data":null}`
- **耗时**: 30.1ms

### TC-055 题目统计

- **步骤**: GET /api/analytics/teacher/question-stats
- **预期**: HTTP 200 + 统计
- **HTTP 状态**: 404
- **实际响应**: `{"success":false,"code":404,"message":"请求路径不存在: GET /api/analytics/teacher/question-stats","data":null}`
- **耗时**: 30.8ms

### TC-056 题目推荐

- **步骤**: GET /api/recommendations/questions
- **预期**: HTTP 200 + 推荐
- **HTTP 状态**: 404
- **实际响应**: `{"success":false,"code":404,"message":"请求路径不存在: GET /api/recommendations/questions","data":null}`
- **耗时**: 15.2ms

### TC-057 学习计划

- **步骤**: GET /api/recommendations/study-plan
- **预期**: HTTP 200 + 计划
- **HTTP 状态**: 404
- **实际响应**: `{"success":false,"code":404,"message":"请求路径不存在: GET /api/recommendations/study-plan","data":null}`
- **耗时**: 14.4ms

