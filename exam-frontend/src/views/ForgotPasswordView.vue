<template>
  <div class="forgot-password-page">
    <el-card class="forgot-card">
      <h2>找回密码</h2>
      <el-steps :active="currentStep" finish-status="success" style="margin-bottom: 30px">
        <el-step title="验证邮箱" />
        <el-step title="设置新密码" />
        <el-step title="完成" />
      </el-steps>

      <!-- 步骤1: 发送验证码 -->
      <div v-if="currentStep === 0">
        <el-form :model="step1Form" label-width="100px">
          <el-form-item label="用户名">
            <el-input v-model="step1Form.username" placeholder="请输入用户名" />
          </el-form-item>
          <el-form-item label="邮箱">
            <el-input v-model="step1Form.email" placeholder="请输入注册邮箱" />
          </el-form-item>
        </el-form>
        <el-button type="primary" :loading="sending" style="width: 100%" @click="handleSendCode">
          发送验证码
        </el-button>
      </div>

      <!-- 步骤2: 重置密码 -->
      <div v-if="currentStep === 1">
        <el-form :model="step2Form" label-width="100px">
          <el-form-item label="验证码">
            <el-input v-model="step2Form.code" placeholder="请输入邮箱验证码" />
          </el-form-item>
          <el-form-item label="新密码">
            <el-input v-model="step2Form.newPassword" type="password" placeholder="请输入新密码" show-password />
          </el-form-item>
          <el-form-item label="确认密码">
            <el-input v-model="step2Form.confirmPassword" type="password" placeholder="请再次输入新密码" show-password />
          </el-form-item>
        </el-form>
        <el-button type="primary" :loading="resetting" style="width: 100%" @click="handleReset">
          重置密码
        </el-button>
      </div>

      <!-- 步骤3: 完成 -->
      <div v-if="currentStep === 2">
        <el-result icon="success" title="密码重置成功" sub-title="请使用新密码登录">
          <template #extra>
            <el-button type="primary" @click="$router.push('/login')">返回登录</el-button>
          </template>
        </el-result>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { authAPI } from '../api'
import { ElMessage } from 'element-plus'

const router = useRouter()
const currentStep = ref(0)
const sending = ref(false)
const resetting = ref(false)
const step1Form = reactive({ username: '', email: '' })
const step2Form = reactive({ code: '', newPassword: '', confirmPassword: '' })

const handleSendCode = async () => {
  if (!step1Form.username || !step1Form.email) {
    ElMessage.warning('请输入用户名和邮箱')
    return
  }
  sending.value = true
  try {
    await authAPI.forgotPassword({ username: step1Form.username, email: step1Form.email })
    ElMessage.success('验证码已发送到邮箱')
    currentStep.value = 1
  } catch (e) {
    ElMessage.error('发送失败：' + (e.response?.data?.message || e.message))
  } finally {
    sending.value = false
  }
}

const handleReset = async () => {
  if (!step2Form.code || !step2Form.newPassword) {
    ElMessage.warning('请填写完整信息')
    return
  }
  if (step2Form.newPassword !== step2Form.confirmPassword) {
    ElMessage.error('两次输入的密码不一致')
    return
  }
  resetting.value = true
  try {
    await authAPI.resetPassword({
      username: step1Form.username,
      code: step2Form.code,
      newPassword: step2Form.newPassword
    })
    currentStep.value = 2
  } catch (e) {
    ElMessage.error('重置失败：' + (e.response?.data?.message || e.message))
  } finally {
    resetting.value = false
  }
}
</script>

<style scoped>
.forgot-password-page {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 100vh;
  background: var(--gradient-primary);
}
.forgot-card {
  width: 500px;
}
h2 {
  text-align: center;
  margin-bottom: var(--spacing-5);
}
</style>
