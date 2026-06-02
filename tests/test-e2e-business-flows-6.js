/**
 * E2E业务流程测试 - 第六批
 *
 * 覆盖5个低优先级端到端业务流程：
 *   1. 操作日志查询与维护流程
 *   2. 登录日志查询流程
 *   3. 系统配置管理流程
 *   4. 系统监控与数据库维护流程
 *   5. 代码调试完整流程（运行→保存→列出→更新→删除）
 *
 * Run: node tests/test-e2e-business-flows-6.js
 */

const BASE_URL = 'http://localhost:18081';
let passed = 0, failed = 0;
const failures = [];

async function assert(condition, testName, detail = '') {
  if (condition) { passed++; console.log(`  ✅ ${testName}`); }
  else { failed++; failures.push({ test: testName, detail }); console.log(`  ❌ ${testName}${detail ? ' -- ' + detail : ''}`); }
}

let authToken = '';
let authHeaders = {};
function setToken(token) { authToken = token; authHeaders = { 'Authorization': `Bearer ${token}` }; }

const ids = {
  adminToken: null, studentToken: null, teacherToken: null,
  studentUserId: null, teacherUserId: null,
  studentUsername: null, teacherUsername: null
};

function switchToAdmin() { if (ids.adminToken) setToken(ids.adminToken); }
function switchToStudent() { if (ids.studentToken) setToken(ids.studentToken); }
function switchToTeacher() { if (ids.teacherToken) setToken(ids.teacherToken); }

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
  console.log('  E2E Business Flows 6 - Setup');
  console.log('='.repeat(60));

  let res = await apiPost('/api/auth/login', { username: 'admin', password: 'admin123456' });
  if (!res.success || !res.data?.token) { console.error('Admin login failed'); return false; }
  ids.adminToken = res.data.token; setToken(ids.adminToken);
  console.log('  ✅ Admin logged in');

  // Teacher
  const tch = `tch6_biz_${Date.now()}`;
  res = await apiPost('/api/admin/users', { username: tch, password: 'Test123456', role: 'TEACHER', realName: 'E2E6教师' });
  if (!res.success) { console.error('Create teacher failed:', res.message); return false; }
  ids.teacherUserId = res.data.id; ids.teacherUsername = tch;
  res = await apiPost('/api/auth/login', { username: tch, password: 'Test123456' });
  ids.teacherToken = res.data.token;
  console.log('  ✅ Teacher created');

  // Student
  const stu = `stu6_biz_${Date.now()}`;
  res = await apiPost('/api/auth/register', { username: stu, password: 'Test123456', role: 'STUDENT', realName: 'E2E6学生', email: `stu6biz_${Date.now()}@test.com` });
  if (!res.success) { console.error('Create student failed:', res.message); return false; }
  ids.studentUserId = res.data.id; ids.studentUsername = stu;
  res = await apiPost('/api/auth/login', { username: stu, password: 'Test123456' });
  ids.studentToken = res.data.token;
  console.log('  ✅ Student created');

  return true;
}

// ============ Flow 1: 操作日志查询与维护流程 ============

async function testAuditLogFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 1: 操作日志查询与维护流程');
  console.log('='.repeat(60));

  switchToAdmin();

  // 1.1 查询操作日志
  let res = await apiGet('/api/audit-logs');
  await assert(res.success === true && Array.isArray(res.data), '1.1 查询操作日志成功', `count=${res.data?.length}`);

  // 1.2 分页查询操作日志
  res = await apiGet('/api/audit-logs/page?page=1&size=10');
  await assert(res.success === true, '1.2 分页查询操作日志成功', `total=${res.total}`);

  // 1.3 按用户查询日志
  res = await apiGet(`/api/audit-logs/user/${ids.adminToken ? 1 : ids.teacherUserId}`);
  await assert(res.success === true, '1.3 按用户查询日志成功', `success=${res.success}`);

  // 1.4 按模块查询日志
  res = await apiGet('/api/audit-logs/module/AUTH');
  await assert(res.success === true, '1.4 按模块查询日志成功', `success=${res.success}, message=${res.message || ''}`);

  // 1.5 带时间范围查询
  const now = new Date();
  const weekAgo = new Date(now.getTime() - 7 * 86400000);
  const pad = n => String(n).padStart(2, '0');
  const startTime = `${weekAgo.getFullYear()}-${pad(weekAgo.getMonth() + 1)}-${pad(weekAgo.getDate())} 00:00:00`;
  const endTime = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} 23:59:59`;
  res = await apiGet(`/api/audit-logs?startTime=${encodeURIComponent(startTime)}&endTime=${encodeURIComponent(endTime)}`);
  await assert(res.success === true, '1.5 带时间范围查询日志成功', `count=${res.data?.length}`);

  // 1.6 获取日志详情（如果有日志）
  res = await apiGet('/api/audit-logs');
  if (res.success && Array.isArray(res.data) && res.data.length > 0) {
    const logId = res.data[0].id;
    res = await apiGet(`/api/audit-logs/${logId}`);
    await assert(res.success === true, '1.6 获取日志详情成功', `id=${logId}`);
  } else {
    await assert(true, '1.6 无日志记录，跳过详情查询');
  }

  // 1.7 归档统计
  res = await apiGet('/api/audit-logs/archive/stats');
  await assert(res.success === true, '1.7 归档统计成功', `data=${JSON.stringify(res.data)}`);

  // 1.8 清理旧日志（保留90天）
  res = await apiDelete('/api/audit-logs/clean?retainDays=90');
  await assert(res.success === true, '1.8 清理旧日志成功', `data=${JSON.stringify(res.data)}`);

  // 1.9 教师不能查看操作日志
  switchToTeacher();
  res = await apiGet('/api/audit-logs');
  await assert(res.success === false, '1.9 教师不能查看操作日志', `success=${res.success}`);

  // 1.10 学生不能查看操作日志
  switchToStudent();
  res = await apiGet('/api/audit-logs');
  await assert(res.success === false, '1.10 学生不能查看操作日志', `success=${res.success}`);
}

// ============ Flow 2: 登录日志查询流程 ============

async function testLoginLogFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 2: 登录日志查询流程');
  console.log('='.repeat(60));

  switchToAdmin();

  // 2.1 查看所有登录日志
  let res = await apiGet('/api/login-logs');
  await assert(res.success === true && Array.isArray(res.data), '2.1 查看所有登录日志成功', `count=${res.data?.length}`);

  // 2.2 分页查看登录日志
  res = await apiGet('/api/login-logs/page?page=1&size=10');
  await assert(res.success === true, '2.2 分页查看登录日志成功', `total=${res.total}`);

  // 2.3 查看用户最近登录
  res = await apiGet(`/api/login-logs/users/${ids.teacherUserId}/recent?limit=5`);
  await assert(res.success === true, '2.3 查看用户最近登录成功', `count=${res.data?.length}`);

  // 2.4 按用户名筛选
  res = await apiGet(`/api/login-logs?username=${ids.teacherUsername}`);
  await assert(res.success === true, '2.4 按用户名筛选登录日志成功', `success=${res.success}`);

  // 2.5 按状态筛选
  res = await apiGet('/api/login-logs?status=1');
  await assert(res.success === true, '2.5 按状态筛选登录日志成功', `success=${res.success}`);

  // 2.6 带时间范围查询
  const now = new Date();
  const weekAgo = new Date(now.getTime() - 7 * 86400000);
  const pad = n => String(n).padStart(2, '0');
  const startTime = `${weekAgo.getFullYear()}-${pad(weekAgo.getMonth() + 1)}-${pad(weekAgo.getDate())} 00:00:00`;
  const endTime = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} 23:59:59`;
  res = await apiGet(`/api/login-logs?startTime=${encodeURIComponent(startTime)}&endTime=${encodeURIComponent(endTime)}`);
  await assert(res.success === true, '2.6 带时间范围查询登录日志成功', `count=${res.data?.length}`);

  // 2.7 用户可以查看自己的登录日志
  switchToTeacher();
  res = await apiGet(`/api/login-logs/users/${ids.teacherUserId}/recent?limit=5`);
  await assert(res.success === true, '2.7 用户可以查看自己的登录日志', `success=${res.success}`);

  // 2.8 学生不能查看所有登录日志
  switchToStudent();
  res = await apiGet('/api/login-logs');
  await assert(res.success === false, '2.8 学生不能查看所有登录日志', `success=${res.success}`);
}

// ============ Flow 3: 系统配置管理流程 ============

async function testSystemConfigFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 3: 系统配置管理流程');
  console.log('='.repeat(60));

  switchToAdmin();

  // 3.1 获取所有配置
  let res = await apiGet('/api/admin/configs');
  await assert(res.success === true && Array.isArray(res.data), '3.1 获取所有配置成功', `count=${res.data?.length}`);

  // 3.2 获取配置Map
  res = await apiGet('/api/admin/configs/map');
  await assert(res.success === true, '3.2 获取配置Map成功', `data=${typeof res.data}`);

  // 3.3 设置配置
  const configKey = `e2e.test.config.${Date.now()}`;
  res = await apiPut(`/api/admin/configs/${configKey}`, { value: 'test_value_123' });
  await assert(res.success === true, '3.3 设置配置成功', `success=${res.success}, message=${res.message || ''}`);

  // 3.4 获取配置值
  res = await apiGet(`/api/admin/configs/${configKey}`);
  await assert(res.success === true, '3.4 获取配置值成功', `data=${res.data}`);

  // 3.5 更新配置
  res = await apiPut(`/api/admin/configs/${configKey}`, { value: 'updated_value_456' });
  await assert(res.success === true, '3.5 更新配置成功', `success=${res.success}`);

  // 3.6 验证更新后的值
  res = await apiGet(`/api/admin/configs/${configKey}`);
  await assert(res.success === true && res.data === 'updated_value_456', '3.6 验证更新后的配置值', `data=${res.data}`);

  // 3.7 获取模块状态
  res = await apiGet('/api/admin/configs/modules');
  await assert(res.success === true, '3.7 获取模块状态成功', `data=${JSON.stringify(res.data)}`);

  // 3.8 删除配置
  res = await apiDelete(`/api/admin/configs/${configKey}`);
  await assert(res.success === true, '3.8 删除配置成功', `success=${res.success}`);

  // 3.9 验证配置已删除
  res = await apiGet(`/api/admin/configs/${configKey}`);
  await assert(res.success === false || res.data === null, '3.9 验证配置已删除', `success=${res.success}`);

  // 3.10 教师可以查看模块状态
  switchToTeacher();
  res = await apiGet('/api/admin/configs/modules');
  await assert(res.success === true, '3.10 教师可以查看模块状态', `success=${res.success}`);
}

// ============ Flow 4: 系统监控与数据库维护流程 ============

async function testSystemMonitorFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 4: 系统监控与数据库维护流程');
  console.log('='.repeat(60));

  switchToAdmin();

  // 4.1 系统状态
  let res = await apiGet('/api/admin/monitor/status');
  await assert(res.success === true, '4.1 系统状态查询成功', `success=${res.success}`);

  // 4.2 健康检查
  res = await apiGet('/api/admin/monitor/health');
  await assert(res.success === true, '4.2 健康检查成功', `data=${JSON.stringify(res.data)?.substring(0, 100)}`);

  // 4.3 数据库表状态
  res = await apiGet('/api/admin/monitor/tables');
  await assert(res.success === true, '4.3 数据库表状态查询成功', `count=${res.data?.length}`);

  // 4.4 分析表
  res = await apiPost('/api/admin/monitor/tables/users/analyze');
  await assert(res.success === true, '4.4 分析表成功', `success=${res.success}, message=${res.message || ''}`);

  // 4.5 优化表
  res = await apiPost('/api/admin/monitor/tables/users/optimize');
  await assert(res.success === true, '4.5 优化表成功', `success=${res.success}, message=${res.message || ''}`);

  // 4.6 查看表索引
  res = await apiGet('/api/admin/monitor/tables/users/indexes');
  await assert(res.success === true, '4.6 查看表索引成功', `success=${res.success}`);

  // 4.7 查看表列信息
  res = await apiGet('/api/admin/monitor/tables/users/columns');
  await assert(res.success === true, '4.7 查看表列信息成功', `success=${res.success}`);

  // 4.8 慢查询
  res = await apiGet('/api/admin/monitor/slow-queries');
  await assert(res.success === true, '4.8 慢查询成功', `success=${res.success}`);

  // 4.9 清理孤立数据
  res = await apiPost('/api/admin/monitor/clean-orphan-data');
  await assert(res.success === true, '4.9 清理孤立数据成功', `success=${res.success}, message=${res.message || ''}`);

  // 4.10 教师不能访问系统监控
  switchToTeacher();
  res = await apiGet('/api/admin/monitor/status');
  await assert(res.success === false, '4.10 教师不能访问系统监控', `success=${res.success}`);

  // 4.11 学生不能访问系统监控
  switchToStudent();
  res = await apiGet('/api/admin/monitor/health');
  await assert(res.success === false, '4.11 学生不能访问系统监控', `success=${res.success}`);
}

// ============ Flow 5: 代码调试完整流程 ============

async function testDebugFlow() {
  console.log('\n' + '='.repeat(60));
  console.log('  Flow 5: 代码调试完整流程');
  console.log('='.repeat(60));

  switchToTeacher();

  // 5.1 调试运行代码
  let res = await apiPost('/api/debug/run', {
    languageId: 62,
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.println("Hello Debug"); } }'
  });
  await assert(res.success === true, '5.1 调试运行代码成功', `success=${res.success}, message=${res.message || ''}`);

  // 5.2 带输入运行代码
  res = await apiPost('/api/debug/run', {
    languageId: 62,
    sourceCode: 'import java.util.Scanner; public class Main { public static void main(String[] args) { Scanner sc = new Scanner(System.in); System.out.println(sc.nextInt() + sc.nextInt()); } }',
    stdin: '3 5'
  });
  await assert(res.success === true, '5.2 带输入运行代码成功', `success=${res.success}`);

  // 5.3 带期望输出运行代码
  res = await apiPost('/api/debug/run', {
    languageId: 62,
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.println(8); } }',
    expectedOutput: '8'
  });
  await assert(res.success === true, '5.3 带期望输出运行代码成功', `success=${res.success}`);

  // 5.4 保存代码
  res = await apiPost('/api/debug/save', {
    languageId: 62,
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.println("Saved"); } }',
    name: 'E2E测试保存'
  });
  await assert(res.success === true, '5.4 保存代码成功', `success=${res.success}`);
  const saveId = res.data?.id;

  // 5.5 列出保存的代码
  res = await apiGet('/api/debug/saves');
  await assert(res.success === true && Array.isArray(res.data), '5.5 列出保存的代码成功', `count=${res.data?.length}`);

  // 5.6 获取保存的代码详情
  if (saveId) {
    res = await apiGet(`/api/debug/save/${saveId}`);
    await assert(res.success === true, '5.6 获取保存的代码详情成功', `id=${res.data?.id}`);
  }

  // 5.7 更新保存的代码
  if (saveId) {
    res = await apiPut(`/api/debug/save/${saveId}`, {
      languageId: 62,
      sourceCode: 'public class Main { public static void main(String[] args) { System.out.println("Updated"); } }',
      name: 'E2E测试保存-更新'
    });
    await assert(res.success === true, '5.7 更新保存的代码成功', `success=${res.success}`);
  }

  // 5.8 验证更新
  if (saveId) {
    res = await apiGet(`/api/debug/save/${saveId}`);
    await assert(res.success === true && res.data?.name === 'E2E测试保存-更新', '5.8 验证代码已更新', `name=${res.data?.name}`);
  }

  // 5.9 运行Python代码
  res = await apiPost('/api/debug/run', {
    languageId: 71,
    sourceCode: 'print("Hello Python")'
  });
  await assert(res.success === true, '5.9 运行Python代码成功', `success=${res.success}, message=${res.message || ''}`);

  // 5.10 运行错误代码
  res = await apiPost('/api/debug/run', {
    languageId: 62,
    sourceCode: 'public class Main { public static void main(String[] args) { int x = 1/0; } }'
  });
  await assert(res.success === true, '5.10 运行错误代码返回结果', `success=${res.success}`);

  // 5.11 缺少sourceCode
  res = await apiPost('/api/debug/run', {
    languageId: 62
  });
  await assert(res.success === false, '5.11 缺少sourceCode返回失败', `success=${res.success}`);

  // 5.12 学生也可以使用调试
  switchToStudent();
  res = await apiPost('/api/debug/run', {
    languageId: 62,
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.println("Student debug"); } }'
  });
  await assert(res.success === true, '5.12 学生可以使用调试功能', `success=${res.success}`);

  // 5.13 学生保存代码
  res = await apiPost('/api/debug/save', {
    languageId: 62,
    sourceCode: 'public class Main { public static void main(String[] args) { } }',
    name: '学生保存'
  });
  await assert(res.success === true, '5.13 学生保存代码成功', `success=${res.success}`);
  const studentSaveId = res.data?.id;

  // 5.14 删除保存的代码
  switchToTeacher();
  if (saveId) {
    res = await apiDelete(`/api/debug/save/${saveId}`);
    await assert(res.success === true, '5.14 删除保存的代码成功', `success=${res.success}`);
  }

  // 5.15 验证删除
  if (saveId) {
    res = await apiGet(`/api/debug/save/${saveId}`);
    await assert(res.success === false, '5.15 验证代码已删除', `success=${res.success}`);
  }

  // Clean up student save
  switchToStudent();
  if (studentSaveId) {
    await apiDelete(`/api/debug/save/${studentSaveId}`);
  }
}

// ============ Cleanup ============

async function cleanup() {
  console.log('\n' + '='.repeat(60));
  console.log('  Cleanup');
  console.log('='.repeat(60));

  switchToAdmin();
  const usersToDelete = [ids.teacherUserId, ids.studentUserId].filter(Boolean);
  for (const uid of usersToDelete) {
    await apiDelete(`/api/admin/users/${uid}`);
  }
}

// ============ Main ============

async function main() {
  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 6 - Start');
  console.log('  ' + new Date().toISOString());
  console.log('='.repeat(60));

  const setupOk = await setup();
  if (!setupOk) {
    console.error('\n❌ Setup failed, aborting tests.');
    process.exit(1);
  }

  await testAuditLogFlow();
  await testLoginLogFlow();
  await testSystemConfigFlow();
  await testSystemMonitorFlow();
  await testDebugFlow();

  await cleanup();

  console.log('\n' + '='.repeat(60));
  console.log('  E2E Business Flows 6 - Results');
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
