import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createTestingPinia } from '@pinia/testing'
import CodeSimilarityView from './CodeSimilarityView.vue'
import ElementPlus from 'element-plus'

// Use vi.hoisted to create mock references that can be used in vi.mock factory
const { mockSimilarityAPI, mockExamAPI, mockHomeworkAPI } = vi.hoisted(() => {
  const fn = vi.fn
  return {
    mockSimilarityAPI: {
      checkSimilarity: fn(),
      checkHomeworkSimilarity: fn(),
      checkOpenSourceSimilarity: fn(),
      checkHomeworkOpenSourceSimilarity: fn()
    },
    mockExamAPI: {
      list: fn().mockResolvedValue({ data: [] }),
      get: fn().mockResolvedValue({ questions: [] })
    },
    mockHomeworkAPI: {
      list: fn().mockResolvedValue({ data: [] }),
      getQuestions: fn().mockResolvedValue({ data: [] })
    }
  }
})

vi.mock('../api', () => ({
  similarityAPI: mockSimilarityAPI,
  examAPI: mockExamAPI,
  homeworkAPI: mockHomeworkAPI
}))

// Mock ElMessage
vi.mock('element-plus', async () => {
  const actual = await vi.importActual('element-plus')
  return {
    ...actual,
    ElMessage: {
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn()
    }
  }
})

describe('CodeSimilarityView', () => {
  let wrapper

  // Component is heavy with onMounted async calls, needs longer timeout
  const T = 30000

  beforeEach(() => {
    mockSimilarityAPI.checkSimilarity.mockClear()
    mockSimilarityAPI.checkHomeworkSimilarity.mockClear()
    mockSimilarityAPI.checkOpenSourceSimilarity.mockClear()
    mockSimilarityAPI.checkHomeworkOpenSourceSimilarity.mockClear()
    mockExamAPI.list.mockClear()
    mockExamAPI.get.mockClear()
    mockHomeworkAPI.list.mockClear()
    mockHomeworkAPI.getQuestions.mockClear()
  })

  const mountComponent = async (piniaOptions = {}) => {
    const w = mount(CodeSimilarityView, {
      global: {
        plugins: [
          createTestingPinia({
            createSpy: vi.fn,
            ...piniaOptions
          }),
          ElementPlus
        ],
        stubs: {
          Search: true
        }
      }
    })
    await flushPromises()
    return w
  }

  it('renders page title and subtitle', async () => {
    wrapper = await mountComponent()
    const html = wrapper.html()
    expect(html).toContain('代码相似度检测')
    expect(html).toContain('检测学生代码提交之间的相似度')
  }, T)

  it('renders three tabs: exam, homework, opensource', async () => {
    wrapper = await mountComponent()
    const html = wrapper.html()
    expect(html).toContain('考试相似度')
    expect(html).toContain('作业相似度')
    expect(html).toContain('开源对比')
  }, T)

  it('loads exams and homeworks on mount', async () => {
    mockExamAPI.list.mockResolvedValue({ data: [{ id: 1, name: '期末考试', questions: [] }] })
    mockHomeworkAPI.list.mockResolvedValue({ data: [{ id: 1, title: '作业1' }] })

    wrapper = await mountComponent()
    expect(mockExamAPI.list).toHaveBeenCalled()
    expect(mockHomeworkAPI.list).toHaveBeenCalled()
    expect(wrapper.vm.exams.length).toBe(1)
    expect(wrapper.vm.homeworks.length).toBe(1)
  }, T)

  it('shows error when loading exams fails', async () => {
    const { ElMessage } = await import('element-plus')
    mockExamAPI.list.mockRejectedValue(new Error('网络错误'))

    wrapper = await mountComponent()
    await wrapper.vm.loadExams()
    expect(ElMessage.error).toHaveBeenCalledWith('获取考试列表失败')
  }, T)

  it('shows error when loading homeworks fails', async () => {
    const { ElMessage } = await import('element-plus')
    mockHomeworkAPI.list.mockRejectedValue(new Error('网络错误'))

    wrapper = await mountComponent()
    await wrapper.vm.loadHomeworks()
    expect(ElMessage.error).toHaveBeenCalledWith('获取作业列表失败')
  }, T)

  it('runs exam similarity check successfully', async () => {
    const { ElMessage } = await import('element-plus')
    mockSimilarityAPI.checkSimilarity.mockResolvedValue({
      success: true,
      data: [
        { student1Name: '张三', student2Name: '李四', similarityScore: 0.85, algorithm: 'jaccard', questionId: 1 }
      ]
    })

    wrapper = await mountComponent()
    wrapper.vm.examFilter.examId = 1
    await wrapper.vm.runExamCheck()
    expect(mockSimilarityAPI.checkSimilarity).toHaveBeenCalledWith({
      examId: 1,
      questionId: null,
      threshold: 0.7,
      algorithm: 'jaccard'
    })
    expect(wrapper.vm.examResults.length).toBe(1)
    expect(ElMessage.warning).toHaveBeenCalled()
  }, T)

  it('shows success when no similar code found in exam check', async () => {
    const { ElMessage } = await import('element-plus')
    mockSimilarityAPI.checkSimilarity.mockResolvedValue({ success: true, data: [] })

    wrapper = await mountComponent()
    wrapper.vm.examFilter.examId = 1
    await wrapper.vm.runExamCheck()
    expect(ElMessage.success).toHaveBeenCalledWith('未发现相似度超过阈值的代码')
  }, T)

  it('shows warning when examId is not selected for exam check', async () => {
    const { ElMessage } = await import('element-plus')
    wrapper = await mountComponent()
    wrapper.vm.examFilter.examId = null
    await wrapper.vm.runExamCheck()
    expect(ElMessage.warning).toHaveBeenCalledWith('请选择考试')
  }, T)

  it('runs homework similarity check successfully', async () => {
    mockSimilarityAPI.checkHomeworkSimilarity.mockResolvedValue({
      success: true,
      data: [
        { student1Name: '王五', student2Name: '赵六', similarityScore: 0.92, algorithm: 'levenshtein', questionId: 2 }
      ]
    })

    wrapper = await mountComponent()
    wrapper.vm.hwFilter.homeworkId = 1
    await wrapper.vm.runHomeworkCheck()
    expect(mockSimilarityAPI.checkHomeworkSimilarity).toHaveBeenCalled()
    expect(wrapper.vm.hwResults.length).toBe(1)
  }, T)

  it('shows error when exam similarity check fails', async () => {
    const { ElMessage } = await import('element-plus')
    mockSimilarityAPI.checkSimilarity.mockRejectedValue(new Error('检测失败'))

    wrapper = await mountComponent()
    wrapper.vm.examFilter.examId = 1
    await wrapper.vm.runExamCheck()
    expect(ElMessage.error).toHaveBeenCalledWith('相似度检测失败')
  }, T)

  it('computes progress color based on similarity score', async () => {
    wrapper = await mountComponent()
    const vm = wrapper.vm
    expect(vm.getProgressColor(0.95)).toBe('var(--color-danger)')
    expect(vm.getProgressColor(0.85)).toBe('var(--color-warning)')
    expect(vm.getProgressColor(0.75)).toBe('var(--color-primary)')
    expect(vm.getProgressColor(0.5)).toBe('var(--color-success)')
  }, T)

  it('opens detail dialog when viewDetail is called', async () => {
    wrapper = await mountComponent()
    const result = {
      examId: 1,
      student1Id: 101,
      student1Name: '张三',
      student2Id: 102,
      student2Name: '李四',
      similarityScore: 0.85
    }
    await wrapper.vm.viewDetail(result, 'exam')
    expect(wrapper.vm.detailDialogVisible).toBe(true)
    expect(wrapper.vm.selectedResult).toEqual(result)
  }, T)

  it('loads exam questions on exam change', async () => {
    wrapper = await mountComponent()
    wrapper.vm.exams = [
      { id: 1, name: '期末考试', questions: [{ questionId: 1 }, { questionId: 2 }] }
    ]
    await wrapper.vm.onExamChange(1)
    expect(wrapper.vm.examQuestions.length).toBe(2)
    expect(wrapper.vm.examFilter.questionId).toBeNull()
  }, T)

  it('clears questions when exam is deselected', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examQuestions = [{ questionId: 1 }]
    await wrapper.vm.onExamChange(null)
    expect(wrapper.vm.examQuestions).toEqual([])
  }, T)

  it('runs open source exam check successfully', async () => {
    mockSimilarityAPI.checkOpenSourceSimilarity.mockResolvedValue({
      success: true,
      data: [{ maxSimilarity: 0.7, matchedSource: 'GitHub', questionId: 1 }]
    })

    wrapper = await mountComponent()
    wrapper.vm.osExamFilter.examId = 1
    await wrapper.vm.runOsExamCheck()
    expect(mockSimilarityAPI.checkOpenSourceSimilarity).toHaveBeenCalled()
    expect(wrapper.vm.osExamResults.length).toBe(1)
  }, T)

  it('shows error when open source check fails', async () => {
    const { ElMessage } = await import('element-plus')
    mockSimilarityAPI.checkOpenSourceSimilarity.mockRejectedValue(new Error('检测失败'))

    wrapper = await mountComponent()
    wrapper.vm.osExamFilter.examId = 1
    await wrapper.vm.runOsExamCheck()
    expect(ElMessage.error).toHaveBeenCalledWith('开源对比检测失败')
  }, T)
})
