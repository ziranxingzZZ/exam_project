<template>
  <div class="backup-page">
    <el-card>
      <template #header>
        <div class="header-row">
          <h2>数据备份管理</h2>
          <el-button type="primary" :loading="creating" @click="handleCreateBackup">
            <el-icon><Plus /></el-icon> 创建备份
          </el-button>
        </div>
      </template>

      <el-table v-loading="loading" :data="backups" stripe>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="fileName" label="文件名" min-width="250" />
        <el-table-column prop="fileSize" label="大小" width="120">
          <template #default="{ row }">{{ formatSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'SUCCESS' ? 'success' : 'danger'" size="small">
              {{ row.status === 'SUCCESS' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="180">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button type="warning" size="small" :disabled="row.status !== 'SUCCESS'" @click="handleRestore(row)">
              恢复
            </el-button>
            <el-button type="primary" size="small" :disabled="row.status !== 'SUCCESS'" @click="handleDownload(row)">
              下载
            </el-button>
            <el-button type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && backups.length === 0" description="暂无备份" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { backupAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'

const loading = ref(false)
const creating = ref(false)
const backups = ref([])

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
    await backupAPI.createBackup()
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
    link.download = backup.fileName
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
</style>
