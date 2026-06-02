/**
 * E2E业务流程测试 - 第三批
 *
 * 覆盖3个高优先级端到端业务流程：
 *   1. 学生练习完整生命周期（浏览题目→运行代码→提交答案→查看结果→标记完成）
 *   2. 代码相似度检测全流程（考试查重→查看结果→作业查重→开源对比）
 *   3. 考试草稿/运行代码/提交列表/结果查看流程
 *
 * Run: node tests/test-e2e-business-flows-3.js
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
  examId: null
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
  console.log('  E2E Business Flows 3 - Setup');
  console.log('='.repeat(60));

  let res = await apiPost('/api/auth/login', { username: 'admin', password: 'admin123456' });
  if (!res.success || !res.data?.token) { console.error('Admin login failed'); return false; }
  ids.adminToken = res.data.token; setToken(ids.adminToken);
  console.log('  ✅ Admin logged in');

  // Teacher
  const tch = `tch3_biz_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: tch, password: 'Test123456', role: 'TEACHER', realName: 'E2E3教师' });
  if (!res.success) { console.error('Create teacher failed:', res.message); return false; }
  ids.teacherUserId = res.data.id; ids.teacherUsername = tch;
  res = await apiPost('/api/auth/login', { username: tch, password: 'Test123456' });
  ids.teacherToken = res.data.token;
  console.log('  ✅ Teacher created');

  // Student 1
  const stu1 = `stu3_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stu1, password: 'Test123456', role: 'STUDENT', realName: 'E2E3学生1', email: `stu3biz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student1 failed:', res.message); return false; }
  ids.studentUserId = res.data.id; ids.studentUsername = stu1;
  res = await apiPost('/api/auth/login', { username: stu1, password: 'Test123456' });
  ids.studentToken = res.data.token;
  console.log('  ✅ Student1 created');

  // Student 2 (for similarity detection)
  const stu2 = `stu3b_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stu2, password: 'Test123456', role: 'STUDENT', realName: 'E2E3学生2', email: `stu3bbiz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student2 failed:', res.message); return false; }
  ids.student2UserId = res.data.id; ids.student2Username = stu2;
  res = await apiPost('/api/auth/login', { username: stu2, password: 'Test123456' });
  ids.student2Token = res.data.token;
  console.log('  ✅ Student2 created');

  // Course + Class
  switchToTeacher();
  res = await apiPost('/api/courses', { name: `E2E3课程_${Date.now()}`, code: `BIZ3${Date.now()}`, description: 'E2E第三批测试', semester: '2025-2026-2' });
  if (!res.success) { console.error('Create course failed'); return false; }
  ids.courseId = res.data.id; createdResources.courses.push(ids.courseId);
  await apiPost(`/api/courses/${ids.courseId}/publish`);
  console.log('  ✅ Course created & published');

  res = await apiPost('/api/classes', { name: `E2E3班级_${Date.now()}`, code: `BIZ3CLS${Date.now()}`, courseId: ids.courseId });
  if (!res.success) { console.error('Create class failed'); return false; }
  ids.classId = res.data.id; createdResources.classes.push(ids.classId);
  await apiPost(`/api/classes/${ids.classId}/students/${ids.studentUserId}`);
  await apiPost(`/api/classes/${ids.classId}/students/${ids.student2UserId}`);
  console.log('  ✅ Class created, students added');

  // Questions (published)
  res = await apiPost('/api/questions', {
    title: `E2E3编程题_${Date.now()}`, type: 'PROGRAMMING', difficulty: 'MEDIUM',
    description: '输入两个整数，输出它们的和', inputDesc: '两个整数', outputDesc: '和',
    timeLimitMs: 5000, memoryLimitMb: 256, score: 50,
    testCases: [
      { inputData: '1 2', expectedOutput: '3', hidden: false },
      { inputData: '5 7', expectedOutput: '12', hidden: true }
    ]
  });
  if (res.success) { ids.progQId = res.data.id; createdResources.questions.push(res.data.id); await apiPost(`/api/questions/${res.data.id}/publish`); }

  res = await apiPost('/api/questions', {
    title: `E2E3选择题_${Date.now()}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: '1+1等于几？', timeLimitMs: 1000, memoryLimitMb: 64, score: 10,
    choiceOptionsJson: JSON.stringify({ A: '1', B: '2', C: '3', D: '4' }),
    choiceCorrectOption: 'B'
  });
  if (res.success) { ids.choiceQId = res.data.id; createdResources.questions.push(res.data.id); await apiPost(`/api/questions/${res.data.id}/publish`); }

  res = await apiPost('/api/questions', {
    title: `E2E3填空题_${Date.now()}`, type: 'FILL_BLANK', difficulty: 'EASY',
    description: '中国的首都是___', timeLimitMs: 1000, memoryLimitMb: 64, score: 10,
    standardAnswer: '北京'
  });
  if (res.success) { ids.fillQId = res.data.id; createdResources.questions.push(res.data.id); await apiPost(`/api/questions/${res.data.id}/publish`); }

  console.log('  ✅ Questions created & published');

  // Create exam for similarity & draft tests
  const now = new Date();
  const startAt = new Date(now.getTime() - 1800000); // Started 30 min ago
  const endAt = new Date(now.getTime() + 3600000);
  res = await apiPost('/api/exams', {
    name: `E2E3考试_${Date.now()}`, mode: 'FIXED', courseId: ids.courseId,
    startAt: toLocalISOString(startAt), endAt: toLocalISOString(endAt),
    durationMinutes: 60, totalScore: 70, passScore: 42,
    maxSwitchCount: 5, allowResubmit: true, maxSubmitCount: 3
  });
  if (!res.success) { console.error('  ⚠️ Create exam failed:', res.message); }
  if (res.success) {
    ids.examId = res.data.id; createdResources.exams.push(res.data.id);
    // Set questions (PUT, not POST)
    const qRes = await apiPut(`/api/exams/${ids.examId}/questions`, {
      questions: [
        { questionId: ids.progQId, score: 50, orderIndex: 0 },
        { questionId: ids.choiceQId, score: 10, orderIndex: 1 },
        { questionId: ids.fillQId, score: 10, orderIndex: 2 }
      ].filter(q => q.questionId)
    });
    if (!qRes.success) console.error('  ⚠️ Set exam questions failed:', qRes.message);
    // Set classes (PUT, body is List<Long>)
    await apiPut(`/api/exams/${ids.examId}/classes`, [ids.classId]);
    // Publish
    const pubRes = await apiPost(`/api/exams/${ids.examId}/publish`);
    if (!pubRes.success) console.error('  ⚠️ Publish exam failed:', pubRes.message);
    console.log('  ✅ Exam created & published');
  }

  return true;
}

// ============ Flow 1: 学生练习完整生命周期 ============

async function testPracticeLifecycleFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 1: 学生练习完整生命周期');
  console.log('='.repeat(60));

  switchToStudent();

  // 1.1 浏览练习题目
  let res = await apiGet('/api/practice/questions');
  await assert(res.success === true && Array.isArray(res.data), '1.1 浏览练习题目列表成功', `count=${res.data?.length}`);

  // 1.2 分页浏览练习题目
  res = await apiGet('/api/practice/questions/page?page=1&size=10');
  await assert(res.success === true, '1.2 分页浏览练习题目成功', `total=${res.total}`);

  // 1.3 按难度筛选
  res = await apiGet('/api/practice/questions?difficulty=EASY');
  await assert(res.success === true && Array.isArray(res.data), '1.3 按难度筛选练习题目成功', `count=${res.data?.length}`);

  // 1.4 按类型筛选
  res = await apiGet('/api/practice/questions?type=PROGRAMMING');
  await assert(res.success === true && Array.isArray(res.data), '1.4 按类型筛选练习题目成功', `count=${res.data?.length}`);

  // 1.5 查看练习统计
  res = await apiGet('/api/practice/questions/statistics');
  await assert(res.success === true && res.data !== null, '1.5 查看练习统计成功', `data=${JSON.stringify(res.data)}`);

  // 1.6 获取题目详情
  if (ids.progQId) {
    res = await apiGet(`/api/practice/questions/${ids.progQId}`);
    await assert(res.success === true && res.data?.id === ids.progQId, '1.6 获取编程题详情成功', `id=${res.data?.id}`);
  }

  // 1.7 获取选择题详情
  if (ids.choiceQId) {
    res = await apiGet(`/api/practice/questions/${ids.choiceQId}`);
    await assert(res.success === true && res.data?.id === ids.choiceQId, '1.7 获取选择题详情成功', `id=${res.data?.id}`);
  }

  // 1.8 运行代码
  if (ids.progQId) {
    res = await apiPost('/api/practice/run', {
      questionId: ids.progQId,
      sourceCode: 'public class Main { public static void main(String[] args) { System.out.println(3); } }',
      languageId: 62,
      input: '1 2'
    });
    await assert(res.success === true, '1.8 运行代码成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.9 提交编程题代码
  if (ids.progQId) {
    res = await apiPost('/api/practice/submit', {
      questionId: ids.progQId,
      sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner sc = new Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }',
      languageId: 62
    });
    await assert(res.success === true, '1.9 提交编程题代码成功', `success=${res.success}, status=${res.data?.status || ''}`);
  }

  // 1.10 提交选择题答案
  if (ids.choiceQId) {
    res = await apiPost('/api/practice/submit-choice', {
      questionId: ids.choiceQId,
      answer: 'B'
    });
    await assert(res.success === true, '1.10 提交选择题答案成功', `correct=${res.data?.correct}, score=${res.data?.score}`);
  }

  // 1.11 提交错误的选择题答案
  if (ids.choiceQId) {
    res = await apiPost('/api/practice/submit-choice', {
      questionId: ids.choiceQId,
      answer: 'A'
    });
    await assert(res.success === true && res.data?.correct === false, '1.11 提交错误答案返回不正确', `correct=${res.data?.correct}`);
  }

  // 1.12 查看提交记录
  res = await apiGet('/api/practice/submissions');
  await assert(res.success === true && Array.isArray(res.data), '1.12 查看提交记录成功', `count=${res.data?.length}`);

  // 1.13 按题目筛选提交记录
  if (ids.progQId) {
    res = await apiGet(`/api/practice/submissions?questionId=${ids.progQId}`);
    await assert(res.success === true && Array.isArray(res.data), '1.13 按题目筛选提交记录成功', `count=${res.data?.length}`);
  }

  // 1.14 分页查看提交记录
  res = await apiGet('/api/practice/submissions/page?page=1&size=10');
  await assert(res.success === true, '1.14 分页查看提交记录成功', `total=${res.total}`);

  // 1.15 标记题目完成
  if (ids.progQId) {
    res = await apiPost(`/api/practice/questions/${ids.progQId}/complete`);
    await assert(res.success === true, '1.15 标记题目完成成功', `success=${res.success}`);
  }

  // 1.16 查看已完成题目列表
  res = await apiGet('/api/practice/completed');
  await assert(res.success === true && Array.isArray(res.data), '1.16 查看已完成题目列表成功', `count=${res.data?.length}`);

  // 1.17 完成后统计更新
  res = await apiGet('/api/practice/questions/statistics');
  await assert(res.success === true && res.data?.solved >= 1, '1.17 练习统计已更新', `solved=${res.data?.solved}`);

  // 1.18 教师不能访问练习接口
  switchToTeacher();
  res = await apiGet('/api/practice/questions');
  await assert(res.success === false, '1.18 教师不能访问练习接口', `success=${res.success}`);
}

// ============ Flow 2: 代码相似度检测全流程 ============

async function testCodeSimilarityFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 2: 代码相似度检测全流程');
  console.log('='.repeat(60));

  // 需要先让学生提交考试答案
  switchToStudent();
  let res = await apiPost(`/api/exams/${ids.examId}/enter`);
  if (res.success) {
    // 提交编程题
    await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.progQId,
      languageId: 62,
      sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner sc = new Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }'
    });
    // 提交选择题
    await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.choiceQId,
      selectedOption: 'B'
    });
    // 完成考试
    await apiPost(`/api/exams/${ids.examId}/finish`);
  }

  // 学生2也提交答案（相似代码）
  switchToStudent2();
  res = await apiPost(`/api/exams/${ids.examId}/enter`);
  if (res.success) {
    await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.progQId,
      languageId: 62,
      sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner s = new Scanner(System.in); int x = s.nextInt(), y = s.nextInt(); System.out.println(x + y); } }'
    });
    await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.choiceQId,
      selectedOption: 'B'
    });
    await apiPost(`/api/exams/${ids.examId}/finish`);
  }

  switchToTeacher();

  // 2.1 考试代码相似度检测
  if (ids.examId) {
    res = await apiPost('/api/similarity/check', { examId: ids.examId });
    await assert(res.success === true, '2.1 考试代码相似度检测成功', `success=${res.success}, message=${res.message || ''}`);
  } else {
    await assert(false, '2.1 考试代码相似度检测-考试未创建', 'examId is null');
  }

  // 2.2 获取考试相似度结果
  if (ids.examId) {
    res = await apiGet(`/api/similarity/results/${ids.examId}`);
    await assert(res.success === true && Array.isArray(res.data), '2.2 获取考试相似度结果成功', `count=${res.data?.length}`);
  } else {
    await assert(false, '2.2 获取考试相似度结果-考试未创建', 'examId is null');
  }

  // 2.3 按题目筛选相似度结果
  if (ids.examId && ids.progQId) {
    res = await apiGet(`/api/similarity/results/${ids.examId}?questionId=${ids.progQId}`);
    await assert(res.success === true, '2.3 按题目筛选相似度结果成功', `count=${res.data?.length}`);
  } else {
    await assert(false, '2.3 按题目筛选相似度结果-考试未创建', 'examId is null');
  }

  // 2.4 开源代码对比检测
  if (ids.examId) {
    res = await apiPost(`/api/similarity/open-source/check?examId=${ids.examId}`);
    await assert(res.success === true, '2.4 开源代码对比检测成功', `success=${res.success}, message=${res.message || ''}`);
  } else {
    await assert(false, '2.4 开源代码对比检测-考试未创建', 'examId is null');
  }

  // 2.5 获取开源对比结果
  if (ids.examId) {
    res = await apiGet(`/api/similarity/open-source/results/${ids.examId}`);
    await assert(res.success === true, '2.5 获取开源对比结果成功', `count=${res.data?.length}`);
  } else {
    await assert(false, '2.5 获取开源对比结果-考试未创建', 'examId is null');
  }

  // 2.6 使用自定义阈值检测
  if (ids.examId) {
    res = await apiPost('/api/similarity/check', { examId: ids.examId, threshold: 0.5, algorithm: 'WINNOWING' });
    await assert(res.success === true, '2.6 自定义阈值相似度检测成功', `success=${res.success}`);
  } else {
    await assert(false, '2.6 自定义阈值相似度检测-考试未创建', 'examId is null');
  }

  // 2.7 学生不能执行相似度检测
  switchToStudent();
  res = await apiPost('/api/similarity/check', { examId: ids.examId });
  await assert(res.success === false, '2.7 学生不能执行相似度检测', `success=${res.success}`);

  // 2.8 作业代码相似度检测（先创建作业）
  switchToTeacher();
  res = await apiPost('/api/homework', {
    name: `E2E3作业_${Date.now()}`, courseId: ids.courseId,
    startAt: toLocalISOString(new Date()), endAt: toLocalISOString(new Date(Date.now() + 86400000))
  });
  let hwId = null;
  if (res.success) {
    hwId = res.data.id; createdResources.homework.push(hwId);
    await apiPost(`/api/homework/${hwId}/questions`, {
      questions: [{ questionId: ids.progQId, score: 50 }]
    });
    // Set classes (PUT, body is List<Long>)
    await apiPut(`/api/homework/${hwId}/classes`, [ids.classId]);
    await apiPost(`/api/homework/${hwId}/publish`);

    // 学生提交作业
    switchToStudent();
    await apiPost(`/api/homework/${hwId}/submit`, {
      questionId: ids.progQId, languageId: 62,
      sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner sc = new Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }'
    });

    switchToStudent2();
    await apiPost(`/api/homework/${hwId}/submit`, {
      questionId: ids.progQId, languageId: 62,
      sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner s = new Scanner(System.in); int x = s.nextInt(), y = s.nextInt(); System.out.println(x + y); } }'
    });

    // 作业相似度检测
    switchToTeacher();
    res = await apiPost('/api/similarity/homework/check', { homeworkId: hwId });
    await assert(res.success === true, '2.8 作业代码相似度检测成功', `success=${res.success}, message=${res.message || ''}`);

    // 2.9 获取作业相似度结果
    res = await apiGet(`/api/similarity/homework/results/${hwId}`);
    await assert(res.success === true, '2.9 获取作业相似度结果成功', `count=${res.data?.length}`);

    // 2.10 作业开源对比检测
    res = await apiPost(`/api/similarity/open-source/homework/check?homeworkId=${hwId}`);
    await assert(res.success === true, '2.10 作业开源对比检测成功', `success=${res.success}, message=${res.message || ''}`);

    // 2.11 获取作业开源对比结果
    res = await apiGet(`/api/similarity/open-source/homework/results/${hwId}`);
    await assert(res.success === true, '2.11 获取作业开源对比结果成功', `count=${res.data?.length}`);
  } else {
    await assert(false, '2.8 创建作业失败，跳过作业相似度测试', res.message || '');
  }
}

// ============ Flow 3: 考试草稿/运行代码/提交列表/结果查看 ============

async function testExamDraftAndRunFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 3: 考试草稿/运行代码/提交列表/结果查看');
  console.log('='.repeat(60));

  if (!ids.examId) {
    console.log('  ⚠️ 考试未创建，跳过草稿测试');
    return;
  }

  switchToStudent();

  // 3.1 进入考试
  let res = await apiPost(`/api/exams/${ids.examId}/enter`);
  await assert(res.success === true, '3.1 进入考试成功', `success=${res.success}, message=${res.message || ''}`);

  // 3.2 保存草稿
  if (ids.progQId) {
    res = await apiPut(`/api/exams/${ids.examId}/drafts/${ids.progQId}`, {
      content: 'import java.util.Scanner; public class Main { }'
    });
    await assert(res.success === true, '3.2 保存草稿成功', `success=${res.success}`);
  }

  // 3.3 获取单个草稿
  if (ids.progQId) {
    res = await apiGet(`/api/exams/${ids.examId}/drafts/${ids.progQId}`);
    await assert(res.success === true, '3.3 获取单个草稿成功', `data=${typeof res.data}`);
  }

  // 3.4 获取所有草稿
  res = await apiGet(`/api/exams/${ids.examId}/drafts`);
  await assert(res.success === true, '3.4 获取所有草稿成功', `data=${typeof res.data}`);

  // 3.5 更新草稿
  if (ids.progQId) {
    res = await apiPut(`/api/exams/${ids.examId}/drafts/${ids.progQId}`, {
      content: 'import java.util.Scanner; public class Main { public static void main(String[] args) { } }'
    });
    await assert(res.success === true, '3.5 更新草稿成功', `success=${res.success}`);
  }

  // 3.6 考试中运行代码
  if (ids.progQId) {
    res = await apiPost(`/api/exams/${ids.examId}/run`, {
      questionId: ids.progQId,
      languageId: 62,
      sourceCode: 'public class Main { public static void main(String[] args) { System.out.println(3); } }'
    });
    await assert(res.success === true, '3.6 考试中运行代码成功', `success=${res.success}, message=${res.message || ''}`);
  }

  // 3.7 提交编程题答案
  if (ids.progQId) {
    res = await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.progQId,
      languageId: 62,
      sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner sc = new Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }'
    });
    await assert(res.success === true, '3.7 提交编程题答案成功', `success=${res.success}`);
  }

  // 3.8 提交选择题答案
  if (ids.choiceQId) {
    res = await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.choiceQId,
      selectedOption: 'B'
    });
    await assert(res.success === true, '3.8 提交选择题答案成功', `success=${res.success}`);
  }

  // 3.9 查看提交列表
  res = await apiGet(`/api/exams/${ids.examId}/submissions`);
  await assert(res.success === true && Array.isArray(res.data), '3.9 查看提交列表成功', `count=${res.data?.length}`);

  // 3.10 完成考试
  res = await apiPost(`/api/exams/${ids.examId}/finish`);
  await assert(res.success === true, '3.10 完成考试成功', `success=${res.success}, totalScore=${res.data?.totalScore}`);

  // 3.11 查看考试结果
  res = await apiGet(`/api/exams/${ids.examId}/result`);
  await assert(res.success === true, '3.11 查看考试结果成功', `totalScore=${res.data?.totalScore}, finalScore=${res.data?.finalScore}`);

  // 3.12 已完成考试不能再进入
  res = await apiPost(`/api/exams/${ids.examId}/enter`);
  await assert(res.success === false, '3.12 已完成考试不能再进入', `success=${res.success}`);

  // 3.13 教师查看考试提交详情
  switchToTeacher();
  res = await apiGet(`/api/teacher/exams/${ids.examId}/submissions`);
  await assert(res.success === true, '3.13 教师查看考试提交详情成功', `success=${res.success}`);

  // 3.14 教师分页查看考试结果
  res = await apiGet(`/api/teacher/exams/${ids.examId}/results/page?page=1&size=10`);
  await assert(res.success === true, '3.14 教师分页查看考试结果成功', `success=${res.success}`);
}

// ============ Cleanup ============

async function cleanup() {
  console.log('\n' + '='.repeat(60));
  console.log('  Cleanup');
  console.log('='.repeat(60));

  switchToAdmin();

  // Force end exams
  for (const eid of createdResources.exams) {
    await apiPost(`/api/exams/${eid}/force-end`);
  }

  // Delete exams
  for (const eid of createdResources.exams) {
    const res = await apiDelete(`/api/exams/${eid}`);
    if (res.success) console.log(`  ✅ Deleted exam ${eid}`);
  }

  // Delete homework
  for (const hid of createdResources.homework) {
    const res = await apiDelete(`/api/homework/${hid}`);
    if (res.success) console.log(`  ✅ Deleted homework ${hid}`);
  }

  // Delete classes
  for (const cid of createdResources.classes) {
    const res = await apiDelete(`/api/classes/${cid}`);
    if (res.success) console.log(`  ✅ Deleted class ${cid}`);
  }

  // Delete courses
  for (const cid of createdResources.courses) {
    const res = await apiDelete(`/api/courses/${cid}`);
    if (res.success) console.log(`  ✅ Deleted course ${cid}`);
  }

  // Delete questions
  for (const qid of createdResources.questions) {
    const res = await apiDelete(`/api/questions/${qid}`);
    if (res.success) console.log(`  ✅ Deleted question ${qid}`);
  }

  // Delete users
  const usersToDelete = [ids.teacherUserId, ids.studentUserId, ids.student2UserId].filter(Boolean);
  for (const uid of usersToDelete) {
    const res = await apiDelete(`/api/admin/users/${uid}`);
    if (res.success) console.log(`  ✅ Deleted user ${uid}`);
  }
}

// ============ Main ============

async function main() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 3 - Start');
  console.log('  ' + new Date().toISOString());
  console.log('='.repeat(60));

  const setupOk = await setup();
  if (!setupOk) {
    console.error('\n❌ Setup failed, aborting tests.');
    process.exit(1);
  }

  await testPracticeLifecycleFlow();
  await testExamDraftAndRunFlow();
  await testCodeSimilarityFlow();

  await cleanup();

  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 3 - Results');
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
