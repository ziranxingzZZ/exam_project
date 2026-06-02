package com.example.backend.controller;

import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.course.Class;
import com.example.backend.course.ClassService;
import com.example.backend.course.dto.CreateClassRequest;
import com.example.backend.course.dto.UpdateClassRequest;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClassControllerTest {

    @Mock
    private ClassService classService;

    private ClassController classController;

    private ExamUserDetails studentDetails;
    private ExamUserDetails teacherDetails;
    private ExamUserDetails adminDetails;

    @BeforeEach
    void setUp() {
        classController = new ClassController(classService);

        studentDetails = new ExamUserDetails(10L, "student1", "hash", Role.STUDENT, 1, null, List.of());
        teacherDetails = new ExamUserDetails(20L, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminDetails = new ExamUserDetails(30L, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
    }

    private Class buildClass(Long id, String name, String code, Long courseId) {
        Class clazz = new Class();
        clazz.setId(id);
        clazz.setName(name);
        clazz.setCode(code);
        clazz.setCourseId(courseId);
        clazz.setCreatedBy(20L);
        clazz.setCreatedAt(LocalDateTime.now());
        clazz.setUpdatedAt(LocalDateTime.now());
        clazz.setDeleted(0);
        return clazz;
    }

    // ==================== 获取班级列表 ====================

    @Nested
    @DisplayName("获取班级列表 - GET /api/classes")
    class ListTests {

        @Test
        @DisplayName("正常获取 - 管理员获取所有班级")
        void list_admin_returnsAllClasses() {
            List<Class> classes = List.of(
                    buildClass(1L, "班级1", "C001", 100L),
                    buildClass(2L, "班级2", "C002", 100L)
            );
            when(classService.listForActor(adminDetails)).thenReturn(classes);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                Result<List<Class>> result = classController.list();

                assertTrue(result.isSuccess());
                assertEquals(2, result.getData().size());
                verify(classService).listForActor(adminDetails);
            }
        }

        @Test
        @DisplayName("正常获取 - 学生获取已加入的班级")
        void list_student_returnsEnrolledClasses() {
            List<Class> classes = List.of(buildClass(1L, "班级1", "C001", 100L));
            when(classService.listForActor(studentDetails)).thenReturn(classes);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                Result<List<Class>> result = classController.list();

                assertTrue(result.isSuccess());
                assertEquals(1, result.getData().size());
                verify(classService).listForActor(studentDetails);
            }
        }

        @Test
        @DisplayName("未登录 - 抛出异常")
        void list_notLoggedIn_throwsException() {
            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow)
                        .thenThrow(new IllegalStateException("未登录"));

                assertThrows(IllegalStateException.class, () -> classController.list());
                verify(classService, never()).listForActor(any());
            }
        }
    }

    // ==================== 分页获取班级列表 ====================

    @Nested
    @DisplayName("分页获取班级列表 - GET /api/classes/page")
    class ListPagedTests {

        @Test
        @DisplayName("正常获取 - 默认分页参数")
        void listPaged_defaultParams_returnsPagedResult() {
            List<Class> records = List.of(buildClass(1L, "班级1", "C001", 100L));
            PageResult<Class> pageResult = PageResult.ok(records, 1, 1, 20);
            when(classService.listForActorPaged(teacherDetails, 1, 20, null, null)).thenReturn(pageResult);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                PageResult<Class> result = classController.listPaged(1, 20, null, null);

                assertTrue(result.isSuccess());
                assertEquals(1, result.getRecords().size());
                assertEquals(1, result.getTotal());
                verify(classService).listForActorPaged(teacherDetails, 1, 20, null, null);
            }
        }

        @Test
        @DisplayName("正常获取 - 带课程ID和关键词筛选")
        void listPaged_withFilters_returnsFilteredResult() {
            List<Class> records = List.of(buildClass(1L, "高数班", "C001", 100L));
            PageResult<Class> pageResult = PageResult.ok(records, 1, 1, 20);
            when(classService.listForActorPaged(adminDetails, 1, 20, 100L, "高数")).thenReturn(pageResult);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                PageResult<Class> result = classController.listPaged(1, 20, 100L, "高数");

                assertTrue(result.isSuccess());
                verify(classService).listForActorPaged(adminDetails, 1, 20, 100L, "高数");
            }
        }
    }

    // ==================== 获取单个班级 ====================

    @Nested
    @DisplayName("获取单个班级 - GET /api/classes/{classId}")
    class GetTests {

        @Test
        @DisplayName("正常获取 - 有权限查看班级详情")
        void get_hasPermission_returnsClass() {
            Class clazz = buildClass(1L, "班级1", "C001", 100L);
            doNothing().when(classService).assertCanViewClass(adminDetails, 1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                Result<Class> result = classController.get(1L);

                assertTrue(result.isSuccess());
                assertEquals(1L, result.getData().getId());
                assertEquals("班级1", result.getData().getName());
                verify(classService).assertCanViewClass(adminDetails, 1L);
                verify(classService).getByIdOrThrow(1L);
            }
        }

        @Test
        @DisplayName("无权限查看 - 抛出异常")
        void get_noPermission_throwsException() {
            doThrow(new IllegalStateException("无权查看该班级")).when(classService).assertCanViewClass(studentDetails, 999L);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                IllegalStateException exception = assertThrows(IllegalStateException.class,
                        () -> classController.get(999L));
                assertEquals("无权查看该班级", exception.getMessage());
                verify(classService).assertCanViewClass(studentDetails, 999L);
                verify(classService, never()).getByIdOrThrow(anyLong());
            }
        }

        @Test
        @DisplayName("班级不存在 - 抛出异常")
        void get_classNotFound_throwsException() {
            doNothing().when(classService).assertCanViewClass(adminDetails, 999L);
            when(classService.getByIdOrThrow(999L)).thenThrow(new IllegalArgumentException("班级不存在"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> classController.get(999L));
                assertEquals("班级不存在", exception.getMessage());
            }
        }
    }

    // ==================== 按课程获取班级 ====================

    @Nested
    @DisplayName("按课程获取班级 - GET /api/classes/course/{courseId}")
    class ListByCourseTests {

        @Test
        @DisplayName("正常获取 - 教师查看课程下的班级")
        void listByCourse_teacher_returnsClasses() {
            List<Class> classes = List.of(buildClass(1L, "班级1", "C001", 100L));
            when(classService.listByCourse(teacherDetails, 100L)).thenReturn(classes);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                Result<List<Class>> result = classController.listByCourse(100L);

                assertTrue(result.isSuccess());
                assertEquals(1, result.getData().size());
                verify(classService).listByCourse(teacherDetails, 100L);
            }
        }

        @Test
        @DisplayName("课程不存在 - 抛出异常")
        void listByCourse_courseNotFound_throwsException() {
            when(classService.listByCourse(teacherDetails, 999L))
                    .thenThrow(new IllegalArgumentException("课程不存在"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> classController.listByCourse(999L));
                assertEquals("课程不存在", exception.getMessage());
            }
        }
    }

    // ==================== 创建班级 ====================

    @Nested
    @DisplayName("创建班级 - POST /api/classes")
    class CreateTests {

        @Test
        @DisplayName("正常创建 - 教师创建班级")
        void create_teacher_returnsCreatedClass() {
            CreateClassRequest request = new CreateClassRequest("新班级", "C003", 100L);
            Class created = buildClass(3L, "新班级", "C003", 100L);
            when(classService.create(teacherDetails, request)).thenReturn(created);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                Result<Class> result = classController.create(request);

                assertTrue(result.isSuccess());
                assertEquals("班级创建成功", result.getMessage());
                assertEquals("新班级", result.getData().getName());
                verify(classService).create(teacherDetails, request);
            }
        }

        @Test
        @DisplayName("正常创建 - 管理员创建班级")
        void create_admin_returnsCreatedClass() {
            CreateClassRequest request = new CreateClassRequest("管理员班级", "C004", 100L);
            Class created = buildClass(4L, "管理员班级", "C004", 100L);
            when(classService.create(adminDetails, request)).thenReturn(created);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                Result<Class> result = classController.create(request);

                assertTrue(result.isSuccess());
                assertEquals("班级创建成功", result.getMessage());
                verify(classService).create(adminDetails, request);
            }
        }

        @Test
        @DisplayName("创建失败 - 班级编码已存在")
        void create_duplicateCode_throwsException() {
            CreateClassRequest request = new CreateClassRequest("重复班级", "C001", 100L);
            when(classService.create(teacherDetails, request))
                    .thenThrow(new IllegalArgumentException("班级编码已存在: C001"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> classController.create(request));
                assertEquals("班级编码已存在: C001", exception.getMessage());
            }
        }

        @Test
        @DisplayName("创建失败 - 权限不足（学生）")
        void create_student_throwsException() {
            CreateClassRequest request = new CreateClassRequest("学生班级", "C005", 100L);
            when(classService.create(studentDetails, request))
                    .thenThrow(new IllegalStateException("权限不足"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                IllegalStateException exception = assertThrows(IllegalStateException.class,
                        () -> classController.create(request));
                assertEquals("权限不足", exception.getMessage());
            }
        }
    }

    // ==================== 更新班级 ====================

    @Nested
    @DisplayName("更新班级 - PUT /api/classes/{classId}")
    class UpdateTests {

        @Test
        @DisplayName("正常更新 - 教师更新班级名称")
        void update_teacher_returnsUpdatedClass() {
            UpdateClassRequest request = new UpdateClassRequest("更新后名称", null, null);
            Class updated = buildClass(1L, "更新后名称", "C001", 100L);
            when(classService.update(teacherDetails, 1L, request)).thenReturn(updated);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                Result<Class> result = classController.update(1L, request);

                assertTrue(result.isSuccess());
                assertEquals("班级更新成功", result.getMessage());
                assertEquals("更新后名称", result.getData().getName());
                verify(classService).update(teacherDetails, 1L, request);
            }
        }

        @Test
        @DisplayName("更新失败 - 班级不存在")
        void update_classNotFound_throwsException() {
            UpdateClassRequest request = new UpdateClassRequest("新名称", null, null);
            when(classService.update(teacherDetails, 999L, request))
                    .thenThrow(new IllegalArgumentException("班级不存在"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> classController.update(999L, request));
                assertEquals("班级不存在", exception.getMessage());
            }
        }

        @Test
        @DisplayName("更新失败 - 班级编码重复")
        void update_duplicateCode_throwsException() {
            UpdateClassRequest request = new UpdateClassRequest(null, "C002", null);
            when(classService.update(teacherDetails, 1L, request))
                    .thenThrow(new IllegalArgumentException("班级编码已存在: C002"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> classController.update(1L, request));
                assertEquals("班级编码已存在: C002", exception.getMessage());
            }
        }

        @Test
        @DisplayName("更新失败 - 班级已有学生不允许修改课程")
        void update_hasStudentsChangeCourse_throwsException() {
            UpdateClassRequest request = new UpdateClassRequest(null, null, 200L);
            when(classService.update(teacherDetails, 1L, request))
                    .thenThrow(new IllegalStateException("班级已有学生，不允许修改所属课程"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                IllegalStateException exception = assertThrows(IllegalStateException.class,
                        () -> classController.update(1L, request));
                assertEquals("班级已有学生，不允许修改所属课程", exception.getMessage());
            }
        }
    }

    // ==================== 删除班级 ====================

    @Nested
    @DisplayName("删除班级 - DELETE /api/classes/{classId}")
    class DeleteTests {

        @Test
        @DisplayName("正常删除 - 管理员删除班级")
        void delete_admin_returnsSuccess() {
            doNothing().when(classService).delete(adminDetails, 1L);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                Result<Void> result = classController.delete(1L);

                assertTrue(result.isSuccess());
                assertEquals("班级删除成功", result.getMessage());
                assertNull(result.getData());
                verify(classService).delete(adminDetails, 1L);
            }
        }

        @Test
        @DisplayName("删除失败 - 班级不存在")
        void delete_classNotFound_throwsException() {
            doThrow(new IllegalArgumentException("班级不存在")).when(classService).delete(adminDetails, 999L);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> classController.delete(999L));
                assertEquals("班级不存在", exception.getMessage());
            }
        }
    }

    // ==================== 添加班级学生 ====================

    @Nested
    @DisplayName("添加班级学生 - POST /api/classes/{classId}/students/{studentId}")
    class AddStudentTests {

        @Test
        @DisplayName("正常添加 - 教师添加学生到班级")
        void addStudent_teacher_returnsSuccess() {
            doNothing().when(classService).addStudentToClass(teacherDetails, 1L, 10L);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                Result<Void> result = classController.addStudent(1L, 10L);

                assertTrue(result.isSuccess());
                assertEquals("学生添加成功", result.getMessage());
                verify(classService).addStudentToClass(teacherDetails, 1L, 10L);
            }
        }

        @Test
        @DisplayName("添加失败 - 权限不足")
        void addStudent_noPermission_throwsException() {
            doThrow(new IllegalStateException("仅课程教师或管理员可管理"))
                    .when(classService).addStudentToClass(teacherDetails, 1L, 10L);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                IllegalStateException exception = assertThrows(IllegalStateException.class,
                        () -> classController.addStudent(1L, 10L));
                assertEquals("仅课程教师或管理员可管理", exception.getMessage());
            }
        }
    }

    // ==================== 移除班级学生 ====================

    @Nested
    @DisplayName("移除班级学生 - DELETE /api/classes/{classId}/students/{studentId}")
    class RemoveStudentTests {

        @Test
        @DisplayName("正常移除 - 管理员移除学生")
        void removeStudent_admin_returnsSuccess() {
            doNothing().when(classService).removeStudentFromClass(adminDetails, 1L, 10L);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                Result<Void> result = classController.removeStudent(1L, 10L);

                assertTrue(result.isSuccess());
                assertEquals("学生移除成功", result.getMessage());
                verify(classService).removeStudentFromClass(adminDetails, 1L, 10L);
            }
        }

        @Test
        @DisplayName("移除失败 - 班级不存在")
        void removeStudent_classNotFound_throwsException() {
            doThrow(new IllegalArgumentException("班级不存在"))
                    .when(classService).removeStudentFromClass(adminDetails, 999L, 10L);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> classController.removeStudent(999L, 10L));
                assertEquals("班级不存在", exception.getMessage());
            }
        }
    }

    // ==================== 批量添加班级学生 ====================

    @Nested
    @DisplayName("批量添加班级学生 - POST /api/classes/{classId}/students/batch")
    class BatchAddStudentsTests {

        @Test
        @DisplayName("正常批量添加 - 教师批量添加学生")
        void batchAddStudents_teacher_returnsSuccess() {
            List<Long> studentIds = List.of(10L, 11L, 12L);
            doNothing().when(classService).batchAddStudentsToClass(teacherDetails, 1L, studentIds);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                Result<Void> result = classController.batchAddStudents(1L, studentIds);

                assertTrue(result.isSuccess());
                assertEquals("学生批量添加成功", result.getMessage());
                verify(classService).batchAddStudentsToClass(teacherDetails, 1L, studentIds);
            }
        }

        @Test
        @DisplayName("批量添加失败 - 权限不足")
        void batchAddStudents_noPermission_throwsException() {
            List<Long> studentIds = List.of(10L, 11L);
            doThrow(new IllegalStateException("权限不足"))
                    .when(classService).batchAddStudentsToClass(teacherDetails, 1L, studentIds);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                IllegalStateException exception = assertThrows(IllegalStateException.class,
                        () -> classController.batchAddStudents(1L, studentIds));
                assertEquals("权限不足", exception.getMessage());
            }
        }
    }

    // ==================== 获取班级学生列表 ====================

    @Nested
    @DisplayName("获取班级学生列表 - GET /api/classes/{classId}/students")
    class GetStudentsTests {

        @Test
        @DisplayName("正常获取 - 返回班级学生ID列表")
        void getStudents_hasPermission_returnsStudentIds() {
            List<Long> studentIds = List.of(10L, 11L, 12L);
            when(classService.getStudentIdsForClass(adminDetails, 1L)).thenReturn(studentIds);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                Result<List<Long>> result = classController.getStudents(1L);

                assertTrue(result.isSuccess());
                assertEquals(3, result.getData().size());
                assertTrue(result.getData().contains(10L));
                verify(classService).getStudentIdsForClass(adminDetails, 1L);
            }
        }

        @Test
        @DisplayName("获取失败 - 无权查看班级")
        void getStudents_noPermission_throwsException() {
            when(classService.getStudentIdsForClass(studentDetails, 999L))
                    .thenThrow(new IllegalStateException("无权查看该班级"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                IllegalStateException exception = assertThrows(IllegalStateException.class,
                        () -> classController.getStudents(999L));
                assertEquals("无权查看该班级", exception.getMessage());
            }
        }
    }
}
