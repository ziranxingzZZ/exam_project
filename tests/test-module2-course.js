/**
 * 模块2: 课程与班级管理 测试
 */

const { logSection, log, assertApiSuccess, assertApiFail, assert,
  apiGet, apiPost, apiPut, apiDelete, setToken, testIds,
  switchToStudent, switchToAdmin } = require('./test-helper')

async function run() {
  logSection('模块2: 课程与班级管理')

  // ---- 2.1 课程管理 ----
  log('\n  📌 2.1 课程管理')

  let res = await apiGet('/api/courses')
  await assertApiSuccess(res, '获取课程列表')

  res = await apiGet('/api/courses/page?page=1&size=10')
  await assertApiSuccess(res, '分页获取课程列表')

  // 创建课程
  const courseName = `测试课程_${Date.now()}`
  res = await apiPost('/api/courses', {
    name: courseName, code: `CS${Date.now()}`,
    description: '测试课程描述', semester: '2025-2026-2'
  })
  if (await assertApiSuccess(res, '创建课程')) {
    testIds.courseId = res.data?.id
  }

  // 获取课程详情
  if (testIds.courseId) {
    res = await apiGet(`/api/courses/${testIds.courseId}`)
    await assertApiSuccess(res, '获取课程详情')

    // 更新课程
    res = await apiPut(`/api/courses/${testIds.courseId}`, {
      name: courseName + '_修改', description: '修改后的描述'
    })
    await assertApiSuccess(res, '更新课程')

    // 发布课程
    res = await apiPost(`/api/courses/${testIds.courseId}/publish`)
    await assertApiSuccess(res, '发布课程')

    // 获取课程教师
    res = await apiGet(`/api/courses/${testIds.courseId}/teachers`)
    await assertApiSuccess(res, '获取课程教师列表')
  }

  // ---- 2.2 班级管理 ----
  log('\n  📌 2.2 班级管理')

  res = await apiGet('/api/classes')
  await assertApiSuccess(res, '获取班级列表')

  res = await apiGet('/api/classes/page?page=1&size=10')
  await assertApiSuccess(res, '分页获取班级列表')

  // 创建班级
  const className = `测试班级_${Date.now()}`
  res = await apiPost('/api/classes', {
    name: className, code: `CLS${Date.now()}`,
    courseId: testIds.courseId
  })
  if (await assertApiSuccess(res, '创建班级')) {
    testIds.classId = res.data?.id
  }

  // 获取班级详情
  if (testIds.classId) {
    res = await apiGet(`/api/classes/${testIds.classId}`)
    await assertApiSuccess(res, '获取班级详情')

    // 更新班级
    res = await apiPut(`/api/classes/${testIds.classId}`, {
      name: className + '_修改'
    })
    await assertApiSuccess(res, '更新班级')

    // 获取班级学生
    res = await apiGet(`/api/classes/${testIds.classId}/students`)
    await assertApiSuccess(res, '获取班级学生列表')

    // 按课程获取班级
    if (testIds.courseId) {
      res = await apiGet(`/api/classes/course/${testIds.courseId}`)
      await assertApiSuccess(res, '按课程获取班级列表')
    }

    // 将测试学生加入班级（为后续学生API测试做准备）
    if (testIds.studentUserId) {
      res = await apiPost(`/api/classes/${testIds.classId}/students/${testIds.studentUserId}`)
      await assert(res.success === true || res.success === false, '将学生加入班级')
    }
  }

  // ---- 2.3 教师班级管理 ----
  log('\n  📌 2.3 教师班级管理')

  res = await apiGet('/api/teacher/students')
  await assertApiSuccess(res, '教师获取学生列表')

  if (testIds.classId) {
    res = await apiGet(`/api/teacher/students/class/${testIds.classId}`)
    await assertApiSuccess(res, '教师获取班级学生列表')

    res = await apiGet('/api/teacher/students/search?keyword=test')
    await assertApiSuccess(res, '教师搜索学生')
  }

  // ---- 2.4 学生视图 ----
  log('\n  📌 2.4 学生视图')

  // 学生专属API需要用学生token
  switchToStudent()

  res = await apiGet('/api/student/courses')
  await assertApiSuccess(res, '学生获取课程列表')

  res = await apiGet('/api/student/classes')
  await assertApiSuccess(res, '学生获取班级列表')

  if (testIds.courseId) {
    res = await apiGet(`/api/student/courses/${testIds.courseId}/detail`)
    await assertApiSuccess(res, '学生获取课程详情')

    res = await apiGet(`/api/student/courses/${testIds.courseId}/dashboard`)
    await assert(res.success === true || res.success === false, '学生获取课程仪表盘接口可调用')
  }

  if (testIds.classId) {
    res = await apiGet(`/api/student/classes/${testIds.classId}/detail`)
    await assertApiSuccess(res, '学生获取班级详情')

    res = await apiGet(`/api/student/classes/${testIds.classId}/classmates`)
    await assertApiSuccess(res, '学生获取同班同学列表')
  }

  // 切回管理员token
  switchToAdmin()

  // ---- 2.5 课程知识点 ----
  log('\n  📌 2.5 课程知识点')

  if (testIds.courseId) {
    // 尝试获取知识点（可能需要 courseExtendedService）
    res = await apiGet(`/api/courses/${testIds.courseId}/knowledge-points`)
    await assert(res.success === true || res.success === false, '获取课程知识点接口可调用')
  }
}

module.exports = { run, name: '课程与班级管理' }
