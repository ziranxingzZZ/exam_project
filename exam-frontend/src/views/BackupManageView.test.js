import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createTestingPinia } from '@pinia/testing'
import BackupManageView from './BackupManageView.vue'
import ElementPlus from 'element-plus'

// Mock the API
vi.mock('../api', () => ({
  backupAPI: {
    listBackups: vi.fn(),
    createBackup: vi.fn(),
    restoreBackup: vi.fn(),
    deleteBackup: vi.fn(),
    downloadBackup: vi.fn()
  }
}))

// Mock ElMessage and ElMessageBox
vi.mock('element-plus', async () => {
  const actual = await vi.importActual('element-plus')
  return {
    ...actual,
    ElMessage: {
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn()
    },
    ElMessageBox: {
      confirm: vi.fn()
    }
  }
})

describe('BackupManageView', () => {
  let wrapper

  beforeEach(() => {
    vi.clearAllMocks()
  })

  const mountComponent = (piniaOptions = {}) => {
    return mount(BackupManageView, {
      global: {
        plugins: [
          createTestingPinia({
            createSpy: vi.fn,
            ...piniaOptions
          }),
          ElementPlus
        ],
        stubs: {
          Plus: true
        }
      }
    })
  }

  it('renders page title and create backup button', () => {
    wrapper = mountComponent()
    const html = wrapper.html()
    expect(html).toContain('数据备份管理')
    expect(html).toContain('创建备份')
  })

  it('loads backup list on mount', async () => {
    const { backupAPI } = await import('../api')
    backupAPI.listBackups.mockResolvedValue({
      data: [
        { id: 1, fileName: 'backup_2025.sql', fileSize: 1024000, status: 'SUCCESS', createdAt: '2025-01-01T10:00:00' },
        { id: 2, fileName: 'backup_2025_02.sql', fileSize: 2048000, status: 'FAILED', createdAt: '2025-02-01T10:00:00' }
      ]
    })
    wrapper = mountComponent()
    await wrapper.vm.loadBackups()
    await wrapper.vm.$nextTick()
    expect(backupAPI.listBackups).toHaveBeenCalled()
    expect(wrapper.vm.backups.length).toBe(2)
  })

  it('displays backup data in table', async () => {
    const { backupAPI } = await import('../api')
    backupAPI.listBackups.mockResolvedValue({
      data: [
        { id: 1, fileName: 'backup_2025.sql', fileSize: 1024, status: 'SUCCESS', createdAt: '2025-01-01T10:00:00' }
      ]
    })
    wrapper = mountComponent()
    await wrapper.vm.loadBackups()
    await wrapper.vm.$nextTick()
    const html = wrapper.html()
    expect(html).toContain('backup_2025.sql')
  })

  it('shows empty state when no backups exist', async () => {
    const { backupAPI } = await import('../api')
    backupAPI.listBackups.mockResolvedValue({ data: [] })
    wrapper = mountComponent()
    await wrapper.vm.loadBackups()
    await wrapper.vm.$nextTick()
    const html = wrapper.html()
    expect(html).toContain('暂无备份')
  })

  it('creates backup successfully', async () => {
    const { backupAPI } = await import('../api')
    const { ElMessage } = await import('element-plus')
    backupAPI.createBackup.mockResolvedValue({ success: true })
    backupAPI.listBackups.mockResolvedValue({ data: [] })

    wrapper = mountComponent()
    vi.useFakeTimers()
    await wrapper.vm.handleCreateBackup()
    expect(backupAPI.createBackup).toHaveBeenCalled()
    expect(ElMessage.success).toHaveBeenCalledWith('备份创建中，请稍候刷新查看')
    vi.advanceTimersByTime(2000)
    expect(backupAPI.listBackups).toHaveBeenCalled()
    vi.useRealTimers()
  })

  it('shows error when create backup fails', async () => {
    const { backupAPI } = await import('../api')
    const { ElMessage } = await import('element-plus')
    backupAPI.createBackup.mockRejectedValue({ response: { data: { message: '磁盘空间不足' } } })

    wrapper = mountComponent()
    await wrapper.vm.handleCreateBackup()
    expect(ElMessage.error).toHaveBeenCalled()
  })

  it('restores backup after confirmation', async () => {
    const { backupAPI } = await import('../api')
    const { ElMessage, ElMessageBox } = await import('element-plus')
    ElMessageBox.confirm.mockResolvedValue('confirm')
    backupAPI.restoreBackup.mockResolvedValue({ success: true })

    wrapper = mountComponent()
    const backup = { id: 1, fileName: 'backup.sql', status: 'SUCCESS' }
    await wrapper.vm.handleRestore(backup)
    expect(ElMessageBox.confirm).toHaveBeenCalled()
    expect(backupAPI.restoreBackup).toHaveBeenCalledWith(1)
    expect(ElMessage.success).toHaveBeenCalledWith('数据恢复中...')
  })

  it('cancels restore without error when user cancels', async () => {
    const { backupAPI } = await import('../api')
    const { ElMessage, ElMessageBox } = await import('element-plus')
    ElMessageBox.confirm.mockRejectedValue('cancel')

    wrapper = mountComponent()
    const backup = { id: 1, fileName: 'backup.sql', status: 'SUCCESS' }
    await wrapper.vm.handleRestore(backup)
    expect(backupAPI.restoreBackup).not.toHaveBeenCalled()
    expect(ElMessage.error).not.toHaveBeenCalled()
  })

  it('shows error when restore fails', async () => {
    const { backupAPI } = await import('../api')
    const { ElMessage, ElMessageBox } = await import('element-plus')
    ElMessageBox.confirm.mockResolvedValue('confirm')
    backupAPI.restoreBackup.mockRejectedValue({ response: { data: { message: '恢复失败' } } })

    wrapper = mountComponent()
    const backup = { id: 1, fileName: 'backup.sql', status: 'SUCCESS' }
    await wrapper.vm.handleRestore(backup)
    expect(ElMessage.error).toHaveBeenCalled()
  })

  it('downloads backup file', async () => {
    const { backupAPI } = await import('../api')
    const mockBlob = new Blob(['backup data'], { type: 'application/sql' })
    backupAPI.downloadBackup.mockResolvedValue(mockBlob)
    const mockUrl = 'blob:test'
    vi.spyOn(window.URL, 'createObjectURL').mockReturnValue(mockUrl)
    vi.spyOn(window.URL, 'revokeObjectURL').mockImplementation(() => {})

    wrapper = mountComponent()
    const backup = { id: 1, fileName: 'backup.sql', status: 'SUCCESS' }
    await wrapper.vm.handleDownload(backup)
    expect(backupAPI.downloadBackup).toHaveBeenCalledWith(1)
  })

  it('deletes backup after confirmation', async () => {
    const { backupAPI } = await import('../api')
    const { ElMessage, ElMessageBox } = await import('element-plus')
    ElMessageBox.confirm.mockResolvedValue('confirm')
    backupAPI.deleteBackup.mockResolvedValue({ success: true })
    backupAPI.listBackups.mockResolvedValue({ data: [] })

    wrapper = mountComponent()
    const backup = { id: 1, fileName: 'backup.sql', status: 'SUCCESS' }
    await wrapper.vm.handleDelete(backup)
    expect(ElMessageBox.confirm).toHaveBeenCalled()
    expect(backupAPI.deleteBackup).toHaveBeenCalledWith(1)
    expect(ElMessage.success).toHaveBeenCalledWith('删除成功')
  })

  it('formats file size correctly', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.formatSize(null)).toBe('-')
    expect(vm.formatSize(0)).toBe('-')
    expect(vm.formatSize(500)).toBe('500 B')
    expect(vm.formatSize(1024)).toBe('1.0 KB')
    expect(vm.formatSize(1048576)).toBe('1.0 MB')
    expect(vm.formatSize(1536)).toBe('1.5 KB')
  })

  it('formats date correctly', async () => {
    wrapper = mountComponent()
    const vm = wrapper.vm
    expect(vm.formatDate(null)).toBe('-')
    expect(vm.formatDate('2025-01-15T10:30:00')).toBeTruthy()
  })

  it('shows error when load backups fails', async () => {
    const { backupAPI } = await import('../api')
    const { ElMessage } = await import('element-plus')
    backupAPI.listBackups.mockRejectedValue({ response: { data: { message: '服务器错误' } } })

    wrapper = mountComponent()
    await wrapper.vm.loadBackups()
    expect(ElMessage.error).toHaveBeenCalled()
  })
})
