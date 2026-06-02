<template>
  <div class="analytics-view">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" class="icon-color-primary"><TrendCharts /></el-icon>
          <div class="title-text">
            <h1>学习分析</h1>
            <p>了解你的学习进度和薄弱环节</p>
          </div>
        </div>
        <el-button
          type="primary"
          @click="loadAllData"
          :loading="loading"
          :icon="Refresh"
          circle
        />
        <el-button
          type="success"
          @click="exportReport"
          :icon="Download"
        >
          导出报告
        </el-button>
      </div>
    </div>

    <div class="page-content">
      <!-- 未登录提示 -->
      <div v-if="!userStore.isLoggedIn" class="auth-prompt">
        <el-card class="prompt-card" shadow="hover">
          <div class="prompt-content">
            <el-icon :size="64" class="icon-color-warning"><Warning /></el-icon>
            <h2>请先登录</h2>
            <p>登录后即可查看学习分析</p>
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
            <el-icon :size="64" class="icon-color-info"><InfoFilled /></el-icon>
            <h2>仅限学生访问</h2>
            <p>当前页面仅对学生用户开放</p>
            <el-button @click="$router.push('/')">返回首页</el-button>
          </div>
        </el-card>
      </div>

      <!-- 分析仪表盘主界面 -->
      <template v-else>
        <!-- 总体概览 - 5 cards grid -->
        <div class="stat-cards-grid">
          <el-card class="stat-card" shadow="hover">
            <div class="stat-content">
              <div class="stat-icon icon-blue">
                <el-icon :size="28"><Edit /></el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-value">{{ overview.todaySubmissions || 0 }}</div>
                <div class="stat-label">今日提交</div>
              </div>
            </div>
          </el-card>
          <el-card class="stat-card" shadow="hover">
            <div class="stat-content">
              <div class="stat-icon icon-green">
                <el-icon :size="28"><Document /></el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-value">{{ overview.totalSubmissions || 0 }}</div>
                <div class="stat-label">总提交</div>
              </div>
            </div>
          </el-card>
          <el-card class="stat-card" shadow="hover">
            <div class="stat-content">
              <div class="stat-icon icon-orange">
                <el-icon :size="28"><Timer /></el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-value">{{ overview.wrongCount || 0 }}</div>
                <div class="stat-label">错题数</div>
              </div>
            </div>
          </el-card>
          <el-card class="stat-card" shadow="hover">
            <div class="stat-content">
              <div class="stat-icon icon-purple">
                <el-icon :size="28"><DocumentChecked /></el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-value">{{ overview.completedCount || 0 }}</div>
                <div class="stat-label">完成题目</div>
              </div>
            </div>
          </el-card>
          <el-card class="stat-card" shadow="hover">
            <div class="stat-content">
              <div class="stat-icon icon-red">
                <el-icon :size="28"><CircleCheck /></el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-value">{{ overallAccuracyRate }}%</div>
                <div class="stat-label">总正确率</div>
              </div>
            </div>
          </el-card>
        </div>

        <!-- 考试成绩 -->
        <el-row :gutter="20" class="chart-section">
          <el-col :xs="24" :md="14">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>考试成绩</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <el-table v-else :data="examScores" stripe class="full-width">
                <el-table-column prop="examName" label="考试名称" min-width="160" show-overflow-tooltip>
                  <template #default="scope">
                    {{ scope.row.examName || scope.row.name || '未命名考试' }}
                  </template>
                </el-table-column>
                <el-table-column prop="score" label="得分" width="80" align="center" />
                <el-table-column prop="maxScore" label="满分" width="80" align="center">
                  <template #default="scope">
                    {{ scope.row.maxScore || 100 }}
                  </template>
                </el-table-column>
                <el-table-column label="得分率" width="150">
                  <template #default="scope">
                    <el-progress
                      :percentage="Math.round((scope.row.score / (scope.row.maxScore || 100)) * 100)"
                      :color="getProgressColor(Math.round((scope.row.score / (scope.row.maxScore || 100)) * 100))"
                      :stroke-width="12"
                    />
                  </template>
                </el-table-column>
                <el-table-column prop="submitTime" label="提交时间" width="170" show-overflow-tooltip />
                <el-table-column label="排名" width="100" align="center">
                  <template #default="scope">
                    <el-tag v-if="scope.row.rank" type="primary" effect="light">
                      第{{ scope.row.rank }}名
                    </el-tag>
                    <el-tag v-else-if="scope.row.percentile" type="success" effect="light">
                      前{{ scope.row.percentile }}%
                    </el-tag>
                    <span v-else class="text-placeholder">—</span>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </el-col>
          <el-col :xs="24" :md="10">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>近期考试成绩</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <v-chart v-else class="chart" :option="examScoresBarOption" autoresize />
            </el-card>
          </el-col>
        </el-row>

        <!-- 作业成绩 -->
        <el-row :gutter="20" class="chart-section">
          <el-col :xs="24" :md="14">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>作业成绩</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <el-table v-else :data="homeworkScores" stripe class="full-width">
                <el-table-column prop="homeworkName" label="作业名称" min-width="160" show-overflow-tooltip>
                  <template #default="scope">
                    {{ scope.row.homeworkName || scope.row.name || '未命名作业' }}
                  </template>
                </el-table-column>
                <el-table-column prop="score" label="得分" width="80" align="center" />
                <el-table-column prop="maxScore" label="满分" width="80" align="center">
                  <template #default="scope">
                    {{ scope.row.maxScore || 100 }}
                  </template>
                </el-table-column>
                <el-table-column label="得分率" width="150">
                  <template #default="scope">
                    <el-progress
                      :percentage="Math.round((scope.row.score / (scope.row.maxScore || 100)) * 100)"
                      :color="getProgressColor(Math.round((scope.row.score / (scope.row.maxScore || 100)) * 100))"
                      :stroke-width="12"
                    />
                  </template>
                </el-table-column>
                <el-table-column prop="submitTime" label="提交时间" width="170" show-overflow-tooltip />
              </el-table>
            </el-card>
          </el-col>
          <el-col :xs="24" :md="10">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>近期作业成绩</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <v-chart v-else class="chart" :option="homeworkScoresBarOption" autoresize />
            </el-card>
          </el-col>
        </el-row>

        <!-- 成绩趋势 + 知识点雷达 -->
        <el-row :gutter="20" class="chart-section">
          <el-col :xs="24" :md="16">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>成绩趋势（近30天）</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <v-chart v-else class="chart" :option="scoreTrendOption" autoresize />
            </el-card>
          </el-col>
          <el-col :xs="24" :md="8">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>知识点掌握情况</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <v-chart v-else class="chart radar-chart" :option="knowledgeRadarOption" autoresize />
            </el-card>
          </el-col>
        </el-row>

        <!-- 每周活动 + 难度分布 -->
        <el-row :gutter="20" class="chart-section">
          <el-col :xs="24" :md="12">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>每周活动（近7天提交量）</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <v-chart v-else class="chart" :option="weeklyActivityOption" autoresize />
            </el-card>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>难度分布</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <v-chart v-else class="chart" :option="difficultyDistributionOption" autoresize />
            </el-card>
          </el-col>
        </el-row>

        <!-- 知识点详情表格 -->
        <el-row :gutter="20" class="chart-section">
          <el-col :xs="24">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>知识点详细统计</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <el-table v-else :data="knowledgePoints" stripe class="full-width">
                <el-table-column prop="name" label="知识点" min-width="200" show-overflow-tooltip />
                <el-table-column prop="total" label="总题数" width="100" align="center" />
                <el-table-column prop="completed" label="已完成" width="100" align="center">
                  <template #default="scope">
                    <el-tag type="success" effect="light">{{ scope.row.completed }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="wrong" label="错题" width="100" align="center">
                  <template #default="scope">
                    <el-tag type="danger" effect="light">{{ scope.row.wrong }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="masteryRate" label="掌握率" width="150">
                  <template #default="scope">
                    <el-progress
                      :percentage="scope.row.masteryRate || 0"
                      :color="getProgressColor(scope.row.masteryRate)"
                      :stroke-width="12"
                    />
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="100" align="center">
                  <template #default="scope">
                    <el-tag v-if="scope.row.masteryRate < 50" type="danger" size="small" effect="dark">薄弱</el-tag>
                    <el-tag v-else-if="scope.row.masteryRate < 80" type="warning" size="small" effect="dark">待加强</el-tag>
                    <el-tag v-else type="success" size="small" effect="dark">已掌握</el-tag>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </el-col>
        </el-row>

        <!-- 错题类型分布 -->
        <el-row :gutter="20" class="chart-section">
          <el-col :xs="24" :md="12">
            <el-card class="chart-card" shadow="hover">
              <div class="card-header">
                <h3>错题类型分布</h3>
              </div>
              <div v-if="loading" class="chart-loading">
                <el-skeleton :rows="5" animated />
              </div>
              <v-chart v-else class="chart" :option="wrongTypeDistributionOption" autoresize />
            </el-card>
          </el-col>
        </el-row>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../store/user'
import { analyticsAPI, exportAPI } from '../api'
import { ElMessage } from 'element-plus'
import {
  TrendCharts, Warning, InfoFilled, User, Refresh,
  Edit, Document, Timer, DocumentChecked, Download, CircleCheck
} from '@element-plus/icons-vue'
import VChart from 'vue-echarts'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { LineChart, BarChart, PieChart, RadarChart } from 'echarts/charts'
import {
  TitleComponent,
  TooltipComponent,
  LegendComponent,
  GridComponent,
  ToolboxComponent,
  DataZoomComponent
} from 'echarts/components'

use([
  CanvasRenderer,
  LineChart,
  BarChart,
  PieChart,
  RadarChart,
  TitleComponent,
  TooltipComponent,
  LegendComponent,
  GridComponent,
  ToolboxComponent,
  DataZoomComponent
])

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const overview = ref({})
const weeklyActivity = ref([])
const scoreTrend = ref([])
const knowledgePoints = ref([])
const difficultyData = ref({})
const examScores = ref([])
const homeworkScores = ref([])

const scoreTrendOption = computed(() => {
  if (!scoreTrend.value.length) {
    return {
      title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } }
    }
  }
  return {
    tooltip: {
      trigger: 'axis',
      formatter: (params) => {
        const date = params[0].axisValue
        const value = params[0].data
        return `${date}<br/>平均分：${value !== null ? value + '分' : '无数据'}`
      }
    },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: {
      type: 'category',
      data: scoreTrend.value.map(item => item.label),
      axisLabel: { rotate: 45, fontSize: 10 }
    },
    yAxis: {
      type: 'value',
      name: '平均分',
      splitLine: { lineStyle: { type: 'dashed' } }
    },
    series: [{
      name: '平均分',
      type: 'line',
      data: scoreTrend.value.map(item => item.score),
      smooth: true,
      symbolSize: 6,
      itemStyle: { color: 'var(--color-primary)' },
      areaStyle: {
        color: {
          type: 'linear',
          x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(59, 130, 246, 0.3)' },
            { offset: 1, color: 'rgba(59, 130, 246, 0.05)' }
          ]
        }
      }
    }]
  }
})

const knowledgeRadarOption = computed(() => {
  if (!knowledgePoints.value.length) {
    return {
      title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } }
    }
  }
  const top8 = knowledgePoints.value.slice(0, 8)
  return {
    tooltip: {},
    radar: {
      indicator: top8.map(kp => ({ name: kp.name, max: 100 })),
      radius: '65%',
      axisName: { fontSize: 10, color: 'var(--color-text-regular)' }
    },
    series: [{
      name: '知识点掌握率',
      type: 'radar',
      data: [{
        value: top8.map(kp => kp.masteryRate || 0),
        name: '掌握率',
        areaStyle: { color: 'rgba(59, 130, 246, 0.3)' },
        lineStyle: { color: 'var(--color-primary)' },
        itemStyle: { color: 'var(--color-primary)' }
      }]
    }]
  }
})

const weeklyActivityOption = computed(() => {
  if (!weeklyActivity.value.length) {
    return {
      title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } }
    }
  }
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: {
      type: 'category',
      data: weeklyActivity.value.map(item => item.day)
    },
    yAxis: {
      type: 'value',
      name: '提交次数',
      splitLine: { lineStyle: { type: 'dashed' } }
    },
    series: [{
      name: '提交量',
      type: 'bar',
      data: weeklyActivity.value.map(item => ({
        value: item.submissions || 0,
        itemStyle: {
          color: {
            type: 'linear',
            x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: 'var(--color-success)' },
              { offset: 1, color: 'var(--color-success-light-5)' }
            ]
          }
        }
      })),
      barWidth: '40%',
      label: { show: true, position: 'top' }
    }]
  }
})

const difficultyDistributionOption = computed(() => {
  const total = difficultyData.value.total || {}
  const completed = difficultyData.value.completed || {}
  const keys = Object.keys(total)
  if (!keys.length) {
    return {
      title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } }
    }
  }
  const difficultyLabels = { 'EASY': '简单', 'MEDIUM': '中等', 'HARD': '困难' }
  return {
    tooltip: { trigger: 'item', formatter: '{b}: {c}题 ({d}%)' },
    legend: { bottom: '5%' },
    series: [
      {
        name: '总题数',
        type: 'pie',
        radius: ['35%', '55%'],
        center: ['35%', '45%'],
        label: { show: false },
        data: keys.map(k => ({
          name: difficultyLabels[k] || k,
          value: total[k] || 0
        })),
        itemStyle: {
          color: (params) => {
            const colors = { '简单': 'var(--color-success)', '中等': 'var(--color-warning)', '困难': 'var(--color-danger)' }
            return colors[params.name] || 'var(--color-primary)'
          }
        }
      },
      {
        name: '已完成',
        type: 'pie',
        radius: ['35%', '55%'],
        center: ['75%', '45%'],
        label: { show: false },
        data: keys.map(k => ({
          name: difficultyLabels[k] || k,
          value: completed[k] || 0
        })),
        itemStyle: {
          color: (params) => {
            const colors = { '简单': 'var(--color-success)', '中等': 'var(--color-warning)', '困难': 'var(--color-danger)' }
            return colors[params.name] || 'var(--color-primary)'
          }
        }
      }
    ],
    title: [
      { text: '总题数分布', left: '22%', top: '5%', textAlign: 'center', textStyle: { fontSize: 13 } },
      { text: '已完成分布', left: '70%', top: '5%', textAlign: 'center', textStyle: { fontSize: 13 } }
    ]
  }
})

const examScoresBarOption = computed(() => {
  if (!examScores.value.length) {
    return {
      title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } }
    }
  }
  const recent = examScores.value.slice(0, 10)
  return {
    tooltip: {
      trigger: 'axis',
      formatter: (params) => {
        const name = params[0].axisValue
        const score = params[0].data
        const maxScore = recent[params[0].dataIndex]?.maxScore || 100
        return `${name}<br/>得分：${score} / ${maxScore}`
      }
    },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: {
      type: 'category',
      data: recent.map(item => item.examName || item.name || '未命名考试'),
      axisLabel: { rotate: 30, fontSize: 10 }
    },
    yAxis: {
      type: 'value',
      name: '得分',
      splitLine: { lineStyle: { type: 'dashed' } }
    },
    series: [{
      name: '得分',
      type: 'bar',
      data: recent.map(item => item.score || 0),
      barWidth: '40%',
      itemStyle: {
        color: {
          type: 'linear',
          x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: 'var(--color-primary)' },
            { offset: 1, color: 'var(--color-primary-light-5)' }
          ]
        }
      },
      label: { show: true, position: 'top', fontSize: 10 }
    }]
  }
})

const homeworkScoresBarOption = computed(() => {
  if (!homeworkScores.value.length) {
    return {
      title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } }
    }
  }
  const recent = homeworkScores.value.slice(0, 10)
  return {
    tooltip: {
      trigger: 'axis',
      formatter: (params) => {
        const name = params[0].axisValue
        const score = params[0].data
        const maxScore = recent[params[0].dataIndex]?.maxScore || 100
        return `${name}<br/>得分：${score} / ${maxScore}`
      }
    },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: {
      type: 'category',
      data: recent.map(item => item.homeworkName || item.name || '未命名作业'),
      axisLabel: { rotate: 30, fontSize: 10 }
    },
    yAxis: {
      type: 'value',
      name: '得分',
      splitLine: { lineStyle: { type: 'dashed' } }
    },
    series: [{
      name: '得分',
      type: 'bar',
      data: recent.map(item => item.score || 0),
      barWidth: '40%',
      itemStyle: {
        color: {
          type: 'linear',
          x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: 'var(--color-success)' },
            { offset: 1, color: 'var(--color-success-light-5)' }
          ]
        }
      },
      label: { show: true, position: 'top', fontSize: 10 }
    }]
  }
})

const getProgressColor = (rate) => {
  if (rate >= 80) return 'var(--color-success)'
  if (rate >= 60) return 'var(--color-warning)'
  return 'var(--color-danger)'
}

const overallAccuracyRate = computed(() => {
  const total = overview.value.totalSubmissions || 0
  const wrong = overview.value.wrongCount || 0
  if (total === 0) return 0
  const correct = total - wrong
  return Math.round((correct / total) * 100)
})

const wrongTypeDistributionOption = computed(() => {
  const typeData = overview.value.wrongTypeDistribution || {}
  const labels = {
    'PROGRAMMING': '编程题',
    'SINGLE_CHOICE': '单选题',
    'MULTIPLE_CHOICE': '多选题',
    'TRUE_FALSE': '判断题',
    'FILL_BLANK': '填空题',
    'CHOICE': '选择题',
    'JUDGE': '判断题',
    'FILL': '填空题'
  }
  const keys = Object.keys(typeData)
  if (!keys.length) {
    return {
      title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: 'var(--color-text-secondary)' } }
    }
  }
  return {
    tooltip: { trigger: 'item', formatter: '{b}: {c}题 ({d}%)' },
    legend: { bottom: '5%' },
    series: [{
      name: '错题类型',
      type: 'pie',
      radius: ['40%', '70%'],
      center: ['50%', '45%'],
      data: keys.map(k => ({
        name: labels[k] || k,
        value: typeData[k]
      })),
      itemStyle: {
        color: (params) => {
          const colors = { '编程题': 'var(--color-primary)', '选择题': 'var(--color-warning)', '填空题': 'var(--color-success)', '判断题': 'var(--color-danger)', '单选题': 'var(--color-warning)', '多选题': 'var(--color-text-secondary)' }
          return colors[params.name] || 'var(--color-text-secondary)'
        }
      }
    }]
  }
})

const exportReport = async () => {
  try {
    const reportRes = await analyticsAPI.getStudentReport()
    const report = reportRes.data
    if (!report) {
      ElMessage.warning('暂无学习报告数据')
      return
    }

    // 生成文本格式的学习报告
    const lines = []
    lines.push('═══════════════════════════════════════')
    lines.push('          个人学习分析报告')
    lines.push('═══════════════════════════════════════')
    lines.push('')
    lines.push(`学生：${report.realName || report.username}`)
    lines.push(`生成时间：${new Date().toLocaleString('zh-CN')}`)
    lines.push('')

    // 总体统计
    if (report.overallStats) {
      const s = report.overallStats
      lines.push('【总体统计】')
      lines.push(`  参加考试：${s.totalExams} 次`)
      lines.push(`  完成作业：${s.totalHomework} 次`)
      lines.push(`  平均得分率：${s.averageScore.toFixed(1)}%`)
      lines.push(`  最高得分率：${s.highestScore.toFixed(1)}%`)
      lines.push(`  及格率：${s.passRate.toFixed(1)}%`)
      lines.push(`  错题总数：${s.totalWrongQuestions} 题（已掌握 ${s.masteredWrongQuestions} 题）`)
      lines.push(`  做题正确率：${s.accuracyRate.toFixed(1)}%`)
      lines.push('')
    }

    // 成绩趋势
    if (report.scoreTrend && report.scoreTrend.length > 0) {
      lines.push('【成绩趋势】')
      report.scoreTrend.forEach(item => {
        const pct = item.totalScore > 0 ? ((item.score / item.totalScore) * 100).toFixed(1) : '0.0'
        lines.push(`  ${item.date}  ${item.name}  ${item.score}/${item.totalScore} (${pct}%)  [${item.type === 'exam' ? '考试' : '作业'}]`)
      })
      lines.push('')
    }

    // 知识点掌握
    if (report.knowledgePoints && report.knowledgePoints.length > 0) {
      lines.push('【知识点掌握情况】')
      report.knowledgePoints.forEach(item => {
        const levelMap = { '薄弱': '⚠', '待加强': '△', '已掌握': '✓' }
        lines.push(`  ${levelMap[item.level] || '○'} ${item.name}：掌握率 ${item.masteryRate.toFixed(1)}% (${item.correctQuestions}/${item.totalQuestions})`)
      })
      lines.push('')
    }

    // 错题分布
    if (report.wrongQuestionDistribution) {
      const d = report.wrongQuestionDistribution
      lines.push('【错题分布】')
      lines.push(`  错题总数：${d.total}（已掌握 ${d.mastered}）`)
      if (d.byType) {
        const typeMap = { 'SINGLE_CHOICE': '单选题', 'MULTIPLE_CHOICE': '多选题', 'TRUE_FALSE': '判断题', 'FILL_BLANK': '填空题', 'PROGRAMMING': '编程题' }
        lines.push('  按题型：')
        Object.entries(d.byType).forEach(([k, v]) => lines.push(`    ${typeMap[k] || k}：${v} 题`))
      }
      if (d.byDifficulty) {
        const diffMap = { 'EASY': '简单', 'MEDIUM': '中等', 'HARD': '困难' }
        lines.push('  按难度：')
        Object.entries(d.byDifficulty).forEach(([k, v]) => lines.push(`    ${diffMap[k] || k}：${v} 题`))
      }
      lines.push('')
    }

    // 学习建议
    if (report.studySuggestions && report.studySuggestions.length > 0) {
      lines.push('【学习建议】')
      report.studySuggestions.forEach((s, i) => lines.push(`  ${i + 1}. ${s}`))
      lines.push('')
    }

    lines.push('═══════════════════════════════════════')

    const blob = new Blob([lines.join('\n')], { type: 'text/plain;charset=utf-8' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `学习分析报告_${report.realName || report.username}_${new Date().toISOString().slice(0, 10)}.txt`
    link.click()
    window.URL.revokeObjectURL(url)
    ElMessage.success('报告导出成功')
  } catch (error) {
    ElMessage.error('报告导出失败，请稍后重试')
  }
}

const loadAllData = async () => {
  loading.value = true
  try {
    const [overviewRes, weeklyRes, difficultyRes, knowledgeRes, scoreRes, examScoresRes, homeworkScoresRes] = await Promise.all([
      analyticsAPI.getOverview(),
      analyticsAPI.getWeeklyActivity(),
      analyticsAPI.getDifficultyDistribution(),
      analyticsAPI.getKnowledgePoints(),
      analyticsAPI.getScoreTrend(),
      analyticsAPI.getExamScores(),
      analyticsAPI.getHomeworkScores()
    ])
    
    if (overviewRes && overviewRes.success && overviewRes.data) {
      overview.value = overviewRes.data
    }
    
    if (weeklyRes && weeklyRes.success && weeklyRes.data) {
      weeklyActivity.value = weeklyRes.data.map(item => ({
        day: item.label,
        submissions: item.count
      }))
    }
    
    if (difficultyRes && difficultyRes.success && difficultyRes.data) {
      difficultyData.value = difficultyRes.data
    }
    
    if (knowledgeRes && knowledgeRes.success && knowledgeRes.data) {
      knowledgePoints.value = knowledgeRes.data
    }
    
    if (scoreRes && scoreRes.success && scoreRes.data) {
      scoreTrend.value = scoreRes.data.filter(item => item.score !== null)
    }

    if (examScoresRes && examScoresRes.success && examScoresRes.data) {
      examScores.value = examScoresRes.data
    }

    if (homeworkScoresRes && homeworkScoresRes.success && homeworkScoresRes.data) {
      homeworkScores.value = homeworkScoresRes.data
    }
  } catch (error) {
    let errorMsg = '加载学习分析数据失败'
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

onMounted(() => {
  if (userStore.isLoggedIn && userStore.userRole === 'STUDENT') {
    loadAllData()
  }
})
</script>

<style scoped>
.analytics-view {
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

/* Icon color utility classes */
.icon-color-primary {
  color: var(--color-primary);
}

.icon-color-warning {
  color: var(--color-warning);
}

.icon-color-info {
  color: var(--color-info);
}

/* Stat cards grid - 5 columns */
.stat-cards-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: var(--spacing-5);
  margin-bottom: var(--spacing-6);
}

.stat-card {
  transition: transform var(--transition-base), box-shadow var(--transition-base);
  cursor: default;
}

.stat-card:hover {
  transform: translateY(-4px);
  box-shadow: var(--shadow-xl);
}

.stat-content {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
}

.stat-icon {
  width: 56px;
  height: 56px;
  border-radius: var(--radius-lg);
  display: flex;
  align-items: center;
  justify-content: center;
}

.icon-blue {
  background: linear-gradient(135deg, var(--color-primary), var(--color-primary-light-3));
  color: var(--color-bg-primary);
}

.icon-green {
  background: linear-gradient(135deg, var(--color-success), var(--color-success-light-3));
  color: var(--color-bg-primary);
}

.icon-orange {
  background: linear-gradient(135deg, var(--color-warning), var(--color-warning-light-3));
  color: var(--color-bg-primary);
}

.icon-purple {
  background: linear-gradient(135deg, var(--color-accent), var(--color-accent-light-3));
  color: var(--color-bg-primary);
}

.icon-red {
  background: linear-gradient(135deg, var(--color-danger), var(--color-danger-light-3));
  color: var(--color-bg-primary);
}

.stat-info {
  flex: 1;
}

.stat-value {
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-bold);
  color: var(--color-text-primary);
  line-height: 1.2;
}

.stat-label {
  font-size: var(--font-size-base);
  color: var(--color-text-secondary);
}

.chart-section {
  margin-bottom: var(--spacing-6);
}

.chart-card {
  margin-bottom: var(--spacing-5);
}

.card-header {
  margin-bottom: var(--spacing-4);
  padding-bottom: var(--spacing-4);
  border-bottom: 1px solid var(--color-border);
}

.card-header h3 {
  margin: 0;
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.chart {
  width: 100%;
  height: 30vh;
  min-height: 250px;
  max-height: 450px;
}

.radar-chart {
  min-height: 250px;
}

.chart-loading {
  min-height: 250px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--spacing-5);
}

.full-width {
  width: 100%;
}

.text-placeholder {
  color: var(--color-text-placeholder);
}

@media (max-width: 992px) {
  .stat-cards-grid {
    grid-template-columns: repeat(3, 1fr);
  }

  .chart {
    height: 28vh;
    min-height: 220px;
  }
}

@media (max-width: 768px) {
  .header-content {
    flex-direction: column;
    gap: var(--spacing-5);
    text-align: center;
  }

  .stat-cards-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .chart {
    height: 25vh;
    min-height: 200px;
  }
}

@media (max-width: 480px) {
  .stat-cards-grid {
    grid-template-columns: 1fr;
  }

  .chart {
    height: 22vh;
    min-height: 180px;
  }
}
</style>
