<template>
  <div class="favorites-page">
    <el-card>
      <template #header>
        <h2>我的收藏</h2>
      </template>

      <el-table v-loading="loading" :data="favorites" stripe>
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
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="practice(row)">练习</el-button>
            <el-button type="danger" size="small" @click="handleUnfavorite(row)">取消收藏</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && favorites.length === 0" description="暂无收藏的题目" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { questionAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'

const router = useRouter()
const loading = ref(false)
const favorites = ref([])

const loadFavorites = async () => {
  loading.value = true
  try {
    const res = await questionAPI.listFavorites()
    favorites.value = res.data || []
  } catch (e) {
    ElMessage.error('加载失败：' + (e.response?.data?.message || e.message))
  } finally {
    loading.value = false
  }
}

const handleUnfavorite = async (q) => {
  try {
    await ElMessageBox.confirm('确定要取消收藏吗？', '确认')
    await questionAPI.unfavorite(q.id)
    ElMessage.success('已取消收藏')
    loadFavorites()
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('操作失败：' + (e.response?.data?.message || e.message))
    }
  }
}

const practice = (q) => {
  router.push({ path: '/practice', query: { questionId: q.id } })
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

onMounted(() => {
  loadFavorites()
})
</script>

<style scoped>
.favorites-page {
  padding: var(--spacing-5);
}
h2 {
  margin: 0;
}
</style>
