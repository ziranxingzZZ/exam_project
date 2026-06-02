import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createTestingPinia } from '@pinia/testing'
import AnalyticsView from './AnalyticsView.vue'
import { useUserStore } from '../store/user'
import ElementPlus from 'element-plus'

// Mock the API
vi.mock('../api', () => ({
  analyticsAPI: {
    getOverview: vi.fn(),
    getExamScores: vi.fn(),
    getHomeworkScores: vi.fn(),
    getWeeklyActivity: vi.fn(),
    getDifficultyDistribution: vi.fn(),
    getKnowledgePoints: vi.fn(),
    getScoreTrend: vi.fn(),
    getStudentReport: vi.fn()
  },
  exportAPI: {}
}))

// Mock vue-echarts
vi.mock('vue-echarts', () => ({
  default: {
    name: 'VChart',
    template: '<div class="v-chart-mock"></div>'
  }
}))

// Mock echarts/core
vi.mock('echarts/core', () => ({
  use: vi.fn()
}))
vi.mock('echarts/renderers', () => ({ CanvasRenderer: {} }))
vi.mock('echarts/charts', () => ({
  LineChart: {}, BarChart: {}, PieChart: {}, RadarChart: {}
}))
vi.mock('echarts/components', () => ({
  TitleComponent: {}, TooltipComponent: {}, LegendComponent: {},
  GridComponent: {}, ToolboxComponent: {}, DataZoomComponent: {}
}))

// Mock vue-router
const mockPush = vi.fn()
vi.mock('vue-router', () => ({
  useRouter: () => ({
    push: mockPush
  })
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

describe('AnalyticsView', () => {
  let wrapper

  beforeEach(() => {
    vi.clearAllMocks()
    mockPush.mockClear()
  })

  const mountComponent = (piniaOptions = {}) => {
    return mount(AnalyticsView, {
      global: {
        plugins: [
          createTestingPinia({
            createSpy: vi.fn,
            ...piniaOptions
          }),
          ElementPlus
        ],
        stubs: {
          TrendCharts: true,
          Warning: true,
          InfoFilled: true,
          User: true,
          Refresh: true,
          Edit: true,
          Document: true,
          Timer: true,
          DocumentChecked: true,
          Download: true,
          CircleCheck: true,
          VChart: true
        }
      }
    })
  }

  it('renders page header with title', () => {
    wrapper = mountComponent()
    const html = wrapper.html()
    expect(html).toContain('学习分析')
  })

  it('shows login prompt when user is not logged in', async () => {
    wrapper = mountComponent({
      initialState: {
        user: {
          isLoggedIn: false,
          userRole: null
        }
      }
    })
    const store = useUserStore()
    store.isLoggedIn = false
    await wrapper.vm.$nextTick()
    const html = wrapper.html()
    expect(html).toContain('请先登录')
  })

  it('shows access denied when user is not a student', async () => {
    wrapper = mountComponent({
      initialState: {
        user: {
          isLoggedIn: true,
          userRole: 'TEACHER'
        }
      }
    })
    const store = useUserStore()
    store.isLoggedIn = true
    store.userRole = 'TEACHER'
    await wrapper.vm.$nextTick()
    const html = wrapper.html()
    expect(html).toContain('仅限学生访问')
  })

  it('loads all data on mount for student user', async () => {
    const { analyticsAPI } = await import('../api')
    analyticsAPI.getOverview.mockResolvedValue({ success: true, data: { totalSubmissions: 50, wrongCount: 10 } })
    analyticsAPI.getWeeklyActivity.mockResolvedValue({ success: true, data: [] })
    analyticsAPI.getDifficultyDistribution.mockResolvedValue({ success: true, data: {} })
    analyticsAPI.getKnowledgePoints.mockResolvedValue({ success: true, data: [] })
    analyticsAPI.getScoreTrend.mockResolvedValue({ success: true, data: [] })
    analyticsAPI.getExamScores.mockResolvedValue({ success: true, data: [] })
    analyticsAPI.getHomeworkScores.mockResolvedValue({ success: true, data: [] })

    wrapper = mountComponent({
      initialState: {
        user: {
          isLoggedIn: true,
          userRole: 'STUDENT'
        }
      }
    })
    const store = useUserStore()
    store.isLoggedIn = true
    store.userRole = 'STUDENT'

    await wrapper.vm.loadAllData()
    expect(analyticsAPI.getOverview).toHaveBeenCalled()
    expect(analyticsAPI.getExamScores).toHaveBeenCalled()
    expect(analyticsAPI.getHomeworkScores).toHaveBeenCalled()
  })

  it('displays overview stats after data loads', async () => {
    wrapper = mountComponent({
      initialState: {
        user: {
          isLoggedIn: true,
          userRole: 'STUDENT'
        }
      }
    })
    const store = useUserStore()
    store.isLoggedIn = true
    store.userRole = 'STUDENT'
    const vm = wrapper.vm
    vm.overview = { totalSubmissions: 100, wrongCount: 20, todaySubmissions: 5, completedCount: 80 }
    await wrapper.vm.$nextTick()
    const html = wrapper.html()
    expect(html).toContain('100')
    expect(html).toContain('总提交')
    expect(html).toContain('今日提交')
  })

  it('computes overall accuracy rate correctly', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    vm.overview = { totalSubmissions: 100, wrongCount: 20 }
    await wrapper.vm.$nextTick()
    expect(vm.overallAccuracyRate).toBe(80)
  })

  it('returns 0 accuracy rate when no submissions', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    vm.overview = { totalSubmissions: 0, wrongCount: 0 }
    await wrapper.vm.$nextTick()
    expect(vm.overallAccuracyRate).toBe(0)
  })

  it('computes progress color based on rate', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.getProgressColor(90)).toBe('var(--color-success)')
    expect(vm.getProgressColor(65)).toBe('var(--color-warning)')
    expect(vm.getProgressColor(40)).toBe('var(--color-danger)')
  })

  it('shows error message when loadAllData fails', async () => {
    const { analyticsAPI } = await import('../api')
    const { ElMessage } = await import('element-plus')
    analyticsAPI.getOverview.mockRejectedValue(new Error('服务器错误'))
    analyticsAPI.getWeeklyActivity.mockResolvedValue({ success: true, data: [] })
    analyticsAPI.getDifficultyDistribution.mockResolvedValue({ success: true, data: {} })
    analyticsAPI.getKnowledgePoints.mockResolvedValue({ success: true, data: [] })
    analyticsAPI.getScoreTrend.mockResolvedValue({ success: true, data: [] })
    analyticsAPI.getExamScores.mockResolvedValue({ success: true, data: [] })
    analyticsAPI.getHomeworkScores.mockResolvedValue({ success: true, data: [] })

    wrapper = mountComponent()
    await wrapper.vm.loadAllData()
    expect(ElMessage.error).toHaveBeenCalled()
  })

  it('exports report successfully', async () => {
    const { analyticsAPI } = await import('../api')
    const { ElMessage } = await import('element-plus')
    const mockBlob = new Blob(['test'], { type: 'text/plain' })
    const mockUrl = 'blob:test'
    vi.spyOn(window.URL, 'createObjectURL').mockReturnValue(mockUrl)
    vi.spyOn(window.URL, 'revokeObjectURL').mockImplementation(() => {})

    analyticsAPI.getStudentReport.mockResolvedValue({
      data: {
        realName: '张三',
        username: 'zhangsan',
        overallStats: {
          totalExams: 5, totalHomework: 10, averageScore: 85,
          highestScore: 100, passRate: 90, totalWrongQuestions: 15,
          masteredWrongQuestions: 10, accuracyRate: 80
        },
        scoreTrend: [],
        knowledgePoints: [],
        wrongQuestionDistribution: null,
        studySuggestions: ['多练习编程题']
      }
    })

    wrapper = mountComponent()
    await wrapper.vm.exportReport()
    expect(analyticsAPI.getStudentReport).toHaveBeenCalled()
    expect(ElMessage.success).toHaveBeenCalledWith('报告导出成功')
  })

  it('shows warning when no report data available', async () => {
    const { analyticsAPI } = await import('../api')
    const { ElMessage } = await import('element-plus')
    analyticsAPI.getStudentReport.mockResolvedValue({ data: null })

    wrapper = mountComponent()
    await wrapper.vm.exportReport()
    expect(ElMessage.warning).toHaveBeenCalledWith('暂无学习报告数据')
  })

  it('shows error on report export failure', async () => {
    const { analyticsAPI } = await import('../api')
    const { ElMessage } = await import('element-plus')
    analyticsAPI.getStudentReport.mockRejectedValue(new Error('导出失败'))

    wrapper = mountComponent()
    await wrapper.vm.exportReport()
    expect(ElMessage.error).toHaveBeenCalledWith('报告导出失败，请稍后重试')
  })
})
