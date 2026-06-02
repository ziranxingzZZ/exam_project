package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.mapper.ExamSubmissionMapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.notification.NotificationService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeacherResultServiceTest {

    @Mock
    private ExamService examService;
    @Mock
    private ExamResultMapper resultMapper;
    @Mock
    private ExamSubmissionMapper submissionMapper;
    @Mock
    private ExamUserMapper userMapper;
    @Mock
    private ObjectMapper objectMapper;
    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private TeacherResultService teacherResultService;

    private static final Long TEACHER_USER_ID = 1L;
    private static final Long ADMIN_USER_ID = 99L;
    private static final Long STUDENT_USER_ID = 50L;
    private static final Long EXAM_ID = 100L;

    private ExamUserDetails teacherActor;
    private ExamUserDetails adminActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() {
        teacherActor = new ExamUserDetails(TEACHER_USER_ID, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminActor = new ExamUserDetails(ADMIN_USER_ID, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentActor = new ExamUserDetails(STUDENT_USER_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
    }

    // ── Helper methods ──────────────────────────────────────────────────

    private Exam buildExam() {
        Exam exam = new Exam();
        exam.setId(EXAM_ID);
        exam.setName("测试考试");
        return exam;
    }

    private ExamResult buildExamResult(Long studentId, Integer totalScore, Integer manualScore) {
        ExamResult result = new ExamResult();
        result.setId(1L);
        result.setExamId(EXAM_ID);
        result.setStudentId(studentId);
        result.setTotalScore(totalScore);
        result.setManualScore(manualScore);
        return result;
    }

    private ExamUser buildExamUser(Long id, String username) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        return user;
    }

    private ExamSubmission buildExamSubmission(Long id, Long studentId, Long questionId) {
        ExamSubmission sub = new ExamSubmission();
        sub.setId(id);
        sub.setExamId(EXAM_ID);
        sub.setStudentId(studentId);
        sub.setQuestionId(questionId);
        sub.setLanguageId(1);
        sub.setStatus("ACCEPTED");
        sub.setScore(80);
        sub.setSelectedOption("A");
        sub.setSourceCode("print('hello')");
        sub.setDetailJson("{\"output\":\"hello\"}");
        sub.setCreatedAt(LocalDateTime.now());
        return sub;
    }

    // ════════════════════════════════════════════════════════════════════
    //  listResults() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listResults() - 查询成绩列表")
    class ListResultsTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void listResults_student_shouldThrow() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherResultService.listResults(studentActor, EXAM_ID));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("教师角色可正常查询成绩列表")
        void listResults_teacher_shouldReturnList() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult r1 = buildExamResult(10L, 85, null);
            ExamResult r2 = buildExamResult(11L, 90, 95);
            when(resultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(r1, r2));

            ExamUser u1 = buildExamUser(10L, "张三");
            ExamUser u2 = buildExamUser(11L, "李四");
            when(userMapper.selectById(10L)).thenReturn(u1);
            when(userMapper.selectById(11L)).thenReturn(u2);

            List<Map<String, Object>> results = teacherResultService.listResults(teacherActor, EXAM_ID);

            assertEquals(2, results.size());
            assertEquals(10L, results.get(0).get("studentId"));
            assertEquals("张三", results.get(0).get("username"));
            assertEquals(85, results.get(0).get("totalScore"));
            assertNull(results.get(0).get("manualScore"));
            assertEquals(85, results.get(0).get("finalScore"));

            assertEquals(11L, results.get(1).get("studentId"));
            assertEquals(90, results.get(1).get("totalScore"));
            assertEquals(95, results.get(1).get("manualScore"));
            assertEquals(95, results.get(1).get("finalScore"));
        }

        @Test
        @DisplayName("管理员角色可正常查询成绩列表")
        void listResults_admin_shouldReturnList() {
            Exam exam = buildExam();
            when(examService.getForEdit(adminActor, EXAM_ID)).thenReturn(exam);
            when(resultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<Map<String, Object>> results = teacherResultService.listResults(adminActor, EXAM_ID);

            assertTrue(results.isEmpty());
        }

        @Test
        @DisplayName("totalScore为null时默认为0")
        void listResults_nullTotalScore_shouldDefaultZero() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult r = buildExamResult(10L, null, null);
            when(resultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(r));
            when(userMapper.selectById(10L)).thenReturn(buildExamUser(10L, "王五"));

            List<Map<String, Object>> results = teacherResultService.listResults(teacherActor, EXAM_ID);

            assertEquals(0, results.get(0).get("totalScore"));
            assertEquals(0, results.get(0).get("finalScore"));
        }

        @Test
        @DisplayName("manualScore存在时finalScore等于manualScore")
        void listResults_manualScoreSet_finalScoreEqualsManual() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult r = buildExamResult(10L, 60, 88);
            when(resultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(r));
            when(userMapper.selectById(10L)).thenReturn(buildExamUser(10L, "赵六"));

            List<Map<String, Object>> results = teacherResultService.listResults(teacherActor, EXAM_ID);

            assertEquals(60, results.get(0).get("totalScore"));
            assertEquals(88, results.get(0).get("manualScore"));
            assertEquals(88, results.get(0).get("finalScore"));
        }

        @Test
        @DisplayName("用户不存在时username为null")
        void listResults_userNotFound_usernameNull() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult r = buildExamResult(10L, 70, null);
            when(resultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(r));
            when(userMapper.selectById(10L)).thenReturn(null);

            List<Map<String, Object>> results = teacherResultService.listResults(teacherActor, EXAM_ID);

            assertNull(results.get(0).get("username"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listResultsPaged() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listResultsPaged() - 分页查询成绩")
    class ListResultsPagedTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void listResultsPaged_student_shouldThrow() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherResultService.listResultsPaged(studentActor, EXAM_ID, 1, 10));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("分页查询返回正确分页信息")
        void listResultsPaged_shouldReturnPagedResult() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult r1 = buildExamResult(10L, 85, null);
            Page<ExamResult> page = new Page<>(1, 10);
            page.setRecords(List.of(r1));
            page.setTotal(1);
            when(resultMapper.selectPage(any(Page.class), any(QueryWrapper.class))).thenReturn(page);

            when(userMapper.selectById(10L)).thenReturn(buildExamUser(10L, "张三"));

            PageResult<Map<String, Object>> result = teacherResultService.listResultsPaged(teacherActor, EXAM_ID, 1, 10);

            assertTrue(result.isSuccess());
            assertEquals(1, result.getRecords().size());
            assertEquals(1, result.getTotal());
            assertEquals(1, result.getPage());
            assertEquals(10, result.getSize());
        }

        @Test
        @DisplayName("分页查询中manualScore为null时finalScore等于totalScore")
        void listResultsPaged_noManualScore_finalScoreEqualsTotal() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult r = buildExamResult(10L, 75, null);
            Page<ExamResult> page = new Page<>(1, 10);
            page.setRecords(List.of(r));
            page.setTotal(1);
            when(resultMapper.selectPage(any(Page.class), any(QueryWrapper.class))).thenReturn(page);
            when(userMapper.selectById(10L)).thenReturn(buildExamUser(10L, "李四"));

            PageResult<Map<String, Object>> result = teacherResultService.listResultsPaged(teacherActor, EXAM_ID, 1, 10);

            assertEquals(75, result.getRecords().get(0).get("totalScore"));
            assertNull(result.getRecords().get(0).get("manualScore"));
            assertEquals(75, result.getRecords().get(0).get("finalScore"));
        }

        @Test
        @DisplayName("分页查询结果为空时返回空列表")
        void listResultsPaged_emptyResult_shouldReturnEmpty() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            Page<ExamResult> page = new Page<>(1, 10);
            page.setRecords(List.of());
            page.setTotal(0);
            when(resultMapper.selectPage(any(Page.class), any(QueryWrapper.class))).thenReturn(page);

            PageResult<Map<String, Object>> result = teacherResultService.listResultsPaged(teacherActor, EXAM_ID, 1, 10);

            assertTrue(result.getRecords().isEmpty());
            assertEquals(0, result.getTotal());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  setManualScore() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("setManualScore() - 设置人工评分")
    class SetManualScoreTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void setManualScore_student_shouldThrow() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherResultService.setManualScore(studentActor, EXAM_ID, 10L, 90));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("成绩不存在时应抛出异常")
        void setManualScore_resultNotFound_shouldThrow() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> teacherResultService.setManualScore(teacherActor, EXAM_ID, 10L, 90));
            assertEquals("成绩不存在", ex.getMessage());
        }

        @Test
        @DisplayName("设置人工评分成功并更新数据库")
        void setManualScore_success_shouldUpdate() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult result = buildExamResult(10L, 60, null);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            teacherResultService.setManualScore(teacherActor, EXAM_ID, 10L, 88);

            assertEquals(88, result.getManualScore());
            verify(resultMapper).updateById(result);
        }

        @Test
        @DisplayName("设置人工评分后应发送成绩通知")
        void setManualScore_success_shouldSendNotification() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult result = buildExamResult(10L, 60, null);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            teacherResultService.setManualScore(teacherActor, EXAM_ID, 10L, 88);

            verify(notificationService).sendGradeNotification(
                    eq(10L), eq("考试"), eq("测试考试"), eq(88), eq("EXAM"), eq(EXAM_ID));
        }

        @Test
        @DisplayName("设置manualScore为null时通知分数使用totalScore")
        void setManualScore_nullManualScore_notificationUsesTotalScore() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult result = buildExamResult(10L, 70, 80);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            teacherResultService.setManualScore(teacherActor, EXAM_ID, 10L, null);

            assertNull(result.getManualScore());
            verify(notificationService).sendGradeNotification(
                    eq(10L), eq("考试"), eq("测试考试"), eq(70), eq("EXAM"), eq(EXAM_ID));
        }

        @Test
        @DisplayName("设置manualScore为null且totalScore也为null时通知分数为0")
        void setManualScore_bothNull_notificationScoreZero() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult result = buildExamResult(10L, null, 80);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            teacherResultService.setManualScore(teacherActor, EXAM_ID, 10L, null);

            verify(notificationService).sendGradeNotification(
                    eq(10L), eq("考试"), eq("测试考试"), eq(0), eq("EXAM"), eq(EXAM_ID));
        }

        @Test
        @DisplayName("管理员角色也可设置人工评分")
        void setManualScore_admin_shouldSucceed() {
            Exam exam = buildExam();
            when(examService.getForEdit(adminActor, EXAM_ID)).thenReturn(exam);

            ExamResult result = buildExamResult(10L, 60, null);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            teacherResultService.setManualScore(adminActor, EXAM_ID, 10L, 95);

            assertEquals(95, result.getManualScore());
            verify(resultMapper).updateById(result);
            verify(notificationService).sendGradeNotification(
                    eq(10L), eq("考试"), eq("测试考试"), eq(95), eq("EXAM"), eq(EXAM_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listSubmissions() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listSubmissions() - 查询提交记录")
    class ListSubmissionsTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void listSubmissions_student_shouldThrow() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherResultService.listSubmissions(studentActor, EXAM_ID, null));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("不指定studentId时查询所有提交记录")
        void listSubmissions_noStudentId_shouldReturnAll() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamSubmission s1 = buildExamSubmission(1L, 10L, 100L);
            ExamSubmission s2 = buildExamSubmission(2L, 11L, 101L);
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(s1, s2));
            when(userMapper.selectById(10L)).thenReturn(buildExamUser(10L, "张三"));
            when(userMapper.selectById(11L)).thenReturn(buildExamUser(11L, "李四"));

            List<Map<String, Object>> results = teacherResultService.listSubmissions(teacherActor, EXAM_ID, null);

            assertEquals(2, results.size());
            assertEquals(1L, results.get(0).get("id"));
            assertEquals(10L, results.get(0).get("studentId"));
            assertEquals("张三", results.get(0).get("username"));
            assertEquals(100L, results.get(0).get("questionId"));
            assertEquals("ACCEPTED", results.get(0).get("status"));
            assertEquals(80, results.get(0).get("score"));
            assertEquals("A", results.get(0).get("selectedOption"));
            assertEquals("print('hello')", results.get(0).get("sourceCode"));
            assertNotNull(results.get(0).get("createdAt"));
        }

        @Test
        @DisplayName("指定studentId时只查询该学生的提交记录")
        void listSubmissions_withStudentId_shouldFilter() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamSubmission s1 = buildExamSubmission(1L, 10L, 100L);
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(s1));
            when(userMapper.selectById(10L)).thenReturn(buildExamUser(10L, "张三"));

            List<Map<String, Object>> results = teacherResultService.listSubmissions(teacherActor, EXAM_ID, 10L);

            assertEquals(1, results.size());
            assertEquals(10L, results.get(0).get("studentId"));
        }

        @Test
        @DisplayName("提交记录用户不存在时username为null")
        void listSubmissions_userNotFound_usernameNull() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamSubmission s1 = buildExamSubmission(1L, 10L, 100L);
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(s1));
            when(userMapper.selectById(10L)).thenReturn(null);

            List<Map<String, Object>> results = teacherResultService.listSubmissions(teacherActor, EXAM_ID, null);

            assertNull(results.get(0).get("username"));
        }

        @Test
        @DisplayName("detailJson为null时detail为null")
        void listSubmissions_nullDetailJson_detailNull() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamSubmission s1 = buildExamSubmission(1L, 10L, 100L);
            s1.setDetailJson(null);
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(s1));
            when(userMapper.selectById(10L)).thenReturn(buildExamUser(10L, "张三"));

            List<Map<String, Object>> results = teacherResultService.listSubmissions(teacherActor, EXAM_ID, null);

            assertNull(results.get(0).get("detail"));
        }

        @Test
        @DisplayName("detailJson为空白字符串时detail为null")
        void listSubmissions_blankDetailJson_detailNull() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamSubmission s1 = buildExamSubmission(1L, 10L, 100L);
            s1.setDetailJson("   ");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(s1));
            when(userMapper.selectById(10L)).thenReturn(buildExamUser(10L, "张三"));

            List<Map<String, Object>> results = teacherResultService.listSubmissions(teacherActor, EXAM_ID, null);

            assertNull(results.get(0).get("detail"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  exportExcel() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("exportExcel() - 导出Excel")
    class ExportExcelTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void exportExcel_student_shouldThrow() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherResultService.exportExcel(studentActor, EXAM_ID));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("导出成功返回非空字节数组")
        void exportExcel_success_shouldReturnByteArray() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);

            ExamResult r1 = buildExamResult(10L, 85, null);
            when(resultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(r1));
            when(userMapper.selectById(10L)).thenReturn(buildExamUser(10L, "张三"));

            byte[] bytes = teacherResultService.exportExcel(teacherActor, EXAM_ID);

            assertNotNull(bytes);
            assertTrue(bytes.length > 0);
        }

        @Test
        @DisplayName("无成绩数据时导出仅含表头的Excel")
        void exportExcel_noResults_shouldReturnHeaderOnly() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);
            when(resultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            byte[] bytes = teacherResultService.exportExcel(teacherActor, EXAM_ID);

            assertNotNull(bytes);
            assertTrue(bytes.length > 0);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  assertTeacherOrAdmin() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("权限校验 - assertTeacherOrAdmin")
    class AssertTeacherOrAdminTests {

        @Test
        @DisplayName("教师角色应通过权限校验")
        void teacherRole_shouldPass() {
            Exam exam = buildExam();
            when(examService.getForEdit(teacherActor, EXAM_ID)).thenReturn(exam);
            when(resultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            assertDoesNotThrow(() -> teacherResultService.listResults(teacherActor, EXAM_ID));
        }

        @Test
        @DisplayName("管理员角色应通过权限校验")
        void adminRole_shouldPass() {
            Exam exam = buildExam();
            when(examService.getForEdit(adminActor, EXAM_ID)).thenReturn(exam);
            when(resultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            assertDoesNotThrow(() -> teacherResultService.listResults(adminActor, EXAM_ID));
        }

        @Test
        @DisplayName("学生角色在listResults中应抛出异常")
        void studentRole_listResults_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> teacherResultService.listResults(studentActor, EXAM_ID));
        }

        @Test
        @DisplayName("学生角色在listResultsPaged中应抛出异常")
        void studentRole_listResultsPaged_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> teacherResultService.listResultsPaged(studentActor, EXAM_ID, 1, 10));
        }

        @Test
        @DisplayName("学生角色在setManualScore中应抛出异常")
        void studentRole_setManualScore_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> teacherResultService.setManualScore(studentActor, EXAM_ID, 10L, 90));
        }

        @Test
        @DisplayName("学生角色在listSubmissions中应抛出异常")
        void studentRole_listSubmissions_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> teacherResultService.listSubmissions(studentActor, EXAM_ID, null));
        }

        @Test
        @DisplayName("学生角色在exportExcel中应抛出异常")
        void studentRole_exportExcel_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> teacherResultService.exportExcel(studentActor, EXAM_ID));
        }
    }
}
