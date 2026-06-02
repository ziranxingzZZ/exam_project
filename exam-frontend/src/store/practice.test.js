import { describe, it, expect, beforeEach, vi } from 'vitest'
import { usePracticeStore } from './practice'
import { createPinia, setActivePinia } from 'pinia'

// Mock the API module
vi.mock('../api', () => ({
  practiceAPI: {
    listQuestions: vi.fn(),
    getQuestion: vi.fn(),
    runCode: vi.fn(),
    submitCode: vi.fn(),
    submitChoice: vi.fn(),
    saveDraft: vi.fn().mockResolvedValue({ success: true }),
    listDrafts: vi.fn(),
    markCompleted: vi.fn().mockResolvedValue({ success: true }),
    unmarkCompleted: vi.fn().mockResolvedValue({ success: true }),
    getCompletedQuestions: vi.fn(),
    getSubmissions: vi.fn()
  }
}))

import { practiceAPI } from '../api'

describe('usePracticeStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
    localStorage.clear()
  })

  describe('initial state', () => {
    it('should have empty questions array', () => {
      const store = usePracticeStore()
      expect(store.questions).toEqual([])
    })

    it('should have empty completedQuestions array', () => {
      const store = usePracticeStore()
      expect(store.completedQuestions).toEqual([])
    })

    it('should have empty drafts object', () => {
      const store = usePracticeStore()
      expect(store.drafts).toEqual({})
    })

    it('should have empty submissions array', () => {
      const store = usePracticeStore()
      expect(store.submissions).toEqual([])
    })

    it('should have loading as false', () => {
      const store = usePracticeStore()
      expect(store.loading).toBe(false)
    })

    it('should have error as null', () => {
      const store = usePracticeStore()
      expect(store.error).toBeNull()
    })
  })

  describe('getters', () => {
    it('completedCount should return number of completed questions', () => {
      const store = usePracticeStore()
      store.completedQuestions = [1, 2, 3]
      expect(store.completedCount).toBe(3)
    })

    it('completedCount should return 0 when no completed questions', () => {
      const store = usePracticeStore()
      expect(store.completedCount).toBe(0)
    })

    it('getDraft should return draft for a question', () => {
      const store = usePracticeStore()
      store.drafts = { 1: 'console.log("hello")', 2: 'print("world")' }
      expect(store.getDraft(1)).toBe('console.log("hello")')
    })

    it('getDraft should return null when no draft exists', () => {
      const store = usePracticeStore()
      store.drafts = {}
      expect(store.getDraft(999)).toBeNull()
    })

    it('isCompleted should return true for completed question', () => {
      const store = usePracticeStore()
      store.completedQuestions = [1, 2, 3]
      expect(store.isCompleted(2)).toBe(true)
    })

    it('isCompleted should return false for non-completed question', () => {
      const store = usePracticeStore()
      store.completedQuestions = [1, 3]
      expect(store.isCompleted(2)).toBe(false)
    })
  })

  describe('loadQuestions', () => {
    it('should set questions on success', async () => {
      const mockQuestions = [
        { id: 1, title: 'Question 1' },
        { id: 2, title: 'Question 2' }
      ]
      practiceAPI.listQuestions.mockResolvedValue({
        success: true,
        data: mockQuestions
      })

      const store = usePracticeStore()
      const result = await store.loadQuestions()

      expect(store.questions).toEqual(mockQuestions)
      expect(store.error).toBeNull()
      expect(store.loading).toBe(false)
    })

    it('should set error on failure', async () => {
      practiceAPI.listQuestions.mockResolvedValue({
        success: false,
        message: '获取题目列表失败'
      })

      const store = usePracticeStore()
      await expect(store.loadQuestions()).rejects.toThrow('获取题目列表失败')

      expect(store.error).toBe('获取题目列表失败')
      expect(store.loading).toBe(false)
    })

    it('should set error on API exception', async () => {
      practiceAPI.listQuestions.mockRejectedValue(new Error('网络错误'))

      const store = usePracticeStore()
      await expect(store.loadQuestions()).rejects.toThrow('网络错误')

      expect(store.error).toBe('网络错误')
    })
  })

  describe('getQuestionDetail', () => {
    it('should return question detail on success', async () => {
      const mockDetail = { id: 1, title: 'Detail', content: 'Solve this' }
      practiceAPI.getQuestion.mockResolvedValue({
        success: true,
        data: mockDetail
      })

      const store = usePracticeStore()
      const result = await store.getQuestionDetail(1)

      expect(result).toEqual(mockDetail)
      expect(store.loading).toBe(false)
    })

    it('should set error on failure', async () => {
      practiceAPI.getQuestion.mockResolvedValue({
        success: false,
        message: '获取题目详情失败'
      })

      const store = usePracticeStore()
      await expect(store.getQuestionDetail(1)).rejects.toThrow('获取题目详情失败')

      expect(store.error).toBe('获取题目详情失败')
    })
  })

  describe('runCode', () => {
    it('should return data on success', async () => {
      const mockData = { status: 'Success', stdout: 'hello' }
      practiceAPI.runCode.mockResolvedValue({
        success: true,
        data: mockData
      })

      const store = usePracticeStore()
      const result = await store.runCode({
        questionId: 1,
        sourceCode: 'print("hello")',
        languageId: 71,
        input: ''
      })

      expect(result).toEqual(mockData)
    })

    it('should return error result on failure', async () => {
      practiceAPI.runCode.mockRejectedValue(new Error('运行代码失败'))

      const store = usePracticeStore()
      const result = await store.runCode({
        questionId: 1,
        sourceCode: 'bad code',
        languageId: 71,
        input: ''
      })

      expect(result.success).toBe(false)
      expect(result.status).toBe('Error')
    })
  })

  describe('submitCode', () => {
    it('should add submission on success', async () => {
      practiceAPI.submitCode.mockResolvedValue({
        success: true,
        data: { status: 'Accepted', score: 100 }
      })

      const store = usePracticeStore()
      const result = await store.submitCode({
        questionId: 1,
        sourceCode: 'print("hello")',
        languageId: 71
      })

      expect(result).toEqual({ status: 'Accepted', score: 100 })
      expect(store.submissions).toHaveLength(1)
      expect(store.submissions[0].questionId).toBe(1)
      expect(store.submissions[0].status).toBe('Accepted')
      expect(store.submissions[0].score).toBe(100)
    })

    it('should set error on failure', async () => {
      practiceAPI.submitCode.mockResolvedValue({
        success: false,
        message: '提交代码失败'
      })

      const store = usePracticeStore()
      await expect(store.submitCode({
        questionId: 1,
        sourceCode: 'bad',
        languageId: 71
      })).rejects.toThrow('提交代码失败')

      expect(store.error).toBe('提交代码失败')
    })
  })

  describe('submitChoice', () => {
    it('should add correct submission on success', async () => {
      practiceAPI.submitChoice.mockResolvedValue({
        success: true,
        data: { correct: true }
      })

      const store = usePracticeStore()
      const result = await store.submitChoice({ questionId: 1, answer: 'A' })

      expect(result).toEqual({ correct: true })
      expect(store.submissions[0].status).toBe('Correct')
    })

    it('should add wrong submission on wrong answer', async () => {
      practiceAPI.submitChoice.mockResolvedValue({
        success: true,
        data: { correct: false }
      })

      const store = usePracticeStore()
      const result = await store.submitChoice({ questionId: 1, answer: 'B' })

      expect(result).toEqual({ correct: false })
      expect(store.submissions[0].status).toBe('Wrong')
    })

    it('should return fallback on failure', async () => {
      practiceAPI.submitChoice.mockRejectedValue(new Error('提交答案失败'))

      const store = usePracticeStore()
      const result = await store.submitChoice({ questionId: 1, answer: 'A' })

      expect(result).toEqual({ success: false, correct: false })
    })
  })

  describe('saveDraft', () => {
    it('should save draft to state', () => {
      const store = usePracticeStore()
      store.saveDraft(1, 'console.log("hello")')

      expect(store.drafts[1]).toBe('console.log("hello")')
    })

    it('should save draft to localStorage', () => {
      const store = usePracticeStore()
      store.saveDraft(1, 'console.log("hello")')

      const saved = JSON.parse(localStorage.getItem('practice_drafts'))
      expect(saved[1]).toBe('console.log("hello")')
    })

    it('should overwrite existing draft', () => {
      const store = usePracticeStore()
      store.saveDraft(1, 'old code')
      store.saveDraft(1, 'new code')

      expect(store.drafts[1]).toBe('new code')
    })
  })

  describe('loadDrafts', () => {
    it('should load drafts from server on success', async () => {
      practiceAPI.listDrafts.mockResolvedValue({
        success: true,
        data: { 1: 'code1', 2: 'code2' }
      })

      const store = usePracticeStore()
      await store.loadDrafts()

      expect(store.drafts).toEqual({ 1: 'code1', 2: 'code2' })
    })

    it('should fall back to localStorage when server fails', async () => {
      practiceAPI.listDrafts.mockRejectedValue(new Error('Server error'))
      localStorage.setItem('practice_drafts', JSON.stringify({ 1: 'code1', 2: 'code2' }))

      const store = usePracticeStore()
      await store.loadDrafts()

      expect(store.drafts).toEqual({ 1: 'code1', 2: 'code2' })
    })

    it('should handle missing data gracefully', async () => {
      practiceAPI.listDrafts.mockRejectedValue(new Error('Server error'))

      const store = usePracticeStore()
      await store.loadDrafts()

      expect(store.drafts).toEqual({})
    })
  })

  describe('markCompleted', () => {
    it('should add question to completedQuestions', async () => {
      const store = usePracticeStore()
      await store.markCompleted(1)

      expect(store.completedQuestions).toContain(1)
    })

    it('should not add duplicate question', async () => {
      const store = usePracticeStore()
      store.completedQuestions = [1]
      await store.markCompleted(1)

      expect(store.completedQuestions.filter(id => id === 1)).toHaveLength(1)
    })

    it('should save to localStorage', async () => {
      const store = usePracticeStore()
      await store.markCompleted(5)

      const saved = JSON.parse(localStorage.getItem('practice_completed'))
      expect(saved).toContain(5)
    })
  })

  describe('unmarkCompleted', () => {
    it('should remove question from completedQuestions', async () => {
      const store = usePracticeStore()
      store.completedQuestions = [1, 2, 3]
      await store.unmarkCompleted(2)

      expect(store.completedQuestions).toEqual([1, 3])
    })

    it('should handle question not in list', async () => {
      const store = usePracticeStore()
      store.completedQuestions = [1, 3]
      await store.unmarkCompleted(2)

      expect(store.completedQuestions).toEqual([1, 3])
    })
  })

  describe('loadSubmissions', () => {
    it('should return submissions from API on success', async () => {
      const mockSubmissions = [
        { questionId: 1, status: 'Accepted' },
        { questionId: 1, status: 'Wrong' }
      ]
      practiceAPI.getSubmissions.mockResolvedValue({
        success: true,
        data: mockSubmissions
      })

      const store = usePracticeStore()
      const result = await store.loadSubmissions(1)

      expect(result).toEqual(mockSubmissions)
    })

    it('should fall back to local submissions when API fails', async () => {
      practiceAPI.getSubmissions.mockRejectedValue(new Error('Server error'))

      const store = usePracticeStore()
      store.submissions = [
        { questionId: 1, status: 'Accepted' },
        { questionId: 2, status: 'Wrong' },
        { questionId: 1, status: 'Wrong' }
      ]

      const result = await store.loadSubmissions(1)
      expect(result).toHaveLength(2)
      expect(result.every(s => s.questionId === 1)).toBe(true)
    })
  })

  describe('clearAll', () => {
    it('should clear all state', () => {
      const store = usePracticeStore()
      store.questions = [{ id: 1 }]
      store.completedQuestions = [1, 2]
      store.drafts = { 1: 'code' }
      store.submissions = [{ id: 1 }]
      localStorage.setItem('practice_completed', '[1,2]')
      localStorage.setItem('practice_drafts', '{"1":"code"}')

      store.clearAll()

      expect(store.questions).toEqual([])
      expect(store.completedQuestions).toEqual([])
      expect(store.drafts).toEqual({})
      expect(store.submissions).toEqual([])
      expect(localStorage.getItem('practice_completed')).toBeNull()
      expect(localStorage.getItem('practice_drafts')).toBeNull()
    })
  })
})
