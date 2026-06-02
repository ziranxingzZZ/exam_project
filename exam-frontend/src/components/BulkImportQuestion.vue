<template>
  <el-dialog
    v-model="dialogVisible"
    title="批量导入题目"
    width="900px"
    :close-on-click-modal="false"
  >
    <el-tabs v-model="activeTab">
      <el-tab-pane label="表格录入" name="table">
        <div class="table-mode">
          <div class="toolbar">
            <el-button type="primary" size="small" @click="addRow">
              <el-icon><Plus /></el-icon> 添加题目
            </el-button>
            <el-button size="small" @click="validateAll">验证全部</el-button>
            <span class="tip">双击单元格可编辑</span>
          </div>
          <el-table
            :data="tableData"
            border
            stripe
            max-height="400"
            @cell-dblclick="handleCellEdit"
          >
            <el-table-column type="index" width="50" label="#" />
            <el-table-column label="类型" width="120">
              <template #default="{ row }">
                <el-select v-model="row.type" size="small" @change="validateRow(row)">
                  <el-option label="编程题" value="PROGRAMMING" />
                  <el-option label="单选题" value="SINGLE_CHOICE" />
                  <el-option label="多选题" value="MULTIPLE_CHOICE" />
                  <el-option label="判断题" value="TRUE_FALSE" />
                  <el-option label="填空题" value="FILL_BLANK" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="标题" min-width="150">
              <template #default="{ row }">
                <el-input v-model="row.title" size="small" placeholder="题目标题" @input="validateRow(row)" />
              </template>
            </el-table-column>
            <el-table-column label="难度" width="100">
              <template #default="{ row }">
                <el-select v-model="row.difficulty" size="small" @change="validateRow(row)">
                  <el-option label="简单" value="EASY" />
                  <el-option label="中等" value="MEDIUM" />
                  <el-option label="困难" value="HARD" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="时间(ms)" width="100">
              <template #default="{ row }">
                <el-input-number v-model="row.timeLimitMs" size="small" :min="100" :max="10000" />
              </template>
            </el-table-column>
            <el-table-column label="内存(MB)" width="100">
              <template #default="{ row }">
                <el-input-number v-model="row.memoryLimitMb" size="small" :min="16" :max="512" />
              </template>
            </el-table-column>
            <el-table-column label="描述" min-width="200">
              <template #default="{ row }">
                <el-input
                  v-model="row.description"
                  type="textarea"
                  size="small"
                  :rows="2"
                  placeholder="题目描述"
                  @input="validateRow(row)"
                />
              </template>
            </el-table-column>
            <el-table-column label="状态" width="80">
              <template #default="{ row }">
                <el-tag v-if="row._error" type="danger" size="small">{{ row._error }}</el-tag>
                <el-tag v-else-if="row._valid" type="success" size="small">有效</el-tag>
                <el-tag v-else type="info" size="small">待验证</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="60">
              <template #default="{ $index }">
                <el-button type="danger" size="small" text @click="removeRow($index)">
                  <el-icon><Delete /></el-icon>
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>

      <el-tab-pane label="JSON导入" name="json">
        <div class="json-mode">
          <el-alert
            title="导入格式说明"
            type="info"
            :closable="false"
            show-icon
          >
            <template #default>
              <div class="format-help">
                <p>支持JSON数组格式，每个对象包含以下字段：</p>
                <ul>
                  <li><code>type</code>: 题目类型 (PROGRAMMING / SINGLE_CHOICE / MULTIPLE_CHOICE / TRUE_FALSE / FILL_BLANK)</li>
                  <li><code>title</code>: 标题 (必填)</li>
                  <li><code>description</code>: 题目描述</li>
                  <li><code>difficulty</code>: 难度 (EASY / MEDIUM / HARD)</li>
                  <li><code>timeLimitMs</code>: 时间限制(毫秒)</li>
                  <li><code>memoryLimitMb</code>: 内存限制(MB)</li>
                  <li><code>testCases</code>: 测试用例数组 [{inputData, expectedOutput, hidden}]</li>
                  <li><code>choiceOptions</code>: 选择题选项 (字符串数组，如 ["选项A","选项B"])</li>
                  <li><code>choiceCorrectOption</code>: 正确答案 (单选填字母如 "C"，多选用逗号分隔如 "A,B,D")</li>
                </ul>
              </div>
            </template>
          </el-alert>
          <el-input
            v-model="jsonText"
            type="textarea"
            :rows="15"
            placeholder='[{"type":"PROGRAMMING","title":"A+B","description":"...","difficulty":"EASY","timeLimitMs":1000,"memoryLimitMb":64,"testCases":[{"inputData":"1 2","expectedOutput":"3","hidden":false}]},{"type":"SINGLE_CHOICE","title":"示例","description":"...","difficulty":"EASY","choiceOptions":["A","B","C","D"],"choiceCorrectOption":"B"}]'
            class="json-input"
          />
        </div>
      </el-tab-pane>

      <el-tab-pane label="模板下载" name="template">
        <div class="template-mode">
          <el-alert title="下载导入模板" type="info" :closable="false" show-icon />
          <div class="template-buttons">
            <el-button type="primary" @click="downloadExcelTemplate">
              <el-icon><Download /></el-icon> 下载Excel模板
            </el-button>
            <el-button @click="downloadJsonExample">
              <el-icon><Download /></el-icon> 下载JSON示例
            </el-button>
          </div>
          <div class="template-help">
            <h4>Excel模板使用说明：</h4>
            <ol>
              <li>下载Excel模板</li>
              <li>按照表头填写题目信息</li>
              <li>测试用例之间用|分隔，每个用例内用逗号分隔输入、期望输出、是否隐藏(1/0)，如：<code>1 2,3,0|3 4,7,0</code></li>
              <li>保存后拖拽上传或点击上传</li>
            </ol>
          </div>
          <el-upload
            ref="uploadRef"
            drag
            accept=".xlsx,.xls,.json,.csv"
            :auto-upload="false"
            :on-change="handleFileChange"
            :limit="1"
          >
            <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
            <div class="el-upload__text">拖拽文件到此处或 <em>点击上传</em></div>
            <template #tip>
              <div class="el-upload__tip">支持 .xlsx, .xls, .json, .csv 格式</div>
            </template>
          </el-upload>
        </div>
      </el-tab-pane>
    </el-tabs>

    <template #footer>
      <div class="dialog-footer">
        <el-tag v-if="validCount > 0" type="success" class="count-tag">
          {{ validCount }} 个有效题目
        </el-tag>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button @click="doValidate">验证</el-button>
        <el-button type="primary" :loading="importing" :disabled="validCount === 0" @click="doImport">
          导入 ({{ validCount }})
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Delete, Download, UploadFilled } from '@element-plus/icons-vue'
import { questionAPI } from '../api'
import * as XLSX from 'xlsx'

const props = defineProps({
  modelValue: Boolean
})

const emit = defineEmits(['update:modelValue', 'success'])

const dialogVisible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

const activeTab = ref('table')
const tableData = ref([])
const jsonText = ref('')
const importing = ref(false)
const uploadRef = ref(null)
const uploadedFileData = ref([])

const validCount = computed(() => tableData.value.filter(r => r._valid && !r._error).length)

const defaultRow = () => ({
  type: 'PROGRAMMING',
  title: '',
  description: '',
  inputDesc: '',
  outputDesc: '',
  difficulty: 'EASY',
  timeLimitMs: 1000,
  memoryLimitMb: 128,
  knowledgePoints: '',
  testCases: [],
  _valid: false,
  _error: null
})

const addRow = () => {
  tableData.value.push(defaultRow())
}

const removeRow = (index) => {
  tableData.value.splice(index, 1)
}

const handleCellEdit = (row, column) => {
}

const validateRow = (row) => {
  row._error = null
  if (!row.title || row.title.trim() === '') {
    row._error = '缺少标题'
    row._valid = false
    return false
  }
  if (!row.description || row.description.trim() === '') {
    row._error = '缺少描述'
    row._valid = false
    return false
  }
  row._valid = true
  return true
}

const validateAll = () => {
  let allValid = true
  for (const row of tableData.value) {
    if (!validateRow(row)) {
      allValid = false
    }
  }
  if (allValid && tableData.value.length > 0) {
    ElMessage.success('所有题目验证通过')
  } else if (tableData.value.length === 0) {
    ElMessage.warning('请先添加题目')
  }
}

const doValidate = () => {
  if (activeTab.value === 'table') {
    validateAll()
  } else if (activeTab.value === 'json') {
    try {
      const data = JSON.parse(jsonText.value)
      if (!Array.isArray(data)) {
        ElMessage.error('JSON格式错误：需要数组格式')
        return
      }
      tableData.value = data.map(item => ({
        ...defaultRow(),
        ...item,
        _valid: item.title && item.description,
        _error: (!item.title || !item.description) ? '缺少必填字段' : null
      }))
      const valid = tableData.value.filter(r => r._valid && !r._error).length
      ElMessage.success(`解析完成，${valid}/${tableData.value.length} 个有效`)
      activeTab.value = 'table'
    } catch (e) {
      ElMessage.error('JSON格式错误：' + e.message)
    }
  }
}

const doImport = async () => {
  if (activeTab.value === 'table') {
    await importFromTable()
  } else if (activeTab.value === 'json') {
    await importFromJson()
  } else if (activeTab.value === 'template') {
    await importFromFile()
  }
}

const importFromTable = async () => {
  const validRows = tableData.value.filter(r => r._valid && !r._error)
  if (validRows.length === 0) {
    ElMessage.warning('没有有效的题目可导入')
    return
  }

  importing.value = true
  try {
    const requests = validRows.map(row => {
      const { _valid, _error, ...data } = row
      if (data.testCases && data.testCases.length > 0) {
        data.testCases = data.testCases.map(tc => ({
          inputData: tc.inputData,
          expectedOutput: tc.expectedOutput,
          hidden: tc.hidden || false,
          orderIndex: tc.orderIndex || 0
        }))
      }
      return data
    })
    const response = await questionAPI.bulkImport(requests)
    if (response && response.success) {
      const result = response.data
      if (result && result.errors && result.errors.length > 0) {
        ElMessage.warning(`导入完成：成功 ${result.successCount}/${result.total}，有 ${result.errors.length} 个错误`)
      } else {
        ElMessage.success(`成功导入 ${result.successCount}/${result.total} 个题目`)
      }
      emit('success')
      dialogVisible.value = false
    } else {
      throw new Error(response?.message || '导入失败')
    }
  } catch (e) {
    ElMessage.error('导入失败：' + (e.message || '服务器错误'))
  } finally {
    importing.value = false
  }
}

const importFromJson = async () => {
  try {
    const data = JSON.parse(jsonText.value)
    if (!Array.isArray(data)) {
      ElMessage.error('JSON格式错误：需要数组格式')
      return
    }
    importing.value = true
    const response = await questionAPI.bulkImport(data)
    if (response && response.success) {
      const result = response.data
      if (result && result.errors && result.errors.length > 0) {
        ElMessage.warning(`导入完成：成功 ${result.successCount}/${result.total}，有 ${result.errors.length} 个错误`)
      } else {
        ElMessage.success(`成功导入 ${result.successCount}/${result.total} 个题目`)
      }
      emit('success')
      dialogVisible.value = false
    } else {
      throw new Error(response?.message || '导入失败')
    }
  } catch (e) {
    ElMessage.error('导入失败：' + (e.message || 'JSON格式错误'))
  } finally {
    importing.value = false
  }
}

const importFromFile = async () => {
  if (uploadedFileData.value.length === 0) {
    ElMessage.warning('请先上传文件')
    return
  }
  importing.value = true
  try {
    const payload = uploadedFileData.value.map(item => {
      const data = { ...item }
      if (data.testCases && data.testCases.length > 0) {
        data.testCases = data.testCases.map(tc => ({
          inputData: tc.inputData,
          expectedOutput: tc.expectedOutput,
          hidden: tc.hidden || false,
          orderIndex: tc.orderIndex || 0
        }))
      }
      return data
    })
    const response = await questionAPI.bulkImport(payload)
    if (response && response.success) {
      const result = response.data
      if (result && result.errors && result.errors.length > 0) {
        ElMessage.warning(`导入完成：成功 ${result.successCount}/${result.total}，有 ${result.errors.length} 个错误`)
      } else {
        ElMessage.success(`成功导入 ${result.successCount}/${result.total} 个题目`)
      }
      emit('success')
      dialogVisible.value = false
    } else {
      throw new Error(response?.message || '导入失败')
    }
  } catch (e) {
    ElMessage.error('导入失败：' + (e.message || '文件格式错误'))
  } finally {
    importing.value = false
  }
}

const handleFileChange = (uploadFile) => {
  const file = uploadFile.raw
  const reader = new FileReader()
  const isJson = file.name.toLowerCase().endsWith('.json')

  reader.onload = (e) => {
    try {
      let jsonData = []
      if (isJson) {
        const text = e.target.result
        const parsed = JSON.parse(text)
        jsonData = Array.isArray(parsed) ? parsed : [parsed]
      } else {
        const data = new Uint8Array(e.target.result)
        const workbook = XLSX.read(data, { type: 'array' })
        const sheetName = workbook.SheetNames[0]
        const sheet = workbook.Sheets[sheetName]
        jsonData = XLSX.utils.sheet_to_json(sheet)
      }

      uploadedFileData.value = jsonData.map(row => ({
        type: row['类型'] || row['type'] || 'PROGRAMMING',
        title: row['标题'] || row['title'],
        description: row['描述'] || row['description'],
        inputDesc: row['输入说明'] || row['inputDesc'] || '',
        outputDesc: row['输出说明'] || row['outputDesc'] || '',
        difficulty: row['难度'] || row['difficulty'] || 'EASY',
        timeLimitMs: parseInt(row['时间限制(ms)'] || row['timeLimitMs']) || 1000,
        memoryLimitMb: parseInt(row['内存限制(MB)'] || row['memoryLimitMb']) || 128,
        knowledgePoints: row['知识点'] || row['knowledgePoints'] || '',
        testCases: parseTestCases(row['测试用例'] || row['testCases']),
        choiceOptions: row['选项'] || row['choiceOptions'] || null,
        choiceCorrectOption: row['正确答案'] || row['choiceCorrectOption'] || null
      }))

      tableData.value = uploadedFileData.value.map(item => ({
        ...defaultRow(),
        ...item,
        _valid: item.title && item.description,
        _error: (!item.title || !item.description) ? '缺少必填字段' : null
      }))

      ElMessage.success(`解析完成，${uploadedFileData.value.length} 个题目`)
      activeTab.value = 'table'
    } catch (err) {
      ElMessage.error('文件解析失败：' + err.message)
    }
  }

  if (isJson) {
    reader.readAsText(file)
  } else {
    reader.readAsArrayBuffer(file)
  }
}

const parseTestCases = (testCasesStr) => {
  if (!testCasesStr) return []
  if (Array.isArray(testCasesStr)) {
    return testCasesStr.map((tc, idx) => ({
      inputData: tc.inputData || '',
      expectedOutput: tc.expectedOutput || '',
      hidden: tc.hidden === true || tc.hidden === 'true' || tc.hidden === 1,
      orderIndex: idx
    }))
  }
  if (typeof testCasesStr === 'string') {
    return testCasesStr.split('|').map((tc, idx) => {
      const parts = tc.split(',')
      return {
        inputData: parts[0] || '',
        expectedOutput: parts[1] || '',
        hidden: parts[2] === '1' || parts[2] === 'true',
        orderIndex: idx
      }
    })
  }
  return []
}

const downloadExcelTemplate = () => {
  const templateData = [{
    '类型': 'PROGRAMMING',
    '标题': '示例：A+B',
    '描述': '计算两个整数的和',
    '输入说明': '两个整数，用空格分隔',
    '输出说明': '它们的和',
    '难度': 'EASY',
    '时间限制(ms)': 1000,
    '内存限制(MB)': 128,
    '知识点': '基础,算数',
    '测试用例': '1 2,3,0|3 4,7,0'
  }]

  const worksheet = XLSX.utils.json_to_sheet(templateData)
  const workbook = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(workbook, worksheet, '题目模板')
  XLSX.writeFile(workbook, 'question_template.xlsx')
  ElMessage.success('Excel模板已下载')
}

const downloadJsonExample = () => {
  const example = [
    {
      type: 'PROGRAMMING',
      title: 'A+B',
      description: '计算两个整数的和',
      inputDesc: '两个整数，用空格分隔',
      outputDesc: '输出它们的和',
      difficulty: 'EASY',
      timeLimitMs: 1000,
      memoryLimitMb: 128,
      knowledgePoints: '基础,算数',
      testCases: [
        { inputData: '1 2', expectedOutput: '3', hidden: false },
        { inputData: '3 4', expectedOutput: '7', hidden: false }
      ]
    },
    {
      type: 'SINGLE_CHOICE',
      title: 'JavaScript数据类型',
      description: '下列哪个不是JavaScript的原始数据类型？',
      difficulty: 'EASY',
      timeLimitMs: 5000,
      memoryLimitMb: 64,
      knowledgePoints: 'JavaScript,数据类型',
      choiceOptions: ['string', 'number', 'object', 'undefined'],
      choiceCorrectOption: 'C'
    },
    {
      type: 'MULTIPLE_CHOICE',
      title: '排序算法识别',
      description: '下列哪些是排序算法？（多选）',
      difficulty: 'EASY',
      timeLimitMs: 5000,
      memoryLimitMb: 64,
      knowledgePoints: '算法,排序',
      choiceOptions: ['冒泡排序', '快速排序', '二分查找', '归并排序'],
      choiceCorrectOption: 'A,B,D'
    }
  ]

  const blob = new Blob([JSON.stringify(example, null, 2)], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = 'question_example.json'
  a.click()
  URL.revokeObjectURL(url)
  ElMessage.success('JSON示例已下载')
}

watch(dialogVisible, (val) => {
  if (val) {
    activeTab.value = 'table'
    tableData.value = []
    jsonText.value = ''
    uploadedFileData.value = []
  }
})
</script>

<style scoped>
.table-mode {
  padding: var(--spacing-3) 0;
}

.toolbar {
  margin-bottom: var(--spacing-3);
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.toolbar .tip {
  color: var(--color-text-placeholder);
  font-size: var(--font-size-xs);
  margin-left: auto;
}

.json-mode {
  padding: var(--spacing-3) 0;
}

.json-input {
  margin-top: var(--spacing-4);
}

.format-help {
  font-size: var(--font-size-sm);
}

.format-help ul {
  margin: var(--spacing-2) 0;
  padding-left: var(--spacing-5);
}

.format-help code {
  background: var(--color-bg-tertiary);
  padding: 2px var(--spacing-2);
  border-radius: var(--radius-xs);
  color: var(--color-text-regular);
}

.template-mode {
  padding: var(--spacing-3) 0;
}

.template-buttons {
  margin: var(--spacing-5) 0;
  display: flex;
  gap: var(--spacing-3);
}

.template-help {
  background: var(--color-bg-secondary);
  padding: var(--spacing-4);
  border-radius: var(--radius-xs);
  margin-top: var(--spacing-4);
  font-size: var(--font-size-sm);
}

.template-help h4 {
  margin: 0 0 var(--spacing-3) 0;
}

.template-help ol {
  margin: 0;
  padding-left: var(--spacing-5);
}

.template-help code {
  background: var(--color-border-light);
  padding: 2px var(--spacing-2);
  border-radius: var(--radius-xs);
}

.dialog-footer {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.count-tag {
  margin-right: auto;
}

.el-icon--upload {
  font-size: 50px;
  color: var(--color-text-placeholder);
  margin-bottom: var(--spacing-3);
}
</style>
