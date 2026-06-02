import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/',
    name: 'Home',
    component: () => import('../views/HomeView.vue')
  },
  {
    path: '/student',
    name: 'Student',
    component: () => import('../views/StudentView.vue')
  },
  {
    path: '/practice',
    name: 'Practice',
    component: () => import('../views/PracticeView.vue')
  },
  {
    path: '/exam/:examId',
    name: 'ExamTaking',
    component: () => import('../views/ExamTakingView.vue')
  },
  {
    path: '/exam/:examId/result',
    name: 'ExamResult',
    component: () => import('../views/ExamResultView.vue')
  },
  {
    path: '/teacher',
    name: 'Teacher',
    component: () => import('../views/TeacherView.vue')
  },
  {
    path: '/admin',
    name: 'Admin',
    component: () => import('../views/AdminView.vue')
  },
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/LoginView.vue')
  },
  {
    path: '/wrong-questions',
    name: 'WrongQuestions',
    component: () => import('../views/WrongQuestionView.vue')
  },
  {
    path: '/wrong-questions/practice',
    name: 'WrongQuestionPractice',
    component: () => import('../views/WrongQuestionPracticeView.vue')
  },
  {
    path: '/analytics',
    name: 'Analytics',
    component: () => import('../views/AnalyticsView.vue')
  },
  {
    path: '/teacher/analytics',
    name: 'TeacherAnalytics',
    component: () => import('../views/TeacherAnalyticsView.vue')
  },
  {
    path: '/notifications',
    name: 'Notifications',
    component: () => import('../views/NotificationPage.vue')
  },
  {
    path: '/exam/:examId/monitoring',
    name: 'ExamMonitoring',
    component: () => import('../views/ExamMonitoringView.vue')
  },
  {
    path: '/homework/:homeworkId',
    name: 'HomeworkDoing',
    component: () => import('../views/HomeworkDoingView.vue')
  },
  {
    path: '/teacher/similarity',
    name: 'CodeSimilarity',
    component: () => import('../views/CodeSimilarityView.vue')
  },
  {
    path: '/recommendations',
    name: 'Recommendations',
    component: () => import('../views/RecommendationView.vue')
  },
  {
    path: '/shared-questions',
    name: 'SharedQuestions',
    component: () => import('../views/SharedQuestionView.vue')
  },
  {
    path: '/join-class',
    name: 'JoinClass',
    component: () => import('../views/JoinClassView.vue')
  },
  {
    path: '/export-center',
    name: 'ExportCenter',
    component: () => import('../views/ExportCenterView.vue')
  },
  {
    path: '/profile',
    name: 'Profile',
    component: () => import('../views/ProfileView.vue')
  },
  {
    path: '/favorites',
    name: 'Favorites',
    component: () => import('../views/FavoriteQuestionsView.vue')
  },
  {
    path: '/backup-manage',
    name: 'BackupManage',
    component: () => import('../views/BackupManageView.vue')
  },
  {
    path: '/system-config',
    name: 'SystemConfig',
    component: () => import('../views/SystemConfigView.vue')
  },
  {
    path: '/audit-logs',
    name: 'AuditLogs',
    component: () => import('../views/AuditLogView.vue')
  },
  {
    path: '/permissions',
    name: 'Permissions',
    component: () => import('../views/PermissionManageView.vue')
  },
  {
    path: '/login-logs',
    name: 'LoginLogs',
    component: () => import('../views/LoginLogView.vue')
  },
  {
    path: '/debug',
    name: 'Debug',
    component: () => import('../views/DebugView.vue')
  },
  {
    path: '/forgot-password',
    name: 'ForgotPassword',
    component: () => import('../views/ForgotPasswordView.vue')
  },
  {
    path: '/practice-paper',
    name: 'PracticePaper',
    component: () => import('../views/PracticePaperView.vue')
  },
  {
    path: '/group-stats',
    name: 'GroupStats',
    component: () => import('../views/GroupStatsView.vue')
  },
  {
    path: '/course-outline',
    name: 'CourseOutline',
    component: () => import('../views/CourseOutlineView.vue')
  },
  {
    path: '/database-maintenance',
    name: 'DatabaseMaintenance',
    component: () => import('../views/DatabaseMaintenanceView.vue')
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('../views/NotFoundView.vue')
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('token')
  const role = localStorage.getItem('role')

  // 不需要登录的页面
  const publicPages = ['Home', 'Login', 'ForgotPassword']
  if (publicPages.includes(to.name)) {
    next()
    return
  }

  // 需要登录的页面
  if (!token) {
    next({ name: 'Login', query: { redirect: to.fullPath } })
    return
  }

  // 角色权限检查
  const teacherPages = ['Teacher', 'TeacherAnalytics', 'ExamMonitoring', 'CodeSimilarity', 'SharedQuestions', 'ExportCenter', 'GroupStats', 'CourseOutline']
  if (teacherPages.includes(to.name) && role !== 'TEACHER' && role !== 'SUPER_ADMIN') {
    next({ name: 'Home' })
    return
  }

  const adminPages = ['Admin', 'BackupManage', 'SystemConfig', 'AuditLogs', 'Permissions', 'LoginLogs', 'DatabaseMaintenance']
  if (adminPages.includes(to.name) && role !== 'SUPER_ADMIN' && role !== 'ADMIN') {
    next({ name: 'Home' })
    return
  }

  // 学生专属页面权限检查
  const studentPages = ['Practice', 'ExamTaking', 'ExamResult', 'Student', 'WrongQuestions', 'WrongQuestionPractice', 'Analytics', 'HomeworkDoing', 'Recommendations', 'JoinClass', 'Favorites', 'Debug', 'PracticePaper']
  if (studentPages.includes(to.name) && role !== 'STUDENT' && role !== 'SUPER_ADMIN') {
    next({ name: 'Home' })
    return
  }

  next()
})

export default router
