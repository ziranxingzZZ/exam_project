<template>
  <div class="course-outline-page">
    <el-card>
      <template #header>
        <div class="header-row">
          <h2>课程大纲管理</h2>
          <el-select v-model="courseId" placeholder="选择课程" @change="loadOutline" style="width: 200px">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </div>
      </template>

      <el-form v-if="outline" :model="outline" label-width="100px">
        <el-form-item label="课程名称">
          <el-input v-model="outline.courseName" disabled />
        </el-form-item>
        <el-form-item label="教学目标">
          <el-input v-model="outline.objectives" type="textarea" :rows="4" placeholder="请输入教学目标..." />
        </el-form-item>
        <el-form-item label="课程要求">
          <el-input v-model="outline.requirements" type="textarea" :rows="4" placeholder="请输入课程要求..." />
        </el-form-item>
        <el-form-item label="知识点体系">
          <el-input v-model="outline.knowledgePoints" type="textarea" :rows="6" placeholder="请输入知识点体系，每行一个知识点..." />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
        </el-form-item>
      </el-form>

      <el-empty v-if="!outline && !loading" description="请选择课程查看大纲" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { courseAPI, courseExtendedAPI } from '../api'
import { ElMessage } from 'element-plus'

const courseId = ref(null)
const courses = ref([])
const outline = ref(null)
const loading = ref(false)
const saving = ref(false)

const loadCourses = async () => {
  try {
    const res = await courseAPI.list()
    courses.value = res.data || []
  } catch (e) {
    // 静默处理课程加载失败
  }
}

const loadOutline = async () => {
  if (!courseId.value) return
  loading.value = true
  try {
    const res = await courseExtendedAPI.getOutlines(courseId.value)
    outline.value = res.data || { courseId: courseId.value, courseName: '', objectives: '', requirements: '', knowledgePoints: '' }
  } catch (e) {
    outline.value = { courseId: courseId.value, courseName: '', objectives: '', requirements: '', knowledgePoints: '' }
  } finally {
    loading.value = false
  }
}

const handleSave = async () => {
  saving.value = true
  try {
    await courseExtendedAPI.updateOutline(courseId.value, outline.value)
    ElMessage.success('保存成功')
  } catch (e) {
    ElMessage.error('保存失败：' + (e.response?.data?.message || e.message))
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  loadCourses()
})
</script>

<style scoped>
.course-outline-page {
  padding: var(--spacing-5);
}
h2 {
  margin: 0;
}
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
