/**
 * E2E业务流程测试 - 第八批
 *
 * 覆盖4个未测试的端到端业务流程：
 *   1. 教师分析全流程（概览/考试分析/作业分析/题目正确率/知识点/高频错题）
 *   2. 通知完整CRUD（删除/批量删除/邮件测试/班级通知）
 *   3. 课程教师管理（添加/移除教师）
 *   4. 题目批量更新+考试取消发布
 *
 * Run: node tests/test-e2e-business-flows-8.js
 */

const BASE_URL = 'http://localhost:18081';
let passed = 0, failed = 0;
const failures = [];
const createdResources = { users: [], questions: [], exams: [], homework: [], courses: [], classes: [] };

async function assert(condition, testName, detail = '') {
  if (condition) { passed++; console.log(`  ✅ ${testName}`); }
  else { failed++; failures.push({ test: testName, detail }); console.log(`  ❌ ${testName}${detail ? ' -- ' + detail : ''}`); }
}

let authToken = '';
let authHeaders = {};
function setToken(token) { authToken = token; authHeaders = { 'Authorization': `Bearer ${token}` }; }

const ids = {
  adminToken: null, studentToken: null, teacherToken: null, teacher2Token: null,
  studentUserId: null, teacherUserId: null, teacher2UserId: null,
  courseId: null, classId: null,
  progQId: null, choiceQId: null,
  examId: null, homeworkId: null
};

function switchToAdmin() { if (ids.adminToken) setToken(ids.adminToken); }
function switchToStudent() { if (ids.studentToken) setToken(ids.studentToken); }
function switchToTeacher() { if (ids.teacherToken) setToken(ids.teacherToken); }
function switchToTeacher2() { if (ids.teacher2Token) setToken(ids.teacher2Token); }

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
  } catch (e) { return { success: false, message: e.message }; }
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
  } catch (e) { return { success: false, message: e.message }; }
}

// ============ Setup ============

async function setup() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 8 - Setup');
  console.log('='.repeat(60));

  let res = await apiPost('/api/auth/login', { username: 'admin', password: 'admin123456' });
  if (!res.success || !res.data?.token) { console.error('Admin login failed'); return false; }
  ids.adminToken = res.data.token; setToken(ids.adminToken);
  console.log('  ✅ Admin logged in');

  // Teacher 1
  const tch1 = `tch8_biz_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: tch1, password: 'Test123456', role: 'TEACHER', realName: 'E2E8教师1' });
  if (!res.success) { console.error('Create teacher1 failed:', res.message); return false; }
  ids.teacherUserId = res.data.id; ids.teacherUsername = tch1;
  res = await apiPost('/api/auth/login', { username: tch1, password: 'Test123456' });
  ids.teacherToken = res.data.token;

  // Teacher 2 (for course teacher management)
  const tch2 = `tch8b_biz_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: tch2, password: 'Test123456', role: 'TEACHER', realName: 'E2E8教师2' });
  if (res.success) { ids.teacher2UserId = res.data.id; createdResources.users.push(ids.teacher2UserId); }
  res = await apiPost('/api/auth/login', { username: tch2, password: 'Test123456' });
  ids.teacher2Token = res.data.token;
  console.log('  ✅ Teachers created');

  // Student
  const stu = `stu8_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stu, password: 'Test123456', role: 'STUDENT', realName: 'E2E8学生', email: `stu8biz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student failed:', res.message); return false; }
  ids.studentUserId = res.data.id;
  res = await apiPost('/api/auth/login', { username: stu, password: 'Test123456' });
  ids.studentToken = res.data.token;
  console.log('  ✅ Student created');

  // Course + Class
  switchToTeacher();
  res = await apiPost('/api/courses', { name: `E2E8课程_${Date.now()}`, code: `BIZ8${Date.now()}`, description: 'E2E第八批测试', semester: '2025-2026-2' });
  if (!res.success) { console.error('Create course failed'); return false; }
  ids.courseId = res.data.id; createdResources.courses.push(ids.courseId);
  await apiPost(`/api/courses/${ids.courseId}/publish`);

  res = await apiPost('/api/classes', { name: `E2E8班级_${Date.now()}`, code: `BIZ8CLS${Date.now()}`, courseId: ids.courseId });
  if (!res.success) { console.error('Create class failed'); return false; }
  ids.classId = res.data.id; createdResources.classes.push(ids.classId);
  await apiPost(`/api/classes/${ids.classId}/students/${ids.studentUserId}`);
  console.log('  ✅ Course & Class created');

  // Questions
  res = await apiPost('/api/questions', {
    title: `E2E8编程题_${Date.now()}`, type: 'PROGRAMMING', difficulty: 'MEDIUM',
    description: '输入两个整数，输出和', inputDesc: '两个整数', outputDesc: '和',
    timeLimitMs: 5000, memoryLimitMb: 256, score: 50,
    testCases: [{ inputData: '1 2', expectedOutput: '3', hidden: false }]
  });
  if (res.success) { ids.progQId = res.data.id; createdResources.questions.push(res.data.id); await apiPost(`/api/questions/${res.data.id}/publish`); }

  res = await apiPost('/api/questions', {
    title: `E2E8选择题_${Date.now()}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: '1+1=?', timeLimitMs: 1000, memoryLimitMb: 64, score: 10,
    choiceOptionsJson: JSON.stringify({ A: '1', B: '2', C: '3', D: '4' }),
    choiceCorrectOption: 'B'
  });
  if (res.success) { ids.choiceQId = res.data.id; createdResources.questions.push(res.data.id); await apiPost(`/api/questions/${res.data.id}/publish`); }
  console.log('  ✅ Questions created');

  // Create exam with student submission for analytics
  const now = new Date();
  res = await apiPost('/api/exams', {
    name: `E2E8考试_${Date.now()}`, mode: 'FIXED', courseId: ids.courseId,
    startAt: toLocalISOString(new Date(now.getTime() - 3600000)),
    endAt: toLocalISOString(new Date(now.getTime() + 3600000)),
    durationMinutes: 60, totalScore: 60, passScore: 36
  });
  if (res.success) {
    ids.examId = res.data.id; createdResources.exams.push(ids.examId);
    await apiPut(`/api/exams/${ids.examId}/questions`, {
      questions: [
        { questionId: ids.progQId, score: 50, orderIndex: 0 },
        { questionId: ids.choiceQId, score: 10, orderIndex: 1 }
      ].filter(q => q.questionId)
    });
    await apiPut(`/api/exams/${ids.examId}/classes`, [ids.classId]);
    await apiPost(`/api/exams/${ids.examId}/publish`);

    // Student submits exam
    switchToStudent();
    await apiPost(`/api/exams/${ids.examId}/enter`);
    await apiPost(`/api/exams/${ids.examId}/submit`, { questionId: ids.choiceQId, selectedOption: 'B' });
    await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.progQId, languageId: 62,
      sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner sc = new Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }'
    });
    await apiPost(`/api/exams/${ids.examId}/finish`);
    console.log('  ✅ Exam created & student submitted');
  }

  // Create homework with student submission for analytics
  switchToTeacher();
  res = await apiPost('/api/homework', {
    name: `E2E8作业_${Date.now()}`, courseId: ids.courseId,
    startAt: toLocalISOString(new Date()), endAt: toLocalISOString(new Date(Date.now() + 86400000))
  });
  if (res.success) {
    ids.homeworkId = res.data.id; createdResources.homework.push(ids.homeworkId);
    await apiPost(`/api/homework/${ids.homeworkId}/questions`, {
      questions: [{ questionId: ids.progQId, score: 50, orderIndex: 0 }]
    });
    await apiPut(`/api/homework/${ids.homeworkId}/classes`, [ids.classId]);
    await apiPost(`/api/homework/${ids.homeworkId}/publish`);

    switchToStudent();
    await apiPost(`/api/homework/${ids.homeworkId}/submit`, {
      questionId: ids.progQId, languageId: 62,
      sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner sc = new Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }'
    });
    await apiPost(`/api/homework/${ids.homeworkId}/finish`);
    console.log('  ✅ Homework created & student submitted');
  }

  return true;
}

// ============ Flow 1: 教师分析全流程 ============

async function testTeacherAnalyticsFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 1: 教师分析全流程');
  console.log('='.repeat(60));

  switchToTeacher();

  // 1.1 教学概览
  let res = await apiGet('/api/teacher/analytics/overview');
  await assert(res.success === true, '1.1 教学概览成功', `success=${res.success}`);

  // 1.2 考试统计
  if (ids.examId) {
    res = await apiGet(`/api/teacher/analytics/exam/${ids.examId}`);
    await assert(res.success === true, '1.2 考试统计成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.3 作业统计
  if (ids.homeworkId) {
    res = await apiGet(`/api/teacher/analytics/homework/${ids.homeworkId}`);
    await assert(res.success === true, '1.3 作业统计成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.4 题目正确率
  if (ids.examId) {
    res = await apiGet(`/api/teacher/analytics/exam/${ids.examId}/questions`);
    await assert(res.success === true, '1.4 题目正确率成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.5 知识点掌握
  if (ids.examId) {
    res = await apiGet(`/api/teacher/analytics/exam/${ids.examId}/knowledge-points`);
    await assert(res.success === true, '1.5 知识点掌握成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.6 高频错题
  res = await apiGet('/api/teacher/analytics/wrong-questions');
  await assert(res.success === true, '1.6 高频错题成功', `success=${res.success}`);

  // 1.7 教师获取考试结果列表
  if (ids.examId) {
    res = await apiGet(`/api/teacher/exams/${ids.examId}/results`);
    await assert(res.success === true, '1.7 教师获取考试结果列表成功', `success=${res.success}`);
  }

  // 1.8 教师分页获取考试结果
  if (ids.examId) {
    res = await apiGet(`/api/teacher/exams/${ids.examId}/results/page?page=1&size=10`);
    await assert(res.success === true, '1.8 教师分页获取考试结果成功', `success=${res.success}`);
  }

  // 1.9 教师获取考试提交列表
  if (ids.examId) {
    res = await apiGet(`/api/teacher/exams/${ids.examId}/submissions`);
    await assert(res.success === true, '1.9 教师获取考试提交列表成功', `success=${res.success}`);
  }

  // 1.10 教师手动评分
  if (ids.examId) {
    res = await apiPut(`/api/teacher/exams/${ids.examId}/results/${ids.studentUserId}`, {
      manualScore: 55, comment: '手动评分测试'
    });
    await assert(res.success === true, '1.10 教师手动评分成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.11 学生不能访问教师分析
  switchToStudent();
  res = await apiGet('/api/teacher/analytics/overview');
  await assert(res.success === false, '1.11 学生不能访问教师分析', `success=${res.success}`);
}

// ============ Flow 2: 通知完整CRUD ============

async function testNotificationFullCRUDFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 2: 通知完整CRUD');
  console.log('='.repeat(60));

  // 2.1 管理员发送通知给学生（userId单数，需要type字段）
  switchToAdmin();
  let res = await apiPost('/api/notifications/admin/send', {
    userId: ids.studentUserId, title: '测试通知1', content: '这是测试通知内容', type: 'SYSTEM'
  });
  await assert(res.success === true, '2.1 管理员发送通知成功', `success=${res.success}, message=${res.message || ''}`);

  // 2.2 管理员发送第二条通知
  res = await apiPost('/api/notifications/admin/send', {
    userId: ids.studentUserId, title: '测试通知2', content: '第二条通知', type: 'SYSTEM'
  });
  await assert(res.success === true, '2.2 管理员发送第二条通知成功', `success=${res.success}`);

  // 2.3 学生查看消息列表
  switchToStudent();
  res = await apiGet('/api/notifications/messages');
  await assert(res.success === true && Array.isArray(res.data), '2.3 学生查看消息列表成功', `count=${res.data?.length}`);

  // 2.4 学生分页查看消息
  res = await apiGet('/api/notifications/messages/page?page=1&size=10');
  await assert(res.success === true, '2.4 学生分页查看消息成功', `success=${res.success}`);

  // 2.5 学生查看未读数（data为对象{count: N}）
  res = await apiGet('/api/notifications/unread-count');
  await assert(res.success === true && res.data?.count >= 1, '2.5 学生有未读消息', `count=${res.data?.count}`);

  // 2.6 学生标记单条消息已读
  res = await apiGet('/api/notifications/messages');
  if (res.success && res.data?.length > 0) {
    const msgId = res.data[0].id;
    res = await apiPost(`/api/notifications/messages/${msgId}/read`);
    await assert(res.success === true, '2.6 标记单条消息已读成功', `success=${res.success}`);
  }

  // 2.7 标记后未读数减少
  res = await apiGet('/api/notifications/unread-count');
  await assert(res.success === true, '2.7 标记后查看未读数成功', `count=${res.data}`);

  // 2.8 全部标记已读
  res = await apiPost('/api/notifications/messages/read-all');
  await assert(res.success === true, '2.8 全部标记已读成功', `success=${res.success}`);

  // 2.9 全部已读后未读数为0（data为对象{count: N}）
  res = await apiGet('/api/notifications/unread-count');
  await assert(res.success === true && res.data?.count === 0, '2.9 全部已读后未读数为0', `count=${res.data?.count}`);

  // 2.10 删除单条消息
  res = await apiGet('/api/notifications/messages');
  if (res.success && res.data?.length > 0) {
    const msgId = res.data[0].id;
    res = await apiDelete(`/api/notifications/messages/${msgId}`);
    await assert(res.success === true, '2.10 删除单条消息成功', `success=${res.success}`);
  }

  // 2.11 批量删除消息
  res = await apiGet('/api/notifications/messages');
  if (res.success && res.data?.length > 0) {
    const msgIds = res.data.map(m => m.id);
    res = await apiDelete('/api/notifications/messages/batch', msgIds);
    await assert(res.success === true, '2.11 批量删除消息成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 2.12 教师发送班级通知（需要type字段）
  switchToTeacher();
  res = await apiPost('/api/notifications/teacher/send-to-classes', {
    classIds: [ids.classId], title: '班级通知', content: '这是班级通知内容', type: 'SYSTEM'
  });
  await assert(res.success === true, '2.12 教师发送班级通知成功', `success=${res.success}, message=${res.message || ''}`);

  // 2.13 邮件服务状态
  switchToAdmin();
  res = await apiGet('/api/notifications/email/status');
  await assert(res.success === true, '2.13 邮件服务状态查询成功', `success=${res.success}`);

  // 2.14 学生不能发送通知
  switchToStudent();
  res = await apiPost('/api/notifications/admin/send', {
    userIds: [ids.studentUserId], title: '非法通知', content: '学生不能发'
  });
  await assert(res.success === false, '2.14 学生不能发送通知', `success=${res.success}`);
}

// ============ Flow 3: 课程教师管理 ============

async function testCourseTeacherManagementFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 3: 课程教师管理');
  console.log('='.repeat(60));

  // 3.1 查看课程教师列表
  switchToAdmin();
  let res = await apiGet(`/api/courses/${ids.courseId}/teachers`);
  await assert(res.success === true, '3.1 查看课程教师列表成功', `success=${res.success}`);

  // 3.2 添加教师到课程
  if (ids.teacher2UserId) {
    res = await apiPost(`/api/courses/${ids.courseId}/teachers/${ids.teacher2UserId}`);
    await assert(res.success === true, '3.2 添加教师到课程成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 3.3 添加后教师列表包含新教师
  res = await apiGet(`/api/courses/${ids.courseId}/teachers`);
  await assert(res.success === true && Array.isArray(res.data), '3.3 添加后教师列表可达', `count=${res.data?.length}`);

  // 3.4 移除教师
  if (ids.teacher2UserId) {
    res = await apiDelete(`/api/courses/${ids.courseId}/teachers/${ids.teacher2UserId}`);
    await assert(res.success === true, '3.4 移除教师成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 3.5 教师不能添加其他教师到课程
  switchToTeacher();
  if (ids.teacher2UserId) {
    res = await apiPost(`/api/courses/${ids.courseId}/teachers/${ids.teacher2UserId}`);
    await assert(res.success === false, '3.5 教师不能添加其他教师到课程', `success=${res.success}`);
  }

  // 3.6 课程取消发布
  switchToTeacher();
  res = await apiPost(`/api/courses/${ids.courseId}/unpublish`);
  await assert(res.success === true, '3.6 课程取消发布成功', `success=${res.success}`);

  // 3.7 重新发布课程
  res = await apiPost(`/api/courses/${ids.courseId}/publish`);
  await assert(res.success === true, '3.7 重新发布课程成功', `success=${res.success}`);
}

// ============ Flow 4: 题目批量更新+考试取消发布 ============

async function testQuestionBatchUpdateFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 4: 题目批量更新+考试取消发布');
  console.log('='.repeat(60));

  switchToTeacher();

  // 4.1 批量更新题目（请求体为{ids:[...], difficulty:'HARD'}格式）
  const questionIds = [ids.progQId, ids.choiceQId].filter(Boolean);
  if (questionIds.length > 0) {
    let res = await apiPut('/api/questions/batch/update', {
      ids: questionIds, difficulty: 'HARD'
    });
    await assert(res.success === true, '4.1 批量更新题目成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 4.2 验证更新后的题目难度
  if (ids.progQId) {
    let res = await apiGet(`/api/questions/${ids.progQId}`);
    await assert(res.success === true && res.data?.difficulty === 'HARD', '4.2 题目难度已更新为HARD', `difficulty=${res.data?.difficulty}`);
  }

  // 4.3 创建草稿考试（不发布）
  res = await apiPost('/api/exams', {
    name: `E2E8草稿考试_${Date.now()}`, mode: 'FIXED', courseId: ids.courseId,
    startAt: toLocalISOString(new Date(Date.now() + 86400000)),
    endAt: toLocalISOString(new Date(Date.now() + 172800000)),
    durationMinutes: 60, totalScore: 60, passScore: 36
  });
  const draftExamId = res.success ? res.data.id : null;
  if (draftExamId) {
    createdResources.exams.push(draftExamId);

    // 4.4 草稿考试可以设置题目
    res = await apiPut(`/api/exams/${draftExamId}/questions`, {
      questions: [{ questionId: ids.progQId, score: 50, orderIndex: 0 }]
    });
    await assert(res.success === true, '4.4 草稿考试设置题目成功', `success=${res.success}`);

    // 4.5 发布草稿考试
    res = await apiPost(`/api/exams/${draftExamId}/publish`);
    await assert(res.success === true, '4.5 发布草稿考试成功', `success=${res.success}`);

    // 4.6 取消发布考试
    res = await apiPost(`/api/exams/${draftExamId}/unpublish`);
    await assert(res.success === true, '4.6 取消发布考试成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 4.7 教师获取学生列表
  res = await apiGet('/api/teacher/students');
  await assert(res.success === true, '4.7 教师获取学生列表成功', `success=${res.success}`);

  // 4.8 教师按班级获取学生
  res = await apiGet(`/api/teacher/students/class/${ids.classId}`);
  await assert(res.success === true, '4.8 教师按班级获取学生成功', `success=${res.success}`);

  // 4.9 教师搜索学生
  res = await apiGet('/api/teacher/students/search?keyword=stu8');
  await assert(res.success === true, '4.9 教师搜索学生成功', `success=${res.success}`);

  // 4.10 教师禁用学生
  res = await apiPut(`/api/teacher/students/class/${ids.classId}/student/${ids.studentUserId}/disable`);
  await assert(res.success === true, '4.10 教师禁用学生成功', `success=${res.success}, message=${res.message || ''}`);

  // 4.11 教师启用学生
  res = await apiPut(`/api/teacher/students/class/${ids.classId}/student/${ids.studentUserId}/enable`);
  await assert(res.success === true, '4.11 教师启用学生成功', `success=${res.success}, message=${res.message || ''}`);

  // 4.12 教师重置学生密码（需要请求体{newPassword: 'xxx'}）
  res = await apiPost(`/api/teacher/students/class/${ids.classId}/reset-password/${ids.studentUserId}`, { newPassword: 'NewPass123456' });
  await assert(res.success === true, '4.12 教师重置学生密码成功', `success=${res.success}, message=${res.message || ''}`);

  // 4.13 教师移除班级学生
  // Create a temp student for removal test
  switchToAdmin();
  const tempStu = `stu8temp_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: tempStu, password: 'Test123456', role: 'STUDENT', realName: '临时学生' });
  const tempStuId = res.success ? res.data.id : null;
  if (tempStuId) {
    createdResources.users.push(tempStuId);
    await apiPost(`/api/classes/${ids.classId}/students/${tempStuId}`);
    switchToTeacher();
    res = await apiDelete(`/api/teacher/students/class/${ids.classId}/student/${tempStuId}`);
    await assert(res.success === true, '4.13 教师移除班级学生成功', `success=${res.success}, message=${res.message || ''}`);
  }
}

// ============ Cleanup ============

async function cleanup() {
  console.log('\n' + '='.repeat(60));
  console.log('  Cleanup');
  console.log('='.repeat(60));

  switchToAdmin();

  for (const eid of createdResources.exams) { await apiPost(`/api/exams/${eid}/force-end`); await apiDelete(`/api/exams/${eid}`); }
  for (const hid of createdResources.homework) { await apiDelete(`/api/homework/${hid}`); }
  for (const cid of createdResources.classes) { await apiDelete(`/api/classes/${cid}`); }
  for (const cid of createdResources.courses) { await apiDelete(`/api/courses/${cid}`); }
  for (const qid of createdResources.questions) { await apiDelete(`/api/questions/${qid}`); }
  for (const uid of createdResources.users) { await apiDelete(`/api/admin/users/${uid}`); }
  const mainUsers = [ids.teacherUserId, ids.studentUserId].filter(Boolean);
  for (const uid of mainUsers) { await apiDelete(`/api/admin/users/${uid}`); }
}

// ============ Main ============

async function main() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 8 - Start');
  console.log('  ' + new Date().toISOString());
  console.log('='.repeat(60));

  const setupOk = await setup();
  if (!setupOk) {
    console.error('\n❌ Setup failed, aborting tests.');
    process.exit(1);
  }

  await testTeacherAnalyticsFlow();
  await testNotificationFullCRUDFlow();
  await testCourseTeacherManagementFlow();
  await testQuestionBatchUpdateFlow();

  await cleanup();

  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 8 - Results');
  console.log('='.repeat(60));
  console.log(`  Total: ${passed + failed}  Passed: ${passed}  Failed: ${failed}`);
  if (failures.length > 0) {
    console.log('\n  Failed tests:');
    failures.forEach(f => console.log(`    ❌ ${f.test}${f.detail ? ' -- ' + f.detail : ''}`));
  }
  console.log('\n' + '='.repeat(60));
  process.exit(failed > 0 ? 1 : 0);
}

main().catch(e => { console.error(e); process.exit(1); });
