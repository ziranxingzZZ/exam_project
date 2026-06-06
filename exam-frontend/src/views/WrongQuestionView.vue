<template>
  <div class="wrong-question-view">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" color="var(--color-danger)"><DocumentRemove /></el-icon>
          <div class="title-text">
            <h1>错题本</h1>
            <p>温故知新，查漏补缺</p>
          </div>
        </div>
        <div class="header-right">
          <div class="header-stats" v-if="userStore.isLoggedIn && userStore.userRole === 'STUDENT'">
            <div class="stat-badge">
              <el-icon><Collection /></el-icon>
              <span>错题: {{ wrongCount }}</span>
            </div>
            <div class="stat-badge success">
              <el-icon><CircleCheck /></el-icon>
              <span>已掌握: {{ masteredCount }}</span>
            </div>
            <div class="stat-badge star">
              <el-icon><Star /></el-icon>
              <span>已收藏: {{ starredCount }}</span>
            </div>
          </div>
          <div class="view-toggle" v-if="userStore.isLoggedIn && userStore.userRole === 'STUDENT'">
            <el-radio-group v-model="currentView" size="small">
              <el-radio-button label="list">错题列表</el-radio-button>
              <el-radio-button label="analysis">知识点分析</el-radio-button>
            </el-radio-group>
          </div>
        </div>
      </div>
    </div>

    <div class="page-content">
      <!-- 未登录提示 -->
      <div v-if="!userStore.isLoggedIn" class="auth-prompt">
        <el-card class="prompt-card" shadow="hover">
          <div class="prompt-content">
            <el-icon :size="64" color="var(--color-warning)"><Warning /></el-icon>
            <h2>请先登录</h2>
            <p>登录后即可查看错题本</p>
            <el-button type="primary" size="large" @click="$router.push('/login')">
              <el-icon><User /></el-icon>
              立即登录
            </el-button>
          </div>
        </el-card>
      </div>

      <!-- 权限不足提示 -->
      <div v-else-if="userStore.userRole !== 'STUDENT'" class="auth-prompt">
        <el-card class="prompt-card" shadow="hover">
          <div class="prompt-content">
            <el-icon :size="64" color="var(--color-text-placeholder)"><InfoFilled /></el-icon>
            <h2>仅限学生访问</h2>
            <p>当前页面仅对学生用户开放</p>
            <el-button @click="$router.push('/')">返回首页</el-button>
          </div>
        </el-card>
      </div>

      <!-- 错题本主界面 -->
      <template v-else>
        <!-- 错题列表视图 -->
        <template v-if="currentView === 'list'">
          <!-- 筛选器 -->
          <div class="filter-section">
            <div class="filter-row">
              <el-radio-group v-model="filterMode" size="small">
                <el-radio-button label="active">待复习</el-radio-button>
                <el-radio-button label="mastered">已掌握</el-radio-button>
                <el-radio-button label="starred">已收藏</el-radio-button>
                <el-radio-button label="all">全部</el-radio-button>
              </el-radio-group>
              <el-select v-model="filterCourseId" placeholder="全部课程" clearable size="small" style="width: 160px; margin-left: 12px;">
                <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
              <el-select v-model="filterType" placeholder="全部题型" clearable size="small" style="width: 130px; margin-left: 8px;">
                <el-option label="编程题" value="PROGRAMMING" />
                <el-option label="单选题" value="SINGLE_CHOICE" />
                <el-option label="多选题" value="MULTIPLE_CHOICE" />
                <el-option label="判断题" value="TRUE_FALSE" />
                <el-option label="填空题" value="FILL_BLANK" />
              </el-select>
              <el-date-picker
                v-model="filterTimeRange"
                type="daterange"
                range-separator="至"
                start-placeholder="开始日期"
                end-placeholder="结束日期"
                value-format="YYYY-MM-DD"
                size="small"
                style="width: 260px; margin-left: 8px;"
              />
            </div>
            <div class="filter-actions">
              <el-button type="warning" @click="startBatchPractice" :disabled="wrongQuestions.length === 0">
                <el-icon><EditPen /></el-icon>错题重练
              </el-button>
              <el-button type="primary" @click="loadWrongQuestions" :loading="loading" :icon="Refresh" circle />
            </div>
          </div>

          <!-- 错题列表 -->
          <div v-if="filteredQuestions.length > 0" class="question-list">
            <el-card 
              v-for="question in filteredQuestions" 
              :key="question.id" 
              class="question-card"
              :class="{ 'starred-card': isQuestionStarred(question.id) }"
              shadow="hover"
            >
              <div class="question-header">
                <div class="question-info">
                  <el-tag :type="getDifficultyType(question.difficulty)" size="small">
                    {{ getDifficultyLabel(question.difficulty) }}
                  </el-tag>
                  <el-tag type="info" size="small">{{ getTypeLabel(question.type) }}</el-tag>
                  <span class="question-title">{{ question.title }}</span>
                </div>
                <div class="question-actions">
                  <el-button
                    :icon="isQuestionStarred(question.id) ? StarFilled : Star"
                    circle
                    text
                    size="small"
                    :type="isQuestionStarred(question.id) ? 'warning' : 'default'"
                    @click="toggleStar(question.id)"
                    :loading="starringId === question.id"
                  />
                  <el-button
                    type="info"
                    size="small"
                    @click="toggleExplanation(question.id)"
                  >
                    <el-icon><Reading /></el-icon>查看解析
                  </el-button>
                  <el-button
                    type="primary"
                    size="small"
                    @click="practiceQuestion(question)"
                  >
                    重新练习
                  </el-button>
                  <el-dropdown trigger="click">
                    <el-button :icon="More" circle text size="small" />
                    <template #dropdown>
                      <el-dropdown-menu>
                        <el-dropdown-item 
                          v-if="!isQuestionMastered(question.id)"
                          :icon="CircleCheck"
                          @click="markAsMastered(question.id)"
                        >
                          标记已掌握
                        </el-dropdown-item>
                        <el-dropdown-item :icon="Edit" @click="openNoteDialog(question)">
                          添加笔记
                        </el-dropdown-item>
                        <el-dropdown-item :icon="Delete" @click="removeFromWrongBook(question.id)" divided>
                          从错题本移除
                        </el-dropdown-item>
                      </el-dropdown-menu>
                    </template>
                  </el-dropdown>
                </div>
              </div>
              
              <div class="question-body">
                <p class="question-desc">{{ question.description }}</p>
                
                <!-- 显示笔记 -->
                <div v-if="questionNotes[question.id]" class="question-note">
                  <div class="note-header">
                    <el-icon><Document /></el-icon>
                    <span>我的笔记</span>
                  </div>
                  <p class="note-content">{{ questionNotes[question.id] }}</p>
                </div>

                <!-- 显示解析 -->
                <div v-if="expandedExplanations[question.id]" class="question-explanation">
                  <div v-if="explanationLoading[question.id]" class="explanation-loading">
                    <el-skeleton :rows="3" animated />
                  </div>
                  <div v-else class="explanation-content">
                    <div class="explanation-header">
                      <el-icon><Reading /></el-icon>
                      <span>题目解析</span>
                    </div>
                    <p v-if="questionExplanations[question.id]">{{ questionExplanations[question.id] }}</p>
                    <p v-else class="no-explanation">暂无解析</p>
                  </div>
                </div>
              </div>

              <div class="question-footer">
                <div class="wrong-info">
                  <el-tag type="danger" size="small" effect="dark">
                    错误 {{ getWrongCount(question.id) }} 次
                  </el-tag>
                  <span v-if="isQuestionMastered(question.id)" class="mastered-badge">
                    <el-icon><CircleCheck /></el-icon>
                    已掌握
                  </span>
                  <span v-if="isQuestionStarred(question.id)" class="starred-badge">
                    <el-icon><StarFilled /></el-icon>
                    已收藏
                  </span>
                </div>
              </div>
            </el-card>
          </div>

          <!-- 空状态 -->
          <el-empty 
            v-else 
            :description="getEmptyDescription()" 
            :image-size="200"
          >
            <el-button type="primary" @click="$router.push('/practice')">去练习</el-button>
          </el-empty>
        </template>

        <!-- 知识点分析视图 -->
        <template v-if="currentView === 'analysis'">
          <div class="analysis-section">
            <div class="analysis-header">
              <h3>知识点错题分布</h3>
              <el-button type="primary" @click="loadKnowledgeAnalysis" :loading="analysisLoading" :icon="Refresh" circle size="small" />
            </div>

            <div v-if="analysisLoading" class="analysis-loading">
              <el-skeleton :rows="5" animated />
            </div>

            <template v-else>
              <div v-if="knowledgeAnalysis.length > 0" class="analysis-content">
                <!-- 图表区域 -->
                <el-card class="chart-card" shadow="hover">
                  <div class="chart-container">
                    <VChart :option="pieChartOption" autoresize style="height: 350px;" />
                  </div>
                </el-card>

                <!-- 表格区域 -->
                <el-card class="table-card" shadow="hover">
                  <el-table :data="knowledgeAnalysis" stripe style="width: 100%">
                    <el-table-column prop="knowledgePoint" label="知识点" min-width="160" />
                    <el-table-column prop="wrongCount" label="错题数量" width="120" align="center">
                      <template #default="{ row }">
                        <el-tag type="danger" effect="dark" size="small">{{ row.wrongCount }}</el-tag>
                      </template>
                    </el-table-column>
                    <el-table-column prop="masteryRate" label="掌握率" width="200" align="center">
                      <template #default="{ row }">
                        <div class="mastery-cell">
                          <el-progress 
                            :percentage="row.masteryRate" 
                            :color="getMasteryColor(row.masteryRate)"
                            :stroke-width="14"
                            :text-inside="true"
                          />
                        </div>
                      </template>
                    </el-table-column>
                    <el-table-column prop="masteredCount" label="已掌握" width="100" align="center">
                      <template #default="{ row }">
                        <span class="mastered-text">{{ row.masteredCount || 0 }}</span>
                      </template>
                    </el-table-column>
                    <el-table-column prop="totalCount" label="总题数" width="100" align="center">
                      <template #default="{ row }">
                        <span class="total-text">{{ row.totalCount || 0 }}</span>
                      </template>
                    </el-table-column>
                  </el-table>
                </el-card>
              </div>

              <el-empty v-else description="暂无知识点分析数据" :image-size="160">
                <el-button type="primary" @click="loadKnowledgeAnalysis">重新加载</el-button>
              </el-empty>
            </template>
          </div>
        </template>
      </template>
    </div>

    <!-- 笔记对话框 -->
    <el-dialog v-model="noteDialogVisible" title="添加笔记" width="500px">
      <el-input
        v-model="currentNote"
        type="textarea"
        :rows="6"
        placeholder="记录这道题的解题思路、注意事项等..."
      />
      <template #footer>
        <el-button @click="noteDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveNote" :loading="savingNote">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../store/user'
import { wrongQuestionAPI, practiceAPI, courseAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  DocumentRemove, Warning, InfoFilled, User,
  Collection, CircleCheck, Refresh, More, EditPen,
  Edit, Delete, Document, Star, StarFilled, Reading
} from '@element-plus/icons-vue'
import VChart from 'vue-echarts'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { PieChart, BarChart } from 'echarts/charts'
import {
  TitleComponent,
  TooltipComponent,
  LegendComponent,
  GridComponent
} from 'echarts/components'

use([
  CanvasRenderer,
  PieChart,
  BarChart,
  TitleComponent,
  TooltipComponent,
  LegendComponent,
  GridComponent
])

const router = useRouter()
const userStore = useUserStore()

const wrongQuestions = ref([])
const wrongDetails = ref({})
const questionNotes = ref({})
const questionStarred = ref({})
const loading = ref(false)
const filterMode = ref('active')
const filterCourseId = ref(null)
const filterType = ref(null)
const filterTimeRange = ref(null)
const courses = ref([])
const noteDialogVisible = ref(false)
const currentNoteQuestion = ref(null)
const currentNote = ref('')
const savingNote = ref(false)
const starringId = ref(null)
const currentView = ref('list')

// 解析相关
const expandedExplanations = ref({})
const questionExplanations = ref({})
const explanationLoading = ref({})

// 知识点分析
const knowledgeAnalysis = ref([])
const analysisLoading = ref(false)

const wrongCount = computed(() => {
  return Object.values(wrongDetails.value).filter(d => !d?.masteredAt).length
})

const masteredCount = computed(() => {
  return Object.values(wrongDetails.value).filter(d => d?.masteredAt).length
})

const starredCount = computed(() => {
  return Object.values(questionStarred.value).filter(v => !!v).length
})

const filteredQuestions = computed(() => {
  let result = wrongQuestions.value
  if (filterMode.value === 'starred') {
    result = result.filter(q => isQuestionStarred(q.id))
  }
  if (filterMode.value === 'mastered') {
    result = result.filter(q => isQuestionMastered(q.id))
  }
  if (filterMode.value === 'active') {
    result = result.filter(q => !isQuestionMastered(q.id))
  }
  if (filterCourseId.value) {
    result = result.filter(q => q.courseId === filterCourseId.value)
  }
  if (filterType.value) {
    result = result.filter(q => q.type === filterType.value)
  }
  if (filterTimeRange.value && filterTimeRange.value.length === 2) {
    const [start, end] = filterTimeRange.value
    result = result.filter(q => {
      const d = q.createdAt || q.addedAt || q.createTime
      return d && d >= start && d <= end
    })
  }
  return result
})

const pieChartOption = computed(() => {
  if (!knowledgeAnalysis.value.length) {
    return {
      title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)', fontSize: 14 } }
    }
  }
  const data = knowledgeAnalysis.value.map(item => ({
    name: item.knowledgePoint,
    value: item.wrongCount
  }))
  return {
    title: {
      text: '错题知识点分布',
      left: 'center',
      textStyle: { fontSize: 16, color: 'var(--color-text-primary)' }
    },
    tooltip: {
      trigger: 'item',
      formatter: '{b}: {c}题 ({d}%)'
    },
    legend: {
      orient: 'vertical',
      left: 'left',
      top: 'middle',
      type: 'scroll'
    },
    series: [
      {
        name: '错题分布',
        type: 'pie',
        radius: ['35%', '65%'],
        center: ['60%', '55%'],
        avoidLabelOverlap: true,
        itemStyle: {
          borderRadius: 6,
          borderColor: 'var(--color-bg-primary)',
          borderWidth: 2
        },
        label: {
          show: true,
          formatter: '{b}\n{c}题'
        },
        emphasis: {
          label: {
            show: true,
            fontSize: 14,
            fontWeight: 'bold'
          }
        },
        data
      }
    ],
    color: ['var(--color-danger)', 'var(--color-warning)', 'var(--color-primary)', 'var(--color-success)', 'var(--color-text-secondary)', 'var(--color-accent)', 'var(--color-cyan)', 'var(--color-accent-light-5)', 'var(--color-warning-light-3)', 'var(--color-primary-light-3)']
  }
})

const getDifficultyType = (difficulty) => {
  const types = {
    'EASY': 'success',
    'MEDIUM': 'warning',
    'HARD': 'danger'
  }
  return types[difficulty] || 'info'
}

const getDifficultyLabel = (difficulty) => {
  const labels = {
    'EASY': '简单',
    'MEDIUM': '中等',
    'HARD': '困难'
  }
  return labels[difficulty] || difficulty
}

const getTypeLabel = (type) => {
  const labels = {
    'PROGRAMMING': '编程题',
    'SINGLE_CHOICE': '单选题',
    'MULTIPLE_CHOICE': '多选题',
    'TRUE_FALSE': '判断题',
    'FILL_BLANK': '填空题'
  }
  return labels[type] || type
}

const getWrongCount = (questionId) => {
  return wrongDetails.value[questionId]?.wrongCount || 0
}

const isQuestionMastered = (questionId) => {
  return !!wrongDetails.value[questionId]?.masteredAt
}

const isQuestionStarred = (questionId) => {
  return !!questionStarred.value[questionId]
}

const getMasteryColor = (rate) => {
  if (rate >= 80) return 'var(--color-success)'
  if (rate >= 50) return 'var(--color-warning)'
  return 'var(--color-danger)'
}

const getEmptyDescription = () => {
  if (filterMode.value === 'starred') {
    return '还没有收藏的错题'
  }
  if (filterMode.value === 'mastered') {
    return '还没有掌握的题目'
  } else if (filterMode.value === 'all') {
    return '错题本是空的'
  }
  return '太棒了，没有待复习的错题'
}

const loadWrongQuestions = async () => {
  loading.value = true
  try {
    const includeMastered = filterMode.value !== 'active' || filterMode.value === 'starred'
    const response = await wrongQuestionAPI.list(true)
    
    if (response && response.success && response.data) {
      wrongQuestions.value = response.data
      // 加载每个错题的详细信息
      for (const q of wrongQuestions.value) {
        try {
          const detailRes = await wrongQuestionAPI.getDetail(q.id)
          if (detailRes && detailRes.success && detailRes.data) {
            wrongDetails.value[q.id] = detailRes.data
            if (detailRes.data.note) {
              questionNotes.value[q.id] = detailRes.data.note
            }
            if (detailRes.data.starred !== undefined) {
              questionStarred.value[q.id] = detailRes.data.starred
            }
          }
        } catch (e) {
          // 静默处理错题详情加载失败
        }
        // 从列表响应中读取 starred 字段
        if (q.starred !== undefined && questionStarred.value[q.id] === undefined) {
          questionStarred.value[q.id] = q.starred
        }
      }
      ElMessage.success('错题本加载成功！')
    } else if (response && !response.success) {
      ElMessage.error(response.message || '加载错题本失败')
    }
  } catch (error) {
    let errorMsg = '加载错题本失败'
    if (error && typeof error === 'object') {
      if (error.data?.message) {
        errorMsg = error.data.message
      } else if (error.originalError?.response?.data?.message) {
        errorMsg = error.originalError.response.data.message
      } else if (error.message) {
        errorMsg = error.message
      }
    } else if (typeof error === 'string') {
      errorMsg = error
    }
    ElMessage.error(errorMsg)
  } finally {
    loading.value = false
  }
}

const toggleStar = async (questionId) => {
  starringId.value = questionId
  try {
    const response = await wrongQuestionAPI.toggleStar(questionId)
    if (response && response.success) {
      questionStarred.value[questionId] = !questionStarred.value[questionId]
      ElMessage.success(questionStarred.value[questionId] ? '已收藏' : '已取消收藏')
    } else {
      ElMessage.error(response?.message || '操作失败')
    }
  } catch (error) {
    ElMessage.error('收藏操作失败')
  } finally {
    starringId.value = null
  }
}

const loadKnowledgeAnalysis = async () => {
  analysisLoading.value = true
  try {
    const response = await wrongQuestionAPI.getKnowledgePointAnalysis()
    if (response && response.success && response.data) {
      knowledgeAnalysis.value = response.data
    } else if (response && !response.success) {
      ElMessage.error(response.message || '加载知识点分析失败')
    }
  } catch (error) {
    ElMessage.error('加载知识点分析失败')
  } finally {
    analysisLoading.value = false
  }
}

const practiceQuestion = (question) => {
  router.push({ name: 'WrongQuestionPractice' })
}

const startBatchPractice = () => {
  router.push({ name: 'WrongQuestionPractice' })
}

const markAsMastered = async (questionId) => {
  try {
    await ElMessageBox.confirm('确定将这道题标记为已掌握吗？', '确认', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await wrongQuestionAPI.markMastered(questionId)
    ElMessage.success('已标记为掌握')
    await loadWrongQuestions()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('操作失败')
    }
  }
}

const openNoteDialog = (question) => {
  currentNoteQuestion.value = question
  currentNote.value = questionNotes.value[question.id] || ''
  noteDialogVisible.value = true
}

const saveNote = async () => {
  if (!currentNoteQuestion.value) return
  savingNote.value = true
  try {
    await wrongQuestionAPI.updateNote(currentNoteQuestion.value.id, currentNote.value)
    questionNotes.value[currentNoteQuestion.value.id] = currentNote.value
    ElMessage.success('笔记保存成功')
    noteDialogVisible.value = false
  } catch (error) {
    ElMessage.error('保存笔记失败')
  } finally {
    savingNote.value = false
  }
}

const removeFromWrongBook = async (questionId) => {
  try {
    await ElMessageBox.confirm('确定将这道题从错题本移除吗？', '确认', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await wrongQuestionAPI.remove(questionId)
    ElMessage.success('已从错题本移除')
    await loadWrongQuestions()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('操作失败')
    }
  }
}

const toggleExplanation = async (questionId) => {
  if (expandedExplanations.value[questionId]) {
    expandedExplanations.value[questionId] = false
    return
  }
  expandedExplanations.value[questionId] = true
  const question = wrongQuestions.value.find(q => q.id === questionId)
  if (!questionExplanations.value[questionId]) {
    explanationLoading.value[questionId] = true
    try {
      const response = await wrongQuestionAPI.getDetail(questionId)
      if (response && response.success && response.data) {
        question.explanationText = response.data.explanationText || '暂无解析'
        question.explanationImageUrl = response.data.explanationImageUrl
        question._explanationLoaded = true
        questionExplanations.value[questionId] = question.explanationText
      } else {
        questionExplanations.value[questionId] = '暂无解析'
      }
    } catch (error) {
      questionExplanations.value[questionId] = '加载解析失败'
    } finally {
      explanationLoading.value[questionId] = false
    }
  }
}

const loadCourses = async () => {
  try {
    const response = await courseAPI.list()
    if (response && response.success && response.data) {
      courses.value = response.data
    }
  } catch (error) {
    // 静默处理课程列表加载失败
  }
}

// 切换到知识点分析视图时自动加载数据
watch(currentView, (val) => {
  if (val === 'analysis' && knowledgeAnalysis.value.length === 0) {
    loadKnowledgeAnalysis()
  }
})

onMounted(() => {
  if (userStore.isLoggedIn && userStore.userRole === 'STUDENT') {
    loadWrongQuestions()
    loadCourses()
  }
})
</script>

<style scoped>
.wrong-question-view {
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

/* 页面头部 */
.page-header {
  background: var(--gradient-header);
  padding: var(--spacing-10) var(--spacing-5);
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

.header-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: var(--spacing-3);
}

.header-stats {
  display: flex;
  gap: var(--spacing-3);
}

.stat-badge {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  background: rgba(255, 255, 255, 0.1);
  padding: var(--spacing-2) var(--spacing-4);
  border-radius: var(--radius-full);
  font-size: var(--font-size-base);
}

.stat-badge.success {
  background: rgba(16, 185, 129, 0.2);
  color: var(--color-success);
}

.stat-badge.star {
  background: rgba(245, 158, 11, 0.2);
  color: var(--color-warning);
}

.view-toggle :deep(.el-radio-button__inner) {
  background: rgba(255, 255, 255, 0.1);
  border-color: rgba(255, 255, 255, 0.2);
  color: rgba(255, 255, 255, 0.8);
}

.view-toggle :deep(.el-radio-button__original-radio:checked + .el-radio-button__inner) {
  background: var(--color-primary);
  border-color: var(--color-primary);
  color: var(--color-bg-primary);
}

/* 页面内容 */
.page-content {
  max-width: 1200px;
  margin: 0 auto;
  padding: var(--spacing-6) var(--spacing-5);
}

/* 筛选器 */
.filter-section {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-6);
  flex-wrap: wrap;
  gap: var(--spacing-3);
}

.filter-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--spacing-1);
}

.filter-actions {
  display: flex;
  gap: var(--spacing-2);
  align-items: center;
}

/* 认证提示 */
.auth-prompt {
  display: flex;
  justify-content: center;
  padding: var(--spacing-14) var(--spacing-5);
}

.prompt-card {
  max-width: 400px;
  text-align: center;
}

.prompt-content {
  padding: var(--spacing-10);
}

.prompt-content h2 {
  margin: var(--spacing-6) 0 var(--spacing-3);
  color: var(--color-text-primary);
}

.prompt-content p {
  color: var(--color-text-regular);
  margin-bottom: var(--spacing-6);
}

/* 错题列表 */
.question-list {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-4);
}

.question-card {
  border-radius: var(--radius-lg);
  border: 1px solid var(--color-border-lighter);
  transition: all var(--transition-base);
}

.question-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-lg);
}

.question-card.starred-card {
  border-color: var(--color-warning);
  box-shadow: var(--shadow-warning);
}

.question-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-4);
}

.question-info {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
  flex-wrap: wrap;
}

.question-title {
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.question-actions {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
}

.question-body {
  margin-bottom: var(--spacing-4);
}

.question-desc {
  color: var(--color-text-regular);
  line-height: 1.6;
  margin: 0;
}

.question-note {
  margin-top: var(--spacing-4);
  padding: var(--spacing-4);
  background: var(--color-warning-light-9);
  border-radius: var(--radius-md);
  border-left: 4px solid var(--color-warning);
}

.note-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  color: var(--color-warning);
  font-size: var(--font-size-base);
  font-weight: var(--font-weight-medium);
  margin-bottom: var(--spacing-2);
}

.note-content {
  color: var(--color-text-regular);
  margin: 0;
  line-height: 1.6;
}

.question-explanation {
  margin-top: var(--spacing-4);
  padding: var(--spacing-4);
  background: var(--color-primary-light-9);
  border-radius: var(--radius-md);
  border-left: 4px solid var(--color-primary);
}

.explanation-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  color: var(--color-primary);
  font-size: var(--font-size-base);
  font-weight: var(--font-weight-medium);
  margin-bottom: var(--spacing-2);
}

.explanation-content p {
  color: var(--color-text-regular);
  margin: 0;
  line-height: 1.6;
}

.no-explanation {
  color: var(--color-text-placeholder);
  font-style: italic;
}

.explanation-loading {
  padding: var(--spacing-2) 0;
}

.question-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: var(--spacing-4);
  border-top: 1px solid var(--color-border-lighter);
}

.wrong-info {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.mastered-badge {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  color: var(--color-success);
  font-size: var(--font-size-base);
}

.starred-badge {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  color: var(--color-warning);
  font-size: var(--font-size-base);
}

/* 知识点分析 */
.analysis-section {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-5);
}

.analysis-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.analysis-header h3 {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin: 0;
}

.analysis-loading {
  padding: var(--spacing-5);
}

.analysis-content {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-5);
}

.chart-card {
  border-radius: var(--radius-lg);
}

.chart-container {
  width: 100%;
}

.table-card {
  border-radius: var(--radius-lg);
}

.mastery-cell {
  width: 100%;
  padding: 0 var(--spacing-2);
}

.mastered-text {
  color: var(--color-success);
  font-weight: var(--font-weight-semibold);
}

.total-text {
  color: var(--color-text-regular);
  font-weight: var(--font-weight-medium);
}

/* 响应式 */
@media (max-width: 768px) {
  .header-content {
    flex-direction: column;
    gap: var(--spacing-5);
    text-align: center;
  }

  .header-right {
    align-items: center;
  }

  .header-stats {
    flex-wrap: wrap;
    justify-content: center;
  }

  .question-header {
    flex-direction: column;
    align-items: flex-start;
    gap: var(--spacing-3);
  }

  .question-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
