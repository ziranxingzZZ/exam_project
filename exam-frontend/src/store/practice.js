import { defineStore } from 'pinia'
import { practiceAPI } from '../api'

export const usePracticeStore = defineStore('practice', {
  state: () => ({
    questions: [],
    completedQuestions: [],
    drafts: {}, // 代码草稿
    submissions: [],
    loading: false,
    error: null
  }),

  getters: {
    // 获取已完成题目的数量
    completedCount: (state) => state.completedQuestions.length,

    // 获取指定题目的草稿
    getDraft: (state) => (questionId) => {
      return state.drafts[questionId] || null
    },

    // 检查题目是否已完成
    isCompleted: (state) => (questionId) => {
      return state.completedQuestions.includes(questionId)
    }
  },

  actions: {
    // 加载题目列表
    async loadQuestions({ keyword = '', difficulty = '', type = '' } = {}) {
      this.loading = true
      this.error = null
      try {
        const response = await practiceAPI.listQuestions({ keyword, difficulty, type })
        if (response && response.success && response.data) {
          this.questions = response.data
          // 从服务端或本地存储恢复完成状态
          await this.loadCompletedQuestions()
        } else {
          throw new Error(response?.message || '获取题目列表失败')
        }
      } catch (error) {
        this.error = error.message || '获取题目列表失败'
        throw error
      } finally {
        this.loading = false
      }
    },

    // 获取题目详情
    async getQuestionDetail(questionId) {
      this.loading = true
      this.error = null
      try {
        const response = await practiceAPI.getQuestion(questionId)
        if (response && response.success && response.data) {
          return response.data
        } else {
          throw new Error(response?.message || '获取题目详情失败')
        }
      } catch (error) {
        this.error = error.message || '获取题目详情失败'
        throw error
      } finally {
        this.loading = false
      }
    },

    // 运行代码（测试）
    async runCode({ questionId, sourceCode, languageId, input }) {
      this.loading = true
      this.error = null
      try {
        const response = await practiceAPI.runCode({
          questionId,
          sourceCode,
          languageId,
          input
        })

        if (response && response.success && response.data) {
          return response.data
        } else {
          throw new Error(response?.message || '运行代码失败')
        }
      } catch (error) {
        this.error = error.message || '运行代码失败'
        return {
          success: false,
          status: 'Error',
          message: error.message || '运行代码失败'
        }
      } finally {
        this.loading = false
      }
    },

    // 提交代码
    async submitCode({ questionId, sourceCode, languageId }) {
      this.loading = true
      this.error = null
      try {
        const response = await practiceAPI.submitCode({
          questionId,
          sourceCode,
          languageId
        })

        if (response && response.success && response.data) {
          this.submissions.unshift({
            questionId,
            sourceCode,
            languageId,
            status: response.data.status || 'Submitted',
            score: response.data.score || 0,
            submitTime: new Date().toISOString()
          })
          return response.data
        } else {
          throw new Error(response?.message || '提交代码失败')
        }
      } catch (error) {
        this.error = error.message || '提交代码失败'
        throw error
      } finally {
        this.loading = false
      }
    },

    // 提交选择题答案
    async submitChoice({ questionId, answer }) {
      this.loading = true
      this.error = null
      try {
        const response = await practiceAPI.submitChoice({
          questionId,
          answer
        })

        if (response && response.success && response.data) {
          this.submissions.unshift({
            questionId,
            answer,
            status: response.data.correct ? 'Correct' : 'Wrong',
            submitTime: new Date().toISOString()
          })
          return response.data
        } else {
          throw new Error(response?.message || '提交答案失败')
        }
      } catch (error) {
        this.error = error.message || '提交答案失败'
        return { success: false, correct: false }
      } finally {
        this.loading = false
      }
    },

    // 保存代码草稿
    saveDraft(questionId, content, languageId) {
      this.drafts[questionId] = content
      // 立即保存到 localStorage（保证响应速度）
      try {
        const drafts = JSON.parse(localStorage.getItem('practice_drafts') || '{}')
        drafts[questionId] = content
        localStorage.setItem('practice_drafts', JSON.stringify(drafts))
      } catch (e) {
        // 静默处理草稿保存失败
      }
      // 后台同步到服务器
      practiceAPI.saveDraft(questionId, { content, languageId }).catch(() => {
        // 静默处理服务器同步失败
      })
    },

    // 加载草稿
    async loadDrafts() {
      try {
        // 优先从服务器加载
        const response = await practiceAPI.listDrafts()
        if (response && response.success && response.data) {
          // 后端返回 Map<Long, String>（questionId -> content），转为前端格式
          const serverDrafts = response.data
          for (const [questionId, content] of Object.entries(serverDrafts)) {
            this.drafts[questionId] = content
          }
          // 同步到 localStorage
          try {
            localStorage.setItem('practice_drafts', JSON.stringify(this.drafts))
          } catch (e) {
            // 静默处理
          }
        } else {
          throw new Error('服务器返回异常')
        }
      } catch (e) {
        // 服务器加载失败，回退到 localStorage
        try {
          const drafts = JSON.parse(localStorage.getItem('practice_drafts') || '{}')
          this.drafts = drafts
        } catch (e2) {
          // 静默处理草稿加载失败
        }
      }
    },

    // 标记题目为已完成
    async markCompleted(questionId) {
      if (!this.completedQuestions.includes(questionId)) {
        this.completedQuestions.push(questionId)
        this.saveCompletedToStorage()
      }
      // 后台同步到服务器
      practiceAPI.markCompleted(questionId).catch(() => {
        // 静默处理服务器同步失败
      })
    },

    // 取消完成标记
    async unmarkCompleted(questionId) {
      const index = this.completedQuestions.indexOf(questionId)
      if (index > -1) {
        this.completedQuestions.splice(index, 1)
        this.saveCompletedToStorage()
      }
      // 后台同步到服务器
      practiceAPI.unmarkCompleted(questionId).catch(() => {
        // 静默处理服务器同步失败
      })
    },

    // 保存完成状态到本地存储
    saveCompletedToStorage() {
      try {
        localStorage.setItem('practice_completed', JSON.stringify(this.completedQuestions))
      } catch (e) {
        // 静默处理完成状态保存失败
      }
    },

    // 从服务端或本地存储加载完成状态
    async loadCompletedQuestions() {
      try {
        // 优先从服务器加载
        const response = await practiceAPI.getCompletedQuestions()
        if (response && response.success && response.data) {
          this.completedQuestions = response.data
          // 同步到 localStorage
          try {
            localStorage.setItem('practice_completed', JSON.stringify(this.completedQuestions))
          } catch (e) {
            // 静默处理
          }
        } else {
          throw new Error('服务器返回异常')
        }
      } catch (e) {
        // 服务器加载失败，回退到 localStorage
        try {
          const completed = JSON.parse(localStorage.getItem('practice_completed') || '[]')
          this.completedQuestions = completed
        } catch (e2) {
          this.completedQuestions = []
        }
      }
    },

    // 获取提交记录
    async loadSubmissions(questionId) {
      try {
        const response = await practiceAPI.getSubmissions(questionId)
        if (response && response.success && response.data) {
          return response.data
        }
        return []
      } catch (e) {
        // 服务器加载失败，回退到本地内存
        return this.submissions.filter(s => s.questionId === questionId)
      }
    },

    // 清空所有数据
    clearAll() {
      this.questions = []
      this.completedQuestions = []
      this.drafts = {}
      this.submissions = []
      localStorage.removeItem('practice_completed')
      localStorage.removeItem('practice_drafts')
    }
  }
})
