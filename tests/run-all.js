/**
 * 考试平台全模块集成测试 - 主入口
 * 运行方式: node tests/run-all.js
 */

const { logSection, log, getResults } = require('./test-helper')
const module1 = require('./test-module1-user')
const module2 = require('./test-module2-course')
const module3 = require('./test-module3-question')
const module4 = require('./test-module4-exam')
const module5 = require('./test-module5-judge')
const { testMonitoring, testAnalytics, testWrongQuestions,
  testNotifications, testSystemManagement } = require('./test-module6-10')

async function main() {
  console.log('\n' + '█'.repeat(60))
  console.log('  考试平台 - 全模块 API 集成测试')
  console.log('  ' + new Date().toLocaleString('zh-CN'))
  console.log('█'.repeat(60))

  const modules = [
    { name: '模块1: 用户与权限管理', fn: module1.run },
    { name: '模块2: 课程与班级管理', fn: module2.run },
    { name: '模块3: 题库管理', fn: module3.run },
    { name: '模块4: 考试与作业管理', fn: module4.run },
    { name: '模块5: 代码判题与调试', fn: module5.run },
    { name: '模块6: 考试监控与防作弊', fn: testMonitoring },
    { name: '模块7: 学情统计与分析', fn: testAnalytics },
    { name: '模块8: 错题本与个性化练习', fn: testWrongQuestions },
    { name: '模块9: 消息通知与提醒', fn: testNotifications },
    { name: '模块10: 系统管理与数据安全', fn: testSystemManagement }
  ]

  for (const mod of modules) {
    try {
      await mod.fn()
    } catch (e) {
      log('💥', `${mod.name} 测试异常: ${e.message}`)
    }
  }

  // 输出汇总
  const { totalTests, passedTests, failedTests, failures } = getResults()

  console.log('\n' + '█'.repeat(60))
  console.log('  测试结果汇总')
  console.log('█'.repeat(60))
  console.log(`  总测试数: ${totalTests}`)
  console.log(`  通过: ${passedTests} ✅`)
  console.log(`  失败: ${failedTests} ❌`)
  console.log(`  通过率: ${totalTests > 0 ? ((passedTests / totalTests) * 100).toFixed(1) : 0}%`)

  if (failures.length > 0) {
    console.log('\n  失败详情:')
    failures.forEach((f, i) => {
      console.log(`  ${i + 1}. ${f.test}`)
      if (f.detail) console.log(`     ${f.detail}`)
    })
  }

  console.log('\n' + '█'.repeat(60))

  process.exit(failedTests > 0 ? 1 : 0)
}

main().catch(e => {
  console.error('测试运行失败:', e)
  process.exit(1)
})
