import axios from 'axios'
import { resetActivityFromInterceptor } from '../composables/useSessionTimeout'

// 创建axios实例
const api = axios.create({
  baseURL: import.meta.env.DEV ? '' : (import.meta.env.VITE_API_BASE_URL || ''),
  timeout: 30000
})

// 请求拦截器
api.interceptors.request.use(
  config => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers = config.headers || {}
      config.headers.Authorization = `Bearer ${token}`
    }
    // 每次API调用重置会话活动计时器
    resetActivityFromInterceptor()
    return config
  },
  error => {
    return Promise.reject(error)
  }
)

// 响应拦截器
api.interceptors.response.use(
  response => {
    const data = response.data
    if (data && data.success === false) {
      const err = new Error(data.message || '请求失败')
      err.code = data.code
      return Promise.reject(err)
    }
    return data
  },
  error => {
    console.error('API请求失败:', error.response?.status, error.response?.data || error.message)
    
    if (error.response) {
      // 处理401未授权（token过期）
      if (error.response.status === 401) {
        localStorage.removeItem('token')
        localStorage.removeItem('role')
        if (window.location.pathname !== '/login') {
          window.location.href = '/login?session=expired'
        }
      }
      // 处理403权限不足
      if (error.response.status === 403) {
        // 403错误由各组件自行处理提示
      }
      // 直接把原始错误传出去，不包装
      const data = error.response.data
      const message = (data && data.message) ? data.message : '请求失败'
      const err = new Error(message)
      err.status = error.response.status
      err.data = data
      err.originalError = error
      return Promise.reject(err)
    } else if (error.request) {
      const isTimeout = error.code === 'ECONNABORTED'
      const err = new Error(isTimeout ? '请求超时，请稍后重试' : '网络连接失败，请检查网络后重试')
      err.code = isTimeout ? 'TIMEOUT' : 'NETWORK_ERROR'
      return Promise.reject(err)
    }
    return Promise.reject(error)
  }
)

// API请求封装
export const authAPI = {
  login: (data) => api.post('/api/auth/login', data),
  register: (data) => api.post('/api/auth/register', data),
  forgotPassword: (data) => api.post('/api/auth/forgot-password', data),
  resetPassword: (data) => api.post('/api/auth/reset-password', data),
  logout: () => api.post('/api/auth/logout')
}

export const userAPI = {
  getMe: () => api.get('/api/users/me'),
  updateMe: (data) => api.put('/api/users/me', data),
  changePassword: (data) => api.put('/api/users/me/password', data),
  uploadAvatar: (dataUrl) => api.put('/api/users/me/avatar', { dataUrl }),
  removeAvatar: () => api.delete('/api/users/me/avatar'),
  getPreferences: () => api.get('/api/users/me/preferences'),
  updatePreferences: (data) => api.put('/api/users/me/preferences', data),
  getPrivacy: () => api.get('/api/users/me/privacy'),
  updatePrivacy: (data) => api.put('/api/users/me/privacy', data),
  getLoginHistory: (limit = 20) => api.get('/api/users/me/login-history', { params: { limit } }),
  kickoutOtherDevices: () => api.post('/api/users/me/kickout-others')
}

export const examAPI = {
  list: () => api.get('/api/exams'),
  page: (params = {}) => api.get('/api/exams/page', { params }),
  create: (data) => api.post('/api/exams', data),
  update: (id, data) => api.put(`/api/exams/${id}`, data),
  delete: (id) => api.delete(`/api/exams/${id}`),
  get: (id) => api.get(`/api/exams/${id}`),
  preview: (id) => api.get(`/api/exams/${id}/preview`),
  publish: (id) => api.post(`/api/exams/${id}/publish`),
  unpublish: (id) => api.post(`/api/exams/${id}/unpublish`),
  forceEnd: (id) => api.post(`/api/exams/${id}/force-end`),
  reopen: (id, data) => api.post(`/api/exams/${id}/reopen`, data),
  pause: (id) => api.post(`/api/exams/${id}/pause`),
  resume: (id) => api.post(`/api/exams/${id}/resume`),
  copy: (id) => api.post(`/api/exams/${id}/copy`),
  setExamQuestions: (id, data) => api.put(`/api/exams/${id}/questions`, data),
  setExamStudents: (id, data) => api.put(`/api/exams/${id}/students`, data),
  getExamStudents: (id) => api.get(`/api/exams/${id}/students`),
  searchStudents: (keyword) => api.get('/api/admin/users/search', { params: { keyword } }),
  getStudentsByIds: (ids) => api.post('/api/admin/users/by-ids', { ids }),
  getMyResults: () => api.get('/api/exams/my-results'),
  getMyResultsPage: (params = {}) => api.get('/api/exams/my-results/page', { params }),
  setExamClasses: (examId, classIds) => api.put(`/api/exams/${examId}/classes`, classIds),
  getExamClasses: (examId) => api.get(`/api/exams/${examId}/classes`)
}

export const examTakingAPI = {
  getPaper: (examId) => api.post(`/api/exams/${examId}/enter`),
  submit: (examId, data) => api.post(`/api/exams/${examId}/submit`, data),
  run: (examId, data) => api.post(`/api/exams/${examId}/run`, data),
  saveDraft: (examId, questionId, data) => api.put(`/api/exams/${examId}/drafts/${questionId}`, data),
  getDrafts: (examId) => api.get(`/api/exams/${examId}/drafts`),
  getDraft: (examId, questionId) => api.get(`/api/exams/${examId}/drafts/${questionId}`),
  finish: (examId) => api.post(`/api/exams/${examId}/finish`),
  getResult: (examId) => api.get(`/api/exams/${examId}/result`),
  listSubmissions: (examId) => api.get(`/api/exams/${examId}/submissions`),
  reportViolation: (data) => api.post('/api/exams/report-violation', data),
  getIncidents: (examId) => api.get(`/api/exams/${examId}/incidents`)
}

export const questionAPI = {
  list: () => api.get('/api/questions'),
  page: (params = {}) => api.get('/api/questions/page', { params }),
  create: (data) => api.post('/api/questions', data),
  update: (id, data) => api.put(`/api/questions/${id}`, data),
  delete: (id) => api.delete(`/api/questions/${id}`),
  get: (id) => api.get(`/api/questions/${id}`),
  listTestCases: (id) => api.get(`/api/questions/${id}/testcases`),
  listPublicTestCases: (id) => api.get(`/api/questions/${id}/public-testcases`),
  updateTestCases: (id, data) => api.put(`/api/questions/${id}/testcases`, data),
  batchImport: (data) => api.post('/api/questions/import-json', data),
  importFile: (file) => {
    const formData = new FormData()
    formData.append('file', file)
    return api.post('/api/questions/import-file', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },
  importExtendedJson: (data) => api.post('/api/questions/import-extended-json', data),
  search: (params = {}) => api.get('/api/questions/search', { params }),
  publish: (id) => api.post(`/api/questions/${id}/publish`),
  unpublish: (id) => api.post(`/api/questions/${id}/unpublish`),
  updateExplanation: (id, data) => api.put(`/api/questions/${id}/explanation`, data),
  share: (id, data) => api.post(`/api/questions/${id}/share-to-user`, data),
  unshare: (id) => api.delete(`/api/questions/${id}/share`),
  unshareFromUser: (id, targetUserId, permissionType) => api.delete(`/api/questions/${id}/share/${targetUserId}/${permissionType}`),
  listShared: (params = {}) => api.get('/api/questions/shared', { params }),
  listMyShared: () => api.get('/api/questions/shared/my'),
  favorite: (id) => api.post(`/api/questions/${id}/favorite`),
  unfavorite: (id) => api.delete(`/api/questions/${id}/favorite`),
  isFavorited: (id) => api.get(`/api/questions/${id}/favorite`),
  listFavorites: () => api.get('/api/questions/favorites'),
  listSolutions: (id) => api.get(`/api/questions/${id}/solutions`),
  addSolution: (id, data) => api.post(`/api/questions/${id}/solutions`, data),
  updateSolution: (id, solutionId, data) => api.put(`/api/questions/solutions/${solutionId}`, data),
  deleteSolution: (id, solutionId) => api.delete(`/api/questions/solutions/${solutionId}`),
  setPrimarySolution: (id, solutionId) => api.put(`/api/questions/solutions/${solutionId}/primary`),
  exportExcel: (questionIds) => api.post('/api/questions/export', questionIds, { responseType: 'blob' }),
  batchDelete: (ids) => api.delete('/api/questions/batch', { data: ids }),
  batchPublish: (ids) => api.put('/api/questions/batch/publish', ids),
  batchUnpublish: (ids) => api.put('/api/questions/batch/unpublish', ids),
  batchUpdate: (data) => api.put('/api/questions/batch/update', data),
  bulkImport: (data) => api.post('/api/questions/bulk-import', data)
}

export const practiceAPI = {
  // 获取题目列表（支持筛选）
  listQuestions: (params = {}) => api.get('/api/practice/questions', { params }),
  // 分页获取题目列表
  listQuestionsPage: (params = {}) => api.get('/api/practice/questions/page', { params }),
  // 获取练习统计
  getStatistics: () => api.get('/api/practice/questions/statistics'),
  // 获取题目详情
  getQuestion: (id) => api.get(`/api/practice/questions/${id}`),
  // 运行代码
  runCode: (data) => api.post('/api/practice/run', data),
  // 提交代码
  submitCode: (data) => api.post('/api/practice/submit', data),
  // 提交选择题答案
  submitChoice: (data) => api.post('/api/practice/submit-choice', data),
  // 获取提交记录
  getSubmissions: (questionId) => api.get(`/api/practice/submissions`, { params: { questionId } }),
  // 分页获取提交记录
  getSubmissionsPage: (params = {}) => api.get('/api/practice/submissions/page', { params }),
  // 标记题目完成
  markCompleted: (questionId) => api.post(`/api/practice/questions/${questionId}/complete`),
  // 取消完成标记
  unmarkCompleted: (questionId) => api.delete(`/api/practice/questions/${questionId}/complete`),
  // 获取完成状态
  getCompletedQuestions: () => api.get('/api/practice/completed'),
  // 草稿相关
  saveDraft: (questionId, data) => api.put(`/api/practice/drafts/${questionId}`, data),
  getDraft: (questionId) => api.get(`/api/practice/drafts/${questionId}`),
  listDrafts: () => api.get('/api/practice/drafts'),
  deleteDraft: (questionId) => api.delete(`/api/practice/drafts/${questionId}`)
}

export const teacherResultAPI = {
  listResults: (examId) => api.get(`/api/teacher/exams/${examId}/results`),
  listResultsPage: (examId, params = {}) => api.get(`/api/teacher/exams/${examId}/results/page`, { params }),
  saveManualScore: (examId, studentId, data) => api.put(`/api/teacher/exams/${examId}/results/${studentId}`, data),
  exportExcel: (examId) => api.get(`/api/teacher/exams/${examId}/results/export`, { responseType: 'blob' }),
  listSubmissions: (examId, studentId) => api.get(`/api/teacher/exams/${examId}/submissions`, { params: { studentId } })
}

export const adminAPI = {
  listUsers: () => api.get('/api/admin/users'),
  pageUsers: (params = {}) => api.get('/api/admin/users/page', { params }),
  createUser: (data) => api.post('/api/admin/users', data),
  updateUser: (userId, data) => api.put(`/api/admin/users/${userId}`, data),
  updateUserRole: (userId, data) => api.put(`/api/admin/users/${userId}/role`, data),
  resetPassword: (userId) => api.put(`/api/admin/users/${userId}/reset-password`),
  deleteUser: (userId) => api.delete(`/api/admin/users/${userId}`),
  searchUsers: (keyword) => api.get(`/api/admin/users/search`, { params: { keyword } }),
  importUsers: (file, defaultRole) => {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('defaultRole', defaultRole)
    return api.post('/api/admin/users/import', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  }
}

export const permissionAPI = {
  listAll: () => api.get('/api/permissions/roles'),
  listByRole: (role) => api.get(`/api/permissions/roles/${role}`),
  addRolePermission: (data) => api.post('/api/permissions/roles', data),
  removeRolePermission: (role, permission) => api.delete(`/api/permissions/roles/${role}/${permission}`),
  listResourcePermissions: (resourceType, resourceId) => api.get(`/api/permissions/resources/${resourceType}/${resourceId}`),
  grantResourcePermission: (data) => api.post('/api/permissions/resources', data),
  revokeResourcePermission: (resourceType, resourceId, userId, permissionType) => api.delete(`/api/permissions/resources/${resourceType}/${resourceId}/${userId}/${permissionType}`)
}

export const auditLogAPI = {
  list: (params = {}) => api.get('/api/audit-logs', { params }),
  page: (params = {}) => api.get('/api/audit-logs/page', { params }),
  getDetail: (logId) => api.get(`/api/audit-logs/${logId}`),
  listByUser: (userId) => api.get(`/api/audit-logs/user/${userId}`),
  listByModule: (module) => api.get(`/api/audit-logs/module/${module}`),
  clean: (beforeDate) => api.delete('/api/audit-logs/clean', { params: { beforeDate } }),
  getArchiveStats: () => api.get('/api/audit-logs/archive/stats')
}

export const loginLogAPI = {
  list: (params = {}) => api.get('/api/login-logs', { params }),
  page: (params = {}) => api.get('/api/login-logs/page', { params })
}

export const wrongQuestionAPI = {
  list: (includeMastered = false) => api.get('/api/wrong-questions/list', { params: { includeMastered } }),
  listPage: (params = {}) => api.get('/api/wrong-questions/list/page', { params }),
  count: (includeMastered = false) => api.get('/api/wrong-questions/count', { params: { includeMastered } }),
  getDetail: (questionId) => api.get(`/api/wrong-questions/detail/${questionId}`),
  add: (questionId) => api.post(`/api/wrong-questions/add/${questionId}`),
  markMastered: (questionId) => api.post(`/api/wrong-questions/mark-mastered/${questionId}`),
  updateNote: (questionId, note) => api.post(`/api/wrong-questions/update-note/${questionId}`, { note }),
  remove: (questionId) => api.delete(`/api/wrong-questions/remove/${questionId}`),
  toggleStar: (questionId) => api.post(`/api/wrong-questions/star/${questionId}`),
  getStarred: () => api.get('/api/wrong-questions/starred'),
  getKnowledgePointAnalysis: () => api.get('/api/wrong-questions/knowledge-point-analysis'),
  getForPractice: (params = {}) => api.get('/api/wrong-questions/practice', { params }),
  submitPractice: (data) => api.post('/api/wrong-questions/practice/submit', data)
}

export const analyticsAPI = {
  getOverview: () => api.get('/api/analytics/overview'),
  getExamScores: () => api.get('/api/analytics/exam-scores'),
  getHomeworkScores: () => api.get('/api/analytics/homework-scores'),
  getWeeklyActivity: () => api.get('/api/analytics/weekly-activity'),
  getDifficultyDistribution: () => api.get('/api/analytics/difficulty-distribution'),
  getKnowledgePoints: () => api.get('/api/analytics/knowledge-points'),
  getScoreTrend: () => api.get('/api/analytics/score-trend'),
  getStudentReport: () => api.get('/api/analytics/student/report')
}

export const studentAPI = {
  getCourses: () => api.get('/api/student/courses'),
  getClasses: () => api.get('/api/student/classes'),
  getCourseDetail: (courseId) => api.get(`/api/student/courses/${courseId}/detail`),
  getCourseDashboard: (courseId) => api.get(`/api/student/courses/${courseId}/dashboard`),
  getClassDetail: (classId) => api.get(`/api/student/classes/${classId}/detail`),
  getClassmates: (classId) => api.get(`/api/student/classes/${classId}/classmates`),
  getNotifications: () => api.get('/api/student/notifications')
}

export const courseExtendedAPI = {
  getOutlines: (courseId) => api.get(`/api/courses/${courseId}/outlines`),
  createOutline: (courseId, data) => api.post(`/api/courses/${courseId}/outlines`, data),
  updateOutline: (outlineId, data) => api.put(`/api/courses/outlines/${outlineId}`, data),
  deleteOutline: (outlineId) => api.delete(`/api/courses/outlines/${outlineId}`),
  getKnowledgePoints: (courseId) => api.get(`/api/courses/${courseId}/knowledge-points`),
  createKnowledgePoint: (courseId, data) => api.post(`/api/courses/${courseId}/knowledge-points`, data),
  updateKnowledgePoint: (kpId, data) => api.put(`/api/courses/knowledge-points/${kpId}`, data),
  deleteKnowledgePoint: (kpId) => api.delete(`/api/courses/knowledge-points/${kpId}`),
  getNotices: (courseId, noticeType) => api.get(`/api/courses/${courseId}/notices`, { params: noticeType ? { noticeType } : {} }),
  createNotice: (courseId, data) => api.post(`/api/courses/${courseId}/notices`, data),
  updateNotice: (noticeId, data) => api.put(`/api/courses/notices/${noticeId}`, data),
  publishNotice: (noticeId) => api.post(`/api/courses/notices/${noticeId}/publish`),
  deleteNotice: (noticeId) => api.delete(`/api/courses/notices/${noticeId}`),
  markNoticeRead: (noticeId) => api.post(`/api/courses/notices/${noticeId}/read`)
}

export const courseAPI = {
  list: () => api.get('/api/courses'),
  page: (params = {}) => api.get('/api/courses/page', { params }),
  get: (courseId) => api.get(`/api/courses/${courseId}`),
  create: (data) => api.post('/api/courses', data),
  update: (courseId, data) => api.put(`/api/courses/${courseId}`, data),
  delete: (courseId) => api.delete(`/api/courses/${courseId}`),
  publish: (courseId) => api.post(`/api/courses/${courseId}/publish`),
  unpublish: (courseId) => api.post(`/api/courses/${courseId}/unpublish`),
  getTeachers: (courseId) => api.get(`/api/courses/${courseId}/teachers`),
  addTeacher: (courseId, teacherId) => api.post(`/api/courses/${courseId}/teachers/${teacherId}`),
  removeTeacher: (courseId, teacherId) => api.delete(`/api/courses/${courseId}/teachers/${teacherId}`)
}

export const classAPI = {
  list: () => api.get('/api/classes'),
  page: (params = {}) => api.get('/api/classes/page', { params }),
  get: (classId) => api.get(`/api/classes/${classId}`),
  listByCourse: (courseId) => api.get(`/api/classes/course/${courseId}`),
  create: (data) => api.post('/api/classes', data),
  update: (classId, data) => api.put(`/api/classes/${classId}`, data),
  delete: (classId) => api.delete(`/api/classes/${classId}`),
  getStudents: (classId) => api.get(`/api/classes/${classId}/students`),
  addStudent: (classId, studentId) => api.post(`/api/classes/${classId}/students/${studentId}`),
  removeStudent: (classId, studentId) => api.delete(`/api/classes/${classId}/students/${studentId}`),
  batchAddStudents: (classId, studentIds) => api.post(`/api/classes/${classId}/students/batch`, studentIds),
  importStudents: (classId, file, createIfNotExists = false) => {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('createIfNotExists', String(createIfNotExists))
    return api.post(`/api/classes/${classId}/students/import`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  }
}

export const classGroupAPI = {
  list: (classId) => api.get(`/api/classes/${classId}/groups`),
  create: (classId, data) => api.post(`/api/classes/${classId}/groups`, data),
  update: (groupId, data) => api.put(`/api/classes/groups/${groupId}`, data),
  delete: (groupId) => api.delete(`/api/classes/groups/${groupId}`),
  getMembers: (groupId) => api.get(`/api/classes/groups/${groupId}/members`),
  addMember: (groupId, studentId) => api.post(`/api/classes/groups/${groupId}/members/${studentId}`),
  removeMember: (groupId, studentId) => api.delete(`/api/classes/groups/${groupId}/members/${studentId}`),
  batchAddMembers: (groupId, studentIds) => api.post(`/api/classes/groups/${groupId}/members/batch`, studentIds),
  getHomeworkStats: (groupId) => api.get(`/api/classes/groups/${groupId}/homework-stats`)
}

export const teacherStudentAPI = {
  list: () => api.get('/api/teacher/students'),
  listByClass: (classId) => api.get(`/api/teacher/students/class/${classId}`),
  search: (keyword) => api.get('/api/teacher/students/search', { params: { keyword } }),
  importStudents: (classId, file) => {
    const formData = new FormData()
    formData.append('file', file)
    return api.post(`/api/teacher/students/class/${classId}/import`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },
  removeStudent: (classId, studentId) => api.delete(`/api/teacher/students/class/${classId}/student/${studentId}`),
  disableStudent: (classId, studentId) => api.put(`/api/teacher/students/class/${classId}/student/${studentId}/disable`),
  enableStudent: (classId, studentId) => api.put(`/api/teacher/students/class/${classId}/student/${studentId}/enable`),
  resetStudentPassword: (classId, studentId) => api.post(`/api/teacher/students/class/${classId}/reset-password/${studentId}`)
}

export const classJoinAPI = {
  searchPublishedCourses: (keyword, page = 1, size = 20) => 
    api.get('/api/class-join/courses/search', { params: { keyword, page, size } }),
  searchClasses: (keyword) => 
    api.get('/api/class-join/classes/search', { params: { keyword } }),
  getClassesByCourse: (courseId) => 
    api.get(`/api/class-join/courses/${courseId}/classes`),
  submitJoinRequest: (classId, message) => 
    api.post('/api/class-join/requests', null, { params: { classId, message } }),
  getMyJoinRequests: (page = 1, size = 20) => 
    api.get('/api/class-join/my-requests', { params: { page, size } }),
  getPendingRequests: (classId, page = 1, size = 20) => 
    api.get('/api/class-join/pending-requests', { params: { classId, page, size } }),
  approveJoinRequest: (requestId) => 
    api.post(`/api/class-join/requests/${requestId}/approve`),
  rejectJoinRequest: (requestId, reason) => 
    api.post(`/api/class-join/requests/${requestId}/reject`, null, { params: { reason } }),
  addStudentByUsername: (classId, username) => 
    api.post(`/api/class-join/classes/${classId}/students/by-username`, null, { params: { username } }),
  batchAddStudentsByUsernames: (classId, usernames) => 
    api.post(`/api/class-join/classes/${classId}/students/batch-by-usernames`, usernames),
  searchPlatformStudents: (keyword) => 
    api.get('/api/class-join/students/search', { params: { keyword } }),
  // 以下为旧版兼容方法，实际调用上方正确路径
  request: (data) => api.post('/api/class-join/requests', null, { params: data }),
  getPending: (classId) => api.get('/api/class-join/pending-requests', { params: { classId } }),
  approve: (id) => api.post(`/api/class-join/requests/${id}/approve`)
}

export const homeworkAPI = {
  list: () => api.get('/api/homework'),
  page: (params = {}) => api.get('/api/homework/page', { params }),
  get: (id) => api.get(`/api/homework/${id}`),
  create: (data) => api.post('/api/homework', data),
  update: (id, data) => api.put(`/api/homework/${id}`, data),
  delete: (id) => api.delete(`/api/homework/${id}`),
  publish: (id) => api.post(`/api/homework/${id}/publish`),
  unpublish: (id) => api.post(`/api/homework/${id}/unpublish`),
  getQuestions: (id) => api.get(`/api/homework/${id}/questions`),
  setQuestions: (id, data) => api.post(`/api/homework/${id}/questions`, data),
  getStudents: (id) => api.get(`/api/homework/${id}/students`),
  setStudents: (id, data) => api.post(`/api/homework/${id}/students`, data),
  removeStudent: (id, studentId) => api.delete(`/api/homework/${id}/students/${studentId}`),
  setClasses: (id, classIds) => api.put(`/api/homework/${id}/classes`, classIds),
  getClasses: (id) => api.get(`/api/homework/${id}/classes`),
  submit: (id, data) => api.post(`/api/homework/${id}/submit`, data),
  getMySubmissions: (id) => api.get(`/api/homework/${id}/my-submissions`),
  finish: (id) => api.post(`/api/homework/${id}/finish`),
  getMyResult: (id) => api.get(`/api/homework/${id}/my-result`),
  getResults: (id) => api.get(`/api/homework/${id}/results`),
  getStudentSubmissions: (id, studentId) => api.get(`/api/homework/${id}/submissions/${studentId}`),
  manualGrade: (submissionId, data) => api.post(`/api/homework/submissions/${submissionId}/grade`, data),
  batchGrade: (homeworkId, grades) => api.post(`/api/homework/${homeworkId}/batch-grade`, grades),
  getUnsubmittedStudents: (id) => api.get(`/api/homework/${id}/unsubmitted-students`),
  remind: (id) => api.post(`/api/homework/${id}/remind`),
  urge: (id, message) => api.post(`/api/homework/${id}/urge`, { message }),
  getStats: (id) => api.get(`/api/homework/${id}/stats`)
}

export const teacherAnalyticsAPI = {
  getOverview: () => api.get('/api/teacher/analytics/overview'),
  getExamStatistics: (examId, classId) => api.get(`/api/teacher/analytics/exam/${examId}`, { params: { classId } }),
  getHomeworkStatistics: (homeworkId, classId) => api.get(`/api/teacher/analytics/homework/${homeworkId}`, { params: { classId } }),
  getQuestionCorrectRate: (examId, classId) => api.get(`/api/teacher/analytics/exam/${examId}/questions`, { params: { classId } }),
  getKnowledgePointMastery: (examId, classId) => api.get(`/api/teacher/analytics/exam/${examId}/knowledge-points`, { params: { classId } }),
  getHighFrequencyWrongQuestions: (limit = 20) => api.get('/api/teacher/analytics/wrong-questions', { params: { limit } })
}

export const notificationAPI = {
  getMessages: (unreadOnly, type) => api.get('/api/notifications/messages', { params: { unreadOnly, type } }),
  getMessagesPage: (params = {}) => api.get('/api/notifications/messages/page', { params }),
  getUnreadCount: () => api.get('/api/notifications/unread-count'),
  markAsRead: (id) => api.post(`/api/notifications/messages/${id}/read`),
  markAllAsRead: () => api.post('/api/notifications/messages/read-all'),
  deleteMessage: (id) => api.delete(`/api/notifications/messages/${id}`),
  batchDeleteMessages: (ids) => api.delete('/api/notifications/messages/batch', { data: ids }),
  getAnnouncements: () => api.get('/api/notifications/announcements'),
  getAllAnnouncements: () => api.get('/api/notifications/admin/announcements'),
  createAnnouncement: (data) => api.post('/api/notifications/admin/announcements', data),
  updateAnnouncement: (id, data) => api.put(`/api/notifications/admin/announcements/${id}`, data),
  publishAnnouncement: (id) => api.post(`/api/notifications/admin/announcements/${id}/publish`),
  deleteAnnouncement: (id) => api.delete(`/api/notifications/admin/announcements/${id}`),
  sendNotification: (data) => api.post('/api/notifications/admin/send', data),
  sendToClasses: (data) => api.post('/api/notifications/teacher/send-to-classes', data),
  getEmailStatus: () => api.get('/api/notifications/email/status'),
  testEmail: (to) => api.post('/api/notifications/email/test', { to })
}

export const examMonitoringAPI = {
  getDashboard: (examId) => api.get(`/api/exam/monitoring/${examId}/dashboard`),
  getAnomalies: (examId) => api.get(`/api/exam/monitoring/${examId}/anomalies`),
  startExam: (examId) => api.post(`/api/exam/monitoring/${examId}/start`),
  heartbeat: (examId, currentQuestionId, answeredCount) => 
      api.post(`/api/exam/monitoring/${examId}/heartbeat`, null, { params: { currentQuestionId, answeredCount } }),
  recordScreenSwitch: (examId) => api.post(`/api/exam/monitoring/${examId}/switch-screen`),
  recordCopyPaste: (examId) => api.post(`/api/exam/monitoring/${examId}/copy-paste`),
  recordAnomaly: (examId, data) => api.post(`/api/exam/monitoring/${examId}/anomaly`, data),
  getSwitchLimit: (examId) => api.get(`/api/exam/monitoring/${examId}/switch-limit`)
}

export const exportAPI = {
  exportExamResults: (examId) => api.get(`/api/export/exam/${examId}/results`, { responseType: 'blob' }),
  exportHomeworkResults: (homeworkId) => api.get(`/api/export/homework/${homeworkId}/results`, { responseType: 'blob' }),
  exportExamResultsPdf: (examId) => api.get(`/api/export/exam/${examId}/results/pdf`, { responseType: 'blob' }),
  exportHomeworkResultsPdf: (homeworkId) => api.get(`/api/export/homework/${homeworkId}/results/pdf`, { responseType: 'blob' }),
  exportExamResultsWord: (examId) => api.get(`/api/export/exam/${examId}/results/word`, { responseType: 'blob' }),
  exportHomeworkResultsWord: (homeworkId) => api.get(`/api/export/homework/${homeworkId}/results/word`, { responseType: 'blob' }),
  exportExamRecords: (examId) => api.get(`/api/export/exam/${examId}/records`, { responseType: 'blob' }),
  exportQuestions: (params = {}) => api.get('/api/export/questions', { params: { ...params }, responseType: 'blob' }),
  exportExamAnalyticsPdf: (examId) => api.get(`/api/export/exam/${examId}/analytics/pdf`, { responseType: 'blob' }),
  exportExamAnalyticsWord: (examId) => api.get(`/api/export/exam/${examId}/analytics/word`, { responseType: 'blob' }),
  exportClassAnalyticsPdf: (classId) => api.get(`/api/export/class/${classId}/analytics/pdf`, { responseType: 'blob' }),
  exportClassAnalyticsWord: (classId) => api.get(`/api/export/class/${classId}/analytics/word`, { responseType: 'blob' })
}

export const similarityAPI = {
  checkSimilarity: (data) => api.post('/api/similarity/check', data),
  getResults: (examId, questionId) => api.get(`/api/similarity/results/${examId}`, { params: { questionId } }),
  checkHomeworkSimilarity: (data) => api.post('/api/similarity/homework/check', data),
  getHomeworkResults: (homeworkId, questionId) => api.get(`/api/similarity/homework/results/${homeworkId}`, { params: { questionId } }),
  checkOpenSourceSimilarity: (data) => api.post('/api/similarity/open-source/check', data),
  getOpenSourceResults: (examId) => api.get(`/api/similarity/open-source/results/${examId}`),
  checkHomeworkOpenSourceSimilarity: (data) => api.post('/api/similarity/open-source/homework/check', data),
  getHomeworkOpenSourceResults: (homeworkId) => api.get(`/api/similarity/open-source/homework/results/${homeworkId}`)
}

export const recommendationAPI = {
  getPersonalized: () => api.get('/api/recommendations/personalized'),
  generatePracticePaper: (params = {}) => api.get('/api/recommendations/practice-paper', { params })
}

export const debugAPI = {
  run: (data) => api.post('/api/debug/run', data),
  save: (data) => api.post('/api/debug/save', data),
  updateSave: (saveId, data) => api.put(`/api/debug/save/${saveId}`, data),
  getSaves: () => api.get('/api/debug/saves'),
  getSave: (id) => api.get(`/api/debug/save/${id}`),
  deleteSave: (id) => api.delete(`/api/debug/save/${id}`)
}

export const questionSolutionAPI = {
  list: (questionId) => api.get(`/api/questions/${questionId}/solutions`),
  create: (questionId, data) => api.post(`/api/questions/${questionId}/solutions`, data),
  update: (id, data) => api.put(`/api/questions/solutions/${id}`, data),
  delete: (id) => api.delete(`/api/questions/solutions/${id}`)
}

export const backupAPI = {
  createBackup: (backupType) => api.post('/api/admin/backup/create', { backupType }),
  restoreBackup: (id) => api.post(`/api/admin/backup/restore/${id}`),
  listBackups: () => api.get('/api/admin/backup/list'),
  deleteBackup: (id) => api.delete(`/api/admin/backup/${id}`),
  downloadBackup: (id) => api.get(`/api/admin/backup/download/${id}`, { responseType: 'blob' })
}

export const systemConfigAPI = {
  getAll: () => api.get('/api/admin/configs'),
  getMap: () => api.get('/api/admin/configs/map'),
  get: (key) => api.get(`/api/admin/configs/${key}`),
  set: (key, value) => api.put(`/api/admin/configs/${key}`, { value }),
  delete: (key) => api.delete(`/api/admin/configs/${key}`),
  getModules: () => api.get('/api/admin/configs/modules')
}

export const systemMonitorAPI = {
  getStatus: () => api.get('/api/admin/monitor/status'),
  getHealth: () => api.get('/api/admin/monitor/health'),
  getTables: () => api.get('/api/admin/monitor/tables'),
  analyzeTable: (tableName) => api.post(`/api/admin/monitor/tables/${tableName}/analyze`),
  optimizeTable: (tableName) => api.post(`/api/admin/monitor/tables/${tableName}/optimize`),
  getTableIndexes: (tableName) => api.get(`/api/admin/monitor/tables/${tableName}/indexes`),
  getTableColumns: (tableName) => api.get(`/api/admin/monitor/tables/${tableName}/columns`),
  getSlowQueries: (params = {}) => api.get('/api/admin/monitor/slow-queries', { params }),
  cleanOrphanData: () => api.post('/api/admin/monitor/clean-orphan-data')
}

export const judgeAPI = {
  submit: (data) => api.post('/api/judge/submit', data)
}

export default api
