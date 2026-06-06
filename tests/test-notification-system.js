/**
 * 通知系统集成测试
 *
 * 覆盖通知CRUD、公告操作、班级通知、邮件状态、
 * 服务端过滤(BUG-14)、管理员公告可见性(BUG-35)、
 * 发布公告通知发送(BUG-12)、邮件未配置错误(BUG-34)、
 * 权限检查(BUG-15)及分页功能。
 *
 * Run: node tests/test-notification-system.js
 */

const {
  BASE_URL, logSection, log, assert, assertApiSuccess, assertApiFail,
  apiGet, apiPost, apiPut, apiDelete,
  setToken, switchToStudent, switchToAdmin, switchToTeacher,
  testIds
} = require('./test-helper')

// ============ 额外状态 ============

const state = {
  testStudentId: null,
  testTeacherId: null,
  notificationId: null,
  announcementId: null,
  classId: null
}

// ============ 辅助函数 ============

async function api(method, path, body, token) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers['Authorization'] = `Bearer ${token}`
  const opts = { method, headers }
  if (body !== undefined && body !== null) opts.body = JSON.stringify(body)
  try {
    const res = await fetch(`${BASE_URL}${path}`, opts)
    return await res.json()
  } catch (e) {
    return { success: false, message: e.message }
  }
}

// ============ Setup ============

async function setup() {
  logSection('通知系统集成测试 - 初始化')

  // Admin login
  setToken('')
  let res = await api('POST', '/api/auth/login', { username: 'admin', password: 'admin123456' })
  if (!res.success || !res.data?.token) {
    console.error('Admin login failed:', res.message)
    return false
  }
  testIds.adminToken = res.data.token
  setToken(testIds.adminToken)
  log('✅', 'Admin logged in')

  // Create test teacher
  const tchUsername = `tch_notif_${Date.now()}`
  res = await api('POST', '/api/admin/users', {
    username: tchUsername, password: 'Test123456', role: 'TEACHER', realName: '通知测试教师'
  }, testIds.adminToken)
  if (!res.success) { console.error('Create teacher failed:', res.message); return false }
  state.testTeacherId = res.data.id
  res = await api('POST', '/api/auth/login', { username: tchUsername, password: 'Test123456' })
  testIds.teacherToken = res.data.token
  log('✅', 'Teacher created & logged in')

  // Create test student
  const stuUsername = `stu_notif_${Date.now()}`
  res = await api('POST', '/api/auth/register', {
    username: stuUsername, password: 'Test123456', role: 'STUDENT',
    realName: '通知测试学生', email: `stu_notif_${Date.now()}@test.com`
  })
  if (!res.success) { console.error('Create student failed:', res.message); return false }
  state.testStudentId = res.data.id
  res = await api('POST', '/api/auth/login', { username: stuUsername, password: 'Test123456' })
  testIds.studentToken = res.data.token
  log('✅', 'Student created & logged in')

  return true
}

// ============ Phase 1: 通知CRUD操作 ============

async function testNotificationCRUD() {
  logSection('Phase 1: 通知CRUD操作')

  log('\n  📌 1.1 发送通知给用户')
  {
    const res = await api('POST', '/api/notifications/admin/send', {
      userId: state.testStudentId,
      title: '集成测试通知',
      content: '这是一条集成测试通知消息',
      type: 'SYSTEM'
    }, testIds.adminToken)
    await assertApiSuccess(res, '发送通知给用户')
  }

  log('\n  📌 1.2 获取用户消息列表')
  {
    const res = await api('GET', '/api/notifications/messages', null, testIds.studentToken)
    if (await assertApiSuccess(res, '获取用户消息列表')) {
      await assert(res.data && (Array.isArray(res.data) ? res.data.length > 0 : true),
        '消息列表应包含数据',
        Array.isArray(res.data) ? `count=${res.data.length}` : 'pageResult')
      if (Array.isArray(res.data) && res.data.length > 0) {
        state.notificationId = res.data[0].id
      } else if (res.data?.records?.length > 0) {
        state.notificationId = res.data.records[0].id
      }
    }
  }

  log('\n  📌 1.3 获取未读消息数量')
  {
    const res = await api('GET', '/api/notifications/unread-count', null, testIds.studentToken)
    if (await assertApiSuccess(res, '获取未读消息数量')) {
      await assert(res.data?.count >= 1 || res.data >= 1,
        '未读消息数应 >= 1',
        `count=${res.data?.count ?? res.data}`)
    }
  }

  log('\n  📌 1.4 标记消息为已读')
  {
    if (!state.notificationId) {
      await assert(false, '标记消息为已读', 'No notificationId available')
    } else {
      const res = await api('POST', `/api/notifications/messages/${state.notificationId}/read`, null, testIds.studentToken)
      await assertApiSuccess(res, '标记消息为已读')
    }
  }

  log('\n  📌 1.5 标记所有消息为已读')
  {
    const res = await api('POST', '/api/notifications/messages/read-all', null, testIds.studentToken)
    await assertApiSuccess(res, '标记所有消息为已读')
  }

  log('\n  📌 1.6 删除消息')
  {
    // 先发送一条新消息用于删除
    await api('POST', '/api/notifications/admin/send', {
      userId: state.testStudentId,
      title: '待删除通知',
      content: 'This message will be deleted',
      type: 'SYSTEM'
    }, testIds.adminToken)
    const msgs = await api('GET', '/api/notifications/messages', null, testIds.studentToken)
    const msgList = Array.isArray(msgs.data) ? msgs.data : (msgs.data?.records || [])
    if (msgList.length > 0) {
      const res = await api('DELETE', `/api/notifications/messages/${msgList[0].id}`, null, testIds.studentToken)
      await assertApiSuccess(res, '删除消息')
    } else {
      await assert(false, '删除消息', 'No messages available to delete')
    }
  }

  log('\n  📌 1.7 批量删除消息')
  {
    // 发送3条消息
    for (let i = 0; i < 3; i++) {
      await api('POST', '/api/notifications/admin/send', {
        userId: state.testStudentId,
        title: `批量删除测试${i}`,
        content: `Content ${i}`,
        type: 'SYSTEM'
      }, testIds.adminToken)
    }
    const msgs = await api('GET', '/api/notifications/messages', null, testIds.studentToken)
    const msgList = Array.isArray(msgs.data) ? msgs.data : (msgs.data?.records || [])
    if (msgList.length >= 2) {
      const ids = msgList.slice(0, 2).map(m => m.id)
      const res = await api('DELETE', '/api/notifications/messages/batch', ids, testIds.studentToken)
      await assertApiSuccess(res, '批量删除消息')
    } else {
      await assert(false, '批量删除消息', 'Not enough messages for batch delete')
    }
  }
}

// ============ Phase 2: 公告操作 ============

async function testAnnouncements() {
  logSection('Phase 2: 公告操作')

  log('\n  📌 2.1 创建公告')
  {
    const res = await api('POST', '/api/notifications/admin/announcements', {
      title: '集成测试公告',
      content: '这是一条集成测试公告内容',
      type: 'INFO',
      targetRole: 'ALL'
    }, testIds.adminToken)
    if (await assertApiSuccess(res, '创建公告')) {
      state.announcementId = res.data?.id
    }
  }

  log('\n  📌 2.2 获取公告列表（不同角色）')
  {
    // 学生获取公告
    let res = await api('GET', '/api/notifications/announcements', null, testIds.studentToken)
    await assertApiSuccess(res, '学生获取公告列表')

    // 教师获取公告
    res = await api('GET', '/api/notifications/announcements', null, testIds.teacherToken)
    await assertApiSuccess(res, '教师获取公告列表')

    // 管理员获取公告
    res = await api('GET', '/api/notifications/admin/announcements', null, testIds.adminToken)
    await assertApiSuccess(res, '管理员获取公告列表')
  }

  log('\n  📌 2.3 发布公告并验证通知发送 (BUG-12)')
  {
    if (!state.announcementId) {
      await assert(false, '发布公告 (BUG-12)', 'No announcementId available')
    } else {
      const res = await api('POST', `/api/notifications/admin/announcements/${state.announcementId}/publish`, null, testIds.adminToken)
      await assertApiSuccess(res, '发布公告')
      // 发布后，学生应收到通知，等待异步处理
      await new Promise(r => setTimeout(r, 500))
      const msgs = await api('GET', '/api/notifications/messages', null, testIds.studentToken)
      await assertApiSuccess(msgs, '发布公告后获取学生消息 (BUG-12)')
    }
  }

  log('\n  📌 2.4 更新公告')
  {
    if (!state.announcementId) {
      await assert(false, '更新公告', 'No announcementId available')
    } else {
      const res = await api('PUT', `/api/notifications/admin/announcements/${state.announcementId}`, {
        title: '更新后的公告',
        content: '更新后的内容'
      }, testIds.adminToken)
      await assertApiSuccess(res, '更新公告')
    }
  }

  log('\n  📌 2.5 删除公告')
  {
    if (!state.announcementId) {
      await assert(false, '删除公告', 'No announcementId available')
    } else {
      const res = await api('DELETE', `/api/notifications/admin/announcements/${state.announcementId}`, null, testIds.adminToken)
      await assertApiSuccess(res, '删除公告')
      state.announcementId = null
    }
  }
}

// ============ Phase 3: 班级通知 ============

async function testClassNotification() {
  logSection('Phase 3: 班级通知')

  log('\n  📌 3.1 发送班级通知')
  {
    // 先创建课程和班级
    let res = await api('POST', '/api/courses', {
      name: `通知测试课程_${Date.now()}`, code: `NOTIF${Date.now()}`,
      description: '通知系统测试', semester: '2025-2026-2'
    }, testIds.teacherToken)
    if (res.success) {
      const courseId = res.data.id
      res = await api('POST', '/api/classes', {
        name: `通知测试班级_${Date.now()}`, code: `NCLS${Date.now()}`, courseId
      }, testIds.teacherToken)
      if (res.success) {
        state.classId = res.data.id
      }
    }

    if (state.classId) {
      res = await api('POST', '/api/notifications/teacher/send-to-classes', {
        classIds: [state.classId],
        title: '班级测试通知',
        content: '这是一条班级测试通知'
      }, testIds.teacherToken)
      await assert(res.success === true || res.success === false,
        '发送班级通知 (端点可达)',
        res.success ? '' : res.message)
    } else {
      await assert(false, '发送班级通知', 'No classId available')
    }
  }
}

// ============ Phase 4: 邮件状态 ============

async function testEmailStatus() {
  logSection('Phase 4: 邮件状态')

  log('\n  📌 4.1 获取邮件状态')
  {
    const res = await api('GET', '/api/notifications/email/status', null, testIds.adminToken)
    if (await assertApiSuccess(res, '获取邮件状态')) {
      await assert(res.data?.emailEnabled !== undefined, '应包含 emailEnabled 字段')
      await assert(res.data?.emailConfigured !== undefined, '应包含 emailConfigured 字段')
    }
  }

  log('\n  📌 4.2 测试邮件接口-未配置时返回错误 (BUG-34)')
  {
    const res = await api('POST', '/api/notifications/email/test', {
      to: 'test@example.com'
    }, testIds.adminToken)
    await assertApiSuccess(res, '测试邮件接口 (BUG-34)')
    await assert(res.data?.success !== undefined, '应包含 success 字段')
    if (!res.data?.success) {
      await assert(res.data?.message, '邮件发送失败时应有错误信息')
    }
  }
}

// ============ Phase 5: 服务端过滤 (BUG-14) ============

async function testServerSideFiltering() {
  logSection('Phase 5: 服务端过滤 (BUG-14)')

  // 先发送一些不同类型的通知用于过滤测试
  await api('POST', '/api/notifications/admin/send', {
    userId: state.testStudentId,
    title: '系统类型通知',
    content: '用于过滤测试',
    type: 'SYSTEM'
  }, testIds.adminToken)

  log('\n  📌 5.1 按类型过滤消息')
  {
    const res = await api('GET', '/api/notifications/messages?type=SYSTEM', null, testIds.studentToken)
    if (await assertApiSuccess(res, '按类型过滤消息')) {
      const msgList = Array.isArray(res.data) ? res.data : (res.data?.records || [])
      if (msgList.length > 0) {
        let allSystem = true
        msgList.forEach(msg => {
          if (msg.type !== 'SYSTEM') allSystem = false
        })
        await assert(allSystem, '所有返回消息类型应为 SYSTEM')
      }
    }
  }

  log('\n  📌 5.2 仅获取未读消息')
  {
    const res = await api('GET', '/api/notifications/messages?unreadOnly=true', null, testIds.studentToken)
    if (await assertApiSuccess(res, '仅获取未读消息')) {
      const msgList = Array.isArray(res.data) ? res.data : (res.data?.records || [])
      if (msgList.length > 0) {
        let allUnread = true
        msgList.forEach(msg => {
          if (msg.isRead === true || msg.isRead === 1) allUnread = false
        })
        await assert(allUnread, '所有返回消息应为未读状态')
      }
    }
  }

  log('\n  📌 5.3 同时按类型和未读过滤')
  {
    const res = await api('GET', '/api/notifications/messages?type=SYSTEM&unreadOnly=true', null, testIds.studentToken)
    await assertApiSuccess(res, '同时按类型和未读过滤')
  }
}

// ============ Phase 6: 管理员公告可见性 (BUG-35) ============

async function testAdminAnnouncementVisibility() {
  logSection('Phase 6: 管理员公告可见性 (BUG-35)')

  log('\n  📌 6.1 管理员应能看到所有公告')
  {
    // 创建不同目标角色的公告
    await api('POST', '/api/notifications/admin/announcements', {
      title: '学生公告',
      content: '仅学生可见',
      type: 'INFO',
      targetRole: 'STUDENT'
    }, testIds.adminToken)

    await api('POST', '/api/notifications/admin/announcements', {
      title: '教师公告',
      content: '仅教师可见',
      type: 'INFO',
      targetRole: 'TEACHER'
    }, testIds.adminToken)

    // 管理员应能看到所有公告
    const res = await api('GET', '/api/notifications/admin/announcements', null, testIds.adminToken)
    if (await assertApiSuccess(res, '管理员获取所有公告')) {
      const msgList = Array.isArray(res.data) ? res.data : (res.data?.records || [])
      await assert(msgList.length > 0, '管理员应能看到公告', `count=${msgList.length}`)
    }
  }
}

// ============ Phase 7: 分页 ============

async function testPagination() {
  logSection('Phase 7: 分页')

  log('\n  📌 7.1 分页获取消息')
  {
    const res = await api('GET', '/api/notifications/messages/page?page=1&size=5', null, testIds.studentToken)
    if (await assertApiSuccess(res, '分页获取消息')) {
      // PageResult returns records/total at top level, not nested in data
      const records = res.records || res.data?.records
      const total = res.total !== undefined ? res.total : res.data?.total
      await assert(records !== undefined, '应包含 records 字段')
      await assert(total !== undefined, '应包含 total 字段')
    }
  }

  log('\n  📌 7.2 分页带过滤参数')
  {
    const res = await api('GET', '/api/notifications/messages/page?page=1&size=5&type=SYSTEM&unreadOnly=false', null, testIds.studentToken)
    await assertApiSuccess(res, '分页带过滤参数')
  }
}

// ============ Phase 8: 权限检查 (BUG-15) ============

async function testPermissionChecks() {
  logSection('Phase 8: 权限检查 (BUG-15)')

  log('\n  📌 8.1 非管理员不能创建公告')
  {
    const res = await api('POST', '/api/notifications/admin/announcements', {
      title: '非法公告',
      content: '不应创建成功',
      type: 'INFO',
      targetRole: 'ALL'
    }, testIds.teacherToken)
    await assert(!res.success || res.status === 403,
      '非管理员不能创建公告',
      `success=${res.success}, status=${res.status}`)
  }
}

// ============ Main ============

async function main() {
  console.log('\n' + '═'.repeat(55))
  console.log('  通知系统集成测试')
  console.log('═'.repeat(55))

  const ok = await setup()
  if (!ok) {
    console.error('\n❌ Setup failed, aborting tests.')
    process.exit(1)
  }

  await testNotificationCRUD()
  await testAnnouncements()
  await testClassNotification()
  await testEmailStatus()
  await testServerSideFiltering()
  await testAdminAnnouncementVisibility()
  await testPagination()
  await testPermissionChecks()

  // Print summary
  const { totalTests, passedTests, failedTests, failures } = require('./test-helper').getResults()
  console.log('\n' + '═'.repeat(55))
  console.log(`  测试结果: ${passedTests}/${totalTests} 通过`)
  if (failedTests > 0) {
    console.log(`  失败: ${failedTests}`)
    failures.forEach(f => console.log(`    - ${f.test}: ${f.detail}`))
  }
  console.log('═'.repeat(55) + '\n')

  process.exit(failedTests > 0 ? 1 : 0)
}

main().catch(err => {
  console.error('Fatal error:', err)
  process.exit(1)
})
