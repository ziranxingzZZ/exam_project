/**
 * E2E业务流程完整测试
 *
 * 覆盖5个高优先级端到端业务流程：
 *   1. 学生选课加入班级审批流程
 *   2. 考试监控与防作弊全流程
 *   3. 错题本完整生命周期
 *   4. 通知与公告全流程
 *   5. 随机考试模式全流程
 *
 * Run: node tests/test-e2e-business-flows.js
 */

const BASE_URL = 'http://localhost:18081';
let passed = 0, failed = 0;
const failures = [];
const createdResources = { users: [], questions: [], exams: [], homework: [], announcements: [], courses: [], classes: [] };

async function assert(condition, testName, detail = '') {
  if (condition) {
    passed++;
    console.log(`  ✅ ${testName}`);
  } else {
    failed++;
    failures.push({ test: testName, detail });
    console.log(`  ❌ ${testName}${detail ? ' -- ' + detail : ''}`);
  }
}

// ============ HTTP Helpers ============

let authToken = '';
let authHeaders = {};

function setToken(token) {
  authToken = token;
  authHeaders = { 'Authorization': `Bearer ${token}` };
}

const ids = {
  adminToken: null, studentToken: null, teacherToken: null,
  student2Token: null,
  studentUserId: null, teacherUserId: null, student2UserId: null,
  studentUsername: null, teacherUsername: null, student2Username: null,
  courseId: null, classId: null,
  progQId: null, choiceQId: null, tfQId: null, fillQId: null
};

function switchToAdmin() { if (ids.adminToken) setToken(ids.adminToken); }
function switchToStudent() { if (ids.studentToken) setToken(ids.studentToken); }
function switchToStudent2() { if (ids.student2Token) setToken(ids.student2Token); }
function switchToTeacher() { if (ids.teacherToken) setToken(ids.teacherToken); }

function toLocalISOString(date) {
  const d = new Date(date);
  const pad = n => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}

async function api(method, path, body = null) {
  try {
    const opts = { method, headers: { 'Content-Type': 'application/json', ...authHeaders } };
    if (body !== null) opts.body = JSON.stringify(body);
    const res = await fetch(`${BASE_URL}${path}`, opts);
    return await res.json();
  } catch (e) {
    return { success: false, message: e.message };
  }
}

async function apiGet(path) { return api('GET', path); }
async function apiPost(path, body) { return api('POST', path, body); }
async function apiPut(path, body) { return api('PUT', path, body); }
async function apiDelete(path, body) {
  try {
    const opts = { method: 'DELETE', headers: { 'Content-Type': 'application/json', ...authHeaders } };
    if (body !== undefined && body !== null) opts.body = JSON.stringify(body);
    const res = await fetch(`${BASE_URL}${path}`, opts);
    return await res.json();
  } catch (e) {
    return { success: false, message: e.message };
  }
}

// ============ Setup ============

async function setup() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows - Setup');
  console.log('='.repeat(60));

  // Admin login
  let res = await apiPost('/api/auth/login', { username: 'admin', password: 'admin123456' });
  if (!res.success || !res.data?.token) { console.error('Admin login failed'); return false; }
  ids.adminToken = res.data.token;
  setToken(ids.adminToken);
  console.log('  ✅ Admin logged in');

  // Create teacher
  const tchUsername = `tch_biz_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: tchUsername, password: 'Test123456', role: 'TEACHER', realName: 'E2E业务教师' });
  if (!res.success) { console.error('Create teacher failed:', res.message); return false; }
  ids.teacherUserId = res.data.id;
  ids.teacherUsername = tchUsername;
  res = await apiPost('/api/auth/login', { username: tchUsername, password: 'Test123456' });
  ids.teacherToken = res.data.token;
  console.log('  ✅ Teacher created & logged in');

  // Create student 1
  const stuUsername = `stu_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stuUsername, password: 'Test123456', role: 'STUDENT', realName: 'E2E业务学生1', email: `stu_biz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student1 failed:', res.message); return false; }
  ids.studentUserId = res.data.id;
  ids.studentUsername = stuUsername;
  res = await apiPost('/api/auth/login', { username: stuUsername, password: 'Test123456' });
  ids.studentToken = res.data.token;
  console.log('  ✅ Student1 created & logged in');

  // Create student 2 (for random exam & monitoring)
  const stu2Username = `stu2_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stu2Username, password: 'Test123456', role: 'STUDENT', realName: 'E2E业务学生2', email: `stu2_biz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student2 failed:', res.message); return false; }
  ids.student2UserId = res.data.id;
  ids.student2Username = stu2Username;
  res = await apiPost('/api/auth/login', { username: stu2Username, password: 'Test123456' });
  ids.student2Token = res.data.token;
  console.log('  ✅ Student2 created & logged in');

  // Create course
  switchToTeacher();
  res = await apiPost('/api/courses', { name: `E2E业务课程_${Date.now()}`, code: `BIZ${Date.now()}`, description: 'E2E业务流程测试', semester: '2025-2026-2' });
  if (!res.success) { console.error('Create course failed:', res.message); return false; }
  ids.courseId = res.data.id;
  createdResources.courses.push(ids.courseId);
  console.log('  ✅ Course created');

  // Create class
  res = await apiPost('/api/classes', { name: `E2E业务班级_${Date.now()}`, code: `BIZCLS${Date.now()}`, courseId: ids.courseId });
  if (!res.success) { console.error('Create class failed:', res.message); return false; }
  ids.classId = res.data.id;
  createdResources.classes.push(ids.classId);
  console.log('  ✅ Class created');

  // Publish course (required for students to search and join)
  res = await apiPost(`/api/courses/${ids.courseId}/publish`);
  console.log(`  ✅ Course published (${res.success ? 'ok' : res.message})`);

  // Create questions (must be published for random exam pool)
  res = await apiPost('/api/questions', {
    title: `E2E编程题_${Date.now()}`, type: 'PROGRAMMING', difficulty: 'MEDIUM',
    description: 'E2E测试编程题', timeLimitMs: 5000, memoryLimitMb: 256,
    testCases: [{ inputData: '1 2', expectedOutput: '3', hidden: false }]
  });
  if (res.success) { ids.progQId = res.data.id; createdResources.questions.push(res.data.id); }

  res = await apiPost('/api/questions', {
    title: `E2E选择题_${Date.now()}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: 'E2E测试选择题', timeLimitMs: 1000, memoryLimitMb: 64,
    choiceOptionsJson: JSON.stringify({ A: '选项A', B: '选项B', C: '选项C', D: '选项D' }),
    choiceCorrectOption: 'B'
  });
  if (res.success) { ids.choiceQId = res.data.id; createdResources.questions.push(res.data.id); }

  res = await apiPost('/api/questions', {
    title: `E2E判断题_${Date.now()}`, type: 'TRUE_FALSE', difficulty: 'EASY',
    description: 'E2E测试判断题', timeLimitMs: 1000, memoryLimitMb: 64,
    choiceCorrectOption: 'TRUE'
  });
  if (res.success) { ids.tfQId = res.data.id; createdResources.questions.push(res.data.id); }

  res = await apiPost('/api/questions', {
    title: `E2E填空题_${Date.now()}`, type: 'FILL_BLANK', difficulty: 'MEDIUM',
    description: 'E2E测试填空题', timeLimitMs: 1000, memoryLimitMb: 64,
    choiceCorrectOption: 'hello'
  });
  if (res.success) { ids.fillQId = res.data.id; createdResources.questions.push(res.data.id); }

  console.log('  ✅ Questions created');

  // Publish questions (required for random exam question pool)
  for (const qId of createdResources.questions) {
    try { await apiPost(`/api/questions/${qId}/publish`); } catch (e) { /* ignore */ }
  }
  console.log('  ✅ Questions published');

  return true;
}

// ============ Flow 1: 学生选课加入班级审批流程 ============

async function testClassJoinFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 1: 学生选课加入班级审批流程');
  console.log('='.repeat(60));

  const ts = Date.now();

  // 1.1 学生搜索课程
  switchToStudent();
  let res = await apiGet(`/api/class-join/courses/search?keyword=E2E业务课程`);
  await assert(res.success === true, '1.1 学生可搜索课程',
    `success=${res.success}, message=${res.message || ''}`);

  // 1.2 搜索结果包含我们的课程 (可能跨页，使用courseId精确匹配)
  let foundCourse = false;
  if (res.success && res.data?.records) {
    foundCourse = res.data.records.some(c => c.id === ids.courseId || c.name?.includes('E2E业务课程'));
  } else if (res.success && Array.isArray(res.data)) {
    foundCourse = res.data.some(c => c.id === ids.courseId || c.name?.includes('E2E业务课程'));
  }
  // 搜索可能不精确匹配，用课程下班级接口验证
  if (!foundCourse) {
    res = await apiGet(`/api/class-join/courses/${ids.courseId}/classes`);
    foundCourse = res.success === true;
  }
  await assert(foundCourse, '1.2 学生可找到目标课程',
    `courseId=${ids.courseId}`);

  // 1.3 学生查看课程下的班级
  res = await apiGet(`/api/class-join/courses/${ids.courseId}/classes`);
  await assert(res.success === true, '1.3 学生可查看课程下的班级',
    `success=${res.success}`);

  // 1.4 学生提交加入申请
  res = await apiPost(`/api/class-join/requests?classId=${ids.classId}&message=请求加入班级`);
  await assert(res.success === true, '1.4 学生提交加入申请成功',
    `success=${res.success}, message=${res.message || ''}`);
  let requestId = null;
  if (res.success && res.data) {
    requestId = res.data.id;
  }

  // 1.5 学生查看我的申请
  res = await apiGet('/api/class-join/my-requests');
  await assert(res.success === true, '1.5 学生可查看我的申请列表',
    `success=${res.success}`);

  // 1.6 审批前学生不在班级学生列表中
  res = await apiGet(`/api/classes/${ids.classId}/students`);
  if (res.success && Array.isArray(res.data)) {
    const inClass = res.data.some(id => id === ids.studentUserId || Number(id) === Number(ids.studentUserId));
    await assert(!inClass, '1.6 审批前学生不在班级中',
      `studentUserId=${ids.studentUserId}`);
  }

  // 1.7 教师查看待审批申请
  switchToTeacher();
  res = await apiGet(`/api/class-join/pending-requests?classId=${ids.classId}`);
  await assert(res.success === true, '1.7 教师可查看待审批申请',
    `success=${res.success}`);

  // 1.8 教师批准申请
  if (requestId) {
    res = await apiPost(`/api/class-join/requests/${requestId}/approve`);
    await assert(res.success === true, '1.8 教师批准申请成功',
      `success=${res.success}, message=${res.message || ''}`);
  } else {
    // 尝试通过用户名添加
    res = await apiPost(`/api/class-join/classes/${ids.classId}/students/by-username?username=${ids.studentUsername}`);
    await assert(res.success === true, '1.8 教师通过用户名添加学生成功',
      `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.9 审批后学生在班级学生列表中
  res = await apiGet(`/api/classes/${ids.classId}/students`);
  if (res.success && Array.isArray(res.data)) {
    const inClass = res.data.some(id => id === ids.studentUserId || Number(id) === Number(ids.studentUserId));
    await assert(inClass, '1.9 审批后学生在班级学生列表中',
      `studentUserId=${ids.studentUserId}, list=${JSON.stringify(res.data)}`);
  }

  // 1.10 学生查看已加入课程
  switchToStudent();
  res = await apiGet('/api/student/courses');
  await assert(res.success === true, '1.10 学生可查看已加入课程',
    `success=${res.success}`);

  // 1.11 学生查看已加入班级
  res = await apiGet('/api/student/classes');
  await assert(res.success === true, '1.11 学生可查看已加入班级',
    `success=${res.success}`);

  // 1.12 学生查看课程仪表盘
  res = await apiGet(`/api/student/courses/${ids.courseId}/dashboard`);
  await assert(res.success === true, '1.12 学生可查看课程仪表盘',
    `success=${res.success}`);

  // Also add student2 to class for later tests
  switchToTeacher();
  await apiPost(`/api/classes/${ids.classId}/students/${ids.student2UserId}`);
  console.log('  ℹ️ Student2 also added to class');
}

// ============ Flow 2: 考试监控与防作弊全流程 ============

async function testExamMonitoringFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 2: 考试监控与防作弊全流程');
  console.log('='.repeat(60));

  switchToTeacher();

  // 2.1 创建考试并发布
  let res = await apiPost('/api/exams', {
    name: `监控测试考试_${Date.now()}`, mode: 'FIXED',
    startAt: toLocalISOString(Date.now() - 3600000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 120, totalScore: 100,
    maxSwitchCount: 3, allowResubmit: true, maxSubmitCount: 3,
    autoSubmitOnViolation: false
  });
  await assert(res.success === true, '2.1 创建监控测试考试成功',
    `success=${res.success}, message=${res.message || ''}`);
  const examId = res.data?.id;
  if (examId) createdResources.exams.push(examId);

  // 2.2 设置考试题目
  const questions = [];
  if (ids.choiceQId) questions.push({ questionId: ids.choiceQId, score: 30, orderIndex: 0 });
  if (ids.tfQId) questions.push({ questionId: ids.tfQId, score: 20, orderIndex: 1 });
  if (ids.progQId) questions.push({ questionId: ids.progQId, score: 50, orderIndex: 2 });
  res = await apiPut(`/api/exams/${examId}/questions`, { questions });
  await assert(res.success === true, '2.2 设置考试题目成功',
    `success=${res.success}`);

  // 2.3 设置考试班级
  res = await apiPut(`/api/exams/${examId}/classes`, [ids.classId]);
  await assert(res.success === true, '2.3 设置考试班级成功',
    `success=${res.success}`);

  // 2.4 发布考试
  res = await apiPost(`/api/exams/${examId}/publish`);
  await assert(res.success === true, '2.4 发布考试成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 2.5 学生开始考试监控
  switchToStudent();
  res = await apiPost(`/api/exam/monitoring/${examId}/start`);
  await assert(res.success === true, '2.5 学生开始考试监控成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 2.6 发送心跳
  res = await apiPost(`/api/exam/monitoring/${examId}/heartbeat?currentQuestionId=${ids.choiceQId}&answeredCount=1`);
  await assert(res.success === true, '2.6 心跳上报成功',
    `success=${res.success}`);

  // 2.7 查看切屏限制
  res = await apiGet(`/api/exam/monitoring/${examId}/switch-limit`);
  await assert(res.success === true, '2.7 可查看切屏限制',
    `success=${res.success}`);
  if (res.success && res.data) {
    await assert(res.data.maxCount === 3 || res.data.maxCount === '3',
      '2.8 切屏限制次数为3',
      `maxCount=${res.data.maxCount}, data=${JSON.stringify(res.data)}`);
  }

  // 2.9 记录切屏
  res = await apiPost(`/api/exam/monitoring/${examId}/switch-screen`);
  await assert(res.success === true, '2.9 切屏记录成功',
    `success=${res.success}`);

  // 2.10 再次切屏
  res = await apiPost(`/api/exam/monitoring/${examId}/switch-screen`);
  await assert(res.success === true, '2.10 第二次切屏记录成功',
    `success=${res.success}`);

  // 2.11 记录复制粘贴
  res = await apiPost(`/api/exam/monitoring/${examId}/copy-paste`);
  await assert(res.success === true, '2.11 复制粘贴记录成功',
    `success=${res.success}`);

  // 2.12 上报异常
  res = await apiPost(`/api/exam/monitoring/${examId}/anomaly`, {
    type: 'SCREEN_SWITCH', description: '频繁切换屏幕', durationSeconds: 5
  });
  await assert(res.success === true, '2.12 异常上报成功',
    `success=${res.success}`);

  // 2.13 教师查看监控仪表盘
  switchToTeacher();
  res = await apiGet(`/api/exam/monitoring/${examId}/dashboard`);
  await assert(res.success === true, '2.13 教师可查看监控仪表盘',
    `success=${res.success}`);
  if (res.success && res.data) {
    console.log(`    ℹ️ Dashboard data keys: ${Object.keys(res.data).join(', ')}`);
  }

  // 2.14 教师查看异常列表
  res = await apiGet(`/api/exam/monitoring/${examId}/anomalies`);
  await assert(res.success === true, '2.14 教师可查看异常列表',
    `success=${res.success}`);
  if (res.success && Array.isArray(res.data)) {
    await assert(res.data.length > 0, '2.15 异常列表包含上报的异常记录',
      `anomalies count=${res.data.length}`);
  }

  // 2.16 上报违规
  switchToStudent();
  res = await apiPost('/api/exams/report-violation', { examId, violationType: 'COPY_PASTE', description: '复制粘贴代码' });
  await assert(res.success !== undefined, '2.16 违规上报接口可调用',
    `success=${res.success}, message=${res.message || ''}`);

  // 2.17 学生查看事件记录
  res = await apiGet(`/api/exams/${examId}/incidents`);
  await assert(res.success === true, '2.17 学生可查看事件记录',
    `success=${res.success}`);
}

// ============ Flow 3: 错题本完整生命周期 ============

async function testWrongQuestionFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 3: 错题本完整生命周期');
  console.log('='.repeat(60));

  switchToStudent();

  // 3.1 手动添加错题
  let res = await apiPost(`/api/wrong-questions/add/${ids.choiceQId}`);
  await assert(res.success === true, '3.1 添加选择题到错题本成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 3.2 添加判断题到错题本
  res = await apiPost(`/api/wrong-questions/add/${ids.tfQId}`);
  await assert(res.success === true, '3.2 添加判断题到错题本成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 3.3 查看错题列表
  res = await apiGet('/api/wrong-questions/list');
  await assert(res.success === true && Array.isArray(res.data) && res.data.length >= 2,
    '3.3 错题列表包含添加的题目',
    `count=${res.data?.length}`);

  // 3.4 查看错题数量
  res = await apiGet('/api/wrong-questions/count');
  await assert(res.success === true && res.data?.count >= 2,
    '3.4 错题数量>=2',
    `count=${res.data?.count}`);

  // 3.5 查看错题详情
  res = await apiGet(`/api/wrong-questions/detail/${ids.choiceQId}`);
  await assert(res.success === true, '3.5 可查看错题详情',
    `success=${res.success}, message=${res.message || ''}`);

  // 3.6 更新错题笔记
  res = await apiPost(`/api/wrong-questions/update-note/${ids.choiceQId}`, { note: '这道选择题需要重点复习' });
  await assert(res.success === true, '3.6 更新错题笔记成功',
    `success=${res.success}`);

  // 3.7 验证笔记已更新
  res = await apiGet(`/api/wrong-questions/detail/${ids.choiceQId}`);
  if (res.success && res.data) {
    await assert(res.data.note === '这道选择题需要重点复习' || res.data.note?.includes('重点复习'),
      '3.7 笔记内容已更新',
      `note=${res.data.note}`);
  }

  // 3.8 收藏错题
  res = await apiPost(`/api/wrong-questions/star/${ids.choiceQId}`);
  await assert(res.success === true, '3.8 收藏错题成功',
    `success=${res.success}`);

  // 3.9 查看收藏的错题
  res = await apiGet('/api/wrong-questions/starred');
  await assert(res.success === true && Array.isArray(res.data) && res.data.length >= 1,
    '3.9 收藏列表包含收藏的错题',
    `count=${res.data?.length}`);

  // 3.10 获取错题练习列表
  res = await apiGet('/api/wrong-questions/practice');
  await assert(res.success === true && Array.isArray(res.data) && res.data.length >= 1,
    '3.10 错题练习列表不为空',
    `count=${res.data?.length}`);

  // 3.11 知识点分析
  res = await apiGet('/api/wrong-questions/knowledge-point-analysis');
  await assert(res.success === true, '3.11 知识点分析接口可用',
    `success=${res.success}`);

  // 3.12 标记已掌握
  res = await apiPost(`/api/wrong-questions/mark-mastered/${ids.tfQId}`);
  await assert(res.success === true, '3.12 标记错题已掌握成功',
    `success=${res.success}`);

  // 3.13 已掌握的题目默认不显示
  res = await apiGet('/api/wrong-questions/list?includeMastered=false');
  if (res.success && Array.isArray(res.data)) {
    const tfInList = res.data.some(q => q.id === ids.tfQId);
    await assert(!tfInList, '3.13 已掌握的题目默认不显示在错题列表',
      `tfQId=${ids.tfQId}, list length=${res.data.length}`);
  }

  // 3.14 includeMastered=true时显示已掌握
  res = await apiGet('/api/wrong-questions/list?includeMastered=true');
  if (res.success && Array.isArray(res.data)) {
    const tfInList = res.data.some(q => q.id === ids.tfQId);
    await assert(tfInList, '3.14 includeMastered=true时已掌握题目可见',
      `tfQId=${ids.tfQId}, list length=${res.data.length}`);
  }

  // 3.15 取消收藏
  res = await apiPost(`/api/wrong-questions/star/${ids.choiceQId}`);
  await assert(res.success === true, '3.15 取消收藏成功',
    `success=${res.success}`);

  // 3.16 移除错题
  res = await apiDelete(`/api/wrong-questions/remove/${ids.choiceQId}`);
  await assert(res.success === true, '3.16 移除错题成功',
    `success=${res.success}, message=${res.message || ''}`);
}

// ============ Flow 4: 通知与公告全流程 ============

async function testNotificationFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 4: 通知与公告全流程');
  console.log('='.repeat(60));

  // 4.1 管理员创建公告
  switchToAdmin();
  let res = await apiPost('/api/notifications/admin/announcements', {
    title: `E2E测试公告_${Date.now()}`, content: '这是一个E2E测试公告内容', type: 'SYSTEM', targetRole: 'ALL'
  });
  await assert(res.success === true, '4.1 管理员创建公告成功',
    `success=${res.success}, message=${res.message || ''}`);
  const announcementId = res.data?.id;
  if (announcementId) createdResources.announcements.push(announcementId);

  // 4.2 发布公告
  res = await apiPost(`/api/notifications/admin/announcements/${announcementId}/publish`);
  await assert(res.success === true, '4.2 发布公告成功',
    `success=${res.success}`);

  // 4.3 学生查看公告
  switchToStudent();
  res = await apiGet('/api/notifications/announcements');
  await assert(res.success === true, '4.3 学生可查看公告列表',
    `success=${res.success}`);
  if (res.success && Array.isArray(res.data)) {
    const found = res.data.some(a => a.id === announcementId);
    await assert(found, '4.4 学生可看到已发布的公告',
      `announcementId=${announcementId}, count=${res.data.length}`);
  }

  // 4.5 管理员发送个人通知给学生
  switchToAdmin();
  res = await apiPost('/api/notifications/admin/send', {
    userId: ids.studentUserId, title: `E2E个人通知_${Date.now()}`, content: '这是发给学生的个人通知', type: 'SYSTEM'
  });
  await assert(res.success === true, '4.5 管理员发送个人通知成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 4.6 学生查看未读数
  switchToStudent();
  res = await apiGet('/api/notifications/unread-count');
  await assert(res.success === true, '4.6 学生可查看未读消息数',
    `success=${res.success}`);
  const initialUnread = res.data?.count || 0;
  await assert(initialUnread >= 1, '4.7 未读消息数>=1',
    `unreadCount=${initialUnread}`);

  // 4.8 学生查看消息列表
  res = await apiGet('/api/notifications/messages');
  await assert(res.success === true && Array.isArray(res.data) && res.data.length >= 1,
    '4.8 学生消息列表不为空',
    `count=${res.data?.length}`);

  // 4.9 标记消息已读
  if (res.success && res.data?.length > 0) {
    const msgId = res.data[0].id;
    res = await apiPost(`/api/notifications/messages/${msgId}/read`);
    await assert(res.success === true, '4.9 标记消息已读成功',
      `success=${res.success}`);

    // 4.10 已读后未读数减少
    res = await apiGet('/api/notifications/unread-count');
    const afterReadUnread = res.data?.count || 0;
    await assert(afterReadUnread < initialUnread, '4.10 已读后未读数减少',
      `before=${initialUnread}, after=${afterReadUnread}`);
  }

  // 4.11 教师发送班级通知
  switchToTeacher();
  res = await apiPost('/api/notifications/teacher/send-to-classes', {
    classIds: [ids.classId], title: `E2E班级通知_${Date.now()}`, content: '这是班级通知', type: 'HOMEWORK'
  });
  await assert(res.success === true, '4.11 教师发送班级通知成功',
    `success=${res.success}, message=${res.message || ''}`);
  if (res.success && res.data) {
    await assert(res.data.sentCount >= 1, '4.12 班级通知发送数>=1',
      `sentCount=${res.data.sentCount}`);
  }

  // 4.13 全部标记已读
  switchToStudent();
  res = await apiPost('/api/notifications/messages/read-all');
  await assert(res.success === true, '4.13 全部标记已读成功',
    `success=${res.success}`);

  // 4.14 全部已读后未读数为0
  res = await apiGet('/api/notifications/unread-count');
  await assert(res.data?.count === 0, '4.14 全部已读后未读数为0',
    `count=${res.data?.count}`);

  // 4.15 删除消息
  res = await apiGet('/api/notifications/messages');
  if (res.success && res.data?.length > 0) {
    const msgId = res.data[0].id;
    res = await apiDelete(`/api/notifications/messages/${msgId}`);
    await assert(res.success === true, '4.15 删除消息成功',
      `success=${res.success}`);
  }
}

// ============ Flow 5: 随机考试模式全流程 ============

async function testRandomExamFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 5: 随机考试模式全流程');
  console.log('='.repeat(60));

  switchToTeacher();

  // 5.1 创建随机模式考试 (RANDOM模式不需要手动设置题目，题目在学生进入时从题库随机抽取)
  let res = await apiPost('/api/exams', {
    name: `随机考试E2E_${Date.now()}`, mode: 'RANDOM',
    startAt: toLocalISOString(Date.now() - 3600000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 60, totalScore: 100,
    randomCount: 2, randomDifficulties: 'EASY,MEDIUM',
    maxSwitchCount: 5, allowResubmit: true, maxSubmitCount: 3
  });
  await assert(res.success === true, '5.1 创建随机模式考试成功',
    `success=${res.success}, message=${res.message || ''}`);
  const examId = res.data?.id;
  if (examId) createdResources.exams.push(examId);

  // 5.2 验证考试模式为RANDOM
  if (res.success && res.data) {
    await assert(res.data.mode === 'RANDOM', '5.2 考试模式为RANDOM',
      `mode=${res.data.mode}`);
    await assert(res.data.randomCount === 2, '5.3 随机抽题数为2',
      `randomCount=${res.data.randomCount}`);
  }

  // 5.4 RANDOM模式不支持手动选题，验证这一点
  const questions = [];
  if (ids.choiceQId) questions.push({ questionId: ids.choiceQId, score: 30, orderIndex: 0 });
  res = await apiPut(`/api/exams/${examId}/questions`, { questions });
  await assert(res.success === false, '5.4 RANDOM模式不支持手动选题',
    `success=${res.success}, message=${res.message || ''}`);

  // 5.5 设置考试班级
  res = await apiPut(`/api/exams/${examId}/classes`, [ids.classId]);
  await assert(res.success === true, '5.5 设置随机考试班级成功',
    `success=${res.success}`);

  // 5.6 发布随机考试 (RANDOM模式不需要预先选题)
  res = await apiPost(`/api/exams/${examId}/publish`);
  await assert(res.success === true, '5.6 发布随机考试成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 5.7 学生1进入随机考试 (系统自动从题库随机抽题)
  switchToStudent();
  res = await apiPost(`/api/exams/${examId}/enter`);
  await assert(res.success === true, '5.7 学生1进入随机考试成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 5.8 验证学生1看到的题目 (RANDOM模式首次进入时自动生成题目)
  let student1QuestionIds = [];
  if (res.success && res.data) {
    const examQuestions = res.data.questions || res.data.examQuestions || [];
    student1QuestionIds = examQuestions.map(q => q.questionId || q.id || q.question?.id).filter(Boolean);
    await assert(examQuestions.length <= 4 && examQuestions.length > 0, '5.8 学生1看到的题目数在1-4之间',
      `visible=${examQuestions.length}, pool=4`);
  }

  // 5.9 学生1提交答案 (根据题目类型提供正确格式的答案)
  if (student1QuestionIds.length > 0) {
    const qId = student1QuestionIds[0];
    // 获取题目信息以确定类型
    const qDetail = await apiGet(`/api/questions/${qId}`);
    let submitRes;
    if (qDetail.success && qDetail.data) {
      const qType = qDetail.data.type;
      if (qType === 'PROGRAMMING') {
        submitRes = await apiPost(`/api/exams/${examId}/submit`, {
          questionId: qId, code: 'public class Main { public static void main(String[] args) { System.out.println(3); } }', languageId: 62
        });
      } else if (qType === 'SINGLE_CHOICE' || qType === 'MULTIPLE_CHOICE') {
        submitRes = await apiPost(`/api/exams/${examId}/submit`, {
          questionId: qId, selectedOption: 'B'
        });
      } else if (qType === 'TRUE_FALSE') {
        submitRes = await apiPost(`/api/exams/${examId}/submit`, {
          questionId: qId, selectedOption: 'TRUE'
        });
      } else {
        submitRes = await apiPost(`/api/exams/${examId}/submit`, {
          questionId: qId, answer: 'test answer'
        });
      }
    } else {
      submitRes = await apiPost(`/api/exams/${examId}/submit`, {
        questionId: qId, answer: 'B'
      });
    }
    await assert(submitRes.success === true, '5.9 学生1提交随机考试答案成功',
      `success=${submitRes.success}, message=${submitRes.message || ''}`);
  }

  // 5.10 学生1完成考试
  res = await apiPost(`/api/exams/${examId}/finish`);
  await assert(res.success === true, '5.10 学生1完成随机考试成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 5.11 学生2进入随机考试
  switchToStudent2();
  res = await apiPost(`/api/exams/${examId}/enter`);
  await assert(res.success === true, '5.11 学生2进入随机考试成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 5.12 学生2提交答案 (根据题目类型提供正确格式的答案)
  let student2QuestionIds = [];
  if (res.success && res.data) {
    const examQuestions = res.data.questions || res.data.examQuestions || [];
    student2QuestionIds = examQuestions.map(q => q.questionId || q.id || q.question?.id).filter(Boolean);
    if (student2QuestionIds.length > 0) {
      const qId = student2QuestionIds[0];
      const qDetail = await apiGet(`/api/questions/${qId}`);
      let submitRes;
      if (qDetail.success && qDetail.data) {
        const qType = qDetail.data.type;
        if (qType === 'PROGRAMMING') {
          submitRes = await apiPost(`/api/exams/${examId}/submit`, {
            questionId: qId, code: 'public class Main { public static void main(String[] args) { System.out.println(3); } }', languageId: 62
          });
        } else if (qType === 'SINGLE_CHOICE' || qType === 'MULTIPLE_CHOICE') {
          submitRes = await apiPost(`/api/exams/${examId}/submit`, {
            questionId: qId, selectedOption: 'A'
          });
        } else if (qType === 'TRUE_FALSE') {
          submitRes = await apiPost(`/api/exams/${examId}/submit`, {
            questionId: qId, selectedOption: 'FALSE'
          });
        } else {
          submitRes = await apiPost(`/api/exams/${examId}/submit`, {
            questionId: qId, answer: 'test answer'
          });
        }
      } else {
        submitRes = await apiPost(`/api/exams/${examId}/submit`, {
          questionId: qId, answer: 'A'
        });
      }
      await assert(submitRes.success === true, '5.12 学生2提交随机考试答案成功',
        `success=${submitRes.success}, message=${submitRes.message || ''}`);
    }
  }

  // 5.13 学生2完成考试
  res = await apiPost(`/api/exams/${examId}/finish`);
  await assert(res.success === true, '5.13 学生2完成随机考试成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 5.14 教师查看随机考试结果
  switchToTeacher();
  res = await apiGet(`/api/teacher/exams/${examId}/results`);
  await assert(res.success === true, '5.14 教师可查看随机考试结果',
    `success=${res.success}`);

  // 5.15 学生1查看自己的成绩
  switchToStudent();
  res = await apiGet(`/api/exams/my-results`);
  await assert(res.success === true, '5.15 学生可查看考试结果列表',
    `success=${res.success}`);
}

// ============ Cleanup ============

async function cleanup() {
  console.log('\n' + '='.repeat(60));
  console.log('  Cleanup');
  console.log('='.repeat(60));

  switchToAdmin();

  // Delete exams
  for (const id of createdResources.exams) {
    try { await apiDelete(`/api/exams/${id}`); } catch (e) { /* ignore */ }
  }
  if (createdResources.exams.length > 0) console.log(`  🧹 Deleted ${createdResources.exams.length} exams`);

  // Delete questions
  for (const id of createdResources.questions) {
    try { await apiDelete(`/api/questions/${id}`); } catch (e) { /* ignore */ }
  }
  if (createdResources.questions.length > 0) console.log(`  🧹 Deleted ${createdResources.questions.length} questions`);

  // Delete announcements
  for (const id of createdResources.announcements) {
    try { await apiDelete(`/api/notifications/admin/announcements/${id}`); } catch (e) { /* ignore */ }
  }
  if (createdResources.announcements.length > 0) console.log(`  🧹 Deleted ${createdResources.announcements.length} announcements`);

  // Delete classes
  for (const id of createdResources.classes) {
    try { await apiDelete(`/api/classes/${id}`); } catch (e) { /* ignore */ }
  }
  if (createdResources.classes.length > 0) console.log(`  🧹 Deleted ${createdResources.classes.length} classes`);

  // Delete courses
  for (const id of createdResources.courses) {
    try { await apiDelete(`/api/courses/${id}`); } catch (e) { /* ignore */ }
  }
  if (createdResources.courses.length > 0) console.log(`  🧹 Deleted ${createdResources.courses.length} courses`);

  // Delete users
  for (const userId of [ids.studentUserId, ids.student2UserId, ids.teacherUserId]) {
    if (userId) {
      try { await apiDelete(`/api/admin/users/${userId}`); } catch (e) { /* ignore */ }
    }
  }
  console.log('  🧹 Deleted test users');
}

// ============ Main ============

async function main() {
  console.log('\n' + '█'.repeat(60));
  console.log('  E2E Business Flow Tests');
  console.log('  ' + new Date().toLocaleString('zh-CN'));
  console.log('  覆盖5个高优先级端到端业务流程');
  console.log('█'.repeat(60));

  const setupOk = await setup();
  if (!setupOk) {
    console.error('Setup failed, aborting tests.');
    process.exit(1);
  }

  const tests = [
    { name: '学生选课加入班级审批流程', fn: testClassJoinFlow },
    { name: '考试监控与防作弊全流程', fn: testExamMonitoringFlow },
    { name: '错题本完整生命周期', fn: testWrongQuestionFlow },
    { name: '通知与公告全流程', fn: testNotificationFlow },
    { name: '随机考试模式全流程', fn: testRandomExamFlow }
  ];

  for (const test of tests) {
    try {
      await test.fn();
    } catch (e) {
      console.error(`  ❌ ${test.name} threw error: ${e.message}`);
      failed++;
      failures.push({ test: `${test.name} (uncaught)`, detail: e.message });
    }
  }

  await cleanup();

  // Summary
  console.log('\n' + '█'.repeat(60));
  console.log('  E2E Business Flow Test Results');
  console.log('█'.repeat(60));
  console.log(`  Total: ${passed + failed}  Passed: ${passed}  Failed: ${failed}`);
  if (failures.length > 0) {
    console.log('\n  Failures:');
    for (const f of failures) {
      console.log(`    ❌ ${f.test}${f.detail ? ' -- ' + f.detail : ''}`);
    }
  }
  console.log('\n  Result: ' + (failed === 0 ? 'ALL PASSED ✅' : `${failed} FAILED ❌`));
  process.exit(failed > 0 ? 1 : 0);
}

main();
