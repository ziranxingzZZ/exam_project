package com.example.backend.analytics;

import com.example.backend.BaseServiceTest;
import com.example.backend.analytics.dto.StudentReportResponse;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.*;
import com.example.backend.practice.PracticeCompletion;
import com.example.backend.practice.PracticeSubmission;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import com.example.backend.user.ExamUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class StudentAnalyticsServiceTest extends BaseServiceTest {

    @Mock
    private ExamResultMapper examResultMapper;

    @Mock
    private HomeworkResultMapper homeworkResultMapper;

    @Mock
    private ExamMapper examMapper;

    @Mock
    private HomeworkMapper homeworkMapper;

    @Mock
    private WrongQuestionService wrongQuestionService;

    @Mock
    private QuestionMapper questionMapper;

    @Mock
    private ExamUserMapper examUserMapper;

    @Mock
    private PracticeCompletionMapper practiceCompletionMapper;

    @Mock
    private PracticeSubmissionMapper practiceSubmissionMapper;

    @InjectMocks
    private StudentAnalyticsService studentAnalyticsService;

    private static final Long USER_ID = 1L;

    private ExamUser buildUser() {
        ExamUser user = new ExamUser();
        user.setId(USER_ID);
        user.setUsername("testuser");
        user.setRealName("测试用户");
        return user;
    }

    private ExamResult buildExamResult(Long examId, Integer score, LocalDateTime createdAt) {
        ExamResult er = new ExamResult();
        er.setExamId(examId);
        er.setStudentId(USER_ID);
        er.setTotalScore(score);
        er.setCreatedAt(createdAt);
        return er;
    }

    private Exam buildExam(Long id, String name, Integer totalScore) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName(name);
        exam.setTotalScore(totalScore);
        return exam;
    }

    private HomeworkResult buildHomeworkResult(Long homeworkId, Integer score, LocalDateTime submittedAt) {
        HomeworkResult hr = new HomeworkResult();
        hr.setHomeworkId(homeworkId);
        hr.setStudentId(USER_ID);
        hr.setTotalScore(score);
        hr.setSubmittedAt(submittedAt);
        return hr;
    }

    private Homework buildHomework(Long id, String name, Integer totalScore) {
        Homework hw = new Homework();
        hw.setId(id);
        hw.setName(name);
        hw.setTotalScore(totalScore);
        hw.setDeleted(0);
        return hw;
    }

    private WrongQuestion buildWrongQuestion(Long questionId) {
        WrongQuestion wq = new WrongQuestion();
        wq.setId(1L);
        wq.setUserId(USER_ID);
        wq.setQuestionId(questionId);
        return wq;
    }

    private Question buildQuestion(Long id, QuestionType type, Difficulty difficulty, String knowledgePoints) {
        Question q = new Question();
        q.setId(id);
        q.setType(type);
        q.setDifficulty(difficulty);
        q.setKnowledgePoints(knowledgePoints);
        q.setDeleted(0);
        return q;
    }

    private PracticeCompletion buildCompletion(Long questionId) {
        PracticeCompletion pc = new PracticeCompletion();
        pc.setUserId(USER_ID);
        pc.setQuestionId(questionId);
        return pc;
    }

    private PracticeSubmission buildSubmission(String status, Integer score) {
        PracticeSubmission ps = new PracticeSubmission();
        ps.setUserId(USER_ID);
        ps.setStatus(status);
        ps.setScore(score);
        return ps;
    }

    // ---- 基本报告生成 ----

    @Nested
    @DisplayName("getStudentReport() - 基本报告生成")
    class BasicReportTests {

        @Test
        @DisplayName("应正确返回用户基本信息")
        void shouldReturnUserInfo() {
            ExamUser user = buildUser();
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            assertEquals(USER_ID, report.userId());
            assertEquals("testuser", report.username());
            assertEquals("测试用户", report.realName());
        }

        @Test
        @DisplayName("用户不存在时应返回空用户名和真实姓名")
        void shouldReturnEmptyNameWhenUserNotFound() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(null);
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            assertEquals("", report.username());
            assertEquals("", report.realName());
        }
    }

    // ---- 总体统计 ----

    @Nested
    @DisplayName("getStudentReport() - 总体统计")
    class OverallStatsTests {

        @Test
        @DisplayName("无考试和作业数据时统计应为零")
        void shouldReturnZeroStatsWhenNoData() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            StudentReportResponse.OverallStats stats = report.overallStats();
            assertEquals(0, stats.totalExams());
            assertEquals(0, stats.totalHomework());
            assertEquals(0.0, stats.averageScore());
            assertEquals(0.0, stats.highestScore());
            assertEquals(0.0, stats.passRate());
            assertEquals(0, stats.totalWrongQuestions());
            assertEquals(0, stats.masteredWrongQuestions());
            assertEquals(0.0, stats.accuracyRate());
        }

        @Test
        @DisplayName("应正确计算考试平均分、最高分和及格率")
        void shouldCalculateExamStatsCorrectly() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());

            ExamResult er1 = buildExamResult(1L, 80, LocalDateTime.of(2025, 1, 10, 10, 0));
            ExamResult er2 = buildExamResult(2L, 50, LocalDateTime.of(2025, 1, 15, 10, 0));
            when(examResultMapper.selectList(any())).thenReturn(List.of(er1, er2));

            when(examMapper.selectById(1L)).thenReturn(buildExam(1L, "考试1", 100));
            when(examMapper.selectById(2L)).thenReturn(buildExam(2L, "考试2", 100));

            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            StudentReportResponse.OverallStats stats = report.overallStats();
            assertEquals(2, stats.totalExams());
            // 平均分 = (80 + 50) / 2 = 65.0
            assertEquals(65.0, stats.averageScore());
            // 最高分 = 80.0
            assertEquals(80.0, stats.highestScore());
            // 及格率 = 1/2 * 100 = 50.0
            assertEquals(50.0, stats.passRate());
        }

        @Test
        @DisplayName("应跳过totalScore为null或0的考试")
        void shouldSkipInvalidExams() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());

            ExamResult er1 = buildExamResult(1L, 80, LocalDateTime.of(2025, 1, 10, 10, 0));
            ExamResult er2 = buildExamResult(2L, 50, LocalDateTime.of(2025, 1, 15, 10, 0));
            when(examResultMapper.selectList(any())).thenReturn(List.of(er1, er2));

            when(examMapper.selectById(1L)).thenReturn(buildExam(1L, "考试1", 100));
            // totalScore为null的考试
            Exam invalidExam = buildExam(2L, "考试2", null);
            when(examMapper.selectById(2L)).thenReturn(invalidExam);

            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            StudentReportResponse.OverallStats stats = report.overallStats();
            // 只有考试1有效，平均分=80.0
            assertEquals(80.0, stats.averageScore());
            assertEquals(80.0, stats.highestScore());
        }

        @Test
        @DisplayName("应跳过已删除的作业")
        void shouldSkipDeletedHomework() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());

            when(examResultMapper.selectList(any())).thenReturn(List.of());

            HomeworkResult hr1 = buildHomeworkResult(1L, 90, LocalDateTime.of(2025, 1, 10, 10, 0));
            HomeworkResult hr2 = buildHomeworkResult(2L, 60, LocalDateTime.of(2025, 1, 15, 10, 0));
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of(hr1, hr2));

            Homework hw1 = buildHomework(1L, "作业1", 100);
            Homework hw2 = buildHomework(2L, "作业2", 100);
            hw2.setDeleted(1); // 已删除
            when(homeworkMapper.selectById(1L)).thenReturn(hw1);
            when(homeworkMapper.selectById(2L)).thenReturn(hw2);

            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            StudentReportResponse.OverallStats stats = report.overallStats();
            assertEquals(2, stats.totalHomework());
            // 只有作业1有效，平均分=90.0
            assertEquals(90.0, stats.averageScore());
        }

        @Test
        @DisplayName("应正确计算练习提交正确率")
        void shouldCalculateAccuracyRate() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            PracticeSubmission ps1 = buildSubmission("AC", null);
            PracticeSubmission ps2 = buildSubmission("WA", 0);
            PracticeSubmission ps3 = buildSubmission("AC", 10);
            PracticeSubmission ps4 = buildSubmission("WA", null);
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of(ps1, ps2, ps3, ps4));

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            // AC: ps1, ps3; score>0: ps3 => 正确: ps1(AC), ps3(AC且score>0) = 2个
            // 总提交4个，正确率 = 2/4 * 100 = 50.0
            assertEquals(50.0, report.overallStats().accuracyRate());
        }

        @Test
        @DisplayName("应正确统计错题数和已掌握错题数")
        void shouldCountWrongQuestions() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            WrongQuestion wq1 = buildWrongQuestion(100L);
            WrongQuestion wq2 = buildWrongQuestion(101L);
            WrongQuestion wq3 = buildWrongQuestion(102L);
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true)))
                    .thenReturn(List.of(wq1, wq2, wq3));
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false)))
                    .thenReturn(List.of(wq1, wq2)); // 未掌握2个

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            StudentReportResponse.OverallStats stats = report.overallStats();
            assertEquals(3, stats.totalWrongQuestions());
            assertEquals(1, stats.masteredWrongQuestions()); // 3 - 2 = 1
        }
    }

    // ---- 成绩趋势 ----

    @Nested
    @DisplayName("getStudentReport() - 成绩趋势")
    class ScoreTrendTests {

        @Test
        @DisplayName("应按日期排序生成成绩趋势")
        void shouldBuildSortedScoreTrend() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());

            ExamResult er1 = buildExamResult(1L, 80, LocalDateTime.of(2025, 1, 15, 10, 0));
            ExamResult er2 = buildExamResult(2L, 90, LocalDateTime.of(2025, 1, 10, 10, 0));
            when(examResultMapper.selectList(any())).thenReturn(List.of(er1, er2));
            when(examMapper.selectById(1L)).thenReturn(buildExam(1L, "考试1", 100));
            when(examMapper.selectById(2L)).thenReturn(buildExam(2L, "考试2", 100));

            HomeworkResult hr1 = buildHomeworkResult(1L, 70, LocalDateTime.of(2025, 1, 12, 10, 0));
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of(hr1));
            when(homeworkMapper.selectById(1L)).thenReturn(buildHomework(1L, "作业1", 100));

            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            List<StudentReportResponse.ScoreTrendItem> trend = report.scoreTrend();
            assertEquals(3, trend.size());
            // 按日期排序：1/10, 1/12, 1/15
            assertEquals("2025-01-10", trend.get(0).date());
            assertEquals("2025-01-12", trend.get(1).date());
            assertEquals("2025-01-15", trend.get(2).date());
            // 验证类型
            assertEquals("exam", trend.get(0).type());
            assertEquals("homework", trend.get(1).type());
            assertEquals("exam", trend.get(2).type());
        }

        @Test
        @DisplayName("考试不存在时应跳过该成绩趋势项")
        void shouldSkipTrendWhenExamNotFound() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());

            ExamResult er1 = buildExamResult(1L, 80, LocalDateTime.of(2025, 1, 10, 10, 0));
            when(examResultMapper.selectList(any())).thenReturn(List.of(er1));
            when(examMapper.selectById(1L)).thenReturn(null); // 考试不存在

            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            assertTrue(report.scoreTrend().isEmpty());
        }
    }

    // ---- 知识点掌握 ----

    @Nested
    @DisplayName("getStudentReport() - 知识点掌握")
    class KnowledgePointTests {

        @Test
        @DisplayName("应正确计算知识点掌握率和等级")
        void shouldCalculateKnowledgePointMastery() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());

            // 已完成题目1和2
            PracticeCompletion pc1 = buildCompletion(1L);
            PracticeCompletion pc2 = buildCompletion(2L);
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of(pc1, pc2));

            // 题目1: 算法 - 已完成且不是错题 => 正确
            // 题目2: 算法,数组 - 已完成但是错题 => 不正确
            // 题目3: 数组 - 未完成 => 不正确
            WrongQuestion wq2 = buildWrongQuestion(2L);
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of(wq2));
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of(wq2));

            Question q1 = buildQuestion(1L, QuestionType.PROGRAMMING, Difficulty.MEDIUM, "算法");
            Question q2 = buildQuestion(2L, QuestionType.PROGRAMMING, Difficulty.HARD, "算法,数组");
            Question q3 = buildQuestion(3L, QuestionType.SINGLE_CHOICE, Difficulty.EASY, "数组");
            when(questionMapper.selectList(any())).thenReturn(List.of(q1, q2, q3));

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            List<StudentReportResponse.KnowledgePointItem> kps = report.knowledgePoints();
            assertFalse(kps.isEmpty());

            // 找到"算法"知识点：total=2(q1,q2), correct=1(只有q1已完成且非错题)
            StudentReportResponse.KnowledgePointItem algoKp = kps.stream()
                    .filter(kp -> "算法".equals(kp.name())).findFirst().orElse(null);
            assertNotNull(algoKp);
            assertEquals(2, algoKp.totalQuestions());
            assertEquals(1, algoKp.correctQuestions());
            // 掌握率 = 1/2*100 = 50.0 => "待加强"
            assertEquals(50.0, algoKp.masteryRate());
            assertEquals("待加强", algoKp.level());

            // 找到"数组"知识点：total=2(q2,q3), correct=0
            StudentReportResponse.KnowledgePointItem arrayKp = kps.stream()
                    .filter(kp -> "数组".equals(kp.name())).findFirst().orElse(null);
            assertNotNull(arrayKp);
            assertEquals(2, arrayKp.totalQuestions());
            assertEquals(0, arrayKp.correctQuestions());
            assertEquals(0.0, arrayKp.masteryRate());
            assertEquals("薄弱", arrayKp.level());
        }

        @Test
        @DisplayName("知识点掌握率>=60时应标记为已掌握")
        void shouldMarkAsMasteredWhenRateAbove60() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());

            PracticeCompletion pc1 = buildCompletion(1L);
            PracticeCompletion pc2 = buildCompletion(2L);
            PracticeCompletion pc3 = buildCompletion(3L);
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of(pc1, pc2, pc3));

            // 3个题目都已完成且都不是错题
            Question q1 = buildQuestion(1L, QuestionType.PROGRAMMING, Difficulty.MEDIUM, "算法");
            Question q2 = buildQuestion(2L, QuestionType.PROGRAMMING, Difficulty.HARD, "算法");
            Question q3 = buildQuestion(3L, QuestionType.SINGLE_CHOICE, Difficulty.EASY, "算法");
            when(questionMapper.selectList(any())).thenReturn(List.of(q1, q2, q3));

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            StudentReportResponse.KnowledgePointItem algoKp = report.knowledgePoints().stream()
                    .filter(kp -> "算法".equals(kp.name())).findFirst().orElse(null);
            assertNotNull(algoKp);
            assertEquals(3, algoKp.totalQuestions());
            assertEquals(3, algoKp.correctQuestions());
            assertEquals(100.0, algoKp.masteryRate());
            assertEquals("已掌握", algoKp.level());
        }
    }

    // ---- 错题分布 ----

    @Nested
    @DisplayName("getStudentReport() - 错题分布")
    class WrongQuestionDistributionTests {

        @Test
        @DisplayName("应正确统计错题按题型、难度、知识点的分布")
        void shouldBuildWrongQuestionDistribution() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());

            WrongQuestion wq1 = buildWrongQuestion(100L);
            WrongQuestion wq2 = buildWrongQuestion(101L);
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true)))
                    .thenReturn(List.of(wq1, wq2));
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false)))
                    .thenReturn(List.of(wq1)); // 1个未掌握

            Question q1 = buildQuestion(100L, QuestionType.PROGRAMMING, Difficulty.HARD, "算法,递归");
            Question q2 = buildQuestion(101L, QuestionType.SINGLE_CHOICE, Difficulty.EASY, "算法");
            when(questionMapper.selectList(any())).thenReturn(List.of(q1, q2));

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            StudentReportResponse.WrongQuestionDistribution dist = report.wrongQuestionDistribution();
            assertEquals(2, dist.total());
            assertEquals(1, dist.mastered()); // 2 - 1 = 1

            // 按题型
            assertEquals(1, dist.byType().get("PROGRAMMING"));
            assertEquals(1, dist.byType().get("SINGLE_CHOICE"));

            // 按难度
            assertEquals(1, dist.byDifficulty().get("HARD"));
            assertEquals(1, dist.byDifficulty().get("EASY"));

            // 按知识点
            assertEquals(2, dist.byKnowledgePoint().get("算法")); // 两个题目都有"算法"
            assertEquals(1, dist.byKnowledgePoint().get("递归"));
        }

        @Test
        @DisplayName("无错题时分布应为空")
        void shouldReturnEmptyDistributionWhenNoWrongQuestions() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            StudentReportResponse.WrongQuestionDistribution dist = report.wrongQuestionDistribution();
            assertEquals(0, dist.total());
            assertTrue(dist.byType().isEmpty());
            assertTrue(dist.byDifficulty().isEmpty());
            assertTrue(dist.byKnowledgePoint().isEmpty());
        }
    }

    // ---- 学习建议 ----

    @Nested
    @DisplayName("getStudentReport() - 学习建议")
    class StudySuggestionTests {

        @Test
        @DisplayName("及格率低于60%时应建议加强基础知识")
        void shouldSuggestBasicStudyWhenPassRateLow() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());

            ExamResult er1 = buildExamResult(1L, 50, LocalDateTime.of(2025, 1, 10, 10, 0));
            when(examResultMapper.selectList(any())).thenReturn(List.of(er1));
            when(examMapper.selectById(1L)).thenReturn(buildExam(1L, "考试1", 100));

            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            assertTrue(report.studySuggestions().contains("建议加强基础知识学习"));
        }

        @Test
        @DisplayName("有薄弱知识点时应建议重点复习")
        void shouldSuggestReviewWeakPoints() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());
            when(examResultMapper.selectList(any())).thenReturn(List.of());
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of());

            // 创建一个掌握率<40%的知识点
            Question q1 = buildQuestion(1L, QuestionType.PROGRAMMING, Difficulty.MEDIUM, "数据结构");
            when(questionMapper.selectList(any())).thenReturn(List.of(q1));

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            boolean hasWeakSuggestion = report.studySuggestions().stream()
                    .anyMatch(s -> s.contains("建议重点复习") && s.contains("数据结构"));
            assertTrue(hasWeakSuggestion);
        }

        @Test
        @DisplayName("学习状态良好时应给出积极建议")
        void shouldGivePositiveSuggestionWhenDoingWell() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(buildUser());

            // 高分考试
            ExamResult er1 = buildExamResult(1L, 90, LocalDateTime.of(2025, 1, 10, 10, 0));
            when(examResultMapper.selectList(any())).thenReturn(List.of(er1));
            when(examMapper.selectById(1L)).thenReturn(buildExam(1L, "考试1", 100));

            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(true))).thenReturn(List.of());
            when(wrongQuestionService.getWrongQuestions(eq(USER_ID), eq(false))).thenReturn(List.of());
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of());

            // 高正确率
            PracticeSubmission ps1 = buildSubmission("AC", 100);
            when(practiceSubmissionMapper.selectList(any())).thenReturn(List.of(ps1));

            // 高掌握率知识点
            Question q1 = buildQuestion(1L, QuestionType.PROGRAMMING, Difficulty.MEDIUM, "算法");
            PracticeCompletion pc1 = buildCompletion(1L);
            when(practiceCompletionMapper.selectList(any())).thenReturn(List.of(pc1));
            when(questionMapper.selectList(any())).thenReturn(List.of(q1));

            StudentReportResponse report = studentAnalyticsService.getStudentReport(USER_ID);

            assertTrue(report.studySuggestions().contains("学习状态良好，继续保持！"));
        }
    }
}
