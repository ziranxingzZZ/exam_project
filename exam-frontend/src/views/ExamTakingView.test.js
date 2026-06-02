import { describe, it, expect, beforeEach, vi, afterEach } from 'vitest'
import { shallowMount } from '@vue/test-utils'
import { nextTick } from 'vue'
import ExamTakingView from './ExamTakingView.vue'

// ─── Mocks ────────────────────────────────────────────────────────────────────

const mockExamId = 'exam-123'

// Mock vue-router
const mockPush = vi.fn()
vi.mock('vue-router', () => ({
  useRoute: () => ({
    params: { examId: mockExamId }
  }),
  useRouter: () => ({
    push: mockPush
  })
}))

// Mock API
vi.mock('../api', () => ({
  examTakingAPI: {
    getPaper: vi.fn(),
    submit: vi.fn(),
    run: vi.fn(),
    saveDraft: vi.fn(),
    getDrafts: vi.fn(),
    finish: vi.fn(),
    getResult: vi.fn(),
    reportViolation: vi.fn()
  },
  examMonitoringAPI: {
    startExam: vi.fn(),
    heartbeat: vi.fn(),
    recordScreenSwitch: vi.fn(),
    recordCopyPaste: vi.fn(),
    recordAnomaly: vi.fn(),
    getSwitchLimit: vi.fn()
  }
}))

// Mock useWebSocket composable
const mockWsOn = vi.fn()
const mockWsOff = vi.fn()
const mockWsJoinExam = vi.fn()
const mockWsLeaveExam = vi.fn()
vi.mock('../composables/useWebSocket', () => ({
  useWebSocket: () => ({
    connectionState: { value: 'CONNECTED' },
    lastError: { value: null },
    reconnectAttempts: { value: 0 },
    connect: vi.fn(),
    disconnect: vi.fn(),
    send: vi.fn(),
    joinExam: mockWsJoinExam,
    leaveExam: mockWsLeaveExam,
    on: mockWsOn,
    off: mockWsOff
  })
}))

// Mock element-plus (ElMessage etc.)
vi.mock('element-plus', async () => {
  const actual = await vi.importActual('element-plus')
  return {
    ...actual,
    ElMessage: {
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn(),
      info: vi.fn()
    },
    ElMessageBox: {
      alert: vi.fn(() => Promise.resolve()),
      confirm: vi.fn(() => Promise.resolve())
    },
    ElNotification: vi.fn()
  }
})

// Mock @element-plus/icons-vue
vi.mock('@element-plus/icons-vue', () => ({
  Loading: { name: 'Loading', template: '<span />' },
  Timer: { name: 'Timer', template: '<span />' },
  Document: { name: 'Document', template: '<span />' },
  Warning: { name: 'Warning', template: '<span />' },
  Flag: { name: 'Flag', template: '<span />' },
  FullScreen: { name: 'FullScreen', template: '<span />' },
  CircleCheck: { name: 'CircleCheck', template: '<span />' },
  VideoPlay: { name: 'VideoPlay', template: '<span />' },
  Upload: { name: 'Upload', template: '<span />' },
  DArrowLeft: { name: 'DArrowLeft', template: '<span />' },
  DArrowRight: { name: 'DArrowRight', template: '<span />' },
  TrendCharts: { name: 'TrendCharts', template: '<span />' },
  Monitor: { name: 'Monitor', template: '<span />' },
  DocumentCopy: { name: 'DocumentCopy', template: '<span />' },
  FolderOpened: { name: 'FolderOpened', template: '<span />' }
}))

// Mock monaco-editor
vi.mock('monaco-editor', () => ({}))

import { examTakingAPI, examMonitoringAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'

// ─── Test Data ────────────────────────────────────────────────────────────────

const mockExamInfo = {
  id: mockExamId,
  name: '期末考试',
  durationMinutes: 120,
  totalScore: 100,
  startAt: '2026-06-01T09:00:00',
  endAt: '2026-06-01T11:00:00',
  enableFullscreen: true,
  maxSwitchCount: 3,
  autoSubmitOnViolation: true
}

const mockQuestions = [
  { id: 'q1', type: 'SINGLE_CHOICE', title: '单选题1', score: 5, description: '请选择', choiceOptions: ['选项A', '选项B', '选项C'] },
  { id: 'q2', type: 'MULTIPLE_CHOICE', title: '多选题1', score: 10, description: '请多选', choiceOptions: ['选项A', '选项B', '选项C'] },
  { id: 'q3', type: 'TRUE_FALSE', title: '判断题1', score: 5, description: '判断对错' },
  { id: 'q4', type: 'FILL_BLANK', title: '填空题1', score: 10, description: '请填空' },
  { id: 'q5', type: 'PROGRAMMING', title: '编程题1', score: 20, description: '请编程', inputDesc: '输入描述', outputDesc: '输出描述' }
]

const successfulPaperResponse = {
  success: true,
  data: {
    exam: mockExamInfo,
    questions: mockQuestions,
    deadlineAt: new Date(Date.now() + 120 * 60 * 1000).toISOString()
  }
}

// ─── Helpers ──────────────────────────────────────────────────────────────────

// Stub all Element Plus components to keep shallow mount lightweight
const elementPlusStubs = {
  ElDialog: { template: '<div class="el-dialog-stub"><slot /><slot name="footer" /></div>', props: ['modelValue'] },
  ElButton: { template: '<button class="el-button-stub"><slot /></button>', props: ['type', 'loading', 'disabled', 'size'] },
  ElIcon: { template: '<span class="el-icon-stub"><slot /></span>' },
  ElTag: { template: '<span class="el-tag-stub"><slot /></span>', props: ['size', 'type'] },
  ElResult: { template: '<div class="el-result-stub"><slot name="sub-title" /><slot name="extra" /></div>', props: ['icon', 'title'] },
  ElDivider: { template: '<hr class="el-divider-stub" />' },
  ElAlert: { template: '<div class="el-alert-stub"><slot /></div>', props: ['title', 'type', 'closable', 'showIcon'] },
  ElProgress: { template: '<div class="el-progress-stub" />', props: ['percentage', 'color', 'strokeWidth'] },
  ElTooltip: { template: '<div class="el-tooltip-stub"><slot /></div>', props: ['content', 'placement'] },
  ElSelect: { template: '<select class="el-select-stub"><slot /></select>', props: ['modelValue'] },
  ElOption: { template: '<option class="el-option-stub" />', props: ['label', 'value'] },
  ElInput: { template: '<input class="el-input-stub" />', props: ['modelValue', 'placeholder', 'size'] },
  ElRadioGroup: { template: '<div class="el-radio-group-stub"><slot /></div>', props: ['modelValue'] },
  ElRadio: { template: '<label class="el-radio-stub"><slot /></label>', props: ['label'] },
  ElCheckboxGroup: { template: '<div class="el-checkbox-group-stub"><slot /></div>', props: ['modelValue'] },
  ElCheckbox: { template: '<label class="el-checkbox-stub"><slot /></label>', props: ['label'] },
  ElCollapse: { template: '<div class="el-collapse-stub"><slot /></div>', props: ['modelValue'] },
  ElCollapseItem: { template: '<div class="el-collapse-item-stub"><slot /></div>', props: ['title'] }
}

const createWrapper = async (options = {}) => {
  const wrapper = shallowMount(ExamTakingView, {
    global: {
      stubs: elementPlusStubs,
      ...options
    }
  })
  // Wait for onMounted → loadExam
  await nextTick()
  await nextTick()
  return wrapper
}

// ─── Tests ────────────────────────────────────────────────────────────────────

describe('ExamTakingView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.useFakeTimers()
    // Default: successful API responses
    examTakingAPI.getPaper.mockResolvedValue(successfulPaperResponse)
    examTakingAPI.getDrafts.mockResolvedValue({ success: true, data: {} })
    examTakingAPI.saveDraft.mockResolvedValue({ success: true })
    examTakingAPI.submit.mockResolvedValue({ success: true })
    examTakingAPI.run.mockResolvedValue({ success: true, data: {} })
    examTakingAPI.finish.mockResolvedValue({ success: true })
    examTakingAPI.reportViolation.mockResolvedValue({ success: true })
    examMonitoringAPI.startExam.mockResolvedValue({ success: true })
    examMonitoringAPI.getSwitchLimit.mockResolvedValue({
      success: true,
      data: { maxCount: 3, currentCount: 0, autoSubmit: true }
    })
    examMonitoringAPI.recordScreenSwitch.mockResolvedValue({ success: true, data: { currentCount: 1, remaining: 2, exceeded: false, autoSubmit: true } })
    examMonitoringAPI.recordCopyPaste.mockResolvedValue({ success: true })
    examMonitoringAPI.recordAnomaly.mockResolvedValue({ success: true })
    // localStorage mock
    localStorage.clear()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  // ── 1. Component renders exam info when loaded ──

  it('renders exam name after successful load', async () => {
    const wrapper = await createWrapper()
    expect(examTakingAPI.getPaper).toHaveBeenCalledWith(mockExamId)
    expect(wrapper.vm.examInfo).toBeTruthy()
    expect(wrapper.vm.examInfo.name).toBe('期末考试')
  })

  it('shows loading state initially', async () => {
    // Make getPaper hang so loading stays true
    examTakingAPI.getPaper.mockReturnValue(new Promise(() => {}))
    const wrapper = await createWrapper()
    expect(wrapper.vm.loading).toBe(true)
    expect(wrapper.find('.loading').exists()).toBe(true)
  })

  it('shows error state when loadExam fails', async () => {
    examTakingAPI.getPaper.mockRejectedValue(new Error('Network error'))
    const wrapper = await createWrapper()
    await nextTick()
    await nextTick()
    expect(wrapper.vm.error).toBeTruthy()
    expect(wrapper.find('.error').exists()).toBe(true)
  })

  it('shows exam intro dialog after loading', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.showExamIntro).toBe(true)
    expect(wrapper.vm.questions.length).toBe(5)
  })

  it('populates questions from API response', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.questions).toHaveLength(5)
    expect(wrapper.vm.questions[0].type).toBe('SINGLE_CHOICE')
    expect(wrapper.vm.questions[4].type).toBe('PROGRAMMING')
  })

  // ── 2. Countdown timer logic ──

  it('initializes remaining seconds from exam duration', async () => {
    const wrapper = await createWrapper()
    // durationMinutes = 120, so remainingSeconds should be 120 * 60 = 7200
    // (or from deadlineAt if provided)
    expect(wrapper.vm.remainingSeconds).toBeGreaterThan(0)
  })

  it('counts down remaining seconds each second', async () => {
    const wrapper = await createWrapper()
    // Start the exam to begin the timer
    wrapper.vm.showExamIntro = false
    wrapper.vm.startTimer()
    const before = wrapper.vm.remainingSeconds
    vi.advanceTimersByTime(1000)
    expect(wrapper.vm.remainingSeconds).toBe(before - 1)
    // Cleanup
    if (wrapper.vm.timer) clearInterval(wrapper.vm.timer)
  })

  it('computes remainingTime display in HH:MM:SS format', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.remainingSeconds = 3661 // 1h 1m 1s
    expect(wrapper.vm.remainingTime).toBe('01:01:01')
  })

  it('computes isTimeWarning when between 60s and 300s', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.remainingSeconds = 200
    expect(wrapper.vm.isTimeWarning).toBe(true)
    expect(wrapper.vm.isTimeDanger).toBe(false)
  })

  it('computes isTimeDanger when <= 60s', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.remainingSeconds = 30
    expect(wrapper.vm.isTimeDanger).toBe(true)
    expect(wrapper.vm.isTimeWarning).toBe(false)
  })

  // ── 3. Draft auto-save mechanism ──

  it('saves drafts to localStorage', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.codeDrafts = { q5: 'print("hello")' }
    wrapper.vm.choiceAnswers = { q1: 'A' }
    wrapper.vm.fillBlankAnswers = { q4: 'answer' }
    await wrapper.vm.saveDrafts()
    const saved = JSON.parse(localStorage.getItem(`exam-draft-${mockExamId}`))
    expect(saved).toBeTruthy()
    expect(saved.codeDrafts.q5).toBe('print("hello")')
    expect(saved.choiceAnswers.q1).toBe('A')
    expect(saved.fillBlankAnswers.q4).toBe('answer')
  })

  it('calls saveDraft API for each programming question with code', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.codeDrafts = { q5: 'print("hello")' }
    await wrapper.vm.saveDrafts()
    await vi.runAllTimersAsync()
    expect(examTakingAPI.saveDraft).toHaveBeenCalledWith(mockExamId, 'q5', { content: 'print("hello")' })
  })

  it('updates autoSaveStatus through saving → saved → idle cycle', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.autoSaveStatus).toBe('idle')
    wrapper.vm.saveDrafts()
    expect(wrapper.vm.autoSaveStatus).toBe('saving')
    // Wait for Promise.all inside saveDrafts to resolve
    await nextTick()
    await nextTick()
    await nextTick()
    expect(wrapper.vm.autoSaveStatus).toBe('saved')
    vi.advanceTimersByTime(2000)
    expect(wrapper.vm.autoSaveStatus).toBe('idle')
  })

  // ── 4. Anti-cheat: screen switch detection ──

  it('records screen switch when document becomes hidden', async () => {
    const wrapper = await createWrapper()
    // Anti-cheat listeners are set up in startExam → setupAntiCheat
    wrapper.vm.setupAntiCheat()
    wrapper.vm.showExamIntro = false
    await nextTick()
    // Trigger visibility change
    Object.defineProperty(document, 'hidden', { value: true, configurable: true, writable: true })
    document.dispatchEvent(new Event('visibilitychange'))
    await nextTick()
    await nextTick()
    expect(examMonitoringAPI.recordScreenSwitch).toHaveBeenCalledWith(mockExamId)
    // Cleanup
    wrapper.vm.cleanupAntiCheat()
  })

  it('auto-submits when switch limit exceeded with autoSubmit flag', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.setupAntiCheat()
    wrapper.vm.showExamIntro = false
    wrapper.vm.maxSwitchCount = 3
    await nextTick()
    // Simulate exceeded response
    examMonitoringAPI.recordScreenSwitch.mockResolvedValue({
      success: true,
      data: { currentCount: 4, remaining: 0, exceeded: true, autoSubmit: true }
    })
    Object.defineProperty(document, 'hidden', { value: true, configurable: true, writable: true })
    document.dispatchEvent(new Event('visibilitychange'))
    await nextTick()
    await nextTick()
    expect(ElMessage.error).toHaveBeenCalled()
    // Cleanup
    wrapper.vm.cleanupAntiCheat()
  })

  it('prevents copy/paste during exam', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.setupAntiCheat()
    wrapper.vm.showExamIntro = false
    await nextTick()
    const copyEvent = new Event('copy', { cancelable: true })
    document.dispatchEvent(copyEvent)
    expect(examMonitoringAPI.recordCopyPaste).toHaveBeenCalledWith(mockExamId)
    // Cleanup
    wrapper.vm.cleanupAntiCheat()
  })

  // ── 5. Submit exam flow ──

  it('submits exam successfully and navigates to result page', async () => {
    const wrapper = await createWrapper()
    await wrapper.vm.submitExam()
    expect(examTakingAPI.finish).toHaveBeenCalledWith(mockExamId)
    expect(ElMessage.success).toHaveBeenCalledWith('交卷成功')
    expect(mockPush).toHaveBeenCalledWith(`/exam/${mockExamId}/result`)
  })

  it('clears localStorage draft after successful submit', async () => {
    const wrapper = await createWrapper()
    localStorage.setItem(`exam-draft-${mockExamId}`, JSON.stringify({ codeDrafts: {} }))
    await wrapper.vm.submitExam()
    expect(localStorage.getItem(`exam-draft-${mockExamId}`)).toBeNull()
  })

  it('shows error message when submit fails', async () => {
    examTakingAPI.finish.mockRejectedValue({ response: { status: 500, data: { message: 'Server error' } } })
    const wrapper = await createWrapper()
    await wrapper.vm.submitExam()
    expect(ElMessage.error).toHaveBeenCalled()
    expect(mockPush).not.toHaveBeenCalled()
  })

  // ── 6. Answer submission for different question types ──

  it('submits single choice answer', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 0 // SINGLE_CHOICE
    wrapper.vm.choiceAnswers = { q1: 'A' }
    await wrapper.vm.submitChoice()
    expect(examTakingAPI.submit).toHaveBeenCalledWith(mockExamId, {
      questionId: 'q1',
      selectedOption: 'A'
    })
    expect(wrapper.vm.submittedQuestions.has('q1')).toBe(true)
  })

  it('submits multiple choice answer as comma-separated string', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 1 // MULTIPLE_CHOICE
    wrapper.vm.choiceAnswers = { q2: ['A', 'C'] }
    await wrapper.vm.submitChoice()
    expect(examTakingAPI.submit).toHaveBeenCalledWith(mockExamId, {
      questionId: 'q2',
      selectedOption: 'A,C'
    })
  })

  it('submits true/false answer', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 2 // TRUE_FALSE
    wrapper.vm.choiceAnswers = { q3: 'TRUE' }
    await wrapper.vm.submitChoice()
    expect(examTakingAPI.submit).toHaveBeenCalledWith(mockExamId, {
      questionId: 'q3',
      selectedOption: 'TRUE'
    })
  })

  it('submits fill-blank answer', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 3 // FILL_BLANK
    wrapper.vm.fillBlankAnswers = { q4: '42' }
    await wrapper.vm.submitFillBlank()
    expect(examTakingAPI.submit).toHaveBeenCalledWith(mockExamId, {
      questionId: 'q4',
      selectedOption: '42'
    })
  })

  it('submits programming code answer', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 4 // PROGRAMMING
    wrapper.vm.codeDrafts = { q5: 'print("hello")' }
    // No editor, so it falls back to codeDrafts
    await wrapper.vm.submitCode()
    expect(examTakingAPI.submit).toHaveBeenCalledWith(mockExamId, {
      questionId: 'q5',
      sourceCode: 'print("hello")',
      languageId: 71
    })
  })

  // ── Additional critical flows ──

  it('warns when submitting choice without selecting an answer', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 0
    wrapper.vm.choiceAnswers = {}
    await wrapper.vm.submitChoice()
    expect(ElMessage.warning).toHaveBeenCalledWith('请选择答案')
    expect(examTakingAPI.submit).not.toHaveBeenCalled()
  })

  it('warns when submitting fill-blank without entering an answer', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 3
    wrapper.vm.fillBlankAnswers = { q4: '' }
    await wrapper.vm.submitFillBlank()
    expect(ElMessage.warning).toHaveBeenCalledWith('请输入答案')
    expect(examTakingAPI.submit).not.toHaveBeenCalled()
  })

  it('warns when submitting code without writing any', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 4
    wrapper.vm.codeDrafts = { q5: '' }
    await wrapper.vm.submitCode()
    expect(ElMessage.warning).toHaveBeenCalledWith('请先输入代码再提交')
    expect(examTakingAPI.submit).not.toHaveBeenCalled()
  })

  it('computes answered/unanswered/progress correctly', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.submittedQuestions = new Set(['q1', 'q3'])
    expect(wrapper.vm.answeredCount).toBe(2)
    expect(wrapper.vm.unansweredCount).toBe(3)
    expect(wrapper.vm.progressPercentage).toBe(40)
  })

  it('toggles mark on current question', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 0
    wrapper.vm.markedQuestions = new Set()
    wrapper.vm.toggleMark()
    expect(wrapper.vm.markedQuestions.has('q1')).toBe(true)
    wrapper.vm.toggleMark()
    expect(wrapper.vm.markedQuestions.has('q1')).toBe(false)
  })

  it('navigates between questions with prev/next', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 0
    wrapper.vm.nextQuestion()
    expect(wrapper.vm.currentIndex).toBe(1)
    wrapper.vm.prevQuestion()
    expect(wrapper.vm.currentIndex).toBe(0)
  })

  it('does not go below 0 or above totalQuestions with prev/next', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentIndex = 0
    wrapper.vm.prevQuestion()
    expect(wrapper.vm.currentIndex).toBe(0)
    wrapper.vm.currentIndex = 4
    wrapper.vm.nextQuestion()
    expect(wrapper.vm.currentIndex).toBe(4)
  })

  it('joins WebSocket exam room after loading exam', async () => {
    await createWrapper()
    expect(mockWsJoinExam).toHaveBeenCalledWith(mockExamId)
  })

  it('leaves WebSocket exam room on unmount', async () => {
    const wrapper = await createWrapper()
    wrapper.unmount()
    expect(mockWsLeaveExam).toHaveBeenCalled()
  })

  it('starts timer, auto-save, and monitoring on startExam', async () => {
    // Mock requestFullscreen for happy-dom
    document.documentElement.requestFullscreen = vi.fn().mockResolvedValue(undefined)
    document.fullscreenElement = null

    const wrapper = await createWrapper()
    await wrapper.vm.startExam()
    expect(wrapper.vm.showExamIntro).toBe(false)
    // Timer should be running
    expect(wrapper.vm.timer).not.toBeNull()
    // Auto-save timer should be running
    expect(wrapper.vm.autoSaveTimer).not.toBeNull()
    // Monitoring should have started
    expect(examMonitoringAPI.startExam).toHaveBeenCalledWith(mockExamId)
    // Cleanup
    if (wrapper.vm.timer) clearInterval(wrapper.vm.timer)
    if (wrapper.vm.autoSaveTimer) clearInterval(wrapper.vm.autoSaveTimer)
    wrapper.vm.cleanupAntiCheat()
  })

  it('handles 401 error during loadExam with proper message', async () => {
    examTakingAPI.getPaper.mockRejectedValue({ response: { status: 401 } })
    const wrapper = await createWrapper()
    await nextTick()
    await nextTick()
    expect(wrapper.vm.error).toBe('登录已过期，请重新登录')
  })

  it('handles 403 error during loadExam with proper message', async () => {
    examTakingAPI.getPaper.mockRejectedValue({ response: { status: 403 } })
    const wrapper = await createWrapper()
    await nextTick()
    await nextTick()
    expect(wrapper.vm.error).toBe('您没有参加该考试的权限')
  })

  it('handles 404 error during loadExam with proper message', async () => {
    examTakingAPI.getPaper.mockRejectedValue({ response: { status: 404 } })
    const wrapper = await createWrapper()
    await nextTick()
    await nextTick()
    expect(wrapper.vm.error).toBe('考试不存在或已被删除')
  })
})
