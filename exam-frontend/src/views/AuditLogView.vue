<template>
  <div class="audit-log-page" v-if="userStore.userRole === 'SUPER_ADMIN'">
    <!-- 归档统计卡片 -->
    <div class="stats-row">
      <el-card class="stat-card" shadow="hover">
        <div class="stat-value">{{ archiveStats.totalCount }}</div>
        <div class="stat-label">日志总数</div>
      </el-card>
      <el-card class="stat-card" shadow="hover">
        <div class="stat-value">{{ archiveStats.archiveCount }}</div>
        <div class="stat-label">归档数量</div>
      </el-card>
      <el-card class="stat-card" shadow="hover">
        <div class="stat-value">{{ archiveStats.oldestDate || '-' }}</div>
        <div class="stat-label">最早日志</div>
      </el-card>
      <el-card class="stat-card" shadow="hover">
        <div class="stat-value">{{ archiveStats.newestDate || '-' }}</div>
        <div class="stat-label">最新日志</div>
      </el-card>
    </div>

    <el-card>
      <template #header>
        <div class="card-header">
          <h2>审计日志管理</h2>
          <el-button type="warning" @click="showCleanDialog">
            <el-icon><Delete /></el-icon>清理日志
          </el-button>
          <el-button type="success" @click="exportLogs">
            <el-icon><Download /></el-icon>导出日志
          </el-button>
        </div>
      </template>

      <!-- 筛选栏 -->
      <el-form :inline="true" class="filter-form">
        <el-form-item label="用户">
          <el-input v-model="filters.username" placeholder="用户名" clearable style="width: 150px" />
        </el-form-item>
        <el-form-item label="模块">
          <el-select v-model="filters.module" placeholder="全部" clearable style="width: 150px">
            <el-option label="用户管理" value="USER" />
            <el-option label="课程管理" value="COURSE" />
            <el-option label="考试管理" value="EXAM" />
            <el-option label="作业管理" value="HOMEWORK" />
            <el-option label="题库管理" value="QUESTION" />
            <el-option label="系统配置" value="SYSTEM" />
          </el-select>
        </el-form-item>
        <el-form-item label="日期范围">
          <el-date-picker
            v-model="filters.dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
            style="width: 260px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadLogs">查询</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="logs" stripe>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="username" label="操作用户" width="120" />
        <el-table-column prop="module" label="模块" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ row.module }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="action" label="操作" min-width="150" />
        <el-table-column prop="description" label="描述" min-width="200" />
        <el-table-column prop="ipAddress" label="IP" width="140" />
        <el-table-column prop="createdAt" label="时间" width="180">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="viewDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && logs.length === 0" description="暂无日志" />

      <div class="pagination-row">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.size"
          :page-sizes="[10, 20, 50, 100]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </el-card>

    <!-- 日志详情对话框 -->
    <el-dialog v-model="detailDialogVisible" title="日志详情" width="600px">
      <el-descriptions :column="1" border v-loading="detailLoading">
        <el-descriptions-item label="ID">{{ logDetail.id }}</el-descriptions-item>
        <el-descriptions-item label="操作用户">{{ logDetail.username }}</el-descriptions-item>
        <el-descriptions-item label="模块">{{ logDetail.module }}</el-descriptions-item>
        <el-descriptions-item label="操作">{{ logDetail.action }}</el-descriptions-item>
        <el-descriptions-item label="描述">{{ logDetail.description }}</el-descriptions-item>
        <el-descriptions-item label="IP地址">{{ logDetail.ipAddress }}</el-descriptions-item>
        <el-descriptions-item label="请求方法">{{ logDetail.method }}</el-descriptions-item>
        <el-descriptions-item label="请求路径">{{ logDetail.url }}</el-descriptions-item>
        <el-descriptions-item label="请求参数">{{ logDetail.params }}</el-descriptions-item>
        <el-descriptions-item label="响应状态">{{ logDetail.statusCode }}</el-descriptions-item>
        <el-descriptions-item label="耗时">{{ logDetail.duration }}ms</el-descriptions-item>
        <el-descriptions-item label="操作时间">{{ formatDate(logDetail.createdAt) }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 清理日志对话框 -->
    <el-dialog v-model="cleanDialogVisible" title="清理日志" width="400px">
      <p style="margin-bottom: var(--spacing-3); color: var(--color-text-secondary);">选择截止日期，该日期之前的日志将被清理。</p>
      <el-date-picker
        v-model="cleanDate"
        type="date"
        placeholder="选择截止日期"
        format="YYYY-MM-DD"
        value-format="YYYY-MM-DD"
        style="width: 100%;"
      />
      <template #footer>
        <el-button @click="cleanDialogVisible = false">取消</el-button>
        <el-button type="danger" @click="cleanLogs" :disabled="!cleanDate">确认清理</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { auditLogAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Download } from '@element-plus/icons-vue'
import { useUserStore } from '../store/user'

const userStore = useUserStore()
const loading = ref(false)
const logs = ref([])
const filters = reactive({ username: '', module: '', dateRange: null })

// 分页
const pagination = reactive({
  page: 1,
  size: 10,
  total: 0
})

// 日志详情
const detailDialogVisible = ref(false)
const detailLoading = ref(false)
const logDetail = ref({})

// 清理日志
const cleanDialogVisible = ref(false)
const cleanDate = ref(null)

// 归档统计
const archiveStats = reactive({
  totalCount: 0,
  archiveCount: 0,
  oldestDate: '',
  newestDate: ''
})

const loadLogs = async () => {
  loading.value = true
  try {
    const params = {
      page: pagination.page,
      size: pagination.size
    }
    if (filters.username) {
      params.username = filters.username
    }
    if (filters.module) {
      params.module = filters.module
    }
    if (filters.dateRange && filters.dateRange.length === 2) {
      params.startDate = filters.dateRange[0]
      params.endDate = filters.dateRange[1]
    }
    const res = await auditLogAPI.page(params)
    logs.value = res.data?.records || []
    pagination.total = res.data?.total || 0
  } catch (e) {
    ElMessage.error('加载失败：' + (e.response?.data?.message || e.message))
  } finally {
    loading.value = false
  }
}

const handleSizeChange = (size) => {
  pagination.size = size
  pagination.page = 1
  loadLogs()
}

const handlePageChange = (page) => {
  pagination.page = page
  loadLogs()
}

const loadArchiveStats = async () => {
  try {
    const res = await auditLogAPI.getArchiveStats()
    if (res?.data) {
      archiveStats.totalCount = res.data.totalCount || 0
      archiveStats.archiveCount = res.data.archiveCount || 0
      archiveStats.oldestDate = res.data.oldestDate ? formatDate(res.data.oldestDate) : ''
      archiveStats.newestDate = res.data.newestDate ? formatDate(res.data.newestDate) : ''
    }
  } catch (e) {
    // 静默处理归档统计加载失败
  }
}

const viewDetail = async (row) => {
  detailDialogVisible.value = true
  detailLoading.value = true
  logDetail.value = {}
  try {
    const res = await auditLogAPI.getDetail(row.id)
    logDetail.value = res.data || {}
  } catch (e) {
    ElMessage.error('加载详情失败：' + (e.response?.data?.message || e.message))
  } finally {
    detailLoading.value = false
  }
}

const showCleanDialog = () => {
  cleanDate.value = null
  cleanDialogVisible.value = true
}

const cleanLogs = async () => {
  try {
    await ElMessageBox.confirm(
      `确定清理 ${cleanDate.value} 之前的所有日志吗？此操作不可恢复。`,
      '清理确认',
      { confirmButtonText: '确认清理', cancelButtonText: '取消', type: 'warning' }
    )

    const res = await auditLogAPI.clean(cleanDate.value)
    cleanDialogVisible.value = false
    const count = res?.data?.count ?? 0
    ElMessage.success(`清理完成，共清理 ${count} 条日志`)
    loadLogs()
    loadArchiveStats()
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('清理失败：' + (e.response?.data?.message || e.message))
    }
  }
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString('zh-CN')
}

const exportLogs = async () => {
  try {
    const params = {}
    if (filters.username) params.username = filters.username
    if (filters.module) params.module = filters.module
    if (filters.dateRange && filters.dateRange.length === 2) {
      params.startDate = filters.dateRange[0]
      params.endDate = filters.dateRange[1]
    }
    const res = await auditLogAPI.list(params)
    const data = res.data || []
    if (data.length === 0) {
      ElMessage.warning('没有可导出的日志')
      return
    }
    const headers = ['ID', '操作用户', '模块', '操作', '描述', 'IP地址', '时间']
    const rows = data.map(row => [
      row.id,
      row.username,
      row.module,
      row.action,
      row.description,
      row.ipAddress,
      formatDate(row.createdAt)
    ])
    const csvContent = [headers, ...rows].map(r => r.join(',')).join('\n')
    const blob = new Blob(['\uFEFF' + csvContent], { type: 'text/csv;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `audit-logs-${new Date().toISOString().slice(0, 10)}.csv`
    link.click()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败：' + (e.response?.data?.message || e.message))
  }
}

onMounted(() => {
  loadLogs()
  loadArchiveStats()
})
</script>

<style scoped>
.audit-log-page {
  padding: var(--spacing-5);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-header h2 {
  margin: 0;
}

.filter-form {
  margin-bottom: var(--spacing-5);
}

.stats-row {
  display: flex;
  gap: var(--spacing-4);
  margin-bottom: var(--spacing-5);
}

.stat-card {
  flex: 1;
  text-align: center;
}

.stat-value {
  font-size: var(--font-size-xl);
  font-weight: var(--font-weight-bold);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-1);
}

.stat-label {
  font-size: var(--font-size-sm);
  color: var(--color-text-placeholder);
}

.pagination-row {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--spacing-4);
}
</style>
