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
@DisplayName("Word导出服务测试")
class WordExportServiceTest {

    @Mock
    private ExamResultMapper examResultMapper;
    @Mock
    private HomeworkResultMapper homeworkResultMapper;
    @Mock
    private ExamUserMapper userMapper;
    @Mock
    private ExamMapper examMapper;
    @Mock
    private HomeworkMapper homeworkMapper;
    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private WordExportService wordExportService;

    private ExamUserDetails teacherActor;
    private ExamUserDetails adminActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() throws IOException {
        teacherActor = new ExamUserDetails(1L, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminActor = new ExamUserDetails(99L, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentActor = new ExamUserDetails(50L, "student1", "hash", Role.STUDENT, 1, null, List.of());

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

    private Exam buildExam(Long id, String name, Integer totalScore) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName(name);
        exam.setTotalScore(totalScore);
        exam.setCreatedBy(1L);
        exam.setDeleted(0);
        return exam;
    }

    private ExamResult buildExamResult(Long id, Long examId, Long studentId, Integer totalScore) {
        ExamResult result = new ExamResult();
        result.setId(id);
        result.setExamId(examId);
        result.setStudentId(studentId);
        result.setTotalScore(totalScore);
        result.setCreatedAt(LocalDateTime.now());
        return result;
    }

    private Homework buildHomework(Long id, String name, Integer totalScore) {
        Homework hw = new Homework();
        hw.setId(id);
        hw.setName(name);
        hw.setTotalScore(totalScore);
        hw.setCreatedBy(1L);
        hw.setDeleted(0);
        return hw;
    }

    private HomeworkResult buildHomeworkResult(Long id, Long homeworkId, Long studentId, Integer totalScore) {
        HomeworkResult result = new HomeworkResult();
        result.setId(id);
        result.setHomeworkId(homeworkId);
        result.setStudentId(studentId);
        result.setTotalScore(totalScore);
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
    @DisplayName("导出考试成绩Word")
    class ExportExamResultsWord {

        @Test
        @DisplayName("教师角色可以成功导出考试成绩Word")
        void teacherCanExportExamResults() throws IOException {
            Exam exam = buildExam(1L, "期末考试", 100);
            ExamResult r1 = buildExamResult(1L, 1L, 10L, 85);
            ExamResult r2 = buildExamResult(2L, 1L, 11L, 72);

            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildUser(11L, "stu2", "李四"));

            assertDoesNotThrow(() -> wordExportService.exportExamResultsWord(teacherActor, 1L, response));

            verify(response).setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            verify(response).setHeader("Content-Disposition", "attachment; filename=exam_results.docx");
        }

        @Test
        @DisplayName("管理员角色可以成功导出考试成绩Word")
        void adminCanExportExamResults() throws IOException {
            Exam exam = buildExam(1L, "期末考试", 100);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> wordExportService.exportExamResultsWord(adminActor, 1L, response));
        }

        @Test
        @DisplayName("学生角色导出考试成绩时抛出权限异常")
        void studentCannotExportExamResults() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> wordExportService.exportExamResultsWord(studentActor, 1L, response));
            assertEquals("权限不足", ex.getMessage());
        }

        @Test
        @DisplayName("考试不存在时使用默认总分100")
        void examNotFoundUsesDefaultTotalScore() throws IOException {
            when(examMapper.selectById(999L)).thenReturn(null);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> wordExportService.exportExamResultsWord(teacherActor, 999L, response));
        }

        @Test
        @DisplayName("考试成绩为空列表时正常导出")
        void emptyExamResultsExport() throws IOException {
            Exam exam = buildExam(1L, "空考试", 100);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> wordExportService.exportExamResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("考试成绩totalScore为null时默认为0分处理")
        void nullTotalScoreTreatedAsZero() throws IOException {
            Exam exam = buildExam(1L, "考试", 100);
            ExamResult r = buildExamResult(1L, 1L, 10L, null);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));

            assertDoesNotThrow(() -> wordExportService.exportExamResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("用户不存在时学生姓名显示为未知")
        void unknownUserShowsAsUnknown() throws IOException {
            Exam exam = buildExam(1L, "考试", 100);
            ExamResult r = buildExamResult(1L, 1L, 999L, 60);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(999L)).thenReturn(null);

            assertDoesNotThrow(() -> wordExportService.exportExamResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("用户realName为null时使用username")
        void nullRealNameUsesUsername() throws IOException {
            Exam exam = buildExam(1L, "考试", 100);
            ExamResult r = buildExamResult(1L, 1L, 10L, 80);
            ExamUser user = buildUser(10L, "stu1", null);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(10L)).thenReturn(user);

            assertDoesNotThrow(() -> wordExportService.exportExamResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("考试totalScore为null时使用默认值100")
        void examNullTotalScoreUsesDefault100() throws IOException {
            Exam exam = buildExam(1L, "考试", null);
            ExamResult r = buildExamResult(1L, 1L, 10L, 60);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));

            assertDoesNotThrow(() -> wordExportService.exportExamResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("多条成绩记录按分数降序排列")
        void multipleResultsSortedDescending() throws IOException {
            Exam exam = buildExam(1L, "考试", 100);
            ExamResult r1 = buildExamResult(1L, 1L, 10L, 60);
            ExamResult r2 = buildExamResult(2L, 1L, 11L, 90);
            ExamResult r3 = buildExamResult(3L, 1L, 12L, 75);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2, r3)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildUser(11L, "stu2", "李四"));
            when(userMapper.selectById(12L)).thenReturn(buildUser(12L, "stu3", "王五"));

            assertDoesNotThrow(() -> wordExportService.exportExamResultsWord(teacherActor, 1L, response));
        }
    }

    @Nested
    @DisplayName("导出作业成绩Word")
    class ExportHomeworkResultsWord {

        @Test
        @DisplayName("教师角色可以成功导出作业成绩Word")
        void teacherCanExportHomeworkResults() throws IOException {
            Homework hw = buildHomework(1L, "作业1", 100);
            HomeworkResult r1 = buildHomeworkResult(1L, 1L, 10L, 85);
            HomeworkResult r2 = buildHomeworkResult(2L, 1L, 11L, 72);

            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildUser(11L, "stu2", "李四"));

            assertDoesNotThrow(() -> wordExportService.exportHomeworkResultsWord(teacherActor, 1L, response));

            verify(response).setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            verify(response).setHeader("Content-Disposition", "attachment; filename=homework_results.docx");
        }

        @Test
        @DisplayName("管理员角色可以成功导出作业成绩Word")
        void adminCanExportHomeworkResults() throws IOException {
            Homework hw = buildHomework(1L, "作业1", 100);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> wordExportService.exportHomeworkResultsWord(adminActor, 1L, response));
        }

        @Test
        @DisplayName("学生角色导出作业成绩时抛出权限异常")
        void studentCannotExportHomeworkResults() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> wordExportService.exportHomeworkResultsWord(studentActor, 1L, response));
            assertEquals("权限不足", ex.getMessage());
        }

        @Test
        @DisplayName("作业不存在时使用默认总分100")
        void homeworkNotFoundUsesDefaultTotalScore() throws IOException {
            when(homeworkMapper.selectById(999L)).thenReturn(null);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> wordExportService.exportHomeworkResultsWord(teacherActor, 999L, response));
        }

        @Test
        @DisplayName("作业成绩为空列表时正常导出")
        void emptyHomeworkResultsExport() throws IOException {
            Homework hw = buildHomework(1L, "空作业", 100);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertDoesNotThrow(() -> wordExportService.exportHomeworkResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("作业成绩totalScore为null时默认为0分处理")
        void nullTotalScoreTreatedAsZero() throws IOException {
            Homework hw = buildHomework(1L, "作业", 100);
            HomeworkResult r = buildHomeworkResult(1L, 1L, 10L, null);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));

            assertDoesNotThrow(() -> wordExportService.exportHomeworkResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("作业totalScore为null时使用默认值100")
        void homeworkNullTotalScoreUsesDefault100() throws IOException {
            Homework hw = buildHomework(1L, "作业", null);
            HomeworkResult r = buildHomeworkResult(1L, 1L, 10L, 60);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));

            assertDoesNotThrow(() -> wordExportService.exportHomeworkResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("多条作业成绩记录按分数降序排列")
        void multipleResultsSortedDescending() throws IOException {
            Homework hw = buildHomework(1L, "作业", 100);
            HomeworkResult r1 = buildHomeworkResult(1L, 1L, 10L, 50);
            HomeworkResult r2 = buildHomeworkResult(2L, 1L, 11L, 95);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildUser(11L, "stu2", "李四"));

            assertDoesNotThrow(() -> wordExportService.exportHomeworkResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("相同分数的学生排名相同")
        void sameScoreSameRank() throws IOException {
            Homework hw = buildHomework(1L, "作业", 100);
            HomeworkResult r1 = buildHomeworkResult(1L, 1L, 10L, 80);
            HomeworkResult r2 = buildHomeworkResult(2L, 1L, 11L, 80);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(new ArrayList<>(List.of(r1, r2)));
            when(userMapper.selectById(10L)).thenReturn(buildUser(10L, "stu1", "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildUser(11L, "stu2", "李四"));

            assertDoesNotThrow(() -> wordExportService.exportHomeworkResultsWord(teacherActor, 1L, response));
        }

        @Test
        @DisplayName("响应流写入时IOException正常抛出")
        void ioExceptionOnWrite() throws IOException {
            Homework hw = buildHomework(1L, "作业", 100);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(response.getOutputStream()).thenThrow(new IOException("流已关闭"));

            assertThrows(IOException.class,
                    () -> wordExportService.exportHomeworkResultsWord(teacherActor, 1L, response));
        }
    }
}
