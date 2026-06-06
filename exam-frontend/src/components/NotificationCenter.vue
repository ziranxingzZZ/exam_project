<template>
  <el-popover
    placement="bottom"
    :width="400"
    trigger="click"
    v-model:visible="popoverVisible"
  >
    <template #reference>
      <el-badge :value="unreadCount" :hidden="unreadCount === 0" :max="99">
        <el-button :icon="Bell" circle />
      </el-badge>
    </template>

    <div class="notification-popover">
      <div class="notification-header">
        <span class="title">消息通知</span>
        <el-button type="primary" link size="small" @click="handleMarkAllRead" :disabled="unreadCount === 0">
          全部已读
        </el-button>
      </div>

      <el-tabs v-model="activeTab" size="small">
        <el-tab-pane label="消息" name="messages">
          <div class="message-list" v-loading="loading">
            <template v-if="messages.length > 0">
              <div
                v-for="msg in messages.slice(0, 8)"
                :key="msg.id"
                class="message-item"
                :class="{ unread: !msg.isRead }"
                @click="handleMessageClick(msg)"
              >
                <div class="message-icon">
                  <el-icon :size="20" :color="getTypeColor(msg.type)">
                    <component :is="getTypeIcon(msg.type)" />
                  </el-icon>
                </div>
                <div class="message-content">
                  <div class="message-title">{{ msg.title }}</div>
                  <div class="message-text">{{ msg.content }}</div>
                  <div class="message-time">{{ formatTime(msg.createdAt) }}</div>
                </div>
              </div>
            </template>
            <el-empty v-else description="暂无消息" :image-size="60" />
          </div>
        </el-tab-pane>
        <el-tab-pane label="公告" name="announcements">
          <div class="message-list">
            <template v-if="announcements.length > 0">
              <div
                v-for="ann in announcements.slice(0, 8)"
                :key="ann.id"
                class="message-item"
              >
                <div class="message-icon">
                  <el-icon :size="20" :color="getAnnouncementColor(ann.type)">
                    <component :is="getAnnouncementIcon(ann.type)" />
                  </el-icon>
                </div>
                <div class="message-content">
                  <div class="message-title">{{ ann.title }}</div>
                  <div class="message-text">{{ ann.content }}</div>
                  <div class="message-time">{{ formatTime(ann.publishedAt) }}</div>
                </div>
              </div>
            </template>
            <el-empty v-else description="暂无公告" :image-size="60" />
          </div>
        </el-tab-pane>
      </el-tabs>

      <div class="notification-footer">
        <el-button type="primary" link @click="goToNotifications">查看全部</el-button>
      </div>
    </div>
  </el-popover>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell, Document, Warning, Timer, Trophy, InfoFilled } from '@element-plus/icons-vue'
import { notificationAPI } from '../api'

const router = useRouter()
const popoverVisible = ref(false)
const activeTab = ref('messages')
const loading = ref(false)
const messages = ref([])
const announcements = ref([])
const unreadCount = ref(0)

let pollInterval = null

watch(popoverVisible, (newVal) => {
  if (newVal) {
    loadData()
  }
})

onMounted(() => {
  loadData()
  pollInterval = setInterval(() => {
    loadUnreadCount()
    loadMessages()
  }, 30000)
})

onUnmounted(() => {
  if (pollInterval) {
    clearInterval(pollInterval)
  }
})

const loadData = async () => {
  await Promise.all([
    loadMessages(),
    loadAnnouncements(),
    loadUnreadCount()
  ])
}

const loadMessages = async () => {
  loading.value = true
  try {
    const response = await notificationAPI.getMessages()
    if (response?.success) {
      messages.value = response.data || []
    }
  } catch (error) {
    // 静默处理消息加载失败
  } finally {
    loading.value = false
  }
}

const loadAnnouncements = async () => {
  try {
    const response = await notificationAPI.getAnnouncements()
    if (response?.success) {
      announcements.value = response.data || []
    }
  } catch (error) {
    // 静默处理公告加载失败
  }
}

const loadUnreadCount = async () => {
  try {
    const response = await notificationAPI.getUnreadCount()
    if (response?.success) {
      unreadCount.value = response.data?.count || 0
    }
  } catch (error) {
    // 静默处理未读数加载失败
  }
}

const handleMessageClick = async (msg) => {
  if (!msg.isRead) {
    try {
      await notificationAPI.markAsRead(msg.id)
      msg.isRead = true
      unreadCount.value = Math.max(0, unreadCount.value - 1)
    } catch (error) {
      // 静默处理标记已读失败
    }
  }

  if (msg.referenceType && msg.referenceId) {
    if (msg.referenceType === 'EXAM') {
      if (msg.type === 'GRADE') {
        router.push(`/exam/${msg.referenceId}/result`)
      } else {
        router.push(`/exam/${msg.referenceId}`)
      }
    } else if (msg.referenceType === 'HOMEWORK') {
      router.push(`/homework/${msg.referenceId}`)
    }
  }

  popoverVisible.value = false
}

const handleMarkAllRead = async () => {
  try {
    await notificationAPI.markAllAsRead()
    messages.value.forEach(m => m.isRead = true)
    unreadCount.value = 0
    ElMessage.success('已全部标记为已读')
  } catch (error) {
    ElMessage.error('操作失败')
  }
}

const goToNotifications = () => {
  popoverVisible.value = false
  router.push('/notifications')
}

const getTypeIcon = (type) => {
  const map = {
    'SYSTEM': InfoFilled,
    'EXAM': Timer,
    'HOMEWORK': Document,
    'GRADE': Trophy,
    'WARNING': Warning
  }
  return map[type] || Document
}

const getTypeColor = (type) => {
  const map = {
    'SYSTEM': 'var(--color-text-secondary)',
    'EXAM': 'var(--color-primary)',
    'HOMEWORK': 'var(--color-warning)',
    'GRADE': 'var(--color-success)',
    'WARNING': 'var(--color-danger)'
  }
  return map[type] || 'var(--color-primary)'
}

const getAnnouncementIcon = (type) => {
  const map = {
    'INFO': InfoFilled,
    'WARNING': Warning,
    'IMPORTANT': Document
  }
  return map[type] || Document
}

const getAnnouncementColor = (type) => {
  const map = {
    'INFO': 'var(--color-primary)',
    'WARNING': 'var(--color-warning)',
    'IMPORTANT': 'var(--color-danger)'
  }
  return map[type] || 'var(--color-primary)'
}

const formatTime = (dateStr) => {
  if (!dateStr) return ''
  const date = new Date(dateStr)
  const now = new Date()
  const diff = now - date

  if (diff < 60000) return '刚刚'
  if (diff < 3600000) return Math.floor(diff / 60000) + '分钟前'
  if (diff < 86400000) return Math.floor(diff / 3600000) + '小时前'
  return date.toLocaleDateString('zh-CN')
}

defineExpose({
  loadUnreadCount
})
</script>

<style scoped>
.notification-popover {
  max-height: 400px;
}

.notification-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: var(--spacing-3);
  border-bottom: 1px solid var(--color-border-light);
  margin-bottom: var(--spacing-3);
}

.notification-header .title {
  font-weight: var(--font-weight-semibold);
  font-size: var(--font-size-md);
}

.message-list {
  max-height: 280px;
  overflow-y: auto;
}

.message-item {
  display: flex;
  gap: var(--spacing-3);
  padding: var(--spacing-3);
  border-radius: var(--radius-sm);
  cursor: pointer;
  transition: background var(--transition-fast);
}

.message-item:hover {
  background: var(--color-bg-secondary);
}

.message-item.unread {
  background: var(--color-primary-light-9);
}

.message-item.unread:hover {
  background: var(--color-primary-light-7);
}

.message-icon {
  flex-shrink: 0;
}

.message-content {
  flex: 1;
  min-width: 0;
}

.message-title {
  font-weight: var(--font-weight-medium);
  font-size: var(--font-size-sm);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-1);
}

.message-text {
  font-size: var(--font-size-xs);
  color: var(--color-text-regular);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-bottom: var(--spacing-1);
}

.message-time {
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
}

.notification-footer {
  text-align: center;
  padding-top: var(--spacing-3);
  border-top: 1px solid var(--color-border-light);
  margin-top: var(--spacing-3);
}
</style>
