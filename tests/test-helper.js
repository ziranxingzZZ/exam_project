/**
 * 考试平台 API 集成测试框架
 * 使用 Node.js 原生 fetch 测试后端 API 接口
 */

const BASE_URL = process.env.API_BASE_URL || 'http://localhost:18081'

// ============ 测试工具 ============

let totalTests = 0
let passedTests = 0
let failedTests = 0
const failures = []

function log(emoji, msg) {
  console.log(`${emoji} ${msg}`)
}

function logSection(title) {
  console.log(`\n${'='.repeat(60)}`)
  console.log(`  ${title}`)
  console.log(`${'='.repeat(60)}`)
}

async function assert(condition, testName, detail = '') {
  totalTests++
  if (condition) {
    passedTests++
    log('  ✅', testName)
  } else {
    failedTests++
    failures.push({ test: testName, detail })
    log('  ❌', testName + (detail ? ` — ${detail}` : ''))
  }
}

async function assertApiSuccess(res, testName) {
  totalTests++
  if (res.success === true) {
    passedTests++
    log('  ✅', testName)
    return true
  } else {
    failedTests++
    const detail = res.message || JSON.stringify(res).substring(0, 100)
    failures.push({ test: testName, detail })
    log('  ❌', `${testName} — ${detail}`)
    return false
  }
}

async function assertApiFail(res, testName) {
  totalTests++
  if (res.success === false) {
    passedTests++
    log('  ✅', testName)
    return true
  } else {
    failedTests++
    failures.push({ test: testName, detail: 'Expected failure but got success' })
    log('  ❌', testName)
    return false
  }
}

// ============ HTTP 请求封装 ============

let authToken = ''
let authHeaders = {}

function setToken(token) {
  authToken = token
  authHeaders = { 'Authorization': `Bearer ${token}` }
}

function switchToStudent() {
  if (testIds.studentToken) {
    setToken(testIds.studentToken)
  }
}

function switchToAdmin() {
  if (testIds.adminToken) {
    setToken(testIds.adminToken)
  }
}

function switchToTeacher() {
  if (testIds.teacherToken) {
    setToken(testIds.teacherToken)
  }
}

async function apiGet(path, useAuth = true) {
  try {
    const res = await fetch(`${BASE_URL}${path}`, {
      method: 'GET',
      headers: { 'Content-Type': 'application/json', ...(useAuth ? authHeaders : {}) }
    })
    return await res.json()
  } catch (e) {
    return { success: false, message: e.message }
  }
}

async function apiPost(path, body, useAuth = true) {
  try {
    const res = await fetch(`${BASE_URL}${path}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...(useAuth ? authHeaders : {}) },
      body: JSON.stringify(body)
    })
    return await res.json()
  } catch (e) {
    return { success: false, message: e.message }
  }
}

async function apiPut(path, body, useAuth = true) {
  try {
    const res = await fetch(`${BASE_URL}${path}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json', ...(useAuth ? authHeaders : {}) },
      body: JSON.stringify(body)
    })
    return await res.json()
  } catch (e) {
    return { success: false, message: e.message }
  }
}

async function apiDelete(path, bodyOrUseAuth = true, useAuth = true) {
  try {
    const hasBody = bodyOrUseAuth !== true && bodyOrUseAuth !== false && bodyOrUseAuth !== undefined
    const opts = {
      method: 'DELETE',
      headers: { 'Content-Type': 'application/json', ...((hasBody ? useAuth : bodyOrUseAuth !== false) ? authHeaders : {}) }
    }
    if (hasBody) {
      opts.body = JSON.stringify(bodyOrUseAuth)
    }
    const res = await fetch(`${BASE_URL}${path}`, opts)
    return await res.json()
  } catch (e) {
    return { success: false, message: e.message }
  }
}

async function apiUpload(path, formData, useAuth = true) {
  try {
    const res = await fetch(`${BASE_URL}${path}`, {
      method: 'POST',
      headers: { ...(useAuth ? authHeaders : {}) },
      body: formData
    })
    return await res.json()
  } catch (e) {
    return { success: false, message: e.message }
  }
}

// ============ 测试数据存储 ============

const testIds = {
  userId: null,
  studentUserId: null,
  courseId: null,
  classId: null,
  questionId: null,
  examId: null,
  homeworkId: null,
  debugSaveId: null,
  announcementId: null,
  studentToken: null,
  teacherToken: null,
  adminToken: null
}

// ============ 导出 ============

module.exports = {
  BASE_URL,
  log, logSection,
  assert, assertApiSuccess, assertApiFail,
  apiGet, apiPost, apiPut, apiDelete, apiUpload,
  setToken, authToken, authHeaders,
  switchToStudent, switchToAdmin, switchToTeacher,
  testIds,
  getResults: () => ({ totalTests, passedTests, failedTests, failures })
}
