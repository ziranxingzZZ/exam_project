package com.example.backend.controller;

import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.course.Course;
import com.example.backend.course.CourseService;
import com.example.backend.course.dto.CreateCourseRequest;
import com.example.backend.course.dto.UpdateCourseRequest;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CourseController 单元测试")
class CourseControllerTest {

    @Mock
    private CourseService courseService;

    @InjectMocks
    private CourseController courseController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private static final Long TEACHER_ID = 1L;
    private static final Long STUDENT_ID = 10L;
    private static final Long ADMIN_ID = 99L;
    private static final Long COURSE_ID = 100L;
    private static final Long TEACHER2_ID = 2L;

    private ExamUserDetails teacherDetails;
    private ExamUserDetails studentDetails;
    private ExamUserDetails adminDetails;

    @BeforeEach
    void setUp() {
        teacherDetails = new ExamUserDetails(TEACHER_ID, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        studentDetails = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
        adminDetails = new ExamUserDetails(ADMIN_ID, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        securityUtilMock = mockStatic(SecurityUtil.class);
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
        SecurityContextHolder.clearContext();
    }

    // ── Helper methods ──────────────────────────────────────────────────

    private Course buildCourse(Long id, String name, String code) {
        Course course = new Course();
        course.setId(id);
        course.setName(name);
        course.setCode(code);
        course.setDescription("测试课程描述");
        course.setCredit(3);
        course.setCreatedBy(TEACHER_ID);
        course.setCreatedAt(LocalDateTime.now());
        course.setUpdatedAt(LocalDateTime.now());
        course.setDeleted(0);
        course.setPublished(0);
        return course;
    }

    private CreateCourseRequest buildCreateRequest() {
        return new CreateCourseRequest("高等数学", "MATH101", "数学基础课程", 3, false);
    }

    private UpdateCourseRequest buildUpdateRequest() {
        return new UpdateCourseRequest("线性代数", "MATH102", "代数基础课程", 4);
    }

    // ════════════════════════════════════════════════════════════════════
    //  list() - 获取课程列表
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("获取课程列表 - list()")
    class ListTests {

        @Test
        @DisplayName("管理员获取课程列表 - 正常返回")
        void list_asAdmin_shouldReturnCourses() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            Course course = buildCourse(COURSE_ID, "高等数学", "MATH101");
            when(courseService.listForActor(adminDetails)).thenReturn(List.of(course));

            Result<List<Course>> result = courseController.list();

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertEquals(1, result.getData().size());
            assertEquals(COURSE_ID, result.getData().get(0).getId());
        }

        @Test
        @DisplayName("教师获取课程列表 - 仅返回关联课程")
        void list_asTeacher_shouldReturnOnlyRelatedCourses() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Course course = buildCourse(COURSE_ID, "高等数学", "MATH101");
            when(courseService.listForActor(teacherDetails)).thenReturn(List.of(course));

            Result<List<Course>> result = courseController.list();

            assertTrue(result.isSuccess());
            assertEquals(1, result.getData().size());
            assertEquals(COURSE_ID, result.getData().get(0).getId());
        }

        @Test
        @DisplayName("学生获取课程列表 - 返回空列表")
        void list_asStudent_noEnrollment_shouldReturnEmpty() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
            when(courseService.listForActor(studentDetails)).thenReturn(List.of());

            Result<List<Course>> result = courseController.list();

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertTrue(result.getData().isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listPaged() - 分页获取课程列表
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("分页获取课程列表 - listPaged()")
    class ListPagedTests {

        @Test
        @DisplayName("管理员分页获取课程列表 - 成功")
        void listPaged_asAdmin_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            Course course = buildCourse(COURSE_ID, "高等数学", "MATH101");
            PageResult<Course> pageResult = PageResult.ok(List.of(course), 1, 1, 20);
            when(courseService.listForActorPaged(adminDetails, 1, 20, null)).thenReturn(pageResult);

            PageResult<Course> result = courseController.listPaged(1, 20, null);

            assertTrue(result.isSuccess());
            assertEquals(1, result.getTotal());
            assertEquals(1, result.getRecords().size());
        }

        @Test
        @DisplayName("带关键字分页查询课程 - 成功")
        void listPaged_withKeyword_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            Course course = buildCourse(COURSE_ID, "高等数学", "MATH101");
            PageResult<Course> pageResult = PageResult.ok(List.of(course), 1, 1, 20);
            when(courseService.listForActorPaged(adminDetails, 1, 20, "数学")).thenReturn(pageResult);

            PageResult<Course> result = courseController.listPaged(1, 20, "数学");

            assertTrue(result.isSuccess());
            assertEquals(1, result.getRecords().size());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  get() - 根据ID获取课程
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("根据ID获取课程 - get()")
    class GetTests {

        @Test
        @DisplayName("获取课程详情 - 成功")
        void get_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            Course course = buildCourse(COURSE_ID, "高等数学", "MATH101");
            doNothing().when(courseService).assertCanViewCourse(adminDetails, COURSE_ID);
            when(courseService.getByIdOrThrow(COURSE_ID)).thenReturn(course);

            Result<Course> result = courseController.get(COURSE_ID);

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertEquals(COURSE_ID, result.getData().getId());
            assertEquals("高等数学", result.getData().getName());
        }

        @Test
        @DisplayName("获取不存在的课程 - 抛出异常")
        void get_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            doNothing().when(courseService).assertCanViewCourse(adminDetails, 999L);
            when(courseService.getByIdOrThrow(999L)).thenThrow(new IllegalArgumentException("课程不存在"));

            assertThrows(IllegalArgumentException.class, () -> courseController.get(999L));
        }

        @Test
        @DisplayName("无权查看课程 - 抛出异常")
        void get_noPermission_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
            doThrow(new IllegalStateException("无权查看该课程"))
                    .when(courseService).assertCanViewCourse(studentDetails, COURSE_ID);

            assertThrows(IllegalStateException.class, () -> courseController.get(COURSE_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  create() - 创建课程
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("创建课程 - create()")
    class CreateTests {

        @Test
        @DisplayName("教师创建课程 - 成功")
        void create_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            CreateCourseRequest request = buildCreateRequest();
            Course course = buildCourse(COURSE_ID, "高等数学", "MATH101");
            when(courseService.create(teacherDetails, request)).thenReturn(course);

            Result<Course> result = courseController.create(request);

            assertTrue(result.isSuccess());
            assertEquals("课程创建成功", result.getMessage());
            assertNotNull(result.getData());
            assertEquals(COURSE_ID, result.getData().getId());
        }

        @Test
        @DisplayName("管理员创建课程 - 成功")
        void create_asAdmin_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            CreateCourseRequest request = buildCreateRequest();
            Course course = buildCourse(COURSE_ID, "高等数学", "MATH101");
            when(courseService.create(adminDetails, request)).thenReturn(course);

            Result<Course> result = courseController.create(request);

            assertTrue(result.isSuccess());
            assertEquals("课程创建成功", result.getMessage());
        }

        @Test
        @DisplayName("创建课程 - 编码重复时抛出异常")
        void create_duplicateCode_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            CreateCourseRequest request = buildCreateRequest();
            when(courseService.create(teacherDetails, request))
                    .thenThrow(new IllegalArgumentException("课程编码已存在: MATH101"));

            assertThrows(IllegalArgumentException.class, () -> courseController.create(request));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  update() - 更新课程
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("更新课程 - update()")
    class UpdateTests {

        @Test
        @DisplayName("教师更新课程 - 成功")
        void update_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UpdateCourseRequest request = buildUpdateRequest();
            Course course = buildCourse(COURSE_ID, "线性代数", "MATH102");
            when(courseService.update(teacherDetails, COURSE_ID, request)).thenReturn(course);

            Result<Course> result = courseController.update(COURSE_ID, request);

            assertTrue(result.isSuccess());
            assertEquals("课程更新成功", result.getMessage());
            assertEquals("线性代数", result.getData().getName());
        }

        @Test
        @DisplayName("更新不存在的课程 - 抛出异常")
        void update_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UpdateCourseRequest request = buildUpdateRequest();
            when(courseService.update(teacherDetails, 999L, request))
                    .thenThrow(new IllegalArgumentException("课程不存在"));

            assertThrows(IllegalArgumentException.class, () -> courseController.update(999L, request));
        }

        @Test
        @DisplayName("非课程教师更新课程 - 权限拒绝")
        void update_notCourseTeacher_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UpdateCourseRequest request = buildUpdateRequest();
            when(courseService.update(teacherDetails, COURSE_ID, request))
                    .thenThrow(new IllegalStateException("仅课程教师或管理员可管理"));

            assertThrows(IllegalStateException.class, () -> courseController.update(COURSE_ID, request));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  delete() - 删除课程
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("删除课程 - delete()")
    class DeleteTests {

        @Test
        @DisplayName("管理员删除课程 - 成功")
        void delete_asAdmin_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            doNothing().when(courseService).delete(adminDetails, COURSE_ID);

            Result<Void> result = courseController.delete(COURSE_ID);

            assertTrue(result.isSuccess());
            assertEquals("课程删除成功", result.getMessage());
            assertNull(result.getData());
        }

        @Test
        @DisplayName("删除不存在的课程 - 抛出异常")
        void delete_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            doThrow(new IllegalArgumentException("课程不存在")).when(courseService).delete(adminDetails, 999L);

            assertThrows(IllegalArgumentException.class, () -> courseController.delete(999L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  addTeacher() / removeTeacher() - 课程教师管理
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("课程教师管理 - addTeacher / removeTeacher")
    class TeacherManagementTests {

        @Test
        @DisplayName("添加课程教师 - 成功")
        void addTeacher_shouldSucceed() {
            doNothing().when(courseService).addTeacherToCourse(COURSE_ID, TEACHER2_ID);

            Result<Void> result = courseController.addTeacher(COURSE_ID, TEACHER2_ID);

            assertTrue(result.isSuccess());
            assertEquals("教师添加成功", result.getMessage());
            verify(courseService).addTeacherToCourse(COURSE_ID, TEACHER2_ID);
        }

        @Test
        @DisplayName("移除课程教师 - 成功")
        void removeTeacher_shouldSucceed() {
            doNothing().when(courseService).removeTeacherFromCourse(COURSE_ID, TEACHER2_ID);

            Result<Void> result = courseController.removeTeacher(COURSE_ID, TEACHER2_ID);

            assertTrue(result.isSuccess());
            assertEquals("教师移除成功", result.getMessage());
            verify(courseService).removeTeacherFromCourse(COURSE_ID, TEACHER2_ID);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getTeachers() - 获取课程教师列表
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("获取课程教师列表 - getTeachers()")
    class GetTeachersTests {

        @Test
        @DisplayName("获取课程教师ID列表 - 成功")
        void getTeachers_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            doNothing().when(courseService).assertCanViewCourse(adminDetails, COURSE_ID);
            when(courseService.getTeacherIdsForCourse(COURSE_ID)).thenReturn(List.of(TEACHER_ID, TEACHER2_ID));

            Result<List<Long>> result = courseController.getTeachers(COURSE_ID);

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertEquals(2, result.getData().size());
            assertTrue(result.getData().contains(TEACHER_ID));
            assertTrue(result.getData().contains(TEACHER2_ID));
        }

        @Test
        @DisplayName("课程无教师 - 返回空列表")
        void getTeachers_noTeachers_shouldReturnEmpty() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            doNothing().when(courseService).assertCanViewCourse(adminDetails, COURSE_ID);
            when(courseService.getTeacherIdsForCourse(COURSE_ID)).thenReturn(List.of());

            Result<List<Long>> result = courseController.getTeachers(COURSE_ID);

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertTrue(result.getData().isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  publishCourse() / unpublishCourse() - 课程发布管理
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("课程发布管理 - publishCourse / unpublishCourse")
    class PublishTests {

        @Test
        @DisplayName("发布课程 - 成功")
        void publishCourse_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(courseService).publishCourse(teacherDetails, COURSE_ID);

            Result<Void> result = courseController.publishCourse(COURSE_ID);

            assertTrue(result.isSuccess());
            assertEquals("课程发布成功", result.getMessage());
        }

        @Test
        @DisplayName("发布不存在的课程 - 抛出异常")
        void publishCourse_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doThrow(new IllegalArgumentException("课程不存在"))
                    .when(courseService).publishCourse(teacherDetails, 999L);

            assertThrows(IllegalArgumentException.class, () -> courseController.publishCourse(999L));
        }

        @Test
        @DisplayName("取消发布课程 - 成功")
        void unpublishCourse_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(courseService).unpublishCourse(teacherDetails, COURSE_ID);

            Result<Void> result = courseController.unpublishCourse(COURSE_ID);

            assertTrue(result.isSuccess());
            assertEquals("课程取消发布成功", result.getMessage());
        }

        @Test
        @DisplayName("非课程教师取消发布 - 权限拒绝")
        void unpublishCourse_notCourseTeacher_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doThrow(new IllegalStateException("仅课程教师或管理员可管理"))
                    .when(courseService).unpublishCourse(teacherDetails, COURSE_ID);

            assertThrows(IllegalStateException.class, () -> courseController.unpublishCourse(COURSE_ID));
        }
    }
}
