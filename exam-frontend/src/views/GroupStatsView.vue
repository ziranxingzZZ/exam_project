<template>
  <div class="group-stats-page">
    <el-card>
      <template #header>
        <h2>分组作业成绩统计</h2>
      </template>

      <el-form :inline="true" class="filter-form">
        <el-form-item label="班级">
          <el-select v-model="classId" placeholder="选择班级" @change="loadGroups" style="width: 160px">
            <el-option v-for="c in classes" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="分组">
          <el-select v-model="groupId" placeholder="选择分组" @change="loadStats" style="width: 160px" :disabled="!classId">
            <el-option v-for="g in groups" :key="g.id" :label="g.name" :value="g.id" />
          </el-select>
        </el-form-item>
      </el-form>

      <el-table v-if="stats.length > 0" :data="stats" stripe>
        <el-table-column prop="homeworkId" label="作业ID" width="80" />
        <el-table-column prop="submittedCount" label="提交人数" width="100" />
        <el-table-column prop="avgScore" label="平均分" width="80" />
        <el-table-column prop="maxScore" label="最高分" width="80" />
        <el-table-column prop="minScore" label="最低分" width="80" />
        <el-table-column label="成员成绩" min-width="300">
          <template #default="{ row }">
            <el-tag v-for="m in row.memberScores" :key="m.studentId" size="small" style="margin: 2px">
              学生{{ m.studentId }}: {{ m.score }}分
            </el-tag>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && stats.length === 0" description="请选择分组查看统计" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { classAPI, classGroupAPI } from '../api'
import { ElMessage } from 'element-plus'

const classId = ref(null)
const groupId = ref(null)
const classes = ref([])
const groups = ref([])
const stats = ref([])
const loading = ref(false)

const loadClasses = async () => {
  try {
    const res = await classAPI.list()
    classes.value = res.data || []
  } catch (e) {
    // 静默处理班级加载失败
  }
}

const loadGroups = async () => {
  if (!classId.value) return
  try {
    const res = await classGroupAPI.list(classId.value)
    groups.value = res.data || []
  } catch (e) {
    ElMessage.error('加载分组失败')
  }
}

const loadStats = async () => {
  if (!groupId.value) return
  loading.value = true
  try {
    // 使用新添加的分组统计端点
    const res = await classGroupAPI.getHomeworkStats(groupId.value)
    stats.value = res.data || []
  } catch (e) {
    ElMessage.error('加载统计失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadClasses()
})
</script>

<style scoped>
.group-stats-page {
  padding: var(--spacing-5);
}
h2 {
  margin: 0;
}
.filter-form {
  margin-bottom: var(--spacing-5);
}
</style>
