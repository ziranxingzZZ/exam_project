import { describe, it, expect, beforeEach, vi } from 'vitest'

// Mock resetActivityFromInterceptor before importing api
vi.mock('../composables/useSessionTimeout', () => ({
  resetActivityFromInterceptor: vi.fn()
}))

// Mock axios so we can inspect the created instance and interceptors
vi.mock('axios', () => {
  const interceptors = {
    request: { handlers: [], use(fn, errFn) { this.handlers.push({ fulfilled: fn, rejected: errFn }) } },
    response: { handlers: [], use(fn, errFn) { this.handlers.push({ fulfilled: fn, rejected: errFn }) } }
  }

  const instance = vi.fn(() => Promise.resolve({ data: {} }))
  instance.interceptors = interceptors
  instance.get = vi.fn(() => Promise.resolve({ data: {} }))
  instance.post = vi.fn(() => Promise.resolve({ data: {} }))
  instance.put = vi.fn(() => Promise.resolve({ data: {} }))
  instance.delete = vi.fn(() => Promise.resolve({ data: {} }))
  instance.defaults = { headers: { common: {} } }

  const axios = {
    create: vi.fn(() => instance),
    __instance: instance
  }

  return { default: axios, axios }
})

import axios from 'axios'
import { resetActivityFromInterceptor } from '../composables/useSessionTimeout'
import api, {
  authAPI,
  userAPI,
  examAPI,
  examTakingAPI,
  questionAPI,
  adminAPI
} from '.'

// Helper: get the registered interceptor handlers directly from the instance
function getRequestInterceptor() {
  return axios.__instance.interceptors.request.handlers[0]
}

function getResponseInterceptor() {
  return axios.__instance.interceptors.response.handlers[0]
}

describe('API layer', () => {
  beforeEach(() => {
    // Don't use vi.clearAllMocks() here because it would clear axios.create mock results
    // which are needed for interceptor access. Instead, reset only what we need.
    vi.mocked(resetActivityFromInterceptor).mockClear()
    localStorage.clear()
    // Reset window.location
    delete window.location
    window.location = { href: '', pathname: '/' }
  })

  describe('axios instance configuration', () => {
    it('should create an axios instance with timeout 30000', () => {
      expect(axios.create).toHaveBeenCalled()
      const createOptions = axios.create.mock.calls[0][0]
      expect(createOptions.timeout).toBe(30000)
    })
  })

  describe('request interceptor', () => {
    it('should add Authorization header when token exists in localStorage', () => {
      localStorage.setItem('token', 'test-token-123')
      const { fulfilled } = getRequestInterceptor()
      const config = { headers: {} }
      const result = fulfilled(config)

      expect(result.headers.Authorization).toBe('Bearer test-token-123')
    })

    it('should not add Authorization header when no token in localStorage', () => {
      const { fulfilled } = getRequestInterceptor()
      const config = { headers: {} }
      const result = fulfilled(config)

      expect(result.headers.Authorization).toBeUndefined()
    })

    it('should initialize headers object if not present and token exists', () => {
      localStorage.setItem('token', 'my-token')
      const { fulfilled } = getRequestInterceptor()
      const config = {}
      const result = fulfilled(config)

      expect(result.headers).toBeDefined()
      expect(result.headers.Authorization).toBe('Bearer my-token')
    })

    it('should call resetActivityFromInterceptor on every request', () => {
      const { fulfilled } = getRequestInterceptor()
      fulfilled({ headers: {} })

      expect(resetActivityFromInterceptor).toHaveBeenCalled()
    })

    it('should reject on request interceptor error', async () => {
      const { rejected } = getRequestInterceptor()
      const error = new Error('request setup error')
      await expect(rejected(error)).rejects.toThrow('request setup error')
    })
  })

  describe('response interceptor', () => {
    it('should unwrap response.data on success', () => {
      const { fulfilled } = getResponseInterceptor()
      const responseData = { success: true, data: { id: 1 } }
      const result = fulfilled({ data: responseData })

      expect(result).toEqual(responseData)
    })

    it('should handle 401 by clearing localStorage and redirecting to login', async () => {
      localStorage.setItem('token', 'expired-token')
      localStorage.setItem('role', 'student')
      window.location.pathname = '/dashboard'

      const { rejected } = getResponseInterceptor()
      const error = {
        response: { status: 401, data: { message: 'Unauthorized' } }
      }

      await expect(rejected(error)).rejects.toThrow('请求失败')
      expect(localStorage.getItem('token')).toBeNull()
      expect(localStorage.getItem('role')).toBeNull()
      expect(window.location.href).toBe('/login?session=expired')
    })

    it('should not redirect on 401 if already on /login page', async () => {
      localStorage.setItem('token', 'expired-token')
      window.location.pathname = '/login'

      const { rejected } = getResponseInterceptor()
      const error = {
        response: { status: 401, data: { message: 'Unauthorized' } }
      }

      await expect(rejected(error)).rejects.toThrow('请求失败')
      expect(window.location.href).toBe('')
    })

    it('should reject with status and data on 403 error', async () => {
      const { rejected } = getResponseInterceptor()
      const error = {
        response: { status: 403, data: { message: 'Forbidden' } }
      }

      try {
        await rejected(error)
        expect.fail('Should have thrown')
      } catch (err) {
        expect(err.message).toBe('请求失败')
        expect(err.status).toBe(403)
        expect(err.data).toEqual({ message: 'Forbidden' })
      }
    })

    it('should reject with NETWORK_ERROR on network error (no response)', async () => {
      const { rejected } = getResponseInterceptor()
      const error = {
        request: {},
        message: 'Network Error'
      }

      try {
        await rejected(error)
        expect.fail('Should have thrown')
      } catch (err) {
        expect(err.message).toBe('网络连接失败，请检查网络后重试')
        expect(err.code).toBe('NETWORK_ERROR')
      }
    })

    it('should reject with original error when neither response nor request exists', async () => {
      const { rejected } = getResponseInterceptor()
      const error = new Error('some config error')

      await expect(rejected(error)).rejects.toThrow('some config error')
    })

    it('should attach originalError on response errors', async () => {
      const { rejected } = getResponseInterceptor()
      const originalError = {
        response: { status: 500, data: { message: 'Server Error' } }
      }

      try {
        await rejected(originalError)
        expect.fail('Should have thrown')
      } catch (err) {
        expect(err.originalError).toBe(originalError)
        expect(err.status).toBe(500)
      }
    })
  })

  describe('API modules export', () => {
    it('should export authAPI with expected methods', () => {
      expect(authAPI).toBeDefined()
      expect(typeof authAPI.login).toBe('function')
      expect(typeof authAPI.register).toBe('function')
      expect(typeof authAPI.logout).toBe('function')
      expect(typeof authAPI.forgotPassword).toBe('function')
      expect(typeof authAPI.resetPassword).toBe('function')
    })

    it('should export userAPI with expected methods', () => {
      expect(userAPI).toBeDefined()
      expect(typeof userAPI.getMe).toBe('function')
      expect(typeof userAPI.updateMe).toBe('function')
      expect(typeof userAPI.changePassword).toBe('function')
      expect(typeof userAPI.uploadAvatar).toBe('function')
      expect(typeof userAPI.removeAvatar).toBe('function')
      expect(typeof userAPI.getPreferences).toBe('function')
      expect(typeof userAPI.updatePreferences).toBe('function')
      expect(typeof userAPI.getPrivacy).toBe('function')
      expect(typeof userAPI.updatePrivacy).toBe('function')
      expect(typeof userAPI.getLoginHistory).toBe('function')
      expect(typeof userAPI.kickoutOtherDevices).toBe('function')
    })

    it('should export examAPI with expected methods', () => {
      expect(examAPI).toBeDefined()
      expect(typeof examAPI.list).toBe('function')
      expect(typeof examAPI.page).toBe('function')
      expect(typeof examAPI.create).toBe('function')
      expect(typeof examAPI.update).toBe('function')
      expect(typeof examAPI.delete).toBe('function')
      expect(typeof examAPI.get).toBe('function')
      expect(typeof examAPI.publish).toBe('function')
    })

    it('should export examTakingAPI with expected methods', () => {
      expect(examTakingAPI).toBeDefined()
      expect(typeof examTakingAPI.getPaper).toBe('function')
      expect(typeof examTakingAPI.submit).toBe('function')
      expect(typeof examTakingAPI.run).toBe('function')
    })

    it('should export questionAPI with expected methods', () => {
      expect(questionAPI).toBeDefined()
      expect(typeof questionAPI.list).toBe('function')
      expect(typeof questionAPI.create).toBe('function')
      expect(typeof questionAPI.update).toBe('function')
      expect(typeof questionAPI.delete).toBe('function')
      expect(typeof questionAPI.batchImport).toBe('function')
    })

    it('should export adminAPI with expected methods', () => {
      expect(adminAPI).toBeDefined()
      expect(typeof adminAPI.listUsers).toBe('function')
      expect(typeof adminAPI.pageUsers).toBe('function')
      expect(typeof adminAPI.createUser).toBe('function')
      expect(typeof adminAPI.deleteUser).toBe('function')
    })

    it('should export default api instance', () => {
      expect(api).toBeDefined()
    })
  })
})
