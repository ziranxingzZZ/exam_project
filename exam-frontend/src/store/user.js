import { defineStore } from 'pinia'
import { authAPI, userAPI } from '../api'

export const useUserStore = defineStore('user', {
  state: () => ({
    user: null,
    loading: false,
    error: null
  }),
  
  getters: {
    isLoggedIn: (state) => !!state.user,
    userRole: (state) => state.user?.role
  },
  
  actions: {
    async login(username, password) {
      this.loading = true
      this.error = null
      try {
        const response = await authAPI.login({
          username,
          password
        })
        if (response && response.success && response.data) {
          const { token, user } = response.data
          localStorage.setItem('token', token)
          localStorage.setItem('role', user.role)
          this.user = user
          return user
        } else {
          throw new Error(response?.message || '登录失败')
        }
      } catch (error) {
        // 错误已经在 api 拦截器中处理过了，这里直接使用 error.message
        this.error = error.message || '登录失败'
        throw error
      } finally {
        this.loading = false
      }
    },
    
    async register(username, password, studentId = '', email = '', realName = '') {
      this.loading = true
      this.error = null
      try {
        const response = await authAPI.register({
          username,
          password,
          studentId,
          email,
          realName
        })
        if (response && response.success && response.data) {
          return response.data
        } else {
          throw new Error(response?.message || '注册失败')
        }
      } catch (error) {
        // 错误已经在 api 拦截器中处理过了，这里直接使用 error.message
        this.error = error.message || '注册失败'
        throw error
      } finally {
        this.loading = false
      }
    },
    
    async loadUserInfo() {
      this.loading = true
      this.error = null
      try {
        const response = await userAPI.getMe()
        if (response && response.success && response.data) {
          this.user = response.data
          return response.data
        } else {
          throw new Error(response?.message || '获取用户信息失败')
        }
      } catch (error) {
        // 错误已经在 api 拦截器中处理过了，这里直接使用 error.message
        this.error = error.message || '获取用户信息失败'
        throw error
      } finally {
        this.loading = false
      }
    },
    
    async logout() {
      try {
        await authAPI.logout()
      } catch (error) {
        // 静默处理服务端登出失败
      }
      this.user = null
      localStorage.removeItem('token')
      localStorage.removeItem('role')
    }
  }
})
