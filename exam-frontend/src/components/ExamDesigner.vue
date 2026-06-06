<template>
  <el-drawer
    v-model="dialogVisible"
    :title="exam ? `设计试卷 - ${exam.name}` : '设计试卷'"
    size="85%"
    :close-on-click-modal="false"
  >
    <div class="exam-designer" v-if="exam">
      <el-alert
        v-if="exam.published"
        title="已发布的考试不能修改题目"
        type="warning"
        show-icon
        :closable="false"
        style="margin-bottom: 15px;"
      />

      <div class="designer-layout">
        <!-- 组卷模式切换 -->
        <div class="mode-switcher">
          <el-radio-group v-model="examMode" size="large" :disabled="exam.published">
            <el-radio-button value="FIXED">固定组卷</el-radio-button>
            <el-radio-button value="RANDOM">随机组卷</el-radio-button>
          </el-radio-group>
          <span class="mode-tip">{{ modeTip }}</span>
        </div>

        <!-- 固定组卷模式 -->
        <template v-if="examMode === 'FIXED'">
          <div class="question-selector">
            <div class="selector-header">
              <h4>题目选择</h4>
              <div class="selector-filters">
                <el-select v-model="filterType" placeholder="题目类型" clearable size="small" style="width: 130px;">
                  <el-option label="全部类型" value="" />
                  <el-option label="单选题" value="SINGLE_CHOICE" />
                  <el-option label="多选题" value="MULTIPLE_CHOICE" />
                  <el-option label="判断题" value="TRUE_FALSE" />
                  <el-option label="填空题" value="FILL_BLANK" />
                  <el-option label="编程题" value="PROGRAMMING" />
                </el-select>
                <el-select v-model="filterDifficulty" placeholder="难度" clearable size="small" style="width: 100px;">
                  <el-option label="全部" value="" />
                  <el-option label="简单" value="EASY" />
                  <el-option label="中等" value="MEDIUM" />
                  <el-option label="困难" value="HARD" />
                </el-select>
              </div>
            </div>

            <el-table
              ref="questionTableRef"
              :data="filteredQuestions"
              @selection-change="handleSelectionChange"
              max-height="400"
              size="small"
              :row-key="row => row.id"
            >
              <el-table-column type="selection" width="45" :selectable="checkSelectable" />
              <el-table-column prop="id" label="ID" width="60" />
              <el-table-column prop="type" label="类型" width="100">
                <template #default="{ row }">
                  <el-tag size="small" :type="getTypeTagType(row.type)">{{ getTypeLabel(row.type) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="title" label="标题" />
              <el-table-column prop="difficulty" label="难度" width="70">
                <template #default="{ row }">
                  <el-tag size="small" :type="getDifficultyTagType(row.difficulty)">{{ getDifficultyLabel(row.difficulty) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="分值" width="80">
                <template #default="{ row }">
                  <el-input-number
                    v-model="scoreMap[row.id]"
                    size="small"
                    :min="0"
                    :max="100"
                    :disabled="exam.published"
                    @change="calculateTotal"
                  />
                </template>
              </el-table-column>
            </el-table>

            <div class="selector-footer">
              <span class="muted">已选 {{ selectedQuestions.length }} 题，合计 {{ selectedScore }} 分</span>
            </div>
          </div>

          <div class="exam-paper-preview">
            <div class="preview-header">
              <h4>试卷预览</h4>
              <span class="muted">总分: {{ totalScore }} 分</span>
            </div>

            <div class="exam-info">
              <h3>{{ exam.name }}</h3>
              <p class="muted">
                考试时长: {{ exam.durationMinutes }}分钟 |
                题目数量: {{ selectedQuestions.length }} |
                总分: {{ totalScore }}分
              </p>
            </div>

            <div v-if="selectedQuestions.length === 0" class="empty-paper">
              <el-icon :size="40"><Document /></el-icon>
              <p>请从左侧选择题目</p>
            </div>

            <div v-else class="paper-questions">
              <div
                v-for="(q, idx) in selectedQuestions"
                :key="q.id"
                class="paper-question-item"
                :class="{ 'is-dragging': draggingIndex === idx }"
                draggable="true"
                @dragstart="onDragStart(idx)"
                @dragover.prevent
                @drop="onDrop(idx)"
                @dragend="onDragEnd"
              >
                <div class="question-drag-handle" v-if="!exam.published">
                  <el-icon><Rank /></el-icon>
                </div>
                <div class="question-number">{{ idx + 1 }}.</div>
                <div class="question-content">
                  <div class="question-header">
                    <el-tag size="small" :type="getTypeTagType(q.type)">{{ getTypeLabel(q.type) }}</el-tag>
                    <el-tag size="small" :type="getDifficultyTagType(q.difficulty)">{{ getDifficultyLabel(q.difficulty) }}</el-tag>
                    <span class="question-score">{{ scoreMap[q.id] || 0 }}分</span>
                  </div>
                  <div class="question-title">{{ q.title }}</div>
                  <div v-if="q.type !== 'PROGRAMMING'" class="question-options">
                    <div v-for="(opt, oIdx) in (q.choiceOptions || [])" :key="oIdx" class="option-item">
                      <span class="option-label">{{ String.fromCharCode(65 + oIdx) }}.</span>
                      <span>{{ opt.text || opt }}</span>
                    </div>
                  </div>
                  <div v-else class="question-io">
                    <div><strong>输入说明:</strong> {{ q.inputDesc || '无' }}</div>
                    <div><strong>输出说明:</strong> {{ q.outputDesc || '无' }}</div>
                  </div>
                </div>
                <div class="question-actions" v-if="!exam.published">
                  <el-button type="danger" size="small" text @click="removeQuestion(idx)">
                    <el-icon><Delete /></el-icon>
                  </el-button>
                </div>
              </div>
            </div>
          </div>
        </template>

        <!-- 随机组卷配置面板 -->
        <template v-else>
          <div class="random-config-panel">
            <el-card class="random-config-card" shadow="never">
              <template #header>
                <div class="card-header">
                  <el-icon :size="20" color="var(--color-primary)"><Setting /></el-icon>
                  <span>随机组卷配置</span>
                </div>
              </template>

              <el-form :model="randomConfig" label-width="100px" label-position="right">
                <el-form-item label="抽题数量">
                  <el-input-number
                    v-model="randomConfig.count"
                    :min="1"
                    :max="200"
                    :step="5"
                    size="large"
                  />
                  <span class="form-tip">将从题库中随机抽取指定数量的题目</span>
                </el-form-item>

                <el-form-item label="试卷总分">
                  <el-input-number
                    v-model="randomConfig.totalScore"
                    :min="1"
                    :max="1000"
                    :step="10"
                    size="large"
                  />
                  <span class="form-tip">每题平均 {{ Math.floor(randomConfig.totalScore / Math.max(randomConfig.count, 1)) }} 分（余数平均分配）</span>
                </el-form-item>

                <el-form-item label="难度筛选">
                  <el-checkbox-group v-model="randomConfig.difficulties">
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
                  <el-checkbox-group v-model="randomConfig.types">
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

                <el-form-item label="知识点">
                  <el-select
                    v-model="randomConfig.knowledgePoints"
                    multiple
                    filterable
                    allow-create
                    default-first-option
                    placeholder="输入或选择知识点（可留空）"
                    style="width: 100%"
                  >
                    <el-option v-for="kp in knowledgePointOptions" :key="kp" :label="kp" :value="kp" />
                  </el-select>
                  <span class="form-tip">不选表示不限制知识点，系统将随机抽取</span>
                </el-form-item>

                <el-divider />

                <el-form-item label="预估情况">
                  <el-descriptions :column="2" border size="small">
                    <el-descriptions-item label="可用题目数">{{ availableQuestionsCount }}</el-descriptions-item>
                    <el-descriptions-item label="每题平均分值">{{ Math.floor(randomConfig.totalScore / Math.max(randomConfig.count, 1)) }} 分</el-descriptions-item>
                  </el-descriptions>
                </el-form-item>
              </el-form>
            </el-card>

            <!-- 题库预览 -->
            <el-card class="random-preview-card" shadow="never" style="margin-top: 20px;">
              <template #header>
                <div class="card-header">
                  <span>题库预览（符合条件的前 50 题）</span>
                  <el-tag type="primary">共 {{ availableQuestionsCount }} 题可用</el-tag>
                </div>
              </template>
              <el-table :data="previewQuestions" size="small" max-height="300" stripe>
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
              </el-table>
            </el-card>
          </div>
        </template>
      </div>

      <div class="designer-footer">
        <el-button @click="dialogVisible = false">关闭</el-button>
        <el-button v-if="examMode === 'FIXED'" @click="clearSelection" :disabled="exam.published">清空选择</el-button>
        <el-button type="primary" @click="handleSave" :loading="saving" :disabled="!canSave">
          {{ saveButtonText }}
        </el-button>
      </div>
    </div>
  </el-drawer>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Document, Rank, Delete, Setting } from '@element-plus/icons-vue'
import { questionAPI, examAPI } from '../api'

const props = defineProps({
  modelValue: Boolean,
  exam: Object
})

const emit = defineEmits(['update:modelValue', 'success'])

const dialogVisible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

const examMode = ref('FIXED')
const allQuestions = ref([])
const selectedQuestions = ref([])
const scoreMap = ref({})
const filterType = ref('')
const filterDifficulty = ref('')
const saving = ref(false)
const questionTableRef = ref(null)

const draggingIndex = ref(-1)
const dragStartIndex = ref(-1)

const knowledgePointOptions = ref([])
const randomConfig = ref({
  count: 30,
  totalScore: 100,
  difficulties: [],
  types: [],
  knowledgePoints: []
})

const modeTip = computed(() => {
  return examMode.value === 'FIXED'
    ? '手动选择题目并自定义分值'
    : '按规则随机抽取题目，系统自动分配分值'
})

const filteredQuestions = computed(() => {
  return allQuestions.value.filter(q => {
    if (filterType.value && q.type !== filterType.value) return false
    if (filterDifficulty.value && q.difficulty !== filterDifficulty.value) return false
    return true
  })
})

const previewQuestions = computed(() => {
  let filtered = [...allQuestions.value]

  if (randomConfig.value.difficulties.length > 0) {
    filtered = filtered.filter(q => randomConfig.value.difficulties.includes(q.difficulty))
  }

  if (randomConfig.value.types.length > 0) {
    filtered = filtered.filter(q => randomConfig.value.types.includes(q.type))
  }

  if (randomConfig.value.knowledgePoints.length > 0) {
    filtered = filtered.filter(q => {
      if (!q.knowledgePoints) return false
      return randomConfig.value.knowledgePoints.some(kp => q.knowledgePoints.includes(kp))
    })
  }

  return filtered.slice(0, 50)
})

const availableQuestionsCount = computed(() => {
  let filtered = [...allQuestions.value]

  if (randomConfig.value.difficulties.length > 0) {
    filtered = filtered.filter(q => randomConfig.value.difficulties.includes(q.difficulty))
  }

  if (randomConfig.value.types.length > 0) {
    filtered = filtered.filter(q => randomConfig.value.types.includes(q.type))
  }

  if (randomConfig.value.knowledgePoints.length > 0) {
    filtered = filtered.filter(q => {
      if (!q.knowledgePoints) return false
      return randomConfig.value.knowledgePoints.some(kp => q.knowledgePoints.includes(kp))
    })
  }

  return filtered.length
})

const totalScore = computed(() => {
  return selectedQuestions.value.reduce((sum, q) => sum + (scoreMap.value[q.id] || 0), 0)
})

const selectedScore = computed(() => {
  return selectedQuestions.value.reduce((sum, q) => sum + (scoreMap.value[q.id] || 0), 0)
})

const canSave = computed(() => {
  if (!props.exam) return false
  if (props.exam.published) return false

  if (examMode.value === 'FIXED') {
    return selectedQuestions.value.length > 0
  } else {
    return randomConfig.value.count > 0 && randomConfig.value.totalScore > 0
  }
})

const saveButtonText = computed(() => {
  if (examMode.value === 'FIXED') {
    return `保存试卷 (${selectedQuestions.value.length}题 / ${totalScore.value}分)`
  } else {
    return `保存随机规则 (${randomConfig.value.count}题 / ${randomConfig.value.totalScore}分)`
  }
})

const checkSelectable = () => !props.exam?.published

const handleSelectionChange = (selection) => {
  // selection 仅包含当前页/当前可见的已选行，需用 allQuestions 全集 + rowKey 来维护
  // 简化做法：仅更新 selectedQuestions 为当前 selection（但保留从后端加载的、当前不可见的题）
  const currentSelectedIds = new Set(selection.map(q => q.id))
  // 保留：1) 当前 selection 中的所有题；2) 后端加载的但 el-table 中没有的题
  const knownQuestionIds = new Set(allQuestions.value.map(q => q.id))
  const newSelected = [
    // 保留后端加载的、但 el-table 中不存在的题（如其他页/筛选掉）
    ...selectedQuestions.value.filter(q => !knownQuestionIds.has(q.id)),
    // 加上当前 selection
    ...selection
  ]
  // 去重（按 id）
  const seen = new Set()
  selectedQuestions.value = newSelected.filter(q => {
    if (seen.has(q.id)) return false
    seen.add(q.id)
    return true
  })

  // 初始化新增题目的默认分
  currentSelectedIds.forEach(id => {
    if (!scoreMap.value[id]) {
      const q = allQuestions.value.find(aq => aq.id === id)
      if (q) scoreMap.value[id] = getDefaultScore(q.type)
    }
  })
}

const getDefaultScore = (type) => {
  switch (type) {
    case 'PROGRAMMING': return 20
    case 'SINGLE_CHOICE': return 5
    case 'MULTIPLE_CHOICE': return 10
    default: return 10
  }
}

const getTypeLabel = (type) => {
  switch (type) {
    case 'PROGRAMMING': return '编程'
    case 'SINGLE_CHOICE': return '单选'
    case 'MULTIPLE_CHOICE': return '多选'
    case 'TRUE_FALSE': return '判断'
    case 'FILL_BLANK': return '填空'
    default: return type
  }
}

const getTypeTagType = (type) => {
  switch (type) {
    case 'PROGRAMMING': return 'primary'
    case 'SINGLE_CHOICE': return 'success'
    case 'MULTIPLE_CHOICE': return 'warning'
    default: return 'info'
  }
}

const getDifficultyLabel = (diff) => {
  switch (diff) {
    case 'EASY': return '简'
    case 'MEDIUM': return '中'
    case 'HARD': return '难'
    default: return diff
  }
}

const getDifficultyTagType = (diff) => {
  switch (diff) {
    case 'EASY': return 'success'
    case 'MEDIUM': return 'warning'
    case 'HARD': return 'danger'
    default: return 'info'
  }
}

const removeQuestion = (index) => {
  const q = selectedQuestions.value[index]
  selectedQuestions.value.splice(index, 1)
  const tableRow = allQuestions.value.find(aq => aq.id === q.id)
  if (tableRow && questionTableRef.value) {
    questionTableRef.value.toggleRowSelection(tableRow, false)
  }
}

const clearSelection = () => {
  selectedQuestions.value = []
  scoreMap.value = {}
  if (questionTableRef.value) {
    questionTableRef.value.clearSelection()
  }
}

const onDragStart = (index) => {
  dragStartIndex.value = index
  draggingIndex.value = index
}

const onDrop = (dropIndex) => {
  if (dragStartIndex.value === -1 || dragStartIndex.value === dropIndex) return

  const questions = [...selectedQuestions.value]
  const [removed] = questions.splice(dragStartIndex.value, 1)
  questions.splice(dropIndex, 0, removed)
  selectedQuestions.value = questions

  onDragEnd()
}

const onDragEnd = () => {
  draggingIndex.value = -1
  dragStartIndex.value = -1
}

const calculateTotal = () => {
}

const loadQuestions = async () => {
  try {
    const response = await questionAPI.list()
    if (response && response.success && response.data) {
      allQuestions.value = response.data

      const kpSet = new Set()
      response.data.forEach(q => {
        if (q.knowledgePoints) {
          const points = q.knowledgePoints.split(',').map(kp => kp.trim()).filter(Boolean)
          points.forEach(kp => kpSet.add(kp))
        }
      })
      knowledgePointOptions.value = Array.from(kpSet)
    }
  } catch (e) {
    ElMessage.error('加载题目失败')
  }
}

const handleSave = async () => {
  if (examMode.value === 'FIXED') {
    await saveFixedExam()
  } else {
    await saveRandomExam()
  }
}

const saveFixedExam = async () => {
  if (selectedQuestions.value.length === 0) {
    ElMessage.warning('请至少选择一个题目')
    return
  }

  const questions = selectedQuestions.value.map((q, idx) => ({
    questionId: q.id,
    score: scoreMap.value[q.id] || getDefaultScore(q.type),
    orderIndex: idx + 1
  }))

  saving.value = true
  try {
    await examAPI.setExamQuestions(props.exam.id, { questions })
    ElMessage.success('试卷保存成功')
    emit('success')
    dialogVisible.value = false
  } catch (e) {
    ElMessage.error('保存失败: ' + (e.message || '服务器错误'))
  } finally {
    saving.value = false
  }
}

const saveRandomExam = async () => {
  if (availableQuestionsCount.value < randomConfig.value.count) {
    ElMessage.warning(`可用题目不足！当前仅有 ${availableQuestionsCount.value} 题，但需要 ${randomConfig.value.count} 题`)
    return
  }

  saving.value = true
  try {
    await examAPI.update(props.exam.id, {
      mode: 'RANDOM',
      randomCount: randomConfig.value.count,
      totalScore: randomConfig.value.totalScore,
      randomDifficulties: randomConfig.value.difficulties.join(','),
      randomKnowledgePoints: randomConfig.value.knowledgePoints.join(','),
      startAt: props.exam.startAt,
      endAt: props.exam.endAt,
      durationMinutes: props.exam.durationMinutes,
      name: props.exam.name
    })

    ElMessage.success('随机组卷规则保存成功！发布时将自动抽题')
    emit('success')
    dialogVisible.value = false
  } catch (e) {
    ElMessage.error('保存失败: ' + (e.message || '服务器错误'))
  } finally {
    saving.value = false
  }
}

watch(dialogVisible, async (val) => {
  if (val) {
    await loadQuestions()

    examMode.value = props.exam?.mode === 'RANDOM' ? 'RANDOM' : 'FIXED'

    selectedQuestions.value = []
    scoreMap.value = {}

    if (props.exam?.mode === 'RANDOM') {
      randomConfig.value = {
        count: props.exam.randomCount || 30,
        totalScore: props.exam.totalScore || 100,
        difficulties: props.exam.randomDifficulties ? props.exam.randomDifficulties.split(',').filter(Boolean) : [],
        types: props.exam.randomTypes ? props.exam.randomTypes.split(',').filter(Boolean) : [],
        knowledgePoints: props.exam.randomKnowledgePoints ? props.exam.randomKnowledgePoints.split(',').filter(Boolean) : []
      }
    } else if (props.exam?.id) {
      // When opening for an existing exam, load its questions
      try {
        const res = await examAPI.preview(props.exam.id)
        if (res && res.success && res.data && res.data.questions) {
          selectedQuestions.value = res.data.questions.map(q => ({
            id: q.id,
            type: q.type,
            title: q.title,
            difficulty: q.difficulty,
            knowledgePoints: q.knowledgePoints,
            choiceOptions: q.choiceOptions,
            inputDesc: q.inputDesc,
            outputDesc: q.outputDesc
          }))
          res.data.questions.forEach(q => {
            scoreMap.value[q.id] = q.score || getDefaultScore(q.type)
          })
        }
      } catch (e) {
        console.error('Failed to load exam questions', e)
      }
    }
  }
})
</script>

<style scoped>
.exam-designer {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.mode-switcher {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
  margin-bottom: var(--spacing-5);
  padding: var(--spacing-3) var(--spacing-4);
  background: var(--gradient-page-bg);
  border-radius: var(--radius-md);
}

.mode-tip {
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
}

.designer-layout {
  display: flex;
  gap: var(--spacing-5);
  flex: 1;
  min-height: 0;
}

.question-selector {
  width: 55%;
  display: flex;
  flex-direction: column;
}

.selector-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-3);
}

.selector-header h4 {
  margin: 0;
}

.selector-filters {
  display: flex;
  gap: var(--spacing-2);
}

.selector-footer {
  margin-top: var(--spacing-3);
  text-align: right;
}

.exam-paper-preview {
  width: 45%;
  display: flex;
  flex-direction: column;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  padding: var(--spacing-4);
  background: var(--color-bg-secondary);
}

.preview-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-4);
}

.preview-header h4 {
  margin: 0;
}

.exam-info {
  text-align: center;
  padding-bottom: var(--spacing-4);
  border-bottom: 2px solid var(--color-border-light);
  margin-bottom: var(--spacing-4);
}

.exam-info h3 {
  margin: 0 0 var(--spacing-2) 0;
}

.exam-info p {
  margin: 0;
  font-size: var(--font-size-sm);
}

.empty-paper {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--color-text-placeholder);
}

.empty-paper p {
  margin-top: var(--spacing-3);
}

.paper-questions {
  flex: 1;
  overflow-y: auto;
}

.paper-question-item {
  display: flex;
  align-items: flex-start;
  padding: var(--spacing-3);
  margin-bottom: var(--spacing-3);
  background: var(--color-bg-primary);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-sm);
  cursor: grab;
  transition: all var(--transition-fast);
}

.paper-question-item:hover {
  box-shadow: var(--shadow-md);
}

.paper-question-item.is-dragging {
  opacity: 0.5;
  background: var(--color-primary-light-8);
}

.question-drag-handle {
  color: var(--color-text-placeholder);
  margin-right: var(--spacing-2);
  cursor: grab;
}

.question-number {
  font-weight: var(--font-weight-bold);
  margin-right: var(--spacing-2);
  min-width: 25px;
}

.question-content {
  flex: 1;
}

.question-header {
  display: flex;
  gap: var(--spacing-2);
  align-items: center;
  margin-bottom: var(--spacing-2);
}

.question-score {
  margin-left: auto;
  font-weight: var(--font-weight-bold);
  color: var(--color-primary);
}

.question-title {
  font-size: var(--font-size-base);
  margin-bottom: var(--spacing-2);
}

.question-options {
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
}

.option-item {
  padding: 2px 0;
}

.option-label {
  font-weight: var(--font-weight-bold);
  margin-right: var(--spacing-1);
}

.question-io {
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
}

.question-io div {
  padding: 2px 0;
}

.question-actions {
  margin-left: var(--spacing-2);
}

.random-config-panel {
  flex: 1;
  overflow-y: auto;
}

.random-config-card .card-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  font-weight: var(--font-weight-semibold);
}

.form-tip {
  display: block;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  margin-top: var(--spacing-1);
}

.random-preview-card .card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.designer-footer {
  margin-top: var(--spacing-5);
  padding-top: var(--spacing-4);
  border-top: 1px solid var(--color-border-light);
  display: flex;
  justify-content: flex-end;
  gap: var(--spacing-3);
}

.muted {
  color: var(--color-text-placeholder);
  font-size: var(--font-size-sm);
}
</style>
