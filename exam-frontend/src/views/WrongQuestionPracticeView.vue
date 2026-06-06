<template>
  <div class="wrong-practice-view">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" color="var(--color-warning)"><EditPen /></el-icon>
          <div class="title-text">
            <h1>错题重练</h1>
            <p>针对性练习，攻克薄弱环节</p>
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
            <p>登录后即可开始错题重练</p>
            <el-button type="primary" size="large" @click="$router.push('/login')">立即登录</el-button>
          </div>
        </el-card>
      </div>

      <!-- 权限不足提示 -->
      <div v-else-if="userStore.userRole !== 'STUDENT'" class="auth-prompt">
        <el-card class="prompt-card" shadow="hover">
          <div class="prompt-content">
            <el-icon :size="64" color="var(--color-text-secondary)"><InfoFilled /></el-icon>
            <h2>仅限学生访问</h2>
            <p>当前页面仅对学生用户开放</p>
            <el-button @click="$router.push('/')">返回首页</el-button>
          </div>
        </el-card>
      </div>

      <!-- 配置面板 -->
      <template v-else-if="!started">
        <el-card class="config-card" shadow="hover">
          <template #header>
            <div class="config-header">
              <el-icon :size="20" color="var(--color-primary)"><Setting /></el-icon>
              <span>重练配置</span>
            </div>
          </template>

          <el-form :model="config" label-width="100px" label-position="right">
            <el-form-item label="课程筛选">
              <el-select v-model="config.courseId" placeholder="全部课程" clearable style="width: 240px;" @change="onCourseChange">
                <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
              <span class="form-tip">选择课程后可筛选知识点</span>
            </el-form-item>

            <el-form-item label="知识点筛选">
              <el-select v-model="config.knowledgePointId" placeholder="全部知识点" clearable style="width: 240px;" :disabled="!config.courseId" :loading="knowledgePointsLoading">
                <el-option v-for="kp in knowledgePoints" :key="kp.id" :label="kp.name" :value="kp.id" />
              </el-select>
              <span class="form-tip">选择课程后可选择知识点</span>
            </el-form-item>

            <el-form-item label="难度筛选">
              <el-checkbox-group v-model="config.difficulties">
                <el-checkbox label="EASY">
                  <el-tag size="small" type="success">简单</el-tag>
                </el-checkbox>
                <el-checkbox label="MEDIUM">
                  <el-tag size="small" type="warning">中等</el-tag>
                </el-checkbox>
                <el-checkbox label="HARD">
                  <el-tag size="small" type="danger">困难</el-tag>
                </el-checkbox>
              </el-checkbox-group>
              <span class="form-tip">不选表示不限制难度</span>
            </el-form-item>

            <el-form-item label="题型筛选">
              <el-checkbox-group v-model="config.types">
                <el-checkbox label="SINGLE_CHOICE">
                  <el-tag size="small" type="success">单选</el-tag>
                </el-checkbox>
                <el-checkbox label="MULTIPLE_CHOICE">
                  <el-tag size="small" type="warning">多选</el-tag>
                </el-checkbox>
                <el-checkbox label="TRUE_FALSE">
                  <el-tag size="small" type="info">判断</el-tag>
                </el-checkbox>
                <el-checkbox label="FILL_BLANK">
                  <el-tag size="small" type="info">填空</el-tag>
                </el-checkbox>
                <el-checkbox label="PROGRAMMING">
                  <el-tag size="small" type="primary">编程</el-tag>
                </el-checkbox>
              </el-checkbox-group>
              <span class="form-tip">不选表示不限制题型</span>
            </el-form-item>

            <el-form-item label="题目范围">
              <el-radio-group v-model="config.scope">
                <el-radio value="all">全部错题</el-radio>
                <el-radio value="recent">近期错误（7天内）</el-radio>
                <el-radio value="frequent">高频错误（3次以上）</el-radio>
              </el-radio-group>
            </el-form-item>

            <el-divider />

            <el-form-item label="预估情况">
              <el-descriptions :column="2" border size="small">
                <el-descriptions-item label="可用题目数">{{ availableQuestionsCount }}</el-descriptions-item>
                <el-descriptions-item label="状态">
                  <el-tag :type="availableQuestionsCount > 0 ? 'success' : 'danger'" size="small">
                    {{ availableQuestionsCount > 0 ? '可以开始' : '题目不足' }}
                  </el-tag>
                </el-descriptions-item>
              </el-descriptions>
            </el-form-item>
          </el-form>
        </el-card>

        <!-- 预览题库 -->
        <el-card class="preview-card" shadow="never" style="margin-top: 20px;">
          <template #header>
            <div class="preview-header">
              <span>可重练题目预览（最多50题）</span>
              <el-tag type="primary" effect="dark">{{ availableQuestionsCount }} 题可用</el-tag>
            </div>
          </template>
          <el-table :data="previewQuestions" size="small" stripe max-height="400">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="type" label="类型" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="getTypeTagType(row.type)">{{ getTypeLabel(row.type) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="title" label="标题" />
            <el-table-column prop="difficulty" label="难度" width="80">
              <template #default="{ row }">
                <el-tag size="small" :type="getDifficultyTagType(row.difficulty)">{{ getDifficultyLabel(row.difficulty) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="错误次数" width="90" align="center">
              <template #default="{ row }">
                <el-tag type="danger" size="small" effect="dark">{{ row.wrongCount || 1 }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <div class="config-actions">
          <el-button @click="$router.push('/wrong-questions')">返回错题本</el-button>
          <el-button type="primary" size="large" @click="startPractice" :disabled="availableQuestionsCount === 0">
            <el-icon><CircleCheckFilled /></el-icon>开始重练
          </el-button>
        </div>
      </template>

      <!-- 答题界面 -->
      <template v-else>
        <el-card class="practice-card" shadow="hover">
          <template #header>
            <div class="practice-header">
              <div class="progress-info">
                <span>第 {{ currentIndex + 1 }} / {{ questions.length }} 题</span>
              </div>
              <div class="practice-actions">
                <el-button @click="exitPractice" :icon="Back" text>退出练习</el-button>
              </div>
            </div>
          </template>

          <!-- 进度条 -->
          <el-progress 
            :percentage="Math.round(((currentIndex + 1) / questions.length) * 100)" 
            :stroke-width="8"
            :show-text="false"
          />

          <!-- 题目内容 -->
          <div class="question-content">
            <div class="question-meta">
              <el-tag :type="getDifficultyTagType(currentQuestion.difficulty)" size="small">
                {{ getDifficultyLabel(currentQuestion.difficulty) }}
              </el-tag>
              <el-tag type="info" size="small">{{ getTypeLabel(currentQuestion.type) }}</el-tag>
            </div>

            <h3 class="question-title">{{ currentQuestion.title }}</h3>
            <p class="question-desc" v-if="currentQuestion.description">{{ currentQuestion.description }}</p>

            <!-- 选择题选项 -->
            <template v-if="currentQuestion.type === 'SINGLE_CHOICE' || currentQuestion.type === 'MULTIPLE_CHOICE'">
              <div class="options-list">
                <div 
                  v-for="(opt, idx) in getOptions(currentQuestion)" 
                  :key="idx" 
                  class="option-item"
                  :class="{ 
                    'is-selected': isOptionSelected(String.fromCharCode(65 + idx)),
                    'is-correct': showResult && isOptionCorrect(String.fromCharCode(65 + idx)),
                    'is-wrong': showResult && isOptionSelected(String.fromCharCode(65 + idx)) && !isOptionCorrect(String.fromCharCode(65 + idx))
                  }"
                  @click="!showResult && selectOption(String.fromCharCode(65 + idx))"
                >
                  <span class="option-label">{{ String.fromCharCode(65 + idx) }}.</span>
                  <span class="option-text">{{ opt.text || opt }}</span>
                </div>
              </div>
            </template>

            <!-- 判断题选项 -->
            <template v-else-if="currentQuestion.type === 'TRUE_FALSE'">
              <div class="tf-options">
                <el-button 
                  :type="selectedAnswer === 'TRUE' ? 'success' : ''" 
                  :class="{ 'is-selected': selectedAnswer === 'TRUE' }"
                  size="large" 
                  @click="selectTF('TRUE')"
                >
                  正确
                </el-button>
                <el-button 
                  :type="selectedAnswer === 'FALSE' ? 'danger' : ''" 
                  :class="{ 'is-selected': selectedAnswer === 'FALSE' }"
                  size="large" 
                  @click="selectTF('FALSE')"
                >
                  错误
                </el-button>
              </div>
            </template>

            <!-- 填空题 -->
            <template v-else-if="currentQuestion.type === 'FILL_BLANK'">
              <el-input 
                v-model="selectedAnswer" 
                type="textarea" 
                :rows="4" 
                placeholder="请输入答案..."
                :disabled="showResult"
              />
            </template>

            <!-- 编程题 -->
            <template v-else-if="currentQuestion.type === 'PROGRAMMING'">
              <div class="programming-hints">
                <div><strong>输入说明:</strong> {{ currentQuestion.inputDesc || '无' }}</div>
                <div><strong>输出说明:</strong> {{ currentQuestion.outputDesc || '无' }}</div>
                <div v-if="currentQuestion.sampleInput"><strong>示例输入:</strong> {{ currentQuestion.sampleInput }}</div>
                <div v-if="currentQuestion.sampleOutput"><strong>示例输出:</strong> {{ currentQuestion.sampleOutput }}</div>
              </div>
              <p class="practice-hint">编程题请前往练习页面提交代码</p>
            </template>

            <!-- 答案反馈 -->
            <div v-if="showResult" class="result-section">
              <el-alert 
                :title="isCorrect ? '回答正确！' : '回答错误'" 
                :type="isCorrect ? 'success' : 'error'" 
                :closable="false"
                show-icon
              />
              <div v-if="currentQuestion.explanationText" class="explanation">
                <h4><el-icon><Reading /></el-icon>解析</h4>
                <p>{{ currentQuestion.explanationText }}</p>
              </div>
            </div>
          </div>

          <!-- 底部操作 -->
          <div class="practice-footer">
            <el-button v-if="!showResult" type="primary" @click="submitAnswer" :disabled="!selectedAnswer">
              提交答案
            </el-button>
            <template v-else>
              <el-button type="success" @click="markAsMastered" :icon="CircleCheck">
                标记已掌握
              </el-button>
              <el-button @click="nextQuestion" :disabled="currentIndex >= questions.length - 1">
                {{ currentIndex >= questions.length - 1 ? '已是最后一题' : '下一题' }}
              </el-button>
            </template>
          </div>
        </el-card>

        <!-- 答题卡 -->
        <el-card class="answer-sheet" shadow="never">
          <template #header>
            <span>答题卡</span>
          </template>
          <div class="answer-grid">
            <div 
              v-for="(q, idx) in questions" 
              :key="q.id"
              class="answer-cell"
              :class="{
                'is-current': idx === currentIndex,
                'is-answered': answeredQuestions.has(idx),
                'is-correct': answeredQuestions.has(idx) && questionResults[idx],
                'is-wrong': answeredQuestions.has(idx) && !questionResults[idx]
              }"
              @click="goToQuestion(idx)"
            >
              {{ idx + 1 }}
            </div>
          </div>
        </el-card>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../store/user'
import { wrongQuestionAPI, courseAPI, courseExtendedAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  EditPen, Warning, InfoFilled, Setting, CircleCheckFilled, Back, CircleCheck, Reading
} from '@element-plus/icons-vue'

const router = useRouter()
const userStore = useUserStore()

const started = ref(false)
const loading = ref(false)
const config = ref({
  courseId: null,
  knowledgePointId: null,
  difficulties: [],
  types: [],
  scope: 'all'
})

const courses = ref([])
const knowledgePoints = ref([])
const knowledgePointsLoading = ref(false)

const questions = ref([])
const currentIndex = ref(0)
const selectedAnswer = ref('')
const showResult = ref(false)
const answeredQuestions = ref(new Set())
const questionResults = ref({})
const submitting = ref(false)
const currentExplanation = ref('')

const currentQuestion = computed(() => {
  return questions.value[currentIndex.value] || {}
})

const availableQuestionsCount = ref(0)
const previewQuestions = ref([])

const isCorrect = computed(() => {
  if (!showResult.value) return false
  return !!questionResults.value[currentIndex.value]
})

const getOptions = (question) => {
  if (question.choiceOptions && Array.isArray(question.choiceOptions)) {
    return question.choiceOptions
  }
  if (question.choiceOptionsJson) {
    try {
      return JSON.parse(question.choiceOptionsJson)
    } catch {
      return []
    }
  }
  return []
}

const isOptionSelected = (option) => {
  if (!selectedAnswer.value) return false
  const answers = selectedAnswer.value.split(',').map(a => a.trim())
  return answers.includes(option)
}

const isOptionCorrect = (option) => {
  if (!currentQuestion.value.choiceCorrectOption) return false
  const correct = currentQuestion.value.choiceCorrectOption.split(',').map(a => a.trim())
  return correct.includes(option)
}

const selectOption = (option) => {
  const type = currentQuestion.value.type
  if (type === 'SINGLE_CHOICE') {
    selectedAnswer.value = option
  } else {
    const current = selectedAnswer.value.split(',').map(a => a.trim()).filter(Boolean)
    if (current.includes(option)) {
      selectedAnswer.value = current.filter(a => a !== option).join(',')
    } else {
      current.push(option)
      selectedAnswer.value = current.join(',')
    }
  }
}

const selectTF = (value) => {
  selectedAnswer.value = value
}

const getTypeLabel = (type) => {
  const labels = {
    'PROGRAMMING': '编程',
    'SINGLE_CHOICE': '单选',
    'MULTIPLE_CHOICE': '多选',
    'TRUE_FALSE': '判断',
    'FILL_BLANK': '填空'
  }
  return labels[type] || type
}

const getTypeTagType = (type) => {
  const types = {
    'PROGRAMMING': 'primary',
    'SINGLE_CHOICE': 'success',
    'MULTIPLE_CHOICE': 'warning',
    'TRUE_FALSE': 'info',
    'FILL_BLANK': 'info'
  }
  return types[type] || 'info'
}

const getDifficultyLabel = (diff) => {
  const labels = { 'EASY': '简单', 'MEDIUM': '中等', 'HARD': '困难' }
  return labels[diff] || diff
}

const getDifficultyTagType = (diff) => {
  const types = { 'EASY': 'success', 'MEDIUM': 'warning', 'HARD': 'danger' }
  return types[diff] || 'info'
}

const loadPreview = async () => {
  try {
    const params = {
      includeMastered: false,
      scope: config.value.scope
    }
    if (config.value.difficulties.length > 0) {
      params.difficulty = config.value.difficulties.join(',')
    }
    if (config.value.types.length > 0) {
      params.type = config.value.types.join(',')
    }
    if (config.value.knowledgePointId) {
      params.knowledgePointId = config.value.knowledgePointId
    }

    const response = await wrongQuestionAPI.getForPractice(params)
    if (response && response.success && response.data) {
      availableQuestionsCount.value = response.data.length
      previewQuestions.value = response.data.slice(0, 50)
    }
  } catch (error) {
    // 静默处理预览加载失败
  }
}

const startPractice = async () => {
  loading.value = true
  try {
    const params = {
      includeMastered: false,
      scope: config.value.scope
    }
    if (config.value.difficulties.length > 0) {
      params.difficulty = config.value.difficulties.join(',')
    }
    if (config.value.types.length > 0) {
      params.type = config.value.types.join(',')
    }
    if (config.value.knowledgePointId) {
      params.knowledgePointId = config.value.knowledgePointId
    }

    const response = await wrongQuestionAPI.getForPractice(params)
    if (response && response.success && response.data && response.data.length > 0) {
      questions.value = response.data
      started.value = true
      currentIndex.value = 0
      selectedAnswer.value = ''
      showResult.value = false
      answeredQuestions.value = new Set()
      questionResults.value = {}
      ElMessage.success(`开始重练，共 ${response.data.length} 题`)
    } else {
      ElMessage.warning('没有符合条件的题目')
    }
  } catch (error) {
    ElMessage.error('加载题目失败')
  } finally {
    loading.value = false
  }
}

const submitAnswer = async () => {
  if (!selectedAnswer.value && currentQuestion.value.type !== 'PROGRAMMING') {
    ElMessage.warning('请选择答案')
    return
  }
  
  submitting.value = true
  try {
    const response = await wrongQuestionAPI.submitPractice({
      questionId: currentQuestion.value.id,
      answer: selectedAnswer.value || ''
    })
    
    if (response?.success && response.data) {
      isCorrect.value = response.data.correct
      showResult.value = true
      
      if (isCorrect.value) {
        ElMessage.success('回答正确！')
      } else {
        ElMessage.error('回答错误')
      }
      
      // Show explanation
      currentExplanation.value = response.data.explanationText || '暂无解析'
    }
  } catch (error) {
    ElMessage.error('提交答案失败')
  } finally {
    submitting.value = false
  }
}

const nextQuestion = () => {
  if (currentIndex.value < questions.value.length - 1) {
    currentIndex.value++
    selectedAnswer.value = ''
    showResult.value = false
  }
}

const goToQuestion = (idx) => {
  currentIndex.value = idx
  selectedAnswer.value = ''
  showResult.value = false
}

const markAsMastered = async () => {
  try {
    await wrongQuestionAPI.markMastered(currentQuestion.value.id)
    ElMessage.success('已标记为掌握')
  } catch (error) {
    ElMessage.error('操作失败')
  }
}

const exitPractice = async () => {
  try {
    await ElMessageBox.confirm('确定退出练习吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    started.value = false
    router.push('/wrong-questions')
  } catch {
    // 取消
  }
}

const onCourseChange = async (courseId) => {
  config.value.knowledgePointId = null
  knowledgePoints.value = []
  if (courseId) {
    knowledgePointsLoading.value = true
    try {
      const response = await courseExtendedAPI.getKnowledgePoints(courseId)
      if (response && response.success && response.data) {
        knowledgePoints.value = response.data
      }
    } catch (error) {
      // 静默处理知识点加载失败
    } finally {
      knowledgePointsLoading.value = false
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

onMounted(() => {
  if (userStore.isLoggedIn && userStore.userRole === 'STUDENT') {
    loadPreview()
    loadCourses()
  }
})
</script>

<style scoped>
.wrong-practice-view {
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

.page-header {
  background: var(--gradient-header);
  padding: var(--spacing-10) var(--spacing-5);
  color: var(--color-bg-primary);
}

.header-content {
  max-width: 1200px;
  margin: 0 auto;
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

.page-content {
  max-width: 1200px;
  margin: 0 auto;
  padding: var(--spacing-6) var(--spacing-5);
}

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

.config-card {
  border-radius: var(--radius-lg);
}

.config-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  font-weight: var(--font-weight-semibold);
}

.form-tip {
  display: block;
  font-size: var(--font-size-xs);
  color: var(--color-text-placeholder);
  margin-top: var(--spacing-1);
}

.preview-card {
  border-radius: var(--radius-lg);
}

.preview-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.config-actions {
  margin-top: var(--spacing-5);
  display: flex;
  justify-content: flex-end;
  gap: var(--spacing-3);
}

.practice-card {
  border-radius: var(--radius-lg);
  margin-bottom: var(--spacing-5);
}

.practice-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.progress-info {
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.question-content {
  margin-top: var(--spacing-6);
}

.question-meta {
  display: flex;
  gap: var(--spacing-2);
  margin-bottom: var(--spacing-4);
}

.question-title {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin: 0 0 var(--spacing-4) 0;
}

.question-desc {
  color: var(--color-text-regular);
  line-height: 1.6;
  margin: 0 0 var(--spacing-5) 0;
}

.options-list {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-3);
}

.option-item {
  padding: var(--spacing-3) var(--spacing-4);
  border: 2px solid var(--color-border);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: all var(--transition-fast);
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.option-item:hover {
  border-color: var(--color-primary);
  background: var(--color-primary-light-9);
}

.option-item.is-selected {
  border-color: var(--color-primary);
  background: var(--color-primary-light-8);
}

.option-item.is-correct {
  border-color: var(--color-success);
  background: var(--color-success-light-9);
}

.option-item.is-wrong {
  border-color: var(--color-danger);
  background: var(--color-danger-light-9);
}

.option-label {
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.option-text {
  flex: 1;
  color: var(--color-text-regular);
}

.tf-options {
  display: flex;
  gap: var(--spacing-4);
  margin: var(--spacing-5) 0;
}

.programming-hints {
  padding: var(--spacing-4);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-md);
  margin-bottom: var(--spacing-4);
}

.programming-hints div {
  margin-bottom: var(--spacing-2);
  color: var(--color-text-regular);
}

.programming-hints div:last-child {
  margin-bottom: 0;
}

.practice-hint {
  color: var(--color-warning);
  font-size: var(--font-size-base);
}

.result-section {
  margin-top: var(--spacing-6);
}

.explanation {
  margin-top: var(--spacing-4);
  padding: var(--spacing-4);
  background: var(--color-warning-light-9);
  border-radius: var(--radius-md);
  border-left: 4px solid var(--color-warning);
}

.explanation h4 {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  color: var(--color-warning);
  margin: 0 0 var(--spacing-2) 0;
}

.explanation p {
  color: var(--color-text-regular);
  margin: 0;
  line-height: 1.6;
}

.practice-footer {
  margin-top: var(--spacing-6);
  padding-top: var(--spacing-5);
  border-top: 1px solid var(--color-border-lighter);
  display: flex;
  justify-content: flex-end;
  gap: var(--spacing-3);
}

.answer-sheet {
  border-radius: var(--radius-lg);
}

.answer-grid {
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-2);
}

.answer-cell {
  width: 40px;
  height: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  cursor: pointer;
  font-size: var(--font-size-base);
  color: var(--color-text-regular);
  transition: all var(--transition-fast);
}

.answer-cell:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.answer-cell.is-current {
  border-color: var(--color-primary);
  background: var(--color-primary-light-8);
  color: var(--color-primary);
  font-weight: var(--font-weight-semibold);
}

.answer-cell.is-correct {
  border-color: var(--color-success);
  background: var(--color-success-light-9);
  color: var(--color-success);
}

.answer-cell.is-wrong {
  border-color: var(--color-danger);
  background: var(--color-danger-light-9);
  color: var(--color-danger);
}

@media (max-width: 768px) {
  .header-title {
    flex-direction: column;
    gap: var(--spacing-3);
  }
}
</style>
