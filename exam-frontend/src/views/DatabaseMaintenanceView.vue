<template>
  <div class="db-maintenance-page" v-if="userStore.userRole === 'SUPER_ADMIN'">
    <el-card>
      <template #header>
        <h2>数据库维护管理</h2>
      </template>

      <el-tabs v-model="activeTab">
        <!-- 表概览 -->
        <el-tab-pane label="表概览" name="tables">
          <el-table
            v-loading="tablesLoading"
            :data="tables"
            stripe
            row-key="tableName"
            @expand-change="handleExpandChange"
          >
            <el-table-column type="expand">
              <template #default="{ row }">
                <div class="expand-content" v-loading="expandLoading">
                  <el-descriptions title="列信息" :column="2" border size="small" v-if="expandData.get(row.tableName)?.columns?.length">
                    <el-descriptions-item
                      v-for="col in expandData.get(row.tableName).columns"
                      :key="col.columnName"
                      :label="col.columnName"
                    >
                      <el-tag size="small" type="info">{{ col.columnType }}</el-tag>
                      <span v-if="col.isNullable === 'NO'" style="margin-left:4px">
                        <el-tag size="small" type="danger">NOT NULL</el-tag>
                      </span>
                      <span v-if="col.columnKey" style="margin-left:4px">
                        <el-tag size="small" type="warning">{{ col.columnKey }}</el-tag>
                      </span>
                      <span v-if="col.columnDefault !== null" style="margin-left:4px;color:var(--color-text-secondary)">
                        默认: {{ col.columnDefault }}
                      </span>
                    </el-descriptions-item>
                  </el-descriptions>
                  <el-empty v-if="!expandData.get(row.tableName)?.columns?.length && !expandLoading" description="暂无列信息" :image-size="40" />

                  <el-descriptions title="索引信息" :column="2" border size="small" style="margin-top:16px" v-if="expandData.get(row.tableName)?.indexes?.length">
                    <el-descriptions-item
                      v-for="idx in expandData.get(row.tableName).indexes"
                      :key="idx.indexName"
                      :label="idx.indexName"
                    >
                      <el-tag size="small">{{ idx.columnName }}</el-tag>
                      <span v-if="idx.nonUnique === 0" style="margin-left:4px">
                        <el-tag size="small" type="success">UNIQUE</el-tag>
                      </span>
                      <span v-if="idx.indexType" style="margin-left:4px;color:var(--color-text-secondary)">
                        {{ idx.indexType }}
                      </span>
                    </el-descriptions-item>
                  </el-descriptions>
                  <el-empty v-if="!expandData.get(row.tableName)?.indexes?.length && !expandLoading" description="暂无索引信息" :image-size="40" />
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="tableName" label="表名" min-width="180" />
            <el-table-column prop="tableRows" label="行数" width="100" />
            <el-table-column label="数据大小" width="120">
              <template #default="{ row }">{{ formatSize(row.dataLength) }}</template>
            </el-table-column>
            <el-table-column label="索引大小" width="120">
              <template #default="{ row }">{{ formatSize(row.indexLength) }}</template>
            </el-table-column>
            <el-table-column prop="autoIncrement" label="自增值" width="100">
              <template #default="{ row }">{{ row.autoIncrement || '-' }}</template>
            </el-table-column>
            <el-table-column label="创建时间" width="180">
              <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="更新时间" width="180">
              <template #default="{ row }">{{ formatDate(row.updateTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="160" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" size="small" :loading="analyzeLoading === row.tableName" @click="handleAnalyze(row)">
                  分析
                </el-button>
                <el-button type="warning" size="small" :loading="optimizeLoading === row.tableName" @click="handleOptimize(row)">
                  优化
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!tablesLoading && tables.length === 0" description="暂无表信息" />
        </el-tab-pane>

        <!-- 慢查询 -->
        <el-tab-pane label="慢查询" name="slowQueries">
          <div class="filter-row">
            <el-date-picker
              v-model="slowQueryTimeRange"
              type="datetimerange"
              range-separator="至"
              start-placeholder="开始时间"
              end-placeholder="结束时间"
              format="YYYY-MM-DD HH:mm:ss"
              value-format="YYYY-MM-DD HH:mm:ss"
              style="margin-right: 12px"
            />
            <el-button type="primary" @click="loadSlowQueries">查询</el-button>
          </div>

          <el-table v-loading="slowQueryLoading" :data="slowQueries" stripe style="margin-top: 16px">
            <el-table-column prop="sqlText" label="查询语句" min-width="300" show-overflow-tooltip />
            <el-table-column label="执行时间" width="120">
              <template #default="{ row }">{{ row.queryTime || '-' }}</template>
            </el-table-column>
            <el-table-column label="锁时间" width="100">
              <template #default="{ row }">{{ row.lockTime || '-' }}</template>
            </el-table-column>
            <el-table-column prop="rowsExamined" label="扫描行数" width="100" />
            <el-table-column prop="rowsSent" label="返回行数" width="100" />
            <el-table-column label="时间" width="180">
              <template #default="{ row }">{{ formatDate(row.timestamp) }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!slowQueryLoading && slowQueries.length === 0" description="暂无慢查询记录" />
        </el-tab-pane>

        <!-- 维护操作 -->
        <el-tab-pane label="维护操作" name="maintenance">
          <el-card shadow="never" style="margin-bottom: 20px">
            <template #header>
              <span>清理孤立数据</span>
            </template>
            <p style="color:var(--color-text-secondary);margin-bottom:16px">
              清理数据库中不再关联的孤立数据（如无关联考试的结果记录、无关联用户的提交记录等）。操作不可逆，请谨慎执行。
            </p>
            <el-button type="danger" :loading="cleanLoading" @click="handleCleanOrphanData">
              清理孤立数据
            </el-button>
          </el-card>

          <el-card v-if="cleanResult" shadow="never">
            <template #header>
              <span>操作结果</span>
            </template>
            <el-descriptions :column="1" border>
              <el-descriptions-item v-for="(value, key) in cleanResult" :key="key" :label="key">
                {{ value }}
              </el-descriptions-item>
            </el-descriptions>
          </el-card>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { systemMonitorAPI } from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../store/user'

const userStore = useUserStore()
const activeTab = ref('tables')

// ---- 表概览 ----
const tablesLoading = ref(false)
const tables = ref([])
const analyzeLoading = ref('')
const optimizeLoading = ref('')
const expandLoading = ref(false)
const expandData = ref(new Map())

const loadTables = async () => {
  tablesLoading.value = true
  try {
    const res = await systemMonitorAPI.getTables()
    tables.value = res.data || []
  } catch (e) {
    ElMessage.error('加载表信息失败：' + (e.response?.data?.message || e.message))
  } finally {
    tablesLoading.value = false
  }
}

const handleExpandChange = async (row, expandedRows) => {
  if (!expandedRows.includes(row)) {
    expandData.value.delete(row.tableName)
    return
  }
  expandLoading.value = true
  try {
    const [colRes, idxRes] = await Promise.all([
      systemMonitorAPI.getTableColumns(row.tableName),
      systemMonitorAPI.getTableIndexes(row.tableName)
    ])
    expandData.value.set(row.tableName, { columns: colRes.data || [], indexes: idxRes.data || [] })
  } catch (e) {
    ElMessage.error('加载详情失败：' + (e.response?.data?.message || e.message))
  } finally {
    expandLoading.value = false
  }
}

const handleAnalyze = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确定要对表 ${row.tableName} 执行 ANALYZE 操作吗？此操作可能会对表加读锁，请在低峰期执行。`,
      '确认分析',
      { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  analyzeLoading.value = row.tableName
  try {
    await systemMonitorAPI.analyzeTable(row.tableName)
    ElMessage.success(`表 ${row.tableName} 分析完成`)
    loadTables()
  } catch (e) {
    ElMessage.error('分析失败：' + (e.response?.data?.message || e.message))
  } finally {
    analyzeLoading.value = ''
  }
}

const handleOptimize = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确定要对表 ${row.tableName} 执行 OPTIMIZE 操作吗？此操作会锁表，可能导致该表暂时不可用，请在低峰期执行。`,
      '确认优化',
      { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  optimizeLoading.value = row.tableName
  try {
    await systemMonitorAPI.optimizeTable(row.tableName)
    ElMessage.success(`表 ${row.tableName} 优化完成`)
    loadTables()
  } catch (e) {
    ElMessage.error('优化失败：' + (e.response?.data?.message || e.message))
  } finally {
    optimizeLoading.value = ''
  }
}

// ---- 慢查询 ----
const slowQueryLoading = ref(false)
const slowQueries = ref([])
const slowQueryTimeRange = ref(null)

const loadSlowQueries = async () => {
  slowQueryLoading.value = true
  try {
    const params = {}
    if (slowQueryTimeRange.value && slowQueryTimeRange.value.length === 2) {
      params.startTime = slowQueryTimeRange.value[0]
      params.endTime = slowQueryTimeRange.value[1]
    }
    const res = await systemMonitorAPI.getSlowQueries(params)
    slowQueries.value = res.data || []
  } catch (e) {
    ElMessage.error('加载慢查询失败：' + (e.response?.data?.message || e.message))
  } finally {
    slowQueryLoading.value = false
  }
}

// ---- 维护操作 ----
const cleanLoading = ref(false)
const cleanResult = ref(null)

const handleCleanOrphanData = async () => {
  try {
    await ElMessageBox.confirm(
      '确定要清理孤立数据吗？此操作不可逆，请确保已做好数据备份！',
      '确认清理',
      { confirmButtonText: '确认清理', cancelButtonText: '取消', type: 'warning' }
    )
    cleanLoading.value = true
    const res = await systemMonitorAPI.cleanOrphanData()
    cleanResult.value = res.data || { result: '操作完成' }
    ElMessage.success('清理完成')
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('清理失败：' + (e.response?.data?.message || e.message))
    }
  } finally {
    cleanLoading.value = false
  }
}

// ---- 工具函数 ----
const formatSize = (bytes) => {
  if (!bytes && bytes !== 0) return '-'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / (1024 * 1024)).toFixed(1) + ' MB'
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString('zh-CN')
}

onMounted(() => {
  loadTables()
  loadSlowQueries()
})
</script>

<style scoped>
.db-maintenance-page {
  padding: var(--spacing-5);
}
h2 {
  margin: 0;
}
.expand-content {
  padding: var(--spacing-3) var(--spacing-5);
}
.filter-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
}
</style>
