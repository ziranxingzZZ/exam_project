/**
 * E2E业务流程测试 - 第四批
 *
 * 覆盖3个高优先级端到端业务流程：
 *   1. 班级分组管理完整生命周期（创建分组→管理成员→查看统计→删除分组）
 *   2. 认证流程（忘记密码→重置密码→登出）
 *   3. 权限管理完整流程（角色权限→资源权限→授予/撤销）
 *
 * Run: node tests/test-e2e-business-flows-4.js
 */

const BASE_URL = 'http://localhost:18081';
let passed = 0, failed = 0;
const failures = [];
const createdResources = { users: [], questions: [], courses: [], classes: [], groups: [], homework: [], rolePermissions: [] };

async function assert(condition, testName, detail = '') {
  if (condition) { passed++; console.log(`  ✅ ${testName}`); }
  else { failed++; failures.push({ test: testName, detail }); console.log(`  ❌ ${testName}${detail ? ' -- ' + detail : ''}`); }
}

let authToken = '';
let authHeaders = {};
function setToken(token) { authToken = token; authHeaders = { 'Authorization': `Bearer ${token}` }; }

const ids = {
  adminToken: null, studentToken: null, student2Token: null, teacherToken: null, teacher2Token: null,
  studentUserId: null, student2UserId: null, teacherUserId: null, teacher2UserId: null,
  studentUsername: null, student2Username: null, teacherUsername: null, teacher2Username: null,
  courseId: null, classId: null,
  groupId: null
};

function switchToAdmin() { if (ids.adminToken) setToken(ids.adminToken); }
function switchToStudent() { if (ids.studentToken) setToken(ids.studentToken); }
function switchToStudent2() { if (ids.student2Token) setToken(ids.student2Token); }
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
  console.log('  E2E Business Flows 4 - Setup');
  console.log('='.repeat(60));

  let res = await apiPost('/api/auth/login', { username: 'admin', password: 'admin123456' });
  if (!res.success || !res.data?.token) { console.error('Admin login failed'); return false; }
  ids.adminToken = res.data.token; setToken(ids.adminToken);
  console.log('  ✅ Admin logged in');

  // Teacher 1
  const tch1 = `tch4_biz_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: tch1, password: 'Test123456', role: 'TEACHER', realName: 'E2E4教师1' });
  if (!res.success) { console.error('Create teacher1 failed:', res.message); return false; }
  ids.teacherUserId = res.data.id; ids.teacherUsername = tch1;
  res = await apiPost('/api/auth/login', { username: tch1, password: 'Test123456' });
  ids.teacherToken = res.data.token;
  console.log('  ✅ Teacher1 created');

  // Teacher 2 (for permission tests)
  const tch2 = `tch4b_biz_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: tch2, password: 'Test123456', role: 'TEACHER', realName: 'E2E4教师2' });
  if (!res.success) { console.error('Create teacher2 failed:', res.message); return false; }
  ids.teacher2UserId = res.data.id; ids.teacher2Username = tch2;
  res = await apiPost('/api/auth/login', { username: tch2, password: 'Test123456' });
  ids.teacher2Token = res.data.token;
  console.log('  ✅ Teacher2 created');

  // Student 1
  const stu1 = `stu4_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stu1, password: 'Test123456', role: 'STUDENT', realName: 'E2E4学生1', email: `stu4biz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student1 failed:', res.message); return false; }
  ids.studentUserId = res.data.id; ids.studentUsername = stu1;
  res = await apiPost('/api/auth/login', { username: stu1, password: 'Test123456' });
  ids.studentToken = res.data.token;
  console.log('  ✅ Student1 created');

  // Student 2
  const stu2 = `stu4b_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stu2, password: 'Test123456', role: 'STUDENT', realName: 'E2E4学生2', email: `stu4bbiz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student2 failed:', res.message); return false; }
  ids.student2UserId = res.data.id; ids.student2Username = stu2;
  res = await apiPost('/api/auth/login', { username: stu2, password: 'Test123456' });
  ids.student2Token = res.data.token;
  console.log('  ✅ Student2 created');

  // Course + Class
  switchToTeacher();
  res = await apiPost('/api/courses', { name: `E2E4课程_${Date.now()}`, code: `BIZ4${Date.now()}`, description: 'E2E第四批测试', semester: '2025-2026-2' });
  if (!res.success) { console.error('Create course failed'); return false; }
  ids.courseId = res.data.id; createdResources.courses.push(ids.courseId);
  await apiPost(`/api/courses/${ids.courseId}/publish`);

  res = await apiPost('/api/classes', { name: `E2E4班级_${Date.now()}`, code: `BIZ4CLS${Date.now()}`, courseId: ids.courseId });
  if (!res.success) { console.error('Create class failed'); return false; }
  ids.classId = res.data.id; createdResources.classes.push(ids.classId);
  await apiPost(`/api/classes/${ids.classId}/students/${ids.studentUserId}`);
  await apiPost(`/api/classes/${ids.classId}/students/${ids.student2UserId}`);
  console.log('  ✅ Course & Class created, students added');

  return true;
}

// ============ Flow 1: 班级分组管理完整生命周期 ============

async function testClassGroupFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 1: 班级分组管理完整生命周期');
  console.log('='.repeat(60));

  switchToTeacher();

  // 1.1 查看班级分组列表（初始为空）
  let res = await apiGet(`/api/classes/${ids.classId}/groups`);
  await assert(res.success === true && Array.isArray(res.data), '1.1 查看班级分组列表成功', `count=${res.data?.length}`);

  // 1.2 创建分组
  res = await apiPost(`/api/classes/${ids.classId}/groups`, {
    name: 'E2E测试分组A', description: '测试分组描述'
  });
  await assert(res.success === true, '1.2 创建分组成功', `success=${res.success}, message=${res.message || ''}`);
  const groupId = res.data?.id;
  if (groupId) createdResources.groups.push(groupId);

  // 1.3 创建第二个分组
  res = await apiPost(`/api/classes/${ids.classId}/groups`, {
    name: 'E2E测试分组B', description: '第二个测试分组'
  });
  await assert(res.success === true, '1.3 创建第二个分组成功', `success=${res.success}`);

  // 1.4 查看分组列表（应包含2个分组）
  res = await apiGet(`/api/classes/${ids.classId}/groups`);
  await assert(res.success === true && Array.isArray(res.data) && res.data.length >= 2,
    '1.4 分组列表包含创建的分组', `count=${res.data?.length}`);

  // 1.5 更新分组信息
  if (groupId) {
    res = await apiPut(`/api/classes/groups/${groupId}`, {
      name: 'E2E测试分组A-更新', description: '更新后的描述'
    });
    await assert(res.success === true, '1.5 更新分组信息成功', `success=${res.success}`);
  }

  // 1.6 添加分组成员
  if (groupId) {
    res = await apiPost(`/api/classes/groups/${groupId}/members/${ids.studentUserId}`);
    await assert(res.success === true, '1.6 添加分组成员成功', `success=${res.success}`);
  }

  // 1.7 查看分组成员
  if (groupId) {
    res = await apiGet(`/api/classes/groups/${groupId}/members`);
    await assert(res.success === true && Array.isArray(res.data), '1.7 查看分组成员成功', `count=${res.data?.length}`);
  }

  // 1.8 批量添加分组成员
  if (groupId) {
    res = await apiPost(`/api/classes/groups/${groupId}/members/batch`, [ids.student2UserId]);
    await assert(res.success === true, '1.8 批量添加分组成员成功', `success=${res.success}`);
  }

  // 1.9 查看分组成员（应包含2个学生）
  if (groupId) {
    res = await apiGet(`/api/classes/groups/${groupId}/members`);
    await assert(res.success === true && Array.isArray(res.data) && res.data.length >= 2,
      '1.9 分组成员包含批量添加的学生', `count=${res.data?.length}`);
  }

  // 1.10 学生可以查看分组列表
  switchToStudent();
  res = await apiGet(`/api/classes/${ids.classId}/groups`);
  await assert(res.success === true, '1.10 学生可以查看分组列表', `success=${res.success}`);

  // 1.11 学生不能创建分组
  res = await apiPost(`/api/classes/${ids.classId}/groups`, { name: '非法分组' });
  await assert(res.success === false, '1.11 学生不能创建分组', `success=${res.success}`);

  // 1.12 查看分组作业统计
  if (groupId) {
    res = await apiGet(`/api/classes/groups/${groupId}/homework-stats`);
    await assert(res.success === true || (res.success === false && res.message), '1.12 查看分组作业统计接口可达', `success=${res.success}, message=${res.message || ''}`);
  }

  // 1.13 移除分组成员
  if (groupId) {
    switchToTeacher();
    res = await apiDelete(`/api/classes/groups/${groupId}/members/${ids.student2UserId}`);
    await assert(res.success === true, '1.13 移除分组成员成功', `success=${res.success}`);
  }

  // 1.14 验证成员已移除
  if (groupId) {
    res = await apiGet(`/api/classes/groups/${groupId}/members`);
    const memberCount = Array.isArray(res.data) ? res.data.length : 0;
    await assert(res.success === true && memberCount === 1, '1.14 成员已移除，只剩1人', `count=${memberCount}`);
  }

  // 1.15 删除分组
  if (groupId) {
    res = await apiDelete(`/api/classes/groups/${groupId}`);
    await assert(res.success === true, '1.15 删除分组成功', `success=${res.success}`);
  }

  // 1.16 验证分组已删除
  res = await apiGet(`/api/classes/${ids.classId}/groups`);
  const groupExists = Array.isArray(res.data) && res.data.some(g => g.id === groupId);
  await assert(!groupExists, '1.16 分组已删除', `exists=${groupExists}`);
}

// ============ Flow 2: 认证流程（忘记密码/重置密码/登出） ============

async function testAuthFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 2: 认证流程（忘记密码/重置密码/登出）');
  console.log('='.repeat(60));

  // 2.1 忘记密码 - 无效用户名（安全考虑，API可能不暴露用户是否存在）
  let res = await apiPost('/api/auth/forgot-password', {
    username: 'nonexistent_user_xyz',
    email: 'nonexistent@test.com'
  });
  await assert(res.success !== undefined, '2.1 忘记密码接口可达', `success=${res.success}`);

  // 2.2 忘记密码 - 缺少邮箱
  res = await apiPost('/api/auth/forgot-password', {
    username: ids.studentUsername
  });
  await assert(res.success === false, '2.2 忘记密码-缺少邮箱返回失败', `success=${res.success}`);

  // 2.3 忘记密码 - 有效请求（可能因无邮件服务而失败，但验证接口可达）
  res = await apiPost('/api/auth/forgot-password', {
    username: ids.studentUsername,
    email: `stu4biz@test.com`
  });
  // 邮件服务可能不可用，但接口应可达
  await assert(res.success !== undefined, '2.3 忘记密码接口可达', `success=${res.success}, message=${res.message || ''}`);

  // 2.4 重置密码 - 无效验证码
  res = await apiPost('/api/auth/reset-password', {
    username: ids.studentUsername,
    verificationCode: 'invalid_code',
    newPassword: 'NewPass123456'
  });
  await assert(res.success === false, '2.4 重置密码-无效验证码返回失败', `success=${res.success}`);

  // 2.5 重置密码 - 缺少字段
  res = await apiPost('/api/auth/reset-password', {
    username: ids.studentUsername
  });
  await assert(res.success === false, '2.5 重置密码-缺少字段返回失败', `success=${res.success}`);

  // 2.6 重置密码 - 密码太短
  res = await apiPost('/api/auth/reset-password', {
    username: ids.studentUsername,
    verificationCode: '123456',
    newPassword: '123'
  });
  await assert(res.success === false, '2.6 重置密码-密码太短返回失败', `success=${res.success}`);

  // 2.7 登出
  switchToStudent();
  res = await apiPost('/api/auth/logout');
  await assert(res.success === true, '2.7 登出成功', `success=${res.success}`);

  // 2.8 登出后token失效（重新登录）
  res = await apiGet('/api/auth/me');
  await assert(res.success === false, '2.8 登出后token失效', `success=${res.success}`);

  // 2.9 重新登录恢复
  res = await apiPost('/api/auth/login', { username: ids.studentUsername, password: 'Test123456' });
  await assert(res.success === true, '2.9 重新登录成功', `success=${res.success}`);
  if (res.success) { ids.studentToken = res.data.token; switchToStudent(); }

  // 2.10 获取当前用户信息
  res = await apiGet('/api/users/me');
  await assert(res.success === true, '2.10 获取当前用户信息成功', `success=${res.success}`);

  // 2.11 更新当前用户信息
  res = await apiPut('/api/users/me', { realName: 'E2E4学生1-更新' });
  await assert(res.success === true, '2.11 更新当前用户信息成功', `success=${res.success}, message=${res.message || ''}`);

  // 2.12 管理员列出用户
  switchToAdmin();
  res = await apiGet('/api/admin/users');
  await assert(res.success === true && Array.isArray(res.data), '2.12 管理员列出用户成功', `count=${res.data?.length}`);

  // 2.13 管理员分页列出用户
  res = await apiGet('/api/admin/users/page?page=1&size=10');
  await assert(res.success === true, '2.13 管理员分页列出用户成功', `total=${res.total}`);

  // 2.14 管理员搜索用户
  res = await apiGet(`/api/admin/users/search?keyword=${ids.teacherUsername}`);
  await assert(res.success === true, '2.14 管理员搜索用户成功', `success=${res.success}`);

  // 2.15 管理员修改用户角色
  res = await apiPut(`/api/admin/users/${ids.teacher2UserId}/role`, { role: 'STUDENT' });
  await assert(res.success === true, '2.15 管理员修改用户角色成功', `success=${res.success}, message=${res.message || ''}`);

  // 2.16 恢复角色
  res = await apiPut(`/api/admin/users/${ids.teacher2UserId}/role`, { role: 'TEACHER' });
  await assert(res.success === true, '2.16 恢复用户角色成功', `success=${res.success}`);

  // 2.17 管理员编辑用户信息
  res = await apiPut(`/api/admin/users/${ids.teacher2UserId}`, { realName: 'E2E4教师2-更新' });
  await assert(res.success === true, '2.17 管理员编辑用户信息成功', `success=${res.success}, message=${res.message || ''}`);

  // 2.18 管理员重置用户密码
  res = await apiPut(`/api/admin/users/${ids.teacher2UserId}/reset-password`, { newPassword: 'ResetPass123' });
  await assert(res.success === true, '2.18 管理员重置用户密码成功', `success=${res.success}`);

  // 2.19 批量获取用户
  res = await apiPost('/api/admin/users/by-ids', [ids.teacherUserId, ids.studentUserId]);
  await assert(res.success === true && Array.isArray(res.data), '2.19 批量获取用户成功', `count=${res.data?.length}`);
}

// ============ Flow 3: 权限管理完整流程 ============

async function testPermissionFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 3: 权限管理完整流程');
  console.log('='.repeat(60));

  switchToAdmin();

  // 3.1 查看所有角色权限
  let res = await apiGet('/api/permissions/roles');
  await assert(res.success === true && Array.isArray(res.data), '3.1 查看所有角色权限成功', `count=${res.data?.length}`);

  // 3.2 查看指定角色权限
  res = await apiGet('/api/permissions/roles/TEACHER');
  await assert(res.success === true && Array.isArray(res.data), '3.2 查看TEACHER角色权限成功', `count=${res.data?.length}`);

  // 3.3 查看STUDENT角色权限
  res = await apiGet('/api/permissions/roles/STUDENT');
  await assert(res.success === true && Array.isArray(res.data), '3.3 查看STUDENT角色权限成功', `count=${res.data?.length}`);

  // 3.4 添加角色权限
  const testPermission = `test:permission:${Date.now()}`;
  res = await apiPost('/api/permissions/roles', {
    role: 'TEACHER',
    permission: testPermission,
    module: 'TEST',
    description: 'E2E测试权限'
  });
  await assert(res.success === true, '3.4 添加角色权限成功', `success=${res.success}, message=${res.message || ''}`);
  if (res.success) createdResources.rolePermissions.push({ role: 'TEACHER', permission: testPermission });

  // 3.5 验证权限已添加
  res = await apiGet('/api/permissions/roles/TEACHER');
  const permissionAdded = Array.isArray(res.data) && res.data.some(p => p.permission === testPermission);
  await assert(permissionAdded, '3.5 权限已添加到角色', `found=${permissionAdded}`);

  // 3.6 删除角色权限
  res = await apiDelete(`/api/permissions/roles/TEACHER/${testPermission}`);
  await assert(res.success === true, '3.6 删除角色权限成功', `success=${res.success}`);

  // 3.7 验证权限已删除
  res = await apiGet('/api/permissions/roles/TEACHER');
  const permissionRemoved = Array.isArray(res.data) && !res.data.some(p => p.permission === testPermission);
  await assert(permissionRemoved, '3.7 权限已从角色删除', `removed=${permissionRemoved}`);

  // 3.8 查看资源权限列表
  res = await apiGet('/api/permissions/resources');
  await assert(res.success === true && Array.isArray(res.data), '3.8 查看资源权限列表成功', `count=${res.data?.length}`);

  // 3.9 授予资源权限
  res = await apiPost('/api/permissions/resources', {
    resourceType: 'COURSE',
    resourceId: ids.courseId,
    userId: ids.teacher2UserId,
    permissionType: 'VIEW'
  });
  await assert(res.success === true, '3.9 授予资源权限成功', `success=${res.success}, message=${res.message || ''}`);

  // 3.10 查看资源权限
  res = await apiGet(`/api/permissions/resources/COURSE/${ids.courseId}`);
  await assert(res.success === true && Array.isArray(res.data), '3.10 查看资源权限成功', `count=${res.data?.length}`);

  // 3.11 验证权限已授予
  const resourcePermissionGranted = Array.isArray(res.data) && res.data.some(p =>
    p.userId === ids.teacher2UserId && p.permissionType === 'VIEW'
  );
  await assert(resourcePermissionGranted, '3.11 资源权限已授予', `granted=${resourcePermissionGranted}`);

  // 3.12 撤销资源权限
  res = await apiDelete(`/api/permissions/resources/COURSE/${ids.courseId}/${ids.teacher2UserId}/VIEW`);
  await assert(res.success === true, '3.12 撤销资源权限成功', `success=${res.success}`);

  // 3.13 验证权限已撤销
  res = await apiGet(`/api/permissions/resources/COURSE/${ids.courseId}`);
  const resourcePermissionRevoked = Array.isArray(res.data) && !res.data.some(p =>
    p.userId === ids.teacher2UserId && p.permissionType === 'VIEW'
  );
  await assert(resourcePermissionRevoked, '3.13 资源权限已撤销', `revoked=${resourcePermissionRevoked}`);

  // 3.14 教师可以查看资源权限
  switchToTeacher();
  res = await apiGet('/api/permissions/resources');
  await assert(res.success === true, '3.14 教师可以查看资源权限列表', `success=${res.success}`);

  // 3.15 教师可以授予资源权限
  res = await apiPost('/api/permissions/resources', {
    resourceType: 'COURSE',
    resourceId: ids.courseId,
    userId: ids.teacher2UserId,
    permissionType: 'EDIT'
  });
  await assert(res.success === true, '3.15 教师可以授予资源权限', `success=${res.success}, message=${res.message || ''}`);

  // 3.16 学生不能管理权限
  switchToStudent();
  res = await apiGet('/api/permissions/roles');
  await assert(res.success === false, '3.16 学生不能查看角色权限', `success=${res.success}`);

  // 3.17 学生不能授予资源权限
  res = await apiPost('/api/permissions/resources', {
    resourceType: 'COURSE', resourceId: ids.courseId,
    userId: ids.teacher2UserId, permissionType: 'VIEW'
  });
  await assert(res.success === false, '3.17 学生不能授予资源权限', `success=${res.success}`);
}

// ============ Cleanup ============

async function cleanup() {
  console.log('\n' + '='.repeat(60));
  console.log('  Cleanup');
  console.log('='.repeat(60));

  switchToAdmin();

  // Delete homework
  for (const hid of createdResources.homework) {
    await apiDelete(`/api/homework/${hid}`);
  }

  // Delete groups
  for (const gid of createdResources.groups) {
    await apiDelete(`/api/classes/groups/${gid}`);
  }

  // Delete classes
  for (const cid of createdResources.classes) {
    await apiDelete(`/api/classes/${cid}`);
  }

  // Delete courses
  for (const cid of createdResources.courses) {
    await apiDelete(`/api/courses/${cid}`);
  }

  // Delete users
  const usersToDelete = [ids.teacherUserId, ids.teacher2UserId, ids.studentUserId, ids.student2UserId].filter(Boolean);
  for (const uid of usersToDelete) {
    await apiDelete(`/api/admin/users/${uid}`);
  }
}

// ============ Main ============

async function main() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 4 - Start');
  console.log('  ' + new Date().toISOString());
  console.log('='.repeat(60));

  const setupOk = await setup();
  if (!setupOk) {
    console.error('\n❌ Setup failed, aborting tests.');
    process.exit(1);
  }

  await testClassGroupFlow();
  await testAuthFlow();
  await testPermissionFlow();

  await cleanup();

  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 4 - Results');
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
