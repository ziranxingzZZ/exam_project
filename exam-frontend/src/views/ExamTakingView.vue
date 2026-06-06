<template>
  <div class="exam-taking-view" :class="{ 'fullscreen': isFullscreen }">
    <div class="loading" v-if="loading">
      <el-icon class="is-loading" :size="50"><Loading /></el-icon>
      <p>正在加载...</p>
    </div>

    <div class="error" v-else-if="error">
      <el-result icon="error" title="加载失败">
        <template #sub-title>
          <p>{{ error }}</p>
        </template>
        <template #extra>
          <el-button type="primary" @click="loadExam">重试</el-button>
          <el-button @click="goBack">返回</el-button>
        </template>
      </el-result>
    </div>

    <div v-else-if="examInfo" class="exam-container">
      <!-- 考试开始说明 -->
      <el-dialog v-model="showExamIntro" title="考试说明" width="600px" :close-on-click-modal="false" :close-on-press-escape="false">
        <div class="exam-intro">
          <h3>{{ examInfo.name }}</h3>
          <el-divider />
          <div class="intro-item">
            <el-icon><Timer /></el-icon>
            <span>考试时长：{{ examInfo.durationMinutes }} 分钟</span>
          </div>
          <div class="intro-item">
            <el-icon><Document /></el-icon>
            <span>题目数量：{{ totalQuestions }} 题</span>
          </div>
          <div class="intro-item">
            <el-icon><Document /></el-icon>
            <span>总分：{{ examInfo.totalScore }} 分</span>
          </div>
          <el-divider />
          <div class="anti-cheat-rules" v-if="examInfo.enableFullscreen !== false || examInfo.maxSwitchCount">
            <h4><el-icon><Warning /></el-icon> 防作弊规则</h4>
            <ul>
              <li v-if="examInfo.enableFullscreen !== false">
                <el-icon><FullScreen /></el-icon>
                考试期间将强制全屏，请勿退出全屏模式
              </li>
              <li v-if="examInfo.maxSwitchCount">
                <el-icon><Monitor /></el-icon>
                切屏次数限制：<strong>{{ examInfo.maxSwitchCount || 3 }} 次</strong>
                <span v-if="examInfo.autoSubmitOnViolation" class="warning-text">（超限将自动交卷）</span>
              </li>
              <li>
                <el-icon><DocumentCopy /></el-icon>
                考试期间禁止复制粘贴
              </li>
            </ul>
          </div>
          <el-divider />
          <p class="intro-tip">
            <el-icon class="warning-icon"><Warning /></el-icon>
            请仔细阅读题目，合理安排时间。考试期间请勿刷新页面，以免丢失答题记录。
          </p>
        </div>
        <template #footer>
          <el-button type="primary" @click="startExam">开始考试</el-button>
        </template>
      </el-dialog>

      <!-- 主考试界面 -->
      <div v-if="!showExamIntro" class="exam-main">
        <!-- 考试暂停遮罩 -->
        <div v-if="isExamPaused" class="exam-paused-overlay">
          <div class="paused-content">
            <el-icon :size="64" class="paused-warning-icon"><Warning /></el-icon>
            <h2>考试已暂停</h2>
            <p>{{ pauseReason }}</p>
            <p class="paused-tip">请耐心等待，考试恢复后将继续计时</p>
          </div>
        </div>
        <!-- 顶部栏 -->
        <div class="exam-header-bar">
          <div class="header-left">
            <h2>{{ examInfo.name }}</h2>
          </div>
          <div class="header-center">
            <div class="timer-display" :class="{ 'warning': isTimeWarning, 'danger': isTimeDanger }">
              <el-icon><Timer /></el-icon>
              <span>{{ remainingTime }}</span>
            </div>
          </div>
          <div class="header-right">
            <div v-if="maxSwitchCount > 0" class="switch-counter">
              <el-tooltip content="切屏剩余次数" placement="bottom">
                <div class="switch-badge" :class="{ 'switch-warning': switchScreenCount >= maxSwitchCount - 1, 'switch-danger': switchScreenCount >= maxSwitchCount }">
                  <el-icon><Monitor /></el-icon>
                  <span>切屏: {{ switchScreenCount }}/{{ maxSwitchCount }}</span>
                </div>
              </el-tooltip>
            </div>
            <el-button @click="toggleFullscreen">
              <el-icon><FullScreen /></el-icon>
              {{ isFullscreen ? '退出全屏' : '全屏' }}
            </el-button>
            <el-button type="danger" @click="showSubmitConfirm = true" size="large">
              <el-icon><CircleCheck /></el-icon>
              交卷
            </el-button>
          </div>
        </div>

        <!-- 内容区域 -->
        <div class="exam-content-area">
          <!-- 移动端侧边栏切换按钮 -->
          <button class="sidebar-toggle-btn" @click="sidebarOpen = !sidebarOpen" :title="sidebarOpen ? '收起题目列表' : '展开题目列表'">
            <el-icon><DArrowLeft v-if="sidebarOpen" /><DArrowRight v-else /></el-icon>
          </button>
          <!-- 左侧 - 题目列表 -->
          <div class="question-sidebar" :class="{ 'sidebar-collapsed': !sidebarOpen }">
            <div class="sidebar-header">
              <h3>题目列表</h3>
              <div class="progress-info">
                <el-tag size="small" type="success">已答: {{ answeredCount }}</el-tag>
                <el-tag size="small" type="warning">标记: {{ markedCount }}</el-tag>
                <el-tag size="small">未答: {{ unansweredCount }}</el-tag>
              </div>
            </div>
            <div class="question-grid">
              <div
                v-for="(q, idx) in questions"
                :key="q.id"
                :class="[
                  'question-card',
                  {
                    'active': currentIndex === idx,
                    'answered': submittedQuestions.has(q.id),
                    'marked': markedQuestions.has(q.id)
                  }
                ]"
                @click="jumpToQuestion(idx)"
              >
                <span class="q-num">{{ idx + 1 }}</span>
                <span class="q-type">{{ getShortTypeLabel(q.type) }}</span>
                <el-icon v-if="markedQuestions.has(q.id)" class="mark-icon"><Flag /></el-icon>
              </div>
            </div>
            <div class="draft-status" v-if="autoSaveStatus !== 'idle'">
              <el-icon v-if="autoSaveStatus === 'saving'" class="is-loading"><Loading /></el-icon>
              <el-icon v-else-if="autoSaveStatus === 'saved'" class="saved-icon"><CircleCheck /></el-icon>
              <span>{{ autoSaveStatus === 'saving' ? '正在保存...' : '草稿已保存' }}</span>
            </div>
          </div>

          <!-- 中间 - 答题区 -->
          <div class="question-main">
            <transition name="question-fade" mode="out-in">
            <div class="question-card-main" v-if="currentQuestion" :key="currentQuestion.id">
              <div class="question-header-main">
                <div class="q-info">
                  <span class="q-num-big">第 {{ currentIndex + 1 }} 题</span>
                  <el-tag size="large">{{ getTypeLabel(currentQuestion.type) }}</el-tag>
                  <el-tag size="large" type="info">{{ currentQuestion.score }}分</el-tag>
                </div>
                <el-button
                  :type="markedQuestions.has(currentQuestion.id) ? 'warning' : 'default'"
                  @click="toggleMark"
                >
                  <el-icon><Flag /></el-icon>
                  {{ markedQuestions.has(currentQuestion.id) ? '取消标记' : '标记题目' }}
                </el-button>
              </div>

              <div class="question-body-main">
                <div class="q-title">
                  <h3>{{ currentQuestion.title }}</h3>
                </div>
                <div class="q-description" v-html="formatDescription(currentQuestion.description)"></div>

                <!-- 编程题 -->
                <template v-if="currentQuestion.type === 'PROGRAMMING'">
                  <div class="programming-section">
                    <div v-if="currentQuestion.inputDesc || currentQuestion.outputDesc" class="io-desc">
                      <el-collapse v-model="ioCollapse">
                        <el-collapse-item title="题目说明">
                          <div v-if="currentQuestion.inputDesc" class="desc-item">
                            <strong>输入描述：</strong>
                            <pre>{{ currentQuestion.inputDesc }}</pre>
                          </div>
                          <div v-if="currentQuestion.outputDesc" class="desc-item">
                            <strong>输出描述：</strong>
                            <pre>{{ currentQuestion.outputDesc }}</pre>
                          </div>
                          <div v-if="currentQuestion.sampleInput" class="desc-item">
                            <strong>示例输入：</strong>
                            <pre>{{ currentQuestion.sampleInput }}</pre>
                          </div>
                          <div v-if="currentQuestion.sampleOutput" class="desc-item">
                            <strong>示例输出：</strong>
                            <pre>{{ currentQuestion.sampleOutput }}</pre>
                          </div>
                        </el-collapse-item>
                      </el-collapse>
                    </div>

                    <div class="code-editor-section">
                      <div class="editor-toolbar-main">
                        <el-select v-model="languageId" style="width: 140px;">
                          <el-option label="C" :value="50" />
                          <el-option label="C++" :value="54" />
                          <el-option label="Java" :value="62" />
                          <el-option label="Python 3" :value="71" />
                        </el-select>
                        <el-button type="primary" @click="runCode" :loading="running">
                          <el-icon><VideoPlay /></el-icon>
                          运行代码
                        </el-button>
                        <el-button @click="manualSaveDraft" :disabled="autoSaveStatus === 'saving'">
                          <el-icon><FolderOpened /></el-icon>
                          暂存
                        </el-button>
                        <el-button type="success" @click="submitCode" :loading="submitting">
                          <el-icon><Upload /></el-icon>
                          提交答案
                        </el-button>
                      </div>
                      <div ref="editorContainer" class="monaco-editor-container"></div>
                    </div>

                    <div v-if="runOutput" class="run-output-main">
                      <el-alert
                        :title="runOutput.status"
                        :type="runOutput.success ? 'success' : 'error'"
                        show-icon
                        :closable="false"
                      />
                      <div class="run-stats" v-if="runOutput.runTime != null || runOutput.runMemory != null || runOutput.totalCount > 0">
                        <span v-if="runOutput.runTime != null" class="stat-item">运行时间: {{ runOutput.runTime }} ms</span>
                        <span v-if="runOutput.runMemory != null" class="stat-item">内存: {{ runOutput.runMemory }} KB</span>
                        <span v-if="runOutput.totalCount > 0" class="stat-item">通过 {{ runOutput.passCount }}/{{ runOutput.totalCount }} 个测试用例</span>
                      </div>
                      <div v-if="runOutput.caseResults && runOutput.caseResults.length > 0" class="case-results-list">
                        <div v-for="c in runOutput.caseResults" :key="c.index" class="case-result-item" :class="{ 'case-pass': c.passed, 'case-fail': !c.passed }">
                          <span class="case-index">#{{ c.index }}</span>
                          <el-tag :type="c.passed ? 'success' : 'danger'" size="small">{{ c.status }}</el-tag>
                          <span v-if="c.runTime != null" class="case-detail">{{ c.runTime }} ms</span>
                          <span v-if="c.runMemory != null" class="case-detail">{{ c.runMemory }} KB</span>
                        </div>
                      </div>
                      <div class="output-content">
                        <pre>{{ runOutput.output }}</pre>
                      </div>
                    </div>
                  </div>
                </template>

                <!-- 选择题 -->
                <template v-else-if="currentQuestion.type === 'SINGLE_CHOICE' || currentQuestion.type === 'MULTIPLE_CHOICE'">
                  <div class="choice-section">
                    <div class="choice-list-main">
                      <component
                        :is="currentQuestion.type === 'MULTIPLE_CHOICE' ? 'el-checkbox-group' : 'el-radio-group'"
                        v-model="choiceAnswers[currentQuestion.id]"
                      >
                        <component
                          :is="currentQuestion.type === 'MULTIPLE_CHOICE' ? 'el-checkbox' : 'el-radio'"
                          v-for="(opt, idx) in currentQuestion.choiceOptions"
                          :key="idx"
                          :label="String.fromCharCode(65 + idx)"
                          class="choice-item"
                        >
                          <span class="choice-text">{{ opt }}</span>
                        </component>
                      </component>
                    </div>
                    <el-button
                      type="success"
                      @click="submitChoice"
                      :loading="submitting"
                      size="large"
                    >
                      <el-icon><Upload /></el-icon>
                      提交答案
                    </el-button>
                  </div>
                </template>

                <!-- 判断题 -->
                <template v-else-if="currentQuestion.type === 'TRUE_FALSE'">
                  <div class="choice-section">
                    <div class="choice-list-main">
                      <el-radio-group v-model="choiceAnswers[currentQuestion.id]">
                        <el-radio label="TRUE" class="choice-item">
                          <span class="choice-text">正确</span>
                        </el-radio>
                        <el-radio label="FALSE" class="choice-item">
                          <span class="choice-text">错误</span>
                        </el-radio>
                      </el-radio-group>
                    </div>
                    <el-button
                      type="success"
                      @click="submitChoice"
                      :loading="submitting"
                      size="large"
                    >
                      <el-icon><Upload /></el-icon>
                      提交答案
                    </el-button>
                  </div>
                </template>

                <!-- 填空题 -->
                <template v-else-if="currentQuestion.type === 'FILL_BLANK'">
                  <div class="choice-section">
                    <div class="fill-blank-section">
                      <el-input
                        v-model="fillBlankAnswers[currentQuestion.id]"
                        placeholder="请输入答案，多个空用 | 分隔"
                        size="large"
                        @change="onFillBlankChange"
                      />
                    </div>
                    <el-button
                      type="success"
                      @click="submitFillBlank"
                      :loading="submitting"
                      size="large"
                    >
                      <el-icon><Upload /></el-icon>
                      提交答案
                    </el-button>
                  </div>
                </template>
              </div>

              <div class="question-footer">
                <el-button @click="prevQuestion" :disabled="currentIndex === 0">
                  <el-icon><DArrowLeft /></el-icon>
                  上一题
                </el-button>
                <span class="page-info">{{ currentIndex + 1 }} / {{ totalQuestions }}</span>
                <el-button @click="nextQuestion" :disabled="currentIndex === totalQuestions - 1">
                  下一题
                  <el-icon><DArrowRight /></el-icon>
                </el-button>
              </div>
            </div>
            </transition>
          </div>

          <!-- 右侧 - 考试信息 -->
          <div class="info-sidebar">
            <div class="info-card">
              <h4><el-icon><Document /></el-icon> 考试信息</h4>
              <div class="info-item">
                <span class="label">开始时间</span>
                <span class="value">{{ formatTime(examInfo.startAt) }}</span>
              </div>
              <div class="info-item">
                <span class="label">结束时间</span>
                <span class="value">{{ formatTime(examInfo.endAt) }}</span>
              </div>
              <div class="info-item">
                <span class="label">考试时长</span>
                <span class="value">{{ examInfo.durationMinutes }} 分钟</span>
              </div>
            </div>

            <div class="info-card">
              <h4><el-icon><TrendCharts /></el-icon> 答题进度</h4>
              <el-progress
                :percentage="progressPercentage"
                :color="progressColor"
                :stroke-width="20"
              />
              <div class="progress-detail">
                <span>已答 {{ answeredCount }} 题</span>
                <span>共 {{ totalQuestions }} 题</span>
              </div>
            </div>

            <div class="info-card">
              <h4><el-icon><Document /></el-icon> 小贴士</h4>
              <ul class="tips-list">
                <li>点击左侧题目可快速跳转</li>
                <li>标记重点题目稍后再做</li>
                <li>代码会自动保存草稿</li>
                <li>注意合理安排时间</li>
              </ul>
            </div>
          </div>
        </div>
      </div>

      <!-- 交卷确认 -->
      <el-dialog v-model="showSubmitConfirm" title="确认交卷" width="500px">
        <div class="submit-confirm">
          <el-alert
            title="请确认以下信息"
            type="warning"
            :closable="false"
            show-icon
            style="margin-bottom: 20px;"
          />
          <div v-if="unansweredCount > 0" class="warn-item">
            <el-icon class="warn-icon"><Warning /></el-icon>
            <span>还有 <strong>{{ unansweredCount }}</strong> 道题目未作答</span>
          </div>
          <div v-if="markedCount > 0" class="warn-item">
            <el-icon class="mark-icon-warn"><Flag /></el-icon>
            <span>有 <strong>{{ markedCount }}</strong> 道题目被标记</span>
          </div>
          <div v-if="unansweredCount === 0 && markedCount === 0" class="ok-item">
            <el-icon class="ok-icon"><CircleCheck /></el-icon>
            <span>所有题目都已作答完毕</span>
          </div>
          <el-divider />
          <p class="confirm-text">交卷后将无法继续答题，确定要交卷吗？</p>
        </div>
        <template #footer>
          <el-button @click="showSubmitConfirm = false">继续答题</el-button>
          <el-button type="primary" @click="submitExam" :loading="submittingExam">确认交卷</el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted, nextTick, watch, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, ElNotification } from 'element-plus'
import {
  Loading, Timer, Document, Warning, Flag, FullScreen,
  CircleCheck, VideoPlay, Upload, DArrowLeft, DArrowRight, TrendCharts,
  Monitor, DocumentCopy, FolderOpened
} from '@element-plus/icons-vue'
import { examTakingAPI, examMonitoringAPI } from '../api'
import { useWebSocket } from '../composables/useWebSocket'

const route = useRoute()
const router = useRouter()

const loading = ref(true)
const error = ref('')
const examInfo = ref(null)
const questions = ref([])
const currentIndex = ref(0)
const languageId = ref(71)
const codeDrafts = ref({})
const choiceAnswers = ref({})
const fillBlankAnswers = ref({})
const submittedQuestions = reactive(new Set())
const markedQuestions = reactive(new Set())
const running = ref(false)
const submitting = ref(false)
const submittingExam = ref(false)
const runOutput = ref(null)
const showSubmitConfirm = ref(false)
const showExamIntro = ref(true)
const remainingSeconds = ref(0)
const isFullscreen = ref(false)
const autoSaveStatus = ref('idle')
const ioCollapse = ref([''])
const editorContainer = ref(null)
const editor = shallowRef(null)
const monacoInstance = shallowRef(null)
const isExamPaused = ref(false)
const pauseReason = ref('')
const sidebarOpen = ref(true)
let timer = null
let autoSaveTimer = null

// WebSocket 集成
const ws = useWebSocket()

// 保存WS回调取消函数
const wsUnsubscribers = []

// 监听考试倒计时事件（服务端校准，不直接覆盖本地计时）
wsUnsubscribers.push(ws.on('examCountdown', (data) => {
  if (data?.remainingSeconds !== undefined && data.remainingSeconds > 0) {
    // 仅在校准偏差超过5秒时才修正本地计时
    const diff = Math.abs(remainingSeconds.value - data.remainingSeconds)
    if (diff > 5) {
      remainingSeconds.value = data.remainingSeconds
    }
    const minutes = Math.floor(data.remainingSeconds / 60)
    if ([30, 15, 5, 1].includes(minutes) && data.remainingSeconds % 60 === 0) {
      ElMessage.warning(`距离考试结束还有 ${minutes} 分钟`)
    }
  }
}))

// 监听考试暂停事件
wsUnsubscribers.push(ws.on('examPaused', (data) => {
  isExamPaused.value = true
  pauseReason.value = data?.reason || '考试已被教师暂停'
  // 暂停计时器
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}))

// 监听考试恢复事件
wsUnsubscribers.push(ws.on('examResumed', (data) => {
  isExamPaused.value = false
  pauseReason.value = ''
  // 恢复计时器
  if (!timer && !showExamIntro.value) {
    startTimer()
  }
  ElMessage.success(data?.message || '考试已恢复，请继续答题')
}))

// 监听考试结束事件
wsUnsubscribers.push(ws.on('examEnded', (data) => {
  if (!hasAutoSubmitted) {
    hasAutoSubmitted = true
    ElMessageBox.alert(data?.message || '考试已结束，系统自动交卷', '考试结束', {
      confirmButtonText: '确定',
      type: 'warning'
    }).then(() => {
      submitExam()
    })
  }
}))

// 监听异常告警事件
wsUnsubscribers.push(ws.on('anomalyAlert', (data) => {
  ElNotification({
    title: '异常行为警告',
    message: data?.message || '检测到异常登录，请确认是否为本人操作',
    type: 'warning',
    duration: 8000
  })
}))

// 手动暂存草稿
const manualSaveDraft = async () => {
  await saveDrafts()
  ElMessage.success('草稿已暂存')
}

const currentQuestion = computed(() => questions.value[currentIndex.value])
const totalQuestions = computed(() => questions.value.length)
const answeredCount = computed(() => submittedQuestions.size)
const markedCount = computed(() => markedQuestions.size)
const unansweredCount = computed(() => totalQuestions.value - answeredCount.value)
const progressPercentage = computed(() => Math.round((answeredCount.value / totalQuestions.value) * 100))
const progressColor = computed(() => {
  if (progressPercentage.value >= 80) return 'var(--color-success)'
  if (progressPercentage.value >= 50) return 'var(--color-warning)'
  return 'var(--color-danger)'
})

const isTimeWarning = computed(() => remainingSeconds.value > 60 && remainingSeconds.value <= 300)
const isTimeDanger = computed(() => remainingSeconds.value <= 60)

const remainingTime = computed(() => {
  const h = Math.floor(remainingSeconds.value / 3600)
  const m = Math.floor((remainingSeconds.value % 3600) / 60)
  const s = remainingSeconds.value % 60
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
})

const defaultCodeTemplates = {
  50: '#include <stdio.h>\n\nint main() {\n    \n    return 0;\n}',
  54: '#include <iostream>\nusing namespace std;\n\nint main() {\n    \n    return 0;\n}',
  62: 'import java.util.*;\n\npublic class Main {\n    public static void main(String[] args) {\n        \n    }\n}',
  71: '# -*- coding: utf-8 -*-\n\n'
}

const getTypeLabel = (type) => {
  const map = { PROGRAMMING: '编程题', SINGLE_CHOICE: '单选题', MULTIPLE_CHOICE: '多选题', TRUE_FALSE: '判断题', FILL_BLANK: '填空题' }
  return map[type] || type
}

const getShortTypeLabel = (type) => {
  const map = { PROGRAMMING: '编程', SINGLE_CHOICE: '单选', MULTIPLE_CHOICE: '多选', TRUE_FALSE: '判断', FILL_BLANK: '填空' }
  return map[type] || type
}

const formatDescription = (desc) => {
  if (!desc) return ''
  return desc.replace(/\n/g, '<br>')
}

const formatTime = (time) => {
  if (!time) return '-'
  
  let d
  try {
    // 处理数组格式: [2026, 5, 5, 16, 0] (year, month, day, hour, minute)
    if (Array.isArray(time) && time.length >= 3) {
      const [year, month, day, hour = 0, minute = 0, second = 0] = time
      // 注意：JavaScript 的月份是从 0 开始的
      d = new Date(year, month - 1, day, hour, minute, second)
    }
    // 处理 Java LocalDateTime 格式: "2024-04-06T10:30:00"
    else if (typeof time === 'string' && time.includes('T') && !time.includes('Z')) {
      d = new Date(time.replace(' ', 'T'))
    }
    // 处理普通时间字符串
    else {
      d = new Date(time)
    }
    
    if (isNaN(d.getTime())) {
      return '-'
    }
    
    return d.toLocaleString('zh-CN', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit'
    })
  } catch (e) {
    return '-'
  }
}

/**
 * 清理输出字符串，移除乱码字符
 */
const cleanOutput = (str) => {
  if (!str) return ''

  // 常见的乱码字符模式
  const garbagePattern = /[◆◇○●□■]+/g

  // 检测是否主要是乱码
  const garbageMatches = str.match(garbagePattern)
  if (garbageMatches && garbageMatches.join('').length > str.length * 0.5) {
    // 超过50%是乱码字符，返回空
    return ''
  }

  // 移除单独的乱码字符序列（连续3个以上）
  let cleaned = str.replace(/[◆◇○●□■]{3,}/g, '')

  // 移除其他不可打印字符（保留换行、制表符）
  cleaned = cleaned.replace(/[^\x20-\x7E\u4E00-\u9FFF\u3000-\u303F\r\n\t]/g, '')

  return cleaned.trim()
}

/**
 * 检测字符串是否包含乱码
 */
const containsGarbage = (str) => {
  if (!str) return false

  // 检测常见的乱码模式
  const garbageChars = ['◆', '◇', '○', '●', '□', '■']
  let garbageCount = 0

  for (let i = 0; i < str.length; i++) {
    if (garbageChars.includes(str[i])) {
      garbageCount++
    }
  }

  // 如果乱码字符占比超过30%，认为是乱码
  return garbageCount > str.length * 0.3
}

const getLanguageName = (langId) => {
  const map = { 50: 'c', 54: 'cpp', 62: 'java', 71: 'python' }
  return map[langId] || 'plaintext'
}

const initEditor = async () => {
  if (!editorContainer.value || editor.value) return

  try {
    if (!monacoInstance.value) {
      const monaco = await import('monaco-editor')
      monacoInstance.value = monaco

      if (typeof window !== 'undefined') {
        window.MonacoEnvironment = {
          getWorkerUrl: function (moduleId, label) {
            return `https://cdn.jsdelivr.net/npm/monaco-editor@0.44.0/min/vs/base/worker/workerMain.js`
          }
        }
      }
    }

    const monaco = monacoInstance.value
    const qId = currentQuestion.value?.id
    const initialValue = qId ? (codeDrafts.value[qId] || defaultCodeTemplates[languageId.value] || '') : ''

    editor.value = monaco.editor.create(editorContainer.value, {
      value: initialValue,
      language: getLanguageName(languageId.value),
      theme: 'vs-dark',
      automaticLayout: true,
      minimap: { enabled: false },
      fontSize: 14,
      lineNumbers: 'on',
      roundedSelection: false,
      scrollBeyondLastLine: false,
      readOnly: false
    })

    editor.value.onDidChangeModelContent(() => {
      if (currentQuestion.value) {
        codeDrafts.value[currentQuestion.value.id] = editor.value.getValue()
      }
    })
  } catch (error) {
    // editor init failed silently
  }
}

const loadExam = async () => {
  loading.value = true
  error.value = ''

  try {
    const examId = route.params.examId
    if (!examId) {
      error.value = '考试ID无效，请返回重新选择'
      return
    }
    
    const res = await examTakingAPI.getPaper(examId)

    if (res?.success && res.data) {
      examInfo.value = res.data.exam
      questions.value = res.data.questions || []

      // 加入考试 WebSocket 房间
      ws.joinExam(examId)

      // 为每个编程题初始化默认代码（如果还没有的话）
      questions.value.forEach(q => {
        if (q.type === 'PROGRAMMING' && !codeDrafts.value[q.id]) {
          codeDrafts.value[q.id] = defaultCodeTemplates[languageId.value] || ''
        }
      })

      // 使用服务器返回的deadlineAt计算剩余时间（更准确）
      try {
        if (res.data.deadlineAt) {
          let deadline
          
          // 处理数组格式: [2026, 5, 5, 16, 0] (year, month, day, hour, minute)
          if (Array.isArray(res.data.deadlineAt) && res.data.deadlineAt.length >= 3) {
            const [year, month, day, hour = 0, minute = 0, second = 0] = res.data.deadlineAt
            deadline = new Date(year, month - 1, day, hour, minute, second).getTime()
          }
          // 处理 Java LocalDateTime 格式
          else if (typeof res.data.deadlineAt === 'string' && res.data.deadlineAt.includes('T') && !res.data.deadlineAt.includes('Z')) {
            deadline = new Date(res.data.deadlineAt.replace(' ', 'T')).getTime()
          } 
          // 处理普通时间格式
          else {
            deadline = new Date(res.data.deadlineAt).getTime()
          }
          
          const now = Date.now()
          const remaining = Math.floor((deadline - now) / 1000)

          // 如果 deadlineAt 有效且剩余时间合理（至少30秒），使用它
          if (!isNaN(deadline) && remaining > 30) {
            remainingSeconds.value = remaining
          } else if (examInfo.value?.durationMinutes) {
            // deadline已过或即将到期，降级使用durationMinutes
            remainingSeconds.value = examInfo.value.durationMinutes * 60
          }
        } else if (examInfo.value?.durationMinutes) {
          // 兼容旧逻辑：如果没有deadlineAt，使用durationMinutes
          remainingSeconds.value = examInfo.value.durationMinutes * 60
        }

        // 确保剩余时间不为负数或0
        if (remainingSeconds.value <= 0 && examInfo.value?.durationMinutes) {
          remainingSeconds.value = examInfo.value.durationMinutes * 60
        }
      } catch (timeError) {
        if (examInfo.value?.durationMinutes) {
          remainingSeconds.value = examInfo.value.durationMinutes * 60
        }
      }

      // 异步加载草稿（不阻塞主流程）
      loadDrafts().catch(() => {})

      // 如果学生已有参与记录（已开始过考试），跳过考试说明并启动考试流程
      if (res.data.participant || res.data.startedAt) {
        showExamIntro.value = false
        startTimer()
        startAutoSave()
        startMonitoring()
        setupAntiCheat()
        if (examInfo.value?.enableFullscreen !== false) {
          enterFullscreen()
        }
      }
    } else {
      error.value = res?.message || '获取试卷失败，请稍后重试'
    }
  } catch (e) {
    let errorMsg = '加载失败'
    if (e.response) {
      if (e.response.status === 401) {
        errorMsg = '登录已过期，请重新登录'
      } else if (e.response.status === 403) {
        errorMsg = '您没有参加该考试的权限'
      } else if (e.response.status === 404) {
        errorMsg = '考试不存在或已被删除'
      } else if (e.response.data?.message) {
        errorMsg = e.response.data.message
      }
    } else if (e.message) {
      errorMsg = e.message
    }
    error.value = errorMsg
  } finally {
    loading.value = false
  }
}

const startExam = async () => {
  // 先同步进入全屏（必须在用户点击事件中直接调用，否则浏览器可能阻止）
  if (examInfo.value?.enableFullscreen !== false) {
    enterFullscreen()
  }
  showExamIntro.value = false
  startTimer()
  startAutoSave()
  await startMonitoring()
  setupAntiCheat()
}

let heartbeatInterval = null
const switchScreenCount = ref(0)
const maxSwitchCount = ref(3)
let autoSubmitOnViolation = false
let hasAutoSubmitted = false

const examId = computed(() => route.params.examId)

const startMonitoring = async () => {
  try {
    await examMonitoringAPI.startExam(examId.value)
    
    const limitRes = await examMonitoringAPI.getSwitchLimit(examId.value)
    if (limitRes?.success && limitRes.data) {
      maxSwitchCount.value = limitRes.data.maxCount || 3
      switchScreenCount.value = limitRes.data.currentCount || 0
      autoSubmitOnViolation = limitRes.data.autoSubmit || false
    }
  } catch (error) {
    // monitoring start failed silently
  }
  
  heartbeatInterval = setInterval(async () => {
    try {
      await examMonitoringAPI.heartbeat(
        examId.value,
        currentQuestion.value?.id,
        answeredCount.value
      )
    } catch (error) {
      // heartbeat failed silently
    }
  }, 30000)
}

const setupAntiCheat = () => {
  document.addEventListener('visibilitychange', handleVisibilityChange)
  document.addEventListener('copy', handleCopyPaste)
  document.addEventListener('paste', handleCopyPaste)
  document.addEventListener('cut', handleCopyPaste)
  document.addEventListener('fullscreenchange', handleFullscreenChange)
  document.addEventListener('keydown', handleKeyDown)
}

const enterFullscreen = () => {
  const elem = document.documentElement
  if (!document.fullscreenElement) {
    const requestFn = elem.requestFullscreen || elem.webkitRequestFullscreen || elem.msRequestFullscreen
    if (requestFn) {
      requestFn.call(elem).then(() => {
        isFullscreen.value = true
      }).catch(() => {
        // 全屏请求被拒绝，延迟重试一次
        setTimeout(() => {
          if (!document.fullscreenElement && !showExamIntro.value) {
            requestFn.call(elem).then(() => {
              isFullscreen.value = true
            }).catch(() => {
              ElMessage.warning('请按 F11 进入全屏模式，或点击顶部全屏按钮')
            })
          }
        }, 300)
      })
    } else {
      ElMessage.warning('您的浏览器不支持全屏，请按 F11 手动全屏')
    }
  }
}

const handleKeyDown = (e) => {
  if (examInfo.value?.enableFullscreen === false) return
  
  if (e.key === 'Escape' && isFullscreen.value && !showExamIntro.value) {
    e.preventDefault()
    ElMessage.warning('考试期间不允许退出全屏模式')
  }
}

const handleFullscreenChange = async () => {
  if (isExamPaused.value) return
  if (!document.fullscreenElement && !showExamIntro.value) {
    isFullscreen.value = false

    if (hasAutoSubmitted) return

    // 防抖：500ms内不重复记录（避免与visibilitychange重复触发）
    const now = Date.now()
    if (now - lastScreenSwitchTime >= 500) {
      lastScreenSwitchTime = now
      try {
        const res = await examMonitoringAPI.recordScreenSwitch(examId.value)
        examTakingAPI.reportViolation({
          examId: examId.value,
          violationType: 'SCREEN_SWITCH',
          description: '检测到退出全屏'
        }).catch(() => {})
        if (res?.success && res.data) {
          switchScreenCount.value = res.data.currentCount
          const remaining = res.data.remaining

          if (res.data.exceeded) {
            if (res.data.autoSubmit) {
              ElMessage.error('切屏次数超限，系统将自动交卷！')
              hasAutoSubmitted = true
              setTimeout(() => submitExam(), 1500)
            } else {
              ElMessage.error(`切屏次数已达上限(${maxSwitchCount.value}次)，请勿继续切屏！`)
            }
          } else {
            ElMessage.warning(`检测到退出全屏，已记录！剩余${remaining}次机会`)
          }
        } else {
          ElMessage.warning(`检测到退出全屏，已记录！建议保持全屏模式`)
        }
      } catch (error) {
        // record fullscreen exit failed silently
      }
    }

    if (examInfo.value?.enableFullscreen !== false && !hasAutoSubmitted) {
      setTimeout(() => {
        enterFullscreen()
      }, 500)
    }
  } else {
    isFullscreen.value = true
  }
}

let switchScreenLeaveTime = null
let lastScreenSwitchTime = 0

const handleVisibilityChange = async () => {
  if (isExamPaused.value) return
  if (document.hidden && !showExamIntro.value && !hasAutoSubmitted) {
    // 防抖：500ms内不重复记录
    const now = Date.now()
    if (now - lastScreenSwitchTime < 500) return
    lastScreenSwitchTime = now

    switchScreenLeaveTime = now
    try {
      const res = await examMonitoringAPI.recordScreenSwitch(examId.value)
      examTakingAPI.reportViolation({
        examId: examId.value,
        violationType: 'SCREEN_SWITCH',
        description: '检测到切屏行为'
      }).catch(() => {})
      if (res?.success && res.data) {
        switchScreenCount.value = res.data.currentCount
        const remaining = res.data.remaining
        
        if (res.data.exceeded) {
          if (res.data.autoSubmit) {
            ElMessage.error('切屏次数超限，系统将自动交卷！')
            hasAutoSubmitted = true
            setTimeout(() => submitExam(), 1500)
          } else {
            ElMessage.error(`切屏次数已达上限(${maxSwitchCount.value}次)，请勿继续切屏！`)
          }
        } else {
          ElMessage.warning(`检测到切屏行为，剩余${remaining}次机会`)
        }
      } else {
        switchScreenCount.value++
        ElMessage.warning(`检测到切屏行为，已记录！当前切屏次数：${switchScreenCount.value}`)
      }
    } catch (error) {
      // record screen switch failed silently
    }
  } else if (!document.hidden && switchScreenLeaveTime && !showExamIntro.value && !hasAutoSubmitted) {
    const durationSeconds = Math.round((Date.now() - switchScreenLeaveTime) / 1000)
    switchScreenLeaveTime = null
    if (durationSeconds > 0) {
      try {
        await examMonitoringAPI.recordAnomaly(examId.value, {
          type: 'SWITCH_SCREEN_DURATION',
          description: `切屏离开 ${durationSeconds} 秒`,
          durationSeconds
        })
      } catch {
      }
    }
  }
}

const handleCopyPaste = async (e) => {
  e.preventDefault()
  try {
    await examMonitoringAPI.recordCopyPaste(examId.value)
    examTakingAPI.reportViolation({
      examId: examId.value,
      violationType: 'COPY_PASTE',
      description: '检测到复制粘贴行为'
    }).catch(() => {})
    ElMessage.warning('考试期间禁止复制粘贴！')
  } catch (error) {
    // record copy-paste failed silently
  }
}

const cleanupAntiCheat = () => {
  document.removeEventListener('visibilitychange', handleVisibilityChange)
  document.removeEventListener('copy', handleCopyPaste)
  document.removeEventListener('paste', handleCopyPaste)
  document.removeEventListener('cut', handleCopyPaste)
  document.removeEventListener('fullscreenchange', handleFullscreenChange)
  document.removeEventListener('keydown', handleKeyDown)
  if (heartbeatInterval) {
    clearInterval(heartbeatInterval)
    heartbeatInterval = null
  }
}

const startTimer = () => {
  timer = setInterval(() => {
    if (remainingSeconds.value > 0) {
      remainingSeconds.value--

      if (remainingSeconds.value === 300) {
        ElMessage.warning('还剩最后5分钟！')
      }
      if (remainingSeconds.value === 60) {
        ElMessage.error('还剩最后1分钟！')
      }
    } else {
      clearInterval(timer)
      timer = null
      if (hasAutoSubmitted) return
      submitExam().then(() => {
        hasAutoSubmitted = true
        ElMessageBox.alert('考试时间已到，系统已自动交卷', '考试结束', {
          confirmButtonText: '确定',
          type: 'warning'
        })
      }).catch(() => {
        ElMessage.error('自动交卷失败，请手动提交')
      })
    }
  }, 1000)
}

const startAutoSave = () => {
  autoSaveTimer = setInterval(() => {
    saveDrafts()
  }, 30000)
}

const saveDrafts = async () => {
  autoSaveStatus.value = 'saving'

  // 1. 先保存到localStorage（快速）
  const data = {
    codeDrafts: codeDrafts.value,
    choiceAnswers: choiceAnswers.value,
    fillBlankAnswers: fillBlankAnswers.value,
    markedQuestions: Array.from(markedQuestions),
    currentIndex: currentIndex.value
  }
  localStorage.setItem(`exam-draft-${route.params.examId}`, JSON.stringify(data))

  // 2. 异步同步到服务器（不阻塞UI）
  const examId = route.params.examId
  const savePromises = []

  // 同步每个编程题的代码草稿到服务器
  for (const [questionId, code] of Object.entries(codeDrafts.value)) {
    if (code && code.trim()) {
      savePromises.push(
        examTakingAPI.saveDraft(examId, questionId, { content: code })
          .catch(() => {})
      )
    }
  }

  // 等待所有保存完成（忽略错误，不影响用户体验）
  Promise.all(savePromises).finally(() => {
    autoSaveStatus.value = 'saved'
    setTimeout(() => {
      autoSaveStatus.value = 'idle'
    }, 2000)
  })
}

const loadDrafts = async () => {
  // 1. 先从localStorage加载（快速显示）
  const saved = localStorage.getItem(`exam-draft-${route.params.examId}`)
  if (saved) {
    try {
      const data = JSON.parse(saved)
      if (data.codeDrafts) codeDrafts.value = data.codeDrafts
      if (data.choiceAnswers) choiceAnswers.value = data.choiceAnswers
      if (data.fillBlankAnswers) fillBlankAnswers.value = data.fillBlankAnswers
      if (data.markedQuestions) {
        markedQuestions.clear()
        data.markedQuestions.forEach(id => markedQuestions.add(id))
      }
      if (data.currentIndex >= 0) currentIndex.value = data.currentIndex
    } catch (e) {
      // local draft parse failed
    }
  }

  // 2. 异步从服务器加载草稿（更可靠）
  try {
    const examId = route.params.examId
    const serverDrafts = await examTakingAPI.getDrafts(examId)

    if (serverDrafts?.success && serverDrafts.data) {
      // 用服务器的数据覆盖/补充本地数据（服务器数据更权威）
      for (const [questionId, content] of Object.entries(serverDrafts.data)) {
        if (content && content.trim()) {
          codeDrafts.value[questionId] = content
        }
      }

      // 同步回localStorage
      localStorage.setItem(`exam-draft-${examId}`, JSON.stringify({
        codeDrafts: codeDrafts.value,
        choiceAnswers: choiceAnswers.value,
        fillBlankAnswers: fillBlankAnswers.value,
        markedQuestions: Array.from(markedQuestions),
        currentIndex: currentIndex.value
      }))
    }
  } catch (e) {
    // server draft load failed, continue with local data
  }
}

const jumpToQuestion = (index) => {
  currentIndex.value = index
  if (currentQuestion.value?.type === 'PROGRAMMING') {
    nextTick(() => {
      if (editor.value) {
        editor.value.dispose()
        editor.value = null
      }
      requestAnimationFrame(() => {
        initEditor()
      })
    })
  } else {
    if (editor.value) {
      editor.value.dispose()
      editor.value = null
    }
  }
}

const prevQuestion = () => {
  if (currentIndex.value > 0) {
    currentIndex.value--
    if (currentQuestion.value?.type === 'PROGRAMMING') {
      nextTick(() => {
        if (editor.value) {
          editor.value.dispose()
          editor.value = null
        }
        requestAnimationFrame(() => {
          initEditor()
        })
      })
    } else {
      if (editor.value) {
        editor.value.dispose()
        editor.value = null
      }
    }
  }
}

const nextQuestion = () => {
  if (currentIndex.value < totalQuestions.value - 1) {
    currentIndex.value++
    if (currentQuestion.value?.type === 'PROGRAMMING') {
      nextTick(() => {
        if (editor.value) {
          editor.value.dispose()
          editor.value = null
        }
        requestAnimationFrame(() => {
          initEditor()
        })
      })
    } else {
      if (editor.value) {
        editor.value.dispose()
        editor.value = null
      }
    }
  }
}

const toggleMark = () => {
  if (!currentQuestion.value) return
  if (markedQuestions.has(currentQuestion.value.id)) {
    markedQuestions.delete(currentQuestion.value.id)
  } else {
    markedQuestions.add(currentQuestion.value.id)
  }
  saveDrafts()
}

const toggleFullscreen = () => {
  if (!document.fullscreenElement) {
    document.documentElement.requestFullscreen().then(() => {
      isFullscreen.value = true
    })
  } else {
    document.exitFullscreen().then(() => {
      isFullscreen.value = false
    })
  }
}

const runCode = async () => {
  if (!currentQuestion.value) return

  const code = editor.value ? editor.value.getValue() : (codeDrafts.value[currentQuestion.value.id] || '')
  if (!code.trim()) {
    ElMessage.warning('请先输入代码再运行')
    return
  }

  running.value = true
  runOutput.value = null

  try {
    const examId = route.params.examId
    const res = await examTakingAPI.run(examId, {
      questionId: currentQuestion.value.id,
      sourceCode: code,
      languageId: languageId.value
    })

    if (res?.success && res.data) {
      const d = res.data

      // 构建所有测试用例结果列表
      const caseResults = []
      let passCount = 0
      let totalCount = 0

      if (d.cases && d.cases.length > 0) {
        totalCount = d.cases.length
        d.cases.forEach((c, idx) => {
          const isPass = c.statusId === 3 || c.status === 'AC' || c.status === 'Accepted'
          if (isPass) passCount++
          caseResults.push({
            index: idx + 1,
            passed: isPass,
            status: c.status || (isPass ? 'AC' : 'WA'),
            runTime: c.time ?? c.runTime ?? null,
            runMemory: c.memory ?? c.runMemory ?? null,
            stdout: c.stdout ? cleanOutput(c.stdout) : '',
            stderr: c.stderr ? cleanOutput(c.stderr) : '',
            compileOutput: c.compileOutput ? cleanOutput(c.compileOutput) : ''
          })
        })
      } else {
        totalCount = d.totalCount || 0
        passCount = d.passCount || 0
      }

      // 提取第一个测试用例的输出（兼容旧逻辑）
      let output = ''
      let hasError = false

      if (d.cases && d.cases.length > 0) {
        const firstCase = d.cases[0]

        // 优先显示标准输出（经过乱码检测和清理）
        if (firstCase.stdout) {
          output = cleanOutput(firstCase.stdout)
        }

        // 如果有错误信息，显示错误（也经过清理）
        if (firstCase.compileOutput) {
          const cleanedError = cleanOutput(firstCase.compileOutput)
          output = '编译错误:\n' + (cleanedError || '[编译错误详情无法显示]')
          hasError = true
        } else if (firstCase.stderr && firstCase.stderr.trim()) {
          const cleanedStderr = cleanOutput(firstCase.stderr)
          output += (output ? '\n' : '') + '运行错误:\n' + (cleanedStderr || '[错误详情无法显示]')
          hasError = true
        }
      }

      // 如果没有任何输出，给个提示
      if (!output) {
        if (d.status === 'CE') {
          output = '编译错误，请检查代码语法'
          hasError = true
        } else if (d.status === 'RE') {
          output = '运行时错误'
          hasError = true
        } else if (d.totalCount === 0) {
          output = '该题目暂无公开测试用例'
          hasError = true
        } else {
          output = '程序运行完成，无输出'
        }
      }

      // 最终检查：如果输出还是乱码，替换为友好提示
      if (containsGarbage(output)) {
        output = '程序执行完成，但输出包含无法显示的特殊字符'
        hasError = false
      }

      // 状态判断
      const isSuccess = d.statusId === 3 || d.status === 'AC' || d.status === 'Accepted'

      runOutput.value = {
        success: isSuccess && !hasError,
        status: hasError ? '错误' : (isSuccess ? '答案正确' : (d.status || '运行结果')),
        output: output,
        runTime: d.runTime ?? d.time ?? null,
        runMemory: d.runMemory ?? d.memory ?? null,
        passCount: passCount,
        totalCount: totalCount,
        caseResults: caseResults
      }
    } else {
      runOutput.value = { success: false, status: '失败', output: res?.message || '未知错误' }
    }
  } catch (e) {
    let errorMsg = '请求失败'
    if (e.response?.data?.message) {
      errorMsg = e.response.data.message
    } else if (e.response?.status === 400) {
      errorMsg = '参数错误: 题目可能不支持运行或缺少测试用例'
    } else if (e.response?.status === 403) {
      errorMsg = '无权限执行此操作'
    } else if (e.message) {
      errorMsg = e.message
    }
    runOutput.value = { success: false, status: '错误', output: errorMsg }
  } finally {
    running.value = false
  }
}

const submitCode = async () => {
  if (!currentQuestion.value) return

  // 在await之前捕获当前题目ID，避免异步操作期间用户切换题目导致ID变化
  const questionId = currentQuestion.value.id
  const code = editor.value ? editor.value.getValue() : (codeDrafts.value[questionId] || '')
  if (!code.trim()) {
    ElMessage.warning('请先输入代码再提交')
    return
  }

  submitting.value = true

  try {
    const examId = route.params.examId
    const res = await examTakingAPI.submit(examId, {
      questionId: questionId,
      sourceCode: code,
      languageId: languageId.value
    })

    if (res?.success) {
      submittedQuestions.add(questionId)
      ElMessage.success('提交成功')
      saveDrafts()
    } else {
      ElMessage.error(res?.message || '提交失败，请稍后重试')
    }
  } catch (e) {
    let errorMsg = '提交失败'
    if (e.response?.data?.message) {
      errorMsg = e.response.data.message
    } else if (e.message) {
      errorMsg = e.message
    }
    ElMessage.error(errorMsg)
  } finally {
    submitting.value = false
  }
}

const submitChoice = async () => {
  if (!currentQuestion.value) return

  // 在await之前捕获当前题目ID，避免异步操作期间用户切换题目导致ID变化
  const questionId = currentQuestion.value.id
  const answer = choiceAnswers.value[questionId]

  if (currentQuestion.value.type === 'MULTIPLE_CHOICE') {
    if (!answer || answer.length === 0) {
      ElMessage.warning('请选择答案')
      return
    }
  } else {
    if (!answer) {
      ElMessage.warning('请选择答案')
      return
    }
  }

  submitting.value = true
  try {
    const examId = route.params.examId
    const data = {
      questionId: questionId,
      selectedOption: currentQuestion.value.type === 'MULTIPLE_CHOICE'
        ? (Array.isArray(answer) ? answer.join(',') : answer)
        : answer
    }
    const res = await examTakingAPI.submit(examId, data)

    if (res?.success) {
      submittedQuestions.add(questionId)
      ElMessage.success('提交成功')
      saveDrafts()
    } else {
      ElMessage.error(res?.message || '提交失败，请稍后重试')
    }
  } catch (e) {
    let errorMsg = '提交失败'
    if (e.response?.data?.message) {
      errorMsg = e.response.data.message
    } else if (e.message) {
      errorMsg = e.message
    }
    ElMessage.error(errorMsg)
  } finally {
    submitting.value = false
  }
}

const onFillBlankChange = () => {
  saveDrafts()
}

const submitFillBlank = async () => {
  if (!currentQuestion.value) return

  // 在await之前捕获当前题目ID，避免异步操作期间用户切换题目导致ID变化
  const questionId = currentQuestion.value.id
  const answer = fillBlankAnswers.value[questionId]
  if (!answer || !answer.trim()) {
    ElMessage.warning('请输入答案')
    return
  }

  submitting.value = true
  try {
    const examId = route.params.examId
    const data = {
      questionId: questionId,
      selectedOption: answer.trim()
    }
    const res = await examTakingAPI.submit(examId, data)

    if (res?.success) {
      submittedQuestions.add(questionId)
      ElMessage.success('提交成功')
      saveDrafts()
    } else {
      ElMessage.error(res?.message || '提交失败，请稍后重试')
    }
  } catch (e) {
    let errorMsg = '提交失败'
    if (e.response?.data?.message) {
      errorMsg = e.response.data.message
    } else if (e.message) {
      errorMsg = e.message
    }
    ElMessage.error(errorMsg)
  } finally {
    submitting.value = false
  }
}

const submitExam = async () => {
  submittingExam.value = true
  try {
    const examId = route.params.examId

    const res = await examTakingAPI.finish(examId)

    if (res?.success) {
      localStorage.removeItem(`exam-draft-${route.params.examId}`)
      // 自动退出全屏（避免考试结束后浏览器仍处于全屏状态）
      if (document.fullscreenElement || document.webkitFullscreenElement || document.msFullscreenElement) {
        const exitFn = document.exitFullscreen || document.webkitExitFullscreen || document.msExitFullscreen
        if (exitFn) {
          try { exitFn.call(document).catch(() => {}) } catch (_) { /* ignore */ }
        }
      }
      isFullscreen.value = false
      ElMessage.success('交卷成功')
      router.push(`/exam/${examId}/result`)
    } else {
      const errorMsg = res?.message || '交卷失败，请稍后重试'
      ElMessage.error(errorMsg)
    }
  } catch (e) {
    let errorMsg = '交卷失败'
    if (e.response) {
      if (e.response.data?.message) {
        errorMsg = '交卷失败: ' + e.response.data.message
      } else if (e.response.status === 500) {
        errorMsg = '服务器内部错误，请联系管理员'
      } else if (e.response.status === 400) {
        errorMsg = '请求参数错误: ' + (e.response.data?.message || '未知')
      } else if (e.response.status === 401) {
        errorMsg = '登录已过期，请重新登录'
      } else if (e.response.status === 403) {
        errorMsg = '没有交卷权限'
      } else if (e.response.status === 404) {
        errorMsg = '考试不存在'
      } else {
        errorMsg = `交卷失败(${e.response.status})`
      }
    } else if (e.message) {
      errorMsg = '交卷失败: ' + e.message
    } else if (!navigator.onLine) {
      errorMsg = '网络连接失败，请检查网络'
    }

    ElMessage.error(errorMsg)
  } finally {
    submittingExam.value = false
  }
}

const goBack = () => {
  router.push('/student')
}

// 监听当前题目变化，确保有默认代码
watch(currentIndex, (newIndex) => {
  if (questions.value[newIndex]) {
    const q = questions.value[newIndex]
    if (q.type === 'PROGRAMMING' && !codeDrafts.value[q.id]) {
      codeDrafts.value[q.id] = defaultCodeTemplates[languageId.value] || ''
    }
    if (q.type === 'PROGRAMMING') {
      nextTick(() => {
        if (editor.value) {
          editor.value.dispose()
          editor.value = null
        }
        requestAnimationFrame(() => {
          initEditor()
        })
      })
    }
  }
})

watch(languageId, (newVal) => {
  if (editor.value && monacoInstance.value && currentQuestion.value) {
    monacoInstance.value.editor.setModelLanguage(editor.value.getModel(), getLanguageName(newVal))
  }
})

// 防止意外关闭浏览器
const handleBeforeUnload = (e) => {
  if (!hasAutoSubmitted && examInfo.value) {
    e.preventDefault()
    e.returnValue = ''
  }
}

onMounted(() => {
  loadExam()
  window.addEventListener('beforeunload', handleBeforeUnload)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
  if (autoSaveTimer) clearInterval(autoSaveTimer)
  if (editor.value) {
    editor.value.dispose()
    editor.value = null
  }
  cleanupAntiCheat()
  // 取消WS回调订阅
  wsUnsubscribers.forEach(unsub => { if (typeof unsub === 'function') unsub() })
  wsUnsubscribers.length = 0
  // 离开考试 WebSocket 房间
  ws.leaveExam(examId.value)
  window.removeEventListener('beforeunload', handleBeforeUnload)
  // 防御性退出全屏（覆盖组件销毁、用户直接关闭标签页等异常路径）
  try {
    if (document.fullscreenElement || document.webkitFullscreenElement || document.msFullscreenElement) {
      const exitFn = document.exitFullscreen || document.webkitExitFullscreen || document.msExitFullscreen
      if (exitFn) {
        exitFn.call(document).catch(() => {})
      }
    }
  } catch (_) { /* ignore */ }
  isFullscreen.value = false
})
</script>

<style scoped>
.exam-taking-view {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1000;
  background: var(--gradient-page-bg);
  margin: 0;
  padding: 0;
}

.exam-taking-view.fullscreen {
  padding: 0;
}

.loading, .error {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 60vh;
  color: var(--color-text-placeholder);
}

.exam-container {
  height: 100vh;
  width: 100vw;
  display: flex;
  flex-direction: column;
  margin: 0;
  padding: 0;
}

.exam-intro {
  padding: var(--spacing-3) 0;
}

.exam-intro h3 {
  text-align: center;
  margin: 0 0 var(--spacing-3) 0;
  color: var(--color-text-primary);
}

.intro-item {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
  padding: var(--spacing-3) 0;
  font-size: var(--font-size-md);
  color: var(--color-text-regular);
}

.intro-tip {
  display: flex;
  align-items: flex-start;
  gap: var(--spacing-2);
  padding: var(--spacing-4);
  background: var(--color-warning-light-9);
  border-radius: var(--radius-sm);
  color: var(--color-warning);
  line-height: var(--line-height-relaxed);
}

.anti-cheat-rules {
  background: var(--color-danger-light-9);
  border-radius: var(--radius-md);
  padding: var(--spacing-4);
  margin-bottom: var(--spacing-3);
}

.anti-cheat-rules h4 {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  margin: 0 0 var(--spacing-3) 0;
  color: var(--color-danger);
  font-size: var(--font-size-md);
}

.anti-cheat-rules ul {
  list-style: none;
  padding: 0;
  margin: 0;
}

.anti-cheat-rules li {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  padding: var(--spacing-2) 0;
  color: var(--color-text-regular);
  font-size: var(--font-size-base);
}

.anti-cheat-rules li .el-icon {
  color: var(--color-danger);
}

.anti-cheat-rules .warning-text {
  color: var(--color-danger);
  font-size: var(--font-size-sm);
}

.warning-icon {
  margin-top: 2px;
}

.exam-main {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.exam-header-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--spacing-4) var(--spacing-8);
  background: var(--color-bg-primary);
  box-shadow: var(--shadow-md);
  z-index: 100;
}

.header-left h2 {
  margin: 0;
  font-size: var(--font-size-xl);
  color: var(--color-text-primary);
}

.header-center {
  display: flex;
  justify-content: center;
}

.timer-display {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  padding: var(--spacing-3) var(--spacing-6);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-full);
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
  font-family: var(--font-mono);
  color: var(--color-text-primary);
  transition: all var(--transition-base);
}

.timer-display.warning {
  background: var(--color-warning-light-9);
  color: var(--color-warning);
  font-size: var(--font-size-2xl);
  box-shadow: var(--shadow-warning);
}

.timer-display.danger {
  background: var(--color-danger-light-9);
  color: var(--color-danger);
  font-size: var(--font-size-3xl);
  animation: timer-danger-pulse 0.8s ease-in-out infinite;
  box-shadow: var(--shadow-danger);
}

@keyframes pulse {
  0%, 100% {
    opacity: 1;
    transform: scale(1);
  }
  50% {
    opacity: 0.7;
    transform: scale(1.05);
  }
}

@keyframes timer-danger-pulse {
  0%, 100% {
    transform: scale(1);
    box-shadow: var(--shadow-danger);
  }
  50% {
    transform: scale(1.06);
    box-shadow: 0 0 28px rgba(239, 68, 68, 0.7);
  }
}

.header-right {
  display: flex;
  gap: var(--spacing-3);
  align-items: center;
}

.switch-counter {
  display: flex;
  align-items: center;
}

.switch-badge {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  padding: var(--spacing-1) var(--spacing-3);
  border-radius: var(--radius-md);
  background: var(--color-success-light-9);
  color: var(--color-success);
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-semibold);
  border: 1px solid var(--color-success-light-7);
}

.switch-badge.switch-warning {
  background: var(--color-warning-light-9);
  color: var(--color-warning);
  border-color: var(--color-warning-light-7);
}

.switch-badge.switch-danger {
  background: var(--color-danger-light-9);
  color: var(--color-danger);
  border-color: var(--color-danger-light-7);
  animation: pulse 1s ease-in-out infinite;
}

.exam-content-area {
  display: flex;
  flex: 1;
  overflow: hidden;
  position: relative;
}

.sidebar-toggle-btn {
  display: none;
  position: absolute;
  top: var(--spacing-3);
  left: var(--spacing-3);
  z-index: 200;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-md);
  border: 1px solid var(--color-border);
  background: var(--color-bg-primary);
  cursor: pointer;
  align-items: center;
  justify-content: center;
  box-shadow: var(--shadow-sm);
  transition: background var(--transition-fast);
}

.sidebar-toggle-btn:hover {
  background: var(--color-bg-secondary);
}

.question-sidebar {
  width: 280px;
  background: var(--color-bg-primary);
  border-right: 1px solid var(--color-border);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  flex-shrink: 0;
  transition: width var(--transition-base), opacity var(--transition-base);
}

.question-sidebar.sidebar-collapsed {
  width: 0;
  opacity: 0;
  overflow: hidden;
  border-right: none;
}

.sidebar-header {
  padding: var(--spacing-5);
  border-bottom: 1px solid var(--color-border);
}

.sidebar-header h3 {
  margin: 0 0 var(--spacing-3) 0;
  font-size: var(--font-size-md);
  color: var(--color-text-primary);
}

.progress-info {
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-2);
}

.question-grid {
  flex: 1;
  overflow-y: auto;
  padding: var(--spacing-4);
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--spacing-3);
  align-content: start;
}

.question-card {
  aspect-ratio: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: var(--color-bg-secondary);
  border: 2px solid transparent;
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: all var(--transition-fast);
  position: relative;
}

.question-card:hover {
  background: var(--color-primary-light-8);
  border-color: var(--color-primary);
}

.question-card.active {
  background: var(--color-primary-light-8);
  border-color: var(--color-primary);
  box-shadow: 0 0 0 2px var(--color-primary-light-7);
}

.question-card.answered {
  background: var(--color-success-light-9);
  border-color: var(--color-success);
}

.question-card.answered .q-num {
  color: var(--color-success);
}

.question-card.marked {
  border-color: var(--color-warning);
}

.question-card.marked::after {
  content: '';
  position: absolute;
  top: -2px;
  right: -2px;
  width: 0;
  height: 0;
  border-style: solid;
  border-width: 0 20px 20px 0;
  border-color: transparent var(--color-warning) transparent transparent;
}

.q-num {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.q-type {
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  margin-top: 2px;
}

.mark-icon {
  position: absolute;
  top: var(--spacing-1);
  right: var(--spacing-1);
  color: var(--color-warning);
  font-size: var(--font-size-base);
}

.draft-status {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--spacing-2);
  padding: var(--spacing-3);
  border-top: 1px solid var(--color-border);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.draft-status .saved-icon {
  color: var(--color-success);
}

.question-main {
  flex: 1;
  overflow-y: auto;
  padding: var(--spacing-5);
  min-width: 0;
}

.question-card-main {
  background: var(--color-bg-primary);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  min-height: 100%;
}

.question-header-main {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--spacing-5) var(--spacing-6);
  border-bottom: 1px solid var(--color-border);
}

.q-info {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.q-num-big {
  font-size: var(--font-size-xl);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.question-body-main {
  padding: var(--spacing-6);
}

.q-title h3 {
  margin: 0 0 var(--spacing-4) 0;
  font-size: var(--font-size-lg);
  color: var(--color-text-primary);
  line-height: var(--line-height-relaxed);
}

.q-description {
  color: var(--color-text-regular);
  line-height: var(--line-height-relaxed);
  font-size: var(--font-size-md);
  margin-bottom: var(--spacing-8);
  padding: var(--spacing-4) var(--spacing-5);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-md);
}

.io-desc {
  margin-bottom: var(--spacing-5);
}

.desc-item {
  margin-bottom: var(--spacing-3);
}

.desc-item strong {
  color: var(--color-text-primary);
}

.desc-item pre {
  margin: var(--spacing-2) 0 0 0;
  padding: var(--spacing-3);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-sm);
  font-size: var(--font-size-sm);
  white-space: pre-wrap;
}

.programming-section {
  margin-top: var(--spacing-5);
}

.code-editor-section {
  margin: var(--spacing-5) 0;
}

.editor-toolbar-main {
  display: flex;
  gap: var(--spacing-3);
  margin-bottom: var(--spacing-4);
  padding: var(--spacing-3);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-md);
}

.monaco-editor-container {
  height: calc(100vh - 420px);
  min-height: 300px;
  max-height: 700px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  overflow: hidden;
}

.run-output-main {
  margin-top: var(--spacing-5);
}

.run-stats {
  display: flex;
  gap: var(--spacing-5);
  margin-top: var(--spacing-3);
  padding: var(--spacing-3) var(--spacing-4);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-sm);
}

.run-stats .stat-item {
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
  font-weight: var(--font-weight-medium);
}

.case-results-list {
  margin-top: var(--spacing-3);
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-2);
}

.case-result-item {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  padding: var(--spacing-1) var(--spacing-3);
  border-radius: var(--radius-sm);
  font-size: var(--font-size-xs);
}

.case-result-item.case-pass {
  background: var(--color-success-light-9);
  border: 1px solid var(--color-success-light-7);
}

.case-result-item.case-fail {
  background: var(--color-danger-light-9);
  border: 1px solid var(--color-danger-light-7);
}

.case-index {
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.case-detail {
  color: var(--color-text-secondary);
}

.output-content {
  margin-top: var(--spacing-3);
}

.output-content pre {
  background: var(--color-bg-tertiary);
  color: var(--color-border-light);
  padding: var(--spacing-4);
  border-radius: var(--radius-md);
  white-space: pre-wrap;
  max-height: 300px;
  overflow-y: auto;
  margin: 0;
  font-size: var(--font-size-sm);
  font-family: var(--font-mono);
}

.choice-section {
  margin-top: var(--spacing-5);
}

.choice-list-main {
  margin: var(--spacing-6) 0;
}

.choice-item {
  display: flex;
  align-items: flex-start;
  padding: var(--spacing-4) var(--spacing-5);
  margin-bottom: var(--spacing-3);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-md);
  transition: all var(--transition-fast);
  border: 2px solid transparent;
  width: 100%;
  box-sizing: border-box;
}

.choice-item :deep(.el-radio__label),
.choice-item :deep(.el-checkbox__label) {
  white-space: normal;
  word-break: break-word;
  line-height: var(--line-height-relaxed);
}

.choice-item:hover {
  background: var(--color-primary-light-8);
  border-color: var(--color-primary);
}

.choice-item.is-checked {
  background: var(--color-primary-light-8);
  border-color: var(--color-primary);
  box-shadow: 0 0 0 2px var(--color-primary-light-7);
}

.choice-text {
  color: var(--color-text-primary);
  line-height: var(--line-height-relaxed);
  white-space: normal;
  word-break: break-word;
}

.fill-blank-section {
  margin: var(--spacing-6) 0;
}

.question-footer {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: var(--spacing-6);
  padding: var(--spacing-5) var(--spacing-6);
  border-top: 1px solid var(--color-border);
}

.page-info {
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
}

.info-sidebar {
  width: 300px;
  background: var(--color-bg-primary);
  border-left: 1px solid var(--color-border);
  padding: var(--spacing-5);
  overflow-y: auto;
  flex-shrink: 0;
}

.info-card {
  background: var(--color-bg-secondary);
  border-radius: var(--radius-lg);
  padding: var(--spacing-5);
  margin-bottom: var(--spacing-5);
}

.info-card h4 {
  margin: 0 0 var(--spacing-4) 0;
  font-size: var(--font-size-md);
  color: var(--color-text-primary);
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
}

.info-item {
  display: flex;
  justify-content: space-between;
  padding: var(--spacing-3) 0;
  border-bottom: 1px solid var(--color-border);
}

.info-item:last-child {
  border-bottom: none;
}

.info-item .label {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.info-item .value {
  color: var(--color-text-primary);
  font-weight: var(--font-weight-medium);
  font-size: var(--font-size-sm);
}

.progress-detail {
  display: flex;
  justify-content: space-between;
  margin-top: var(--spacing-3);
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
}

.tips-list {
  list-style: none;
  padding: 0;
  margin: 0;
}

.tips-list li {
  padding: var(--spacing-2) 0;
  color: var(--color-text-regular);
  font-size: var(--font-size-sm);
  line-height: var(--line-height-relaxed);
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
}

.tips-list li::before {
  content: '•';
  color: var(--color-primary);
  font-weight: var(--font-weight-bold);
}

.submit-confirm {
  padding: var(--spacing-3) 0;
}

.warn-item, .ok-item {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
  padding: var(--spacing-3) var(--spacing-4);
  border-radius: var(--radius-md);
  margin-bottom: var(--spacing-3);
}

.warn-item {
  background: var(--color-danger-light-9);
}

.ok-item {
  background: var(--color-success-light-9);
}

.warn-icon {
  color: var(--color-danger);
  font-size: var(--font-size-lg);
}

.mark-icon-warn {
  color: var(--color-warning);
  font-size: var(--font-size-lg);
}

.ok-icon {
  color: var(--color-success);
  font-size: var(--font-size-lg);
}

.warn-item strong, .ok-item strong {
  color: var(--color-text-primary);
}

.confirm-text {
  text-align: center;
  color: var(--color-text-regular);
  margin: var(--spacing-3) 0 0 0;
  font-size: var(--font-size-base);
}

.exam-paused-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.7);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 9999;
}

.paused-content {
  background: var(--color-bg-primary);
  border-radius: var(--radius-xl);
  padding: var(--spacing-12) var(--spacing-16);
  text-align: center;
  box-shadow: var(--shadow-xl);
}

.paused-content h2 {
  margin: var(--spacing-5) 0 var(--spacing-3) 0;
  font-size: var(--font-size-3xl);
  color: var(--color-warning);
}

.paused-warning-icon {
  color: var(--color-warning);
}

.paused-content p {
  margin: var(--spacing-2) 0;
  font-size: var(--font-size-md);
  color: var(--color-text-regular);
}

.paused-tip {
  color: var(--color-text-secondary) !important;
  font-size: var(--font-size-base) !important;
  margin-top: var(--spacing-4) !important;
}

/* Question fade transition */
.question-fade-enter-active,
.question-fade-leave-active {
  transition: opacity var(--transition-fast);
}

.question-fade-enter-from,
.question-fade-leave-to {
  opacity: 0;
}

/* Responsive design */
@media screen and (max-width: 1024px) {
  .sidebar-toggle-btn {
    display: flex;
  }

  .question-sidebar {
    position: absolute;
    top: 0;
    left: 0;
    height: 100%;
    z-index: 150;
    box-shadow: var(--shadow-md);
  }

  .question-sidebar.sidebar-collapsed {
    width: 0;
    opacity: 0;
    box-shadow: none;
  }

  .info-sidebar {
    display: none;
  }

  .exam-header-bar {
    padding: var(--spacing-3) var(--spacing-4);
  }

  .header-left h2 {
    font-size: var(--font-size-md);
  }

  .timer-display {
    font-size: var(--font-size-xl);
    padding: var(--spacing-2) var(--spacing-4);
  }

  .timer-display.warning {
    font-size: var(--font-size-xl);
  }

  .timer-display.danger {
    font-size: var(--font-size-2xl);
  }

  .question-main {
    padding: var(--spacing-3);
  }

  .question-body-main {
    padding: var(--spacing-4);
  }

  .question-header-main {
    padding: var(--spacing-4);
  }

  .monaco-editor-container {
    height: calc(100vh - 380px);
    min-height: 250px;
  }
}

@media screen and (max-width: 768px) {
  .exam-header-bar {
    padding: var(--spacing-2) var(--spacing-3);
    flex-wrap: wrap;
    gap: var(--spacing-2);
  }

  .header-left h2 {
    font-size: var(--font-size-base);
  }

  .header-center {
    order: -1;
    width: 100%;
    justify-content: center;
  }

  .timer-display {
    font-size: var(--font-size-lg);
    padding: var(--spacing-1) var(--spacing-4);
  }

  .header-right {
    gap: var(--spacing-2);
  }

  .question-grid {
    grid-template-columns: repeat(3, 1fr);
    gap: var(--spacing-2);
    padding: var(--spacing-3);
  }

  .question-body-main {
    padding: var(--spacing-3);
  }

  .editor-toolbar-main {
    flex-wrap: wrap;
  }

  .monaco-editor-container {
    height: calc(100vh - 400px);
    min-height: 200px;
  }

  .choice-item {
    padding: var(--spacing-3) var(--spacing-4);
  }
}
</style>
