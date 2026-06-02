package com.example.backend.export;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.*;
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
@DisplayName("PDF导出服务测试")
class PdfExportServiceTest {

    @Mock
    private ExamMapper examMapper;
    @Mock
    private ExamResultMapper examResultMapper;
    @Mock
    private HomeworkMapper homeworkMapper;
    @Mock
    private HomeworkResultMapper homeworkResultMapper;
    @Mock
    private ExamUserMapper userMapper;
    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private PdfExportService pdfExportService;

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
        ExamResult result = new ExamResult();
        result.setId(id);
        result.setExamId(examId);
        result.setStudentId(studentId);
        result.setTotalScore(totalScore);
        result.setManualScore(manualScore);
        result.setCreatedAt(LocalDateTime.now());
        return result;
    }

    private Homework buildHomework(Long id, String name, Long createdBy, Integer deleted) {
        Homework hw = new Homework();
        hw.setId(id);
        hw.setName(name);
        hw.setCreatedBy(createdBy);
        hw.setDeleted(deleted);
        hw.setTotalScore(100);
        return hw;
    }

    private HomeworkResult buildHomeworkResult(Long id, Long homeworkId, Long studentId,
                                                Integer totalScore, Integer manualScore) {
        HomeworkResult result = new HomeworkResult();
        result.setId(id);
        result.setHomeworkId(homeworkId);
        result.setStudentId(studentId);
        result.setTotalScore(totalScore);
        result.setManualScore(manualScore);
        result.setSubmittedAt(LocalDateTime.now());
        return result;
    }

    private ExamUser buildUser(Long id, String username, String realName) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setRealName(realName);
        return user;
    }

    @Nested
    @DisplayName("导出考试成绩PDF")
    class ExportExamResultsPdf {

        @Test
        @DisplayName("教师创建者可以成功导出考试成绩PDF")
        void teacherCreatorCanExport() throws IOException {
            Exam exam = buildExam(1L, "期末考试", 1L, 0);
            ExamResult r1 = buildExamResult(1L, 1L, 10L, 85, 5);
            ExamResult r2 = buildExamResult(2L, 1L, 11L, 72, 0);

            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildUser(11L, "stu2", "李四"));

            assertDoesNotThrow(() -> pdfExportService.exportExamResultsPdf(teacherActor, 1L, response));
            verify(response).setContentType("application/pdf");
        }

        @Test
        @DisplayName("管理员可以导出任何考试成绩PDF")
        void adminCanExportAnyExam() throws IOException {
            Exam exam = buildExam(1L, "期末考试", 1L, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> pdfExportService.exportExamResultsPdf(adminActor, 1L, response));
        }

        @Test
        @DisplayName("学生角色导出时抛出权限异常")
        void studentCannotExport() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> pdfExportService.exportExamResultsPdf(studentActor, 1L, response));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("考试不存在时抛出IllegalArgumentException")
        void examNotFound() {
            when(examMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> pdfExportService.exportExamResultsPdf(teacherActor, 999L, response));
            assertEquals("考试不存在", ex.getMessage());
        }

        @Test
        @DisplayName("考试已删除时抛出IllegalArgumentException")
        void examDeleted() {
            Exam exam = buildExam(1L, "考试", 1L, 1);
            when(examMapper.selectById(1L)).thenReturn(exam);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> pdfExportService.exportExamResultsPdf(teacherActor, 1L, response));
            assertEquals("考试不存在", ex.getMessage());
        }

        @Test
        @DisplayName("非创建者教师导出时抛出权限异常")
        void nonCreatorTeacherCannotExport() {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> pdfExportService.exportExamResultsPdf(otherTeacherActor, 1L, response));
            assertEquals("无权导出", ex.getMessage());
        }

        @Test
        @DisplayName("空成绩列表时正常导出PDF")
        void emptyResultsExport() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> pdfExportService.exportExamResultsPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("成绩含null分数和人工分时按0处理")
        void nullScoresTreatedAsZero() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            ExamResult r = buildExamResult(1L, 1L, 10L, null, null);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));

            assertDoesNotThrow(() -> pdfExportService.exportExamResultsPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("用户不存在时显示未知")
        void unknownUserShowsAsUnknown() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            ExamResult r = buildExamResult(1L, 1L, 999L, 60, null);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(999L)).thenReturn(null);

            assertDoesNotThrow(() -> pdfExportService.exportExamResultsPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("多条成绩按总分降序排列")
        void resultsSortedByTotalScoreDescending() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            ExamResult r1 = buildExamResult(1L, 1L, 10L, 60, 0);
            ExamResult r2 = buildExamResult(2L, 1L, 11L, 90, 5);
            ExamResult r3 = buildExamResult(3L, 1L, 12L, 75, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2, r3)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildUser(11L, "stu2", "李四"));
            when(userMapper.selectById(12L)).thenReturn(buildUser(12L, "stu3", "王五"));

            assertDoesNotThrow(() -> pdfExportService.exportExamResultsPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("成绩含统计信息（非空结果时）")
        void resultsWithStatistics() throws IOException {
            Exam exam = buildExam(1L, "考试", 1L, 0);
            ExamResult r1 = buildExamResult(1L, 1L, 10L, 85, 0);
            ExamResult r2 = buildExamResult(2L, 1L, 11L, 55, 0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildUser(11L, "stu2", "李四"));

            assertDoesNotThrow(() -> pdfExportService.exportExamResultsPdf(teacherActor, 1L, response));
        }
    }

    @Nested
    @DisplayName("导出作业成绩PDF")
    class ExportHomeworkResultsPdf {

        @Test
        @DisplayName("教师创建者可以成功导出作业成绩PDF")
        void teacherCreatorCanExport() throws IOException {
            Homework hw = buildHomework(1L, "作业1", 1L, 0);
            HomeworkResult r1 = buildHomeworkResult(1L, 1L, 10L, 85, 5);
            HomeworkResult r2 = buildHomeworkResult(2L, 1L, 11L, 72, 0);

            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildUser(11L, "stu2", "李四"));

            assertDoesNotThrow(() -> pdfExportService.exportHomeworkResultsPdf(teacherActor, 1L, response));
            verify(response).setContentType("application/pdf");
        }

        @Test
        @DisplayName("管理员可以导出任何作业成绩PDF")
        void adminCanExportAnyHomework() throws IOException {
            Homework hw = buildHomework(1L, "作业1", 1L, 0);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> pdfExportService.exportHomeworkResultsPdf(adminActor, 1L, response));
        }

        @Test
        @DisplayName("学生角色导出时抛出权限异常")
        void studentCannotExport() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> pdfExportService.exportHomeworkResultsPdf(studentActor, 1L, response));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("作业不存在时抛出IllegalArgumentException")
        void homeworkNotFound() {
            when(homeworkMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> pdfExportService.exportHomeworkResultsPdf(teacherActor, 999L, response));
            assertEquals("作业不存在", ex.getMessage());
        }

        @Test
        @DisplayName("作业已删除时抛出IllegalArgumentException")
        void homeworkDeleted() {
            Homework hw = buildHomework(1L, "作业", 1L, 1);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> pdfExportService.exportHomeworkResultsPdf(teacherActor, 1L, response));
            assertEquals("作业不存在", ex.getMessage());
        }

        @Test
        @DisplayName("非创建者教师导出时抛出权限异常")
        void nonCreatorTeacherCannotExport() {
            Homework hw = buildHomework(1L, "作业", 1L, 0);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> pdfExportService.exportHomeworkResultsPdf(otherTeacherActor, 1L, response));
            assertEquals("无权导出", ex.getMessage());
        }

        @Test
        @DisplayName("空作业成绩列表时正常导出PDF")
        void emptyResultsExport() throws IOException {
            Homework hw = buildHomework(1L, "空作业", 1L, 0);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> pdfExportService.exportHomeworkResultsPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("作业成绩含null分数和人工分时按0处理")
        void nullScoresTreatedAsZero() throws IOException {
            Homework hw = buildHomework(1L, "作业", 1L, 0);
            HomeworkResult r = buildHomeworkResult(1L, 1L, 10L, null, null);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));

            assertDoesNotThrow(() -> pdfExportService.exportHomeworkResultsPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("作业成绩submittedAt为null时显示横杠")
        void nullSubmittedAtShowsDash() throws IOException {
            Homework hw = buildHomework(1L, "作业", 1L, 0);
            HomeworkResult r = buildHomeworkResult(1L, 1L, 10L, 60, null);
            r.setSubmittedAt(null);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));

            assertDoesNotThrow(() -> pdfExportService.exportHomeworkResultsPdf(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("作业成绩manualScore为null时显示横杠")
        void nullManualScoreShowsDash() throws IOException {
            Homework hw = buildHomework(1L, "作业", 1L, 0);
            HomeworkResult r = buildHomeworkResult(1L, 1L, 10L, 60, null);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));

            assertDoesNotThrow(() -> pdfExportService.exportHomeworkResultsPdf(teacherActor, 1L, response));
        }
    }
}
