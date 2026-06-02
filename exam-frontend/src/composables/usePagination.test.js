import { describe, it, expect, vi, beforeEach } from 'vitest'
import { usePagination } from './usePagination'

describe('usePagination', () => {
  let mockFetchFn

  beforeEach(() => {
    mockFetchFn = vi.fn().mockResolvedValue({
      success: true,
      data: {
        records: [{ id: 1 }, { id: 2 }],
        total: 50
      }
    })
  })

  describe('initial state', () => {
    it('should have default pagination state', async () => {
      mockFetchFn.mockResolvedValue({
        success: true,
        data: { records: [], total: 0 }
      })

      const { data, total, loading, currentPage, pageSize } = usePagination(mockFetchFn, {
        immediate: false
      })

      expect(data.value).toEqual([])
      expect(total.value).toBe(0)
      expect(loading.value).toBe(false)
      expect(currentPage.value).toBe(1)
      expect(pageSize.value).toBe(20)
    })

    it('should use custom defaultSize when provided', () => {
      const { pageSize } = usePagination(mockFetchFn, {
        immediate: false,
        defaultSize: 10
      })

      expect(pageSize.value).toBe(10)
    })

    it('should auto-fetch when immediate is true', async () => {
      const { data, total } = usePagination(mockFetchFn, { immediate: true })

      // Wait for the async fetch to complete
      await vi.waitFor(() => {
        expect(mockFetchFn).toHaveBeenCalledTimes(1)
      })

      expect(data.value).toEqual([{ id: 1 }, { id: 2 }])
      expect(total.value).toBe(50)
    })

    it('should not auto-fetch when immediate is false', () => {
      usePagination(mockFetchFn, { immediate: false })

      expect(mockFetchFn).not.toHaveBeenCalled()
    })
  })

  describe('loadPage', () => {
    it('should update current page and fetch data', async () => {
      const { currentPage, loadPage } = usePagination(mockFetchFn, { immediate: false })

      await loadPage(3)

      expect(currentPage.value).toBe(3)
      expect(mockFetchFn).toHaveBeenCalledWith({
        page: 3,
        size: 20
      })
    })

    it('should pass filters along with page params', async () => {
      const { loadPage, setFilters } = usePagination(mockFetchFn, {
        immediate: false,
        filters: { keyword: 'test' }
      })

      await setFilters({ keyword: 'hello' })
      await loadPage(2)

      expect(mockFetchFn).toHaveBeenLastCalledWith({
        page: 2,
        size: 20,
        keyword: 'hello'
      })
    })
  })

  describe('changeSize', () => {
    it('should update page size and reset to page 1', async () => {
      const { currentPage, pageSize, changeSize } = usePagination(mockFetchFn, {
        immediate: false
      })

      // First go to page 3
      await usePagination(mockFetchFn, { immediate: false }).loadPage?.(3)

      await changeSize(50)

      expect(pageSize.value).toBe(50)
      expect(currentPage.value).toBe(1)
      expect(mockFetchFn).toHaveBeenCalledWith({
        page: 1,
        size: 50
      })
    })
  })

  describe('setFilters', () => {
    it('should update filters and reset to page 1', async () => {
      const { currentPage, filters, setFilters } = usePagination(mockFetchFn, {
        immediate: false,
        filters: { status: 'active' }
      })

      await setFilters({ status: 'inactive', keyword: 'search' })

      expect(filters.value).toEqual({ status: 'inactive', keyword: 'search' })
      expect(currentPage.value).toBe(1)
      expect(mockFetchFn).toHaveBeenCalledWith({
        page: 1,
        size: 20,
        status: 'inactive',
        keyword: 'search'
      })
    })
  })

  describe('refresh', () => {
    it('should re-fetch with current params', async () => {
      const { loadPage, refresh } = usePagination(mockFetchFn, { immediate: false })

      await loadPage(2)
      mockFetchFn.mockClear()

      await refresh()

      expect(mockFetchFn).toHaveBeenCalledWith({
        page: 2,
        size: 20
      })
    })
  })

  describe('error handling', () => {
    it('should clear data and re-throw on fetch error', async () => {
      mockFetchFn.mockRejectedValue(new Error('Network error'))

      const { data, total, loadPage } = usePagination(mockFetchFn, { immediate: false })

      await expect(loadPage(1)).rejects.toThrow('Network error')
      expect(data.value).toEqual([])
      expect(total.value).toBe(0)
    })
  })

  describe('response format handling', () => {
    it('should handle { records, total } format', async () => {
      mockFetchFn.mockResolvedValue({
        success: true,
        data: { records: [{ id: 1 }], total: 10 }
      })

      const { data, total, loadPage } = usePagination(mockFetchFn, { immediate: false })
      await loadPage(1)

      expect(data.value).toEqual([{ id: 1 }])
      expect(total.value).toBe(10)
    })

    it('should handle Spring Boot Page { content, totalElements } format', async () => {
      mockFetchFn.mockResolvedValue({
        success: true,
        data: { content: [{ id: 2 }], totalElements: 25 }
      })

      const { data, total, loadPage } = usePagination(mockFetchFn, { immediate: false })
      await loadPage(1)

      expect(data.value).toEqual([{ id: 2 }])
      expect(total.value).toBe(25)
    })

    it('should handle direct { records, total } without success wrapper', async () => {
      mockFetchFn.mockResolvedValue({
        records: [{ id: 3 }],
        total: 5
      })

      const { data, total, loadPage } = usePagination(mockFetchFn, { immediate: false })
      await loadPage(1)

      expect(data.value).toEqual([{ id: 3 }])
      expect(total.value).toBe(5)
    })

    it('should handle array response', async () => {
      mockFetchFn.mockResolvedValue([{ id: 4 }, { id: 5 }])

      const { data, total, loadPage } = usePagination(mockFetchFn, { immediate: false })
      await loadPage(1)

      expect(data.value).toEqual([{ id: 4 }, { id: 5 }])
      expect(total.value).toBe(2)
    })
  })
})
