package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.Class;
import com.example.backend.course.ClassService;
import com.example.backend.course.ClassStudent;
import com.example.backend.course.Course;
import com.example.backend.course.CourseNotice;
import com.example.backend.course.CourseNoticeRead;
import com.example.backend.course.CourseService;
import com.example.backend.course.StudentViewService;
import com.example.backend.course.dto.CourseDashboard;
import com.example.backend.course.dto.NotificationSummary;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamClass;
import com.example.backend.homework.Homework;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseNoticeMapper;
import com.example.backend.mapper.CourseNoticeReadMapper;
import com.example.backend.mapper.CourseTeacherMapper;
import com.example.backend.mapper.CourseTeacherMapper;
import com.example.backend.mapper.ExamClassMapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.HomeworkMapper;
import com.example.backend.security.ExamUserDetails;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentViewServiceTest {

    @Mock private CourseService courseService;
    @Mock private ClassService classService;
    @Mock private ExamUserService userService;
    @Mock private ClassMapper classMapper;
    @Mock private CourseTeacherMapper courseTeacherMapper;
    @Mock private ClassStudentMapper classStudentMapper;
    @Mock private CourseNoticeMapper courseNoticeMapper;
    @Mock private CourseNoticeReadMapper courseNoticeReadMapper;
    @Mock private ExamMapper examMapper;
    @Mock private ExamClassMapper examClassMapper;
    @Mock private HomeworkMapper homeworkMapper;

    @InjectMocks
    private StudentViewService studentViewService;

    private ExamUserDetails student;

    @BeforeEach
    void setUp() {
        student = new ExamUserDetails(10L, "student1", "hash", Role.STUDENT, 1, null, List.of());
    }

    // ---- helpers ----

    private Course buildCourse(Long id, String name, String code) {
        Course course = new Course();
        course.setId(id);
        course.setName(name);
        course.setCode(code);
        course.setDeleted(0);
        course.setPublished(1);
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

    private ClassStudent buildClassStudent(Long classId, Long studentId) {
        ClassStudent cs = new ClassStudent();
        cs.setClassId(classId);
        cs.setStudentId(studentId);
        return cs;
    }

    private ExamUser buildExamUser(Long id, String username, String realName, Role role) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setRealName(realName);
        user.setRole(role);
        return user;
    }

    private CourseNotice buildCourseNotice(Long id, Long courseId, String title, String content) {
        CourseNotice notice = new CourseNotice();
        notice.setId(id);
        notice.setCourseId(courseId);
        notice.setTitle(title);
        notice.setContent(content);
        notice.setPublished(1);
        notice.setPublishAt(LocalDateTime.now().minusDays(1));
        return notice;
    }

    private CourseNoticeRead buildCourseNoticeRead(Long noticeId, Long studentId) {
        CourseNoticeRead read = new CourseNoticeRead();
        read.setNoticeId(noticeId);
        read.setStudentId(studentId);
        read.setReadAt(LocalDateTime.now());
        return read;
    }

    private Exam buildExam(Long id, String name, LocalDateTime startAt, LocalDateTime endAt) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName(name);
        exam.setStartAt(startAt);
        exam.setEndAt(endAt);
        exam.setDurationMinutes(60);
        exam.setTotalScore(100);
        exam.setPublished(1);
        exam.setDeleted(0);
        return exam;
    }

    private ExamClass buildExamClass(Long id, Long examId, Long classId) {
        ExamClass ec = new ExamClass();
        ec.setId(id);
        ec.setExamId(examId);
        ec.setClassId(classId);
        return ec;
    }

    private Homework buildHomework(Long id, String name, Long courseId, LocalDateTime endAt) {
        Homework hw = new Homework();
        hw.setId(id);
        hw.setName(name);
        hw.setCourseId(courseId);
        hw.setEndAt(endAt);
        hw.setTotalScore(100);
        hw.setMaxSubmitCount(3);
        hw.setPublished(1);
        hw.setDeleted(0);
        return hw;
    }

    // ========================================================================
    // getStudentEnrolledClasses
    // ========================================================================

    @Nested
    @DisplayName("getStudentEnrolledClasses - 获取学生已加入的班级列表")
    class GetStudentEnrolledClassesTest {

        @Test
        @DisplayName("学生有加入班级时，返回对应的班级列表")
        void shouldReturnEnrolledClasses() {
            ClassStudent cs1 = buildClassStudent(100L, 10L);
            ClassStudent cs2 = buildClassStudent(200L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs1, cs2));

            Class class1 = buildClass(100L, "班级A", "CLS-A", 1L);
            Class class2 = buildClass(200L, "班级B", "CLS-B", 2L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(class1, class2));

            List<Class> result = studentViewService.getStudentEnrolledClasses(student);

            assertEquals(2, result.size());
            assertEquals("班级A", result.get(0).getName());
            assertEquals("班级B", result.get(1).getName());
        }

        @Test
        @DisplayName("学生未加入任何班级时，返回空列表")
        void shouldReturnEmptyWhenNoEnrollment() {
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of());

            List<Class> result = studentViewService.getStudentEnrolledClasses(student);

            assertTrue(result.isEmpty());
            verify(classMapper, never()).selectList(any());
        }
    }

    // ========================================================================
    // getStudentEnrolledCourses
    // ========================================================================

    @Nested
    @DisplayName("getStudentEnrolledCourses - 获取学生已选修的课程列表")
    class GetStudentEnrolledCoursesTest {

        @Test
        @DisplayName("学生有选修课程时，返回去重后的课程列表")
        void shouldReturnDistinctCourses() {
            ClassStudent cs1 = buildClassStudent(100L, 10L);
            ClassStudent cs2 = buildClassStudent(200L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs1, cs2));

            Class class1 = buildClass(100L, "班级A", "CLS-A", 1L);
            Class class2 = buildClass(200L, "班级B", "CLS-B", 1L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(class1, class2));

            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);

            List<Course> result = studentViewService.getStudentEnrolledCourses(student);

            assertEquals(1, result.size());
            assertEquals("数学", result.get(0).getName());
        }

        @Test
        @DisplayName("学生未选修任何课程时，返回空列表")
        void shouldReturnEmptyWhenNoCourses() {
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of());

            List<Course> result = studentViewService.getStudentEnrolledCourses(student);

            assertTrue(result.isEmpty());
        }
    }

    // ========================================================================
    // getStudentCourseDetail
    // ========================================================================

    @Nested
    @DisplayName("getStudentCourseDetail - 获取学生课程详情")
    class GetStudentCourseDetailTest {

        @Test
        @DisplayName("学生已选修该课程时，返回课程详情含教师和班级")
        void shouldReturnDetailWhenEnrolled() {
            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);

            ClassStudent cs = buildClassStudent(100L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs));
            Class enrolledClass = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(enrolledClass));

            when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(50L));
            ExamUser teacher = buildExamUser(50L, "teacher1", "张老师", Role.TEACHER);
            when(userService.getExamUsersByIds(List.of(50L))).thenReturn(List.of(teacher));

            StudentViewService.StudentCourseDetail detail =
                    studentViewService.getStudentCourseDetail(student, 1L);

            assertNotNull(detail);
            assertEquals("数学", detail.course().getName());
            assertEquals(1, detail.teachers().size());
            assertEquals("张老师", detail.teachers().get(0).realName());
            assertEquals(1, detail.classes().size());
        }

        @Test
        @DisplayName("学生未选修该课程时，抛出IllegalStateException")
        void shouldThrowWhenNotEnrolled() {
            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);

            ClassStudent cs = buildClassStudent(200L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs));
            Class otherClass = buildClass(200L, "班级B", "CLS-B", 999L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(otherClass));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> studentViewService.getStudentCourseDetail(student, 1L));
            assertTrue(ex.getMessage().contains("未选修该课程"));
        }
    }

    // ========================================================================
    // getStudentClassDetail
    // ========================================================================

    @Nested
    @DisplayName("getStudentClassDetail - 获取学生班级详情")
    class GetStudentClassDetailTest {

        @Test
        @DisplayName("学生有权限查看班级时，返回班级详情含课程、教师和同学")
        void shouldReturnDetailWhenHasPermission() {
            Class clazz = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classService.getByIdOrThrow(100L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(student, clazz);

            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);
            when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(50L));

            ExamUser teacher = buildExamUser(50L, "teacher1", "张老师", Role.TEACHER);
            when(userService.getExamUsersByIds(List.of(50L))).thenReturn(List.of(teacher));

            when(classService.getStudentIdsForClass(100L)).thenReturn(List.of(10L, 20L));
            ExamUser classmate1 = buildExamUser(10L, "student1", "小明", Role.STUDENT);
            ExamUser classmate2 = buildExamUser(20L, "student2", "小红", Role.STUDENT);
            when(userService.getExamUsersByIds(List.of(10L, 20L))).thenReturn(List.of(classmate1, classmate2));

            StudentViewService.StudentClassDetail detail =
                    studentViewService.getStudentClassDetail(student, 100L);

            assertNotNull(detail);
            assertEquals("班级A", detail.clazz().getName());
            assertEquals("数学", detail.course().getName());
            assertEquals(1, detail.teachers().size());
            assertEquals(2, detail.classmates().size());
        }

        @Test
        @DisplayName("学生无权限查看班级时，抛出IllegalStateException")
        void shouldThrowWhenNoPermission() {
            Class clazz = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classService.getByIdOrThrow(100L)).thenReturn(clazz);
            doThrow(new IllegalStateException("无权查看该班级"))
                    .when(classService).assertCanViewClass(student, clazz);

            assertThrows(IllegalStateException.class,
                    () -> studentViewService.getStudentClassDetail(student, 100L));
        }
    }

    // ========================================================================
    // getClassmates
    // ========================================================================

    @Nested
    @DisplayName("getClassmates - 获取同班同学列表")
    class GetClassmatesTest {

        @Test
        @DisplayName("有权限时返回同学摘要列表")
        void shouldReturnClassmates() {
            Class clazz = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classService.getByIdOrThrow(100L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(student, clazz);

            when(classService.getStudentIdsForClass(100L)).thenReturn(List.of(10L, 20L));
            ExamUser u1 = buildExamUser(10L, "student1", "小明", Role.STUDENT);
            ExamUser u2 = buildExamUser(20L, "student2", "小红", Role.STUDENT);
            when(userService.getExamUsersByIds(List.of(10L, 20L))).thenReturn(List.of(u1, u2));

            List<StudentViewService.UserSummary> result =
                    studentViewService.getClassmates(student, 100L);

            assertEquals(2, result.size());
            assertEquals("小明", result.get(0).realName());
            assertEquals("STUDENT", result.get(0).role());
        }

        @Test
        @DisplayName("无权限时抛出IllegalStateException")
        void shouldThrowWhenNoPermission() {
            Class clazz = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classService.getByIdOrThrow(100L)).thenReturn(clazz);
            doThrow(new IllegalStateException("无权查看该班级"))
                    .when(classService).assertCanViewClass(student, clazz);

            assertThrows(IllegalStateException.class,
                    () -> studentViewService.getClassmates(student, 100L));
        }
    }

    // ========================================================================
    // getCourseDashboard
    // ========================================================================

    @Nested
    @DisplayName("getCourseDashboard - 获取课程仪表盘")
    class GetCourseDashboardTest {

        @Test
        @DisplayName("学生已选修课程，返回完整仪表盘数据")
        void shouldReturnDashboardWhenEnrolled() {
            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);

            ClassStudent cs = buildClassStudent(100L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs));
            Class enrolledClass = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(enrolledClass));

            when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(50L));
            ExamUser teacher = buildExamUser(50L, "teacher1", "张老师", Role.TEACHER);
            when(userService.getExamUsersByIds(List.of(50L))).thenReturn(List.of(teacher));

            // notices
            CourseNotice notice = buildCourseNotice(1L, 1L, "通知标题", "通知内容");
            when(courseNoticeMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(notice));

            // notice reads
            when(courseNoticeReadMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of());

            // unread count
            when(courseNoticeMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            // exams
            ExamClass examClass = buildExamClass(1L, 10L, 100L);
            when(examClassMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(examClass));
            Exam exam = buildExam(10L, "期中考试", LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));

            // homework
            Homework hw = buildHomework(5L, "作业1", 1L, LocalDateTime.now().plusDays(3));
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hw));

            CourseDashboard dashboard = studentViewService.getCourseDashboard(student, 1L);

            assertNotNull(dashboard);
            assertEquals("数学", dashboard.getCourse().getName());
            assertEquals(1, dashboard.getTeachers().size());
            assertEquals(1, dashboard.getRecentNotices().size());
            assertFalse(dashboard.getRecentNotices().get(0).isRead());
            assertEquals(1, dashboard.getUnreadNoticeCount());
            assertEquals(1, dashboard.getActiveExams().size());
            assertEquals("期中考试", dashboard.getActiveExams().get(0).getName());
            assertEquals(1, dashboard.getActiveHomeworks().size());
            assertEquals("作业1", dashboard.getActiveHomeworks().get(0).getName());
        }

        @Test
        @DisplayName("学生未选修课程时，抛出IllegalStateException")
        void shouldThrowWhenNotEnrolled() {
            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);

            ClassStudent cs = buildClassStudent(200L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs));
            Class otherClass = buildClass(200L, "班级B", "CLS-B", 999L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(otherClass));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> studentViewService.getCourseDashboard(student, 1L));
            assertTrue(ex.getMessage().contains("未选修该课程"));
        }

        @Test
        @DisplayName("通知已读时，unreadNoticeCount为0且通知标记为已读")
        void shouldMarkNoticeAsRead() {
            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);

            ClassStudent cs = buildClassStudent(100L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs));
            Class enrolledClass = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(enrolledClass));

            when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of());
            when(userService.getExamUsersByIds(List.of())).thenReturn(List.of());

            CourseNotice notice = buildCourseNotice(1L, 1L, "通知标题", "通知内容");
            when(courseNoticeMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(notice));

            CourseNoticeRead read = buildCourseNoticeRead(1L, 10L);
            when(courseNoticeReadMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(read));

            // unread count with readNoticeIds non-empty
            when(courseNoticeMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            // no exams
            when(examClassMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            // no homework
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            CourseDashboard dashboard = studentViewService.getCourseDashboard(student, 1L);

            assertTrue(dashboard.getRecentNotices().get(0).isRead());
            assertEquals(0, dashboard.getUnreadNoticeCount());
        }

        @Test
        @DisplayName("班级无关联考试时，activeExams为空列表")
        void shouldReturnEmptyExamsWhenNoExamClasses() {
            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);

            ClassStudent cs = buildClassStudent(100L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs));
            Class enrolledClass = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(enrolledClass));

            when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of());
            when(userService.getExamUsersByIds(List.of())).thenReturn(List.of());

            when(courseNoticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(courseNoticeReadMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(courseNoticeMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            when(examClassMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            CourseDashboard dashboard = studentViewService.getCourseDashboard(student, 1L);

            assertTrue(dashboard.getActiveExams().isEmpty());
        }
    }

    // ========================================================================
    // getMyNotifications
    // ========================================================================

    @Nested
    @DisplayName("getMyNotifications - 获取我的通知列表")
    class GetMyNotificationsTest {

        @Test
        @DisplayName("有选修课程且有通知时，返回通知摘要列表")
        void shouldReturnNotifications() {
            ClassStudent cs = buildClassStudent(100L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs));
            Class enrolledClass = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(enrolledClass));

            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);

            CourseNotice notice = buildCourseNotice(1L, 1L, "重要通知", "通知内容");
            when(courseNoticeMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(notice));

            when(courseNoticeReadMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of());

            List<NotificationSummary> result = studentViewService.getMyNotifications(student, 20);

            assertEquals(1, result.size());
            assertEquals("重要通知", result.get(0).getTitle());
            assertEquals("数学", result.get(0).getCourseName());
            assertFalse(result.get(0).isRead());
        }

        @Test
        @DisplayName("没有选修课程时，返回空列表")
        void shouldReturnEmptyWhenNoCourses() {
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of());

            List<NotificationSummary> result = studentViewService.getMyNotifications(student, 20);

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("通知已读时，标记为已读")
        void shouldMarkNotificationAsRead() {
            ClassStudent cs = buildClassStudent(100L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs));
            Class enrolledClass = buildClass(100L, "班级A", "CLS-A", 1L);
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(enrolledClass));

            Course course = buildCourse(1L, "数学", "MATH101");
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);

            CourseNotice notice = buildCourseNotice(1L, 1L, "已读通知", "内容");
            when(courseNoticeMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(notice));

            CourseNoticeRead read = buildCourseNoticeRead(1L, 10L);
            when(courseNoticeReadMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(read));

            List<NotificationSummary> result = studentViewService.getMyNotifications(student, 10);

            assertEquals(1, result.size());
            assertTrue(result.get(0).isRead());
        }
    }

    // ========================================================================
    // UserSummary.fromEntity
    // ========================================================================

    @Nested
    @DisplayName("UserSummary.fromEntity - 从ExamUser实体转换为摘要")
    class UserSummaryFromEntityTest {

        @Test
        @DisplayName("正常转换时，字段映射正确")
        void shouldConvertCorrectly() {
            ExamUser user = buildExamUser(1L, "teacher1", "张老师", Role.TEACHER);

            StudentViewService.UserSummary summary = StudentViewService.UserSummary.fromEntity(user);

            assertEquals(1L, summary.id());
            assertEquals("teacher1", summary.username());
            assertEquals("张老师", summary.realName());
            assertEquals("TEACHER", summary.role());
        }

        @Test
        @DisplayName("角色为null时，role字段为null")
        void shouldHandleNullRole() {
            ExamUser user = buildExamUser(1L, "user1", "用户", null);
            user.setRole(null);

            StudentViewService.UserSummary summary = StudentViewService.UserSummary.fromEntity(user);

            assertNull(summary.role());
        }
    }
}
