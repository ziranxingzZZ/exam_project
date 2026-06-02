<template>
  <div class="similarity-view">
    <el-card class="header-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span class="title">代码相似度检测</span>
          <span class="subtitle">检测学生代码提交之间的相似度，发现可能的抄袭行为</span>
        </div>
      </template>

      <el-tabs v-model="activeTab" type="border-card">
        <!-- ==================== 考试相似度 ==================== -->
        <el-tab-pane label="考试相似度" name="exam">
          <div class="filter-section">
            <el-form :inline="true" :model="examFilter">
              <el-form-item label="选择考试">
                <el-select v-model="examFilter.examId" placeholder="请选择考试" style="width: 280px;" @change="onExamChange">
                  <el-option v-for="exam in exams" :key="exam.id" :label="exam.name" :value="exam.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="选择题目">
                <el-select v-model="examFilter.questionId" placeholder="全部题目" style="width: 200px;" clearable>
                  <el-option v-for="q in examQuestions" :key="q.questionId" :label="`题目 ${q.questionId}`" :value="q.questionId" />
                </el-select>
              </el-form-item>
              <el-form-item label="相似度阈值">
                <el-slider v-model="examFilter.threshold" :min="0" :max="100" :format-tooltip="val => val + '%'" style="width: 150px;" />
              </el-form-item>
              <el-form-item label="算法">
                <el-select v-model="examFilter.algorithm" style="width: 120px;">
                  <el-option label="Jaccard" value="jaccard" />
                  <el-option label="Levenshtein" value="levenshtein" />
                  <el-option label="N-gram" value="ngram" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" @click="runExamCheck" :loading="examChecking" :disabled="!examFilter.examId">
                  <el-icon><Search /></el-icon>开始检测
                </el-button>
              </el-form-item>
            </el-form>
          </div>

          <el-card class="result-card" shadow="never" v-if="examResults.length > 0">
            <template #header>
              <div class="card-header">
                <span>检测结果</span>
                <el-tag type="danger" effect="dark">{{ examResults.length }} 对代码相似度超过阈值</el-tag>
              </div>
            </template>
            <el-table :data="examResults" stripe style="width: 100%">
              <el-table-column prop="questionTitle" label="题目" min-width="150">
                <template #default="scope">
                  <el-text truncated>{{ scope.row.questionTitle || `题目 ${scope.row.questionId}` }}</el-text>
                </template>
              </el-table-column>
              <el-table-column label="学生1" width="120">
                <template #default="scope">
                  <el-tooltip :content="`ID: ${scope.row.student1Id}`">
                    <span>{{ scope.row.student1Name }}</span>
                  </el-tooltip>
                </template>
              </el-table-column>
              <el-table-column label="学生2" width="120">
                <template #default="scope">
                  <el-tooltip :content="`ID: ${scope.row.student2Id}`">
                    <span>{{ scope.row.student2Name }}</span>
                  </el-tooltip>
                </template>
              </el-table-column>
              <el-table-column prop="similarityScore" label="相似度" width="150" sortable>
                <template #default="scope">
                  <el-progress
                    :percentage="Math.round(scope.row.similarityScore * 100)"
                    :color="getProgressColor(scope.row.similarityScore)"
                    :stroke-width="18"
                    :text-inside="true"
                  />
                </template>
              </el-table-column>
              <el-table-column prop="algorithm" label="算法" width="100">
                <template #default="scope">
                  <el-tag size="small">{{ scope.row.algorithm }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="createdAt" label="检测时间" width="160" />
              <el-table-column label="操作" width="100" fixed="right">
                <template #default="scope">
                  <el-button size="small" type="primary" link @click="viewDetail(scope.row, 'exam')">查看详情</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>

          <el-empty v-else-if="!examChecking" description="请选择考试并点击开始检测" :image-size="200" />
        </el-tab-pane>

        <!-- ==================== 作业相似度 ==================== -->
        <el-tab-pane label="作业相似度" name="homework">
          <div class="filter-section">
            <el-form :inline="true" :model="hwFilter">
              <el-form-item label="选择作业">
                <el-select v-model="hwFilter.homeworkId" placeholder="请选择作业" style="width: 280px;" @change="onHomeworkChange">
                  <el-option v-for="hw in homeworks" :key="hw.id" :label="hw.title" :value="hw.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="选择题目">
                <el-select v-model="hwFilter.questionId" placeholder="全部题目" style="width: 200px;" clearable>
                  <el-option v-for="q in hwQuestions" :key="q.questionId" :label="`题目 ${q.questionId}`" :value="q.questionId" />
                </el-select>
              </el-form-item>
              <el-form-item label="相似度阈值">
                <el-slider v-model="hwFilter.threshold" :min="0" :max="100" :format-tooltip="val => val + '%'" style="width: 150px;" />
              </el-form-item>
              <el-form-item label="算法">
                <el-select v-model="hwFilter.algorithm" style="width: 120px;">
                  <el-option label="Jaccard" value="jaccard" />
                  <el-option label="Levenshtein" value="levenshtein" />
                  <el-option label="N-gram" value="ngram" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" @click="runHomeworkCheck" :loading="hwChecking" :disabled="!hwFilter.homeworkId">
                  <el-icon><Search /></el-icon>开始检测
                </el-button>
              </el-form-item>
            </el-form>
          </div>

          <el-card class="result-card" shadow="never" v-if="hwResults.length > 0">
            <template #header>
              <div class="card-header">
                <span>检测结果</span>
                <el-tag type="danger" effect="dark">{{ hwResults.length }} 对代码相似度超过阈值</el-tag>
              </div>
            </template>
            <el-table :data="hwResults" stripe style="width: 100%">
              <el-table-column prop="questionTitle" label="题目" min-width="150">
                <template #default="scope">
                  <el-text truncated>{{ scope.row.questionTitle || `题目 ${scope.row.questionId}` }}</el-text>
                </template>
              </el-table-column>
              <el-table-column label="学生1" width="120">
                <template #default="scope">
                  <el-tooltip :content="`ID: ${scope.row.student1Id}`">
                    <span>{{ scope.row.student1Name }}</span>
                  </el-tooltip>
                </template>
              </el-table-column>
              <el-table-column label="学生2" width="120">
                <template #default="scope">
                  <el-tooltip :content="`ID: ${scope.row.student2Id}`">
                    <span>{{ scope.row.student2Name }}</span>
                  </el-tooltip>
                </template>
              </el-table-column>
              <el-table-column prop="similarityScore" label="相似度" width="150" sortable>
                <template #default="scope">
                  <el-progress
                    :percentage="Math.round(scope.row.similarityScore * 100)"
                    :color="getProgressColor(scope.row.similarityScore)"
                    :stroke-width="18"
                    :text-inside="true"
                  />
                </template>
              </el-table-column>
              <el-table-column prop="algorithm" label="算法" width="100">
                <template #default="scope">
                  <el-tag size="small">{{ scope.row.algorithm }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="createdAt" label="检测时间" width="160" />
              <el-table-column label="操作" width="100" fixed="right">
                <template #default="scope">
                  <el-button size="small" type="primary" link @click="viewDetail(scope.row, 'homework')">查看详情</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>

          <el-empty v-else-if="!hwChecking" description="请选择作业并点击开始检测" :image-size="200" />
        </el-tab-pane>

        <!-- ==================== 开源对比 ==================== -->
        <el-tab-pane label="开源对比" name="opensource">
          <el-tabs v-model="osSubTab" type="card">
            <!-- 考试开源对比 -->
            <el-tab-pane label="考试开源对比" name="exam-os">
              <div class="filter-section">
                <el-form :inline="true" :model="osExamFilter">
                  <el-form-item label="选择考试">
                    <el-select v-model="osExamFilter.examId" placeholder="请选择考试" style="width: 280px;" @change="onOsExamChange">
                      <el-option v-for="exam in exams" :key="exam.id" :label="exam.name" :value="exam.id" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="选择题目">
                    <el-select v-model="osExamFilter.questionId" placeholder="全部题目" style="width: 200px;" clearable>
                      <el-option v-for="q in osExamQuestions" :key="q.questionId" :label="`题目 ${q.questionId}`" :value="q.questionId" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="相似度阈值">
                    <el-slider v-model="osExamFilter.threshold" :min="0" :max="100" :format-tooltip="val => val + '%'" style="width: 150px;" />
                  </el-form-item>
                  <el-form-item label="算法">
                    <el-select v-model="osExamFilter.algorithm" style="width: 120px;">
                      <el-option label="Jaccard" value="jaccard" />
                      <el-option label="Levenshtein" value="levenshtein" />
                      <el-option label="N-gram" value="ngram" />
                    </el-select>
                  </el-form-item>
                  <el-form-item>
                    <el-button type="primary" @click="runOsExamCheck" :loading="osExamChecking" :disabled="!osExamFilter.examId">
                      <el-icon><Search /></el-icon>开始检测
                    </el-button>
                  </el-form-item>
                </el-form>
              </div>

              <el-card class="result-card" shadow="never" v-if="osExamResults.length > 0">
                <template #header>
                  <div class="card-header">
                    <span>开源对比结果</span>
                    <el-tag type="danger" effect="dark">{{ osExamResults.length }} 条记录</el-tag>
                  </div>
                </template>
                <el-table :data="osExamResults" stripe style="width: 100%">
                  <el-table-column prop="questionTitle" label="题目" min-width="150">
                    <template #default="scope">
                      <el-text truncated>{{ scope.row.questionTitle || `题目 ${scope.row.questionId}` }}</el-text>
                    </template>
                  </el-table-column>
                  <el-table-column prop="maxSimilarity" label="最高相似度" width="150" sortable>
                    <template #default="scope">
                      <el-progress
                        :percentage="Math.round((scope.row.maxSimilarity || scope.row.similarityScore || 0) * 100)"
                        :color="getProgressColor(scope.row.maxSimilarity || scope.row.similarityScore || 0)"
                        :stroke-width="18"
                        :text-inside="true"
                      />
                    </template>
                  </el-table-column>
                  <el-table-column prop="matchedSource" label="匹配来源" min-width="180">
                    <template #default="scope">
                      <el-text truncated>{{ scope.row.matchedSource || scope.row.sourceName || '-' }}</el-text>
                    </template>
                  </el-table-column>
                  <el-table-column prop="similarityDetail" label="相似度详情" min-width="200">
                    <template #default="scope">
                      <el-text truncated>{{ scope.row.similarityDetail || scope.row.detail || '-' }}</el-text>
                    </template>
                  </el-table-column>
                  <el-table-column prop="algorithm" label="算法" width="100">
                    <template #default="scope">
                      <el-tag size="small">{{ scope.row.algorithm }}</el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column prop="createdAt" label="检测时间" width="160" />
                </el-table>
              </el-card>

              <el-empty v-else-if="!osExamChecking" description="请选择考试并点击开始检测" :image-size="200" />
            </el-tab-pane>

            <!-- 作业开源对比 -->
            <el-tab-pane label="作业开源对比" name="homework-os">
              <div class="filter-section">
                <el-form :inline="true" :model="osHwFilter">
                  <el-form-item label="选择作业">
                    <el-select v-model="osHwFilter.homeworkId" placeholder="请选择作业" style="width: 280px;" @change="onOsHomeworkChange">
                      <el-option v-for="hw in homeworks" :key="hw.id" :label="hw.title" :value="hw.id" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="选择题目">
                    <el-select v-model="osHwFilter.questionId" placeholder="全部题目" style="width: 200px;" clearable>
                      <el-option v-for="q in osHwQuestions" :key="q.questionId" :label="`题目 ${q.questionId}`" :value="q.questionId" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="相似度阈值">
                    <el-slider v-model="osHwFilter.threshold" :min="0" :max="100" :format-tooltip="val => val + '%'" style="width: 150px;" />
                  </el-form-item>
                  <el-form-item label="算法">
                    <el-select v-model="osHwFilter.algorithm" style="width: 120px;">
                      <el-option label="Jaccard" value="jaccard" />
                      <el-option label="Levenshtein" value="levenshtein" />
                      <el-option label="N-gram" value="ngram" />
                    </el-select>
                  </el-form-item>
                  <el-form-item>
                    <el-button type="primary" @click="runOsHomeworkCheck" :loading="osHwChecking" :disabled="!osHwFilter.homeworkId">
                      <el-icon><Search /></el-icon>开始检测
                    </el-button>
                  </el-form-item>
                </el-form>
              </div>

              <el-card class="result-card" shadow="never" v-if="osHwResults.length > 0">
                <template #header>
                  <div class="card-header">
                    <span>开源对比结果</span>
                    <el-tag type="danger" effect="dark">{{ osHwResults.length }} 条记录</el-tag>
                  </div>
                </template>
                <el-table :data="osHwResults" stripe style="width: 100%">
                  <el-table-column prop="questionTitle" label="题目" min-width="150">
                    <template #default="scope">
                      <el-text truncated>{{ scope.row.questionTitle || `题目 ${scope.row.questionId}` }}</el-text>
                    </template>
                  </el-table-column>
                  <el-table-column prop="maxSimilarity" label="最高相似度" width="150" sortable>
                    <template #default="scope">
                      <el-progress
                        :percentage="Math.round((scope.row.maxSimilarity || scope.row.similarityScore || 0) * 100)"
                        :color="getProgressColor(scope.row.maxSimilarity || scope.row.similarityScore || 0)"
                        :stroke-width="18"
                        :text-inside="true"
                      />
                    </template>
                  </el-table-column>
                  <el-table-column prop="matchedSource" label="匹配来源" min-width="180">
                    <template #default="scope">
                      <el-text truncated>{{ scope.row.matchedSource || scope.row.sourceName || '-' }}</el-text>
                    </template>
                  </el-table-column>
                  <el-table-column prop="similarityDetail" label="相似度详情" min-width="200">
                    <template #default="scope">
                      <el-text truncated>{{ scope.row.similarityDetail || scope.row.detail || '-' }}</el-text>
                    </template>
                  </el-table-column>
                  <el-table-column prop="algorithm" label="算法" width="100">
                    <template #default="scope">
                      <el-tag size="small">{{ scope.row.algorithm }}</el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column prop="createdAt" label="检测时间" width="160" />
                </el-table>
              </el-card>

              <el-empty v-else-if="!osHwChecking" description="请选择作业并点击开始检测" :image-size="200" />
            </el-tab-pane>
          </el-tabs>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 代码对比详情弹窗 -->
    <el-dialog v-model="detailDialogVisible" title="代码对比详情" width="90%" top="5vh">
      <div class="code-compare" v-if="selectedResult">
        <div class="compare-header">
          <el-tag type="danger" size="large">相似度: {{ (selectedResult.similarityScore * 100).toFixed(1) }}%</el-tag>
          <span class="compare-info">
            {{ selectedResult.student1Name }} vs {{ selectedResult.student2Name }}
          </span>
        </div>
        <div class="code-panels">
          <div class="code-panel">
            <div class="panel-header">
              <span>{{ selectedResult.student1Name }}</span>
              <el-tag size="small" type="info">ID: {{ selectedResult.student1Id }}</el-tag>
            </div>
            <div class="code-content">
              <pre>{{ code1 }}</pre>
            </div>
          </div>
          <div class="code-panel">
            <div class="panel-header">
              <span>{{ selectedResult.student2Name }}</span>
              <el-tag size="small" type="info">ID: {{ selectedResult.student2Id }}</el-tag>
            </div>
            <div class="code-content">
              <pre>{{ code2 }}</pre>
            </div>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { similarityAPI, examAPI, homeworkAPI } from '../api'

// ==================== 公共状态 ====================
const activeTab = ref('exam')
const osSubTab = ref('exam-os')
const detailDialogVisible = ref(false)
const selectedResult = ref(null)
const code1 = ref('')
const code2 = ref('')

// ==================== 考试列表（考试相似度 & 考试开源对比共用） ====================
const exams = ref([])

const loadExams = async () => {
  try {
    const response = await examAPI.list()
    if (response && response.success !== false) {
      exams.value = Array.isArray(response) ? response : (response.data || [])
    }
  } catch (error) {
    ElMessage.error('获取考试列表失败')
  }
}

// ==================== 作业列表（作业相似度 & 作业开源对比共用） ====================
const homeworks = ref([])

const loadHomeworks = async () => {
  try {
    const response = await homeworkAPI.list()
    if (response && response.success !== false) {
      homeworks.value = Array.isArray(response) ? response : (response.data || [])
    }
  } catch (error) {
    ElMessage.error('获取作业列表失败')
  }
}

// ==================== 考试相似度 ====================
const examQuestions = ref([])
const examResults = ref([])
const examChecking = ref(false)

const examFilter = reactive({
  examId: null,
  questionId: null,
  threshold: 70,
  algorithm: 'jaccard'
})

const onExamChange = async (examId) => {
  examFilter.questionId = null
  examQuestions.value = []
  if (!examId) return

  try {
    const exam = exams.value.find(e => e.id === examId)
    if (exam && exam.questions) {
      examQuestions.value = exam.questions
    }
  } catch (error) {
    // 静默处理考试题目加载失败
  }
}

const runExamCheck = async () => {
  if (!examFilter.examId) {
    ElMessage.warning('请选择考试')
    return
  }

  examChecking.value = true
  examResults.value = []

  try {
    const response = await similarityAPI.checkSimilarity({
      examId: examFilter.examId,
      questionId: examFilter.questionId,
      threshold: examFilter.threshold / 100,
      algorithm: examFilter.algorithm
    })

    if (response && response.success !== false) {
      examResults.value = Array.isArray(response) ? response : (response.data || [])
      if (examResults.value.length === 0) {
        ElMessage.success('未发现相似度超过阈值的代码')
      } else {
        ElMessage.warning(`发现 ${examResults.value.length} 对相似代码`)
      }
    }
  } catch (error) {
    ElMessage.error('相似度检测失败')
  } finally {
    examChecking.value = false
  }
}

// ==================== 作业相似度 ====================
const hwQuestions = ref([])
const hwResults = ref([])
const hwChecking = ref(false)

const hwFilter = reactive({
  homeworkId: null,
  questionId: null,
  threshold: 70,
  algorithm: 'jaccard'
})

const onHomeworkChange = async (homeworkId) => {
  hwFilter.questionId = null
  hwQuestions.value = []
  if (!homeworkId) return

  try {
    const response = await homeworkAPI.getQuestions(homeworkId)
    if (response && response.success !== false) {
      hwQuestions.value = Array.isArray(response) ? response : (response.data || [])
    }
  } catch (error) {
    ElMessage.error('获取作业题目失败')
  }
}

const runHomeworkCheck = async () => {
  if (!hwFilter.homeworkId) {
    ElMessage.warning('请选择作业')
    return
  }

  hwChecking.value = true
  hwResults.value = []

  try {
    const response = await similarityAPI.checkHomeworkSimilarity({
      homeworkId: hwFilter.homeworkId,
      questionId: hwFilter.questionId,
      threshold: hwFilter.threshold / 100,
      algorithm: hwFilter.algorithm
    })

    if (response && response.success !== false) {
      hwResults.value = Array.isArray(response) ? response : (response.data || [])
      if (hwResults.value.length === 0) {
        ElMessage.success('未发现相似度超过阈值的代码')
      } else {
        ElMessage.warning(`发现 ${hwResults.value.length} 对相似代码`)
      }
    }
  } catch (error) {
    ElMessage.error('相似度检测失败')
  } finally {
    hwChecking.value = false
  }
}

// ==================== 开源对比 - 考试 ====================
const osExamQuestions = ref([])
const osExamResults = ref([])
const osExamChecking = ref(false)

const osExamFilter = reactive({
  examId: null,
  questionId: null,
  threshold: 70,
  algorithm: 'jaccard'
})

const onOsExamChange = async (examId) => {
  osExamFilter.questionId = null
  osExamQuestions.value = []
  if (!examId) return

  try {
    const exam = exams.value.find(e => e.id === examId)
    if (exam && exam.questions) {
      osExamQuestions.value = exam.questions
    }
  } catch (error) {
    // 静默处理考试题目加载失败
  }
}

const runOsExamCheck = async () => {
  if (!osExamFilter.examId) {
    ElMessage.warning('请选择考试')
    return
  }

  osExamChecking.value = true
  osExamResults.value = []

  try {
    const response = await similarityAPI.checkOpenSourceSimilarity({
      examId: osExamFilter.examId,
      questionId: osExamFilter.questionId,
      threshold: osExamFilter.threshold / 100,
      algorithm: osExamFilter.algorithm
    })

    if (response && response.success !== false) {
      osExamResults.value = Array.isArray(response) ? response : (response.data || [])
      if (osExamResults.value.length === 0) {
        ElMessage.success('未发现与开源代码相似度超过阈值的提交')
      } else {
        ElMessage.warning(`发现 ${osExamResults.value.length} 条开源相似记录`)
      }
    }
  } catch (error) {
    ElMessage.error('开源对比检测失败')
  } finally {
    osExamChecking.value = false
  }
}

// ==================== 开源对比 - 作业 ====================
const osHwQuestions = ref([])
const osHwResults = ref([])
const osHwChecking = ref(false)

const osHwFilter = reactive({
  homeworkId: null,
  questionId: null,
  threshold: 70,
  algorithm: 'jaccard'
})

const onOsHomeworkChange = async (homeworkId) => {
  osHwFilter.questionId = null
  osHwQuestions.value = []
  if (!homeworkId) return

  try {
    const response = await homeworkAPI.getQuestions(homeworkId)
    if (response && response.success !== false) {
      osHwQuestions.value = Array.isArray(response) ? response : (response.data || [])
    }
  } catch (error) {
    ElMessage.error('获取作业题目失败')
  }
}

const runOsHomeworkCheck = async () => {
  if (!osHwFilter.homeworkId) {
    ElMessage.warning('请选择作业')
    return
  }

  osHwChecking.value = true
  osHwResults.value = []

  try {
    const response = await similarityAPI.checkHomeworkOpenSourceSimilarity({
      homeworkId: osHwFilter.homeworkId,
      questionId: osHwFilter.questionId,
      threshold: osHwFilter.threshold / 100,
      algorithm: osHwFilter.algorithm
    })

    if (response && response.success !== false) {
      osHwResults.value = Array.isArray(response) ? response : (response.data || [])
      if (osHwResults.value.length === 0) {
        ElMessage.success('未发现与开源代码相似度超过阈值的提交')
      } else {
        ElMessage.warning(`发现 ${osHwResults.value.length} 条开源相似记录`)
      }
    }
  } catch (error) {
    ElMessage.error('开源对比检测失败')
  } finally {
    osHwChecking.value = false
  }
}

// ==================== 公共方法 ====================
const getProgressColor = (score) => {
  if (score >= 0.9) return 'var(--color-danger)'
  if (score >= 0.8) return 'var(--color-warning)'
  if (score >= 0.7) return 'var(--color-primary)'
  return 'var(--color-success)'
}

const viewDetail = async (result, type) => {
  selectedResult.value = result
  code1.value = '加载中...'
  code2.value = '加载中...'
  detailDialogVisible.value = true

  try {
    if (type === 'exam') {
      const response = await examAPI.get(result.examId)
      if (response && response.questions) {
        code1.value = `// 学生 ${result.student1Name} 的代码\n// 提交ID: ${result.student1Id}\n// 请从提交记录中查看完整代码`
        code2.value = `// 学生 ${result.student2Name} 的代码\n// 提交ID: ${result.student2Id}\n// 请从提交记录中查看完整代码`
      }
    } else {
      code1.value = `// 学生 ${result.student1Name} 的代码\n// 提交ID: ${result.student1Id}\n// 请从提交记录中查看完整代码`
      code2.value = `// 学生 ${result.student2Name} 的代码\n// 提交ID: ${result.student2Id}\n// 请从提交记录中查看完整代码`
    }
  } catch (error) {
    code1.value = '无法加载代码'
    code2.value = '无法加载代码'
  }
}

onMounted(async () => {
  await loadExams()
  await loadHomeworks()
})
</script>

<style scoped>
.similarity-view {
  padding: var(--spacing-5);
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

.header-card {
  margin-bottom: var(--spacing-5);
}

.card-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.card-header .title {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
}

.card-header .subtitle {
  color: var(--color-text-placeholder);
  font-size: var(--font-size-base);
}

.filter-section {
  padding: var(--spacing-2) 0;
}

.result-card {
  margin-top: var(--spacing-5);
}

.code-compare {
  padding: var(--spacing-2);
}

.compare-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
  margin-bottom: var(--spacing-4);
}

.compare-info {
  font-size: var(--font-size-md);
  color: var(--color-text-regular);
}

.code-panels {
  display: flex;
  gap: var(--spacing-4);
  height: 500px;
}

.code-panel {
  flex: 1;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  overflow: hidden;
  display: flex;
  flex-direction: column;
  transition: box-shadow var(--transition-base);
}

.code-panel:hover {
  box-shadow: var(--shadow-md);
}

.panel-header {
  padding: var(--spacing-3) var(--spacing-4);
  background: var(--color-fill);
  border-bottom: 1px solid var(--color-border-lighter);
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.code-content {
  flex: 1;
  overflow: auto;
  background: var(--color-bg-secondary);
}

.code-content pre {
  margin: 0;
  padding: var(--spacing-3);
  font-family: var(--font-mono);
  font-size: var(--font-size-sm);
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
