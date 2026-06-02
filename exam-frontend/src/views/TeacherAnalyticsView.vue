<template>
  <div class="teacher-analytics-view">
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" color="var(--color-primary)"><TrendCharts /></el-icon>
          <div class="title-text">
            <h1>学情分析</h1>
            <p>班级成绩统计、知识点掌握情况、高频错题分析</p>
          </div>
        </div>
        <el-dropdown split-button type="primary" @click="exportCurrentAnalysis" :disabled="!canExport">
          <el-icon><Download /></el-icon>导出Excel
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item @click="exportCurrentAnalysisPdf" :disabled="!canExportPdf">
                <el-icon><Download /></el-icon>导出PDF
              </el-dropdown-item>
              <el-dropdown-item @click="exportCurrentAnalysisWord" :disabled="!canExportWord">
                <el-icon><Download /></el-icon>导出Word
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>

    <div class="page-content">
      <!-- 筛选栏 -->
      <el-card class="filter-card" shadow="never">
        <div class="filter-bar">
          <div class="filter-item">
            <span class="filter-label">班级：</span>
            <el-select v-model="selectedClassId" placeholder="全部班级" clearable style="width: 180px;" @change="onClassChange">
              <el-option v-for="c in classes" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
          </div>
          <div class="filter-item">
            <span class="filter-label">课程：</span>
            <el-select v-model="selectedCourseId" placeholder="全部课程" clearable style="width: 180px;" @change="onCourseChange">
              <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
          </div>
          <div class="filter-item">
            <span class="filter-label">时间范围：</span>
            <el-date-picker
              v-model="timeRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              value-format="YYYY-MM-DD"
              style="width: 280px;"
              @change="onTimeRangeChange"
            />
          </div>
          <el-button type="primary" @click="applyFilters" :loading="filterLoading">
            <el-icon><View /></el-icon>应用筛选
          </el-button>
          <el-button @click="resetFilters">重置</el-button>
        </div>
      </el-card>

      <el-row :gutter="20" class="overview-cards">
        <el-col :xs="24" :sm="12" :md="6">
          <el-card class="overview-card" shadow="hover">
            <div class="card-content">
              <div class="card-icon exam-icon">
                <el-icon :size="32"><Document /></el-icon>
              </div>
              <div class="card-info">
                <div class="card-value">{{ overview.totalExams || 0 }}</div>
                <div class="card-label">考试总数</div>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="6">
          <el-card class="overview-card" shadow="hover">
            <div class="card-content">
              <div class="card-icon homework-icon">
                <el-icon :size="32"><Notebook /></el-icon>
              </div>
              <div class="card-info">
                <div class="card-value">{{ overview.totalHomeworks || 0 }}</div>
                <div class="card-label">作业总数</div>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="6">
          <el-card class="overview-card" shadow="hover">
            <div class="card-content">
              <div class="card-icon published-icon">
                <el-icon :size="32"><CircleCheck /></el-icon>
              </div>
              <div class="card-info">
                <div class="card-value">{{ overview.publishedExams || 0 }}</div>
                <div class="card-label">已发布考试</div>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="6">
          <el-card class="overview-card" shadow="hover">
            <div class="card-content">
              <div class="card-icon submission-icon">
                <el-icon :size="32"><User /></el-icon>
              </div>
              <div class="card-info">
                <div class="card-value">{{ overview.totalSubmissions || 0 }}</div>
                <div class="card-label">总提交数</div>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>

      <el-tabs v-model="activeTab" type="border-card" class="analytics-tabs">
        <el-tab-pane label="考试成绩分析" name="exam">
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-select v-model="selectedExamId" placeholder="选择考试" style="width: 280px;" clearable>
                  <el-option v-for="e in exams" :key="e.id" :label="e.name" :value="e.id" />
                </el-select>
                <el-button type="primary" @click="loadExamStatistics" :loading="examLoading" :disabled="!selectedExamId">
                  <el-icon><View /></el-icon>分析
                </el-button>
              </div>
            </div>

            <template v-if="examStats">
              <el-row :gutter="20">
                <el-col :xs="24" :sm="12" :md="6">
                  <el-card class="stat-card" shadow="never">
                    <div class="stat-value">{{ examStats.average || 0 }}</div>
                    <div class="stat-label">平均分</div>
                  </el-card>
                </el-col>
                <el-col :xs="24" :sm="12" :md="6">
                  <el-card class="stat-card" shadow="never">
                    <div class="stat-value text-success">{{ examStats.max || 0 }}</div>
                    <div class="stat-label">最高分</div>
                  </el-card>
                </el-col>
                <el-col :xs="24" :sm="12" :md="6">
                  <el-card class="stat-card" shadow="never">
                    <div class="stat-value text-danger">{{ examStats.min || 0 }}</div>
                    <div class="stat-label">最低分</div>
                  </el-card>
                </el-col>
                <el-col :xs="24" :sm="12" :md="6">
                  <el-card class="stat-card" shadow="never">
                    <div class="stat-value text-warning">{{ examStats.passRate || 0 }}%</div>
                    <div class="stat-label">及格率</div>
                  </el-card>
                </el-col>
              </el-row>

              <el-row :gutter="20" style="margin-top: 20px;">
                <el-col :xs="24" :md="12">
                  <el-card shadow="never">
                    <template #header>
                      <span>分数段分布</span>
                    </template>
                    <v-chart class="chart" :option="examDistributionOption" autoresize />
                  </el-card>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-card shadow="never">
                    <template #header>
                      <span>成绩排名 Top 10</span>
                    </template>
                    <v-chart class="chart" :option="examRankingOption" autoresize />
                  </el-card>
                </el-col>
              </el-row>

              <el-row :gutter="20" style="margin-top: 20px;">
                <el-col :xs="24" :md="12">
                  <el-card shadow="never">
                    <template #header>
                      <span>题目正确率（低正确率优先）</span>
                    </template>
                    <el-table :data="questionCorrectRate" size="small" max-height="350">
                      <el-table-column prop="questionId" label="题目ID" width="80" />
                      <el-table-column prop="title" label="标题" show-overflow-tooltip />
                      <el-table-column prop="type" label="类型" width="80">
                        <template #default="scope">
                          <el-tag size="small" effect="light">{{ scope.row.type }}</el-tag>
                        </template>
                      </el-table-column>
                      <el-table-column prop="rate" label="正确率" width="100">
                        <template #default="scope">
                          <el-progress 
                            :percentage="scope.row.rate" 
                            :color="getProgressColor(scope.row.rate)"
                            :stroke-width="12"
                          />
                        </template>
                      </el-table-column>
                    </el-table>
                  </el-card>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-card shadow="never">
                    <template #header>
                      <span>知识点掌握情况（薄弱优先）</span>
                    </template>
                    <v-chart class="chart" :option="knowledgeMasteryOption" autoresize />
                  </el-card>
                </el-col>
              </el-row>
            </template>

            <el-empty v-else description="请选择考试并点击分析按钮" :image-size="200" />
          </div>
        </el-tab-pane>

        <el-tab-pane label="作业成绩分析" name="homework">
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-select v-model="selectedHomeworkId" placeholder="选择作业" style="width: 280px;" clearable>
                  <el-option v-for="h in homeworks" :key="h.id" :label="h.name" :value="h.id" />
                </el-select>
                <el-button type="primary" @click="loadHomeworkStatistics" :loading="homeworkLoading" :disabled="!selectedHomeworkId">
                  <el-icon><View /></el-icon>分析
                </el-button>
              </div>
            </div>

            <template v-if="homeworkStats">
              <el-row :gutter="20">
                <el-col :xs="24" :sm="12" :md="6">
                  <el-card class="stat-card" shadow="never">
                    <div class="stat-value">{{ homeworkStats.average || 0 }}</div>
                    <div class="stat-label">平均分</div>
                  </el-card>
                </el-col>
                <el-col :xs="24" :sm="12" :md="6">
                  <el-card class="stat-card" shadow="never">
                    <div class="stat-value text-success">{{ homeworkStats.max || 0 }}</div>
                    <div class="stat-label">最高分</div>
                  </el-card>
                </el-col>
                <el-col :xs="24" :sm="12" :md="6">
                  <el-card class="stat-card" shadow="never">
                    <div class="stat-value text-danger">{{ homeworkStats.min || 0 }}</div>
                    <div class="stat-label">最低分</div>
                  </el-card>
                </el-col>
                <el-col :xs="24" :sm="12" :md="6">
                  <el-card class="stat-card" shadow="never">
                    <div class="stat-value text-warning">{{ homeworkStats.passRate || 0 }}%</div>
                    <div class="stat-label">及格率</div>
                  </el-card>
                </el-col>
              </el-row>

              <el-row :gutter="20" style="margin-top: 20px;">
                <el-col :xs="24" :md="12">
                  <el-card shadow="never">
                    <template #header>
                      <span>分数段分布</span>
                    </template>
                    <v-chart class="chart" :option="homeworkDistributionOption" autoresize />
                  </el-card>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-card shadow="never">
                    <template #header>
                      <span>成绩排名 Top 10</span>
                    </template>
                    <v-chart class="chart" :option="homeworkRankingOption" autoresize />
                  </el-card>
                </el-col>
              </el-row>
            </template>

            <el-empty v-else description="请选择作业并点击分析按钮" :image-size="200" />
          </div>
        </el-tab-pane>

        <el-tab-pane label="高频错题" name="wrong">
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-input-number v-model="wrongQuestionLimit" :min="10" :max="100" :step="10" />
                <el-button type="primary" @click="loadWrongQuestions" :loading="wrongLoading">
                  <el-icon><Refresh /></el-icon>加载
                </el-button>
              </div>
            </div>

            <el-row :gutter="20">
              <el-col :xs="24" :md="12">
                <el-card shadow="never">
                  <template #header>
                    <span>错题分布（按错误次数）</span>
                  </template>
                  <v-chart class="chart" :option="wrongQuestionsChartOption" autoresize />
                </el-card>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-card shadow="never">
                  <template #header>
                    <span>错题难度分布</span>
                  </template>
                  <v-chart class="chart" :option="wrongDifficultyOption" autoresize />
                </el-card>
              </el-col>
            </el-row>

            <el-card shadow="never" style="margin-top: 20px;">
              <template #header>
                <span>高频错题列表</span>
              </template>
              <el-table :data="wrongQuestions" stripe>
                <el-table-column prop="questionId" label="题目ID" width="100" />
                <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
                <el-table-column prop="type" label="类型" width="100">
                  <template #default="scope">
                    <el-tag size="small" effect="light">{{ scope.row.type }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="difficulty" label="难度" width="80">
                  <template #default="scope">
                    <el-tag :type="getDifficultyType(scope.row.difficulty)" size="small" effect="light">
                      {{ getDifficultyLabel(scope.row.difficulty) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="wrongCount" label="错误次数" width="100">
                  <template #default="scope">
                    <el-tag type="danger" effect="dark">{{ scope.row.wrongCount }}</el-tag>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { TrendCharts, Document, Notebook, CircleCheck, User, View, Refresh, Download } from '@element-plus/icons-vue'
import { teacherAnalyticsAPI, examAPI, homeworkAPI, classAPI, courseAPI, exportAPI } from '../api'
import VChart from 'vue-echarts'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { LineChart, BarChart, PieChart } from 'echarts/charts'
import {
  TitleComponent,
  TooltipComponent,
  LegendComponent,
  GridComponent
} from 'echarts/components'
import * as XLSX from 'xlsx'

use([
  CanvasRenderer,
  LineChart,
  BarChart,
  PieChart,
  TitleComponent,
  TooltipComponent,
  LegendComponent,
  GridComponent
])

const activeTab = ref('exam')
const overview = ref({})
const exams = ref([])
const homeworks = ref([])
const allExams = ref([])
const allHomeworks = ref([])
const classes = ref([])
const courses = ref([])

const selectedClassId = ref(null)
const selectedCourseId = ref(null)
const timeRange = ref(null)
const filterLoading = ref(false)

const selectedExamId = ref(null)
const examLoading = ref(false)
const examStats = ref(null)
const questionCorrectRate = ref([])
const knowledgePointMastery = ref([])

const selectedHomeworkId = ref(null)
const homeworkLoading = ref(false)
const homeworkStats = ref(null)

const wrongLoading = ref(false)
const wrongQuestions = ref([])
const wrongQuestionLimit = ref(20)

const canExport = computed(() => {
  return (activeTab.value === 'exam' && examStats.value) ||
    (activeTab.value === 'homework' && homeworkStats.value) ||
    (activeTab.value === 'wrong' && wrongQuestions.value.length)
})

const canExportPdf = computed(() => {
  return activeTab.value === 'exam' && selectedExamId.value
})

const canExportWord = computed(() => {
  return activeTab.value === 'exam' && selectedExamId.value
})

const examDistributionOption = computed(() => {
  if (!examStats.value?.distribution) {
    return { title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } } }
  }
  const dist = examStats.value.distribution
  const ranges = Object.keys(dist)
  const counts = Object.values(dist)
  const colors = ['var(--color-danger)', 'var(--color-warning)', 'var(--color-text-secondary)', 'var(--color-primary)', 'var(--color-success)']
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: { type: 'category', data: ranges.map(r => r + '分') },
    yAxis: { type: 'value', name: '人数', splitLine: { lineStyle: { type: 'dashed' } } },
    series: [{
      name: '人数',
      type: 'bar',
      data: counts.map((c, i) => ({
        value: c,
        itemStyle: { color: colors[i] || 'var(--color-primary)' }
      })),
      barWidth: '50%',
      label: { show: true, position: 'top' }
    }]
  }
})

const examRankingOption = computed(() => {
  if (!examStats.value?.students?.length) {
    return { title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } } }
  }
  const top10 = examStats.value.students.slice(0, 10).reverse()
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '3%', containLabel: true },
    xAxis: { type: 'value', name: '分数', splitLine: { lineStyle: { type: 'dashed' } } },
    yAxis: {
      type: 'category',
      data: top10.map(s => s.realName || s.username)
    },
    series: [{
      name: '分数',
      type: 'bar',
      data: top10.map(s => ({
        value: s.score,
        itemStyle: { color: 'var(--color-primary)' }
      })),
      label: { show: true, position: 'right' }
    }]
  }
})

const knowledgeMasteryOption = computed(() => {
  if (!knowledgePointMastery.value.length) {
    return { title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } } }
  }
  const top10 = knowledgePointMastery.value.slice(0, 10)
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: { type: 'category', data: top10.map(k => k.name) },
    yAxis: { type: 'value', name: '掌握率(%)', max: 100, splitLine: { lineStyle: { type: 'dashed' } } },
    series: [{
      name: '掌握率',
      type: 'bar',
      data: top10.map(k => ({
        value: k.masteryRate,
        itemStyle: { color: k.masteryRate >= 60 ? 'var(--color-success)' : 'var(--color-danger)' }
      })),
      barWidth: '50%',
      label: { show: true, position: 'top', formatter: '{c}%' }
    }]
  }
})

const homeworkDistributionOption = computed(() => {
  if (!homeworkStats.value?.distribution) {
    return { title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } } }
  }
  const dist = homeworkStats.value.distribution
  const ranges = Object.keys(dist)
  const counts = Object.values(dist)
  const colors = ['var(--color-danger)', 'var(--color-warning)', 'var(--color-text-secondary)', 'var(--color-primary)', 'var(--color-success)']
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: { type: 'category', data: ranges.map(r => r + '分') },
    yAxis: { type: 'value', name: '人数', splitLine: { lineStyle: { type: 'dashed' } } },
    series: [{
      name: '人数',
      type: 'bar',
      data: counts.map((c, i) => ({
        value: c,
        itemStyle: { color: colors[i] || 'var(--color-primary)' }
      })),
      barWidth: '50%',
      label: { show: true, position: 'top' }
    }]
  }
})

const homeworkRankingOption = computed(() => {
  if (!homeworkStats.value?.students?.length) {
    return { title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } } }
  }
  const top10 = homeworkStats.value.students.slice(0, 10).reverse()
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '3%', containLabel: true },
    xAxis: { type: 'value', name: '分数', splitLine: { lineStyle: { type: 'dashed' } } },
    yAxis: {
      type: 'category',
      data: top10.map(s => s.realName || s.username)
    },
    series: [{
      name: '分数',
      type: 'bar',
      data: top10.map(s => ({
        value: s.score,
        itemStyle: { color: 'var(--color-warning)' }
      })),
      label: { show: true, position: 'right' }
    }]
  }
})

const wrongQuestionsChartOption = computed(() => {
  if (!wrongQuestions.value.length) {
    return { title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } } }
  }
  const top10 = wrongQuestions.value.slice(0, 10).reverse()
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '3%', containLabel: true },
    xAxis: { type: 'value', name: '错误次数', splitLine: { lineStyle: { type: 'dashed' } } },
    yAxis: {
      type: 'category',
      data: top10.map(q => q.title?.substring(0, 15) + (q.title?.length > 15 ? '...' : ''))
    },
    series: [{
      name: '错误次数',
      type: 'bar',
      data: top10.map(q => ({
        value: q.wrongCount,
        itemStyle: { color: 'var(--color-danger)' }
      })),
      label: { show: true, position: 'right' }
    }]
  }
})

const wrongDifficultyOption = computed(() => {
  if (!wrongQuestions.value.length) {
    return { title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } } }
  }
  const dist = {}
  const labels = { 'EASY': '简单', 'MEDIUM': '中等', 'HARD': '困难' }
  wrongQuestions.value.forEach(q => {
    const diff = q.difficulty || 'MEDIUM'
    dist[diff] = (dist[diff] || 0) + 1
  })
  return {
    tooltip: { trigger: 'item', formatter: '{b}: {c}题 ({d}%)' },
    legend: { bottom: '5%' },
    series: [{
      name: '错题难度',
      type: 'pie',
      radius: ['40%', '70%'],
      center: ['50%', '45%'],
      avoidLabelOverlap: false,
      data: Object.keys(dist).map(k => ({
        name: labels[k] || k,
        value: dist[k]
      })),
      itemStyle: {
        color: (params) => {
          const colors = { '简单': 'var(--color-success)', '中等': 'var(--color-warning)', '困难': 'var(--color-danger)' }
          return colors[params.name] || 'var(--color-primary)'
        }
      }
    }]
  }
})

const exportCurrentAnalysis = () => {
  if (activeTab.value === 'exam' && examStats.value) {
    exportExamAnalysis()
  } else if (activeTab.value === 'homework' && homeworkStats.value) {
    exportHomeworkAnalysis()
  } else if (activeTab.value === 'wrong' && wrongQuestions.value.length) {
    exportWrongQuestions()
  }
}

const exportExamAnalysis = () => {
  const data = [
    ['考试分析报告'],
    ['平均分', examStats.value.average],
    ['最高分', examStats.value.max],
    ['最低分', examStats.value.min],
    ['及格率', examStats.value.passRate + '%'],
    [],
    ['分数段分布']
  ]
  Object.entries(examStats.value.distribution || {}).forEach(([range, count]) => {
    data.push([range + '分', count + '人'])
  })
  data.push([])
  data.push(['成绩排名'])
  data.push(['排名', '姓名', '用户名', '分数'])
  examStats.value.students?.slice(0, 10).forEach((s, i) => {
    data.push([i + 1, s.realName, s.username, s.score])
  })
  data.push([])
  data.push(['题目正确率'])
  data.push(['题目ID', '标题', '类型', '正确率'])
  questionCorrectRate.value.forEach(q => {
    data.push([q.questionId, q.title, q.type, q.rate + '%'])
  })
  data.push([])
  data.push(['知识点掌握情况'])
  data.push(['知识点', '掌握率', '总提交', '正确数'])
  knowledgePointMastery.value.forEach(kp => {
    data.push([kp.name, kp.masteryRate + '%', kp.total, kp.correct])
  })

  const ws = XLSX.utils.aoa_to_sheet(data)
  const wb = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(wb, ws, '考试分析')
  XLSX.writeFile(wb, `考试分析报告_${Date.now()}.xlsx`)
  ElMessage.success('考试分析报告导出成功')
}

const exportHomeworkAnalysis = () => {
  const data = [
    ['作业分析报告'],
    ['平均分', homeworkStats.value.average],
    ['最高分', homeworkStats.value.max],
    ['最低分', homeworkStats.value.min],
    ['及格率', homeworkStats.value.passRate + '%'],
    [],
    ['分数段分布']
  ]
  Object.entries(homeworkStats.value.distribution || {}).forEach(([range, count]) => {
    data.push([range + '分', count + '人'])
  })
  data.push([])
  data.push(['成绩排名'])
  data.push(['排名', '姓名', '用户名', '分数'])
  homeworkStats.value.students?.slice(0, 10).forEach((s, i) => {
    data.push([i + 1, s.realName, s.username, s.score])
  })

  const ws = XLSX.utils.aoa_to_sheet(data)
  const wb = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(wb, ws, '作业分析')
  XLSX.writeFile(wb, `作业分析报告_${Date.now()}.xlsx`)
  ElMessage.success('作业分析报告导出成功')
}

const exportWrongQuestions = () => {
  const data = [
    ['高频错题报告'],
    [],
    ['题目ID', '标题', '类型', '难度', '错误次数']
  ]
  wrongQuestions.value.forEach(q => {
    data.push([q.questionId, q.title, q.type, q.difficulty, q.wrongCount])
  })

  const ws = XLSX.utils.aoa_to_sheet(data)
  const wb = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(wb, ws, '高频错题')
  XLSX.writeFile(wb, `高频错题报告_${Date.now()}.xlsx`)
  ElMessage.success('高频错题报告导出成功')
}

const exportCurrentAnalysisPdf = async () => {
  if (!selectedExamId.value) {
    ElMessage.warning('请先选择考试')
    return
  }
  try {
    const response = await exportAPI.exportExamAnalyticsPdf(selectedExamId.value)
    const blob = new Blob([response], { type: 'application/pdf' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `考试分析报告_${selectedExamId.value}.pdf`
    link.click()
    window.URL.revokeObjectURL(url)
    ElMessage.success('PDF导出成功')
  } catch (error) {
    ElMessage.error('PDF导出失败')
  }
}

const exportCurrentAnalysisWord = async () => {
  if (!selectedExamId.value) {
    ElMessage.warning('请先选择考试')
    return
  }
  try {
    const response = await exportAPI.exportExamAnalyticsWord(selectedExamId.value)
    const blob = new Blob([response], { type: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `考试分析报告_${selectedExamId.value}.docx`
    link.click()
    window.URL.revokeObjectURL(url)
    ElMessage.success('Word导出成功')
  } catch (error) {
    ElMessage.error('Word导出失败')
  }
}

const onClassChange = () => {
  if (activeTab.value === 'exam' && selectedExamId.value) {
    loadExamStatistics()
  } else if (activeTab.value === 'homework' && selectedHomeworkId.value) {
    loadHomeworkStatistics()
  }
}

const onCourseChange = () => {
  // 课程变化时筛选考试/作业列表
  if (selectedCourseId.value) {
    exams.value = allExams.value.filter(e => e.courseId === selectedCourseId.value)
    homeworks.value = allHomeworks.value.filter(h => h.courseId === selectedCourseId.value)
  } else {
    exams.value = [...allExams.value]
    homeworks.value = [...allHomeworks.value]
  }
}

const onTimeRangeChange = () => {
  // 时间范围变化
}

const applyFilters = async () => {
  filterLoading.value = true
  try {
    await loadOverview()
    if (selectedCourseId.value) {
      exams.value = allExams.value.filter(e => e.courseId === selectedCourseId.value)
      homeworks.value = allHomeworks.value.filter(h => h.courseId === selectedCourseId.value)
    } else {
      exams.value = [...allExams.value]
      homeworks.value = [...allHomeworks.value]
    }
    if (timeRange.value && timeRange.value.length === 2) {
      const [start, end] = timeRange.value
      exams.value = exams.value.filter(e => {
        const d = e.startTime || e.createTime
        return d >= start && d <= end
      })
      homeworks.value = homeworks.value.filter(h => {
        const d = h.startTime || h.createTime
        return d >= start && d <= end
      })
    }
    ElMessage.success('筛选已应用')
  } finally {
    filterLoading.value = false
  }
}

const resetFilters = () => {
  selectedClassId.value = null
  selectedCourseId.value = null
  timeRange.value = null
  exams.value = [...allExams.value]
  homeworks.value = [...allHomeworks.value]
}

onMounted(async () => {
  await Promise.all([
    loadOverview(),
    loadExams(),
    loadHomeworks(),
    loadClasses(),
    loadCourses()
  ])
})

const loadOverview = async () => {
  try {
    const response = await teacherAnalyticsAPI.getOverview()
    if (response?.success) {
      overview.value = response.data || {}
    }
  } catch (error) {
    // 静默处理概览加载失败
  }
}

const loadExams = async () => {
  try {
    const response = await examAPI.list()
    if (response?.success) {
      allExams.value = response.data || []
      exams.value = [...allExams.value]
    }
  } catch (error) {
    // 静默处理考试列表加载失败
  }
}

const loadHomeworks = async () => {
  try {
    const response = await homeworkAPI.list()
    if (response?.success) {
      allHomeworks.value = response.data || []
      homeworks.value = [...allHomeworks.value]
    }
  } catch (error) {
    // 静默处理作业列表加载失败
  }
}

const loadClasses = async () => {
  try {
    const response = await classAPI.list()
    if (response?.success) {
      classes.value = response.data || []
    }
  } catch (error) {
    // 静默处理班级列表加载失败
  }
}

const loadCourses = async () => {
  try {
    const response = await courseAPI.list()
    if (response?.success) {
      courses.value = response.data || []
    }
  } catch (error) {
    // 静默处理课程列表加载失败
  }
}

const loadExamStatistics = async () => {
  if (!selectedExamId.value) return
  examLoading.value = true
  try {
    const [statsRes, questionsRes, kpRes] = await Promise.all([
      teacherAnalyticsAPI.getExamStatistics(selectedExamId.value, selectedClassId.value),
      teacherAnalyticsAPI.getQuestionCorrectRate(selectedExamId.value, selectedClassId.value),
      teacherAnalyticsAPI.getKnowledgePointMastery(selectedExamId.value, selectedClassId.value)
    ])
    
    if (statsRes?.success) {
      examStats.value = statsRes.data
    }
    if (questionsRes?.success) {
      questionCorrectRate.value = questionsRes.data || []
    }
    if (kpRes?.success) {
      knowledgePointMastery.value = kpRes.data || []
    }
  } catch (error) {
    ElMessage.error('加载考试统计失败')
  } finally {
    examLoading.value = false
  }
}

const loadHomeworkStatistics = async () => {
  if (!selectedHomeworkId.value) return
  homeworkLoading.value = true
  try {
    const response = await teacherAnalyticsAPI.getHomeworkStatistics(selectedHomeworkId.value, selectedClassId.value)
    if (response?.success) {
      homeworkStats.value = response.data
    }
  } catch (error) {
    ElMessage.error('加载作业统计失败')
  } finally {
    homeworkLoading.value = false
  }
}

const loadWrongQuestions = async () => {
  wrongLoading.value = true
  try {
    const response = await teacherAnalyticsAPI.getHighFrequencyWrongQuestions(wrongQuestionLimit.value)
    if (response?.success) {
      wrongQuestions.value = response.data || []
    }
  } catch (error) {
    ElMessage.error('加载错题失败')
  } finally {
    wrongLoading.value = false
  }
}

const getBarWidth = (count, total) => {
  if (!total || total === 0) return '0%'
  return Math.max(5, (count / total) * 100) + '%'
}

const getBarClass = (range) => {
  const classMap = {
    '0-59': 'bar-danger',
    '60-69': 'bar-warning',
    '70-79': 'bar-info',
    '80-89': 'bar-primary',
    '90-100': 'bar-success'
  }
  return classMap[range] || 'bar-info'
}

const getScoreTagType = (score) => {
  if (score >= 90) return 'success'
  if (score >= 80) return 'primary'
  if (score >= 60) return 'warning'
  return 'danger'
}

const getProgressColor = (rate) => {
  if (rate >= 80) return 'var(--color-success)'
  if (rate >= 60) return 'var(--color-warning)'
  return 'var(--color-danger)'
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
.teacher-analytics-view {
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

.page-content {
  max-width: 1400px;
  margin: 0 auto;
  padding: var(--spacing-6) var(--spacing-5);
}

.filter-card {
  margin-bottom: var(--spacing-5);
  border-radius: var(--radius-lg);
}

.filter-bar {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
  flex-wrap: wrap;
}

.filter-item {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
}

.filter-label {
  font-size: var(--font-size-base);
  color: var(--color-text-regular);
  white-space: nowrap;
}

.overview-cards {
  margin-bottom: var(--spacing-6);
}

.overview-card {
  border-radius: var(--radius-lg);
}

.overview-card .card-content {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
}

.card-icon {
  width: 56px;
  height: 56px;
  border-radius: var(--radius-lg);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--color-bg-primary);
}

.exam-icon {
  background: linear-gradient(135deg, var(--color-primary), var(--color-primary-light-3));
}

.homework-icon {
  background: linear-gradient(135deg, var(--color-warning), var(--color-warning-light-3));
}

.published-icon {
  background: linear-gradient(135deg, var(--color-success), var(--color-success-light-3));
}

.submission-icon {
  background: linear-gradient(135deg, var(--color-info), var(--color-info-light-3));
}

.card-value {
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-bold);
  color: var(--color-text-primary);
}

.card-label {
  font-size: var(--font-size-base);
  color: var(--color-text-placeholder);
}

.analytics-tabs {
  background: var(--color-bg-primary);
  border-radius: var(--radius-lg);
}

.tab-content {
  padding: var(--spacing-5);
}

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-5);
}

.toolbar-left {
  display: flex;
  gap: var(--spacing-2);
  align-items: center;
}

.stat-card {
  text-align: center;
  padding: var(--spacing-5) 0;
}

.stat-value {
  font-size: var(--font-size-3xl);
  font-weight: var(--font-weight-bold);
  color: var(--color-primary);
}

.stat-value.text-success {
  color: var(--color-success);
}

.stat-value.text-danger {
  color: var(--color-danger);
}

.stat-value.text-warning {
  color: var(--color-warning);
}

.stat-label {
  font-size: var(--font-size-base);
  color: var(--color-text-placeholder);
  margin-top: var(--spacing-2);
}

.chart {
  min-height: 350px;
  width: 100%;
}

@media (max-width: 768px) {
  .header-content {
    flex-direction: column;
    gap: var(--spacing-5);
    text-align: center;
  }
}
</style>
