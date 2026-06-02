<template>
  <div class="shared-question-page">
    <el-card>
      <template #header>
        <div class="header-row">
          <h2>题目共享中心</h2>
          <el-tabs v-model="activeTab" @tab-change="loadData">
            <el-tab-pane label="共享题库" name="shared" />
            <el-tab-pane label="我的共享" name="my-shared" />
          </el-tabs>
        </div>
      </template>

      <!-- 筛选栏 -->
      <el-form :inline="true" class="filter-form">
        <el-form-item label="题型">
          <el-select v-model="filters.type" placeholder="全部" clearable @change="loadData">
            <el-option label="单选题" value="SINGLE_CHOICE" />
            <el-option label="多选题" value="MULTIPLE_CHOICE" />
            <el-option label="判断题" value="TRUE_FALSE" />
            <el-option label="填空题" value="FILL_BLANK" />
            <el-option label="编程题" value="PROGRAMMING" />
          </el-select>
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="filters.difficulty" placeholder="全部" clearable @change="loadData">
            <el-option label="简单" value="EASY" />
            <el-option label="中等" value="MEDIUM" />
            <el-option label="困难" value="HARD" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="filters.keyword" placeholder="搜索题目..." clearable @keyup.enter="loadData" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadData">搜索</el-button>
        </el-form-item>
      </el-form>

      <!-- 共享题库列表 -->
      <el-table v-loading="loading" :data="questions" stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="title" label="题目" min-width="200" />
        <el-table-column prop="type" label="题型" width="100">
          <template #default="{ row }">
            <el-tag :type="getTypeColor(row.type)" size="small">{{ getTypeName(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="difficulty" label="难度" width="80">
          <template #default="{ row }">
            <el-tag :type="getDifficultyColor(row.difficulty)" size="small">{{ getDifficultyName(row.difficulty) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="knowledgePoints" label="知识点" min-width="150" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button v-if="activeTab === 'shared'" type="primary" size="small" @click="useQuestion(row)">使用</el-button>
            <el-button v-if="activeTab === 'my-shared'" type="danger" size="small" @click="unshareQuestion(row)">取消共享</el-button>
            <el-button type="info" size="small" @click="viewDetail(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && questions.length === 0" description="暂无数据" />
    </el-card>

    <!-- 题目详情弹窗 -->
    <el-dialog v-model="detailVisible" title="题目详情" width="600px">
      <div v-if="currentQuestion">
        <h3>{{ currentQuestion.title }}</h3>
        <el-tag :type="getTypeColor(currentQuestion.type)" size="small">{{ getTypeName(currentQuestion.type) }}</el-tag>
        <el-tag :type="getDifficultyColor(currentQuestion.difficulty)" size="small" style="margin-left: 8px">{{ getDifficultyName(currentQuestion.difficulty) }}</el-tag>
        <p style="margin-top: 16px">{{ currentQuestion.description }}</p>
        <div v-if="currentQuestion.choiceOptionsJson">
          <h4>选项：</h4>
          <div v-for="(opt, idx) in parseOptions(currentQuestion.choiceOptionsJson)" :key="idx" class="option-item">
            {{ String.fromCharCode(65 + idx) }}. {{ opt }}
          </div>
        </div>
        <div v-if="currentQuestion.explanationText">
          <h4>解析：</h4>
          <p>{{ currentQuestion.explanationText }}</p>
        </div>
        <div v-if="currentQuestion.sharedBy">
          <p><strong>共享者：</strong>{{ currentQuestion.sharedBy }}</p>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { questionAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'

const activeTab = ref('shared')
const loading = ref(false)
const questions = ref([])
const detailVisible = ref(false)
const currentQuestion = ref(null)

const filters = reactive({
  type: '',
  difficulty: '',
  keyword: ''
})

const loadData = async () => {
  loading.value = true
  try {
    if (activeTab.value === 'shared') {
      const params = {}
      if (filters.type) params.type = filters.type
      if (filters.difficulty) params.difficulty = filters.difficulty
      if (filters.keyword) params.keyword = filters.keyword
      const res = await questionAPI.listShared(params)
      questions.value = res.data || []
    } else {
      // 我的共享：使用后端专用端点
      const res = await questionAPI.listMyShared()
      questions.value = res.data || []
    }
  } catch (e) {
    ElMessage.error('加载失败：' + (e.data?.message || e.message))
  } finally {
    loading.value = false
  }
}

const viewDetail = (q) => {
  currentQuestion.value = q
  detailVisible.value = true
}

const useQuestion = async (q) => {
  try {
    await questionAPI.favorite(q.id)
    ElMessage.success('已收藏到我的收藏')
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('收藏失败：' + (e.response?.data?.message || e.message))
    }
  }
}

const unshareQuestion = async (q) => {
  try {
    await ElMessageBox.confirm('确定要取消共享这道题目吗？', '确认取消共享')
    await questionAPI.unshare(q.id)
    ElMessage.success('已取消共享')
    loadData()
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('操作失败：' + (e.data?.message || e.message))
    }
  }
}

const getTypeColor = (type) => {
  const map = { SINGLE_CHOICE: '', MULTIPLE_CHOICE: 'warning', TRUE_FALSE: 'success', FILL_BLANK: 'info', PROGRAMMING: 'danger' }
  return map[type] || ''
}

const getTypeName = (type) => {
  const map = { SINGLE_CHOICE: '单选题', MULTIPLE_CHOICE: '多选题', TRUE_FALSE: '判断题', FILL_BLANK: '填空题', PROGRAMMING: '编程题' }
  return map[type] || type
}

const getDifficultyColor = (d) => {
  const map = { EASY: 'success', MEDIUM: 'warning', HARD: 'danger' }
  return map[d] || ''
}

const getDifficultyName = (d) => {
  const map = { EASY: '简单', MEDIUM: '中等', HARD: '困难' }
  return map[d] || d
}

const parseOptions = (json) => {
  try {
    return JSON.parse(json)
  } catch {
    return []
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.shared-question-page {
  padding: var(--spacing-5);
}
.header-row {
  display: flex;
  align-items: center;
  gap: var(--spacing-5);
}
.header-row h2 {
  margin: 0;
  white-space: nowrap;
}
.filter-form {
  margin-bottom: var(--spacing-5);
}
.option-item {
  padding: var(--spacing-1) var(--spacing-2);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-sm);
  margin-bottom: var(--spacing-1);
}
</style>
