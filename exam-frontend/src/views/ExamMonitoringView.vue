<template>
  <div class="exam-monitoring-view">
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" color="var(--color-danger)"><View /></el-icon>
          <div class="title-text">
            <h1>考试实时监控</h1>
            <p>{{ exam?.name || '加载中...' }}</p>
          </div>
        </div>
        <div class="header-actions">
          <el-button @click="$router.back()">返回</el-button>
          <el-button type="primary" @click="refreshData" :loading="loading">
            <el-icon><Refresh /></el-icon>刷新
          </el-button>
          <el-switch v-model="autoRefresh" active-text="自动刷新" class="auto-refresh-switch" />
        </div>
      </div>
    </div>

    <div class="page-content" v-loading="loading">
      <el-row :gutter="20" class="stats-row">
        <el-col :xs="12" :sm="6">
          <el-card class="stat-card total" shadow="hover">
            <div class="stat-value">{{ dashboard.totalStudents || 0 }}</div>
            <div class="stat-label">总学生数</div>
          </el-card>
        </el-col>
        <el-col :xs="12" :sm="6">
          <el-card class="stat-card progress" shadow="hover">
            <div class="stat-value">{{ dashboard.inProgressCount || 0 }}</div>
            <div class="stat-label">考试中</div>
          </el-card>
        </el-col>
        <el-col :xs="12" :sm="6">
          <el-card class="stat-card submitted" shadow="hover">
            <div class="stat-value">{{ dashboard.submittedCount || 0 }}</div>
            <div class="stat-label">已提交</div>
          </el-card>
        </el-col>
        <el-col :xs="12" :sm="6">
          <el-card class="stat-card anomaly" shadow="hover">
            <div class="stat-value">{{ dashboard.anomalyCount || 0 }}</div>
            <div class="stat-label">异常行为</div>
          </el-card>
        </el-col>
      </el-row>

      <el-tabs v-model="activeTab" type="border-card">
        <el-tab-pane label="学生状态" name="students">
          <div class="toolbar">
            <div class="toolbar-left">
              <el-input v-model="searchKeyword" placeholder="搜索学生" class="search-input" clearable />
              <el-select v-model="statusFilter" placeholder="状态筛选" clearable class="filter-select">
                <el-option label="全部" value="" />
                <el-option label="未开始" value="NOT_STARTED" />
                <el-option label="考试中" value="IN_PROGRESS" />
                <el-option label="已提交" value="SUBMITTED" />
              </el-select>
              <el-checkbox v-model="showAnomalyOnly">仅显示异常</el-checkbox>
            </div>
          </div>

          <el-table :data="filteredStudents" stripe>
            <el-table-column prop="studentId" label="ID" width="80" />
            <el-table-column prop="realName" label="姓名" width="100" />
            <el-table-column prop="username" label="用户名" width="120" />
            <el-table-column label="状态" width="100">
              <template #default="scope">
                <el-tag :type="getStatusType(scope.row.status)" effect="dark">
                  {{ getStatusLabel(scope.row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="答题进度" min-width="200">
              <template #default="scope">
                <div class="progress-cell">
                  <el-progress 
                    :percentage="scope.row.progress" 
                    :color="getProgressColor(scope.row.progress)"
                    :stroke-width="16"
                  />
                  <span class="progress-text">{{ scope.row.answeredCount }}/{{ scope.row.totalQuestions }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="lastActivityTime" label="最后活动" width="160">
              <template #default="scope">
                {{ formatDateTime(scope.row.lastActivityTime) }}
              </template>
            </el-table-column>
            <el-table-column label="异常" width="80">
              <template #default="scope">
                <el-badge :value="scope.row.anomalyCount" :hidden="scope.row.anomalyCount === 0" type="danger">
                  <el-icon v-if="scope.row.anomalyCount > 0" color="var(--color-danger)"><Warning /></el-icon>
                  <el-icon v-else color="var(--color-success)"><CircleCheck /></el-icon>
                </el-badge>
              </template>
            </el-table-column>
            <el-table-column prop="score" label="分数" width="80">
              <template #default="scope">
                <span v-if="scope.row.score !== null && scope.row.status === 'SUBMITTED'">{{ scope.row.score }}</span>
                <span v-else>-</span>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="异常记录" name="anomalies">
          <div class="toolbar">
            <div class="toolbar-left">
              <el-select v-model="anomalyTypeFilter" placeholder="类型筛选" clearable class="anomaly-filter-select">
                <el-option label="全部" value="" />
                <el-option label="切屏" value="SWITCH_SCREEN" />
                <el-option label="复制粘贴" value="COPY_PASTE" />
                <el-option label="多地登录" value="MULTIPLE_LOGIN" />
              </el-select>
            </div>
            <div class="toolbar-right">
              <el-button type="danger" @click="exportAnomalies" :disabled="anomalies.length === 0">
                <el-icon><Download /></el-icon>导出
              </el-button>
            </div>
          </div>

          <el-table :data="filteredAnomalies" stripe>
            <el-table-column prop="studentId" label="学生ID" width="100" />
            <el-table-column prop="realName" label="姓名" width="100" />
            <el-table-column prop="username" label="用户名" width="120" />
            <el-table-column label="类型" width="120">
              <template #default="scope">
                <el-tag :type="getAnomalyTypeTag(scope.row.type)" effect="light">
                  {{ getAnomalyTypeLabel(scope.row.type) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="description" label="描述" min-width="200" />
            <el-table-column label="持续时间" width="100">
              <template #default="scope">
                <span v-if="scope.row.durationSeconds != null">{{ scope.row.durationSeconds }}秒</span>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="时间" width="180">
              <template #default="scope">
                {{ formatDateTime(scope.row.createdAt) }}
              </template>
            </el-table-column>
          </el-table>

          <el-empty v-if="anomalies.length === 0" description="暂无异常记录" />
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElNotification } from 'element-plus'
import { View, Refresh, Warning, CircleCheck, Download } from '@element-plus/icons-vue'
import { examMonitoringAPI } from '../api'
import { useWebSocket } from '../composables/useWebSocket'

const route = useRoute()
const examId = computed(() => route.params.examId)

const loading = ref(false)
const autoRefresh = ref(true)
const activeTab = ref('students')
const dashboard = ref({})
const exam = ref(null)
const students = ref([])
const anomalies = ref([])

const searchKeyword = ref('')
const statusFilter = ref('')
const showAnomalyOnly = ref(false)
const anomalyTypeFilter = ref('')

let refreshInterval = null

// WebSocket 实时异常告警
const ws = useWebSocket()

ws.on('anomalyAlert', (data) => {
  ElNotification({
    title: '异常行为告警',
    message: data?.message || `检测到学生异常行为: ${data?.type || '未知类型'}`,
    type: 'warning',
    duration: 8000
  })
  // 自动刷新仪表盘数据
  refreshData()
})

onMounted(() => {
  refreshData()
  startAutoRefresh()
})

onUnmounted(() => {
  stopAutoRefresh()
})

watch(autoRefresh, (val) => {
  if (val) {
    startAutoRefresh()
  } else {
    stopAutoRefresh()
  }
})

const filteredStudents = computed(() => {
  let result = students.value
  
  if (searchKeyword.value) {
    const kw = searchKeyword.value.toLowerCase()
    result = result.filter(s => 
      s.username?.toLowerCase().includes(kw) || 
      s.realName?.toLowerCase().includes(kw) ||
      String(s.studentId).includes(kw)
    )
  }
  
  if (statusFilter.value) {
    result = result.filter(s => s.status === statusFilter.value)
  }
  
  if (showAnomalyOnly.value) {
    result = result.filter(s => s.anomalyCount > 0)
  }
  
  return result
})

const filteredAnomalies = computed(() => {
  if (!anomalyTypeFilter.value) return anomalies.value
  return anomalies.value.filter(a => a.type === anomalyTypeFilter.value)
})

const refreshData = async () => {
  loading.value = true
  try {
    const [dashboardRes, anomaliesRes] = await Promise.all([
      examMonitoringAPI.getDashboard(examId.value),
      examMonitoringAPI.getAnomalies(examId.value)
    ])
    
    if (dashboardRes?.success) {
      dashboard.value = dashboardRes.data || {}
      exam.value = dashboardRes.data?.exam
      students.value = dashboardRes.data?.students || []
    }
    
    if (anomaliesRes?.success) {
      anomalies.value = anomaliesRes.data || []
    }
  } catch (error) {
    ElMessage.error('加载数据失败')
  } finally {
    loading.value = false
  }
}

const startAutoRefresh = () => {
  if (refreshInterval) clearInterval(refreshInterval)
  refreshInterval = setInterval(() => {
    if (autoRefresh.value) {
      refreshData()
    }
  }, 5000)
}

const stopAutoRefresh = () => {
  if (refreshInterval) {
    clearInterval(refreshInterval)
    refreshInterval = null
  }
}

const exportAnomalies = () => {
  const data = filteredAnomalies.value.map(a => ({
    学生ID: a.studentId,
    姓名: a.realName,
    用户名: a.username,
    异常类型: getAnomalyTypeLabel(a.type),
    描述: a.description,
    时间: formatDateTime(a.createdAt)
  }))
  
  const headers = Object.keys(data[0] || {}).join(',')
  const rows = data.map(row => Object.values(row).join(',')).join('\n')
  const csv = headers + '\n' + rows
  
  const blob = new Blob(['\ufeff' + csv], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `考试异常记录_${exam.value?.name || examId.value}_${new Date().toLocaleDateString()}.csv`
  a.click()
  URL.revokeObjectURL(url)
  
  ElMessage.success('导出成功')
}

const getStatusType = (status) => {
  const map = {
    'NOT_STARTED': 'info',
    'IN_PROGRESS': 'primary',
    'SUBMITTED': 'success'
  }
  return map[status] || 'info'
}

const getStatusLabel = (status) => {
  const map = {
    'NOT_STARTED': '未开始',
    'IN_PROGRESS': '考试中',
    'SUBMITTED': '已提交'
  }
  return map[status] || status
}

const getProgressColor = (progress) => {
  if (progress >= 80) return 'var(--color-success)'
  if (progress >= 50) return 'var(--color-warning)'
  return 'var(--color-primary)'
}

const getAnomalyTypeTag = (type) => {
  const map = {
    'SWITCH_SCREEN': 'warning',
    'COPY_PASTE': 'danger',
    'MULTIPLE_LOGIN': 'danger'
  }
  return map[type] || 'info'
}

const getAnomalyTypeLabel = (type) => {
  const map = {
    'SWITCH_SCREEN': '切屏',
    'COPY_PASTE': '复制粘贴',
    'MULTIPLE_LOGIN': '多地登录'
  }
  return map[type] || type
}

const formatDateTime = (dateStr) => {
  if (!dateStr) return '-'
  let d
  try {
    if (Array.isArray(dateStr) && dateStr.length >= 3) {
      const [year, month, day, hour = 0, minute = 0, second = 0] = dateStr
      d = new Date(year, month - 1, day, hour, minute, second)
    } else if (typeof dateStr === 'string' && dateStr.includes('T') && !dateStr.includes('Z')) {
      d = new Date(dateStr.replace(' ', 'T'))
    } else {
      d = new Date(dateStr)
    }
    if (isNaN(d.getTime())) return '-'
    return d.toLocaleString('zh-CN', {
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit'
    })
  } catch (e) {
    return '-'
  }
}
</script>

<style scoped>
.exam-monitoring-view {
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

.page-header {
  background: var(--gradient-header);
  padding: var(--spacing-10) var(--spacing-5);
  color: var(--color-bg-primary);
}

.header-content {
  max-width: 1400px;
  margin: 0 auto;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-title {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
}

.title-text h1 {
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-bold);
  margin: 0 0 var(--spacing-1) 0;
}

.title-text p {
  font-size: var(--font-size-base);
  color: rgba(255, 255, 255, 0.7);
  margin: 0;
}

.header-actions {
  display: flex;
  align-items: center;
}

.page-content {
  max-width: 1400px;
  margin: 0 auto;
  padding: var(--spacing-6) var(--spacing-5);
}

.stats-row {
  margin-bottom: var(--spacing-6);
}

.stat-card {
  text-align: center;
  padding: var(--spacing-5);
  border-radius: var(--radius-lg);
}

.stat-card.total {
  border-left: 4px solid var(--color-primary);
}

.stat-card.progress {
  border-left: 4px solid var(--color-warning);
}

.stat-card.submitted {
  border-left: 4px solid var(--color-success);
}

.stat-card.anomaly {
  border-left: 4px solid var(--color-danger);
}

.stat-card:hover {
  transform: translateY(-2px);
  transition: transform var(--transition-base);
}

.stat-value {
  font-size: 36px;
  font-weight: var(--font-weight-bold);
  color: var(--color-text-primary);
}

.stat-label {
  font-size: var(--font-size-base);
  color: var(--color-text-placeholder);
  margin-top: var(--spacing-2);
}

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-4);
}

.toolbar-left {
  display: flex;
  gap: var(--spacing-3);
  align-items: center;
}

.progress-cell {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.progress-cell .el-progress {
  flex: 1;
}

.progress-text {
  font-size: var(--font-size-xs);
  color: var(--color-text-regular);
  white-space: nowrap;
}

.auto-refresh-switch {
  margin-left: var(--spacing-4);
}

.search-input {
  width: 200px;
}

.filter-select {
  width: 120px;
}

.anomaly-filter-select {
  width: 150px;
}

/* 响应式 */
@media (max-width: 768px) {
  .header-content {
    flex-direction: column;
    gap: var(--spacing-4);
  }

  .header-actions {
    flex-wrap: wrap;
  }

  .stats-row .el-col {
    margin-bottom: var(--spacing-3);
  }

  .toolbar {
    flex-direction: column;
    align-items: flex-start;
  }

  .toolbar-left {
    flex-wrap: wrap;
  }

  .search-input,
  .filter-select,
  .anomaly-filter-select {
    width: 100%;
  }
}
</style>
