<template>
  <div class="teacher-view">
    <!-- 页面头部 -->
    <div class="page-header" v-if="userStore.isLoggedIn && (userStore.userRole === 'TEACHER' || userStore.userRole === 'SUPER_ADMIN')">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" color="var(--color-primary)"><Reading /></el-icon>
          <div class="title-text">
            <h1>教师工作台</h1>
            <p>管理题库、安排考试、分析成绩</p>
          </div>
        </div>
        <div class="header-stats">
          <div class="stat-badge">
            <el-icon><Document /></el-icon>
            <span>题目: {{ questions.length }}</span>
          </div>
          <div class="stat-badge">
            <el-icon><Collection /></el-icon>
            <span>考试: {{ teacherExams.length }}</span>
          </div>
          <div class="stat-badge success">
            <el-icon><CircleCheck /></el-icon>
            <span>已发布: {{ publishedExamsCount }}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- 未登录提示 -->
    <div v-if="!userStore.isLoggedIn" class="auth-prompt">
      <el-card class="prompt-card" shadow="hover">
        <div class="prompt-content">
          <el-icon :size="64" color="var(--color-warning)"><Warning /></el-icon>
          <h2>请先登录</h2>
          <p>登录后即可使用教师工作台</p>
          <el-button type="primary" size="large" @click="$router.push('/login')">
            <el-icon><User /></el-icon>
            立即登录
          </el-button>
        </div>
      </el-card>
    </div>

    <!-- 权限不足提示 -->
    <div v-else-if="userStore.userRole !== 'TEACHER' && userStore.userRole !== 'SUPER_ADMIN'" class="auth-prompt">
      <el-card class="prompt-card" shadow="hover">
        <div class="prompt-content">
          <el-icon :size="64" color="var(--color-text-placeholder)"><InfoFilled /></el-icon>
          <h2>仅限教师访问</h2>
          <p>当前页面仅对教师用户开放</p>
          <el-button @click="$router.push('/')">返回首页</el-button>
        </div>
      </el-card>
    </div>

    <!-- 教师主界面 -->
    <div v-else class="teacher-content">
      <!-- 快捷入口 -->
      <el-row :gutter="20" class="quick-actions">
        <el-col :xs="24" :sm="12" :md="8">
          <el-card class="action-card question-card" shadow="hover" @click="activeTab = 'questions'">
            <div class="action-content">
              <div class="action-icon">
                <el-icon :size="48" color="var(--color-success)"><Edit /></el-icon>
              </div>
              <div class="action-info">
                <h3>题库管理</h3>
                <p>创建和编辑编程题、选择题</p>
                <el-tag type="success" effect="dark">{{ questions.length }} 道题目</el-tag>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8">
          <el-card class="action-card exam-card" shadow="hover" @click="activeTab = 'exams'">
            <div class="action-content">
              <div class="action-icon">
                <el-icon :size="48" color="var(--color-primary)"><Document /></el-icon>
              </div>
              <div class="action-info">
                <h3>考试管理</h3>
                <p>安排考试、设置题目、授权学生</p>
                <el-tag type="primary" effect="dark">{{ teacherExams.length }} 场考试</el-tag>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8">
          <el-card class="action-card result-card" shadow="hover" @click="activeTab = 'results'">
            <div class="action-content">
              <div class="action-icon">
                <el-icon :size="48" color="var(--color-warning)"><TrendCharts /></el-icon>
              </div>
              <div class="action-info">
                <h3>成绩管理</h3>
                <p>查看成绩、人工评分、导出报表</p>
                <el-tag type="warning" effect="dark">查看成绩</el-tag>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8">
          <el-card class="action-card course-card" shadow="hover" @click="activeTab = 'courses'">
            <div class="action-content">
              <div class="action-icon">
                <el-icon :size="48" color="var(--color-accent)"><Reading /></el-icon>
              </div>
              <div class="action-info">
                <h3>课程管理</h3>
                <p>管理课程信息、上下架状态</p>
                <el-tag effect="dark" class="gradient-tag-purple">
                  {{ courses.length }} 门课程
                </el-tag>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8">
          <el-card class="action-card class-card" shadow="hover" @click="activeTab = 'classes'">
            <div class="action-content">
              <div class="action-icon">
                <el-icon :size="48" color="#13C2C2"><Collection /></el-icon>
              </div>
              <div class="action-info">
                <h3>班级管理</h3>
                <p>查看班级、按课程筛选班级</p>
                <el-tag type="success" effect="dark">{{ classes.length }} 个班级</el-tag>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8">
          <el-card class="action-card homework-card" shadow="hover" @click="activeTab = 'homeworks'">
            <div class="action-content">
              <div class="action-icon">
                <el-icon :size="48" color="var(--color-warning)"><Notebook /></el-icon>
              </div>
              <div class="action-info">
                <h3>作业管理</h3>
                <p>发布作业、批改、查看成绩</p>
                <el-tag type="warning" effect="dark">{{ teacherHomeworks.length }} 个作业</el-tag>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8">
          <el-card class="action-card analytics-card" shadow="hover" @click="goToAnalytics">
            <div class="action-content">
              <div class="action-icon">
                <el-icon :size="48" color="var(--color-primary)"><TrendCharts /></el-icon>
              </div>
              <div class="action-info">
                <h3>学情分析</h3>
                <p>班级成绩统计、知识点分析</p>
                <el-tag type="primary" effect="dark">查看报告</el-tag>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8">
          <el-card class="action-card similarity-card" shadow="hover" @click="goToSimilarity">
            <div class="action-content">
              <div class="action-icon">
                <el-icon :size="48" color="var(--color-warning)"><DocumentCopy /></el-icon>
              </div>
              <div class="action-info">
                <h3>代码查重</h3>
                <p>检测代码相似度、发现抄袭</p>
                <el-tag type="warning" effect="dark">开始检测</el-tag>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>

      <!-- 标签页 -->
      <el-tabs v-model="activeTab" type="border-card" class="custom-tabs">
        <el-tab-pane label="课程管理" name="courses">
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-button type="primary" @click="openCreateCourse">
                  <el-icon><Plus /></el-icon>新建课程
                </el-button>
              </div>
              <div class="toolbar-right">
                <el-button @click="loadCourses" :loading="coursesLoading">
                  <el-icon><Refresh /></el-icon>刷新
                </el-button>
              </div>
            </div>

            <el-card class="table-card" shadow="never">
              <el-table :data="courses" style="width: 100%;" stripe>
                <el-table-column prop="id" label="ID" width="80" />
                <el-table-column prop="name" label="课程名称" min-width="180" />
                <el-table-column prop="code" label="课程编号" width="150" />
                <el-table-column prop="credit" label="学分" width="100" />
                <el-table-column prop="description" label="课程描述" min-width="220" show-overflow-tooltip />
                <el-table-column label="状态" width="110">
                  <template #default="scope">
                    <el-tag :type="scope.row.published ? 'success' : 'info'" effect="light">
                      {{ scope.row.published ? '已发布' : '未发布' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="360" fixed="right">
                  <template #default="scope">
                    <el-button size="small" type="primary" link @click="openEditCourse(scope.row)">编辑</el-button>
                    <el-button size="small" type="success" link @click="openCourseContent(scope.row)">课程内容</el-button>
                    <el-button size="small" type="warning" link @click="openCourseTeachers(scope.row)">教师管理</el-button>
                    <el-button size="small" type="primary" link @click="viewCourseClasses(scope.row)">查看班级</el-button>
                    <el-button
                      size="small"
                      :type="scope.row.published ? 'warning' : 'success'"
                      link
                      @click="toggleCoursePublish(scope.row)"
                    >
                      {{ scope.row.published ? '取消发布' : '发布' }}
                    </el-button>
                    <el-button size="small" type="danger" link @click="deleteCourse(scope.row)">删除</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </div>
        </el-tab-pane>

        <el-tab-pane label="班级管理" name="classes">
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-button type="primary" @click="openCreateClass">
                  <el-icon><Plus /></el-icon>新建班级
                </el-button>
                <el-select
                  v-model="selectedCourseIdForClassFilter"
                  clearable
                  placeholder="按课程筛选"
                  style="width: 240px;"
                  @change="handleCourseFilterChange"
                >
                  <el-option v-for="course in courses" :key="course.id" :label="course.name" :value="course.id" />
                </el-select>
              </div>
              <div class="toolbar-right">
                <el-button @click="loadClasses" :loading="classesLoading">
                  <el-icon><Refresh /></el-icon>刷新
                </el-button>
              </div>
            </div>

            <el-card class="table-card" shadow="never">
              <el-table :data="classes" style="width: 100%;" stripe>
                <el-table-column prop="id" label="ID" width="80" />
                <el-table-column prop="name" label="班级名称" min-width="180" />
                <el-table-column prop="code" label="班级编号" width="150" />
                <el-table-column label="所属课程" min-width="220">
                  <template #default="scope">
                    {{ getCourseName(scope.row.courseId) }}
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="280" fixed="right">
                  <template #default="scope">
                    <el-button size="small" type="success" link @click="openClassStudents(scope.row)">学生管理</el-button>
                    <el-button size="small" type="warning" link @click="openClassGroups(scope.row)">分组管理</el-button>
                    <el-button size="small" type="primary" link @click="openEditClass(scope.row)">编辑</el-button>
                    <el-button size="small" type="danger" link @click="deleteClass(scope.row)">删除</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </div>
        </el-tab-pane>

        <el-tab-pane name="joinRequests">
          <template #label>
            <div class="tab-label">
              <el-icon><Bell /></el-icon>
              <span>加入申请</span>
              <el-tag v-if="pendingJoinRequestCount > 0" type="danger" size="small" effect="dark">
                {{ pendingJoinRequestCount }}
              </el-tag>
            </div>
          </template>
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-select v-model="joinRequestFilterClassId" placeholder="选择班级" clearable style="width: 200px;" @change="loadPendingJoinRequests">
                  <el-option v-for="c in myClasses" :key="c.id" :label="c.name" :value="c.id" />
                </el-select>
              </div>
              <div class="toolbar-right">
                <el-button @click="loadPendingJoinRequests" :loading="joinRequestsLoading">
                  <el-icon><Refresh /></el-icon>刷新
                </el-button>
              </div>
            </div>

            <el-card v-if="pendingJoinRequests.length > 0" class="table-card" shadow="never">
              <el-table :data="pendingJoinRequests" style="width: 100%;" stripe>
                <el-table-column prop="courseName" label="课程" min-width="120" />
                <el-table-column prop="className" label="班级" min-width="120" />
                <el-table-column prop="studentUsername" label="用户名" width="120" />
                <el-table-column prop="studentRealName" label="姓名" width="120" />
                <el-table-column prop="message" label="申请留言" min-width="150" show-overflow-tooltip />
                <el-table-column prop="createdAt" label="申请时间" width="160">
                  <template #default="scope">
                    {{ formatDateTime(scope.row.createdAt) }}
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="160" fixed="right">
                  <template #default="scope">
                    <el-button size="small" type="success" @click="approveJoinRequest(scope.row)">通过</el-button>
                    <el-button size="small" type="danger" @click="rejectJoinRequest(scope.row)">拒绝</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>

            <el-empty v-else description="暂无待审核的申请" :image-size="200">
              <el-button type="primary" @click="loadPendingJoinRequests">刷新</el-button>
            </el-empty>
          </div>
        </el-tab-pane>

        <el-tab-pane label="题库管理" name="questions">
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-button type="primary" @click="openCreateQuestion">
                  <el-icon><Plus /></el-icon>新建题目
                </el-button>
                <el-button @click="bulkImportVisible = true">
                  <el-icon><Upload /></el-icon>批量导入
                </el-button>
                <el-button @click="exportQuestions">
                  <el-icon><Download /></el-icon>导出题库
                </el-button>
                <el-button @click="openFavoriteQuestions">
                  <el-icon><Star /></el-icon>我的收藏
                </el-button>
                <el-button type="warning" @click="openBatchEditDialog" :disabled="selectedQuestionIds.length === 0">
                  <el-icon><Edit /></el-icon>批量编辑
                </el-button>
                <el-button type="danger" @click="batchDeleteQuestions" :disabled="selectedQuestionIds.length === 0">
                  <el-icon><Delete /></el-icon>批量删除
                </el-button>
              </div>
              <div class="toolbar-right">
                <el-button @click="loadQuestions" :loading="questionsLoading">
                  <el-icon><Refresh /></el-icon>刷新
                </el-button>
              </div>
            </div>

            <el-card class="table-card" shadow="never">
              <div class="filter-bar">
                <el-input v-model="questionFilter.keyword" placeholder="搜索题目标题" clearable style="width: 200px;" @keyup.enter="searchQuestions" />
                <el-select v-model="questionFilter.type" placeholder="题型" clearable style="width: 130px;" @change="searchQuestions">
                  <el-option label="编程题" value="PROGRAMMING" />
                  <el-option label="单选题" value="SINGLE_CHOICE" />
                  <el-option label="多选题" value="MULTIPLE_CHOICE" />
                  <el-option label="判断题" value="TRUE_FALSE" />
                  <el-option label="填空题" value="FILL_BLANK" />
                </el-select>
                <el-select v-model="questionFilter.difficulty" placeholder="难度" clearable style="width: 120px;" @change="searchQuestions">
                  <el-option label="简单" value="EASY" />
                  <el-option label="中等" value="MEDIUM" />
                  <el-option label="困难" value="HARD" />
                </el-select>
                <el-select v-model="questionFilter.published" placeholder="发布状态" clearable style="width: 120px;" @change="searchQuestions">
                  <el-option label="已发布" value="1" />
                  <el-option label="未发布" value="0" />
                </el-select>
                <el-button type="primary" @click="searchQuestions">搜索</el-button>
                <el-button @click="resetQuestionFilter">重置</el-button>
              </div>

              <el-table :data="filteredQuestions" style="width: 100%;" stripe @selection-change="handleQuestionSelectionChange">
                <el-table-column type="selection" width="55" />
                <el-table-column prop="id" label="ID" width="70" />
                <el-table-column prop="type" label="类型" width="110">
                  <template #default="scope">
                    <el-tag v-if="scope.row.type === 'PROGRAMMING'" type="success" effect="light">编程题</el-tag>
                    <el-tag v-else-if="scope.row.type === 'SINGLE_CHOICE'" type="primary" effect="light">单选题</el-tag>
                    <el-tag v-else-if="scope.row.type === 'MULTIPLE_CHOICE'" type="warning" effect="light">多选题</el-tag>
                    <el-tag v-else-if="scope.row.type === 'TRUE_FALSE'" type="info" effect="light">判断题</el-tag>
                    <el-tag v-else-if="scope.row.type === 'FILL_BLANK'" effect="light">填空题</el-tag>
                    <el-tag v-else type="info" effect="light">{{ scope.row.type }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip />
                <el-table-column prop="difficulty" label="难度" width="90">
                  <template #default="scope">
                    <el-tag :type="getDifficultyType(scope.row.difficulty)" effect="light">
                      {{ getDifficultyLabel(scope.row.difficulty) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="90">
                  <template #default="scope">
                    <el-tag :type="scope.row.published ? 'success' : 'info'" effect="light" size="small">
                      {{ scope.row.published ? '已发布' : '未发布' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="归属" width="100">
                  <template #default="scope">
                    <el-tag v-if="isQuestionOwnedByMe(scope.row)" type="primary" effect="plain" size="small">我的</el-tag>
                    <el-tooltip v-else content="仅创建者可编辑，公共题与共享题仅可查看/引用" placement="top">
                      <el-tag type="info" effect="plain" size="small">只读</el-tag>
                    </el-tooltip>
                  </template>
                </el-table-column>
                <el-table-column prop="timeLimitMs" label="时间(ms)" width="100" />
                <el-table-column prop="memoryLimitMb" label="内存(MB)" width="100" />
                <el-table-column label="操作" width="380" fixed="right">
                  <template #default="scope">
                    <el-button size="small" type="primary" link :disabled="!isQuestionOwnedByMe(scope.row)" @click="openEditQuestion(scope.row.id)">
                      <el-icon><Edit /></el-icon>编辑
                    </el-button>
                    <el-button
                      v-if="scope.row.type === 'PROGRAMMING'"
                      size="small"
                      type="success"
                      link
                      :disabled="!isQuestionOwnedByMe(scope.row)"
                      @click="openTestCases(scope.row)"
                    >测试</el-button>
                    <el-button
                      v-if="scope.row.type === 'PROGRAMMING'"
                      size="small"
                      type="info"
                      link
                      :disabled="!isQuestionOwnedByMe(scope.row)"
                      @click="openSolutionManager(scope.row)"
                    >解法</el-button>
                    <el-button
                      size="small"
                      :type="scope.row.published ? 'warning' : 'success'"
                      link
                      :disabled="!isQuestionOwnedByMe(scope.row)"
                      @click="toggleQuestionPublish(scope.row)"
                    >{{ scope.row.published ? '下架' : '上架' }}</el-button>
                    <el-button size="small" link @click="toggleQuestionFavorite(scope.row)">
                      <el-icon><Star /></el-icon>{{ scope.row._favorited ? '取消收藏' : '收藏' }}
                    </el-button>
                    <el-button size="small" type="info" link @click="openShareQuestion(scope.row)">共享</el-button>
                    <el-button size="small" type="danger" link :disabled="!isQuestionOwnedByMe(scope.row)" @click="deleteQuestion(scope.row.id)">
                      <el-icon><Delete /></el-icon>删除
                    </el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </div>
        </el-tab-pane>

        <el-tab-pane label="考试管理" name="exams">
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-button type="primary" @click="openCreateExam">
                  <el-icon><Plus /></el-icon>新建考试
                </el-button>
              </div>
              <div class="toolbar-right">
                <el-button @click="loadTeacherExams" :loading="teacherExamsLoading">
                  <el-icon><Refresh /></el-icon>刷新
                </el-button>
              </div>
            </div>

            <el-card class="table-card" shadow="never">
              <el-table :data="teacherExams" style="width: 100%;" stripe>
                <el-table-column prop="id" label="ID" width="80" />
                <el-table-column prop="name" label="考试名称" />
                <el-table-column prop="mode" label="考试模式" width="120">
                  <template #default="scope">
                    <el-tag v-if="scope.row.mode === 'FIXED'" type="primary" effect="light">固定试卷</el-tag>
                    <el-tag v-else type="warning" effect="light">随机组卷</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="startAt" label="开始时间" width="180">
                  <template #default="scope">
                    <div class="time-cell">
                      <el-icon><Clock /></el-icon>
                      {{ formatDate(scope.row.startAt) }}
                    </div>
                  </template>
                </el-table-column>
                <el-table-column prop="endAt" label="结束时间" width="180">
                  <template #default="scope">
                    <div class="time-cell">
                      <el-icon><Clock /></el-icon>
                      {{ formatDate(scope.row.endAt) }}
                    </div>
                  </template>
                </el-table-column>
                <el-table-column prop="totalScore" label="总分" width="90" />
                <el-table-column label="状态" width="110">
                  <template #default="scope">
                    <el-tag v-if="scope.row.status === 'PAUSED'" type="warning" effect="dark">已暂停</el-tag>
                    <el-tag v-else-if="scope.row.status === 'ENDED'" type="danger" effect="dark">已结束</el-tag>
                    <el-tag :type="scope.row.published ? 'success' : 'info'" effect="dark">
                      {{ scope.row.published ? '已发布' : '未发布' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="760" fixed="right">
                  <template #default="scope">
                    <el-button size="small" type="primary" link @click="openEditExam(scope.row)">编辑</el-button>
                    <el-button size="small" type="primary" link @click="openExamQuestions(scope.row)" :disabled="scope.row.mode !== 'FIXED'">设置题目</el-button>
                    <el-button size="small" type="primary" link @click="openExamStudents(scope.row)">授权学生</el-button>
                    <el-button size="small" type="success" link @click="publishExam(scope.row)" :disabled="scope.row.published">发布</el-button>
                    <el-button size="small" type="warning" link @click="unpublishExam(scope.row)" :disabled="!scope.row.published">取消发布</el-button>
                    <el-button size="small" :type="scope.row.status === 'PAUSED' ? 'success' : 'warning'" link @click="toggleExamPause(scope.row)" :disabled="!scope.row.published || scope.row.status === 'ENDED'">{{ scope.row.status === 'PAUSED' ? '恢复' : '暂停' }}</el-button>
                    <el-button size="small" type="info" link @click="reopenExam(scope.row)" :disabled="scope.row.status !== 'ENDED'">重开</el-button>
                    <el-button size="small" type="danger" link @click="forceEndExam(scope.row)" :disabled="scope.row.status === 'ENDED'">强制结束</el-button>
                    <el-button size="small" type="danger" link @click="goToExamMonitoring(scope.row)" :disabled="!scope.row.published">监控</el-button>
                    <el-button size="small" type="info" link @click="copyExam(scope.row)">复制</el-button>
                    <el-button size="small" type="danger" link @click="deleteExam(scope.row)">删除</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </div>
        </el-tab-pane>

        <el-tab-pane label="成绩管理" name="results">
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-select v-model="selectedExamForTeacher" placeholder="选择考试" style="width: 280px;">
                  <el-option v-for="e in teacherExams" :key="e.id" :label="e.name" :value="e.id" />
                </el-select>
                <el-button type="primary" @click="loadTeacherResults" :loading="teacherResultsLoading">
                  <el-icon><View /></el-icon>加载成绩
                </el-button>
                <el-button @click="exportTeacherResults" :disabled="!selectedExamForTeacher">
                  <el-icon><Download /></el-icon>导出Excel
                </el-button>
                <el-button type="success" @click="openTeacherSubmissions" :disabled="!selectedExamForTeacher">
                  <el-icon><Document /></el-icon>查看提交
                </el-button>
              </div>
            </div>

            <el-card class="table-card" shadow="never" v-if="teacherResults.length > 0">
              <el-table :data="teacherResults" style="width: 100%;" stripe>
                <el-table-column prop="studentId" label="学生ID" width="120" />
                <el-table-column prop="username" label="用户名" width="160" />
                <el-table-column prop="totalScore" label="系统分" width="120">
                  <template #default="scope">
                    <el-tag type="primary" effect="light">{{ scope.row.totalScore ?? 0 }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="manualScore" label="人工分" width="150">
                  <template #default="scope">
                    <el-input-number v-model="scope.row.manualScore" :min="0" :step="1" size="small" />
                  </template>
                </el-table-column>
                <el-table-column prop="finalScore" label="最终分" width="120">
                  <template #default="scope">
                    <el-tag :type="getScoreTagType(scope.row.finalScore)" effect="dark">
                      {{ scope.row.finalScore ?? 0 }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="120" fixed="right">
                  <template #default="scope">
                    <el-button size="small" type="primary" @click="saveManualScore(scope.row)">保存</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>

            <el-empty v-else description="请先选择考试并加载成绩" :image-size="200" />
          </div>
        </el-tab-pane>

        <el-tab-pane label="作业管理" name="homeworks">
          <div class="tab-content">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-button type="primary" @click="openCreateHomework">
                  <el-icon><Plus /></el-icon>新建作业
                </el-button>
              </div>
              <div class="toolbar-right">
                <el-button @click="loadTeacherHomeworks" :loading="teacherHomeworksLoading">
                  <el-icon><Refresh /></el-icon>刷新
                </el-button>
              </div>
            </div>

            <el-card class="table-card" shadow="never">
              <el-table :data="teacherHomeworks" style="width: 100%;" stripe>
                <el-table-column prop="id" label="ID" width="80" />
                <el-table-column prop="name" label="作业名称" min-width="180" />
                <el-table-column prop="courseId" label="课程ID" width="100">
                  <template #default="scope">
                    {{ getCourseName(scope.row.courseId) }}
                  </template>
                </el-table-column>
                <el-table-column prop="startAt" label="开始时间" width="160">
                  <template #default="scope">
                    {{ formatDate(scope.row.startAt) }}
                  </template>
                </el-table-column>
                <el-table-column prop="endAt" label="截止时间" width="160">
                  <template #default="scope">
                    {{ formatDate(scope.row.endAt) }}
                  </template>
                </el-table-column>
                <el-table-column prop="totalScore" label="总分" width="80" />
                <el-table-column prop="gradingMode" label="批改模式" width="100">
                  <template #default="scope">
                    <el-tag v-if="scope.row.gradingMode === 'AUTO'" type="success" effect="light">自动</el-tag>
                    <el-tag v-else type="warning" effect="light">手动</el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="100">
                  <template #default="scope">
                    <el-tag :type="scope.row.published ? 'success' : 'info'" effect="dark">
                      {{ scope.row.published ? '已发布' : '未发布' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="关联班级" min-width="150">
                  <template #default="scope">
                    <template v-if="homeworkClassMap[scope.row.id]?.length">
                      <el-tag v-for="cid in homeworkClassMap[scope.row.id]" :key="cid" size="small" style="margin: 2px;">
                        {{ getClassName(cid) }}
                      </el-tag>
                    </template>
                    <span v-else class="muted-text">未关联</span>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="440" fixed="right">
                  <template #default="scope">
                    <el-button size="small" type="primary" link @click="openEditHomework(scope.row)">编辑</el-button>
                    <el-button size="small" type="primary" link @click="openHomeworkQuestions(scope.row)">设置题目</el-button>
                    <el-button size="small" type="primary" link @click="openHomeworkStudents(scope.row)">授权学生</el-button>
                    <el-button size="small" type="success" link @click="publishHomework(scope.row)" :disabled="scope.row.published">发布</el-button>
                    <el-button size="small" type="warning" link @click="unpublishHomework(scope.row)" :disabled="!scope.row.published">取消发布</el-button>
                    <el-button size="small" type="info" link @click="viewHomeworkResults(scope.row)">成绩</el-button>
                    <el-button size="small" type="warning" link @click="remindHomework(scope.row)">提醒交作业</el-button>
                    <el-button size="small" type="danger" link @click="deleteHomework(scope.row)">删除</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </div>
        </el-tab-pane>
      </el-tabs>

      <!-- 题目编辑对话框 -->
      <el-dialog v-model="courseDialogVisible" :title="courseEditingId ? '编辑课程' : '新建课程'" width="620px">
        <el-form label-width="100px">
          <el-form-item label="课程名称">
            <el-input v-model="courseForm.name" placeholder="请输入课程名称" />
          </el-form-item>
          <el-form-item label="课程编号">
            <el-input v-model="courseForm.code" placeholder="请输入课程编号" />
          </el-form-item>
          <el-form-item label="课程学分">
            <el-input-number v-model="courseForm.credit" :min="0" :step="1" />
          </el-form-item>
          <el-form-item label="课程描述">
            <el-input v-model="courseForm.description" type="textarea" :rows="4" placeholder="请输入课程描述" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="courseDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveCourse" :loading="courseSaving">保存</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="classDialogVisible" :title="classEditingId ? '编辑班级' : '新建班级'" width="620px">
        <el-form label-width="100px">
          <el-form-item label="班级名称">
            <el-input v-model="classForm.name" placeholder="请输入班级名称" />
          </el-form-item>
          <el-form-item label="班级编号">
            <el-input v-model="classForm.code" placeholder="请输入班级编号" />
          </el-form-item>
          <el-form-item label="所属课程">
            <el-select v-model="classForm.courseId" placeholder="请选择所属课程" style="width: 100%;">
              <el-option v-for="course in courses" :key="course.id" :label="course.name" :value="course.id" />
            </el-select>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="classDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveClass" :loading="classSaving">保存</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="classStudentsDialogVisible" :title="classStudentsTarget ? `班级学生管理 - ${classStudentsTarget.name}` : '班级学生管理'" width="900px">
        <div class="toolbar">
          <div class="toolbar-left">
            <el-input
              v-model="studentSearchKeyword"
              placeholder="输入用户名或姓名搜索学生"
              style="width: 280px;"
              clearable
              @keyup.enter="searchStudents"
            />
            <el-button type="primary" @click="searchStudents" :loading="studentSearchLoading">搜索学生</el-button>
            <el-divider direction="vertical" />
            <el-input
              v-model="addByUsernameValue"
              placeholder="输入用户名直接添加"
              style="width: 180px;"
              clearable
              @keyup.enter="addStudentByUsername"
            />
            <el-button type="success" @click="addStudentByUsername" :loading="addByUsernameLoading">添加</el-button>
            <el-button @click="downloadClassImportTemplate">
              <el-icon><Download /></el-icon>下载导入模板
            </el-button>
          </div>
          <div class="toolbar-right">
            <el-checkbox v-model="createStudentsIfNotExists">自动创建不存在账号</el-checkbox>
            <el-upload
              :auto-upload="false"
              :limit="1"
              accept=".xlsx"
              :file-list="classImportFileList"
              :on-change="handleClassImportFileChange"
              :on-remove="handleClassImportFileRemove"
            >
              <el-button>
                <el-icon><Upload /></el-icon>选择导入文件
              </el-button>
            </el-upload>
            <el-button type="success" @click="submitClassImport" :loading="classImportLoading">批量导入</el-button>
            <el-button @click="loadClassStudents" :loading="classStudentsLoading">
              <el-icon><Refresh /></el-icon>刷新名单
            </el-button>
          </div>
        </div>

        <el-alert
          title="导入表头顺序：用户名、密码、姓名、邮箱。用户名可填已有用户名，也可在勾选“自动创建不存在账号”后导入新学生。"
          type="info"
          :closable="false"
          show-icon
          style="margin-bottom: 16px;"
        />

        <el-card v-if="classImportResult" shadow="never" style="margin-bottom: 16px;">
          <template #header>
            <div class="card-header">
              <span>导入结果</span>
              <el-tag type="success">{{ classImportResult.successCount || 0 }} 成功</el-tag>
            </div>
          </template>
          <el-descriptions :column="4" border>
            <el-descriptions-item label="总条数">{{ classImportResult.total }}</el-descriptions-item>
            <el-descriptions-item label="成功">{{ classImportResult.successCount }}</el-descriptions-item>
            <el-descriptions-item label="新建账号">{{ classImportResult.createdCount }}</el-descriptions-item>
            <el-descriptions-item label="失败">{{ classImportResult.failCount }}</el-descriptions-item>
          </el-descriptions>
          <div v-if="classImportResult.errors?.length" style="margin-top: 12px;">
            <div class="muted" style="margin-bottom: 8px;">错误明细</div>
            <el-scrollbar max-height="120px">
              <div v-for="(error, index) in classImportResult.errors" :key="index" class="import-error-item">
                {{ error }}
              </div>
            </el-scrollbar>
          </div>
        </el-card>

        <div class="class-student-layout">
          <el-card shadow="never">
            <template #header>
              <div class="card-header">
                <span>班级学生</span>
                <el-tag type="success">{{ classStudents.length }}</el-tag>
              </div>
            </template>
            <el-table :data="classStudents" size="small" stripe max-height="420">
              <el-table-column prop="id" label="ID" width="90" />
              <el-table-column prop="username" label="用户名" min-width="140" />
              <el-table-column prop="realName" label="姓名" min-width="140" />
              <el-table-column prop="email" label="邮箱" min-width="200" show-overflow-tooltip />
              <el-table-column label="状态" width="80" align="center">
                <template #default="scope">
                  <el-tag :type="scope.row.enabled === false ? 'danger' : 'success'" size="small">
                    {{ scope.row.enabled === false ? '禁用' : '正常' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="260">
                <template #default="scope">
                  <el-button size="small" type="danger" link @click="removeStudentFromClass(scope.row)">移除</el-button>
                  <el-button
                    size="small"
                    :type="scope.row.enabled === false ? 'success' : 'warning'"
                    link
                    @click="toggleStudentStatus(scope.row)"
                  >
                    {{ scope.row.enabled === false ? '启用' : '禁用' }}
                  </el-button>
                  <el-button size="small" type="primary" link @click="resetStudentPwd(scope.row)">重置密码</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>

          <el-card shadow="never">
            <template #header>
              <div class="card-header">
                <span>搜索结果</span>
                <el-tag type="primary">{{ studentSearchResults.length }}</el-tag>
              </div>
            </template>
            <el-table :data="studentSearchResults" size="small" stripe max-height="420">
              <el-table-column prop="id" label="ID" width="90" />
              <el-table-column prop="username" label="用户名" min-width="140" />
              <el-table-column prop="realName" label="姓名" min-width="140" />
              <el-table-column prop="email" label="邮箱" min-width="200" show-overflow-tooltip />
              <el-table-column label="操作" width="100">
                <template #default="scope">
                  <el-button
                    size="small"
                    type="primary"
                    link
                    :disabled="classStudents.some(student => student.id === scope.row.id)"
                    @click="addStudentToClass(scope.row)"
                  >
                    添加
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </div>
      </el-dialog>

      <el-dialog
        v-model="courseContentDialogVisible"
        :title="courseContentTarget ? `课程内容管理 - ${courseContentTarget.name}` : '课程内容管理'"
        width="980px"
      >
        <div class="toolbar">
          <div class="toolbar-left">
            <el-button size="small" @click="loadCourseContent" :loading="courseContentLoading">
              <el-icon><Refresh /></el-icon>刷新内容
            </el-button>
          </div>
        </div>

        <el-tabs v-model="courseContentTab" type="border-card">
          <el-tab-pane label="课程通知" name="notices">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-button type="primary" size="small" @click="openCreateNotice">新建通知</el-button>
              </div>
            </div>
            <el-table :data="courseNotices" size="small" stripe max-height="420">
              <el-table-column prop="title" label="标题" min-width="160" />
              <el-table-column prop="noticeType" label="类型" width="120" />
              <el-table-column prop="priority" label="优先级" width="120" />
              <el-table-column prop="publishAt" label="发布时间" min-width="180" />
              <el-table-column label="操作" width="220">
                <template #default="scope">
                  <el-button size="small" type="primary" link @click="openEditNotice(scope.row)">编辑</el-button>
                  <el-button size="small" type="success" link @click="publishNotice(scope.row)">发布</el-button>
                  <el-button size="small" type="danger" link @click="deleteNotice(scope.row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane label="课程大纲" name="outlines">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-button type="primary" size="small" @click="openCreateOutline">新建大纲</el-button>
              </div>
            </div>
            <el-table :data="courseOutlines" size="small" stripe max-height="420">
              <el-table-column prop="title" label="标题" min-width="180" />
              <el-table-column prop="version" label="版本" width="120" />
              <el-table-column prop="content" label="内容" min-width="280" show-overflow-tooltip />
              <el-table-column label="操作" width="180">
                <template #default="scope">
                  <el-button size="small" type="primary" link @click="openEditOutline(scope.row)">编辑</el-button>
                  <el-button size="small" type="danger" link @click="deleteOutline(scope.row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane label="知识点" name="knowledge-points">
            <div class="toolbar">
              <div class="toolbar-left">
                <el-button type="primary" size="small" @click="openCreateKnowledgePoint">新建知识点</el-button>
              </div>
            </div>
            <el-table :data="knowledgePoints" size="small" stripe max-height="420">
              <el-table-column prop="name" label="名称" min-width="160" />
              <el-table-column prop="description" label="说明" min-width="260" show-overflow-tooltip />
              <el-table-column prop="orderIndex" label="顺序" width="100" />
              <el-table-column label="操作" width="180">
                <template #default="scope">
                  <el-button size="small" type="primary" link @click="openEditKnowledgePoint(scope.row)">编辑</el-button>
                  <el-button size="small" type="danger" link @click="deleteKnowledgePoint(scope.row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </el-dialog>

      <el-dialog v-model="noticeDialogVisible" :title="noticeEditingId ? '编辑课程通知' : '新建课程通知'" width="620px">
        <el-form label-width="100px">
          <el-form-item label="标题">
            <el-input v-model="noticeForm.title" />
          </el-form-item>
          <el-form-item label="类型">
            <el-select v-model="noticeForm.noticeType" style="width: 100%;">
              <el-option label="通知" value="GENERAL" />
              <el-option label="作业" value="ASSIGNMENT" />
              <el-option label="考试" value="EXAM" />
            </el-select>
          </el-form-item>
          <el-form-item label="优先级">
            <el-select v-model="noticeForm.priority" style="width: 100%;">
              <el-option label="普通" value="NORMAL" />
              <el-option label="重要" value="IMPORTANT" />
              <el-option label="紧急" value="URGENT" />
            </el-select>
          </el-form-item>
          <el-form-item label="发布时间">
            <el-date-picker v-model="noticeForm.publishAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%;" />
          </el-form-item>
          <el-form-item label="内容">
            <el-input v-model="noticeForm.content" type="textarea" :rows="5" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="noticeDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveNotice" :loading="courseContentSaving">保存</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="outlineDialogVisible" :title="outlineEditingId ? '编辑课程大纲' : '新建课程大纲'" width="620px">
        <el-form label-width="100px">
          <el-form-item label="标题">
            <el-input v-model="outlineForm.title" />
          </el-form-item>
          <el-form-item label="版本">
            <el-input v-model="outlineForm.version" />
          </el-form-item>
          <el-form-item label="内容">
            <el-input v-model="outlineForm.content" type="textarea" :rows="6" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="outlineDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveOutline" :loading="courseContentSaving">保存</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="knowledgePointDialogVisible" :title="knowledgePointEditingId ? '编辑知识点' : '新建知识点'" width="620px">
        <el-form label-width="100px">
          <el-form-item label="名称">
            <el-input v-model="knowledgePointForm.name" />
          </el-form-item>
          <el-form-item label="顺序">
            <el-input-number v-model="knowledgePointForm.orderIndex" :min="0" />
          </el-form-item>
          <el-form-item label="说明">
            <el-input v-model="knowledgePointForm.description" type="textarea" :rows="5" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="knowledgePointDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveKnowledgePoint" :loading="courseContentSaving">保存</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="courseTeacherDialogVisible" :title="courseTeacherTarget ? `教师管理 - ${courseTeacherTarget.name}` : '教师管理'" width="600px">
        <div class="toolbar">
          <div class="toolbar-left">
            <el-input v-model="teacherSearchKeyword" placeholder="搜索教师用户名" style="width: 200px;" clearable />
            <el-button type="primary" size="small" @click="searchTeachers" :loading="teacherSearchLoading">搜索</el-button>
          </div>
        </div>
        <el-table :data="courseTeacherList" stripe max-height="200" v-loading="courseTeacherLoading" style="margin-bottom: 16px;">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="username" label="用户名" min-width="120" />
          <el-table-column prop="realName" label="姓名" min-width="120" />
          <el-table-column label="操作" width="80">
            <template #default="scope">
              <el-button size="small" type="danger" link @click="removeCourseTeacher(scope.row)">移除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-divider content-position="left">添加教师</el-divider>
        <div v-if="teacherSearchResults.length > 0" style="margin-bottom: 12px;">
          <div v-for="t in teacherSearchResults" :key="t.id" class="student-item" style="display: flex; justify-content: space-between; align-items: center; padding: 8px 0; border-bottom: 1px solid var(--color-border-lighter);">
            <span>{{ t.realName || t.username }} (ID: {{ t.id }})</span>
            <el-button size="small" type="primary" link @click="addCourseTeacher(t)">添加</el-button>
          </div>
        </div>
      </el-dialog>

      <el-dialog v-model="questionDialogVisible" :title="questionEditingId ? '编辑题目' : '新建题目'" width="760px">
        <el-form label-width="110px">
          <el-form-item label="类型">
            <el-select v-model="questionForm.type" style="width: 220px;">
              <el-option label="编程题" value="PROGRAMMING" />
              <el-option label="单选题" value="SINGLE_CHOICE" />
              <el-option label="多选题" value="MULTIPLE_CHOICE" />
              <el-option label="判断题" value="TRUE_FALSE" />
              <el-option label="填空题" value="FILL_BLANK" />
            </el-select>
          </el-form-item>
          <el-form-item label="标题">
            <el-input v-model="questionForm.title" placeholder="请输入题目标题" />
          </el-form-item>
          <el-form-item label="题目描述">
            <el-input v-model="questionForm.description" type="textarea" :rows="5" placeholder="请输入题目描述" />
          </el-form-item>
          <el-form-item v-if="questionForm.type === 'PROGRAMMING'" label="输入描述">
            <el-input v-model="questionForm.inputDesc" type="textarea" :rows="3" />
          </el-form-item>
          <el-form-item v-if="questionForm.type === 'PROGRAMMING'" label="输出描述">
            <el-input v-model="questionForm.outputDesc" type="textarea" :rows="3" />
          </el-form-item>
          <el-form-item v-if="questionForm.type === 'PROGRAMMING'" label="示例输入">
            <el-input v-model="questionForm.sampleInput" type="textarea" :rows="2" placeholder="例如: 5&#10;1 2 3 4 5" />
            <div class="form-tip">用于展示给学生的示例输入</div>
          </el-form-item>
          <el-form-item v-if="questionForm.type === 'PROGRAMMING'" label="示例输出">
            <el-input v-model="questionForm.sampleOutput" type="textarea" :rows="2" placeholder="例如: 15" />
            <div class="form-tip">用于展示给学生的示例输出</div>
          </el-form-item>
          <el-form-item v-if="questionForm.type === 'PROGRAMMING'" label="测试用例">
            <div class="test-case-builder">
              <div v-if="!questionForm.testCases || questionForm.testCases.length === 0" class="muted" style="padding: 10px 0;">
                暂无测试用例，请添加
              </div>
              <div v-for="(tc, idx) in questionForm.testCases" :key="idx" class="test-case-item">
                <div class="test-case-header">
                  <span class="test-case-label">测试点 #{{ idx + 1 }}</span>
                  <el-button type="danger" size="small" link @click="removeQuestionFormTestCase(idx)">删除</el-button>
                </div>
                <div class="test-case-content">
                  <div class="test-case-field">
                    <label>输入:</label>
                    <el-input v-model="tc.inputData" type="textarea" :rows="2" placeholder="例如: 1 2" />
                  </div>
                  <div class="test-case-field">
                    <label>输出:</label>
                    <el-input v-model="tc.expectedOutput" type="textarea" :rows="2" placeholder="例如: 3" />
                  </div>
                  <div class="test-case-field">
                    <el-checkbox v-model="tc.hidden">隐藏测试点（学生不可见）</el-checkbox>
                  </div>
                </div>
              </div>
              <el-button type="primary" plain size="small" @click="addNewTestCase" style="margin-top: 10px;">
                + 添加测试用例
              </el-button>
            </div>
            <div class="form-tip">第一道公开测试用例会自动作为示例显示给学生</div>
          </el-form-item>
          <el-form-item label="难度">
            <el-radio-group v-model="questionForm.difficulty">
              <el-radio-button label="EASY">EASY</el-radio-button>
              <el-radio-button label="MEDIUM">MEDIUM</el-radio-button>
              <el-radio-button label="HARD">HARD</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="知识点">
            <el-input v-model="questionForm.knowledgePoints" placeholder="例如: 数组,字符串,动态规划" />
          </el-form-item>
          <el-form-item v-if="questionForm.type === 'PROGRAMMING'" label="时间限制(ms)">
            <el-input-number v-model="questionForm.timeLimitMs" :min="100" :step="100" />
          </el-form-item>
          <el-form-item v-if="questionForm.type === 'PROGRAMMING'" label="内存限制(MB)">
            <el-input-number v-model="questionForm.memoryLimitMb" :min="16" :step="16" />
          </el-form-item>

          <template v-if="questionForm.type === 'SINGLE_CHOICE' || questionForm.type === 'MULTIPLE_CHOICE'">
            <el-form-item label="选项">
              <div style="width: 100%; display: grid; grid-template-columns: 1fr 1fr; gap: 10px;">
                <div v-for="(opt, idx) in questionForm.choiceOptions" :key="idx" style="display: flex; gap: 8px; align-items: center;">
                  <el-tag effect="light" size="small">{{ String.fromCharCode(65 + idx) }}</el-tag>
                  <el-input v-model="opt.text" placeholder="请输入选项内容" />
                </div>
              </div>
            </el-form-item>
            <el-form-item :label="questionForm.type === 'MULTIPLE_CHOICE' ? '正确答案(多选)' : '正确答案'">
              <el-select
                v-if="questionForm.type === 'SINGLE_CHOICE'"
                v-model="questionForm.choiceCorrectOption"
                style="width: 120px;"
              >
                <el-option
                  v-for="(opt, idx) in questionForm.choiceOptions"
                  :key="idx"
                  :label="String.fromCharCode(65 + idx)"
                  :value="String.fromCharCode(65 + idx)"
                />
              </el-select>
              <el-select
                v-else
                v-model="questionForm.choiceCorrectOptions"
                multiple
                placeholder="请选择正确答案"
                style="width: 300px;"
              >
                <el-option
                  v-for="(opt, idx) in questionForm.choiceOptions"
                  :key="idx"
                  :label="String.fromCharCode(65 + idx)"
                  :value="String.fromCharCode(65 + idx)"
                />
              </el-select>
            </el-form-item>
          </template>

          <template v-if="questionForm.type === 'TRUE_FALSE'">
            <el-form-item label="正确答案">
              <el-radio-group v-model="questionForm.trueFalseAnswer">
                <el-radio-button label="TRUE">正确</el-radio-button>
                <el-radio-button label="FALSE">错误</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </template>

          <template v-if="questionForm.type === 'FILL_BLANK'">
            <el-form-item label="参考答案">
              <el-input v-model="questionForm.fillBlankAnswer" placeholder="请输入参考答案，多个空用 | 分隔" />
              <div class="form-tip">多个空用 | 分隔，例如：答案1|答案2|答案3</div>
            </el-form-item>
          </template>

          <el-divider content-position="left">题目解析</el-divider>
          <el-form-item label="解析文本">
            <el-input v-model="questionForm.explanationText" type="textarea" :rows="3" placeholder="请输入题目解析（可选）" />
          </el-form-item>
          <el-form-item label="解析图片URL">
            <el-input v-model="questionForm.explanationImageUrl" placeholder="解析图片链接（可选）" />
          </el-form-item>
          <el-form-item label="解析PDF URL">
            <el-input v-model="questionForm.explanationPdfUrl" placeholder="解析PDF链接（可选）" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="questionDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveQuestion" :loading="questionSaving">保存</el-button>
        </template>
      </el-dialog>

      

      <!-- 测试用例抽屉 -->
      <el-drawer v-model="testCaseDrawerVisible" :title="testCaseQuestion ? `测试用例 - ${testCaseQuestion.title}` : '测试用例'" size="60%">
        <div style="display: flex; gap: 10px; margin-bottom: 10px;">
          <el-button @click="addTestCase(false)">添加公开测试用例</el-button>
          <el-button type="warning" @click="addTestCase(true)">添加隐藏测试用例</el-button>
          <el-button type="primary" @click="saveTestCases" :loading="testCasesSaving">保存</el-button>
        </div>

        <div v-if="!testCases.length" class="muted">暂无测试用例</div>
        <el-card v-for="(t, idx) in testCases" :key="idx" shadow="never" style="margin-bottom: 12px;">
          <template #header>
            <div class="card-header">
              <div style="display: flex; gap: 10px; align-items: center;">
                <span>测试用例 #{{ idx + 1 }}</span>
                <el-tag :type="t.hidden ? 'warning' : 'success'" effect="light">{{ t.hidden ? '隐藏' : '公开' }}</el-tag>
              </div>
              <el-button type="danger" size="small" @click="removeTestCase(idx)">删除</el-button>
            </div>
          </template>
          <div class="testcase-grid">
            <div>
              <div class="muted" style="margin-bottom: 6px;">输入</div>
              <el-input v-model="t.inputData" type="textarea" :rows="4" />
            </div>
            <div>
              <div class="muted" style="margin-bottom: 6px;">期望输出</div>
              <el-input v-model="t.expectedOutput" type="textarea" :rows="4" />
            </div>
          </div>
          <div style="display: flex; gap: 12px; align-items: center; margin-top: 10px;">
            <span class="muted">顺序</span>
            <el-input-number v-model="t.orderIndex" :min="0" :step="1" />
            <span class="muted">隐藏</span>
            <el-switch v-model="t.hidden" />
          </div>
        </el-card>
      </el-drawer>

      <!-- 考试编辑对话框 -->
      <el-dialog v-model="examDialogVisible" :title="examEditingId ? '编辑考试' : '新建考试'" width="860px">
        <el-form label-width="110px">
          <el-form-item label="考试名称">
            <el-input v-model="examForm.name" placeholder="请输入考试名称" />
          </el-form-item>
          <el-form-item label="考试模式">
            <el-select v-model="examForm.mode" style="width: 220px;">
              <el-option label="固定试卷" value="FIXED" />
              <el-option label="随机组卷" value="RANDOM" />
            </el-select>
          </el-form-item>
          <el-form-item label="考试时间">
            <el-date-picker v-model="examForm.timeRange" type="datetimerange" range-separator="-" start-placeholder="开始" end-placeholder="结束" />
          </el-form-item>
          <el-form-item label="考试时长(min)">
            <el-input-number v-model="examForm.durationMinutes" :min="1" :step="5" />
          </el-form-item>
          <el-form-item label="总分">
            <el-input-number v-model="examForm.totalScore" :min="0" :step="10" />
          </el-form-item>
          <el-form-item label="允许重交">
            <el-switch v-model="examForm.allowResubmit" />
          </el-form-item>
          <el-form-item label="允许续考">
            <el-switch v-model="examForm.allowResume" />
          </el-form-item>
          <el-form-item label="提交次数限制">
            <el-input-number v-model="examForm.maxSubmitCount" :min="1" :max="99" :step="1" />
            <span class="form-tip">每题最多可提交的次数</span>
          </el-form-item>
          <el-form-item label="考试班级">
            <el-select v-model="examForm.classIds" multiple placeholder="选择班级范围（可多选）" style="width: 100%;">
              <el-option v-for="cls in classes" :key="cls.id" :label="cls.name" :value="cls.id" />
            </el-select>
            <span class="form-tip">不选则需手动授权学生</span>
          </el-form-item>

          <template v-if="examForm.mode === 'RANDOM'">
            <el-form-item label="题目数量">
              <el-input-number v-model="examForm.randomCount" :min="1" :step="1" />
            </el-form-item>
            <el-form-item label="难度范围">
              <el-input v-model="examForm.randomDifficulties" placeholder="EASY,MEDIUM,HARD可多选" />
            </el-form-item>
            <el-form-item label="知识点范围">
              <el-input v-model="examForm.randomKnowledgePoints" placeholder="例如: 数组,字符串可多选" />
            </el-form-item>
          </template>

          <el-divider content-position="left">防作弊设置</el-divider>
          <el-form-item label="强制全屏">
            <el-switch v-model="examForm.enableFullscreen" />
            <span class="form-tip">开启后，考试期间将强制全屏模式</span>
          </el-form-item>
          <el-form-item label="切屏次数限制">
            <el-input-number v-model="examForm.maxSwitchCount" :min="0" :max="10" :step="1" />
            <span class="form-tip">0表示不限制，建议设置3-5次</span>
          </el-form-item>
          <el-form-item label="超限自动交卷" v-if="examForm.maxSwitchCount > 0">
            <el-switch v-model="examForm.autoSubmitOnViolation" />
            <span class="form-tip">开启后，切屏超限将自动提交试卷</span>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="examDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveExam" :loading="examSaving">保存</el-button>
        </template>
      </el-dialog>

      <ExamDesigner
        v-model="examQuestionsDialogVisible"
        :exam="examQuestionsTarget"
        @success="loadTeacherExams"
      />

      <ExamStudentManager
        v-model="examStudentsDialogVisible"
        :exam="examStudentsTarget"
        @success="loadTeacherExams"
      />

      <!-- 教师提交记录抽屉 -->
      <el-drawer v-model="teacherSubmissionsDrawerVisible" title="提交记录（教师端）" size="65%">
        <div style="display: flex; gap: 10px; align-items: center; margin-bottom: 10px;">
          <el-input-number v-model="teacherSubmissionStudentId" :min="1" :step="1" placeholder="学生ID(可选)" />
          <el-button type="primary" @click="loadTeacherSubmissions" :loading="teacherSubmissionsLoading">刷新</el-button>
        </div>
        <el-table :data="teacherSubmissions" style="width: 100%;" height="520">
          <el-table-column prop="id" label="提交ID" width="110" />
          <el-table-column prop="username" label="用户名" width="160" />
          <el-table-column prop="questionId" label="题目ID" width="100" />
          <el-table-column prop="status" label="状态" width="110" />
          <el-table-column prop="score" label="得分" width="90" />
          <el-table-column prop="createdAt" label="时间" width="200" />
          <el-table-column label="操作" width="120">
            <template #default="scope">
              <el-button size="small" @click="openSubmissionDetail(scope.row)">查看</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-drawer>

      <!-- 提交详情对话框 -->
      <el-dialog v-model="submissionDetailDialogVisible" title="提交详情" width="900px">
        <div v-if="submissionDetail">
          <div style="display: flex; gap: 10px; align-items: center; margin-bottom: 10px;">
            <el-tag effect="light">{{ submissionDetail.status }}</el-tag>
            <el-tag effect="light" type="success">{{ submissionDetail.score }} 分</el-tag>
            <span class="muted">题目ID:{{ submissionDetail.questionId }}</span>
            <span class="muted">学生:{{ submissionDetail.username }}</span>
          </div>
          <el-tabs>
            <el-tab-pane label="代码">
              <pre class="code-pre">{{ submissionDetail.sourceCode || '' }}</pre>
            </el-tab-pane>
            <el-tab-pane label="评测结果">
              <pre class="json-pre">{{ JSON.stringify(submissionDetail.detail, null, 2) }}</pre>
            </el-tab-pane>
          </el-tabs>
        </div>
        <template #footer>
          <el-button @click="submissionDetailDialogVisible = false">关闭</el-button>
        </template>
      </el-dialog>

      <BulkImportQuestion v-model="bulkImportVisible" @success="loadQuestions" />

      <el-dialog v-model="solutionDialogVisible" :title="solutionTargetQuestion ? `解法管理 - ${solutionTargetQuestion.title}` : '解法管理'" width="800px">
        <div class="toolbar">
          <div class="toolbar-left">
            <el-button type="primary" size="small" @click="openAddSolution">添加解法</el-button>
          </div>
          <div class="toolbar-right">
            <el-button size="small" @click="loadSolutions" :loading="solutionsLoading">刷新</el-button>
          </div>
        </div>
        <el-table :data="solutions" stripe max-height="400">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="solutionName" label="解法名称" min-width="140" />
          <el-table-column prop="languageId" label="语言" width="120">
            <template #default="scope">
              {{ getLanguageLabel(scope.row.languageId) }}
            </template>
          </el-table-column>
          <el-table-column label="主解法" width="80">
            <template #default="scope">
              <el-tag v-if="scope.row.isPrimary" type="success" effect="light" size="small">是</el-tag>
              <el-tag v-else type="info" effect="light" size="small">否</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220">
            <template #default="scope">
              <el-button size="small" type="primary" link @click="openEditSolution(scope.row)">编辑</el-button>
              <el-button size="small" type="success" link @click="setPrimarySolution(scope.row)" :disabled="scope.row.isPrimary">设为主解法</el-button>
              <el-button size="small" type="danger" link @click="deleteSolution(scope.row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-dialog>

      <el-dialog v-model="solutionFormDialogVisible" :title="solutionFormEditingId ? '编辑解法' : '添加解法'" width="700px">
        <el-form label-width="100px">
          <el-form-item label="解法名称">
            <el-input v-model="solutionForm.solutionName" placeholder="例如：暴力法、双指针法" />
          </el-form-item>
          <el-form-item label="编程语言">
            <el-select v-model="solutionForm.languageId" style="width: 200px;">
              <el-option label="C" :value="50" />
              <el-option label="C++" :value="54" />
              <el-option label="Java" :value="62" />
              <el-option label="Python3" :value="71" />
            </el-select>
          </el-form-item>
          <el-form-item label="源代码">
            <el-input v-model="solutionForm.sourceCode" type="textarea" :rows="10" placeholder="请输入解法源代码" style="font-family: var(--font-mono);" />
          </el-form-item>
          <el-form-item label="解法说明">
            <el-input v-model="solutionForm.explanation" type="textarea" :rows="3" placeholder="解法思路说明（可选）" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="solutionFormDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveSolution" :loading="solutionFormSaving">保存</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="shareDialogVisible" :title="shareTargetQuestion ? `共享题目 - ${shareTargetQuestion.title}` : '共享题目'" width="600px">
        <el-form label-width="100px">
          <el-form-item label="共享给用户ID">
            <el-input v-model="shareForm.targetUserId" placeholder="请输入目标用户ID" style="width: 200px;" />
          </el-form-item>
          <el-form-item label="权限类型">
            <el-select v-model="shareForm.permissionType" style="width: 200px;">
              <el-option label="只读" value="READ" />
              <el-option label="可编辑" value="WRITE" />
            </el-select>
          </el-form-item>
        </el-form>
        <el-button type="primary" @click="doShareQuestion" :loading="shareSaving" style="margin-left: 100px;">确认共享</el-button>

        <el-divider content-position="left">已共享列表</el-divider>
        <el-table :data="shareList" stripe max-height="250" v-loading="shareListLoading">
          <el-table-column prop="userId" label="用户ID" width="100" />
          <el-table-column prop="permissionType" label="权限" width="120">
            <template #default="scope">
              <el-tag :type="scope.row.permissionType === 'WRITE' ? 'warning' : 'success'" effect="light" size="small">
                {{ scope.row.permissionType === 'WRITE' ? '可编辑' : '只读' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100">
            <template #default="scope">
              <el-button size="small" type="danger" link @click="unshareQuestion(scope.row)">取消共享</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-dialog>

      <el-dialog v-model="favoriteDialogVisible" title="我的收藏题目" width="800px">
        <el-table :data="favoriteQuestions" stripe max-height="500" v-loading="favoriteLoading">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="type" label="类型" width="110">
            <template #default="scope">
              <el-tag v-if="scope.row.type === 'PROGRAMMING'" type="success" effect="light">编程题</el-tag>
              <el-tag v-else-if="scope.row.type === 'SINGLE_CHOICE'" type="primary" effect="light">单选题</el-tag>
              <el-tag v-else-if="scope.row.type === 'MULTIPLE_CHOICE'" type="warning" effect="light">多选题</el-tag>
              <el-tag v-else-if="scope.row.type === 'TRUE_FALSE'" type="info" effect="light">判断题</el-tag>
              <el-tag v-else-if="scope.row.type === 'FILL_BLANK'" effect="light">填空题</el-tag>
              <el-tag v-else type="info" effect="light">{{ scope.row.type }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
          <el-table-column prop="difficulty" label="难度" width="90">
            <template #default="scope">
              <el-tag :type="getDifficultyType(scope.row.difficulty)" effect="light">
                {{ getDifficultyLabel(scope.row.difficulty) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120">
            <template #default="scope">
              <el-button size="small" type="danger" link @click="removeFavorite(scope.row)">取消收藏</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-dialog>

      <el-dialog v-model="batchEditDialogVisible" title="批量编辑题目" width="560px" :close-on-click-modal="false">
        <el-alert
          title="提示：只填写需要修改的字段，留空表示不修改该字段"
          type="info"
          :closable="false"
          show-icon
          style="margin-bottom: 16px;"
        />
        <el-form label-width="110px">
          <el-form-item label="题型">
            <el-select v-model="batchEditForm.type" placeholder="不修改" clearable style="width: 220px;">
              <el-option label="编程题" value="PROGRAMMING" />
              <el-option label="单选题" value="SINGLE_CHOICE" />
              <el-option label="多选题" value="MULTIPLE_CHOICE" />
              <el-option label="判断题" value="TRUE_FALSE" />
              <el-option label="填空题" value="FILL_BLANK" />
            </el-select>
          </el-form-item>
          <el-form-item label="难度">
            <el-select v-model="batchEditForm.difficulty" placeholder="不修改" clearable style="width: 220px;">
              <el-option label="简单" value="EASY" />
              <el-option label="中等" value="MEDIUM" />
              <el-option label="困难" value="HARD" />
            </el-select>
          </el-form-item>
          <el-form-item label="知识点">
            <el-input v-model="batchEditForm.knowledgePoints" placeholder="不修改" clearable />
          </el-form-item>
          <el-form-item label="时间限制(ms)">
            <el-input-number v-model="batchEditForm.timeLimitMs" :min="100" :step="100" placeholder="不修改" />
          </el-form-item>
          <el-form-item label="内存限制(MB)">
            <el-input-number v-model="batchEditForm.memoryLimitMb" :min="16" :step="16" placeholder="不修改" />
          </el-form-item>
          <el-form-item label="发布状态">
            <el-select v-model="batchEditForm.published" placeholder="不修改" clearable style="width: 220px;">
              <el-option label="已发布" :value="true" />
              <el-option label="未发布" :value="false" />
            </el-select>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="batchEditDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveBatchEdit" :loading="batchEditSaving">确认修改</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="classGroupDialogVisible" :title="classGroupTarget ? `分组管理 - ${classGroupTarget.name}` : '分组管理'" width="800px">
        <div class="toolbar">
          <div class="toolbar-left">
            <el-button type="primary" size="small" @click="openCreateGroup">新建分组</el-button>
          </div>
          <div class="toolbar-right">
            <el-button size="small" @click="loadClassGroups" :loading="classGroupsLoading">刷新</el-button>
          </div>
        </div>
        <el-table :data="classGroups" stripe max-height="400">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="name" label="分组名称" min-width="160" />
          <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
          <el-table-column label="操作" width="280">
            <template #default="scope">
              <el-button size="small" type="primary" link @click="openGroupMembers(scope.row)">成员管理</el-button>
              <el-button size="small" type="primary" link @click="openEditGroup(scope.row)">编辑</el-button>
              <el-button size="small" type="danger" link @click="deleteGroup(scope.row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-dialog>

      <el-dialog v-model="groupFormDialogVisible" :title="groupFormEditingId ? '编辑分组' : '新建分组'" width="500px">
        <el-form label-width="80px">
          <el-form-item label="分组名称">
            <el-input v-model="groupForm.name" placeholder="请输入分组名称" />
          </el-form-item>
          <el-form-item label="描述">
            <el-input v-model="groupForm.description" type="textarea" :rows="3" placeholder="分组描述（可选）" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="groupFormDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveGroup" :loading="groupFormSaving">保存</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="groupMembersDialogVisible" :title="groupMembersTarget ? `成员管理 - ${groupMembersTarget.name}` : '成员管理'" width="700px">
        <div class="toolbar">
          <div class="toolbar-left">
            <el-select v-model="groupAddStudentId" placeholder="选择学生" style="width: 200px;">
              <el-option v-for="s in classStudents.filter(cs => !groupMembers.some(gm => gm.id === cs.id))" :key="s.id" :label="`${s.realName || s.username} (ID:${s.id})`" :value="s.id" />
            </el-select>
            <el-button type="primary" size="small" @click="addMemberToGroup" :loading="groupMemberSaving">添加成员</el-button>
          </div>
        </div>
        <el-table :data="groupMembers" stripe max-height="350">
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="username" label="用户名" min-width="140" />
          <el-table-column prop="realName" label="姓名" min-width="140" />
          <el-table-column label="操作" width="100">
            <template #default="scope">
              <el-button size="small" type="danger" link @click="removeMemberFromGroup(scope.row)">移除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-dialog>

      <!-- 作业编辑对话框 -->
      <el-dialog v-model="homeworkDialogVisible" :title="homeworkEditingId ? '编辑作业' : '新建作业'" width="700px">
        <el-form label-width="100px">
          <el-form-item label="作业名称">
            <el-input v-model="homeworkForm.name" placeholder="请输入作业名称" />
          </el-form-item>
          <el-form-item label="所属课程">
            <el-select v-model="homeworkForm.courseId" placeholder="请选择课程" style="width: 100%;">
              <el-option v-for="course in courses" :key="course.id" :label="course.name" :value="course.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="作业描述">
            <el-input v-model="homeworkForm.description" type="textarea" :rows="3" placeholder="请输入作业描述" />
          </el-form-item>
          <el-form-item label="开始时间">
            <el-date-picker v-model="homeworkForm.startAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%;" />
          </el-form-item>
          <el-form-item label="截止时间">
            <el-date-picker v-model="homeworkForm.endAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%;" />
          </el-form-item>
          <el-form-item label="总分">
            <el-input-number v-model="homeworkForm.totalScore" :min="0" :step="10" />
          </el-form-item>
          <el-form-item label="提交次数">
            <el-input-number v-model="homeworkForm.maxSubmitCount" :min="-1" :step="1" />
            <span class="muted-text">-1表示无限制</span>
          </el-form-item>
          <el-form-item label="批改模式">
            <el-select v-model="homeworkForm.gradingMode" style="width: 100%;">
              <el-option label="自动判分" value="AUTO" />
              <el-option label="手动批改" value="MANUAL" />
              <el-option label="混合模式" value="HYBRID" />
            </el-select>
          </el-form-item>
          <el-form-item label="关联班级">
            <el-select v-model="homeworkForm.classIds" multiple placeholder="请选择关联班级" style="width: 100%;">
              <el-option v-for="clazz in classes" :key="clazz.id" :label="clazz.name" :value="clazz.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="允许迟交">
            <el-switch v-model="homeworkForm.allowLateSubmit" />
          </el-form-item>
          <el-form-item v-if="homeworkForm.allowLateSubmit" label="迟交扣分">
            <el-input-number v-model="homeworkForm.lateSubmitPenalty" :min="0" :max="100" />
            <span style="margin-left: 10px;">%</span>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="homeworkDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveHomework" :loading="homeworkSaving">保存</el-button>
        </template>
      </el-dialog>

      <!-- 作业题目设置对话框 -->
      <el-dialog v-model="homeworkQuestionsDialogVisible" :title="homeworkQuestionsTarget ? `设置题目 - ${homeworkQuestionsTarget.name}` : '设置题目'" width="1000px" @open="onHomeworkQuestionsDialogOpen">
        <el-alert
          :title="`已选 ${selectedHomeworkQuestions.length} 道题，合计 ${totalSelectedScore} 分`"
          :type="selectedHomeworkQuestions.length > 0 ? 'success' : 'info'"
          :closable="false"
          style="margin-bottom: 12px;"
        />
        <div class="toolbar">
          <div class="toolbar-left">
            <el-input v-model="questionSearchKeyword" placeholder="搜索题目" style="width: 200px;" clearable @keyup.enter="searchQuestionsForHomework" />
            <el-select v-model="questionFilterType" placeholder="题型" clearable size="default" style="width: 130px;" @change="searchQuestionsForHomework">
              <el-option label="编程题" value="PROGRAMMING" />
              <el-option label="单选题" value="SINGLE_CHOICE" />
              <el-option label="多选题" value="MULTIPLE_CHOICE" />
              <el-option label="判断题" value="TRUE_FALSE" />
              <el-option label="填空题" value="FILL_BLANK" />
            </el-select>
            <el-select v-model="questionFilterDifficulty" placeholder="难度" clearable size="default" style="width: 100px;" @change="searchQuestionsForHomework">
              <el-option label="简单" value="EASY" />
              <el-option label="中等" value="MEDIUM" />
              <el-option label="困难" value="HARD" />
            </el-select>
            <el-button type="primary" @click="searchQuestionsForHomework">搜索</el-button>
            <el-button @click="resetQuestionFilters">重置</el-button>
          </div>
          <div class="toolbar-right">
            <el-button type="success" @click="saveHomeworkQuestions" :loading="homeworkQuestionsSaving">保存题目</el-button>
          </div>
        </div>
        <el-table ref="homeworkQuestionsTableRef" :data="filteredAvailableQuestions" stripe height="420" row-key="id" @selection-change="handleHomeworkQuestionSelection">
          <el-table-column type="selection" width="50" />
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="type" label="类型" width="120">
            <template #default="scope">
              <el-tag v-if="scope.row.type === 'PROGRAMMING'" type="success" effect="light">编程题</el-tag>
              <el-tag v-else-if="scope.row.type === 'SINGLE_CHOICE'" type="primary" effect="light">单选题</el-tag>
              <el-tag v-else-if="scope.row.type === 'MULTIPLE_CHOICE'" type="warning" effect="light">多选题</el-tag>
              <el-tag v-else-if="scope.row.type === 'TRUE_FALSE'" type="info" effect="light">判断题</el-tag>
              <el-tag v-else type="info" effect="light">填空题</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
          <el-table-column prop="difficulty" label="难度" width="100">
            <template #default="scope">
              <el-tag :type="getDifficultyType(scope.row.difficulty)" effect="light">
                {{ getDifficultyLabel(scope.row.difficulty) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="分值" width="120">
            <template #default="scope">
              <el-input-number v-model="scope.row.selectedScore" :min="0" :max="100" size="small" />
            </template>
          </el-table-column>
        </el-table>
      </el-dialog>

      <!-- 作业学生授权对话框 -->
      <el-dialog v-model="homeworkStudentsDialogVisible" :title="homeworkStudentsTarget ? `授权学生 - ${homeworkStudentsTarget.name}` : '授权学生'" width="1000px" @open="onHomeworkStudentsDialogOpen">
        <el-alert
          :title="`已授权 ${authorizedStudents.length} 名学生${pendingAddStudents.length > 0 ? `（待新增 ${pendingAddStudents.length} 人）` : ''}${pendingRemoveIds.length > 0 ? `（待移除 ${pendingRemoveIds.length} 人）` : ''}`"
          :type="(pendingAddStudents.length + pendingRemoveIds.length) > 0 ? 'warning' : 'info'"
          :closable="false"
          style="margin-bottom: 12px;"
        />
        <div class="students-grid">
          <!-- 左侧：可选学生池 -->
          <div class="students-pane">
            <div class="pane-header">
              <span class="pane-title">可选学生</span>
              <div class="pane-filters">
                <el-select v-model="studentPickerClassId" placeholder="按班级筛选" clearable size="small" style="width: 160px;" @change="loadStudentPool">
                  <el-option v-for="c in classes" :key="c.id" :label="c.name" :value="c.id" />
                </el-select>
                <el-input v-model="studentPickerKeyword" placeholder="搜索学号/姓名" size="small" clearable style="width: 160px;" @input="debouncedLoadStudentPool" />
              </div>
            </div>
            <el-table
              ref="studentPoolTableRef"
              :data="studentPool"
              stripe
              height="380"
              row-key="id"
              @selection-change="handleStudentPoolSelection"
              v-loading="studentPoolLoading"
            >
              <el-table-column type="selection" width="50" :selectable="(row) => !authorizedStudentIds.includes(row.id)" />
              <el-table-column prop="id" label="ID" width="70" />
              <el-table-column prop="studentNumber" label="学号" width="120" />
              <el-table-column prop="realName" label="姓名" min-width="100" />
              <el-table-column prop="username" label="账号" min-width="100" />
            </el-table>
            <div style="margin-top: 8px; text-align: right;">
              <el-pagination
                v-model:current-page="studentPoolPage"
                v-model:page-size="studentPoolPageSize"
                :page-sizes="[10, 20, 50]"
                :total="studentPoolTotal"
                layout="total, sizes, prev, pager, next"
                small
                @current-change="loadStudentPool"
                @size-change="loadStudentPool"
              />
            </div>
          </div>

          <!-- 中间操作区 -->
          <div class="pane-actions">
            <el-button :disabled="pendingPoolSelection.length === 0" type="primary" plain @click="addSelectedStudents">
              <el-icon><ArrowRight /></el-icon>
              添加
            </el-button>
            <el-button :disabled="pendingAuthorizedSelection.length === 0" type="warning" plain @click="removeSelectedStudents">
              <el-icon><ArrowLeft /></el-icon>
              移除
            </el-button>
            <el-divider />
            <el-input
              v-model="homeworkStudentIdsText"
              type="textarea"
              :rows="3"
              placeholder="也可手动粘贴学生ID（逗号/换行分隔）"
              size="small"
            />
            <el-button size="small" plain @click="importStudentIdsFromText" :disabled="!homeworkStudentIdsText.trim()">
              解析为学生
            </el-button>
            <el-input v-model.number="directAddStudentId" placeholder="按ID添加单个学生" size="small" style="margin-top: 8px;" @keyup.enter="addStudentById" />
          </div>

          <!-- 右侧：已授权学生 -->
          <div class="students-pane">
            <div class="pane-header">
              <span class="pane-title">已授权学生</span>
              <el-button size="small" type="danger" plain :disabled="pendingAuthorizedSelection.length === 0" @click="removeSelectedStudents">
                <el-icon><Delete /></el-icon>批量移除
              </el-button>
            </div>
            <el-table
              ref="authorizedStudentsTableRef"
              :data="authorizedStudents"
              stripe
              height="380"
              row-key="id"
              @selection-change="handleAuthorizedSelection"
            >
              <el-table-column type="selection" width="50" />
              <el-table-column prop="studentId" label="ID" width="70" />
              <el-table-column prop="studentNumber" label="学号" width="120" />
              <el-table-column prop="realName" label="姓名" min-width="100" />
              <el-table-column prop="username" label="账号" min-width="100" />
            </el-table>
          </div>
        </div>

        <template #footer>
          <el-button @click="homeworkStudentsDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="homeworkStudentsSaving" @click="saveHomeworkStudents">保存授权</el-button>
        </template>
      </el-dialog>

      <!-- 作业成绩查看对话框 -->
      <el-dialog v-model="homeworkResultsDialogVisible" :title="homeworkResultsTarget ? `作业成绩 - ${homeworkResultsTarget.name}` : '作业成绩'" width="900px">
        <div class="toolbar">
          <div class="toolbar-left">
            <el-button type="warning" @click="openBatchGrade">
              <el-icon><Edit /></el-icon>批量批改
            </el-button>
          </div>
          <div class="toolbar-right">
            <el-button type="success" @click="exportHomeworkResults" :loading="homeworkExportLoading">
              <el-icon><Download /></el-icon>导出Excel
            </el-button>
            <el-button @click="loadHomeworkResults" :loading="homeworkResultsLoading">刷新</el-button>
          </div>
        </div>
        <el-table :data="homeworkResults" stripe height="400">
          <el-table-column prop="studentId" label="学生ID" width="100" />
          <el-table-column prop="totalScore" label="总分" width="100">
            <template #default="scope">
              <el-tag type="primary" effect="dark">{{ scope.row.totalScore ?? 0 }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="autoScore" label="自动分" width="100" />
          <el-table-column prop="manualScore" label="人工分" width="100" />
          <el-table-column prop="submitCount" label="提交次数" width="100" />
          <el-table-column prop="submittedAt" label="提交时间" width="180">
            <template #default="scope">
              {{ scope.row.submittedAt ? formatDate(scope.row.submittedAt) : '-' }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150">
            <template #default="scope">
              <el-button size="small" type="primary" link @click="viewHomeworkStudentSubmissions(scope.row)">查看提交</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-dialog>

      <!-- 作业提交查看对话框 -->
      <el-dialog v-model="homeworkSubmissionsDialogVisible" title="学生提交记录" width="900px">
        <el-table :data="homeworkStudentSubmissions" stripe height="400">
          <el-table-column prop="id" label="提交ID" width="100" />
          <el-table-column prop="questionId" label="题目ID" width="100" />
          <el-table-column prop="status" label="状态" width="100">
            <template #default="scope">
              <el-tag :type="scope.row.status === 'AC' ? 'success' : 'danger'" effect="light">
                {{ scope.row.status }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="score" label="得分" width="80" />
          <el-table-column prop="manualScore" label="人工分" width="80" />
          <el-table-column prop="submitCount" label="提交次数" width="100" />
          <el-table-column prop="createdAt" label="时间" width="180">
            <template #default="scope">
              {{ formatDate(scope.row.createdAt) }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150">
            <template #default="scope">
              <el-button size="small" type="primary" @click="openHomeworkSubmissionGrade(scope.row)">批改</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-dialog>

      <!-- 作业人工批改对话框 -->
      <el-dialog v-model="homeworkGradeDialogVisible" title="人工批改" width="500px">
        <el-form label-width="80px">
          <el-form-item label="得分">
            <el-input-number v-model="homeworkGradeForm.score" :min="0" :max="100" />
          </el-form-item>
          <el-form-item label="评语">
            <el-input v-model="homeworkGradeForm.comment" type="textarea" :rows="3" placeholder="请输入评语" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="homeworkGradeDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveHomeworkGrade" :loading="homeworkGradeSaving">保存</el-button>
        </template>
      </el-dialog>

      <!-- 批量批改对话框 -->
      <el-dialog v-model="batchGradeDialogVisible" title="批量批改" width="900px">
        <el-table :data="batchGradeList" stripe max-height="500">
          <el-table-column prop="studentName" label="学生姓名" width="120" />
          <el-table-column prop="autoScore" label="自动评分" width="100">
            <template #default="scope">
              {{ scope.row.autoScore ?? '-' }}
            </template>
          </el-table-column>
          <el-table-column label="人工评分" width="150">
            <template #default="scope">
              <el-input-number v-model="scope.row.manualScore" :min="0" :max="100" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="评语" min-width="200">
            <template #default="scope">
              <el-input v-model="scope.row.comment" size="small" placeholder="请输入评语" />
            </template>
          </el-table-column>
        </el-table>
        <template #footer>
          <el-button @click="batchGradeDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="saveBatchGrade" :loading="batchGradeSaving">保存全部</el-button>
        </template>
      </el-dialog>

      <!-- 拒绝申请对话框 -->
      <el-dialog v-model="rejectRequestDialogVisible" title="拒绝加入申请" width="500px">
        <el-form :model="rejectForm" label-width="80px">
          <el-form-item label="拒绝原因">
            <el-input v-model="rejectForm.reason" type="textarea" :rows="3" placeholder="请输入拒绝原因（选填）" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="rejectRequestDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="confirmRejectJoinRequest" :loading="rejectRequestLoading">确认拒绝</el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, reactive, computed, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import * as XLSX from 'xlsx'
import { useUserStore } from '../store/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { questionAPI, examAPI, teacherResultAPI, courseAPI, classAPI, classGroupAPI, teacherStudentAPI, courseExtendedAPI, homeworkAPI, exportAPI, permissionAPI, classJoinAPI } from '../api'
import {
  Reading, Warning, InfoFilled, User, Edit, Document, Refresh,
  Collection, CircleCheck, TrendCharts, More, View, Clock, Calendar,
  Delete, Plus, Upload, Download, Notebook, DocumentCopy, Star, Bell
} from '@element-plus/icons-vue'
import ExamDesigner from '../components/ExamDesigner.vue'
import ExamStudentManager from '../components/ExamStudentManager.vue'
import BulkImportQuestion from '../components/BulkImportQuestion.vue'

const userStore = useUserStore()
const router = useRouter()

const activeTab = ref('questions')

// 计算属性
const publishedExamsCount = computed(() => {
  return teacherExams.value.filter(e => e.published).length
})

// 课程/班级相关
const courses = ref([])
const coursesLoading = ref(false)
const courseDialogVisible = ref(false)
const courseSaving = ref(false)
const courseEditingId = ref(null)
const courseForm = reactive({
  name: '',
  code: '',
  description: '',
  credit: 0
})

const classes = ref([])
const classesLoading = ref(false)
const classDialogVisible = ref(false)
const classSaving = ref(false)
const classEditingId = ref(null)
const selectedCourseIdForClassFilter = ref(null)
const classForm = reactive({
  name: '',
  code: '',
  courseId: null
})
const classStudentsDialogVisible = ref(false)
const classStudentsTarget = ref(null)
const classStudentsLoading = ref(false)
const classStudents = ref([])
const studentSearchKeyword = ref('')
const studentSearchLoading = ref(false)
const studentSearchResults = ref([])
const createStudentsIfNotExists = ref(false)
const classImportLoading = ref(false)
const classImportFile = ref(null)
const classImportFileList = ref([])
const classImportResult = ref(null)
const courseContentDialogVisible = ref(false)
const courseContentTarget = ref(null)
const courseContentLoading = ref(false)
const courseContentSaving = ref(false)
const courseContentTab = ref('notices')
const courseNotices = ref([])
const courseOutlines = ref([])
const knowledgePoints = ref([])
const noticeDialogVisible = ref(false)
const noticeEditingId = ref(null)
const noticeForm = reactive({
  title: '',
  content: '',
  noticeType: 'GENERAL',
  priority: 'NORMAL',
  publishAt: ''
})
const outlineDialogVisible = ref(false)
const outlineEditingId = ref(null)
const outlineForm = reactive({
  title: '',
  version: '',
  content: ''
})
const knowledgePointDialogVisible = ref(false)
const knowledgePointEditingId = ref(null)
const knowledgePointForm = reactive({
  name: '',
  description: '',
  orderIndex: 0
})

// 题目相关
const questions = ref([])
const questionsLoading = ref(false)
const questionDialogVisible = ref(false)
const questionSaving = ref(false)
const questionEditingId = ref(null)
const questionForm = reactive({
  type: 'PROGRAMMING',
  title: '',
  description: '',
  inputDesc: '',
  outputDesc: '',
  sampleInput: '',
  sampleOutput: '',
  difficulty: 'EASY',
  knowledgePoints: '',
  timeLimitMs: 1000,
  memoryLimitMb: 64,
  choiceOptions: [{ text: '' }, { text: '' }, { text: '' }, { text: '' }],
  choiceCorrectOption: 'A',
  choiceCorrectOptions: [],
  trueFalseAnswer: 'TRUE',
  fillBlankAnswer: '',
  explanationText: '',
  explanationImageUrl: '',
  explanationPdfUrl: '',
  testCases: []
})

const testCaseDrawerVisible = ref(false)
const testCaseQuestion = ref(null)
const testCases = ref([])
const testCasesSaving = ref(false)

const selectedQuestionIds = ref([])
const batchEditDialogVisible = ref(false)
const batchEditSaving = ref(false)
const batchEditForm = reactive({
  difficulty: '',
  type: '',
  knowledgePoints: '',
  timeLimitMs: null,
  memoryLimitMb: null,
  published: null
})

const bulkImportVisible = ref(false)
const importText = ref('')
const importDialogVisible = ref(false)

const questionFilter = reactive({
  keyword: '',
  type: '',
  difficulty: '',
  published: ''
})
const filteredQuestions = computed(() => {
  let list = questions.value
  if (questionFilter.keyword) {
    const kw = questionFilter.keyword.toLowerCase()
    list = list.filter(q => q.title?.toLowerCase().includes(kw))
  }
  if (questionFilter.type) {
    list = list.filter(q => q.type === questionFilter.type)
  }
  if (questionFilter.difficulty) {
    list = list.filter(q => q.difficulty === questionFilter.difficulty)
  }
  if (questionFilter.published !== '') {
    const pub = questionFilter.published === '1'
    list = list.filter(q => q.published === pub)
  }
  return list
})

const solutionDialogVisible = ref(false)
const solutionTargetQuestion = ref(null)
const solutions = ref([])
const solutionsLoading = ref(false)
const solutionFormDialogVisible = ref(false)
const solutionFormEditingId = ref(null)
const solutionFormSaving = ref(false)
const solutionForm = reactive({
  solutionName: '',
  languageId: 71,
  sourceCode: '',
  explanation: ''
})

const shareDialogVisible = ref(false)
const shareTargetQuestion = ref(null)
const shareSaving = ref(false)
const shareForm = reactive({
  targetUserId: '',
  permissionType: 'READ'
})
const shareList = ref([])
const shareListLoading = ref(false)

const favoriteDialogVisible = ref(false)
const favoriteQuestions = ref([])
const favoriteLoading = ref(false)

const classGroupDialogVisible = ref(false)
const classGroupTarget = ref(null)
const classGroups = ref([])
const classGroupsLoading = ref(false)
const groupFormDialogVisible = ref(false)
const groupFormEditingId = ref(null)
const groupFormSaving = ref(false)
const groupForm = reactive({
  name: '',
  description: ''
})
const groupMembersDialogVisible = ref(false)
const groupMembersTarget = ref(null)
const groupMembers = ref([])
const groupAddStudentId = ref(null)
const groupMemberSaving = ref(false)

const courseTeacherDialogVisible = ref(false)
const courseTeacherTarget = ref(null)
const courseTeacherList = ref([])
const courseTeacherLoading = ref(false)
const teacherSearchKeyword = ref('')
const teacherSearchLoading = ref(false)
const teacherSearchResults = ref([])

// 考试相关
const teacherExams = ref([])
const teacherExamsLoading = ref(false)
const examDialogVisible = ref(false)
const examSaving = ref(false)
const examEditingId = ref(null)
const examForm = reactive({
  name: '',
  mode: 'FIXED',
  timeRange: [],
  durationMinutes: 60,
  totalScore: 100,
  allowResubmit: false,
  allowResume: true,
  maxSubmitCount: 1,
  classIds: [],
  randomCount: 10,
  randomDifficulties: '',
  randomKnowledgePoints: '',
  enableFullscreen: true,
  maxSwitchCount: 3,
  autoSubmitOnViolation: false
})

const examQuestionsDialogVisible = ref(false)
const examQuestionsSaving = ref(false)
const examQuestionsTarget = ref(null)
const examSelectedQuestionIds = ref([])
const questionScoreMap = reactive({})

const examStudentsDialogVisible = ref(false)
const examStudentsSaving = ref(false)
const examStudentsTarget = ref(null)
const examStudentIdsText = ref('')

// 成绩相关
const selectedExamForTeacher = ref(null)
const teacherResults = ref([])
const teacherResultsLoading = ref(false)
const teacherSubmissionsDrawerVisible = ref(false)
const teacherSubmissionStudentId = ref(null)
const teacherSubmissionsLoading = ref(false)
const teacherSubmissions = ref([])

const submissionDetailDialogVisible = ref(false)
const submissionDetail = ref(null)

// 作业相关
const teacherHomeworks = ref([])
const teacherHomeworksLoading = ref(false)
const homeworkDialogVisible = ref(false)
const homeworkSaving = ref(false)
const homeworkEditingId = ref(null)
const homeworkForm = reactive({
  name: '',
  courseId: null,
  description: '',
  startAt: '',
  endAt: '',
  totalScore: 100,
  maxSubmitCount: -1,
  gradingMode: 'AUTO',
  allowLateSubmit: false,
  lateSubmitPenalty: 0,
  classIds: []
})

const homeworkClassMap = reactive({})

const homeworkQuestionsDialogVisible = ref(false)
const homeworkQuestionsSaving = ref(false)
const homeworkQuestionsTarget = ref(null)
const homeworkQuestionsTableRef = ref(null)
const availableQuestions = ref([])
const questionSearchKeyword = ref('')
const questionFilterType = ref('')
const questionFilterDifficulty = ref('')
const selectedHomeworkQuestions = ref([])

// 按题型/难度/关键字再过滤一次，前端即时响应
const filteredAvailableQuestions = computed(() => {
  let list = availableQuestions.value
  if (questionFilterType.value) {
    list = list.filter(q => q.type === questionFilterType.value)
  }
  if (questionFilterDifficulty.value) {
    list = list.filter(q => q.difficulty === questionFilterDifficulty.value)
  }
  if (questionSearchKeyword.value) {
    const kw = questionSearchKeyword.value.toLowerCase()
    list = list.filter(q => (q.title || '').toLowerCase().includes(kw))
  }
  return list
})

// 已选题目总分（避免展示被取消的题）
const totalSelectedScore = computed(() => {
  return selectedHomeworkQuestions.value.reduce(
    (sum, q) => sum + (Number(q.selectedScore) || 0), 0)
})

const resetQuestionFilters = () => {
  questionSearchKeyword.value = ''
  questionFilterType.value = ''
  questionFilterDifficulty.value = ''
  searchQuestionsForHomework()
}

const homeworkStudentsDialogVisible = ref(false)
const homeworkStudentsSaving = ref(false)
const homeworkStudentsTarget = ref(null)
const homeworkStudentIdsText = ref('')
// 学生授权：双面板数据
const studentPool = ref([])
const studentPoolLoading = ref(false)
const studentPoolPage = ref(1)
const studentPoolPageSize = ref(10)
const studentPoolTotal = ref(0)
const studentPickerClassId = ref(null)
const studentPickerKeyword = ref('')
const studentPoolTableRef = ref(null)
const pendingPoolSelection = ref([])
const authorizedStudents = ref([])
const authorizedStudentIds = ref([])
const pendingAddStudents = ref([])        // 还未提交到后端的新增
const pendingRemoveIds = ref(new Set())  // 还未提交到后端的待移除
const pendingAuthorizedSelection = ref([])
const authorizedStudentsTableRef = ref(null)
const directAddStudentId = ref(null)
let studentPoolDebounceTimer = null

const homeworkResultsDialogVisible = ref(false)
const homeworkResultsLoading = ref(false)
const homeworkResultsTarget = ref(null)
const homeworkResults = ref([])
const homeworkExportLoading = ref(false)

const homeworkSubmissionsDialogVisible = ref(false)
const homeworkStudentSubmissions = ref([])

const homeworkGradeDialogVisible = ref(false)
const homeworkGradeSaving = ref(false)
const homeworkGradeForm = reactive({
  submissionId: null,
  score: 0,
  comment: ''
})

const homeworkGradingSubmissionId = ref(null)

const batchGradeDialogVisible = ref(false)
const batchGradeSaving = ref(false)
const batchGradeList = ref([])

const joinRequestFilterClassId = ref(null)
const pendingJoinRequests = ref([])
const joinRequestsLoading = ref(false)
const rejectRequestDialogVisible = ref(false)
const rejectRequestLoading = ref(false)
const rejectForm = reactive({
  requestId: null,
  reason: ''
})

const pendingJoinRequestCount = computed(() => pendingJoinRequests.value.length)

onMounted(() => {
  if (userStore.isLoggedIn && (userStore.userRole === 'TEACHER' || userStore.userRole === 'SUPER_ADMIN')) {
    loadCourses()
    loadClasses()
    loadQuestions()
    loadTeacherExams()
    loadTeacherHomeworks()
    loadPendingJoinRequests()
  }
})

// 课程/班级相关方法
const loadCourses = async () => {
  coursesLoading.value = true
  try {
    const response = await courseAPI.list()
    if (response?.success) {
      courses.value = response.data || []
    } else {
      throw new Error(response?.message || '获取课程列表失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '获取课程列表失败')
  } finally {
    coursesLoading.value = false
  }
}

const loadClasses = async () => {
  classesLoading.value = true
  try {
    const response = selectedCourseIdForClassFilter.value
      ? await classAPI.listByCourse(selectedCourseIdForClassFilter.value)
      : await classAPI.list()
    if (response?.success) {
      classes.value = response.data || []
    } else {
      throw new Error(response?.message || '获取班级列表失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '获取班级列表失败')
  } finally {
    classesLoading.value = false
  }
}

const openCreateCourse = () => {
  resetCourseForm()
  courseEditingId.value = null
  courseDialogVisible.value = true
}

const openEditCourse = (course) => {
  courseEditingId.value = course.id
  courseForm.name = course.name || ''
  courseForm.code = course.code || ''
  courseForm.description = course.description || ''
  courseForm.credit = course.credit ?? 0
  courseDialogVisible.value = true
}

const saveCourse = async () => {
  if (!courseForm.name.trim() || !courseForm.code.trim()) {
    ElMessage.warning('请填写课程名称和课程编号')
    return
  }
  courseSaving.value = true
  try {
    const data = {
      name: courseForm.name.trim(),
      code: courseForm.code.trim(),
      description: courseForm.description?.trim() || '',
      credit: courseForm.credit ?? 0
    }
    if (courseEditingId.value) {
      await courseAPI.update(courseEditingId.value, data)
      ElMessage.success('更新课程成功')
    } else {
      await courseAPI.create(data)
      ElMessage.success('创建课程成功')
    }
    courseDialogVisible.value = false
    await loadCourses()
  } catch (error) {
    ElMessage.error(error.message || '保存课程失败')
  } finally {
    courseSaving.value = false
  }
}

const deleteCourse = async (course) => {
  try {
    await ElMessageBox.confirm(`确定删除课程“${course.name}”吗？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await courseAPI.delete(course.id)
    ElMessage.success('删除课程成功')
    await loadCourses()
    await loadClasses()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除课程失败')
    }
  }
}

const toggleCoursePublish = async (course) => {
  try {
    if (course.published) {
      await courseAPI.unpublish(course.id)
      ElMessage.success('课程已取消发布')
    } else {
      await courseAPI.publish(course.id)
      ElMessage.success('课程已发布')
    }
    await loadCourses()
  } catch (error) {
    ElMessage.error(error.message || '更新课程发布状态失败')
  }
}

const viewCourseClasses = async (course) => {
  activeTab.value = 'classes'
  selectedCourseIdForClassFilter.value = course.id
  await loadClasses()
}

const handleCourseFilterChange = async () => {
  await loadClasses()
}

const openCreateClass = () => {
  if (!courses.value.length) {
    ElMessage.warning('请先创建课程')
    return
  }
  resetClassForm()
  classEditingId.value = null
  classForm.courseId = selectedCourseIdForClassFilter.value || courses.value[0]?.id || null
  classDialogVisible.value = true
}

const openEditClass = (clazz) => {
  classEditingId.value = clazz.id
  classForm.name = clazz.name || ''
  classForm.code = clazz.code || ''
  classForm.courseId = clazz.courseId || null
  classDialogVisible.value = true
}

const saveClass = async () => {
  if (!classForm.name.trim() || !classForm.code.trim() || !classForm.courseId) {
    ElMessage.warning('请完整填写班级名称、编号和所属课程')
    return
  }
  classSaving.value = true
  try {
    const data = {
      name: classForm.name.trim(),
      code: classForm.code.trim(),
      courseId: classForm.courseId
    }
    if (classEditingId.value) {
      await classAPI.update(classEditingId.value, data)
      ElMessage.success('更新班级成功')
    } else {
      await classAPI.create(data)
      ElMessage.success('创建班级成功')
    }
    classDialogVisible.value = false
    await loadClasses()
  } catch (error) {
    ElMessage.error(error.message || '保存班级失败')
  } finally {
    classSaving.value = false
  }
}

const deleteClass = async (clazz) => {
  try {
    await ElMessageBox.confirm(`确定删除班级“${clazz.name}”吗？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await classAPI.delete(clazz.id)
    ElMessage.success('删除班级成功')
    await loadClasses()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除班级失败')
    }
  }
}

const openClassStudents = async (clazz) => {
  classStudentsTarget.value = clazz
  classStudentsDialogVisible.value = true
  studentSearchKeyword.value = ''
  studentSearchResults.value = []
  createStudentsIfNotExists.value = false
  classImportFile.value = null
  classImportFileList.value = []
  classImportResult.value = null
  await loadClassStudents()
}

const loadClassStudents = async () => {
  if (!classStudentsTarget.value) return
  classStudentsLoading.value = true
  try {
    const response = await teacherStudentAPI.listByClass(classStudentsTarget.value.id)
    if (response?.success) {
      classStudents.value = response.data || []
    } else {
      throw new Error(response?.message || '获取班级学生失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '获取班级学生失败')
  } finally {
    classStudentsLoading.value = false
  }
}

const searchStudents = async () => {
  const keyword = studentSearchKeyword.value.trim()
  studentSearchLoading.value = true
  try {
    const response = await classJoinAPI.searchPlatformStudents(keyword)
    if (response?.success) {
      studentSearchResults.value = response.data || []
    } else {
      throw new Error(response?.message || '搜索学生失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '搜索学生失败')
  } finally {
    studentSearchLoading.value = false
  }
}

const addStudentToClass = async (student) => {
  if (!classStudentsTarget.value) return
  try {
    await classAPI.addStudent(classStudentsTarget.value.id, student.id)
    ElMessage.success('添加学生成功')
    await loadClassStudents()
  } catch (error) {
    ElMessage.error(error.message || '添加学生失败')
  }
}

const removeStudentFromClass = async (student) => {
  if (!classStudentsTarget.value) return
  try {
    await ElMessageBox.confirm(
      `确定将学生“${student.realName || student.username}”移出该班级吗？`,
      '移除确认',
      { confirmButtonText: '移除', cancelButtonText: '取消', type: 'warning' }
    )
    await teacherStudentAPI.removeStudent(classStudentsTarget.value.id, student.id)
    ElMessage.success('移除学生成功')
    await loadClassStudents()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '移除学生失败')
    }
  }
}

const toggleStudentStatus = async (student) => {
  if (!classStudentsTarget.value) return
  const isDisabled = student.enabled === false
  const actionText = isDisabled ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(
      `确定${actionText}学生"${student.realName || student.username}"吗？`,
      `${actionText}确认`,
      { confirmButtonText: actionText, cancelButtonText: '取消', type: 'warning' }
    )
    const response = isDisabled
      ? await teacherStudentAPI.enableStudent(classStudentsTarget.value.id, student.id)
      : await teacherStudentAPI.disableStudent(classStudentsTarget.value.id, student.id)
    if (response?.success) {
      ElMessage.success(`${actionText}学生成功`)
      await loadClassStudents()
    } else {
      throw new Error(response?.message || `${actionText}学生失败`)
    }
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || `${actionText}学生失败`)
    }
  }
}

const resetStudentPwd = async (student) => {
  if (!classStudentsTarget.value) return
  try {
    await ElMessageBox.confirm(
      `确定重置学生"${student.realName || student.username}"的密码吗？重置后密码将恢复为默认密码。`,
      '重置密码确认',
      { confirmButtonText: '重置', cancelButtonText: '取消', type: 'warning' }
    )
    const response = await teacherStudentAPI.resetStudentPassword(classStudentsTarget.value.id, student.id)
    if (response?.success) {
      ElMessage.success('重置密码成功')
    } else {
      throw new Error(response?.message || '重置密码失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '重置密码失败')
    }
  }
}

const addByUsernameValue = ref('')
const addByUsernameLoading = ref(false)

const addStudentByUsername = async () => {
  if (!classStudentsTarget.value) return
  const username = addByUsernameValue.value.trim()
  if (!username) {
    ElMessage.warning('请输入用户名')
    return
  }
  addByUsernameLoading.value = true
  try {
    await classJoinAPI.addStudentByUsername(classStudentsTarget.value.id, username)
    ElMessage.success(`学生 "${username}" 添加成功`)
    addByUsernameValue.value = ''
    await loadClassStudents()
  } catch (error) {
    ElMessage.error(error.data?.message || error.message || '添加学生失败')
  } finally {
    addByUsernameLoading.value = false
  }
}

// 班级加入申请相关方法
const loadPendingJoinRequests = async () => {
  joinRequestsLoading.value = true
  try {
    const response = await classJoinAPI.getPendingRequests(joinRequestFilterClassId.value)
    if (response && response.success) {
      pendingJoinRequests.value = response.records || []
    }
  } catch (error) {
    ElMessage.error('获取待审核申请失败')
  } finally {
    joinRequestsLoading.value = false
  }
}

const approveJoinRequest = async (request) => {
  try {
    await classJoinAPI.approveJoinRequest(request.id)
    ElMessage.success('已批准申请')
    loadPendingJoinRequests()
  } catch (error) {
    ElMessage.error(error.data?.message || error.message || '批准申请失败')
  }
}

const rejectJoinRequest = (request) => {
  rejectForm.requestId = request.id
  rejectForm.reason = ''
  rejectRequestDialogVisible.value = true
}

const confirmRejectJoinRequest = async () => {
  rejectRequestLoading.value = true
  try {
    await classJoinAPI.rejectJoinRequest(rejectForm.requestId, rejectForm.reason)
    ElMessage.success('已拒绝申请')
    rejectRequestDialogVisible.value = false
    loadPendingJoinRequests()
  } catch (error) {
    ElMessage.error(error.data?.message || error.message || '拒绝申请失败')
  } finally {
    rejectRequestLoading.value = false
  }
}

const handleClassImportFileChange = (file, fileList) => {
  classImportFile.value = file.raw
  classImportFileList.value = fileList.slice(-1)
}

const handleClassImportFileRemove = () => {
  classImportFile.value = null
  classImportFileList.value = []
}

const submitClassImport = async () => {
  if (!classStudentsTarget.value) return
  if (!classImportFile.value) {
    ElMessage.warning('请先选择要导入的 Excel 文件')
    return
  }
  classImportLoading.value = true
  try {
    const response = await teacherStudentAPI.importStudents(
      classStudentsTarget.value.id,
      classImportFile.value
    )
    if (response?.success) {
      classImportResult.value = response.data || null
      ElMessage.success('班级学生导入完成')
      await loadClassStudents()
    } else {
      throw new Error(response?.message || '导入失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '导入班级学生失败')
  } finally {
    classImportLoading.value = false
  }
}

const downloadClassImportTemplate = () => {
  const rows = [
    ['用户名', '密码', '姓名', '邮箱'],
    ['student001', '123456', '张三', 'student001@example.com'],
    ['student002', '', '李四', 'student002@example.com']
  ]
  const worksheet = XLSX.utils.aoa_to_sheet(rows)
  const workbook = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(workbook, worksheet, '班级学生导入模板')
  XLSX.writeFile(workbook, '班级学生导入模板.xlsx')
}

const openCourseContent = async (course) => {
  courseContentTarget.value = course
  courseContentDialogVisible.value = true
  courseContentTab.value = 'notices'
  await loadCourseContent()
}

const loadCourseContent = async () => {
  if (!courseContentTarget.value) return
  courseContentLoading.value = true
  try {
    const [noticeRes, outlineRes, kpRes] = await Promise.all([
      courseExtendedAPI.getNotices(courseContentTarget.value.id),
      courseExtendedAPI.getOutlines(courseContentTarget.value.id),
      courseExtendedAPI.getKnowledgePoints(courseContentTarget.value.id)
    ])
    courseNotices.value = noticeRes?.data || []
    courseOutlines.value = outlineRes?.data || []
    knowledgePoints.value = kpRes?.data || []
  } catch (error) {
    ElMessage.error(error.message || '加载课程内容失败')
  } finally {
    courseContentLoading.value = false
  }
}

const openCreateNotice = () => {
  resetNoticeForm()
  noticeEditingId.value = null
  noticeDialogVisible.value = true
}

const openEditNotice = (notice) => {
  noticeEditingId.value = notice.id
  noticeForm.title = notice.title || ''
  noticeForm.content = notice.content || ''
  noticeForm.noticeType = notice.noticeType || 'GENERAL'
  noticeForm.priority = notice.priority || 'NORMAL'
  noticeForm.publishAt = notice.publishAt || ''
  noticeDialogVisible.value = true
}

const saveNotice = async () => {
  if (!courseContentTarget.value || !noticeForm.title.trim()) {
    ElMessage.warning('请填写通知标题')
    return
  }
  courseContentSaving.value = true
  try {
    const data = {
      title: noticeForm.title.trim(),
      content: noticeForm.content?.trim() || '',
      noticeType: noticeForm.noticeType,
      priority: noticeForm.priority,
      publishAt: noticeForm.publishAt || null
    }
    if (noticeEditingId.value) {
      await courseExtendedAPI.updateNotice(noticeEditingId.value, data)
      ElMessage.success('更新通知成功')
    } else {
      await courseExtendedAPI.createNotice(courseContentTarget.value.id, data)
      ElMessage.success('创建通知成功')
    }
    noticeDialogVisible.value = false
    await loadCourseContent()
  } catch (error) {
    ElMessage.error(error.message || '保存通知失败')
  } finally {
    courseContentSaving.value = false
  }
}

const publishNotice = async (notice) => {
  try {
    await courseExtendedAPI.publishNotice(notice.id)
    ElMessage.success('通知已发布')
    await loadCourseContent()
  } catch (error) {
    ElMessage.error(error.message || '发布通知失败')
  }
}

const deleteNotice = async (notice) => {
  try {
    await ElMessageBox.confirm(`确定删除通知“${notice.title}”吗？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await courseExtendedAPI.deleteNotice(notice.id)
    ElMessage.success('删除通知成功')
    await loadCourseContent()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除通知失败')
    }
  }
}

const openCreateOutline = () => {
  resetOutlineForm()
  outlineEditingId.value = null
  outlineDialogVisible.value = true
}

const openEditOutline = (outline) => {
  outlineEditingId.value = outline.id
  outlineForm.title = outline.title || ''
  outlineForm.version = outline.version || ''
  outlineForm.content = outline.content || ''
  outlineDialogVisible.value = true
}

const saveOutline = async () => {
  if (!courseContentTarget.value || !outlineForm.title.trim()) {
    ElMessage.warning('请填写大纲标题')
    return
  }
  courseContentSaving.value = true
  try {
    const data = {
      title: outlineForm.title.trim(),
      version: outlineForm.version?.trim() || '',
      content: outlineForm.content?.trim() || ''
    }
    if (outlineEditingId.value) {
      await courseExtendedAPI.updateOutline(outlineEditingId.value, data)
      ElMessage.success('更新大纲成功')
    } else {
      await courseExtendedAPI.createOutline(courseContentTarget.value.id, data)
      ElMessage.success('创建大纲成功')
    }
    outlineDialogVisible.value = false
    await loadCourseContent()
  } catch (error) {
    ElMessage.error(error.message || '保存大纲失败')
  } finally {
    courseContentSaving.value = false
  }
}

const deleteOutline = async (outline) => {
  try {
    await ElMessageBox.confirm(`确定删除大纲“${outline.title}”吗？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await courseExtendedAPI.deleteOutline(outline.id)
    ElMessage.success('删除大纲成功')
    await loadCourseContent()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除大纲失败')
    }
  }
}

const openCreateKnowledgePoint = () => {
  resetKnowledgePointForm()
  knowledgePointEditingId.value = null
  knowledgePointDialogVisible.value = true
}

const openEditKnowledgePoint = (point) => {
  knowledgePointEditingId.value = point.id
  knowledgePointForm.name = point.name || ''
  knowledgePointForm.description = point.description || ''
  knowledgePointForm.orderIndex = point.orderIndex ?? 0
  knowledgePointDialogVisible.value = true
}

const saveKnowledgePoint = async () => {
  if (!courseContentTarget.value || !knowledgePointForm.name.trim()) {
    ElMessage.warning('请填写知识点名称')
    return
  }
  courseContentSaving.value = true
  try {
    const data = {
      parentId: null,
      name: knowledgePointForm.name.trim(),
      description: knowledgePointForm.description?.trim() || '',
      orderIndex: knowledgePointForm.orderIndex ?? 0
    }
    if (knowledgePointEditingId.value) {
      await courseExtendedAPI.updateKnowledgePoint(knowledgePointEditingId.value, data)
      ElMessage.success('更新知识点成功')
    } else {
      await courseExtendedAPI.createKnowledgePoint(courseContentTarget.value.id, data)
      ElMessage.success('创建知识点成功')
    }
    knowledgePointDialogVisible.value = false
    await loadCourseContent()
  } catch (error) {
    ElMessage.error(error.message || '保存知识点失败')
  } finally {
    courseContentSaving.value = false
  }
}

const deleteKnowledgePoint = async (point) => {
  try {
    await ElMessageBox.confirm(`确定删除知识点“${point.name}”吗？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await courseExtendedAPI.deleteKnowledgePoint(point.id)
    ElMessage.success('删除知识点成功')
    await loadCourseContent()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除知识点失败')
    }
  }
}

const getCourseName = (courseId) => {
  return courses.value.find(course => course.id === courseId)?.name || `课程 #${courseId}`
}

// 题目相关方法
const loadQuestions = async () => {
  questionsLoading.value = true
  try {
    const response = await questionAPI.list()
    if (response && response.success && response.data) {
      questions.value = response.data
      questions.value.forEach(q => { q._favorited = false })
      try {
        const favRes = await questionAPI.listFavorites()
        if (favRes?.success && favRes.data) {
          const favIds = new Set(favRes.data.map(f => f.id))
          questions.value.forEach(q => { q._favorited = favIds.has(q.id) })
        }
      } catch { }
    } else {
      throw new Error(response?.message || 'API返回格式不正确')
    }
  } catch (error) {
    ElMessage.error('获取题目列表失败')
  } finally {
    questionsLoading.value = false
  }
}

const openCreateQuestion = () => {
  resetQuestionForm()
  questionEditingId.value = null
  questionDialogVisible.value = true
}

const openEditQuestion = async (id) => {
  try {
    const response = await questionAPI.get(id)
    if (response && response.success && response.data) {
      const question = response.data
      questionEditingId.value = id
      questionForm.type = question.type
      questionForm.title = question.title
      questionForm.description = question.description
      questionForm.inputDesc = question.inputDesc || ''
      questionForm.outputDesc = question.outputDesc || ''
      questionForm.sampleInput = question.sampleInput || ''
      questionForm.sampleOutput = question.sampleOutput || ''
      questionForm.difficulty = question.difficulty
      questionForm.knowledgePoints = question.knowledgePoints || ''
      questionForm.timeLimitMs = question.timeLimitMs
      questionForm.memoryLimitMb = question.memoryLimitMb
      questionForm.explanationText = question.explanationText || ''
      questionForm.explanationImageUrl = question.explanationImageUrl || ''
      questionForm.explanationPdfUrl = question.explanationPdfUrl || ''
      if (question.type === 'TRUE_FALSE') {
        questionForm.trueFalseAnswer = question.choiceCorrectOption || 'TRUE'
      }
      if (question.type === 'FILL_BLANK') {
        questionForm.fillBlankAnswer = question.choiceCorrectOption || ''
      }
      if (question.type === 'SINGLE_CHOICE' || question.type === 'MULTIPLE_CHOICE') {
        const rawOpts = question.choiceOptions || []
        const mappedOpts = rawOpts.map(opt => typeof opt === 'string' ? { text: opt } : (opt.text !== undefined ? opt : { text: String(opt) }))
        while (mappedOpts.length < 4) mappedOpts.push({ text: '' })
        questionForm.choiceOptions = mappedOpts
        if (question.type === 'MULTIPLE_CHOICE' && question.choiceCorrectOption) {
          questionForm.choiceCorrectOptions = question.choiceCorrectOption.split(',')
        } else {
          questionForm.choiceCorrectOption = question.choiceCorrectOption || 'A'
          questionForm.choiceCorrectOptions = []
        }
        questionForm.testCases = []
      } else {
        questionForm.choiceOptions = [{ text: '' }, { text: '' }, { text: '' }, { text: '' }]
        questionForm.choiceCorrectOption = 'A'
        questionForm.choiceCorrectOptions = []
        // 加载编程题的测试用例
        try {
          const tcResponse = await questionAPI.listTestCases(id)
          if (tcResponse && tcResponse.success && tcResponse.data) {
            questionForm.testCases = tcResponse.data.map(tc => ({
              id: tc.id,
              inputData: tc.inputData,
              expectedOutput: tc.expectedOutput,
              hidden: tc.hidden || false,
              orderIndex: tc.orderIndex || 0
            }))
          }
        } catch (e) {
          questionForm.testCases = []
        }
      }
      questionDialogVisible.value = true
    } else {
      throw new Error(response?.message || 'API返回格式不正确')
    }
  } catch (error) {
    ElMessage.error('获取题目详情失败')
  }
}

const saveQuestion = async () => {
  questionSaving.value = true
  try {
    const data = {
      type: questionForm.type,
      title: questionForm.title,
      description: questionForm.description,
      inputDesc: questionForm.inputDesc,
      outputDesc: questionForm.outputDesc,
      sampleInput: questionForm.sampleInput,
      sampleOutput: questionForm.sampleOutput,
      difficulty: questionForm.difficulty,
      knowledgePoints: questionForm.knowledgePoints,
      timeLimitMs: questionForm.timeLimitMs,
      memoryLimitMb: questionForm.memoryLimitMb
    }
    if (questionForm.type === 'SINGLE_CHOICE') {
      data.choiceOptions = questionForm.choiceOptions.map(opt => opt.text)
      data.choiceCorrectOption = questionForm.choiceCorrectOption
    }
    if (questionForm.type === 'MULTIPLE_CHOICE') {
      data.choiceOptions = questionForm.choiceOptions.map(opt => opt.text)
      data.choiceCorrectOption = [...questionForm.choiceCorrectOptions].sort().join(',')
    }
    if (questionForm.type === 'TRUE_FALSE') {
      data.choiceOptions = ['正确', '错误']
      data.choiceCorrectOption = questionForm.trueFalseAnswer
    }
    if (questionForm.type === 'FILL_BLANK') {
      data.choiceCorrectOption = questionForm.fillBlankAnswer
    }

    if (questionEditingId.value) {
      await questionAPI.update(questionEditingId.value, data)
      if (questionForm.type === 'PROGRAMMING' && questionForm.testCases.length > 0) {
        await questionAPI.updateTestCases(questionEditingId.value, questionForm.testCases)
      }
      if (questionForm.explanationText || questionForm.explanationImageUrl || questionForm.explanationPdfUrl) {
        await questionAPI.updateExplanation(questionEditingId.value, {
          explanationText: questionForm.explanationText,
          explanationImageUrl: questionForm.explanationImageUrl,
          explanationPdfUrl: questionForm.explanationPdfUrl
        })
      }
      ElMessage.success('更新题目成功')
    } else {
      const created = await questionAPI.create(data)
      if (questionForm.type === 'PROGRAMMING' && questionForm.testCases.length > 0 && created.data?.id) {
        await questionAPI.updateTestCases(created.data.id, questionForm.testCases)
      }
      if ((questionForm.explanationText || questionForm.explanationImageUrl || questionForm.explanationPdfUrl) && created.data?.id) {
        await questionAPI.updateExplanation(created.data.id, {
          explanationText: questionForm.explanationText,
          explanationImageUrl: questionForm.explanationImageUrl,
          explanationPdfUrl: questionForm.explanationPdfUrl
        })
      }
      ElMessage.success('创建题目成功')
    }
    questionDialogVisible.value = false
    loadQuestions()
  } catch (error) {
    ElMessage.error('保存题目失败: ' + (error.message || error))
  } finally {
    questionSaving.value = false
  }
}

const deleteQuestion = async (id) => {
  try {
    await ElMessageBox.confirm('确定删除该题目吗', '删除确认', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await questionAPI.delete(id)
    ElMessage.success('删除题目成功')
    loadQuestions()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除题目失败')
    }
  }
}

const openImportQuestions = () => {
  importText.value = ''
  importDialogVisible.value = true
}

const doImportQuestions = async () => {
  questionSaving.value = true
  try {
    const data = JSON.parse(importText.value)
    for (const item of data) {
      await questionAPI.create(item)
    }
    ElMessage.success('导入题目成功')
    importDialogVisible.value = false
    loadQuestions()
  } catch (error) {
    ElMessage.error('导入题目失败，请检查JSON格式')
  } finally {
    questionSaving.value = false
  }
}

const handleQuestionSelectionChange = (selection) => {
  selectedQuestionIds.value = selection.map(row => row.id)
}

const openBatchEditDialog = () => {
  if (selectedQuestionIds.value.length === 0) {
    ElMessage.warning('请先选择要编辑的题目')
    return
  }
  batchEditForm.difficulty = ''
  batchEditForm.type = ''
  batchEditForm.knowledgePoints = ''
  batchEditForm.timeLimitMs = null
  batchEditForm.memoryLimitMb = null
  batchEditForm.published = null
  batchEditDialogVisible.value = true
}

const saveBatchEdit = async () => {
  if (selectedQuestionIds.value.length === 0) {
    ElMessage.warning('请先选择要编辑的题目')
    return
  }

  const hasAnyField = batchEditForm.difficulty || batchEditForm.type ||
    batchEditForm.knowledgePoints || batchEditForm.timeLimitMs !== null ||
    batchEditForm.memoryLimitMb !== null || batchEditForm.published !== null

  if (!hasAnyField) {
    ElMessage.warning('请至少设置一个要修改的字段')
    return
  }

  batchEditSaving.value = true
  try {
    const payload = {
      ids: selectedQuestionIds.value
    }
    if (batchEditForm.difficulty) payload.difficulty = batchEditForm.difficulty
    if (batchEditForm.type) payload.type = batchEditForm.type
    if (batchEditForm.knowledgePoints) payload.knowledgePoints = batchEditForm.knowledgePoints
    if (batchEditForm.timeLimitMs !== null) payload.timeLimitMs = batchEditForm.timeLimitMs
    if (batchEditForm.memoryLimitMb !== null) payload.memoryLimitMb = batchEditForm.memoryLimitMb
    if (batchEditForm.published !== null) payload.published = batchEditForm.published

    const response = await questionAPI.batchUpdate(payload)
    if (response && response.success) {
      const result = response.data
      if (result && result.errors && result.errors.length > 0) {
        ElMessage.warning(`批量编辑完成：成功 ${result.successCount}/${result.total}，有 ${result.errors.length} 个错误`)
      } else {
        ElMessage.success(`批量编辑成功：${result.successCount}/${result.total}`)
      }
      batchEditDialogVisible.value = false
      selectedQuestionIds.value = []
      loadQuestions()
    } else {
      throw new Error(response?.message || '批量编辑失败')
    }
  } catch (error) {
    ElMessage.error('批量编辑失败: ' + (error.message || error))
  } finally {
    batchEditSaving.value = false
  }
}

const batchDeleteQuestions = async () => {
  if (selectedQuestionIds.value.length === 0) {
    ElMessage.warning('请先选择要删除的题目')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确定删除选中的 ${selectedQuestionIds.value.length} 道题目吗？此操作不可恢复！`,
      '批量删除确认',
      { confirmButtonText: '确定删除', cancelButtonText: '取消', type: 'warning', confirmButtonClass: 'el-button--danger' }
    )
    const response = await questionAPI.batchDelete(selectedQuestionIds.value)
    if (response && response.success) {
      ElMessage.success('批量删除成功')
      selectedQuestionIds.value = []
      loadQuestions()
    } else {
      throw new Error(response?.message || '批量删除失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('批量删除失败: ' + (error.message || error))
    }
  }
}

const openTestCases = async (question) => {
  testCaseQuestion.value = question
  testCaseDrawerVisible.value = true
  try {
    const response = await questionAPI.listTestCases(question.id)
    if (response && response.success && response.data) {
      testCases.value = response.data
    } else {
      testCases.value = []
      throw new Error(response?.message || 'API返回格式不正确')
    }
  } catch (error) {
    testCases.value = []
    ElMessage.error('获取测试用例失败')
  }
}

const addTestCase = (hidden) => {
  testCases.value.push({
    inputData: '',
    expectedOutput: '',
    hidden: hidden,
    orderIndex: testCases.value.length
  })
}

const removeTestCase = (index) => {
  testCases.value.splice(index, 1)
  // 重新排序
  testCases.value.forEach((tc, idx) => {
    tc.orderIndex = idx
  })
}

const saveTestCases = async () => {
  if (!testCaseQuestion.value) return
  testCasesSaving.value = true
  try {
    await questionAPI.updateTestCases(testCaseQuestion.value.id, testCases.value)
    ElMessage.success('保存测试用例成功')
    testCaseDrawerVisible.value = false
  } catch (error) {
    ElMessage.error('保存测试用例失败')
  } finally {
    testCasesSaving.value = false
  }
}

// 考试相关方法
const loadTeacherExams = async () => {
  teacherExamsLoading.value = true
  try {
    const response = await examAPI.list()
    if (response && response.success && response.data) {
      teacherExams.value = response.data
    } else {
      throw new Error(response?.message || 'API返回格式不正确')
    }
  } catch (error) {
    ElMessage.error('获取考试列表失败')
  } finally {
    teacherExamsLoading.value = false
  }
}

const openCreateExam = () => {
  resetExamForm()
  examEditingId.value = null
  examDialogVisible.value = true
}

const openEditExam = async (exam) => {
  examEditingId.value = exam.id
  examForm.name = exam.name
  examForm.mode = exam.mode
  examForm.timeRange = [exam.startAt, exam.endAt]
  examForm.durationMinutes = exam.durationMinutes
  examForm.totalScore = exam.totalScore
  examForm.allowResubmit = exam.allowResubmit === true || exam.allowResubmit === 1
  examForm.allowResume = exam.allowResume === true || exam.allowResume === 1
  examForm.maxSubmitCount = exam.maxSubmitCount || 1
  examForm.randomCount = exam.randomCount || 10
  examForm.randomDifficulties = exam.randomDifficulties || ''
  examForm.randomKnowledgePoints = exam.randomKnowledgePoints || ''
  examForm.enableFullscreen = exam.enableFullscreen === true || exam.enableFullscreen === 1
  examForm.maxSwitchCount = exam.maxSwitchCount || 3
  examForm.autoSubmitOnViolation = exam.autoSubmitOnViolation === true || exam.autoSubmitOnViolation === 1
  // 加载考试关联的班级
  examForm.classIds = []
  try {
    const classRes = await examAPI.getExamClasses(exam.id)
    if (classRes?.success && classRes.data) {
      examForm.classIds = classRes.data.map(c => c.id || c.classId || c)
    }
  } catch (e) {
    // 静默处理考试班级加载失败
  }
  examDialogVisible.value = true
}

const saveExam = async () => {
  if (!examForm.name || examForm.name.trim() === '') {
    ElMessage.warning('请输入考试名称')
    return
  }
  if (!examForm.timeRange || examForm.timeRange.length !== 2 || !examForm.timeRange[0] || !examForm.timeRange[1]) {
    ElMessage.warning('请选择考试时间范围')
    return
  }
  if (!examForm.durationMinutes || examForm.durationMinutes <= 0) {
    ElMessage.warning('请输入有效的考试时长')
    return
  }
  if (examForm.mode === 'RANDOM' && (!examForm.randomCount || examForm.randomCount <= 0)) {
    ElMessage.warning('随机组卷模式需要设置抽题数量')
    return
  }

  examSaving.value = true
  try {
    const data = {
      name: examForm.name,
      mode: examForm.mode,
      startAt: examForm.timeRange[0],
      endAt: examForm.timeRange[1],
      durationMinutes: examForm.durationMinutes,
      totalScore: examForm.totalScore,
      allowResubmit: examForm.allowResubmit,
      allowResume: examForm.allowResume,
      maxSubmitCount: examForm.maxSubmitCount,
      randomCount: examForm.randomCount,
      randomDifficulties: examForm.randomDifficulties,
      randomKnowledgePoints: examForm.randomKnowledgePoints,
      enableFullscreen: examForm.enableFullscreen,
      maxSwitchCount: examForm.maxSwitchCount,
      autoSubmitOnViolation: examForm.autoSubmitOnViolation
    }
    let savedExamId
    if (examEditingId.value) {
      await examAPI.update(examEditingId.value, data)
      savedExamId = examEditingId.value
      ElMessage.success('更新考试成功')
    } else {
      const res = await examAPI.create(data)
      savedExamId = res?.data?.id || res?.data
      ElMessage.success('创建考试成功')
    }
    // 设置考试班级范围（包括清空班级的情况）
    if (savedExamId) {
      try {
        await examAPI.setExamClasses(savedExamId, examForm.classIds || [])
      } catch (e) {
        // 静默处理考试班级设置失败
      }
    }
    examDialogVisible.value = false
    loadTeacherExams()
  } catch (error) {
    ElMessage.error('保存考试失败')
  } finally {
    examSaving.value = false
  }
}

const openExamQuestions = (exam) => {
  examQuestionsTarget.value = exam
  examQuestionsDialogVisible.value = true
}

const onExamQuestionsSelectionChange = () => {}

const saveExamQuestions = async () => {}

const openExamStudents = (exam) => {
  examStudentsTarget.value = exam
  examStudentsDialogVisible.value = true
}

const saveExamStudents = async () => {}

const publishExam = async (exam) => {
  try {
    await examAPI.publish(exam.id)
    ElMessage.success('发布考试成功')
    loadTeacherExams()
  } catch (error) {
    ElMessage.error('发布考试失败')
  }
}

const unpublishExam = async (exam) => {
  try {
    await examAPI.unpublish(exam.id)
    ElMessage.success('取消发布成功')
    loadTeacherExams()
  } catch (error) {
    ElMessage.error('取消发布失败')
  }
}

const goToExamMonitoring = (exam) => {
  router.push(`/exam/${exam.id}/monitoring`)
}

const copyExam = async (exam) => {
  try {
    await examAPI.copy(exam.id)
    ElMessage.success('复制考试成功')
    loadTeacherExams()
  } catch (error) {
    ElMessage.error('复制考试失败')
  }
}

const deleteExam = async (exam) => {
  try {
    await ElMessageBox.confirm(
      `确定要删除考试"${exam.name}"吗？此操作不可恢复。`,
      '删除确认',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' }
    )
    await examAPI.delete(exam.id)
    ElMessage.success('删除成功')
    loadTeacherExams()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败')
    }
  }
}

const toggleExamPause = async (exam) => {
  try {
    const isPaused = exam.status === 'PAUSED'
    const action = isPaused ? '恢复' : '暂停'
    await ElMessageBox.confirm(
      `确定要${action}考试"${exam.name}"吗？${isPaused ? '恢复后学生可继续答题。' : '暂停后所有学生将无法继续答题。'}`,
      `${action}考试`,
      { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' }
    )
    if (isPaused) {
      await examAPI.resume(exam.id)
      ElMessage.success('考试已恢复')
    } else {
      await examAPI.pause(exam.id)
      ElMessage.success('考试已暂停')
    }
    loadTeacherExams()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('操作失败：' + (error.response?.data?.message || error.message))
    }
  }
}

const reopenExam = async (exam) => {
  try {
    await ElMessageBox.prompt('请输入重开原因（可选）', '重开考试', {
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      inputPattern: /.*/,
      inputErrorMessage: '无效输入'
    }).then(async ({ value }) => {
      await examAPI.reopen(exam.id, { reason: value || '教师重开考试' })
      ElMessage.success('考试已重开')
      loadTeacherExams()
    })
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('重开失败：' + (error.response?.data?.message || error.message))
    }
  }
}

const forceEndExam = async (exam) => {
  try {
    await ElMessageBox.confirm(
      `确定要强制结束考试「${exam.name}」吗？此操作将强制所有学生交卷，不可撤销！`,
      '强制结束考试',
      {
        confirmButtonText: '确认强制结束',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
    await examAPI.forceEnd(exam.id)
    ElMessage.success('考试已强制结束')
    loadTeacherExams()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('强制结束失败：' + (error.response?.data?.message || error.message))
    }
  }
}

// 成绩相关方法
const loadTeacherResults = async () => {
  if (!selectedExamForTeacher.value) return
  teacherResultsLoading.value = true
  try {
    const response = await teacherResultAPI.listResults(selectedExamForTeacher.value)
    if (response && response.success) {
      teacherResults.value = response.data || []
    } else {
      throw new Error('API返回格式不正确')
    }
  } catch (error) {
    ElMessage.error('获取成绩列表失败')
  } finally {
    teacherResultsLoading.value = false
  }
}

const saveManualScore = async (row) => {
  try {
    await teacherResultAPI.saveManualScore(selectedExamForTeacher.value, row.studentId, {
      manualScore: row.manualScore
    })
    ElMessage.success('保存人工评分成功')
    loadTeacherResults()
  } catch (error) {
    ElMessage.error('保存人工评分失败')
  }
}

const exportTeacherResults = async () => {
  if (!selectedExamForTeacher.value) return
  try {
    const response = await exportAPI.exportExamResults(selectedExamForTeacher.value)
    const blob = new Blob([response], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    const exam = teacherExams.value.find(e => e.id === selectedExamForTeacher.value)
    link.download = `考试成绩_${exam?.name || selectedExamForTeacher.value}.xlsx`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
    ElMessage.success('导出Excel成功')
  } catch (error) {
    ElMessage.error('导出Excel失败')
  }
}

const openTeacherSubmissions = () => {
  teacherSubmissionsDrawerVisible.value = true
  loadTeacherSubmissions()
}

const loadTeacherSubmissions = async () => {
  if (!selectedExamForTeacher.value) return
  teacherSubmissionsLoading.value = true
  try {
    const response = await teacherResultAPI.listSubmissions(
      selectedExamForTeacher.value,
      teacherSubmissionStudentId.value
    )
    if (response && response.success) {
      teacherSubmissions.value = response.submissions || []
    } else {
      throw new Error('API返回格式不正确')
    }
  } catch (error) {
    ElMessage.error('获取提交记录失败')
  } finally {
    teacherSubmissionsLoading.value = false
  }
}

const openSubmissionDetail = async (submission) => {
  try {
    const response = await teacherResultAPI.listSubmissions(submission.examId, submission.studentId)
    if (response && response.success) {
      submissionDetail.value = response.data || null
      submissionDetailDialogVisible.value = true
    } else {
      throw new Error('API返回格式不正确')
    }
  } catch (error) {
    ElMessage.error('获取提交详情失败')
  }
}

// 辅助方法
const getDifficultyType = (difficulty) => {
  const map = { 'EASY': 'success', 'MEDIUM': 'warning', 'HARD': 'danger' }
  return map[difficulty] || 'info'
}

const getDifficultyLabel = (difficulty) => {
  const map = { 'EASY': '简单', 'MEDIUM': '中等', 'HARD': '困难' }
  return map[difficulty] || difficulty
}

// 当前登录用户
const currentUserId = computed(() => {
  return userStore?.user?.id ?? null
})

// 判断题目是否归当前用户所有（决定是否可编辑/删除/上下架）
const isQuestionOwnedByMe = (question) => {
  if (!question) return false
  if (userStore?.userRole === 'SUPER_ADMIN') return true
  const uid = currentUserId.value
  if (uid == null) return false
  return Number(question.createdBy) === Number(uid)
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  const date = new Date(dateStr)
  return date.toLocaleDateString('zh-CN', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

const formatDateTime = (dateStr) => {
  if (!dateStr) return '-'
  const date = new Date(dateStr)
  return date.toLocaleString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit' })
}

const getScoreTagType = (score) => {
  if (score === null || score === undefined) return 'info'
  if (score >= 90) return 'success'
  if (score >= 60) return 'warning'
  return 'danger'
}

const resetQuestionForm = () => {
  questionForm.type = 'PROGRAMMING'
  questionForm.title = ''
  questionForm.description = ''
  questionForm.inputDesc = ''
  questionForm.outputDesc = ''
  questionForm.sampleInput = ''
  questionForm.sampleOutput = ''
  questionForm.difficulty = 'EASY'
  questionForm.knowledgePoints = ''
  questionForm.timeLimitMs = 1000
  questionForm.memoryLimitMb = 64
  questionForm.choiceOptions = [{ text: '' }, { text: '' }, { text: '' }, { text: '' }]
  questionForm.choiceCorrectOption = 'A'
  questionForm.choiceCorrectOptions = []
  questionForm.trueFalseAnswer = 'TRUE'
  questionForm.fillBlankAnswer = ''
  questionForm.explanationText = ''
  questionForm.explanationImageUrl = ''
  questionForm.explanationPdfUrl = ''
  questionForm.testCases = []
}

const addNewTestCase = () => {
  questionForm.testCases.push({
    inputData: '',
    expectedOutput: '',
    hidden: false,
    orderIndex: questionForm.testCases.length
  })
}

const removeQuestionFormTestCase = (index) => {
  questionForm.testCases.splice(index, 1)
}

const resetExamForm = () => {
  examForm.name = ''
  examForm.mode = 'FIXED'
  examForm.timeRange = []
  examForm.durationMinutes = 60
  examForm.totalScore = 100
  examForm.allowResubmit = false
  examForm.allowResume = true
  examForm.maxSubmitCount = 1
  examForm.classIds = []
  examForm.randomCount = 10
  examForm.randomDifficulties = ''
  examForm.randomKnowledgePoints = ''
  examForm.enableFullscreen = true
  examForm.maxSwitchCount = 3
  examForm.autoSubmitOnViolation = false
}

const resetCourseForm = () => {
  courseForm.name = ''
  courseForm.code = ''
  courseForm.description = ''
  courseForm.credit = 0
}

const resetClassForm = () => {
  classForm.name = ''
  classForm.code = ''
  classForm.courseId = null
}

const resetNoticeForm = () => {
  noticeForm.title = ''
  noticeForm.content = ''
  noticeForm.noticeType = 'GENERAL'
  noticeForm.priority = 'NORMAL'
  noticeForm.publishAt = ''
}

const resetOutlineForm = () => {
  outlineForm.title = ''
  outlineForm.version = ''
  outlineForm.content = ''
}

const resetKnowledgePointForm = () => {
  knowledgePointForm.name = ''
  knowledgePointForm.description = ''
  knowledgePointForm.orderIndex = 0
}

// 作业相关方法
const loadTeacherHomeworks = async () => {
  teacherHomeworksLoading.value = true
  try {
    const response = await homeworkAPI.list()
    if (response && response.success) {
      teacherHomeworks.value = response.data || []
      // 加载每个作业的关联班级
      for (const hw of teacherHomeworks.value) {
        try {
          const classRes = await homeworkAPI.getClasses(hw.id)
          if (classRes?.success) {
            homeworkClassMap[hw.id] = (classRes.data || []).map(c => c.id || c.classId || c)
          }
        } catch (e) {
          homeworkClassMap[hw.id] = []
        }
      }
    } else {
      throw new Error(response?.message || '获取作业列表失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '获取作业列表失败')
  } finally {
    teacherHomeworksLoading.value = false
  }
}

const openCreateHomework = () => {
  if (!courses.value.length) {
    ElMessage.warning('请先创建课程')
    return
  }
  resetHomeworkForm()
  homeworkEditingId.value = null
  homeworkForm.courseId = courses.value[0]?.id || null
  homeworkDialogVisible.value = true
}

const openEditHomework = async (homework) => {
  homeworkEditingId.value = homework.id
  homeworkForm.name = homework.name || ''
  homeworkForm.courseId = homework.courseId || null
  homeworkForm.description = homework.description || ''
  homeworkForm.startAt = homework.startAt || ''
  homeworkForm.endAt = homework.endAt || ''
  homeworkForm.totalScore = homework.totalScore ?? 100
  homeworkForm.maxSubmitCount = homework.maxSubmitCount ?? -1
  homeworkForm.gradingMode = homework.gradingMode || 'AUTO'
  homeworkForm.allowLateSubmit = homework.allowLateSubmit === true || homework.allowLateSubmit === 1
  homeworkForm.lateSubmitPenalty = homework.lateSubmitPenalty ?? 0
  homeworkForm.classIds = []
  homeworkDialogVisible.value = true
  try {
    const res = await homeworkAPI.getClasses(homework.id)
    if (res?.success) {
      homeworkForm.classIds = (res.data || []).map(c => c.id || c.classId || c)
      homeworkClassMap[homework.id] = homeworkForm.classIds
    }
  } catch (e) {
    // 加载关联班级失败不影响编辑
  }
}

const saveHomework = async () => {
  if (!homeworkForm.name.trim()) {
    ElMessage.warning('请输入作业名称')
    return
  }
  if (!homeworkForm.courseId) {
    ElMessage.warning('请选择所属课程')
    return
  }
  if (!homeworkForm.startAt || !homeworkForm.endAt) {
    ElMessage.warning('请选择作业时间范围')
    return
  }
  homeworkSaving.value = true
  try {
    const data = {
      name: homeworkForm.name.trim(),
      courseId: homeworkForm.courseId,
      description: homeworkForm.description?.trim() || '',
      startAt: homeworkForm.startAt,
      endAt: homeworkForm.endAt,
      totalScore: homeworkForm.totalScore ?? 100,
      maxSubmitCount: homeworkForm.maxSubmitCount ?? -1,
      gradingMode: homeworkForm.gradingMode || 'AUTO',
      allowLateSubmit: homeworkForm.allowLateSubmit,
      lateSubmitPenalty: homeworkForm.lateSubmitPenalty ?? 0
    }
    if (homeworkEditingId.value) {
      await homeworkAPI.update(homeworkEditingId.value, data)
      if (homeworkForm.classIds.length > 0) {
        await homeworkAPI.setClasses(homeworkEditingId.value, homeworkForm.classIds)
        homeworkClassMap[homeworkEditingId.value] = [...homeworkForm.classIds]
      }
      ElMessage.success('更新作业成功')
    } else {
      const res = await homeworkAPI.create(data)
      const newId = res?.data?.id || res?.data
      if (homeworkForm.classIds.length > 0 && newId) {
        await homeworkAPI.setClasses(newId, homeworkForm.classIds)
        homeworkClassMap[newId] = [...homeworkForm.classIds]
      }
      ElMessage.success('创建作业成功')
    }
    homeworkDialogVisible.value = false
    loadTeacherHomeworks()
  } catch (error) {
    ElMessage.error(error.message || '保存作业失败')
  } finally {
    homeworkSaving.value = false
  }
}

const deleteHomework = async (homework) => {
  try {
    await ElMessageBox.confirm(`确定删除作业"${homework.name}"吗？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await homeworkAPI.delete(homework.id)
    ElMessage.success('删除作业成功')
    loadTeacherHomeworks()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除作业失败')
    }
  }
}

const publishHomework = async (homework) => {
  try {
    await homeworkAPI.publish(homework.id)
    ElMessage.success('发布作业成功')
    loadTeacherHomeworks()
  } catch (error) {
    ElMessage.error(error.message || '发布作业失败')
  }
}

const unpublishHomework = async (homework) => {
  try {
    await homeworkAPI.unpublish(homework.id)
    ElMessage.success('取消发布成功')
    loadTeacherHomeworks()
  } catch (error) {
    ElMessage.error(error.message || '取消发布失败')
  }
}

const openHomeworkQuestions = (homework) => {
  homeworkQuestionsTarget.value = homework
  homeworkQuestionsDialogVisible.value = true
}

const onHomeworkQuestionsDialogOpen = async () => {
  if (!homeworkQuestionsTarget.value) return
  // 重置过滤器
  questionSearchKeyword.value = ''
  questionFilterType.value = ''
  questionFilterDifficulty.value = ''
  selectedHomeworkQuestions.value = []
  await searchQuestionsForHomework()
}

const searchQuestionsForHomework = async () => {
  if (!homeworkQuestionsTarget.value) return
  try {
    const response = await questionAPI.list()
    if (response && response.success) {
      const list = response.data || []
      const hwQuestionsRes = await homeworkAPI.getQuestions(homeworkQuestionsTarget.value.id)
      const hwQuestions = hwQuestionsRes?.data || []
      const selectedIds = new Set(hwQuestions.map(hq => hq.questionId))
      availableQuestions.value = list.map(q => ({
        ...q,
        selected: selectedIds.has(q.id),
        selectedScore: hwQuestions.find(hq => hq.questionId === q.id)?.score ?? 10
      }))
      // 预勾选已经设置在作业中的题目（DOM 渲染后调用）
      await nextTick()
      const table = homeworkQuestionsTableRef.value
      if (table && typeof table.clearSelection === 'function') {
        table.clearSelection()
        availableQuestions.value.forEach(row => {
          if (selectedIds.has(row.id) && typeof table.toggleRowSelection === 'function') {
            table.toggleRowSelection(row, true)
          }
        })
      }
    }
  } catch (error) {
    ElMessage.error('获取题目列表失败')
  }
}

const handleHomeworkQuestionSelection = (selection) => {
  selectedHomeworkQuestions.value = selection
}

const saveHomeworkQuestions = async () => {
  if (!homeworkQuestionsTarget.value) return
  // 使用 selection-change 维护的实时选中数组，不再读 q.selected（初始值已过期）
  const selected = selectedHomeworkQuestions.value
  if (!selected || selected.length === 0) {
    ElMessage.warning('请至少选择一道题目')
    return
  }
  // 合并未勾选但被评分（被取消选中后还留着分值）的题，分值归 0
  const selectedIds = new Set(selected.map(q => q.id))
  availableQuestions.value.forEach(q => {
    if (!selectedIds.has(q.id)) {
      q.selectedScore = 0
    }
  })
  homeworkQuestionsSaving.value = true
  try {
    const questions = selected.map((q, idx) => ({
      questionId: q.id,
      score: Number(q.selectedScore ?? 10),
      orderIndex: idx
    }))
    await homeworkAPI.setQuestions(homeworkQuestionsTarget.value.id, { questions })
    ElMessage.success(`已保存 ${questions.length} 道题目`)
    homeworkQuestionsDialogVisible.value = false
  } catch (error) {
    ElMessage.error(error.message || '保存题目失败')
  } finally {
    homeworkQuestionsSaving.value = false
  }
}

const openHomeworkStudents = (homework) => {
  homeworkStudentsTarget.value = homework
  homeworkStudentIdsText.value = ''
  pendingAddStudents.value = []
  pendingRemoveIds.value = new Set()
  pendingPoolSelection.value = []
  pendingAuthorizedSelection.value = []
  directAddStudentId.value = null
  homeworkStudentsDialogVisible.value = true
}

// 兼容旧调用：直接打开对话框并触发加载
const onHomeworkStudentsDialogOpen = async () => {
  await loadAuthorizedStudents()
  await loadStudentPool()
}

const loadAuthorizedStudents = async () => {
  if (!homeworkStudentsTarget.value) return
  try {
    const res = await homeworkAPI.getStudents(homeworkStudentsTarget.value.id)
    if (res && res.success) {
      authorizedStudents.value = res.data || []
      authorizedStudentIds.value = authorizedStudents.value.map(s => s.studentId)
    } else {
      authorizedStudents.value = []
      authorizedStudentIds.value = []
    }
  } catch (e) {
    ElMessage.error('加载已授权学生失败：' + (e.message || '未知错误'))
    authorizedStudents.value = []
    authorizedStudentIds.value = []
  }
}

const loadStudentPool = async () => {
  studentPoolLoading.value = true
  try {
    const params = {
      page: studentPoolPage.value,
      size: studentPoolPageSize.value
    }
    if (studentPickerClassId.value) {
      const res = await teacherStudentAPI.listByClass(studentPickerClassId.value)
      // listByClass 返回的是数组，简单包装为分页结构
      const list = Array.isArray(res) ? res : (res?.data || [])
      studentPool.value = list
      studentPoolTotal.value = list.length
    } else if (studentPickerKeyword.value.trim()) {
      const res = await teacherStudentAPI.search(studentPickerKeyword.value.trim())
      const list = Array.isArray(res) ? res : (res?.data || [])
      studentPool.value = list
      studentPoolTotal.value = list.length
    } else {
      // 拉取教师名下学生分页
      const res = await teacherStudentAPI.list()
      const list = Array.isArray(res) ? res : (res?.data || [])
      studentPool.value = list
      studentPoolTotal.value = list.length
    }
    // 清理已被选中的项
    await nextTick()
    const table = studentPoolTableRef.value
    if (table && typeof table.clearSelection === 'function') {
      table.clearSelection()
      pendingPoolSelection.value = []
    }
  } catch (e) {
    ElMessage.error('加载学生列表失败：' + (e.message || '未知错误'))
    studentPool.value = []
    studentPoolTotal.value = 0
  } finally {
    studentPoolLoading.value = false
  }
}

const debouncedLoadStudentPool = () => {
  if (studentPoolDebounceTimer) clearTimeout(studentPoolDebounceTimer)
  studentPoolDebounceTimer = setTimeout(() => {
    studentPoolPage.value = 1
    loadStudentPool()
  }, 300)
}

const handleStudentPoolSelection = (selection) => {
  pendingPoolSelection.value = selection
}

const handleAuthorizedSelection = (selection) => {
  pendingAuthorizedSelection.value = selection
}

// 添加（带去重），右侧移除逻辑也共用此方法
const addSelectedStudents = () => {
  if (pendingPoolSelection.value.length === 0) return
  const existingIds = new Set(authorizedStudents.value.map(s => s.studentId))
  const newOnes = pendingPoolSelection.value.filter(s => !existingIds.has(s.id))
  if (newOnes.length === 0) {
    ElMessage.info('所选学生均已授权')
    return
  }
  const additions = newOnes.map(s => ({
    id: 'pending-' + s.id,  // 临时 row-key
    studentId: s.id,
    realName: s.realName,
    username: s.username,
    studentNumber: s.studentNumber,
    _pending: true
  }))
  authorizedStudents.value.push(...additions)
  pendingAddStudents.value.push(...newOnes)
  // 同时取消这些项在可选池中的勾选
  const table = studentPoolTableRef.value
  if (table) {
    newOnes.forEach(s => {
      const row = studentPool.value.find(r => r.id === s.id)
      if (row && typeof table.toggleRowSelection === 'function') {
        table.toggleRowSelection(row, false)
      }
    })
  }
  pendingPoolSelection.value = []
  authorizedStudentIds.value = authorizedStudents.value.map(s => s.studentId)
  ElMessage.success(`已添加 ${additions.length} 名学生（待保存）`)
}

const removeSelectedStudents = () => {
  if (pendingAuthorizedSelection.value.length === 0) return
  const removing = pendingAuthorizedSelection.value
  removing.forEach(s => {
    if (s._pending) {
      // 取消尚未提交到后端的新增
      pendingAddStudents.value = pendingAddStudents.value.filter(a => a.id !== s.studentId)
    } else {
      // 标记为待移除
      pendingRemoveIds.value.add(s.studentId)
    }
  })
  authorizedStudents.value = authorizedStudents.value.filter(s => !removing.includes(s))
  authorizedStudentIds.value = authorizedStudents.value.map(s => s.studentId)
  pendingAuthorizedSelection.value = []
  // 触发响应式更新（Set 没有被 ref 包装时需要）
  pendingRemoveIds.value = new Set(pendingRemoveIds.value)
  ElMessage.success(`已标记移除 ${removing.length} 名学生（待保存）`)
}

const importStudentIdsFromText = async () => {
  const text = homeworkStudentIdsText.value.trim()
  if (!text) {
    ElMessage.warning('请先粘贴学生ID')
    return
  }
  const ids = text.split(/[,\s\n;，；\r]+/)
    .map(s => parseInt(s.trim()))
    .filter(n => Number.isFinite(n) && n > 0)
  if (ids.length === 0) {
    ElMessage.warning('未解析出有效学生ID')
    return
  }
  // 检查是否全部已授权
  const existingIds = new Set(authorizedStudents.value.map(s => s.studentId))
  const dupIds = ids.filter(id => existingIds.has(id))
  if (dupIds.length === ids.length) {
    ElMessage.warning('所有 ID 已在授权列表中')
    return
  }
  // 拉取这些学生信息
  try {
    const list = await teacherStudentAPI.list()
    const allStudents = Array.isArray(list) ? list : (list?.data || [])
    const matched = ids
      .filter(id => !existingIds.has(id))
      .map(id => allStudents.find(s => Number(s.id) === id))
      .filter(Boolean)
    if (matched.length === 0) {
      ElMessage.warning('未找到匹配的学生账号')
      return
    }
    authorizedStudents.value.push(...matched.map(s => ({
      id: 'pending-' + s.id,
      studentId: s.id,
      realName: s.realName,
      username: s.username,
      studentNumber: s.studentNumber,
      _pending: true
    })))
    pendingAddStudents.value.push(...matched)
    authorizedStudentIds.value = authorizedStudents.value.map(s => s.studentId)
    ElMessage.success(`解析并加入 ${matched.length} 名学生`)
    homeworkStudentIdsText.value = ''
  } catch (e) {
    ElMessage.error('解析失败：' + (e.message || '未知错误'))
  }
}

const addStudentById = async () => {
  const id = Number(directAddStudentId.value)
  if (!Number.isFinite(id) || id <= 0) {
    ElMessage.warning('请输入有效学生ID')
    return
  }
  if (authorizedStudentIds.value.includes(id)) {
    ElMessage.warning('该学生已在授权列表中')
    return
  }
  try {
    const list = await teacherStudentAPI.list()
    const allStudents = Array.isArray(list) ? list : (list?.data || [])
    const student = allStudents.find(s => Number(s.id) === id)
    if (!student) {
      ElMessage.warning('未找到该学生账号')
      return
    }
    authorizedStudents.value.push({
      id: 'pending-' + student.id,
      studentId: student.id,
      realName: student.realName,
      username: student.username,
      studentNumber: student.studentNumber,
      _pending: true
    })
    pendingAddStudents.value.push(student)
    authorizedStudentIds.value = authorizedStudents.value.map(s => s.studentId)
    directAddStudentId.value = null
    ElMessage.success(`已添加学生：${student.realName || student.username}`)
  } catch (e) {
    ElMessage.error('添加失败：' + (e.message || '未知错误'))
  }
}

const saveHomeworkStudents = async () => {
  if (!homeworkStudentsTarget.value) return
  // 合并变更
  const finalIds = new Set()
  // 1. 已存在且未被标记移除的
  authorizedStudents.value.forEach(s => {
    if (!s._pending && !pendingRemoveIds.value.has(s.studentId)) {
      finalIds.add(s.studentId)
    }
  })
  // 2. 新增的
  pendingAddStudents.value.forEach(s => finalIds.add(Number(s.id) || s.studentId))
  if (finalIds.size === 0 && pendingRemoveIds.value.size === 0) {
    ElMessage.warning('当前没有需要保存的变更')
    return
  }
  homeworkStudentsSaving.value = true
  try {
    // 1. 增量删除（如果有）
    if (pendingRemoveIds.value.size > 0) {
      for (const sid of pendingRemoveIds.value) {
        await homeworkAPI.removeStudent(homeworkStudentsTarget.value.id, sid)
      }
    }
    // 2. 批量设置（仅当有 pending 新增时调用 setStudents 整体覆盖）
    if (pendingAddStudents.value.length > 0) {
      const newIds = Array.from(finalIds)
      await homeworkAPI.setStudents(homeworkStudentsTarget.value.id, { studentIds: newIds })
    } else if (pendingRemoveIds.value.size > 0) {
      // 仅删除场景：把现有未删的 ID 重新 set 一次，保证一致性
      const remaining = Array.from(finalIds)
      await homeworkAPI.setStudents(homeworkStudentsTarget.value.id, { studentIds: remaining })
    }
    ElMessage.success('学生授权已保存')
    homeworkStudentsDialogVisible.value = false
  } catch (error) {
    ElMessage.error(error.message || '保存学生失败')
  } finally {
    homeworkStudentsSaving.value = false
  }
}

const viewHomeworkResults = (homework) => {
  homeworkResultsTarget.value = homework
  homeworkResultsDialogVisible.value = true
  loadHomeworkResults()
}

const loadHomeworkResults = async () => {
  if (!homeworkResultsTarget.value) return
  homeworkResultsLoading.value = true
  try {
    const response = await homeworkAPI.getResults(homeworkResultsTarget.value.id)
    if (response && response.success) {
      homeworkResults.value = response.data || []
    } else {
      throw new Error(response?.message || '获取成绩失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '获取作业成绩失败')
  } finally {
    homeworkResultsLoading.value = false
  }
}

const exportHomeworkResults = async () => {
  if (!homeworkResultsTarget.value) return
  homeworkExportLoading.value = true
  try {
    const response = await exportAPI.exportHomeworkResults(homeworkResultsTarget.value.id)
    const blob = new Blob([response], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `作业成绩_${homeworkResultsTarget.value.name}.xlsx`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
    ElMessage.success('导出Excel成功')
  } catch (error) {
    ElMessage.error('导出Excel失败')
  } finally {
    homeworkExportLoading.value = false
  }
}

const viewHomeworkStudentSubmissions = async (result) => {
  if (!homeworkResultsTarget.value) return
  try {
    const response = await homeworkAPI.getStudentSubmissions(homeworkResultsTarget.value.id, result.studentId)
    if (response && response.success) {
      homeworkStudentSubmissions.value = response.data || []
      homeworkSubmissionsDialogVisible.value = true
    }
  } catch (error) {
    ElMessage.error('获取提交记录失败')
  }
}

const openHomeworkSubmissionGrade = (submission) => {
  homeworkGradingSubmissionId.value = submission.id
  homeworkGradeForm.submissionId = submission.id
  homeworkGradeForm.score = submission.manualScore ?? 0
  homeworkGradeForm.comment = submission.comment || ''
  homeworkGradeDialogVisible.value = true
}

const saveHomeworkGrade = async () => {
  if (!homeworkGradeForm.submissionId) return
  homeworkGradeSaving.value = true
  try {
    await homeworkAPI.manualGrade(homeworkGradeForm.submissionId, {
      score: homeworkGradeForm.score,
      comment: homeworkGradeForm.comment
    })
    ElMessage.success('保存评分成功')
    homeworkGradeDialogVisible.value = false
    viewHomeworkStudentSubmissions({ studentId: homeworkResults.value.find(r => r.studentId)?.studentId })
  } catch (error) {
    ElMessage.error(error.message || '保存评分失败')
  } finally {
    homeworkGradeSaving.value = false
  }
}

const openBatchGrade = () => {
  batchGradeList.value = homeworkResults.value.map(r => ({
    submissionId: r.submissionId || r.id,
    studentName: r.studentName || r.studentId,
    autoScore: r.autoScore ?? null,
    manualScore: r.manualScore ?? 0,
    comment: r.comment || ''
  }))
  batchGradeDialogVisible.value = true
}

const saveBatchGrade = async () => {
  if (!homeworkResultsTarget.value) return
  batchGradeSaving.value = true
  try {
    const grades = batchGradeList.value.map(item => ({
      submissionId: item.submissionId,
      manualScore: item.manualScore,
      comment: item.comment
    }))
    await homeworkAPI.batchGrade(homeworkResultsTarget.value.id, grades)
    ElMessage.success('批量批改保存成功')
    batchGradeDialogVisible.value = false
    loadHomeworkResults()
  } catch (error) {
    ElMessage.error(error.message || '批量批改保存失败')
  } finally {
    batchGradeSaving.value = false
  }
}

const resetHomeworkForm = () => {
  homeworkForm.name = ''
  homeworkForm.courseId = null
  homeworkForm.description = ''
  homeworkForm.startAt = ''
  homeworkForm.endAt = ''
  homeworkForm.totalScore = 100
  homeworkForm.maxSubmitCount = -1
  homeworkForm.gradingMode = 'AUTO'
  homeworkForm.allowLateSubmit = false
  homeworkForm.lateSubmitPenalty = 0
  homeworkForm.classIds = []
}

const getClassName = (classId) => {
  return classes.value.find(c => c.id === classId)?.name || `班级 #${classId}`
}

const remindHomework = async (homework) => {
  try {
    await homeworkAPI.remind(homework.id)
    ElMessage.success('已发送作业提醒')
  } catch (error) {
    ElMessage.error(error.message || '发送提醒失败')
  }
}

const goToAnalytics = () => {
  router.push('/teacher/analytics')
}

const goToSimilarity = () => {
  router.push('/teacher/similarity')
}

const searchQuestions = async () => {
  if (!questionFilter.keyword && !questionFilter.type && !questionFilter.difficulty && questionFilter.published === '') {
    await loadQuestions()
    return
  }
  questionsLoading.value = true
  try {
    const params = {}
    if (questionFilter.keyword) params.keyword = questionFilter.keyword
    if (questionFilter.type) params.type = questionFilter.type
    if (questionFilter.difficulty) params.difficulty = questionFilter.difficulty
    if (questionFilter.published !== '') params.published = questionFilter.published
    const response = await questionAPI.search(params)
    if (response?.success) {
      questions.value = response.data || []
    } else {
      throw new Error(response?.message || '搜索失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '搜索题目失败')
  } finally {
    questionsLoading.value = false
  }
}

const resetQuestionFilter = () => {
  questionFilter.keyword = ''
  questionFilter.type = ''
  questionFilter.difficulty = ''
  questionFilter.published = ''
  loadQuestions()
}

const toggleQuestionPublish = async (question) => {
  try {
    if (question.published) {
      await questionAPI.unpublish(question.id)
      ElMessage.success('题目已下架')
    } else {
      await questionAPI.publish(question.id)
      ElMessage.success('题目已上架')
    }
    await loadQuestions()
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  }
}

const toggleQuestionFavorite = async (question) => {
  try {
    if (question._favorited) {
      await questionAPI.unfavorite(question.id)
      ElMessage.success('已取消收藏')
    } else {
      await questionAPI.favorite(question.id)
      ElMessage.success('已收藏')
    }
    await loadQuestions()
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  }
}

const openFavoriteQuestions = async () => {
  favoriteDialogVisible.value = true
  favoriteLoading.value = true
  try {
    const response = await questionAPI.listFavorites()
    if (response?.success) {
      favoriteQuestions.value = response.data || []
    } else {
      throw new Error(response?.message || '获取收藏列表失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '获取收藏列表失败')
  } finally {
    favoriteLoading.value = false
  }
}

const removeFavorite = async (question) => {
  try {
    await questionAPI.unfavorite(question.id)
    ElMessage.success('已取消收藏')
    await openFavoriteQuestions()
    await loadQuestions()
  } catch (error) {
    ElMessage.error(error.message || '取消收藏失败')
  }
}

const exportQuestions = async () => {
  try {
    const allIds = questions.value.map(q => q.id)
    const response = await questionAPI.exportExcel(allIds)
    const blob = new Blob([response], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `题库导出_${new Date().toLocaleDateString()}.xlsx`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
    ElMessage.success('导出题库成功')
  } catch (error) {
    ElMessage.error(error.message || '导出题库失败')
  }
}

const openShareQuestion = async (question) => {
  shareTargetQuestion.value = question
  shareForm.targetUserId = ''
  shareForm.permissionType = 'READ'
  shareDialogVisible.value = true
  shareListLoading.value = true
  try {
    const response = await permissionAPI.listResourcePermissions('QUESTION', question.id)
    if (response?.success) {
      shareList.value = response.data || []
    } else {
      shareList.value = []
    }
  } catch (error) {
    shareList.value = []
  } finally {
    shareListLoading.value = false
  }
}

const doShareQuestion = async () => {
  if (!shareTargetQuestion.value || !shareForm.targetUserId) {
    ElMessage.warning('请输入目标用户ID')
    return
  }
  shareSaving.value = true
  try {
    await questionAPI.share(shareTargetQuestion.value.id, {
      targetUserId: parseInt(shareForm.targetUserId),
      permissionType: shareForm.permissionType
    })
    ElMessage.success('共享成功')
    shareForm.targetUserId = ''
    const response = await permissionAPI.listResourcePermissions('QUESTION', shareTargetQuestion.value.id)
    if (response?.success) {
      shareList.value = response.data || []
    }
  } catch (error) {
    ElMessage.error(error.message || '共享失败')
  } finally {
    shareSaving.value = false
  }
}

const unshareQuestion = async (item) => {
  if (!shareTargetQuestion.value) return
  try {
    await questionAPI.unshare(shareTargetQuestion.value.id, item.userId, item.permissionType)
    ElMessage.success('已取消共享')
    const response = await permissionAPI.listResourcePermissions('QUESTION', shareTargetQuestion.value.id)
    if (response?.success) {
      shareList.value = response.data || []
    }
  } catch (error) {
    ElMessage.error(error.message || '取消共享失败')
  }
}

const openSolutionManager = async (question) => {
  solutionTargetQuestion.value = question
  solutionDialogVisible.value = true
  await loadSolutions()
}

const loadSolutions = async () => {
  if (!solutionTargetQuestion.value) return
  solutionsLoading.value = true
  try {
    const response = await questionAPI.listSolutions(solutionTargetQuestion.value.id)
    if (response?.success) {
      solutions.value = response.data || []
    } else {
      solutions.value = []
    }
  } catch (error) {
    solutions.value = []
    ElMessage.error('获取解法列表失败')
  } finally {
    solutionsLoading.value = false
  }
}

const openAddSolution = () => {
  solutionFormEditingId.value = null
  solutionForm.solutionName = ''
  solutionForm.languageId = 71
  solutionForm.sourceCode = ''
  solutionForm.explanation = ''
  solutionFormDialogVisible.value = true
}

const openEditSolution = (solution) => {
  solutionFormEditingId.value = solution.id
  solutionForm.solutionName = solution.solutionName || ''
  solutionForm.languageId = solution.languageId || 71
  solutionForm.sourceCode = solution.sourceCode || ''
  solutionForm.explanation = solution.explanation || ''
  solutionFormDialogVisible.value = true
}

const saveSolution = async () => {
  if (!solutionTargetQuestion.value) return
  if (!solutionForm.solutionName.trim()) {
    ElMessage.warning('请输入解法名称')
    return
  }
  solutionFormSaving.value = true
  try {
    const data = {
      solutionName: solutionForm.solutionName.trim(),
      languageId: solutionForm.languageId,
      sourceCode: solutionForm.sourceCode,
      explanation: solutionForm.explanation?.trim() || ''
    }
    if (solutionFormEditingId.value) {
      await questionAPI.updateSolution(solutionTargetQuestion.value.id, solutionFormEditingId.value, data)
      ElMessage.success('更新解法成功')
    } else {
      await questionAPI.addSolution(solutionTargetQuestion.value.id, data)
      ElMessage.success('添加解法成功')
    }
    solutionFormDialogVisible.value = false
    await loadSolutions()
  } catch (error) {
    ElMessage.error(error.message || '保存解法失败')
  } finally {
    solutionFormSaving.value = false
  }
}

const deleteSolution = async (solution) => {
  if (!solutionTargetQuestion.value) return
  try {
    await ElMessageBox.confirm('确定删除该解法吗？', '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await questionAPI.deleteSolution(solutionTargetQuestion.value.id, solution.id)
    ElMessage.success('删除解法成功')
    await loadSolutions()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除解法失败')
    }
  }
}

const setPrimarySolution = async (solution) => {
  if (!solutionTargetQuestion.value) return
  try {
    await questionAPI.setPrimarySolution(solutionTargetQuestion.value.id, solution.id)
    ElMessage.success('已设为主解法')
    await loadSolutions()
  } catch (error) {
    ElMessage.error(error.message || '设置主解法失败')
  }
}

const getLanguageLabel = (languageId) => {
  const map = { 50: 'C', 54: 'C++', 62: 'Java', 71: 'Python3' }
  return map[languageId] || `语言#${languageId}`
}

const openClassGroups = async (clazz) => {
  classGroupTarget.value = clazz
  classGroupDialogVisible.value = true
  await loadClassGroups()
  await loadClassStudents()
}

const loadClassGroups = async () => {
  if (!classGroupTarget.value) return
  classGroupsLoading.value = true
  try {
    const response = await classGroupAPI.list(classGroupTarget.value.id)
    if (response?.success) {
      classGroups.value = response.data || []
    } else {
      classGroups.value = []
    }
  } catch (error) {
    classGroups.value = []
    ElMessage.error(error.message || '获取分组列表失败')
  } finally {
    classGroupsLoading.value = false
  }
}

const openCreateGroup = () => {
  groupFormEditingId.value = null
  groupForm.name = ''
  groupForm.description = ''
  groupFormDialogVisible.value = true
}

const openEditGroup = (group) => {
  groupFormEditingId.value = group.id
  groupForm.name = group.name || ''
  groupForm.description = group.description || ''
  groupFormDialogVisible.value = true
}

const saveGroup = async () => {
  if (!classGroupTarget.value) return
  if (!groupForm.name.trim()) {
    ElMessage.warning('请输入分组名称')
    return
  }
  groupFormSaving.value = true
  try {
    const data = {
      name: groupForm.name.trim(),
      description: groupForm.description?.trim() || ''
    }
    if (groupFormEditingId.value) {
      await classGroupAPI.update(groupFormEditingId.value, data)
      ElMessage.success('更新分组成功')
    } else {
      await classGroupAPI.create(classGroupTarget.value.id, data)
      ElMessage.success('创建分组成功')
    }
    groupFormDialogVisible.value = false
    await loadClassGroups()
  } catch (error) {
    ElMessage.error(error.message || '保存分组失败')
  } finally {
    groupFormSaving.value = false
  }
}

const deleteGroup = async (group) => {
  try {
    await ElMessageBox.confirm(`确定删除分组"${group.name}"吗？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await classGroupAPI.delete(group.id)
    ElMessage.success('删除分组成功')
    await loadClassGroups()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除分组失败')
    }
  }
}

const openGroupMembers = async (group) => {
  groupMembersTarget.value = group
  groupMembersDialogVisible.value = true
  groupAddStudentId.value = null
  try {
    const response = await classGroupAPI.getMembers(group.id)
    if (response?.success) {
      groupMembers.value = response.data || []
    } else {
      groupMembers.value = []
    }
  } catch (error) {
    groupMembers.value = []
  }
}

const addMemberToGroup = async () => {
  if (!groupMembersTarget.value || !groupAddStudentId.value) {
    ElMessage.warning('请选择要添加的学生')
    return
  }
  groupMemberSaving.value = true
  try {
    await classGroupAPI.addMember(groupMembersTarget.value.id, groupAddStudentId.value)
    ElMessage.success('添加成员成功')
    groupAddStudentId.value = null
    const response = await classGroupAPI.getMembers(groupMembersTarget.value.id)
    if (response?.success) {
      groupMembers.value = response.data || []
    }
  } catch (error) {
    ElMessage.error(error.message || '添加成员失败')
  } finally {
    groupMemberSaving.value = false
  }
}

const removeMemberFromGroup = async (member) => {
  if (!groupMembersTarget.value) return
  try {
    await classGroupAPI.removeMember(groupMembersTarget.value.id, member.id)
    ElMessage.success('移除成员成功')
    const response = await classGroupAPI.getMembers(groupMembersTarget.value.id)
    if (response?.success) {
      groupMembers.value = response.data || []
    }
  } catch (error) {
    ElMessage.error(error.message || '移除成员失败')
  }
}

const openCourseTeachers = async (course) => {
  courseTeacherTarget.value = course
  courseTeacherDialogVisible.value = true
  teacherSearchResults.value = []
  teacherSearchKeyword.value = ''
  courseTeacherLoading.value = true
  try {
    const response = await courseAPI.getTeachers(course.id)
    if (response?.success) {
      courseTeacherList.value = response.data || []
    } else {
      courseTeacherList.value = []
    }
  } catch {
    courseTeacherList.value = []
  } finally {
    courseTeacherLoading.value = false
  }
}

const searchTeachers = async () => {
  if (!teacherSearchKeyword.value.trim()) return
  teacherSearchLoading.value = true
  try {
    const response = await adminAPI.searchUsers(teacherSearchKeyword.value.trim())
    if (response?.success) {
      const existingIds = new Set(courseTeacherList.value.map(t => t.id))
      teacherSearchResults.value = (response.data || []).filter(u => u.role === 'TEACHER' && !existingIds.has(u.id))
    } else {
      teacherSearchResults.value = []
    }
  } catch {
    teacherSearchResults.value = []
  } finally {
    teacherSearchLoading.value = false
  }
}

const addCourseTeacher = async (teacher) => {
  if (!courseTeacherTarget.value) return
  try {
    await courseAPI.addTeacher(courseTeacherTarget.value.id, teacher.id)
    ElMessage.success('添加教师成功')
    await openCourseTeachers(courseTeacherTarget.value)
    teacherSearchResults.value = teacherSearchResults.value.filter(t => t.id !== teacher.id)
  } catch (error) {
    ElMessage.error(error.message || '添加教师失败')
  }
}

const removeCourseTeacher = async (teacher) => {
  if (!courseTeacherTarget.value) return
  try {
    await courseAPI.removeTeacher(courseTeacherTarget.value.id, teacher.id)
    ElMessage.success('移除教师成功')
    await openCourseTeachers(courseTeacherTarget.value)
  } catch (error) {
    ElMessage.error(error.message || '移除教师失败')
  }
}
</script>

<style scoped>
.filter-bar {
  display: flex;
  gap: 10px;
  margin-bottom: var(--spacing-4);
  flex-wrap: wrap;
  align-items: center;
}

.form-tip {
  margin-left: var(--spacing-3);
  margin-top: var(--spacing-1);
  color: var(--color-text-placeholder);
  font-size: var(--font-size-xs);
}

.teacher-view {
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

/* 页面头部 */
.page-header {
  background: var(--gradient-header);
  padding: var(--spacing-10) var(--spacing-5);
  color: #fff;
}

.header-content {
  max-width: var(--page-max-width);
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
  font-size: 28px;
  font-weight: var(--font-weight-bold);
  margin: 0 0 var(--spacing-1) 0;
}

.title-text p {
  font-size: var(--font-size-base);
  color: rgba(255, 255, 255, 0.7);
  margin: 0;
}

.header-stats {
  display: flex;
  gap: var(--spacing-3);
}

.stat-badge {
  display: flex;
  align-items: center;
  gap: 6px;
  background: rgba(255, 255, 255, 0.1);
  padding: var(--spacing-2) var(--spacing-4);
  border-radius: var(--radius-2xl);
  font-size: var(--font-size-base);
}

.stat-badge.success {
  background: rgba(16, 185, 129, 0.2);
  color: var(--color-success);
}

/* 页面内容 */
.page-content {
  max-width: var(--page-max-width);
  margin: 0 auto;
  padding: var(--spacing-6) var(--spacing-5);
}

/* 教师主界面内容 */
.teacher-content {
  max-width: var(--page-max-width);
  margin: 0 auto;
  padding: var(--spacing-6) var(--spacing-5);
}

/* 快捷入口 */
.quick-actions {
  margin-bottom: var(--spacing-6);
}

.action-card {
  cursor: pointer;
  transition: all var(--transition-base);
  margin-bottom: var(--spacing-5);
  border-radius: var(--radius-lg);
}

.action-card:hover {
  transform: translateY(-4px);
  box-shadow: var(--shadow-lg);
}

.question-card {
  border-top: 4px solid var(--color-success);
}

.exam-card {
  border-top: 4px solid var(--color-primary);
}

.result-card {
  border-top: 4px solid var(--color-warning);
}

.course-card {
  border-top: 4px solid var(--color-primary-light-3);
}

.class-card {
  border-top: 4px solid var(--color-success-light-3);
}

.homework-card {
  border-top: 4px solid var(--color-warning);
}

.analytics-card {
  border-top: 4px solid var(--color-primary);
}

.action-content {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
}

.action-icon {
  width: var(--spacing-16);
  height: var(--spacing-16);
  border-radius: var(--radius-lg);
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-bg-secondary);
  transition: transform var(--transition-base);
}

.action-info h3 {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin: 0 0 var(--spacing-1) 0;
}

.action-info p {
  font-size: var(--font-size-base);
  color: var(--color-text-placeholder);
  margin: 0 0 var(--spacing-2) 0;
}

/* 认证提示 */
.auth-prompt {
  display: flex;
  justify-content: center;
  padding: 60px var(--spacing-5);
}

.prompt-card {
  max-width: 400px;
  text-align: center;
}

.prompt-content {
  padding: var(--spacing-10);
}

.prompt-content h2 {
  margin: var(--spacing-6) 0 var(--spacing-3);
  color: var(--color-text-primary);
}

.prompt-content p {
  color: var(--color-text-regular);
  margin-bottom: var(--spacing-6);
}

/* 自定义标签页 */
.custom-tabs {
  background: var(--color-bg-primary);
  border-radius: var(--radius-lg);
  overflow: hidden;
  box-shadow: var(--shadow-md);
}

.custom-tabs :deep(.el-tabs__header) {
  margin: 0;
  background: var(--color-bg-secondary);
}

.custom-tabs :deep(.el-tabs__nav-wrap) {
  padding: 0 var(--spacing-5);
}

.tab-content {
  padding: var(--spacing-6);
}

/* 工具栏 */
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-5);
  flex-wrap: wrap;
  gap: var(--spacing-3);
}

.toolbar-left,
.toolbar-right {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

/* 作业学生授权对话框：左右双面板 + 中间操作区 */
.students-grid {
  display: grid;
  grid-template-columns: 1fr 200px 1fr;
  gap: 12px;
  align-items: stretch;
}
.students-pane {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  padding: 8px;
  background: var(--el-bg-color);
  display: flex;
  flex-direction: column;
}
.pane-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
  flex-wrap: wrap;
  gap: 6px;
}
.pane-title {
  font-weight: 600;
  font-size: 14px;
  color: var(--el-text-color-primary);
}
.pane-filters {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.pane-actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: stretch;
  justify-content: center;
  padding: 8px 0;
}
.pane-actions .el-divider {
  margin: 4px 0;
}

/* 表格卡片 */
.table-card {
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.table-card :deep(.el-card__body) {
  padding: 0;
}

.time-cell {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  color: var(--color-text-regular);
  font-size: var(--font-size-sm);
}

/* 卡片头部 */
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.muted {
  color: var(--color-text-placeholder);
  font-size: var(--font-size-xs);
}

.testcase-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--spacing-4);
}

.class-student-layout {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--spacing-4);
}

.import-error-item {
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
  line-height: var(--line-height-relaxed);
  padding: var(--spacing-1) 0;
  border-bottom: 1px dashed var(--color-border-lighter);
}

.code-pre,
.json-pre {
  background: var(--color-bg-secondary);
  padding: var(--spacing-3);
  border-radius: var(--radius-xs);
  overflow-x: auto;
  font-family: var(--font-mono);
  font-size: var(--font-size-base);
  line-height: var(--line-height-normal);
}

@media (max-width: 768px) {
  .header-content {
    flex-direction: column;
    gap: var(--spacing-5);
    text-align: center;
  }

  .testcase-grid {
    grid-template-columns: 1fr;
  }

  .class-student-layout {
    grid-template-columns: 1fr;
  }

  .toolbar {
    flex-direction: column;
    align-items: flex-start;
    gap: 10px;
  }

  .toolbar-right {
    width: 100%;
    justify-content: flex-end;
  }
}

/* 测试用例构建器 */
.test-case-builder {
  background: var(--color-bg-secondary);
  border-radius: var(--radius-sm);
  padding: var(--spacing-3);
}

.test-case-item {
  background: var(--color-bg-primary);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-xs);
  padding: var(--spacing-3);
  margin-bottom: 10px;
}

.test-case-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-2);
}

.test-case-label {
  font-weight: var(--font-weight-medium);
  color: var(--color-text-primary);
}

.test-case-content {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-2);
}

.test-case-field {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-1);
}

.test-case-field label {
  font-size: var(--font-size-xs);
  color: var(--color-text-regular);
}

.gradient-tag-purple {
  background: linear-gradient(135deg, var(--color-primary-light-3), var(--color-primary-light-5)) !important;
  border: none !important;
}

.muted-text {
  color: var(--color-text-placeholder);
}

.action-card:hover .action-icon {
  transform: scale(1.05);
  transition: transform var(--transition-base);
}
</style>
