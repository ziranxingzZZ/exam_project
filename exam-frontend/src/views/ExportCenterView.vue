<template>
  <div class="export-center-page">
    <el-card>
      <template #header>
        <h2>数据导出中心</h2>
      </template>

      <!-- 成绩导出 -->
      <h3>成绩数据导出</h3>
      <el-form :inline="true" class="export-form">
        <el-form-item label="考试">
          <el-select v-model="scoreForm.examId" placeholder="选择考试" filterable style="width: 250px">
            <el-option v-for="e in exams" :key="e.id" :label="e.title" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="success" :loading="loadingExamExcel" @click="handleExportExamScores('excel')">Excel</el-button>
          <el-button type="danger" :loading="loadingExamPdf" @click="handleExportExamScores('pdf')">PDF</el-button>
          <el-button type="primary" :loading="loadingExamWord" @click="handleExportExamScores('word')">Word</el-button>
        </el-form-item>
      </el-form>

      <el-form :inline="true" class="export-form">
        <el-form-item label="作业">
          <el-select v-model="scoreForm.homeworkId" placeholder="选择作业" filterable style="width: 250px">
            <el-option v-for="h in homeworks" :key="h.id" :label="h.title" :value="h.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="success" :loading="loadingHomeworkExcel" @click="handleExportHomeworkScores('excel')">Excel</el-button>
          <el-button type="danger" :loading="loadingHomeworkPdf" @click="handleExportHomeworkScores('pdf')">PDF</el-button>
          <el-button type="primary" :loading="loadingHomeworkWord" @click="handleExportHomeworkScores('word')">Word</el-button>
        </el-form-item>
      </el-form>

      <el-divider />

      <!-- 考试分析报告导出 -->
      <h3>考试分析报告</h3>
      <el-form :inline="true" class="export-form">
        <el-form-item label="考试">
          <el-select v-model="examAnalyticsForm.examId" placeholder="选择考试" filterable style="width: 250px">
            <el-option v-for="e in exams" :key="e.id" :label="e.title" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="danger" :loading="loadingExamAnalyticsPdf" @click="handleExportExamAnalytics('pdf')">PDF</el-button>
          <el-button type="primary" :loading="loadingExamAnalyticsWord" @click="handleExportExamAnalytics('word')">Word</el-button>
        </el-form-item>
      </el-form>

      <el-divider />

      <!-- 班级分析报告导出 -->
      <h3>班级分析报告</h3>
      <el-form :inline="true" class="export-form">
        <el-form-item label="班级">
          <el-select v-model="classAnalyticsForm.classId" placeholder="选择班级" filterable style="width: 200px">
            <el-option v-for="c in classes" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="danger" :loading="loadingClassAnalyticsPdf" @click="handleExportClassAnalytics('pdf')">PDF</el-button>
          <el-button type="primary" :loading="loadingClassAnalyticsWord" @click="handleExportClassAnalytics('word')">Word</el-button>
        </el-form-item>
      </el-form>

      <el-divider />

      <!-- 学生个人学情报告 -->
      <h3>个人学情报告导出</h3>
      <el-form :inline="true" class="export-form">
        <el-form-item label="格式">
          <el-select v-model="studentReportForm.format" style="width: 120px">
            <el-option label="PDF" value="pdf" />
            <el-option label="Word" value="word" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loadingStudentReport" @click="handleExportStudentAnalysis">导出</el-button>
        </el-form-item>
      </el-form>

      <el-divider />

      <!-- 题库数据导出 -->
      <h3>题库数据导出</h3>
      <el-form :inline="true" class="export-form">
        <el-form-item label="课程">
          <el-select v-model="questionForm.courseId" placeholder="选择课程" filterable style="width: 250px">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loadingQuestions" @click="handleExportQuestions">导出Excel</el-button>
        </el-form-item>
      </el-form>

      <el-divider />

      <!-- 考试记录导出 -->
      <h3>考试记录导出</h3>
      <el-form :inline="true" class="export-form">
        <el-form-item label="考试">
          <el-select v-model="recordForm.examId" placeholder="选择考试" filterable style="width: 250px">
            <el-option v-for="e in exams" :key="e.id" :label="e.title" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loadingRecords" @click="handleExportExamRecords">导出Excel</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { examAPI, homeworkAPI, exportAPI, courseAPI, classAPI } from '../api'
import { ElMessage } from 'element-plus'

// 数据列表
const exams = ref([])
const homeworks = ref([])
const classes = ref([])
const courses = ref([])

// 加载状态 - 考试成绩
const loadingExamExcel = ref(false)
const loadingExamPdf = ref(false)
const loadingExamWord = ref(false)
// 加载状态 - 作业成绩
const loadingHomeworkExcel = ref(false)
const loadingHomeworkPdf = ref(false)
const loadingHomeworkWord = ref(false)
// 加载状态 - 考试分析报告
const loadingExamAnalyticsPdf = ref(false)
const loadingExamAnalyticsWord = ref(false)
// 加载状态 - 班级分析报告
const loadingClassAnalyticsPdf = ref(false)
const loadingClassAnalyticsWord = ref(false)
// 加载状态 - 其他
const loadingStudentReport = ref(false)
const loadingQuestions = ref(false)
const loadingRecords = ref(false)

// 表单
const scoreForm = reactive({ examId: null, homeworkId: null })
const examAnalyticsForm = reactive({ examId: null })
const classAnalyticsForm = reactive({ classId: null })
const studentReportForm = reactive({ format: 'pdf' })
const questionForm = reactive({ courseId: null })
const recordForm = reactive({ examId: null })

// 下载辅助函数
const downloadBlob = (blob, filename) => {
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  window.URL.revokeObjectURL(url)
}

// 导出考试成绩
const handleExportExamScores = async (format) => {
  if (!scoreForm.examId) {
    ElMessage.warning('请选择考试')
    return
  }
  const loadingMap = { excel: loadingExamExcel, pdf: loadingExamPdf, word: loadingExamWord }
  const loading = loadingMap[format]
  loading.value = true
  try {
    let blob
    let ext
    if (format === 'excel') {
      blob = await exportAPI.exportExamResults(scoreForm.examId)
      ext = 'xlsx'
    } else if (format === 'pdf') {
      blob = await exportAPI.exportExamResultsPdf(scoreForm.examId)
      ext = 'pdf'
    } else {
      blob = await exportAPI.exportExamResultsWord(scoreForm.examId)
      ext = 'docx'
    }
    downloadBlob(blob, `exam_scores_${scoreForm.examId}.${ext}`)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败：' + (e.message))
  } finally {
    loading.value = false
  }
}

// 导出作业成绩
const handleExportHomeworkScores = async (format) => {
  if (!scoreForm.homeworkId) {
    ElMessage.warning('请选择作业')
    return
  }
  const loadingMap = { excel: loadingHomeworkExcel, pdf: loadingHomeworkPdf, word: loadingHomeworkWord }
  const loading = loadingMap[format]
  loading.value = true
  try {
    let blob
    let ext
    if (format === 'excel') {
      blob = await exportAPI.exportHomeworkResults(scoreForm.homeworkId)
      ext = 'xlsx'
    } else if (format === 'pdf') {
      blob = await exportAPI.exportHomeworkResultsPdf(scoreForm.homeworkId)
      ext = 'pdf'
    } else {
      blob = await exportAPI.exportHomeworkResultsWord(scoreForm.homeworkId)
      ext = 'docx'
    }
    downloadBlob(blob, `homework_scores_${scoreForm.homeworkId}.${ext}`)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败：' + (e.message))
  } finally {
    loading.value = false
  }
}

// 导出考试分析报告
const handleExportExamAnalytics = async (format) => {
  if (!examAnalyticsForm.examId) {
    ElMessage.warning('请选择考试')
    return
  }
  const loading = format === 'pdf' ? loadingExamAnalyticsPdf : loadingExamAnalyticsWord
  loading.value = true
  try {
    const blob = format === 'pdf'
      ? await exportAPI.exportExamAnalyticsPdf(examAnalyticsForm.examId)
      : await exportAPI.exportExamAnalyticsWord(examAnalyticsForm.examId)
    const ext = format === 'pdf' ? 'pdf' : 'docx'
    downloadBlob(blob, `exam_analytics_${examAnalyticsForm.examId}.${ext}`)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败：' + (e.message))
  } finally {
    loading.value = false
  }
}

// 导出班级分析报告
const handleExportClassAnalytics = async (format) => {
  if (!classAnalyticsForm.classId) {
    ElMessage.warning('请选择班级')
    return
  }
  const loading = format === 'pdf' ? loadingClassAnalyticsPdf : loadingClassAnalyticsWord
  loading.value = true
  try {
    const blob = format === 'pdf'
      ? await exportAPI.exportClassAnalyticsPdf(classAnalyticsForm.classId)
      : await exportAPI.exportClassAnalyticsWord(classAnalyticsForm.classId)
    const ext = format === 'pdf' ? 'pdf' : 'docx'
    downloadBlob(blob, `class_analytics_${classAnalyticsForm.classId}.${ext}`)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败：' + (e.message))
  } finally {
    loading.value = false
  }
}

// 导出学生个人报告
const handleExportStudentAnalysis = async () => {
  loadingStudentReport.value = true
  try {
    const blob = await exportAPI.exportExamResults(studentReportForm.examId)
    const ext = studentReportForm.format === 'pdf' ? 'pdf' : 'docx'
    downloadBlob(blob, `student_analysis.${ext}`)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败：' + (e.message))
  } finally {
    loadingStudentReport.value = false
  }
}

// 导出题库
const handleExportQuestions = async () => {
  loadingQuestions.value = true
  try {
    const params = {}
    if (questionForm.courseId) {
      params.courseId = questionForm.courseId
    }
    const blob = await exportAPI.exportQuestions(params)
    downloadBlob(blob, 'questions.xlsx')
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败：' + (e.message))
  } finally {
    loadingQuestions.value = false
  }
}

// 导出考试记录
const handleExportExamRecords = async () => {
  if (!recordForm.examId) {
    ElMessage.warning('请选择考试')
    return
  }
  loadingRecords.value = true
  try {
    const blob = await exportAPI.exportExamRecords(recordForm.examId)
    downloadBlob(blob, `exam_records_${recordForm.examId}.xlsx`)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败：' + (e.message))
  } finally {
    loadingRecords.value = false
  }
}

onMounted(async () => {
  try {
    const [examsRes, hwRes, classesRes, coursesRes] = await Promise.all([
      examAPI.list(),
      homeworkAPI.list(),
      classAPI.list(),
      courseAPI.list()
    ])
    exams.value = examsRes.data || []
    homeworks.value = hwRes.data || []
    classes.value = classesRes.data || []
    courses.value = coursesRes.data || []
  } catch (e) {
    // 静默处理数据加载失败
  }
})
</script>

<style scoped>
.export-center-page {
  padding: var(--spacing-5);
  max-width: 900px;
  min-height: 100vh;
  background: var(--gradient-page-bg);
}
h3 {
  margin: var(--spacing-5) 0 var(--spacing-2);
  color: var(--color-text-primary);
}
.export-form {
  margin-bottom: var(--spacing-4);
}
.export-form .el-button:hover {
  transform: translateY(-1px);
  transition: transform var(--transition-fast);
}
</style>
