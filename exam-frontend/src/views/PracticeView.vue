<template>
  <div class="practice-view">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" class="icon-success"><Edit /></el-icon>
          <div class="title-text">
            <h1>题目训练</h1>
            <p>自主练习，提升编程能力</p>
          </div>
        </div>
        <div class="header-stats" v-if="userStore.isLoggedIn && userStore.userRole === 'STUDENT'">
          <div class="stat-badge">
            <el-icon><Collection /></el-icon>
            <span>总题数: {{ totalQuestions }}</span>
          </div>
          <div class="stat-badge success">
            <el-icon><CircleCheck /></el-icon>
            <span>已完成: {{ completedCount }}</span>
          </div>
        </div>
      </div>
    </div>

    <div class="page-content">
      <!-- 未登录提示 -->
      <div v-if="!userStore.isLoggedIn" class="auth-prompt">
        <el-card class="prompt-card" shadow="hover">
          <div class="prompt-content">
            <el-icon :size="64" class="icon-warning"><Warning /></el-icon>
            <h2>请先登录</h2>
            <p>登录后即可开始题目训练</p>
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
            <el-icon :size="64" class="icon-info"><InfoFilled /></el-icon>
            <h2>仅限学生访问</h2>
            <p>当前页面仅对学生用户开放</p>
            <el-button @click="$router.push('/')">返回首页</el-button>
          </div>
        </el-card>
      </div>

      <!-- 训练主界面 -->
      <template v-else>
        <el-row :gutter="20">
          <!-- 左侧：题目列表 -->
          <el-col :xs="24" :sm="24" :md="8" :lg="6">
            <el-card class="question-list-card" shadow="never">
              <template #header>
                <div class="card-header">
                  <span class="card-header-title">题目列表</span>
                  <el-button type="primary" link :icon="Refresh" @click="loadQuestions" :loading="loading">
                    刷新
                  </el-button>
                </div>
              </template>

              <!-- 筛选器 -->
              <div class="filter-section">
                <el-input
                  v-model="searchKeyword"
                  placeholder="搜索题目"
                  :prefix-icon="Search"
                  clearable
                  size="small"
                  class="search-input"
                />
                <el-select v-model="filterDifficulty" placeholder="难度" size="small" clearable>
                  <el-option label="简单" value="EASY" />
                  <el-option label="中等" value="MEDIUM" />
                  <el-option label="困难" value="HARD" />
                </el-select>
                <el-select v-model="filterType" placeholder="类型" size="small" clearable>
                  <el-option label="编程题" value="PROGRAMMING" />
                  <el-option label="单选题" value="SINGLE_CHOICE" />
                  <el-option label="多选题" value="MULTIPLE_CHOICE" />
                  <el-option label="判断题" value="TRUE_FALSE" />
                  <el-option label="填空题" value="FILL_BLANK" />
                </el-select>
              </div>

              <!-- 题目列表 -->
              <div class="question-list" v-loading="loading">
                <!-- 加载骨架屏 -->
                <template v-if="loading && filteredQuestions.length === 0">
                  <div v-for="i in 5" :key="'skeleton-' + i" class="question-item skeleton-item">
                    <div class="question-item-header">
                      <span class="skeleton-bar skeleton-bar-sm"></span>
                      <span class="skeleton-bar skeleton-bar-xs"></span>
                    </div>
                    <div class="skeleton-bar skeleton-bar-lg"></div>
                    <div class="skeleton-bar skeleton-bar-md"></div>
                  </div>
                </template>

                <div
                  v-for="(question, index) in filteredQuestions"
                  :key="question.id"
                  class="question-item"
                  :class="{ active: currentQuestion?.id === question.id, completed: isCompleted(question.id) }"
                  @click="selectQuestion(question)"
                >
                  <div class="question-item-header">
                    <span class="question-number">{{ index + 1 }}</span>
                    <el-tag :type="getDifficultyType(question.difficulty)" size="small">
                      {{ getDifficultyLabel(question.difficulty) }}
                    </el-tag>
                  </div>
                  <div class="question-item-title">{{ question.title }}</div>
                  <div class="question-item-meta">
                    <el-icon><Timer /></el-icon>
                    <span>{{ question.timeLimitMs }}ms</span>
                    <el-icon><Cpu /></el-icon>
                    <span>{{ question.memoryLimitMb }}MB</span>
                  </div>
                </div>
              </div>

              <!-- 空状态 -->
              <el-empty v-if="filteredQuestions.length === 0" description="暂无题目" :image-size="120" />
            </el-card>
          </el-col>

          <!-- 右侧：题目详情和答题区 -->
          <el-col :xs="24" :sm="24" :md="16" :lg="18">
            <template v-if="currentQuestion">
              <!-- 题目信息卡片 -->
              <el-card class="question-detail-card" shadow="never">
                <template #header>
                  <div class="card-header">
                    <div class="header-left">
                      <h2 class="question-title">{{ currentQuestion.title }}</h2>
                      <div class="question-tags">
                        <el-tag :type="getDifficultyType(currentQuestion.difficulty)" effect="light">
                          {{ getDifficultyLabel(currentQuestion.difficulty) }}
                        </el-tag>
                        <el-tag type="info" effect="light">{{ getTypeLabel(currentQuestion.type) }}</el-tag>
                        <el-tag v-if="currentQuestion.knowledgePoints" type="warning" effect="light">
                          {{ currentQuestion.knowledgePoints }}
                        </el-tag>
                      </div>
                    </div>
                    <div class="header-right">
                      <el-button
                        type="warning"
                        @click="addToWrongBook"
                        class="btn-wrong-book"
                      >
                        <el-icon><Collection /></el-icon>
                        加入错题本
                      </el-button>
                      <el-button
                        v-if="!isCompleted(currentQuestion.id)"
                        type="success"
                        @click="markAsCompleted"
                        :loading="marking"
                      >
                        <el-icon><CircleCheck /></el-icon>
                        标记完成
                      </el-button>
                      <el-tag v-else type="success" effect="dark">
                        <el-icon><CircleCheck /></el-icon>
                        已完成
                      </el-tag>
                    </div>
                  </div>
                </template>

                <!-- 题目描述 -->
                <div class="question-description">
                  <h3>题目描述</h3>
                  <div class="description-content" v-html="formatDescription(currentQuestion.description)"></div>
                </div>

                <!-- 输入输出说明 -->
                <template v-if="currentQuestion.type === 'PROGRAMMING'">
                  <div class="io-description" v-if="currentQuestion.inputDesc">
                    <h3>输入说明</h3>
                    <pre>{{ currentQuestion.inputDesc }}</pre>
                  </div>
                  <div class="io-description" v-if="currentQuestion.outputDesc">
                    <h3>输出说明</h3>
                    <pre>{{ currentQuestion.outputDesc }}</pre>
                  </div>
                  <!-- 示例输入输出 -->
                  <div class="sample-io" v-if="displaySampleInput || displaySampleOutput">
                    <h3>示例</h3>
                    <div class="sample-content">
                      <div class="sample-input" v-if="displaySampleInput">
                        <span class="sample-label">示例输入:</span>
                        <pre>{{ displaySampleInput }}</pre>
                      </div>
                      <div class="sample-output" v-if="displaySampleOutput">
                        <span class="sample-label">示例输出:</span>
                        <pre>{{ displaySampleOutput }}</pre>
                      </div>
                    </div>
                  </div>
                </template>

                <!-- 选择题选项 -->
                <div v-if="currentQuestion.type === 'SINGLE_CHOICE' && currentQuestion.choiceOptions" class="choice-options">
                  <h3>选项</h3>
                  <el-radio-group v-model="selectedAnswer" class="choice-radio-group">
                    <el-radio
                      v-for="(option, idx) in currentQuestion.choiceOptions"
                      :key="idx"
                      :label="String.fromCharCode(65 + idx)"
                      class="choice-radio"
                    >
                      <span class="choice-label">{{ String.fromCharCode(65 + idx) }}.</span>
                      <span class="choice-text">{{ option }}</span>
                    </el-radio>
                  </el-radio-group>
                </div>

                <!-- 多选题选项 -->
                <div v-if="currentQuestion.type === 'MULTIPLE_CHOICE' && currentQuestion.choiceOptions" class="choice-options">
                  <h3>选项（多选）</h3>
                  <el-checkbox-group v-model="multiSelectAnswers" class="choice-radio-group">
                    <el-checkbox
                      v-for="(option, idx) in currentQuestion.choiceOptions"
                      :key="idx"
                      :label="String.fromCharCode(65 + idx)"
                      class="choice-radio"
                    >
                      <span class="choice-label">{{ String.fromCharCode(65 + idx) }}.</span>
                      <span class="choice-text">{{ option }}</span>
                    </el-checkbox>
                  </el-checkbox-group>
                </div>

                <!-- 判断题选项 -->
                <div v-if="currentQuestion.type === 'TRUE_FALSE'" class="choice-options">
                  <h3>判断</h3>
                  <el-radio-group v-model="selectedAnswer" class="choice-radio-group">
                    <el-radio label="TRUE" class="choice-radio">
                      <span class="choice-text">正确</span>
                    </el-radio>
                    <el-radio label="FALSE" class="choice-radio">
                      <span class="choice-text">错误</span>
                    </el-radio>
                  </el-radio-group>
                </div>

                <!-- 填空题输入 -->
                <div v-if="currentQuestion.type === 'FILL_BLANK'" class="choice-options">
                  <h3>填写答案</h3>
                  <el-input v-model="fillBlankAnswer" placeholder="请输入答案，多个空用 | 分隔" class="fill-blank-input" />
                </div>

                <!-- 限制信息 -->
                <div class="question-limits">
                  <el-tag effect="plain">
                    <el-icon><Timer /></el-icon>
                    时间限制: {{ currentQuestion.timeLimitMs }}ms
                  </el-tag>
                  <el-tag effect="plain">
                    <el-icon><Cpu /></el-icon>
                    内存限制: {{ currentQuestion.memoryLimitMb }}MB
                  </el-tag>
                </div>
              </el-card>

              <!-- 编程答题区 -->
              <el-card v-if="currentQuestion.type === 'PROGRAMMING'" class="code-editor-card" shadow="never">
                <template #header>
                  <div class="card-header">
                    <span>代码编辑器</span>
                    <div class="editor-actions">
                      <el-select v-model="selectedLanguage" size="small" class="language-select">
                        <el-option label="C" :value="50" />
                        <el-option label="C++" :value="54" />
                        <el-option label="Java" :value="62" />
                        <el-option label="Python 3" :value="71" />
                        <el-option label="JavaScript" :value="63" />
                      </el-select>
                      <el-button type="primary" :icon="VideoPlay" @click="runCode" :loading="running">
                        运行测试
                      </el-button>
                      <el-button type="success" :icon="Promotion" @click="submitCode" :loading="submitting">
                        提交代码
                      </el-button>
                    </div>
                  </div>
                </template>

                <!-- 自定义输入区（像洛谷那样） -->
                <div class="custom-input-section">
                  <div class="input-output-container">
                    <div class="input-panel">
                      <div class="panel-header">
                        <span>标准输入 (stdin)</span>
                        <el-button size="small" link @click="useSampleInput">使用示例输入</el-button>
                      </div>
                      <el-input
                        v-model="customInput"
                        type="textarea"
                        :rows="4"
                        placeholder="在此输入测试数据..."
                        class="custom-input-textarea"
                      />
                    </div>
                    <div class="output-panel">
                      <div class="panel-header">
                        <span>标准输出 (stdout)</span>
                      </div>
                      <pre class="output-display">{{ runResult?.stdout || '运行后将显示在这里' }}</pre>
                    </div>
                  </div>
                </div>

                <!-- Monaco 编辑器 -->
                <div ref="editorContainer" class="monaco-editor-container"></div>

                <!-- 运行结果详情 -->
                <div v-if="runResult" class="run-result">
                  <h4>运行结果</h4>
                  <el-alert
                    :title="runResult.message || runResult.status"
                    :type="getResultType(runResult.status)"
                    show-icon
                  />
                  <div class="result-details">
                    <div class="result-item">
                      <span class="result-label">状态:</span>
                      <el-tag :type="getStatusTagType(runResult.status)" size="small">
                        {{ runResult.status }}
                      </el-tag>
                    </div>
                    <div class="result-item" v-if="runResult.time">
                      <span class="result-label">运行时间:</span>
                      <span class="result-value">{{ runResult.time }}s</span>
                    </div>
                    <div class="result-item" v-if="runResult.memory">
                      <span class="result-label">内存占用:</span>
                      <span class="result-value">{{ runResult.memory }}KB</span>
                    </div>
                    <div class="result-item" v-if="runResult.passedCount !== undefined">
                      <span class="result-label">通过情况:</span>
                      <span class="result-value">{{ runResult.passedCount }}/{{ runResult.totalCount }} 测试点通过</span>
                    </div>
                    <div class="result-item" v-if="runResult.stderr">
                      <span class="result-label">错误信息:</span>
                      <pre class="stderr-output">{{ runResult.stderr }}</pre>
                    </div>
                    <div class="result-item" v-if="runResult.compileOutput">
                      <span class="result-label">编译输出:</span>
                      <pre class="compile-output">{{ runResult.compileOutput }}</pre>
                    </div>
                  </div>

                  <!-- 每个测试用例的详细结果 -->
                  <div v-if="runResult.cases && runResult.cases.length > 0" class="case-details">
                    <h4>测试点详情</h4>
                    <el-table :data="runResult.cases" size="small" border>
                      <el-table-column prop="index" label="#" width="50" />
                      <el-table-column prop="status" label="状态" width="100">
                        <template #default="{ row }">
                          <el-tag :type="row.passed ? 'success' : 'danger'" size="small">
                            {{ row.passed ? '通过' : '失败' }}
                          </el-tag>
                        </template>
                      </el-table-column>
                      <el-table-column prop="time" label="耗时" width="80" />
                      <el-table-column prop="memory" label="内存" width="80" />
                      <el-table-column label="输入">
                        <template #default="{ row }">
                          <pre class="case-content">{{ row.input || '无' }}</pre>
                        </template>
                      </el-table-column>
                      <el-table-column label="期望输出">
                        <template #default="{ row }">
                          <pre class="case-content expected">{{ row.expectedOutput || '无' }}</pre>
                        </template>
                      </el-table-column>
                      <el-table-column label="实际输出">
                        <template #default="{ row }">
                          <pre class="case-content" :class="{ error: !row.passed }">{{ row.actualOutput || '无输出' }}</pre>
                        </template>
                      </el-table-column>
                    </el-table>
                  </div>
                </div>
              </el-card>

              <!-- 选择题/判断题/填空题提交区 -->
              <el-card v-else class="submit-card" shadow="never">
                <el-button
                  type="success"
                  size="large"
                  :icon="Promotion"
                  @click="submitChoice"
                  :loading="submitting"
                  :disabled="!canSubmitChoice"
                >
                  提交答案
                </el-button>
                <span v-if="!canSubmitChoice" class="hint-text">请先填写答案</span>
              </el-card>
            </template>

            <!-- 未选择题目的提示 -->
            <el-empty v-else description="请从左侧选择一道题目开始练习" :image-size="200">
              <el-button type="primary" @click="selectFirstQuestion">开始练习</el-button>
            </el-empty>
          </el-col>
        </el-row>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed, nextTick, watch, onUnmounted, shallowRef } from 'vue'
import { useUserStore } from '../store/user'
import { usePracticeStore } from '../store/practice'
import { ElMessage } from 'element-plus'
import {
  Edit, Collection, CircleCheck, Warning, InfoFilled, User,
  Search, Refresh, Timer, Cpu, VideoPlay, Promotion
} from '@element-plus/icons-vue'
import { wrongQuestionAPI, questionAPI } from '../api'

const userStore = useUserStore()
const practiceStore = usePracticeStore()

// 状态
const loading = ref(false)
const marking = ref(false)
const running = ref(false)
const submitting = ref(false)
const searchKeyword = ref('')
const filterDifficulty = ref('')
const filterType = ref('')
const currentQuestion = ref(null)
const selectedAnswer = ref('')
const multiSelectAnswers = ref([])
const fillBlankAnswer = ref('')
const selectedLanguage = ref(71) // Python 3
const editorContainer = ref(null)
const editor = shallowRef(null)
const runResult = ref(null)
const monacoInstance = shallowRef(null)
const customInput = ref('')
const testCases = ref([])

// 默认代码模板
const defaultCodeTemplates = {
  50: '#include <stdio.h>\n\nint main() {\n    // 请在此编写代码\n    return 0;\n}',
  54: '#include <iostream>\nusing namespace std;\n\nint main() {\n    // 请在此编写代码\n    return 0;\n}',
  62: 'import java.util.*;\n\npublic class Main {\n    public static void main(String[] args) {\n        // 请在此编写代码\n    }\n}',
  71: '# 请在此编写代码\n',
  63: '// 请在此编写代码\n'
}

// 计算属性
const filteredQuestions = computed(() => {
  return practiceStore.questions
})

const totalQuestions = computed(() => practiceStore.questions.length)
const completedCount = computed(() => practiceStore.completedQuestions.length)

// 监听筛选条件变化，重新加载题目
watch([searchKeyword, filterDifficulty, filterType], () => {
  loadQuestions()
})

// 方法
const loadQuestions = async () => {
  loading.value = true
  try {
    await practiceStore.loadQuestions({
      keyword: searchKeyword.value,
      difficulty: filterDifficulty.value,
      type: filterType.value
    })
  } catch (error) {
    ElMessage.error('加载题目失败')
  } finally {
    loading.value = false
  }
}

const selectQuestion = async (question) => {
  // 如果编辑器已存在，先销毁
  if (editor.value) {
    editor.value.dispose()
    editor.value = null
  }
  
  currentQuestion.value = question
  selectedAnswer.value = ''
  multiSelectAnswers.value = []
  fillBlankAnswer.value = ''
  runResult.value = null
  testCases.value = []
  
  // 如果是编程题，加载测试用例并初始化编辑器
  if (question.type === 'PROGRAMMING') {
    // 加载测试用例
    try {
      const res = await questionAPI.listPublicTestCases(question.id)
      if (res.success && res.data) {
        testCases.value = res.data
      }
    } catch (e) {
      // 加载测试用例失败，静默处理
    }
    
    await nextTick()
    // 使用 requestAnimationFrame 确保 DOM 完全渲染
    requestAnimationFrame(() => {
      initEditor()
    })
  }
}

const displaySampleInput = computed(() => {
  if (!currentQuestion.value) return ''
  if (currentQuestion.value.sampleInput) {
    return currentQuestion.value.sampleInput
  }
  if (testCases.value.length > 0) {
    return testCases.value[0].inputData || ''
  }
  return ''
})

const displaySampleOutput = computed(() => {
  if (!currentQuestion.value) return ''
  if (currentQuestion.value.sampleOutput) {
    return currentQuestion.value.sampleOutput
  }
  if (testCases.value.length > 0) {
    return testCases.value[0].expectedOutput || ''
  }
  return ''
})

const selectFirstQuestion = () => {
  if (filteredQuestions.value.length > 0) {
    selectQuestion(filteredQuestions.value[0])
  }
}

const isCompleted = (questionId) => {
  return practiceStore.isCompleted(questionId)
}

const markAsCompleted = async () => {
  if (!currentQuestion.value) return
  marking.value = true
  try {
    await practiceStore.markCompleted(currentQuestion.value.id)
    ElMessage.success('标记完成成功')
  } catch (error) {
    ElMessage.error('标记失败')
  } finally {
    marking.value = false
  }
}

const addToWrongBook = async () => {
  if (!currentQuestion.value) return
  try {
    await wrongQuestionAPI.add(currentQuestion.value.id)
    ElMessage.success('已加入错题本')
  } catch (error) {
    ElMessage.error('加入错题本失败')
  }
}

const runCode = async () => {
  if (!editor.value || !currentQuestion.value) return
  
  running.value = true
  runResult.value = null
  
  try {
    const sourceCode = editor.value.getValue()
    const result = await practiceStore.runCode({
      questionId: currentQuestion.value.id,
      sourceCode,
      languageId: selectedLanguage.value,
      input: customInput.value
    })
    
    runResult.value = result
  } catch (error) {
    runResult.value = {
      success: false,
      status: 'Error',
      message: error.message || '运行失败'
    }
  } finally {
    running.value = false
  }
}

const submitCode = async () => {
  if (!editor.value || !currentQuestion.value) return

  submitting.value = true
  runResult.value = null
  try {
    const sourceCode = editor.value.getValue()
    const result = await practiceStore.submitCode({
      questionId: currentQuestion.value.id,
      sourceCode,
      languageId: selectedLanguage.value
    })

    runResult.value = result
    if (result.status === 'Accepted') {
      ElMessage.success('恭喜！代码已通过所有测试点')
      await markAsCompleted()
    } else {
      ElMessage.warning('还有测试点未通过，请查看详情')
    }
  } catch (error) {
    ElMessage.error('提交失败: ' + (error.message || '未知错误'))
    runResult.value = {
      success: false,
      status: 'Error',
      message: error.message || '提交失败'
    }
  } finally {
    submitting.value = false
  }
}

const submitChoice = async () => {
  if (!currentQuestion.value) return

  let answer = ''
  if (currentQuestion.value.type === 'MULTIPLE_CHOICE') {
    answer = multiSelectAnswers.value.sort().join(',')
  } else if (currentQuestion.value.type === 'FILL_BLANK') {
    answer = fillBlankAnswer.value.trim()
  } else {
    answer = selectedAnswer.value
  }

  if (!answer) return
  
  submitting.value = true
  try {
    const result = await practiceStore.submitChoice({
      questionId: currentQuestion.value.id,
      answer: answer
    })
    
    if (result?.correct) {
      ElMessage.success('回答正确！')
      await markAsCompleted()
    } else {
      ElMessage.error('回答错误，请再试一次')
    }
  } catch (error) {
    ElMessage.error('提交失败')
  } finally {
    submitting.value = false
  }
}

const canSubmitChoice = computed(() => {
  if (!currentQuestion.value) return false
  if (currentQuestion.value.type === 'MULTIPLE_CHOICE') {
    return multiSelectAnswers.value.length > 0
  }
  if (currentQuestion.value.type === 'FILL_BLANK') {
    return fillBlankAnswer.value.trim().length > 0
  }
  return !!selectedAnswer.value
})

// 工具函数
const getDifficultyType = (difficulty) => {
  const map = { 'EASY': 'success', 'MEDIUM': 'warning', 'HARD': 'danger' }
  return map[difficulty] || 'info'
}

const getDifficultyLabel = (difficulty) => {
  const map = { 'EASY': '简单', 'MEDIUM': '中等', 'HARD': '困难' }
  return map[difficulty] || difficulty
}

const getTypeLabel = (type) => {
  const map = { 'PROGRAMMING': '编程题', 'SINGLE_CHOICE': '单选题', 'MULTIPLE_CHOICE': '多选题', 'TRUE_FALSE': '判断题', 'FILL_BLANK': '填空题' }
  return map[type] || type
}

const formatDescription = (desc) => {
  if (!desc) return ''
  return desc.replace(/\n/g, '<br>')
}

const getLanguageName = (languageId) => {
  const map = { 50: 'c', 54: 'cpp', 62: 'java', 71: 'python', 63: 'javascript' }
  return map[languageId] || 'plaintext'
}

const getResultType = (status) => {
  if (!status) return 'info'
  if (status.includes('AC') || status.includes('正确')) return 'success'
  if (status.includes('WA') || status.includes('错误')) return 'error'
  if (status.includes('TLE') || status.includes('超限')) return 'warning'
  if (status.includes('CE') || status.includes('编译')) return 'warning'
  if (status.includes('RE') || status.includes('运行')) return 'error'
  return 'info'
}

const getStatusTagType = (status) => {
  if (!status) return 'info'
  if (status.includes('AC') || status.includes('正确')) return 'success'
  if (status.includes('WA') || status.includes('错误')) return 'danger'
  if (status.includes('TLE') || status.includes('超限')) return 'warning'
  if (status.includes('MLE') || status.includes('内存')) return 'warning'
  if (status.includes('CE') || status.includes('编译')) return 'warning'
  if (status.includes('RE') || status.includes('运行')) return 'danger'
  return 'info'
}

const useSampleInput = () => {
  if (displaySampleInput.value) {
    customInput.value = displaySampleInput.value
  }
}

// 初始化 Monaco 编辑器
const initEditor = async () => {
  if (!editorContainer.value || editor.value) return
  
  try {
    // 动态导入 Monaco Editor
    if (!monacoInstance.value) {
      const monaco = await import('monaco-editor')
      monacoInstance.value = monaco
      
      // 配置 worker
      if (typeof window !== 'undefined') {
        window.MonacoEnvironment = {
          getWorkerUrl: function (moduleId, label) {
            return `https://cdn.jsdelivr.net/npm/monaco-editor@0.44.0/min/vs/base/worker/workerMain.js`
          }
        }
      }
    }
    
    const monaco = monacoInstance.value
    
    editor.value = monaco.editor.create(editorContainer.value, {
      value: defaultCodeTemplates[selectedLanguage.value] || '',
      language: getLanguageName(selectedLanguage.value),
      theme: 'vs-dark',  // 改为黑色主题
      automaticLayout: true,
      minimap: { enabled: false },
      fontSize: 14,
      lineNumbers: 'on',
      roundedSelection: false,
      scrollBeyondLastLine: false,
      readOnly: false
    })
  } catch (error) {
    // 编辑器初始化失败，静默处理
  }
}

// 监听语言变化
watch(selectedLanguage, (newVal, oldVal) => {
  if (editor.value && monacoInstance.value && currentQuestion.value) {
    // 保存旧语言的代码
    if (oldVal) {
      const code = editor.value.getValue()
      localStorage.setItem(`practice_code_${currentQuestion.value.id}_${oldVal}`, code)
    }

    // 切换 Monaco 编辑器语言
    monacoInstance.value.editor.setModelLanguage(editor.value.getModel(), getLanguageName(newVal))

    // 加载新语言的保存代码（触发 setupAutoSave 中的逻辑）
  }
})

// 自动保存代码到本地存储
let autoSaveTimer = null
let contentChangeDisposable = null

const setupAutoSave = () => {
  if (contentChangeDisposable) {
    contentChangeDisposable.dispose()
    contentChangeDisposable = null
  }

  if (editor.value && currentQuestion.value) {
    // 加载本地保存的代码
    const savedCode = localStorage.getItem(`practice_code_${currentQuestion.value.id}_${selectedLanguage.value}`)
    if (savedCode) {
      editor.value.setValue(savedCode)
    }

    // 监听编辑器内容变化，自动保存
    contentChangeDisposable = editor.value.onDidChangeModelContent(() => {
      if (autoSaveTimer) clearTimeout(autoSaveTimer)
      autoSaveTimer = setTimeout(() => {
        if (editor.value && currentQuestion.value) {
          const code = editor.value.getValue()
          localStorage.setItem(`practice_code_${currentQuestion.value.id}_${selectedLanguage.value}`, code)
        }
      }, 1000)
    })
  }
}

watch(() => currentQuestion.value?.id, () => {
  setupAutoSave()
})

watch(selectedLanguage, () => {
  setupAutoSave()
})

onMounted(() => {
  if (userStore.isLoggedIn && userStore.userRole === 'STUDENT') {
    loadQuestions()
  }
})

onUnmounted(() => {
  if (editor.value) {
    editor.value.dispose()
    editor.value = null
  }
})
</script>

<style scoped>
.practice-view {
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

/* 图标颜色类 */
.icon-success {
  color: var(--color-success);
}

.icon-warning {
  color: var(--color-warning);
}

.icon-info {
  color: var(--color-info);
}

/* 页面内容 */
.page-content {
  max-width: 1400px;
  margin: 0 auto;
  padding: var(--spacing-6) var(--spacing-5);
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

/* 题目列表卡片 */
.question-list-card {
  margin-bottom: var(--spacing-5);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-header-title {
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
}

.filter-section {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-2);
  margin-bottom: var(--spacing-4);
}

.search-input {
  width: 100%;
}

/* 题目列表 */
.question-list {
  max-height: clamp(300px, calc(100vh - 380px), 800px);
  overflow-y: auto;
}

.question-item {
  padding: var(--spacing-3);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: all var(--transition-base);
  margin-bottom: var(--spacing-2);
  border: 1px solid var(--color-border);
  background: var(--color-bg-primary);
}

.question-item:hover {
  background: var(--color-primary-light-9);
  border-color: var(--color-primary);
  transform: translateX(4px);
  box-shadow: var(--shadow-primary);
}

.question-item.active {
  background: var(--color-primary-light-9);
  border-color: var(--color-primary);
  box-shadow: var(--shadow-primary);
}

.question-item.completed {
  border-left: 4px solid var(--color-success);
}

.question-item-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-2);
}

.question-number {
  font-weight: var(--font-weight-semibold);
  color: var(--color-primary);
}

.question-item-title {
  font-size: var(--font-size-base);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-2);
  line-height: 1.4;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.question-item-meta {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
  font-size: var(--font-size-xs);
  color: var(--color-info);
}

.question-item-meta .el-icon {
  font-size: var(--font-size-base);
}

/* 加载骨架屏 */
.skeleton-item {
  pointer-events: none;
  border: none;
  background: var(--color-bg-secondary);
}

.skeleton-bar {
  display: block;
  border-radius: var(--radius-xs);
  background: linear-gradient(90deg, var(--color-border) 25%, var(--color-bg-secondary) 50%, var(--color-border) 75%);
  background-size: 200% 100%;
  animation: skeleton-shimmer 1.5s ease-in-out infinite;
}

.skeleton-bar-sm {
  width: 24px;
  height: 16px;
  margin-bottom: 0;
}

.skeleton-bar-xs {
  width: 40px;
  height: 20px;
  border-radius: 10px;
}

.skeleton-bar-lg {
  width: 80%;
  height: 14px;
  margin-top: var(--spacing-2);
}

.skeleton-bar-md {
  width: 50%;
  height: 12px;
  margin-top: var(--spacing-1);
}

@keyframes skeleton-shimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}

/* 题目详情卡片 */
.question-detail-card {
  margin-bottom: var(--spacing-5);
}

.question-title {
  font-size: var(--font-size-xl);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin: 0 0 var(--spacing-3) 0;
}

.question-tags {
  display: flex;
  gap: var(--spacing-2);
  flex-wrap: wrap;
}

.question-description {
  margin-bottom: var(--spacing-5);
}

.question-description h3,
.io-description h3 {
  font-size: var(--font-size-md);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-3);
  padding-bottom: var(--spacing-2);
  border-bottom: 1px solid var(--color-border);
}

.description-content {
  color: var(--color-text-regular);
  line-height: 1.8;
  font-size: var(--font-size-base);
}

.io-description {
  margin-bottom: var(--spacing-5);
}

.io-description pre {
  background: var(--color-bg-secondary);
  padding: var(--spacing-3);
  border-radius: var(--radius-sm);
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
  overflow-x: auto;
}

/* 选择题选项 */
.choice-options {
  margin-bottom: var(--spacing-5);
}

.choice-options h3 {
  font-size: var(--font-size-md);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-3);
}

.choice-radio-group {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-3);
}

.choice-radio {
  padding: var(--spacing-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  transition: all var(--transition-base);
}

.choice-radio:hover {
  border-color: var(--color-primary);
  background: var(--color-bg-secondary);
}

.choice-label {
  font-weight: var(--font-weight-semibold);
  color: var(--color-primary);
  margin-right: var(--spacing-2);
}

.choice-text {
  color: var(--color-text-regular);
}

/* 限制信息 */
.question-limits {
  display: flex;
  gap: var(--spacing-3);
  margin-top: var(--spacing-5);
  padding-top: var(--spacing-5);
  border-top: 1px solid var(--color-border);
}

/* 示例输入输出 */
.sample-io {
  margin-bottom: var(--spacing-5);
}

.sample-io h3 {
  font-size: var(--font-size-md);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-3);
}

.sample-content {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-3);
}

.sample-input,
.sample-output {
  background: var(--color-bg-secondary);
  border-radius: var(--radius-sm);
  padding: var(--spacing-3);
}

.sample-label {
  display: block;
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-regular);
  margin-bottom: var(--spacing-2);
}

.sample-input pre,
.sample-output pre {
  background: var(--color-bg-primary);
  padding: var(--spacing-2);
  border-radius: var(--radius-xs);
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-primary);
  font-family: var(--font-mono);
}

/* 代码编辑器卡片 */
.code-editor-card {
  margin-bottom: var(--spacing-5);
}

.editor-actions {
  display: flex;
  align-items: center;
}

.language-select {
  width: 120px;
  margin-right: var(--spacing-2);
}

.btn-wrong-book {
  margin-right: var(--spacing-2);
}

.fill-blank-input {
  width: 100%;
}

.monaco-editor-container {
  height: calc(100vh - 600px);
  min-height: 300px;
  max-height: 600px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  overflow: hidden;
  margin-top: var(--spacing-4);
}

/* 自定义输入输出区域 */
.custom-input-section {
  margin-bottom: var(--spacing-4);
}

.input-output-container {
  display: flex;
  gap: var(--spacing-4);
  margin-bottom: var(--spacing-3);
}

.input-panel,
.output-panel {
  flex: 1;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  overflow: hidden;
}

.panel-header {
  background: var(--color-bg-secondary);
  padding: var(--spacing-2) var(--spacing-3);
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: var(--font-size-sm);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-regular);
  border-bottom: 1px solid var(--color-border);
}

.custom-input-textarea textarea {
  font-family: var(--font-mono);
  font-size: var(--font-size-sm);
}

.output-display {
  min-height: 80px;
  max-height: 150px;
  overflow-y: auto;
  padding: var(--spacing-3);
  margin: 0;
  background: var(--color-fill-lighter);
  font-family: var(--font-mono);
  font-size: var(--font-size-sm);
  color: var(--color-text-primary);
  white-space: pre-wrap;
  word-break: break-all;
}

/* 运行结果 */
.run-result {
  margin-top: var(--spacing-5);
  padding-top: var(--spacing-5);
  border-top: 1px solid var(--color-border);
}

.run-result h4 {
  font-size: var(--font-size-base);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-3);
}

.result-details {
  margin-top: var(--spacing-3);
  display: flex;
  flex-direction: column;
  gap: var(--spacing-2);
}

.result-item {
  display: flex;
  align-items: flex-start;
  gap: var(--spacing-2);
  font-size: var(--font-size-sm);
}

.result-label {
  color: var(--color-info);
  min-width: 70px;
}

.result-value {
  color: var(--color-text-primary);
}

.stderr-output,
.compile-output {
  background: var(--color-danger-light-9);
  color: var(--color-danger);
  padding: var(--spacing-2);
  border-radius: var(--radius-xs);
  margin: var(--spacing-1) 0;
  font-family: var(--font-mono);
  font-size: var(--font-size-xs);
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 100px;
  overflow-y: auto;
  flex: 1;
}

/* 测试点详情 */
.case-details {
  margin-top: var(--spacing-5);
  padding-top: var(--spacing-5);
  border-top: 1px solid var(--color-border);
}

.case-details h4 {
  font-size: var(--font-size-base);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-3);
}

.case-content {
  font-family: var(--font-mono);
  font-size: var(--font-size-xs);
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
  background: var(--color-bg-secondary);
  padding: var(--spacing-1);
  border-radius: var(--radius-xs);
}

.case-content.expected {
  background: var(--color-primary-light-9);
  color: var(--color-primary);
}

.case-content.error {
  background: var(--color-danger-light-9);
  color: var(--color-danger);
}

.output-section {
  margin-top: var(--spacing-3);
}

.output-label {
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
  margin-bottom: var(--spacing-1);
}

.output-content {
  background: var(--color-bg-secondary);
  padding: var(--spacing-3);
  border-radius: var(--radius-sm);
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
  overflow-x: auto;
  max-height: 200px;
  overflow-y: auto;
}

/* 提交卡片 */
.submit-card {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
}

.hint-text {
  color: var(--color-info);
  font-size: var(--font-size-base);
}

/* 响应式 */
@media (max-width: 768px) {
  .header-content {
    flex-direction: column;
    gap: var(--spacing-4);
    text-align: center;
  }

  .question-list {
    max-height: 300px;
  }

  .monaco-editor-container {
    height: 300px;
    min-height: 250px;
    max-height: 400px;
  }

  .editor-actions {
    flex-wrap: wrap;
    gap: var(--spacing-2);
  }
}
</style>
