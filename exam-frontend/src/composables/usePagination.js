import { ref, readonly } from 'vue'

/**
 * 从后端响应中提取分页数据，兼容多种响应格式：
 * - { success: true, data: { records: [...], total: N } }
 * - { success: true, data: { content: [...], totalElements: N } }  (Spring Boot Page)
 * - { records: [...], total: N }  (直接返回，无 success 包装)
 * - { content: [...], totalElements: N }  (直接返回 Spring Boot Page)
 */
function extractPageData(response) {
  // 取出 data 层：如果有 success + data 则先解包
  let payload = response
  if (response && response.success && response.data !== undefined) {
    payload = response.data
  }

  if (!payload || typeof payload !== 'object') {
    return { records: [], total: 0 }
  }

  // 格式1: { records: [...], total: N }
  if (Array.isArray(payload.records)) {
    return {
      records: payload.records,
      total: Number(payload.total ?? 0)
    }
  }

  // 格式2: { content: [...], totalElements: N }  (Spring Boot Page)
  if (Array.isArray(payload.content)) {
    return {
      records: payload.content,
      total: Number(payload.totalElements ?? 0)
    }
  }

  // 兜底：如果 data 本身就是数组
  if (Array.isArray(payload)) {
    return { records: payload, total: payload.length }
  }

  return { records: [], total: 0 }
}

/**
 * 通用服务端分页 composable
 *
 * @param {Function} fetchFn - 请求函数，接收 { page, size, ...filters }，返回后端响应
 * @param {Object} options
 * @param {number}  [options.defaultSize=20]   - 每页条数默认值
 * @param {boolean} [options.immediate=true]    - 是否在创建时立即加载第一页
 * @param {Object}  [options.filters={}]        - 初始筛选条件
 * @returns {{
 *   data: import('vue').Ref<Array>,
 *   total: import('vue').Ref<number>,
 *   loading: import('vue').Ref<boolean>,
 *   currentPage: import('vue').Ref<number>,
 *   pageSize: import('vue').Ref<number>,
 *   filters: import('vue').Ref<Object>,
 *   refresh: () => Promise<void>,
 *   loadPage: (page: number) => Promise<void>,
 *   changeSize: (size: number) => Promise<void>,
 *   setFilters: (filters: Object) => Promise<void>,
 * }}
 */
export function usePagination(fetchFn, options = {}) {
  const {
    defaultSize = 20,
    immediate = true,
    filters: initialFilters = {}
  } = options

  // 响应式状态
  const data = ref([])
  const total = ref(0)
  const loading = ref(false)
  const currentPage = ref(1)
  const pageSize = ref(defaultSize)
  const filters = ref({ ...initialFilters })

  let lastError = null

  /**
   * 执行分页请求
   */
  async function _fetch() {
    loading.value = true
    try {
      const params = {
        page: currentPage.value,
        size: pageSize.value,
        ...filters.value
      }
      const response = await fetchFn(params)
      const { records, total: totalCount } = extractPageData(response)
      data.value = records
      total.value = totalCount
      lastError = null
    } catch (err) {
      lastError = err
      data.value = []
      total.value = 0
      throw err
    } finally {
      loading.value = false
    }
  }

  /**
   * 重新加载当前页
   */
  async function refresh() {
    await _fetch()
  }

  /**
   * 加载指定页
   * @param {number} page
   */
  async function loadPage(page) {
    currentPage.value = page
    await _fetch()
  }

  /**
   * 修改每页条数，并重置到第一页
   * @param {number} size
   */
  async function changeSize(size) {
    pageSize.value = size
    currentPage.value = 1
    await _fetch()
  }

  /**
   * 设置筛选条件，并重置到第一页
   * @param {Object} newFilters
   */
  async function setFilters(newFilters) {
    filters.value = { ...newFilters }
    currentPage.value = 1
    await _fetch()
  }

  // 自动加载
  if (immediate) {
    _fetch()
  }

  return {
    data,
    total: readonly(total),
    loading: readonly(loading),
    currentPage,
    pageSize,
    filters,
    refresh,
    loadPage,
    changeSize,
    setFilters
  }
}
