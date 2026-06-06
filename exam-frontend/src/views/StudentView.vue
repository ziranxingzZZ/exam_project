<template>
  <div class="student-view">
    <div class="page-header">
      <div class="header-content">
        <div class="header-title">
          <el-icon :size="32" class="icon-primary"><Reading /></el-icon>
          <div class="title-text">
            <h1>学生工作台</h1>
            <p>管理您的考试和成绩</p>
          </div>
        </div>
        <div class="header-stats" v-if="userStore.isLoggedIn && userStore.userRole === 'STUDENT'">
          <div class="stat-badge">
            <el-icon><Timer /></el-icon>
            <span>待考: {{ pendingExams.length }}</span>
          </div>
          <div class="stat-badge success">
            <el-icon><CircleCheck /></el-icon>
            <span>已完成: {{ completedExams.length }}</span>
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
            <p>登录后即可查看和参加您的考试</p>
            <el-button type="primary" size="large" @click="$router.push('/login')">
              <el-icon><User /></el-icon>
              立即登录
            </el-button>
          </div>
        </el-card>
      </div>

      <!-- 权限不足提示 -->
      <div v-else-if="userStore.userRole !== 'STUDENT'" class="auth-prompt">
        <el-card class="prompt-card" shadow="hover">
          <div class="prompt-content">
            <el-icon :size="64" class="icon-info"><InfoFilled /></el-icon>
            <h2>仅限学生访问</h2>
            <p>当前页面仅对学生用户开放</p>
            <el-button @click="$router.push('/')">返回首页</el-button>
          </div>
        </el-card>
      </div>

      <!-- 学生主界面 -->
      <template v-else>
        <!-- 快捷入口 -->
        <el-row :gutter="20" class="quick-actions">
          <el-col :xs="24" :sm="12" :md="8">
            <el-card class="action-card practice-card" shadow="hover" @click="goToPractice">
              <div class="action-content">
                <div class="action-icon icon-bg-success">
                  <el-icon :size="48" class="icon-success"><Edit /></el-icon>
                </div>
                <div class="action-info">
                  <h3>题目训练</h3>
                  <p>自主练习，提升编程能力</p>
                  <el-tag type="success" effect="dark">进入训练</el-tag>
                </div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="8">
            <el-card class="action-card exam-action-card" shadow="hover" @click="scrollToExams">
              <div class="action-content">
                <div class="action-icon icon-bg-primary">
                  <el-icon :size="48" class="icon-primary"><Document /></el-icon>
                </div>
                <div class="action-info">
                  <h3>我的考试</h3>
                  <p>查看和参加待考考试</p>
                  <el-tag type="primary" effect="dark">{{ pendingExams.length }} 场待考</el-tag>
                </div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="8">
            <el-card class="action-card result-card" shadow="hover" @click="scrollToResults">
              <div class="action-content">
                <div class="action-icon icon-bg-warning">
                  <el-icon :size="48" class="icon-warning"><TrendCharts /></el-icon>
                </div>
                <div class="action-info">
                  <h3>我的成绩</h3>
                  <p>查看历史考试成绩</p>
                  <el-tag type="warning" effect="dark">{{ results.length }} 条记录</el-tag>
                </div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="8">
            <el-card class="action-card wrong-question-card" shadow="hover" @click="goToWrongQuestions">
              <div class="action-content">
                <div class="action-icon icon-bg-danger">
                  <el-icon :size="48" class="icon-danger"><DocumentRemove /></el-icon>
                </div>
                <div class="action-info">
                  <h3>错题本</h3>
                  <p>温故知新，查漏补缺</p>
                  <el-tag type="danger" effect="dark">查看错题</el-tag>
                </div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="8">
            <el-card class="action-card analytics-card" shadow="hover" @click="goToAnalytics">
              <div class="action-content">
                <div class="action-icon icon-bg-purple">
                  <el-icon :size="48" class="icon-purple"><TrendCharts /></el-icon>
                </div>
                <div class="action-info">
                  <h3>学习分析</h3>
                  <p>学习进度可视化分析</p>
                  <el-tag effect="dark" class="tag-gradient-purple">查看分析</el-tag>
                </div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="8">
            <el-card class="action-card recommendation-card" shadow="hover" @click="goToRecommendations">
              <div class="action-content">
                <div class="action-icon icon-bg-success">
                  <el-icon :size="48" class="icon-success"><MagicStick /></el-icon>
                </div>
                <div class="action-info">
                  <h3>智能推荐</h3>
                  <p>个性化学习路径推荐</p>
                  <el-tag type="success" effect="dark">获取推荐</el-tag>
                </div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="8">
            <el-card class="action-card course-card" shadow="hover" @click="goToCourses">
              <div class="action-content">
                <div class="action-icon icon-bg-deep-purple">
                  <el-icon :size="48" class="icon-deep-purple"><Reading /></el-icon>
                </div>
                <div class="action-info">
                  <h3>我的课程</h3>
                  <p>查看课程、班级和同班同学</p>
                  <el-tag effect="dark" class="tag-gradient-deep-purple">
                    {{ courses.length }} 门课程
                  </el-tag>
                </div>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="12" :md="8">
            <el-card class="action-card homework-card" shadow="hover" @click="scrollToHomeworks">
              <div class="action-content">
                <div class="action-icon icon-bg-warning">
                  <el-icon :size="48" class="icon-warning"><Notebook /></el-icon>
                </div>
                <div class="action-info">
                  <h3>我的作业</h3>
                  <p>完成作业、查看成绩</p>
                  <el-tag type="warning" effect="dark">{{ studentHomeworks.length }} 个作业</el-tag>
                </div>
              </div>
            </el-card>
          </el-col>
        </el-row>

        <el-tabs v-model="activeTab" type="border-card" class="custom-tabs">
          <el-tab-pane name="course">
            <template #label>
              <div class="tab-label">
                <el-icon><Reading /></el-icon>
                <span>我的课程</span>
              </div>
            </template>

            <div class="tab-content tab-fade">
              <div class="toolbar">
                <div class="toolbar-left">
                  <span class="section-title">课程与班级信息</span>
                </div>
                <div class="toolbar-right">
                  <el-button
                    type="primary"
                    @click="loadStudentResources"
                    :loading="studentLoading"
                    :icon="Refresh"
                    circle
                  />
                </div>
              </div>

              <div class="student-resource-grid">
                <el-card class="resource-card" shadow="never">
                  <template #header>
                    <div class="resource-header">
                      <span>我的课程</span>
                      <el-tag size="small" type="primary">{{ courses.length }}</el-tag>
                    </div>
                  </template>

                  <el-empty v-if="!courses.length" description="暂无课程" :image-size="120" />
                  <div v-else class="resource-list">
                    <div v-for="course in courses" :key="course.id" class="resource-item">
                      <div class="resource-main">
                        <div class="resource-title">{{ course.name }}</div>
                        <div class="resource-meta">
                          <span>课程编号：{{ course.code || '-' }}</span>
                          <span>学分：{{ course.credit ?? '-' }}</span>
                        </div>
                      </div>
                      <el-button type="primary" link @click="openCourseDetail(course)">查看详情</el-button>
                    </div>
                  </div>
                </el-card>

                <el-card class="resource-card" shadow="never">
                  <template #header>
                    <div class="resource-header">
                      <span>我的班级</span>
                      <el-tag size="small" type="success">{{ classes.length }}</el-tag>
                    </div>
                  </template>

                  <el-empty v-if="!classes.length" description="暂无班级" :image-size="120" />
                  <div v-else class="resource-list">
                    <div v-for="clazz in classes" :key="clazz.id" class="resource-item">
                      <div class="resource-main">
                        <div class="resource-title">{{ clazz.name }}</div>
                        <div class="resource-meta">
                          <span>班级编号：{{ clazz.code || '-' }}</span>
                          <span>所属课程 ID：{{ clazz.courseId }}</span>
                        </div>
                      </div>
                      <div class="resource-actions">
                        <el-button type="primary" link @click="openClassDetail(clazz)">班级详情</el-button>
                        <el-button type="success" link @click="openClassmates(clazz)">同班同学</el-button>
                      </div>
                    </div>
                  </div>
                </el-card>
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane name="exam">
            <template #label>
              <div class="tab-label">
                <el-icon><Document /></el-icon>
                <span>我的考试</span>
                <el-tag v-if="pendingExams.length > 0" type="danger" size="small" effect="dark">
                  {{ pendingExams.length }}
                </el-tag>
              </div>
            </template>
            
            <div class="tab-content tab-fade" ref="examsSection">
              <div class="toolbar">
                <div class="toolbar-left">
                  <el-radio-group v-model="examFilter" size="small">
                    <el-radio-button label="all">全部</el-radio-button>
                    <el-radio-button label="pending">待考</el-radio-button>
                    <el-radio-button label="completed">已完成</el-radio-button>
                  </el-radio-group>
                </div>
                <div class="toolbar-right">
                  <el-button 
                    type="primary" 
                    @click="loadExams" 
                    :loading="examsLoading"
                    :icon="Refresh"
                    circle
                  />
                </div>
              </div>

              <!-- 考试卡片列表 -->
              <div v-if="filteredExams.length > 0" class="exam-grid">
                <el-card 
                  v-for="exam in filteredExams" 
                  :key="exam.id" 
                  class="exam-card"
                  :class="{ 'exam-completed': !exam.published }"
                  shadow="hover"
                >
                  <div class="exam-header">
                    <div class="exam-status">
                      <el-tag 
                        :type="getExamStatusType(exam)" 
                        effect="dark"
                        size="small"
                      >
                        {{ getExamStatusLabel(exam) }}
                      </el-tag>
                    </div>
                    <el-dropdown trigger="click">
                      <el-button :icon="More" circle text />
                      <template #dropdown>
                        <el-dropdown-menu>
                          <el-dropdown-item :icon="View" @click="viewExamDetail(exam)">查看详情</el-dropdown-item>
                          <el-dropdown-item v-if="!exam.published" :icon="TrendCharts" @click="viewExamResult(exam)">查看成绩</el-dropdown-item>
                        </el-dropdown-menu>
                      </template>
                    </el-dropdown>
                  </div>
                  
                  <div class="exam-body">
                    <h3 class="exam-title">{{ exam.name }}</h3>
                    <p class="exam-desc">{{ exam.description }}</p>
                    
                    <div class="exam-meta">
                      <div class="meta-item">
                        <el-icon><Clock /></el-icon>
                        <span>{{ formatDuration(exam.durationMinutes) }}</span>
                      </div>
                      <div class="meta-item">
                        <el-icon><Calendar /></el-icon>
                        <span>{{ formatDate(exam.startAt) }}</span>
                      </div>
                    </div>
                  </div>
                  
                  <div class="exam-footer">
                    <div class="exam-score" v-if="exam.score !== undefined">
                      <span class="score-label">得分</span>
                      <span class="score-value" :class="getScoreClass(exam.score, exam.totalScore)">
                        {{ exam.score }}/{{ exam.totalScore }}
                      </span>
                    </div>
                    <el-button 
                      :type="exam.completed ? 'success' : (exam.published ? 'primary' : 'info')"
                      :disabled="!exam.published && !exam.completed"
                      @click="exam.completed ? viewExamResult(exam) : enterExam(exam)"
                      size="small"
                    >
                      {{ exam.completed ? '查看结果' : (exam.published ? '进入考试' : '未发布') }}
                    </el-button>
                  </div>
                </el-card>
              </div>

              <!-- 空状态 -->
              <el-empty 
                v-else 
                description="暂无考试" 
                :image-size="200"
              >
                <el-button type="primary" @click="loadExams">刷新</el-button>
              </el-empty>
            </div>
          </el-tab-pane>

          <el-tab-pane name="result">
            <template #label>
              <div class="tab-label">
                <el-icon><TrendCharts /></el-icon>
                <span>我的成绩</span>
              </div>
            </template>
            
            <div class="tab-content tab-fade" ref="resultsSection">
              <div class="toolbar">
                <div class="toolbar-left">
                  <span class="section-title">考试成绩统计</span>
                </div>
                <div class="toolbar-right">
                  <el-button 
                    type="primary" 
                    @click="loadResults" 
                    :loading="resultsLoading"
                    :icon="Refresh"
                    circle
                  />
                </div>
              </div>

              <!-- 成绩统计卡片 -->
              <div class="stats-row" v-if="results.length > 0">
                <el-card class="stat-card" shadow="hover">
                  <div class="stat-icon blue">
                    <el-icon :size="24"><DocumentChecked /></el-icon>
                  </div>
                  <div class="stat-info">
                    <div class="stat-value">{{ results.length }}</div>
                    <div class="stat-label">已完成考试</div>
                  </div>
                </el-card>
                <el-card class="stat-card" shadow="hover">
                  <div class="stat-icon green">
                    <el-icon :size="24"><Trophy /></el-icon>
                  </div>
                  <div class="stat-info">
                    <div class="stat-value">{{ averageScore }}</div>
                    <div class="stat-label">平均分</div>
                  </div>
                </el-card>
                <el-card class="stat-card" shadow="hover">
                  <div class="stat-icon orange">
                    <el-icon :size="24"><Star /></el-icon>
                  </div>
                  <div class="stat-info">
                    <div class="stat-value">{{ highestScore }}</div>
                    <div class="stat-label">最高分</div>
                  </div>
                </el-card>
              </div>

              <!-- 成绩列表 -->
              <el-card class="results-card" shadow="never" v-if="results.length > 0">
                <el-table :data="results" class="full-width-table" stripe>
                  <el-table-column prop="examName" label="考试名称" min-width="200">
                    <template #default="scope">
                      <div class="exam-name-cell">
                        <el-icon class="icon-primary"><Document /></el-icon>
                        <span>{{ scope.row.examName }}</span>
                      </div>
                    </template>
                  </el-table-column>
                  <el-table-column prop="score" label="得分" width="150">
                    <template #default="scope">
                      <div class="score-cell">
                        <el-progress 
                          :percentage="Math.round((scope.row.score / scope.row.totalScore) * 100)" 
                          :color="getScoreColor(scope.row.score, scope.row.totalScore)"
                          :stroke-width="8"
                          class="score-progress"
                        />
                        <span class="score-text">{{ scope.row.score }}/{{ scope.row.totalScore }}</span>
                      </div>
                    </template>
                  </el-table-column>
                  <el-table-column prop="submitTime" label="提交时间" width="180">
                    <template #default="scope">
                      <div class="time-cell">
                        <el-icon><Clock /></el-icon>
                        <span>{{ formatDateTime(scope.row.submitTime) }}</span>
                      </div>
                    </template>
                  </el-table-column>
                  <el-table-column label="操作" width="120" fixed="right">
                    <template #default="scope">
                      <el-button 
                        type="primary" 
                        link 
                        :icon="View"
                        @click="viewResultDetail(scope.row)"
                      >
                        查看详情
                      </el-button>
                    </template>
                  </el-table-column>
                </el-table>
              </el-card>

              <!-- 空状态 -->
              <el-empty 
                v-else 
                description="暂无成绩记录" 
                :image-size="200"
              >
                <el-button type="primary" @click="loadResults">刷新</el-button>
              </el-empty>
            </div>
          </el-tab-pane>

          <el-tab-pane name="homework">
            <template #label>
              <div class="tab-label">
                <el-icon><Notebook /></el-icon>
                <span>我的作业</span>
              </div>
            </template>
            <div class="tab-content tab-fade">
              <div class="toolbar">
                <div class="toolbar-left">
                  <el-button @click="loadStudentHomeworks" :loading="homeworksLoading">
                    <el-icon><Refresh /></el-icon>刷新
                  </el-button>
                </div>
              </div>

              <el-card v-if="studentHomeworks.length > 0" class="table-card" shadow="never">
                <el-table :data="studentHomeworks" class="full-width-table" stripe>
                  <el-table-column prop="id" label="ID" width="80" />
                  <el-table-column prop="name" label="作业名称" min-width="180" />
                  <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
                  <el-table-column prop="endAt" label="截止时间" width="160">
                    <template #default="scope">
                      <span :class="{ 'text-danger': isOverdue(scope.row.endAt) }">
                        {{ formatDate(scope.row.endAt) }}
                      </span>
                    </template>
                  </el-table-column>
                  <el-table-column prop="totalScore" label="总分" width="80" />
                  <el-table-column label="状态" width="120">
                    <template #default="scope">
                      <el-tag v-if="getHomeworkStatus(scope.row) === 'completed'" type="success" effect="dark">已完成</el-tag>
                      <el-tag v-else-if="getHomeworkStatus(scope.row) === 'doing'" type="primary" effect="dark">进行中</el-tag>
                      <el-tag v-else-if="getHomeworkStatus(scope.row) === 'overdue'" type="danger" effect="dark">已截止</el-tag>
                      <el-tag v-else type="info" effect="light">未开始</el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column label="操作" width="150" fixed="right">
                    <template #default="scope">
                      <el-button size="small" type="primary" @click="doHomework(scope.row)">去做作业</el-button>
                      <el-button size="small" type="info" @click="viewHomeworkDetail(scope.row)">详情</el-button>
                    </template>
                  </el-table-column>
                </el-table>
              </el-card>

              <el-empty v-else description="暂无作业" :image-size="200">
                <el-button type="primary" @click="loadStudentHomeworks">刷新</el-button>
              </el-empty>
            </div>
          </el-tab-pane>

          <el-tab-pane name="joinCourse">
            <template #label>
              <div class="tab-label">
                <el-icon><Plus /></el-icon>
                <span>加入课程</span>
              </div>
            </template>
            <div class="tab-content tab-fade">
              <div class="toolbar">
                <div class="toolbar-left toolbar-search">
                  <el-radio-group v-model="joinSearchType" class="search-radio">
                    <el-radio-button value="course">搜索课程</el-radio-button>
                    <el-radio-button value="class">搜索班级</el-radio-button>
                  </el-radio-group>
                  <el-input
                    v-model="joinSearchKeyword"
                    :placeholder="joinSearchType === 'course' ? '搜索课程名称或编号' : '搜索班级名称或编号'"
                    class="search-input"
                    clearable
                    @keyup.enter="handleJoinSearch"
                  >
                    <template #prefix>
                      <el-icon><Search /></el-icon>
                    </template>
                  </el-input>
                  <el-button type="primary" @click="handleJoinSearch" :loading="joinSearchLoading">
                    搜索
                  </el-button>
                </div>
              </div>

              <template v-if="joinSearchType === 'course'">
                <el-card v-if="publishedCourses.length > 0" class="table-card" shadow="never">
                  <el-table :data="publishedCourses" class="full-width-table" stripe>
                    <el-table-column prop="name" label="课程名称" min-width="180" />
                    <el-table-column prop="code" label="课程编号" width="120" />
                    <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
                    <el-table-column prop="classCount" label="班级数" width="80" />
                    <el-table-column label="操作" width="120" fixed="right">
                      <template #default="scope">
                        <el-button size="small" type="primary" @click="viewCourseClasses(scope.row)">查看班级</el-button>
                      </template>
                    </el-table-column>
                  </el-table>
                </el-card>

                <el-empty v-else-if="!joinSearchLoading" description="搜索已发布的课程" :image-size="200">
                  <el-button type="primary" @click="searchPublishedCourses">搜索全部课程</el-button>
                </el-empty>
              </template>

              <template v-else>
                <el-card v-if="searchableClasses.length > 0" class="table-card" shadow="never">
                  <el-table :data="searchableClasses" class="full-width-table" stripe>
                    <el-table-column prop="courseName" label="课程" min-width="120" />
                    <el-table-column prop="name" label="班级名称" min-width="120" />
                    <el-table-column prop="code" label="班级编号" width="100" />
                    <el-table-column prop="studentCount" label="学生数" width="80" />
                    <el-table-column label="状态" width="100">
                      <template #default="scope">
                        <el-tag v-if="scope.row.isEnrolled" type="success" size="small">已加入</el-tag>
                        <el-tag v-else-if="scope.row.hasPendingRequest" type="warning" size="small">待审核</el-tag>
                        <el-tag v-else type="info" size="small">未加入</el-tag>
                      </template>
                    </el-table-column>
                    <el-table-column label="操作" width="120" fixed="right">
                      <template #default="scope">
                        <el-button 
                          v-if="!scope.row.isEnrolled && !scope.row.hasPendingRequest"
                          size="small" 
                          type="primary" 
                          @click="submitJoinRequest(scope.row)"
                        >
                          申请加入
                        </el-button>
                        <span v-else-if="scope.row.isEnrolled" class="text-muted">已加入</span>
                        <span v-else class="text-muted">待审核</span>
                      </template>
                    </el-table-column>
                  </el-table>
                </el-card>

                <el-empty v-else-if="!joinSearchLoading" description="搜索班级名称或编号" :image-size="200">
                  <el-button type="primary" @click="searchClassesDirectly">搜索全部班级</el-button>
                </el-empty>
              </template>
            </div>
          </el-tab-pane>

          <el-tab-pane name="myRequests">
            <template #label>
              <div class="tab-label">
                <el-icon><Document /></el-icon>
                <span>我的申请</span>
                <el-tag v-if="pendingRequestCount > 0" type="warning" size="small" effect="dark">
                  {{ pendingRequestCount }}
                </el-tag>
              </div>
            </template>
            <div class="tab-content tab-fade">
              <div class="toolbar">
                <div class="toolbar-left">
                  <span class="section-title">班级加入申请记录</span>
                </div>
                <div class="toolbar-right">
                  <el-button @click="loadMyJoinRequests" :loading="myRequestsLoading">
                    <el-icon><Refresh /></el-icon>刷新
                  </el-button>
                </div>
              </div>

              <el-card v-if="myJoinRequests.length > 0" class="table-card" shadow="never">
                <el-table :data="myJoinRequests" class="full-width-table" stripe>
                  <el-table-column prop="courseName" label="课程" min-width="120" />
                  <el-table-column prop="className" label="班级" min-width="120" />
                  <el-table-column prop="message" label="申请留言" min-width="150" show-overflow-tooltip />
                  <el-table-column label="状态" width="100">
                    <template #default="scope">
                      <el-tag v-if="scope.row.status === 'PENDING'" type="warning" effect="dark">待审核</el-tag>
                      <el-tag v-else-if="scope.row.status === 'APPROVED'" type="success" effect="dark">已通过</el-tag>
                      <el-tag v-else type="danger" effect="dark">已拒绝</el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column prop="rejectReason" label="拒绝原因" min-width="150" show-overflow-tooltip>
                    <template #default="scope">
                      <span v-if="scope.row.status === 'REJECTED'">{{ scope.row.rejectReason || '-' }}</span>
                      <span v-else>-</span>
                    </template>
                  </el-table-column>
                  <el-table-column prop="createdAt" label="申请时间" width="160">
                    <template #default="scope">
                      {{ formatDateTime(scope.row.createdAt) }}
                    </template>
                  </el-table-column>
                </el-table>
              </el-card>

              <el-empty v-else description="暂无申请记录" :image-size="200">
                <el-button type="primary" @click="activeTab = 'joinCourse'">去申请加入课程</el-button>
              </el-empty>
            </div>
          </el-tab-pane>

          <el-tab-pane name="notifications">
            <template #label>
              <div class="tab-label">
                <el-icon><Bell /></el-icon>
                <span>我的通知</span>
                <el-tag v-if="unreadNotificationCount > 0" type="danger" size="small" effect="dark">
                  {{ unreadNotificationCount }}
                </el-tag>
              </div>
            </template>
            <div class="tab-content tab-fade">
              <div class="toolbar">
                <div class="toolbar-left">
                  <span class="section-title">通知消息</span>
                </div>
                <div class="toolbar-right">
                  <el-button @click="markAllNotificationsRead" :disabled="!notifications.length">
                    全部已读
                  </el-button>
                  <el-button
                    type="primary"
                    @click="loadNotifications"
                    :loading="notificationsLoading"
                    :icon="Refresh"
                    circle
                  />
                </div>
              </div>

              <el-card v-if="notifications.length > 0" class="table-card" shadow="never">
                <el-table :data="notifications" class="full-width-table" stripe>
                  <el-table-column prop="title" label="标题" min-width="180">
                    <template #default="scope">
                      <div class="notification-title-cell">
                        <el-tag v-if="!scope.row.read" type="danger" size="small" effect="dark">未读</el-tag>
                        <span :class="scope.row.read ? 'notification-title-read' : 'notification-title-unread'">{{ scope.row.title }}</span>
                      </div>
                    </template>
                  </el-table-column>
                  <el-table-column prop="content" label="内容" min-width="260" show-overflow-tooltip />
                  <el-table-column prop="type" label="类型" width="100">
                    <template #default="scope">
                      <el-tag :type="getNotificationTypeTag(scope.row.type)" size="small">
                        {{ getNotificationTypeLabel(scope.row.type) }}
                      </el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column prop="read" label="状态" width="80">
                    <template #default="scope">
                      <el-tag v-if="scope.row.read" type="success" size="small">已读</el-tag>
                      <el-tag v-else type="warning" size="small">未读</el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column prop="createdAt" label="时间" width="160">
                    <template #default="scope">
                      {{ formatDateTime(scope.row.createdAt || scope.row.time) }}
                    </template>
                  </el-table-column>
                  <el-table-column label="操作" width="100" fixed="right">
                    <template #default="scope">
                      <el-button
                        v-if="!scope.row.read"
                        size="small"
                        type="primary"
                        link
                        @click="markNotificationRead(scope.row)"
                      >
                        标记已读
                      </el-button>
                      <span v-else class="text-muted">已读</span>
                    </template>
                  </el-table-column>
                </el-table>
              </el-card>

              <el-empty v-else description="暂无通知" :image-size="200">
                <el-button type="primary" @click="loadNotifications">刷新</el-button>
              </el-empty>
            </div>
          </el-tab-pane>
        </el-tabs>

        <el-dialog v-model="courseDetailVisible" title="课程详情" width="720px">
          <div v-loading="courseDetailLoading" class="detail-panel" v-if="selectedCourseDetail">
            <div class="detail-dialog-actions">
              <el-button type="primary" :icon="DataBoard" @click="openCourseDashboard(selectedCourseDetail.course.id)">
                查看仪表盘
              </el-button>
            </div>
            <el-descriptions :column="2" border>
              <el-descriptions-item label="课程名称">{{ selectedCourseDetail.course.name }}</el-descriptions-item>
              <el-descriptions-item label="课程编号">{{ selectedCourseDetail.course.code || '-' }}</el-descriptions-item>
              <el-descriptions-item label="课程学分">{{ selectedCourseDetail.course.credit ?? '-' }}</el-descriptions-item>
              <el-descriptions-item label="课程状态">
                <el-tag :type="selectedCourseDetail.course.published ? 'success' : 'info'">
                  {{ selectedCourseDetail.course.published ? '已发布' : '未发布' }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="课程描述" :span="2">
                {{ selectedCourseDetail.course.description || '暂无描述' }}
              </el-descriptions-item>
            </el-descriptions>

            <div class="detail-section">
              <div class="detail-section-title">授课教师</div>
              <el-tag
                v-for="teacher in selectedCourseDetail.teachers"
                :key="teacher.id"
                class="detail-tag"
              >
                {{ teacher.realName || teacher.username }}
              </el-tag>
              <span v-if="!selectedCourseDetail.teachers.length" class="empty-inline">暂无教师信息</span>
            </div>

            <div class="detail-section">
              <div class="detail-section-title">所属班级</div>
              <el-table :data="selectedCourseDetail.classes" size="small" stripe>
                <el-table-column prop="name" label="班级名称" />
                <el-table-column prop="code" label="班级编号" />
                <el-table-column label="操作" width="120">
                  <template #default="scope">
                    <el-button type="primary" link @click="openClassDetail(scope.row)">查看班级</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </div>

            <div class="detail-section">
              <div class="detail-section-title">课程通知</div>
              <el-empty v-if="!courseNotices.length" description="暂无课程通知" :image-size="100" />
              <el-timeline v-else>
                <el-timeline-item
                  v-for="notice in courseNotices"
                  :key="notice.id"
                  :timestamp="formatDateTime(notice.publishAt || notice.createdAt)"
                  :type="getNoticeType(notice.priority)"
                >
                  <div class="notice-item">
                    <div class="notice-header">
                      <div>
                        <div class="notice-title">{{ notice.title }}</div>
                        <div class="notice-meta">
                          <el-tag size="small" effect="plain">{{ notice.noticeType || '通知' }}</el-tag>
                          <el-tag size="small" :type="getNoticeType(notice.priority)">{{ notice.priority || 'NORMAL' }}</el-tag>
                        </div>
                      </div>
                      <el-button size="small" text type="primary" @click="markNoticeRead(notice.id)">标记已读</el-button>
                    </div>
                    <div class="notice-content">{{ notice.content || '暂无内容' }}</div>
                  </div>
                </el-timeline-item>
              </el-timeline>
            </div>

            <div class="detail-section">
              <div class="detail-section-title">课程大纲</div>
              <el-empty v-if="!courseOutlines.length" description="暂无课程大纲" :image-size="100" />
              <el-collapse v-else>
                <el-collapse-item v-for="outline in courseOutlines" :key="outline.id" :title="outline.title || '未命名大纲'" :name="String(outline.id)">
                  <div class="outline-meta">版本：{{ outline.version || '-' }}</div>
                  <div class="outline-content">{{ outline.content || '暂无内容' }}</div>
                </el-collapse-item>
              </el-collapse>
            </div>

            <div class="detail-section">
              <div class="detail-section-title">知识点</div>
              <el-empty v-if="!knowledgePoints.length" description="暂无知识点" :image-size="100" />
              <el-table v-else :data="knowledgePoints" size="small" stripe>
                <el-table-column prop="name" label="知识点" min-width="180" />
                <el-table-column prop="description" label="说明" min-width="260" />
                <el-table-column prop="orderIndex" label="顺序" width="100" />
              </el-table>
            </div>
          </div>
        </el-dialog>

        <el-dialog v-model="classDetailVisible" title="班级详情" width="760px">
          <div v-loading="classDetailLoading" class="detail-panel" v-if="selectedClassDetail">
            <el-descriptions :column="2" border>
              <el-descriptions-item label="班级名称">{{ selectedClassDetail.clazz.name }}</el-descriptions-item>
              <el-descriptions-item label="班级编号">{{ selectedClassDetail.clazz.code || '-' }}</el-descriptions-item>
              <el-descriptions-item label="所属课程">{{ selectedClassDetail.course.name }}</el-descriptions-item>
              <el-descriptions-item label="课程编号">{{ selectedClassDetail.course.code || '-' }}</el-descriptions-item>
            </el-descriptions>

            <div class="detail-section">
              <div class="detail-section-title">授课教师</div>
              <el-tag
                v-for="teacher in selectedClassDetail.teachers"
                :key="teacher.id"
                class="detail-tag"
              >
                {{ teacher.realName || teacher.username }}
              </el-tag>
              <span v-if="!selectedClassDetail.teachers.length" class="empty-inline">暂无教师信息</span>
            </div>

            <div class="detail-section">
              <div class="detail-section-title">同班同学</div>
              <el-table :data="selectedClassDetail.classmates" size="small" stripe>
                <el-table-column prop="realName" label="姓名">
                  <template #default="scope">{{ scope.row.realName || '-' }}</template>
                </el-table-column>
                <el-table-column prop="username" label="用户名" />
                <el-table-column prop="role" label="角色" width="120" />
              </el-table>
            </div>
          </div>
        </el-dialog>

        <el-dialog v-model="classmatesVisible" title="同班同学" width="640px">
          <div v-loading="classmatesLoading">
            <el-table :data="classmates" size="small" stripe>
              <el-table-column prop="realName" label="姓名">
                <template #default="scope">{{ scope.row.realName || '-' }}</template>
              </el-table-column>
              <el-table-column prop="username" label="用户名" />
              <el-table-column prop="role" label="角色" width="120" />
            </el-table>
          </div>
        </el-dialog>

        <el-dialog v-model="classListVisible" :title="`选择班级 - ${selectedCourseForJoin?.name || ''}`" width="700px">
          <div v-loading="classListLoading">
            <el-table :data="searchableClasses" size="small" stripe>
              <el-table-column prop="name" label="班级名称" min-width="120" />
              <el-table-column prop="code" label="班级编号" width="100" />
              <el-table-column prop="studentCount" label="学生数" width="80" />
              <el-table-column label="状态" width="100">
                <template #default="scope">
                  <el-tag v-if="scope.row.isEnrolled" type="success" size="small">已加入</el-tag>
                  <el-tag v-else-if="scope.row.hasPendingRequest" type="warning" size="small">待审核</el-tag>
                  <el-tag v-else type="info" size="small">未加入</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="120" fixed="right">
                <template #default="scope">
                  <el-button
                    v-if="!scope.row.isEnrolled && !scope.row.hasPendingRequest"
                    size="small"
                    type="primary"
                    @click="submitJoinRequest(scope.row)"
                  >
                    申请加入
                  </el-button>
                  <span v-else-if="scope.row.isEnrolled" class="text-muted">已加入</span>
                  <span v-else class="text-muted">待审核</span>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-dialog>

        <!-- 课程仪表盘对话框 -->
        <el-dialog v-model="dashboardVisible" title="课程仪表盘" width="720px">
          <div v-loading="dashboardLoading">
            <template v-if="dashboardData">
              <div class="dashboard-stats-row">
                <el-card class="dashboard-stat-card" shadow="hover">
                  <div class="stat-icon blue">
                    <el-icon :size="24"><User /></el-icon>
                  </div>
                  <div class="stat-info">
                    <div class="stat-value">{{ dashboardData.totalStudents ?? '-' }}</div>
                    <div class="stat-label">总学生数</div>
                  </div>
                </el-card>
                <el-card class="dashboard-stat-card" shadow="hover">
                  <div class="stat-icon green">
                    <el-icon :size="24"><Trophy /></el-icon>
                  </div>
                  <div class="stat-info">
                    <div class="stat-value">{{ dashboardData.averageScore ?? '-' }}</div>
                    <div class="stat-label">平均分</div>
                  </div>
                </el-card>
                <el-card class="dashboard-stat-card" shadow="hover">
                  <div class="stat-icon orange">
                    <el-icon :size="24"><CircleCheck /></el-icon>
                  </div>
                  <div class="stat-info">
                    <div class="stat-value">{{ dashboardData.completionRate != null ? dashboardData.completionRate + '%' : '-' }}</div>
                    <div class="stat-label">完成率</div>
                  </div>
                </el-card>
              </div>

              <el-descriptions :column="2" border class="dashboard-descriptions">
                <el-descriptions-item label="课程名称">{{ dashboardData.courseName || '-' }}</el-descriptions-item>
                <el-descriptions-item label="考试数量">{{ dashboardData.examCount ?? '-' }}</el-descriptions-item>
                <el-descriptions-item label="作业数量">{{ dashboardData.homeworkCount ?? '-' }}</el-descriptions-item>
                <el-descriptions-item label="最高分">{{ dashboardData.highestScore ?? '-' }}</el-descriptions-item>
                <el-descriptions-item label="最低分">{{ dashboardData.lowestScore ?? '-' }}</el-descriptions-item>
                <el-descriptions-item label="班级数量">{{ dashboardData.classCount ?? '-' }}</el-descriptions-item>
              </el-descriptions>

              <div v-if="dashboardData.recentActivities && dashboardData.recentActivities.length" class="dashboard-activities">
                <div class="detail-section-title">最近活动</div>
                <el-timeline>
                  <el-timeline-item
                    v-for="(activity, index) in dashboardData.recentActivities"
                    :key="index"
                    :timestamp="formatDateTime(activity.time)"
                  >
                    <div>{{ activity.content || activity.description || '-' }}</div>
                  </el-timeline-item>
                </el-timeline>
              </div>
            </template>
            <el-empty v-else-if="!dashboardLoading" description="暂无仪表盘数据" :image-size="120" />
          </div>
        </el-dialog>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useUserStore } from '../store/user'
import { useExamStore } from '../store/exam'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { courseExtendedAPI, examAPI, studentAPI, homeworkAPI, classJoinAPI, notificationAPI } from '../api'
import {
  Reading, Timer, CircleCheck, Warning, InfoFilled, User,
  Document, Refresh, More, View, Clock, Calendar,
  TrendCharts, DocumentChecked, Trophy, Star, Edit, DocumentRemove, Notebook, MagicStick, Search, Plus, Check, Bell, DataBoard
} from '@element-plus/icons-vue'

const userStore = useUserStore()
const examStore = useExamStore()
const router = useRouter()

const activeTab = ref('exam')
const examFilter = ref('all')
const exams = ref([])
const results = ref([])

// 作业相关
const studentHomeworks = ref([])
const homeworksLoading = ref(false)

const scrollToHomeworks = () => {
  activeTab.value = 'homework'
}

const loadStudentHomeworks = async () => {
  homeworksLoading.value = true
  try {
    const response = await homeworkAPI.list()
    if (response && response.success) {
      studentHomeworks.value = response.data || []
    }
  } catch (error) {
    ElMessage.error('获取作业列表失败')
  } finally {
    homeworksLoading.value = false
  }
}

const isOverdue = (endAt) => {
  if (!endAt) return false
  const date = parseDate(endAt)
  if (!date || isNaN(date.getTime())) return false
  return date < new Date()
}

const getHomeworkStatus = (homework) => {
  if (homework.submittedAt || homework.finishedAt || homework.studentTotalScore != null) {
    return 'completed'
  }
  const now = new Date()
  const startAt = homework.startAt ? new Date(homework.startAt) : null
  const endAt = homework.endAt ? new Date(homework.endAt) : null

  if (startAt && now < startAt) {
    return 'not_started'
  }
  if (endAt && now > endAt) {
    return 'overdue'
  }
  return 'doing'
}

const doHomework = (homework) => {
  router.push(`/homework/${homework.id}`)
}

const viewHomeworkDetail = async (homework) => {
  try {
    const response = await homeworkAPI.getMyResult(homework.id)
    if (response && response.success && response.data) {
      ElMessage.success(`您的作业得分: ${response.data.totalScore ?? 0} 分`)
    } else {
      ElMessage.info('您还未提交作业')
    }
  } catch (error) {
    ElMessage.info('您还未提交作业')
  }
}
const courses = ref([])
const classes = ref([])
const studentLoading = ref(false)
const examsLoading = ref(false)
const resultsLoading = ref(false)
const examsSection = ref(null)
const resultsSection = ref(null)
const courseDetailVisible = ref(false)
const classDetailVisible = ref(false)
const classmatesVisible = ref(false)
const courseDetailLoading = ref(false)
const classDetailLoading = ref(false)
const classmatesLoading = ref(false)
const selectedCourseDetail = ref(null)
const selectedClassDetail = ref(null)
const classmates = ref([])
const courseOutlines = ref([])
const knowledgePoints = ref([])
const courseNotices = ref([])

// 课程仪表盘
const dashboardVisible = ref(false)
const dashboardLoading = ref(false)
const dashboardData = ref(null)

// 学生通知
const notifications = ref([])
const notificationsLoading = ref(false)

// 计算属性
const pendingExams = computed(() => exams.value.filter(e => e.published && !e.completed))
const completedExams = computed(() => exams.value.filter(e => e.completed && e.published))

const filteredExams = computed(() => {
  if (examFilter.value === 'pending') return pendingExams.value
  if (examFilter.value === 'completed') return completedExams.value
  return exams.value
})

const averageScore = computed(() => {
  if (results.value.length === 0) return 0
  const total = results.value.reduce((sum, r) => sum + r.score, 0)
  return Math.round(total / results.value.length)
})

const highestScore = computed(() => {
  if (results.value.length === 0) return 0
  return Math.max(...results.value.map(r => r.score))
})

const unreadNotificationCount = computed(() =>
  notifications.value.filter(n => !n.read).length
)

// 方法
const getExamStatusLabel = (exam) => {
  if (!exam.published) return '未发布'
  const now = new Date()
  const startAt = new Date(exam.startAt)
  const endAt = new Date(exam.endAt)
  if (now < startAt) return '未开始'
  if (now > endAt) return '已结束'
  return '进行中'
}

const getExamStatusType = (exam) => {
  if (!exam.published) return 'info'
  const now = new Date()
  const startAt = new Date(exam.startAt)
  const endAt = new Date(exam.endAt)
  if (now < startAt) return 'warning'
  if (now > endAt) return 'danger'
  return 'success'
}

const getScoreClass = (score, total) => {
  if (!total) return 'score-pass'
  const ratio = score / total
  if (ratio >= 0.9) return 'score-excellent'
  if (ratio >= 0.8) return 'score-good'
  if (ratio >= 0.6) return 'score-pass'
  return 'score-fail'
}

const getScoreColor = (score, total) => {
  if (!total) return 'var(--color-warning)'
  const ratio = score / total
  if (ratio >= 0.9) return 'var(--color-success)'
  if (ratio >= 0.8) return 'var(--color-primary)'
  if (ratio >= 0.6) return 'var(--color-warning)'
  return 'var(--color-danger)'
}

const formatDuration = (minutes) => {
  if (minutes < 60) return `${minutes}分钟`
  const hours = Math.floor(minutes / 60)
  const mins = minutes % 60
  return mins > 0 ? `${hours}小时${mins}分钟` : `${hours}小时`
}

const parseDate = (dateStr) => {
  if (!dateStr) return null
  try {
    if (Array.isArray(dateStr) && dateStr.length >= 3) {
      const [year, month, day, hour = 0, minute = 0, second = 0] = dateStr
      return new Date(year, month - 1, day, hour, minute, second)
    } else if (typeof dateStr === 'string' && dateStr.includes('T') && !dateStr.includes('Z')) {
      return new Date(dateStr.replace(' ', 'T'))
    } else {
      return new Date(dateStr)
    }
  } catch (e) {
    return null
  }
}

const formatDate = (dateStr) => {
  const date = parseDate(dateStr)
  if (!date || isNaN(date.getTime())) return '-'
  return date.toLocaleDateString('zh-CN', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

const formatDateTime = (dateStr) => {
  const date = parseDate(dateStr)
  if (!date || isNaN(date.getTime())) return '-'
  return date.toLocaleString('zh-CN', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

const getNoticeType = (priority) => {
  if (priority === 'HIGH' || priority === 'URGENT') return 'danger'
  if (priority === 'IMPORTANT') return 'warning'
  return 'primary'
}

const loadExams = async () => {
  examsLoading.value = true
  try {
    const response = await examAPI.list()
    if (response && response.success && response.data) {
      exams.value = response.data
    } else {
      throw new Error(response?.message || 'API返回格式不正确')
    }
  } catch (error) {
    exams.value = []
    ElMessage.error('加载考试列表失败')
  } finally {
    examsLoading.value = false
  }
}

const loadResults = async () => {
  resultsLoading.value = true
  try {
    const response = await examAPI.getMyResults()
    // 后端返回结构：{ success, data: [...], message, code }
    // 响应拦截器在 success===false 时已 reject，所以这里只处理成功路径
    if (response && response.data) {
      const list = Array.isArray(response.data) ? response.data : []
      // 规范化字段：确保 score、totalScore、examId、examName、submitTime 都有值
      results.value = list.map(r => ({
        examId: r.examId,
        examName: r.examName || '(未知考试)',
        score: typeof r.score === 'number' ? r.score : 0,
        totalScore: typeof r.totalScore === 'number' ? r.totalScore : 0,
        submitTime: r.submitTime || r.createdAt || null
      })).filter(r => r.examId != null)
    } else {
      results.value = []
    }
  } catch (error) {
    results.value = []
    const msg = error?.message || '加载成绩列表失败'
    ElMessage.error(msg)
    console.error('[loadResults] 失败:', error)
  } finally {
    resultsLoading.value = false
  }
}

const loadStudentResources = async () => {
  studentLoading.value = true
  try {
    const [courseRes, classRes] = await Promise.all([
      studentAPI.getCourses(),
      studentAPI.getClasses()
    ])
    courses.value = courseRes?.data || []
    classes.value = classRes?.data || []
  } catch (error) {
    ElMessage.error(error.message || '加载课程班级信息失败')
  } finally {
    studentLoading.value = false
  }
}

const openCourseDetail = async (course) => {
  courseDetailVisible.value = true
  courseDetailLoading.value = true
  try {
    const [detailRes, outlineRes, pointRes, noticeRes] = await Promise.all([
      studentAPI.getCourseDetail(course.id),
      courseExtendedAPI.getOutlines(course.id),
      courseExtendedAPI.getKnowledgePoints(course.id),
      courseExtendedAPI.getNotices(course.id)
    ])
    selectedCourseDetail.value = detailRes?.data || null
    courseOutlines.value = outlineRes?.data || []
    knowledgePoints.value = pointRes?.data || []
    courseNotices.value = noticeRes?.data || []
  } catch (error) {
    ElMessage.error(error.message || '加载课程详情失败')
    courseDetailVisible.value = false
  } finally {
    courseDetailLoading.value = false
  }
}

const openClassDetail = async (clazz) => {
  classDetailVisible.value = true
  classDetailLoading.value = true
  try {
    const response = await studentAPI.getClassDetail(clazz.id)
    selectedClassDetail.value = response?.data || null
  } catch (error) {
    ElMessage.error(error.message || '加载班级详情失败')
    classDetailVisible.value = false
  } finally {
    classDetailLoading.value = false
  }
}

const openClassmates = async (clazz) => {
  classmatesVisible.value = true
  classmatesLoading.value = true
  try {
    const response = await studentAPI.getClassmates(clazz.id)
    classmates.value = response?.data || []
  } catch (error) {
    ElMessage.error(error.message || '加载同班同学失败')
    classmatesVisible.value = false
  } finally {
    classmatesLoading.value = false
  }
}

const markNoticeRead = async (noticeId) => {
  try {
    await courseExtendedAPI.markNoticeRead(noticeId)
    const notice = courseNotices.value.find(n => n.id === noticeId)
    if (notice) notice.read = true
    ElMessage.success('已标记为已读')
  } catch (error) {
    ElMessage.error(error.message || '标记已读失败')
  }
}

// 课程仪表盘
const openCourseDashboard = async (courseId) => {
  dashboardVisible.value = true
  dashboardLoading.value = true
  dashboardData.value = null
  try {
    const response = await studentAPI.getCourseDashboard(courseId)
    dashboardData.value = response?.data || null
  } catch (error) {
    ElMessage.error(error.message || '加载课程仪表盘失败')
    dashboardVisible.value = false
  } finally {
    dashboardLoading.value = false
  }
}

// 学生通知
const loadNotifications = async () => {
  notificationsLoading.value = true
  try {
    // 并行获取课程公告和系统消息通知
    const [courseRes, msgRes] = await Promise.allSettled([
      studentAPI.getNotifications(),
      notificationAPI.getMessages()
    ])

    const courseNotifications = (courseRes.status === 'fulfilled' && courseRes.value?.data) || []
    const systemMessages = (msgRes.status === 'fulfilled' && msgRes.value?.data) || []

    // 合并两种通知，统一字段名 (title/content/read/createdAt)
    const merged = [
      ...courseNotifications.map(n => ({
        id: 'course_' + n.id,
        title: n.title,
        content: n.content,
        read: n.read,
        createdAt: n.publishAt || n.createdAt,
        type: 'COURSE'
      })),
      ...systemMessages.map(n => ({
        id: 'msg_' + n.id,
        title: n.title,
        content: n.content,
        read: n.isRead === 1 || n.read,
        createdAt: n.createdAt,
        type: n.type || 'SYSTEM'
      }))
    ]

    // 按创建时间倒序
    merged.sort((a, b) => {
      const ta = a.createdAt ? new Date(a.createdAt).getTime() : 0
      const tb = b.createdAt ? new Date(b.createdAt).getTime() : 0
      return tb - ta
    })

    notifications.value = merged
  } catch (error) {
    console.error('加载通知失败', error)
    notifications.value = []
  } finally {
    notificationsLoading.value = false
  }
}

const markNotificationRead = async (notification) => {
  try {
    await notificationAPI.markAsRead(notification.id)
    notification.read = true
    ElMessage.success('已标记为已读')
  } catch (error) {
    ElMessage.error(error.message || '标记已读失败')
  }
}

const markAllNotificationsRead = async () => {
  try {
    await notificationAPI.markAllAsRead()
    notifications.value.forEach(n => { n.read = true })
    ElMessage.success('已全部标记为已读')
  } catch (error) {
    ElMessage.error(error.message || '标记全部已读失败')
  }
}

const getNotificationTypeTag = (type) => {
  const map = {
    'SYSTEM': 'info',
    'EXAM': 'primary',
    'HOMEWORK': 'warning',
    'COURSE': 'success',
    'ANNOUNCEMENT': 'danger'
  }
  return map[type] || 'info'
}

const getNotificationTypeLabel = (type) => {
  const map = {
    'SYSTEM': '系统',
    'EXAM': '考试',
    'HOMEWORK': '作业',
    'COURSE': '课程',
    'ANNOUNCEMENT': '公告'
  }
  return map[type] || type || '通知'
}

const enterExam = async (exam) => {
  try {
    await examStore.getExamPaper(exam.id)
    router.push(`/exam/${exam.id}`)
  } catch (error) {
    let errorMsg = '进入考试失败'
    if (error && typeof error === 'object') {
      if (error.data?.message) {
        errorMsg = error.data.message
      } else if (error.originalError?.response?.data?.message) {
        errorMsg = error.originalError.response.data.message
      } else if (error.message) {
        errorMsg = error.message
      } else if (examStore.error) {
        errorMsg = examStore.error
      }
    } else if (typeof error === 'string') {
      errorMsg = error
    }
    ElMessage.error(errorMsg)
  }
}

const viewExamDetail = (exam) => {
  ElMessage.info(`考试: ${exam.name}`)
}

const viewExamResult = (exam) => {
  router.push(`/exam/${exam.id}/result`)
}

const viewResultDetail = (result) => {
  router.push(`/exam/${result.examId}/result`)
}

const goToPractice = () => {
  router.push('/practice')
}

const goToWrongQuestions = () => {
  router.push('/wrong-questions')
}

const goToAnalytics = () => {
  router.push('/analytics')
}

const goToRecommendations = () => {
  router.push('/recommendations')
}

const goToCourses = () => {
  activeTab.value = 'course'
  if (!courses.value.length && !classes.value.length) {
    loadStudentResources()
  }
}

const scrollToExams = () => {
  activeTab.value = 'exam'
  setTimeout(() => {
    examsSection.value?.scrollIntoView({ behavior: 'smooth' })
  }, 100)
}

const scrollToResults = () => {
  activeTab.value = 'result'
  setTimeout(() => {
    resultsSection.value?.scrollIntoView({ behavior: 'smooth' })
  }, 100)
}

const joinSearchKeyword = ref('')
const joinSearchLoading = ref(false)
const joinSearchType = ref('course')
const publishedCourses = ref([])
const searchableClasses = ref([])
const myJoinRequests = ref([])
const myRequestsLoading = ref(false)
const classListVisible = ref(false)
const classListLoading = ref(false)
const selectedCourseForJoin = ref(null)

const pendingRequestCount = computed(() => 
  myJoinRequests.value.filter(r => r.status === 'PENDING').length
)

const handleJoinSearch = () => {
  if (joinSearchType.value === 'course') {
    searchPublishedCourses()
  } else {
    searchClassesDirectly()
  }
}

const searchPublishedCourses = async () => {
  joinSearchLoading.value = true
  try {
    const response = await classJoinAPI.searchPublishedCourses(joinSearchKeyword.value)
    if (response && response.success) {
      publishedCourses.value = response.records || []
    }
  } catch (error) {
    ElMessage.error('搜索课程失败')
  } finally {
    joinSearchLoading.value = false
  }
}

const searchClassesDirectly = async () => {
  joinSearchLoading.value = true
  try {
    const response = await classJoinAPI.searchClasses(joinSearchKeyword.value)
    if (response && response.success) {
      searchableClasses.value = response.data || []
    }
  } catch (error) {
    ElMessage.error('搜索班级失败')
  } finally {
    joinSearchLoading.value = false
  }
}

const viewCourseClasses = async (course) => {
  selectedCourseForJoin.value = course
  classListVisible.value = true
  classListLoading.value = true
  try {
    const response = await classJoinAPI.getClassesByCourse(course.id)
    if (response && response.success) {
      searchableClasses.value = response.data || []
    }
  } catch (error) {
    ElMessage.error('获取班级列表失败')
  } finally {
    classListLoading.value = false
  }
}

const submitJoinRequest = async (classItem) => {
  try {
    await classJoinAPI.submitJoinRequest(classItem.id, '')
    ElMessage.success('申请已提交，请等待审核')
    if (selectedCourseForJoin.value) {
      viewCourseClasses(selectedCourseForJoin.value)
    } else {
      searchClassesDirectly()
    }
    loadMyJoinRequests()
  } catch (error) {
    ElMessage.error(error.data?.message || '提交申请失败')
  }
}

const loadMyJoinRequests = async () => {
  myRequestsLoading.value = true
  try {
    const response = await classJoinAPI.getMyJoinRequests()
    if (response && response.success) {
      myJoinRequests.value = response.records || []
    }
  } catch (error) {
    ElMessage.error('获取申请记录失败')
  } finally {
    myRequestsLoading.value = false
  }
}

onMounted(() => {
  if (userStore.isLoggedIn && userStore.userRole === 'STUDENT') {
    loadStudentResources()
    loadExams()
    loadResults()
    loadStudentHomeworks()
    loadMyJoinRequests()
    loadNotifications()
  }
})
</script>

<style scoped>
.student-view {
  min-height: 100vh;
  background: var(--gradient-page-bg);
}

/* 页面头部 */
.page-header {
  background: var(--gradient-header);
  padding: var(--spacing-10) var(--spacing-5);
  color: var(--color-bg-primary);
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
  font-size: var(--font-size-3xl);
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
  background: var(--color-success-light-9);
  color: var(--color-success);
}

/* 页面内容 */
.page-content {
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
  overflow: hidden;
}

.action-card:hover {
  transform: translateY(-4px);
  box-shadow: var(--shadow-lg);
}

.practice-card {
  border-top: 4px solid var(--color-success);
}

.exam-action-card {
  border-top: 4px solid var(--color-primary);
}

.result-card {
  border-top: 4px solid var(--color-warning);
}

.wrong-question-card {
  border-top: 4px solid var(--color-danger);
}

.analytics-card {
  border-top: 4px solid var(--color-accent);
}

.course-card {
  border-top: 4px solid var(--color-accent);
}

.homework-card {
  border-top: 4px solid var(--color-warning);
}

.recommendation-card {
  border-top: 4px solid var(--color-cyan);
}

.text-danger {
  color: var(--color-danger);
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
  transition: transform var(--transition-base);
}

.action-card:hover .action-icon {
  transform: scale(1.08);
}

.icon-bg-success {
  background: linear-gradient(135deg, var(--color-success-light-9) 0%, var(--color-success-light-7) 100%);
}

.icon-bg-primary {
  background: linear-gradient(135deg, var(--color-primary-light-9) 0%, var(--color-primary-light-7) 100%);
}

.icon-bg-warning {
  background: linear-gradient(135deg, var(--color-warning-light-9) 0%, var(--color-warning-light-7) 100%);
}

.icon-bg-danger {
  background: linear-gradient(135deg, var(--color-danger-light-9) 0%, var(--color-danger-light-7) 100%);
}

.icon-bg-purple {
  background: linear-gradient(135deg, var(--color-accent-light-9) 0%, var(--color-accent-light-7) 100%);
}

.icon-bg-deep-purple {
  background: linear-gradient(135deg, var(--color-accent-light-7) 0%, var(--color-accent-light-5) 100%);
}

.icon-primary { color: var(--color-primary); }
.icon-success { color: var(--color-success); }
.icon-warning { color: var(--color-warning); }
.icon-danger { color: var(--color-danger); }
.icon-info { color: var(--color-info); }
.icon-purple { color: var(--color-accent); }
.icon-deep-purple { color: var(--color-accent); }

.action-info h3 {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin: 0 0 var(--spacing-1) 0;
}

.action-info p {
  font-size: var(--font-size-base);
  color: var(--color-text-secondary);
  margin: 0 0 var(--spacing-2) 0;
}

/* Gradient tag classes */
.tag-gradient-purple {
  background: var(--gradient-primary);
  border: none;
}

.tag-gradient-deep-purple {
  background: var(--gradient-primary-dark);
  border: none;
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
  box-shadow: var(--shadow-lg);
}

.custom-tabs :deep(.el-tabs__header) {
  margin: 0;
  background: var(--color-bg-secondary);
}

.custom-tabs :deep(.el-tabs__nav-wrap) {
  padding: 0 var(--spacing-5);
}

.tab-label {
  display: flex;
  align-items: center;
  gap: 6px;
}

/* Tab fade transition */
.tab-content {
  padding: var(--spacing-6);
}

.tab-fade {
  animation: tabFadeIn var(--transition-base);
}

@keyframes tabFadeIn {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.student-resource-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: var(--spacing-5);
}

.resource-card {
  border-radius: var(--radius-lg);
}

.resource-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.resource-list {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-4);
}

.resource-item {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--spacing-4);
  padding: var(--spacing-4);
  border: 1px solid var(--color-border-lighter);
  border-radius: var(--radius-md);
  background: var(--color-bg-secondary);
  transition: all var(--transition-base);
}

.resource-item:hover {
  border-color: var(--color-primary);
  box-shadow: var(--shadow-primary);
}

.resource-main {
  flex: 1;
}

.resource-title {
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin-bottom: var(--spacing-2);
}

.resource-meta {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-1);
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
}

.resource-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
}

.detail-panel {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-5);
}

.detail-section {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-3);
}

.detail-section-title {
  font-size: 15px;
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.detail-tag {
  margin-right: var(--spacing-2);
  margin-bottom: var(--spacing-2);
}

.empty-inline {
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.notice-item {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 4px 0 12px;
}

.notice-header {
  display: flex;
  justify-content: space-between;
  gap: var(--spacing-4);
}

.notice-title {
  font-size: 15px;
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.notice-meta {
  display: flex;
  gap: var(--spacing-2);
  margin-top: 6px;
}

.notice-content {
  font-size: var(--font-size-base);
  line-height: var(--line-height-relaxed);
  color: var(--color-text-regular);
  white-space: pre-wrap;
}

.outline-meta {
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  margin-bottom: var(--spacing-2);
}

.outline-content {
  font-size: var(--font-size-base);
  line-height: var(--line-height-relaxed);
  color: var(--color-text-regular);
  white-space: pre-wrap;
}

/* 工具栏 */
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-5);
}

.toolbar-search {
  display: flex;
  align-items: center;
  gap: 0;
  flex-wrap: wrap;
}

.search-radio {
  margin-right: var(--spacing-4);
}

.search-input {
  width: 300px;
}

.section-title {
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

/* 考试卡片网格 */
.exam-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: var(--spacing-5);
}

.exam-card {
  border-radius: var(--radius-lg);
  transition: all var(--transition-base);
  border: 1px solid var(--color-border);
}

.exam-card:hover {
  transform: translateY(-4px);
  box-shadow: var(--shadow-lg);
}

.exam-completed {
  opacity: 0.8;
}

.exam-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-4);
}

.exam-body {
  margin-bottom: var(--spacing-4);
}

.exam-title {
  font-size: var(--font-size-lg);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  margin: 0 0 var(--spacing-2) 0;
}

.exam-desc {
  font-size: var(--font-size-base);
  color: var(--color-text-regular);
  margin: 0 0 var(--spacing-4) 0;
  line-height: var(--line-height-normal);
}

.exam-meta {
  display: flex;
  gap: var(--spacing-4);
}

.meta-item {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.exam-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: var(--spacing-4);
  border-top: 1px solid var(--color-border);
}

.exam-score {
  display: flex;
  flex-direction: column;
}

.score-label {
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
}

.score-value {
  font-size: var(--font-size-xl);
  font-weight: var(--font-weight-bold);
}

.score-excellent { color: var(--color-success); }
.score-good { color: var(--color-primary); }
.score-pass { color: var(--color-warning); }
.score-fail { color: var(--color-danger); }

/* 统计卡片 */
.stats-row {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: var(--spacing-4);
  margin-bottom: var(--spacing-6);
}

/* 仪表盘统计卡片 */
.dashboard-stats-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--spacing-4);
}

.dashboard-stat-card {
  border-radius: var(--radius-lg);
}

.dashboard-stat-card :deep(.el-card__body) {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
  padding: var(--spacing-5);
}

.stat-card {
  border-radius: var(--radius-lg);
  transition: all var(--transition-base);
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-md);
}

.stat-card :deep(.el-card__body) {
  display: flex;
  align-items: center;
  gap: var(--spacing-4);
  padding: var(--spacing-5);
}

.stat-icon {
  width: var(--spacing-12);
  height: var(--spacing-12);
  border-radius: var(--radius-lg);
  display: flex;
  align-items: center;
  justify-content: center;
}

.stat-icon.blue {
  background: linear-gradient(135deg, var(--color-primary-light-9) 0%, var(--color-primary-light-7) 100%);
  color: var(--color-primary);
}

.stat-icon.green {
  background: linear-gradient(135deg, var(--color-success-light-9) 0%, var(--color-success-light-7) 100%);
  color: var(--color-success);
}

.stat-icon.orange {
  background: linear-gradient(135deg, var(--color-warning-light-9) 0%, var(--color-warning-light-7) 100%);
  color: var(--color-warning);
}

.stat-icon.purple {
  background: linear-gradient(135deg, var(--color-accent-light-9) 0%, var(--color-accent-light-7) 100%);
  color: var(--color-accent);
}

.stat-icon.cyan {
  background: linear-gradient(135deg, var(--color-cyan-light-9) 0%, var(--color-primary-light-7) 100%);
  color: var(--color-cyan);
}

.stat-value {
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-bold);
  color: var(--color-text-primary);
}

.stat-label {
  font-size: var(--font-size-sm);
  color: var(--color-text-regular);
}

/* 成绩表格 */
.results-card {
  border-radius: var(--radius-lg);
}

.exam-name-cell {
  display: flex;
  align-items: center;
  gap: var(--spacing-2);
}

.score-cell {
  display: flex;
  align-items: center;
  gap: var(--spacing-3);
}

.score-progress {
  width: 100px;
}

.score-text {
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
  min-width: 60px;
}

.time-cell {
  display: flex;
  align-items: center;
  gap: var(--spacing-1);
  color: var(--color-text-regular);
  font-size: var(--font-size-sm);
}

/* Full-width table class */
.full-width-table {
  width: 100%;
}

/* Notification table styles */
.notification-title-cell {
  display: flex;
  align-items: center;
  gap: 6px;
}

.notification-title-read {
  font-weight: var(--font-weight-normal);
}

.notification-title-unread {
  font-weight: var(--font-weight-semibold);
}

/* Detail dialog actions */
.detail-dialog-actions {
  margin-bottom: var(--spacing-4);
  text-align: right;
}

/* Dashboard descriptions */
.dashboard-descriptions {
  margin-top: var(--spacing-5);
}

/* Dashboard activities */
.dashboard-activities {
  margin-top: var(--spacing-5);
}

/* Table card hover */
.table-card {
  border-radius: var(--radius-lg);
  transition: box-shadow var(--transition-base);
}

.table-card:hover {
  box-shadow: var(--shadow-md);
}

/* Homework card row hover */
:deep(.el-table__row) {
  transition: background-color var(--transition-fast);
}

/* 响应式 */
@media (max-width: 768px) {
  .header-content {
    flex-direction: column;
    gap: var(--spacing-5);
    text-align: center;
  }

  .exam-grid {
    grid-template-columns: 1fr;
  }

  .student-resource-grid {
    grid-template-columns: 1fr;
  }

  .stats-row {
    grid-template-columns: 1fr;
  }

  .dashboard-stats-row {
    grid-template-columns: 1fr;
  }

  .toolbar {
    flex-direction: column;
    gap: var(--spacing-3);
    align-items: flex-start;
  }

  .toolbar-search {
    flex-direction: column;
    align-items: flex-start;
  }

  .search-input {
    width: 100%;
  }

  .resource-item {
    flex-direction: column;
  }

  .resource-actions {
    align-items: flex-start;
  }
}
</style>
