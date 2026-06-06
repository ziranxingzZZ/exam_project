<template>
  <el-drawer
    v-model="dialogVisible"
    :title="exam ? `授权学生 - ${exam.name}` : '授权学生'"
    size="60%"
    :close-on-click-modal="false"
  >
    <div class="student-manager" v-if="exam">
      <el-alert
        v-if="exam.published"
        title="已发布的考试不能修改学生范围"
        type="warning"
        show-icon
        :closable="false"
        style="margin-bottom: 15px;"
      />

      <div class="add-student-section">
        <el-tabs v-model="addMode">
          <el-tab-pane label="搜索添加" name="search">
            <div class="search-box">
              <el-input
                v-model="searchKeyword"
                placeholder="输入用户名或学号搜索"
                size="large"
                clearable
                @keyup.enter="searchStudents"
              >
                <template #append>
                  <el-button @click="searchStudents" :loading="searching">搜索</el-button>
                </template>
              </el-input>
            </div>
            <div v-if="searchResults.length > 0" class="search-results">
              <div class="results-header">
                <span>搜索结果 ({{ searchResults.length }})</span>
              </div>
              <div class="results-list">
                <div
                  v-for="student in searchResults"
                  :key="student.id"
                  class="student-item"
                  :class="{ 'is-selected': isStudentSelected(student.id) }"
                >
                  <div class="student-info">
                    <el-tag size="small" type="info">{{ student.id }}</el-tag>
                    <span class="student-name">{{ student.username }}</span>
                    <span class="student-role muted">({{ student.role === 'STUDENT' ? '学生' : student.role }})</span>
                  </div>
                  <el-button
                    v-if="!isStudentSelected(student.id)"
                    type="primary"
                    size="small"
                    @click="addStudent(student)"
                    :disabled="exam.published"
                  >添加</el-button>
                  <el-tag v-else type="success">已添加</el-tag>
                </div>
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane label="批量导入" name="batch">
            <div class="batch-import">
              <el-alert
                title="输入学生ID或学号，每行一个或用逗号分隔"
                type="info"
                :closable="false"
                show-icon
                style="margin-bottom: 12px;"
              />
              <el-input
                v-model="batchInputText"
                type="textarea"
                :rows="6"
                placeholder="例如:
1001
1002
1003
或: 1001, 1002, 1003"
              />
              <el-button
                type="primary"
                @click="batchAddStudents"
                :loading="batchLoading"
                :disabled="exam.published || !batchInputText.trim()"
                style="margin-top: 12px;"
              >
                添加 ({{ getBatchCount }}个)
              </el-button>
            </div>
          </el-tab-pane>

          <el-tab-pane label="按班级选择" name="class">
            <div class="class-select-section">
              <el-alert
                title="选择班级后，该班级所有学生将被添加到考试范围"
                type="info"
                :closable="false"
                show-icon
                style="margin-bottom: 12px;"
              />
              <div v-if="classListLoading" style="text-align: center; padding: 20px;">
                <el-icon class="is-loading" :size="24"><Loading /></el-icon>
                <p>加载班级列表...</p>
              </div>
              <div v-else-if="classList.length === 0" class="empty-state" style="min-height: 80px;">
                <p>暂无班级数据</p>
              </div>
              <div v-else>
                <div
                  v-for="clazz in classList"
                  :key="clazz.id"
                  class="class-item"
                  :class="{ 'is-selected': selectedClassIds.includes(clazz.id) }"
                >
                  <div class="class-info">
                    <el-checkbox
                      :model-value="selectedClassIds.includes(clazz.id)"
                      @change="(val) => toggleClass(clazz, val)"
                      :disabled="exam.published"
                    />
                    <span class="class-name">{{ clazz.name }}</span>
                    <el-tag size="small" type="info">{{ clazz.studentCount || 0 }}人</el-tag>
                  </div>
                  <el-button
                    size="small"
                    type="primary"
                    plain
                    @click="addClassStudents(clazz)"
                    :disabled="exam.published"
                  >添加全班</el-button>
                </div>
              </div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>

      <div class="selected-students-section">
        <div class="section-header">
          <h4>已授权学生 ({{ selectedStudents.length }})</h4>
          <el-button
            v-if="!exam.published && selectedStudents.length > 0"
            type="danger"
            size="small"
            plain
            @click="clearAllStudents"
          >
            清空全部
          </el-button>
        </div>

        <div v-if="selectedStudents.length === 0" class="empty-state">
          <el-icon :size="40" color="var(--color-text-placeholder)"><User /></el-icon>
          <p>暂无授权学生</p>
        </div>

        <el-table
          v-else
          :data="selectedStudents"
          size="small"
          max-height="300"
          style="width: 100%;"
        >
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="username" label="用户名" />
          <el-table-column prop="role" label="角色" width="80">
            <template #default="{ row }">
              <el-tag size="small" type="info">{{ row.role === 'STUDENT' ? '学生' : row.role }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" v-if="!exam.published">
            <template #default="{ row }">
              <el-button type="danger" size="small" text @click="removeStudent(row.id)">
                <el-icon><Delete /></el-icon>
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="drawer-footer">
        <el-button @click="dialogVisible = false">关闭</el-button>
        <el-button
          type="primary"
          @click="saveStudents"
          :loading="saving"
          :disabled="exam.published"
        >
          保存 ({{ selectedStudents.length }}人)
        </el-button>
      </div>
    </div>
  </el-drawer>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { User, Delete, Loading } from '@element-plus/icons-vue'
import { examAPI, classAPI } from '../api'

const props = defineProps({
  modelValue: Boolean,
  exam: Object
})

const emit = defineEmits(['update:modelValue', 'success'])

const dialogVisible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

const addMode = ref('search')
const searchKeyword = ref('')
const searchResults = ref([])
const searching = ref(false)
const selectedStudents = ref([])
const batchInputText = ref('')
const batchLoading = ref(false)
const classList = ref([])
const classListLoading = ref(false)
const selectedClassIds = ref([])
const saving = ref(false)

const getBatchCount = computed(() => {
  if (!batchInputText.value.trim()) return 0
  const ids = batchInputText.value
    .split(/[\n,]+/)
    .map(s => s.trim())
    .filter(s => s.length > 0)
  return ids.length
})

const isStudentSelected = (id) => {
  return selectedStudents.value.some(s => s.id === id)
}

const searchStudents = async () => {
  if (!searchKeyword.value.trim()) {
    ElMessage.warning('请输入搜索关键词')
    return
  }

  searching.value = true
  try {
    const response = await examAPI.searchStudents(searchKeyword.value)
    if (response && response.success && response.data) {
      searchResults.value = response.data.filter(u => u.role === 'STUDENT')
      if (searchResults.value.length === 0) {
        ElMessage.info('未找到学生用户')
      }
    }
  } catch (e) {
    ElMessage.error('搜索失败')
  } finally {
    searching.value = false
  }
}

const addStudent = (student) => {
  if (!isStudentSelected(student.id)) {
    selectedStudents.value.push(student)
  }
}

const removeStudent = (id) => {
  const index = selectedStudents.value.findIndex(s => s.id === id)
  if (index !== -1) {
    selectedStudents.value.splice(index, 1)
  }
}

const batchAddStudents = async () => {
  if (!batchInputText.value.trim()) return

  const ids = batchInputText.value
    .split(/[\n,]+/)
    .map(s => s.trim())
    .filter(s => s.length > 0)
    .map(s => parseInt(s))
    .filter(n => !isNaN(n))

  if (ids.length === 0) {
    ElMessage.warning('未识别到有效ID')
    return
  }

  batchLoading.value = true
  try {
    const response = await examAPI.getStudentsByIds(ids)
    if (response && response.success && response.data) {
      const students = response.data.filter(u => u.role === 'STUDENT')
      let addedCount = 0
      students.forEach(s => {
        if (!isStudentSelected(s.id)) {
          selectedStudents.value.push(s)
          addedCount++
        }
      })
      ElMessage.success(`成功添加 ${addedCount} 名学生`)
      batchInputText.value = ''
    }
  } catch (e) {
    ElMessage.error('批量添加失败')
  } finally {
    batchLoading.value = false
  }
}

const clearAllStudents = () => {
  selectedStudents.value = []
}

const saveStudents = async () => {
  saving.value = true
  try {
    const studentIds = selectedStudents.value.map(s => s.id)
    await examAPI.setExamStudents(props.exam.id, { studentIds })
    ElMessage.success('学生授权成功')
    emit('success')
    dialogVisible.value = false
  } catch (e) {
    ElMessage.error('保存失败: ' + (e.message || '服务器错误'))
  } finally {
    saving.value = false
  }
}

watch(dialogVisible, async (val) => {
  if (val) {
    searchKeyword.value = ''
    searchResults.value = []
    batchInputText.value = ''
    selectedStudents.value = []
    selectedClassIds.value = []

    if (props.exam?.id) {
      await loadExamStudents()
      await loadExamClasses()
    }
  }
})

const loadExamStudents = async () => {
  try {
    const response = await examAPI.getExamStudents(props.exam.id)
    if (response && response.success && response.data) {
      selectedStudents.value = response.data
    }
  } catch (e) {
    // 静默处理已授权学生加载失败
  }
}

const loadExamClasses = async () => {
  try {
    const response = await examAPI.getExamClasses(props.exam.id)
    if (response && response.success && response.data) {
      selectedClassIds.value = response.data.map(c => c.classId || c.id || c)
    }
  } catch (e) {
    // 静默处理班级加载失败
  }
}

const loadClassList = async () => {
  classListLoading.value = true
  try {
    const response = await classAPI.list()
    if (response?.success && response.data) {
      classList.value = response.data
      for (const clazz of classList.value) {
        try {
          const stuRes = await classAPI.getStudents(clazz.id)
          clazz.studentCount = stuRes?.success ? (stuRes.data?.length || 0) : 0
        } catch {
          clazz.studentCount = 0
        }
      }
    }
  } catch (e) {
    // 静默处理班级列表加载失败
  } finally {
    classListLoading.value = false
  }
}

const toggleClass = async (clazz, checked) => {
  if (checked) {
    if (!selectedClassIds.value.includes(clazz.id)) {
      selectedClassIds.value.push(clazz.id)
    }
  } else {
    selectedClassIds.value = selectedClassIds.value.filter(id => id !== clazz.id)
  }
  // 同步班级关联到后端
  try {
    await examAPI.setExamClasses(props.exam.id, selectedClassIds.value)
  } catch (e) {
    ElMessage.error('更新班级关联失败')
  }
}

const addClassStudents = async (clazz) => {
  try {
    // 先调用setExamClasses关联班级
    const newClassIds = [...selectedClassIds.value]
    if (!newClassIds.includes(clazz.id)) {
      newClassIds.push(clazz.id)
    }
    await examAPI.setExamClasses(props.exam.id, newClassIds)
    selectedClassIds.value = newClassIds

    // 然后获取班级学生ID并添加到已授权列表
    const stuRes = await classAPI.getStudents(clazz.id)
    if (!stuRes?.success || !stuRes.data?.length) {
      ElMessage.warning('该班级暂无学生')
      return
    }

    // 后端返回的是 List<Long> 学生ID列表
    const studentIds = stuRes.data
    const existingIds = new Set(selectedStudents.value.map(s => s.id || s.studentId))
    let addedCount = 0
    studentIds.forEach(studentId => {
      if (!existingIds.has(studentId)) {
        selectedStudents.value.push({ id: studentId })
        addedCount++
      }
    })

    if (addedCount === 0) {
      ElMessage.info('该班级所有学生已在考试范围内')
    } else {
      ElMessage.success(`已关联班级并添加 ${addedCount} 名学生`)
    }
  } catch (e) {
    ElMessage.error('添加班级学生失败: ' + (e.message || '服务器错误'))
  }
}

loadExamStudents()
loadClassList()
</script>

<style scoped>
.student-manager {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.add-student-section {
  margin-bottom: var(--spacing-5);
}

.search-box {
  margin-bottom: var(--spacing-3);
}

.search-results {
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-sm);
  overflow: hidden;
}

.results-header {
  padding: var(--spacing-3);
  background: var(--color-bg-secondary);
  font-weight: var(--font-weight-bold);
  font-size: var(--font-size-sm);
}

.results-list {
  max-height: 200px;
  overflow-y: auto;
}

.student-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--spacing-3);
  border-bottom: 1px solid var(--color-border-lighter);
}

.student-item:last-child {
  border-bottom: none;
}

.student-item:hover {
  background: var(--color-bg-secondary);
}

.student-item.is-selected {
  background: var(--color-success-light-9);
}

.student-info {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
}

.student-name {
  font-weight: var(--font-weight-medium);
}

.student-role {
  font-size: var(--font-size-xs);
}

.batch-import {
  padding: 5px 0;
}

.class-select-section {
  padding: 5px 0;
}

.class-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--spacing-3);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-sm);
  margin-bottom: var(--spacing-2);
  transition: all var(--transition-fast);
}

.class-item:hover {
  border-color: var(--color-primary);
}

.class-item.is-selected {
  background: var(--color-primary-light-9);
  border-color: var(--color-primary);
}

.class-info {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.class-name {
  font-weight: var(--font-weight-medium);
}

.selected-students-section {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-3);
}

.section-header h4 {
  margin: 0;
}

.empty-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--color-text-placeholder);
}

.empty-state p {
  margin-top: var(--spacing-3);
}

.drawer-footer {
  margin-top: var(--spacing-5);
  padding-top: var(--spacing-4);
  border-top: 1px solid var(--color-border-light);
  display: flex;
  justify-content: flex-end;
  gap: var(--spacing-3);
}

.muted {
  color: var(--color-text-placeholder);
  font-size: var(--font-size-xs);
}
</style>
