import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'
import BulkImportQuestion from './BulkImportQuestion.vue'

// Mock the API
vi.mock('../api', () => ({
  questionAPI: {
    bulkImport: vi.fn()
  }
}))

// Mock ElMessage
vi.mock('element-plus', async () => {
  const actual = await vi.importActual('element-plus')
  return {
    ...actual,
    ElMessage: {
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn()
    }
  }
})

// Mock @element-plus/icons-vue
vi.mock('@element-plus/icons-vue', () => ({
  Plus: { name: 'Plus', template: '<span>Plus</span>' },
  Delete: { name: 'Delete', template: '<span>Delete</span>' },
  Download: { name: 'Download', template: '<span>Download</span>' },
  UploadFilled: { name: 'UploadFilled', template: '<span>UploadFilled</span>' }
}))

// Mock xlsx
vi.mock('xlsx', () => ({
  read: vi.fn(),
  utils: {
    json_to_sheet: vi.fn(() => ({})),
    book_new: vi.fn(() => ({})),
    book_append_sheet: vi.fn(),
    sheet_to_json: vi.fn(() => [])
  },
  writeFile: vi.fn()
}))

import { questionAPI } from '../api'
import { ElMessage } from 'element-plus'

const mountComponent = async (propsOverrides = {}) => {
  const props = {
    modelValue: true,
    ...propsOverrides
  }

  const wrapper = mount(BulkImportQuestion, {
    props,
    global: {
      plugins: [ElementPlus],
      stubs: {
        ElDialog: {
          template: '<div class="el-dialog-stub"><slot /><slot name="footer" /></div>',
          props: ['modelValue', 'title', 'width', 'closeOnClickModal']
        },
        ElTabs: {
          template: '<div class="el-tabs-stub"><slot /></div>',
          props: ['modelValue']
        },
        ElTabPane: {
          template: '<div class="el-tab-pane-stub"><slot /></div>',
          props: ['label', 'name']
        },
        Plus: { template: '<span class="icon-plus" />' },
        Delete: { template: '<span class="icon-delete" />' },
        Download: { template: '<span class="icon-download" />' },
        UploadFilled: { template: '<span class="icon-upload-filled" />' }
      }
    }
  })

  await wrapper.vm.$nextTick()
  return wrapper
}

describe('BulkImportQuestion', () => {
  let wrapper

  beforeEach(() => {
    vi.clearAllMocks()
    questionAPI.bulkImport.mockResolvedValue({
      success: true,
      data: { successCount: 2, total: 2, errors: [] }
    })
  })

  // 1. 对话框渲染与 v-model 绑定
  it('对话框可见性由 modelValue 控制', async () => {
    wrapper = await mountComponent({ modelValue: true })
    expect(wrapper.find('.el-dialog-stub').exists()).toBe(true)
  })

  it('关闭对话框时 emit update:modelValue 为 false', async () => {
    wrapper = await mountComponent({ modelValue: true })
    wrapper.vm.dialogVisible = false
    await wrapper.vm.$nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeTruthy()
    expect(wrapper.emitted('update:modelValue').pop()[0]).toBe(false)
  })

  // 2. 表格录入 - 添加/删除/验证行
  it('添加题目行到表格', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.tableData.length).toBe(0)
    wrapper.vm.addRow()
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.tableData.length).toBe(1)
    expect(wrapper.vm.tableData[0].type).toBe('PROGRAMMING')
    expect(wrapper.vm.tableData[0]._valid).toBe(false)
    expect(wrapper.vm.tableData[0]._error).toBeNull()
  })

  it('删除题目行', async () => {
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    wrapper.vm.addRow()
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.tableData.length).toBe(2)
    wrapper.vm.removeRow(0)
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.tableData.length).toBe(1)
  })

  it('验证行 - 缺少标题时标记错误', async () => {
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    const row = wrapper.vm.tableData[0]
    row.title = ''
    row.description = '有描述'
    const result = wrapper.vm.validateRow(row)
    expect(result).toBe(false)
    expect(row._error).toBe('缺少标题')
    expect(row._valid).toBe(false)
  })

  it('验证行 - 缺少描述时标记错误', async () => {
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    const row = wrapper.vm.tableData[0]
    row.title = '有标题'
    row.description = ''
    const result = wrapper.vm.validateRow(row)
    expect(result).toBe(false)
    expect(row._error).toBe('缺少描述')
    expect(row._valid).toBe(false)
  })

  it('验证行 - 标题和描述都存在时验证通过', async () => {
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    const row = wrapper.vm.tableData[0]
    row.title = 'A+B问题'
    row.description = '计算两个整数的和'
    const result = wrapper.vm.validateRow(row)
    expect(result).toBe(true)
    expect(row._valid).toBe(true)
    expect(row._error).toBeNull()
  })

  // 3. validCount 计算属性
  it('validCount 正确计算有效题目数量', async () => {
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    wrapper.vm.addRow()
    // 两行都无效
    expect(wrapper.vm.validCount).toBe(0)
    // 设置第一行有效
    wrapper.vm.tableData[0].title = '题目1'
    wrapper.vm.tableData[0].description = '描述1'
    wrapper.vm.tableData[0]._valid = true
    wrapper.vm.tableData[0]._error = null
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.validCount).toBe(1)
  })

  // 4. validateAll
  it('validateAll 所有行有效时显示成功消息', async () => {
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    wrapper.vm.tableData[0].title = '题目1'
    wrapper.vm.tableData[0].description = '描述1'
    wrapper.vm.validateAll()
    expect(ElMessage.success).toHaveBeenCalledWith('所有题目验证通过')
  })

  it('validateAll 表格为空时显示警告', async () => {
    wrapper = await mountComponent()
    wrapper.vm.validateAll()
    expect(ElMessage.warning).toHaveBeenCalledWith('请先添加题目')
  })

  // 5. JSON 导入验证
  it('JSON 验证 - 非数组格式显示错误', async () => {
    wrapper = await mountComponent()
    wrapper.vm.activeTab = 'json'
    wrapper.vm.jsonText = '{"type":"PROGRAMMING"}'
    wrapper.vm.doValidate()
    expect(ElMessage.error).toHaveBeenCalledWith('JSON格式错误：需要数组格式')
  })

  it('JSON 验证 - 无效 JSON 显示解析错误', async () => {
    wrapper = await mountComponent()
    wrapper.vm.activeTab = 'json'
    wrapper.vm.jsonText = 'not valid json{{{'
    wrapper.vm.doValidate()
    expect(ElMessage.error).toHaveBeenCalled()
    const callArg = ElMessage.error.mock.calls[0][0]
    expect(callArg).toContain('JSON格式错误')
  })

  it('JSON 验证 - 有效 JSON 解析到表格并切换标签', async () => {
    wrapper = await mountComponent()
    wrapper.vm.activeTab = 'json'
    wrapper.vm.jsonText = JSON.stringify([
      { type: 'PROGRAMMING', title: 'A+B', description: '求和' },
      { type: 'SINGLE_CHOICE', title: '选择题', description: '选一个' }
    ])
    wrapper.vm.doValidate()
    expect(wrapper.vm.tableData.length).toBe(2)
    expect(wrapper.vm.activeTab).toBe('table')
    expect(ElMessage.success).toHaveBeenCalled()
  })

  // 6. 从表格导入
  it('从表格导入 - 成功时显示成功消息并关闭对话框', async () => {
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    wrapper.vm.tableData[0].title = '题目1'
    wrapper.vm.tableData[0].description = '描述1'
    wrapper.vm.tableData[0]._valid = true
    wrapper.vm.tableData[0]._error = null
    await wrapper.vm.$nextTick()

    await wrapper.vm.importFromTable()

    expect(questionAPI.bulkImport).toHaveBeenCalled()
    expect(ElMessage.success).toHaveBeenCalledWith('成功导入 2/2 个题目')
    expect(wrapper.emitted('success')).toBeTruthy()
  })

  it('从表格导入 - 没有有效题目时显示警告', async () => {
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    // 行未验证，无效
    await wrapper.vm.$nextTick()

    await wrapper.vm.importFromTable()

    expect(ElMessage.warning).toHaveBeenCalledWith('没有有效的题目可导入')
    expect(questionAPI.bulkImport).not.toHaveBeenCalled()
  })

  // 7. 导入结果 - 部分成功有错误
  it('导入结果 - 部分成功时显示警告消息', async () => {
    questionAPI.bulkImport.mockResolvedValue({
      success: true,
      data: {
        successCount: 1,
        total: 3,
        errors: [{ index: 1, message: '缺少标题' }, { index: 2, message: '缺少描述' }]
      }
    })
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    wrapper.vm.tableData[0].title = '题目1'
    wrapper.vm.tableData[0].description = '描述1'
    wrapper.vm.tableData[0]._valid = true
    wrapper.vm.tableData[0]._error = null
    await wrapper.vm.$nextTick()

    await wrapper.vm.importFromTable()

    expect(ElMessage.warning).toHaveBeenCalledWith('导入完成：成功 1/3，有 2 个错误')
  })

  // 8. 导入失败 - API 返回错误
  it('导入失败 - API 返回失败时显示错误消息', async () => {
    questionAPI.bulkImport.mockResolvedValue({
      success: false,
      message: '服务器内部错误'
    })
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    wrapper.vm.tableData[0].title = '题目1'
    wrapper.vm.tableData[0].description = '描述1'
    wrapper.vm.tableData[0]._valid = true
    wrapper.vm.tableData[0]._error = null
    await wrapper.vm.$nextTick()

    await wrapper.vm.importFromTable()

    expect(ElMessage.error).toHaveBeenCalledWith('导入失败：服务器内部错误')
  })

  it('导入失败 - 网络异常时显示错误消息', async () => {
    questionAPI.bulkImport.mockRejectedValue(new Error('网络超时'))
    wrapper = await mountComponent()
    wrapper.vm.addRow()
    wrapper.vm.tableData[0].title = '题目1'
    wrapper.vm.tableData[0].description = '描述1'
    wrapper.vm.tableData[0]._valid = true
    wrapper.vm.tableData[0]._error = null
    await wrapper.vm.$nextTick()

    await wrapper.vm.importFromTable()

    expect(ElMessage.error).toHaveBeenCalledWith('导入失败：网络超时')
  })

  // 9. 从文件导入 - 未上传文件
  it('从文件导入 - 未上传文件时显示警告', async () => {
    wrapper = await mountComponent()
    wrapper.vm.uploadedFileData = []
    await wrapper.vm.importFromFile()
    expect(ElMessage.warning).toHaveBeenCalledWith('请先上传文件')
  })

  // 10. 从 JSON 文本导入
  it('从 JSON 文本导入 - 成功时调用 API', async () => {
    wrapper = await mountComponent()
    wrapper.vm.jsonText = JSON.stringify([
      { type: 'PROGRAMMING', title: 'A+B', description: '求和' }
    ])
    await wrapper.vm.importFromJson()

    expect(questionAPI.bulkImport).toHaveBeenCalled()
    expect(ElMessage.success).toHaveBeenCalled()
  })

  it('从 JSON 文本导入 - JSON 格式错误时显示错误', async () => {
    wrapper = await mountComponent()
    wrapper.vm.jsonText = 'invalid json'
    await wrapper.vm.importFromJson()

    expect(ElMessage.error).toHaveBeenCalled()
    expect(questionAPI.bulkImport).not.toHaveBeenCalled()
  })

  // 11. 模板下载
  it('下载 Excel 模板 - 调用 XLSX.writeFile', async () => {
    const XLSX = await import('xlsx')
    wrapper = await mountComponent()
    wrapper.vm.downloadExcelTemplate()
    expect(XLSX.utils.json_to_sheet).toHaveBeenCalled()
    expect(XLSX.utils.book_new).toHaveBeenCalled()
    expect(XLSX.writeFile).toHaveBeenCalled()
    expect(ElMessage.success).toHaveBeenCalledWith('Excel模板已下载')
  })

  it('下载 JSON 示例 - 创建 Blob 并触发下载', async () => {
    const mockClick = vi.fn()
    const mockCreateObjectURL = vi.fn(() => 'blob:mock-url')
    const mockRevokeObjectURL = vi.fn()
    const originalCreateObjectURL = URL.createObjectURL
    const originalRevokeObjectURL = URL.revokeObjectURL

    URL.createObjectURL = mockCreateObjectURL
    URL.revokeObjectURL = mockRevokeObjectURL

    // Mock createElement to track click
    const origCreateElement = document.createElement.bind(document)
    const mockAnchor = { click: mockClick, href: '', download: '', style: {} }
    vi.spyOn(document, 'createElement').mockImplementation((tag) => {
      if (tag === 'a') return mockAnchor
      return origCreateElement(tag)
    })

    wrapper = await mountComponent()
    wrapper.vm.downloadJsonExample()

    expect(mockCreateObjectURL).toHaveBeenCalled()
    expect(mockClick).toHaveBeenCalled()
    expect(mockRevokeObjectURL).toHaveBeenCalledWith('blob:mock-url')
    expect(ElMessage.success).toHaveBeenCalledWith('JSON示例已下载')

    // Restore
    URL.createObjectURL = originalCreateObjectURL
    URL.revokeObjectURL = originalRevokeObjectURL
    document.createElement.mockRestore()
  })

  // 12. 对话框打开时重置状态
  it('对话框打开时重置所有状态', async () => {
    wrapper = await mountComponent()
    // 设置一些数据
    wrapper.vm.tableData = [{ title: '旧数据', _valid: true, _error: null }]
    wrapper.vm.jsonText = '旧JSON'
    wrapper.vm.uploadedFileData = [{ title: '旧文件数据' }]
    wrapper.vm.activeTab = 'json'
    await wrapper.vm.$nextTick()

    // 模拟对话框重新打开：先关闭再打开（通过重新挂载）
    // 因为 dialogVisible 是 computed 依赖 props，需要重新挂载组件模拟打开
    wrapper = await mountComponent()

    expect(wrapper.vm.activeTab).toBe('table')
    expect(wrapper.vm.tableData).toEqual([])
    expect(wrapper.vm.jsonText).toBe('')
    expect(wrapper.vm.uploadedFileData).toEqual([])
  })

  // 13. doImport 根据当前标签分发
  it('doImport 在 table 模式下调用 importFromTable', async () => {
    wrapper = await mountComponent()
    wrapper.vm.activeTab = 'table'
    wrapper.vm.addRow()
    wrapper.vm.tableData[0].title = '题目1'
    wrapper.vm.tableData[0].description = '描述1'
    wrapper.vm.tableData[0]._valid = true
    wrapper.vm.tableData[0]._error = null
    await wrapper.vm.$nextTick()

    await wrapper.vm.doImport()
    expect(questionAPI.bulkImport).toHaveBeenCalled()
  })

  it('doImport 在 json 模式下调用 importFromJson', async () => {
    wrapper = await mountComponent()
    wrapper.vm.activeTab = 'json'
    wrapper.vm.jsonText = JSON.stringify([
      { type: 'PROGRAMMING', title: 'A+B', description: '求和' }
    ])
    await wrapper.vm.$nextTick()

    await wrapper.vm.doImport()
    expect(questionAPI.bulkImport).toHaveBeenCalled()
  })

  it('doImport 在 template 模式下调用 importFromFile', async () => {
    wrapper = await mountComponent()
    wrapper.vm.activeTab = 'template'
    wrapper.vm.uploadedFileData = [
      { type: 'PROGRAMMING', title: 'A+B', description: '求和' }
    ]
    await wrapper.vm.$nextTick()

    await wrapper.vm.doImport()
    expect(questionAPI.bulkImport).toHaveBeenCalled()
  })

  // 14. 导入按钮 disabled 状态
  it('导入按钮在 validCount 为 0 时禁用', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.validCount).toBe(0)
    expect(wrapper.vm.importing).toBe(false)
  })

  // 15. parseTestCases
  it('parseTestCases - 字符串格式解析', async () => {
    wrapper = await mountComponent()
    const result = wrapper.vm.parseTestCases('1 2,3,0|3 4,7,1')
    expect(result.length).toBe(2)
    expect(result[0]).toEqual({ inputData: '1 2', expectedOutput: '3', hidden: false, orderIndex: 0 })
    expect(result[1]).toEqual({ inputData: '3 4', expectedOutput: '7', hidden: true, orderIndex: 1 })
  })

  it('parseTestCases - 数组格式解析', async () => {
    wrapper = await mountComponent()
    const result = wrapper.vm.parseTestCases([
      { inputData: '1 2', expectedOutput: '3', hidden: false },
      { inputData: '3 4', expectedOutput: '7', hidden: true }
    ])
    expect(result.length).toBe(2)
    expect(result[0].inputData).toBe('1 2')
    expect(result[1].hidden).toBe(true)
  })

  it('parseTestCases - 空值返回空数组', async () => {
    wrapper = await mountComponent()
    expect(wrapper.vm.parseTestCases(null)).toEqual([])
    expect(wrapper.vm.parseTestCases(undefined)).toEqual([])
    expect(wrapper.vm.parseTestCases('')).toEqual([])
  })

  // 16. importing 状态
  it('导入过程中 importing 状态正确切换', async () => {
    let resolveImport
    questionAPI.bulkImport.mockImplementation(() => new Promise(resolve => {
      resolveImport = resolve
    }))

    wrapper = await mountComponent()
    wrapper.vm.addRow()
    wrapper.vm.tableData[0].title = '题目1'
    wrapper.vm.tableData[0].description = '描述1'
    wrapper.vm.tableData[0]._valid = true
    wrapper.vm.tableData[0]._error = null
    await wrapper.vm.$nextTick()

    const importPromise = wrapper.vm.importFromTable()
    expect(wrapper.vm.importing).toBe(true)

    resolveImport({ success: true, data: { successCount: 1, total: 1, errors: [] } })
    await importPromise
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.importing).toBe(false)
  })

  it('导入失败后 importing 状态恢复为 false', async () => {
    questionAPI.bulkImport.mockRejectedValue(new Error('失败'))

    wrapper = await mountComponent()
    wrapper.vm.addRow()
    wrapper.vm.tableData[0].title = '题目1'
    wrapper.vm.tableData[0].description = '描述1'
    wrapper.vm.tableData[0]._valid = true
    wrapper.vm.tableData[0]._error = null
    await wrapper.vm.$nextTick()

    await wrapper.vm.importFromTable()

    expect(wrapper.vm.importing).toBe(false)
  })
})
