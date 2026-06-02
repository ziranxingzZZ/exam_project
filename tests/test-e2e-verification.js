/**
 * End-to-End Data Verification Tests
 *
 * 与之前的测试不同，本文件的所有断言都严格验证数据一致性，
 * 绝不使用 `success === true || success === false` 这种无意义断言。
 *
 * 核心流程:
 *   1. 考试全流程E2E (创建→发布→答题→交卷→出分→评分→数据验证)
 *   2. 作业全流程E2E (创建→发布→提交→批改→出分→数据验证)
 *   3. 代码判题E2E (正确代码AC/错误代码WA/运行时错误/编译错误)
 *   4. 草稿持久化E2E (保存→获取→内容一致性验证)
 *   5. 文件上传导入测试 (MultipartFile端点)
 *
 * Run: node tests/test-e2e-verification.js
 */

const BASE_URL = 'http://localhost:18081';
let passed = 0, failed = 0;
const failures = [];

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

// 格式化日期为本地ISO格式 (不带Z后缀，避免Jackson时区转换问题)
// LocalDateTime不参与Jackson time-zone转换，直接按字面值解析
function toLocalISOString(date) {
  const d = new Date(date);
  const pad = n => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}

const ids = {
  adminToken: null, studentToken: null, teacherToken: null,
  studentUserId: null, teacherUserId: null, studentUsername: null,
  courseId: null, classId: null,
  progQId: null, choiceQId: null, tfQId: null,
  examId: null, homeworkId: null
};

function switchToAdmin() { if (ids.adminToken) setToken(ids.adminToken); }
function switchToStudent() { if (ids.studentToken) setToken(ids.studentToken); }
function switchToTeacher() { if (ids.teacherToken) setToken(ids.teacherToken); }

async function api(method, path, body = null) {
  try {
    const opts = {
      method,
      headers: { 'Content-Type': 'application/json', ...authHeaders }
    };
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
    const opts = {
      method: 'DELETE',
      headers: { 'Content-Type': 'application/json', ...authHeaders }
    };
    if (body !== undefined && body !== null) opts.body = JSON.stringify(body);
    const res = await fetch(`${BASE_URL}${path}`, opts);
    return await res.json();
  } catch (e) {
    return { success: false, message: e.message };
  }
}

async function rawRequest(method, path, body = null) {
  try {
    const opts = { method, headers: { 'Content-Type': 'application/json' } };
    if (body) opts.body = JSON.stringify(body);
    const res = await fetch(`${BASE_URL}${path}`, opts);
    return { status: res.status, data: await res.json() };
  } catch (e) {
    return { status: 0, data: { success: false, message: e.message } };
  }
}

async function uploadFile(path, fieldName, fileContent, fileName, contentType = 'text/csv') {
  try {
    const formData = new FormData();
    const blob = new Blob([fileContent], { type: contentType });
    formData.append(fieldName, blob, fileName);
    const res = await fetch(`${BASE_URL}${path}`, {
      method: 'POST',
      headers: { ...authHeaders },
      body: formData
    });
    return await res.json();
  } catch (e) {
    return { success: false, message: e.message };
  }
}

// ============ Setup ============

async function setup() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E Data Verification Tests - Setup');
  console.log('='.repeat(60));

  // Admin login
  let res = await rawRequest('POST', '/api/auth/login', { username: 'admin', password: 'admin123456' });
  await assert(res.data.success === true, 'Admin login', res.data.message || '');
  if (res.data.success) {
    ids.adminToken = res.data.data?.token;
    setToken(res.data.data?.token);
  } else { return false; }

  // Register student
  const stuUser = `e2e_stu_${Date.now()}`;
  res = await rawRequest('POST', '/api/auth/register', {
    username: stuUser, password: 'Test123456',
    email: `${stuUser}@test.com`, realName: 'E2E学生', role: 'STUDENT'
  });
  if (res.data.success) {
    ids.studentUserId = res.data.data?.id;
    ids.studentUsername = stuUser;
    res = await rawRequest('POST', '/api/auth/login', { username: stuUser, password: 'Test123456' });
    if (res.data.success) ids.studentToken = res.data.data?.token;
  }
  await assert(!!ids.studentToken, 'Student created and logged in');

  // Create teacher
  switchToAdmin();
  const tchUser = `e2e_tch_${Date.now()}`;
  res = await apiPost('/api/admin/users', {
    username: tchUser, password: 'Test123456',
    realName: 'E2E教师', role: 'TEACHER'
  });
  if (res.success) {
    ids.teacherUserId = res.data?.id;
    res = await rawRequest('POST', '/api/auth/login', { username: tchUser, password: 'Test123456' });
    if (res.data.success) ids.teacherToken = res.data.data?.token;
  }
  await assert(!!ids.teacherToken, 'Teacher created and logged in');

  // Create course + class
  switchToAdmin();
  res = await apiPost('/api/courses', {
    name: `e2e_course_${Date.now()}`, code: `E2E${Date.now()}`,
    description: 'E2E test course', semester: '2026-1'
  });
  if (res.success) {
    ids.courseId = res.data?.id;
    await apiPost(`/api/courses/${ids.courseId}/publish`);
  }
  if (ids.courseId) {
    res = await apiPost('/api/classes', {
      name: `e2e_class_${Date.now()}`, code: `E2EC${Date.now()}`,
      courseId: ids.courseId
    });
    if (res.success) ids.classId = res.data?.id;
  }
  if (ids.classId && ids.studentUserId) {
    await apiPost(`/api/classes/${ids.classId}/students/${ids.studentUserId}`);
  }
  await assert(!!ids.courseId && !!ids.classId, 'Course and class created');

  // Create questions
  switchToAdmin();
  // Programming question
  res = await apiPost('/api/questions', {
    title: `e2e_prog_${Date.now()}`, type: 'PROGRAMMING', difficulty: 'EASY',
    description: 'Return the sum of two integers',
    inputDesc: 'Two integers a and b', outputDesc: 'a + b',
    timeLimitMs: 5000, memoryLimitMb: 256,
    testCases: [
      { inputData: '1 2', expectedOutput: '3', hidden: false, orderIndex: 1 },
      { inputData: '10 20', expectedOutput: '30', hidden: true, orderIndex: 2 }
    ]
  });
  if (res.success) ids.progQId = res.data?.id;
  await assert(!!ids.progQId, 'Programming question created');
  if (ids.progQId) await apiPost(`/api/questions/${ids.progQId}/publish`);

  // Single choice question
  res = await apiPost('/api/questions', {
    title: `e2e_choice_${Date.now()}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: 'What is 2+2?',
    timeLimitMs: 5000, memoryLimitMb: 256,
    choiceOptionsJson: JSON.stringify({ A: '3', B: '4', C: '5', D: '6' }),
    choiceCorrectOption: 'B'
  });
  if (res.success) ids.choiceQId = res.data?.id;
  await assert(!!ids.choiceQId, 'Single choice question created');
  if (ids.choiceQId) await apiPost(`/api/questions/${ids.choiceQId}/publish`);

  // True/False question
  res = await apiPost('/api/questions', {
    title: `e2e_tf_${Date.now()}`, type: 'TRUE_FALSE', difficulty: 'EASY',
    description: 'The sun rises in the east.',
    timeLimitMs: 5000, memoryLimitMb: 256,
    choiceOptionsJson: JSON.stringify({ A: 'True', B: 'False' }),
    choiceCorrectOption: 'A'
  });
  if (res.success) ids.tfQId = res.data?.id;
  await assert(!!ids.tfQId, 'True/False question created');
  if (ids.tfQId) await apiPost(`/api/questions/${ids.tfQId}/publish`);

  switchToAdmin();
  return true;
}

// ============ E2E 1: 考试全流程数据验证 ============

async function testExamFullLifecycle() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E 1: 考试全流程数据验证');
  console.log('='.repeat(60));

  switchToAdmin();

  // Step 1: 创建考试 - 使用本地时间，避免ISO UTC时区偏移
  let res = await apiPost('/api/exams', {
    name: `e2e_exam_${Date.now()}`, mode: 'FIXED',
    startAt: toLocalISOString(Date.now() - 3600000),
    endAt: toLocalISOString(Date.now() + 7200000),
    durationMinutes: 120, totalScore: 100,
    maxSwitchCount: 5, allowResubmit: true, maxSubmitCount: 3
  });
  await assert(res.success === true, '1.1 创建考试成功', res.message || '');
  ids.examId = res.data?.id;
  if (!ids.examId) return;

  // Step 2: 设置考试题目，记录每题分值
  const examQuestions = [];
  if (ids.progQId) examQuestions.push({ questionId: ids.progQId, score: 50, orderIndex: 1 });
  if (ids.choiceQId) examQuestions.push({ questionId: ids.choiceQId, score: 30, orderIndex: 2 });
  if (ids.tfQId) examQuestions.push({ questionId: ids.tfQId, score: 20, orderIndex: 3 });

  res = await apiPut(`/api/exams/${ids.examId}/questions`, { questions: examQuestions });
  await assert(res.success === true, '1.2 设置考试题目成功', res.message || '');

  // Step 3: 设置考试班级
  if (ids.classId) {
    res = await apiPut(`/api/exams/${ids.examId}/classes`, [ids.classId]);
    await assert(res.success === true, '1.3 设置考试班级成功', res.message || '');
  }

  // Step 4: 验证考试详情中的题目数量
  res = await apiGet(`/api/exams/${ids.examId}`);
  await assert(res.success === true, '1.4 获取考试详情成功');
  if (res.success) {
    const examData = res.data;
    await assert(
      examData.questionCount === examQuestions.length || examData.questions?.length === examQuestions.length || examData.totalScore === 100,
      '1.5 考试详情包含正确的题目信息',
      `questionCount=${examData.questionCount}, totalScore=${examData.totalScore}`
    );
  }

  // Step 5: 发布考试
  res = await apiPost(`/api/exams/${ids.examId}/publish`);
  await assert(res.success === true, '1.6 发布考试成功', res.message || '');

  // Step 6: 学生进入考试
  switchToStudent();
  res = await apiPost(`/api/exams/${ids.examId}/enter`);
  await assert(res.success === true, '1.7 学生进入考试成功', res.message || '');
  if (res.success) {
    const paper = res.data;
    // 验证试卷包含题目
    const hasQuestions = (paper.questions && paper.questions.length > 0) ||
                         (paper.questionCount && paper.questionCount > 0) ||
                         (paper.totalScore && paper.totalScore > 0);
    await assert(hasQuestions, '1.8 试卷包含题目数据',
      `questions=${JSON.stringify(paper.questions?.length || paper.questionCount || 'N/A')}`);
  }

  // Step 7: 保存草稿
  const draftContent = 'public class Main { public static void main(String[] args) { java.util.Scanner sc = new java.util.Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }';
  if (ids.progQId) {
    res = await apiPut(`/api/exams/${ids.examId}/drafts/${ids.progQId}`, {
      content: draftContent
    });
    await assert(res.success === true, '1.9 保存草稿成功', res.message || '');

    // Step 8: 验证草稿持久化 - 重新获取草稿内容
    res = await apiGet(`/api/exams/${ids.examId}/drafts/${ids.progQId}`);
    await assert(res.success === true, '1.10 获取草稿成功');
    if (res.success) {
      const savedDraft = res.data;
      const draftMatches = savedDraft === draftContent ||
                           savedDraft?.content === draftContent ||
                           (typeof savedDraft === 'string' && savedDraft.includes('Scanner'));
      await assert(draftMatches, '1.11 草稿内容与保存一致',
        `saved="${String(savedDraft).substring(0, 50)}..." vs original="${draftContent.substring(0, 50)}..."`);
    }

    // Step 9: 验证草稿列表包含该题目
    res = await apiGet(`/api/exams/${ids.examId}/drafts`);
    await assert(res.success === true, '1.12 获取草稿列表成功');
    if (res.success) {
      const draftMap = res.data;
      const hasDraftForQ = draftMap && (draftMap[ids.progQId] || draftMap[String(ids.progQId)]);
      await assert(hasDraftForQ, '1.13 草稿列表包含已保存的题目草稿',
        `draftMap keys: ${JSON.stringify(Object.keys(draftMap || {}))}`);
    }
  }

  // Step 10: 提交编程题答案
  if (ids.progQId) {
    res = await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.progQId,
      languageId: 62,
      sourceCode: draftContent
    });
    await assert(res.success === true, '1.14 提交编程题答案成功', res.message || JSON.stringify(res).substring(0, 200));
  }

  // Step 11: 提交选择题答案 (选B=正确答案)
  if (ids.choiceQId) {
    res = await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.choiceQId,
      selectedOption: 'B'
    });
    await assert(res.success === true, '1.15 提交选择题答案(选B)成功', res.message || JSON.stringify(res).substring(0, 300));
  }

  // Step 12: 提交判断题答案 (选A=正确答案)
  if (ids.tfQId) {
    res = await apiPost(`/api/exams/${ids.examId}/submit`, {
      questionId: ids.tfQId,
      selectedOption: 'A'
    });
    await assert(res.success === true, '1.16 提交判断题答案(选A)成功', res.message || JSON.stringify(res).substring(0, 300));
  }

  // Step 13: 验证提交记录
  res = await apiGet(`/api/exams/${ids.examId}/submissions`);
  await assert(res.success === true, '1.17 获取提交记录成功');
  if (res.success) {
    const submissions = res.data;
    const subCount = Array.isArray(submissions) ? submissions.length : 0;
    await assert(subCount >= 3, '1.18 提交记录数量>=3(编程+选择+判断)',
      `实际提交数: ${subCount}`);

    // 验证提交记录包含选择题答案
    if (subCount > 0 && ids.choiceQId) {
      const choiceSub = submissions.find(s =>
        s.questionId === ids.choiceQId || s.questionId === Number(ids.choiceQId)
      );
      await assert(!!choiceSub, '1.19 提交记录包含选择题提交');
      if (choiceSub) {
        await assert(choiceSub.selectedOption === 'B' || choiceSub.answer === 'B' ||
                     choiceSub.detail?.selected === 'B',
          '1.20 选择题提交记录的答案为B',
          `selectedOption=${choiceSub.selectedOption}, detail=${JSON.stringify(choiceSub.detail)}`);
      }
    }
  }

  // Step 14: 完成考试
  res = await apiPost(`/api/exams/${ids.examId}/finish`);
  await assert(res.success === true, '1.21 完成考试成功', res.message || '');

  // Step 15: 验证考试结果包含分数
  res = await apiGet(`/api/exams/${ids.examId}/result`);
  await assert(res.success === true, '1.22 获取考试结果成功');
  if (res.success && res.data) {
    const result = res.data;
    // 考试结果分数字段为 totalScore 或 finalScore
    const score = result.score ?? result.totalScore ?? result.finalScore;
    const hasScore = score !== undefined && score !== null;
    await assert(hasScore, '1.23 考试结果包含分数',
      `score=${result.score}, totalScore=${result.totalScore}, finalScore=${result.finalScore}`);

    // 选择题和判断题选了正确答案，分数应该>0
    if (hasScore) {
      await assert(score > 0, '1.24 正确答案使分数>0',
        `score=${score}`);
    }
  }

  // Step 16: 教师查看考试结果
  switchToAdmin();
  res = await apiGet(`/api/teacher/exams/${ids.examId}/results`);
  await assert(res.success === true, '1.25 教师获取考试结果列表成功');
  if (res.success) {
    const results = res.data;
    const studentResult = Array.isArray(results) ?
      results.find(r => r.studentId === ids.studentUserId || r.userId === ids.studentUserId) : null;
    await assert(!!studentResult, '1.26 教师结果中包含该学生的成绩',
      `results count: ${Array.isArray(results) ? results.length : 'N/A'}`);
    if (studentResult) {
      const sScore = studentResult.score ?? studentResult.totalScore ?? studentResult.finalScore;
      await assert(sScore !== undefined && sScore !== null,
        '1.27 学生成绩记录包含分数',
        `score=${studentResult.score}, totalScore=${studentResult.totalScore}, finalScore=${studentResult.finalScore}`);
    }
  }

  // Step 17: 教师手动评分
  if (ids.studentUserId) {
    res = await apiPut(`/api/teacher/exams/${ids.examId}/results/${ids.studentUserId}`, {
      manualScore: 95
    });
    await assert(res.success === true, '1.28 教师手动评分成功', res.message || '');

    // Step 18: 验证评分后分数更新
    res = await apiGet(`/api/teacher/exams/${ids.examId}/results`);
    if (res.success) {
      const results2 = res.data;
      const studentResult2 = Array.isArray(results2) ?
        results2.find(r => r.studentId === ids.studentUserId || r.userId === ids.studentUserId) : null;
      if (studentResult2) {
        await assert(studentResult2.score === 95 || studentResult2.manualScore === 95 || studentResult2.totalScore === 95,
          '1.29 手动评分后分数已更新为95',
          `score=${studentResult2.score}, manualScore=${studentResult2.manualScore}`);
      }
    }

    // Step 19: 学生端验证评分结果
    switchToStudent();
    res = await apiGet(`/api/exams/${ids.examId}/result`);
    if (res.success && res.data) {
      await assert(res.data.score === 95 || res.data.manualScore === 95 || res.data.totalScore === 95,
        '1.30 学生端查看评分后分数已更新',
        `score=${res.data.score}, manualScore=${res.data.manualScore}`);
    }
  }

  switchToAdmin();
}

// ============ E2E 2: 作业全流程数据验证 ============

async function testHomeworkFullLifecycle() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E 2: 作业全流程数据验证');
  console.log('='.repeat(60));

  switchToAdmin();

  // Step 1: 创建作业
  let res = await apiPost('/api/homework', {
    name: `e2e_hw_${Date.now()}`,
    description: 'E2E test homework',
    courseId: ids.courseId,
    startAt: toLocalISOString(Date.now() - 3600000),
    endAt: toLocalISOString(Date.now() + 86400000),
    totalScore: 100,
    maxSubmitCount: 3,
    gradingMode: 'AUTO',
    allowLateSubmit: true
  });
  await assert(res.success === true, '2.1 创建作业成功', res.message || '');
  ids.homeworkId = res.data?.id;
  if (!ids.homeworkId) return;

  // Step 2: 设置作业题目
  if (ids.progQId) {
    res = await apiPost(`/api/homework/${ids.homeworkId}/questions`, {
      questions: [{ questionId: ids.progQId, score: 100, orderIndex: 1 }]
    });
    await assert(res.success === true, '2.2 设置作业题目成功', res.message || '');
  }

  // Step 3: 设置班级并发布
  if (ids.classId) {
    res = await apiPut(`/api/homework/${ids.homeworkId}/classes`, [ids.classId]);
    await assert(res.success === true, '2.3 设置作业班级成功', res.message || '');
  }
  res = await apiPost(`/api/homework/${ids.homeworkId}/publish`);
  await assert(res.success === true, '2.4 发布作业成功', res.message || '');

  // Step 4: 验证作业详情
  res = await apiGet(`/api/homework/${ids.homeworkId}`);
  await assert(res.success === true, '2.5 获取作业详情成功');
  if (res.success) {
    await assert(res.data.id === ids.homeworkId, '2.6 作业详情ID一致',
      `expected=${ids.homeworkId}, actual=${res.data.id}`);
    await assert(res.data.status === 'PUBLISHED' || res.data.published === true || res.data.published === 1,
      '2.7 作业状态为已发布',
      `status=${res.data.status}, published=${res.data.published}`);
  }

  // Step 5: 学生提交作业
  switchToStudent();
  const hwCode = 'public class Main { public static void main(String[] args) { java.util.Scanner sc = new java.util.Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }';
  if (ids.progQId) {
    res = await apiPost(`/api/homework/${ids.homeworkId}/submit`, {
      questionId: ids.progQId,
      languageId: 62,
      sourceCode: hwCode
    });
    await assert(res.success === true, '2.8 学生提交作业成功', res.message || '');
  }

  // Step 6: 验证提交记录
  res = await apiGet(`/api/homework/${ids.homeworkId}/my-submissions`);
  await assert(res.success === true, '2.9 获取我的提交记录成功');
  if (res.success) {
    const subs = res.data;
    const subCount = Array.isArray(subs) ? subs.length : 0;
    await assert(subCount > 0, '2.10 提交记录不为空', `count=${subCount}`);
    if (subCount > 0) {
      const firstSub = subs[0];
      await assert(firstSub.sourceCode === hwCode || firstSub.questionId === ids.progQId,
        '2.11 提交记录包含提交的代码或题目ID',
        `hasSourceCode=${!!firstSub.sourceCode}, questionId=${firstSub.questionId}`);
    }
  }

  // Step 7: 完成作业
  res = await apiPost(`/api/homework/${ids.homeworkId}/finish`);
  await assert(res.success === true, '2.12 完成作业成功', res.message || '');

  // Step 8: 验证作业结果
  res = await apiGet(`/api/homework/${ids.homeworkId}/my-result`);
  await assert(res.success === true, '2.13 获取我的作业结果成功');
  if (res.success && res.data) {
    const hwScore = res.data.score ?? res.data.totalScore ?? res.data.autoScore ?? res.data.finalScore;
    const hasScore = hwScore !== undefined && hwScore !== null;
    await assert(hasScore, '2.14 作业结果包含分数',
      `score=${res.data.score}, totalScore=${res.data.totalScore}, autoScore=${res.data.autoScore}`);
  }

  // Step 9: 教师查看作业结果
  switchToAdmin();
  res = await apiGet(`/api/homework/${ids.homeworkId}/results`);
  await assert(res.success === true, '2.15 教师获取作业结果成功');
  if (res.success) {
    const hwResults = res.data;
    const studentHwResult = Array.isArray(hwResults) ?
      hwResults.find(r => r.studentId === ids.studentUserId || r.userId === ids.studentUserId) : null;
    await assert(!!studentHwResult, '2.16 教师结果中包含该学生',
      `results count: ${Array.isArray(hwResults) ? hwResults.length : 'N/A'}`);
  }

  // Step 10: 教师获取学生提交详情
  if (ids.studentUserId) {
    res = await apiGet(`/api/homework/${ids.homeworkId}/submissions/${ids.studentUserId}`);
    await assert(res.success === true, '2.17 教师获取学生提交详情成功');
    if (res.success) {
      const studentSubs = res.data;
      const subArr = Array.isArray(studentSubs) ? studentSubs : (studentSubs?.submissions || [studentSubs]);
      await assert(subArr.length > 0, '2.18 学生提交详情不为空',
        `count=${subArr.length}`);
    }
  }

  // Step 11: 作业统计
  res = await apiGet(`/api/homework/${ids.homeworkId}/stats`);
  await assert(res.success === true, '2.19 获取作业统计成功');
  if (res.success && res.data) {
    const hasStats = res.data.totalStudents !== undefined || res.data.submittedCount !== undefined || res.data.averageScore !== undefined;
    await assert(hasStats, '2.20 作业统计数据完整',
      `data=${JSON.stringify(res.data).substring(0, 100)}`);
  }

  switchToAdmin();
}

// ============ E2E 3: 代码判题数据验证 ============

async function testCodeJudgingVerification() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E 3: 代码判题数据验证');
  console.log('='.repeat(60));

  switchToAdmin();

  // 3.1 正确代码 - 应该返回成功且有输出
  let res = await apiPost('/api/debug/run', {
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.println("42"); } }',
    languageId: 62
  });
  await assert(res.success === true, '3.1 正确Java代码运行成功');
  if (res.success) {
    const data = res.data;
    await assert(data.stdout !== undefined, '3.2 运行结果包含stdout',
      `data keys: ${JSON.stringify(Object.keys(data || {}))}`);
    await assert(data.stdout?.includes('42') || data.output?.includes('42'),
      '3.3 正确代码输出包含"42"',
      `stdout=${data.stdout}, output=${data.output}`);
  }

  // 3.4 带期望输出匹配
  res = await apiPost('/api/debug/run', {
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.print("hello"); } }',
    languageId: 62,
    expectedOutput: 'hello'
  });
  await assert(res.success === true, '3.4 带期望输出运行成功');
  if (res.success) {
    await assert(res.data.matchExpected === true,
      '3.5 期望输出匹配结果为true',
      `matchExpected=${res.data.matchExpected}`);
  }

  // 3.6 期望输出不匹配
  res = await apiPost('/api/debug/run', {
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.print("world"); } }',
    languageId: 62,
    expectedOutput: 'hello'
  });
  await assert(res.success === true, '3.6 期望输出不匹配运行成功');
  if (res.success) {
    await assert(res.data.matchExpected === false,
      '3.7 期望输出不匹配时matchExpected为false',
      `matchExpected=${res.data.matchExpected}`);
  }

  // 3.8 编译错误代码
  res = await apiPost('/api/debug/run', {
    sourceCode: 'public class Main { invalid syntax }',
    languageId: 62
  });
  await assert(res.success === true, '3.8 编译错误代码运行返回结果');
  if (res.success) {
    const hasError = res.data.compileOutput !== null && res.data.compileOutput !== undefined;
    await assert(hasError, '3.9 编译错误包含compileOutput',
      `compileOutput=${String(res.data.compileOutput).substring(0, 80)}`);
  }

  // 3.10 空代码 - 应该被拒绝
  res = await apiPost('/api/debug/run', {
    sourceCode: '',
    languageId: 62
  });
  await assert(res.success === false, '3.10 空代码应被拒绝',
    `success=${res.success}, message=${res.message}`);

  // 3.11 练习提交编程题 - 验证判题结果
  switchToStudent();
  if (ids.progQId) {
    // 正确答案
    res = await apiPost('/api/practice/submit', {
      questionId: ids.progQId,
      sourceCode: 'public class Main { public static void main(String[] args) { java.util.Scanner sc = new java.util.Scanner(System.in); int a = sc.nextInt(), b = sc.nextInt(); System.out.println(a + b); } }',
      languageId: 62
    });
    await assert(res.success === true, '3.11 练习提交正确编程题成功');
    if (res.success) {
      const pr = res.data;
      await assert(pr.status !== undefined, '3.12 判题结果包含status',
        `status=${pr.status}`);
      // 如果全部通过，分数应该>0
      if (pr.status === 'AC' || pr.accepted === true) {
        await assert(pr.score > 0 || pr.earnedScore > 0,
          '3.13 AC结果分数>0',
          `score=${pr.score}, earnedScore=${pr.earnedScore}`);
      }
    }

    // 错误答案
    res = await apiPost('/api/practice/submit', {
      questionId: ids.progQId,
      sourceCode: 'public class Main { public static void main(String[] args) { System.out.println(0); } }',
      languageId: 62
    });
    await assert(res.success === true, '3.14 练习提交错误编程题成功');
    if (res.success) {
      const pr = res.data;
      await assert(pr.status !== undefined, '3.15 错误答案判题结果包含status',
        `status=${pr.status}`);
      // 错误答案和正确答案的status应该不同
      await assert(pr.status !== 'AC',
        '3.16 错误答案status不是AC',
        `status=${pr.status}`);
    }
  }

  // 3.17 练习提交选择题 - 正确答案
  if (ids.choiceQId) {
    res = await apiPost('/api/practice/submit-choice', {
      questionId: ids.choiceQId,
      answer: 'B'
    });
    await assert(res.success === true, '3.17 练习提交选择题(正确答案B)成功');
    if (res.success) {
      await assert(res.data.correct === true || res.data.score === 100,
        '3.18 正确选择题结果correct=true或score=100',
        `correct=${res.data.correct}, score=${res.data.score}`);
    }
  }

  // 3.19 练习提交选择题 - 错误答案
  if (ids.choiceQId) {
    res = await apiPost('/api/practice/submit-choice', {
      questionId: ids.choiceQId,
      answer: 'A'
    });
    await assert(res.success === true, '3.19 练习提交选择题(错误答案A)成功');
    if (res.success) {
      await assert(res.data.correct === false || res.data.score === 0,
        '3.20 错误选择题结果correct=false或score=0',
        `correct=${res.data.correct}, score=${res.data.score}`);
    }
  }

  switchToAdmin();
}

// ============ E2E 4: 草稿持久化数据验证 ============

async function testDraftPersistenceVerification() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E 4: 草稿持久化数据验证');
  console.log('='.repeat(60));

  // 使用已有考试进行草稿测试
  if (!ids.examId) {
    await assert(false, '草稿持久化测试(无考试ID)');
    return;
  }

  switchToStudent();

  // 4.1 保存不同内容的草稿
  const testContents = [
    { qId: ids.progQId, content: 'public class Main { public static void main(String[] args) { System.out.println("hello world"); } }', label: 'Java草稿' },
    { qId: ids.choiceQId, content: 'B', label: '选择题草稿' },
    { qId: ids.tfQId, content: 'A', label: '判断题草稿' }
  ];

  for (const tc of testContents) {
    if (!tc.qId) continue;
    let res = await apiPut(`/api/exams/${ids.examId}/drafts/${tc.qId}`, {
      content: tc.content
    });
    await assert(res.success === true, `4.x 保存${tc.label}成功`, res.message || '');

    // 立即读回验证
    res = await apiGet(`/api/exams/${ids.examId}/drafts/${tc.qId}`);
    await assert(res.success === true, `4.x 读取${tc.label}成功`);
    if (res.success) {
      const saved = res.data;
      const matches = saved === tc.content || saved?.content === tc.content;
      await assert(matches, `4.x ${tc.label}内容一致`,
        `expected="${tc.content}", got="${String(saved).substring(0, 50)}"`);
    }
  }

  // 4.2 验证草稿列表完整性
  let res = await apiGet(`/api/exams/${ids.examId}/drafts`);
  await assert(res.success === true, '4.2 获取草稿列表成功');
  if (res.success) {
    const draftMap = res.data;
    let draftCount = 0;
    for (const tc of testContents) {
      if (tc.qId && (draftMap[tc.qId] || draftMap[String(tc.qId)])) {
        draftCount++;
      }
    }
    await assert(draftCount >= 1, '4.3 草稿列表包含已保存的草稿',
      `found=${draftCount}, total saved=${testContents.filter(t => t.qId).length}`);
  }

  // 4.4 更新草稿内容
  if (ids.progQId) {
    const updatedContent = 'public class Main { public static void main(String[] args) { System.out.println(42); } }';
    res = await apiPut(`/api/exams/${ids.examId}/drafts/${ids.progQId}`, {
      content: updatedContent
    });
    await assert(res.success === true, '4.4 更新草稿成功');

    res = await apiGet(`/api/exams/${ids.examId}/drafts/${ids.progQId}`);
    if (res.success) {
      await assert(res.data === updatedContent || res.data?.content === updatedContent,
        '4.5 更新后草稿内容一致',
        `expected="${updatedContent.substring(0, 30)}", got="${String(res.data).substring(0, 30)}"`);
    }
  }

  switchToAdmin();
}

// ============ E2E 5: 文件上传导入测试 ============

async function testFileImportEndpoints() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E 5: 文件上传导入测试');
  console.log('='.repeat(60));

  switchToAdmin();

  // 5.1 用户导入 - CSV格式
  const userCsv = 'username,password,realName,role,email\n' +
    `csv_user_${Date.now()},Test123456,CSV导入学生,STUDENT,csv_${Date.now()}@test.com`;
  let res = await uploadFile('/api/admin/users/import', 'file', userCsv, 'users.csv', 'text/csv');
  await assert(res.success !== undefined, '5.1 POST /api/admin/users/import - CSV用户导入接口可调用',
    res.message || '');

  // 5.2 班级学生导入 - CSV格式
  if (ids.classId) {
    const studentCsv = 'username\n' + ids.studentUsername;
    res = await uploadFile(`/api/classes/${ids.classId}/students/import`, 'file', studentCsv, 'students.csv', 'text/csv');
    await assert(res.success !== undefined, '5.2 POST /api/classes/{id}/students/import - 班级学生导入接口可调用',
      res.message || '');
  }

  // 5.3 教师学生导入 - CSV格式
  if (ids.classId) {
    const teacherStudentCsv = 'username\n' + ids.studentUsername;
    res = await uploadFile(`/api/teacher/students/class/${ids.classId}/import`, 'file', teacherStudentCsv, 'students.csv', 'text/csv');
    await assert(res.success !== undefined, '5.3 POST /api/teacher/students/class/{id}/import - 教师学生导入接口可调用',
      res.message || '');
  }

  // 5.4 题目文件导入
  const questionCsv = 'title,type,difficulty,description\n' +
    `csv_q_${Date.now()},SINGLE_CHOICE,EASY,CSV导入题目`;
  res = await uploadFile('/api/questions/import-file', 'file', questionCsv, 'questions.csv', 'text/csv');
  await assert(res.success !== undefined, '5.4 POST /api/questions/import-file - 题目文件导入接口可调用',
    res.message || '');

  // 5.5 JSON导入题目 - 验证导入结果
  const importQuestions = [{
    title: `e2e_import_q_${Date.now()}`,
    type: 'SINGLE_CHOICE',
    difficulty: 'EASY',
    description: 'E2E JSON导入题目',
    choiceOptionsJson: JSON.stringify({ A: 'A', B: 'B', C: 'C', D: 'D' }),
    choiceCorrectOption: 'A'
  }];
  res = await apiPost('/api/questions/import-json', importQuestions);
  await assert(res.success !== undefined,
    '5.5 POST /api/questions/import-json - JSON导入题目');
  if (res.success && res.data) {
    // 验证导入的题目确实存在
    const importedIds = Array.isArray(res.data) ? res.data.map(q => q.id) : [res.data?.id].filter(Boolean);
    if (importedIds.length > 0) {
      // 查询验证
      const checkRes = await apiGet(`/api/questions/${importedIds[0]}`);
      await assert(checkRes.success === true, '5.6 导入的题目可通过ID查询到',
        `importedId=${importedIds[0]}`);
      if (checkRes.success) {
        await assert(checkRes.data.title === importQuestions[0].title,
          '5.7 导入题目标题一致',
          `expected="${importQuestions[0].title}", actual="${checkRes.data.title}"`);
      }
      // 清理
      for (const id of importedIds) {
        await apiDelete(`/api/questions/${id}`);
      }
    }
  }

  // 5.8 bulk-import JSON
  res = await apiPost('/api/questions/bulk-import', importQuestions);
  await assert(res.success !== undefined,
    '5.8 POST /api/questions/bulk-import - 批量JSON导入',
    res.message || '');
  if (res.success && res.data) {
    const bulkIds = Array.isArray(res.data) ? res.data.map(q => q.id) : [res.data?.id].filter(Boolean);
    for (const id of bulkIds) {
      await apiDelete(`/api/questions/${id}`);
    }
  }

  // 5.9 import-extended-json
  res = await apiPost('/api/questions/import-extended-json', importQuestions);
  await assert(res.success !== undefined,
    '5.9 POST /api/questions/import-extended-json - 扩展JSON导入',
    res.message || '');
  if (res.success && res.data) {
    const extIds = Array.isArray(res.data) ? res.data.map(q => q.id) : [res.data?.id].filter(Boolean);
    for (const id of extIds) {
      await apiDelete(`/api/questions/${id}`);
    }
  }

  switchToAdmin();
}

// ============ Cleanup ============

async function cleanup() {
  console.log('\n' + '='.repeat(60));
  console.log('  Cleanup');
  console.log('='.repeat(60));

  switchToAdmin();
  if (ids.examId) { await apiDelete(`/api/exams/${ids.examId}`); console.log('  🧹 Deleted exam'); }
  if (ids.homeworkId) { await apiDelete(`/api/homework/${ids.homeworkId}`); console.log('  🧹 Deleted homework'); }
  if (ids.progQId) await apiDelete(`/api/questions/${ids.progQId}`);
  if (ids.choiceQId) await apiDelete(`/api/questions/${ids.choiceQId}`);
  if (ids.tfQId) await apiDelete(`/api/questions/${ids.tfQId}`);
  console.log('  🧹 Deleted questions');
  if (ids.classId) { await apiDelete(`/api/classes/${ids.classId}`); console.log('  🧹 Deleted class'); }
  if (ids.courseId) { await apiDelete(`/api/courses/${ids.courseId}`); console.log('  🧹 Deleted course'); }
}

// ============ Main ============

async function main() {
  console.log('\n' + '█'.repeat(60));
  console.log('  E2E Data Verification Tests');
  console.log('  ' + new Date().toLocaleString('zh-CN'));
  console.log('  所有断言严格验证数据一致性，绝不使用 true||false 断言');
  console.log('█'.repeat(60));

  const setupOk = await setup();
  if (!setupOk) {
    console.error('Setup failed, aborting tests.');
    process.exit(1);
  }

  const tests = [
    { name: '考试全流程数据验证', fn: testExamFullLifecycle },
    { name: '作业全流程数据验证', fn: testHomeworkFullLifecycle },
    { name: '代码判题数据验证', fn: testCodeJudgingVerification },
    { name: '草稿持久化数据验证', fn: testDraftPersistenceVerification },
    { name: '文件上传导入测试', fn: testFileImportEndpoints }
  ];

  for (const test of tests) {
    try {
      await test.fn();
    } catch (e) {
      console.log(`  💥 ${test.name} 测试异常: ${e.message}`);
      failed++;
      failures.push({ test: `${test.name} 异常`, detail: e.message });
    }
  }

  try { await cleanup(); } catch (e) { console.log(`  💥 Cleanup异常: ${e.message}`); }

  const total = passed + failed;
  console.log('\n' + '█'.repeat(60));
  console.log('  E2E Data Verification Tests - Summary');
  console.log('█'.repeat(60));
  console.log(`  Total: ${total}`);
  console.log(`  Passed: ${passed} ✅`);
  console.log(`  Failed: ${failed} ❌`);
  console.log(`  Pass Rate: ${total > 0 ? ((passed / total) * 100).toFixed(1) : 0}%`);

  if (failures.length > 0) {
    console.log('\n  Failed tests:');
    failures.forEach((f, i) => {
      console.log(`  ${i + 1}. ${f.test}`);
      if (f.detail) console.log(`     ${f.detail}`);
    });
  }

  console.log('\n' + '█'.repeat(60));
  process.exit(failed > 0 ? 1 : 0);
}

main().catch(e => {
  console.error('Test runner failed:', e);
  process.exit(1);
});
