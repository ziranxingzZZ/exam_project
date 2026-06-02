import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'
import ExamStudentManager from './ExamStudentManager.vue'

// Mock the API
vi.mock('../api', () => ({
  examAPI: {
    searchStudents: vi.fn(),
    getStudentsByIds: vi.fn(),
    setExamStudents: vi.fn(),
    getExamStudents: vi.fn()
  },
  classAPI: {
    list: vi.fn(),
    getStudents: vi.fn()
  }
}))

// Mock ElMessage
vi.mock('element-plus', async () => {
  const actual = await vi.importActual('element-plus')
  return {
    ...actual,
    ElMessage: {
      success: vi.fn(),
      error: vi.fn(),
      warning: vi.fn(),
      info: vi.fn()
    }
  }
})

// Mock @element-plus/icons-vue
vi.mock('@element-plus/icons-vue', () => ({
  User: { name: 'User', template: '<span>User</span>' },
  Delete: { name: 'Delete', template: '<span>Delete</span>' },
  Loading: { name: 'Loading', template: '<span>Loading</span>' }
}))

import { examAPI, classAPI } from '../api'
import { ElMessage } from 'element-plus'

const mockExam = {
  id: 10,
  name: '期末考试',
  published: false
}

const mockPublishedExam = {
  id: 11,
  name: '已发布考试',
  published: true
}

const mockStudents = [
  { id: 1, username: 'student1', role: 'STUDENT' },
  { id: 2, username: 'student2', role: 'STUDENT' },
  { id: 3, username: 'teacher1', role: 'TEACHER' }
]

const mockClasses = [
  { id: 101, name: '一班' },
  { id: 102, name: '二班' }
]

const mockClassStudents = [
  { id: 1, username: 'student1', role: 'STUDENT' },
  { id: 2, username: 'student2', role: 'STUDENT' }
]

describe('ExamStudentManager', () => {
  let wrapper

  beforeEach(() => {
    vi.clearAllMocks()
    examAPI.searchStudents.mockResolvedValue({ success: true, data: mockStudents })
    examAPI.getStudentsByIds.mockResolvedValue({ success: true, data: mockStudents })
    examAPI.setExamStudents.mockResolvedValue({ success: true })
    examAPI.getExamStudents.mockResolvedValue({ success: true, data: [] })
    classAPI.list.mockResolvedValue({ success: true, data: mockClasses })
    classAPI.getStudents.mockResolvedValue({ success: true, data: mockClassStudents })
  })

  const mountComponent = async (propsOverrides = {}) => {
    const props = {
      modelValue: true,
      exam: mockExam,
      ...propsOverrides
    }

    wrapper = mount(ExamStudentManager, {
      props,
      global: {
        plugins: [ElementPlus],
        stubs: {
          ElDrawer: {
            template: '<div class="el-drawer-stub"><slot /></div>',
            props: ['modelValue', 'title', 'size', 'closeOnClickModal']
          },
          ElTabs: {
            template: '<div class="el-tabs-stub"><slot /></div>',
            props: ['modelValue']
          },
          ElTabPane: {
            template: '<div class="el-tab-pane-stub"><slot /></div>',
            props: ['label', 'name']
          },
          User: { template: '<span class="icon-user" />' },
          Delete: { template: '<span class="icon-delete" />' },
          Loading: { template: '<span class="icon-loading" />' }
        }
      }
    })

    await wrapper.vm.$nextTick()
    return wrapper
  }

  it('renders the drawer when modelValue is true', async () => {
    wrapper = await mountComponent()
    const drawer = wrapper.find('.el-drawer-stub')
    expect(drawer.exists()).toBe(true)
  })

  it('shows warning alert when exam is published', async () => {
    wrapper = await mountComponent({ exam: mockPublishedExam })
    const alert = wrapper.findComponent({ name: 'ElAlert' })
    expect(alert.exists()).toBe(true)
    expect(alert.text()).toContain('已发布的考试不能修改学生范围')
  })

  it('does not show warning alert when exam is not published', async () => {
    wrapper = await mountComponent()
    const alerts = wrapper.findAllComponents({ name: 'ElAlert' })
    const publishedAlert = alerts.find(a => a.text().includes('已发布的考试不能修改学生范围'))
    expect(publishedAlert).toBeUndefined()
  })

  it('loads exam students on mount', async () => {
    const existingStudents = [
      { id: 1, username: 'student1', role: 'STUDENT' }
    ]
    examAPI.getExamStudents.mockResolvedValue({ success: true, data: existingStudents })

    wrapper = await mountComponent()
    await wrapper.vm.$nextTick()

    expect(examAPI.getExamStudents).toHaveBeenCalledWith(10)
  })

  it('loads class list on mount', async () => {
    wrapper = await mountComponent()
    await wrapper.vm.$nextTick()

    expect(classAPI.list).toHaveBeenCalled()
  })

  it('searches students with keyword', async () => {
    wrapper = await mountComponent()
    wrapper.vm.searchKeyword = 'student1'
    await wrapper.vm.$nextTick()

    await wrapper.vm.searchStudents()

    expect(examAPI.searchStudents).toHaveBeenCalledWith('student1')
    expect(wrapper.vm.searchResults.length).toBe(2) // Only STUDENT role
  })

  it('shows warning when searching with empty keyword', async () => {
    wrapper = await mountComponent()
    wrapper.vm.searchKeyword = '   '
    await wrapper.vm.$nextTick()

    await wrapper.vm.searchStudents()

    expect(ElMessage.warning).toHaveBeenCalledWith('请输入搜索关键词')
    expect(examAPI.searchStudents).not.toHaveBeenCalled()
  })

  it('shows info when search returns no students', async () => {
    examAPI.searchStudents.mockResolvedValue({ success: true, data: [{ id: 3, username: 'teacher1', role: 'TEACHER' }] })

    wrapper = await mountComponent()
    wrapper.vm.searchKeyword = 'teacher'
    await wrapper.vm.searchStudents()

    expect(ElMessage.info).toHaveBeenCalledWith('未找到学生用户')
    expect(wrapper.vm.searchResults.length).toBe(0)
  })

  it('shows error when search fails', async () => {
    examAPI.searchStudents.mockRejectedValue(new Error('Network error'))

    wrapper = await mountComponent()
    wrapper.vm.searchKeyword = 'test'
    await wrapper.vm.searchStudents()

    expect(ElMessage.error).toHaveBeenCalledWith('搜索失败')
  })

  it('adds a student from search results', async () => {
    wrapper = await mountComponent()
    const student = { id: 1, username: 'student1', role: 'STUDENT' }

    wrapper.vm.addStudent(student)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedStudents.length).toBe(1)
    expect(wrapper.vm.selectedStudents[0].id).toBe(1)
  })

  it('does not add duplicate student', async () => {
    wrapper = await mountComponent()
    const student = { id: 1, username: 'student1', role: 'STUDENT' }

    wrapper.vm.addStudent(student)
    wrapper.vm.addStudent(student)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedStudents.length).toBe(1)
  })

  it('removes a student from selected list', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedStudents = [
      { id: 1, username: 'student1', role: 'STUDENT' },
      { id: 2, username: 'student2', role: 'STUDENT' }
    ]
    await wrapper.vm.$nextTick()

    wrapper.vm.removeStudent(1)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedStudents.length).toBe(1)
    expect(wrapper.vm.selectedStudents[0].id).toBe(2)
  })

  it('batch adds students from input text', async () => {
    wrapper = await mountComponent()
    wrapper.vm.batchInputText = '1, 2'
    await wrapper.vm.$nextTick()

    await wrapper.vm.batchAddStudents()

    expect(examAPI.getStudentsByIds).toHaveBeenCalledWith([1, 2])
    expect(wrapper.vm.selectedStudents.length).toBe(2)
    expect(ElMessage.success).toHaveBeenCalled()
  })

  it('shows warning when batch input has no valid IDs', async () => {
    wrapper = await mountComponent()
    wrapper.vm.batchInputText = 'abc, def'
    await wrapper.vm.$nextTick()

    await wrapper.vm.batchAddStudents()

    expect(ElMessage.warning).toHaveBeenCalledWith('未识别到有效ID')
    expect(examAPI.getStudentsByIds).not.toHaveBeenCalled()
  })

  it('shows warning when batch input is empty', async () => {
    wrapper = await mountComponent()
    wrapper.vm.batchInputText = '   '
    await wrapper.vm.$nextTick()

    await wrapper.vm.batchAddStudents()

    expect(examAPI.getStudentsByIds).not.toHaveBeenCalled()
  })

  it('shows error when batch add fails', async () => {
    examAPI.getStudentsByIds.mockRejectedValue(new Error('Server error'))

    wrapper = await mountComponent()
    wrapper.vm.batchInputText = '1'
    await wrapper.vm.batchAddStudents()

    expect(ElMessage.error).toHaveBeenCalledWith('批量添加失败')
  })

  it('computes getBatchCount correctly', async () => {
    wrapper = await mountComponent()
    wrapper.vm.batchInputText = '1, 2, 3'
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.getBatchCount).toBe(3)
  })

  it('computes getBatchCount as 0 when input is empty', async () => {
    wrapper = await mountComponent()
    wrapper.vm.batchInputText = ''
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.getBatchCount).toBe(0)
  })

  it('saves students and calls API with correct data', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedStudents = [
      { id: 1, username: 'student1', role: 'STUDENT' },
      { id: 2, username: 'student2', role: 'STUDENT' }
    ]
    await wrapper.vm.$nextTick()

    await wrapper.vm.saveStudents()

    expect(examAPI.setExamStudents).toHaveBeenCalledWith(10, { studentIds: [1, 2] })
    expect(ElMessage.success).toHaveBeenCalledWith('学生授权成功')
  })

  it('emits success event after saving', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedStudents = [
      { id: 1, username: 'student1', role: 'STUDENT' }
    ]
    await wrapper.vm.$nextTick()

    await wrapper.vm.saveStudents()

    expect(wrapper.emitted('success')).toBeTruthy()
  })

  it('emits update:modelValue false after saving to close drawer', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedStudents = [
      { id: 1, username: 'student1', role: 'STUDENT' }
    ]
    await wrapper.vm.$nextTick()

    await wrapper.vm.saveStudents()

    expect(wrapper.emitted('update:modelValue')).toBeTruthy()
    const lastEmit = wrapper.emitted('update:modelValue').pop()
    expect(lastEmit[0]).toBe(false)
  })

  it('shows error when save fails', async () => {
    examAPI.setExamStudents.mockRejectedValue(new Error('Server error'))

    wrapper = await mountComponent()
    wrapper.vm.selectedStudents = [
      { id: 1, username: 'student1', role: 'STUDENT' }
    ]
    await wrapper.vm.$nextTick()

    await wrapper.vm.saveStudents()

    expect(ElMessage.error).toHaveBeenCalled()
  })

  it('clears all selected students', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedStudents = [
      { id: 1, username: 'student1', role: 'STUDENT' },
      { id: 2, username: 'student2', role: 'STUDENT' }
    ]
    await wrapper.vm.$nextTick()

    wrapper.vm.clearAllStudents()
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedStudents.length).toBe(0)
  })

  it('isStudentSelected returns correct result', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedStudents = [
      { id: 1, username: 'student1', role: 'STUDENT' }
    ]

    expect(wrapper.vm.isStudentSelected(1)).toBe(true)
    expect(wrapper.vm.isStudentSelected(2)).toBe(false)
  })

  it('toggles class selection on', async () => {
    wrapper = await mountComponent()
    const clazz = { id: 101, name: '一班' }

    wrapper.vm.toggleClass(clazz, true)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedClassIds).toContain(101)
  })

  it('toggles class selection off', async () => {
    wrapper = await mountComponent()
    const clazz = { id: 101, name: '一班' }

    wrapper.vm.toggleClass(clazz, true)
    wrapper.vm.toggleClass(clazz, false)
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.selectedClassIds).not.toContain(101)
  })

  it('adds class students via addClassStudents', async () => {
    wrapper = await mountComponent()
    const clazz = { id: 101, name: '一班' }

    await wrapper.vm.addClassStudents(clazz)

    expect(classAPI.getStudents).toHaveBeenCalledWith(101)
    expect(examAPI.setExamStudents).toHaveBeenCalled()
    expect(ElMessage.success).toHaveBeenCalled()
  })

  it('shows warning when class has no students', async () => {
    classAPI.getStudents.mockResolvedValue({ success: true, data: [] })

    wrapper = await mountComponent()
    const clazz = { id: 101, name: '一班' }

    await wrapper.vm.addClassStudents(clazz)

    expect(ElMessage.warning).toHaveBeenCalledWith('该班级暂无学生')
  })

  it('shows info when all class students already added', async () => {
    wrapper = await mountComponent()
    wrapper.vm.selectedStudents = [
      { id: 1, username: 'student1', role: 'STUDENT' },
      { id: 2, username: 'student2', role: 'STUDENT' }
    ]
    const clazz = { id: 101, name: '一班' }

    await wrapper.vm.addClassStudents(clazz)

    expect(ElMessage.info).toHaveBeenCalledWith('该班级所有学生已在考试范围内')
  })

  it('shows error when addClassStudents fails', async () => {
    classAPI.getStudents.mockRejectedValue(new Error('Server error'))

    wrapper = await mountComponent()
    const clazz = { id: 101, name: '一班' }

    await wrapper.vm.addClassStudents(clazz)

    expect(ElMessage.error).toHaveBeenCalledWith('添加班级学生失败')
  })

  it('published exam disables save button', async () => {
    wrapper = await mountComponent({ exam: mockPublishedExam })
    const saveButton = wrapper.findAll('button').find(b => b.text().includes('保存'))
    expect(saveButton).toBeDefined()
    expect(saveButton.attributes('disabled')).toBeDefined()
  })

  it('published exam disables batch add button', async () => {
    wrapper = await mountComponent({ exam: mockPublishedExam })
    wrapper.vm.batchInputText = '1'
    await wrapper.vm.$nextTick()

    const batchButton = wrapper.findAll('button').find(b => b.text().includes('添加'))
    expect(batchButton).toBeDefined()
    expect(batchButton.attributes('disabled')).toBeDefined()
  })

  it('loadExamStudents handles API failure gracefully', async () => {
    examAPI.getExamStudents.mockRejectedValue(new Error('Network error'))

    wrapper = await mountComponent()
    await wrapper.vm.loadExamStudents()

    expect(wrapper.vm.selectedStudents).toEqual([])
  })

  it('loadClassList handles API failure gracefully', async () => {
    classAPI.list.mockRejectedValue(new Error('Network error'))

    wrapper = await mountComponent()
    await wrapper.vm.loadClassList()

    expect(wrapper.vm.classList).toEqual([])
    expect(wrapper.vm.classListLoading).toBe(false)
  })

  it('batch add parses newline-separated IDs', async () => {
    wrapper = await mountComponent()
    wrapper.vm.batchInputText = '1\n2\n3'
    await wrapper.vm.$nextTick()

    await wrapper.vm.batchAddStudents()

    expect(examAPI.getStudentsByIds).toHaveBeenCalledWith([1, 2, 3])
  })

  it('batch add filters out non-numeric IDs', async () => {
    wrapper = await mountComponent()
    wrapper.vm.batchInputText = '1, abc, 2'
    await wrapper.vm.$nextTick()

    await wrapper.vm.batchAddStudents()

    expect(examAPI.getStudentsByIds).toHaveBeenCalledWith([1, 2])
  })
})
