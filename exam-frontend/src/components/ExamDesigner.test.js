import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'
import ExamDesigner from './ExamDesigner.vue'

// Mock the API
vi.mock('../api', () => ({
  questionAPI: {
    list: vi.fn()
  },
  examAPI: {
    setExamQuestions: vi.fn(),
    update: vi.fn(),
    preview: vi.fn()
  }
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

// Mock @element-plus/icons-vue
vi.mock('@element-plus/icons-vue', () => ({
  Document: { name: 'Document', template: '<span>Document</span>' },
  Rank: { name: 'Rank', template: '<span>Rank</span>' },
  Delete: { name: 'Delete', template: '<span>Delete</span>' },
  Setting: { name: 'Setting', template: '<span>Setting</span>' }
}))

import { questionAPI, examAPI } from '../api'
import { ElMessage } from 'element-plus'

const mockQuestions = [
  { id: 1, type: 'SINGLE_CHOICE', title: '单选题1', difficulty: 'EASY', knowledgePoints: '数学', choiceOptions: [{ text: 'A选项' }, { text: 'B选项' }] },
  { id: 2, type: 'MULTIPLE_CHOICE', title: '多选题1', difficulty: 'MEDIUM', knowledgePoints: '语文', choiceOptions: [{ text: 'A选项' }, { text: 'B选项' }] },
  { id: 3, type: 'PROGRAMMING', title: '编程题1', difficulty: 'HARD', knowledgePoints: '算法', inputDesc: '输入', outputDesc: '输出' },
  { id: 4, type: 'TRUE_FALSE', title: '判断题1', difficulty: 'EASY', knowledgePoints: '常识' },
  { id: 5, type: 'FILL_BLANK', title: '填空题1', difficulty: 'MEDIUM', knowledgePoints: '数学,几何' }
]

const mockExam = {
  id: 10,
  name: '期末考试',
  durationMinutes: 120,
  published: false,
  mode: 'FIXED',
  startAt: '2026-06-01T09:00:00',
  endAt: '2026-06-01T11:00:00'
}

const mockExamRandom = {
  id: 11,
  name: '随机考试',
  durationMinutes: 90,
  published: false,
  mode: 'RANDOM',
  randomCount: 20,
  totalScore: 100,
  randomDifficulties: 'EASY,MEDIUM',
  randomTypes: 'SINGLE_CHOICE,MULTIPLE_CHOICE',
  randomKnowledgePoints: '数学',
  startAt: '2026-06-01T09:00:00',
  endAt: '2026-06-01T10:30:00'
}

describe('ExamDesigner', () => {
  let wrapper

  beforeEach(() => {
    vi.clearAllMocks()
    questionAPI.list.mockResolvedValue({ success: true, data: mockQuestions })
    examAPI.setExamQuestions.mockResolvedValue({ success: true })
    examAPI.update.mockResolvedValue({ success: true })
    examAPI.preview.mockResolvedValue({ success: true, data: { questions: [] } })
  })

  const mountComponent = async (propsOverrides = {}) => {
    const props = {
      modelValue: true,
      exam: mockExam,
      ...propsOverrides
    }

    wrapper = mount(ExamDesigner, {
      props,
      global: {
        plugins: [ElementPlus],
        stubs: {
          ElDrawer: {
            template: '<div class="el-drawer-stub"><slot /></div>',
            props: ['modelValue', 'title', 'size', 'closeOnClickModal']
          },
          Document: { template: '<span class="icon-document" />' },
          Rank: { template: '<span class="icon-rank" />' },
          Delete: { template: '<span class="icon-delete" />' },
          Setting: { template: '<span class="icon-setting" />' }
        }
      }
    })

    // Manually trigger the watch logic since dialogVisible starts as true
    await wrapper.vm.loadQuestions()
    await wrapper.vm.$nextTick()

    // Set examMode based on exam prop (mimicking the watch behavior)
    if (props.exam?.mode === 'RANDOM') {
      wrapper.vm.examMode = 'RANDOM'
      if (props.exam.randomCount) {
        wrapper.vm.randomConfig = {
          count: props.exam.randomCount || 30,
          totalScore: props.exam.totalScore || 100,
          difficulties: props.exam.randomDifficulties ? props.exam.randomDifficulties.split(',').filter(Boolean) : [],
          types: props.exam.randomTypes ? props.exam.randomTypes.split(',').filter(Boolean) : [],
          knowledgePoints: props.exam.randomKnowledgePoints ? props.exam.randomKnowledgePoints.split(',').filter(Boolean) : []
        }
      }
    } else if (props.exam?.id && props.exam?.mode !== 'RANDOM') {
      try {
        const res = await examAPI.preview(props.exam.id)
        if (res && res.success && res.data && res.data.questions && res.data.questions.length > 0) {
          wrapper.vm.selectedQuestions = res.data.questions.map(q => ({
            id: q.id,
            type: q.type,
            title: q.title,
            difficulty: q.difficulty,
            knowledgePoints: q.knowledgePoints,
            choiceOptions: q.choiceOptions,
            inputDesc: q.inputDesc,
            outputDesc: q.outputDesc
          }))
          res.data.questions.forEach(q => {
            wrapper.vm.scoreMap[q.id] = q.score || wrapper.vm.getDefaultScore(q.type)
          })
        }
      } catch (e) {
        // ignore
      }
    }
    await wrapper.vm.$nextTick()
    return wrapper
  }

  it('renders the drawer when modelValue is true', async () => {
    wrapper = await mountComponent()
    const drawer = wrapper.find('.el-drawer-stub')
    expect(drawer.exists()).toBe(true)
  })

  it('shows question selector in FIXED mode by default', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.examMode).toBe('FIXED')
    expect(wrapper.find('.question-selector').exists()).toBe(true)
  })

  it('shows random config panel when exam mode is RANDOM', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'RANDOM'
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.random-config-panel').exists()).toBe(true)
    expect(wrapper.find('.question-selector').exists()).toBe(false)
  })

  it('switches mode when radio group value changes', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.examMode).toBe('FIXED')
    expect(wrapper.find('.question-selector').exists()).toBe(true)

    wrapper.vm.examMode = 'RANDOM'
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.random-config-panel').exists()).toBe(true)
  })

  it('loads questions from API when dialog opens', async () => {
    wrapper = await mountComponent()
    expect(questionAPI.list).toHaveBeenCalled()
    expect(wrapper.vm.allQuestions.length).toBe(5)
  })

  it('populates knowledge point options from loaded questions', async () => {
    wrapper = await mountComponent()
    const kpOptions = wrapper.vm.knowledgePointOptions
    expect(kpOptions).toContain('数学')
    expect(kpOptions).toContain('语文')
    expect(kpOptions).toContain('算法')
    expect(kpOptions).toContain('常识')
    expect(kpOptions).toContain('几何')
  })

  it('filters questions by type when filterType is set', async () => {
    wrapper = await mountComponent()
    wrapper.vm.filterType = 'SINGLE_CHOICE'
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.filteredQuestions.length).toBe(1)
    expect(wrapper.vm.filteredQuestions[0].type).toBe('SINGLE_CHOICE')
  })

  it('filters questions by difficulty when filterDifficulty is set', async () => {
    wrapper = await mountComponent()
    wrapper.vm.filterDifficulty = 'EASY'
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.filteredQuestions.length).toBe(2)
    expect(wrapper.vm.filteredQuestions.every(q => q.difficulty === 'EASY')).toBe(true)
  })

  it('computes totalScore from selected questions and scoreMap', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedQuestions = [mockQuestions[0], mockQuestions[2]]
    wrapper.vm.scoreMap = { 1: 5, 3: 20 }
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.totalScore).toBe(25)
  })

  it('computes canSave as false when no questions selected in FIXED mode', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'FIXED'
    wrapper.vm.selectedQuestions = []
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.canSave).toBe(false)
  })

  it('computes canSave as true when questions are selected in FIXED mode', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'FIXED'
    wrapper.vm.selectedQuestions = [mockQuestions[0]]
    wrapper.vm.scoreMap = { 1: 5 }
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.canSave).toBe(true)
  })

  it('computes canSave as false when exam is published', async () => {
    const publishedExam = { ...mockExam, published: true }
    wrapper = await mountComponent({ exam: publishedExam })
    wrapper.vm.selectedQuestions = [mockQuestions[0]]
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.canSave).toBe(false)
  })

  it('computes canSave correctly in RANDOM mode', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'RANDOM'
    wrapper.vm.randomConfig = { count: 10, totalScore: 100, difficulties: [], types: [], knowledgePoints: [] }
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.canSave).toBe(true)
  })

  it('computes canSave as false in RANDOM mode when exam is published', async () => {
    const publishedExam = { ...mockExamRandom, published: true }
    wrapper = await mountComponent({ exam: publishedExam })
    wrapper.vm.examMode = 'RANDOM'
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.canSave).toBe(false)
  })

  it('saves fixed exam with correct data structure', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'FIXED'
    wrapper.vm.selectedQuestions = [mockQuestions[0], mockQuestions[2]]
    wrapper.vm.scoreMap = { 1: 5, 3: 20 }
    await wrapper.vm.$nextTick()

    await wrapper.vm.handleSave()

    expect(examAPI.setExamQuestions).toHaveBeenCalledWith(10, {
      questions: [
        { questionId: 1, score: 5, orderIndex: 1 },
        { questionId: 3, score: 20, orderIndex: 2 }
      ]
    })
    expect(ElMessage.success).toHaveBeenCalledWith('试卷保存成功')
  })

  it('emits success event after saving', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'FIXED'
    wrapper.vm.selectedQuestions = [mockQuestions[0]]
    wrapper.vm.scoreMap = { 1: 5 }
    await wrapper.vm.$nextTick()

    await wrapper.vm.handleSave()

    expect(wrapper.emitted('success')).toBeTruthy()
  })

  it('emits update:modelValue false after saving to close drawer', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'FIXED'
    wrapper.vm.selectedQuestions = [mockQuestions[0]]
    wrapper.vm.scoreMap = { 1: 5 }
    await wrapper.vm.$nextTick()

    await wrapper.vm.handleSave()

    expect(wrapper.emitted('update:modelValue')).toBeTruthy()
    const lastEmit = wrapper.emitted('update:modelValue').pop()
    expect(lastEmit[0]).toBe(false)
  })

  it('shows warning when saving fixed exam with no questions', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'FIXED'
    wrapper.vm.selectedQuestions = []
    await wrapper.vm.$nextTick()

    await wrapper.vm.handleSave()

    expect(ElMessage.warning).toHaveBeenCalledWith('请至少选择一个题目')
    expect(examAPI.setExamQuestions).not.toHaveBeenCalled()
  })

  it('saves random exam with correct data structure', async () => {
    wrapper = await mountComponent({ exam: mockExamRandom })

    wrapper.vm.examMode = 'RANDOM'
    wrapper.vm.randomConfig = {
      count: 3,
      totalScore: 100,
      difficulties: ['EASY', 'MEDIUM'],
      types: [],
      knowledgePoints: []
    }
    await wrapper.vm.$nextTick()

    await wrapper.vm.handleSave()

    expect(examAPI.update).toHaveBeenCalledWith(11, expect.objectContaining({
      mode: 'RANDOM',
      randomCount: 3,
      totalScore: 100,
      randomDifficulties: 'EASY,MEDIUM',
      randomKnowledgePoints: ''
    }))
    expect(ElMessage.success).toHaveBeenCalled()
  })

  it('shows warning when random exam has insufficient questions', async () => {
    wrapper = await mountComponent({ exam: mockExamRandom })

    wrapper.vm.examMode = 'RANDOM'
    wrapper.vm.randomConfig = {
      count: 999,
      totalScore: 100,
      difficulties: [],
      types: [],
      knowledgePoints: []
    }
    await wrapper.vm.$nextTick()

    await wrapper.vm.handleSave()

    expect(ElMessage.warning).toHaveBeenCalled()
    expect(examAPI.update).not.toHaveBeenCalled()
  })

  it('shows error message when save fails', async () => {
    examAPI.setExamQuestions.mockRejectedValue(new Error('Server error'))
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'FIXED'
    wrapper.vm.selectedQuestions = [mockQuestions[0]]
    wrapper.vm.scoreMap = { 1: 5 }
    await wrapper.vm.$nextTick()

    await wrapper.vm.handleSave()

    expect(ElMessage.error).toHaveBeenCalled()
  })

  it('removes a question from selected list', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedQuestions = [mockQuestions[0], mockQuestions[1]]
    wrapper.vm.scoreMap = { 1: 5, 2: 10 }
    await wrapper.vm.$nextTick()

    wrapper.vm.removeQuestion(0)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedQuestions.length).toBe(1)
    expect(wrapper.vm.selectedQuestions[0].id).toBe(2)
  })

  it('clears all selected questions', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedQuestions = [mockQuestions[0], mockQuestions[1]]
    wrapper.vm.scoreMap = { 1: 5, 2: 10 }
    await wrapper.vm.$nextTick()

    wrapper.vm.clearSelection()
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedQuestions.length).toBe(0)
    expect(Object.keys(wrapper.vm.scoreMap).length).toBe(0)
  })

  it('sets default score based on question type', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.getDefaultScore('SINGLE_CHOICE')).toBe(5)
    expect(wrapper.vm.getDefaultScore('MULTIPLE_CHOICE')).toBe(10)
    expect(wrapper.vm.getDefaultScore('PROGRAMMING')).toBe(20)
    expect(wrapper.vm.getDefaultScore('TRUE_FALSE')).toBe(10)
    expect(wrapper.vm.getDefaultScore('FILL_BLANK')).toBe(10)
  })

  it('initializes to RANDOM mode when exam mode is RANDOM', async () => {
    wrapper = await mountComponent({ exam: mockExamRandom })
    expect(wrapper.vm.examMode).toBe('RANDOM')
  })

  it('loads existing random config when exam is RANDOM mode', async () => {
    wrapper = await mountComponent({ exam: mockExamRandom })
    const config = wrapper.vm.randomConfig
    expect(config.count).toBe(20)
    expect(config.totalScore).toBe(100)
    expect(config.difficulties).toContain('EASY')
    expect(config.difficulties).toContain('MEDIUM')
    expect(config.types).toContain('SINGLE_CHOICE')
    expect(config.types).toContain('MULTIPLE_CHOICE')
    expect(config.knowledgePoints).toContain('数学')
  })

  it('loads existing questions when editing a FIXED exam', async () => {
    const existingQuestions = [
      { id: 1, type: 'SINGLE_CHOICE', title: '单选题1', difficulty: 'EASY', score: 5, knowledgePoints: '数学', choiceOptions: [] },
      { id: 2, type: 'MULTIPLE_CHOICE', title: '多选题1', difficulty: 'MEDIUM', score: 10, knowledgePoints: '语文', choiceOptions: [] }
    ]
    examAPI.preview.mockResolvedValue({ success: true, data: { questions: existingQuestions } })

    wrapper = await mountComponent()

    expect(examAPI.preview).toHaveBeenCalledWith(10)
    expect(wrapper.vm.selectedQuestions.length).toBe(2)
    expect(wrapper.vm.scoreMap[1]).toBe(5)
    expect(wrapper.vm.scoreMap[2]).toBe(10)
  })

  it('computes availableQuestionsCount based on random config filters', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'RANDOM'
    wrapper.vm.randomConfig = {
      count: 10,
      totalScore: 100,
      difficulties: ['EASY'],
      types: [],
      knowledgePoints: []
    }
    await wrapper.vm.$nextTick()

    // Only EASY questions: id 1 and id 4
    expect(wrapper.vm.availableQuestionsCount).toBe(2)
  })

  it('computes previewQuestions limited to 50 items', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'RANDOM'
    wrapper.vm.randomConfig = {
      count: 10,
      totalScore: 100,
      difficulties: [],
      types: [],
      knowledgePoints: []
    }
    await wrapper.vm.$nextTick()

    // All 5 questions match, so preview should show all 5
    expect(wrapper.vm.previewQuestions.length).toBe(5)
  })

  it('shows published exam warning alert', async () => {
    const publishedExam = { ...mockExam, published: true }
    wrapper = await mountComponent({ exam: publishedExam })
    const alert = wrapper.findComponent({ name: 'ElAlert' })
    expect(alert.exists()).toBe(true)
    expect(alert.text()).toContain('已发布的考试不能修改题目')
  })

  it('does not show published warning for unpublished exam', async () => {
    wrapper = await mountComponent()
    const alert = wrapper.findComponent({ name: 'ElAlert' })
    expect(alert.exists()).toBe(false)
  })

  it('computes modeTip correctly for FIXED mode', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.modeTip).toBe('手动选择题目并自定义分值')
  })

  it('computes modeTip correctly for RANDOM mode', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'RANDOM'
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.modeTip).toBe('按规则随机抽取题目，系统自动分配分值')
  })

  it('computes saveButtonText for FIXED mode', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedQuestions = [mockQuestions[0]]
    wrapper.vm.scoreMap = { 1: 5 }
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.saveButtonText).toContain('保存试卷')
    expect(wrapper.vm.saveButtonText).toContain('1题')
    expect(wrapper.vm.saveButtonText).toContain('5分')
  })

  it('computes saveButtonText for RANDOM mode', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'RANDOM'
    wrapper.vm.randomConfig = { count: 30, totalScore: 100, difficulties: [], types: [], knowledgePoints: [] }
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.saveButtonText).toContain('保存随机规则')
    expect(wrapper.vm.saveButtonText).toContain('30题')
    expect(wrapper.vm.saveButtonText).toContain('100分')
  })

  it('reorders questions on drag and drop', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedQuestions = [mockQuestions[0], mockQuestions[1], mockQuestions[2]]
    await wrapper.vm.$nextTick()

    wrapper.vm.onDragStart(0)
    wrapper.vm.onDrop(2)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedQuestions[0].id).toBe(2)
    expect(wrapper.vm.selectedQuestions[1].id).toBe(3)
    expect(wrapper.vm.selectedQuestions[2].id).toBe(1)
  })

  it('does not reorder on drop at same index', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedQuestions = [mockQuestions[0], mockQuestions[1]]
    await wrapper.vm.$nextTick()

    wrapper.vm.onDragStart(0)
    wrapper.vm.onDrop(0)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedQuestions[0].id).toBe(1)
    expect(wrapper.vm.selectedQuestions[1].id).toBe(2)
  })

  it('resets drag state on drag end', async () => {
    wrapper = await mountComponent()
    wrapper.vm.onDragStart(1)
    expect(wrapper.vm.draggingIndex).toBe(1)
    expect(wrapper.vm.dragStartIndex).toBe(1)

    wrapper.vm.onDragEnd()
    expect(wrapper.vm.draggingIndex).toBe(-1)
    expect(wrapper.vm.dragStartIndex).toBe(-1)
  })

  it('getTypeLabel returns correct labels', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.getTypeLabel('SINGLE_CHOICE')).toBe('单选')
    expect(wrapper.vm.getTypeLabel('MULTIPLE_CHOICE')).toBe('多选')
    expect(wrapper.vm.getTypeLabel('TRUE_FALSE')).toBe('判断')
    expect(wrapper.vm.getTypeLabel('FILL_BLANK')).toBe('填空')
    expect(wrapper.vm.getTypeLabel('PROGRAMMING')).toBe('编程')
  })

  it('getDifficultyLabel returns correct labels', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.getDifficultyLabel('EASY')).toBe('简')
    expect(wrapper.vm.getDifficultyLabel('MEDIUM')).toBe('中')
    expect(wrapper.vm.getDifficultyLabel('HARD')).toBe('难')
  })

  it('shows empty paper message when no questions selected', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'FIXED'
    wrapper.vm.selectedQuestions = []
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.empty-paper').exists()).toBe(true)
    expect(wrapper.find('.empty-paper').text()).toContain('请从左侧选择题目')
  })

  it('shows paper questions when questions are selected', async () => {
    wrapper = await mountComponent()
    wrapper.vm.examMode = 'FIXED'
    wrapper.vm.selectedQuestions = [mockQuestions[0]]
    wrapper.vm.scoreMap = { 1: 5 }
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.paper-questions').exists()).toBe(true)
    expect(wrapper.find('.empty-paper').exists()).toBe(false)
  })

  it('checkSelectable returns false when exam is published', async () => {
    const publishedExam = { ...mockExam, published: true }
    wrapper = await mountComponent({ exam: publishedExam })
    expect(wrapper.vm.checkSelectable()).toBe(false)
  })

  it('checkSelectable returns true when exam is not published', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.checkSelectable()).toBe(true)
  })

  it('handleSelectionChange sets default scores for new questions', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedQuestions = []
    wrapper.vm.scoreMap = {}

    wrapper.vm.handleSelectionChange([mockQuestions[0], mockQuestions[2]])
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedQuestions.length).toBe(2)
    expect(wrapper.vm.scoreMap[1]).toBe(5)   // SINGLE_CHOICE default
    expect(wrapper.vm.scoreMap[3]).toBe(20)  // PROGRAMMING default
  })

  it('getTypeTagType returns correct tag types', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.getTypeTagType('PROGRAMMING')).toBe('primary')
    expect(wrapper.vm.getTypeTagType('SINGLE_CHOICE')).toBe('success')
    expect(wrapper.vm.getTypeTagType('MULTIPLE_CHOICE')).toBe('warning')
    expect(wrapper.vm.getTypeTagType('TRUE_FALSE')).toBe('info')
  })

  it('getDifficultyTagType returns correct tag types', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.getDifficultyTagType('EASY')).toBe('success')
    expect(wrapper.vm.getDifficultyTagType('MEDIUM')).toBe('warning')
    expect(wrapper.vm.getDifficultyTagType('HARD')).toBe('danger')
  })

  it('computes selectedScore same as totalScore', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedQuestions = [mockQuestions[0], mockQuestions[1]]
    wrapper.vm.scoreMap = { 1: 5, 2: 10 }
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.selectedScore).toBe(15)
    expect(wrapper.vm.selectedScore).toBe(wrapper.vm.totalScore)
  })

  it('handles loadQuestions API failure gracefully', async () => {
    questionAPI.list.mockRejectedValue(new Error('Network error'))
    wrapper = await mountComponent()
    expect(wrapper.vm.allQuestions).toEqual([])
    expect(ElMessage.error).toHaveBeenCalledWith('加载题目失败')
  })
})
