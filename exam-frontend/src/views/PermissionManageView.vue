<template>
  <div class="permission-page">
    <el-row :gutter="20">
      <!-- 左侧：角色列表 -->
      <el-col :span="8">
        <el-card>
          <template #header>角色列表</template>
          <el-table :data="roles" highlight-current-row @current-change="handleRoleSelect" stripe>
            <el-table-column prop="role" label="角色" min-width="120">
              <template #default="{ row }">
                <el-tag :type="getRoleType(row.role)" size="small">{{ getRoleLabel(row.role) }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <!-- 右侧：权限列表 -->
      <el-col :span="16">
        <el-card>
          <template #header>
            <div class="header-row">
              <h3 v-if="selectedRole">{{ getRoleLabel(selectedRole) }} 权限</h3>
              <h3 v-else>请选择角色</h3>
              <div v-if="selectedRole" class="actions">
                <el-button type="primary" size="small" @click="showAddDialog = true">添加权限</el-button>
                <el-button type="danger" size="small" @click="handleReset">重置权限</el-button>
              </div>
            </div>
          </template>

          <el-table v-loading="loading" :data="permissions" stripe>
            <el-table-column prop="permission" label="权限标识" min-width="200" />
            <el-table-column prop="description" label="描述" min-width="200" />
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button type="danger" size="small" @click="handleRemove(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-empty v-if="!loading && permissions.length === 0" description="该角色暂无权限" />
        </el-card>

        <!-- 资源权限 -->
        <el-card style="margin-top: 20px" v-if="selectedRole">
          <template #header>
            <div class="header-row">
              <h3>资源权限</h3>
              <el-button type="primary" size="small" @click="showResourceDialog = true">授予资源权限</el-button>
            </div>
          </template>

          <el-table :data="resourcePermissions" stripe>
            <el-table-column prop="resourceType" label="资源类型" width="120" />
            <el-table-column prop="resourceId" label="资源ID" width="100" />
            <el-table-column prop="action" label="操作权限" min-width="150" />
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button type="danger" size="small" @click="handleRevokeResource(row)">撤销</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <!-- 添加权限弹窗 -->
    <el-dialog v-model="showAddDialog" title="添加权限" width="400px">
      <el-form :model="addForm" label-width="80px">
        <el-form-item label="权限标识">
          <el-input v-model="addForm.permission" placeholder="如：exam:create" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAddDialog = false">取消</el-button>
        <el-button type="primary" @click="handleAdd">添加</el-button>
      </template>
    </el-dialog>

    <!-- 授予资源权限弹窗 -->
    <el-dialog v-model="showResourceDialog" title="授予资源权限" width="500px">
      <el-form :model="resourceForm" label-width="100px">
        <el-form-item label="资源类型">
          <el-select v-model="resourceForm.resourceType" style="width: 100%">
            <el-option label="考试" value="EXAM" />
            <el-option label="课程" value="COURSE" />
            <el-option label="班级" value="CLASS" />
            <el-option label="题库" value="QUESTION" />
          </el-select>
        </el-form-item>
        <el-form-item label="资源ID">
          <el-input v-model.number="resourceForm.resourceId" type="number" />
        </el-form-item>
        <el-form-item label="操作权限">
          <el-checkbox-group v-model="resourceForm.actions">
            <el-checkbox label="READ">查看</el-checkbox>
            <el-checkbox label="WRITE">编辑</el-checkbox>
            <el-checkbox label="DELETE">删除</el-checkbox>
            <el-checkbox label="ADMIN">管理</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showResourceDialog = false">取消</el-button>
        <el-button type="primary" @click="handleGrantResource">授予</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { permissionAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'

const loading = ref(false)
const roles = ref([
  { role: 'TEACHER' },
  { role: 'STUDENT' },
  { role: 'SUPER_ADMIN' },
])
const selectedRole = ref('')
const permissions = ref([])
const resourcePermissions = ref([])
const showAddDialog = ref(false)
const showResourceDialog = ref(false)
const addForm = reactive({ permission: '' })
const resourceForm = reactive({ resourceType: 'EXAM', resourceId: null, actions: [] })

const getRoleType = (role) => {
  const map = { SUPER_ADMIN: 'danger', TEACHER: '', STUDENT: 'success' }
  return map[role] || ''
}

const getRoleLabel = (role) => {
  const map = { SUPER_ADMIN: '超级管理员', TEACHER: '教师', STUDENT: '学生' }
  return map[role] || role
}

const handleRoleSelect = async (row) => {
  if (!row) return
  selectedRole.value = row.role
  loading.value = true
  try {
    const res = await permissionAPI.listByRole(row.role)
    permissions.value = res.data || []
    // 加载资源权限
    try {
      const resRes = await permissionAPI.listResourcePermissions()
      resourcePermissions.value = (resRes.data || []).filter(p => p.role === row.role)
    } catch {
      resourcePermissions.value = []
    }
  } catch (e) {
    ElMessage.error('加载失败：' + (e.response?.data?.message || e.message))
  } finally {
    loading.value = false
  }
}

const handleAdd = async () => {
  if (!addForm.permission) {
    ElMessage.warning('请输入权限标识')
    return
  }
  try {
    await permissionAPI.addRolePermission({
      role: selectedRole.value,
      permission: addForm.permission,
      module: addForm.permission.split(':')[0] || 'general',
      description: addForm.permission
    })
    ElMessage.success('添加成功')
    showAddDialog.value = false
    addForm.permission = ''
    handleRoleSelect({ role: selectedRole.value })
  } catch (e) {
    ElMessage.error('添加失败：' + (e.response?.data?.message || e.message))
  }
}

const handleRemove = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除此权限吗？', '确认')
    await permissionAPI.removeRolePermission(selectedRole.value, row.permission)
    ElMessage.success('删除成功')
    handleRoleSelect({ role: selectedRole.value })
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('删除失败：' + (e.response?.data?.message || e.message))
    }
  }
}

const handleGrantResource = async () => {
  if (!resourceForm.resourceId) {
    ElMessage.warning('请输入资源ID')
    return
  }
  if (resourceForm.actions.length === 0) {
    ElMessage.warning('请选择操作权限')
    return
  }
  try {
    await permissionAPI.grantResourcePermission({
      role: selectedRole.value,
      resourceType: resourceForm.resourceType,
      resourceId: resourceForm.resourceId,
      permissionType: resourceForm.actions.join(',')
    })
    ElMessage.success('授予成功')
    showResourceDialog.value = false
    resourceForm.resourceId = null
    resourceForm.actions = []
    handleRoleSelect({ role: selectedRole.value })
  } catch (e) {
    ElMessage.error('授予失败：' + (e.response?.data?.message || e.message))
  }
}

const handleRevokeResource = async (row) => {
  try {
    await ElMessageBox.confirm('确定要撤销此资源权限吗？', '确认')
    await permissionAPI.revokeResourcePermission(row.resourceType, row.resourceId, row.userId, row.action)
    ElMessage.success('撤销成功')
    handleRoleSelect({ role: selectedRole.value })
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('撤销失败：' + (e.response?.data?.message || e.message))
    }
  }
}

const handleReset = async () => {
  try {
    await ElMessageBox.confirm(`确定要重置 ${getRoleLabel(selectedRole.value)} 的权限为默认值吗？此操作不可恢复！`, '确认重置', { type: 'warning' })
    // 逐个删除当前权限
    for (const perm of permissions.value) {
      try {
        await permissionAPI.removeRolePermission(selectedRole.value, perm.permission)
      } catch (e) {
        // 忽略单个删除失败
      }
    }
    ElMessage.success('权限已重置')
    handleRoleSelect({ role: selectedRole.value })
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('重置失败')
    }
  }
}
</script>

<style scoped>
.permission-page {
  padding: var(--spacing-5);
}
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.header-row h3 {
  margin: 0;
}
</style>
