<template>
  <div class="login-page">
    <!-- 背景动画 -->
    <div class="animated-bg">
      <div class="bg-shape shape-1"></div>
      <div class="bg-shape shape-2"></div>
      <div class="bg-shape shape-3"></div>
      <div class="bg-shape shape-4"></div>
    </div>
    
    <div class="login-container">
      <!-- 左侧品牌区域 -->
      <div class="brand-section">
        <div class="brand-content">
          <div class="brand-logo">
            <el-icon :size="48" class="brand-icon"><School /></el-icon>
          </div>
          <h1 class="brand-title">在线考试系统</h1>
          <p class="brand-desc">
            智能化在线考试平台，支持多种题型、自动判分、成绩统计
          </p>
          <div class="brand-features">
            <div class="brand-feature">
              <el-icon class="feature-icon"><CircleCheck /></el-icon>
              <span>智能组卷</span>
            </div>
            <div class="brand-feature">
              <el-icon class="feature-icon"><CircleCheck /></el-icon>
              <span>代码评测</span>
            </div>
            <div class="brand-feature">
              <el-icon class="feature-icon"><CircleCheck /></el-icon>
              <span>成绩分析</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 右侧登录表单 -->
      <div class="form-section">
        <div class="form-card">
          <div class="form-header">
            <h2 class="form-title">欢迎回来</h2>
            <p class="form-subtitle">请登录您的账户</p>
          </div>

          <el-tabs v-model="activeTab" class="login-tabs">
            <el-tab-pane label="账号登录" name="login">
              <el-form 
                :model="loginForm" 
                :rules="loginRules" 
                ref="loginFormRef" 
                class="login-form"
              >
                <el-form-item prop="username">
                  <div class="input-wrapper">
                    <el-input 
                      v-model="loginForm.username" 
                      placeholder="请输入用户名"
                      :prefix-icon="User"
                      size="large"
                      class="custom-input"
                    />
                  </div>
                </el-form-item>
                <el-form-item prop="password">
                  <div class="input-wrapper">
                    <el-input 
                      v-model="loginForm.password" 
                      type="password" 
                      placeholder="请输入密码"
                      :prefix-icon="Lock"
                      show-password
                      size="large"
                      class="custom-input"
                    />
                  </div>
                </el-form-item>
                <div class="form-options">
                  <el-checkbox v-model="rememberMe">记住我</el-checkbox>
                  <el-link type="primary" :underline="false" @click="openForgotPassword">忘记密码？</el-link>
                </div>
                <el-form-item>
                  <el-button 
                    type="primary" 
                    @click="login" 
                    :loading="loginLoading"
                    size="large"
                    class="login-btn"
                  >
                    立即登录
                  </el-button>
                </el-form-item>
              </el-form>
            </el-tab-pane>

            <el-tab-pane label="注册账号" name="register">
              <el-form 
                :model="registerForm" 
                :rules="registerRules" 
                ref="registerFormRef" 
                class="login-form"
              >
                <el-form-item prop="username">
                  <div class="input-wrapper">
                    <el-input 
                      v-model="registerForm.username" 
                      placeholder="请输入用户名"
                      :prefix-icon="User"
                      size="large"
                      class="custom-input"
                    />
                  </div>
                </el-form-item>
                <el-form-item prop="realName">
                  <div class="input-wrapper">
                    <el-input 
                      v-model="registerForm.realName" 
                      placeholder="请输入真实姓名"
                      :prefix-icon="User"
                      size="large"
                      class="custom-input"
                    />
                  </div>
                </el-form-item>
                <el-form-item prop="password">
                  <div class="input-wrapper">
                    <el-input 
                      v-model="registerForm.password" 
                      type="password" 
                      placeholder="请输入密码"
                      :prefix-icon="Lock"
                      show-password
                      size="large"
                      class="custom-input"
                    />
                  </div>
                </el-form-item>
                <el-form-item prop="confirmPassword">
                  <div class="input-wrapper">
                    <el-input 
                      v-model="registerForm.confirmPassword" 
                      type="password" 
                      placeholder="请确认密码"
                      :prefix-icon="Lock"
                      show-password
                      size="large"
                      class="custom-input"
                    />
                  </div>
                </el-form-item>
                <el-form-item prop="studentId">
                  <div class="input-wrapper">
                    <el-input 
                      v-model="registerForm.studentId" 
                      placeholder="请输入学号"
                      :prefix-icon="User"
                      size="large"
                      class="custom-input"
                    />
                  </div>
                </el-form-item>
                <el-form-item prop="email">
                  <div class="input-wrapper">
                    <el-input 
                      v-model="registerForm.email" 
                      placeholder="请输入邮箱"
                      :prefix-icon="Message"
                      size="large"
                      class="custom-input"
                    />
                  </div>
                </el-form-item>
                <el-form-item>
                  <el-button 
                    type="success" 
                    @click="register" 
                    :loading="registerLoading"
                    size="large"
                    class="login-btn"
                  >
                    立即注册
                  </el-button>
                </el-form-item>
              </el-form>
            </el-tab-pane>
          </el-tabs>

          <div class="form-footer">
            <p>注册即表示同意 <el-link type="primary">服务条款</el-link> 和 <el-link type="primary">隐私政策</el-link></p>
          </div>
        </div>
      </div>
    </div>

    <el-dialog v-model="forgotPasswordVisible" title="找回密码" width="420px">
      <el-form
        :model="forgotPasswordForm"
        :rules="forgotPasswordRules"
        ref="forgotPasswordFormRef"
        label-position="top"
      >
        <el-form-item prop="username" label="用户名">
          <el-input v-model="forgotPasswordForm.username" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item prop="email" label="邮箱">
          <el-input v-model="forgotPasswordForm.email" placeholder="请输入注册邮箱" />
        </el-form-item>
      </el-form>
      <div class="dialog-tip">
        <el-icon class="dialog-tip-icon"><Message /></el-icon>
        <span>系统会向该邮箱发送验证码。</span>
      </div>
      <template #footer>
        <el-button @click="forgotPasswordVisible = false">取消</el-button>
        <el-button type="primary" :loading="forgotPasswordLoading" @click="sendResetCode">发送验证码</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetPasswordVisible" title="重置密码" width="420px">
      <el-form
        :model="resetPasswordForm"
        :rules="resetPasswordRules"
        ref="resetPasswordFormRef"
        label-position="top"
      >
        <el-form-item prop="username" label="用户名">
          <el-input v-model="resetPasswordForm.username" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item prop="verificationCode" label="验证码">
          <el-input v-model="resetPasswordForm.verificationCode" placeholder="请输入邮箱验证码" />
        </el-form-item>
        <el-form-item prop="newPassword" label="新密码">
          <el-input v-model="resetPasswordForm.newPassword" type="password" show-password placeholder="请输入新密码" />
        </el-form-item>
        <el-form-item prop="confirmPassword" label="确认新密码">
          <el-input v-model="resetPasswordForm.confirmPassword" type="password" show-password placeholder="请再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetPasswordVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetPasswordLoading" @click="resetPassword">重置密码</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { authAPI } from '../api'
import { useUserStore } from '../store/user'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Message, School, CircleCheck } from '@element-plus/icons-vue'

const userStore = useUserStore()
const router = useRouter()

const activeTab = ref('login')
const loginFormRef = ref(null)
const registerFormRef = ref(null)
const forgotPasswordFormRef = ref(null)
const resetPasswordFormRef = ref(null)
const loginLoading = ref(false)
const registerLoading = ref(false)
const forgotPasswordLoading = ref(false)
const resetPasswordLoading = ref(false)
const rememberMe = ref(false)
const forgotPasswordVisible = ref(false)
const resetPasswordVisible = ref(false)

const loginForm = ref({
  username: '',
  password: ''
})

const registerForm = ref({
  username: '',
  realName: '',
  password: '',
  confirmPassword: '',
  studentId: '',
  email: ''
})

const forgotPasswordForm = ref({
  username: '',
  email: ''
})

const resetPasswordForm = ref({
  username: '',
  verificationCode: '',
  newPassword: '',
  confirmPassword: ''
})

const loginRules = ref({
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '用户名长度在 3 到 20 个字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度在 6 到 20 个字符', trigger: 'blur' }
  ]
})

const registerRules = ref({
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '用户名长度在 3 到 20 个字符', trigger: 'blur' }
  ],
  realName: [
    { required: true, message: '请输入真实姓名', trigger: 'blur' },
    { min: 2, max: 20, message: '姓名长度在 2 到 20 个字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度在 6 到 20 个字符', trigger: 'blur' },
    { pattern: /^(?=.*[a-zA-Z])(?=.*\d).{6,}$/, message: '密码需包含字母和数字', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    { validator: (rule, value, callback) => {
      if (value !== registerForm.value.password) {
        callback(new Error('两次输入密码不一致'))
      } else {
        callback()
      }
    }, trigger: 'blur' }
  ],
  studentId: [
    { required: true, message: '请输入学号', trigger: 'blur' },
    { pattern: /^\d+$/, message: '学号必须为数字', trigger: 'blur' }
  ],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入正确的邮箱格式', trigger: 'blur' }
  ]
})

const forgotPasswordRules = ref({
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' }
  ],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入正确的邮箱格式', trigger: 'blur' }
  ]
})

const resetPasswordRules = ref({
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' }
  ],
  verificationCode: [
    { required: true, message: '请输入验证码', trigger: 'blur' }
  ],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度在 6 到 20 个字符', trigger: 'blur' },
    { pattern: /^(?=.*[a-zA-Z])(?=.*\d).{6,}$/, message: '密码需包含字母和数字', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请确认新密码', trigger: 'blur' },
    { validator: (rule, value, callback) => {
      if (value !== resetPasswordForm.value.newPassword) {
        callback(new Error('两次输入密码不一致'))
      } else {
        callback()
      }
    }, trigger: 'blur' }
  ]
})

const login = async () => {
  if (!loginFormRef.value) return
  try {
    await loginFormRef.value.validate()
    loginLoading.value = true
    await userStore.login(loginForm.value.username, loginForm.value.password)
    ElMessage.success('登录成功')

    const redirect = router.currentRoute.value.query.redirect
    if (redirect) {
      router.push(redirect)
    } else {
      router.push('/')
    }
  } catch (error) {
    const errorMessage = error.message || userStore.error || '登录失败'
    ElMessage.error(errorMessage)
  } finally {
    loginLoading.value = false
  }
}

const register = async () => {
  if (!registerFormRef.value) return
  try {
    await registerFormRef.value.validate()
    registerLoading.value = true
    await userStore.register(
      registerForm.value.username,
      registerForm.value.password,
      registerForm.value.studentId,
      registerForm.value.email,
      registerForm.value.realName
    )
    ElMessage.success('注册成功')
    activeTab.value = 'login'
    // 清空注册表单
    registerForm.value = {
      username: '',
      realName: '',
      password: '',
      confirmPassword: '',
      studentId: '',
      email: ''
    }
  } catch (error) {
    // 显示具体的错误信息
    const errorMessage = error.message || userStore.error || '注册失败'
    ElMessage.error(errorMessage)
  } finally {
    registerLoading.value = false
  }
}

const openForgotPassword = () => {
  forgotPasswordForm.value.username = loginForm.value.username
  forgotPasswordVisible.value = true
}

const sendResetCode = async () => {
  if (!forgotPasswordFormRef.value) return
  try {
    await forgotPasswordFormRef.value.validate()
    forgotPasswordLoading.value = true
    await authAPI.forgotPassword({
      username: forgotPasswordForm.value.username.trim(),
      email: forgotPasswordForm.value.email.trim()
    })
    resetPasswordForm.value.username = forgotPasswordForm.value.username.trim()
    forgotPasswordVisible.value = false
    resetPasswordVisible.value = true
    ElMessage.success('验证码已发送，请检查邮箱')
  } catch (error) {
    ElMessage.error(error.message || '验证码发送失败')
  } finally {
    forgotPasswordLoading.value = false
  }
}

const resetPassword = async () => {
  if (!resetPasswordFormRef.value) return
  try {
    await resetPasswordFormRef.value.validate()
    resetPasswordLoading.value = true
    await authAPI.resetPassword({
      username: resetPasswordForm.value.username.trim(),
      verificationCode: resetPasswordForm.value.verificationCode.trim(),
      newPassword: resetPasswordForm.value.newPassword
    })
    resetPasswordVisible.value = false
    loginForm.value.username = resetPasswordForm.value.username.trim()
    loginForm.value.password = ''
    resetPasswordForm.value = {
      username: '',
      verificationCode: '',
      newPassword: '',
      confirmPassword: ''
    }
    ElMessage.success('密码重置成功，请使用新密码登录')
  } catch (error) {
    ElMessage.error(error.message || '密码重置失败')
  } finally {
    resetPasswordLoading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--gradient-primary);
  position: relative;
  overflow: hidden;
}

/* 背景动画 */
.animated-bg {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  overflow: hidden;
}

.bg-shape {
  position: absolute;
  border-radius: var(--radius-full);
  filter: blur(80px);
  opacity: 0.5;
  animation: float 15s infinite ease-in-out;
}

.shape-1 {
  width: 400px;
  height: 400px;
  background: var(--color-danger-light-3);
  top: -100px;
  left: -100px;
  animation-delay: 0s;
}

.shape-2 {
  width: 300px;
  height: 300px;
  background: var(--color-cyan-light-3);
  top: 50%;
  right: -50px;
  animation-delay: -5s;
}

.shape-3 {
  width: 350px;
  height: 350px;
  background: var(--color-warning-light-5);
  bottom: -100px;
  left: 30%;
  animation-delay: -10s;
}

.shape-4 {
  width: 250px;
  height: 250px;
  background: var(--color-success-light-5);
  top: 20%;
  right: 20%;
  animation-delay: -7s;
}

@keyframes float {
  0%, 100% {
    transform: translate(0, 0) scale(1);
  }
  25% {
    transform: translate(50px, -50px) scale(1.1);
  }
  50% {
    transform: translate(0, -100px) scale(1);
  }
  75% {
    transform: translate(-50px, -50px) scale(0.9);
  }
}

/* 入场动画 */
@keyframes fadeSlideIn {
  from {
    opacity: 0;
    transform: translateY(30px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* Tab 切换淡入动画 */
@keyframes tabFadeIn {
  from {
    opacity: 0;
    transform: translateY(var(--spacing-2));
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.login-container {
  display: flex;
  width: 90vw;
  max-width: 1000px;
  height: 75vh;
  max-height: 600px;
  min-height: 500px;
  background: var(--color-bg-primary);
  border-radius: var(--radius-3xl);
  box-shadow: var(--shadow-xl);
  overflow: hidden;
  position: relative;
  z-index: 1;
  animation: fadeSlideIn var(--transition-slow) var(--ease-out);
}

/* 左侧品牌区域 */
.brand-section {
  flex: 1;
  background: var(--gradient-header);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--spacing-10);
  position: relative;
  overflow: hidden;
}

.brand-section::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background:
    radial-gradient(circle at 20% 30%, rgba(255, 255, 255, 0.04) 0%, transparent 50%),
    radial-gradient(circle at 80% 70%, rgba(255, 255, 255, 0.03) 0%, transparent 50%),
    repeating-linear-gradient(
      45deg,
      transparent,
      transparent 20px,
      rgba(255, 255, 255, 0.02) 20px,
      rgba(255, 255, 255, 0.02) 21px
    );
}

.brand-content {
  text-align: center;
  color: var(--color-bg-primary);
  position: relative;
  z-index: 1;
}

.brand-logo {
  width: 80px;
  height: 80px;
  background: var(--gradient-primary-light);
  border-radius: var(--radius-2xl);
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto var(--spacing-6);
  box-shadow: var(--shadow-primary);
}

.brand-icon {
  color: var(--color-bg-primary);
}

.brand-title {
  font-size: var(--font-size-3xl);
  font-weight: var(--font-weight-bold);
  margin-bottom: var(--spacing-4);
}

.brand-desc {
  font-size: var(--font-size-md);
  color: rgba(255, 255, 255, 0.7);
  line-height: var(--line-height-normal);
  margin-bottom: var(--spacing-8);
}

.brand-features {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-3);
}

.brand-feature {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--spacing-2);
  font-size: var(--font-size-base);
  color: rgba(255, 255, 255, 0.9);
}

.feature-icon {
  color: var(--color-success);
}

/* 右侧表单区域 */
.form-section {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--spacing-10);
  background: var(--color-bg-primary);
}

.form-card {
  width: 100%;
  max-width: 360px;
}

.form-header {
  text-align: center;
  margin-bottom: var(--spacing-8);
}

.form-title {
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-bold);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-2);
}

.form-subtitle {
  font-size: var(--font-size-base);
  color: var(--color-text-secondary);
}

.login-tabs :deep(.el-tabs__header) {
  margin-bottom: var(--spacing-6);
}

.login-tabs :deep(.el-tabs__nav-wrap::after) {
  height: 1px;
  background-color: var(--color-border-lighter);
}

.login-tabs :deep(.el-tabs__item) {
  font-size: var(--font-size-base);
  font-weight: var(--font-weight-medium);
}

.login-tabs :deep(.el-tabs__item.is-active) {
  color: var(--color-primary);
}

.login-tabs :deep(.el-tabs__active-bar) {
  background-color: var(--color-primary);
}

/* Tab 内容切换淡入动画 */
.login-tabs :deep(.el-tab-pane) {
  animation: tabFadeIn var(--transition-base) var(--ease-out);
}

.login-form :deep(.el-form-item) {
  margin-bottom: var(--spacing-5);
}

.login-form :deep(.el-form-item__error) {
  color: var(--color-danger);
  font-size: var(--font-size-xs);
  padding-top: var(--spacing-1);
}

/* 输入框包装器 - 聚焦发光效果 */
.input-wrapper {
  transition: box-shadow var(--transition-base);
  border-radius: var(--radius-lg);
}

.input-wrapper:focus-within {
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.15);
  border-radius: var(--radius-lg);
}

.custom-input :deep(.el-input__wrapper) {
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: var(--spacing-1) var(--spacing-4);
  transition: box-shadow var(--transition-base);
}

.custom-input :deep(.el-input__inner) {
  height: 44px;
  font-size: var(--font-size-base);
}

.form-options {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-6);
}

.login-btn {
  width: 100%;
  height: 48px;
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-medium);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-primary);
  transition: all var(--transition-base);
}

.login-btn:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-primary);
}

.form-footer {
  text-align: center;
  margin-top: var(--spacing-6);
  padding-top: var(--spacing-6);
  border-top: 1px solid var(--color-border-lighter);
}

.form-footer p {
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

/* 对话框提示样式 */
.dialog-tip {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  padding: var(--spacing-3) var(--spacing-4);
  margin-top: var(--spacing-2);
  font-size: var(--font-size-sm);
  color: var(--color-primary);
  background: var(--color-primary-light-9);
  border: 1px solid var(--color-primary-light-7);
  border-radius: var(--radius-md);
  line-height: var(--line-height-normal);
}

.dialog-tip-icon {
  flex-shrink: 0;
  font-size: var(--font-size-md);
}

/* 响应式设计 */
@media (max-width: 768px) {
  .login-container {
    flex-direction: column;
    width: 90%;
    height: auto;
    max-height: 90vh;
    overflow-y: auto;
  }

  .brand-section {
    padding: var(--spacing-8) var(--spacing-6);
    min-height: 200px;
  }

  .brand-title {
    font-size: var(--font-size-2xl);
  }

  .form-section {
    padding: var(--spacing-8) var(--spacing-6);
  }

  .bg-shape {
    filter: blur(40px);
  }
}
</style>
