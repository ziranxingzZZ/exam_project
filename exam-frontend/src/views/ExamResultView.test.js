import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createTestingPinia } from '@pinia/testing'
import ExamResultView from './ExamResultView.vue'
import ElementPlus from 'element-plus'

// Mock the API
vi.mock('../api', () => ({
  examTakingAPI: {
    getResult: vi.fn(),
    getIncidents: vi.fn()
  }
}))

// Mock vue-router
const mockPush = vi.fn()
const mockRoute = { value: { params: { examId: '1' } } }
vi.mock('vue-router', () => ({
  useRoute: () => mockRoute.value,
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

describe('ExamResultView', () => {
  let wrapper

  beforeEach(() => {
    vi.clearAllMocks()
    mockPush.mockClear()
    mockRoute.value = { params: { examId: '1' } }
  })

  const mountComponent = (piniaOptions = {}) => {
    return mount(ExamResultView, {
      global: {
        plugins: [
          createTestingPinia({
            createSpy: vi.fn,
            ...piniaOptions
          }),
          ElementPlus
        ],
        stubs: {
          DocumentChecked: true,
          ArrowLeft: true,
          Clock: true,
          ArrowRight: true,
          Loading: true
        }
      }
    })
  }

  it('renders page header with title', () => {
    wrapper = mountComponent()
    const html = wrapper.html()
    expect(html).toContain('成绩详情')
  })

  it('shows loading skeleton when loading', async () => {
    const { examTakingAPI } = await import('../api')
    examTakingAPI.getResult.mockImplementation(() => new Promise(() => {}))
    wrapper = mountComponent()
    wrapper.vm.loading = true
    await wrapper.vm.$nextTick()
    expect(wrapper.findComponent({ name: 'ElSkeleton' }).exists()).toBe(true)
  })

  it('displays score overview when result data is loaded', async () => {
    const { examTakingAPI } = await import('../api')
    examTakingAPI.getResult.mockResolvedValue({
      success: true,
      data: {
        totalScore: 85,
        createdAt: '2025-01-01T10:00:00',
        detail: [
          { earnedScore: 20, fullScore: 20, status: 'AC' },
          { earnedScore: 15, fullScore: 20, status: 'WA' },
          { earnedScore: 0, fullScore: 20, status: 'NOT_SUBMITTED' }
        ]
      }
    })
    examTakingAPI.getIncidents.mockResolvedValue({ success: true, data: [] })
    wrapper = mountComponent()
    await wrapper.vm.loadResult()
    await wrapper.vm.$nextTick()

    const html = wrapper.html()
    expect(html).toContain('85')
    expect(html).toContain('答题详情')
  })

  it('displays correct score level for excellent score', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.getScoreLevel(95, 100)).toBe('优秀')
    expect(vm.getScoreTagType(95, 100)).toBe('success')
    expect(vm.getScoreClass(95, 100)).toBe('excellent')
  })

  it('displays correct score level for failing score', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.getScoreLevel(50, 100)).toBe('不及格')
    expect(vm.getScoreTagType(50, 100)).toBe('danger')
    expect(vm.getScoreClass(50, 100)).toBe('fail')
  })

  it('displays correct score level for good and pass scores', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.getScoreLevel(85, 100)).toBe('良好')
    expect(vm.getScoreLevel(65, 100)).toBe('及格')
  })

  it('maps question status to correct types and labels', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.getStatusType('AC')).toBe('success')
    expect(vm.getStatusLabel('AC')).toBe('正确')
    expect(vm.getStatusType('WA')).toBe('danger')
    expect(vm.getStatusLabel('WA')).toBe('错误')
    expect(vm.getStatusLabel('TLE')).toBe('超时')
    expect(vm.getStatusLabel('CE')).toBe('编译错误')
    expect(vm.getStatusType('UNKNOWN')).toBe('info')
  })

  it('navigates back when goBack is called', async () => {
    wrapper = mountComponent()
    await wrapper.vm.goBack()
    expect(mockPush).toHaveBeenCalledWith('/student')
  })

  it('shows error when examId is missing', async () => {
    mockRoute.value = { params: {} }
    const { ElMessage } = await import('element-plus')
    wrapper = mountComponent()
    await wrapper.vm.loadResult()
    expect(ElMessage.error).toHaveBeenCalledWith('考试ID不存在')
    expect(mockPush).toHaveBeenCalledWith('/student')
  })

  it('shows error message on API failure', async () => {
    const { examTakingAPI } = await import('../api')
    const { ElMessage } = await import('element-plus')
    examTakingAPI.getResult.mockRejectedValue(new Error('网络错误'))
    examTakingAPI.getIncidents.mockResolvedValue({ success: true, data: [] })
    wrapper = mountComponent()
    await wrapper.vm.loadResult()
    expect(ElMessage.error).toHaveBeenCalled()
  })

  it('shows error state with reload button when result fails to load', async () => {
    const { examTakingAPI } = await import('../api')
    examTakingAPI.getResult.mockResolvedValue({ success: false, message: '获取成绩失败' })
    examTakingAPI.getIncidents.mockResolvedValue({ success: true, data: [] })
    wrapper = mountComponent()
    await wrapper.vm.loadResult()
    await wrapper.vm.$nextTick()
    const html = wrapper.html()
    expect(html).toContain('加载成绩失败')
  })

  it('loads incidents data and displays severity labels', async () => {
    const { examTakingAPI } = await import('../api')
    examTakingAPI.getResult.mockResolvedValue({
      success: true,
      data: { totalScore: 80, createdAt: '2025-01-01T10:00:00', detail: [] }
    })
    examTakingAPI.getIncidents.mockResolvedValue({
      success: true,
      data: [
        { severity: 'HIGH', incidentType: 'SCREEN_SWITCH', description: '切屏', timestamp: '2025-01-01T10:05:00' },
        { severity: 'MEDIUM', incidentType: 'COPY_PASTE', description: '复制粘贴', timestamp: '2025-01-01T10:10:00' }
      ]
    })
    wrapper = mountComponent()
    await wrapper.vm.loadIncidents()
    expect(wrapper.vm.incidents.length).toBe(2)
    expect(wrapper.vm.getSeverityLabel('HIGH')).toBe('高危')
    expect(wrapper.vm.getSeverityLabel('MEDIUM')).toBe('中危')
    expect(wrapper.vm.getSeverityLabel('LOW')).toBe('低危')
  })

  it('formats date time correctly', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.formatDateTime(null)).toBe('-')
    expect(vm.formatDateTime('')).toBe('-')
    expect(vm.formatDateTime('2025-01-15T10:30:00')).toBeTruthy()
    expect(vm.formatDateTime('invalid')).toBe('-')
  })

  it('maps incident type labels correctly', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.getIncidentTypeLabel('SCREEN_SWITCH')).toBe('切屏')
    expect(vm.getIncidentTypeLabel('COPY_PASTE')).toBe('复制粘贴')
    expect(vm.getIncidentTypeLabel('SWITCH_SCREEN_DURATION')).toBe('长时间切屏')
    expect(vm.getIncidentTypeLabel('EXIT_FULLSCREEN')).toBe('退出全屏')
  })

  it('toggles incidents expanded state', async () => {
    wrapper = mountComponent()
    expect(wrapper.vm.incidentsExpanded).toBe(false)
    wrapper.vm.incidentsExpanded = true
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.incidentsExpanded).toBe(true)
  })
})
