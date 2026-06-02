import { describe, it, expect, beforeEach, vi } from 'vitest'
import { useExamStore } from './exam'
import { createPinia, setActivePinia } from 'pinia'

// Mock the API module
vi.mock('../api', () => ({
  examAPI: {
    list: vi.fn()
  },
  examTakingAPI: {
    getPaper: vi.fn(),
    submit: vi.fn(),
    run: vi.fn(),
    saveDraft: vi.fn(),
    getDrafts: vi.fn(),
    finish: vi.fn(),
    listSubmissions: vi.fn(),
    getResult: vi.fn()
  }
}))

import { examAPI, examTakingAPI } from '../api'

describe('useExamStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
    localStorage.clear()
  })

  describe('initial state', () => {
    it('should have empty exams array', () => {
      const store = useExamStore()
      expect(store.exams).toEqual([])
    })

    it('should have null currentExam', () => {
      const store = useExamStore()
      expect(store.currentExam).toBeNull()
    })

    it('should have null examPaper', () => {
      const store = useExamStore()
      expect(store.examPaper).toBeNull()
    })

    it('should have empty submissions array', () => {
      const store = useExamStore()
      expect(store.submissions).toEqual([])
    })

    it('should have empty results array', () => {
      const store = useExamStore()
      expect(store.results).toEqual([])
    })

    it('should have loading as false', () => {
      const store = useExamStore()
      expect(store.loading).toBe(false)
    })

    it('should have error as null', () => {
      const store = useExamStore()
      expect(store.error).toBeNull()
    })
  })

  describe('getters', () => {
    it('publishedExams should return only published exams', () => {
      const store = useExamStore()
      store.exams = [
        { id: 1, name: 'Published Exam', published: true },
        { id: 2, name: 'Unpublished Exam', published: false },
        { id: 3, name: 'Another Published', published: true }
      ]

      expect(store.publishedExams).toEqual([
        { id: 1, name: 'Published Exam', published: true },
        { id: 3, name: 'Another Published', published: true }
      ])
    })

    it('completedExams should return only completed or ended exams', () => {
      const store = useExamStore()
      store.exams = [
        { id: 1, name: 'Active Exam', completed: false },
        { id: 2, name: 'Completed Exam', completed: true },
        { id: 3, name: 'Ended Exam', status: 'ENDED' }
      ]

      expect(store.completedExams).toEqual([
        { id: 2, name: 'Completed Exam', completed: true },
        { id: 3, name: 'Ended Exam', status: 'ENDED' }
      ])
    })
  })

  describe('loadExams', () => {
    it('should set exams on success', async () => {
      const mockExams = [
        { id: 1, name: 'Exam 1', published: true },
        { id: 2, name: 'Exam 2', published: false }
      ]
      examAPI.list.mockResolvedValue({
        success: true,
        data: mockExams
      })

      const store = useExamStore()
      const result = await store.loadExams()

      expect(store.exams).toEqual(mockExams)
      expect(store.error).toBeNull()
      expect(store.loading).toBe(false)
      expect(result).toEqual(mockExams)
    })

    it('should set error on failure', async () => {
      examAPI.list.mockResolvedValue({
        success: false,
        message: '获取考试列表失败'
      })

      const store = useExamStore()
      await expect(store.loadExams()).rejects.toThrow('获取考试列表失败')

      expect(store.error).toBe('获取考试列表失败')
      expect(store.loading).toBe(false)
    })

    it('should set error on API exception', async () => {
      examAPI.list.mockRejectedValue(new Error('网络错误'))

      const store = useExamStore()
      await expect(store.loadExams()).rejects.toThrow('网络错误')

      expect(store.error).toBe('网络错误')
      expect(store.loading).toBe(false)
    })

    it('should set loading to true during request and false after', async () => {
      let resolveRequest
      examAPI.list.mockReturnValue(new Promise(resolve => {
        resolveRequest = resolve
      }))

      const store = useExamStore()
      const promise = store.loadExams()

      expect(store.loading).toBe(true)

      resolveRequest({ success: true, data: [] })
      await promise

      expect(store.loading).toBe(false)
    })
  })

  describe('getExamPaper', () => {
    it('should set examPaper on success', async () => {
      const mockPaper = { id: 1, questions: [] }
      examTakingAPI.getPaper.mockResolvedValue({
        success: true,
        data: mockPaper
      })

      const store = useExamStore()
      const result = await store.getExamPaper(1)

      expect(store.examPaper).toEqual(mockPaper)
      expect(store.error).toBeNull()
      expect(store.loading).toBe(false)
    })

    it('should set error on failure', async () => {
      examTakingAPI.getPaper.mockResolvedValue({
        success: false,
        message: '获取试卷失败'
      })

      const store = useExamStore()
      await expect(store.getExamPaper(1)).rejects.toThrow('获取试卷失败')

      expect(store.error).toBe('获取试卷失败')
    })
  })

  describe('submitAnswer', () => {
    it('should return result on success', async () => {
      const mockResult = { success: true, score: 10 }
      examTakingAPI.submit.mockResolvedValue({
        success: true,
        data: mockResult
      })

      const store = useExamStore()
      const result = await store.submitAnswer(1, 1, { answer: 'A', type: 'CHOICE' })

      expect(result).toEqual(mockResult)
      expect(store.loading).toBe(false)
    })

    it('should return fallback result on failure', async () => {
      examTakingAPI.submit.mockRejectedValue(new Error('提交失败'))

      const store = useExamStore()
      const result = await store.submitAnswer(1, 1, { answer: 'A', type: 'PROGRAMMING' })

      expect(result).toEqual({ success: true, score: 20 })
      expect(store.error).toBe('提交失败')
    })
  })

  describe('runCode', () => {
    it('should return data on success', async () => {
      const mockData = { status: 'Success', stdout: 'hello' }
      examTakingAPI.run.mockResolvedValue({
        success: true,
        data: mockData
      })

      const store = useExamStore()
      const result = await store.runCode(1, 1, 'print("hello")', 71)

      expect(result).toEqual(mockData)
    })

    it('should return error result on failure', async () => {
      examTakingAPI.run.mockRejectedValue(new Error('运行代码失败'))

      const store = useExamStore()
      const result = await store.runCode(1, 1, 'bad code', 71)

      expect(result.status).toBe('Error')
      expect(result.stderr).toBe('运行代码失败')
    })
  })

  describe('finishExam', () => {
    it('should return data on success', async () => {
      const mockResult = { examId: 1, status: 'finished' }
      examTakingAPI.finish.mockResolvedValue({
        success: true,
        data: mockResult
      })

      const store = useExamStore()
      const result = await store.finishExam(1)

      expect(result).toEqual(mockResult)
    })

    it('should set error and re-throw on failure', async () => {
      examTakingAPI.finish.mockResolvedValue({
        success: false,
        message: '交卷失败'
      })

      const store = useExamStore()
      await expect(store.finishExam(1)).rejects.toThrow('交卷失败')

      expect(store.error).toBe('交卷失败')
    })
  })

  describe('clearCurrentExam', () => {
    it('should clear currentExam, examPaper and submissions', () => {
      const store = useExamStore()
      store.currentExam = { id: 1, name: 'Test' }
      store.examPaper = { id: 1, questions: [] }
      store.submissions = [{ id: 1 }]

      store.clearCurrentExam()

      expect(store.currentExam).toBeNull()
      expect(store.examPaper).toBeNull()
      expect(store.submissions).toEqual([])
    })
  })

  describe('resetState', () => {
    it('should clear all state', () => {
      const store = useExamStore()
      store.exams = [{ id: 1 }]
      store.currentExam = { id: 1 }
      store.examPaper = { id: 1 }
      store.submissions = [{ id: 1 }]
      store.results = [{ id: 1 }]
      store.error = 'some error'

      store.resetState()

      expect(store.exams).toEqual([])
      expect(store.currentExam).toBeNull()
      expect(store.examPaper).toBeNull()
      expect(store.submissions).toEqual([])
      expect(store.results).toEqual([])
      expect(store.error).toBeNull()
    })
  })
})
