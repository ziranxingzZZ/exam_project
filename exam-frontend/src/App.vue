<template>
  <div class="app-shell">
    <div v-if="!isExamTaking" class="topbar">
      <div class="topbar-left">
        <el-button
          v-if="showBackButton"
          @click="goBack"
          :icon="ArrowLeft"
          circle
          class="back-button"
        />
        <div class="brand">
          <div class="brand-title">
            <el-icon :size="24" class="brand-icon"><School /></el-icon>
            <span>在线考试系统</span>
          </div>
        </div>
      </div>
      <div class="topbar-right">
        <NotificationCenter v-if="userStore.user" ref="notificationCenterRef" />
        <div v-if="userStore.user" class="user-pill hide-on-mobile">
          <span class="user-name">{{ userStore.user.username }}</span>
          <el-tag size="small" :type="getRoleType(userStore.user.role)" effect="light">{{ getRoleLabel(userStore.user.role) }}</el-tag>
        </div>
        <el-dropdown v-if="userStore.user" trigger="click" class="user-dropdown hide-on-mobile">
          <el-button size="small" :icon="Setting">个人中心</el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item @click="router.push('/profile')">
                <el-icon><User /></el-icon> 个人资料
              </el-dropdown-item>
              <el-dropdown-item v-if="userStore.user.role === 'STUDENT' || userStore.user.role === 'SUPER_ADMIN'" @click="router.push('/join-class')">
                <el-icon><Connection /></el-icon> 加入班级
              </el-dropdown-item>
              <el-dropdown-item v-if="userStore.user.role === 'STUDENT' || userStore.user.role === 'SUPER_ADMIN'" @click="router.push('/favorites')">
                <el-icon><Star /></el-icon> 我的收藏
              </el-dropdown-item>
              <el-dropdown-item v-if="userStore.user.role === 'TEACHER' || userStore.user.role === 'SUPER_ADMIN'" @click="router.push('/shared-questions')">
                <el-icon><Share /></el-icon> 题目共享
              </el-dropdown-item>
              <el-dropdown-item v-if="userStore.user.role === 'TEACHER' || userStore.user.role === 'SUPER_ADMIN'" @click="router.push('/export-center')">
                <el-icon><Download /></el-icon> 数据导出
              </el-dropdown-item>
              <el-dropdown-item v-if="userStore.user.role === 'STUDENT' || userStore.user.role === 'TEACHER'" @click="router.push('/debug')">
                <el-icon><Monitor /></el-icon> 代码调试
              </el-dropdown-item>
              <el-dropdown-item v-if="userStore.user.role === 'STUDENT'" @click="router.push('/practice-paper')">
                <el-icon><EditPen /></el-icon> 专项练习
              </el-dropdown-item>
              <el-dropdown-item v-if="userStore.user.role === 'TEACHER' || userStore.user.role === 'SUPER_ADMIN'" @click="router.push('/group-stats')">
                <el-icon><DataAnalysis /></el-icon> 分组统计
              </el-dropdown-item>
              <el-dropdown-item v-if="userStore.user.role === 'TEACHER' || userStore.user.role === 'SUPER_ADMIN'" @click="router.push('/course-outline')">
                <el-icon><Notebook /></el-icon> 课程大纲
              </el-dropdown-item>
              <el-dropdown-item v-if="['SUPER_ADMIN', 'ADMIN'].includes(userStore.user.role)" divided @click="router.push('/system-config')">
                <el-icon><Setting /></el-icon> 系统配置
              </el-dropdown-item>
              <el-dropdown-item v-if="['SUPER_ADMIN', 'ADMIN'].includes(userStore.user.role)" @click="router.push('/audit-logs')">
                <el-icon><Document /></el-icon> 审计日志
              </el-dropdown-item>
              <el-dropdown-item v-if="['SUPER_ADMIN', 'ADMIN'].includes(userStore.user.role)" @click="router.push('/login-logs')">
                <el-icon><Clock /></el-icon> 登录日志
              </el-dropdown-item>
              <el-dropdown-item v-if="['SUPER_ADMIN', 'ADMIN'].includes(userStore.user.role)" @click="router.push('/permissions')">
                <el-icon><Lock /></el-icon> 权限管理
              </el-dropdown-item>
              <el-dropdown-item v-if="['SUPER_ADMIN', 'ADMIN'].includes(userStore.user.role)" @click="router.push('/backup-manage')">
                <el-icon><Files /></el-icon> 数据备份
              </el-dropdown-item>
              <el-dropdown-item divided @click="logout">
                <el-icon><SwitchButton /></el-icon> 退出登录
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>

    <div class="page" :class="{ 'exam-page': isExamTaking }">
      <router-view v-slot="{ Component }">
        <transition name="fade-slide" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </div>

    <el-dialog
      v-if="!isExamTaking"
      v-model="showSessionWarning"
      title="会话即将过期"
      width="400px"
      :close-on-click-modal="false"
      :close-on-press-escape="false"
      :show-close="false"
      class="session-warning-dialog"
    >
      <div class="session-warning-body">
        <el-icon :size="48" class="session-warning-icon"><WarningFilled /></el-icon>
        <p class="session-warning-text">由于长时间未操作，您的会话即将过期</p>
        <p class="session-warning-countdown">将在 <strong class="session-warning-seconds">{{ sessionRemainingSeconds }}</strong> 秒后自动退出</p>
      </div>
      <template #footer>
        <el-button type="primary" @click="extendSession">继续使用</el-button>
      </template>
    </el-dialog>

    <!-- 移动端底部导航栏 -->
    <nav v-if="userStore.user && !isExamTaking" class="mobile-bottom-nav">
      <div
        v-for="item in mobileNavItems"
        :key="item.path"
        class="mobile-nav-item"
        :class="{ active: isMobileNavActive(item) }"
        @click="router.push(item.path)"
      >
        <el-icon :size="22"><component :is="item.icon" /></el-icon>
        <span class="mobile-nav-label">{{ item.label }}</span>
      </div>
    </nav>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from './store/user'
import { ElMessage, ElNotification } from 'element-plus'
import { School, ArrowLeft, SwitchButton, Setting, User, Connection, Star, Share, Download, Document, Clock, Lock, Files, Monitor, EditPen, DataAnalysis, Notebook, WarningFilled, HomeFilled, Bell, Reading } from '@element-plus/icons-vue'
import NotificationCenter from './components/NotificationCenter.vue'
import { useWebSocket } from './composables/useWebSocket'
import { useSessionTimeout } from './composables/useSessionTimeout'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const notificationCenterRef = ref(null)

// WebSocket 集成
const ws = useWebSocket()

// 会话超时管理
const { showWarning: showSessionWarning, remainingSeconds: sessionRemainingSeconds, onTimeout, extendSession } = useSessionTimeout({
  timeout: 30 * 60 * 1000,
  warningBefore: 5 * 60 * 1000
})

onTimeout(() => {
  userStore.logout()
  ElMessage.warning('会话已过期，请重新登录')
  router.push('/login?session=expired')
})

let unsubscribeNewNotification = null
let unsubscribeExamCountdown = null
let unsubscribeExamPaused = null
let unsubscribeExamResumed = null
let unsubscribeExamEnded = null
let unsubscribeReconnected = null

onMounted(() => {
  if (localStorage.getItem('token') && !userStore.user) {
    userStore.loadUserInfo().catch(() => {})
  }

  unsubscribeNewNotification = ws.on('newNotification', (data) => {
    notificationCenterRef.value?.loadUnreadCount()
    if (data?.title) {
      ElNotification({
        title: data.title,
        message: data.content || '',
        type: 'info'
      })
    }
  })

  unsubscribeExamCountdown = ws.on('examCountdown', (data) => {
    ElMessage.info(data?.message || `考试倒计时提醒：剩余 ${data?.remainingMinutes ?? ''} 分钟`)
  })

  unsubscribeExamPaused = ws.on('examPaused', (data) => {
    ElNotification({
      title: '考试已暂停',
      message: data?.reason || '考试已被教师暂停',
      type: 'warning'
    })
  })

  unsubscribeExamResumed = ws.on('examResumed', (data) => {
    ElNotification({
      title: '考试已恢复',
      message: data?.message || '考试已恢复，请继续答题',
      type: 'success'
    })
  })

  unsubscribeExamEnded = ws.on('examEnded', (data) => {
    ElNotification({
      title: '考试已结束',
      message: data?.message || '考试已结束',
      type: 'error'
    })
  })

  unsubscribeReconnected = ws.on('reconnected', () => {
    notificationCenterRef.value?.loadUnreadCount()
  })
})

onUnmounted(() => {
  if (unsubscribeNewNotification) unsubscribeNewNotification()
  if (unsubscribeExamCountdown) unsubscribeExamCountdown()
  if (unsubscribeExamPaused) unsubscribeExamPaused()
  if (unsubscribeExamResumed) unsubscribeExamResumed()
  if (unsubscribeExamEnded) unsubscribeExamEnded()
  if (unsubscribeReconnected) unsubscribeReconnected()
})

const showBackButton = computed(() => {
  if (route.path === '/') return false
  if (route.path === '/login') return false
  return true
})

// 考试页面隐藏顶部导航栏和移动端底部导航
const isExamTaking = computed(() => {
  return route.name === 'ExamTaking'
})

const goBack = () => {
  router.back()
}

const getRoleType = (role) => {
  const map = {
    'SUPER_ADMIN': 'danger',
    'TEACHER': 'warning',
    'STUDENT': 'success'
  }
  return map[role] || 'info'
}

const getRoleLabel = (role) => {
  const map = {
    'SUPER_ADMIN': '超级管理员',
    'TEACHER': '教师',
    'STUDENT': '学生'
  }
  return map[role] || role
}

const logout = () => {
  ws.disconnect()
  userStore.logout()
  ElMessage.success('退出登录成功')
  router.push('/')
}

// 移动端底部导航项（根据角色动态生成）
const mobileNavItems = computed(() => {
  const role = userStore.user?.role
  const items = [
    { path: '/', label: '首页', icon: HomeFilled, matchPrefix: '/' }
  ]

  if (role === 'STUDENT') {
    items.push({ path: '/student', label: '学习', icon: Reading, matchPrefix: '/student' })
  } else if (role === 'TEACHER') {
    items.push({ path: '/teacher', label: '教学', icon: School, matchPrefix: '/teacher' })
  } else if (role === 'SUPER_ADMIN' || role === 'ADMIN') {
    items.push({ path: '/admin', label: '管理', icon: Setting, matchPrefix: '/admin' })
  }

  items.push(
    { path: '/notifications', label: '通知', icon: Bell, matchPrefix: '/notifications' },
    { path: '/profile', label: '我的', icon: User, matchPrefix: '/profile' }
  )

  return items
})

const isMobileNavActive = (item) => {
  const path = route.path
  if (item.matchPrefix === '/') {
    return path === '/'
  }
  return path.startsWith(item.matchPrefix)
}
</script>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--color-bg-secondary);
}

.topbar {
  background: linear-gradient(135deg, rgba(255, 255, 255, 0.88), rgba(241, 245, 249, 0.92));
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  box-shadow: var(--shadow-sm);
  border-bottom: 1px solid var(--color-border-lighter);
  padding: 0 var(--spacing-6);
  height: var(--topbar-height);
  display: flex;
  align-items: center;
  justify-content: space-between;
  position: sticky;
  top: 0;
  z-index: var(--z-sticky);
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
}

.back-button {
  color: var(--color-text-regular);
  transition: all var(--transition-fast);
}

.back-button:hover {
  color: var(--color-primary);
  background: var(--color-primary-light-9);
}

.brand {
  display: flex;
  align-items: center;
}

.brand-title {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  letter-spacing: -0.3px;
}

.brand-icon {
  color: var(--color-primary);
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
}

.user-pill {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  padding: 6px var(--spacing-3);
  background: var(--color-bg-secondary);
  border-radius: var(--radius-full);
  font-size: var(--font-size-base);
  border: 1px solid var(--color-border-lighter);
}

.user-name {
  color: var(--color-text-primary);
  font-weight: var(--font-weight-medium);
}

.user-dropdown {
  margin-left: var(--spacing-2);
}

.page {
  flex: 1;
  padding: var(--spacing-6);
  max-width: var(--page-max-width);
  margin: 0 auto;
  width: 100%;
}

.page.exam-page {
  padding: 0;
  max-width: none;
  margin: 0;
}

/* Page transition animations */
.fade-slide-enter-active,
.fade-slide-leave-active {
  transition: opacity 0.25s cubic-bezier(0.4, 0, 0.2, 1), transform 0.25s cubic-bezier(0.4, 0, 0.2, 1);
}

.fade-slide-enter-from {
  opacity: 0;
  transform: translateY(12px);
}

.fade-slide-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

/* Session warning dialog styles */
.session-warning-body {
  text-align: center;
  padding: 10px 0;
}

.session-warning-icon {
  margin-bottom: var(--spacing-4);
  color: var(--color-warning);
  animation: pulse-warning 2s ease-in-out infinite;
}

@keyframes pulse-warning {
  0%, 100% { transform: scale(1); opacity: 1; }
  50% { transform: scale(1.08); opacity: 0.85; }
}

.session-warning-text {
  font-size: var(--font-size-md);
  margin-bottom: var(--spacing-2);
  color: var(--color-text-primary);
}

.session-warning-countdown {
  font-size: var(--font-size-base);
  color: var(--color-text-secondary);
}

.session-warning-seconds {
  color: var(--color-warning);
  font-size: var(--font-size-lg);
}

/* Session warning dialog transition */
:deep(.session-warning-dialog) {
  transition: all var(--transition-base);
}

:deep(.session-warning-dialog .el-dialog) {
  animation: dialog-bounce-in 0.4s cubic-bezier(0.34, 1.56, 0.64, 1);
}

@keyframes dialog-bounce-in {
  0% {
    opacity: 0;
    transform: scale(0.85) translateY(20px);
  }
  100% {
    opacity: 1;
    transform: scale(1) translateY(0);
  }
}

/* 移动端底部导航栏 */
.mobile-bottom-nav {
  display: none;
}

@media (max-width: 768px) {
  .topbar {
    padding: 0 var(--spacing-3);
    height: 52px;
    background: linear-gradient(135deg, rgba(255, 255, 255, 0.92), rgba(241, 245, 249, 0.95));
    backdrop-filter: blur(16px);
    -webkit-backdrop-filter: blur(16px);
  }

  .brand-title {
    font-size: 15px;
  }

  .page {
    padding: var(--spacing-3);
    padding-bottom: 72px;
  }

  /* 移动端底部导航栏 */
  .mobile-bottom-nav {
    display: flex;
    position: fixed;
    bottom: 0;
    left: 0;
    right: 0;
    height: 56px;
    background: rgba(255, 255, 255, 0.94);
    backdrop-filter: blur(16px);
    -webkit-backdrop-filter: blur(16px);
    box-shadow: var(--shadow-sm);
    border-top: 1px solid var(--color-border-lighter);
    z-index: var(--z-sticky);
    justify-content: space-around;
    align-items: center;
    padding: 0 var(--spacing-2);
    padding-bottom: env(safe-area-inset-bottom, 0px);
  }

  .mobile-nav-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    min-width: 44px;
    min-height: 44px;
    padding: var(--spacing-1) 0;
    cursor: pointer;
    color: var(--color-text-secondary);
    transition: color 0.25s cubic-bezier(0.4, 0, 0.2, 1);
    -webkit-tap-highlight-color: transparent;
    position: relative;
  }

  .mobile-nav-item.active {
    color: var(--color-primary);
  }

  .mobile-nav-item.active::after {
    content: '';
    position: absolute;
    bottom: 2px;
    left: 50%;
    transform: translateX(-50%);
    width: 16px;
    height: 3px;
    border-radius: 2px;
    background: var(--gradient-primary);
    animation: nav-indicator-in 0.25s ease forwards;
  }

  @keyframes nav-indicator-in {
    from {
      width: 0;
      opacity: 0;
    }
    to {
      width: 16px;
      opacity: 1;
    }
  }

  .mobile-nav-label {
    font-size: 10px;
    margin-top: 2px;
    line-height: 1.2;
  }
}
</style>
