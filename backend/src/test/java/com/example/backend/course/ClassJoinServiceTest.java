package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.ClassJoinRequestMapper;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseMapper;
import com.example.backend.mapper.CourseTeacherMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.Role;
import com.example.backend.user.dto.UserResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClassJoinServiceTest {

    @Mock
    private ClassJoinRequestMapper joinRequestMapper;
    @Mock
    private ClassMapper classMapper;
    @Mock
    private ClassStudentMapper classStudentMapper;
    @Mock
    private CourseMapper courseMapper;
    @Mock
    private CourseTeacherMapper courseTeacherMapper;
    @Mock
    private ExamUserService userService;

    @InjectMocks
    private ClassJoinService classJoinService;

    private ExamUserDetails adminActor;
    private ExamUserDetails teacherActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() {
        adminActor = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        teacherActor = new ExamUserDetails(2L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        studentActor = new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());
    }

    // ---- helpers ----

    private Course buildCourse(Long id, String name, String code, int published) {
        Course course = new Course();
        course.setId(id);
        course.setName(name);
        course.setCode(code);
        course.setPublished(published);
        course.setDeleted(0);
        return course;
    }

    private Class buildClass(Long id, String name, String code, Long courseId) {
        Class clazz = new Class();
        clazz.setId(id);
        clazz.setName(name);
        clazz.setCode(code);
        clazz.setCourseId(courseId);
        clazz.setDeleted(0);
        return clazz;
    }

    private ClassJoinRequest buildJoinRequest(Long id, Long studentId, Long classId, String status) {
        ClassJoinRequest req = new ClassJoinRequest();
        req.setId(id);
        req.setStudentId(studentId);
        req.setClassId(classId);
        req.setStatus(status);
        req.setMessage("申请加入");
        req.setCreatedAt(LocalDateTime.now());
        return req;
    }

    private CourseTeacher buildCourseTeacher(Long id, Long courseId, Long teacherId) {
        CourseTeacher ct = new CourseTeacher();
        ct.setId(id);
        ct.setCourseId(courseId);
        ct.setTeacherId(teacherId);
        return ct;
    }

    // ==================== searchPublishedCourses ====================

    @Nested
    @DisplayName("搜索已发布课程")
    class SearchPublishedCoursesTests {

        @Test
        @DisplayName("有已发布课程时返回分页结果")
        void shouldReturnPagedCourses() {
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            Page<Course> coursePage = new Page<>(1, 10);
            coursePage.setRecords(List.of(course));
            coursePage.setTotal(1);
            when(courseMapper.selectPage(any(Page.class), any(QueryWrapper.class))).thenReturn(coursePage);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(buildClass(10L, "A班", "A", 1L)));

            PageResult<Map<String, Object>> result = classJoinService.searchPublishedCourses(null, 1, 10);

            assertTrue(result.isSuccess());
            assertEquals(1, result.getRecords().size());
            assertEquals(1, result.getTotal());
            assertEquals(1, result.getRecords().get(0).get("classCount"));
        }

        @Test
        @DisplayName("带关键词搜索时正确过滤")
        void shouldFilterByKeyword() {
            Course course = buildCourse(1L, "高等数学", "MATH101", 1);
            Page<Course> coursePage = new Page<>(1, 10);
            coursePage.setRecords(List.of(course));
            coursePage.setTotal(1);
            when(courseMapper.selectPage(any(Page.class), any(QueryWrapper.class))).thenReturn(coursePage);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            PageResult<Map<String, Object>> result = classJoinService.searchPublishedCourses("数学", 1, 10);

            assertTrue(result.isSuccess());
            verify(courseMapper).selectPage(any(Page.class), any(QueryWrapper.class));
        }

        @Test
        @DisplayName("无已发布课程时返回空结果")
        void shouldReturnEmptyWhenNoCourses() {
            Page<Course> coursePage = new Page<>(1, 10);
            coursePage.setRecords(List.of());
            coursePage.setTotal(0);
            when(courseMapper.selectPage(any(Page.class), any(QueryWrapper.class))).thenReturn(coursePage);

            PageResult<Map<String, Object>> result = classJoinService.searchPublishedCourses(null, 1, 10);

            assertTrue(result.getRecords().isEmpty());
            assertEquals(0, result.getTotal());
        }
    }

    // ==================== searchClassesByCourse ====================

    @Nested
    @DisplayName("按课程搜索班级")
    class SearchClassesByCourseTests {

        @Test
        @DisplayName("课程不存在时抛出异常")
        void shouldThrowWhenCourseNotFound() {
            when(courseMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classJoinService.searchClassesByCourse(999L, 3L));
            assertTrue(ex.getMessage().contains("课程不存在"));
        }

        @Test
        @DisplayName("课程未发布时抛出异常")
        void shouldThrowWhenCourseNotPublished() {
            Course course = buildCourse(1L, "数学", "MATH101", 0);
            when(courseMapper.selectById(1L)).thenReturn(course);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classJoinService.searchClassesByCourse(1L, 3L));
            assertTrue(ex.getMessage().contains("未发布"));
        }

        @Test
        @DisplayName("正常返回班级列表并标记学生状态")
        void shouldReturnClassesWithStudentStatus() {
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(clazz));
            // selectCount is called twice: once for studentCount, once for isEnrolled
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);
            when(joinRequestMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            List<Map<String, Object>> result = classJoinService.searchClassesByCourse(1L, 3L);

            assertEquals(1, result.size());
            assertEquals(10L, result.get(0).get("id"));
            assertEquals("数学", result.get(0).get("courseName"));
            assertEquals(true, result.get(0).get("isEnrolled"));
            assertEquals(false, result.get(0).get("hasPendingRequest"));
        }
    }

    // ==================== submitJoinRequest ====================

    @Nested
    @DisplayName("提交加入申请")
    class SubmitJoinRequestTests {

        @Test
        @DisplayName("班级不存在时抛出异常")
        void shouldThrowWhenClassNotFound() {
            when(classMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classJoinService.submitJoinRequest(3L, 999L, "申请加入"));
            assertTrue(ex.getMessage().contains("班级不存在"));
        }

        @Test
        @DisplayName("班级已删除时抛出异常")
        void shouldThrowWhenClassDeleted() {
            Class clazz = buildClass(10L, "A班", "A", 1L);
            clazz.setDeleted(1);
            when(classMapper.selectById(10L)).thenReturn(clazz);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classJoinService.submitJoinRequest(3L, 10L, "申请加入"));
            assertTrue(ex.getMessage().contains("班级不存在"));
        }

        @Test
        @DisplayName("课程未发布时抛出异常")
        void shouldThrowWhenCourseNotPublished() {
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 0);
            when(courseMapper.selectById(1L)).thenReturn(course);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classJoinService.submitJoinRequest(3L, 10L, "申请加入"));
            assertTrue(ex.getMessage().contains("未发布"));
        }

        @Test
        @DisplayName("学生已在班级中时抛出异常")
        void shouldThrowWhenAlreadyEnrolled() {
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classJoinService.submitJoinRequest(3L, 10L, "申请加入"));
            assertTrue(ex.getMessage().contains("已经是该班级的成员"));
        }

        @Test
        @DisplayName("已有待审核申请时抛出异常")
        void shouldThrowWhenPendingRequestExists() {
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(joinRequestMapper.selectOne(any(QueryWrapper.class)))
                    .thenReturn(buildJoinRequest(1L, 3L, 10L, "PENDING"));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classJoinService.submitJoinRequest(3L, 10L, "申请加入"));
            assertTrue(ex.getMessage().contains("已提交过申请"));
        }

        @Test
        @DisplayName("正常提交申请成功")
        void shouldSubmitSuccessfully() {
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(joinRequestMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            when(joinRequestMapper.insert(any(ClassJoinRequest.class))).thenReturn(1);

            ClassJoinRequest result = classJoinService.submitJoinRequest(3L, 10L, "申请加入");

            assertNotNull(result);
            assertEquals("PENDING", result.getStatus());
            assertEquals(10L, result.getClassId());
            assertEquals(3L, result.getStudentId());
            assertEquals("申请加入", result.getMessage());
            verify(joinRequestMapper).insert(any(ClassJoinRequest.class));
        }
    }

    // ==================== approveJoinRequest ====================

    @Nested
    @DisplayName("审批加入申请")
    class ApproveJoinRequestTests {

        @Test
        @DisplayName("申请不存在时抛出异常")
        void shouldThrowWhenRequestNotFound() {
            when(joinRequestMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classJoinService.approveJoinRequest(adminActor, 999L));
            assertTrue(ex.getMessage().contains("申请不存在"));
        }

        @Test
        @DisplayName("申请已被处理时抛出异常")
        void shouldThrowWhenRequestAlreadyProcessed() {
            ClassJoinRequest req = buildJoinRequest(1L, 3L, 10L, "APPROVED");
            when(joinRequestMapper.selectById(1L)).thenReturn(req);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classJoinService.approveJoinRequest(adminActor, 1L));
            assertTrue(ex.getMessage().contains("已被处理"));
        }

        @Test
        @DisplayName("管理员审批成功并添加学生到班级")
        void shouldApproveAndAddStudent() {
            ClassJoinRequest req = buildJoinRequest(1L, 3L, 10L, "PENDING");
            when(joinRequestMapper.selectById(1L)).thenReturn(req);
            when(joinRequestMapper.updateById(any(ClassJoinRequest.class))).thenReturn(1);
            when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

            classJoinService.approveJoinRequest(adminActor, 1L);

            verify(joinRequestMapper).updateById(argThat(r -> "APPROVED".equals(r.getStatus())));
            verify(classStudentMapper).insert(any(ClassStudent.class));
        }

        @Test
        @DisplayName("非管理员非授课教师审批时抛出权限异常")
        void shouldThrowWhenNoPermission() {
            ClassJoinRequest req = buildJoinRequest(1L, 3L, 10L, "PENDING");
            when(joinRequestMapper.selectById(1L)).thenReturn(req);
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);
            when(courseTeacherMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classJoinService.approveJoinRequest(teacherActor, 1L));
            assertTrue(ex.getMessage().contains("没有权限"));
        }
    }

    // ==================== rejectJoinRequest ====================

    @Nested
    @DisplayName("拒绝加入申请")
    class RejectJoinRequestTests {

        @Test
        @DisplayName("申请不存在时抛出异常")
        void shouldThrowWhenRequestNotFound() {
            when(joinRequestMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classJoinService.rejectJoinRequest(adminActor, 999L, "不符合要求"));
            assertTrue(ex.getMessage().contains("申请不存在"));
        }

        @Test
        @DisplayName("申请已被处理时抛出异常")
        void shouldThrowWhenRequestAlreadyProcessed() {
            ClassJoinRequest req = buildJoinRequest(1L, 3L, 10L, "REJECTED");
            when(joinRequestMapper.selectById(1L)).thenReturn(req);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classJoinService.rejectJoinRequest(adminActor, 1L, "不符合要求"));
            assertTrue(ex.getMessage().contains("已被处理"));
        }

        @Test
        @DisplayName("管理员拒绝申请成功并设置拒绝原因")
        void shouldRejectWithReason() {
            ClassJoinRequest req = buildJoinRequest(1L, 3L, 10L, "PENDING");
            when(joinRequestMapper.selectById(1L)).thenReturn(req);
            when(joinRequestMapper.updateById(any(ClassJoinRequest.class))).thenReturn(1);

            classJoinService.rejectJoinRequest(adminActor, 1L, "不符合要求");

            verify(joinRequestMapper).updateById(argThat(r ->
                    "REJECTED".equals(r.getStatus()) && "不符合要求".equals(r.getRejectReason())));
            verify(classStudentMapper, never()).insert(any());
        }
    }

    // ==================== getMyJoinRequests ====================

    @Nested
    @DisplayName("查询我的加入申请")
    class GetMyJoinRequestsTests {

        @Test
        @DisplayName("返回学生的申请列表")
        void shouldReturnStudentRequests() {
            ClassJoinRequest req = buildJoinRequest(1L, 3L, 10L, "PENDING");
            Page<ClassJoinRequest> reqPage = new Page<>(1, 10);
            reqPage.setRecords(List.of(req));
            reqPage.setTotal(1);
            when(joinRequestMapper.selectPage(any(Page.class), any(QueryWrapper.class))).thenReturn(reqPage);
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);

            PageResult<Map<String, Object>> result = classJoinService.getMyJoinRequests(3L, 1, 10);

            assertTrue(result.isSuccess());
            assertEquals(1, result.getRecords().size());
            assertEquals("PENDING", result.getRecords().get(0).get("status"));
            assertEquals("A班", result.getRecords().get(0).get("className"));
            assertEquals("数学", result.getRecords().get(0).get("courseName"));
        }

        @Test
        @DisplayName("无申请时返回空列表")
        void shouldReturnEmptyWhenNoRequests() {
            Page<ClassJoinRequest> reqPage = new Page<>(1, 10);
            reqPage.setRecords(List.of());
            reqPage.setTotal(0);
            when(joinRequestMapper.selectPage(any(Page.class), any(QueryWrapper.class))).thenReturn(reqPage);

            PageResult<Map<String, Object>> result = classJoinService.getMyJoinRequests(3L, 1, 10);

            assertTrue(result.getRecords().isEmpty());
            assertEquals(0, result.getTotal());
        }
    }

    // ==================== getPendingRequestsForTeacher ====================

    @Nested
    @DisplayName("查询教师待审核申请")
    class GetPendingRequestsForTeacherTests {

        @Test
        @DisplayName("无可管理班级时返回空结果")
        void shouldReturnEmptyWhenNoManageableClasses() {
            when(courseTeacherMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            PageResult<Map<String, Object>> result = classJoinService.getPendingRequestsForTeacher(teacherActor, null, 1, 10);

            assertTrue(result.getRecords().isEmpty());
            assertEquals(0, result.getTotal());
        }

        @Test
        @DisplayName("管理员可查看所有待审核申请")
        void shouldReturnAllPendingForAdmin() {
            ClassJoinRequest req = buildJoinRequest(1L, 3L, 10L, "PENDING");
            Page<ClassJoinRequest> reqPage = new Page<>(1, 10);
            reqPage.setRecords(List.of(req));
            reqPage.setTotal(1);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(buildClass(10L, "A班", "A", 1L)));
            when(joinRequestMapper.selectPage(any(Page.class), any(QueryWrapper.class))).thenReturn(reqPage);
            ExamUser student = new ExamUser();
            student.setId(3L);
            student.setUsername("student1");
            student.setRealName("张三");
            when(userService.getByIdOrThrow(3L)).thenReturn(student);
            when(classMapper.selectById(10L)).thenReturn(buildClass(10L, "A班", "A", 1L));
            when(courseMapper.selectById(1L)).thenReturn(buildCourse(1L, "数学", "MATH101", 1));

            PageResult<Map<String, Object>> result = classJoinService.getPendingRequestsForTeacher(adminActor, null, 1, 10);

            assertTrue(result.isSuccess());
            assertEquals(1, result.getRecords().size());
            assertEquals("张三", result.getRecords().get(0).get("studentRealName"));
        }
    }

    // ==================== addStudentByUsername ====================

    @Nested
    @DisplayName("通过用户名添加学生")
    class AddStudentByUsernameTests {

        @Test
        @DisplayName("用户不存在时抛出异常")
        void shouldThrowWhenUserNotFound() {
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);
            CourseTeacher ct = buildCourseTeacher(1L, 1L, 2L);
            when(courseTeacherMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(userService.getByUsername("unknown")).thenThrow(new IllegalArgumentException("用户不存在: unknown"));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classJoinService.addStudentByUsername(teacherActor, 10L, "unknown"));
            assertTrue(ex.getMessage().contains("用户不存在"));
        }

        @Test
        @DisplayName("用户不是学生时抛出异常")
        void shouldThrowWhenUserNotStudent() {
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);
            when(courseTeacherMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            ExamUser teacherUser = new ExamUser();
            teacherUser.setId(5L);
            teacherUser.setUsername("teacherUser");
            teacherUser.setRole(Role.TEACHER);
            when(userService.getByUsername("teacherUser")).thenReturn(teacherUser);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classJoinService.addStudentByUsername(teacherActor, 10L, "teacherUser"));
            assertTrue(ex.getMessage().contains("不是学生"));
        }

        @Test
        @DisplayName("学生已在班级中时抛出异常")
        void shouldThrowWhenStudentAlreadyInClass() {
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);
            when(courseTeacherMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            ExamUser student = new ExamUser();
            student.setId(3L);
            student.setUsername("student1");
            student.setRole(Role.STUDENT);
            when(userService.getByUsername("student1")).thenReturn(student);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classJoinService.addStudentByUsername(teacherActor, 10L, "student1"));
            assertTrue(ex.getMessage().contains("已在班级中"));
        }

        @Test
        @DisplayName("管理员添加学生成功")
        void shouldAddStudentSuccessfully() {
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);
            ExamUser student = new ExamUser();
            student.setId(3L);
            student.setUsername("student1");
            student.setRole(Role.STUDENT);
            when(userService.getByUsername("student1")).thenReturn(student);

            classJoinService.addStudentByUsername(adminActor, 10L, "student1");

            verify(classStudentMapper).insert(any(ClassStudent.class));
        }
    }

    // ==================== batchAddStudentsByUsernames ====================

    @Nested
    @DisplayName("批量通过用户名添加学生")
    class BatchAddStudentsByUsernamesTests {

        @Test
        @DisplayName("批量添加遇到不存在用户时抛出异常")
        void shouldThrowWhenUserNotFound() {
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);
            ExamUser validStudent = new ExamUser();
            validStudent.setId(3L);
            validStudent.setUsername("student1");
            validStudent.setRole(Role.STUDENT);
            when(userService.getByUsername("student1")).thenReturn(validStudent);
            when(userService.getByUsername("unknown")).thenThrow(new IllegalArgumentException("用户不存在: unknown"));

            // getByUsername throws for unknown user, and batchAddStudentsByUsernames doesn't catch it
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classJoinService.batchAddStudentsByUsernames(adminActor, 10L, List.of("student1", "unknown")));
            assertTrue(ex.getMessage().contains("用户不存在"));
        }

        @Test
        @DisplayName("批量添加跳过已在班级中的学生")
        void shouldSkipAlreadyEnrolled() {
            ExamUser student1 = new ExamUser();
            student1.setId(3L);
            student1.setUsername("student1");
            student1.setRole(Role.STUDENT);
            ExamUser student2 = new ExamUser();
            student2.setId(4L);
            student2.setUsername("student2");
            student2.setRole(Role.STUDENT);
            when(userService.getByUsername("student1")).thenReturn(student1);
            when(userService.getByUsername("student2")).thenReturn(student2);
            // student1 already enrolled
            when(classStudentMapper.selectCount(any(QueryWrapper.class)))
                    .thenReturn(1L)  // student1 already enrolled
                    .thenReturn(0L); // student2 not enrolled
            when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

            classJoinService.batchAddStudentsByUsernames(adminActor, 10L, List.of("student1", "student2"));

            verify(classStudentMapper, times(1)).insert(any(ClassStudent.class));
        }

        @Test
        @DisplayName("批量添加跳过空白用户名")
        void shouldSkipBlankUsernames() {
            ExamUser student = new ExamUser();
            student.setId(3L);
            student.setUsername("student1");
            student.setRole(Role.STUDENT);
            when(userService.getByUsername("student1")).thenReturn(student);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

            classJoinService.batchAddStudentsByUsernames(adminActor, 10L, java.util.Arrays.asList("student1", "  ", null));

            verify(classStudentMapper, times(1)).insert(any(ClassStudent.class));
        }
    }

    // ==================== searchPlatformStudents ====================

    @Nested
    @DisplayName("搜索平台学生")
    class SearchPlatformStudentsTests {

        @Test
        @DisplayName("返回搜索到的学生列表")
        void shouldReturnStudentList() {
            UserResponse dto = new UserResponse(3L, "student1", Role.STUDENT, "张三", "2024001", null, null, null, 1);
            when(userService.searchStudents("张")).thenReturn(List.of(dto));

            List<Map<String, Object>> result = classJoinService.searchPlatformStudents("张");

            assertEquals(1, result.size());
            assertEquals(3L, result.get(0).get("id"));
            assertEquals("student1", result.get(0).get("username"));
            assertEquals("张三", result.get(0).get("realName"));
        }

        @Test
        @DisplayName("无匹配学生时返回空列表")
        void shouldReturnEmptyWhenNoMatch() {
            when(userService.searchStudents("不存在的名字")).thenReturn(List.of());

            List<Map<String, Object>> result = classJoinService.searchPlatformStudents("不存在的名字");

            assertTrue(result.isEmpty());
        }
    }

    // ==================== assertCanManageClass (via approve/reject) ====================

    @Nested
    @DisplayName("权限校验")
    class PermissionTests {

        @Test
        @DisplayName("班级不存在时权限校验失败")
        void shouldFailWhenClassNotFound() {
            ClassJoinRequest req = buildJoinRequest(1L, 3L, 999L, "PENDING");
            when(joinRequestMapper.selectById(1L)).thenReturn(req);
            when(classMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classJoinService.approveJoinRequest(teacherActor, 1L));
            assertTrue(ex.getMessage().contains("班级不存在"));
        }

        @Test
        @DisplayName("授课教师有权限管理班级")
        void shouldAllowTeacherWithPermission() {
            ClassJoinRequest req = buildJoinRequest(1L, 3L, 10L, "PENDING");
            when(joinRequestMapper.selectById(1L)).thenReturn(req);
            Class clazz = buildClass(10L, "A班", "A", 1L);
            when(classMapper.selectById(10L)).thenReturn(clazz);
            Course course = buildCourse(1L, "数学", "MATH101", 1);
            when(courseMapper.selectById(1L)).thenReturn(course);
            when(courseTeacherMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(joinRequestMapper.updateById(any(ClassJoinRequest.class))).thenReturn(1);
            when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

            assertDoesNotThrow(() -> classJoinService.approveJoinRequest(teacherActor, 1L));
            verify(joinRequestMapper).updateById(any(ClassJoinRequest.class));
        }
    }
}
