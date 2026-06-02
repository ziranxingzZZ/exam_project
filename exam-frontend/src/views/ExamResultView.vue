<template>
  <div class="exam-result-view">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" color="var(--color-primary)"><DocumentChecked /></el-icon>
          <div class="title-text">
            <h1>成绩详情</h1>
            <p>查看考试结果和答题分析</p>
          </div>
        </div>
        <div class="header-actions">
          <el-button @click="goBack">
            <el-icon><ArrowLeft /></el-icon>
            返回
          </el-button>
        </div>
      </div>
    </div>

    <div class="page-content">
      <!-- 加载中 -->
      <div v-if="loading" class="loading-container">
        <el-skeleton :rows="10" animated />
      </div>

      <!-- 成绩概览 -->
      <template v-else-if="resultData">
        <!-- 总分卡片 -->
        <el-card class="score-overview-card" shadow="never">
          <div class="score-overview">
            <div class="score-circle" :class="getScoreClass(resultData.totalScore, maxScore)">
              <div class="score-number">{{ resultData.totalScore }}</div>
              <div class="score-total">/{{ maxScore }}</div>
            </div>
            <div class="score-info">
              <h2 class="exam-name">{{ examName }}</h2>
              <div class="score-details">
                <el-tag :type="getScoreTagType(resultData.totalScore, maxScore)" size="large">
                  {{ getScoreLevel(resultData.totalScore, maxScore) }}
                </el-tag>
                <span class="submit-time">
                  <el-icon><Clock /></el-icon>
                  提交时间: {{ formatDateTime(resultData.createdAt) }}
                </span>
              </div>
            </div>
          </div>
        </el-card>

        <!-- 题目详情 -->
        <el-card class="questions-detail-card" shadow="never">
          <template #header>
            <div class="card-header">
              <span class="header-title">答题详情</span>
            </div>
          </template>

          <div class="questions-list">
            <div
              v-for="(item, index) in resultData.detail"
              :key="index"
              class="question-item"
              :class="{ correct: item.earnedScore === item.fullScore && item.earnedScore > 0, wrong: item.earnedScore === 0 && item.fullScore > 0 }"
            >
              <div class="question-header">
                <div class="question-number">题目 {{ index + 1 }}</div>
                <div class="question-tags">
                  <el-tag :type="getStatusType(item.status)" size="small">
                    {{ getStatusLabel(item.status) }}
                  </el-tag>
                </div>
                <div class="question-score">
                  <span :class="item.earnedScore === item.fullScore && item.earnedScore > 0 ? 'score-correct' : item.earnedScore === 0 ? 'score-wrong' : ''">
                    {{ item.earnedScore || 0 }}/{{ item.fullScore || 0 }}分
                  </span>
                </div>
              </div>
            </div>
          </div>

          <!-- 空状态 -->
          <el-empty v-if="!resultData.detail || resultData.detail.length === 0" description="暂无题目数据" :image-size="200" />
        </el-card>

        <!-- 考试事件记录 -->
        <el-card class="incidents-card" shadow="never">
          <template #header>
            <div class="card-header incidents-toggle" @click="incidentsExpanded = !incidentsExpanded">
              <span class="header-title">考试事件记录</span>
              <el-icon :class="{ 'is-expanded': incidentsExpanded }"><ArrowRight /></el-icon>
            </div>
          </template>

          <el-collapse-transition>
            <div v-show="incidentsExpanded">
              <div v-if="incidentsLoading" class="incidents-loading">
                <el-icon class="is-loading" :size="24"><Loading /></el-icon>
                <p class="loading-text">加载中...</p>
              </div>
              <div v-else-if="incidents.length > 0">
                <el-timeline>
                  <el-timeline-item
                    v-for="(incident, index) in incidents"
                    :key="index"
                    :timestamp="formatDateTime(incident.timestamp)"
                    :color="getSeverityColor(incident.severity)"
                    placement="top"
                  >
                    <div class="incident-item">
                      <div class="incident-header">
                        <el-tag :type="getSeverityTagType(incident.severity)" size="small">
                          {{ getSeverityLabel(incident.severity) }}
                        </el-tag>
                        <span class="incident-type">{{ getIncidentTypeLabel(incident.incidentType) }}</span>
                      </div>
                      <p class="incident-desc">{{ incident.description }}</p>
                    </div>
                  </el-timeline-item>
                </el-timeline>
              </div>
              <el-empty v-else description="暂无事件记录" :image-size="100" />
            </div>
          </el-collapse-transition>
        </el-card>
      </template>

      <!-- 错误状态 -->
      <el-empty v-else description="加载成绩失败" :image-size="200">
        <el-button type="primary" @click="loadResult">重新加载</el-button>
      </el-empty>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { examTakingAPI } from '../api'
import { ElMessage } from 'element-plus'
import {
  DocumentChecked, ArrowLeft, Clock, ArrowRight, Loading
} from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const resultData = ref(null)
const examName = ref('考试结果')
const maxScore = ref(100)
const incidents = ref([])
const incidentsLoading = ref(false)
const incidentsExpanded = ref(false)

const loadResult = async () => {
  const examId = route.params.examId
  if (!examId) {
    ElMessage.error('考试ID不存在')
    router.push('/student')
    return
  }

  loading.value = true
  try {
    const res = await examTakingAPI.getResult(examId)
    
    if (res?.success && res.data) {
      resultData.value = res.data
      
      const examInfo = res.data
      if (examInfo) {
        if (examInfo.totalScore) {
          maxScore.value = examInfo.totalScore
        }
        if (examInfo.totalScore !== undefined && examInfo.totalScore !== null) {
          let total = 0
          if (examInfo.detail && Array.isArray(examInfo.detail)) {
            examInfo.detail.forEach(item => {
              if (item.fullScore) {
                total += item.fullScore
              }
            })
          }
          if (total > 0) {
            maxScore.value = total
          }
        }
      }
    } else {
      throw new Error(res?.message || '获取成绩失败')
    }
  } catch (error) {
    ElMessage.error('获取成绩失败: ' + (error.message || '未知错误'))
  } finally {
    loading.value = false
  }
}

const goBack = () => {
  router.push('/student')
}

const getScoreClass = (score, max) => {
  const ratio = score / max
  if (ratio >= 0.9) return 'excellent'
  if (ratio >= 0.8) return 'good'
  if (ratio >= 0.6) return 'pass'
  return 'fail'
}

const getScoreTagType = (score, max) => {
  const ratio = score / max
  if (ratio >= 0.9) return 'success'
  if (ratio >= 0.8) return 'primary'
  if (ratio >= 0.6) return 'warning'
  return 'danger'
}

const getScoreLevel = (score, max) => {
  const ratio = score / max
  if (ratio >= 0.9) return '优秀'
  if (ratio >= 0.8) return '良好'
  if (ratio >= 0.6) return '及格'
  return '不及格'
}

const getStatusType = (status) => {
  const map = { 
    'AC': 'success', 
    'NOT_SUBMITTED': 'info',
    'WA': 'danger',
    'CE': 'danger',
    'RE': 'danger',
    'TLE': 'warning',
    'MLE': 'warning'
  }
  return map[status] || 'info'
}

const getStatusLabel = (status) => {
  const map = { 
    'AC': '正确', 
    'NOT_SUBMITTED': '未提交',
    'WA': '错误',
    'CE': '编译错误',
    'RE': '运行错误',
    'TLE': '超时',
    'MLE': '内存超限'
  }
  return map[status] || status
}

const formatDateTime = (dateStr) => {
  if (!dateStr) return '-'
  
  let d
  try {
    if (typeof dateStr === 'string' && dateStr.includes('T') && !dateStr.includes('Z')) {
      d = new Date(dateStr.replace(' ', 'T'))
    } else {
      d = new Date(dateStr)
    }
    
    if (isNaN(d.getTime())) {
      return '-'
    }
    
    return d.toLocaleString('zh-CN', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit'
    })
  } catch (e) {
    return '-'
  }
}

const loadIncidents = async () => {
  const examId = route.params.examId
  if (!examId) return

  incidentsLoading.value = true
  try {
    const res = await examTakingAPI.getIncidents(examId)
    if (res?.success && res.data) {
      incidents.value = Array.isArray(res.data) ? res.data : []
    } else {
      incidents.value = []
    }
  } catch (error) {
    incidents.value = []
  } finally {
    incidentsLoading.value = false
  }
}

const getSeverityColor = (severity) => {
  if (severity === 'HIGH') return 'var(--color-danger)'
  if (severity === 'MEDIUM') return 'var(--color-warning)'
  return 'var(--color-primary)'
}

const getSeverityTagType = (severity) => {
  if (severity === 'HIGH') return 'danger'
  if (severity === 'MEDIUM') return 'warning'
  return ''
}

const getSeverityLabel = (severity) => {
  const map = { HIGH: '高危', MEDIUM: '中危', LOW: '低危' }
  return map[severity] || severity || '未知'
}

const getIncidentTypeLabel = (type) => {
  const map = {
    SCREEN_SWITCH: '切屏',
    COPY_PASTE: '复制粘贴',
    SWITCH_SCREEN_DURATION: '长时间切屏',
    EXIT_FULLSCREEN: '退出全屏'
  }
  return map[type] || type || '其他'
}

onMounted(() => {
  loadResult()
  loadIncidents()
})
</script>

<style scoped>
.exam-result-view {
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

/* 页面头部 */
.page-header {
  background: var(--gradient-header);
  padding: var(--spacing-7) var(--spacing-5);
  color: var(--color-bg-primary);
}

.header-content {
  max-width: 1200px;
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

/* 页面内容 */
.page-content {
  max-width: 1200px;
  margin: 0 auto;
  padding: var(--spacing-6) var(--spacing-5);
}

.loading-container {
  padding: var(--spacing-10) 0;
}

/* 成绩概览卡片 */
.score-overview-card {
  margin-bottom: var(--spacing-6);
}

.score-overview {
  display: flex;
  align-items: center;
  gap: var(--spacing-10);
  flex-wrap: wrap;
}

.score-circle {
  width: 140px;
  height: 140px;
  border-radius: 50%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border: 8px solid;
  flex-shrink: 0;
}

.score-circle.excellent {
  border-color: var(--color-success);
  color: var(--color-success);
}

.score-circle.good {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.score-circle.pass {
  border-color: var(--color-warning);
  color: var(--color-warning);
}

.score-circle.fail {
  border-color: var(--color-danger);
  color: var(--color-danger);
}

.score-number {
  font-size: 48px;
  font-weight: var(--font-weight-bold);
  line-height: 1;
}

.score-total {
  font-size: var(--font-size-xl);
  color: var(--color-text-placeholder);
}

.score-info {
  flex: 1;
  min-width: 200px;
}

.exam-name {
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin: 0 0 var(--spacing-4) 0;
}

.score-details {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
  flex-wrap: wrap;
}

.submit-time {
  color: var(--color-text-placeholder);
  font-size: var(--font-size-base);
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
}

/* 题目详情卡片 */
.questions-detail-card {
  margin-bottom: var(--spacing-6);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--spacing-3);
}

.header-title {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
}

.questions-list {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-5);
}

.question-item {
  border: 1px solid var(--color-border-lighter);
  border-radius: var(--radius-md);
  padding: var(--spacing-5);
  transition: all var(--transition-base);
}

.question-item:hover {
  box-shadow: var(--shadow-md);
}

.question-item.correct {
  border-left: 4px solid var(--color-success);
}

.question-item.wrong {
  border-left: 4px solid var(--color-danger);
}

.question-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
  margin-bottom: var(--spacing-4);
  flex-wrap: wrap;
}

.question-number {
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.question-tags {
  display: flex;
  gap: var(--spacing-2);
  flex-wrap: wrap;
}

.question-score {
  margin-left: auto;
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
}

.score-correct {
  color: var(--color-success);
}

.score-wrong {
  color: var(--color-danger);
}

/* 响应式 */
@media (max-width: 768px) {
  .score-overview {
    flex-direction: column;
    text-align: center;
  }

  .question-header {
    flex-direction: column;
    align-items: flex-start;
  }

  .question-score {
    margin-left: 0;
  }
}

/* 考试事件记录 */
.incidents-card {
  margin-bottom: var(--spacing-6);
}

.incidents-card .card-header .el-icon {
  transition: transform var(--transition-base);
  font-size: var(--font-size-md);
  color: var(--color-text-placeholder);
}

.incidents-card .card-header .el-icon.is-expanded {
  transform: rotate(90deg);
}

.incidents-toggle {
  cursor: pointer;
}

.incidents-loading {
  text-align: center;
  padding: var(--spacing-5);
}

.loading-text {
  color: var(--color-text-placeholder);
  margin-top: var(--spacing-2);
}

.incident-item {
  padding: var(--spacing-1) 0;
}

.incident-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  margin-bottom: var(--spacing-1);
}

.incident-type {
  font-size: var(--font-size-base);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.incident-desc {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
  line-height: 1.6;
}
</style>
