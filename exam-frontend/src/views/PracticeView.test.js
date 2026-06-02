import { describe, it, expect, beforeEach, vi } from 'vitest'
import { shallowMount } from '@vue/test-utils'
import { nextTick } from 'vue'
import PracticeView from './PracticeView.vue'

// ─── Mocks ────────────────────────────────────────────────────────────────────

// Mock vue-router
const mockPush = vi.fn()
vi.mock('vue-router', () => ({
  useRoute: () => ({}),
  useRouter: () => ({
    push: mockPush
  })
}))

// Mock user store
const mockUserStore = {
  isLoggedIn: true,
  userRole: 'STUDENT',
  user: { id: 1, username: 'student1', role: 'STUDENT' }
}
vi.mock('../store/user', () => ({
  useUserStore: () => mockUserStore
}))

// Mock practice store
const mockPracticeStore = {
  questions: [],
  completedQuestions: [],
  drafts: {},
  submissions: [],
  loading: false,
  error: null,
  loadQuestions: vi.fn(),
  markCompleted: vi.fn(),
  isCompleted: vi.fn(),
  runCode: vi.fn(),
  submitCode: vi.fn(),
  submitChoice: vi.fn(),
  saveDraft: vi.fn(),
  loadDrafts: vi.fn()
}
vi.mock('../store/practice', () => ({
  usePracticeStore: () => mockPracticeStore
}))

// Mock API
vi.mock('../api', () => ({
  wrongQuestionAPI: {
    add: vi.fn()
  },
  questionAPI: {
    get: vi.fn(),
    listPublicTestCases: vi.fn()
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
    }
  }
})

// Mock @element-plus/icons-vue
vi.mock('@element-plus/icons-vue', () => ({
  Edit: { name: 'Edit', template: '<span />' },
  Collection: { name: 'Collection', template: '<span />' },
  CircleCheck: { name: 'CircleCheck', template: '<span />' },
  Warning: { name: 'Warning', template: '<span />' },
  InfoFilled: { name: 'InfoFilled', template: '<span />' },
  User: { name: 'User', template: '<span />' },
  Search: { name: 'Search', template: '<span />' },
  Refresh: { name: 'Refresh', template: '<span />' },
  Timer: { name: 'Timer', template: '<span />' },
  Cpu: { name: 'Cpu', template: '<span />' },
  VideoPlay: { name: 'VideoPlay', template: '<span />' },
  Promotion: { name: 'Promotion', template: '<span />' }
}))

// Mock monaco-editor
vi.mock('monaco-editor', () => ({}))

import { wrongQuestionAPI, questionAPI } from '../api'
import { ElMessage } from 'element-plus'

// ─── Test Data ────────────────────────────────────────────────────────────────

const mockQuestions = [
  { id: 1, type: 'PROGRAMMING', title: '两数之和', difficulty: 'EASY', description: '给定两个整数，求和', timeLimitMs: 1000, memoryLimitMb: 256, sampleInput: '1 2', sampleOutput: '3', inputDesc: '两个整数', outputDesc: '和' },
  { id: 2, type: 'SINGLE_CHOICE', title: '单选题1', difficulty: 'MEDIUM', description: '请选择', choiceOptions: ['选项A', '选项B', '选项C'], timeLimitMs: 2000, memoryLimitMb: 128 },
  { id: 3, type: 'MULTIPLE_CHOICE', title: '多选题1', difficulty: 'HARD', description: '请多选', choiceOptions: ['选项A', '选项B', '选项C', '选项D'], timeLimitMs: 3000, memoryLimitMb: 256 },
  { id: 4, type: 'TRUE_FALSE', title: '判断题1', difficulty: 'EASY', description: '判断对错', timeLimitMs: 1000, memoryLimitMb: 64 },
  { id: 5, type: 'FILL_BLANK', title: '填空题1', difficulty: 'MEDIUM', description: '请填空', timeLimitMs: 2000, memoryLimitMb: 128 }
]

// ─── Helpers ──────────────────────────────────────────────────────────────────

const elementPlusStubs = {
  ElButton: { template: '<button class="el-button-stub"><slot /></button>', props: ['type', 'loading', 'disabled', 'size', 'link', 'icon'] },
  ElIcon: { template: '<span class="el-icon-stub"><slot /></span>', props: ['size'] },
  ElTag: { template: '<span class="el-tag-stub"><slot /></span>', props: ['type', 'effect', 'size'] },
  ElCard: { template: '<div class="el-card-stub"><slot /><slot name="header" /></div>', props: ['shadow'] },
  ElRow: { template: '<div class="el-row-stub"><slot /></div>', props: ['gutter'] },
  ElCol: { template: '<div class="el-col-stub"><slot /></div>', props: ['xs', 'sm', 'md', 'lg', 'span'] },
  ElInput: { template: '<input class="el-input-stub" />', props: ['modelValue', 'placeholder', 'type', 'rows', 'size', 'clearable', 'prefixIcon'] },
  ElSelect: { template: '<select class="el-select-stub"><slot /></select>', props: ['modelValue', 'placeholder', 'size', 'clearable'] },
  ElOption: { template: '<option class="el-option-stub" />', props: ['label', 'value'] },
  ElRadioGroup: { template: '<div class="el-radio-group-stub"><slot /></div>', props: ['modelValue'] },
  ElRadio: { template: '<label class="el-radio-stub"><slot /></label>', props: ['label'] },
  ElCheckboxGroup: { template: '<div class="el-checkbox-group-stub"><slot /></div>', props: ['modelValue'] },
  ElCheckbox: { template: '<label class="el-checkbox-stub"><slot /></label>', props: ['label'] },
  ElEmpty: { template: '<div class="el-empty-stub"><slot /></div>', props: ['description', 'imageSize'] },
  ElAlert: { template: '<div class="el-alert-stub"><slot /></div>', props: ['title', 'type', 'showIcon'] },
  ElTable: { template: '<table class="el-table-stub"><slot /></table>', props: ['data', 'size', 'border'] },
  ElTableColumn: { template: '<col class="el-table-column-stub" />', props: ['prop', 'label', 'width'] }
}

const createWrapper = async (options = {}) => {
  const wrapper = shallowMount(PracticeView, {
    global: {
      stubs: elementPlusStubs,
      ...options
    }
  })
  await nextTick()
  await nextTick()
  return wrapper
}

// ─── Tests ────────────────────────────────────────────────────────────────────

describe('PracticeView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    localStorage.clear()
    // Reset mock store state
    mockPracticeStore.questions = [...mockQuestions]
    mockPracticeStore.completedQuestions = []
    mockPracticeStore.drafts = {}
    mockPracticeStore.submissions = []
    mockPracticeStore.loading = false
    mockPracticeStore.error = null
    mockPracticeStore.loadQuestions.mockResolvedValue(undefined)
    mockPracticeStore.markCompleted.mockResolvedValue(undefined)
    mockPracticeStore.isCompleted.mockReturnValue(false)
    mockPracticeStore.runCode.mockResolvedValue({ status: 'Accepted', stdout: '3', time: '0.01', memory: '1024' })
    mockPracticeStore.submitCode.mockResolvedValue({ status: 'Accepted', score: 100 })
    mockPracticeStore.submitChoice.mockResolvedValue({ correct: true })
    wrongQuestionAPI.add.mockResolvedValue({ success: true })
    questionAPI.listPublicTestCases.mockResolvedValue({ success: true, data: [] })
    // Reset user store
    mockUserStore.isLoggedIn = true
    mockUserStore.userRole = 'STUDENT'
  })

  // ── 1. Component renders practice questions ──

  it('loads questions on mount when user is logged in as student', async () => {
    const wrapper = await createWrapper()
    expect(mockPracticeStore.loadQuestions).toHaveBeenCalled()
  })

  it('does not load questions when user is not logged in', async () => {
    mockUserStore.isLoggedIn = false
    mockPracticeStore.loadQuestions.mockClear()
    const wrapper = await createWrapper()
    expect(mockPracticeStore.loadQuestions).not.toHaveBeenCalled()
  })

  it('does not load questions when user is not a student', async () => {
    mockUserStore.userRole = 'TEACHER'
    mockPracticeStore.loadQuestions.mockClear()
    const wrapper = await createWrapper()
    expect(mockPracticeStore.loadQuestions).not.toHaveBeenCalled()
  })

  it('computes totalQuestions from store', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.totalQuestions).toBe(5)
  })

  it('computes completedCount from store', async () => {
    mockPracticeStore.completedQuestions = [1, 3]
    const wrapper = await createWrapper()
    expect(wrapper.vm.completedCount).toBe(2)
  })

  it('computes filteredQuestions from store', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.filteredQuestions).toHaveLength(5)
  })

  // ── 2. Question type filtering ──

  it('reloads questions when filter conditions change', async () => {
    const wrapper = await createWrapper()
    mockPracticeStore.loadQuestions.mockClear()
    wrapper.vm.searchKeyword = '两数'
    await nextTick()
    expect(mockPracticeStore.loadQuestions).toHaveBeenCalledWith({
      keyword: '两数',
      difficulty: '',
      type: ''
    })
  })

  it('passes difficulty filter to loadQuestions', async () => {
    const wrapper = await createWrapper()
    mockPracticeStore.loadQuestions.mockClear()
    wrapper.vm.filterDifficulty = 'EASY'
    await nextTick()
    expect(mockPracticeStore.loadQuestions).toHaveBeenCalledWith(
      expect.objectContaining({ difficulty: 'EASY' })
    )
  })

  it('passes type filter to loadQuestions', async () => {
    const wrapper = await createWrapper()
    mockPracticeStore.loadQuestions.mockClear()
    wrapper.vm.filterType = 'PROGRAMMING'
    await nextTick()
    expect(mockPracticeStore.loadQuestions).toHaveBeenCalledWith(
      expect.objectContaining({ type: 'PROGRAMMING' })
    )
  })

  // ── 3. Answer submission and feedback ──

  it('submits single choice answer correctly', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[1] // SINGLE_CHOICE
    wrapper.vm.selectedAnswer = 'A'
    await wrapper.vm.submitChoice()
    expect(mockPracticeStore.submitChoice).toHaveBeenCalledWith({
      questionId: 2,
      answer: 'A'
    })
  })

  it('submits multiple choice answer as sorted comma-separated string', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[2] // MULTIPLE_CHOICE
    wrapper.vm.multiSelectAnswers = ['C', 'A']
    await wrapper.vm.submitChoice()
    expect(mockPracticeStore.submitChoice).toHaveBeenCalledWith({
      questionId: 3,
      answer: 'A,C'
    })
  })

  it('submits true/false answer correctly', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[3] // TRUE_FALSE
    wrapper.vm.selectedAnswer = 'TRUE'
    await wrapper.vm.submitChoice()
    expect(mockPracticeStore.submitChoice).toHaveBeenCalledWith({
      questionId: 4,
      answer: 'TRUE'
    })
  })

  it('submits fill blank answer correctly', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[4] // FILL_BLANK
    wrapper.vm.fillBlankAnswer = '42'
    await wrapper.vm.submitChoice()
    expect(mockPracticeStore.submitChoice).toHaveBeenCalledWith({
      questionId: 5,
      answer: '42'
    })
  })

  it('shows success message when choice answer is correct', async () => {
    mockPracticeStore.submitChoice.mockResolvedValue({ correct: true })
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[1]
    wrapper.vm.selectedAnswer = 'A'
    await wrapper.vm.submitChoice()
    expect(ElMessage.success).toHaveBeenCalledWith('回答正确！')
  })

  it('shows error message when choice answer is wrong', async () => {
    mockPracticeStore.submitChoice.mockResolvedValue({ correct: false })
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[1]
    wrapper.vm.selectedAnswer = 'B'
    await wrapper.vm.submitChoice()
    expect(ElMessage.error).toHaveBeenCalledWith('回答错误，请再试一次')
  })

  it('does not submit when no answer is provided', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[1] // SINGLE_CHOICE
    wrapper.vm.selectedAnswer = ''
    await wrapper.vm.submitChoice()
    expect(mockPracticeStore.submitChoice).not.toHaveBeenCalled()
  })

  // ── 4. Practice completion marking ──

  it('marks question as completed successfully', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[0]
    await wrapper.vm.markAsCompleted()
    expect(mockPracticeStore.markCompleted).toHaveBeenCalledWith(1)
    expect(ElMessage.success).toHaveBeenCalledWith('标记完成成功')
  })

  it('shows error when marking completion fails', async () => {
    mockPracticeStore.markCompleted.mockRejectedValue(new Error('fail'))
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[0]
    await wrapper.vm.markAsCompleted()
    expect(ElMessage.error).toHaveBeenCalledWith('标记失败')
  })

  it('checks if question is completed via store', async () => {
    mockPracticeStore.isCompleted.mockReturnValue(true)
    const wrapper = await createWrapper()
    expect(wrapper.vm.isCompleted(1)).toBe(true)
    expect(mockPracticeStore.isCompleted).toHaveBeenCalledWith(1)
  })

  // ── 5. Wrong question collection ──

  it('adds question to wrong book successfully', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[0]
    await wrapper.vm.addToWrongBook()
    expect(wrongQuestionAPI.add).toHaveBeenCalledWith(1)
    expect(ElMessage.success).toHaveBeenCalledWith('已加入错题本')
  })

  it('shows error when adding to wrong book fails', async () => {
    wrongQuestionAPI.add.mockRejectedValue(new Error('fail'))
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[0]
    await wrapper.vm.addToWrongBook()
    expect(ElMessage.error).toHaveBeenCalledWith('加入错题本失败')
  })

  // ── 6. Draft auto-save ──

  it('computes canSubmitChoice as false when no answer is selected', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[1] // SINGLE_CHOICE
    wrapper.vm.selectedAnswer = ''
    expect(wrapper.vm.canSubmitChoice).toBe(false)
  })

  it('computes canSubmitChoice as true when single choice answer is selected', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[1] // SINGLE_CHOICE
    wrapper.vm.selectedAnswer = 'A'
    expect(wrapper.vm.canSubmitChoice).toBe(true)
  })

  it('computes canSubmitChoice as true when multiple choice answers are selected', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[2] // MULTIPLE_CHOICE
    wrapper.vm.multiSelectAnswers = ['A', 'B']
    expect(wrapper.vm.canSubmitChoice).toBe(true)
  })

  it('computes canSubmitChoice as true when fill blank answer is entered', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[4] // FILL_BLANK
    wrapper.vm.fillBlankAnswer = '42'
    expect(wrapper.vm.canSubmitChoice).toBe(true)
  })

  it('computes canSubmitChoice as false when fill blank answer is empty', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[4] // FILL_BLANK
    wrapper.vm.fillBlankAnswer = '   '
    expect(wrapper.vm.canSubmitChoice).toBe(false)
  })

  // ── Additional: Select question and reset state ──

  it('resets answer state when selecting a new question', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.selectedAnswer = 'A'
    wrapper.vm.multiSelectAnswers = ['B']
    wrapper.vm.fillBlankAnswer = 'old answer'
    wrapper.vm.runResult = { status: 'Accepted' }

    await wrapper.vm.selectQuestion(mockQuestions[1])

    expect(wrapper.vm.selectedAnswer).toBe('')
    expect(wrapper.vm.multiSelectAnswers).toEqual([])
    expect(wrapper.vm.fillBlankAnswer).toBe('')
    expect(wrapper.vm.runResult).toBeNull()
  })

  it('sets currentQuestion when selecting a question', async () => {
    const wrapper = await createWrapper()
    await wrapper.vm.selectQuestion(mockQuestions[0])
    expect(wrapper.vm.currentQuestion).toEqual(mockQuestions[0])
  })

  it('selects first question via selectFirstQuestion', async () => {
    const wrapper = await createWrapper()
    await wrapper.vm.selectFirstQuestion()
    expect(wrapper.vm.currentQuestion).toEqual(mockQuestions[0])
  })

  // ── Helper functions ──

  it('returns correct difficulty labels', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.getDifficultyLabel('EASY')).toBe('简单')
    expect(wrapper.vm.getDifficultyLabel('MEDIUM')).toBe('中等')
    expect(wrapper.vm.getDifficultyLabel('HARD')).toBe('困难')
  })

  it('returns correct difficulty types', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.getDifficultyType('EASY')).toBe('success')
    expect(wrapper.vm.getDifficultyType('MEDIUM')).toBe('warning')
    expect(wrapper.vm.getDifficultyType('HARD')).toBe('danger')
  })

  it('returns correct type labels', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.getTypeLabel('PROGRAMMING')).toBe('编程题')
    expect(wrapper.vm.getTypeLabel('SINGLE_CHOICE')).toBe('单选题')
    expect(wrapper.vm.getTypeLabel('MULTIPLE_CHOICE')).toBe('多选题')
    expect(wrapper.vm.getTypeLabel('TRUE_FALSE')).toBe('判断题')
    expect(wrapper.vm.getTypeLabel('FILL_BLANK')).toBe('填空题')
  })

  it('formats description with line breaks', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.formatDescription('line1\nline2')).toBe('line1<br>line2')
    expect(wrapper.vm.formatDescription(null)).toBe('')
    expect(wrapper.vm.formatDescription('')).toBe('')
  })

  it('returns correct result type for various statuses', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.getResultType('AC')).toBe('success')
    expect(wrapper.vm.getResultType('WA')).toBe('error')
    expect(wrapper.vm.getResultType('TLE')).toBe('warning')
    expect(wrapper.vm.getResultType('CE')).toBe('warning')
    expect(wrapper.vm.getResultType('RE')).toBe('error')
    expect(wrapper.vm.getResultType('正确')).toBe('success')
    expect(wrapper.vm.getResultType('错误')).toBe('error')
    expect(wrapper.vm.getResultType('超限')).toBe('warning')
    expect(wrapper.vm.getResultType('编译')).toBe('warning')
    expect(wrapper.vm.getResultType('运行')).toBe('error')
  })

  it('returns correct status tag type for various statuses', async () => {
    const wrapper = await createWrapper()
    expect(wrapper.vm.getStatusTagType('AC')).toBe('success')
    expect(wrapper.vm.getStatusTagType('WA')).toBe('danger')
    expect(wrapper.vm.getStatusTagType('TLE')).toBe('warning')
    expect(wrapper.vm.getStatusTagType('MLE')).toBe('warning')
    expect(wrapper.vm.getStatusTagType('CE')).toBe('warning')
    expect(wrapper.vm.getStatusTagType('RE')).toBe('danger')
    expect(wrapper.vm.getStatusTagType('正确')).toBe('success')
    expect(wrapper.vm.getStatusTagType('错误')).toBe('danger')
    expect(wrapper.vm.getStatusTagType('内存')).toBe('warning')
  })

  it('uses sample input for custom input', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[0]
    wrapper.vm.useSampleInput()
    expect(wrapper.vm.customInput).toBe('1 2')
  })

  it('computes displaySampleInput from currentQuestion', async () => {
    const wrapper = await createWrapper()
    wrapper.vm.currentQuestion = mockQuestions[0]
    expect(wrapper.vm.displaySampleInput).toBe('1 2')
    expect(wrapper.vm.displaySampleOutput).toBe('3')
  })

  it('computes displaySampleInput from testCases when sampleInput is absent', async () => {
    const wrapper = await createWrapper()
    const question = { ...mockQuestions[0], sampleInput: null, sampleOutput: null }
    wrapper.vm.currentQuestion = question
    wrapper.vm.testCases = [{ inputData: 'tc input', expectedOutput: 'tc output' }]
    expect(wrapper.vm.displaySampleInput).toBe('tc input')
    expect(wrapper.vm.displaySampleOutput).toBe('tc output')
  })

  it('returns empty string for displaySampleInput when no data available', async () => {
    const wrapper = await createWrapper()
    const question = { ...mockQuestions[0], sampleInput: null, sampleOutput: null }
    wrapper.vm.currentQuestion = question
    wrapper.vm.testCases = []
    expect(wrapper.vm.displaySampleInput).toBe('')
    expect(wrapper.vm.displaySampleOutput).toBe('')
  })
})
