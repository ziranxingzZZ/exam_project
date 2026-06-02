<template>
  <div class="practice-paper-page">
    <el-card>
      <template #header>
        <div class="header-row">
          <h2>专项练习卷生成</h2>
        </div>
      </template>

      <!-- 筛选条件 -->
      <el-form :inline="true" class="filter-form">
        <el-form-item label="课程">
          <el-select v-model="filters.courseId" placeholder="全部课程" clearable style="width: 160px">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="题型">
          <el-select v-model="filters.type" placeholder="全部题型" clearable style="width: 140px">
            <el-option label="单选题" value="SINGLE_CHOICE" />
            <el-option label="多选题" value="MULTIPLE_CHOICE" />
            <el-option label="判断题" value="TRUE_FALSE" />
            <el-option label="填空题" value="FILL_BLANK" />
            <el-option label="编程题" value="PROGRAMMING" />
          </el-select>
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="filters.difficulty" placeholder="全部难度" clearable style="width: 120px">
            <el-option label="简单" value="EASY" />
            <el-option label="中等" value="MEDIUM" />
            <el-option label="困难" value="HARD" />
          </el-select>
        </el-form-item>
        <el-form-item label="知识点">
          <el-input v-model="filters.knowledgePoint" placeholder="知识点关键词" clearable style="width: 160px" />
        </el-form-item>
        <el-form-item label="数量">
          <el-input-number v-model="filters.count" :min="1" :max="50" style="width: 100px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="generating" @click="handleGenerate">
            生成练习卷
          </el-button>
        </el-form-item>
      </el-form>

      <!-- 生成的题目 -->
      <el-divider v-if="questions.length > 0" content-position="left">
        生成结果 (共 {{ questions.length }} 题)
      </el-divider>

      <el-table v-if="questions.length > 0" :data="questions" stripe>
        <el-table-column type="index" label="序号" width="60" />
        <el-table-column prop="title" label="题目" min-width="300" show-overflow-tooltip />
        <el-table-column prop="type" label="题型" width="100">
          <template #default="{ row }">{{ typeLabel(row.type) }}</template>
        </el-table-column>
        <el-table-column prop="difficulty" label="难度" width="80">
          <template #default="{ row }">
            <el-tag :type="difficultyType(row.difficulty)" size="small">{{ row.difficulty }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button size="small" @click="$router.push(`/practice/${row.id}`)">练习</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!generating && questions.length === 0" description="请选择条件后生成练习卷" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { recommendationAPI, courseAPI } from '../api'
import { ElMessage } from 'element-plus'

const courses = ref([])
const questions = ref([])
const generating = ref(false)
const filters = reactive({
  courseId: null,
  type: '',
  difficulty: '',
  knowledgePoint: '',
  count: 10
})

const typeLabel = (type) => {
  const map = { SINGLE_CHOICE: '单选题', MULTIPLE_CHOICE: '多选题', TRUE_FALSE: '判断题', FILL_BLANK: '填空题', PROGRAMMING: '编程题' }
  return map[type] || type
}

const difficultyType = (d) => {
  const map = { EASY: 'success', MEDIUM: 'warning', HARD: 'danger' }
  return map[d] || ''
}

const handleGenerate = async () => {
  generating.value = true
  try {
    const res = await recommendationAPI.generatePracticePaper({
      courseId: filters.courseId,
      type: filters.type,
      difficulty: filters.difficulty,
      knowledgePoint: filters.knowledgePoint,
      count: filters.count
    })
    questions.value = res.data || []
    if (questions.value.length === 0) {
      ElMessage.warning('没有符合条件的题目')
    } else {
      ElMessage.success(`成功生成 ${questions.value.length} 道题目`)
    }
  } catch (e) {
    ElMessage.error('生成失败：' + (e.response?.data?.message || e.message))
  } finally {
    generating.value = false
  }
}

const loadCourses = async () => {
  try {
    const res = await courseAPI.list()
    courses.value = res.data || []
  } catch (e) {
    // 静默处理课程加载失败
  }
}

onMounted(() => {
  loadCourses()
})
</script>

<style scoped>
.practice-paper-page {
  padding: var(--spacing-5);
}
h2 {
  margin: 0;
}
.filter-form {
  margin-bottom: var(--spacing-5);
}
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
