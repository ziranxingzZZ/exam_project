<template>
  <div class="join-class-page">
    <el-card class="join-card">
      <template #header>
        <h2>加入班级</h2>
      </template>

      <el-form :model="form" @submit.prevent="handleJoin" label-position="top">
        <el-form-item label="邀请码">
          <el-input
            v-model="form.inviteCode"
            placeholder="请输入班级邀请码"
            size="large"
            maxlength="20"
            show-word-limit
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" size="large" :loading="loading" @click="handleJoin">
            加入班级
          </el-button>
        </el-form-item>
      </el-form>

      <el-divider>班级列表</el-divider>

      <el-table v-loading="loadingList" :data="joinedClasses" stripe>
        <el-table-column prop="name" label="班级名称" min-width="150" />
        <el-table-column prop="courseName" label="所属课程" min-width="150" />
        <el-table-column prop="teacherName" label="教师" width="120" />
        <el-table-column label="加入时间" width="180">
          <template #default="{ row }">{{ formatDate(row.joinedAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'JOINED' ? 'success' : 'warning'" size="small">
              {{ row.status === 'JOINED' ? '已加入' : '待审核' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loadingList && joinedClasses.length === 0" description="尚未加入任何班级" />
    </el-card>

    <!-- 班级信息弹窗 -->
    <el-dialog v-model="classInfoVisible" title="班级详情" width="500px">
      <div v-if="currentClass">
        <p><strong>班级名称：</strong>{{ currentClass.name }}</p>
        <p><strong>所属课程：</strong>{{ currentClass.courseName }}</p>
        <p><strong>教师：</strong>{{ currentClass.teacherName }}</p>
        <p><strong>学生人数：</strong>{{ currentClass.studentCount }}</p>
        <el-button type="primary" @click="handleJoinDirect">确认加入</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { classJoinAPI } from '../api'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'

const router = useRouter()
const loading = ref(false)
const loadingList = ref(false)
const joinedClasses = ref([])
const classInfoVisible = ref(false)
const currentClass = ref(null)

const form = reactive({
  inviteCode: ''
})

const handleJoin = async () => {
  if (!form.inviteCode.trim()) {
    ElMessage.warning('请输入邀请码')
    return
  }
  loading.value = true
  try {
    await classJoinAPI.join({ inviteCode: form.inviteCode })
    ElMessage.success('班级加入申请已提交，等待教师审核')
    form.inviteCode = ''
    loadJoinedClasses()
  } catch (e) {
    ElMessage.error('加入失败：' + (e.response?.data?.message || e.message))
  } finally {
    loading.value = false
  }
}

const loadJoinedClasses = async () => {
  loadingList.value = true
  try {
    const res = await classJoinAPI.getMyJoinRequests()
    joinedClasses.value = res.data || []
  } catch (e) {
    // 静默处理班级列表加载失败
  } finally {
    loadingList.value = false
  }
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  const d = new Date(dateStr)
  return d.toLocaleString('zh-CN')
}

onMounted(() => {
  loadJoinedClasses()
})
</script>

<style scoped>
.join-class-page {
  padding: var(--spacing-5);
  max-width: 800px;
  margin: 0 auto;
}
.join-card {
  margin-bottom: var(--spacing-5);
}
h2 {
  margin: 0;
}
</style>
