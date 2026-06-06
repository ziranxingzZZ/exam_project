<template>
  <div class="profile-page">
    <el-row :gutter="20">
      <el-col :span="8">
        <el-card>
          <template #header>个人信息</template>
          <el-descriptions :column="1" border>
            <el-descriptions-item label="用户名">{{ profile.username }}</el-descriptions-item>
            <el-descriptions-item label="姓名">{{ profile.realName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="角色">{{ roleLabel }}</el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ profile.email || '-' }}</el-descriptions-item>
            <el-descriptions-item label="学号/工号">{{ profile.studentNumber || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>

      <el-col :span="16">
        <el-card>
          <template #header>修改个人信息</template>
          <el-form :model="form" :rules="formRules" ref="formRef" label-width="100px" @submit.prevent="handleUpdate">
            <el-form-item label="姓名">
              <el-input v-model="form.realName" placeholder="请输入真实姓名" />
            </el-form-item>
            <el-form-item label="学号/工号">
              <el-input v-model="form.studentNumber" placeholder="请输入学号或工号" />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="请输入邮箱" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="loading" @click="handleUpdate">保存</el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card style="margin-top: 20px">
          <template #header>修改密码</template>
          <el-form :model="passwordForm" label-width="100px" @submit.prevent="handleChangePassword">
            <el-form-item label="当前密码">
              <el-input v-model="passwordForm.oldPassword" type="password" show-password />
            </el-form-item>
            <el-form-item label="新密码">
              <el-input v-model="passwordForm.newPassword" type="password" show-password />
            </el-form-item>
            <el-form-item label="确认密码">
              <el-input v-model="passwordForm.confirmPassword" type="password" show-password />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="passwordLoading" @click="handleChangePassword">修改密码</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { userAPI } from '../api'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../store/user'

const userStore = useUserStore()
const profile = ref({})
const loading = ref(false)
const passwordLoading = ref(false)

const roleLabel = computed(() => {
  const map = { SUPER_ADMIN: '超级管理员', ADMIN: '管理员', TEACHER: '教师', STUDENT: '学生' }
  return map[profile.value.role] || profile.value.role
})

const form = reactive({ realName: '', studentNumber: '', email: '' })
const formRef = ref(null)
const formRules = reactive({
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入正确的邮箱格式', trigger: 'blur' }
  ]
})
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const loadProfile = async () => {
  try {
    const res = await userAPI.getMe()
    profile.value = res.data || {}
    form.realName = res.data?.realName || ''
    form.studentNumber = res.data?.studentNumber || ''
    form.email = res.data?.email || ''
  } catch (e) {
    ElMessage.error('加载失败')
  }
}

const handleUpdate = async () => {
  if (formRef.value) {
    try {
      await formRef.value.validate()
    } catch {
      return
    }
  }
  loading.value = true
  try {
    await userAPI.updateMe({ realName: form.realName, studentNumber: form.studentNumber, email: form.email })
    ElMessage.success('更新成功')
    loadProfile()
  } catch (e) {
    ElMessage.error('更新失败：' + (e.data?.message || e.message))
  } finally {
    loading.value = false
  }
}

const handleChangePassword = async () => {
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    ElMessage.warning('两次密码不一致')
    return
  }
  if (passwordForm.newPassword.length < 6) {
    ElMessage.warning('密码至少6位')
    return
  }
  passwordLoading.value = true
  try {
    await userAPI.changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码修改成功，请重新登录')
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
    setTimeout(() => {
      userStore.logout()
    }, 1500)
  } catch (e) {
    ElMessage.error('修改失败：' + (e.data?.message || e.message))
  } finally {
    passwordLoading.value = false
  }
}

onMounted(() => {
  loadProfile()
})
</script>

<style scoped>
.profile-page {
  padding: var(--spacing-5);
  max-width: 1200px;
}
</style>
