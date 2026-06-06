<template>
  <div class="system-config-page">
    <template v-if="userStore.userRole === 'SUPER_ADMIN'">
    <el-card v-loading="loading">
      <template #header>
        <h2>系统配置管理</h2>
      </template>

      <el-tabs v-model="activeTab">
        <el-tab-pane label="功能开关" name="switches">
          <el-form label-width="200px">
            <el-form-item v-for="cfg in switchConfigs" :key="cfg.key" :label="getLabel(cfg.key)">
              <el-switch
                v-model="cfg.enabled"
                active-text="开启"
                inactive-text="关闭"
                @change="handleToggle(cfg)"
              />
              <span class="config-desc">{{ getDescription(cfg.key) }}</span>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="系统参数" name="params">
          <el-table :data="allConfigs" stripe>
            <el-table-column prop="configKey" label="配置键" min-width="200" />
            <el-table-column prop="configValue" label="配置值" min-width="200" />
            <el-table-column prop="description" label="说明" min-width="200" />
            <el-table-column label="操作" width="150">
              <template #default="{ row }">
                <el-button type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="模块状态" name="modules">
          <el-descriptions :column="1" border>
            <el-descriptions-item v-for="(status, module) in moduleStatus" :key="module" :label="module">
              <el-tag :type="status ? 'success' : 'danger'">
                {{ status ? '启用' : '禁用' }}
              </el-tag>
            </el-descriptions-item>
          </el-descriptions>
          <el-empty v-if="!moduleStatus || Object.keys(moduleStatus).length === 0" description="暂无数据" />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 自动备份调度 -->
    <el-card style="margin-top: 20px;">
      <template #header>
        <h2>自动备份调度</h2>
      </template>
      <el-form label-width="160px">
        <el-form-item label="Cron 表达式">
          <el-input v-model="backupCron" placeholder="例如: 0 0 2 * * ?（每天凌晨2点）" />
          <span class="config-desc">定时备份的 Cron 表达式</span>
        </el-form-item>
        <el-form-item label="备份保留天数">
          <el-input-number v-model="backupRetentionDays" :min="1" :max="365" />
          <span class="config-desc">超过保留期的备份将自动清理</span>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingBackup" @click="handleSaveBackup">保存备份配置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 数据安全状态 -->
    <el-card style="margin-top: 20px;">
      <template #header>
        <h2>数据安全状态</h2>
      </template>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="密码加密">
          <el-tag type="success">已启用</el-tag>
          <span class="config-desc">用户密码使用加密算法安全存储</span>
        </el-descriptions-item>
        <el-descriptions-item label="考试数据加密">
          <el-tag :type="examDataEncrypted ? 'success' : 'warning'">
            {{ examDataEncrypted ? '已启用' : '未启用' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="数据防篡改">
          <el-tag type="success">已启用</el-tag>
          <span class="config-desc">考试结果使用数据哈希校验，防止篡改</span>
        </el-descriptions-item>
      </el-descriptions>
    </el-card>

    <!-- 编辑配置弹窗 -->
    <el-dialog v-model="editVisible" title="编辑配置" width="500px">
      <el-form :model="editForm" label-width="100px">
        <el-form-item label="配置键">
          <el-input v-model="editForm.configKey" disabled />
        </el-form-item>
        <el-form-item label="配置值">
          <el-input v-model="editForm.configValue" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!isEditValueValid" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    </template>
    <div v-else class="auth-prompt">
      <el-empty description="仅超级管理员可访问此页面" />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { systemConfigAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../store/user'

const userStore = useUserStore()

const activeTab = ref('switches')
const allConfigs = ref([])
const switchConfigs = ref([])
const moduleStatus = ref({})
const editVisible = ref(false)
const editForm = ref({ configKey: '', configValue: '' })
const loading = ref(false)
const savingBackup = ref(false)

const backupCron = ref('0 0 2 * * ?')
const backupRetentionDays = ref(30)
const examDataEncrypted = ref(false)

const configLabels = {
  'feature.exam': '考试功能',
  'feature.homework': '作业功能',
  'feature.practice': '练习功能',
  'feature.similarity': '代码相似度检测',
  'feature.monitoring': '考试监控',
  'feature.recommendation': '推荐系统',
  'feature.export': '数据导出',
  'feature.notification': '消息通知',
  'feature.email': '邮件通知',
  'feature.backup': '自动备份',
  'session.timeout': '会话超时(分钟)',
  'exam.max.switch': '考试最大切屏次数',
  'exam.auto.submit': '考试自动提交',
}

const configDescriptions = {
  'feature.exam': '控制学生是否可以参加在线考试',
  'feature.homework': '控制教师是否可以发布作业',
  'feature.practice': '控制学生是否可以使用练习功能',
  'feature.similarity': '控制代码相似度检测功能',
  'feature.monitoring': '控制考试监考功能',
  'feature.recommendation': '控制个性化推荐功能',
  'feature.export': '控制数据导出功能',
  'feature.notification': '控制站内消息通知',
  'feature.email': '控制邮件通知发送',
  'feature.backup': '控制定时自动备份',
  'session.timeout': '用户无操作自动退出时间',
  'exam.max.switch': '考试期间允许的最大切屏次数',
  'exam.auto.submit': '考试超时或违规是否自动交卷',
}

const getLabel = (key) => configLabels[key] || key
const getDescription = (key) => configDescriptions[key] || ''

const loadConfigs = async () => {
  try {
    const res = await systemConfigAPI.getAll()
    allConfigs.value = res.data || []
    // 过滤出开关类配置
    switchConfigs.value = (res.data || [])
      .filter(c => c.configKey && (c.configKey.startsWith('feature.') || c.configKey.startsWith('exam.') || c.configKey.startsWith('session.')))
      .map(c => ({ ...c, enabled: c.configValue === 'true' || c.configValue === '1' }))
  } catch (e) {
    ElMessage.error('加载配置失败：' + (e.response?.data?.message || e.message))
  }
}

const loadModuleStatus = async () => {
  try {
    const res = await systemConfigAPI.getModules()
    moduleStatus.value = res.data || {}
  } catch (e) {
    ElMessage.error('加载模块状态失败：' + (e.response?.data?.message || e.message))
  }
}

const handleToggle = async (cfg) => {
  try {
    await ElMessageBox.confirm(
      `确定要${cfg.enabled ? '开启' : '关闭'}「${getLabel(cfg.configKey)}」吗？${!cfg.enabled ? '关闭功能可能影响用户使用，请谨慎操作。' : ''}`,
      '确认操作',
      { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    // 用户取消，回滚
    cfg.enabled = !cfg.enabled
    return
  }
  try {
    await systemConfigAPI.set(cfg.configKey, cfg.enabled ? 'true' : 'false')
    ElMessage.success(`${getLabel(cfg.configKey)}已${cfg.enabled ? '开启' : '关闭'}`)
    loadConfigs()
  } catch (e) {
    ElMessage.error('操作失败：' + (e.response?.data?.message || e.message))
    // 回滚
    cfg.enabled = !cfg.enabled
  }
}

const handleEdit = (row) => {
  editForm.value = { configKey: row.configKey, configValue: row.configValue }
  editVisible.value = true
}

const handleSave = async () => {
  try {
    await systemConfigAPI.set(editForm.value.configKey, editForm.value.configValue)
    ElMessage.success('保存成功')
    editVisible.value = false
    loadConfigs()
  } catch (e) {
    ElMessage.error('保存失败：' + (e.response?.data?.message || e.message))
  }
}

const loadBackupConfig = async () => {
  try {
    const res = await systemConfigAPI.getMap()
    const map = res.data || {}
    backupCron.value = map['backup.auto.cron'] || '0 0 2 * * ?'
    backupRetentionDays.value = parseInt(map['backup.retention.days']) || 30
    examDataEncrypted.value = map['exam.data.encrypted'] === 'true' || map['exam.data.encrypted'] === '1'
  } catch (e) {
    ElMessage.error('加载备份配置失败：' + (e.response?.data?.message || e.message))
  }
}

const handleSaveBackup = async () => {
  savingBackup.value = true
  try {
    await systemConfigAPI.set('backup.auto.cron', backupCron.value)
    await systemConfigAPI.set('backup.retention.days', String(backupRetentionDays.value))
    ElMessage.success('备份配置保存成功')
  } catch (e) {
    ElMessage.error('保存失败：' + (e.response?.data?.message || e.message))
  } finally {
    savingBackup.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    await Promise.all([loadConfigs(), loadModuleStatus(), loadBackupConfig()])
  } finally {
    loading.value = false
  }
})

const isEditValueValid = computed(() => {
  const key = editForm.value.configKey
  const val = editForm.value.configValue
  if (!val && val !== 0) return false
  const numericKeys = ['timeout', 'max', 'port', 'retention']
  if (numericKeys.some(k => key.toLowerCase().includes(k))) {
    const num = Number(val)
    return !isNaN(num) && num > 0 && String(num) === String(val).trim()
  }
  if (key.toLowerCase().includes('cron')) {
    return /^[\d\s\*\?\-,\/]+$/.test(val) && val.trim().split(/\s+/).length >= 5
  }
  return true
})
</script>

<style scoped>
.system-config-page {
  padding: var(--spacing-5);
  max-width: 1000px;
}
h2 {
  margin: 0;
}
.config-desc {
  margin-left: var(--spacing-3);
  color: var(--color-text-placeholder);
  font-size: var(--font-size-sm);
}
</style>
