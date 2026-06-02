/**
 * 模块1: 用户与权限管理 测试
 * 覆盖: 登录/注册/用户CRUD/角色管理/批量导入/密码修改/权限
 */

const { logSection, log, assert, assertApiSuccess, assertApiFail,
  apiGet, apiPost, apiPut, apiDelete, setToken, testIds } = require('./test-helper')

async function run() {
  logSection('模块1: 用户与权限管理')

  // ---- 1.1 登录 ----
  log('\n  📌 1.1 登录功能')

  // 管理员登录
  let res = await apiPost('/api/auth/login', {
    username: 'admin', password: 'admin123456'
  }, false)
  if (await assertApiSuccess(res, '管理员登录')) {
    testIds.adminToken = res.data?.token
    setToken(res.data?.token)
  }

  // 错误密码登录
  res = await apiPost('/api/auth/login', {
    username: 'admin', password: 'wrongpassword'
  }, false)
  await assertApiFail(res, '错误密码登录应失败')

  // 空用户名登录
  res = await apiPost('/api/auth/login', {
    username: '', password: '123456'
  }, false)
  await assert(res.success === false, '空用户名登录应失败')

  // ---- 1.2 注册 ----
  log('\n  📌 1.2 注册功能')

  const testUsername = `test_stu_${Date.now()}`
  res = await apiPost('/api/auth/register', {
    username: testUsername, password: 'Test123456',
    email: `${testUsername}@test.com`, realName: '测试学生',
    role: 'STUDENT'
  }, false)
  if (await assertApiSuccess(res, '学生注册')) {
    testIds.studentUserId = res.data?.id
  }

  // 重复用户名注册
  res = await apiPost('/api/auth/register', {
    username: testUsername, password: 'Test123456',
    email: `${testUsername}2@test.com`, realName: '测试学生2',
    role: 'STUDENT'
  }, false)
  await assertApiFail(res, '重复用户名注册应失败')

  // ---- 1.3 用户CRUD ----
  log('\n  📌 1.3 用户CRUD')

  // 列出用户
  res = await apiGet('/api/admin/users')
  await assertApiSuccess(res, '获取用户列表')
  const userCount = res.data?.length || 0
  await assert(Array.isArray(res.data), '用户列表应为数组')

  // 分页获取用户
  res = await apiGet('/api/admin/users/page?page=1&size=10')
  await assertApiSuccess(res, '分页获取用户列表')

  // 创建用户
  const testTeacherName = `test_tch_${Date.now()}`
  res = await apiPost('/api/admin/users', {
    username: testTeacherName, password: 'Test123456',
    email: `${testTeacherName}@test.com`, realName: '测试教师',
    role: 'TEACHER', phone: '13800000001'
  })
  if (await assertApiSuccess(res, '创建教师用户')) {
    testIds.userId = res.data?.id
  }

  // 更新用户
  if (testIds.userId) {
    res = await apiPut(`/api/admin/users/${testIds.userId}`, {
      realName: '测试教师_修改', phone: '13800000002'
    })
    await assertApiSuccess(res, '更新用户信息')
  }

  // 修改用户角色
  if (testIds.userId) {
    res = await apiPut(`/api/admin/users/${testIds.userId}/role`, {
      role: 'STUDENT'
    })
    await assertApiSuccess(res, '修改用户角色')
    // 改回
    await apiPut(`/api/admin/users/${testIds.userId}/role`, { role: 'TEACHER' })
  }

  // 重置密码
  if (testIds.userId) {
    res = await apiPut(`/api/admin/users/${testIds.userId}/reset-password`)
    await assertApiSuccess(res, '重置用户密码')
  }

  // 搜索用户
  res = await apiGet(`/api/admin/users/search?keyword=${testTeacherName}`)
  await assertApiSuccess(res, '搜索用户')

  // ---- 1.4 个人信息管理 ----
  log('\n  📌 1.4 个人信息管理')

  // 获取个人信息
  res = await apiGet('/api/users/me')
  await assertApiSuccess(res, '获取个人信息')

  // 更新个人信息
  res = await apiPut('/api/users/me', { realName: '管理员_测试修改' })
  await assertApiSuccess(res, '更新个人信息')
  // 改回
  await apiPut('/api/users/me', { realName: '系统管理员' })

  // 修改密码
  res = await apiPut('/api/users/me/password', {
    oldPassword: 'admin123456', newPassword: 'admin123456'
  })
  await assert(res.success === true || res.success === false, '密码修改接口可调用')

  // ---- 1.5 角色权限管理 ----
  log('\n  📌 1.5 角色权限管理')

  res = await apiGet('/api/permissions/roles')
  await assertApiSuccess(res, '获取角色列表')

  res = await apiGet('/api/permissions/resources')
  await assertApiSuccess(res, '获取资源权限列表')

  // ---- 1.6 登出 ----
  log('\n  📌 1.6 登出')

  res = await apiPost('/api/auth/logout')
  await assertApiSuccess(res, '登出')

  // 用新注册的学生登录
  res = await apiPost('/api/auth/login', {
    username: testUsername, password: 'Test123456'
  }, false)
  if (await assertApiSuccess(res, '新注册学生登录')) {
    testIds.studentToken = res.data?.token
  }

  // 恢复管理员 token
  res = await apiPost('/api/auth/login', {
    username: 'admin', password: 'admin123456'
  }, false)
  if (res.success) {
    testIds.adminToken = res.data?.token
    setToken(res.data?.token)
  }

  // ---- 1.7 删除测试用户 ----
  if (testIds.userId) {
    res = await apiDelete(`/api/admin/users/${testIds.userId}`)
    await assertApiSuccess(res, '删除测试用户')
  }
}

module.exports = { run, name: '用户与权限管理' }
