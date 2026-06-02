import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'
import NotificationCenter from './NotificationCenter.vue'

// Mock the API
vi.mock('../api', () => ({
  notificationAPI: {
    getMessages: vi.fn(),
    getAnnouncements: vi.fn(),
    getUnreadCount: vi.fn(),
    markAsRead: vi.fn(),
    markAllAsRead: vi.fn()
  }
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
      error: vi.fn()
    }
  }
})

// Mock @element-plus/icons-vue
vi.mock('@element-plus/icons-vue', () => ({
  Bell: { name: 'Bell', template: '<span class="icon-bell">Bell</span>' },
  Document: { name: 'Document', template: '<span>Document</span>' },
  Warning: { name: 'Warning', template: '<span>Warning</span>' },
  Timer: { name: 'Timer', template: '<span>Timer</span>' },
  Trophy: { name: 'Trophy', template: '<span>Trophy</span>' },
  InfoFilled: { name: 'InfoFilled', template: '<span>InfoFilled</span>' }
}))

import { notificationAPI } from '../api'
import { ElMessage } from 'element-plus'

const createMockMessages = () => [
  { id: 1, title: '考试通知', content: '您有一场考试', type: 'EXAM', isRead: false, createdAt: new Date().toISOString(), referenceType: 'EXAM', referenceId: 100 },
  { id: 2, title: '作业通知', content: '您有新作业', type: 'HOMEWORK', isRead: true, createdAt: new Date().toISOString() },
  { id: 3, title: '系统通知', content: '系统维护', type: 'SYSTEM', isRead: false, createdAt: new Date().toISOString() }
]

const createMockAnnouncements = () => [
  { id: 10, title: '公告1', content: '公告内容1', type: 'INFO', publishedAt: new Date().toISOString() },
  { id: 11, title: '公告2', content: '公告内容2', type: 'WARNING', publishedAt: new Date().toISOString() }
]

describe('NotificationCenter', () => {
  let wrapper

  beforeEach(() => {
    vi.clearAllMocks()
    mockPush.mockClear()
    notificationAPI.getMessages.mockResolvedValue({ success: true, data: [] })
    notificationAPI.getAnnouncements.mockResolvedValue({ success: true, data: [] })
    notificationAPI.getUnreadCount.mockResolvedValue({ success: true, data: { count: 0 } })
    notificationAPI.markAsRead.mockResolvedValue({ success: true })
    notificationAPI.markAllAsRead.mockResolvedValue({ success: true })
  })

  const mountComponent = async (apiOverrides = {}) => {
    if (apiOverrides.messages) notificationAPI.getMessages.mockResolvedValue({ success: true, data: apiOverrides.messages })
    if (apiOverrides.announcements) notificationAPI.getAnnouncements.mockResolvedValue({ success: true, data: apiOverrides.announcements })
    if (apiOverrides.unreadCount !== undefined) {
      notificationAPI.getUnreadCount.mockResolvedValue({ success: true, data: { count: apiOverrides.unreadCount } })
    }

    wrapper = mount(NotificationCenter, {
      attachTo: document.body,
      global: {
        plugins: [ElementPlus],
        stubs: {
          Bell: { template: '<span class="icon-bell" />' },
          Document: { template: '<span />' },
          Warning: { template: '<span />' },
          Timer: { template: '<span />' },
          Trophy: { template: '<span />' },
          InfoFilled: { template: '<span />' }
        }
      }
    })

    // Wait for onMounted async operations to resolve
    await new Promise(r => setTimeout(r, 50))
    await wrapper.vm.$nextTick()
    return wrapper
  }

  it('renders the notification bell button', async () => {
    wrapper = await mountComponent()
    const button = wrapper.findComponent({ name: 'ElButton' })
    expect(button.exists()).toBe(true)
  })

  it('shows unread count badge when there are unread notifications', async () => {
    wrapper = await mountComponent({ unreadCount: 5 })
    const badge = wrapper.findComponent({ name: 'ElBadge' })
    expect(badge.exists()).toBe(true)
    expect(badge.props('value')).toBe(5)
    expect(badge.props('hidden')).toBe(false)
  })

  it('hides unread count badge when there are no unread notifications', async () => {
    wrapper = await mountComponent({ unreadCount: 0 })
    const badge = wrapper.findComponent({ name: 'ElBadge' })
    expect(badge.exists()).toBe(true)
    expect(badge.props('value')).toBe(0)
    expect(badge.props('hidden')).toBe(true)
  })

  it('loads messages into component state', async () => {
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })
    expect(wrapper.vm.messages.length).toBe(3)
    expect(wrapper.vm.messages[0].title).toBe('考试通知')
    expect(wrapper.vm.messages[1].title).toBe('作业通知')
    expect(wrapper.vm.messages[2].title).toBe('系统通知')
  })

  it('loads announcements into component state', async () => {
    wrapper = await mountComponent({ announcements: createMockAnnouncements() })
    expect(wrapper.vm.announcements.length).toBe(2)
    expect(wrapper.vm.announcements[0].title).toBe('公告1')
    expect(wrapper.vm.announcements[1].title).toBe('公告2')
  })

  it('shows empty messages when API returns empty array', async () => {
    wrapper = await mountComponent({ messages: [], announcements: [] })
    expect(wrapper.vm.messages.length).toBe(0)
    expect(wrapper.vm.announcements.length).toBe(0)
  })

  it('marks a message as read when handleMessageClick is called on unread message', async () => {
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    // Use the component's internal message object
    const internalMsg = wrapper.vm.messages[0]
    await wrapper.vm.handleMessageClick(internalMsg)
    await wrapper.vm.$nextTick()

    expect(notificationAPI.markAsRead).toHaveBeenCalledWith(1)
  })

  it('does not call markAsRead when clicking an already-read message', async () => {
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    const internalMsg = wrapper.vm.messages[1] // isRead: true
    await wrapper.vm.handleMessageClick(internalMsg)
    await wrapper.vm.$nextTick()

    expect(notificationAPI.markAsRead).not.toHaveBeenCalled()
  })

  it('navigates to exam page when message has EXAM reference', async () => {
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    const internalMsg = wrapper.vm.messages[0]
    await wrapper.vm.handleMessageClick(internalMsg)
    await wrapper.vm.$nextTick()

    expect(mockPush).toHaveBeenCalledWith('/exam/100')
  })

  it('navigates to homework page when message has HOMEWORK reference', async () => {
    const homeworkMsg = { id: 5, title: '作业', content: '做作业', type: 'HOMEWORK', isRead: true, createdAt: new Date().toISOString(), referenceType: 'HOMEWORK', referenceId: 200 }
    wrapper = await mountComponent({ messages: [homeworkMsg] })

    const internalMsg = wrapper.vm.messages[0]
    await wrapper.vm.handleMessageClick(internalMsg)
    await wrapper.vm.$nextTick()

    expect(mockPush).toHaveBeenCalledWith('/homework/200')
  })

  it('closes popover after clicking a message', async () => {
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    const internalMsg = wrapper.vm.messages[0]
    await wrapper.vm.handleMessageClick(internalMsg)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.popoverVisible).toBe(false)
  })

  it('marks all messages as read when handleMarkAllRead is called', async () => {
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    await wrapper.vm.handleMarkAllRead()
    await wrapper.vm.$nextTick()

    expect(notificationAPI.markAllAsRead).toHaveBeenCalled()
    expect(ElMessage.success).toHaveBeenCalledWith('已全部标记为已读')
  })

  it('sets unreadCount to 0 after marking all as read', async () => {
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    await wrapper.vm.handleMarkAllRead()
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.unreadCount).toBe(0)
  })

  it('marks all messages as read in state after handleMarkAllRead', async () => {
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    await wrapper.vm.handleMarkAllRead()
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.messages.every(m => m.isRead === true)).toBe(true)
  })

  it('shows error message when markAllAsRead API fails', async () => {
    notificationAPI.markAllAsRead.mockRejectedValue(new Error('Network error'))
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    await wrapper.vm.handleMarkAllRead()
    await wrapper.vm.$nextTick()

    expect(ElMessage.error).toHaveBeenCalledWith('操作失败')
  })

  it('decrements unreadCount after marking a single message as read', async () => {
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    // Use the component's internal message object, not the external mock
    const internalMsg = wrapper.vm.messages[0]
    await wrapper.vm.handleMessageClick(internalMsg)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.unreadCount).toBe(1)
  })

  it('navigates to notifications page when goToNotifications is called', async () => {
    wrapper = await mountComponent()

    wrapper.vm.goToNotifications()
    expect(mockPush).toHaveBeenCalledWith('/notifications')
  })

  it('closes popover when goToNotifications is called', async () => {
    wrapper = await mountComponent()
    wrapper.vm.popoverVisible = true

    wrapper.vm.goToNotifications()
    expect(wrapper.vm.popoverVisible).toBe(false)
  })

  it('exposes loadUnreadCount method', async () => {
    wrapper = await mountComponent()
    expect(typeof wrapper.vm.loadUnreadCount).toBe('function')
  })

  it('loads data on mount', async () => {
    wrapper = await mountComponent()
    expect(notificationAPI.getMessages).toHaveBeenCalled()
    expect(notificationAPI.getAnnouncements).toHaveBeenCalled()
    expect(notificationAPI.getUnreadCount).toHaveBeenCalled()
  })

  it('getTypeIcon returns correct icon component for each type', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.getTypeIcon('SYSTEM')).toBeDefined()
    expect(wrapper.vm.getTypeIcon('EXAM')).toBeDefined()
    expect(wrapper.vm.getTypeIcon('HOMEWORK')).toBeDefined()
    expect(wrapper.vm.getTypeIcon('GRADE')).toBeDefined()
    expect(wrapper.vm.getTypeIcon('WARNING')).toBeDefined()
    expect(wrapper.vm.getTypeIcon('UNKNOWN')).toBeDefined() // fallback
  })

  it('getTypeColor returns correct color for each type', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.getTypeColor('SYSTEM')).toBeTruthy()
    expect(wrapper.vm.getTypeColor('EXAM')).toBeTruthy()
    expect(wrapper.vm.getTypeColor('HOMEWORK')).toBeTruthy()
    expect(wrapper.vm.getTypeColor('GRADE')).toBeTruthy()
    expect(wrapper.vm.getTypeColor('WARNING')).toBeTruthy()
    expect(wrapper.vm.getTypeColor('UNKNOWN')).toBeTruthy() // fallback
  })

  it('formatTime returns "刚刚" for very recent times', async () => {
    wrapper = await mountComponent()
    const result = wrapper.vm.formatTime(new Date().toISOString())
    expect(result).toBe('刚刚')
  })

  it('formatTime returns minutes ago for times within an hour', async () => {
    wrapper = await mountComponent()
    const fiveMinAgo = new Date(Date.now() - 5 * 60000).toISOString()
    const result = wrapper.vm.formatTime(fiveMinAgo)
    expect(result).toContain('分钟前')
  })

  it('formatTime returns hours ago for times within a day', async () => {
    wrapper = await mountComponent()
    const twoHoursAgo = new Date(Date.now() - 2 * 3600000).toISOString()
    const result = wrapper.vm.formatTime(twoHoursAgo)
    expect(result).toContain('小时前')
  })

  it('formatTime returns date string for older times', async () => {
    wrapper = await mountComponent()
    const twoDaysAgo = new Date(Date.now() - 2 * 86400000).toISOString()
    const result = wrapper.vm.formatTime(twoDaysAgo)
    expect(result).toBeTruthy()
    expect(result).not.toBe('刚刚')
  })

  it('formatTime returns empty string for null/undefined input', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.formatTime(null)).toBe('')
    expect(wrapper.vm.formatTime(undefined)).toBe('')
  })

  it('updates unreadCount from API response', async () => {
    notificationAPI.getUnreadCount.mockResolvedValue({ success: true, data: { count: 7 } })
    wrapper = await mountComponent()
    expect(wrapper.vm.unreadCount).toBe(7)
  })

  it('handles API failure gracefully for messages', async () => {
    notificationAPI.getMessages.mockRejectedValue(new Error('Network error'))
    wrapper = await mountComponent()
    // Should not throw, messages remain empty
    expect(wrapper.vm.messages).toEqual([])
  })

  it('handles API failure gracefully for announcements', async () => {
    notificationAPI.getAnnouncements.mockRejectedValue(new Error('Network error'))
    wrapper = await mountComponent()
    expect(wrapper.vm.announcements).toEqual([])
  })

  it('handles API failure gracefully for unreadCount', async () => {
    notificationAPI.getUnreadCount.mockRejectedValue(new Error('Network error'))
    wrapper = await mountComponent()
    expect(wrapper.vm.unreadCount).toBe(0)
  })

  it('handles markAsRead failure gracefully', async () => {
    notificationAPI.markAsRead.mockRejectedValue(new Error('Network error'))
    wrapper = await mountComponent({ messages: createMockMessages(), unreadCount: 2 })

    const internalMsg = wrapper.vm.messages[0]
    await wrapper.vm.handleMessageClick(internalMsg)
    await wrapper.vm.$nextTick()

    // Should not throw, message stays unread
    expect(wrapper.vm.messages[0].isRead).toBe(false)
  })
})
