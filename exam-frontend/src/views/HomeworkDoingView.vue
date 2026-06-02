<template>
  <div class="homework-doing-view">
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" color="var(--color-warning)"><Notebook /></el-icon>
          <div class="title-text">
            <h1>{{ homework?.name || '作业答题' }}</h1>
            <p v-if="homework">截止时间: {{ formatDate(homework.endAt) }}</p>
          </div>
        </div>
        <div class="header-actions">
          <el-button type="success" @click="finishHomework" :loading="finishing">提交作业</el-button>
          <el-button @click="$router.back()">返回</el-button>
        </div>
      </div>
    </div>

    <div class="page-content" v-loading="loading">
      <el-row :gutter="20">
        <el-col :span="6">
          <el-card class="question-nav-card" shadow="never">
            <template #header>
              <div class="card-header">
                <span>题目列表</span>
                <el-tag type="warning">{{ questions.length }} 题</el-tag>
              </div>
            </template>
            <div class="question-nav">
              <div
                v-for="(q, idx) in questions"
                :key="q.questionId"
                class="nav-item"
                :class="{ active: currentQuestionIndex === idx, answered: answers[q.questionId] }"
                @click="currentQuestionIndex = idx"
              >
                {{ idx + 1 }}
              </div>
            </div>
          </el-card>
        </el-col>

        <el-col :span="18">
          <el-card class="question-card" shadow="never" v-if="currentQuestion">
            <template #header>
              <div class="card-header">
                <div class="question-title">
                  <el-tag :type="getQuestionTypeTag(currentQuestion.type)" effect="light">
                    {{ getQuestionTypeLabel(currentQuestion.type) }}
                  </el-tag>
                  <span class="score">{{ currentQuestion.score }} 分</span>
                </div>
                <el-tag :type="getDifficultyType(currentQuestion.difficulty)" effect="light">
                  {{ getDifficultyLabel(currentQuestion.difficulty) }}
                </el-tag>
              </div>
            </template>

            <div class="question-content">
              <h3>{{ currentQuestion.title }}</h3>
              <div class="description" v-html="currentQuestion.description"></div>

              <template v-if="currentQuestion.type === 'SINGLE_CHOICE' || currentQuestion.type === 'MULTIPLE_CHOICE' || currentQuestion.type === 'TRUE_FALSE'">
                <div class="choice-options">
                  <div
                    v-for="(opt, idx) in currentQuestion.choiceOptions"
                    :key="idx"
                    class="choice-option"
                    :class="{ selected: isOptionSelected(currentQuestion, idx) }"
                    @click="selectOption(currentQuestion, idx)"
                  >
                    <span class="option-label">{{ String.fromCharCode(65 + idx) }}</span>
                    <span class="option-text">{{ opt }}</span>
                  </div>
                </div>
              </template>

              <template v-else-if="currentQuestion.type === 'FILL_BLANK'">
                <el-input
                  v-model="answers[currentQuestion.id]"
                  placeholder="请输入答案"
                  @change="saveAnswer(currentQuestion.id, answers[currentQuestion.id])"
                />
              </template>

              <template v-else-if="currentQuestion.type === 'PROGRAMMING'">
                <div class="code-section">
                  <div class="toolbar">
                    <el-select v-model="selectedLanguage" style="width: 150px;">
                      <el-option label="C" :value="50" />
                      <el-option label="C++" :value="54" />
                      <el-option label="Java" :value="62" />
                      <el-option label="Python" :value="71" />
                    </el-select>
                    <el-button type="primary" @click="runCode" :loading="running">运行</el-button>
                    <el-button type="success" @click="submitCode" :loading="submitting">提交</el-button>
                  </div>
                  <el-input
                    v-model="codeAnswers[currentQuestion.id]"
                    type="textarea"
                    :rows="15"
                    placeholder="请输入代码"
                    class="code-editor"
                  />
                </div>
                <div v-if="runResult" class="run-result">
                  <h4>运行结果</h4>
                  <pre>{{ runResult }}</pre>
                </div>
              </template>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Notebook } from '@element-plus/icons-vue'
import { homeworkAPI, questionAPI, practiceAPI } from '../api'

const route = useRoute()
const router = useRouter()

const homeworkId = computed(() => route.params.homeworkId)

const loading = ref(false)
const homework = ref(null)
const questions = ref([])
const currentQuestionIndex = ref(0)
const answers = ref({})
const codeAnswers = ref({})
const selectedLanguage = ref(71)
const running = ref(false)
const submitting = ref(false)
const finishing = ref(false)
const runResult = ref('')

const currentQuestion = computed(() => {
  if (questions.value.length === 0) return null
  const hq = questions.value[currentQuestionIndex.value]
  return hq.questionData
})

onMounted(async () => {
  await loadHomework()
})

const loadHomework = async () => {
  loading.value = true
  try {
    const [hwRes, questionsRes] = await Promise.all([
      homeworkAPI.get(homeworkId.value),
      homeworkAPI.getQuestions(homeworkId.value)
    ])
    
    if (hwRes?.success) {
      homework.value = hwRes.data
    }
    
    if (questionsRes?.success) {
      const hwQuestions = questionsRes.data || []
      const questionDetails = await Promise.all(
        hwQuestions.map(hq => questionAPI.get(hq.questionId).then(res => ({
          ...hq,
          questionData: res?.data
        })))
      )
      questions.value = questionDetails.filter(q => q.questionData)
    }
  } catch (error) {
    ElMessage.error('加载作业失败')
  } finally {
    loading.value = false
  }
}

const isOptionSelected = (question, idx) => {
  const answer = answers.value[question.id]
  if (!answer) return false
  const option = String.fromCharCode(65 + idx)
  if (question.type === 'MULTIPLE_CHOICE') {
    return answer.includes(option)
  }
  return answer === option
}

const selectOption = (question, idx) => {
  const option = String.fromCharCode(65 + idx)
  if (question.type === 'MULTIPLE_CHOICE') {
    let current = answers.value[question.id] || ''
    if (current.includes(option)) {
      answers.value[question.id] = current.replace(option, '')
    } else {
      answers.value[question.id] = current + option
    }
  } else {
    answers.value[question.id] = option
  }
  saveAnswer(question.id, answers.value[question.id])
}

const saveAnswer = async (questionId, answer) => {
  // 答案自动保存到本地
  localStorage.setItem(`homework_${homeworkId.value}_q_${questionId}`, answer || '')
}

const runCode = async () => {
  if (!currentQuestion.value) return
  const code = codeAnswers.value[currentQuestion.value.id]
  if (!code) {
    ElMessage.warning('请输入代码')
    return
  }
  running.value = true
  try {
    const response = await practiceAPI.runCode({
      questionId: currentQuestion.value.id,
      languageId: selectedLanguage.value,
      sourceCode: code
    })
    if (response?.success) {
      runResult.value = response.data?.stdout || response.data?.stderr || '运行完成'
    }
  } catch (error) {
    runResult.value = '运行失败: ' + (error.message || '未知错误')
  } finally {
    running.value = false
  }
}

const submitCode = async () => {
  if (!currentQuestion.value) return
  const code = codeAnswers.value[currentQuestion.value.id]
  if (!code) {
    ElMessage.warning('请输入代码')
    return
  }
  submitting.value = true
  try {
    const response = await homeworkAPI.submit(homeworkId.value, {
      questionId: currentQuestion.value.id,
      languageId: selectedLanguage.value,
      sourceCode: code
    })
    if (response?.success) {
      ElMessage.success('提交成功')
      runResult.value = `得分: ${response.data?.score ?? 0}\n状态: ${response.data?.status}`
    }
  } catch (error) {
    ElMessage.error(error.message || '提交失败')
  } finally {
    submitting.value = false
  }
}

const finishHomework = async () => {
  try {
    await ElMessageBox.confirm('确定提交作业吗？提交后将无法修改。', '提交确认', {
      confirmButtonText: '提交',
      cancelButtonText: '取消',
      type: 'warning'
    })
    
    finishing.value = true
    
    // 先提交所有选择题答案
    for (const [questionId, answer] of Object.entries(answers.value)) {
      if (answer) {
        try {
          await homeworkAPI.submit(homeworkId.value, {
            questionId: parseInt(questionId),
            selectedOption: answer
          })
        } catch (e) {
          // 忽略单个提交错误
        }
      }
    }
    
    // 完成作业
    const response = await homeworkAPI.finish(homeworkId.value)
    if (response?.success) {
      ElMessage.success('作业提交成功')
      router.push('/student')
    }
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '提交失败')
    }
  } finally {
    finishing.value = false
  }
}

const formatDate = (dateStr) => {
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
    return d.toLocaleDateString('zh-CN', { 
      year: 'numeric', month: 'long', day: 'numeric',
      hour: '2-digit', minute: '2-digit'
    })
  } catch (e) {
    return '-'
  }
}

const getQuestionTypeTag = (type) => {
  const map = {
    'SINGLE_CHOICE': 'primary',
    'MULTIPLE_CHOICE': 'warning',
    'TRUE_FALSE': 'info',
    'FILL_BLANK': 'success',
    'PROGRAMMING': 'danger'
  }
  return map[type] || 'info'
}

const getQuestionTypeLabel = (type) => {
  const map = {
    'SINGLE_CHOICE': '单选题',
    'MULTIPLE_CHOICE': '多选题',
    'TRUE_FALSE': '判断题',
    'FILL_BLANK': '填空题',
    'PROGRAMMING': '编程题'
  }
  return map[type] || type
}

const getDifficultyType = (difficulty) => {
  const map = { 'EASY': 'success', 'MEDIUM': 'warning', 'HARD': 'danger' }
  return map[difficulty] || 'info'
}

const getDifficultyLabel = (difficulty) => {
  const map = { 'EASY': '简单', 'MEDIUM': '中等', 'HARD': '困难' }
  return map[difficulty] || difficulty
}
</script>

<style scoped>
.homework-doing-view {
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

.page-header {
  background: var(--gradient-header);
  padding: var(--spacing-6) var(--spacing-5);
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
  font-size: var(--font-size-xl);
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
  gap: var(--spacing-2);
}

.page-content {
  max-width: 1400px;
  margin: 0 auto;
  padding: var(--spacing-5);
}

.question-nav-card {
  position: sticky;
  top: var(--spacing-5);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.question-nav {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: var(--spacing-2);
}

.nav-item {
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-sm);
  cursor: pointer;
  background: var(--color-bg-secondary);
  border: 1px solid var(--color-border-light);
  font-weight: var(--font-weight-medium);
  transition: all var(--transition-fast);
}

.nav-item:hover {
  border-color: var(--color-primary);
}

.nav-item.active {
  background: var(--color-primary);
  color: var(--color-bg-primary);
  border-color: var(--color-primary);
}

.nav-item.answered {
  background: var(--color-success);
  color: var(--color-bg-primary);
  border-color: var(--color-success);
}

.question-card {
  min-height: 500px;
}

.question-title {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
}

.question-title .score {
  font-weight: var(--font-weight-semibold);
  color: var(--color-warning);
}

.question-content h3 {
  margin: 0 0 var(--spacing-4) 0;
  font-size: var(--font-size-lg);
}

.description {
  padding: var(--spacing-4);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-md);
  margin-bottom: var(--spacing-5);
  white-space: pre-wrap;
}

.choice-options {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-3);
}

.choice-option {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
  padding: var(--spacing-3) var(--spacing-4);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.choice-option:hover {
  border-color: var(--color-primary);
  background: var(--color-bg-secondary);
}

.choice-option.selected {
  border-color: var(--color-primary);
  background: var(--color-primary-light-8);
}

.option-label {
  width: 28px;
  height: 28px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--color-border-light);
  font-weight: var(--font-weight-semibold);
}

.choice-option.selected .option-label {
  background: var(--color-primary);
  color: var(--color-bg-primary);
}

.code-section {
  margin-top: var(--spacing-4);
}

.code-section .toolbar {
  display: flex;
  gap: var(--spacing-2);
  margin-bottom: var(--spacing-2);
}

.code-editor :deep(textarea) {
  font-family: var(--font-mono);
  font-size: var(--font-size-md);
}

.run-result {
  margin-top: var(--spacing-4);
  padding: var(--spacing-3);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-md);
}

.run-result h4 {
  margin: 0 0 var(--spacing-2) 0;
}

.run-result pre {
  margin: 0;
  white-space: pre-wrap;
  font-family: var(--font-mono);
}
</style>
