/**
 * 模块3: 题库管理 测试
 */

const { logSection, log, assertApiSuccess, assertApiFail, assert,
  apiGet, apiPost, apiPut, apiDelete, testIds } = require('./test-helper')

async function run() {
  logSection('模块3: 题库管理')

  // ---- 3.1 题目CRUD ----
  log('\n  📌 3.1 题目CRUD')

  let res = await apiGet('/api/questions')
  await assertApiSuccess(res, '获取题目列表')

  res = await apiGet('/api/questions/page?page=1&size=10')
  await assertApiSuccess(res, '分页获取题目列表')

  // 创建编程题
  res = await apiPost('/api/questions', {
    title: `测试编程题_${Date.now()}`,
    type: 'PROGRAMMING',
    difficulty: 'MEDIUM',
    description: '实现一个求和函数',
    inputDesc: '两个整数a和b',
    outputDesc: 'a和b的和',
    timeLimitMs: 5000,
    memoryLimitMb: 256,
    testCases: [
      { inputData: '1 2', expectedOutput: '3', hidden: false, orderIndex: 1 },
      { inputData: '10 20', expectedOutput: '30', hidden: true, orderIndex: 2 }
    ],
    sampleInput: '1 2',
    sampleOutput: '3'
  })
  if (await assertApiSuccess(res, '创建编程题')) {
    testIds.questionId = res.data?.id
  }

  // 创建选择题
  res = await apiPost('/api/questions', {
    title: `测试选择题_${Date.now()}`,
    type: 'SINGLE_CHOICE',
    difficulty: 'EASY',
    description: '以下哪个是Java的关键字?',
    timeLimitMs: 5000,
    memoryLimitMb: 256,
    choiceOptionsJson: JSON.stringify([
      { label: 'A', content: 'class' },
      { label: 'B', content: 'main' },
      { label: 'C', content: 'String' },
      { label: 'D', content: 'System' }
    ]),
    choiceCorrectOption: 'A'
  })
  await assertApiSuccess(res, '创建选择题')

  // 获取题目详情
  if (testIds.questionId) {
    res = await apiGet(`/api/questions/${testIds.questionId}`)
    await assertApiSuccess(res, '获取题目详情')

    // 更新题目（UpdateQuestionRequest要求所有必填字段）
    res = await apiPut(`/api/questions/${testIds.questionId}`, {
      title: '测试编程题_修改',
      description: '实现一个求和函数_修改',
      type: 'PROGRAMMING',
      difficulty: 'HARD',
      timeLimitMs: 5000,
      memoryLimitMb: 256
    })
    await assertApiSuccess(res, '更新题目')

    // 发布题目
    res = await apiPost(`/api/questions/${testIds.questionId}/publish`)
    await assertApiSuccess(res, '发布题目')
  }

  // ---- 3.2 题目搜索与筛选 ----
  log('\n  📌 3.2 题目搜索与筛选')

  res = await apiGet('/api/questions/search?keyword=测试&type=PROGRAMMING&difficulty=MEDIUM')
  await assertApiSuccess(res, '多维度搜索题目')

  res = await apiGet('/api/questions/search?keyword=Java')
  await assertApiSuccess(res, '关键词搜索题目')

  // ---- 3.3 测试用例管理 ----
  log('\n  📌 3.3 测试用例管理')

  if (testIds.questionId) {
    res = await apiGet(`/api/questions/${testIds.questionId}/testcases`)
    await assertApiSuccess(res, '获取题目测试用例')

    res = await apiGet(`/api/questions/${testIds.questionId}/public-testcases`)
    await assertApiSuccess(res, '获取公开测试用例')

    // 添加测试用例
    res = await apiPut(`/api/questions/${testIds.questionId}/testcases`, [{
      inputData: '1 2', expectedOutput: '3', hidden: false, orderIndex: 1
    }, {
      inputData: '10 20', expectedOutput: '30', hidden: true, orderIndex: 2
    }])
    await assertApiSuccess(res, '更新测试用例')
  }

  // ---- 3.4 题目解析 ----
  log('\n  📌 3.4 题目解析')

  if (testIds.questionId) {
    res = await apiPut(`/api/questions/${testIds.questionId}/explanation`, {
      explanation: '这是测试题目的解析说明'
    })
    await assertApiSuccess(res, '更新题目解析')
  }

  // ---- 3.5 题目收藏 ----
  log('\n  📌 3.5 题目收藏')

  if (testIds.questionId) {
    res = await apiPost(`/api/questions/${testIds.questionId}/favorite`)
    await assertApiSuccess(res, '收藏题目')

    res = await apiGet(`/api/questions/${testIds.questionId}/favorite`)
    await assertApiSuccess(res, '检查收藏状态')

    res = await apiGet('/api/questions/favorites')
    await assertApiSuccess(res, '获取收藏题目列表')

    res = await apiDelete(`/api/questions/${testIds.questionId}/favorite`)
    await assertApiSuccess(res, '取消收藏题目')
  }

  // ---- 3.6 题目共享 ----
  log('\n  📌 3.6 题目共享')

  if (testIds.questionId) {
    res = await apiGet('/api/questions/shared')
    await assertApiSuccess(res, '获取共享题目列表')

    res = await apiGet('/api/questions/shared/my')
    await assertApiSuccess(res, '获取我的共享题目')
  }

  // ---- 3.7 题解管理 ----
  log('\n  📌 3.7 题解管理')

  if (testIds.questionId) {
    res = await apiGet(`/api/questions/${testIds.questionId}/solutions`)
    await assertApiSuccess(res, '获取题目题解列表')

    res = await apiPost(`/api/questions/${testIds.questionId}/solutions`, {
      solutionName: '测试题解', explanation: '这是题解内容',
      languageId: 62,
      sourceCode: 'public class Solution { public int sum(int a, int b) { return a + b; } }',
      isPrimary: true
    })
    let solutionId = null
    if (await assertApiSuccess(res, '添加题解')) {
      solutionId = res.data?.id
    }

    if (solutionId) {
      res = await apiPut(`/api/questions/solutions/${solutionId}`, {
        solutionName: '测试题解_修改', explanation: '修改后的题解'
      })
      await assertApiSuccess(res, '更新题解')

      res = await apiPut(`/api/questions/solutions/${solutionId}/primary`)
      await assertApiSuccess(res, '设为主要题解')

      res = await apiDelete(`/api/questions/solutions/${solutionId}`)
      await assertApiSuccess(res, '删除题解')
    }
  }

  // ---- 3.8 批量操作 ----
  log('\n  📌 3.8 批量操作')

  if (testIds.questionId) {
    res = await apiPut('/api/questions/batch/publish', [testIds.questionId])
    await assertApiSuccess(res, '批量发布题目')

    res = await apiPost('/api/questions/export', [testIds.questionId])
    await assert(res.status !== 500, '导出题目接口可调用')

    res = await apiDelete('/api/questions/batch', [testIds.questionId])
    await assertApiSuccess(res, '批量删除题目')
  }
}

module.exports = { run, name: '题库管理' }
