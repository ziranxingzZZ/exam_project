package com.example.backend.export;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.Class;
import com.example.backend.course.ClassStudent;
import com.example.backend.course.Course;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.exam.ExamSubmission;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.*;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("学情分析报告导出服务测试")
class AnalyticsReportExportServiceTest {

    @Mock private ExamMapper examMapper;
    @Mock private ExamResultMapper examResultMapper;
    @Mock private ExamSubmissionMapper examSubmissionMapper;
    @Mock private HomeworkMapper homeworkMapper;
    @Mock private HomeworkResultMapper homeworkResultMapper;
    @Mock private HomeworkSubmissionMapper homeworkSubmissionMapper;
    @Mock private QuestionMapper questionMapper;
    @Mock private ExamUserMapper examUserMapper;
    @Mock private ClassMapper classMapper;
    @Mock private ClassStudentMapper classStudentMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private HttpServletResponse response;

    @InjectMocks
    private AnalyticsReportExportService service;

    private ExamUserDetails teacherActor;
    private ExamUserDetails adminActor;
    private ExamUserDetails studentActor;
    private ExamUserDetails otherTeacherActor;

    @BeforeEach
    void setUp() throws IOException {
        teacherActor = new ExamUserDetails(1L, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminActor = new ExamUserDetails(99L, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentActor = new ExamUserDetails(50L, "student1", "hash", Role.STUDENT, 1, null, List.of());
        otherTeacherActor = new ExamUserDetails(2L, "teacher2", "hash", Role.TEACHER, 1, null, List.of());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ServletOutputStream sos = new ServletOutputStream() {
            @Override
            public void write(int b) { baos.write(b); }
            @Override
            public boolean isReady() { return true; }
            @Override
            public void setWriteListener(jakarta.servlet.WriteListener writeListener) {}
        };
        lenient().when(response.getOutputStream()).thenReturn(sos);
    }

    private Exam buildExam(Long id, String name, Long createdBy, Integer deleted) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName(name);
        exam.setCreatedBy(createdBy);
        exam.setDeleted(deleted);
        exam.setTotalScore(100);
        return exam;
    }

    private ExamResult buildExamResult(Long id, Long examId, Long studentId,
                                        Integer totalScore, Integer manualScore) {
        ExamResult r = new ExamResult();
        r.setId(id);
        r.setExamId(examId);
        r.setStudentId(studentId);
        r.setTotalScore(totalScore);
        r.setManualScore(manualScore);
        r.setCreatedAt(LocalDateTime.now());
        return r;
    }

    private ExamSubmission buildExamSubmission(Long id, Long examId, Long studentId,
                                                Long questionId, Integer score) {
        ExamSubmission s = new ExamSubmission();
        s.setId(id);
        s.setExamId(examId);
        s.setStudentId(studentId);
        s.setQuestionId(questionId);
        s.setScore(score);
        s.setCreatedAt(LocalDateTime.now());
        return s;
    }

    private Homework buildHomework(Long id, String name, Long createdBy) {
        Homework hw = new Homework();
        hw.setId(id);
        hw.setName(name);
        hw.setCreatedBy(createdBy);
        hw.setDeleted(0);
        hw.setTotalScore(100);
        return hw;
    }

    private HomeworkResult buildHomeworkResult(Long id, Long homeworkId, Long studentId,
                                                Integer totalScore, Integer manualScore) {
        HomeworkResult r = new HomeworkResult();
        r.setId(id);
        r.setHomeworkId(homeworkId);
        r.setStudentId(studentId);
        r.setTotalScore(totalScore);
        r.setManualScore(manualScore);
        return r;
    }

    private Question buildQuestion(Long id, String title, String knowledgePoints) {
        Question q = new Question();
        q.setId(id);
        q.setTitle(title);
        q.setKnowledgePoints(knowledgePoints);
        return q;
    }

    private ExamUser buildUser(Long id, String username, String realName) {
        ExamUser u = new ExamUser();
        u.setId(id);
        u.setUsername(username);
        u.setRealName(realName);
        return u;
    }

    private Class buildClass(Long id, String name, Long createdBy, Long courseId, Integer deleted) {
        Class c = new Class();
        c.setId(id);
        c.setName(name);
        c.setCreatedBy(createdBy);
        c.setCourseId(courseId);
        c.setDeleted(deleted);
        return c;
    }

    private ClassStudent buildClassStudent(Long id, Long classId, Long studentId) {
        ClassStudent cs = new ClassStudent();
        cs.setId(id);
        cs.setClassId(classId);
        cs.setStudentId(studentId);
        return cs;
    }

    private Course buildCourse(Long id, String name) {
        Course c = new Course();
        c.setId(id);
        c.setName(name);
        return c;
    }

    @Nested
    @DisplayName("导出考试学情分析PDF")
    class ExportExamAnalyticsReportPdf {

        @Test
        @DisplayName("教师创建者可以成功导出考试学情分析PDF")
        void teacherCreatorCanExport() throws IOException {
            Exam exam = buildExam(1L, "期末考试", 1L, 0);
            ExamResult r1 = buildExamResult(1L, 1L, 10L, 85, 0);
            ExamSubmission s1 = buildExamSubmission(1L, 1L, 10L, 100L, 10);

            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1)));
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(s1)));
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));
            when(questionMapper.selectById(100L)).thenReturn(buildQuestion(100L, "选择题1", "Java基础"));

            assertDoesNotThrow(() -> service.exportExamAnalyticsReportPdf(teacherActor, 1L, response));
            verify(response).setContentType("application/pdf");
        }

        @Test
        @DisplayName("管理员可以导出任何考试学情分析PDF")
        void adminCanExportAnyExam() throws IOException {
            Exam exam = buildExam(1L, "期末考试", 1L, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(99L)).thenReturn(buildUser(99L, "admin1", "管理员"));

            assertDoesNotThrow(() -> service.exportExamAnalyticsReportPdf(adminActor, 1L, response));
        }

        @Test
        @DisplayName("学生角色导出时抛出权限异常")
        void studentCannotExport() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.exportExamAnalyticsReportPdf(studentActor, 1L, response));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("考试不存在时抛出IllegalArgumentException")
        void examNotFound() {
            when(examMapper.selectById(999L)).thenReturn(null);
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.exportExamAnalyticsReportPdf(teacherActor, 999L, response));
            assertEquals("考试不存在", ex.getMessage());
        }

        @Test
        @DisplayName("考试已删除时抛出IllegalArgumentException")
        void examDeleted() {
            Exam exam = buildExam(1L, "考试", 1L, 1);
            when(examMapper.selectById(1L)).thenReturn(exam);
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.exportExamAnalyticsReportPdf(teacherActor, 1L, response));
            assertEquals("考试不存在", ex.getMessage());
        }

        @Test
        @DisplayName("非创建者教师导出时抛出权限异常")
        void nonCreatorTeacherCannotExport() {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.exportExamAnalyticsReportPdf(otherTeacherActor, 1L, response));
            assertEquals("无权导出", ex.getMessage());
        }

        @Test
        @DisplayName("空结果和空提交时正常导出")
        void emptyDataExport() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));

            assertDoesNotThrow(() -> service.exportExamAnalyticsReportPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("题目知识点为null时归入未分类")
        void nullKnowledgePointsGroupedAsUncategorized() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            ExamSubmission s1 = buildExamSubmission(1L, 1L, 10L, 100L, 5);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(s1)));
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));
            when(questionMapper.selectById(100L)).thenReturn(buildQuestion(100L, "题目1", null));

            assertDoesNotThrow(() -> service.exportExamAnalyticsReportPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("题目不存在时使用默认题目名称")
        void questionNotFoundUsesDefaultName() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            ExamSubmission s1 = buildExamSubmission(1L, 1L, 10L, 100L, 5);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(s1)));
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));
            when(questionMapper.selectById(100L)).thenReturn(null);

            assertDoesNotThrow(() -> service.exportExamAnalyticsReportPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("考试totalScore为null时使用默认100")
        void examNullTotalScoreUsesDefault100() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            exam.setTotalScore(null);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));

            assertDoesNotThrow(() -> service.exportExamAnalyticsReportPdf(teacherActor, 1L, response));
        }
    }

    @Nested
    @DisplayName("导出考试学情分析Word")
    class ExportExamAnalyticsReportWord {

        @Test
        @DisplayName("教师创建者可以成功导出考试学情分析Word")
        void teacherCreatorCanExport() throws IOException {
            Exam exam = buildExam(1L, "期末考试", 1L, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));

            assertDoesNotThrow(() -> service.exportExamAnalyticsReportWord(teacherActor, 1L, response));
            verify(response).setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        }

        @Test
        @DisplayName("学生角色导出时抛出权限异常")
        void studentCannotExport() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.exportExamAnalyticsReportWord(studentActor, 1L, response));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("考试不存在时抛出IllegalArgumentException")
        void examNotFound() {
            when(examMapper.selectById(999L)).thenReturn(null);
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.exportExamAnalyticsReportWord(teacherActor, 999L, response));
            assertEquals("考试不存在", ex.getMessage());
        }

        @Test
        @DisplayName("含提交数据时正常导出Word")
        void withSubmissionsExport() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            ExamSubmission s1 = buildExamSubmission(1L, 1L, 10L, 100L, 8);
            ExamSubmission s2 = buildExamSubmission(2L, 1L, 11L, 100L, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(s1, s2)));
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));
            when(questionMapper.selectById(100L)).thenReturn(buildQuestion(100L, "选择题1", "Java,数据库"));

            assertDoesNotThrow(() -> service.exportExamAnalyticsReportWord(teacherActor, 1L, response));
        }
    }

    @Nested
    @DisplayName("导出班级学情分析PDF")
    class ExportClassAnalyticsReportPdf {

        @Test
        @DisplayName("教师创建者可以成功导出班级学情分析PDF")
        void teacherCreatorCanExport() throws IOException {
            Class clazz = buildClass(1L, "班级1", 1L, 10L, 0);
            ClassStudent cs1 = buildClassStudent(1L, 1L, 10L);
            Course course = buildCourse(10L, "课程1");

            when(classMapper.selectById(1L)).thenReturn(clazz);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(cs1)));
            when(courseMapper.selectById(10L)).thenReturn(course);
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));

            assertDoesNotThrow(() -> service.exportClassAnalyticsReportPdf(teacherActor, 1L, response));
            verify(response).setContentType("application/pdf");
        }

        @Test
        @DisplayName("管理员可以导出任何班级学情分析PDF")
        void adminCanExportAnyClass() throws IOException {
            Class clazz = buildClass(1L, "班级1", 1L, null, 0);
            when(classMapper.selectById(1L)).thenReturn(clazz);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(99L)).thenReturn(buildUser(99L, "admin1", "管理员"));

            assertDoesNotThrow(() -> service.exportClassAnalyticsReportPdf(adminActor, 1L, response));
        }

        @Test
        @DisplayName("学生角色导出时抛出权限异常")
        void studentCannotExport() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.exportClassAnalyticsReportPdf(studentActor, 1L, response));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("班级不存在时抛出IllegalArgumentException")
        void classNotFound() {
            when(classMapper.selectById(999L)).thenReturn(null);
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.exportClassAnalyticsReportPdf(teacherActor, 999L, response));
            assertEquals("班级不存在", ex.getMessage());
        }

        @Test
        @DisplayName("班级已删除时抛出IllegalArgumentException")
        void classDeleted() {
            Class clazz = buildClass(1L, "班级1", 1L, null, 1);
            when(classMapper.selectById(1L)).thenReturn(clazz);
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.exportClassAnalyticsReportPdf(teacherActor, 1L, response));
            assertEquals("班级不存在", ex.getMessage());
        }

        @Test
        @DisplayName("非创建者教师导出时抛出权限异常")
        void nonCreatorTeacherCannotExport() {
            Class clazz = buildClass(1L, "班级1", 1L, null, 0);
            when(classMapper.selectById(1L)).thenReturn(clazz);
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.exportClassAnalyticsReportPdf(otherTeacherActor, 1L, response));
            assertEquals("无权导出", ex.getMessage());
        }

        @Test
        @DisplayName("班级无学生时正常导出")
        void classWithNoStudents() throws IOException {
            Class clazz = buildClass(1L, "班级1", 1L, null, 0);
            when(classMapper.selectById(1L)).thenReturn(clazz);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));

            assertDoesNotThrow(() -> service.exportClassAnalyticsReportPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("班级含考试和作业数据时正常导出")
        void classWithExamAndHomeworkData() throws IOException {
            Class clazz = buildClass(1L, "班级1", 1L, 10L, 0);
            ClassStudent cs1 = buildClassStudent(1L, 1L, 10L);
            Exam exam = buildExam(1L, "考试1", 1L, 0);
            Homework hw = buildHomework(1L, "作业1", 1L);
            ExamResult er = buildExamResult(1L, 1L, 10L, 80, 0);
            HomeworkResult hr = buildHomeworkResult(1L, 1L, 10L, 90, 0);

            when(classMapper.selectById(1L)).thenReturn(clazz);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(cs1)));
            when(courseMapper.selectById(10L)).thenReturn(buildCourse(10L, "课程1"));
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(exam)));
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(hw)));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(er)));
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(hr)));
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));
            when(examUserMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));

            assertDoesNotThrow(() -> service.exportClassAnalyticsReportPdf(teacherActor, 1L, response));
        }
    }

    @Nested
    @DisplayName("导出班级学情分析Word")
    class ExportClassAnalyticsReportWord {

        @Test
        @DisplayName("教师创建者可以成功导出班级学情分析Word")
        void teacherCreatorCanExport() throws IOException {
            Class clazz = buildClass(1L, "班级1", 1L, null, 0);
            when(classMapper.selectById(1L)).thenReturn(clazz);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));

            assertDoesNotThrow(() -> service.exportClassAnalyticsReportWord(teacherActor, 1L, response));
            verify(response).setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        }

        @Test
        @DisplayName("学生角色导出时抛出权限异常")
        void studentCannotExport() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.exportClassAnalyticsReportWord(studentActor, 1L, response));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("班级不存在时抛出IllegalArgumentException")
        void classNotFound() {
            when(classMapper.selectById(999L)).thenReturn(null);
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.exportClassAnalyticsReportWord(teacherActor, 999L, response));
            assertEquals("班级不存在", ex.getMessage());
        }

        @Test
        @DisplayName("班级含课程信息时正常导出")
        void classWithCourseInfo() throws IOException {
            Class clazz = buildClass(1L, "班级1", 1L, 10L, 0);
            when(classMapper.selectById(1L)).thenReturn(clazz);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(courseMapper.selectById(10L)).thenReturn(buildCourse(10L, "课程1"));
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(1L)).thenReturn(buildUser(1L, "teacher1", "王老师"));

            assertDoesNotThrow(() -> service.exportClassAnalyticsReportWord(teacherActor, 1L, response));
        }
    }
}
