package com.example.backend.export;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.*;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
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
class ExportServiceTest {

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
    private QuestionMapper questionMapper;
    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private ExportService exportService;

    private static final Long TEACHER_ID = 1L;
    private static final Long ADMIN_ID = 99L;
    private static final Long STUDENT_ID = 50L;

    private ExamUserDetails teacherActor;
    private ExamUserDetails adminActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() throws IOException {
        teacherActor = new ExamUserDetails(TEACHER_ID, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminActor = new ExamUserDetails(ADMIN_ID, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentActor = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());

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

    private Exam buildExam(Long id, String name, Long createdBy) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName(name);
        exam.setCreatedBy(createdBy);
        exam.setDeleted(0);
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

    private Homework buildHomework(Long id, String name, Long createdBy) {
        Homework hw = new Homework();
        hw.setId(id);
        hw.setName(name);
        hw.setCreatedBy(createdBy);
        hw.setDeleted(0);
        return hw;
    }

    private HomeworkResult buildHomeworkResult(Long id, Long homeworkId, Long studentId,
                                                Integer totalScore, Integer autoScore,
                                                Integer manualScore, Integer submitCount) {
        HomeworkResult result = new HomeworkResult();
        result.setId(id);
        result.setHomeworkId(homeworkId);
        result.setStudentId(studentId);
        result.setTotalScore(totalScore);
        result.setAutoScore(autoScore);
        result.setManualScore(manualScore);
        result.setSubmitCount(submitCount);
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

    private Question buildQuestion(Long id, String title, QuestionType type,
                                    Difficulty difficulty, String knowledgePoints) {
        Question q = new Question();
        q.setId(id);
        q.setTitle(title);
        q.setType(type);
        q.setDifficulty(difficulty);
        q.setKnowledgePoints(knowledgePoints);
        q.setDeleted(0);
        q.setPublished(1);
        q.setTimeLimitMs(1000);
        q.setMemoryLimitMb(256);
        q.setCreatedAt(LocalDateTime.now());
        return q;
    }

    @Nested
    @DisplayName("exportExamResults")
    class ExportExamResults {

        @Test
        @DisplayName("should throw when student tries to export")
        void shouldThrowWhenStudentTriesToExport() {
            assertThrows(IllegalStateException.class, () ->
                    exportService.exportExamResults(studentActor, 1L, response));
        }

        @Test
        @DisplayName("should throw when exam does not exist")
        void shouldThrowWhenExamNotFound() {
            when(examMapper.selectById(999L)).thenReturn(null);

            assertThrows(IllegalArgumentException.class, () ->
                    exportService.exportExamResults(teacherActor, 999L, response));
        }

        @Test
        @DisplayName("should throw when exam is deleted")
        void shouldThrowWhenExamIsDeleted() {
            Exam exam = buildExam(1L, "已删除考试", TEACHER_ID);
            exam.setDeleted(1);
            when(examMapper.selectById(1L)).thenReturn(exam);

            assertThrows(IllegalArgumentException.class, () ->
                    exportService.exportExamResults(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("should throw when teacher is not the creator and not admin")
        void shouldThrowWhenNotCreatorAndNotAdmin() {
            Exam exam = buildExam(1L, "别人的考试", 999L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            assertThrows(IllegalStateException.class, () ->
                    exportService.exportExamResults(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("should export exam results successfully for creator teacher")
        void shouldExportForCreatorTeacher() throws IOException {
            Exam exam = buildExam(1L, "期末考试", TEACHER_ID);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamResult r1 = buildExamResult(1L, 1L, STUDENT_ID, 80, 10);
            ExamResult r2 = buildExamResult(2L, 1L, 51L, 60, 5);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2)));

            ExamUser u1 = buildUser(STUDENT_ID, "student1", "张三");
            ExamUser u2 = buildUser(51L, "student2", "李四");
            when(userMapper.selectById(STUDENT_ID)).thenReturn(u1);
            when(userMapper.selectById(51L)).thenReturn(u2);

            exportService.exportExamResults(teacherActor, 1L, response);

            verify(response).setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            verify(response).setCharacterEncoding("utf-8");
            verify(response).setHeader(eq("Content-Disposition"), anyString());
            verify(response).getOutputStream();
        }

        @Test
        @DisplayName("should allow admin to export any exam")
        void shouldAllowAdminToExportAnyExam() throws IOException {
            Exam exam = buildExam(1L, "其他老师考试", 999L);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            exportService.exportExamResults(adminActor, 1L, response);

            verify(response).getOutputStream();
        }

        @Test
        @DisplayName("should handle empty results gracefully")
        void shouldHandleEmptyResults() throws IOException {
            Exam exam = buildExam(1L, "空考试", TEACHER_ID);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            exportService.exportExamResults(teacherActor, 1L, response);

            verify(response).getOutputStream();
        }

        @Test
        @DisplayName("should handle user not found for result")
        void shouldHandleUserNotFound() throws IOException {
            Exam exam = buildExam(1L, "考试", TEACHER_ID);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamResult r = buildExamResult(1L, 1L, 999L, 70, 0);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(999L)).thenReturn(null);

            exportService.exportExamResults(teacherActor, 1L, response);

            verify(response).getOutputStream();
        }
    }

    @Nested
    @DisplayName("exportHomeworkResults")
    class ExportHomeworkResults {

        @Test
        @DisplayName("should throw when student tries to export homework")
        void shouldThrowWhenStudentTriesToExport() {
            assertThrows(IllegalStateException.class, () ->
                    exportService.exportHomeworkResults(studentActor, 1L, response));
        }

        @Test
        @DisplayName("should throw when homework does not exist")
        void shouldThrowWhenHomeworkNotFound() {
            when(homeworkMapper.selectById(999L)).thenReturn(null);

            assertThrows(IllegalArgumentException.class, () ->
                    exportService.exportHomeworkResults(teacherActor, 999L, response));
        }

        @Test
        @DisplayName("should export homework results successfully")
        void shouldExportHomeworkResults() throws IOException {
            Homework hw = buildHomework(1L, "课后作业", TEACHER_ID);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            HomeworkResult r = buildHomeworkResult(1L, 1L, STUDENT_ID, 85, 80, 5, 2);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));

            ExamUser u = buildUser(STUDENT_ID, "student1", "张三");
            when(userMapper.selectById(STUDENT_ID)).thenReturn(u);

            exportService.exportHomeworkResults(teacherActor, 1L, response);

            verify(response).setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            verify(response).getOutputStream();
        }

        @Test
        @DisplayName("should handle null score fields in homework results")
        void shouldHandleNullScoreFields() throws IOException {
            Homework hw = buildHomework(1L, "作业", TEACHER_ID);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            HomeworkResult r = new HomeworkResult();
            r.setId(1L);
            r.setHomeworkId(1L);
            r.setStudentId(STUDENT_ID);
            r.setTotalScore(null);
            r.setAutoScore(null);
            r.setManualScore(null);
            r.setSubmitCount(null);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));

            ExamUser u = buildUser(STUDENT_ID, "student1", "张三");
            when(userMapper.selectById(STUDENT_ID)).thenReturn(u);

            exportService.exportHomeworkResults(teacherActor, 1L, response);

            verify(response).getOutputStream();
        }
    }

    @Nested
    @DisplayName("exportQuestions")
    class ExportQuestions {

        @Test
        @DisplayName("should throw when student tries to export questions")
        void shouldThrowWhenStudentTriesToExport() {
            assertThrows(IllegalStateException.class, () ->
                    exportService.exportQuestions(studentActor, null, response));
        }

        @Test
        @DisplayName("should export questions successfully for teacher")
        void shouldExportQuestionsForTeacher() throws IOException {
            Question q1 = buildQuestion(1L, "数组求和", QuestionType.PROGRAMMING, Difficulty.EASY, "数组");
            Question q2 = buildQuestion(2L, "排序算法", QuestionType.PROGRAMMING, Difficulty.MEDIUM, "排序");
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q1, q2));

            exportService.exportQuestions(teacherActor, null, response);

            verify(response).setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            verify(response).getOutputStream();
        }

        @Test
        @DisplayName("should handle empty question list")
        void shouldHandleEmptyQuestionList() throws IOException {
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            exportService.exportQuestions(teacherActor, null, response);

            verify(response).getOutputStream();
        }

        @Test
        @DisplayName("should export all questions for admin regardless of creator")
        void shouldExportAllQuestionsForAdmin() throws IOException {
            Question q = buildQuestion(1L, "题目", QuestionType.SINGLE_CHOICE, Difficulty.HARD, "高级");
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q));

            exportService.exportQuestions(adminActor, null, response);

            verify(response).getOutputStream();
        }

        @Test
        @DisplayName("should filter by courseId when provided")
        void shouldFilterByCourseId() throws IOException {
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            exportService.exportQuestions(teacherActor, 100L, response);

            verify(questionMapper).selectList(any(QueryWrapper.class));
        }
    }

    @Nested
    @DisplayName("exportExamRecords")
    class ExportExamRecords {

        @Test
        @DisplayName("should throw when student tries to export exam records")
        void shouldThrowWhenStudentTriesToExport() {
            assertThrows(IllegalStateException.class, () ->
                    exportService.exportExamRecords(studentActor, 1L, response));
        }

        @Test
        @DisplayName("should throw when exam not found")
        void shouldThrowWhenExamNotFound() {
            when(examMapper.selectById(999L)).thenReturn(null);

            assertThrows(IllegalArgumentException.class, () ->
                    exportService.exportExamRecords(teacherActor, 999L, response));
        }

        @Test
        @DisplayName("should export exam records successfully")
        void shouldExportExamRecords() throws IOException {
            Exam exam = buildExam(1L, "期中考试", TEACHER_ID);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamResult r1 = buildExamResult(1L, 1L, STUDENT_ID, 90, 5);
            r1.setDataHash("abc123");
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(r1));

            ExamUser u = buildUser(STUDENT_ID, "student1", "张三");
            when(userMapper.selectById(STUDENT_ID)).thenReturn(u);

            exportService.exportExamRecords(teacherActor, 1L, response);

            verify(response).setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            verify(response).getOutputStream();
        }

        @Test
        @DisplayName("should handle result with null dataHash")
        void shouldHandleResultWithNullDataHash() throws IOException {
            Exam exam = buildExam(1L, "考试", TEACHER_ID);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamResult r = buildExamResult(1L, 1L, STUDENT_ID, 70, 0);
            r.setDataHash(null);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(r));

            ExamUser u = buildUser(STUDENT_ID, "student1", "张三");
            when(userMapper.selectById(STUDENT_ID)).thenReturn(u);

            exportService.exportExamRecords(teacherActor, 1L, response);

            verify(response).getOutputStream();
        }
    }
}
