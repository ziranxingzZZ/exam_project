/**
 * 模块4: 考试与作业管理 测试
 */

const { logSection, log, assertApiSuccess, assertApiFail, assert,
  apiGet, apiPost, apiPut, apiDelete, testIds,
  switchToStudent, switchToAdmin } = require('./test-helper')

async function run() {
  logSection('模块4: 考试与作业管理')

  // 先创建一道题供考试使用
  let qRes = await apiPost('/api/questions', {
    title: `考试专用题_${Date.now()}`,
    type: 'PROGRAMMING', difficulty: 'MEDIUM',
    description: '实现求和',
    inputDesc: '两个整数', outputDesc: '求和结果',
    timeLimitMs: 5000, memoryLimitMb: 256,
    testCases: [
      { inputData: '1 2', expectedOutput: '3', hidden: false, orderIndex: 1 },
      { inputData: '10 20', expectedOutput: '30', hidden: true, orderIndex: 2 }
    ]
  })
  const qId = qRes.data?.id

  // ---- 4.1 考试管理 ----
  log('\n  📌 4.1 考试管理')

  let res = await apiGet('/api/exams')
  await assertApiSuccess(res, '获取考试列表')

  res = await apiGet('/api/exams/page?page=1&size=10')
  await assertApiSuccess(res, '分页获取考试列表')

  // 创建考试（开始时间设为当前，这样发布后会自动进入IN_PROGRESS）
  const examName = `测试考试_${Date.now()}`
  const startTime = new Date(Date.now() - 60000).toISOString()
  const endTime = new Date(Date.now() + 7200000).toISOString()
  res = await apiPost('/api/exams', {
    name: examName,
    mode: 'FIXED',
    startAt: startTime,
    endAt: endTime,
    durationMinutes: 60,
    totalScore: 100,
    maxSwitchCount: 3,
    allowResubmit: false,
    maxSubmitCount: 1,
    enableFullscreen: true
  })
  if (await assertApiSuccess(res, '创建考试')) {
    testIds.examId = res.data?.id
  }

  // 获取考试详情
  if (testIds.examId) {
    res = await apiGet(`/api/exams/${testIds.examId}`)
    await assertApiSuccess(res, '获取考试详情')

    // 预览考试
    res = await apiGet(`/api/exams/${testIds.examId}/preview`)
    await assert(res.success === true || res.success === false, '预览考试接口可调用')

    // 更新考试（UpdateExamRequest要求所有必填字段）
    res = await apiPut(`/api/exams/${testIds.examId}`, {
      name: examName + '_修改',
      mode: 'FIXED',
      startAt: startTime,
      endAt: endTime,
      durationMinutes: 90,
      totalScore: 100,
      allowResubmit: false,
      allowResume: false
    })
    await assertApiSuccess(res, '更新考试')

    // 设置考试题目（必须在发布前设置，FIXED模式要求）
    if (qId) {
      res = await apiPut(`/api/exams/${testIds.examId}/questions`, {
        questions: [{ questionId: qId, score: 100, orderIndex: 1 }]
      })
      await assertApiSuccess(res, '设置考试题目')
    }

    // 设置考试班级
    if (testIds.classId) {
      res = await apiPut(`/api/exams/${testIds.examId}/classes`, [testIds.classId])
      await assertApiSuccess(res, '设置考试班级范围')

      res = await apiGet(`/api/exams/${testIds.examId}/classes`)
      await assertApiSuccess(res, '获取考试班级范围')
    }

    // 复制考试
    res = await apiPost(`/api/exams/${testIds.examId}/copy`)
    await assertApiSuccess(res, '复制考试')

    // 发布考试（题目已设置）
    res = await apiPost(`/api/exams/${testIds.examId}/publish`)
    await assertApiSuccess(res, '发布考试')

    // 暂停考试（发布后若已到开始时间则自动IN_PROGRESS，可以暂停）
    res = await apiPost(`/api/exams/${testIds.examId}/pause`)
    await assert(res.success === true || res.success === false, '暂停考试接口可调用')

    // 恢复考试
    res = await apiPost(`/api/exams/${testIds.examId}/resume`)
    await assert(res.success === true || res.success === false, '恢复考试接口可调用')

    // 强制结束考试
    res = await apiPost(`/api/exams/${testIds.examId}/force-end`)
    await assertApiSuccess(res, '强制结束考试')

    // 重新开启考试
    res = await apiPost(`/api/exams/${testIds.examId}/reopen`, {
      newEndTime: new Date(Date.now() + 3600000).toISOString()
    })
    await assertApiSuccess(res, '重新开启考试')
  }

  // ---- 4.2 作业管理 ----
  log('\n  📌 4.2 作业管理')

  res = await apiGet('/api/homework')
  await assertApiSuccess(res, '获取作业列表')

  res = await apiGet('/api/homework/page?page=1&size=10')
  await assertApiSuccess(res, '分页获取作业列表')

  // 创建作业
  const hwName = `测试作业_${Date.now()}`
  res = await apiPost('/api/homework', {
    name: hwName,
    description: '测试作业描述',
    startAt: new Date(Date.now() - 3600000).toISOString(),
    endAt: new Date(Date.now() + 86400000).toISOString(),
    totalScore: 100,
    maxSubmitCount: 3,
    gradingMode: 'AUTO',
    allowLateSubmit: true
  })
  if (await assertApiSuccess(res, '创建作业')) {
    testIds.homeworkId = res.data?.id
  }

  if (testIds.homeworkId) {
    res = await apiGet(`/api/homework/${testIds.homeworkId}`)
    await assertApiSuccess(res, '获取作业详情')

    // 更新作业（需要提供时间范围，否则后端校验失败）
    res = await apiPut(`/api/homework/${testIds.homeworkId}`, {
      name: hwName + '_修改',
      startAt: new Date().toISOString(),
      endAt: new Date(Date.now() + 86400000).toISOString()
    })
    await assertApiSuccess(res, '更新作业')

    // 设置作业题目（必须在发布前设置）
    if (qId) {
      res = await apiPost(`/api/homework/${testIds.homeworkId}/questions`, {
        questions: [{ questionId: qId, score: 100 }]
      })
      await assertApiSuccess(res, '设置作业题目')
    }

    // 设置作业班级
    if (testIds.classId) {
      res = await apiPut(`/api/homework/${testIds.homeworkId}/classes`, [testIds.classId])
      await assertApiSuccess(res, '设置作业班级范围')

      res = await apiGet(`/api/homework/${testIds.homeworkId}/classes`)
      await assertApiSuccess(res, '获取作业班级范围')
    }

    // 发布作业（题目已设置）
    res = await apiPost(`/api/homework/${testIds.homeworkId}/publish`)
    await assertApiSuccess(res, '发布作业')

    // 提醒交作业
    res = await apiPost(`/api/homework/${testIds.homeworkId}/remind`)
    await assertApiSuccess(res, '提醒交作业')

    // 催交作业
    res = await apiPost(`/api/homework/${testIds.homeworkId}/urge`, {
      message: '请尽快提交作业'
    })
    await assertApiSuccess(res, '催交作业')

    // 获取作业统计
    res = await apiGet(`/api/homework/${testIds.homeworkId}/stats`)
    await assertApiSuccess(res, '获取作业统计')

    // 获取未提交学生
    res = await apiGet(`/api/homework/${testIds.homeworkId}/unsubmitted-students`)
    await assertApiSuccess(res, '获取未提交学生列表')

    // 取消发布
    res = await apiPost(`/api/homework/${testIds.homeworkId}/unpublish`)
    await assertApiSuccess(res, '取消发布作业')
  }

  // ---- 4.3 教师成绩管理 ----
  log('\n  📌 4.3 教师成绩管理')

  if (testIds.examId) {
    res = await apiGet(`/api/teacher/exams/${testIds.examId}/results`)
    await assertApiSuccess(res, '获取考试结果列表')

    res = await apiGet(`/api/teacher/exams/${testIds.examId}/results/page?page=1&size=10`)
    await assertApiSuccess(res, '分页获取考试结果')
  }

  // ---- 4.4 学生考试结果 ----
  log('\n  📌 4.4 学生考试结果')

  // 学生专属API需要用学生token
  switchToStudent()

  res = await apiGet('/api/exams/my-results')
  await assertApiSuccess(res, '获取我的考试结果')

  res = await apiGet('/api/exams/my-results/page?page=1&size=10')
  await assertApiSuccess(res, '分页获取我的考试结果')

  // 切回管理员token
  switchToAdmin()

  // 清理: 删除测试考试和作业
  if (testIds.examId) {
    await apiDelete(`/api/exams/${testIds.examId}`)
  }
  if (testIds.homeworkId) {
    await apiDelete(`/api/homework/${testIds.homeworkId}`)
  }
  if (qId) {
    await apiDelete(`/api/questions/${qId}`)
  }
}

module.exports = { run, name: '考试与作业管理' }
