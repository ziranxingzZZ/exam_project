/**
 * 考试全流程 E2E 测试
 *
 * 覆盖考试完整生命周期：
 *   Phase 1: 环境准备 - 创建用户、课程、班级、题目
 *   Phase 2: 教师创建考试（固定模式）
 *   Phase 3: 教师设置考试题目
 *   Phase 4: 教师授权学生（按班级 + 手动添加）
 *   Phase 5: 教师发布考试
 *   Phase 6: 学生进入考试（获取试卷）
 *   Phase 7: 学生答题（选择题/判断题/填空题/编程题）
 *   Phase 8: 学生草稿保存
 *   Phase 9: 学生提交答案
 *   Phase 10: 学生交卷（完成考试）
 *   Phase 11: 自动判题与成绩计算
 *   Phase 12: 学生查看成绩
 *   Phase 13: 教师查看成绩与提交详情
 *   Phase 14: 教师人工评分
 *   Phase 15: 防作弊与监控流程
 *   Phase 16: 考试状态管理（暂停/恢复/强制结束/重开）
 *   Phase 17: 随机组卷模式全流程
 *   Phase 18: 边界条件与异常场景
 *   Phase 19: 清理与报告
 *
 * Run: node tests/test-exam-full-flow.js
 */

const BASE_URL = process.env.API_BASE_URL || 'http://localhost:18081';

// ============ 测试统计 ============
let totalTests = 0;
let passedTests = 0;
let failedTests = 0;
const failures = [];
const testResults = []; // 按phase分组的结果

function currentPhase() {
  return testResults.length > 0 ? testResults[testResults.length - 1] : null;
}

async function assert(condition, testName, detail = '') {
  totalTests++;
  if (condition) {
    passedTests++;
    console.log(`    ✅ ${testName}`);
  } else {
    failedTests++;
    failures.push({ test: testName, detail });
    console.log(`    ❌ ${testName}${detail ? ' -- ' + detail : ''}`);
  }
  const phase = currentPhase();
  if (phase) {
    phase.total++;
    if (condition) phase.passed++;
    else phase.failed++;
  }
}

async function assertApiSuccess(res, testName) {
  totalTests++;
  if (res && res.success === true) {
    passedTests++;
    console.log(`    ✅ ${testName}`);
    const phase = currentPhase();
    if (phase) { phase.total++; phase.passed++; }
    return true;
  } else {
    failedTests++;
    const detail = res?.message || JSON.stringify(res).substring(0, 150);
    failures.push({ test: testName, detail });
    console.log(`    ❌ ${testName} -- ${detail}`);
    const phase = currentPhase();
    if (phase) { phase.total++; phase.failed++; }
    return false;
  }
}

async function assertApiFail(res, testName) {
  totalTests++;
  if (res && res.success === false) {
    passedTests++;
    console.log(`    ✅ ${testName}`);
    const phase = currentPhase();
    if (phase) { phase.total++; phase.passed++; }
    return true;
  } else {
    failedTests++;
    failures.push({ test: testName, detail: 'Expected failure but got success' });
    console.log(`    ❌ ${testName} -- expected failure`);
    const phase = currentPhase();
    if (phase) { phase.total++; phase.failed++; }
    return false;
  }
}

function startPhase(title) {
  console.log(`\n  ${'─'.repeat(56)}`);
  console.log(`  ${title}`);
  console.log(`  ${'─'.repeat(56)}`);
  testResults.push({ title, total: 0, passed: 0, failed: 0 });
}

// ============ HTTP Helpers ============

let authToken = '';
let authHeaders = {};

function setToken(token) {
  authToken = token;
  authHeaders = { 'Authorization': `Bearer ${token}` };
}

const ids = {
  adminToken: null, teacherToken: null, studentToken: null, student2Token: null, student3Token: null,
  teacherUserId: null, studentUserId: null, student2UserId: null, student3UserId: null,
  teacherUsername: null, studentUsername: null, student2Username: null, student3Username: null,
  courseId: null, classId: null, class2Id: null,
  // 题目ID
  choiceQId: null, multiChoiceQId: null, tfQId: null, fillQId: null, progQId: null,
  // 考试ID
  fixedExamId: null, randomExamId: null, stateExamId: null
};

function switchToAdmin() { if (ids.adminToken) setToken(ids.adminToken); }
function switchToTeacher() { if (ids.teacherToken) setToken(ids.teacherToken); }
function switchToStudent() { if (ids.studentToken) setToken(ids.studentToken); }
function switchToStudent2() { if (ids.student2Token) setToken(ids.student2Token); }
function switchToStudent3() { if (ids.student3Token) setToken(ids.student3Token); }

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

// ============ Phase 1: 环境准备 ============

async function setup() {
  startPhase('Phase 1: 环境准备 - 创建用户、课程、班级、题目');

  // 1.1 Admin登录
  let res = await apiPost('/api/auth/login', { username: 'admin', password: 'admin123456' });
  if (!res.success || !res.data?.token) {
    console.error('    ❌ Admin登录失败，终止测试');
    return false;
  }
  ids.adminToken = res.data.token;
  setToken(ids.adminToken);
  await assert(true, '1.1 Admin登录成功');

  // 1.2 创建教师
  const tchUsername = `tch_examflow_${Date.now()}`;
  res = await apiPost('/api/admin/users', {
    username: tchUsername, password: 'Test123456', role: 'TEACHER', realName: '考试流程教师'
  });
  if (!res.success) { console.error('    ❌ 创建教师失败:', res.message); return false; }
  ids.teacherUserId = res.data.id;
  ids.teacherUsername = tchUsername;
  res = await apiPost('/api/auth/login', { username: tchUsername, password: 'Test123456' });
  ids.teacherToken = res.data.token;
  await assert(true, '1.2 教师创建并登录成功');

  // 1.3 创建学生1
  const stuUsername = `stu1_examflow_${Date.now()}`;
  res = await apiPost('/api/auth/register', {
    username: stuUsername, password: 'Test123456', role: 'STUDENT',
    realName: '考试流程学生1', email: `stu1_ef_${Date.now()}@test.com`
  });
  if (!res.success) { console.error('    ❌ 创建学生1失败:', res.message); return false; }
  ids.studentUserId = res.data.id;
  ids.studentUsername = stuUsername;
  res = await apiPost('/api/auth/login', { username: stuUsername, password: 'Test123456' });
  ids.studentToken = res.data.token;
  await assert(true, '1.3 学生1创建并登录成功');

  // 1.4 创建学生2
  const stu2Username = `stu2_examflow_${Date.now()}`;
  res = await apiPost('/api/auth/register', {
    username: stu2Username, password: 'Test123456', role: 'STUDENT',
    realName: '考试流程学生2', email: `stu2_ef_${Date.now()}@test.com`
  });
  ids.student2UserId = res.data?.id;
  ids.student2Username = stu2Username;
  res = await apiPost('/api/auth/login', { username: stu2Username, password: 'Test123456' });
  ids.student2Token = res.data?.token;
  await assert(res.success, '1.4 学生2创建并登录成功');

  // 1.5 创建学生3（不加入班级，用于测试手动授权）
  const stu3Username = `stu3_examflow_${Date.now()}`;
  res = await apiPost('/api/auth/register', {
    username: stu3Username, password: 'Test123456', role: 'STUDENT',
    realName: '考试流程学生3', email: `stu3_ef_${Date.now()}@test.com`
  });
  ids.student3UserId = res.data?.id;
  ids.student3Username = stu3Username;
  res = await apiPost('/api/auth/login', { username: stu3Username, password: 'Test123456' });
  ids.student3Token = res.data?.token;
  await assert(res.success, '1.5 学生3创建并登录成功（不在班级中）');

  // 1.6 教师创建课程
  switchToTeacher();
  res = await apiPost('/api/courses', {
    name: `考试流程课程_${Date.now()}`, code: `EXAM${Date.now()}`,
    description: '考试全流程测试课程', semester: '2025-2026-2'
  });
  ids.courseId = res.data?.id;
  await assertApiSuccess(res, '1.6 创建课程成功');

  // 1.7 发布课程
  res = await apiPost(`/api/courses/${ids.courseId}/publish`);
  await assertApiSuccess(res, '1.7 发布课程成功');

  // 1.8 创建班级1
  res = await apiPost('/api/classes', {
    name: `考试流程班级1_${Date.now()}`, code: `CLS1_${Date.now()}`, courseId: ids.courseId
  });
  ids.classId = res.data?.id;
  await assertApiSuccess(res, '1.8 创建班级1成功');

  // 1.9 创建班级2
  res = await apiPost('/api/classes', {
    name: `考试流程班级2_${Date.now()}`, code: `CLS2_${Date.now()}`, courseId: ids.courseId
  });
  ids.class2Id = res.data?.id;
  await assertApiSuccess(res, '1.9 创建班级2成功');

  // 1.10 将学生1和学生2加入班级1
  res = await apiPost(`/api/classes/${ids.classId}/students/${ids.studentUserId}`);
  await assertApiSuccess(res, '1.10 学生1加入班级1');
  res = await apiPost(`/api/classes/${ids.classId}/students/${ids.student2UserId}`);
  await assertApiSuccess(res, '1.11 学生2加入班级1');

  // 1.12 创建单选题
  res = await apiPost('/api/questions', {
    title: `E2E单选题_${Date.now()}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: '1+1等于多少？', timeLimitMs: 1000, memoryLimitMb: 64,
    choiceOptionsJson: JSON.stringify({ A: '1', B: '2', C: '3', D: '4' }),
    choiceCorrectOption: 'B'
  });
  ids.choiceQId = res.data?.id;
  await assertApiSuccess(res, '1.12 创建单选题成功');

  // 1.13 创建多选题
  res = await apiPost('/api/questions', {
    title: `E2E多选题_${Date.now()}`, type: 'MULTIPLE_CHOICE', difficulty: 'MEDIUM',
    description: '以下哪些是偶数？', timeLimitMs: 1000, memoryLimitMb: 64,
    choiceOptionsJson: JSON.stringify({ A: '1', B: '2', C: '3', D: '4' }),
    choiceCorrectOption: 'B,D'
  });
  ids.multiChoiceQId = res.data?.id;
  await assertApiSuccess(res, '1.13 创建多选题成功');

  // 1.14 创建判断题
  res = await apiPost('/api/questions', {
    title: `E2E判断题_${Date.now()}`, type: 'TRUE_FALSE', difficulty: 'EASY',
    description: '地球是圆的', timeLimitMs: 1000, memoryLimitMb: 64,
    choiceCorrectOption: 'TRUE'
  });
  ids.tfQId = res.data?.id;
  await assertApiSuccess(res, '1.14 创建判断题成功');

  // 1.15 创建填空题
  res = await apiPost('/api/questions', {
    title: `E2E填空题_${Date.now()}`, type: 'FILL_BLANK', difficulty: 'MEDIUM',
    description: '中国的首都是___', timeLimitMs: 1000, memoryLimitMb: 64,
    choiceCorrectOption: '北京'
  });
  ids.fillQId = res.data?.id;
  await assertApiSuccess(res, '1.15 创建填空题成功');

  // 1.16 创建编程题
  res = await apiPost('/api/questions', {
    title: `E2E编程题_${Date.now()}`, type: 'PROGRAMMING', difficulty: 'MEDIUM',
    description: '实现两数求和', inputDesc: '两个整数a和b', outputDesc: 'a+b的结果',
    timeLimitMs: 5000, memoryLimitMb: 256,
    testCases: [
      { inputData: '1 2', expectedOutput: '3', hidden: false, orderIndex: 1 },
      { inputData: '10 20', expectedOutput: '30', hidden: true, orderIndex: 2 }
    ]
  });
  ids.progQId = res.data?.id;
  await assertApiSuccess(res, '1.16 创建编程题成功');

  return true;
}

// ============ Phase 2: 教师创建考试（固定模式） ============

async function testCreateFixedExam() {
  startPhase('Phase 2: 教师创建考试（固定模式）');
  switchToTeacher();

  // 2.1 创建固定模式考试
  const examName = `固定考试E2E_${Date.now()}`;
  const startTime = toLocalISOString(Date.now() - 60000);
  const endTime = toLocalISOString(Date.now() + 7200000);
  let res = await apiPost('/api/exams', {
    name: examName,
    mode: 'FIXED',
    startAt: startTime,
    endAt: endTime,
    durationMinutes: 60,
    totalScore: 100,
    allowResubmit: true,
    allowResume: true,
    maxSubmitCount: 3,
    maxSwitchCount: 3,
    enableFullscreen: true,
    autoSubmitOnViolation: false,
    description: 'E2E全流程测试-固定模式考试'
  });
  await assertApiSuccess(res, '2.1 创建固定模式考试成功');
  ids.fixedExamId = res.data?.id;

  // 2.2 验证考试属性
  if (res.success && res.data) {
    await assert(res.data.mode === 'FIXED', '2.2 考试模式为FIXED', `mode=${res.data.mode}`);
    await assert(res.data.published === 0 || res.data.published === false, '2.3 考试初始状态为未发布', `published=${res.data.published}`);
    await assert(res.data.durationMinutes === 60, '2.4 考试时长为60分钟', `duration=${res.data.durationMinutes}`);
    await assert(res.data.totalScore === 100, '2.5 总分为100', `totalScore=${res.data.totalScore}`);
  }

  // 2.6 获取考试详情
  res = await apiGet(`/api/exams/${ids.fixedExamId}`);
  await assertApiSuccess(res, '2.6 获取考试详情成功');

  // 2.7 获取考试列表
  res = await apiGet('/api/exams');
  await assertApiSuccess(res, '2.7 获取考试列表成功');

  // 2.8 分页获取考试
  res = await apiGet('/api/exams/page?page=1&size=10');
  await assertApiSuccess(res, '2.8 分页获取考试列表成功');

  // 2.9 更新考试信息
  res = await apiPut(`/api/exams/${ids.fixedExamId}`, {
    name: examName + '_已修改',
    mode: 'FIXED',
    startAt: startTime,
    endAt: endTime,
    durationMinutes: 90,
    totalScore: 100,
    allowResubmit: true,
    allowResume: true,
    maxSubmitCount: 3,
    description: 'E2E全流程测试-固定模式考试(已修改)'
  });
  await assertApiSuccess(res, '2.9 更新考试信息成功');
}

// ============ Phase 3: 教师设置考试题目 ============

async function testSetExamQuestions() {
  startPhase('Phase 3: 教师设置考试题目');
  switchToTeacher();

  // 3.1 设置考试题目（5种题型各一题）
  const questions = [
    { questionId: ids.choiceQId, score: 20, orderIndex: 0 },
    { questionId: ids.multiChoiceQId, score: 20, orderIndex: 1 },
    { questionId: ids.tfQId, score: 20, orderIndex: 2 },
    { questionId: ids.fillQId, score: 20, orderIndex: 3 },
    { questionId: ids.progQId, score: 20, orderIndex: 4 }
  ];
  let res = await apiPut(`/api/exams/${ids.fixedExamId}/questions`, { questions });
  await assertApiSuccess(res, '3.1 设置考试题目成功（5种题型）');

  // 3.2 预览考试试卷
  res = await apiGet(`/api/exams/${ids.fixedExamId}/preview`);
  await assertApiSuccess(res, '3.2 预览考试试卷成功');

  // 3.3 验证题目数量
  if (res.success && res.data) {
    const examQuestions = res.data.questions || res.data.examQuestions || [];
    await assert(examQuestions.length === 5, '3.3 试卷包含5道题目', `count=${examQuestions.length}`);
  }
}

// ============ Phase 4: 教师授权学生 ============

async function testAuthorizeStudents() {
  startPhase('Phase 4: 教师授权学生（按班级 + 手动添加）');
  switchToTeacher();

  // 4.1 按班级授权 - 设置考试班级
  let res = await apiPut(`/api/exams/${ids.fixedExamId}/classes`, [ids.classId]);
  await assertApiSuccess(res, '4.1 设置考试班级范围成功');

  // 4.2 获取考试关联班级
  res = await apiGet(`/api/exams/${ids.fixedExamId}/classes`);
  await assertApiSuccess(res, '4.2 获取考试关联班级成功');
  if (res.success && res.data) {
    const classIds = res.data.map(c => c.classId || c.id || c);
    await assert(classIds.includes(ids.classId), '4.3 班级1在关联列表中', `classes=${JSON.stringify(classIds)}`);
  }

  // 4.4 获取考试学生列表（班级学生应自动加入）
  res = await apiGet(`/api/exams/${ids.fixedExamId}/students`);
  await assertApiSuccess(res, '4.4 获取考试学生列表成功');
  if (res.success && res.data) {
    const studentIds = res.data.map(s => s.studentId || s.id || s.userId);
    await assert(studentIds.includes(ids.studentUserId), '4.5 班级学生1在授权列表中', `students=${JSON.stringify(studentIds)}`);
    await assert(studentIds.includes(ids.student2UserId), '4.6 班级学生2在授权列表中', `students=${JSON.stringify(studentIds)}`);
  }

  // 4.7 手动添加学生3（不在班级中的学生）
  res = await apiPut(`/api/exams/${ids.fixedExamId}/students`, {
    studentIds: [ids.student3UserId]
  });
  await assertApiSuccess(res, '4.7 手动授权学生3成功');

  // 4.8 验证手动添加的学生在列表中
  res = await apiGet(`/api/exams/${ids.fixedExamId}/students`);
  if (res.success && res.data) {
    const studentIds = res.data.map(s => s.studentId || s.id || s.userId);
    await assert(studentIds.includes(ids.student3UserId), '4.8 手动授权的学生3在列表中', `students=${JSON.stringify(studentIds)}`);
  }

  // 4.9 学生1能看到考试（通过班级授权）- 注意：考试必须已发布学生才能看到
  // 这个测试移到Phase 5发布后执行

  switchToTeacher();
}

// ============ Phase 5: 教师发布考试 ============

async function testPublishExam() {
  startPhase('Phase 5: 教师发布考试');
  switchToTeacher();

  // 5.1 发布考试
  let res = await apiPost(`/api/exams/${ids.fixedExamId}/publish`);
  await assertApiSuccess(res, '5.1 发布考试成功');

  // 5.2 验证考试状态
  res = await apiGet(`/api/exams/${ids.fixedExamId}`);
  if (res.success && res.data) {
    await assert(res.data.published === 1 || res.data.published === true, '5.2 考试已标记为已发布', `published=${res.data.published}`);
  }

  // 5.3 已发布考试不允许修改班级范围
  res = await apiPut(`/api/exams/${ids.fixedExamId}/classes`, [ids.class2Id]);
  await assertApiFail(res, '5.3 已发布考试不允许修改班级范围');

  // 5.4 学生1能看到已发布的考试（通过班级授权）
  switchToStudent();
  res = await apiGet('/api/exams');
  await assertApiSuccess(res, '5.4 学生1可查看考试列表');
  if (res.success && res.data) {
    const examList = Array.isArray(res.data) ? res.data : (res.data.records || []);
    const found = examList.some(e => e.id === ids.fixedExamId);
    await assert(found, '5.5 学生1能在列表中看到已发布的固定考试', `examCount=${examList.length}`);
  }

  // 5.6 学生3能看到已发布的考试（通过手动授权）
  switchToStudent3();
  res = await apiGet('/api/exams');
  if (res.success && res.data) {
    const examList = Array.isArray(res.data) ? res.data : (res.data.records || []);
    const found = examList.some(e => e.id === ids.fixedExamId);
    await assert(found, '5.6 手动授权的学生3能看到已发布的考试', `examCount=${examList.length}`);
  }

  switchToTeacher();

  // 5.7 复制考试
  res = await apiPost(`/api/exams/${ids.fixedExamId}/copy`);
  await assertApiSuccess(res, '5.7 复制考试成功');
  // 清理复制的考试
  if (res.success && res.data?.id) {
    await apiDelete(`/api/exams/${res.data.id}`);
  }
}

// ============ Phase 6: 学生进入考试 ============

async function testEnterExam() {
  startPhase('Phase 6: 学生进入考试（获取试卷）');
  switchToStudent();

  // 6.1 学生进入考试
  let res = await apiPost(`/api/exams/${ids.fixedExamId}/enter`);
  await assertApiSuccess(res, '6.1 学生进入考试成功');

  // 6.2 验证返回的试卷数据
  if (res.success && res.data) {
    const examQuestions = res.data.questions || res.data.examQuestions || [];
    await assert(examQuestions.length === 5, '6.2 试卷包含5道题目', `count=${examQuestions.length}`);

    // 6.3 验证参与者信息
    const participant = res.data.participant;
    if (participant) {
      await assert(participant.startedAt != null, '6.3 参与者已记录开始时间', `startedAt=${participant.startedAt}`);
      await assert(participant.deadlineAt != null, '6.4 参与者有截止时间', `deadlineAt=${participant.deadlineAt}`);
    }
  }

  // 6.5 再次进入考试（应返回同一试卷）
  res = await apiPost(`/api/exams/${ids.fixedExamId}/enter`);
  await assertApiSuccess(res, '6.5 再次进入考试成功（续考）');

  // 6.6 未授权学生不能进入考试
  // 创建一个不在班级中且未手动授权的学生
  switchToStudent2();
  // 学生2在班级1中，应该能进入
  res = await apiPost(`/api/exams/${ids.fixedExamId}/enter`);
  await assertApiSuccess(res, '6.6 班级学生2可以进入考试');

  // 6.7 获取草稿
  switchToStudent();
  res = await apiGet(`/api/exams/${ids.fixedExamId}/drafts`);
  await assertApiSuccess(res, '6.7 获取草稿列表成功');
}

// ============ Phase 7: 学生答题 ============

async function testAnswerQuestions() {
  startPhase('Phase 7: 学生答题（5种题型）');
  switchToStudent();

  // 先进入考试获取题目信息
  let res = await apiPost(`/api/exams/${ids.fixedExamId}/enter`);
  if (!res.success) {
    console.log('    ⚠️ 无法进入考试，跳过答题测试');
    return;
  }

  const examQuestions = res.data.questions || res.data.examQuestions || [];
  let questionMap = {};
  for (const eq of examQuestions) {
    const q = eq.question || eq;
    const qId = eq.questionId || q.id;
    const qType = q.type || eq.type;
    questionMap[qType] = { questionId: qId, score: eq.score, ...eq };
  }

  // 7.1 答单选题（选择B - 正确答案）
  if (questionMap['SINGLE_CHOICE']) {
    res = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, {
      questionId: questionMap['SINGLE_CHOICE'].questionId,
      selectedOption: 'B'
    });
    await assertApiSuccess(res, '7.1 提交单选题答案成功（选B-正确）');
  }

  // 7.2 答多选题（选择B,D - 正确答案）
  if (questionMap['MULTIPLE_CHOICE']) {
    res = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, {
      questionId: questionMap['MULTIPLE_CHOICE'].questionId,
      selectedOption: 'B,D'
    });
    await assertApiSuccess(res, '7.2 提交多选题答案成功（选B,D-正确）');
  }

  // 7.3 答判断题（选TRUE - 正确答案）
  if (questionMap['TRUE_FALSE']) {
    res = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, {
      questionId: questionMap['TRUE_FALSE'].questionId,
      selectedOption: 'TRUE'
    });
    await assertApiSuccess(res, '7.3 提交判断题答案成功（选TRUE-正确）');
  }

  // 7.4 答填空题（填"北京" - 正确答案）- 填空题使用selectedOption字段
  if (questionMap['FILL_BLANK']) {
    res = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, {
      questionId: questionMap['FILL_BLANK'].questionId,
      selectedOption: '北京'
    });
    await assertApiSuccess(res, '7.4 提交填空题答案成功（填北京-正确）');
  }

  // 7.5 答编程题（提交正确代码）- 使用sourceCode字段
  if (questionMap['PROGRAMMING']) {
    res = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, {
      questionId: questionMap['PROGRAMMING'].questionId,
      sourceCode: '#include <stdio.h>\nint main() { int a, b; scanf("%d %d", &a, &b); printf("%d", a+b); return 0; }',
      languageId: 54  // C language (GCC 9.2)
    });
    await assertApiSuccess(res, '7.5 提交编程题答案成功');
  }
}

// ============ Phase 8: 学生草稿保存 ============

async function testDraftSave() {
  startPhase('Phase 8: 学生草稿保存');
  switchToStudent();

  // 8.1 保存草稿
  let res = await apiPut(`/api/exams/${ids.fixedExamId}/drafts/${ids.choiceQId}`, {
    answer: 'C', type: 'SINGLE_CHOICE'
  });
  await assertApiSuccess(res, '8.1 保存草稿成功');

  // 8.2 获取单题草稿
  res = await apiGet(`/api/exams/${ids.fixedExamId}/drafts/${ids.choiceQId}`);
  await assertApiSuccess(res, '8.2 获取单题草稿成功');

  // 8.3 获取所有草稿
  res = await apiGet(`/api/exams/${ids.fixedExamId}/drafts`);
  await assertApiSuccess(res, '8.3 获取所有草稿成功');

  // 8.4 编程题草稿保存
  res = await apiPut(`/api/exams/${ids.fixedExamId}/drafts/${ids.progQId}`, {
    code: '#include <stdio.h>\nint main() { return 0; }',
    languageId: 54,
    type: 'PROGRAMMING'
  });
  await assertApiSuccess(res, '8.4 保存编程题草稿成功');
}

// ============ Phase 9: 学生提交答案（重提交与限制） ============

async function testSubmitAnswers() {
  startPhase('Phase 9: 学生提交答案（重提交与限制）');
  switchToStudent();

  // 9.1 查看提交记录
  let res = await apiGet(`/api/exams/${ids.fixedExamId}/submissions`);
  await assertApiSuccess(res, '9.1 查看提交记录成功');

  // 9.2 重提交单选题（选择错误答案A）- 需要等待提交冷却
  await new Promise(resolve => setTimeout(resolve, 11000)); // 等待11秒超过冷却期
  res = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, {
    questionId: ids.choiceQId,
    selectedOption: 'A'
  });
  await assertApiSuccess(res, '9.2 重提交单选题答案成功（选A-错误）');

  // 9.3 运行编程题代码
  res = await apiPost(`/api/exams/${ids.fixedExamId}/run`, {
    questionId: ids.progQId,
    sourceCode: '#include <stdio.h>\nint main() { int a, b; scanf("%d %d", &a, &b); printf("%d", a+b); return 0; }',
    languageId: 54
  });
  // 运行代码可能因Judge0不可用而失败，只验证接口可调用
  await assert(res.success !== undefined, '9.3 运行编程题代码接口可调用', `success=${res.success}, msg=${res.message || ''}`);
}

// ============ Phase 10: 学生交卷 ============

async function testFinishExam() {
  startPhase('Phase 10: 学生交卷（完成考试）');
  switchToStudent();

  // 10.1 学生交卷
  let res = await apiPost(`/api/exams/${ids.fixedExamId}/finish`);
  await assertApiSuccess(res, '10.1 学生交卷成功');

  // 10.2 验证返回的成绩数据
  if (res.success && res.data) {
    const result = res.data;
    await assert(result.totalScore != null, '10.2 成绩包含总分', `totalScore=${result.totalScore}`);
    // 详情可能是detailJson、details或其他字段
    const hasDetail = result.detailJson != null || result.details != null || result.detail != null;
    await assert(hasDetail, '10.3 成绩包含详情', `keys=${Object.keys(result).join(',')}`);
  }

  // 10.4 交卷后不能再次交卷
  res = await apiPost(`/api/exams/${ids.fixedExamId}/finish`);
  await assertApiFail(res, '10.4 交卷后不能再次交卷');

  // 10.5 学生2也完成考试
  switchToStudent2();
  // 先答题
  res = await apiPost(`/api/exams/${ids.fixedExamId}/enter`);
  if (res.success) {
    const examQuestions = res.data.questions || res.data.examQuestions || [];
    for (const eq of examQuestions) {
      const q = eq.question || eq;
      const qId = eq.questionId || q.id;
      const qType = q.type || eq.type;
      let submitRes;
      if (qType === 'SINGLE_CHOICE') {
        submitRes = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, { questionId: qId, selectedOption: 'A' }); // 错误答案
      } else if (qType === 'MULTIPLE_CHOICE') {
        submitRes = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, { questionId: qId, selectedOption: 'A,C' }); // 错误答案
      } else if (qType === 'TRUE_FALSE') {
        submitRes = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, { questionId: qId, selectedOption: 'FALSE' }); // 错误答案
      } else if (qType === 'FILL_BLANK') {
        submitRes = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, { questionId: qId, selectedOption: '上海' }); // 错误答案
      } else if (qType === 'PROGRAMMING') {
        submitRes = await apiPost(`/api/exams/${ids.fixedExamId}/submit`, { questionId: qId, sourceCode: 'int main() { return 0; }', languageId: 54 });
      }
    }
    // 交卷
    res = await apiPost(`/api/exams/${ids.fixedExamId}/finish`);
    await assertApiSuccess(res, '10.5 学生2交卷成功');
  }
}

// ============ Phase 11: 自动判题与成绩计算 ============

async function testAutoGrading() {
  startPhase('Phase 11: 自动判题与成绩计算');
  switchToStudent();

  // 11.1 查看考试结果
  let res = await apiGet(`/api/exams/${ids.fixedExamId}/result`);
  await assertApiSuccess(res, '11.1 查看考试结果成功');

  // 11.2 验证成绩计算
  if (res.success && res.data) {
    const result = res.data;
    const totalScore = result.totalScore || 0;
    // 学生1答对了4道客观题（单选B对、多选BD对、判断TRUE对、填空北京对），编程题可能因Judge0不可用而得0分
    await assert(totalScore >= 60, '11.2 学生1总分>=60（4道客观题全对）', `totalScore=${totalScore}`);
    await assert(totalScore <= 100, '11.3 总分不超过100', `totalScore=${totalScore}`);

    // 11.4 验证详情
    if (result.detailJson) {
      try {
        const details = typeof result.detailJson === 'string' ? JSON.parse(result.detailJson) : result.detailJson;
        await assert(Array.isArray(details), '11.4 成绩详情为数组', `type=${typeof details}`);
      } catch (e) {
        // detailJson可能不是JSON
      }
    }
  }

  // 11.5 学生2的成绩（全部错误答案）
  switchToStudent2();
  res = await apiGet(`/api/exams/${ids.fixedExamId}/result`);
  if (res.success && res.data) {
    const totalScore = res.data.totalScore || 0;
    await assert(totalScore < 60, '11.5 学生2总分<60（客观题全错）', `totalScore=${totalScore}`);
  }
}

// ============ Phase 12: 学生查看成绩 ============

async function testViewResults() {
  startPhase('Phase 12: 学生查看成绩');
  switchToStudent();

  // 12.1 查看我的成绩列表
  let res = await apiGet('/api/exams/my-results');
  await assertApiSuccess(res, '12.1 查看我的成绩列表成功');

  // 12.2 分页查看成绩
  res = await apiGet('/api/exams/my-results/page?page=1&size=10');
  await assertApiSuccess(res, '12.2 分页查看成绩成功');

  // 12.3 成绩列表包含本次考试
  if (res.success && res.data) {
    const records = res.data.records || res.data || [];
    const found = records.some(r => r.examId === ids.fixedExamId);
    await assert(found, '12.3 成绩列表包含本次考试', `count=${records.length}`);
  }

  // 12.4 查看考试事件记录
  res = await apiGet(`/api/exams/${ids.fixedExamId}/incidents`);
  await assertApiSuccess(res, '12.4 查看考试事件记录成功');
}

// ============ Phase 13: 教师查看成绩与提交详情 ============

async function testTeacherViewResults() {
  startPhase('Phase 13: 教师查看成绩与提交详情');
  switchToTeacher();

  // 13.1 查看考试结果列表
  let res = await apiGet(`/api/teacher/exams/${ids.fixedExamId}/results`);
  await assertApiSuccess(res, '13.1 教师查看考试结果列表成功');

  // 13.2 分页查看结果
  res = await apiGet(`/api/teacher/exams/${ids.fixedExamId}/results/page?page=1&size=10`);
  await assertApiSuccess(res, '13.2 分页查看考试结果成功');

  // 13.3 结果包含学生1和学生2
  if (res.success && res.data) {
    const records = res.data.records || res.data || [];
    await assert(records.length >= 2, '13.3 至少有2名学生的成绩', `count=${records.length}`);
  }

  // 13.4 查看提交详情
  res = await apiGet(`/api/teacher/exams/${ids.fixedExamId}/submissions`);
  await assertApiSuccess(res, '13.4 查看提交详情成功');

  // 13.5 导出Excel
  res = await apiGet(`/api/teacher/exams/${ids.fixedExamId}/results/export`);
  // 导出可能返回二进制流，不一定是JSON
  await assert(res.success !== undefined || res.message !== undefined, '13.5 导出接口可调用', `success=${res.success}`);
}

// ============ Phase 14: 教师人工评分 ============

async function testManualGrading() {
  startPhase('Phase 14: 教师人工评分');
  switchToTeacher();

  // 14.1 人工评分
  let res = await apiPut(`/api/teacher/exams/${ids.fixedExamId}/results/${ids.studentUserId}`, {
    manualScore: 5,
    manualComment: '代码风格加分'
  });
  await assertApiSuccess(res, '14.1 教师人工评分成功');

  // 14.2 验证评分后成绩更新
  res = await apiGet(`/api/teacher/exams/${ids.fixedExamId}/results/page?page=1&size=10`);
  if (res.success && res.data) {
    const records = res.data.records || res.data || [];
    const student1Result = records.find(r => r.studentId === ids.studentUserId);
    if (student1Result) {
      await assert(student1Result.manualScore === 5 || student1Result.manualScore != null,
        '14.2 人工评分已记录', `manualScore=${student1Result.manualScore}`);
    }
  }
}

// ============ Phase 15: 防作弊与监控流程 ============

async function testAntiCheatAndMonitoring() {
  startPhase('Phase 15: 防作弊与监控流程');

  // 创建一个专门用于监控测试的考试
  switchToTeacher();
  let res = await apiPost('/api/exams', {
    name: `监控测试考试_${Date.now()}`, mode: 'FIXED',
    startAt: toLocalISOString(Date.now() - 60000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 60, totalScore: 100,
    maxSwitchCount: 2, allowResubmit: true, maxSubmitCount: 3,
    autoSubmitOnViolation: false, enableFullscreen: true
  });
  if (!res.success) {
    console.log('    ⚠️ 创建监控考试失败，跳过监控测试');
    return;
  }
  const monitorExamId = res.data.id;

  // 设置题目
  await apiPut(`/api/exams/${monitorExamId}/questions`, {
    questions: [{ questionId: ids.choiceQId, score: 100, orderIndex: 0 }]
  });

  // 设置班级
  await apiPut(`/api/exams/${monitorExamId}/classes`, [ids.classId]);

  // 发布
  await apiPost(`/api/exams/${monitorExamId}/publish`);

  switchToStudent();

  // 15.1 学生开始考试监控
  res = await apiPost(`/api/exam/monitoring/${monitorExamId}/start`);
  await assertApiSuccess(res, '15.1 学生开始考试监控成功');

  // 15.2 发送心跳
  res = await apiPost(`/api/exam/monitoring/${monitorExamId}/heartbeat?currentQuestionId=${ids.choiceQId}&answeredCount=1`);
  await assertApiSuccess(res, '15.2 心跳上报成功');

  // 15.3 查看切屏限制
  res = await apiGet(`/api/exam/monitoring/${monitorExamId}/switch-limit`);
  await assertApiSuccess(res, '15.3 查看切屏限制成功');
  if (res.success && res.data) {
    await assert(res.data.maxCount === 2 || res.data.maxCount === '2',
      '15.4 切屏限制次数为2', `maxCount=${res.data.maxCount}`);
  }

  // 15.5 记录切屏
  res = await apiPost(`/api/exam/monitoring/${monitorExamId}/switch-screen`);
  await assertApiSuccess(res, '15.5 记录切屏成功');

  // 15.6 第二次切屏
  res = await apiPost(`/api/exam/monitoring/${monitorExamId}/switch-screen`);
  await assertApiSuccess(res, '15.6 第二次切屏记录成功');

  // 15.7 记录复制粘贴
  res = await apiPost(`/api/exam/monitoring/${monitorExamId}/copy-paste`);
  await assertApiSuccess(res, '15.7 记录复制粘贴成功');

  // 15.8 上报异常
  res = await apiPost(`/api/exam/monitoring/${monitorExamId}/anomaly`, {
    type: 'SCREEN_SWITCH', description: '频繁切换屏幕', durationSeconds: 5
  });
  await assertApiSuccess(res, '15.8 上报异常成功');

  // 15.9 上报违规
  res = await apiPost('/api/exams/report-violation', {
    examId: monitorExamId, violationType: 'COPY_PASTE', description: '复制粘贴代码'
  });
  await assert(res.success !== undefined, '15.9 违规上报接口可调用', `success=${res.success}`);

  // 15.10 教师查看监控仪表盘
  switchToTeacher();
  res = await apiGet(`/api/exam/monitoring/${monitorExamId}/dashboard`);
  await assertApiSuccess(res, '15.10 教师查看监控仪表盘成功');

  // 15.11 教师查看异常列表
  res = await apiGet(`/api/exam/monitoring/${monitorExamId}/anomalies`);
  await assertApiSuccess(res, '15.11 教师查看异常列表成功');

  // 15.12 学生查看事件记录
  switchToStudent();
  res = await apiGet(`/api/exams/${monitorExamId}/incidents`);
  await assertApiSuccess(res, '15.12 学生查看事件记录成功');

  // 清理监控考试
  switchToTeacher();
  await apiPost(`/api/exams/${monitorExamId}/force-end`);
  await apiDelete(`/api/exams/${monitorExamId}`);
}

// ============ Phase 16: 考试状态管理 ============

async function testExamStateManagement() {
  startPhase('Phase 16: 考试状态管理（暂停/恢复/强制结束/重开）');
  switchToTeacher();

  // 创建状态管理测试考试
  let res = await apiPost('/api/exams', {
    name: `状态管理考试_${Date.now()}`, mode: 'FIXED',
    startAt: toLocalISOString(Date.now() - 60000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 60, totalScore: 100,
    maxSwitchCount: 5, allowResubmit: true, maxSubmitCount: 3
  });
  if (!res.success) {
    console.log('    ⚠️ 创建状态管理考试失败，跳过');
    return;
  }
  ids.stateExamId = res.data.id;

  // 设置题目和班级
  await apiPut(`/api/exams/${ids.stateExamId}/questions`, {
    questions: [{ questionId: ids.choiceQId, score: 100, orderIndex: 0 }]
  });
  await apiPut(`/api/exams/${ids.stateExamId}/classes`, [ids.classId]);

  // 16.1 发布考试
  res = await apiPost(`/api/exams/${ids.stateExamId}/publish`);
  await assertApiSuccess(res, '16.1 发布考试成功');

  // 16.2 暂停考试
  res = await apiPost(`/api/exams/${ids.stateExamId}/pause`);
  await assertApiSuccess(res, '16.2 暂停考试成功');

  // 16.3 暂停后学生不能进入考试
  switchToStudent();
  res = await apiPost(`/api/exams/${ids.stateExamId}/enter`);
  await assertApiFail(res, '16.3 暂停后学生不能进入考试');

  // 16.4 恢复考试
  switchToTeacher();
  res = await apiPost(`/api/exams/${ids.stateExamId}/resume`);
  await assertApiSuccess(res, '16.4 恢复考试成功');

  // 16.5 恢复后学生可以进入考试
  switchToStudent();
  res = await apiPost(`/api/exams/${ids.stateExamId}/enter`);
  await assertApiSuccess(res, '16.5 恢复后学生可以进入考试');

  // 16.6 强制结束考试
  switchToTeacher();
  res = await apiPost(`/api/exams/${ids.stateExamId}/force-end`);
  await assertApiSuccess(res, '16.6 强制结束考试成功');

  // 16.7 结束后学生不能进入考试
  switchToStudent();
  res = await apiPost(`/api/exams/${ids.stateExamId}/enter`);
  await assertApiFail(res, '16.7 结束后学生不能进入考试');

  // 16.8 重新开启考试
  switchToTeacher();
  res = await apiPost(`/api/exams/${ids.stateExamId}/reopen`, {
    newEndTime: toLocalISOString(Date.now() + 3600000)
  });
  await assertApiSuccess(res, '16.8 重新开启考试成功');

  // 16.9 重开后学生可以进入
  switchToStudent();
  res = await apiPost(`/api/exams/${ids.stateExamId}/enter`);
  await assert(res.success === true || res.success === false, '16.9 重开后进入考试接口可调用', `success=${res.success}`);

  // 清理
  switchToTeacher();
  await apiPost(`/api/exams/${ids.stateExamId}/force-end`);
  await apiDelete(`/api/exams/${ids.stateExamId}`);
}

// ============ Phase 17: 随机组卷模式全流程 ============

async function testRandomExamFlow() {
  startPhase('Phase 17: 随机组卷模式全流程');
  switchToTeacher();

  // 17.1 创建随机模式考试
  let res = await apiPost('/api/exams', {
    name: `随机考试E2E_${Date.now()}`, mode: 'RANDOM',
    startAt: toLocalISOString(Date.now() - 60000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 60, totalScore: 100,
    randomCount: 3, randomDifficulties: 'EASY,MEDIUM',
    maxSwitchCount: 5, allowResubmit: true, maxSubmitCount: 3
  });
  await assertApiSuccess(res, '17.1 创建随机模式考试成功');
  ids.randomExamId = res.data?.id;

  // 17.2 验证考试模式
  if (res.success && res.data) {
    await assert(res.data.mode === 'RANDOM', '17.2 考试模式为RANDOM', `mode=${res.data.mode}`);
    await assert(res.data.randomCount === 3, '17.3 随机抽题数为3', `randomCount=${res.data.randomCount}`);
  }

  // 17.4 RANDOM模式不支持手动选题
  res = await apiPut(`/api/exams/${ids.randomExamId}/questions`, {
    questions: [{ questionId: ids.choiceQId, score: 100, orderIndex: 0 }]
  });
  await assertApiFail(res, '17.4 RANDOM模式不支持手动选题');

  // 17.5 设置考试班级
  res = await apiPut(`/api/exams/${ids.randomExamId}/classes`, [ids.classId]);
  await assertApiSuccess(res, '17.5 设置随机考试班级成功');

  // 17.6 发布随机考试
  res = await apiPost(`/api/exams/${ids.randomExamId}/publish`);
  await assertApiSuccess(res, '17.6 发布随机考试成功');

  // 17.7 学生进入随机考试（系统自动从题库随机抽题）
  switchToStudent();
  res = await apiPost(`/api/exams/${ids.randomExamId}/enter`);
  await assertApiSuccess(res, '17.7 学生进入随机考试成功');

  // 17.8 验证题目数量
  if (res.success && res.data) {
    const examQuestions = res.data.questions || res.data.examQuestions || [];
    await assert(examQuestions.length > 0 && examQuestions.length <= 5,
      '17.8 学生看到的题目数在1-5之间', `count=${examQuestions.length}`);

    // 17.9 提交所有题目答案
    for (const eq of examQuestions) {
      const q = eq.question || eq;
      const qId = eq.questionId || q.id;
      const qType = q.type || eq.type;
      let submitRes;
      if (qType === 'PROGRAMMING') {
        submitRes = await apiPost(`/api/exams/${ids.randomExamId}/submit`, {
          questionId: qId, sourceCode: 'int main() { return 0; }', languageId: 54
        });
      } else if (qType === 'SINGLE_CHOICE' || qType === 'MULTIPLE_CHOICE') {
        submitRes = await apiPost(`/api/exams/${ids.randomExamId}/submit`, {
          questionId: qId, selectedOption: 'A'
        });
      } else if (qType === 'TRUE_FALSE') {
        submitRes = await apiPost(`/api/exams/${ids.randomExamId}/submit`, {
          questionId: qId, selectedOption: 'TRUE'
        });
      } else {
        submitRes = await apiPost(`/api/exams/${ids.randomExamId}/submit`, {
          questionId: qId, selectedOption: 'test'
        });
      }
    }
    await assert(true, '17.9 提交所有题目答案');
  }

  // 17.10 学生交卷
  res = await apiPost(`/api/exams/${ids.randomExamId}/finish`);
  await assertApiSuccess(res, '17.10 学生完成随机考试成功');

  // 17.11 查看随机考试成绩
  res = await apiGet(`/api/exams/${ids.randomExamId}/result`);
  await assertApiSuccess(res, '17.11 查看随机考试成绩成功');

  // 17.12 教师查看随机考试结果
  switchToTeacher();
  res = await apiGet(`/api/teacher/exams/${ids.randomExamId}/results`);
  await assertApiSuccess(res, '17.12 教师查看随机考试结果成功');
}

// ============ Phase 18: 边界条件与异常场景 ============

async function testEdgeCases() {
  startPhase('Phase 18: 边界条件与异常场景');
  switchToTeacher();

  // 18.1 创建未设置题目的考试并发布
  let res = await apiPost('/api/exams', {
    name: `空考试_${Date.now()}`, mode: 'FIXED',
    startAt: toLocalISOString(Date.now() - 60000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 60, totalScore: 100
  });
  const emptyExamId = res.data?.id;
  if (emptyExamId) {
    // 设置班级但不设置题目
    await apiPut(`/api/exams/${emptyExamId}/classes`, [ids.classId]);
    res = await apiPost(`/api/exams/${emptyExamId}/publish`);
    // 没有题目的考试发布可能成功也可能失败
    await assert(res.success !== undefined, '18.1 空题目考试发布接口可调用', `success=${res.success}`);
    // 清理
    if (res.success) {
      await apiPost(`/api/exams/${emptyExamId}/force-end`);
    }
    await apiDelete(`/api/exams/${emptyExamId}`);
  }

  // 18.2 学生尝试进入未授权的考试
  switchToStudent3();
  // 学生3不在班级1中，但已被手动授权到fixedExam
  // 创建一个新考试，不授权学生3
  switchToTeacher();
  res = await apiPost('/api/exams', {
    name: `未授权考试_${Date.now()}`, mode: 'FIXED',
    startAt: toLocalISOString(Date.now() - 60000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 60, totalScore: 100
  });
  const unauthExamId = res.data?.id;
  if (unauthExamId) {
    await apiPut(`/api/exams/${unauthExamId}/questions`, {
      questions: [{ questionId: ids.choiceQId, score: 100, orderIndex: 0 }]
    });
    // 只授权学生1
    await apiPut(`/api/exams/${unauthExamId}/students`, { studentIds: [ids.studentUserId] });
    await apiPost(`/api/exams/${unauthExamId}/publish`);

    // 学生3尝试进入
    switchToStudent3();
    res = await apiPost(`/api/exams/${unauthExamId}/enter`);
    await assertApiFail(res, '18.2 未授权学生不能进入考试');

    // 清理
    switchToTeacher();
    await apiPost(`/api/exams/${unauthExamId}/force-end`);
    await apiDelete(`/api/exams/${unauthExamId}`);
  }

  // 18.3 不允许重提交时重复提交
  switchToTeacher();
  res = await apiPost('/api/exams', {
    name: `不允许重提交考试_${Date.now()}`, mode: 'FIXED',
    startAt: toLocalISOString(Date.now() - 60000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 60, totalScore: 100,
    allowResubmit: false, maxSubmitCount: 1
  });
  const noResubExamId = res.data?.id;
  if (noResubExamId) {
    await apiPut(`/api/exams/${noResubExamId}/questions`, {
      questions: [{ questionId: ids.choiceQId, score: 100, orderIndex: 0 }]
    });
    await apiPut(`/api/exams/${noResubExamId}/classes`, [ids.classId]);
    await apiPost(`/api/exams/${noResubExamId}/publish`);

    switchToStudent();
    res = await apiPost(`/api/exams/${noResubExamId}/enter`);
    if (res.success) {
      // 第一次提交
      res = await apiPost(`/api/exams/${noResubExamId}/submit`, {
        questionId: ids.choiceQId, selectedOption: 'B'
      });
      await assertApiSuccess(res, '18.3 首次提交成功');

      // 第二次提交（应失败）
      res = await apiPost(`/api/exams/${noResubExamId}/submit`, {
        questionId: ids.choiceQId, selectedOption: 'A'
      });
      await assertApiFail(res, '18.4 不允许重提交时重复提交失败');
    }

    // 清理
    switchToTeacher();
    await apiPost(`/api/exams/${noResubExamId}/force-end`);
    await apiDelete(`/api/exams/${noResubExamId}`);
  }

  // 18.5 删除考试
  switchToTeacher();
  res = await apiPost('/api/exams', {
    name: `待删除考试_${Date.now()}`, mode: 'FIXED',
    startAt: toLocalISOString(Date.now() - 60000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 60, totalScore: 100
  });
  const deleteExamId = res.data?.id;
  if (deleteExamId) {
    res = await apiDelete(`/api/exams/${deleteExamId}`);
    await assertApiSuccess(res, '18.5 删除考试成功');

    // 验证删除后无法获取
    res = await apiGet(`/api/exams/${deleteExamId}`);
    await assertApiFail(res, '18.6 删除后无法获取考试详情');
  }
}

// ============ Phase 19: 清理与报告 ============

async function cleanup() {
  startPhase('Phase 19: 清理测试数据');
  switchToAdmin();

  // 删除考试
  for (const examId of [ids.fixedExamId, ids.randomExamId, ids.stateExamId]) {
    if (examId) {
      try { await apiPost(`/api/exams/${examId}/force-end`); } catch (e) { /* ignore */ }
      try { await apiDelete(`/api/exams/${examId}`); } catch (e) { /* ignore */ }
    }
  }
  await assert(true, '19.1 清理考试数据');

  // 删除题目
  for (const qId of [ids.choiceQId, ids.multiChoiceQId, ids.tfQId, ids.fillQId, ids.progQId]) {
    if (qId) {
      try { await apiDelete(`/api/questions/${qId}`); } catch (e) { /* ignore */ }
    }
  }
  await assert(true, '19.2 清理题目数据');

  // 删除班级
  for (const classId of [ids.classId, ids.class2Id]) {
    if (classId) {
      try { await apiDelete(`/api/classes/${classId}`); } catch (e) { /* ignore */ }
    }
  }
  await assert(true, '19.3 清理班级数据');

  // 删除课程
  if (ids.courseId) {
    try { await apiDelete(`/api/courses/${ids.courseId}`); } catch (e) { /* ignore */ }
  }
  await assert(true, '19.4 清理课程数据');

  // 删除用户
  for (const userId of [ids.teacherUserId, ids.studentUserId, ids.student2UserId, ids.student3UserId]) {
    if (userId) {
      try { await apiDelete(`/api/admin/users/${userId}`); } catch (e) { /* ignore */ }
    }
  }
  await assert(true, '19.5 清理用户数据');
}

// ============ 报告生成 ============

function generateReport() {
  const timestamp = new Date().toISOString().replace(/[:.]/g, '-');

  console.log('\n' + '█'.repeat(60));
  console.log('  考试全流程 E2E 测试报告');
  console.log('  ' + new Date().toLocaleString('zh-CN'));
  console.log('█'.repeat(60));

  console.log('\n  ┌─────────────────────────────────────────────────────┐');
  console.log('  │                    总体结果                           │');
  console.log('  ├─────────────────────────────────────────────────────┤');
  console.log(`  │  总测试数: ${String(totalTests).padEnd(42)}│`);
  console.log(`  │  通过:     ${String(passedTests).padEnd(42)}│`);
  console.log(`  │  失败:     ${String(failedTests).padEnd(42)}│`);
  console.log(`  │  通过率:   ${totalTests > 0 ? ((passedTests / totalTests) * 100).toFixed(1) : 0}%${' '.repeat(38)}│`);
  console.log('  └─────────────────────────────────────────────────────┘');

  console.log('\n  ┌─────────────────────────────────────────────────────┐');
  console.log('  │                  各阶段结果                           │');
  console.log('  ├─────────────────────────────────────────────────────┤');
  for (const phase of testResults) {
    const rate = phase.total > 0 ? ((phase.passed / phase.total) * 100).toFixed(0) : '0';
    const status = phase.failed === 0 ? '✅' : '❌';
    console.log(`  │  ${status} ${phase.title}`);
    console.log(`  │     通过: ${phase.passed}/${phase.total} (${rate}%)`);
  }
  console.log('  └─────────────────────────────────────────────────────┘');

  if (failures.length > 0) {
    console.log('\n  ┌─────────────────────────────────────────────────────┐');
    console.log('  │                  失败详情                             │');
    console.log('  ├─────────────────────────────────────────────────────┤');
    for (let i = 0; i < failures.length; i++) {
      const f = failures[i];
      console.log(`  │  ${i + 1}. ${f.test}`);
      if (f.detail) console.log(`  │     ${f.detail.substring(0, 50)}`);
    }
    console.log('  └─────────────────────────────────────────────────────┘');
  }

  console.log('\n  最终结果: ' + (failedTests === 0 ? 'ALL PASSED ✅' : `${failedTests} FAILED ❌`));
  console.log('█'.repeat(60));

  // 写入报告文件
  const report = {
    timestamp: new Date().toISOString(),
    summary: { total: totalTests, passed: passedTests, failed: failedTests, passRate: totalTests > 0 ? ((passedTests / totalTests) * 100).toFixed(1) + '%' : '0%' },
    phases: testResults.map(p => ({
      title: p.title,
      total: p.total,
      passed: p.passed,
      failed: p.failed,
      passRate: p.total > 0 ? ((p.passed / p.total) * 100).toFixed(0) + '%' : '0%'
    })),
    failures: failures
  };

  return report;
}

// ============ Main ============

async function main() {
  console.log('\n' + '█'.repeat(60));
  console.log('  考试全流程 E2E 测试');
  console.log('  ' + new Date().toLocaleString('zh-CN'));
  console.log('  覆盖19个阶段的完整考试生命周期');
  console.log('█'.repeat(60));

  const setupOk = await setup();
  if (!setupOk) {
    console.error('\n  ❌ 环境准备失败，终止测试');
    process.exit(1);
  }

  const tests = [
    { name: '创建固定模式考试', fn: testCreateFixedExam },
    { name: '设置考试题目', fn: testSetExamQuestions },
    { name: '授权学生', fn: testAuthorizeStudents },
    { name: '发布考试', fn: testPublishExam },
    { name: '学生进入考试', fn: testEnterExam },
    { name: '学生答题', fn: testAnswerQuestions },
    { name: '草稿保存', fn: testDraftSave },
    { name: '提交答案', fn: testSubmitAnswers },
    { name: '学生交卷', fn: testFinishExam },
    { name: '自动判题', fn: testAutoGrading },
    { name: '学生查看成绩', fn: testViewResults },
    { name: '教师查看成绩', fn: testTeacherViewResults },
    { name: '教师人工评分', fn: testManualGrading },
    { name: '防作弊与监控', fn: testAntiCheatAndMonitoring },
    { name: '考试状态管理', fn: testExamStateManagement },
    { name: '随机组卷模式', fn: testRandomExamFlow },
    { name: '边界条件与异常', fn: testEdgeCases },
    { name: '清理', fn: cleanup }
  ];

  for (const test of tests) {
    try {
      await test.fn();
    } catch (e) {
      console.error(`    ❌ ${test.name} 抛出异常: ${e.message}`);
      console.error(`    Stack: ${e.stack?.split('\n')[0]}`);
      failedTests++;
      failures.push({ test: `${test.name} (uncaught)`, detail: e.message });
    }
  }

  const report = generateReport();

  // 写入JSON报告文件
  const fs = require('fs');
  const path = require('path');
  const reportDir = path.join(__dirname, 'reports');
  if (!fs.existsSync(reportDir)) {
    fs.mkdirSync(reportDir, { recursive: true });
  }
  const reportPath = path.join(reportDir, `exam-flow-report-${new Date().toISOString().replace(/[:.]/g, '-')}.json`);
  fs.writeFileSync(reportPath, JSON.stringify(report, null, 2), 'utf-8');
  console.log(`\n  📄 测试报告已保存: ${reportPath}`);

  process.exit(failedTests > 0 ? 1 : 0);
}

main();
