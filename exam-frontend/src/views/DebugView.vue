<template>
  <div class="debug-page">
    <el-row :gutter="20">
      <!-- 代码编辑区 -->
      <el-col :span="14">
        <el-card>
          <template #header>
            <div class="header-row">
              <h3>代码编辑器</h3>
              <div class="actions">
                <el-select v-model="language" style="width: 140px">
                  <el-option label="C" :value="1" />
                  <el-option label="C++" :value="2" />
                  <el-option label="Java" :value="3" />
                  <el-option label="Python" :value="4" />
                </el-select>
                <el-button type="primary" :loading="running" @click="handleRun">
                  <el-icon><CaretRight /></el-icon> 运行
                </el-button>
                <el-button @click="handleSave">
                  <el-icon><Document /></el-icon> 保存
                </el-button>
              </div>
            </div>
          </template>
          <div class="editor-container">
            <MonacoEditor
              v-model="code"
              :language="languageName"
              :options="{ fontSize: 14, minimap: { enabled: false } }"
              height="500px"
            />
          </div>
        </el-card>
      </el-col>

      <!-- 右侧：输入/输出/保存列表 -->
      <el-col :span="10">
        <el-tabs v-model="activeTab">
          <el-tab-pane label="输入/输出" name="io">
            <el-card>
              <template #header>标准输入</template>
              <el-input
                v-model="stdin"
                type="textarea"
                :rows="6"
                placeholder="输入测试数据..."
              />
            </el-card>
            <el-card style="margin-top: 10px">
              <template #header>
                <div class="header-row">
                  <span>运行结果</span>
                  <el-tag v-if="result" :type="resultTagType" size="small">{{ resultStatus }}</el-tag>
                </div>
              </template>
              <div class="output-area" v-loading="running">
                <pre v-if="result">{{ result.output || '(无输出)' }}</pre>
                <pre v-if="result?.error">{{ result.error }}</pre>
                <div v-if="result?.stats" class="stats">
                  <span>耗时: {{ result.stats.time }}ms</span>
                  <span>内存: {{ result.stats.memory }}KB</span>
                </div>
                <el-empty v-if="!running && !result" description="点击运行查看结果" :image-size="60" />
              </div>
            </el-card>
          </el-tab-pane>

          <el-tab-pane label="已保存代码" name="saves">
            <el-table :data="savedCodes" stripe size="small">
              <el-table-column prop="id" label="ID" width="60" />
              <el-table-column label="语言" width="80">
                <template #default="{ row }">{{ langName(row.languageId) }}</template>
              </el-table-column>
              <el-table-column prop="createdAt" label="保存时间" width="160">
                <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
              </el-table-column>
              <el-table-column label="操作" width="200">
                <template #default="{ row }">
                  <el-button size="small" @click="loadCode(row)">加载</el-button>
                  <el-button size="small" type="warning" @click="updateCode(row)">更新</el-button>
                  <el-button size="small" type="danger" @click="deleteCode(row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-empty v-if="savedCodes.length === 0" description="暂无保存的代码" :image-size="60" />
          </el-tab-pane>
        </el-tabs>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { debugAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { CaretRight, Document } from '@element-plus/icons-vue'
import MonacoEditor from '../components/MonacoEditor.vue'

const code = ref('#include <stdio.h>\n\nint main() {\n    printf("Hello World\\n");\n    return 0;\n}')
const stdin = ref('')
const language = ref(2)
const running = ref(false)
const result = ref(null)
const activeTab = ref('io')
const savedCodes = ref([])

const languageName = computed(() => {
  const map = { 1: 'c', 2: 'cpp', 3: 'java', 4: 'python' }
  return map[language.value] || 'cpp'
})

const resultStatus = computed(() => {
  if (!result.value) return ''
  const s = result.value.status || ''
  const map = { AC: '答案正确', WA: '答案错误', CE: '编译错误', TLE: '超时', MLE: '超内存', RE: '运行错误' }
  return map[s] || s
})

const resultTagType = computed(() => {
  const s = result.value?.status || ''
  const map = { AC: 'success', WA: 'danger', CE: 'warning', TLE: 'danger', MLE: 'danger', RE: 'danger' }
  return map[s] || ''
})

const langName = (id) => {
  const map = { 1: 'C', 2: 'C++', 3: 'Java', 4: 'Python' }
  return map[id] || '未知'
}

const formatDate = (d) => d ? new Date(d).toLocaleString('zh-CN') : '-'

const handleRun = async () => {
  running.value = true
  result.value = null
  try {
    const res = await debugAPI.run({
      languageId: language.value,
      sourceCode: code.value,
      stdin: stdin.value
    })
    result.value = res.data
  } catch (e) {
    ElMessage.error('运行失败：' + (e.response?.data?.message || e.message))
  } finally {
    running.value = false
  }
}

const handleSave = async () => {
  try {
    await debugAPI.save({
      languageId: language.value,
      sourceCode: code.value
    })
    ElMessage.success('代码已保存')
    loadSavedCodes()
  } catch (e) {
    ElMessage.error('保存失败：' + (e.response?.data?.message || e.message))
  }
}

const loadSavedCodes = async () => {
  try {
    const res = await debugAPI.getSaves()
    savedCodes.value = res.data || []
  } catch (e) {
    // 静默处理加载失败
  }
}

const loadCode = async (row) => {
  try {
    const res = await debugAPI.getSave(row.id)
    code.value = res.data.sourceCode
    language.value = res.data.languageId
    activeTab.value = 'io'
    ElMessage.success('代码已加载')
  } catch (e) {
    ElMessage.error('加载失败：' + (e.response?.data?.message || e.message))
  }
}

const updateCode = async (row) => {
  try {
    await debugAPI.updateSave(row.id, {
      title: row.title || '',
      code: code.value,
      language: language.value
    })
    ElMessage.success('更新成功')
    loadSavedCodes()
  } catch (e) {
    ElMessage.error('更新失败：' + (e.response?.data?.message || e.message))
  }
}

const deleteCode = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除此保存的代码吗？', '确认')
    await debugAPI.deleteSave(row.id)
    ElMessage.success('删除成功')
    loadSavedCodes()
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('删除失败：' + (e.response?.data?.message || e.message))
    }
  }
}

onMounted(() => {
  loadSavedCodes()
})
</script>

<style scoped>
.debug-page {
  padding: var(--spacing-5);
  min-height: 100vh;
  background: var(--gradient-page-bg);
}
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.header-row h3 {
  margin: 0;
  color: var(--color-text-primary);
}
.actions {
  display: flex;
  gap: var(--spacing-2);
}
.actions .el-button:hover {
  transform: translateY(-1px);
  transition: transform var(--transition-fast);
}
.editor-container {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}
.output-area {
  min-height: 200px;
  max-height: 400px;
  overflow-y: auto;
  background: #0f172a;
  color: #94a3b8;
  padding: var(--spacing-3);
  border-radius: var(--radius-sm);
}
.output-area pre {
  margin: 0;
  font-family: var(--font-mono);
  font-size: var(--font-size-sm);
  white-space: pre-wrap;
  word-break: break-all;
}
.stats {
  margin-top: var(--spacing-2);
  color: var(--color-primary);
  font-size: var(--font-size-sm);
  display: flex;
  gap: var(--spacing-5);
}
</style>
