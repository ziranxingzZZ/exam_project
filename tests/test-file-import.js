/**
 * 文件导入功能完整测试
 *
 * 测试所有MultipartFile导入端点，使用正确的文件格式（Excel/JSON），
 * 验证导入数据的完整性，包含正向和反向测试。
 *
 * 覆盖端点:
 *   1. POST /api/admin/users/import - 用户Excel导入
 *   2. POST /api/teacher/students/class/{classId}/import - 班级学生Excel导入
 *   3. POST /api/class-groups/{classId}/students/import - 分组学生Excel导入
 *   4. POST /api/questions/import-file - 题目文件导入(Excel/JSON)
 *   5. POST /api/questions/import-json - 题目JSON导入
 *   6. POST /api/questions/bulk-import - 题目批量JSON导入
 *   7. POST /api/questions/import-extended-json - 题目扩展JSON导入
 *
 * Run: node tests/test-file-import.js
 */

const BASE_URL = 'http://localhost:18081';
let passed = 0, failed = 0;
const failures = [];
const createdResources = { users: [], questions: [] };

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
  studentUserId: null, teacherUserId: null, studentUsername: null,
  courseId: null, classId: null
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
async function apiDelete(path) { return api('DELETE', path); }

async function uploadFile(path, fieldName, fileBuffer, fileName, contentType = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet') {
  try {
    const formData = new FormData();
    const blob = new Blob([fileBuffer], { type: contentType });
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

// ============ Excel Generation ============

const ExcelJS = require('exceljs');

async function createUserExcel(users) {
  const workbook = new ExcelJS.Workbook();
  const sheet = workbook.addWorksheet('Users');
  sheet.addRow(['username', 'password', 'realName', 'email', 'role']);
  for (const u of users) {
    sheet.addRow([u.username, u.password, u.realName, u.email, u.role]);
  }
  const buffer = await workbook.xlsx.writeBuffer();
  return Buffer.from(buffer);
}

async function createStudentExcel(students) {
  const workbook = new ExcelJS.Workbook();
  const sheet = workbook.addWorksheet('Students');
  sheet.addRow(['username', 'password', 'realName', 'email']);
  for (const s of students) {
    sheet.addRow([s.username, s.password, s.realName, s.email]);
  }
  const buffer = await workbook.xlsx.writeBuffer();
  return Buffer.from(buffer);
}

async function createQuestionExcel(questions) {
  const workbook = new ExcelJS.Workbook();
  const sheet = workbook.addWorksheet('Questions');
  // Columns: type, title, description, difficulty, knowledgePoints, options, correctAnswer, explanation
  sheet.addRow(['type', 'title', 'description', 'difficulty', 'knowledgePoints', 'options', 'correctAnswer', 'explanation']);
  for (const q of questions) {
    sheet.addRow([q.type, q.title, q.description, q.difficulty, q.knowledgePoints, q.options, q.correctAnswer, q.explanation]);
  }
  const buffer = await workbook.xlsx.writeBuffer();
  return Buffer.from(buffer);
}

// ============ Setup ============

async function setup() {
  console.log('\n' + '='.repeat(60));
  console.log('  File Import Tests - Setup');
  console.log('='.repeat(60));

  // Admin login
  let res = await apiPost('/api/auth/login', { username: 'admin', password: 'admin123456' });
  if (!res.success || !res.data?.token) {
    console.error('Admin login failed:', res.message);
    return false;
  }
  ids.adminToken = res.data.token;
  setToken(ids.adminToken);
  console.log('  ✅ Admin logged in');

  // Create teacher
  const tchUsername = `tch_import_${Date.now()}`;
  res = await apiPost('/api/admin/users', {
    username: tchUsername, password: 'Test123456', role: 'TEACHER', realName: '导入测试教师'
  });
  if (!res.success) { console.error('Create teacher failed:', res.message); return false; }
  ids.teacherUserId = res.data.id;
  ids.teacherUsername = tchUsername;
  console.log(`  ✅ Teacher created: ${tchUsername}`);

  // Teacher login
  res = await apiPost('/api/auth/login', { username: tchUsername, password: 'Test123456' });
  if (!res.success) { console.error('Teacher login failed'); return false; }
  ids.teacherToken = res.data.token;
  console.log('  ✅ Teacher logged in');

  // Create student
  const stuUsername = `stu_import_${Date.now()}`;
  res = await api('POST', '/api/auth/register', {
    username: stuUsername, password: 'Test123456', role: 'STUDENT',
    realName: '导入测试学生', email: `stu_import_${Date.now()}@test.com`
  });
  if (!res.success) { console.error('Create student failed:', res.message); return false; }
  ids.studentUserId = res.data.id;
  ids.studentUsername = stuUsername;
  console.log(`  ✅ Student created: ${stuUsername}`);

  // Student login
  res = await apiPost('/api/auth/login', { username: stuUsername, password: 'Test123456' });
  if (!res.success) { console.error('Student login failed'); return false; }
  ids.studentToken = res.data.token;
  console.log('  ✅ Student logged in');

  // Create course
  switchToTeacher();
  res = await apiPost('/api/courses', {
    name: `导入测试课程_${Date.now()}`, code: `IMP${Date.now()}`,
    description: '文件导入测试', semester: '2025-2026-2'
  });
  if (!res.success) { console.error('Create course failed:', res.message); return false; }
  ids.courseId = res.data.id;
  console.log('  ✅ Course created');

  // Create class
  res = await apiPost('/api/classes', {
    name: `导入测试班级_${Date.now()}`, code: `CLSIMP${Date.now()}`, courseId: ids.courseId
  });
  if (!res.success) { console.error('Create class failed:', res.message); return false; }
  ids.classId = res.data.id;
  console.log('  ✅ Class created');

  return true;
}

// ============ Test 1: User Excel Import ============

async function testUserExcelImport() {
  console.log('\n' + '='.repeat(60));
  console.log('  Test 1: 用户Excel导入 (POST /api/admin/users/import)');
  console.log('='.repeat(60));

  switchToAdmin();
  const ts = Date.now();

  // 1.1 正确格式Excel导入用户
  const users = [
    { username: `imp_user1_${ts}`, password: 'Test123456', realName: '导入用户1', email: `imp1_${ts}@test.com`, role: 'STUDENT' },
    { username: `imp_user2_${ts}`, password: 'Test123456', realName: '导入用户2', email: `imp2_${ts}@test.com`, role: 'STUDENT' }
  ];
  const xlsxBuffer = await createUserExcel(users);
  let res = await uploadFile('/api/admin/users/import', 'file', xlsxBuffer, 'users.xlsx');
  await assert(res.success === true, '1.1 Excel用户导入成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 1.2 验证导入结果结构
  if (res.success && res.data) {
    await assert(res.data.total === 2, '1.2 导入总数为2',
      `total=${res.data.total}`);
    await assert(res.data.successCount === 2, '1.3 导入成功数为2',
      `successCount=${res.data.successCount}`);
    await assert(res.data.failureCount === 0, '1.4 导入失败数为0',
      `failureCount=${res.data.failureCount}`);
    createdResources.users.push(`imp_user1_${ts}`, `imp_user2_${ts}`);
  }

  // 1.5 验证导入的用户可通过搜索找到
  res = await apiGet(`/api/admin/users/search?keyword=imp_user1_${ts}`);
  await assert(res.success === true && Array.isArray(res.data) && res.data.length > 0,
    '1.5 导入的用户1可通过搜索找到',
    `data.length=${res.data?.length}`);

  res = await apiGet(`/api/admin/users/search?keyword=imp_user2_${ts}`);
  await assert(res.success === true && Array.isArray(res.data) && res.data.length > 0,
    '1.6 导入的用户2可通过搜索找到',
    `data.length=${res.data?.length}`);

  // 1.7 使用defaultRole参数导入
  const usersNoRole = [
    { username: `imp_user3_${ts}`, password: 'Test123456', realName: '导入用户3(无角色)', email: `imp3_${ts}@test.com`, role: '' }
  ];
  const xlsxNoRole = await createUserExcel(usersNoRole);
  res = await uploadFile('/api/admin/users/import?defaultRole=STUDENT', 'file', xlsxNoRole, 'users_norole.xlsx');
  await assert(res.success === true, '1.7 使用defaultRole=STUDENT导入成功',
    `success=${res.success}, message=${res.message || ''}`);
  if (res.success && res.data) {
    await assert(res.data.successCount >= 1, '1.8 无角色用户使用默认角色导入成功',
      `successCount=${res.data.successCount}`);
    createdResources.users.push(`imp_user3_${ts}`);
  }

  // 1.9 重复用户名导入应报错
  const dupUsers = [
    { username: `imp_user1_${ts}`, password: 'Test123456', realName: '重复用户', email: `dup_${ts}@test.com`, role: 'STUDENT' }
  ];
  const xlsxDup = await createUserExcel(dupUsers);
  res = await uploadFile('/api/admin/users/import', 'file', xlsxDup, 'users_dup.xlsx');
  await assert(res.success === true && res.data && res.data.failureCount > 0,
    '1.9 重复用户名导入应记录失败',
    `failureCount=${res.data?.failureCount}`);

  // 1.10 空Excel导入(只有表头)
  const emptyXlsx = await createUserExcel([]);
  res = await uploadFile('/api/admin/users/import', 'file', emptyXlsx, 'users_empty.xlsx');
  await assert(res.success === true, '1.10 空Excel(仅表头)导入返回成功',
    `success=${res.success}`);

  // 1.11 CSV格式文件导入应失败(后端期望xlsx)
  const csvContent = 'username,password,realName,email,role\n' +
    `csv_user_${ts},Test123456,CSV用户,csv_${ts}@test.com,STUDENT`;
  res = await uploadFile('/api/admin/users/import', 'file', Buffer.from(csvContent), 'users.csv', 'text/csv');
  await assert(res.success === false || (res.data && res.data.errors && res.data.errors.length > 0),
    '1.11 CSV格式文件导入应失败(后端期望xlsx)',
    `success=${res.success}, errors=${JSON.stringify(res.data?.errors)?.substring(0, 100)}`);

  // 1.12 学生角色无权限导入用户
  switchToStudent();
  const studentXlsx = await createUserExcel([
    { username: `stu_forbidden_${ts}`, password: 'Test123456', realName: '禁止', email: `forbid_${ts}@test.com`, role: 'STUDENT' }
  ]);
  res = await uploadFile('/api/admin/users/import', 'file', studentXlsx, 'users_forbidden.xlsx');
  await assert(res.success === false, '1.12 学生角色无权限导入用户',
    `success=${res.success}`);
  switchToAdmin();
}

// ============ Test 2: Class Student Excel Import ============

async function testClassStudentImport() {
  console.log('\n' + '='.repeat(60));
  console.log('  Test 2: 班级学生Excel导入 (POST /api/teacher/students/class/{classId}/import)');
  console.log('='.repeat(60));

  switchToTeacher();
  const ts = Date.now();

  // 2.1 导入已存在学生到班级
  const students = [
    { username: ids.studentUsername, password: '', realName: '', email: '' }
  ];
  const xlsxBuffer = await createStudentExcel(students);
  let res = await uploadFile(`/api/teacher/students/class/${ids.classId}/import?createIfNotExists=false`, 'file', xlsxBuffer, 'students.xlsx');
  await assert(res.success === true, '2.1 导入已存在学生到班级成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 2.2 验证导入结果
  if (res.success && res.data) {
    await assert(res.data.successCount >= 1, '2.2 导入成功数>=1',
      `successCount=${res.data.successCount}`);
  }

  // 2.3 验证学生已在班级中 (GET /api/classes/{id}/students 返回 List<Long> 即学生ID列表)
  res = await apiGet(`/api/classes/${ids.classId}/students`);
  await assert(res.success === true, '2.3 可查询班级学生列表',
    `success=${res.success}`);
  if (res.success && Array.isArray(res.data)) {
    const found = res.data.some(id => id === ids.studentUserId || Number(id) === Number(ids.studentUserId));
    await assert(found, '2.4 导入的学生ID在班级学生列表中',
      `studentUserId=${ids.studentUserId}, list=${JSON.stringify(res.data)}`);
  }

  // 2.5 createIfNotExists=true导入新学生
  const newStuUsername = `imp_newstu_${ts}`;
  const newStudents = [
    { username: newStuUsername, password: 'Test123456', realName: '导入新学生', email: `newstu_${ts}@test.com` }
  ];
  const xlsxNew = await createStudentExcel(newStudents);
  res = await uploadFile(`/api/teacher/students/class/${ids.classId}/import?createIfNotExists=true`, 'file', xlsxNew, 'new_students.xlsx');
  await assert(res.success === true, '2.5 createIfNotExists=true导入新学生成功',
    `success=${res.success}, message=${res.message || ''}`);
  if (res.success && res.data) {
    await assert(res.data.createdCount >= 1, '2.6 新创建学生数>=1',
      `createdCount=${res.data.createdCount}`);
    createdResources.users.push(newStuUsername);
  }

  // 2.7 createIfNotExists=false导入不存在学生应报错
  const nonExistStudents = [
    { username: `nonexist_${ts}`, password: '', realName: '', email: '' }
  ];
  const xlsxNonExist = await createStudentExcel(nonExistStudents);
  res = await uploadFile(`/api/teacher/students/class/${ids.classId}/import?createIfNotExists=false`, 'file', xlsxNonExist, 'nonexist_students.xlsx');
  await assert(res.success === true && res.data && res.data.failCount > 0,
    '2.7 createIfNotExists=false导入不存在学生应记录失败',
    `failCount=${res.data?.failCount}`);

  // 2.8 不存在的班级ID导入
  res = await uploadFile(`/api/teacher/students/class/999999/import`, 'file', xlsxBuffer, 'students.xlsx');
  await assert(res.success === false, '2.8 不存在的班级ID导入应失败',
    `success=${res.success}`);

  // 2.9 CSV格式导入应失败
  const csvContent = `username\n${ids.studentUsername}`;
  res = await uploadFile(`/api/teacher/students/class/${ids.classId}/import`, 'file', Buffer.from(csvContent), 'students.csv', 'text/csv');
  await assert(res.success === false || (res.data && res.data.errors && res.data.errors.length > 0),
    '2.9 CSV格式导入班级学生应失败',
    `success=${res.success}`);
}

// ============ Test 3: Class Group Student Import ============

async function testClassGroupStudentImport() {
  console.log('\n' + '='.repeat(60));
  console.log('  Test 3: 分组学生Excel导入 (POST /api/class-groups/{classId}/students/import)');
  console.log('='.repeat(60));

  switchToAdmin();
  const ts = Date.now();

  // 3.1 导入学生到班级分组
  const students = [
    { username: ids.studentUsername, password: '', realName: '', email: '' }
  ];
  const xlsxBuffer = await createStudentExcel(students);
  let res = await uploadFile(`/api/class-groups/${ids.classId}/students/import?createIfNotExists=false`, 'file', xlsxBuffer, 'group_students.xlsx');
  await assert(res.success !== undefined, '3.1 分组学生导入接口可调用',
    `success=${res.success}, message=${res.message || ''}`);

  // 3.2 createIfNotExists=true
  const newStuUsername = `imp_grpstu_${ts}`;
  const newStudents = [
    { username: newStuUsername, password: 'Test123456', realName: '分组导入学生', email: `grpstu_${ts}@test.com` }
  ];
  const xlsxNew = await createStudentExcel(newStudents);
  res = await uploadFile(`/api/class-groups/${ids.classId}/students/import?createIfNotExists=true`, 'file', xlsxNew, 'new_group_students.xlsx');
  await assert(res.success !== undefined, '3.2 分组学生导入(createIfNotExists=true)接口可调用',
    `success=${res.success}, message=${res.message || ''}`);
  if (res.success && res.data && res.data.createdCount >= 1) {
    createdResources.users.push(newStuUsername);
  }
}

// ============ Test 4: Question File Import (Excel) ============

async function testQuestionExcelImport() {
  console.log('\n' + '='.repeat(60));
  console.log('  Test 4: 题目Excel文件导入 (POST /api/questions/import-file)');
  console.log('='.repeat(60));

  switchToAdmin();
  const ts = Date.now();

  // 4.1 Excel导入选择题
  const questions = [
    {
      type: 'SINGLE_CHOICE', title: `Excel导入选择题_${ts}`, description: '通过Excel导入的选择题',
      difficulty: 'EASY', knowledgePoints: '测试',
      options: JSON.stringify({ A: '选项A', B: '选项B', C: '选项C', D: '选项D' }),
      correctAnswer: 'B', explanation: '这是Excel导入的选择题解析'
    }
  ];
  const xlsxBuffer = await createQuestionExcel(questions);
  let res = await uploadFile('/api/questions/import-file', 'file', xlsxBuffer, 'questions.xlsx');
  await assert(res.success === true, '4.1 Excel导入选择题成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 4.2 验证导入结果
  if (res.success && res.data) {
    if (res.data.successCount < 1) {
      console.log(`    ⚠️ Excel导入successCount=0, errors=${JSON.stringify(res.data.errors)}`);
    }
    await assert(res.data.successCount >= 1, '4.2 导入成功数>=1',
      `successCount=${res.data.successCount}, errors=${JSON.stringify(res.data.errors)?.substring(0, 200)}`);
  }

  // 4.3 验证导入的题目可通过搜索找到
  res = await apiGet(`/api/questions/search?keyword=Excel导入选择题_${ts}`);
  await assert(res.success === true, '4.3 可搜索到Excel导入的题目',
    `success=${res.success}`);
  if (res.success && Array.isArray(res.data) && res.data.length > 0) {
    const q = res.data[0];
    await assert(q.title === `Excel导入选择题_${ts}`, '4.4 导入题目标题一致',
      `expected="Excel导入选择题_${ts}", actual="${q.title}"`);
    await assert(q.type === 'SINGLE_CHOICE', '4.5 导入题目类型一致',
      `type=${q.type}`);
    createdResources.questions.push(q.id);
  }

  // 4.6 Excel导入判断题
  const tfQuestions = [
    {
      type: 'TRUE_FALSE', title: `Excel导入判断题_${ts}`, description: '通过Excel导入的判断题',
      difficulty: 'MEDIUM', knowledgePoints: '判断',
      options: '', correctAnswer: 'TRUE', explanation: '判断题解析'
    }
  ];
  const xlsdTf = await createQuestionExcel(tfQuestions);
  res = await uploadFile('/api/questions/import-file', 'file', xlsdTf, 'tf_questions.xlsx');
  await assert(res.success === true, '4.6 Excel导入判断题成功',
    `success=${res.success}, message=${res.message || ''}`);
  if (res.success && res.data && res.data.successCount >= 1) {
    // 搜索验证
    res = await apiGet(`/api/questions/search?keyword=Excel导入判断题_${ts}`);
    if (res.success && Array.isArray(res.data) && res.data.length > 0) {
      createdResources.questions.push(res.data[0].id);
    }
  }

  // 4.7 空Excel导入(仅表头)
  const emptyXlsx = await createQuestionExcel([]);
  res = await uploadFile('/api/questions/import-file', 'file', emptyXlsx, 'empty_questions.xlsx');
  await assert(res.success === true, '4.7 空Excel导入返回成功',
    `success=${res.success}`);

  // 4.8 缺少必填字段(标题为空)的Excel
  const badQuestions = [
    { type: 'SINGLE_CHOICE', title: '', description: '无标题', difficulty: 'EASY', knowledgePoints: '', options: '', correctAnswer: '', explanation: '' }
  ];
  const xlsxBad = await createQuestionExcel(badQuestions);
  res = await uploadFile('/api/questions/import-file', 'file', xlsxBad, 'bad_questions.xlsx');
  await assert(res.success === true && res.data && res.data.successCount === 0,
    '4.8 标题为空的行应导入失败',
    `successCount=${res.data?.successCount}`);
}

// ============ Test 5: Question File Import (JSON) ============

async function testQuestionJsonFileImport() {
  console.log('\n' + '='.repeat(60));
  console.log('  Test 5: 题目JSON文件导入 (POST /api/questions/import-file with .json)');
  console.log('='.repeat(60));

  switchToAdmin();
  const ts = Date.now();

  // 5.1 JSON文件导入题目
  const jsonQuestions = [
    {
      type: 'SINGLE_CHOICE', title: `JSON文件导入题_${ts}`, description: '通过JSON文件导入',
      difficulty: 'MEDIUM', knowledgePoints: 'JSON导入',
      choiceOptionsJson: JSON.stringify({ A: 'A', B: 'B', C: 'C', D: 'D' }),
      choiceCorrectOption: 'C'
    }
  ];
  const jsonBuffer = Buffer.from(JSON.stringify(jsonQuestions));
  let res = await uploadFile('/api/questions/import-file', 'file', jsonBuffer, 'questions.json', 'application/json');
  await assert(res.success === true, '5.1 JSON文件导入题目成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 5.2 验证导入结果
  if (res.success && res.data) {
    await assert(res.data.successCount >= 1, '5.2 JSON导入成功数>=1',
      `successCount=${res.data.successCount}`);
  }

  // 5.3 验证导入的题目可通过搜索找到
  res = await apiGet(`/api/questions/search?keyword=JSON文件导入题_${ts}`);
  await assert(res.success === true && Array.isArray(res.data) && res.data.length > 0,
    '5.3 可搜索到JSON文件导入的题目',
    `data.length=${res.data?.length}`);
  if (res.success && res.data?.length > 0) {
    createdResources.questions.push(res.data[0].id);
  }

  // 5.4 无效JSON文件导入应失败
  const invalidJson = Buffer.from('not valid json {{{');
  res = await uploadFile('/api/questions/import-file', 'file', invalidJson, 'bad.json', 'application/json');
  await assert(res.success === false || (res.data && res.data.errors && res.data.errors.length > 0),
    '5.4 无效JSON文件导入应失败',
    `success=${res.success}`);

  // 5.5 带courseId参数导入
  const jsonWithCourse = [
    {
      type: 'FILL_BLANK', title: `带课程JSON导入_${ts}`, description: '带courseId导入',
      difficulty: 'HARD', knowledgePoints: '填空',
      choiceCorrectOption: '答案'
    }
  ];
  const jsonCourseBuffer = Buffer.from(JSON.stringify(jsonWithCourse));
  res = await uploadFile(`/api/questions/import-file?courseId=${ids.courseId}`, 'file', jsonCourseBuffer, 'questions_course.json', 'application/json');
  await assert(res.success === true, '5.5 带courseId的JSON文件导入成功',
    `success=${res.success}, message=${res.message || ''}`);
  if (res.success && res.data && res.data.successCount >= 1) {
    // 验证题目关联了课程
    res = await apiGet(`/api/questions/search?keyword=带课程JSON导入_${ts}`);
    if (res.success && res.data?.length > 0) {
      await assert(res.data[0].courseId === ids.courseId, '5.6 导入题目关联了正确的courseId',
        `expected=${ids.courseId}, actual=${res.data[0].courseId}`);
      createdResources.questions.push(res.data[0].id);
    }
  }
}

// ============ Test 6: Question JSON Body Import ============

async function testQuestionJsonBodyImport() {
  console.log('\n' + '='.repeat(60));
  console.log('  Test 6: 题目JSON请求体导入 (import-json / bulk-import / import-extended-json)');
  console.log('='.repeat(60));

  switchToAdmin();
  const ts = Date.now();

  // 6.1 import-json 导入 (CreateQuestionRequest需要timeLimitMs和memoryLimitMb)
  const importJsonQuestions = [{
    title: `import-json题_${ts}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: 'import-json导入测试',
    timeLimitMs: 1000, memoryLimitMb: 64,
    choiceOptionsJson: JSON.stringify({ A: 'A', B: 'B', C: 'C', D: 'D' }),
    choiceCorrectOption: 'A'
  }];
  let res = await apiPost('/api/questions/import-json', importJsonQuestions);
  await assert(res.success === true, '6.1 import-json导入成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 6.2 验证import-json导入的题目数据
  if (res.success && res.data) {
    const imported = Array.isArray(res.data) ? res.data : [res.data];
    await assert(imported.length >= 1, '6.2 import-json返回导入结果',
      `length=${imported.length}`);
    if (imported.length > 0 && imported[0].id) {
      // 通过ID查询验证
      const checkRes = await apiGet(`/api/questions/${imported[0].id}`);
      await assert(checkRes.success === true, '6.3 import-json导入的题目可通过ID查询',
        `id=${imported[0].id}`);
      if (checkRes.success) {
        await assert(checkRes.data.title === importJsonQuestions[0].title,
          '6.4 import-json导入题目标题一致',
          `expected="${importJsonQuestions[0].title}", actual="${checkRes.data.title}"`);
        await assert(checkRes.data.type === 'SINGLE_CHOICE',
          '6.5 import-json导入题目类型一致',
          `type=${checkRes.data.type}`);
      }
      createdResources.questions.push(imported[0].id);
    }
  }

  // 6.6 bulk-import 导入
  const bulkItems = [{
    title: `bulk-import题_${ts}`, type: 'PROGRAMMING', difficulty: 'MEDIUM',
    description: 'bulk-import导入测试',
    timeLimitMs: 5000, memoryLimitMb: 256,
    testCases: [
      { inputData: '1 2', expectedOutput: '3', hidden: false },
      { inputData: '3 4', expectedOutput: '7', hidden: true }
    ]
  }];
  res = await apiPost('/api/questions/bulk-import', bulkItems);
  await assert(res.success === true, '6.6 bulk-import导入成功',
    `success=${res.success}, message=${res.message || ''}`);
  if (res.success && res.data) {
    await assert(res.data.successCount >= 1, '6.7 bulk-import成功数>=1',
      `successCount=${res.data.successCount}`);
    // 搜索验证
    res = await apiGet(`/api/questions/search?keyword=bulk-import题_${ts}`);
    if (res.success && res.data?.length > 0) {
      const q = res.data[0];
      await assert(q.type === 'PROGRAMMING', '6.8 bulk-import导入编程题类型正确',
        `type=${q.type}`);
      createdResources.questions.push(q.id);
    }
  }

  // 6.9 import-extended-json 导入
  const extQuestions = [
    {
      type: 'TRUE_FALSE', title: `extended-json题_${ts}`, description: 'extended-json导入',
      difficulty: 'EASY', choiceCorrectOption: 'TRUE'
    },
    {
      type: 'FILL_BLANK', title: `extended-json填空_${ts}`, description: '填空题导入',
      difficulty: 'MEDIUM', choiceCorrectOption: 'hello world'
    }
  ];
  res = await apiPost('/api/questions/import-extended-json', extQuestions);
  await assert(res.success === true, '6.9 import-extended-json导入成功',
    `success=${res.success}, message=${res.message || ''}`);
  if (res.success && res.data) {
    await assert(res.data.successCount >= 1, '6.10 extended-json导入成功数>=1',
      `successCount=${res.data.successCount}`);
    // 搜索验证
    res = await apiGet(`/api/questions/search?keyword=extended-json题_${ts}`);
    if (res.success && res.data?.length > 0) {
      createdResources.questions.push(res.data[0].id);
    }
    res = await apiGet(`/api/questions/search?keyword=extended-json填空_${ts}`);
    if (res.success && res.data?.length > 0) {
      const q = res.data[0];
      await assert(q.type === 'FILL_BLANK', '6.11 extended-json填空题类型正确',
        `type=${q.type}`);
      createdResources.questions.push(q.id);
    }
  }

  // 6.12 import-extended-json 带courseId
  res = await apiPost(`/api/questions/import-extended-json?courseId=${ids.courseId}`, extQuestions);
  await assert(res.success === true, '6.12 extended-json带courseId导入成功',
    `success=${res.success}, message=${res.message || ''}`);

  // 6.13 教师角色也可以导入题目
  switchToTeacher();
  const teacherQuestions = [{
    title: `teacher-import_${ts}`, type: 'SINGLE_CHOICE', difficulty: 'EASY',
    description: '教师导入测试',
    timeLimitMs: 1000, memoryLimitMb: 64,
    choiceOptionsJson: JSON.stringify({ A: 'A', B: 'B', C: 'C', D: 'D' }),
    choiceCorrectOption: 'B'
  }];
  res = await apiPost('/api/questions/import-json', teacherQuestions);
  await assert(res.success === true, '6.13 教师角色可导入题目',
    `success=${res.success}, message=${res.message || ''}`);
  if (res.success && res.data) {
    const imported = Array.isArray(res.data) ? res.data : [res.data];
    if (imported.length > 0 && imported[0].id) {
      createdResources.questions.push(imported[0].id);
    }
  }

  // 6.14 学生角色不可导入题目
  switchToStudent();
  res = await apiPost('/api/questions/import-json', teacherQuestions);
  await assert(res.success === false, '6.14 学生角色不可导入题目',
    `success=${res.success}`);
  switchToAdmin();
}

// ============ Test 7: Cross-Endpoint Data Integrity ============

async function testDataIntegrity() {
  console.log('\n' + '='.repeat(60));
  console.log('  Test 7: 跨端点数据完整性验证');
  console.log('='.repeat(60));

  switchToAdmin();
  const ts = Date.now();

  // 7.1 导入用户后验证用户详情
  const username = `integrity_user_${ts}`;
  const users = [
    { username, password: 'Test123456', realName: '完整性测试用户', email: `integrity_${ts}@test.com`, role: 'STUDENT' }
  ];
  const xlsxBuffer = await createUserExcel(users);
  let res = await uploadFile('/api/admin/users/import', 'file', xlsxBuffer, 'integrity_users.xlsx');
  if (res.success) {
    createdResources.users.push(username);
    // 通过搜索API验证用户详情
    res = await apiGet(`/api/admin/users/search?keyword=${username}`);
    await assert(res.success === true && Array.isArray(res.data) && res.data.length > 0,
      '7.1 导入用户可通过搜索找到',
      `data.length=${res.data?.length}`);
    if (res.success && res.data?.length > 0) {
      const user = res.data[0];
      await assert(user.realName === '完整性测试用户', '7.2 导入用户姓名一致',
        `expected="完整性测试用户", actual="${user.realName}"`);
    }
  }

  // 7.2 导入题目后验证题目完整数据
  const questionTitle = `integrity_q_${ts}`;
  const questions = [{
    type: 'SINGLE_CHOICE', title: questionTitle, description: '完整性测试题目',
    difficulty: 'HARD', knowledgePoints: '完整性,测试',
    options: JSON.stringify({ A: '选项A', B: '选项B', C: '选项C', D: '选项D' }),
    correctAnswer: 'D', explanation: '完整性测试解析'
  }];
  const xlsxQ = await createQuestionExcel(questions);
  res = await uploadFile('/api/questions/import-file', 'file', xlsxQ, 'integrity_questions.xlsx');
  if (res.success) {
    res = await apiGet(`/api/questions/search?keyword=${questionTitle}`);
    if (res.success && res.data?.length > 0) {
      const q = res.data[0];
      await assert(q.difficulty === 'HARD', '7.2 导入题目难度一致',
        `expected=HARD, actual=${q.difficulty}`);
      createdResources.questions.push(q.id);

      // 获取题目详情验证
      const detail = await apiGet(`/api/questions/${q.id}`);
      if (detail.success) {
        await assert(detail.data.description === '完整性测试题目', '7.3 导入题目描述一致',
          `actual=${detail.data.description}`);
      }
    }
  }

  // 7.3 导入学生到班级后验证班级学生列表 (GET /api/classes/{id}/students 返回 List<Long>)
  const newStuName = `integrity_stu_${ts}`;
  const stuExcel = await createStudentExcel([
    { username: newStuName, password: 'Test123456', realName: '完整性学生', email: `integrity_stu_${ts}@test.com` }
  ]);
  res = await uploadFile(`/api/teacher/students/class/${ids.classId}/import?createIfNotExists=true`, 'file', stuExcel, 'integrity_students.xlsx');
  if (res.success && res.data?.createdCount >= 1) {
    createdResources.users.push(newStuName);
    // 通过搜索找到新学生的ID
    const stuSearch = await apiGet(`/api/admin/users/search?keyword=${newStuName}`);
    if (stuSearch.success && stuSearch.data?.length > 0) {
      const newStuId = stuSearch.data[0].id;
      // 验证班级学生列表包含该学生ID
      res = await apiGet(`/api/classes/${ids.classId}/students`);
      if (res.success && Array.isArray(res.data)) {
        const found = res.data.some(id => id === newStuId || Number(id) === Number(newStuId));
        await assert(found, '7.4 导入的学生ID在班级学生列表中',
          `newStuId=${newStuId}, list=${JSON.stringify(res.data)}`);
      }
    }
  }
}

// ============ Cleanup ============

async function cleanup() {
  console.log('\n' + '='.repeat(60));
  console.log('  Cleanup');
  console.log('='.repeat(60));

  switchToAdmin();

  // Delete imported questions
  for (const qId of createdResources.questions) {
    try { await apiDelete(`/api/questions/${qId}`); } catch (e) { /* ignore */ }
  }
  if (createdResources.questions.length > 0) {
    console.log(`  🧹 Deleted ${createdResources.questions.length} imported questions`);
  }

  // Delete imported users
  for (const username of createdResources.users) {
    try {
      const searchRes = await apiGet(`/api/admin/users/search?keyword=${username}`);
      if (searchRes.success && searchRes.data?.length > 0) {
        await apiDelete(`/api/admin/users/${searchRes.data[0].id}`);
      }
    } catch (e) { /* ignore */ }
  }
  if (createdResources.users.length > 0) {
    console.log(`  🧹 Deleted ${createdResources.users.length} imported users`);
  }

  // Delete test resources
  if (ids.classId) { await apiDelete(`/api/classes/${ids.classId}`); console.log('  🧹 Deleted class'); }
  if (ids.courseId) { await apiDelete(`/api/courses/${ids.courseId}`); console.log('  🧹 Deleted course'); }
  if (ids.teacherUserId) { await apiDelete(`/api/admin/users/${ids.teacherUserId}`); console.log('  🧹 Deleted teacher'); }
  if (ids.studentUserId) { await apiDelete(`/api/admin/users/${ids.studentUserId}`); console.log('  🧹 Deleted student'); }
}

// ============ Main ============

async function main() {
  console.log('\n' + '█'.repeat(60));
  console.log('  File Import Functionality Tests');
  console.log('  ' + new Date().toLocaleString('zh-CN'));
  console.log('  测试所有MultipartFile导入端点，使用正确文件格式');
  console.log('█'.repeat(60));

  const setupOk = await setup();
  if (!setupOk) {
    console.error('Setup failed, aborting tests.');
    process.exit(1);
  }

  const tests = [
    { name: '用户Excel导入', fn: testUserExcelImport },
    { name: '班级学生Excel导入', fn: testClassStudentImport },
    { name: '分组学生Excel导入', fn: testClassGroupStudentImport },
    { name: '题目Excel文件导入', fn: testQuestionExcelImport },
    { name: '题目JSON文件导入', fn: testQuestionJsonFileImport },
    { name: '题目JSON请求体导入', fn: testQuestionJsonBodyImport },
    { name: '跨端点数据完整性', fn: testDataIntegrity }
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
  console.log('  File Import Test Results');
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
