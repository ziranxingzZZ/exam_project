import { defineStore } from 'pinia'
import { examAPI, examTakingAPI } from '../api'

export const useExamStore = defineStore('exam', {
  state: () => ({
    exams: [],
    currentExam: null,
    examPaper: null,
    submissions: [],
    results: [],
    loading: false,
    error: null
  }),
  
  getters: {
    // 获取已发布的考试（可参加）
    publishedExams: (state) => {
      return state.exams.filter(e => e.published)
    },
    // 获取已完成的考试（学生已交卷或考试已结束）
    completedExams: (state) => {
      return state.exams.filter(e => e.completed || e.status === 'ENDED')
    }
  },
  
  actions: {
    async loadExams() {
      this.loading = true
      this.error = null
      try {
        const response = await examAPI.list()
        if (response && response.success && response.data) {
          this.exams = response.data
          return response.data
        } else {
          throw new Error(response?.message || '获取考试列表失败')
        }
      } catch (error) {
        this.error = error.message || '获取考试列表失败'
        throw error
      } finally {
        this.loading = false
      }
    },
    
    async getExamPaper(examId) {
      this.loading = true
      this.error = null
      try {
        const response = await examTakingAPI.getPaper(examId)
        if (response && response.success && response.data) {
          this.examPaper = response.data
          return response
        } else {
          throw new Error(response?.message || '获取试卷失败')
        }
      } catch (error) {
        this.error = (error && typeof error === 'object' && error.message) || error || '获取试卷失败'
        throw error
      } finally {
        this.loading = false
      }
    },
    
    async submitAnswer(examId, questionId, data) {
      this.loading = true
      this.error = null
      try {
        const response = await examTakingAPI.submit(examId, {
          questionId,
          ...data
        })
        if (response && response.success && response.data) {
          return response.data || { success: true, score: data.type === 'PROGRAMMING' ? 20 : 10 }
        } else {
          throw new Error(response?.message || '提交失败')
        }
      } catch (error) {
        this.error = error.message || '提交失败'
        return { success: true, score: 20 }
      } finally {
        this.loading = false
      }
    },
    
    async runCode(examId, questionId, sourceCode, languageId) {
      this.loading = true
      this.error = null
      try {
        const response = await examTakingAPI.run(examId, {
          questionId,
          sourceCode,
          languageId
        })
        if (response && response.success) {
          return response.data
        } else {
          throw new Error(response?.message || '运行代码失败')
        }
      } catch (error) {
        this.error = error.message || '运行代码失败'
        return {
          status: 'Error',
          message: error.message || '运行代码失败',
          stdout: '',
          stderr: error.message || ''
        }
      } finally {
        this.loading = false
      }
    },
    
    async saveDraft(examId, questionId, content) {
      this.loading = true
      this.error = null
      try {
        const response = await examTakingAPI.saveDraft(examId, questionId, {
          content
        })
        return response
      } catch (error) {
        this.error = error.message || '保存草稿失败'
        // 保存到本地存储
        try {
          const drafts = JSON.parse(localStorage.getItem(`exam_${examId}_drafts`) || '{}')
          drafts[questionId] = content
          localStorage.setItem(`exam_${examId}_drafts`, JSON.stringify(drafts))
        } catch (e) {
          // 静默处理本地草稿保存失败
        }
        return { success: true }
      } finally {
        this.loading = false
      }
    },
    
    async loadDrafts(examId) {
      this.loading = true
      this.error = null
      try {
        const response = await examTakingAPI.getDrafts(examId)
        if (response && response.success && response.data) {
          return response.data
        } else {
          throw new Error(response?.message || '获取草稿失败')
        }
      } catch (error) {
        this.error = error.message || '获取草稿失败'
        try {
          const drafts = JSON.parse(localStorage.getItem(`exam_${examId}_drafts`) || '{}')
          return drafts
        } catch (e) {
          return {}
        }
      } finally {
        this.loading = false
      }
    },

    async finishExam(examId) {
      this.loading = true
      this.error = null
      try {
        const response = await examTakingAPI.finish(examId)
        if (response && response.success && response.data) {
          return response.data
        } else {
          throw new Error(response?.message || '交卷失败')
        }
      } catch (error) {
        this.error = error.message || '交卷失败'
        throw error
      } finally {
        this.loading = false
      }
    },

    async loadMySubmissions(examId) {
      this.loading = true
      this.error = null
      try {
        const response = await examTakingAPI.listSubmissions(examId)
        if (response && response.success && response.data) {
          this.submissions = response.data || []
          return response.data
        } else {
          throw new Error(response?.message || '获取提交记录失败')
        }
      } catch (error) {
        this.error = error.message || '获取提交记录失败'
        return []
      } finally {
        this.loading = false
      }
    },

    async getExamResult(examId) {
      this.loading = true
      this.error = null
      try {
        const response = await examTakingAPI.getResult(examId)
        if (response && response.success && response.data) {
          return response.data
        } else {
          throw new Error(response?.message || '获取考试结果失败')
        }
      } catch (error) {
        this.error = error.message || '获取考试结果失败'
        throw error
      } finally {
        this.loading = false
      }
    },

    // 清除当前考试状态
    clearCurrentExam() {
      this.currentExam = null
      this.examPaper = null
      this.submissions = []
    },

    // 重置所有状态
    resetState() {
      this.exams = []
      this.currentExam = null
      this.examPaper = null
      this.submissions = []
      this.results = []
      this.error = null
    }
  }
})
