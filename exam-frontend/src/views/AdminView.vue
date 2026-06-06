<template>
  <div class="admin-view">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" class="icon-warning"><Setting /></el-icon>
          <div class="title-text">
            <h1>系统管理</h1>
            <p>用户管理、权限控制、系统配置</p>
          </div>
        </div>
        <div class="header-stats" v-if="userStore.isLoggedIn && userStore.userRole === 'SUPER_ADMIN'">
          <div class="stat-badge">
            <el-icon><User /></el-icon>
            <span>总用户: {{ userPagination.total }}</span>
          </div>
          <div class="stat-badge primary">
            <el-icon><UserFilled /></el-icon>
            <span>学生: {{ studentCount }}</span>
          </div>
          <div class="stat-badge success">
            <el-icon><School /></el-icon>
            <span>教师: {{ teacherCount }}</span>
          </div>
          <div class="stat-badge warning">
            <el-icon><Key /></el-icon>
            <span>管理员: {{ adminCount }}</span>
          </div>
        </div>
      </div>
    </div>

    <div class="page-content">
      <!-- 未登录提示 -->
      <div v-if="!userStore.isLoggedIn" class="auth-prompt">
        <el-card class="prompt-card" shadow="hover">
          <div class="prompt-content">
            <el-icon :size="64" class="icon-warning"><Warning /></el-icon>
            <h2>请先登录</h2>
            <p>登录后即可访问管理后台</p>
            <el-button type="primary" size="large" @click="$router.push('/login')">
              <el-icon><User /></el-icon>
              立即登录
            </el-button>
          </div>
        </el-card>
      </div>

      <!-- 权限不足提示 -->
      <div v-else-if="userStore.userRole !== 'SUPER_ADMIN'" class="auth-prompt">
        <el-card class="prompt-card" shadow="hover">
          <div class="prompt-content">
            <el-icon :size="64" class="icon-secondary"><InfoFilled /></el-icon>
            <h2>权限不足</h2>
            <p>只有超级管理员可以访问此页面</p>
            <el-button @click="$router.push('/')">返回首页</el-button>
          </div>
        </el-card>
      </div>

      <!-- 管理主界面 -->
      <template v-else>
        <!-- 统计卡片 -->
        <el-row :gutter="20" class="stats-row">
          <el-col :xs="24" :sm="12" :md="6">
            <el-card class="stat-card fade-slide-in" shadow="hover">
              <div class="stat-icon blue">
                <el-icon :size="32"><User /></el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-value">{{ userPagination.total }}</div>
                <div class="stat-label">总用户数</div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6">
            <el-card class="stat-card fade-slide-in delay-1" shadow="hover">
              <div class="stat-icon green">
                <el-icon :size="32"><UserFilled /></el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-value">{{ studentCount }}</div>
                <div class="stat-label">学生用户</div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6">
            <el-card class="stat-card fade-slide-in delay-2" shadow="hover">
              <div class="stat-icon orange">
                <el-icon :size="32"><School /></el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-value">{{ teacherCount }}</div>
                <div class="stat-label">教师用户</div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6">
            <el-card class="stat-card fade-slide-in delay-3" shadow="hover">
              <div class="stat-icon red">
                <el-icon :size="32"><Key /></el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-value">{{ adminCount }}</div>
                <div class="stat-label">管理员</div>
              </div>
            </el-card>
          </el-col>
        </el-row>

        <!-- 用户管理表格 -->
        <el-card class="section-card" shadow="never">
          <template #header>
            <div class="card-header">
              <div class="header-left">
                <span class="header-title">用户管理</span>
                <el-tag type="info" effect="plain">共 {{ userPagination.total }} 位用户</el-tag>
              </div>
              <div class="header-right">
                <el-input
                  v-model="searchKeyword"
                  placeholder="搜索用户名/姓名/邮箱"
                  :prefix-icon="Search"
                  clearable
                  class="filter-input"
                />
                <el-select v-model="filterRole" placeholder="全部角色" clearable class="filter-select">
                  <el-option label="学生" value="STUDENT" />
                  <el-option label="教师" value="TEACHER" />
                  <el-option label="管理员" value="SUPER_ADMIN" />
                </el-select>
                <el-button type="success" @click="openImportUsersDialog" class="action-button">
                  批量导入
                </el-button>
                <el-button type="warning" @click="openCreateUserDialog" class="action-button">
                  创建用户
                </el-button>
                <el-button @click="downloadImportTemplate" class="action-button">
                  下载模板
                </el-button>
                <el-button type="primary" @click="userPagination.refresh()" :loading="adminUsersLoading" :icon="Refresh">
                  刷新
                </el-button>
              </div>
            </div>
          </template>

          <el-table
            :data="adminUsers"
            border
            stripe
            class="full-width-table"
            v-loading="adminUsersLoading"
          >
            <el-table-column prop="id" label="ID" width="70" sortable />
            <el-table-column prop="username" label="用户名" min-width="120" />
            <el-table-column prop="realName" label="真实姓名" min-width="120" />
            <el-table-column prop="email" label="邮箱" min-width="180" />
            <el-table-column prop="role" label="角色" width="120">
              <template #default="scope">
                <el-tag :type="getRoleType(scope.row.role)" effect="light">
                  {{ getRoleLabel(scope.row.role) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="380" fixed="right">
              <template #default="scope">
                <el-button
                  size="small"
                  type="primary"
                  :icon="Edit"
                  @click="openChangeRole(scope.row)"
                  :disabled="scope.row.role === 'SUPER_ADMIN' && isCurrentUser(scope.row)"
                >
                  修改角色
                </el-button>
                <el-button
                  size="small"
                  type="warning"
                  @click="handleResetPassword(scope.row)"
                  :disabled="scope.row.role === 'SUPER_ADMIN'"
                >
                  重置密码
                </el-button>
                <el-button
                  size="small"
                  type="danger"
                  :icon="Delete"
                  @click="deleteUser(scope.row)"
                  :disabled="scope.row.role === 'SUPER_ADMIN'"
                >
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <!-- 分页 -->
          <div class="pagination-wrapper">
            <el-pagination
              v-model:current-page="userPagination.currentPage.value"
              v-model:page-size="userPagination.pageSize.value"
              :page-sizes="[10, 20, 50, 100]"
              :total="userPagination.total"
              layout="total, sizes, prev, pager, next"
              background
              @current-change="userPagination.loadPage"
              @size-change="userPagination.changeSize"
            />
          </div>
        </el-card>

        <el-card class="section-card spaced-card" shadow="never">
          <template #header>
            <div class="card-header">
              <div class="header-left">
                <span class="header-title">邮件通知服务</span>
                <el-tag :type="emailStatus.emailConfigured ? 'success' : 'danger'" effect="plain">
                  {{ emailStatus.emailConfigured ? '已配置' : '未配置' }}
                </el-tag>
                <el-tag v-if="emailStatus.emailConfigured" :type="emailStatus.emailEnabled ? 'success' : 'warning'" effect="plain" class="tag-spaced">
                  {{ emailStatus.emailEnabled ? '已启用' : '已关闭' }}
                </el-tag>
              </div>
              <div class="header-right">
                <el-button type="primary" @click="loadEmailStatus" :loading="emailStatusLoading" :icon="Refresh">刷新</el-button>
              </div>
            </div>
          </template>

          <div v-loading="emailStatusLoading">
            <el-alert
              v-if="!emailStatus.emailConfigured"
              title="邮件服务未配置"
              type="warning"
              :closable="false"
              show-icon
              class="alert-spaced"
            >
              <template #default>
                请在环境变量中设置 <strong>MAIL_USERNAME</strong> 和 <strong>MAIL_PASSWORD</strong>，
                并在 <strong>.env</strong> 文件中配置 SMTP 服务器信息后重启后端服务。
              </template>
            </el-alert>

            <el-alert
              v-if="emailStatus.emailConfigured && !emailStatus.emailEnabled"
              title="邮件通知已关闭"
              type="info"
              :closable="false"
              show-icon
              class="alert-spaced"
            >
              <template #default>
                邮件服务已配置但未启用。请在下方系统参数配置中将 <strong>email.notification_enabled</strong> 设为 <strong>true</strong>。
              </template>
            </el-alert>

            <el-descriptions :column="2" border v-if="emailStatus.emailConfigured">
              <el-descriptions-item label="邮件服务状态">
                <el-tag :type="emailStatus.emailEnabled ? 'success' : 'info'" size="small">
                  {{ emailStatus.emailEnabled ? '运行中' : '已关闭' }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="SMTP配置">
                <el-tag type="success" size="small">已配置</el-tag>
              </el-descriptions-item>
            </el-descriptions>

            <div v-if="emailStatus.emailConfigured && emailStatus.emailEnabled" class="email-test-section">
              <el-form :inline="true">
                <el-form-item label="测试收件邮箱">
                  <el-input v-model="testEmailAddress" placeholder="请输入收件人邮箱" class="filter-input-wide" />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" @click="sendTestEmail" :loading="testEmailLoading">发送测试邮件</el-button>
                </el-form-item>
              </el-form>
              <el-alert
                v-if="testEmailResult"
                :title="testEmailResult.message"
                :type="testEmailResult.success ? 'success' : 'error'"
                :closable="true"
                show-icon
                class="alert-tight"
              />
            </div>
          </div>
        </el-card>

        <el-card class="section-card spaced-card" shadow="never">
          <template #header>
            <div class="card-header">
              <div class="header-left">
                <span class="header-title">角色权限配置</span>
                <el-tag type="warning" effect="plain">共 {{ filteredPermissions.length }} 条权限</el-tag>
              </div>
              <div class="header-right">
                <el-select v-model="permissionRoleFilter" placeholder="筛选角色" clearable class="filter-select-wide">
                  <el-option label="学生" value="STUDENT" />
                  <el-option label="教师" value="TEACHER" />
                  <el-option label="管理员" value="SUPER_ADMIN" />
                </el-select>
                <el-button type="primary" @click="openAddPermission">新增权限</el-button>
                <el-button @click="loadRolePermissions" :loading="rolePermissionsLoading" :icon="Refresh">刷新</el-button>
              </div>
            </div>
          </template>

          <el-table :data="filteredPermissions" border stripe class="full-width-table" v-loading="rolePermissionsLoading">
            <el-table-column prop="role" label="角色" width="120">
              <template #default="scope">
                <el-tag :type="getRoleType(scope.row.role)" effect="light">{{ getRoleLabel(scope.row.role) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="module" label="模块" width="140" />
            <el-table-column prop="permission" label="权限标识" min-width="180" />
            <el-table-column prop="description" label="描述" min-width="220" show-overflow-tooltip />
            <el-table-column prop="createdAt" label="创建时间" width="180">
              <template #default="scope">{{ formatDateTime(scope.row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="scope">
                <el-button size="small" type="danger" :icon="Delete" @click="deletePermission(scope.row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card class="section-card spaced-card" shadow="never">
          <template #header>
            <div class="card-header">
              <div class="header-left">
                <span class="header-title">资源权限配置</span>
                <el-tag type="danger" effect="plain">共 {{ resourcePermissions.length }} 条资源授权</el-tag>
              </div>
              <div class="header-right">
                <el-select v-model="resourceFilter.resourceType" class="filter-select-resource" @change="handleResourceFilterTypeChange">
                  <el-option label="题目" value="QUESTION" />
                  <el-option label="课程" value="COURSE" />
                  <el-option label="考试" value="EXAM" />
                  <el-option label="班级" value="CLASS" />
                </el-select>
                <el-select
                  v-model="resourceFilter.resourceId"
                  filterable
                  clearable
                  placeholder="选择资源"
                  class="filter-select-resource-wide"
                  :loading="resourceOptionsLoading"
                  @visible-change="handleResourceSelectVisible"
                >
                  <el-option
                    v-for="item in resourceOptions"
                    :key="item.id"
                    :label="getResourceLabel(item, resourceFilter.resourceType)"
                    :value="String(item.id)"
                  />
                </el-select>
                <el-button type="primary" @click="loadResourcePermissions" :loading="resourcePermissionsLoading">查询授权</el-button>
                <el-button @click="openGrantResourcePermission">新增授权</el-button>
              </div>
            </div>
          </template>

          <el-table :data="resourcePermissions" border stripe class="full-width-table" v-loading="resourcePermissionsLoading">
            <el-table-column prop="resourceType" label="资源类型" width="120" />
            <el-table-column prop="resourceId" label="资源ID" width="100" />
            <el-table-column prop="userId" label="用户ID" width="100" />
            <el-table-column label="用户名" min-width="140">
              <template #default="scope">{{ getUsernameById(scope.row.userId) }}</template>
            </el-table-column>
            <el-table-column prop="permissionType" label="权限类型" width="120" />
            <el-table-column prop="grantedBy" label="授权人ID" width="110" />
            <el-table-column prop="createdAt" label="创建时间" width="180">
              <template #default="scope">{{ formatDateTime(scope.row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="scope">
                <el-button size="small" type="danger" :icon="Delete" @click="deleteResourcePermission(scope.row)">撤销</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card class="section-card spaced-card" shadow="never">
          <template #header>
            <div class="card-header">
              <div class="header-left">
                <span class="header-title">操作日志审计</span>
                <el-tag type="success" effect="plain">共 {{ auditLogsTotal }} 条日志</el-tag>
              </div>
              <div class="header-right">
                <el-input v-model="auditUserIdFilter" placeholder="按用户ID筛选" clearable class="filter-input-narrow" />
                <el-input v-model="auditModuleFilter" placeholder="按模块筛选" clearable class="filter-input-medium" />
                <el-date-picker
                  v-model="auditDateRange"
                  type="datetimerange"
                  range-separator="至"
                  start-placeholder="开始时间"
                  end-placeholder="结束时间"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  class="filter-daterange"
                />
                <el-button type="primary" @click="searchAuditLogs" :loading="auditLogsLoading">查询</el-button>
                <el-button @click="exportAuditLogs" :disabled="!auditLogs.length" :loading="exportingAuditLogs">导出</el-button>
                <el-button @click="resetAuditFilter">重置</el-button>
              </div>
            </div>
          </template>

          <el-table :data="auditLogs" border stripe class="full-width-table" v-loading="auditLogsLoading">
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="username" label="用户名" width="140" />
            <el-table-column prop="module" label="模块" width="140" />
            <el-table-column prop="operation" label="操作" min-width="160" />
            <el-table-column prop="method" label="方法" width="110" />
            <el-table-column prop="status" label="状态" width="100">
              <template #default="scope">
                <el-tag :type="scope.row.status === 1 ? 'success' : 'danger'">{{ scope.row.status === 1 ? '成功' : '失败' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="executionTime" label="耗时(ms)" width="110" />
            <el-table-column prop="createdAt" label="时间" width="180">
              <template #default="scope">{{ formatDateTime(scope.row.createdAt) }}</template>
            </el-table-column>
          </el-table>
          <div class="pagination-wrapper">
            <el-pagination
              v-model:current-page="auditLogsPage"
              v-model:page-size="auditLogsPageSize"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              :total="auditLogsTotal"
              @size-change="handleAuditLogsPageSizeChange"
              @current-change="handleAuditLogsPageChange"
            />
          </div>
        </el-card>

        <el-card class="section-card spaced-card" shadow="never">
          <template #header>
            <div class="card-header">
              <div class="header-left">
                <span class="header-title">登录日志审计</span>
                <el-tag type="info" effect="plain">共 {{ loginLogsTotal }} 条日志</el-tag>
              </div>
              <div class="header-right">
                <el-input v-model="loginLogUsernameFilter" placeholder="按用户名筛选" clearable class="filter-input-medium" />
                <el-select v-model="loginLogStatusFilter" placeholder="登录状态" clearable class="filter-select">
                  <el-option label="成功" :value="1" />
                  <el-option label="失败" :value="0" />
                </el-select>
                <el-date-picker
                  v-model="loginLogDateRange"
                  type="datetimerange"
                  range-separator="至"
                  start-placeholder="开始时间"
                  end-placeholder="结束时间"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  class="filter-daterange"
                />
                <el-button type="primary" @click="searchLoginLogs" :loading="loginLogsLoading">查询</el-button>
                <el-button @click="exportLoginLogs" :disabled="!loginLogs.length" :loading="exportingLoginLogs">导出</el-button>
                <el-button @click="resetLoginLogFilter">重置</el-button>
              </div>
            </div>
          </template>

          <el-table :data="loginLogs" border stripe class="full-width-table" v-loading="loginLogsLoading">
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="username" label="用户名" width="140" />
            <el-table-column prop="ipAddress" label="IP地址" width="150" />
            <el-table-column prop="location" label="位置" width="140" />
            <el-table-column prop="loginStatus" label="登录状态" width="100">
              <template #default="scope">
                <el-tag :type="scope.row.loginStatus === 1 ? 'success' : 'danger'">{{ scope.row.loginStatus === 1 ? '成功' : '失败' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="failureReason" label="失败原因" min-width="180" show-overflow-tooltip />
            <el-table-column prop="createdAt" label="时间" width="180">
              <template #default="scope">{{ formatDateTime(scope.row.createdAt) }}</template>
            </el-table-column>
          </el-table>
          <div class="pagination-wrapper">
            <el-pagination
              v-model:current-page="loginLogsPage"
              v-model:page-size="loginLogsPageSize"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              :total="loginLogsTotal"
              @size-change="handleLoginLogsPageSizeChange"
              @current-change="handleLoginLogsPageChange"
            />
          </div>
        </el-card>

        <el-card class="section-card spaced-card" shadow="never">
          <template #header>
            <div class="card-header">
              <div class="header-left">
                <span class="header-title">数据备份管理</span>
                <el-tag type="primary" effect="plain">共 {{ backups.length }} 个备份</el-tag>
              </div>
              <div class="header-right">
                <el-select v-model="backupType" placeholder="备份类型" class="filter-select">
                  <el-option label="完整备份" value="FULL" />
                  <el-option label="增量备份" value="INCREMENTAL" />
                </el-select>
                <el-button type="primary" @click="createBackup" :loading="backupCreating">
                  <el-icon><FolderAdd /></el-icon>创建备份
                </el-button>
                <el-button @click="loadBackups" :loading="backupsLoading" :icon="Refresh">刷新</el-button>
              </div>
            </div>
          </template>

          <el-table :data="backups" border stripe class="full-width-table" v-loading="backupsLoading">
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="filename" label="文件名" min-width="220" show-overflow-tooltip />
            <el-table-column prop="backupType" label="类型" width="100">
              <template #default="scope">
                <el-tag :type="scope.row.backupType === 'FULL' ? 'primary' : 'success'" size="small">
                  {{ scope.row.backupType === 'FULL' ? '完整' : '增量' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="fileSize" label="大小" width="100">
              <template #default="scope">{{ formatFileSize(scope.row.fileSize) }}</template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="100">
              <template #default="scope">
                <el-tag :type="getBackupStatusType(scope.row.status)" size="small">
                  {{ getBackupStatusLabel(scope.row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="创建时间" width="180">
              <template #default="scope">{{ formatDateTime(scope.row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="240" fixed="right">
              <template #default="scope">
                <el-button size="small" type="primary" @click="downloadBackup(scope.row)" :disabled="scope.row.status !== 'COMPLETED'">下载</el-button>
                <el-button size="small" type="warning" @click="restoreBackupConfirm(scope.row)" :disabled="scope.row.status !== 'COMPLETED'">恢复</el-button>
                <el-button size="small" type="danger" @click="deleteBackupConfirm(scope.row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card class="section-card spaced-card" shadow="never">
          <template #header>
            <div class="card-header">
              <div class="header-left">
                <span class="header-title">系统参数配置</span>
                <el-tag type="success" effect="plain">共 {{ systemConfigs.length }} 项配置</el-tag>
              </div>
              <div class="header-right">
                <el-button type="primary" @click="loadSystemConfigs" :loading="configsLoading" :icon="Refresh">刷新</el-button>
              </div>
            </div>
          </template>

          <el-table :data="systemConfigs" border stripe class="full-width-table" v-loading="configsLoading">
            <el-table-column prop="configKey" label="配置项" min-width="200" />
            <el-table-column prop="configValue" label="配置值" min-width="200">
              <template #default="scope">
                <el-input v-if="editingConfig === scope.row.id" v-model="scope.row.configValue" size="small" />
                <span v-else>{{ scope.row.configValue }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="description" label="说明" min-width="200" show-overflow-tooltip />
            <el-table-column prop="updatedAt" label="更新时间" width="180">
              <template #default="scope">{{ formatDateTime(scope.row.updatedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="scope">
                <el-button v-if="editingConfig !== scope.row.id" size="small" type="primary" link @click="startEditConfig(scope.row)">编辑</el-button>
                <template v-else>
                  <el-button size="small" type="success" link @click="saveConfig(scope.row)">保存</el-button>
                  <el-button size="small" link @click="cancelEditConfig">取消</el-button>
                </template>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card class="section-card spaced-card" shadow="never">
          <template #header>
            <div class="card-header">
              <div class="header-left">
                <span class="header-title">系统运行状态</span>
                <el-tag :type="systemHealth?.status === 'UP' ? 'success' : 'danger'" effect="plain">
                  {{ systemHealth?.status === 'UP' ? '运行正常' : '异常' }}
                </el-tag>
              </div>
              <div class="header-right">
                <el-button type="primary" @click="loadSystemStatus" :loading="statusLoading" :icon="Refresh">刷新</el-button>
              </div>
            </div>
          </template>

          <div v-if="systemStatus" class="status-grid">
            <div class="status-section">
              <h4>应用信息</h4>
              <div class="status-item"><span class="label">应用名称:</span><span class="value">{{ systemStatus.application?.name }}</span></div>
              <div class="status-item"><span class="label">运行时长:</span><span class="value">{{ systemStatus.application?.uptime }}</span></div>
              <div class="status-item"><span class="label">Java版本:</span><span class="value">{{ systemStatus.application?.javaVersion }}</span></div>
            </div>
            <div class="status-section">
              <h4>JVM内存</h4>
              <div class="status-item"><span class="label">最大内存:</span><span class="value">{{ systemStatus.jvm?.maxMemory }}</span></div>
              <div class="status-item"><span class="label">已用内存:</span><span class="value">{{ systemStatus.jvm?.usedMemory }}</span></div>
              <div class="status-item"><span class="label">可用处理器:</span><span class="value">{{ systemStatus.jvm?.availableProcessors }}</span></div>
            </div>
            <div class="status-section">
              <h4>操作系统</h4>
              <div class="status-item"><span class="label">系统:</span><span class="value">{{ systemStatus.os?.name }} {{ systemStatus.os?.version }}</span></div>
              <div class="status-item"><span class="label">架构:</span><span class="value">{{ systemStatus.os?.arch }}</span></div>
              <div class="status-item"><span class="label">系统负载:</span><span class="value">{{ systemStatus.os?.systemLoadAverage?.toFixed(2) }}</span></div>
            </div>
            <div class="status-section">
              <h4>服务状态</h4>
              <div class="status-item">
                <span class="label">数据库:</span>
                <el-tag :type="systemStatus.database?.connected ? 'success' : 'danger'" size="small">
                  {{ systemStatus.database?.connected ? '正常' : '异常' }}
                </el-tag>
              </div>
              <div class="status-item">
                <span class="label">Redis:</span>
                <el-tag :type="systemStatus.redis?.connected ? 'success' : 'danger'" size="small">
                  {{ systemStatus.redis?.connected ? '正常' : '异常' }}
                </el-tag>
              </div>
            </div>
          </div>
          <el-empty v-else description="暂无系统状态数据" class="empty-state" />
        </el-card>
      </template>
    </div>

    <!-- 修改角色对话框 -->
    <el-dialog
      v-model="roleDialogVisible"
      title="修改用户角色"
      width="400px"
      :close-on-click-modal="false"
    >
      <div v-if="selectedUser" class="role-dialog-content">
        <div class="user-info">
          <p><strong>用户名:</strong> {{ selectedUser.username }}</p>
          <p><strong>当前角色:</strong> <el-tag :type="getRoleType(selectedUser.role)">{{ getRoleLabel(selectedUser.role) }}</el-tag></p>
        </div>
        <el-form label-width="80px">
          <el-form-item label="新角色">
            <el-select v-model="newRole" placeholder="请选择新角色" class="full-width">
              <el-option label="学生" value="STUDENT">
                <div class="role-option">
                  <el-icon class="icon-primary"><UserFilled /></el-icon>
                  <span>学生 - 可参加考试和练习</span>
                </div>
              </el-option>
              <el-option label="教师" value="TEACHER">
                <div class="role-option">
                  <el-icon class="icon-success"><School /></el-icon>
                  <span>教师 - 可管理题库和考试</span>
                </div>
              </el-option>
              <el-option label="管理员" value="SUPER_ADMIN">
                <div class="role-option">
                  <el-icon class="icon-warning"><Key /></el-icon>
                  <span>管理员 - 拥有所有权限</span>
                </div>
              </el-option>
            </el-select>
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmChangeRole" :loading="changingRole">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="permissionDialogVisible"
      title="新增角色权限"
      width="460px"
      :close-on-click-modal="false"
    >
      <el-form label-width="90px">
        <el-form-item label="角色">
          <el-select v-model="permissionForm.role" class="full-width">
            <el-option label="学生" value="STUDENT" />
            <el-option label="教师" value="TEACHER" />
            <el-option label="管理员" value="SUPER_ADMIN" />
          </el-select>
        </el-form-item>
        <el-form-item label="模块">
          <el-input v-model="permissionForm.module" placeholder="例如：课程管理" />
        </el-form-item>
        <el-form-item label="权限标识">
          <el-input v-model="permissionForm.permission" placeholder="例如：course:view" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="permissionForm.description" type="textarea" :rows="3" placeholder="请输入权限描述" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="permissionDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="savePermission" :loading="permissionSaving">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="resourcePermissionDialogVisible"
      title="新增资源授权"
      width="460px"
      :close-on-click-modal="false"
    >
      <el-form label-width="90px">
        <el-form-item label="资源类型">
          <el-select v-model="resourcePermissionForm.resourceType" class="full-width" @change="handleGrantResourceTypeChange">
            <el-option label="题目" value="QUESTION" />
            <el-option label="课程" value="COURSE" />
            <el-option label="考试" value="EXAM" />
            <el-option label="班级" value="CLASS" />
          </el-select>
        </el-form-item>
        <el-form-item label="资源对象">
          <el-select
            v-model="resourcePermissionForm.resourceId"
            filterable
            clearable
            placeholder="请选择资源"
            class="full-width"
            :loading="resourceOptionsLoading"
          >
            <el-option
              v-for="item in resourceOptions"
              :key="item.id"
              :label="getResourceLabel(item, resourcePermissionForm.resourceType)"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="授权用户">
          <el-select v-model="resourcePermissionForm.userId" filterable remote :remote-method="searchUsersForPermission" :loading="userSearchLoading" class="full-width" placeholder="输入用户名搜索">
            <el-option
              v-for="user in userSearchResults"
              :key="user.id"
              :label="`${user.username} (${getRoleLabel(user.role)})`"
              :value="user.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="权限类型">
          <el-select v-model="resourcePermissionForm.permissionType" class="full-width">
            <el-option label="查看" value="VIEW" />
            <el-option label="编辑" value="EDIT" />
            <el-option label="管理" value="MANAGE" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resourcePermissionDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveResourcePermission" :loading="resourcePermissionSaving">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="importUsersDialogVisible"
      title="批量导入教师/学生账号"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-alert
        title="仅支持 .xlsx 文件，首行作为表头，列顺序为：用户名、密码、姓名、邮箱、角色"
        type="info"
        :closable="false"
        show-icon
        class="alert-spaced"
      />
      <el-form label-width="110px">
        <el-form-item label="默认角色">
          <el-select v-model="importDefaultRole" class="full-width">
            <el-option label="学生" value="STUDENT" />
            <el-option label="教师" value="TEACHER" />
          </el-select>
        </el-form-item>
        <el-form-item label="选择文件">
          <el-upload
            :auto-upload="false"
            :limit="1"
            accept=".xlsx"
            :on-change="handleImportFileChange"
            :on-remove="handleImportFileRemove"
            :file-list="importFileList"
          >
            <el-button type="primary">选择 Excel 文件</el-button>
            <template #tip>
              <div class="el-upload__tip">密码为空时默认使用 `123456`，角色为空时使用上方默认角色。</div>
            </template>
          </el-upload>
        </el-form-item>
        <el-form-item label="模板下载">
          <el-button @click="downloadImportTemplate">下载 Excel 模板</el-button>
        </el-form-item>
      </el-form>

      <div v-if="importResult" class="import-result">
        <el-descriptions :column="3" border>
          <el-descriptions-item label="总条数">{{ importResult.total }}</el-descriptions-item>
          <el-descriptions-item label="成功">{{ importResult.successCount }}</el-descriptions-item>
          <el-descriptions-item label="失败">{{ importResult.failureCount }}</el-descriptions-item>
        </el-descriptions>
        <div v-if="importResult.errors?.length" class="import-errors">
          <div class="import-error-title">错误明细</div>
          <el-scrollbar max-height="180px">
            <div v-for="(error, index) in importResult.errors" :key="index" class="import-error-item">
              {{ error }}
            </div>
          </el-scrollbar>
        </div>
      </div>

      <template #footer>
        <el-button @click="importUsersDialogVisible = false">关闭</el-button>
        <el-button type="primary" @click="submitImportUsers" :loading="importUsersLoading">开始导入</el-button>
      </template>
    </el-dialog>

    <!-- 创建用户对话框 -->
    <el-dialog
      v-model="createUserDialogVisible"
      title="创建用户"
      width="500px"
      :close-on-click-modal="false"
    >
      <el-form :model="createUserForm" label-width="80px">
        <el-form-item label="用户名">
          <el-input v-model="createUserForm.username" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="createUserForm.password" type="password" show-password placeholder="请输入密码" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="createUserForm.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="真实姓名">
          <el-input v-model="createUserForm.realName" placeholder="请输入真实姓名" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="createUserForm.role" placeholder="请选择角色" class="full-width">
            <el-option label="学生" value="STUDENT" />
            <el-option label="教师" value="TEACHER" />
            <el-option label="管理员" value="SUPER_ADMIN" />
          </el-select>
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="createUserForm.phone" placeholder="请输入手机号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createUserDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitCreateUser" :loading="createUserLoading">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import * as XLSX from 'xlsx'
import { useUserStore } from '../store/user'
import { adminAPI, permissionAPI, auditLogAPI, loginLogAPI, questionAPI, courseAPI, examAPI, classAPI, backupAPI, systemConfigAPI, systemMonitorAPI, notificationAPI } from '../api'
import { usePagination } from '../composables/usePagination'
import { ElMessageBox, ElMessage } from 'element-plus'
import {
  Setting, User, UserFilled, School, Key, Warning, InfoFilled,
  Search, Refresh, Edit, Delete, FolderAdd
} from '@element-plus/icons-vue'

const userStore = useUserStore()

// 用户分页
const searchKeyword = ref('')
const filterRole = ref('')
const userPagination = usePagination(adminAPI.pageUsers, {
  defaultSize: 20,
  immediate: false,
  filters: { keyword: '', role: '' }
})

// 搜索/筛选变化时重新请求（带防抖）
let searchTimer = null
watch([searchKeyword, filterRole], () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    userPagination.setFilters({
      keyword: searchKeyword.value?.trim() || '',
      role: filterRole.value || ''
    })
  }, 300)
})

// 兼容旧引用
const adminUsers = computed(() => userPagination.data.value)
const adminUsersLoading = computed(() => userPagination.loading.value)

const importUsersDialogVisible = ref(false)
const importUsersLoading = ref(false)
const importDefaultRole = ref('STUDENT')
const importFile = ref(null)
const importFileList = ref([])
const importResult = ref(null)

// 角色对话框
const roleDialogVisible = ref(false)
const selectedUser = ref(null)
const newRole = ref('')
const changingRole = ref(false)
const rolePermissions = ref([])
const rolePermissionsLoading = ref(false)
const permissionRoleFilter = ref('')
const permissionDialogVisible = ref(false)
const permissionSaving = ref(false)
const permissionForm = ref({
  role: 'TEACHER',
  permission: '',
  module: '',
  description: ''
})
const resourcePermissions = ref([])
const resourcePermissionsLoading = ref(false)
const resourceOptions = ref([])
const resourceOptionsLoading = ref(false)
const resourceFilter = ref({
  resourceType: 'QUESTION',
  resourceId: ''
})
const resourcePermissionDialogVisible = ref(false)
const resourcePermissionSaving = ref(false)
const userSearchLoading = ref(false)
const userSearchResults = ref([])

// 远程搜索用户（用于授权用户下拉列表）
const searchUsersForPermission = async (query) => {
  if (!query) {
    userSearchResults.value = adminUsers.value.slice(0, 20)
    return
  }
  userSearchLoading.value = true
  try {
    const res = await adminAPI.searchUsers(query)
    userSearchResults.value = res.data || []
  } catch (e) {
    userSearchResults.value = adminUsers.value.filter(u => u.username.includes(query))
  } finally {
    userSearchLoading.value = false
  }
}
const resourcePermissionForm = ref({
  resourceType: 'QUESTION',
  resourceId: null,
  userId: null,
  permissionType: 'VIEW'
})
const auditLogs = ref([])
const auditLogsLoading = ref(false)
const auditLogsPage = ref(1)
const auditLogsPageSize = ref(20)
const auditLogsTotal = ref(0)
const auditUserIdFilter = ref('')
const auditModuleFilter = ref('')
const auditDateRange = ref([])
const loginLogs = ref([])
const loginLogsLoading = ref(false)
const loginLogsPage = ref(1)
const loginLogsPageSize = ref(20)
const loginLogsTotal = ref(0)
const loginLogUsernameFilter = ref('')
const loginLogStatusFilter = ref('')
const loginLogDateRange = ref([])

const backups = ref([])
const backupsLoading = ref(false)
const backupCreating = ref(false)
const backupType = ref('FULL')

const systemConfigs = ref([])
const configsLoading = ref(false)
const editingConfig = ref(null)
const editConfigOriginalValue = ref('')
const systemStatus = ref(null)
const systemHealth = ref(null)
const statusLoading = ref(false)

const emailStatus = ref({ emailEnabled: false, emailConfigured: false })
const emailStatusLoading = ref(false)
const testEmailAddress = ref('')
const testEmailLoading = ref(false)
const testEmailResult = ref(null)

// 创建用户
const createUserDialogVisible = ref(false)
const createUserLoading = ref(false)
const createUserForm = ref({
  username: '',
  password: '',
  email: '',
  realName: '',
  role: 'STUDENT',
  phone: ''
})

// 计算属性 - 使用独立统计变量而非当前页数据
const studentCount = ref(0)
const teacherCount = ref(0)
const adminCount = ref(0)

const loadUserStats = async () => {
  try {
    // 分别查询各角色的用户数量（使用分页查询size=1获取total）
    const [studentRes, teacherRes, adminRes] = await Promise.all([
      adminAPI.pageUsers({ role: 'STUDENT', page: 1, size: 1 }),
      adminAPI.pageUsers({ role: 'TEACHER', page: 1, size: 1 }),
      adminAPI.pageUsers({ role: 'SUPER_ADMIN', page: 1, size: 1 })
    ])
    studentCount.value = studentRes.data?.total ?? studentRes.total ?? 0
    teacherCount.value = teacherRes.data?.total ?? teacherRes.total ?? 0
    adminCount.value = adminRes.data?.total ?? adminRes.total ?? 0
  } catch (e) {
    // 静默处理统计加载失败
  }
}

const filteredPermissions = computed(() => {
  if (!permissionRoleFilter.value) {
    return rolePermissions.value
  }
  return rolePermissions.value.filter(item => item.role === permissionRoleFilter.value)
})

// 获取角色标签类型
const getRoleType = (role) => {
  const types = {
    'STUDENT': 'primary',
    'TEACHER': 'success',
    'SUPER_ADMIN': 'warning'
  }
  return types[role] || 'info'
}

// 获取角色显示名称
const getRoleLabel = (role) => {
  const labels = {
    'STUDENT': '学生',
    'TEACHER': '教师',
    'SUPER_ADMIN': '管理员'
  }
  return labels[role] || role
}

// 判断是否为当前登录用户
const isCurrentUser = (user) => {
  return userStore.user?.id === user.id
}

const getUsernameById = (userId) => {
  const user = adminUsers.value.find(item => item.id === userId)
  return user?.username || `用户 #${userId}`
}

const formatDateTime = (value) => {
  if (!value) return '-'
  return new Date(value).toLocaleString('zh-CN')
}

// 加载用户列表（使用分页 composable）
const loadAdminUsers = async () => {
  try {
    await userPagination.refresh()
    ElMessage.success('用户列表加载成功')
  } catch (error) {
    ElMessage.error('获取用户列表失败: ' + (error.response?.data?.message || error.message))
  }
}

// 打开修改角色对话框
const openChangeRole = (user) => {
  selectedUser.value = user
  newRole.value = user.role
  roleDialogVisible.value = true
}

// 确认修改角色
const confirmChangeRole = async () => {
  if (!newRole.value || newRole.value === selectedUser.value.role) {
    ElMessage.warning('请选择不同的角色')
    return
  }

  try {
    await ElMessageBox.confirm(
      `确定要将用户 "${selectedUser.value.username}" 的角色从 ${getRoleLabel(selectedUser.value.role)} 修改为 ${getRoleLabel(newRole.value)} 吗？此操作可能影响该用户的权限。`,
      '修改角色确认',
      { confirmButtonText: '确认修改', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return // 用户取消
  }

  changingRole.value = true
  try {
    const response = await adminAPI.updateUserRole(selectedUser.value.id, { role: newRole.value })
    if (response && response.success) {
      ElMessage.success(`已将 ${selectedUser.value.username} 的角色修改为 ${getRoleLabel(newRole.value)}`)
      roleDialogVisible.value = false
      await loadAdminUsers()
      await loadUserStats()
    } else {
      throw new Error(response?.message || '修改失败')
    }
  } catch (error) {
    ElMessage.error('修改角色失败: ' + (error.response?.data?.message || error.message))
  } finally {
    changingRole.value = false
  }
}

// 重置密码
const handleResetPassword = async (user) => {
  try {
    await ElMessageBox.confirm(
      `确定要重置用户 "${user.username}" 的密码吗？系统将生成临时密码。`,
      '重置密码确认',
      { confirmButtonText: '确认重置', cancelButtonText: '取消', type: 'warning' }
    )
    const response = await adminAPI.resetPassword(user.id)
    if (response && response.success) {
      const tempPassword = response.data?.tempPassword || response.data?.password || '已重置'
      ElMessageBox.alert(
        `用户 "${user.username}" 的密码已重置。临时密码：${tempPassword}\n请通知用户尽快修改密码。`,
        '密码重置成功',
        { confirmButtonText: '我知道了', type: 'success' }
      )
    } else {
      ElMessage.success('密码已重置，请通知用户查收邮件')
    }
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('重置密码失败：' + (e.response?.data?.message || e.message))
    }
  }
}

// 删除用户
const deleteUser = async (user) => {
  try {
    await ElMessageBox.confirm(
      `确定要删除用户 "${user.username}" 吗？\n此操作不可恢复！`,
      '删除确认',
      {
        confirmButtonText: '确定删除',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger'
      }
    )
    
    const response = await adminAPI.deleteUser(user.id)
    if (response && response.success) {
      ElMessage.success('用户删除成功')
      // 刷新列表
      await loadAdminUsers()
    } else {
      throw new Error(response?.message || '删除失败')
    }
  } catch (error) {
    if (error === 'cancel') {
      ElMessage.info('已取消删除')
      return
    }
    ElMessage.error('删除用户失败: ' + (error.response?.data?.message || error.message))
  }
}

const loadRolePermissions = async () => {
  rolePermissionsLoading.value = true
  try {
    const response = await permissionAPI.listAll()
    if (response?.success) {
      rolePermissions.value = response.data || []
    } else {
      throw new Error(response?.message || '加载权限失败')
    }
  } catch (error) {
    ElMessage.error('加载角色权限失败: ' + (error.data?.message || error.message))
  } finally {
    rolePermissionsLoading.value = false
  }
}

const openAddPermission = () => {
  permissionForm.value = {
    role: 'TEACHER',
    permission: '',
    module: '',
    description: ''
  }
  permissionDialogVisible.value = true
}

const savePermission = async () => {
  if (!permissionForm.value.role || !permissionForm.value.permission.trim() || !permissionForm.value.module.trim()) {
    ElMessage.warning('请填写角色、模块和权限标识')
    return
  }
  permissionSaving.value = true
  try {
    const response = await permissionAPI.addRolePermission({
      role: permissionForm.value.role,
      permission: permissionForm.value.permission.trim(),
      module: permissionForm.value.module.trim(),
      description: permissionForm.value.description?.trim() || ''
    })
    if (response?.success) {
      ElMessage.success('新增权限成功')
      permissionDialogVisible.value = false
      await loadRolePermissions()
    } else {
      throw new Error(response?.message || '新增失败')
    }
  } catch (error) {
    ElMessage.error('新增权限失败: ' + (error.data?.message || error.message))
  } finally {
    permissionSaving.value = false
  }
}

const deletePermission = async (item) => {
  try {
    await ElMessageBox.confirm(
      `确定删除权限 "${item.permission}" 吗？`,
      '删除确认',
      {
        confirmButtonText: '确定删除',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger'
      }
    )
    const response = await permissionAPI.removeRolePermission(item.role, item.permission)
    if (response?.success) {
      ElMessage.success('删除权限成功')
      await loadRolePermissions()
    } else {
      throw new Error(response?.message || '删除失败')
    }
  } catch (error) {
    if (error === 'cancel') {
      ElMessage.info('已取消删除')
      return
    }
    ElMessage.error('删除权限失败: ' + (error.data?.message || error.message))
  }
}

const loadResourcePermissions = async () => {
  if (!resourceFilter.value.resourceId) {
    ElMessage.warning('请输入资源ID')
    return
  }
  resourcePermissionsLoading.value = true
  try {
    const response = await permissionAPI.listResourcePermissions(
      resourceFilter.value.resourceType,
      resourceFilter.value.resourceId
    )
    if (response?.success) {
      resourcePermissions.value = response.data || []
    } else {
      throw new Error(response?.message || '加载失败')
    }
  } catch (error) {
    ElMessage.error('加载资源权限失败: ' + (error.data?.message || error.message))
  } finally {
    resourcePermissionsLoading.value = false
  }
}

const loadResourceOptions = async (resourceType) => {
  resourceOptionsLoading.value = true
  try {
    let response
    switch (resourceType) {
      case 'COURSE':
        response = await courseAPI.list()
        break
      case 'EXAM':
        response = await examAPI.list()
        break
      case 'CLASS':
        response = await classAPI.list()
        break
      case 'QUESTION':
      default:
        response = await questionAPI.list()
        break
    }
    resourceOptions.value = response?.data || []
  } catch (error) {
    resourceOptions.value = []
    ElMessage.error('加载资源列表失败: ' + (error.data?.message || error.message))
  } finally {
    resourceOptionsLoading.value = false
  }
}

const getResourceLabel = (item, resourceType) => {
  if (!item) return ''
  if (resourceType === 'QUESTION') return `${item.id} - ${item.title || item.name || '未命名题目'}`
  if (resourceType === 'COURSE') return `${item.id} - ${item.name || '未命名课程'}`
  if (resourceType === 'EXAM') return `${item.id} - ${item.name || '未命名考试'}`
  if (resourceType === 'CLASS') return `${item.id} - ${item.name || '未命名班级'}`
  return `${item.id}`
}

const handleResourceSelectVisible = async (visible) => {
  if (visible && !resourceOptions.value.length) {
    await loadResourceOptions(resourceFilter.value.resourceType)
  }
}

const handleResourceFilterTypeChange = async () => {
  resourceFilter.value.resourceId = ''
  resourceOptions.value = []
  await loadResourceOptions(resourceFilter.value.resourceType)
}

const openGrantResourcePermission = () => {
  resourcePermissionForm.value = {
    resourceType: resourceFilter.value.resourceType || 'QUESTION',
    resourceId: resourceFilter.value.resourceId ? Number(resourceFilter.value.resourceId) : null,
    userId: null,
    permissionType: 'VIEW'
  }
  loadResourceOptions(resourcePermissionForm.value.resourceType)
  resourcePermissionDialogVisible.value = true
}

const handleGrantResourceTypeChange = async (resourceType) => {
  resourcePermissionForm.value.resourceId = null
  resourceOptions.value = []
  await loadResourceOptions(resourceType)
}

const saveResourcePermission = async () => {
  const form = resourcePermissionForm.value
  if (!form.resourceType || !form.resourceId || !form.userId || !form.permissionType) {
    ElMessage.warning('请完整填写资源授权信息')
    return
  }
  resourcePermissionSaving.value = true
  try {
    const response = await permissionAPI.grantResourcePermission({
      resourceType: form.resourceType,
      resourceId: form.resourceId,
      userId: form.userId,
      permissionType: form.permissionType
    })
    if (response?.success) {
      ElMessage.success('新增资源授权成功')
      resourcePermissionDialogVisible.value = false
      resourceFilter.value.resourceType = form.resourceType
      resourceFilter.value.resourceId = String(form.resourceId)
      await loadResourcePermissions()
    } else {
      throw new Error(response?.message || '新增失败')
    }
  } catch (error) {
    ElMessage.error('新增资源授权失败: ' + (error.data?.message || error.message))
  } finally {
    resourcePermissionSaving.value = false
  }
}

const deleteResourcePermission = async (item) => {
  try {
    await ElMessageBox.confirm(
      `确定撤销用户 ${getUsernameById(item.userId)} 的资源权限吗？`,
      '撤销确认',
      {
        confirmButtonText: '确定撤销',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger'
      }
    )
    const response = await permissionAPI.revokeResourcePermission(
      item.resourceType,
      item.resourceId,
      item.userId,
      item.permissionType
    )
    if (response?.success) {
      ElMessage.success('撤销资源权限成功')
      await loadResourcePermissions()
    } else {
      throw new Error(response?.message || '撤销失败')
    }
  } catch (error) {
    if (error === 'cancel') {
      ElMessage.info('已取消撤销')
      return
    }
    ElMessage.error('撤销资源权限失败: ' + (error.data?.message || error.message))
  }
}

const openImportUsersDialog = () => {
  importUsersDialogVisible.value = true
  importDefaultRole.value = 'STUDENT'
  importFile.value = null
  importFileList.value = []
  importResult.value = null
}

const openCreateUserDialog = () => {
  createUserForm.value = {
    username: '',
    password: '',
    email: '',
    realName: '',
    role: 'STUDENT',
    phone: ''
  }
  createUserDialogVisible.value = true
}

const submitCreateUser = async () => {
  if (!createUserForm.value.username?.trim() || !createUserForm.value.password?.trim()) {
    ElMessage.warning('请填写用户名和密码')
    return
  }
  createUserLoading.value = true
  try {
    const response = await adminAPI.createUser(createUserForm.value)
    if (response?.success) {
      ElMessage.success('用户创建成功')
      createUserDialogVisible.value = false
      await loadAdminUsers()
    } else {
      throw new Error(response?.message || '创建失败')
    }
  } catch (error) {
    ElMessage.error('创建用户失败: ' + (error.response?.data?.message || error.message))
  } finally {
    createUserLoading.value = false
  }
}

const handleImportFileChange = (file, fileList) => {
  importFile.value = file.raw
  importFileList.value = fileList.slice(-1)
}

const handleImportFileRemove = () => {
  importFile.value = null
  importFileList.value = []
}

const submitImportUsers = async () => {
  if (!importFile.value) {
    ElMessage.warning('请先选择要导入的 Excel 文件')
    return
  }
  importUsersLoading.value = true
  try {
    const response = await adminAPI.importUsers(importFile.value, importDefaultRole.value)
    if (response?.success) {
      importResult.value = response.data || null
      ElMessage.success('批量导入已完成')
      await loadAdminUsers()
    } else {
      throw new Error(response?.message || '导入失败')
    }
  } catch (error) {
    ElMessage.error('批量导入失败: ' + (error.data?.message || error.message))
  } finally {
    importUsersLoading.value = false
  }
}

const downloadImportTemplate = () => {
  const rows = [
    ['用户名', '密码', '姓名', '邮箱', '角色'],
    ['student001', '123456', '张三', 'student001@example.com', 'STUDENT'],
    ['teacher001', '123456', '李老师', 'teacher001@example.com', 'TEACHER']
  ]
  const worksheet = XLSX.utils.aoa_to_sheet(rows)
  const workbook = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(workbook, worksheet, '用户导入模板')
  XLSX.writeFile(workbook, '用户导入模板.xlsx')
}

const loadAuditLogs = async () => {
  auditLogsLoading.value = true
  try {
    const params = {}
    if (auditUserIdFilter.value) params.userId = auditUserIdFilter.value.trim()
    if (auditModuleFilter.value) params.module = auditModuleFilter.value.trim()
    if (auditDateRange.value?.length === 2) {
      params.startTime = auditDateRange.value[0]
      params.endTime = auditDateRange.value[1]
    }
    params.page = auditLogsPage.value
    params.size = auditLogsPageSize.value
    const response = await auditLogAPI.page(params)
    if (response?.records) {
      auditLogs.value = response.records || []
      auditLogsTotal.value = Number(response.total || 0)
      auditLogsPage.value = Number(response.page || auditLogsPage.value)
      auditLogsPageSize.value = Number(response.size || auditLogsPageSize.value)
    } else {
      throw new Error(response?.message || '加载失败')
    }
  } catch (error) {
    ElMessage.error('加载操作日志失败: ' + (error.data?.message || error.message))
  } finally {
    auditLogsLoading.value = false
  }
}

const resetAuditFilter = async () => {
  auditUserIdFilter.value = ''
  auditModuleFilter.value = ''
  auditDateRange.value = []
  auditLogsPage.value = 1
  await loadAuditLogs()
}

const searchAuditLogs = async () => {
  auditLogsPage.value = 1
  await loadAuditLogs()
}

const loadLoginLogs = async () => {
  loginLogsLoading.value = true
  try {
    const params = {}
    if (loginLogUsernameFilter.value) params.username = loginLogUsernameFilter.value.trim()
    if (loginLogStatusFilter.value !== '' && loginLogStatusFilter.value !== null) params.status = loginLogStatusFilter.value
    if (loginLogDateRange.value?.length === 2) {
      params.startTime = loginLogDateRange.value[0]
      params.endTime = loginLogDateRange.value[1]
    }
    params.page = loginLogsPage.value
    params.size = loginLogsPageSize.value
    const response = await loginLogAPI.page(params)
    if (response?.records) {
      loginLogs.value = response.records || []
      loginLogsTotal.value = Number(response.total || 0)
      loginLogsPage.value = Number(response.page || loginLogsPage.value)
      loginLogsPageSize.value = Number(response.size || loginLogsPageSize.value)
    } else {
      throw new Error(response?.message || '加载失败')
    }
  } catch (error) {
    ElMessage.error('加载登录日志失败: ' + (error.data?.message || error.message))
  } finally {
    loginLogsLoading.value = false
  }
}

const resetLoginLogFilter = async () => {
  loginLogUsernameFilter.value = ''
  loginLogStatusFilter.value = ''
  loginLogDateRange.value = []
  loginLogsPage.value = 1
  await loadLoginLogs()
}

const searchLoginLogs = async () => {
  loginLogsPage.value = 1
  await loadLoginLogs()
}

const handleAuditLogsPageChange = async (page) => {
  auditLogsPage.value = page
  await loadAuditLogs()
}

const handleAuditLogsPageSizeChange = async (size) => {
  auditLogsPageSize.value = size
  auditLogsPage.value = 1
  await loadAuditLogs()
}

const handleLoginLogsPageChange = async (page) => {
  loginLogsPage.value = page
  await loadLoginLogs()
}

const handleLoginLogsPageSizeChange = async (size) => {
  loginLogsPageSize.value = size
  loginLogsPage.value = 1
  await loadLoginLogs()
}

const fetchAllAuditLogsForExport = async () => {
  const pageSize = 200
  let currentPage = 1
  let allRecords = []
  while (true) {
    const params = { page: currentPage, size: pageSize }
    if (auditUserIdFilter.value) params.userId = auditUserIdFilter.value.trim()
    if (auditModuleFilter.value) params.module = auditModuleFilter.value.trim()
    if (auditDateRange.value?.length === 2) {
      params.startTime = auditDateRange.value[0]
      params.endTime = auditDateRange.value[1]
    }
    const response = await auditLogAPI.page(params)
    const records = response?.records || []
    allRecords = allRecords.concat(records)
    if (allRecords.length >= Number(response?.total || 0) || records.length < pageSize) {
      break
    }
    currentPage += 1
  }
  return allRecords
}

const fetchAllLoginLogsForExport = async () => {
  const pageSize = 200
  let currentPage = 1
  let allRecords = []
  while (true) {
    const params = { page: currentPage, size: pageSize }
    if (loginLogUsernameFilter.value) params.username = loginLogUsernameFilter.value.trim()
    if (loginLogStatusFilter.value !== '' && loginLogStatusFilter.value !== null) params.status = loginLogStatusFilter.value
    if (loginLogDateRange.value?.length === 2) {
      params.startTime = loginLogDateRange.value[0]
      params.endTime = loginLogDateRange.value[1]
    }
    const response = await loginLogAPI.page(params)
    const records = response?.records || []
    allRecords = allRecords.concat(records)
    if (allRecords.length >= Number(response?.total || 0) || records.length < pageSize) {
      break
    }
    currentPage += 1
  }
  return allRecords
}

const exportRowsToWorkbook = (rows, sheetName, filePrefix) => {
  const worksheet = XLSX.utils.json_to_sheet(rows)
  const workbook = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(workbook, worksheet, sheetName)
  const timestamp = new Date().toISOString().replace(/[:.]/g, '-')
  XLSX.writeFile(workbook, `${filePrefix}-${timestamp}.xlsx`)
}

const exportingAuditLogs = ref(false)
const exportingLoginLogs = ref(false)

const exportAuditLogs = async () => {
  if (!auditLogsTotal.value) {
    ElMessage.warning('当前没有可导出的操作日志')
    return
  }
  exportingAuditLogs.value = true
  const allLogs = await fetchAllAuditLogsForExport()
  const rows = allLogs.map(log => ({
    日志ID: log.id,
    用户名: log.username || '',
    模块: log.module || '',
    操作: log.operation || '',
    方法: log.method || '',
    状态: log.status === 1 ? '成功' : '失败',
    耗时毫秒: log.executionTime ?? '',
    IP地址: log.ipAddress || '',
    请求路径: log.requestUri || '',
    错误信息: log.errorMessage || '',
    创建时间: formatDateTime(log.createdAt)
  }))
  exportRowsToWorkbook(rows, '操作日志', '操作日志审计')
  ElMessage.success('操作日志已导出')
  exportingAuditLogs.value = false
}

const exportLoginLogs = async () => {
  if (!loginLogsTotal.value) {
    ElMessage.warning('当前没有可导出的登录日志')
    return
  }
  exportingLoginLogs.value = true
  const allLogs = await fetchAllLoginLogsForExport()
  const rows = allLogs.map(log => ({
    日志ID: log.id,
    用户名: log.username || '',
    IP地址: log.ipAddress || '',
    位置: log.location || '',
    登录状态: log.loginStatus === 1 ? '成功' : '失败',
    失败原因: log.failureReason || '',
    用户代理: log.userAgent || '',
    创建时间: formatDateTime(log.createdAt)
  }))
  exportRowsToWorkbook(rows, '登录日志', '登录日志审计')
  ElMessage.success('登录日志已导出')
  exportingLoginLogs.value = false
}

const loadBackups = async () => {
  backupsLoading.value = true
  try {
    const response = await backupAPI.listBackups()
    backups.value = response.data || response || []
  } catch (error) {
    ElMessage.error('获取备份列表失败')
  } finally {
    backupsLoading.value = false
  }
}

const createBackup = async () => {
  backupCreating.value = true
  try {
    await backupAPI.createBackup(backupType.value)
    ElMessage.success('备份创建成功')
    loadBackups()
  } catch (error) {
    ElMessage.error('创建备份失败')
  } finally {
    backupCreating.value = false
  }
}

const downloadBackup = async (backup) => {
  try {
    const response = await backupAPI.downloadBackup(backup.id)
    const blob = new Blob([response], { type: 'application/sql' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = backup.filename
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
  } catch (error) {
    ElMessage.error('下载备份失败')
  }
}

const restoreBackupConfirm = (backup) => {
  ElMessageBox.confirm(
    '恢复备份将覆盖当前数据库，此操作不可逆，是否继续？',
    '警告',
    {
      confirmButtonText: '确定恢复',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(async () => {
    try {
      await backupAPI.restoreBackup(backup.id)
      ElMessage.success('备份恢复成功，正在刷新数据...')
      // 刷新所有页面数据
      await Promise.all([
        loadAdminUsers(),
        loadUserStats(),
        loadSystemConfigs(),
        loadSystemStatus(),
        loadBackups()
      ])
    } catch (error) {
      ElMessage.error('恢复备份失败')
    }
  }).catch(() => {})
}

const deleteBackupConfirm = (backup) => {
  ElMessageBox.confirm(
    '确定要删除此备份吗？',
    '确认删除',
    {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(async () => {
    try {
      await backupAPI.deleteBackup(backup.id)
      ElMessage.success('备份已删除')
      loadBackups()
    } catch (error) {
      ElMessage.error('删除备份失败')
    }
  }).catch(() => {})
}

const formatFileSize = (bytes) => {
  if (!bytes) return '0 B'
  const k = 1024
  const sizes = ['B', 'KB', 'MB', 'GB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))
  return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i]
}

const getBackupStatusType = (status) => {
  switch (status) {
    case 'COMPLETED': return 'success'
    case 'PENDING': return 'warning'
    case 'FAILED': return 'danger'
    default: return 'info'
  }
}

const getBackupStatusLabel = (status) => {
  switch (status) {
    case 'COMPLETED': return '完成'
    case 'PENDING': return '进行中'
    case 'FAILED': return '失败'
    default: return status
  }
}

onMounted(() => {
  if (userStore.isLoggedIn && userStore.userRole === 'SUPER_ADMIN') {
    loadAdminUsers()
    loadUserStats()
    loadRolePermissions()
    loadAuditLogs()
    loadLoginLogs()
    loadBackups()
    loadSystemConfigs()
    loadSystemStatus()
    loadEmailStatus()
  }
})

const loadSystemConfigs = async () => {
  configsLoading.value = true
  try {
    const response = await systemConfigAPI.getAll()
    systemConfigs.value = response.data || response || []
  } catch (error) {
    ElMessage.error('获取系统配置失败')
  } finally {
    configsLoading.value = false
  }
}

const startEditConfig = (config) => {
  editingConfig.value = config.id
  editConfigOriginalValue.value = config.configValue
}

const cancelEditConfig = () => {
  // 回滚到原始值
  const config = systemConfigs.value.find(c => c.id === editingConfig.value)
  if (config && editConfigOriginalValue.value !== undefined) {
    config.configValue = editConfigOriginalValue.value
  }
  editingConfig.value = null
  editConfigOriginalValue.value = ''
}

const saveConfig = async (config) => {
  try {
    await systemConfigAPI.set(config.configKey, config.configValue)
    ElMessage.success('配置保存成功')
    editingConfig.value = null
    loadSystemConfigs()
  } catch (error) {
    ElMessage.error('保存配置失败')
  }
}

const loadSystemStatus = async () => {
  statusLoading.value = true
  try {
    const [statusRes, healthRes] = await Promise.all([
      systemMonitorAPI.getStatus(),
      systemMonitorAPI.getHealth()
    ])
    systemStatus.value = statusRes.data || statusRes
    systemHealth.value = healthRes.data || healthRes
  } catch (error) {
    ElMessage.error('获取系统状态失败')
  } finally {
    statusLoading.value = false
  }
}

const loadEmailStatus = async () => {
  emailStatusLoading.value = true
  try {
    const res = await notificationAPI.getEmailStatus()
    emailStatus.value = res.data || res
  } catch (error) {
    emailStatus.value = { emailEnabled: false, emailConfigured: false }
  } finally {
    emailStatusLoading.value = false
  }
}

const sendTestEmail = async () => {
  if (!testEmailAddress.value) {
    ElMessage.warning('请输入收件人邮箱')
    return
  }
  testEmailLoading.value = true
  testEmailResult.value = null
  try {
    const res = await notificationAPI.testEmail(testEmailAddress.value)
    testEmailResult.value = res.data || res
  } catch (error) {
    testEmailResult.value = { success: false, message: '请求失败: ' + (error.message || '未知错误') }
  } finally {
    testEmailLoading.value = false
  }
}
</script>

<style scoped>
/* ===== Animations ===== */
@keyframes fadeSlideIn {
  from {
    opacity: 0;
    transform: translateY(20px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.fade-slide-in {
  animation: fadeSlideIn var(--duration-slow) var(--ease-out) both;
}

.delay-1 { animation-delay: var(--duration-instant); }
.delay-2 { animation-delay: var(--duration-fast); }
.delay-3 { animation-delay: var(--duration-normal); }

/* ===== Icon color classes (replacing hardcoded color attrs) ===== */
.icon-primary { color: var(--color-primary); }
.icon-success { color: var(--color-success); }
.icon-warning { color: var(--color-warning); }
.icon-danger { color: var(--color-danger); }
.icon-secondary { color: var(--color-text-secondary); }

/* ===== Semantic filter / action classes (replacing inline styles) ===== */
.filter-input { width: 220px; margin-right: var(--spacing-3); }
.filter-input-narrow { width: 160px; margin-right: var(--spacing-3); }
.filter-input-medium { width: 180px; margin-right: var(--spacing-3); }
.filter-input-wide { width: 260px; }
.filter-select { width: 140px; margin-right: var(--spacing-3); }
.filter-select-wide { width: 160px; margin-right: var(--spacing-3); }
.filter-select-resource { width: 150px; margin-right: var(--spacing-3); }
.filter-select-resource-wide { width: 260px; margin-right: var(--spacing-3); }
.filter-daterange { width: 360px; margin-right: var(--spacing-3); }
.action-button { margin-right: var(--spacing-3); }
.full-width { width: 100%; }
.full-width-table { width: 100%; }
.tag-spaced { margin-left: var(--spacing-2); }
.alert-spaced { margin-bottom: var(--spacing-4); }
.alert-tight { margin-top: var(--spacing-2); }
.email-test-section { margin-top: var(--spacing-4); }
.import-error-title { font-size: var(--font-size-md); font-weight: var(--font-weight-semibold); color: var(--color-text-primary); }

/* ===== Page layout ===== */
.admin-view {
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

/* ===== Page header ===== */
.page-header {
  background: var(--gradient-header);
  color: var(--color-bg-primary);
  padding: var(--spacing-8) var(--spacing-10);
}

.header-content {
  max-width: 1400px;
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
  font-size: var(--font-size-3xl);
  font-weight: var(--font-weight-semibold);
  margin: 0 0 var(--spacing-1) 0;
}

.title-text p {
  font-size: var(--font-size-base);
  color: rgba(255, 255, 255, 0.7);
  margin: 0;
}

.header-stats {
  display: flex;
  gap: var(--spacing-4);
}

.stat-badge {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  padding: var(--spacing-2) var(--spacing-4);
  background: rgba(255, 255, 255, 0.1);
  border-radius: var(--radius-2xl);
  font-size: var(--font-size-base);
}

.stat-badge.primary {
  background: rgba(59, 130, 246, 0.2);
}

.stat-badge.success {
  background: rgba(16, 185, 129, 0.2);
}

.stat-badge.warning {
  background: rgba(245, 158, 11, 0.2);
}

/* ===== Page content ===== */
.page-content {
  max-width: 1400px;
  margin: 0 auto;
  padding: var(--spacing-6);
}

/* ===== Auth prompt ===== */
.auth-prompt {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 400px;
}

.prompt-card {
  width: 400px;
  text-align: center;
}

.prompt-content {
  padding: var(--spacing-10) var(--spacing-5);
}

.prompt-content h2 {
  margin: var(--spacing-5) 0 var(--spacing-3);
  font-size: var(--font-size-2xl);
  color: var(--color-text-primary);
}

.prompt-content p {
  margin: 0 0 var(--spacing-6);
  color: var(--color-text-regular);
}

/* ===== Stat cards ===== */
.stats-row {
  margin-bottom: var(--spacing-6);
}

.stat-card {
  display: flex;
  align-items: center;
  padding: var(--spacing-5);
  transition: transform var(--transition-base), box-shadow var(--transition-base);
}

.stat-card:hover {
  transform: translateY(-4px);
  box-shadow: var(--shadow-lg);
}

.stat-icon {
  width: 64px;
  height: 64px;
  border-radius: var(--radius-lg);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: var(--spacing-4);
  color: var(--color-bg-primary);
}

.stat-icon.blue { background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-primary-light-3) 100%); }
.stat-icon.green { background: linear-gradient(135deg, var(--color-success) 0%, var(--color-success-light-3) 100%); }
.stat-icon.orange { background: linear-gradient(135deg, var(--color-warning) 0%, var(--color-warning-light-3) 100%); }
.stat-icon.red { background: linear-gradient(135deg, var(--color-danger) 0%, var(--color-danger-light-3) 100%); }

.stat-info {
  flex: 1;
}

.stat-value {
  font-size: var(--font-size-3xl);
  font-weight: var(--font-weight-bold);
  color: var(--color-text-primary);
  line-height: 1;
  margin-bottom: var(--spacing-2);
}

.stat-label {
  font-size: var(--font-size-base);
  color: var(--color-text-secondary);
}

/* ===== Section cards with left border accent ===== */
.section-card {
  margin-top: 0;
  border-top: none;
  position: relative;
  overflow: hidden;
}

.section-card::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  width: 4px;
  height: 100%;
  background: linear-gradient(180deg, var(--color-primary), var(--color-primary-light-3));
  border-radius: 0 var(--radius-xs) var(--radius-xs) 0;
}

.spaced-card {
  margin-top: var(--spacing-6);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-left {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.header-title {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.header-right {
  display: flex;
  align-items: center;
}

/* ===== Table row hover effects ===== */
:deep(.el-table__body tr) {
  transition: background-color var(--transition-fast);
}

:deep(.el-table__body tr:hover > td) {
  background-color: var(--color-primary-light-9) !important;
}

/* ===== Pagination ===== */
.pagination-wrapper {
  margin-top: var(--spacing-5);
  display: flex;
  justify-content: flex-end;
}

/* ===== Role dialog ===== */
.role-dialog-content {
  padding: var(--spacing-3) 0;
}

.user-info {
  background: var(--color-bg-page);
  padding: var(--spacing-4);
  border-radius: var(--radius-md);
  margin-bottom: var(--spacing-5);
}

.user-info p {
  margin: var(--spacing-2) 0;
  color: var(--color-text-regular);
}

.role-option {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
  padding: var(--spacing-1) 0;
}

/* ===== Status grid (responsive auto-fill) ===== */
.status-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: var(--spacing-5);
}

.status-section {
  background: var(--color-bg-page);
  border-radius: var(--radius-md);
  padding: var(--spacing-4);
  transition: box-shadow var(--transition-fast);
}

.status-section:hover {
  box-shadow: var(--shadow-sm);
}

.status-section h4 {
  margin: 0 0 var(--spacing-3) 0;
  color: var(--color-text-primary);
  font-size: var(--font-size-base);
  border-bottom: 1px solid var(--color-border-lighter);
  padding-bottom: var(--spacing-2);
}

.status-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-2);
  font-size: var(--font-size-sm);
}

.status-item .label {
  color: var(--color-text-secondary);
}

.status-item .value {
  color: var(--color-text-primary);
  font-weight: var(--font-weight-medium);
}

/* ===== Empty state ===== */
.empty-state {
  padding: var(--spacing-12) 0;
}

.empty-state :deep(.el-empty__description p) {
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
}

.empty-state :deep(.el-empty__image svg) {
  opacity: 0.6;
}

/* ===== Responsive ===== */
@media (max-width: 768px) {
  .page-header {
    padding: var(--spacing-5);
  }

  .header-content {
    flex-direction: column;
    gap: var(--spacing-5);
    text-align: center;
  }

  .header-stats {
    flex-wrap: wrap;
    justify-content: center;
  }

  .card-header {
    flex-direction: column;
    gap: var(--spacing-4);
    align-items: flex-start;
  }

  .header-right {
    flex-wrap: wrap;
    width: 100%;
  }

  .header-right .el-input,
  .header-right .el-select,
  .header-right .filter-input,
  .header-right .filter-input-narrow,
  .header-right .filter-input-medium,
  .header-right .filter-input-wide,
  .header-right .filter-select,
  .header-right .filter-select-wide,
  .header-right .filter-select-resource,
  .header-right .filter-select-resource-wide,
  .header-right .filter-daterange {
    width: 100% !important;
    margin-right: 0 !important;
    margin-bottom: var(--spacing-2);
  }

  .status-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 1200px) {
  .status-grid {
    grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  }
}
</style>
