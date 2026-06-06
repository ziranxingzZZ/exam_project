<template>
  <div class="notification-page">
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" color="var(--color-primary)"><Bell /></el-icon>
          <div class="title-text">
            <h1>消息中心</h1>
            <p>查看所有消息通知和系统公告</p>
          </div>
        </div>
        <div class="header-actions">
          <el-button type="primary" @click="markAllRead" :disabled="unreadCount === 0">
            <el-icon><Check /></el-icon>全部已读
          </el-button>
          <el-button @click="loadData">
            <el-icon><Refresh /></el-icon>刷新
          </el-button>
        </div>
      </div>
    </div>

    <div class="page-content">
      <el-tabs v-model="activeTab" type="border-card">
        <el-tab-pane label="消息列表" name="messages">
          <div class="toolbar">
            <div class="toolbar-left">
              <el-select v-model="filterType" placeholder="消息类型" clearable style="width: 150px;">
                <el-option label="全部" value="" />
                <el-option label="系统通知" value="SYSTEM" />
                <el-option label="考试通知" value="EXAM" />
                <el-option label="作业通知" value="HOMEWORK" />
                <el-option label="成绩通知" value="GRADE" />
                <el-option label="预警通知" value="WARNING" />
              </el-select>
              <el-checkbox v-model="unreadOnly">仅显示未读</el-checkbox>
            </div>
            <div class="toolbar-right">
              <el-button type="danger" :disabled="selectedMessageIds.length === 0" @click="batchDelete">
                <el-icon><Delete /></el-icon>批量删除
              </el-button>
            </div>
          </div>

          <el-card shadow="never">
            <el-table :data="filteredMessages" stripe v-loading="loading" @selection-change="handleSelectionChange">
              <el-table-column type="selection" width="50" />
              <el-table-column label="状态" width="80">
                <template #default="scope">
                  <el-tag v-if="!scope.row.isRead" type="danger" effect="dark" size="small">未读</el-tag>
                  <el-tag v-else type="info" effect="light" size="small">已读</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="类型" width="100">
                <template #default="scope">
                  <el-tag :type="getTypeTagType(scope.row.type)" effect="light" size="small">
                    {{ getTypeLabel(scope.row.type) }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="title" label="标题" min-width="150" />
              <el-table-column prop="content" label="内容" min-width="250" show-overflow-tooltip />
              <el-table-column prop="createdAt" label="时间" width="180">
                <template #default="scope">
                  {{ formatDateTime(scope.row.createdAt) }}
                </template>
              </el-table-column>
              <el-table-column label="操作" width="150" fixed="right">
                <template #default="scope">
                  <el-button size="small" type="primary" link @click="viewMessage(scope.row)">查看</el-button>
                  <el-button size="small" type="danger" link @click="deleteMessage(scope.row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-tab-pane>

        <el-tab-pane label="系统公告" name="announcements">
          <div class="toolbar" v-if="isTeacherOrAdmin">
            <div class="toolbar-left">
              <el-button type="primary" @click="openCreateAnnouncement">
                <el-icon><Plus /></el-icon>新建公告
              </el-button>
            </div>
          </div>
          <el-card shadow="never">
            <div class="announcement-list">
              <div v-for="ann in announcements" :key="ann.id" class="announcement-item">
                <div class="announcement-header">
                  <el-tag :type="getAnnouncementTagType(ann.type)" effect="dark">
                    {{ getAnnouncementLabel(ann.type) }}
                  </el-tag>
                  <span class="announcement-title">{{ ann.title }}</span>
                  <span class="announcement-time">{{ formatDateTime(ann.publishedAt) }}</span>
                  <el-button v-if="currentRole !== 'STUDENT'" size="small" type="primary" link @click="editAnnouncement(ann)">编辑</el-button>
                </div>
                <div class="announcement-content">{{ ann.content }}</div>
              </div>
              <el-empty v-if="announcements.length === 0" description="暂无公告" />
            </div>
          </el-card>
        </el-tab-pane>

        <el-tab-pane v-if="isTeacherOrAdmin" label="发送班级通知" name="send-notification">
          <el-card shadow="never">
            <el-form :model="sendNotificationForm" label-width="100px">
              <el-form-item label="选择班级">
                <el-select v-model="sendNotificationForm.classIds" multiple placeholder="请选择班级" style="width: 100%;">
                  <el-option v-for="cls in classList" :key="cls.id" :label="cls.name" :value="cls.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="通知标题">
                <el-input v-model="sendNotificationForm.title" placeholder="请输入通知标题" />
              </el-form-item>
              <el-form-item label="通知内容">
                <el-input v-model="sendNotificationForm.content" type="textarea" :rows="6" placeholder="请输入通知内容" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" @click="sendClassNotification" :loading="sendNotificationSending">
                  发送
                </el-button>
              </el-form-item>
            </el-form>
          </el-card>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="messageDialogVisible" :title="currentMessage?.title" width="500px">
      <div class="message-detail">
        <div class="detail-row">
          <span class="label">类型：</span>
          <el-tag :type="getTypeTagType(currentMessage?.type)" effect="light">
            {{ getTypeLabel(currentMessage?.type) }}
          </el-tag>
        </div>
        <div class="detail-row">
          <span class="label">时间：</span>
          <span>{{ formatDateTime(currentMessage?.createdAt) }}</span>
        </div>
        <div class="detail-row">
          <span class="label">内容：</span>
          <p>{{ currentMessage?.content }}</p>
        </div>
      </div>
      <template #footer>
        <el-button v-if="currentMessage?.referenceType && currentMessage?.referenceId" type="primary" @click="goToReference">
          前往查看
        </el-button>
        <el-button @click="messageDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="announcementDialogVisible" title="编辑公告" width="500px">
      <el-form :model="announcementForm" label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="announcementForm.title" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="announcementForm.type" style="width: 100%;">
            <el-option label="通知" value="INFO" />
            <el-option label="警告" value="WARNING" />
            <el-option label="重要" value="IMPORTANT" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="announcementForm.content" type="textarea" :rows="4" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="announcementDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveAnnouncement">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="createAnnouncementDialogVisible" title="新建公告" width="500px">
      <el-form :model="createAnnouncementForm" label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="createAnnouncementForm.title" placeholder="请输入公告标题" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="createAnnouncementForm.type" style="width: 100%;">
            <el-option label="通知" value="INFO" />
            <el-option label="警告" value="WARNING" />
            <el-option label="重要" value="IMPORTANT" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="createAnnouncementForm.content" type="textarea" :rows="4" placeholder="请输入公告内容" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createAnnouncementDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveCreateAnnouncement" :loading="createAnnouncementSaving">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Bell, Check, Refresh, Delete, Plus } from '@element-plus/icons-vue'
import { notificationAPI, classAPI } from '../api'

import { useUserStore } from '../store/user'

const router = useRouter()
const userStore = useUserStore()
const activeTab = ref('messages')
const loading = ref(false)
const messages = ref([])
const announcements = ref([])
const unreadCount = ref(0)
const filterType = ref('')
const unreadOnly = ref(false)
const messageDialogVisible = ref(false)
const currentMessage = ref(null)
const selectedMessageIds = ref([])
const announcementDialogVisible = ref(false)
const announcementForm = ref({ id: null, title: '', type: 'INFO', content: '' })

const currentRole = computed(() => userStore.userRole || '')
const isTeacherOrAdmin = computed(() => currentRole.value === 'TEACHER' || currentRole.value === 'SUPER_ADMIN')

// 发送班级通知
const sendNotificationDialogVisible = ref(false)
const sendNotificationSending = ref(false)
const sendNotificationForm = ref({ classIds: [], title: '', content: '' })
const classList = ref([])

// 新建公告
const createAnnouncementDialogVisible = ref(false)
const createAnnouncementSaving = ref(false)
const createAnnouncementForm = ref({ title: '', type: 'INFO', content: '' })

onMounted(() => {
  loadData()
  if (isTeacherOrAdmin.value) {
    loadClassList()
  }
})

watch([filterType, unreadOnly], () => {
  loadData()
})

const filteredMessages = computed(() => {
  return messages.value
})

const loadData = async () => {
  loading.value = true
  try {
    const [msgRes, annRes, countRes] = await Promise.all([
      notificationAPI.getMessages(unreadOnly.value || undefined, filterType.value || undefined),
      notificationAPI.getAnnouncements(),
      notificationAPI.getUnreadCount()
    ])
    
    if (msgRes?.success) messages.value = msgRes.data || []
    if (annRes?.success) announcements.value = annRes.data || []
    if (countRes?.success) unreadCount.value = countRes.data?.count || 0
  } catch (error) {
    ElMessage.error('加载数据失败')
  } finally {
    loading.value = false
  }
}

const viewMessage = async (msg) => {
  currentMessage.value = msg
  messageDialogVisible.value = true
  
  if (!msg.isRead) {
    try {
      await notificationAPI.markAsRead(msg.id)
      msg.isRead = true
      unreadCount.value = Math.max(0, unreadCount.value - 1)
    } catch (error) {
      // 静默处理标记已读失败
    }
  }
}

const deleteMessage = async (msg) => {
  try {
    await ElMessageBox.confirm('确定删除此消息吗？', '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    
    await notificationAPI.deleteMessage(msg.id)
    messages.value = messages.value.filter(m => m.id !== msg.id)
    if (!msg.isRead) {
      unreadCount.value = Math.max(0, unreadCount.value - 1)
    }
    ElMessage.success('删除成功')
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败')
    }
  }
}

const markAllRead = async () => {
  try {
    await notificationAPI.markAllAsRead()
    messages.value.forEach(m => m.isRead = true)
    unreadCount.value = 0
    ElMessage.success('已全部标记为已读')
  } catch (error) {
    ElMessage.error('操作失败')
  }
}

const handleSelectionChange = (selection) => {
  selectedMessageIds.value = selection.map(item => item.id)
}

const batchDelete = async () => {
  try {
    await ElMessageBox.confirm(`确定删除选中的 ${selectedMessageIds.value.length} 条消息吗？`, '批量删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })

    await notificationAPI.batchDeleteMessages(selectedMessageIds.value)
    const deletedIds = new Set(selectedMessageIds.value)
    const deletedUnread = messages.value.filter(m => deletedIds.has(m.id) && !m.isRead).length
    messages.value = messages.value.filter(m => !deletedIds.has(m.id))
    unreadCount.value = Math.max(0, unreadCount.value - deletedUnread)
    selectedMessageIds.value = []
    ElMessage.success('批量删除成功')
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('批量删除失败')
    }
  }
}

const editAnnouncement = (ann) => {
  announcementForm.value = {
    id: ann.id,
    title: ann.title,
    type: ann.type,
    content: ann.content
  }
  announcementDialogVisible.value = true
}

const saveAnnouncement = async () => {
  try {
    const { id, ...data } = announcementForm.value
    await notificationAPI.updateAnnouncement(id, data)
    const idx = announcements.value.findIndex(a => a.id === id)
    if (idx !== -1) {
      announcements.value[idx] = { ...announcements.value[idx], ...data }
    }
    announcementDialogVisible.value = false
    ElMessage.success('公告更新成功')
  } catch (error) {
    ElMessage.error('更新公告失败')
  }
}

const goToReference = () => {
  if (!currentMessage.value) return

  const { referenceType, referenceId } = currentMessage.value
  messageDialogVisible.value = false

  if (referenceType === 'EXAM') {
    if (currentMessage.value.type === 'GRADE') {
      router.push(`/exam/${referenceId}/result`)
    } else {
      router.push(`/exam/${referenceId}`)
    }
  } else if (referenceType === 'HOMEWORK') {
    router.push(`/homework/${referenceId}`)
  }
}

const loadClassList = async () => {
  try {
    const response = await classAPI.list()
    if (response?.success) {
      classList.value = response.data || []
    }
  } catch (error) {
    // 静默处理班级列表加载失败
  }
}

const openSendNotification = () => {
  sendNotificationForm.value = { classIds: [], title: '', content: '' }
  sendNotificationDialogVisible.value = true
}

const sendClassNotification = async () => {
  const { classIds, title, content } = sendNotificationForm.value
  if (!classIds.length) {
    ElMessage.warning('请选择至少一个班级')
    return
  }
  if (!title.trim()) {
    ElMessage.warning('请输入通知标题')
    return
  }
  if (!content.trim()) {
    ElMessage.warning('请输入通知内容')
    return
  }
  sendNotificationSending.value = true
  try {
    await notificationAPI.sendToClasses({ classIds, title, content })
    ElMessage.success('班级通知发送成功')
    sendNotificationDialogVisible.value = false
    loadData()
  } catch (error) {
    ElMessage.error(error.message || '发送班级通知失败')
  } finally {
    sendNotificationSending.value = false
  }
}

const openCreateAnnouncement = () => {
  createAnnouncementForm.value = { title: '', type: 'INFO', content: '' }
  createAnnouncementDialogVisible.value = true
}

const saveCreateAnnouncement = async () => {
  const { title, type, content } = createAnnouncementForm.value
  if (!title.trim()) {
    ElMessage.warning('请输入公告标题')
    return
  }
  if (!content.trim()) {
    ElMessage.warning('请输入公告内容')
    return
  }
  createAnnouncementSaving.value = true
  try {
    await notificationAPI.createAnnouncement({ title, type, content })
    ElMessage.success('公告创建成功')
    createAnnouncementDialogVisible.value = false
    const annRes = await notificationAPI.getAnnouncements()
    if (annRes?.success) announcements.value = annRes.data || []
  } catch (error) {
    ElMessage.error(error.message || '创建公告失败')
  } finally {
    createAnnouncementSaving.value = false
  }
}

const getTypeTagType = (type) => {
  const map = {
    'SYSTEM': 'info',
    'EXAM': 'primary',
    'HOMEWORK': 'warning',
    'GRADE': 'success',
    'WARNING': 'danger'
  }
  return map[type] || 'info'
}

const getTypeLabel = (type) => {
  const map = {
    'SYSTEM': '系统',
    'EXAM': '考试',
    'HOMEWORK': '作业',
    'GRADE': '成绩',
    'WARNING': '预警'
  }
  return map[type] || type
}

const getAnnouncementTagType = (type) => {
  const map = {
    'INFO': 'primary',
    'WARNING': 'warning',
    'IMPORTANT': 'danger'
  }
  return map[type] || 'primary'
}

const getAnnouncementLabel = (type) => {
  const map = {
    'INFO': '通知',
    'WARNING': '警告',
    'IMPORTANT': '重要'
  }
  return map[type] || '通知'
}

const formatDateTime = (dateStr) => {
  if (!dateStr) return '-'
  let date
  if (Array.isArray(dateStr)) {
    // 处理数组格式的日期，如 [2026, 6, 5, 10, 30, 0]
    const [year, month, day, hour = 0, minute = 0, second = 0] = dateStr
    date = new Date(year, month - 1, day, hour, minute, second)
  } else {
    date = new Date(dateStr)
  }
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  })
}
</script>

<style scoped>
.notification-page {
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

.page-header {
  background: var(--gradient-header);
  padding: var(--spacing-10) var(--spacing-5);
  color: var(--color-bg-primary);
}

.header-content {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-title {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
}

.title-text h1 {
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-bold);
  margin: 0 0 var(--spacing-1) 0;
}

.title-text p {
  font-size: var(--font-size-base);
  color: rgba(255, 255, 255, 0.7);
  margin: 0;
}

.header-actions {
  display: flex;
  gap: var(--spacing-2);
}

.page-content {
  max-width: 1200px;
  margin: 0 auto;
  padding: var(--spacing-6) var(--spacing-5);
}

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-4);
}

.toolbar-left {
  display: flex;
  gap: var(--spacing-4);
  align-items: center;
}

.toolbar-right {
  display: flex;
  gap: var(--spacing-2);
  align-items: center;
}

.announcement-list {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-4);
}

.announcement-item {
  padding: var(--spacing-4);
  border: 1px solid var(--color-border-lighter);
  border-radius: var(--radius-md);
  background: var(--color-bg-primary);
  transition: box-shadow var(--transition-base);
}

.announcement-item:hover {
  box-shadow: var(--shadow-md);
}

.announcement-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
  margin-bottom: var(--spacing-2);
}

.announcement-title {
  font-weight: var(--font-weight-semibold);
  font-size: var(--font-size-md);
  color: var(--color-text-primary);
}

.announcement-time {
  margin-left: auto;
  font-size: var(--font-size-sm);
  color: var(--color-text-placeholder);
}

.announcement-content {
  font-size: var(--font-size-base);
  color: var(--color-text-regular);
  line-height: 1.6;
}

.message-detail {
  padding: var(--spacing-2) 0;
}

.detail-row {
  display: flex;
  margin-bottom: var(--spacing-3);
}

.detail-row .label {
  width: 60px;
  color: var(--color-text-placeholder);
}

.detail-row p {
  margin: 0;
  flex: 1;
}
</style>
