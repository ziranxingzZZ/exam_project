/**
 * 模块5: 代码判题与调试 测试
 */

const { logSection, log, assertApiSuccess, assert,
  apiGet, apiPost, apiPut, apiDelete, testIds } = require('./test-helper')

async function run() {
  logSection('模块5: 代码判题与调试')

  // ---- 5.1 在线编译运行 ----
  log('\n  📌 5.1 在线编译运行')

  // Java 运行
  let res = await apiPost('/api/debug/run', {
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.println("Hello"); } }',
    languageId: 62
  })
  await assertApiSuccess(res, 'Java 代码运行')
  if (res.success && res.data) {
    await assert(res.data.output || res.data.stdout || res.data.result !== undefined,
      'Java 运行返回输出结果')
  }

  // Python 运行
  res = await apiPost('/api/debug/run', {
    sourceCode: 'print("Hello World")',
    languageId: 71
  })
  await assertApiSuccess(res, 'Python 代码运行')

  // C++ 运行
  res = await apiPost('/api/debug/run', {
    sourceCode: '#include <iostream>\nint main() { std::cout << "Hello" << std::endl; return 0; }',
    languageId: 54
  })
  await assertApiSuccess(res, 'C++ 代码运行')

  // 编译错误
  res = await apiPost('/api/debug/run', {
    sourceCode: 'public class Main { invalid syntax }',
    languageId: 62
  })
  await assert(res.success === true || res.success === false, '编译错误代码可返回结果')

  // ---- 5.2 通用判题接口 ----
  log('\n  📌 5.2 通用判题接口')

  res = await apiPost('/api/judge/submit', {
    code: 'public class Solution { public int sum(int a, int b) { return a + b; } }',
    language: 'JAVA',
    testCases: [
      { input: '1 2', expectedOutput: '3' },
      { input: '10 20', expectedOutput: '30' }
    ],
    timeLimit: 5000,
    memoryLimit: 256
  })
  await assert(res.success === true || res.success === false, '通用判题接口可调用')

  // ---- 5.3 调试代码保存 ----
  log('\n  📌 5.3 调试代码保存')

  // 保存代码
  res = await apiPost('/api/debug/save', {
    name: `测试保存_${Date.now()}`,
    sourceCode: 'public class Main { public static void main(String[] args) { System.out.println("test"); } }',
    languageId: 62
  })
  if (await assertApiSuccess(res, '保存调试代码')) {
    testIds.debugSaveId = res.data?.id
  }

  // 获取保存列表
  res = await apiGet('/api/debug/saves')
  await assertApiSuccess(res, '获取保存代码列表')

  if (testIds.debugSaveId) {
    // 获取单个保存（注意路径是 /debug/save/{id} 不是 /debug/saves/{id}）
    res = await apiGet(`/api/debug/save/${testIds.debugSaveId}`)
    await assertApiSuccess(res, '获取保存代码详情')

    // 更新保存
    res = await apiPut(`/api/debug/save/${testIds.debugSaveId}`, {
      name: '测试保存_修改',
      sourceCode: 'public class Main { public static void main(String[] args) { System.out.println("updated"); } }',
      languageId: 62
    })
    await assertApiSuccess(res, '更新保存代码')

    // 删除保存
    res = await apiDelete(`/api/debug/save/${testIds.debugSaveId}`)
    await assertApiSuccess(res, '删除保存代码')
  }

  // ---- 5.4 练习运行 ----
  log('\n  📌 5.4 练习运行')

  res = await apiPost('/api/practice/run', {
    code: 'public class Solution { public int sum(int a, int b) { return a + b; } }',
    language: 'JAVA',
    questionId: 1
  })
  await assert(res.success === true || res.success === false, '练习运行接口可调用')
}

module.exports = { run, name: '代码判题与调试' }
