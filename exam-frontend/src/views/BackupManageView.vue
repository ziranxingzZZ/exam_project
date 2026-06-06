<template>
  <div class="backup-page" v-if="userStore.userRole === 'SUPER_ADMIN'">
    <el-card>
      <template #header>
        <div class="header-row">
          <h2>数据备份管理</h2>
          <div class="header-actions">
            <el-select v-model="backupType" placeholder="备份类型" style="width: 140px; margin-right: 12px">
              <el-option label="全量备份" value="FULL" />
              <el-option label="增量备份" value="INCREMENTAL" />
            </el-select>
            <el-button type="primary" :loading="creating" @click="handleCreateBackup">
              <el-icon><Plus /></el-icon> 创建备份
            </el-button>
          </div>
        </div>
      </template>

      <el-table v-loading="loading" :data="backups" stripe>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column label="文件名" min-width="250">
          <template #default="{ row }">{{ row.fileName || row.filename }}</template>
        </el-table-column>
        <el-table-column prop="fileSize" label="大小" width="120">
          <template #default="{ row }">{{ formatSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="isSuccess(row.status) ? 'success' : 'danger'" size="small">
              {{ isSuccess(row.status) ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="180">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button type="warning" size="small" :disabled="!isSuccess(row.status)" @click="handleRestore(row)">
              恢复
            </el-button>
            <el-button type="primary" size="small" :disabled="!isSuccess(row.status)" @click="handleDownload(row)">
              下载
            </el-button>
            <el-button type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && backups.length === 0" description="暂无备份" />
    </el-card>
  </div>
  <div v-else class="backup-page">
    <el-card>
      <div class="auth-prompt">
        <el-icon :size="64"><Warning /></el-icon>
        <h2>权限不足</h2>
        <p>只有超级管理员可以访问此页面</p>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { backupAPI } from '../api'
import { useUserStore } from '../store/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Warning } from '@element-plus/icons-vue'

const userStore = useUserStore()

const loading = ref(false)
const creating = ref(false)
const backups = ref([])
const backupType = ref('FULL')

const isSuccess = (status) => status === 'SUCCESS' || status === 'COMPLETED'

const loadBackups = async () => {
  loading.value = true
  try {
    const res = await backupAPI.listBackups()
    backups.value = res.data || []
  } catch (e) {
    ElMessage.error('加载失败：' + (e.response?.data?.message || e.message))
  } finally {
    loading.value = false
  }
}

const handleCreateBackup = async () => {
  creating.value = true
  try {
    await backupAPI.createBackup(backupType.value)
    ElMessage.success('备份创建中，请稍候刷新查看')
    setTimeout(loadBackups, 2000)
  } catch (e) {
    ElMessage.error('创建失败：' + (e.response?.data?.message || e.message))
  } finally {
    creating.value = false
  }
}

const handleRestore = async (backup) => {
  try {
    await ElMessageBox.confirm(
      `确定要恢复到此备份吗？当前数据将被覆盖！`,
      '确认恢复',
      { confirmButtonText: '确认恢复', cancelButtonText: '取消', type: 'error' }
    )
    await backupAPI.restoreBackup(backup.id)
    ElMessage.success('数据恢复中...')
    loadBackups()
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('恢复失败：' + (e.response?.data?.message || e.message))
    }
  }
}

const handleDownload = async (backup) => {
  try {
    const blob = await backupAPI.downloadBackup(backup.id)
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = backup.fileName || backup.filename
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    window.URL.revokeObjectURL(url)
  } catch (e) {
    ElMessage.error('下载失败：' + (e.response?.data?.message || e.message))
  }
}

const handleDelete = async (backup) => {
  try {
    await ElMessageBox.confirm('确定要删除此备份吗？', '确认删除')
    await backupAPI.deleteBackup(backup.id)
    ElMessage.success('删除成功')
    loadBackups()
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('删除失败：' + (e.response?.data?.message || e.message))
    }
  }
}

const formatSize = (bytes) => {
  if (!bytes) return '-'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / (1024 * 1024)).toFixed(1) + ' MB'
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString('zh-CN')
}

onMounted(() => {
  loadBackups()
})
</script>

<style scoped>
.backup-page {
  padding: var(--spacing-5);
}
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.header-row h2 {
  margin: 0;
}
.header-actions {
  display: flex;
  align-items: center;
}
.auth-prompt {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 60px 20px;
  text-align: center;
}
.auth-prompt h2 {
  margin: 16px 0 8px;
}
.auth-prompt p {
  color: var(--el-text-color-secondary);
  margin: 0;
}
</style>
