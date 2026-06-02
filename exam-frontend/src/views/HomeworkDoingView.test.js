import { describe, it, expect, beforeEach, vi } from 'vitest'
import { shallowMount } from '@vue/test-utils'
import { nextTick } from 'vue'
import HomeworkDoingView from './HomeworkDoingView.vue'

// ─── Mocks ────────────────────────────────────────────────────────────────────

const mockHomeworkId = 'hw-123'

// Mock vue-router
const mockPush = vi.fn()
const mockBack = vi.fn()
vi.mock('vue-router', () => ({
  useRoute: () => ({
    params: { homeworkId: mockHomeworkId }
  }),
  useRouter: () => ({
    push: mockPush,
    back: mockBack
  })
}))

// Mock API
vi.mock('../api', () => ({
  homeworkAPI: {
    get: vi.fn(),
    getQuestions: vi.fn(),
    submit: vi.fn(),
    finish: vi.fn()
  },
  questionAPI: {
    get: vi.fn()
  },
  practiceAPI: {
    runCode: vi.fn()
  }
}))

// Mock element-plus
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
    }
  }
})

// Mock @element-plus/icons-vue
vi.mock('@element-plus/icons-vue', () => ({
  Notebook: { name: 'Notebook', template: '<span />' }
}))

import { homeworkAPI, questionAPI, practiceAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'

// ─── Test Data ────────────────────────────────────────────────────────────────

const mockHomework = {
  id: mockHomeworkId,
  name: '数据结构作业',
  endAt: '2026-06-15T23:59:00'
}

const mockHomeworkQuestions = [
  { questionId: 101 },
  { questionId: 102 },
  { questionId: 103 },
  { questionId: 104 },
  { questionId: 105 }
]

const mockQuestionDetails = {
  101: { id: 101, type: 'SINGLE_CHOICE', title: '单选题1', score: 5, description: '请选择', difficulty: 'EASY', choiceOptions: ['选项A', '选项B', '选项C'] },
  102: { id: 102, type: 'MULTIPLE_CHOICE', title: '多选题1', score: 10, description: '请多选', difficulty: 'MEDIUM', choiceOptions: ['选项A', '选项B', '选项C', '选项D'] },
  103: { id: 103, type: 'TRUE_FALSE', title: '判断题1', score: 5, description: '判断对错', difficulty: 'EASY', choiceOptions: ['正确', '错误'] },
  104: { id: 104, type: 'FILL_BLANK', title: '填空题1', score: 10, description: '请填空', difficulty: 'MEDIUM' },
  105: { id: 105, type: 'PROGRAMMING', title: '编程题1', score: 20, description: '请编程', difficulty: 'HARD' }
}

// ─── Helpers ──────────────────────────────────────────────────────────────────

// Flush all pending promises
const flushPromises = () => new Promise(resolve => setTimeout(resolve, 0))

const elementPlusStubs = {
  ElButton: { template: '<button class="el-button-stub"><slot /></button>', props: ['type', 'loading', 'disabled'] },
  ElIcon: { template: '<span class="el-icon-stub"><slot /></span>' },
  ElTag: { template: '<span class="el-tag-stub"><slot /></span>', props: ['type', 'effect'] },
  ElCard: { template: '<div class="el-card-stub"><slot /><slot name="header" /></div>' },
  ElRow: { template: '<div class="el-row-stub"><slot /></div>' },
  ElCol: { template: '<div class="el-col-stub"><slot /></div>', props: ['span'] },
  ElInput: { template: '<input class="el-input-stub" />', props: ['modelValue', 'placeholder', 'type', 'rows'] },
  ElSelect: { template: '<select class="el-select-stub"><slot /></select>', props: ['modelValue'] },
  ElOption: { template: '<option class="el-option-stub" />', props: ['label', 'value'] }
}

const createWrapper = async (options = {}) => {
  const wrapper = shallowMount(HomeworkDoingView, {
    global: {
      stubs: elementPlusStubs,
      ...options
    }
  })
  // Wait for onMounted → loadHomework (nested Promise.all)
  await flushPromises()
  await nextTick()
  await flushPromises()
  await nextTick()
  return wrapper
}

const setupSuccessfulMocks = () => {
  homeworkAPI.get.mockResolvedValue({ success: true, data: mockHomework })
  homeworkAPI.getQuestions.mockResolvedValue({ success: true, data: mockHomeworkQuestions })
  questionAPI.get.mockImplementation((id) =>
    Promise.resolve({ success: true, data: mockQuestionDetails[id] || mockQuestionDetails[101] })
  )
  homeworkAPI.submit.mockResolvedValue({ success: true })
  homeworkAPI.finish.mockResolvedValue({ success: true })
  practiceAPI.runCode.mockResolvedValue({ success: true, data: { stdout: 'Hello World' } })
}

// ─── Tests ────────────────────────────────────────────────────────────────────

describe('HomeworkDoingView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    localStorage.clear()
    setupSuccessfulMocks()
  })

  // ── 1. Component renders homework info when loaded ──

  it('renders homework name after successful load', async () => {
    const wrapper = await createWrapper()
    expect(homeworkAPI.get).toHaveBeenCalledWith(mockHomeworkId)
    expect(wrapper.vm.homework).toBeTruthy()
    expect(wrapper.vm.homework.name).toBe('数据结构作业')
  })

  it('shows default title when homework is not loaded', async () => {
    homeworkAPI.get.mockResolvedValue({ success: false })
    const wrapper = await createWrapper()
    expect(wrapper.vm.homework).toBeNull()
  })

  it('populates questions from API response', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.questions).toHaveLength(5)
  })

  it('shows error message when loading homework fails', async () => {
    homeworkAPI.get.mockRejectedValue(new Error('Network error'))
    const wrapper = await createWrapper()
    expect(ElMessage.error).toHaveBeenCalledWith('加载作业失败')
  })

  // ── 2. Answer submission for different question types ──

  it('selects single choice answer correctly', async () => {
    const wrapper = await createWrapper()
    const question = mockQuestionDetails[101]
    wrapper.vm.selectOption(question, 0) // Select option A
    expect(wrapper.vm.answers[question.id]).toBe('A')
  })

  it('selects multiple choice answer by toggling options', async () => {
    const wrapper = await createWrapper()
    const question = mockQuestionDetails[102]
    wrapper.vm.selectOption(question, 0) // Select A
    expect(wrapper.vm.answers[question.id]).toBe('A')
    wrapper.vm.selectOption(question, 2) // Select C
    expect(wrapper.vm.answers[question.id]).toBe('AC')
    wrapper.vm.selectOption(question, 0) // Deselect A
    expect(wrapper.vm.answers[question.id]).toBe('C')
  })

  it('selects true/false answer correctly', async () => {
    const wrapper = await createWrapper()
    const question = mockQuestionDetails[103]
    wrapper.vm.selectOption(question, 0) // Select first option (A = 正确)
    expect(wrapper.vm.answers[question.id]).toBe('A')
  })

  it('detects if option is selected for single choice', async () => {
    const wrapper = await createWrapper()
    const question = mockQuestionDetails[101]
    wrapper.vm.answers[question.id] = 'A'
    expect(wrapper.vm.isOptionSelected(question, 0)).toBe(true)
    expect(wrapper.vm.isOptionSelected(question, 1)).toBe(false)
  })

  it('detects if option is selected for multiple choice', async () => {
    const wrapper = await createWrapper()
    const question = mockQuestionDetails[102]
    wrapper.vm.answers[question.id] = 'AC'
    expect(wrapper.vm.isOptionSelected(question, 0)).toBe(true) // A
    expect(wrapper.vm.isOptionSelected(question, 1)).toBe(false) // B
    expect(wrapper.vm.isOptionSelected(question, 2)).toBe(true) // C
  })

  // ── 3. Save draft mechanism ──

  it('saves answer to localStorage on selectOption', async () => {
    const wrapper = await createWrapper()
    const question = mockQuestionDetails[101]
    wrapper.vm.selectOption(question, 1) // Select B
    expect(localStorage.getItem(`homework_${mockHomeworkId}_q_${question.id}`)).toBe('B')
  })

  it('saves answer to localStorage via saveAnswer', async () => {
    const wrapper = await createWrapper()
    await wrapper.vm.saveAnswer(101, 'C')
    expect(localStorage.getItem(`homework_${mockHomeworkId}_q_101`)).toBe('C')
  })

  it('saves empty string when answer is falsy', async () => {
    const wrapper = await createWrapper()
    await wrapper.vm.saveAnswer(101, null)
    expect(localStorage.getItem(`homework_${mockHomeworkId}_q_101`)).toBe('')
  })

  // ── 4. Submit homework flow ──

  it('submits homework successfully after confirmation', async () => {
    ElMessageBox.confirm.mockResolvedValue('confirm')
    const wrapper = await createWrapper()
    wrapper.vm.answers = { 101: 'A', 102: 'AC' }
    await wrapper.vm.finishHomework()
    await flushPromises()
    expect(wrapper.vm.finishing).toBe(false)
    expect(homeworkAPI.finish).toHaveBeenCalledWith(mockHomeworkId)
    expect(ElMessage.success).toHaveBeenCalledWith('作业提交成功')
    expect(mockPush).toHaveBeenCalledWith('/student')
  })

  it('submits each answer before finishing homework', async () => {
    ElMessageBox.confirm.mockResolvedValue('confirm')
    const wrapper = await createWrapper()
    wrapper.vm.answers = { 101: 'A', 102: 'BC' }
    await wrapper.vm.finishHomework()
    await flushPromises()
    expect(homeworkAPI.submit).toHaveBeenCalledWith(mockHomeworkId, {
      questionId: 101,
      selectedOption: 'A'
    })
    expect(homeworkAPI.submit).toHaveBeenCalledWith(mockHomeworkId, {
      questionId: 102,
      selectedOption: 'BC'
    })
  })

  it('cancels homework submission when user declines confirmation', async () => {
    ElMessageBox.confirm.mockRejectedValue('cancel')
    const wrapper = await createWrapper()
    wrapper.vm.answers = { 101: 'A' }
    await wrapper.vm.finishHomework()
    await flushPromises()
    expect(homeworkAPI.finish).not.toHaveBeenCalled()
    expect(ElMessage.error).not.toHaveBeenCalled()
  })

  it('shows error when finishHomework fails with non-cancel error', async () => {
    ElMessageBox.confirm.mockResolvedValue('confirm')
    homeworkAPI.finish.mockRejectedValue(new Error('Server error'))
    const wrapper = await createWrapper()
    await wrapper.vm.finishHomework()
    await flushPromises()
    expect(ElMessage.error).toHaveBeenCalled()
  })

  // ── 5. Time display (deadline) ──

  it('formats date string correctly', async () => {
    const wrapper = await createWrapper()
    const result = wrapper.vm.formatDate('2026-06-15T23:59:00')
    expect(result).not.toBe('-')
  })

  it('formats array date correctly', async () => {
    const wrapper = await createWrapper()
    const result = wrapper.vm.formatDate([2026, 6, 15, 23, 59, 0])
    expect(result).not.toBe('-')
  })

  it('returns dash for null/undefined date', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.formatDate(null)).toBe('-')
    expect(wrapper.vm.formatDate(undefined)).toBe('-')
  })

  // ── 6. Question navigation ──

  it('navigates to different question by setting currentQuestionIndex', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.currentQuestionIndex).toBe(0)
    wrapper.vm.currentQuestionIndex = 2
    await nextTick()
    expect(wrapper.vm.currentQuestionIndex).toBe(2)
    expect(wrapper.vm.currentQuestion.id).toBe(103)
  })

  it('computes currentQuestion based on currentQuestionIndex', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.currentQuestion).toBeTruthy()
    expect(wrapper.vm.currentQuestion.type).toBe('SINGLE_CHOICE')
    wrapper.vm.currentQuestionIndex = 1
    await nextTick()
    expect(wrapper.vm.currentQuestion.type).toBe('MULTIPLE_CHOICE')
  })

  it('returns null currentQuestion when questions are empty', async () => {
    homeworkAPI.getQuestions.mockResolvedValue({ success: true, data: [] })
    const wrapper = await createWrapper()
    expect(wrapper.vm.currentQuestion).toBeNull()
  })

  // ── Additional: Code run/submit ──

  it('runs code successfully for programming question', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestionIndex = 4 // PROGRAMMING
    wrapper.vm.codeAnswers = { 105: 'print("hello")' }
    await nextTick()
    await wrapper.vm.runCode()
    await flushPromises()
    expect(practiceAPI.runCode).toHaveBeenCalledWith({
      questionId: 105,
      languageId: 71,
      sourceCode: 'print("hello")'
    })
    expect(wrapper.vm.runResult).toBe('Hello World')
  })

  it('warns when running code without input', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestionIndex = 4 // PROGRAMMING
    wrapper.vm.codeAnswers = { 105: '' }
    await nextTick()
    await wrapper.vm.runCode()
    expect(ElMessage.warning).toHaveBeenCalledWith('请输入代码')
    expect(practiceAPI.runCode).not.toHaveBeenCalled()
  })

  it('submits code for programming question successfully', async () => {
    homeworkAPI.submit.mockResolvedValue({ success: true, data: { score: 20, status: 'Accepted' } })
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestionIndex = 4 // PROGRAMMING
    wrapper.vm.codeAnswers = { 105: 'print("hello")' }
    await nextTick()
    await wrapper.vm.submitCode()
    await flushPromises()
    expect(homeworkAPI.submit).toHaveBeenCalledWith(mockHomeworkId, {
      questionId: 105,
      languageId: 71,
      sourceCode: 'print("hello")'
    })
    expect(ElMessage.success).toHaveBeenCalledWith('提交成功')
  })

  it('shows error when code submission fails', async () => {
    homeworkAPI.submit.mockRejectedValue(new Error('Submit failed'))
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestionIndex = 4 // PROGRAMMING
    wrapper.vm.codeAnswers = { 105: 'print("hello")' }
    await nextTick()
    await wrapper.vm.submitCode()
    await flushPromises()
    expect(ElMessage.error).toHaveBeenCalled()
  })

  // ── Helper functions ──

  it('returns correct question type tag colors', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.getQuestionTypeTag('SINGLE_CHOICE')).toBe('primary')
    expect(wrapper.vm.getQuestionTypeTag('MULTIPLE_CHOICE')).toBe('warning')
    expect(wrapper.vm.getQuestionTypeTag('TRUE_FALSE')).toBe('info')
    expect(wrapper.vm.getQuestionTypeTag('FILL_BLANK')).toBe('success')
    expect(wrapper.vm.getQuestionTypeTag('PROGRAMMING')).toBe('danger')
  })

  it('returns correct question type labels', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.getQuestionTypeLabel('SINGLE_CHOICE')).toBe('单选题')
    expect(wrapper.vm.getQuestionTypeLabel('MULTIPLE_CHOICE')).toBe('多选题')
    expect(wrapper.vm.getQuestionTypeLabel('TRUE_FALSE')).toBe('判断题')
    expect(wrapper.vm.getQuestionTypeLabel('FILL_BLANK')).toBe('填空题')
    expect(wrapper.vm.getQuestionTypeLabel('PROGRAMMING')).toBe('编程题')
  })

  it('returns correct difficulty labels and types', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.getDifficultyLabel('EASY')).toBe('简单')
    expect(wrapper.vm.getDifficultyLabel('MEDIUM')).toBe('中等')
    expect(wrapper.vm.getDifficultyLabel('HARD')).toBe('困难')
    expect(wrapper.vm.getDifficultyType('EASY')).toBe('success')
    expect(wrapper.vm.getDifficultyType('MEDIUM')).toBe('warning')
    expect(wrapper.vm.getDifficultyType('HARD')).toBe('danger')
  })

  it('returns fallback for unknown question type', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.getQuestionTypeLabel('UNKNOWN')).toBe('UNKNOWN')
    expect(wrapper.vm.getQuestionTypeTag('UNKNOWN')).toBe('info')
  })

  it('sets loading to false after loadHomework completes', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.loading).toBe(false)
  })

  it('sets loading to false even when loadHomework fails', async () => {
    homeworkAPI.get.mockRejectedValue(new Error('fail'))
    const wrapper = await createWrapper()
    expect(wrapper.vm.loading).toBe(false)
  })
})
