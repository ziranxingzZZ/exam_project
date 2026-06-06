<template>
  <div class="profile-page">
    <el-card>
      <el-tabs v-model="activeTab" class="profile-tabs">
        <!-- Tab 1: 个人信息 -->
        <el-tab-pane label="个人信息" name="info">
          <el-row :gutter="20">
            <el-col :span="8">
              <div class="avatar-block">
                <el-avatar
                  :size="120"
                  :src="profile.avatar || defaultAvatar"
                  @error="onAvatarError"
                />
                <div class="avatar-actions">
                  <el-upload
                    :show-file-list="false"
                    :auto-upload="false"
                    accept="image/jpeg,image/png,image/gif,image/webp"
                    :on-change="handleAvatarChange"
                  >
                    <el-button type="primary" :loading="avatarLoading">更换头像</el-button>
                  </el-upload>
                  <el-button
                    v-if="profile.avatar"
                    type="danger"
                    plain
                    :loading="avatarLoading"
                    @click="handleRemoveAvatar"
                  >移除头像</el-button>
                </div>
                <div class="avatar-hint">支持 jpg/png/gif/webp，最大 2MB</div>
              </div>
            </el-col>
            <el-col :span="16">
              <el-form
                :model="form"
                :rules="formRules"
                ref="formRef"
                label-width="100px"
                @submit.prevent="handleUpdate"
              >
                <el-form-item label="用户名">
                  <el-input :model-value="profile.username" disabled />
                </el-form-item>
                <el-form-item label="角色">
                  <el-tag>{{ roleLabel }}</el-tag>
                </el-form-item>
                <el-form-item label="姓名">
                  <el-input v-model="form.realName" placeholder="请输入真实姓名" />
                </el-form-item>
                <el-form-item label="学号/工号">
                  <el-input v-model="form.studentNumber" placeholder="请输入学号或工号" />
                </el-form-item>
                <el-form-item label="邮箱" prop="email">
                  <el-input v-model="form.email" placeholder="请输入邮箱" />
                </el-form-item>
                <el-form-item label="手机号" prop="phone">
                  <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="11" />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" :loading="loading" @click="handleUpdate">保存</el-button>
                  <el-button @click="resetForm">重置</el-button>
                </el-form-item>
              </el-form>
            </el-col>
          </el-row>
        </el-tab-pane>

        <!-- Tab 2: 账号安全 -->
        <el-tab-pane label="账号安全" name="security">
          <el-form
            :model="passwordForm"
            :rules="passwordRules"
            ref="passwordFormRef"
            label-width="120px"
            style="max-width: 520px"
            @submit.prevent="handleChangePassword"
          >
            <el-form-item label="当前密码" prop="oldPassword">
              <el-input v-model="passwordForm.oldPassword" type="password" show-password />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input v-model="passwordForm.newPassword" type="password" show-password />
              <div class="pwd-strength">
                强度：
                <span :class="['s-' + passwordStrength]">{{ passwordStrengthLabel }}</span>
                <span class="pwd-hint">（至少 8 位，包含字母与数字，避免连续 / 重复字符）</span>
              </div>
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="passwordForm.confirmPassword" type="password" show-password />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="passwordLoading" @click="handleChangePassword">修改密码</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- Tab 3: 偏好设置 -->
        <el-tab-pane label="偏好设置" name="preferences">
          <el-form
            :model="prefForm"
            label-width="140px"
            style="max-width: 640px"
            v-loading="prefLoading"
          >
            <el-divider content-position="left">界面外观</el-divider>
            <el-form-item label="主题">
              <el-radio-group v-model="prefForm.theme">
                <el-radio-button label="light">浅色</el-radio-button>
                <el-radio-button label="dark">深色</el-radio-button>
                <el-radio-button label="auto">跟随系统</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="语言">
              <el-select v-model="prefForm.language" style="width: 220px">
                <el-option label="简体中文" value="zh-CN" />
                <el-option label="English" value="en-US" />
              </el-select>
            </el-form-item>
            <el-form-item label="字体大小">
              <el-radio-group v-model="prefForm.fontSize">
                <el-radio-button label="small">小</el-radio-button>
                <el-radio-button label="medium">中</el-radio-button>
                <el-radio-button label="large">大</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="时区">
              <el-input v-model="prefForm.timezone" style="width: 220px" />
            </el-form-item>

            <el-divider content-position="left">代码编辑器</el-divider>
            <el-form-item label="编辑器主题">
              <el-select v-model="prefForm.editorTheme" style="width: 220px">
                <el-option label="Visual Studio (浅色)" value="vs" />
                <el-option label="Visual Studio Dark" value="vs-dark" />
                <el-option label="High Contrast" value="hc-black" />
              </el-select>
            </el-form-item>
            <el-form-item label="编辑器字号">
              <el-input-number v-model="prefForm.editorFontSize" :min="10" :max="24" />
            </el-form-item>
            <el-form-item label="Tab 宽度">
              <el-input-number v-model="prefForm.editorTabSize" :min="2" :max="8" />
            </el-form-item>
            <el-form-item label="首选语言">
              <el-input-number v-model="prefForm.preferredLanguageId" :min="1" :max="200" />
            </el-form-item>

            <el-divider content-position="left">消息通知</el-divider>
            <el-form-item label="邮件通知">
              <el-switch v-model="prefForm.notifyEmailBool" />
            </el-form-item>
            <el-form-item label="站内消息">
              <el-switch v-model="prefForm.notifyInappBool" />
            </el-form-item>
            <el-form-item label="考试提醒">
              <el-switch v-model="prefForm.notifyExamBool" />
            </el-form-item>
            <el-form-item label="作业提醒">
              <el-switch v-model="prefForm.notifyHomeworkBool" />
            </el-form-item>
            <el-form-item label="系统通知">
              <el-switch v-model="prefForm.notifySystemBool" />
            </el-form-item>

            <el-form-item>
              <el-button type="primary" :loading="prefSaving" @click="handleSavePreferences">保存偏好</el-button>
              <el-button @click="loadPreferences">重置</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- Tab 4: 隐私设置 -->
        <el-tab-pane label="隐私设置" name="privacy">
          <el-form
            :model="privacyForm"
            label-width="200px"
            style="max-width: 640px"
            v-loading="privacyLoading"
          >
            <el-divider content-position="left">个人资料可见性</el-divider>
            <el-form-item label="资料对谁可见">
              <el-radio-group v-model="privacyForm.profileVisibility">
                <el-radio-button label="public">所有人</el-radio-button>
                <el-radio-button label="classmates">仅同班同学</el-radio-button>
                <el-radio-button label="teachers">仅教师</el-radio-button>
                <el-radio-button label="private">仅自己</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="是否允许被搜索">
              <el-switch v-model="privacyForm.allowSearchBool" />
            </el-form-item>
            <el-form-item label="是否允许私信">
              <el-switch v-model="privacyForm.allowDirectMessageBool" />
            </el-form-item>
            <el-form-item label="显示在线状态">
              <el-switch v-model="privacyForm.showOnlineStatusBool" />
            </el-form-item>

            <el-divider content-position="left">个人字段公开</el-divider>
            <el-form-item label="显示真实姓名">
              <el-switch v-model="privacyForm.showRealNameBool" />
            </el-form-item>
            <el-form-item label="显示邮箱">
              <el-switch v-model="privacyForm.showEmailBool" />
            </el-form-item>
            <el-form-item label="显示手机号">
              <el-switch v-model="privacyForm.showPhoneBool" />
            </el-form-item>
            <el-form-item label="显示学号/工号">
              <el-switch v-model="privacyForm.showStudentNumberBool" />
            </el-form-item>
            <el-form-item label="显示学习数据（做题记录等）">
              <el-switch v-model="privacyForm.showLearningDataBool" />
            </el-form-item>

            <el-form-item>
              <el-button type="primary" :loading="privacySaving" @click="handleSavePrivacy">保存设置</el-button>
              <el-button @click="loadPrivacy">重置</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- Tab 5: 历史记录 / 设备管理 -->
        <el-tab-pane label="历史与设备" name="history">
          <div class="history-toolbar">
            <span class="history-tip">仅展示当前账号最近的登录记录，最多 100 条</span>
            <el-button type="danger" plain :loading="kickoutLoading" @click="handleKickout">
              踢出其它设备
            </el-button>
          </div>
          <el-table
            :data="loginHistory"
            v-loading="historyLoading"
            stripe
            border
            empty-text="暂无登录记录"
            style="margin-top: 12px"
          >
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="ipAddress" label="IP 地址" min-width="120" />
            <el-table-column prop="userAgent" label="浏览器/客户端" min-width="280" show-overflow-tooltip />
            <el-table-column prop="loginStatus" label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="row.loginStatus === 1 ? 'success' : 'danger'" size="small">
                  {{ row.loginStatus === 1 ? '成功' : '失败' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="failureReason" label="失败原因" min-width="140" show-overflow-tooltip />
            <el-table-column prop="createdAt" label="登录时间" width="180">
              <template #default="{ row }">
                {{ formatDateTime(row.createdAt) }}
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { userAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../store/user'

const userStore = useUserStore()
const activeTab = ref('info')
const profile = ref({})
const loading = ref(false)
const passwordLoading = ref(false)
const avatarLoading = ref(false)
const prefLoading = ref(false)
const prefSaving = ref(false)
const privacyLoading = ref(false)
const privacySaving = ref(false)
const historyLoading = ref(false)
const kickoutLoading = ref(false)
const loginHistory = ref([])
const defaultAvatar = 'data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCAxMDAgMTAwIj48Y2lyY2xlIGN4PSI1MCIgY3k9IjUwIiByPSI1MCIgZmlsbD0iI2VlZWVlZSIvPjx0ZXh0IHg9IjUwIiB5PSI1NSIgZm9udC1zaXplPSI0MCIgdGV4dC1hbmNob3I9Im1pZGRsZSIgZmlsbD0iIzk5OTk5OSI+VVM8L3RleHQ+PC9zdmc+'

const roleLabel = computed(() => {
  const map = { SUPER_ADMIN: '超级管理员', ADMIN: '管理员', TEACHER: '教师', STUDENT: '学生' }
  return map[profile.value.role] || profile.value.role
})

// 个人信息表单
const form = reactive({ realName: '', studentNumber: '', email: '', phone: '' })
const formRef = ref(null)
const formRules = reactive({
  email: [
    { type: 'email', message: '请输入正确的邮箱格式', trigger: 'blur' }
  ],
  phone: [
    { pattern: /^$|^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' }
  ]
})

// 密码表单
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const passwordFormRef = ref(null)
const passwordRules = reactive({
  oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, message: '密码长度至少 8 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, cb) => {
        if (value !== passwordForm.newPassword) cb(new Error('两次密码不一致'))
        else cb()
      },
      trigger: 'blur'
    }
  ]
})

const passwordStrength = computed(() => {
  const p = passwordForm.newPassword || ''
  if (!p) return 0
  if (p.length < 6) return 1
  let score = 0
  if (/[a-z]/.test(p)) score++
  if (/[A-Z]/.test(p)) score++
  if (/\d/.test(p)) score++
  if (/[^A-Za-z0-9]/.test(p)) score++
  if (p.length >= 10) score++
  if (score <= 2) return 2
  if (score <= 3) return 3
  return 4
})
const passwordStrengthLabel = computed(() => ['', '极弱', '弱', '中', '强'][passwordStrength.value])

// 偏好表单（用 Boolean 适配 Switch，提交时转换为 0/1）
const prefForm = reactive({
  theme: 'light',
  language: 'zh-CN',
  fontSize: 'medium',
  editorTheme: 'vs',
  editorFontSize: 14,
  editorTabSize: 4,
  notifyEmailBool: true,
  notifyInappBool: true,
  notifyExamBool: true,
  notifyHomeworkBool: true,
  notifySystemBool: true,
  preferredLanguageId: 62,
  timezone: 'Asia/Shanghai'
})

// 隐私表单
const privacyForm = reactive({
  profileVisibility: 'classmates',
  showRealNameBool: true,
  showEmailBool: false,
  showPhoneBool: false,
  showStudentNumberBool: true,
  showLearningDataBool: true,
  showOnlineStatusBool: false,
  allowDirectMessageBool: true,
  allowSearchBool: true
})

// 工具
const toBool = (v) => v === 1 || v === true
const toInt = (b) => (b ? 1 : 0)
const formatDateTime = (v) => {
  if (!v) return '-'
  if (Array.isArray(v)) {
    const [y, m, d, h, mi, s] = v
    const pad = (n) => String(n).padStart(2, '0')
    return `${y}-${pad(m)}-${pad(d)} ${pad(h)}:${pad(mi)}:${pad(s)}`
  }
  return String(v)
}

const onAvatarError = () => {
  // 头像加载失败时回退到默认 SVG
  profile.value.avatar = ''
}

// 加载个人信息
const loadProfile = async () => {
  try {
    const res = await userAPI.getMe()
    profile.value = res.data || {}
    form.realName = res.data?.realName || ''
    form.studentNumber = res.data?.studentNumber || ''
    form.email = res.data?.email || ''
    form.phone = res.data?.phone || ''
  } catch (e) {
    ElMessage.error('加载个人信息失败：' + (e.data?.message || e.message))
  }
}

const resetForm = () => {
  form.realName = profile.value.realName || ''
  form.studentNumber = profile.value.studentNumber || ''
  form.email = profile.value.email || ''
  form.phone = profile.value.phone || ''
}

const handleUpdate = async () => {
  if (formRef.value) {
    try { await formRef.value.validate() } catch { return }
  }
  loading.value = true
  try {
    const res = await userAPI.updateMe({
      realName: form.realName,
      studentNumber: form.studentNumber,
      email: form.email,
      phone: form.phone
    })
    profile.value = res.data || profile.value
    ElMessage.success('个人信息已更新')
  } catch (e) {
    ElMessage.error('更新失败：' + (e.data?.message || e.message))
  } finally {
    loading.value = false
  }
}

// 头像
const handleAvatarChange = async (uploadFile) => {
  const file = uploadFile?.raw
  if (!file) return
  if (file.size > 2 * 1024 * 1024) {
    ElMessage.error('头像大小不能超过 2MB')
    return
  }
  const allowed = ['image/jpeg', 'image/png', 'image/gif', 'image/webp']
  if (!allowed.includes(file.type)) {
    ElMessage.error('头像格式仅支持 jpeg/png/gif/webp')
    return
  }
  avatarLoading.value = true
  try {
    const dataUrl = await fileToDataUrl(file)
    const res = await userAPI.uploadAvatar(dataUrl)
    profile.value = res.data || profile.value
    ElMessage.success('头像已更新')
  } catch (e) {
    ElMessage.error('头像上传失败：' + (e.data?.message || e.message))
  } finally {
    avatarLoading.value = false
  }
}
const fileToDataUrl = (file) =>
  new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(reader.result)
    reader.onerror = () => reject(reader.error)
    reader.readAsDataURL(file)
  })
const handleRemoveAvatar = async () => {
  try {
    await ElMessageBox.confirm('确定要移除当前头像吗？', '确认', { type: 'warning' })
  } catch { return }
  avatarLoading.value = true
  try {
    const res = await userAPI.removeAvatar()
    profile.value = res.data || profile.value
    ElMessage.success('头像已移除')
  } catch (e) {
    ElMessage.error('移除失败：' + (e.data?.message || e.message))
  } finally {
    avatarLoading.value = false
  }
}

// 密码
const handleChangePassword = async () => {
  if (passwordFormRef.value) {
    try { await passwordFormRef.value.validate() } catch { return }
  }
  passwordLoading.value = true
  try {
    await userAPI.changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码修改成功，请使用新密码重新登录')
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
    setTimeout(() => userStore.logout(), 1200)
  } catch (e) {
    ElMessage.error('修改失败：' + (e.data?.message || e.message))
  } finally {
    passwordLoading.value = false
  }
}

// 偏好
const loadPreferences = async () => {
  prefLoading.value = true
  try {
    const res = await userAPI.getPreferences()
    const d = res.data || {}
    Object.assign(prefForm, {
      theme: d.theme || 'light',
      language: d.language || 'zh-CN',
      fontSize: d.fontSize || 'medium',
      editorTheme: d.editorTheme || 'vs',
      editorFontSize: d.editorFontSize ?? 14,
      editorTabSize: d.editorTabSize ?? 4,
      notifyEmailBool: toBool(d.notifyEmail),
      notifyInappBool: toBool(d.notifyInapp),
      notifyExamBool: toBool(d.notifyExam),
      notifyHomeworkBool: toBool(d.notifyHomework),
      notifySystemBool: toBool(d.notifySystem),
      preferredLanguageId: d.preferredLanguageId ?? 62,
      timezone: d.timezone || 'Asia/Shanghai'
    })
  } catch (e) {
    ElMessage.error('加载偏好失败：' + (e.data?.message || e.message))
  } finally {
    prefLoading.value = false
  }
}
const handleSavePreferences = async () => {
  prefSaving.value = true
  try {
    await userAPI.updatePreferences({
      theme: prefForm.theme,
      language: prefForm.language,
      fontSize: prefForm.fontSize,
      editorTheme: prefForm.editorTheme,
      editorFontSize: prefForm.editorFontSize,
      editorTabSize: prefForm.editorTabSize,
      notifyEmail: toInt(prefForm.notifyEmailBool),
      notifyInapp: toInt(prefForm.notifyInappBool),
      notifyExam: toInt(prefForm.notifyExamBool),
      notifyHomework: toInt(prefForm.notifyHomeworkBool),
      notifySystem: toInt(prefForm.notifySystemBool),
      preferredLanguageId: prefForm.preferredLanguageId,
      timezone: prefForm.timezone
    })
    ElMessage.success('偏好已保存')
  } catch (e) {
    ElMessage.error('保存失败：' + (e.data?.message || e.message))
  } finally {
    prefSaving.value = false
  }
}

// 隐私
const loadPrivacy = async () => {
  privacyLoading.value = true
  try {
    const res = await userAPI.getPrivacy()
    const d = res.data || {}
    Object.assign(privacyForm, {
      profileVisibility: d.profileVisibility || 'classmates',
      showRealNameBool: toBool(d.showRealName),
      showEmailBool: toBool(d.showEmail),
      showPhoneBool: toBool(d.showPhone),
      showStudentNumberBool: toBool(d.showStudentNumber),
      showLearningDataBool: toBool(d.showLearningData),
      showOnlineStatusBool: toBool(d.showOnlineStatus),
      allowDirectMessageBool: toBool(d.allowDirectMessage),
      allowSearchBool: toBool(d.allowSearch)
    })
  } catch (e) {
    ElMessage.error('加载隐私设置失败：' + (e.data?.message || e.message))
  } finally {
    privacyLoading.value = false
  }
}
const handleSavePrivacy = async () => {
  privacySaving.value = true
  try {
    await userAPI.updatePrivacy({
      profileVisibility: privacyForm.profileVisibility,
      showRealName: toInt(privacyForm.showRealNameBool),
      showEmail: toInt(privacyForm.showEmailBool),
      showPhone: toInt(privacyForm.showPhoneBool),
      showStudentNumber: toInt(privacyForm.showStudentNumberBool),
      showLearningData: toInt(privacyForm.showLearningDataBool),
      showOnlineStatus: toInt(privacyForm.showOnlineStatusBool),
      allowDirectMessage: toInt(privacyForm.allowDirectMessageBool),
      allowSearch: toInt(privacyForm.allowSearchBool)
    })
    ElMessage.success('隐私设置已保存')
  } catch (e) {
    ElMessage.error('保存失败：' + (e.data?.message || e.message))
  } finally {
    privacySaving.value = false
  }
}

// 历史 / 设备
const loadLoginHistory = async () => {
  historyLoading.value = true
  try {
    const res = await userAPI.getLoginHistory(50)
    loginHistory.value = res.data || []
  } catch (e) {
    ElMessage.error('加载登录历史失败：' + (e.data?.message || e.message))
  } finally {
    historyLoading.value = false
  }
}
const handleKickout = async () => {
  try {
    await ElMessageBox.confirm(
      '将强制使所有其它设备的会话失效。\n本操作后当前会话也会失效，需要重新登录。',
      '踢出其它设备',
      { type: 'warning', confirmButtonText: '确认踢出' }
    )
  } catch { return }
  kickoutLoading.value = true
  try {
    await userAPI.kickoutOtherDevices()
    ElMessage.success('已发起踢出，请重新登录')
    setTimeout(() => userStore.logout(), 1200)
  } catch (e) {
    ElMessage.error('操作失败：' + (e.data?.message || e.message))
  } finally {
    kickoutLoading.value = false
  }
}

// 切换 Tab 时按需懒加载
watch(activeTab, (t) => {
  if (t === 'preferences' && !prefForm._loaded) {
    prefForm._loaded = true
    loadPreferences()
  } else if (t === 'preferences' && !prefLoading.value) {
    loadPreferences()
  }
  if (t === 'privacy' && !privacyForm._loaded) {
    privacyForm._loaded = true
    loadPrivacy()
  }
  if (t === 'history' && !loginHistory.value.length) {
    loadLoginHistory()
  }
})

onMounted(() => {
  loadProfile()
})
</script>

<style scoped>
.profile-page {
  padding: var(--spacing-5);
  max-width: 1200px;
}
.profile-tabs {
  min-height: 480px;
}
.avatar-block {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  padding: 24px 0;
}
.avatar-actions {
  display: flex;
  gap: 8px;
}
.avatar-hint {
  font-size: 12px;
  color: var(--text-secondary, #909399);
}
.pwd-strength {
  font-size: 12px;
  margin-top: 4px;
  color: var(--text-secondary, #909399);
}
.pwd-strength .s-0 { color: #c0c4cc; }
.pwd-strength .s-1 { color: #f56c6c; }
.pwd-strength .s-2 { color: #e6a23c; }
.pwd-strength .s-3 { color: #67c23a; }
.pwd-strength .s-4 { color: #409eff; font-weight: 600; }
.pwd-hint { color: #c0c4cc; margin-left: 8px; }
.history-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.history-tip {
  font-size: 12px;
  color: var(--text-secondary, #909399);
}
</style>
