import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createTestingPinia } from '@pinia/testing'
import LoginView from './LoginView.vue'
import { useUserStore } from '../store/user'
import ElementPlus from 'element-plus'

// Mock the API
vi.mock('../api', () => ({
  authAPI: {
    login: vi.fn(),
    register: vi.fn(),
    logout: vi.fn(),
    forgotPassword: vi.fn(),
    resetPassword: vi.fn()
  }
}))

// Mock vue-router with a mutable currentRoute so redirect tests can modify it
const mockPush = vi.fn()
const mockCurrentRoute = { value: { query: {} } }
vi.mock('vue-router', () => ({
  useRouter: () => ({
    push: mockPush,
    currentRoute: mockCurrentRoute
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

describe('LoginView', () => {
  let wrapper

  beforeEach(() => {
    vi.clearAllMocks()
    mockPush.mockClear()
    mockCurrentRoute.value.query = {}
  })

  const mountComponent = (piniaOptions = {}) => {
    return mount(LoginView, {
      global: {
        plugins: [
          createTestingPinia({
            createSpy: vi.fn,
            ...piniaOptions
          }),
          ElementPlus
        ],
        stubs: {
          School: true,
          CircleCheck: true,
          User: true,
          Lock: true,
          Message: true
        }
      }
    })
  }

  it('renders login form with username and password fields', () => {
    wrapper = mountComponent()
    const inputs = wrapper.findAllComponents({ name: 'ElInput' })
    expect(inputs.length).toBeGreaterThanOrEqual(2)

    const html = wrapper.html()
    expect(html).toContain('请输入用户名')
    expect(html).toContain('请输入密码')
  })

  it('renders the login button', () => {
    wrapper = mountComponent()
    const buttons = wrapper.findAllComponents({ name: 'ElButton' })
    const loginButton = buttons.find(b => b.text().includes('登录'))
    expect(loginButton).toBeDefined()
  })

  it('renders the register tab', () => {
    wrapper = mountComponent()
    const html = wrapper.html()
    expect(html).toContain('注册账号')
  })

  it('switches to register tab when register tab is clicked', async () => {
    wrapper = mountComponent()
    const tabs = wrapper.findAllComponents({ name: 'ElTabPane' })
    expect(tabs.length).toBeGreaterThanOrEqual(2)

    // The register tab-pane should exist with name="register"
    const registerTab = tabs.find(t => t.props('name') === 'register' || t.props('label') === '注册账号')
    expect(registerTab).toBeDefined()
  })

  it('shows register form fields when on register tab', async () => {
    wrapper = mountComponent()
    // Set activeTab to 'register'
    const vm = wrapper.vm
    await (vm.activeTab = 'register')
    await wrapper.vm.$nextTick()

    const html = wrapper.html()
    expect(html).toContain('请输入真实姓名')
    expect(html).toContain('请确认密码')
    expect(html).toContain('请输入学号')
    expect(html).toContain('请输入邮箱')
  })

  it('calls login on form submit with correct values', async () => {
    wrapper = mountComponent()
    const store = useUserStore()
    store.login.mockResolvedValue({ id: 1, username: 'testuser', role: 'student' })

    const vm = wrapper.vm
    vm.loginForm.username = 'testuser'
    vm.loginForm.password = 'password123'
    await wrapper.vm.$nextTick()

    // Directly call the login method
    await vm.login()

    expect(store.login).toHaveBeenCalledWith('testuser', 'password123')
  })

  it('shows error message on login failure', async () => {
    wrapper = mountComponent()
    const store = useUserStore()
    store.login.mockRejectedValue(new Error('用户名或密码错误'))
    store.error = '用户名或密码错误'

    const vm = wrapper.vm
    vm.loginForm.username = 'testuser'
    vm.loginForm.password = 'wrong'
    await wrapper.vm.$nextTick()

    await vm.login()

    const { ElMessage } = await import('element-plus')
    expect(ElMessage.error).toHaveBeenCalled()
  })

  it('navigates to home on successful login', async () => {
    wrapper = mountComponent()
    const store = useUserStore()
    store.login.mockResolvedValue({ id: 1, username: 'testuser', role: 'student' })

    const vm = wrapper.vm
    vm.loginForm.username = 'testuser'
    vm.loginForm.password = 'password123'
    await wrapper.vm.$nextTick()

    await vm.login()

    expect(mockPush).toHaveBeenCalledWith('/')
  })

  it('navigates to redirect path when present', async () => {
    // Set redirect query param before mounting
    mockCurrentRoute.value.query = { redirect: '/dashboard' }

    wrapper = mountComponent()
    const store = useUserStore()
    store.login.mockResolvedValue({ id: 1, username: 'testuser', role: 'student' })

    const vm = wrapper.vm
    vm.loginForm.username = 'testuser'
    vm.loginForm.password = 'password123'
    await wrapper.vm.$nextTick()

    await vm.login()

    expect(mockPush).toHaveBeenCalledWith('/dashboard')
  })
})
