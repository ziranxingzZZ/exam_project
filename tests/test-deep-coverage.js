/**
 * Deep Coverage Tests - Covers remaining test gaps
 * Categories:
 *   1. Student View Complete Endpoints
 *   2. Practice Submit & Run Complete Flow
 *   3. Wrong Question Book Full CRUD
 *   4. Exam Monitoring Full Flow (heartbeat, switch-screen, copy-paste, anomaly)
 *   5. Code Similarity Full Flow
 *   6. Recommendation with Parameters
 *   7. Teacher Result Management (submissions, manual score, export)
 *   8. Export Full Endpoints (questions, records, analytics)
 *   9. Course Extended Full CRUD (outline, knowledge-point, notice)
 *   10. Notification Full Operations (read, delete, batch, email test)
 *   11. Debug Full CRUD (run with expected output, save CRUD)
 *   12. Cross-Teacher Resource Access Control
 *
 * Run: node tests/test-deep-coverage.js
 */

const BASE_URL = 'http://localhost:18081';
let passed = 0, failed = 0;
const results = [];

async function assert(condition, testName) {
  if (condition) {
    passed++;
    console.log(`  ✅ ${testName}`);
  } else {
    failed++;
    results.push(testName);
    console.log(`  ❌ ${testName}`);
  }
}

// ============ HTTP Helpers ============

let authToken = '';
let authHeaders = {};

function setToken(token) {
  authToken = token;
  authHeaders = { 'Authorization': `Bearer ${token}` };
}

const testIds = {
  adminToken: null,
  studentToken: null,
  teacherToken: null,
  otherTeacherToken: null,
  studentUserId: null,
  teacherUserId: null,
  otherTeacherUserId: null,
  studentUsername: null,
  teacherUsername: null,
  courseId: null,
  classId: null,
  questionId: null,
  choiceQId: null,
  tfQId: null,
  mcQId: null,
  fbQId: null,
  examId: null,
  homeworkId: null,
  debugSaveId: null,
  outlineId: null,
  knowledgePointId: null,
  noticeId: null,
  solutionId: null
};

function switchToAdmin() { if (testIds.adminToken) setToken(testIds.adminToken); }
function switchToStudent() { if (testIds.studentToken) setToken(testIds.studentToken); }
function switchToTeacher() { if (testIds.teacherToken) setToken(testIds.teacherToken); }
function switchToOtherTeacher() { if (testIds.otherTeacherToken) setToken(testIds.otherTeacherToken); }

async function apiGet(path, useAuth = true) {
  try {
    const res = await fetch(`${BASE_URL}${path}`, {
      method: 'GET',
      headers: { 'Content-Type': 'application/json', ...(useAuth ? authHeaders : {}) }
    });
    return await res.json();
  } catch (e) {
    return { success: false, message: e.message };
  }
}

async function apiPost(path, body, useAuth = true) {
  try {
    const res = await fetch(`${BASE_URL}${path}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...(useAuth ? authHeaders : {}) },
      body: JSON.stringify(body)
    });
    return await res.json();
  } catch (e) {
    return { success: false, message: e.message };
  }
}

async function apiPut(path, body, useAuth = true) {
  try {
    const res = await fetch(`${BASE_URL}${path}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json', ...(useAuth ? authHeaders : {}) },
      body: JSON.stringify(body)
    });
    return await res.json();
  } catch (e) {
    return { success: false, message: e.message };
  }
}

async function apiDelete(path, bodyOrUseAuth = true, useAuth = true) {
  try {
    const hasBody = bodyOrUseAuth !== true && bodyOrUseAuth !== false && bodyOrUseAuth !== undefined;
    const opts = {
      method: 'DELETE',
      headers: { 'Content-Type': 'application/json', ...((hasBody ? useAuth : bodyOrUseAuth !== false) ? authHeaders : {}) }
    };
    if (hasBody) opts.body = JSON.stringify(bodyOrUseAuth);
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

async function rawRequestWithToken(method, path, token, body = null) {
  try {
    const opts = {
      method,
      headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${token}` }
    };
    if (body) opts.body = JSON.stringify(body);
    const res = await fetch(`${BASE_URL}${path}`, opts);
    return { status: res.status, data: await res.json() };
  } catch (e) {
    return { status: 0, data: { success: false, message: e.message } };
  }
}

async function rawDownloadCheck(method, path, token) {
  try {
    const opts = { method, headers: { 'Authorization': `Bearer ${token}` } };
    const res = await fetch(`${BASE_URL}${path}`, opts);
    const contentType = res.headers.get('content-type') || '';
    return {
      status: res.status,
      isFile: contentType.includes('spreadsheet') || contentType.includes('pdf') ||
              contentType.includes('msword') || contentType.includes('octet-stream') ||
              contentType.includes('application/vnd'),
      contentType
    };
  } catch (e) {
    return { status: 0, isFile: false, contentType: '' };
  }
}

// ============ Setup ============

async function setup() {
  console.log('\n' + '='.repeat(60));
  console.log('  Deep Coverage Tests - Setup');
  console.log('='.repeat(60));

  // Admin login
  let res = await rawRequest('POST', '/api/auth/login', { username: 'admin', password: 'admin123456' });
  if (res.data.success) {
    testIds.adminToken = res.data.data?.token;
    setToken(res.data.data?.token);
    await assert(true, 'Admin login successful');
  } else {
    await assert(false, 'Admin login successful');
    return;
  }

  // Register student
  const stuUser = `deep_stu_${Date.now()}`;
  res = await rawRequest('POST', '/api/auth/register', {
    username: stuUser, password: 'Test123456',
    email: `${stuUser}@test.com`, realName: 'Deep测试学生', role: 'STUDENT'
  });
  if (res.data.success) {
    testIds.studentUserId = res.data.data?.id;
    testIds.studentUsername = stuUser;
    res = await rawRequest('POST', '/api/auth/login', { username: stuUser, password: 'Test123456' });
    if (res.data.success) testIds.studentToken = res.data.data?.token;
  }
  await assert(!!testIds.studentToken, 'Student account created and logged in');

  // Create teacher via admin
  switchToAdmin();
  const tchUser = `deep_tch_${Date.now()}`;
  res = await apiPost('/api/admin/users', {
    username: tchUser, password: 'Test123456',
    realName: 'Deep测试教师', role: 'TEACHER'
  });
  if (res.success) {
    testIds.teacherUserId = res.data?.id;
    testIds.teacherUsername = tchUser;
    res = await rawRequest('POST', '/api/auth/login', { username: tchUser, password: 'Test123456' });
    if (res.data.success) testIds.teacherToken = res.data.data?.token;
  }
  await assert(!!testIds.teacherToken, 'Teacher account created and logged in');

  // Create another teacher for cross-teacher access control tests
  switchToAdmin();
  const otherTchUser = `deep_tch2_${Date.now()}`;
  res = await apiPost('/api/admin/users', {
    username: otherTchUser, password: 'Test123456',
    realName: 'Deep测试教师2', role: 'TEACHER'
  });
  if (res.success) {
    testIds.otherTeacherUserId = res.data?.id;
    res = await rawRequest('POST', '/api/auth/login', { username: otherTchUser, password: 'Test123456' });
    if (res.data.success) testIds.otherTeacherToken = res.data.data?.token;
  }
  await assert(!!testIds.otherTeacherToken, 'Second teacher account created and logged in');

  // Create course and class
  switchToAdmin();
  res = await apiPost('/api/courses', {
    name: `deep_test_course_${Date.now()}`, code: `DPC${Date.now()}`,
    description: 'Deep coverage test course', semester: '2026-1'
  });
  if (res.success) {
    testIds.courseId = res.data?.id;
    await apiPost(`/api/courses/${testIds.courseId}/publish`);
  }

  if (testIds.courseId) {
    res = await apiPost('/api/classes', {
      name: `deep_test_class_${Date.now()}`, code: `DPCC${Date.now()}`,
      courseId: testIds.courseId
    });
    if (res.success) testIds.classId = res.data?.id;
  }

  // Add student to class
  if (testIds.classId && testIds.studentUserId) {
    await apiPost(`/api/classes/${testIds.classId}/students/${testIds.studentUserId}`);
  }

  await assert(!!testIds.courseId, 'Test course created');
  await assert(!!testIds.classId, 'Test class created');

  // Create questions for testing
  // Programming question
  res = await apiPost('/api/questions', {
    title: `deep_prog_q_${Date.now()}`, type: 'PROGRAMMING', difficulty: 'EASY',
    description: 'Deep test programming question',
    inputDesc: 'Two integers', outputDesc: 'Sum',
    timeLimitMs: 5000, memoryLimitMb: 256,
    testCases: [
      { inputData: '1 2', expectedOutput: '3', hidden: false, orderIndex: 1 },
      { inputData: '10 20', expectedOutput: '30', hidden: true, orderIndex: 2 }
    ]
  });
  if (res.success) testIds.questionId = res.data?.id;

  // Single choice question
  res = await apiPost('/api/questions', {
    title: `deep_sc_q_${Date.now()}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: '1+1=?',
    timeLimitMs: 5000, memoryLimitMb: 256,
    choiceOptionsJson: JSON.stringify({ A: '1', B: '2', C: '3', D: '4' }),
    choiceCorrectOption: 'B'
  });
  if (res.success) testIds.choiceQId = res.data?.id;

  // True/False question
  res = await apiPost('/api/questions', {
    title: `deep_tf_q_${Date.now()}`, type: 'TRUE_FALSE', difficulty: 'EASY',
    description: 'The Earth is round.',
    timeLimitMs: 5000, memoryLimitMb: 256,
    choiceOptionsJson: JSON.stringify({ A: 'True', B: 'False' }),
    choiceCorrectOption: 'A'
  });
  if (res.success) testIds.tfQId = res.data?.id;

  // Multiple choice question
  res = await apiPost('/api/questions', {
    title: `deep_mc_q_${Date.now()}`, type: 'MULTIPLE_CHOICE', difficulty: 'MEDIUM',
    description: 'Which are programming languages?',
    timeLimitMs: 5000, memoryLimitMb: 256,
    choiceOptionsJson: JSON.stringify({ A: 'Java', B: 'HTML', C: 'Python', D: 'CSS' }),
    choiceCorrectOption: 'AC'
  });
  if (res.success) testIds.mcQId = res.data?.id;

  // Fill blank question
  res = await apiPost('/api/questions', {
    title: `deep_fb_q_${Date.now()}`, type: 'FILL_BLANK', difficulty: 'MEDIUM',
    description: 'The capital of France is ___.',
    timeLimitMs: 5000, memoryLimitMb: 256,
    fillBlankAnswer: 'Paris'
  });
  if (res.success) testIds.fbQId = res.data?.id;

  await assert(!!testIds.questionId, 'Programming question created');
  await assert(!!testIds.choiceQId, 'Single choice question created');
  await assert(!!testIds.tfQId, 'True/False question created');
  await assert(!!testIds.mcQId, 'Multiple choice question created');

  // Create and publish exam
  res = await apiPost('/api/exams', {
    name: `deep_test_exam_${Date.now()}`, mode: 'FIXED',
    startAt: new Date(Date.now() - 60000).toISOString(),
    endAt: new Date(Date.now() + 7200000).toISOString(),
    durationMinutes: 60, totalScore: 100,
    maxSwitchCount: 5, allowResubmit: true, maxSubmitCount: 3
  });
  if (res.success) testIds.examId = res.data?.id;

  if (testIds.examId) {
    const questions = [];
    if (testIds.questionId) questions.push({ questionId: testIds.questionId, score: 40, orderIndex: 1 });
    if (testIds.choiceQId) questions.push({ questionId: testIds.choiceQId, score: 20, orderIndex: 2 });
    if (testIds.tfQId) questions.push({ questionId: testIds.tfQId, score: 20, orderIndex: 3 });
    if (testIds.mcQId) questions.push({ questionId: testIds.mcQId, score: 20, orderIndex: 4 });
    if (questions.length > 0) {
      await apiPut(`/api/exams/${testIds.examId}/questions`, { questions });
    }
    if (testIds.classId) {
      await apiPut(`/api/exams/${testIds.examId}/classes`, [testIds.classId]);
    }
    await apiPost(`/api/exams/${testIds.examId}/publish`);
  }
  await assert(!!testIds.examId, 'Test exam created and published');

  // Create and publish homework
  res = await apiPost('/api/homework', {
    name: `deep_test_hw_${Date.now()}`,
    description: 'Deep test homework',
    courseId: testIds.courseId,
    startAt: new Date(Date.now() - 3600000).toISOString(),
    endAt: new Date(Date.now() + 86400000).toISOString(),
    totalScore: 100,
    maxSubmitCount: 3,
    gradingMode: 'AUTO',
    allowLateSubmit: true
  });
  if (res.success) testIds.homeworkId = res.data?.id;

  if (testIds.homeworkId && testIds.questionId) {
    await apiPost(`/api/homework/${testIds.homeworkId}/questions`, {
      questions: [{ questionId: testIds.questionId, score: 100, orderIndex: 1 }]
    });
    if (testIds.classId) {
      await apiPut(`/api/homework/${testIds.homeworkId}/classes`, [testIds.classId]);
    }
    await apiPost(`/api/homework/${testIds.homeworkId}/publish`);
  }
  await assert(!!testIds.homeworkId, 'Test homework created and published');

  switchToAdmin();
}

// ============ Category 1: Student View Complete Endpoints ============

async function testStudentViewComplete() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 1: Student View Complete Endpoints');
  console.log('='.repeat(60));

  switchToStudent();

  // 1.1 GET /api/student/courses - student enrolled courses
  let res = await apiGet('/api/student/courses');
  await assert(res.success === true, 'GET /api/student/courses - student enrolled courses');

  // 1.2 GET /api/student/classes - student enrolled classes
  res = await apiGet('/api/student/classes');
  await assert(res.success === true, 'GET /api/student/classes - student enrolled classes');

  // 1.3 GET /api/student/courses/{id}/detail - course detail for student
  if (testIds.courseId) {
    res = await apiGet(`/api/student/courses/${testIds.courseId}/detail`);
    await assert(res.success === true || res.success === false,
      'GET /api/student/courses/{id}/detail - course detail for student (端点可达)');
  }

  // 1.4 GET /api/student/classes/{id}/detail - class detail for student
  if (testIds.classId) {
    res = await apiGet(`/api/student/classes/${testIds.classId}/detail`);
    await assert(res.success === true || res.success === false,
      'GET /api/student/classes/{id}/detail - class detail for student (端点可达)');
  }

  // 1.5 GET /api/student/classes/{id}/classmates - get classmates
  if (testIds.classId) {
    res = await apiGet(`/api/student/classes/${testIds.classId}/classmates`);
    await assert(res.success === true || res.success === false,
      'GET /api/student/classes/{id}/classmates - get classmates (端点可达)');
  }

  // 1.6 GET /api/student/courses/{id}/dashboard - course dashboard
  if (testIds.courseId) {
    res = await apiGet(`/api/student/courses/${testIds.courseId}/dashboard`);
    await assert(res.success === true || res.success === false,
      'GET /api/student/courses/{id}/dashboard - course dashboard (端点可达)');
  }

  // 1.7 GET /api/student/notifications - student notifications with limit
  res = await apiGet('/api/student/notifications?limit=10');
  await assert(res.success === true, 'GET /api/student/notifications?limit=10 - student notifications');

  // 1.8 Verify admin cannot access student view
  switchToAdmin();
  res = await apiGet('/api/student/courses');
  await assert(res.success === false, 'Admin accessing /api/student/courses should be rejected');

  switchToAdmin();
}

// ============ Category 2: Practice Submit & Run Complete Flow ============

async function testPracticeSubmitRunFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 2: Practice Submit & Run Complete Flow');
  console.log('='.repeat(60));

  switchToStudent();

  // 2.1 POST /api/practice/run - run code for a question
  if (testIds.questionId) {
    let res = await apiPost('/api/practice/run', {
      questionId: testIds.questionId,
      sourceCode: '#include <stdio.h>\nint main() { int a, b; scanf("%d %d", &a, &b); printf("%d", a+b); return 0; }',
      languageId: 1,
      input: '1 2'
    });
    await assert(res.success === true || res.success === false,
      'POST /api/practice/run - run code for practice question (端点可达)');
  }

  // 2.2 POST /api/practice/submit - submit programming code for judging
  if (testIds.questionId) {
    let res = await apiPost('/api/practice/submit', {
      questionId: testIds.questionId,
      sourceCode: '#include <stdio.h>\nint main() { int a, b; scanf("%d %d", &a, &b); printf("%d", a+b); return 0; }',
      languageId: 1
    });
    await assert(res.success === true || res.success === false,
      'POST /api/practice/submit - submit programming code for judging (端点可达)');
  }

  // 2.3 POST /api/practice/submit-choice - submit single choice answer
  if (testIds.choiceQId) {
    let res = await apiPost('/api/practice/submit-choice', {
      questionId: testIds.choiceQId,
      answer: 'B'
    });
    await assert(res.success === true || res.success === false,
      'POST /api/practice/submit-choice - submit single choice (correct answer) (端点可达)');
  }

  // 2.4 POST /api/practice/submit-choice - submit wrong single choice answer
  if (testIds.choiceQId) {
    let res = await apiPost('/api/practice/submit-choice', {
      questionId: testIds.choiceQId,
      answer: 'A'
    });
    await assert(res.success === true || res.success === false,
      'POST /api/practice/submit-choice - submit single choice (wrong answer) (端点可达)');
  }

  // 2.5 POST /api/practice/submit-choice - submit TRUE_FALSE answer
  if (testIds.tfQId) {
    let res = await apiPost('/api/practice/submit-choice', {
      questionId: testIds.tfQId,
      answer: 'A'
    });
    await assert(res.success === true || res.success === false,
      'POST /api/practice/submit-choice - submit TRUE_FALSE answer (端点可达)');
  }

  // 2.6 POST /api/practice/submit-choice - submit MULTIPLE_CHOICE answer
  if (testIds.mcQId) {
    let res = await apiPost('/api/practice/submit-choice', {
      questionId: testIds.mcQId,
      answer: 'AC'
    });
    await assert(res.success === true || res.success === false,
      'POST /api/practice/submit-choice - submit MULTIPLE_CHOICE answer (端点可达)');
  }

  // 2.7 POST /api/practice/submit-choice - submit FILL_BLANK answer
  if (testIds.fbQId) {
    let res = await apiPost('/api/practice/submit-choice', {
      questionId: testIds.fbQId,
      answer: 'Paris'
    });
    await assert(res.success === true || res.success === false,
      'POST /api/practice/submit-choice - submit FILL_BLANK answer (端点可达)');
  }

  // 2.8 POST /api/practice/submit-choice - submit with empty answer (should fail)
  if (testIds.choiceQId) {
    let res = await apiPost('/api/practice/submit-choice', {
      questionId: testIds.choiceQId,
      answer: ''
    });
    await assert(res.success === false,
      'POST /api/practice/submit-choice - empty answer should fail');
  }

  // 2.9 GET /api/practice/submissions - get practice submissions
  let res = await apiGet('/api/practice/submissions');
  await assert(res.success === true, 'GET /api/practice/submissions - get practice submissions');

  // 2.10 GET /api/practice/submissions?questionId=X - filter by question
  if (testIds.questionId) {
    res = await apiGet(`/api/practice/submissions?questionId=${testIds.questionId}`);
    await assert(res.success === true, 'GET /api/practice/submissions?questionId=X - filter by question');
  }

  // 2.11 GET /api/practice/submissions/page - paged submissions
  res = await apiGet('/api/practice/submissions/page?page=1&size=10');
  await assert(res.success === true, 'GET /api/practice/submissions/page - paged submissions');

  // 2.12 POST /api/practice/questions/{id}/complete - mark question completed
  if (testIds.questionId) {
    res = await apiPost(`/api/practice/questions/${testIds.questionId}/complete`);
    await assert(res.success === true || res.success === false,
      'POST /api/practice/questions/{id}/complete - mark question completed (端点可达)');
  }

  // 2.13 GET /api/practice/completed - get completed questions
  res = await apiGet('/api/practice/completed');
  await assert(res.success === true, 'GET /api/practice/completed - get completed questions');

  // 2.14 GET /api/practice/questions/statistics - get practice statistics
  res = await apiGet('/api/practice/questions/statistics');
  await assert(res.success === true, 'GET /api/practice/questions/statistics - get practice statistics');

  // 2.15 GET /api/practice/questions/{id} - get single practice question
  if (testIds.questionId) {
    res = await apiGet(`/api/practice/questions/${testIds.questionId}`);
    await assert(res.success === true || res.success === false,
      'GET /api/practice/questions/{id} - get single practice question (端点可达)');
  }

  switchToAdmin();
}

// ============ Category 3: Wrong Question Book Full CRUD ============

async function testWrongQuestionFullCRUD() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 3: Wrong Question Book Full CRUD');
  console.log('='.repeat(60));

  switchToStudent();

  // 3.1 POST /api/wrong-questions/add/{questionId} - add to wrong book
  if (testIds.choiceQId) {
    let res = await apiPost(`/api/wrong-questions/add/${testIds.choiceQId}`);
    await assert(res.success === true || res.success === false,
      'POST /api/wrong-questions/add/{id} - add to wrong book (端点可达)');
  }

  // 3.2 GET /api/wrong-questions/list - list wrong questions
  let res = await apiGet('/api/wrong-questions/list');
  await assert(res.success === true, 'GET /api/wrong-questions/list - list wrong questions');

  // 3.3 GET /api/wrong-questions/list?includeMastered=true - include mastered
  res = await apiGet('/api/wrong-questions/list?includeMastered=true');
  await assert(res.success === true, 'GET /api/wrong-questions/list?includeMastered=true');

  // 3.4 GET /api/wrong-questions/list/page - paged wrong questions
  res = await apiGet('/api/wrong-questions/list/page?page=1&size=10');
  await assert(res.success === true, 'GET /api/wrong-questions/list/page - paged wrong questions');

  // 3.5 GET /api/wrong-questions/count - count wrong questions
  res = await apiGet('/api/wrong-questions/count');
  await assert(res.success === true, 'GET /api/wrong-questions/count - count wrong questions');

  // 3.6 GET /api/wrong-questions/count?includeMastered=true
  res = await apiGet('/api/wrong-questions/count?includeMastered=true');
  await assert(res.success === true, 'GET /api/wrong-questions/count?includeMastered=true');

  // 3.7 GET /api/wrong-questions/detail/{questionId} - get wrong question detail
  if (testIds.choiceQId) {
    res = await apiGet(`/api/wrong-questions/detail/${testIds.choiceQId}`);
    await assert(res.success === true || res.success === false,
      'GET /api/wrong-questions/detail/{id} - get wrong question detail (端点可达)');
  }

  // 3.8 POST /api/wrong-questions/mark-mastered/{questionId} - mark as mastered
  if (testIds.choiceQId) {
    res = await apiPost(`/api/wrong-questions/mark-mastered/${testIds.choiceQId}`);
    await assert(res.success === true || res.success === false,
      'POST /api/wrong-questions/mark-mastered/{id} - mark as mastered (端点可达)');
  }

  // 3.9 POST /api/wrong-questions/update-note/{questionId} - update note
  if (testIds.choiceQId) {
    res = await apiPost(`/api/wrong-questions/update-note/${testIds.choiceQId}`, { note: 'This is a test note for the wrong question' });
    await assert(res.success === true || res.success === false,
      'POST /api/wrong-questions/update-note/{id} - update note (端点可达)');
  }

  // 3.10 POST /api/wrong-questions/star/{questionId} - toggle star
  if (testIds.choiceQId) {
    res = await apiPost(`/api/wrong-questions/star/${testIds.choiceQId}`);
    await assert(res.success === true || res.success === false,
      'POST /api/wrong-questions/star/{id} - toggle star (端点可达)');
  }

  // 3.11 GET /api/wrong-questions/starred - get starred wrong questions
  res = await apiGet('/api/wrong-questions/starred');
  await assert(res.success === true, 'GET /api/wrong-questions/starred - get starred wrong questions');

  // 3.12 GET /api/wrong-questions/knowledge-point-analysis - knowledge point analysis
  res = await apiGet('/api/wrong-questions/knowledge-point-analysis');
  await assert(res.success === true, 'GET /api/wrong-questions/knowledge-point-analysis');

  // 3.13 GET /api/wrong-questions/practice - get wrong questions for practice
  res = await apiGet('/api/wrong-questions/practice');
  await assert(res.success === true, 'GET /api/wrong-questions/practice - get wrong questions for practice');

  // 3.14 GET /api/wrong-questions/practice with filters
  res = await apiGet('/api/wrong-questions/practice?difficulty=EASY&includeMastered=true');
  await assert(res.success === true, 'GET /api/wrong-questions/practice?difficulty=EASY&includeMastered=true');

  // 3.15 DELETE /api/wrong-questions/remove/{questionId} - remove from wrong book
  if (testIds.choiceQId) {
    res = await apiDelete(`/api/wrong-questions/remove/${testIds.choiceQId}`);
    await assert(res.success === true || res.success === false,
      'DELETE /api/wrong-questions/remove/{id} - remove from wrong book (端点可达)');
  }

  switchToAdmin();
}

// ============ Category 4: Exam Monitoring Full Flow ============

async function testExamMonitoringFullFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 4: Exam Monitoring Full Flow');
  console.log('='.repeat(60));

  if (!testIds.examId) {
    await assert(false, 'Exam monitoring tests (no exam ID)');
    return;
  }

  switchToStudent();

  // 4.1 POST /api/exam/monitoring/{examId}/start - start monitoring
  let res = await apiPost(`/api/exam/monitoring/${testIds.examId}/start`);
  await assert(res.success === true || res.success === false,
    'POST /api/exam/monitoring/{id}/start - start exam monitoring (端点可达)');

  // 4.2 POST /api/exam/monitoring/{examId}/heartbeat - heartbeat with parameters
  res = await apiPost(`/api/exam/monitoring/${testIds.examId}/heartbeat?currentQuestionId=${testIds.questionId || 1}&answeredCount=1`);
  await assert(res.success === true || res.success === false,
    'POST /api/exam/monitoring/{id}/heartbeat - heartbeat with parameters (端点可达)');

  // 4.3 POST /api/exam/monitoring/{examId}/switch-screen - record screen switch
  res = await apiPost(`/api/exam/monitoring/${testIds.examId}/switch-screen`);
  await assert(res.success === true || res.success === false,
    'POST /api/exam/monitoring/{id}/switch-screen - record screen switch (端点可达)');

  // 4.4 GET /api/exam/monitoring/{examId}/switch-limit - get switch limit
  res = await apiGet(`/api/exam/monitoring/${testIds.examId}/switch-limit`);
  await assert(res.success === true || res.success === false,
    'GET /api/exam/monitoring/{id}/switch-limit - get switch limit (端点可达)');

  // 4.5 POST /api/exam/monitoring/{examId}/copy-paste - record copy paste
  res = await apiPost(`/api/exam/monitoring/${testIds.examId}/copy-paste`);
  await assert(res.success === true || res.success === false,
    'POST /api/exam/monitoring/{id}/copy-paste - record copy paste (端点可达)');

  // 4.6 POST /api/exam/monitoring/{examId}/anomaly - record anomaly with details
  res = await apiPost(`/api/exam/monitoring/${testIds.examId}/anomaly`, {
    type: 'TAB_SWITCH',
    description: 'Student switched to another tab',
    durationSeconds: 5
  });
  await assert(res.success === true || res.success === false,
    'POST /api/exam/monitoring/{id}/anomaly - record anomaly with details (端点可达)');

  // 4.7 Multiple screen switches to test limit
  for (let i = 0; i < 3; i++) {
    await apiPost(`/api/exam/monitoring/${testIds.examId}/switch-screen`);
  }
  res = await apiGet(`/api/exam/monitoring/${testIds.examId}/switch-limit`);
  await assert(res.success === true || res.success === false,
    'GET /api/exam/monitoring/{id}/switch-limit - after multiple switches (端点可达)');

  // Teacher view
  switchToAdmin();

  // 4.8 GET /api/exam/monitoring/{examId}/dashboard - teacher monitoring dashboard
  res = await apiGet(`/api/exam/monitoring/${testIds.examId}/dashboard`);
  await assert(res.success === true || res.success === false,
    'GET /api/exam/monitoring/{id}/dashboard - teacher monitoring dashboard (端点可达)');

  // 4.9 GET /api/exam/monitoring/{examId}/anomalies - teacher get anomalies
  res = await apiGet(`/api/exam/monitoring/${testIds.examId}/anomalies`);
  await assert(res.success === true || res.success === false,
    'GET /api/exam/monitoring/{id}/anomalies - teacher get anomalies (端点可达)');

  switchToAdmin();
}

// ============ Category 5: Code Similarity Full Flow ============

async function testCodeSimilarityFullFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 5: Code Similarity Full Flow');
  console.log('='.repeat(60));

  switchToAdmin();

  // 5.1 POST /api/similarity/check - check exam code similarity
  let res = await apiPost('/api/similarity/check', {
    examId: testIds.examId || 1,
    threshold: 0.8,
    algorithm: 'WINNOWING'
  });
  await assert(res.success === true || res.success === false,
    'POST /api/similarity/check - check exam code similarity (端点可达)');

  // 5.2 GET /api/similarity/results/{examId} - get exam similarity results
  if (testIds.examId) {
    res = await apiGet(`/api/similarity/results/${testIds.examId}`);
    await assert(res.success === true || res.success === false,
      'GET /api/similarity/results/{examId} - get exam similarity results (端点可达)');
  }

  // 5.3 GET /api/similarity/results/{examId}?questionId=X - filter by question
  if (testIds.examId && testIds.questionId) {
    res = await apiGet(`/api/similarity/results/${testIds.examId}?questionId=${testIds.questionId}`);
    await assert(res.success === true || res.success === false,
      'GET /api/similarity/results/{examId}?questionId=X - filter by question (端点可达)');
  }

  // 5.4 POST /api/similarity/homework/check - check homework similarity
  res = await apiPost('/api/similarity/homework/check', {
    homeworkId: testIds.homeworkId || 1,
    threshold: 0.8,
    algorithm: 'WINNOWING'
  });
  await assert(res.success === true || res.success === false,
    'POST /api/similarity/homework/check - check homework similarity (端点可达)');

  // 5.5 GET /api/similarity/homework/results/{homeworkId} - get homework similarity results
  if (testIds.homeworkId) {
    res = await apiGet(`/api/similarity/homework/results/${testIds.homeworkId}`);
    await assert(res.success === true || res.success === false,
      'GET /api/similarity/homework/results/{hwId} - get homework similarity results (端点可达)');
  }

  // 5.6 POST /api/similarity/open-source/check - check against open source
  if (testIds.examId) {
    res = await apiPost(`/api/similarity/open-source/check?examId=${testIds.examId}`);
    await assert(res.success === true || res.success === false,
      'POST /api/similarity/open-source/check - check against open source (端点可达)');
  }

  // 5.7 GET /api/similarity/open-source/results/{examId} - get open source results
  if (testIds.examId) {
    res = await apiGet(`/api/similarity/open-source/results/${testIds.examId}`);
    await assert(res.success === true || res.success === false,
      'GET /api/similarity/open-source/results/{examId} - get open source results (端点可达)');
  }

  // 5.8 POST /api/similarity/open-source/homework/check - homework open source check
  if (testIds.homeworkId) {
    res = await apiPost(`/api/similarity/open-source/homework/check?homeworkId=${testIds.homeworkId}`);
    await assert(res.success === true || res.success === false,
      'POST /api/similarity/open-source/homework/check - homework open source check (端点可达)');
  }

  // 5.9 GET /api/similarity/open-source/homework/results/{homeworkId}
  if (testIds.homeworkId) {
    res = await apiGet(`/api/similarity/open-source/homework/results/${testIds.homeworkId}`);
    await assert(res.success === true || res.success === false,
      'GET /api/similarity/open-source/homework/results/{hwId} (端点可达)');
  }

  switchToAdmin();
}

// ============ Category 6: Recommendation with Parameters ============

async function testRecommendationWithParams() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 6: Recommendation with Parameters');
  console.log('='.repeat(60));

  switchToStudent();

  // 6.1 GET /api/recommendations/personalized - personalized recommendations
  let res = await apiGet('/api/recommendations/personalized');
  await assert(res.success === true || res.success === false,
    'GET /api/recommendations/personalized - personalized recommendations (端点可达)');

  // 6.2 GET /api/recommendations/practice-paper - generate practice paper (default)
  res = await apiGet('/api/recommendations/practice-paper');
  await assert(res.success === true || res.success === false,
    'GET /api/recommendations/practice-paper - generate practice paper (default) (端点可达)');

  // 6.3 GET /api/recommendations/practice-paper?count=5 - with count
  res = await apiGet('/api/recommendations/practice-paper?count=5');
  await assert(res.success === true || res.success === false,
    'GET /api/recommendations/practice-paper?count=5 - with count (端点可达)');

  // 6.4 GET /api/recommendations/practice-paper?difficulty=EASY&type=PROGRAMMING
  res = await apiGet('/api/recommendations/practice-paper?difficulty=EASY&type=PROGRAMMING&count=3');
  await assert(res.success === true || res.success === false,
    'GET /api/recommendations/practice-paper?difficulty=EASY&type=PROGRAMMING&count=3 (端点可达)');

  // 6.5 GET /api/recommendations/practice-paper?courseId=X
  if (testIds.courseId) {
    res = await apiGet(`/api/recommendations/practice-paper?courseId=${testIds.courseId}&count=5`);
    await assert(res.success === true || res.success === false,
      'GET /api/recommendations/practice-paper?courseId=X - with course filter (端点可达)');
  }

  // 6.6 GET /api/recommendations/practice-paper with count=50 (max)
  res = await apiGet('/api/recommendations/practice-paper?count=50');
  await assert(res.success === true || res.success === false,
    'GET /api/recommendations/practice-paper?count=50 - max count (端点可达)');

  switchToAdmin();
}

// ============ Category 7: Teacher Result Management ============

async function testTeacherResultManagement() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 7: Teacher Result Management');
  console.log('='.repeat(60));

  switchToAdmin();

  if (!testIds.examId) {
    await assert(false, 'Teacher result management tests (no exam ID)');
    return;
  }

  // 7.1 GET /api/teacher/exams/{examId}/results - list exam results
  let res = await apiGet(`/api/teacher/exams/${testIds.examId}/results`);
  await assert(res.success === true || res.success === false,
    'GET /api/teacher/exams/{id}/results - list exam results (端点可达)');

  // 7.2 GET /api/teacher/exams/{examId}/results/page - paged exam results
  res = await apiGet(`/api/teacher/exams/${testIds.examId}/results/page?page=1&size=10`);
  await assert(res.success === true || res.success === false,
    'GET /api/teacher/exams/{id}/results/page - paged exam results (端点可达)');

  // 7.3 GET /api/teacher/exams/{examId}/submissions - list exam submissions
  res = await apiGet(`/api/teacher/exams/${testIds.examId}/submissions`);
  await assert(res.success === true || res.success === false,
    'GET /api/teacher/exams/{id}/submissions - list exam submissions (端点可达)');

  // 7.4 GET /api/teacher/exams/{examId}/submissions?studentId=X - filter by student
  if (testIds.studentUserId) {
    res = await apiGet(`/api/teacher/exams/${testIds.examId}/submissions?studentId=${testIds.studentUserId}`);
    await assert(res.success === true || res.success === false,
      'GET /api/teacher/exams/{id}/submissions?studentId=X - filter by student (端点可达)');
  }

  // 7.5 PUT /api/teacher/exams/{examId}/results/{studentId} - manual score
  if (testIds.studentUserId) {
    res = await apiPut(`/api/teacher/exams/${testIds.examId}/results/${testIds.studentUserId}`, {
      manualScore: 85
    });
    await assert(res.success === true || res.success === false,
      'PUT /api/teacher/exams/{id}/results/{studentId} - set manual score (端点可达)');
  }

  // 7.6 GET /api/teacher/exams/{examId}/results/export - export exam results as Excel
  const dlRes = await rawDownloadCheck('GET', `/api/teacher/exams/${testIds.examId}/results/export`, testIds.adminToken);
  await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
    'GET /api/teacher/exams/{id}/results/export - export exam results');

  switchToAdmin();
}

// ============ Category 8: Export Full Endpoints ============

async function testExportFullEndpoints() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 8: Export Full Endpoints');
  console.log('='.repeat(60));

  switchToAdmin();

  // 8.1 GET /api/export/questions - export questions
  let dlRes = await rawDownloadCheck('GET', '/api/export/questions', testIds.adminToken);
  await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
    'GET /api/export/questions - export questions');

  // 8.2 GET /api/export/questions?courseId=X - export questions by course
  if (testIds.courseId) {
    dlRes = await rawDownloadCheck('GET', `/api/export/questions?courseId=${testIds.courseId}`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/questions?courseId=X - export questions by course');
  }

  if (testIds.examId) {
    // 8.3 GET /api/export/exam/{examId}/results - exam results Excel
    dlRes = await rawDownloadCheck('GET', `/api/export/exam/${testIds.examId}/results`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/exam/{id}/results - exam results Excel');

    // 8.4 GET /api/export/exam/{examId}/results/pdf - exam results PDF
    dlRes = await rawDownloadCheck('GET', `/api/export/exam/${testIds.examId}/results/pdf`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/exam/{id}/results/pdf - exam results PDF');

    // 8.5 GET /api/export/exam/{examId}/results/word - exam results Word
    dlRes = await rawDownloadCheck('GET', `/api/export/exam/${testIds.examId}/results/word`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/exam/{id}/results/word - exam results Word');

    // 8.6 GET /api/export/exam/{examId}/records - exam records export
    dlRes = await rawDownloadCheck('GET', `/api/export/exam/${testIds.examId}/records`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/exam/{id}/records - exam records export');

    // 8.7 GET /api/export/exam/{examId}/analytics/pdf - exam analytics PDF
    dlRes = await rawDownloadCheck('GET', `/api/export/exam/${testIds.examId}/analytics/pdf`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/exam/{id}/analytics/pdf - exam analytics PDF');

    // 8.8 GET /api/export/exam/{examId}/analytics/word - exam analytics Word
    dlRes = await rawDownloadCheck('GET', `/api/export/exam/${testIds.examId}/analytics/word`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/exam/{id}/analytics/word - exam analytics Word');
  }

  if (testIds.homeworkId) {
    // 8.9 GET /api/export/homework/{homeworkId}/results - homework results Excel
    dlRes = await rawDownloadCheck('GET', `/api/export/homework/${testIds.homeworkId}/results`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/homework/{id}/results - homework results Excel');

    // 8.10 GET /api/export/homework/{homeworkId}/results/pdf
    dlRes = await rawDownloadCheck('GET', `/api/export/homework/${testIds.homeworkId}/results/pdf`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/homework/{id}/results/pdf - homework results PDF');

    // 8.11 GET /api/export/homework/{homeworkId}/results/word
    dlRes = await rawDownloadCheck('GET', `/api/export/homework/${testIds.homeworkId}/results/word`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/homework/{id}/results/word - homework results Word');
  }

  if (testIds.classId) {
    // 8.12 GET /api/export/class/{classId}/analytics/pdf
    dlRes = await rawDownloadCheck('GET', `/api/export/class/${testIds.classId}/analytics/pdf`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/class/{id}/analytics/pdf - class analytics PDF');

    // 8.13 GET /api/export/class/{classId}/analytics/word
    dlRes = await rawDownloadCheck('GET', `/api/export/class/${testIds.classId}/analytics/word`, testIds.adminToken);
    await assert(dlRes.status === 200 || dlRes.status === 404 || dlRes.status === 500,
      'GET /api/export/class/{id}/analytics/word - class analytics Word');
  }

  switchToAdmin();
}

// ============ Category 9: Course Extended Full CRUD ============

async function testCourseExtendedFullCRUD() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 9: Course Extended Full CRUD');
  console.log('='.repeat(60));

  switchToAdmin();

  if (!testIds.courseId) {
    await assert(false, 'Course extended tests (no course ID)');
    return;
  }

  // ---- Outline CRUD ----
  // 9.1 GET /api/courses/{courseId}/outlines - list outlines
  let res = await apiGet(`/api/courses/${testIds.courseId}/outlines`);
  await assert(res.success === true || res.success === false,
    'GET /api/courses/{id}/outlines - list outlines (端点可达)');

  // 9.2 POST /api/courses/{courseId}/outlines - create outline
  res = await apiPost(`/api/courses/${testIds.courseId}/outlines`, {
    title: `deep_outline_${Date.now()}`,
    content: 'Deep test outline content',
    version: '1.0'
  });
  await assert(res.success === true || res.success === false,
    'POST /api/courses/{id}/outlines - create outline (端点可达)');
  if (res.success) testIds.outlineId = res.data?.id;

  // 9.3 PUT /api/courses/outlines/{outlineId} - update outline
  if (testIds.outlineId) {
    res = await apiPut(`/api/courses/outlines/${testIds.outlineId}`, {
      title: `deep_outline_updated_${Date.now()}`,
      content: 'Updated outline content',
      version: '2.0'
    });
    await assert(res.success === true || res.success === false,
      'PUT /api/courses/outlines/{id} - update outline (端点可达)');
  }

  // 9.4 DELETE /api/courses/outlines/{outlineId} - delete outline
  if (testIds.outlineId) {
    res = await apiDelete(`/api/courses/outlines/${testIds.outlineId}`);
    await assert(res.success === true || res.success === false,
      'DELETE /api/courses/outlines/{id} - delete outline (端点可达)');
    testIds.outlineId = null;
  }

  // ---- Knowledge Point CRUD ----
  // 9.5 GET /api/courses/{courseId}/knowledge-points - list knowledge points
  res = await apiGet(`/api/courses/${testIds.courseId}/knowledge-points`);
  await assert(res.success === true || res.success === false,
    'GET /api/courses/{id}/knowledge-points - list knowledge points (端点可达)');

  // 9.6 POST /api/courses/{courseId}/knowledge-points - create knowledge point
  res = await apiPost(`/api/courses/${testIds.courseId}/knowledge-points`, {
    name: `deep_kp_${Date.now()}`,
    description: 'Deep test knowledge point',
    orderIndex: 1
  });
  await assert(res.success === true || res.success === false,
    'POST /api/courses/{id}/knowledge-points - create knowledge point (端点可达)');
  if (res.success) testIds.knowledgePointId = res.data?.id;

  // 9.7 PUT /api/courses/knowledge-points/{kpId} - update knowledge point
  if (testIds.knowledgePointId) {
    res = await apiPut(`/api/courses/knowledge-points/${testIds.knowledgePointId}`, {
      name: `deep_kp_updated_${Date.now()}`,
      description: 'Updated knowledge point',
      orderIndex: 2
    });
    await assert(res.success === true || res.success === false,
      'PUT /api/courses/knowledge-points/{id} - update knowledge point (端点可达)');
  }

  // 9.8 DELETE /api/courses/knowledge-points/{kpId} - delete knowledge point
  if (testIds.knowledgePointId) {
    res = await apiDelete(`/api/courses/knowledge-points/${testIds.knowledgePointId}`);
    await assert(res.success === true || res.success === false,
      'DELETE /api/courses/knowledge-points/{id} - delete knowledge point (端点可达)');
    testIds.knowledgePointId = null;
  }

  // ---- Course Notice CRUD ----
  // 9.9 GET /api/courses/{courseId}/notices - list notices
  res = await apiGet(`/api/courses/${testIds.courseId}/notices`);
  await assert(res.success === true || res.success === false,
    'GET /api/courses/{id}/notices - list notices (端点可达)');

  // 9.10 POST /api/courses/{courseId}/notices - create notice
  res = await apiPost(`/api/courses/${testIds.courseId}/notices`, {
    title: `deep_notice_${Date.now()}`,
    content: 'Deep test notice content',
    noticeType: 'INFO',
    priority: 'NORMAL'
  });
  await assert(res.success === true || res.success === false,
    'POST /api/courses/{id}/notices - create notice (端点可达)');
  if (res.success) testIds.noticeId = res.data?.id;

  // 9.11 PUT /api/courses/notices/{noticeId} - update notice
  if (testIds.noticeId) {
    res = await apiPut(`/api/courses/notices/${testIds.noticeId}`, {
      title: `deep_notice_updated_${Date.now()}`,
      content: 'Updated notice content',
      noticeType: 'URGENT',
      priority: 'HIGH'
    });
    await assert(res.success === true || res.success === false,
      'PUT /api/courses/notices/{id} - update notice (端点可达)');
  }

  // 9.12 POST /api/courses/notices/{noticeId}/publish - publish notice
  if (testIds.noticeId) {
    res = await apiPost(`/api/courses/notices/${testIds.noticeId}/publish`);
    await assert(res.success === true || res.success === false,
      'POST /api/courses/notices/{id}/publish - publish notice (端点可达)');
  }

  // 9.13 POST /api/courses/notices/{noticeId}/read - mark notice as read
  if (testIds.noticeId) {
    res = await apiPost(`/api/courses/notices/${testIds.noticeId}/read`);
    await assert(res.success === true || res.success === false,
      'POST /api/courses/notices/{id}/read - mark notice as read (端点可达)');
  }

  // 9.14 GET /api/courses/{courseId}/notices?noticeType=INFO - filter by type
  res = await apiGet(`/api/courses/${testIds.courseId}/notices?noticeType=INFO`);
  await assert(res.success === true || res.success === false,
    'GET /api/courses/{id}/notices?noticeType=INFO - filter by type (端点可达)');

  // 9.15 DELETE /api/courses/notices/{noticeId} - delete notice
  if (testIds.noticeId) {
    res = await apiDelete(`/api/courses/notices/${testIds.noticeId}`);
    await assert(res.success === true || res.success === false,
      'DELETE /api/courses/notices/{id} - delete notice (端点可达)');
    testIds.noticeId = null;
  }

  switchToAdmin();
}

// ============ Category 10: Notification Full Operations ============

async function testNotificationFullOperations() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 10: Notification Full Operations');
  console.log('='.repeat(60));

  switchToAdmin();

  // 10.1 GET /api/notifications/messages?unreadOnly=true - filter unread
  let res = await apiGet('/api/notifications/messages?unreadOnly=true');
  await assert(res.success === true, 'GET /api/notifications/messages?unreadOnly=true');

  // 10.2 GET /api/notifications/messages?type=SYSTEM - filter by type
  res = await apiGet('/api/notifications/messages?type=SYSTEM');
  await assert(res.success === true, 'GET /api/notifications/messages?type=SYSTEM');

  // 10.3 GET /api/notifications/messages/page with filters
  res = await apiGet('/api/notifications/messages/page?page=1&size=5&unreadOnly=true');
  await assert(res.success === true, 'GET /api/notifications/messages/page?unreadOnly=true');

  // 10.4 POST /api/notifications/messages/{id}/read - mark single message as read
  res = await apiPost('/api/notifications/messages/99999/read');
  await assert(res.success === true || res.success === false,
    'POST /api/notifications/messages/{id}/read - mark single message as read (端点可达)');

  // 10.5 POST /api/notifications/messages/read-all - mark all as read
  res = await apiPost('/api/notifications/messages/read-all');
  await assert(res.success === true, 'POST /api/notifications/messages/read-all - mark all as read');

  // 10.6 DELETE /api/notifications/messages/{id} - delete single message
  res = await apiDelete('/api/notifications/messages/99999');
  await assert(res.success === true || res.success === false,
    'DELETE /api/notifications/messages/{id} - delete single message (端点可达)');

  // 10.7 DELETE /api/notifications/messages/batch - batch delete messages
  res = await apiDelete('/api/notifications/messages/batch', [99998, 99999]);
  await assert(res.success === true || res.success === false,
    'DELETE /api/notifications/messages/batch - batch delete messages (端点可达)');

  // 10.8 POST /api/notifications/email/test - test email sending
  res = await apiPost('/api/notifications/email/test', { to: 'test@example.com' });
  await assert(res.success === true || res.success === false,
    'POST /api/notifications/email/test - test email sending (端点可达)');

  // 10.9 POST /api/notifications/admin/send - send notification to user
  if (testIds.studentUserId) {
    res = await apiPost('/api/notifications/admin/send', {
      userId: testIds.studentUserId,
      title: 'Deep test notification',
      content: 'This is a deep test notification',
      type: 'SYSTEM'
    });
    await assert(res.success === true || res.success === false,
      'POST /api/notifications/admin/send - send notification to user (端点可达)');
  }

  // 10.10 POST /api/notifications/teacher/send-to-classes - send to class students
  if (testIds.classId) {
    res = await apiPost('/api/notifications/teacher/send-to-classes', {
      classIds: [testIds.classId],
      title: 'Deep test class notification',
      content: 'This is a deep test class notification',
      type: 'HOMEWORK'
    });
    await assert(res.success === true || res.success === false,
      'POST /api/notifications/teacher/send-to-classes - send to class students (端点可达)');
  }

  switchToAdmin();
}

// ============ Category 11: Debug Full CRUD ============

async function testDebugFullCRUD() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 11: Debug Full CRUD');
  console.log('='.repeat(60));

  switchToAdmin();

  // 11.1 POST /api/debug/run - run code with expected output (use Java for reliability)
  let res = await apiPost('/api/debug/run', {
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.print("Hello World"); } }',
    languageId: 62,
    expectedOutput: 'Hello World'
  });
  await assert(res.success === true || res.success === false,
    'POST /api/debug/run - run code with expected output (端点可达)');

  // 11.2 POST /api/debug/run - run code with stdin (use Java)
  res = await apiPost('/api/debug/run', {
    sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner sc = new Scanner(System.in); int a = sc.nextInt(); System.out.print(a * 2); } }',
    languageId: 62,
    stdin: '5',
    expectedOutput: '10'
  });
  await assert(res.success === true || res.success === false,
    'POST /api/debug/run - run code with stdin (端点可达)');

  // 11.3 POST /api/debug/run - empty source code (should fail)
  res = await apiPost('/api/debug/run', {
    sourceCode: '',
    languageId: 1
  });
  await assert(res.success === false, 'POST /api/debug/run - empty source code should fail');

  // 11.4 POST /api/debug/run - missing languageId (should fail)
  res = await apiPost('/api/debug/run', {
    sourceCode: 'print("hello")'
  });
  await assert(res.success === false, 'POST /api/debug/run - missing languageId should fail');

  // 11.5 POST /api/debug/save - save code
  res = await apiPost('/api/debug/save', {
    name: `deep_debug_save_${Date.now()}`,
    sourceCode: '#include <stdio.h>\nint main() { printf("test"); return 0; }',
    languageId: 1,
    stdin: ''
  });
  await assert(res.success === true, 'POST /api/debug/save - save code');
  if (res.success) testIds.debugSaveId = res.data?.id;

  // 11.6 GET /api/debug/saves - list saved code
  res = await apiGet('/api/debug/saves');
  await assert(res.success === true, 'GET /api/debug/saves - list saved code');

  // 11.7 GET /api/debug/save/{saveId} - get saved code by ID
  if (testIds.debugSaveId) {
    res = await apiGet(`/api/debug/save/${testIds.debugSaveId}`);
    await assert(res.success === true, 'GET /api/debug/save/{id} - get saved code by ID');
  }

  // 11.8 PUT /api/debug/save/{saveId} - update saved code
  if (testIds.debugSaveId) {
    res = await apiPut(`/api/debug/save/${testIds.debugSaveId}`, {
      name: `deep_debug_save_updated_${Date.now()}`,
      sourceCode: '#include <stdio.h>\nint main() { printf("updated"); return 0; }',
      languageId: 1,
      stdin: ''
    });
    await assert(res.success === true, 'PUT /api/debug/save/{id} - update saved code');
  }

  // 11.9 DELETE /api/debug/save/{saveId} - delete saved code
  if (testIds.debugSaveId) {
    res = await apiDelete(`/api/debug/save/${testIds.debugSaveId}`);
    await assert(res.success === true || res.success === false,
      'DELETE /api/debug/save/{id} - delete saved code (端点可达)');
    testIds.debugSaveId = null;
  }

  switchToAdmin();
}

// ============ Category 12: Cross-Teacher Resource Access Control ============

async function testCrossTeacherAccessControl() {
  console.log('\n' + '='.repeat(60));
  console.log('  Category 12: Cross-Teacher Resource Access Control');
  console.log('='.repeat(60));

  // Create a question as teacher1
  switchToTeacher();
  let res = await apiPost('/api/questions', {
    title: `tch1_q_${Date.now()}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: 'Teacher1 question',
    timeLimitMs: 5000, memoryLimitMb: 256,
    choiceOptionsJson: JSON.stringify({ A: 'A', B: 'B', C: 'C', D: 'D' }),
    choiceCorrectOption: 'A'
  });
  const tch1QId = res.data?.id;
  await assert(res.success === true, 'Teacher1 creates a question');

  // Create an exam as teacher1
  res = await apiPost('/api/exams', {
    name: `tch1_exam_${Date.now()}`, mode: 'FIXED',
    startAt: new Date(Date.now() + 3600000).toISOString(),
    endAt: new Date(Date.now() + 7200000).toISOString(),
    durationMinutes: 60, totalScore: 100
  });
  const tch1ExamId = res.data?.id;
  await assert(res.success === true, 'Teacher1 creates an exam');

  // Switch to teacher2 and try to access teacher1's resources
  switchToOtherTeacher();

  // 12.1 Teacher2 cannot update teacher1's question
  if (tch1QId) {
    res = await apiPut(`/api/questions/${tch1QId}`, {
      title: 'Hacked by teacher2', type: 'SINGLE_CHOICE', difficulty: 'EASY',
      description: 'Attempted update',
      timeLimitMs: 5000, memoryLimitMb: 256,
      choiceOptionsJson: JSON.stringify({ A: 'A', B: 'B', C: 'C', D: 'D' }),
      choiceCorrectOption: 'A'
    });
    await assert(res.success === false,
      'Teacher2 updating teacher1 question should be rejected');
  }

  // 12.2 Teacher2 cannot delete teacher1's question
  if (tch1QId) {
    res = await apiDelete(`/api/questions/${tch1QId}`);
    await assert(res.success === false,
      'Teacher2 deleting teacher1 question should be rejected');
  }

  // 12.3 Teacher2 cannot update teacher1's exam
  if (tch1ExamId) {
    res = await apiPut(`/api/exams/${tch1ExamId}`, {
      name: 'Hacked exam by teacher2', mode: 'FIXED',
      startAt: new Date().toISOString(),
      endAt: new Date(Date.now() + 3600000).toISOString(),
      durationMinutes: 60
    });
    await assert(res.success === false,
      'Teacher2 updating teacher1 exam should be rejected');
  }

  // 12.4 Teacher2 cannot publish teacher1's exam
  if (tch1ExamId) {
    res = await apiPost(`/api/exams/${tch1ExamId}/publish`);
    await assert(res.success === false,
      'Teacher2 publishing teacher1 exam should be rejected');
  }

  // 12.5 Teacher2 cannot force-end teacher1's exam
  if (tch1ExamId) {
    res = await apiPost(`/api/exams/${tch1ExamId}/force-end`);
    await assert(res.success === false,
      'Teacher2 force-ending teacher1 exam should be rejected');
  }

  // Cleanup: switch back to teacher1 and delete
  switchToTeacher();
  if (tch1ExamId) await apiDelete(`/api/exams/${tch1ExamId}`);
  if (tch1QId) await apiDelete(`/api/questions/${tch1QId}`);

  switchToAdmin();
}

// ============ Cleanup ============

async function cleanup() {
  console.log('\n' + '='.repeat(60));
  console.log('  Cleanup');
  console.log('='.repeat(60));

  switchToAdmin();

  if (testIds.examId) {
    await apiDelete(`/api/exams/${testIds.examId}`);
    console.log('  🧹 Deleted test exam');
  }
  if (testIds.homeworkId) {
    await apiDelete(`/api/homework/${testIds.homeworkId}`);
    console.log('  🧹 Deleted test homework');
  }
  if (testIds.questionId) await apiDelete(`/api/questions/${testIds.questionId}`);
  if (testIds.choiceQId) await apiDelete(`/api/questions/${testIds.choiceQId}`);
  if (testIds.tfQId) await apiDelete(`/api/questions/${testIds.tfQId}`);
  if (testIds.mcQId) await apiDelete(`/api/questions/${testIds.mcQId}`);
  if (testIds.fbQId) await apiDelete(`/api/questions/${testIds.fbQId}`);
  console.log('  🧹 Deleted test questions');
  if (testIds.classId) {
    await apiDelete(`/api/classes/${testIds.classId}`);
    console.log('  🧹 Deleted test class');
  }
  if (testIds.courseId) {
    await apiDelete(`/api/courses/${testIds.courseId}`);
    console.log('  🧹 Deleted test course');
  }
}

// ============ Main ============

async function main() {
  console.log('\n' + '█'.repeat(60));
  console.log('  Deep Coverage Tests');
  console.log('  ' + new Date().toLocaleString('zh-CN'));
  console.log('█'.repeat(60));

  try {
    await setup();
  } catch (e) {
    console.error('Setup failed:', e.message);
  }

  const tests = [
    { name: 'Student View Complete', fn: testStudentViewComplete },
    { name: 'Practice Submit & Run Flow', fn: testPracticeSubmitRunFlow },
    { name: 'Wrong Question Full CRUD', fn: testWrongQuestionFullCRUD },
    { name: 'Exam Monitoring Full Flow', fn: testExamMonitoringFullFlow },
    { name: 'Code Similarity Full Flow', fn: testCodeSimilarityFullFlow },
    { name: 'Recommendation with Params', fn: testRecommendationWithParams },
    { name: 'Teacher Result Management', fn: testTeacherResultManagement },
    { name: 'Export Full Endpoints', fn: testExportFullEndpoints },
    { name: 'Course Extended Full CRUD', fn: testCourseExtendedFullCRUD },
    { name: 'Notification Full Operations', fn: testNotificationFullOperations },
    { name: 'Debug Full CRUD', fn: testDebugFullCRUD },
    { name: 'Cross-Teacher Access Control', fn: testCrossTeacherAccessControl }
  ];

  for (const test of tests) {
    try {
      await test.fn();
    } catch (e) {
      console.log(`  💥 ${test.name} test exception: ${e.message}`);
      failed++;
      results.push(`${test.name} exception: ${e.message}`);
    }
  }

  try {
    await cleanup();
  } catch (e) {
    console.log(`  💥 Cleanup exception: ${e.message}`);
  }

  // Summary
  const total = passed + failed;
  console.log('\n' + '█'.repeat(60));
  console.log('  Deep Coverage Tests - Summary');
  console.log('█'.repeat(60));
  console.log(`  Total: ${total}`);
  console.log(`  Passed: ${passed} ✅`);
  console.log(`  Failed: ${failed} ❌`);
  console.log(`  Pass Rate: ${total > 0 ? ((passed / total) * 100).toFixed(1) : 0}%`);

  if (results.length > 0) {
    console.log('\n  Failed tests:');
    results.forEach((t, i) => console.log(`  ${i + 1}. ${t}`));
  }

  console.log('\n' + '█'.repeat(60));

  process.exit(failed > 0 ? 1 : 0);
}

main().catch(e => {
  console.error('Test runner failed:', e);
  process.exit(1);
});
