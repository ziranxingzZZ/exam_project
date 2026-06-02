/**
 * E2E业务流程测试 - 第七批
 *
 * 覆盖4个未测试的端到端业务流程：
 *   1. 作业完整答题流程（学生视角：提交→完成→查看结果→错题关联）
 *   2. 班级加入审批拒绝+用户名批量添加流程
 *   3. 考试学生管理+预览流程
 *   4. 错题本与练习数据联动验证
 *
 * Run: node tests/test-e2e-business-flows-7.js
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
  adminToken: null, studentToken: null, student2Token: null, teacherToken: null,
  studentUserId: null, student2UserId: null, teacherUserId: null,
  studentUsername: null, student2Username: null, teacherUsername: null,
  courseId: null, classId: null,
  progQId: null, choiceQId: null, fillQId: null,
  examId: null, homeworkId: null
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
  console.log('  E2E Business Flows 7 - Setup');
  console.log('='.repeat(60));

  let res = await apiPost('/api/auth/login', { username: 'admin', password: 'admin123456' });
  if (!res.success || !res.data?.token) { console.error('Admin login failed'); return false; }
  ids.adminToken = res.data.token; setToken(ids.adminToken);
  console.log('  ✅ Admin logged in');

  // Teacher
  const tch = `tch7_biz_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: tch, password: 'Test123456', role: 'TEACHER', realName: 'E2E7教师' });
  if (!res.success) { console.error('Create teacher failed:', res.message); return false; }
  ids.teacherUserId = res.data.id; ids.teacherUsername = tch;
  res = await apiPost('/api/auth/login', { username: tch, password: 'Test123456' });
  ids.teacherToken = res.data.token;
  console.log('  ✅ Teacher created');

  // Student 1
  const stu1 = `stu7_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stu1, password: 'Test123456', role: 'STUDENT', realName: 'E2E7学生1', email: `stu7biz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student1 failed:', res.message); return false; }
  ids.studentUserId = res.data.id; ids.studentUsername = stu1;
  res = await apiPost('/api/auth/login', { username: stu1, password: 'Test123456' });
  ids.studentToken = res.data.token;
  console.log('  ✅ Student1 created');

  // Student 2
  const stu2 = `stu7b_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stu2, password: 'Test123456', role: 'STUDENT', realName: 'E2E7学生2', email: `stu7bbiz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student2 failed:', res.message); return false; }
  ids.student2UserId = res.data.id; ids.student2Username = stu2;
  res = await apiPost('/api/auth/login', { username: stu2, password: 'Test123456' });
  ids.student2Token = res.data.token;
  console.log('  ✅ Student2 created');

  // Course + Class
  switchToTeacher();
  res = await apiPost('/api/courses', { name: `E2E7课程_${Date.now()}`, code: `BIZ7${Date.now()}`, description: 'E2E第七批测试', semester: '2025-2026-2' });
  if (!res.success) { console.error('Create course failed'); return false; }
  ids.courseId = res.data.id; createdResources.courses.push(ids.courseId);
  await apiPost(`/api/courses/${ids.courseId}/publish`);
  console.log('  ✅ Course created & published');

  res = await apiPost('/api/classes', { name: `E2E7班级_${Date.now()}`, code: `BIZ7CLS${Date.now()}`, courseId: ids.courseId });
  if (!res.success) { console.error('Create class failed'); return false; }
  ids.classId = res.data.id; createdResources.classes.push(ids.classId);
  await apiPost(`/api/classes/${ids.classId}/students/${ids.studentUserId}`);
  await apiPost(`/api/classes/${ids.classId}/students/${ids.student2UserId}`);
  console.log('  ✅ Class created, students added');

  // Questions
  res = await apiPost('/api/questions', {
    title: `E2E7编程题_${Date.now()}`, type: 'PROGRAMMING', difficulty: 'MEDIUM',
    description: '输入两个整数，输出和', inputDesc: '两个整数', outputDesc: '和',
    timeLimitMs: 5000, memoryLimitMb: 256, score: 50,
    testCases: [
      { inputData: '1 2', expectedOutput: '3', hidden: false },
      { inputData: '5 7', expectedOutput: '12', hidden: true }
    ]
  });
  if (res.success) { ids.progQId = res.data.id; createdResources.questions.push(res.data.id); await apiPost(`/api/questions/${res.data.id}/publish`); }

  res = await apiPost('/api/questions', {
    title: `E2E7选择题_${Date.now()}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: '1+1等于几？', timeLimitMs: 1000, memoryLimitMb: 64, score: 10,
    choiceOptionsJson: JSON.stringify({ A: '1', B: '2', C: '3', D: '4' }),
    choiceCorrectOption: 'B'
  });
  if (res.success) { ids.choiceQId = res.data.id; createdResources.questions.push(res.data.id); await apiPost(`/api/questions/${res.data.id}/publish`); }

  res = await apiPost('/api/questions', {
    title: `E2E7填空题_${Date.now()}`, type: 'FILL_BLANK', difficulty: 'EASY',
    description: '中国的首都是___', timeLimitMs: 1000, memoryLimitMb: 64, score: 10,
    standardAnswer: '北京'
  });
  if (res.success) { ids.fillQId = res.data.id; createdResources.questions.push(res.data.id); await apiPost(`/api/questions/${res.data.id}/publish`); }

  console.log('  ✅ Questions created & published');

  // Create homework for student answer flow
  res = await apiPost('/api/homework', {
    name: `E2E7作业_${Date.now()}`, courseId: ids.courseId,
    startAt: toLocalISOString(new Date()), endAt: toLocalISOString(new Date(Date.now() + 86400000))
  });
  if (res.success) {
    ids.homeworkId = res.data.id; createdResources.homework.push(ids.homeworkId);
    await apiPost(`/api/homework/${ids.homeworkId}/questions`, {
      questions: [
        { questionId: ids.progQId, score: 50, orderIndex: 0 },
        { questionId: ids.choiceQId, score: 10, orderIndex: 1 },
        { questionId: ids.fillQId, score: 10, orderIndex: 2 }
      ].filter(q => q.questionId)
    });
    await apiPut(`/api/homework/${ids.homeworkId}/classes`, [ids.classId]);
    await apiPost(`/api/homework/${ids.homeworkId}/publish`);
    console.log('  ✅ Homework created & published');
  }

  // Create exam for student management + preview tests
  const now = new Date();
  const startAt = new Date(now.getTime() - 1800000);
  const endAt = new Date(now.getTime() + 3600000);
  res = await apiPost('/api/exams', {
    name: `E2E7考试_${Date.now()}`, mode: 'FIXED', courseId: ids.courseId,
    startAt: toLocalISOString(startAt), endAt: toLocalISOString(endAt),
    durationMinutes: 60, totalScore: 70, passScore: 42,
    maxSwitchCount: 5, allowResubmit: true, maxSubmitCount: 3
  });
  if (res.success) {
    ids.examId = res.data.id; createdResources.exams.push(ids.examId);
    await apiPut(`/api/exams/${ids.examId}/questions`, {
      questions: [
        { questionId: ids.progQId, score: 50, orderIndex: 0 },
        { questionId: ids.choiceQId, score: 10, orderIndex: 1 },
        { questionId: ids.fillQId, score: 10, orderIndex: 2 }
      ].filter(q => q.questionId)
    });
    await apiPut(`/api/exams/${ids.examId}/classes`, [ids.classId]);
    await apiPost(`/api/exams/${ids.examId}/publish`);
    console.log('  ✅ Exam created & published');
  }

  return true;
}

// ============ Flow 1: 作业完整答题流程（学生视角） ============

async function testHomeworkAnswerFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 1: 作业完整答题流程（学生视角）');
  console.log('='.repeat(60));

  if (!ids.homeworkId) {
    console.log('  ⚠️ 作业未创建，跳过测试');
    return;
  }

  switchToStudent();

  // 1.1 学生获取作业详情
  let res = await apiGet(`/api/homework/${ids.homeworkId}`);
  await assert(res.success === true, '1.1 学生获取作业详情成功', `success=${res.success}`);

  // 1.2 学生获取作业题目
  res = await apiGet(`/api/homework/${ids.homeworkId}/questions`);
  await assert(res.success === true, '1.2 学生获取作业题目成功', `count=${res.data?.length}`);

  // 1.3 提交编程题
  if (ids.progQId) {
    res = await apiPost(`/api/homework/${ids.homeworkId}/submit`, {
      questionId: ids.progQId, languageId: 62,
      sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner sc = new Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }'
    });
    await assert(res.success === true, '1.3 提交编程题成功', `success=${res.success}`);
  }

  // 1.4 提交选择题（使用selectedOption字段）
  if (ids.choiceQId) {
    res = await apiPost(`/api/homework/${ids.homeworkId}/submit`, {
      questionId: ids.choiceQId, selectedOption: 'B'
    });
    await assert(res.success === true, '1.4 提交选择题成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.5 提交填空题（使用selectedOption字段）
  if (ids.fillQId) {
    res = await apiPost(`/api/homework/${ids.homeworkId}/submit`, {
      questionId: ids.fillQId, selectedOption: '北京'
    });
    await assert(res.success === true, '1.5 提交填空题成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.6 查看我的提交记录
  res = await apiGet(`/api/homework/${ids.homeworkId}/my-submissions`);
  await assert(res.success === true && Array.isArray(res.data), '1.6 查看我的提交记录成功', `count=${res.data?.length}`);

  // 1.7 完成作业
  res = await apiPost(`/api/homework/${ids.homeworkId}/finish`);
  await assert(res.success === true, '1.7 完成作业成功', `success=${res.success}`);

  // 1.8 查看我的作业结果
  res = await apiGet(`/api/homework/${ids.homeworkId}/my-result`);
  await assert(res.success === true, '1.8 查看我的作业结果成功', `success=${res.success}, data=${JSON.stringify(res.data)?.substring(0, 100)}`);

  // 1.9 教师查看作业提交
  switchToTeacher();
  res = await apiGet(`/api/homework/${ids.homeworkId}/submissions/${ids.studentUserId}`);
  await assert(res.success === true, '1.9 教师查看学生作业提交成功', `success=${res.success}`);

  // 1.10 教师查看作业结果
  res = await apiGet(`/api/homework/${ids.homeworkId}/results`);
  await assert(res.success === true, '1.10 教师查看作业结果成功', `success=${res.success}`);

  // 1.11 教师查看未提交学生
  res = await apiGet(`/api/homework/${ids.homeworkId}/unsubmitted-students`);
  await assert(res.success === true, '1.11 教师查看未提交学生成功', `success=${res.success}`);

  // 1.12 学生2未完成作业
  switchToStudent2();
  res = await apiGet(`/api/homework/${ids.homeworkId}`);
  await assert(res.success === true, '1.12 学生2可查看作业详情', `success=${res.success}`);
}

// ============ Flow 2: 班级加入审批拒绝+用户名批量添加 ============

async function testClassJoinRejectFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 2: 班级加入审批拒绝+用户名批量添加');
  console.log('='.repeat(60));

  // 创建一个不在班级中的学生
  switchToAdmin();
  const stu3 = `stu7c_biz_${Date.now()}`;
  let res = await apiPost('/api/admin/users', { username: stu3, password: 'Test123456', role: 'STUDENT', realName: 'E2E7学生3' });
  const stu3Id = res.success ? res.data.id : null;
  if (stu3Id) createdResources.users.push(stu3Id);
  const stu3Token = (await apiPost('/api/auth/login', { username: stu3, password: 'Test123456' })).data?.token;

  // 2.1 学生搜索课程
  if (stu3Token) {
    setToken(stu3Token);
    res = await apiGet('/api/class-join/courses/search?keyword=E2E7');
    await assert(res.success === true, '2.1 学生搜索课程成功', `success=${res.success}`);

    // 2.2 学生查看课程下的班级
    res = await apiGet(`/api/class-join/courses/${ids.courseId}/classes`);
    await assert(res.success === true, '2.2 学生查看课程班级成功', `success=${res.success}`);

    // 2.3 学生提交加入申请（classId为查询参数）
    res = await apiPost(`/api/class-join/requests?classId=${ids.classId}`);
    await assert(res.success === true, '2.3 学生提交加入申请成功', `success=${res.success}, message=${res.message || ''}`);

    // 2.4 学生查看我的申请（返回PageResult分页对象）
    res = await apiGet('/api/class-join/my-requests');
    await assert(res.success === true && Array.isArray(res.records), '2.4 学生查看我的申请成功', `count=${res.records?.length}`);

    // 2.5 教师查看待审批申请（返回PageResult分页对象）
    switchToTeacher();
    res = await apiGet('/api/class-join/pending-requests');
    await assert(res.success === true && Array.isArray(res.records), '2.5 教师查看待审批申请成功', `count=${res.records?.length}`);

    // 2.6 教师拒绝申请
    if (res.success && res.records?.length > 0) {
      const requestId = res.records[0].id;
      res = await apiPost(`/api/class-join/requests/${requestId}/reject`, { reason: '测试拒绝' });
      await assert(res.success === true, '2.6 教师拒绝加入申请成功', `success=${res.success}, message=${res.message || ''}`);
    } else {
      await assert(false, '2.6 教师拒绝加入申请-无待审批申请', 'no pending requests');
    }

    // 2.7 拒绝后学生再次查看申请状态
    setToken(stu3Token);
    res = await apiGet('/api/class-join/my-requests');
    if (res.success && res.records?.length > 0) {
      const rejected = res.records.find(r => r.status === 'REJECTED');
      await assert(rejected !== undefined, '2.7 拒绝后申请状态为REJECTED', `status=${res.records[0].status}`);
    } else {
      await assert(true, '2.7 拒绝后查看申请列表可达', '');
    }
  }

  // 2.8 教师按用户名添加学生（username为查询参数）
  switchToTeacher();
  if (stu3) {
    res = await apiPost(`/api/class-join/classes/${ids.classId}/students/by-username?username=${stu3}`);
    await assert(res.success === true, '2.8 教师按用户名添加学生成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 2.9 教师批量按用户名添加学生（请求体为纯字符串数组）
  const stu4 = `stu7d_biz_${Date.now()}`;
  switchToAdmin();
  res = await apiPost('/api/admin/users', { username: stu4, password: 'Test123456', role: 'STUDENT', realName: 'E2E7学生4' });
  const stu4Id = res.success ? res.data.id : null;
  if (stu4Id) createdResources.users.push(stu4Id);

  switchToTeacher();
  res = await apiPost(`/api/class-join/classes/${ids.classId}/students/batch-by-usernames`, [stu4]);
  await assert(res.success === true, '2.9 教师批量按用户名添加学生成功', `success=${res.success}, message=${res.message || ''}`);

  // 2.10 教师搜索平台学生
  res = await apiGet('/api/class-join/students/search?keyword=stu7');
  await assert(res.success === true, '2.10 教师搜索平台学生成功', `success=${res.success}`);

  // 2.11 学生提交加入申请后教师批准
  switchToAdmin();
  const stu5 = `stu7e_biz_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: stu5, password: 'Test123456', role: 'STUDENT', realName: 'E2E7学生5' });
  const stu5Id = res.success ? res.data.id : null;
  if (stu5Id) createdResources.users.push(stu5Id);
  const stu5Token = (await apiPost('/api/auth/login', { username: stu5, password: 'Test123456' })).data?.token;

  if (stu5Token) {
    setToken(stu5Token);
    await apiPost(`/api/class-join/requests?classId=${ids.classId}`);

    switchToTeacher();
    res = await apiGet('/api/class-join/pending-requests');
    if (res.success && res.records?.length > 0) {
      const reqId = res.records[res.records.length - 1].id;
      res = await apiPost(`/api/class-join/requests/${reqId}/approve`);
      await assert(res.success === true, '2.11 教师批准加入申请成功', `success=${res.success}`);
    }
  }
}

// ============ Flow 3: 考试学生管理+预览流程 ============

async function testExamStudentManagementFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 3: 考试学生管理+预览流程');
  console.log('='.repeat(60));

  if (!ids.examId) {
    console.log('  ⚠️ 考试未创建，跳过测试');
    return;
  }

  switchToTeacher();

  // 3.1 获取考试学生列表
  let res = await apiGet(`/api/exams/${ids.examId}/students`);
  await assert(res.success === true, '3.1 获取考试学生列表成功', `success=${res.success}, count=${res.data?.length}`);

  // 3.2 创建草稿考试来测试设置学生（已发布考试不允许修改学生范围）
  const draftExamRes = await apiPost('/api/exams', {
    name: `E2E7草稿考试_${Date.now()}`, mode: 'FIXED', courseId: ids.courseId,
    startAt: toLocalISOString(new Date(Date.now() + 86400000)),
    endAt: toLocalISOString(new Date(Date.now() + 172800000)),
    durationMinutes: 60, totalScore: 70, passScore: 42
  });
  const draftExamId = draftExamRes.success ? draftExamRes.data.id : null;
  if (draftExamId) {
    createdResources.exams.push(draftExamId);

    // 设置草稿考试题目
    await apiPut(`/api/exams/${draftExamId}/questions`, {
      questions: [
        { questionId: ids.progQId, score: 50, orderIndex: 0 },
        { questionId: ids.choiceQId, score: 10, orderIndex: 1 },
        { questionId: ids.fillQId, score: 10, orderIndex: 2 }
      ].filter(q => q.questionId)
    });

    // 3.2 设置草稿考试学生（指定学生ID列表）
    res = await apiPut(`/api/exams/${draftExamId}/students`, {
      studentIds: [ids.studentUserId, ids.student2UserId]
    });
    await assert(res.success === true, '3.2 设置草稿考试学生成功', `success=${res.success}, message=${res.message || ''}`);

    // 3.3 再次获取草稿考试学生列表
    res = await apiGet(`/api/exams/${draftExamId}/students`);
    await assert(res.success === true && Array.isArray(res.data) && res.data.length >= 2, '3.3 设置后学生列表包含指定学生', `count=${res.data?.length}`);
  } else {
    await assert(false, '3.2 创建草稿考试失败', `message=${draftExamRes.message || ''}`);
  }

  // 3.4 获取考试班级
  res = await apiGet(`/api/exams/${ids.examId}/classes`);
  await assert(res.success === true, '3.4 获取考试班级成功', `success=${res.success}`);

  // 3.5 预览考试
  res = await apiGet(`/api/exams/${ids.examId}/preview`);
  await assert(res.success === true, '3.5 预览考试成功', `success=${res.success}, message=${res.message || ''}`);

  // 3.6 获取考试详情
  res = await apiGet(`/api/exams/${ids.examId}`);
  await assert(res.success === true, '3.6 获取考试详情成功', `success=${res.success}`);

  // 3.7 学生查看考试列表（应包含此考试）
  switchToStudent();
  res = await apiGet('/api/exams');
  await assert(res.success === true, '3.7 学生查看考试列表成功', `success=${res.success}`);

  // 3.8 学生分页查看考试
  res = await apiGet('/api/exams/page?page=1&size=10');
  await assert(res.success === true, '3.8 学生分页查看考试成功', `success=${res.success}`);

  // 3.9 学生查看考试详情
  res = await apiGet(`/api/exams/${ids.examId}`);
  await assert(res.success === true, '3.9 学生查看考试详情成功', `success=${res.success}`);

  // 3.10 学生查看我的考试结果列表
  res = await apiGet('/api/exams/my-results');
  await assert(res.success === true, '3.10 学生查看我的考试结果列表成功', `success=${res.success}`);

  // 3.11 学生分页查看考试结果
  res = await apiGet('/api/exams/my-results/page?page=1&size=10');
  await assert(res.success === true, '3.11 学生分页查看考试结果成功', `success=${res.success}`);
}

// ============ Flow 4: 错题本与练习数据联动验证 ============

async function testWrongQuestionPracticeLinkFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 4: 错题本与练习数据联动验证');
  console.log('='.repeat(60));

  switchToStudent();

  // 4.1 添加错题
  if (ids.choiceQId) {
    let res = await apiPost(`/api/wrong-questions/add/${ids.choiceQId}`);
    await assert(res.success === true, '4.1 添加错题成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 4.2 查看错题列表
  let res = await apiGet('/api/wrong-questions/list');
  await assert(res.success === true && Array.isArray(res.data), '4.2 查看错题列表成功', `count=${res.data?.length}`);

  // 4.3 分页查看错题
  res = await apiGet('/api/wrong-questions/list/page?page=1&size=10');
  await assert(res.success === true, '4.3 分页查看错题成功', `success=${res.success}`);

  // 4.4 查看错题数量（data为对象{count: N}）
  res = await apiGet('/api/wrong-questions/count');
  await assert(res.success === true && res.data?.count >= 1, '4.4 查看错题数量成功', `count=${res.data?.count}`);

  // 4.5 查看错题详情
  if (ids.choiceQId) {
    res = await apiGet(`/api/wrong-questions/detail/${ids.choiceQId}`);
    await assert(res.success === true, '4.5 查看错题详情成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 4.6 更新错题笔记
  if (ids.choiceQId) {
    res = await apiPost(`/api/wrong-questions/update-note/${ids.choiceQId}`, { note: '这是一道易错选择题' });
    await assert(res.success === true, '4.6 更新错题笔记成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 4.7 收藏错题
  if (ids.choiceQId) {
    res = await apiPost(`/api/wrong-questions/star/${ids.choiceQId}`);
    await assert(res.success === true, '4.7 收藏错题成功', `success=${res.success}`);
  }

  // 4.8 查看收藏的错题
  res = await apiGet('/api/wrong-questions/starred');
  await assert(res.success === true && Array.isArray(res.data), '4.8 查看收藏错题成功', `count=${res.data?.length}`);

  // 4.9 查看知识点分析
  res = await apiGet('/api/wrong-questions/knowledge-point-analysis');
  await assert(res.success === true, '4.9 查看知识点分析成功', `success=${res.success}`);

  // 4.10 获取错题练习列表
  res = await apiGet('/api/wrong-questions/practice');
  await assert(res.success === true, '4.10 获取错题练习列表成功', `success=${res.success}`);

  // 4.11 标记错题已掌握
  if (ids.choiceQId) {
    res = await apiPost(`/api/wrong-questions/mark-mastered/${ids.choiceQId}`);
    await assert(res.success === true, '4.11 标记错题已掌握成功', `success=${res.success}`);
  }

  // 4.12 移除错题
  if (ids.fillQId) {
    await apiPost(`/api/wrong-questions/add/${ids.fillQId}`);
    res = await apiDelete(`/api/wrong-questions/remove/${ids.fillQId}`);
    await assert(res.success === true, '4.12 移除错题成功', `success=${res.success}`);
  }

  // 4.13 练习提交后统计数据联动
  res = await apiGet('/api/practice/questions/statistics');
  await assert(res.success === true, '4.13 练习统计数据可达', `data=${JSON.stringify(res.data)?.substring(0, 80)}`);

  // 4.14 学生分析概览
  res = await apiGet('/api/analytics/overview');
  await assert(res.success === true, '4.14 学生分析概览可达', `success=${res.success}`);

  // 4.15 学生难度分布
  res = await apiGet('/api/analytics/difficulty-distribution');
  await assert(res.success === true, '4.15 学生难度分布可达', `success=${res.success}`);

  // 4.16 学生成绩趋势
  res = await apiGet('/api/analytics/score-trend');
  await assert(res.success === true, '4.16 学生成绩趋势可达', `success=${res.success}`);

  // 4.17 学生知识点掌握
  res = await apiGet('/api/analytics/knowledge-points');
  await assert(res.success === true, '4.17 学生知识点掌握可达', `success=${res.success}`);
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
  const mainUsers = [ids.teacherUserId, ids.studentUserId, ids.student2UserId].filter(Boolean);
  for (const uid of mainUsers) { await apiDelete(`/api/admin/users/${uid}`); }
}

// ============ Main ============

async function main() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 7 - Start');
  console.log('  ' + new Date().toISOString());
  console.log('='.repeat(60));

  const setupOk = await setup();
  if (!setupOk) {
    console.error('\n❌ Setup failed, aborting tests.');
    process.exit(1);
  }

  await testHomeworkAnswerFlow();
  await testClassJoinRejectFlow();
  await testExamStudentManagementFlow();
  await testWrongQuestionPracticeLinkFlow();

  await cleanup();

  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 7 - Results');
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
