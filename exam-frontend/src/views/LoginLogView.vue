<template>
  <div class="login-log-page">
    <el-card>
      <template #header>
        <h2>登录日志管理</h2>
      </template>

      <!-- 筛选栏 -->
      <el-form :inline="true" class="filter-form">
        <el-form-item label="用户名">
          <el-input v-model="filters.username" placeholder="用户名" clearable @keyup.enter="loadLogs" style="width: 150px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadLogs">查询</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="logs" stripe>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="username" label="用户名" width="120" />
        <el-table-column prop="ipAddress" label="登录IP" width="150" />
        <el-table-column prop="userAgent" label="浏览器/设备" min-width="200" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 'SUCCESS' ? 'success' : 'danger'" size="small">
              {{ row.status === 'SUCCESS' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="message" label="消息" min-width="150" show-overflow-tooltip />
        <el-table-column prop="loginTime" label="登录时间" width="180">
          <template #default="{ row }">{{ formatDate(row.loginTime) }}</template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && logs.length === 0" description="暂无日志" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { loginLogAPI } from '../api'
import { ElMessage } from 'element-plus'

const loading = ref(false)
const logs = ref([])
const filters = reactive({ username: '' })

const loadLogs = async () => {
  loading.value = true
  try {
    let res
    if (filters.username) {
      res = await loginLogAPI.list(filters.username)
    } else {
      res = await loginLogAPI.page(1, 100)
    }
    logs.value = res.data?.records || res.data || []
  } catch (e) {
    ElMessage.error('加载失败：' + (e.response?.data?.message || e.message))
  } finally {
    loading.value = false
  }
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString('zh-CN')
}

onMounted(() => {
  loadLogs()
})
</script>

<style scoped>
.login-log-page {
  padding: var(--spacing-5);
}
h2 {
  margin: 0;
}
.filter-form {
  margin-bottom: var(--spacing-5);
}
</style>
