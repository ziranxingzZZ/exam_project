import { describe, it, expect, beforeEach, vi } from 'vitest'
import { useUserStore } from './user'
import { createPinia, setActivePinia } from 'pinia'

// Mock the API module
vi.mock('../api', () => ({
  authAPI: {
    login: vi.fn(),
    register: vi.fn(),
    logout: vi.fn()
  },
  userAPI: {
    getMe: vi.fn()
  }
}))

import { authAPI, userAPI } from '../api'

describe('useUserStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
    localStorage.clear()
  })

  describe('initial state', () => {
    it('should have null user', () => {
      const store = useUserStore()
      expect(store.user).toBeNull()
    })

    it('should have loading as false', () => {
      const store = useUserStore()
      expect(store.loading).toBe(false)
    })

    it('should have error as null', () => {
      const store = useUserStore()
      expect(store.error).toBeNull()
    })
  })

  describe('login', () => {
    it('should set user and clear error on success', async () => {
      const mockUser = { id: 1, username: 'testuser', role: 'student' }
      const mockToken = 'mock-token-123'
      authAPI.login.mockResolvedValue({
        success: true,
        data: { token: mockToken, user: mockUser }
      })

      const store = useUserStore()
      const result = await store.login('testuser', 'password123')

      expect(store.user).toEqual(mockUser)
      expect(store.error).toBeNull()
      expect(store.loading).toBe(false)
      expect(localStorage.getItem('token')).toBe(mockToken)
      expect(localStorage.getItem('role')).toBe('student')
      expect(result).toEqual(mockUser)
    })

    it('should call authAPI.login with correct params', async () => {
      const mockUser = { id: 1, username: 'testuser', role: 'student' }
      authAPI.login.mockResolvedValue({
        success: true,
        data: { token: 'token', user: mockUser }
      })

      const store = useUserStore()
      await store.login('testuser', 'password123')

      expect(authAPI.login).toHaveBeenCalledWith({
        username: 'testuser',
        password: 'password123'
      })
    })

    it('should set error and keep user null on failure', async () => {
      authAPI.login.mockResolvedValue({
        success: false,
        message: '用户名或密码错误'
      })

      const store = useUserStore()
      await expect(store.login('testuser', 'wrong')).rejects.toThrow('用户名或密码错误')

      expect(store.user).toBeNull()
      expect(store.error).toBe('用户名或密码错误')
      expect(store.loading).toBe(false)
    })

    it('should set error on API exception', async () => {
      authAPI.login.mockRejectedValue(new Error('网络错误'))

      const store = useUserStore()
      await expect(store.login('testuser', 'password')).rejects.toThrow('网络错误')

      expect(store.user).toBeNull()
      expect(store.error).toBe('网络错误')
      expect(store.loading).toBe(false)
    })

    it('should set loading to true during request and false after', async () => {
      let resolveLogin
      authAPI.login.mockReturnValue(new Promise(resolve => {
        resolveLogin = resolve
      }))

      const store = useUserStore()
      const loginPromise = store.login('testuser', 'password')

      expect(store.loading).toBe(true)

      resolveLogin({ success: true, data: { token: 't', user: { role: 'student' } } })
      await loginPromise

      expect(store.loading).toBe(false)
    })
  })

  describe('logout', () => {
    it('should clear user and token from localStorage', async () => {
      const mockUser = { id: 1, username: 'testuser', role: 'student' }
      authAPI.login.mockResolvedValue({
        success: true,
        data: { token: 'mock-token', user: mockUser }
      })

      const store = useUserStore()
      await store.login('testuser', 'password123')
      expect(store.user).toEqual(mockUser)
      expect(localStorage.getItem('token')).toBe('mock-token')

      authAPI.logout.mockResolvedValue()
      await store.logout()

      expect(store.user).toBeNull()
      expect(localStorage.getItem('token')).toBeNull()
      expect(localStorage.getItem('role')).toBeNull()
    })

    it('should clear user even if API logout fails', async () => {
      const store = useUserStore()
      store.user = { id: 1, username: 'testuser', role: 'student' }
      localStorage.setItem('token', 'some-token')
      localStorage.setItem('role', 'student')

      authAPI.logout.mockRejectedValue(new Error('Server error'))
      await store.logout()

      expect(store.user).toBeNull()
      expect(localStorage.getItem('token')).toBeNull()
      expect(localStorage.getItem('role')).toBeNull()
    })
  })

  describe('register', () => {
    it('should call authAPI.register with correct params', async () => {
      authAPI.register.mockResolvedValue({
        success: true,
        data: { id: 2, username: 'newuser' }
      })

      const store = useUserStore()
      await store.register('newuser', 'password123', 'STU001', 'test@test.com', 'Test User')

      expect(authAPI.register).toHaveBeenCalledWith({
        username: 'newuser',
        password: 'password123',
        studentId: 'STU001',
        email: 'test@test.com',
        realName: 'Test User'
      })
    })

    it('should return data on success', async () => {
      const mockData = { id: 2, username: 'newuser' }
      authAPI.register.mockResolvedValue({
        success: true,
        data: mockData
      })

      const store = useUserStore()
      const result = await store.register('newuser', 'password123')

      expect(result).toEqual(mockData)
      expect(store.error).toBeNull()
      expect(store.loading).toBe(false)
    })

    it('should set error on register failure', async () => {
      authAPI.register.mockResolvedValue({
        success: false,
        message: '用户名已存在'
      })

      const store = useUserStore()
      await expect(store.register('existing', 'password')).rejects.toThrow('用户名已存在')

      expect(store.error).toBe('用户名已存在')
      expect(store.loading).toBe(false)
    })
  })

  describe('getters', () => {
    it('isLoggedIn should return false when user is null', () => {
      const store = useUserStore()
      expect(store.isLoggedIn).toBe(false)
    })

    it('isLoggedIn should return true when user is set', () => {
      const store = useUserStore()
      store.user = { id: 1, username: 'testuser', role: 'student' }
      expect(store.isLoggedIn).toBe(true)
    })

    it('userRole should return undefined when user is null', () => {
      const store = useUserStore()
      expect(store.userRole).toBeUndefined()
    })

    it('userRole should return the user role', () => {
      const store = useUserStore()
      store.user = { id: 1, username: 'testuser', role: 'admin' }
      expect(store.userRole).toBe('admin')
    })
  })
})
