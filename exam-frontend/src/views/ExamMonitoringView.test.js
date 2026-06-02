import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createTestingPinia } from '@pinia/testing'
import ExamMonitoringView from './ExamMonitoringView.vue'
import ElementPlus from 'element-plus'

// Mock the API
vi.mock('../api', () => ({
  examMonitoringAPI: {
    getDashboard: vi.fn(),
    getAnomalies: vi.fn()
  }
}))

// Mock useWebSocket composable
const mockWsOn = vi.fn()
vi.mock('../composables/useWebSocket', () => ({
  useWebSocket: () => ({
    on: mockWsOn,
    off: vi.fn(),
    connect: vi.fn(),
    disconnect: vi.fn()
  })
}))

// Mock vue-router
const mockPush = vi.fn()
const mockBack = vi.fn()
const mockRoute = { value: { params: { examId: '1' } } }
vi.mock('vue-router', () => ({
  useRoute: () => mockRoute.value,
  useRouter: () => ({
    push: mockPush,
    back: mockBack
  })
}))

// Mock ElMessage and ElNotification
vi.mock('element-plus', async () => {
  const actual = await vi.importActual('element-plus')
  return {
    ...actual,
    ElMessage: {
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn()
    },
    ElNotification: vi.fn()
  }
})

describe('ExamMonitoringView', () => {
  let wrapper

  beforeEach(() => {
    vi.clearAllMocks()
    mockPush.mockClear()
    mockBack.mockClear()
    mockWsOn.mockClear()
    mockRoute.value = { params: { examId: '1' } }
  })

  const mountComponent = (piniaOptions = {}) => {
    return mount(ExamMonitoringView, {
      global: {
        plugins: [
          createTestingPinia({
            createSpy: vi.fn,
            ...piniaOptions
          }),
          ElementPlus
        ],
        stubs: {
          View: true,
          Refresh: true,
          Warning: true,
          CircleCheck: true,
          Download: true
        }
      }
    })
  }

  it('renders page header with title', () => {
    wrapper = mountComponent()
    const html = wrapper.html()
    expect(html).toContain('考试实时监控')
  })

  it('displays dashboard stats cards', async () => {
    const { examMonitoringAPI } = await import('../api')
    examMonitoringAPI.getDashboard.mockResolvedValue({
      success: true,
      data: {
        totalStudents: 30,
        inProgressCount: 20,
        submittedCount: 8,
        anomalyCount: 2,
        exam: { name: '期末考试' },
        students: []
      }
    })
    examMonitoringAPI.getAnomalies.mockResolvedValue({ success: true, data: [] })
    wrapper = mountComponent()
    await wrapper.vm.refreshData()
    await wrapper.vm.$nextTick()

    const html = wrapper.html()
    expect(html).toContain('30')
    expect(html).toContain('总学生数')
    expect(html).toContain('考试中')
    expect(html).toContain('已提交')
    expect(html).toContain('异常行为')
  })

  it('maps student status to correct types and labels', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.getStatusType('NOT_STARTED')).toBe('info')
    expect(vm.getStatusLabel('NOT_STARTED')).toBe('未开始')
    expect(vm.getStatusType('IN_PROGRESS')).toBe('primary')
    expect(vm.getStatusLabel('IN_PROGRESS')).toBe('考试中')
    expect(vm.getStatusType('SUBMITTED')).toBe('success')
    expect(vm.getStatusLabel('SUBMITTED')).toBe('已提交')
  })

  it('maps anomaly types to correct tags and labels', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.getAnomalyTypeTag('SWITCH_SCREEN')).toBe('warning')
    expect(vm.getAnomalyTypeLabel('SWITCH_SCREEN')).toBe('切屏')
    expect(vm.getAnomalyTypeTag('COPY_PASTE')).toBe('danger')
    expect(vm.getAnomalyTypeLabel('COPY_PASTE')).toBe('复制粘贴')
    expect(vm.getAnomalyTypeLabel('MULTIPLE_LOGIN')).toBe('多地登录')
  })

  it('filters students by search keyword', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    vm.students = [
      { studentId: 1, realName: '张三', username: 'zhangsan', status: 'IN_PROGRESS', anomalyCount: 0, progress: 50, answeredCount: 5, totalQuestions: 10 },
      { studentId: 2, realName: '李四', username: 'lisi', status: 'SUBMITTED', anomalyCount: 1, progress: 100, answeredCount: 10, totalQuestions: 10 }
    ]
    vm.searchKeyword = '张'
    await wrapper.vm.$nextTick()
    expect(vm.filteredStudents.length).toBe(1)
    expect(vm.filteredStudents[0].realName).toBe('张三')
  })

  it('filters students by status', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    vm.students = [
      { studentId: 1, realName: '张三', username: 'zhangsan', status: 'IN_PROGRESS', anomalyCount: 0, progress: 50, answeredCount: 5, totalQuestions: 10 },
      { studentId: 2, realName: '李四', username: 'lisi', status: 'SUBMITTED', anomalyCount: 1, progress: 100, answeredCount: 10, totalQuestions: 10 }
    ]
    vm.statusFilter = 'SUBMITTED'
    await wrapper.vm.$nextTick()
    expect(vm.filteredStudents.length).toBe(1)
    expect(vm.filteredStudents[0].status).toBe('SUBMITTED')
  })

  it('filters students to show anomaly only', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    vm.students = [
      { studentId: 1, realName: '张三', username: 'zhangsan', status: 'IN_PROGRESS', anomalyCount: 0, progress: 50, answeredCount: 5, totalQuestions: 10 },
      { studentId: 2, realName: '李四', username: 'lisi', status: 'SUBMITTED', anomalyCount: 2, progress: 100, answeredCount: 10, totalQuestions: 10 }
    ]
    vm.showAnomalyOnly = true
    await wrapper.vm.$nextTick()
    expect(vm.filteredStudents.length).toBe(1)
    expect(vm.filteredStudents[0].anomalyCount).toBe(2)
  })

  it('filters anomalies by type', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    vm.anomalies = [
      { type: 'SWITCH_SCREEN', studentId: 1, realName: '张三', description: '切屏' },
      { type: 'COPY_PASTE', studentId: 2, realName: '李四', description: '复制粘贴' }
    ]
    vm.anomalyTypeFilter = 'COPY_PASTE'
    await wrapper.vm.$nextTick()
    expect(vm.filteredAnomalies.length).toBe(1)
    expect(vm.filteredAnomalies[0].type).toBe('COPY_PASTE')
  })

  it('shows error message when refreshData fails', async () => {
    const { examMonitoringAPI } = await import('../api')
    const { ElMessage } = await import('element-plus')
    examMonitoringAPI.getDashboard.mockRejectedValue(new Error('网络错误'))
    examMonitoringAPI.getAnomalies.mockRejectedValue(new Error('网络错误'))
    wrapper = mountComponent()
    await wrapper.vm.refreshData()
    expect(ElMessage.error).toHaveBeenCalledWith('加载数据失败')
  })

  it('registers WebSocket anomalyAlert listener on mount', () => {
    wrapper = mountComponent()
    expect(mockWsOn).toHaveBeenCalledWith('anomalyAlert', expect.any(Function))
  })

  it('computes progress color correctly', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.getProgressColor(90)).toBe('var(--color-success)')
    expect(vm.getProgressColor(60)).toBe('var(--color-warning)')
    expect(vm.getProgressColor(30)).toBe('var(--color-primary)')
  })

  it('formats date time correctly including array format', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.formatDateTime(null)).toBe('-')
    expect(vm.formatDateTime('')).toBe('-')
    expect(vm.formatDateTime([2025, 1, 15, 10, 30, 0])).toBeTruthy()
    expect(vm.formatDateTime('invalid')).toBe('-')
  })
})
