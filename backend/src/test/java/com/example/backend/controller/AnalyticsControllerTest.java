package com.example.backend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.analytics.StudentAnalyticsService;
import com.example.backend.analytics.dto.StudentReportResponse;
import com.example.backend.common.Result;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.mapper.HomeworkMapper;
import com.example.backend.mapper.HomeworkResultMapper;
import com.example.backend.mapper.PracticeCompletionMapper;
import com.example.backend.mapper.PracticeSubmissionMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.practice.PracticeCompletion;
import com.example.backend.practice.PracticeSubmission;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AnalyticsController 单元测试")
class AnalyticsControllerTest {

    @Mock
    private PracticeCompletionMapper practiceCompletionMapper;

    @Mock
    private PracticeSubmissionMapper practiceSubmissionMapper;

    @Mock
    private QuestionMapper questionMapper;

    @Mock
    private WrongQuestionService wrongQuestionService;

    @Mock
    private ExamMapper examMapper;

    @Mock
    private ExamResultMapper examResultMapper;

    @Mock
    private HomeworkMapper homeworkMapper;

    @Mock
    private HomeworkResultMapper homeworkResultMapper;

    @Mock
    private StudentAnalyticsService studentAnalyticsService;

    @InjectMocks
    private AnalyticsController analyticsController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private ExamUserDetails studentUser;
    private static final Long STUDENT_ID = 10L;

    @BeforeEach
    void setUp() {
        securityUtilMock = mockStatic(SecurityUtil.class);
        studentUser = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
    }

    private Question buildQuestion(Long id, Difficulty difficulty, String knowledgePoints) {
        Question q = new Question();
        q.setId(id);
        q.setDifficulty(difficulty);
        q.setKnowledgePoints(knowledgePoints);
        q.setDeleted(0);
        return q;
    }

    private PracticeCompletion buildCompletion(Long questionId) {
        PracticeCompletion pc = new PracticeCompletion();
        pc.setUserId(STUDENT_ID);
        pc.setQuestionId(questionId);
        pc.setCompletedAt(LocalDateTime.now());
        return pc;
    }

    private PracticeSubmission buildSubmission(Integer score, LocalDateTime createdAt) {
        PracticeSubmission ps = new PracticeSubmission();
        ps.setUserId(STUDENT_ID);
        ps.setScore(score);
        ps.setCreatedAt(createdAt);
        return ps;
    }

    private ExamResult buildExamResult(Long examId, Integer totalScore, LocalDateTime createdAt) {
        ExamResult er = new ExamResult();
        er.setExamId(examId);
        er.setStudentId(STUDENT_ID);
        er.setTotalScore(totalScore);
        er.setCreatedAt(createdAt);
        return er;
    }

    private HomeworkResult buildHomeworkResult(Long homeworkId, Integer totalScore, LocalDateTime submittedAt) {
        HomeworkResult hr = new HomeworkResult();
        hr.setHomeworkId(homeworkId);
        hr.setStudentId(STUDENT_ID);
        hr.setTotalScore(totalScore);
        hr.setSubmittedAt(submittedAt);
        return hr;
    }

    // ==================== 获取学习报告 ====================

    @Nested
    @DisplayName("获取学习报告接口")
    class GetStudentReport {

        @Test
        @DisplayName("获取学习报告 - 成功")
        void getStudentReport_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            StudentReportResponse.OverallStats stats = new StudentReportResponse.OverallStats(
                    3, 5, 78.5, 95.0, 80.0, 10, 4, 65.3);
            StudentReportResponse report = new StudentReportResponse(
                    STUDENT_ID, "student1", "张三", stats,
                    List.of(), List.of(),
                    new StudentReportResponse.WrongQuestionDistribution(Map.of(), Map.of(), Map.of(), 10, 4),
                    List.of("学习状态良好，继续保持！"));

            when(studentAnalyticsService.getStudentReport(STUDENT_ID)).thenReturn(report);

            Result<StudentReportResponse> result = analyticsController.getStudentReport();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().userId()).isEqualTo(STUDENT_ID);
            assertThat(result.getData().overallStats().totalExams()).isEqualTo(3);
            assertThat(result.getData().overallStats().averageScore()).isEqualTo(78.5);
            verify(studentAnalyticsService).getStudentReport(STUDENT_ID);
        }

        @Test
        @DisplayName("获取学习报告 - 包含学习建议")
        void getStudentReport_withSuggestions() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            StudentReportResponse report = new StudentReportResponse(
                    STUDENT_ID, "student1", "张三",
                    new StudentReportResponse.OverallStats(0, 0, 0, 0, 0, 25, 2, 30.0),
                    List.of(), List.of(),
                    new StudentReportResponse.WrongQuestionDistribution(Map.of(), Map.of(), Map.of(), 25, 2),
                    List.of("建议加强基础知识学习", "错题较多，建议使用错题重练功能"));

            when(studentAnalyticsService.getStudentReport(STUDENT_ID)).thenReturn(report);

            Result<StudentReportResponse> result = analyticsController.getStudentReport();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().studySuggestions()).hasSize(2);
        }
    }

    // ==================== 获取概览数据 ====================

    @Nested
    @DisplayName("获取概览数据接口")
    class GetOverview {

        @Test
        @DisplayName("获取概览 - 正常数据")
        void getOverview_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            when(questionMapper.selectCount(any(QueryWrapper.class))).thenReturn(100L);
            when(practiceCompletionMapper.selectCount(any(QueryWrapper.class))).thenReturn(60L);
            when(wrongQuestionService.countWrongQuestions(STUDENT_ID, false)).thenReturn(15);
            when(practiceSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(10L);

            Result<Map<String, Object>> result = analyticsController.getOverview();

            assertThat(result.isSuccess()).isTrue();
            Map<String, Object> data = result.getData();
            assertThat(data.get("totalQuestions")).isEqualTo(100);
            assertThat(data.get("completedCount")).isEqualTo(60);
            assertThat(data.get("wrongCount")).isEqualTo(15);
            assertThat(data.get("todaySubmissions")).isEqualTo(10);
        }

        @Test
        @DisplayName("获取概览 - 无题目时完成率为0")
        void getOverview_noQuestions_zeroRate() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            when(questionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(practiceCompletionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(wrongQuestionService.countWrongQuestions(STUDENT_ID, false)).thenReturn(0);
            when(practiceSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            Result<Map<String, Object>> result = analyticsController.getOverview();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("completionRate")).isEqualTo(0.0);
        }

        @Test
        @DisplayName("获取概览 - 部分完成时计算正确完成率")
        void getOverview_partialCompletion_correctRate() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            when(questionMapper.selectCount(any(QueryWrapper.class))).thenReturn(200L);
            when(practiceCompletionMapper.selectCount(any(QueryWrapper.class))).thenReturn(50L);
            when(wrongQuestionService.countWrongQuestions(STUDENT_ID, false)).thenReturn(5);
            when(practiceSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(3L);

            Result<Map<String, Object>> result = analyticsController.getOverview();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("completionRate")).isEqualTo(25.0);
        }
    }

    // ==================== 获取考试成绩 ====================

    @Nested
    @DisplayName("获取考试成绩接口")
    class GetExamScores {

        @Test
        @DisplayName("获取考试成绩 - 有成绩记录")
        void getExamScores_withResults() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            ExamResult er = buildExamResult(1L, 85, LocalDateTime.now());
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(er));

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setName("期末考试");
            exam.setTotalScore(100);
            when(examMapper.selectById(1L)).thenReturn(exam);

            Result<List<Map<String, Object>>> result = analyticsController.getExamScores();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(1);
            assertThat(result.getData().get(0).get("score")).isEqualTo(85);
            assertThat(result.getData().get(0).get("examName")).isEqualTo("期末考试");
        }

        @Test
        @DisplayName("获取考试成绩 - 无成绩记录")
        void getExamScores_noResults() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            Result<List<Map<String, Object>>> result = analyticsController.getExamScores();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isEmpty();
        }

        @Test
        @DisplayName("获取考试成绩 - 考试不存在时跳过该记录")
        void getExamScores_examNull_skipped() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            ExamResult er = buildExamResult(999L, 80, LocalDateTime.now());
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(er));
            when(examMapper.selectById(999L)).thenReturn(null);

            Result<List<Map<String, Object>>> result = analyticsController.getExamScores();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isEmpty();
        }
    }

    // ==================== 获取作业成绩 ====================

    @Nested
    @DisplayName("获取作业成绩接口")
    class GetHomeworkScores {

        @Test
        @DisplayName("获取作业成绩 - 有成绩记录")
        void getHomeworkScores_withResults() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            HomeworkResult hr = buildHomeworkResult(1L, 90, LocalDateTime.now());
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hr));

            Homework hw = new Homework();
            hw.setId(1L);
            hw.setName("Java作业");
            hw.setTotalScore(100);
            hw.setDeleted(0);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            Result<List<Map<String, Object>>> result = analyticsController.getHomeworkScores();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(1);
            assertThat(result.getData().get(0).get("score")).isEqualTo(90);
        }

        @Test
        @DisplayName("获取作业成绩 - 已删除作业跳过")
        void getHomeworkScores_deletedHomework_skipped() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            HomeworkResult hr = buildHomeworkResult(1L, 90, LocalDateTime.now());
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hr));

            Homework hw = new Homework();
            hw.setId(1L);
            hw.setName("已删除作业");
            hw.setTotalScore(100);
            hw.setDeleted(1);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            Result<List<Map<String, Object>>> result = analyticsController.getHomeworkScores();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isEmpty();
        }
    }

    // ==================== 获取难度分布 ====================

    @Nested
    @DisplayName("获取难度分布接口")
    class GetDifficultyDistribution {

        @Test
        @DisplayName("获取难度分布 - 正常数据")
        void getDifficultyDistribution_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            Question q1 = buildQuestion(1L, Difficulty.EASY, "基础");
            Question q2 = buildQuestion(2L, Difficulty.MEDIUM, "进阶");
            Question q3 = buildQuestion(3L, Difficulty.HARD, "高级");
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q1, q2, q3));

            PracticeCompletion pc = buildCompletion(1L);
            when(practiceCompletionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(pc));

            Result<Map<String, Object>> result = analyticsController.getDifficultyDistribution();

            assertThat(result.isSuccess()).isTrue();
            @SuppressWarnings("unchecked")
            Map<String, Integer> total = (Map<String, Integer>) result.getData().get("total");
            @SuppressWarnings("unchecked")
            Map<String, Integer> completed = (Map<String, Integer>) result.getData().get("completed");
            assertThat(total).containsEntry("EASY", 1);
            assertThat(total).containsEntry("MEDIUM", 1);
            assertThat(completed).containsEntry("EASY", 1);
        }

        @Test
        @DisplayName("获取难度分布 - 无题目时返回空分布")
        void getDifficultyDistribution_noQuestions() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(practiceCompletionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            Result<Map<String, Object>> result = analyticsController.getDifficultyDistribution();

            assertThat(result.isSuccess()).isTrue();
            @SuppressWarnings("unchecked")
            Map<String, Integer> total = (Map<String, Integer>) result.getData().get("total");
            assertThat(total).isEmpty();
        }
    }

    // ==================== 获取知识点掌握情况 ====================

    @Nested
    @DisplayName("获取知识点掌握情况接口")
    class GetKnowledgePoints {

        @Test
        @DisplayName("获取知识点掌握 - 正常数据")
        void getKnowledgePoints_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            Question q1 = buildQuestion(1L, Difficulty.EASY, "Java基础,面向对象");
            Question q2 = buildQuestion(2L, Difficulty.MEDIUM, "Java基础");
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q1, q2));

            PracticeCompletion pc = buildCompletion(1L);
            when(practiceCompletionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(pc));

            WrongQuestion wq = new WrongQuestion();
            wq.setQuestionId(2L);
            when(wrongQuestionService.getWrongQuestions(STUDENT_ID, false)).thenReturn(List.of(wq));

            Result<List<Map<String, Object>>> result = analyticsController.getKnowledgePoints();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isNotEmpty();
        }

        @Test
        @DisplayName("获取知识点掌握 - 无知识点题目被跳过")
        void getKnowledgePoints_nullKnowledgePoints_skipped() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            Question q = buildQuestion(1L, Difficulty.EASY, null);
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q));
            when(practiceCompletionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(wrongQuestionService.getWrongQuestions(STUDENT_ID, false)).thenReturn(Collections.emptyList());

            Result<List<Map<String, Object>>> result = analyticsController.getKnowledgePoints();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isEmpty();
        }
    }

    // ==================== 获取周活跃度 ====================

    @Nested
    @DisplayName("获取周活跃度接口")
    class GetWeeklyActivity {

        @Test
        @DisplayName("获取周活跃度 - 返回7天数据")
        void getWeeklyActivity_returns7Days() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            Result<List<Map<String, Object>>> result = analyticsController.getWeeklyActivity();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(7);
        }

        @Test
        @DisplayName("获取周活跃度 - 有提交记录时统计正确")
        void getWeeklyActivity_withSubmissions() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            PracticeSubmission ps = buildSubmission(80, LocalDateTime.now());
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(ps));

            Result<List<Map<String, Object>>> result = analyticsController.getWeeklyActivity();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(7);
            // 至少有一天有提交
            boolean hasNonZeroDay = result.getData().stream()
                    .anyMatch(m -> (int) m.get("count") > 0);
            assertThat(hasNonZeroDay).isTrue();
        }
    }

    // ==================== 获取成绩趋势 ====================

    @Nested
    @DisplayName("获取成绩趋势接口")
    class GetScoreTrend {

        @Test
        @DisplayName("获取成绩趋势 - 返回30天数据")
        void getScoreTrend_returns30Days() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            Result<List<Map<String, Object>>> result = analyticsController.getScoreTrend();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(30);
        }

        @Test
        @DisplayName("获取成绩趋势 - 有提交时包含分数")
        void getScoreTrend_withSubmissions() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);

            PracticeSubmission ps = buildSubmission(85, LocalDateTime.now());
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(ps));

            Result<List<Map<String, Object>>> result = analyticsController.getScoreTrend();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(30);
            // 至少有一天有分数
            boolean hasScore = result.getData().stream()
                    .anyMatch(m -> m.get("score") != null);
            assertThat(hasScore).isTrue();
        }

        @Test
        @DisplayName("获取成绩趋势 - 无提交时分数为null")
        void getScoreTrend_noSubmissions_nullScore() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            Result<List<Map<String, Object>>> result = analyticsController.getScoreTrend();

            assertThat(result.isSuccess()).isTrue();
            boolean allNull = result.getData().stream()
                    .allMatch(m -> m.get("score") == null);
            assertThat(allNull).isTrue();
        }
    }
}
