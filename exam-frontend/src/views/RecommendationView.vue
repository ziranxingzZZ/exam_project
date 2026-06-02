<template>
  <div class="recommendation-view">
    <el-row :gutter="20">
      <el-col :span="16">
        <el-card class="main-card" shadow="never" v-loading="loading">
          <template #header>
            <div class="card-header">
              <span class="title">个性化学习推荐</span>
              <el-button type="primary" @click="loadRecommendations" :loading="loading">
                <el-icon><Refresh /></el-icon>刷新
              </el-button>
            </div>
          </template>

          <div v-if="data">
            <div class="stats-row">
              <el-statistic title="错题总数" :value="data.totalWrongQuestions">
                <template #suffix>
                  <el-text type="danger">道</el-text>
                </template>
              </el-statistic>
              <el-statistic title="近期正确率" :value="data.recentAccuracy.toFixed(1)">
                <template #suffix>
                  <el-text type="success">%</el-text>
                </template>
              </el-statistic>
              <el-statistic title="薄弱知识点" :value="data.weakKnowledgePoints?.length || 0">
                <template #suffix>
                  <el-text type="warning">个</el-text>
                </template>
              </el-statistic>
              <el-statistic title="推荐题目" :value="data.recommendedQuestions?.length || 0">
                <template #suffix>
                  <el-text type="primary">道</el-text>
                </template>
              </el-statistic>
            </div>

            <el-divider />

            <div class="section">
              <h3><el-icon><Warning /></el-icon> 薄弱知识点分析</h3>
              <el-empty v-if="!data.weakKnowledgePoints?.length" description="暂无薄弱知识点，继续保持！" :image-size="100" />
              <div v-else class="knowledge-points">
                <el-card v-for="(kp, index) in data.weakKnowledgePoints" :key="index" class="kp-card" shadow="hover">
                  <div class="kp-header">
                    <span class="kp-name">{{ kp.knowledgePoint }}</span>
                    <el-tag :type="getMasteryTagType(kp.masteryLevel)">
                      掌握度 {{ kp.masteryLevel }}%
                    </el-tag>
                  </div>
                  <div class="kp-stats">
                    <span>错误次数: {{ kp.errorCount }}</span>
                    <span>尝试次数: {{ kp.attemptCount }}</span>
                  </div>
                  <el-progress 
                    :percentage="kp.masteryLevel" 
                    :color="getProgressColor(kp.masteryLevel)"
                    :stroke-width="10"
                  />
                </el-card>
              </div>
            </div>

            <el-divider />

            <div class="section">
              <h3><el-icon><Document /></el-icon> 推荐题目</h3>
              <el-empty v-if="!data.recommendedQuestions?.length" description="暂无推荐题目" :image-size="100" />
              <el-table v-else :data="data.recommendedQuestions" stripe style="width: 100%">
                <el-table-column prop="title" label="题目" min-width="200">
                  <template #default="scope">
                    <el-text truncated>{{ scope.row.title }}</el-text>
                  </template>
                </el-table-column>
                <el-table-column prop="difficulty" label="难度" width="100">
                  <template #default="scope">
                    <el-tag :type="getDifficultyTagType(scope.row.difficulty)" size="small">
                      {{ getDifficultyLabel(scope.row.difficulty) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="knowledgePoint" label="知识点" width="150">
                  <template #default="scope">
                    <el-text truncated>{{ scope.row.knowledgePoint || '-' }}</el-text>
                  </template>
                </el-table-column>
                <el-table-column prop="reason" label="推荐理由" min-width="180">
                  <template #default="scope">
                    <el-text type="info">{{ scope.row.reason }}</el-text>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="100" fixed="right">
                  <template #default="scope">
                    <el-button size="small" type="primary" link @click="goToQuestion(scope.row.questionId)">
                      开始练习
                    </el-button>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </div>
        </el-card>
      </el-col>

      <el-col :span="8">
        <el-card class="plan-card" shadow="never" v-if="data?.studyPlan">
          <template #header>
            <div class="card-header">
              <span class="title">学习计划</span>
            </div>
          </template>

          <div class="plan-section">
            <h4><el-icon><Clock /></el-icon> 预计每日学习时间</h4>
            <div class="time-display">
              <span class="time-value">{{ data.studyPlan.estimatedDailyTime }}</span>
              <span class="time-unit">分钟</span>
            </div>
          </div>

          <div class="plan-section" v-if="data.studyPlan.focusAreas?.length">
            <h4><el-icon><Aim /></el-icon> 重点攻克领域</h4>
            <el-tag 
              v-for="(area, index) in data.studyPlan.focusAreas" 
              :key="index" 
              type="warning"
              class="focus-tag"
            >
              {{ area }}
            </el-tag>
          </div>

          <div class="plan-section" v-if="data.studyPlan.dailySuggestions?.length">
            <h4><el-icon><List /></el-icon> 每日建议</h4>
            <el-timeline>
              <el-timeline-item 
                v-for="(suggestion, index) in data.studyPlan.dailySuggestions" 
                :key="index"
                :type="index === 0 ? 'primary' : 'info'"
              >
                {{ suggestion }}
              </el-timeline-item>
            </el-timeline>
          </div>
        </el-card>

        <el-card class="quick-actions" shadow="never">
          <template #header>
            <span class="title">快捷操作</span>
          </template>
          <div class="action-buttons">
            <el-button type="primary" @click="$router.push('/wrong-questions')">
              <el-icon><Collection /></el-icon>错题本
            </el-button>
            <el-button type="success" @click="$router.push('/practice')">
              <el-icon><Edit /></el-icon>开始练习
            </el-button>
            <el-button type="info" @click="$router.push('/analytics')">
              <el-icon><TrendCharts /></el-icon>学习统计
            </el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Refresh, Warning, Document, Clock, Aim, List, Collection, Edit, TrendCharts } from '@element-plus/icons-vue'
import { recommendationAPI } from '../api'

const router = useRouter()
const loading = ref(false)
const data = ref(null)

onMounted(async () => {
  await loadRecommendations()
})

const loadRecommendations = async () => {
  loading.value = true
  try {
    const response = await recommendationAPI.getPersonalized()
    if (response && response.success !== false) {
      data.value = response.data || response
    }
  } catch (error) {
    ElMessage.error('获取推荐失败')
  } finally {
    loading.value = false
  }
}

const getMasteryTagType = (level) => {
  if (level >= 80) return 'success'
  if (level >= 60) return 'warning'
  return 'danger'
}

const getProgressColor = (level) => {
  if (level >= 80) return 'var(--color-success)'
  if (level >= 60) return 'var(--color-warning)'
  return 'var(--color-danger)'
}

const getDifficultyTagType = (difficulty) => {
  switch (difficulty) {
    case 'EASY': return 'success'
    case 'MEDIUM': return 'warning'
    case 'HARD': return 'danger'
    default: return 'info'
  }
}

const getDifficultyLabel = (difficulty) => {
  switch (difficulty) {
    case 'EASY': return '简单'
    case 'MEDIUM': return '中等'
    case 'HARD': return '困难'
    default: return difficulty || '未知'
  }
}

const goToQuestion = (questionId) => {
  router.push(`/practice?questionId=${questionId}`)
}
</script>

<style scoped>
.recommendation-view {
  padding: var(--spacing-5);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-header .title {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
}

.stats-row {
  display: flex;
  justify-content: space-around;
  padding: var(--spacing-2) 0;
}

.section {
  margin: var(--spacing-5) 0;
}

.section h3 {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  margin-bottom: var(--spacing-4);
  color: var(--color-text-primary);
}

.knowledge-points {
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-3);
}

.kp-card {
  width: calc(50% - 6px);
  min-width: 200px;
}

.kp-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-2);
}

.kp-name {
  font-weight: var(--font-weight-medium);
  color: var(--color-text-primary);
}

.kp-stats {
  display: flex;
  gap: var(--spacing-4);
  margin-bottom: var(--spacing-2);
  font-size: var(--font-size-xs);
  color: var(--color-text-placeholder);
}

.plan-card {
  margin-bottom: var(--spacing-5);
}

.plan-section {
  margin-bottom: var(--spacing-5);
}

.plan-section h4 {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  margin-bottom: var(--spacing-3);
  color: var(--color-text-regular);
  font-size: var(--font-size-base);
}

.time-display {
  display: flex;
  align-items: baseline;
  gap: var(--spacing-1);
}

.time-value {
  font-size: 32px;
  font-weight: var(--font-weight-semibold);
  color: var(--color-primary);
}

.time-unit {
  color: var(--color-text-placeholder);
}

.focus-tag {
  margin-right: var(--spacing-2);
  margin-bottom: var(--spacing-2);
}

.action-buttons {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-3);
}

.action-buttons .el-button {
  width: 100%;
  justify-content: flex-start;
}
</style>
