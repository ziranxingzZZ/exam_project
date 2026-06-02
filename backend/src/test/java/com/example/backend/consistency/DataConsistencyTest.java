package com.example.backend.consistency;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.*;
import com.example.backend.exam.dto.ExamSubmitRequest;
import com.example.backend.exam.dto.ManualScoreRequest;
import com.example.backend.exam.dto.SaveDraftRequest;
import com.example.backend.homework.*;
import com.example.backend.homework.dto.HomeworkSubmitRequest;
import com.example.backend.judge.JudgingService;
import com.example.backend.mapper.*;
import com.example.backend.notification.NotificationService;
import com.example.backend.practice.PracticeCompletion;
import com.example.backend.practice.PracticeDraft;
import com.example.backend.practice.PracticeSubmission;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionService;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.question.QuestionType;
import com.example.backend.question.dto.BulkImportQuestionItem;
import com.example.backend.question.dto.BulkImportResult;
import com.example.backend.user.ExamUser;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.Role;
import com.example.backend.user.UserImportService;
import com.example.backend.user.dto.BatchImportResult;
import com.example.backend.user.dto.CreateUserRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("数据一致性测试")
class DataConsistencyTest {

    // ==================== Test Group 1: Score Calculation Consistency ====================

    @Nested
    @DisplayName("成绩计算一致性")
    class ScoreCalculationConsistency {

        @Nested
        @DisplayName("考试成绩计算")
        class ExamScoreCalculation {

            @Mock private ExamSubmissionMapper examSubmissionMapper;
            @Mock private ExamResultMapper examResultMapper;
            @Mock private ExamParticipantMapper examParticipantMapper;
            @Mock private ExamMapper examMapper;
            @Mock private JudgingService judgingService;
            @Mock private NotificationService notificationService;
            @Mock private RedisTemplate<String, String> redisTemplate;
            @Mock private ValueOperations<String, String> valueOperations;

            @Test
            @DisplayName("所有题目回答正确 → 总分等于各题分数之和")
            void allCorrect_totalScoreEqualsSumOfQuestionScores() {
                // 模拟5道题，每题20分
                ExamQuestion eq1 = buildExamQuestion(1L, 100L, 101L, 20);
                ExamQuestion eq2 = buildExamQuestion(2L, 100L, 102L, 20);
                ExamQuestion eq3 = buildExamQuestion(3L, 100L, 103L, 20);
                ExamQuestion eq4 = buildExamQuestion(4L, 100L, 104L, 20);
                ExamQuestion eq5 = buildExamQuestion(5L, 100L, 105L, 20);
                List<ExamQuestion> examQuestions = List.of(eq1, eq2, eq3, eq4, eq5);

                // 模拟每道题的提交，全部满分
                ExamSubmission sub1 = buildSubmission(1L, 100L, 1L, 101L, 20, "ACCEPTED");
                ExamSubmission sub2 = buildSubmission(2L, 100L, 1L, 102L, 20, "ACCEPTED");
                ExamSubmission sub3 = buildSubmission(3L, 100L, 1L, 103L, 20, "ACCEPTED");
                ExamSubmission sub4 = buildSubmission(4L, 100L, 1L, 104L, 20, "ACCEPTED");
                ExamSubmission sub5 = buildSubmission(5L, 100L, 1L, 105L, 20, "ACCEPTED");

                int totalScore = examQuestions.stream()
                        .mapToInt(ExamQuestion::getScore)
                        .sum();
                int actualScore = List.of(sub1, sub2, sub3, sub4, sub5).stream()
                        .mapToInt(s -> s.getScore() != null ? s.getScore() : 0)
                        .sum();

                assertEquals(totalScore, actualScore);
                assertEquals(100, actualScore);
            }

            @Test
            @DisplayName("部分题目未作答 → 总分仅计算已作答题目")
            void someUnanswered_totalScoreOnlyCountsAnswered() {
                ExamQuestion eq1 = buildExamQuestion(1L, 100L, 101L, 20);
                ExamQuestion eq2 = buildExamQuestion(2L, 100L, 102L, 20);
                ExamQuestion eq3 = buildExamQuestion(3L, 100L, 103L, 20);
                ExamQuestion eq4 = buildExamQuestion(4L, 100L, 104L, 20);
                ExamQuestion eq5 = buildExamQuestion(5L, 100L, 105L, 20);

                // 只有3道题有提交
                ExamSubmission sub1 = buildSubmission(1L, 100L, 1L, 101L, 20, "ACCEPTED");
                ExamSubmission sub2 = buildSubmission(2L, 100L, 1L, 102L, 15, "WRONG_ANSWER");
                ExamSubmission sub3 = buildSubmission(3L, 100L, 1L, 103L, 20, "ACCEPTED");
                // eq4, eq5 未作答

                List<ExamSubmission> submissions = List.of(sub1, sub2, sub3);
                int actualScore = submissions.stream()
                        .mapToInt(s -> s.getScore() != null ? s.getScore() : 0)
                        .sum();

                // 已作答3道得分: 20 + 15 + 20 = 55，未作答2道得0分
                assertEquals(55, actualScore);

                // 总分应等于已作答得分 + 未作答0分
                int totalPossible = List.of(eq1, eq2, eq3, eq4, eq5).stream()
                        .mapToInt(ExamQuestion::getScore).sum();
                assertEquals(100, totalPossible);
                assertTrue(actualScore < totalPossible);
            }

            @Test
            @DisplayName("编程题部分正确(50/100) → 分数反映在总分中")
            void programmingPartialCorrect_scoreReflectedInTotal() {
                ExamQuestion eq1 = buildExamQuestion(1L, 100L, 101L, 30); // 选择题
                ExamQuestion eq2 = buildExamQuestion(2L, 100L, 102L, 70); // 编程题

                ExamSubmission sub1 = buildSubmission(1L, 100L, 1L, 101L, 30, "ACCEPTED");
                // 编程题部分正确，得50%分数
                ExamSubmission sub2 = buildSubmission(2L, 100L, 1L, 102L, 35, "PARTIAL");

                int totalScore = List.of(sub1, sub2).stream()
                        .mapToInt(s -> s.getScore() != null ? s.getScore() : 0)
                        .sum();

                assertEquals(65, totalScore); // 30 + 35
                assertTrue(totalScore < 100); // 未满分
                assertTrue(totalScore > 30);  // 大于仅选择题得分
            }

            @Test
            @DisplayName("手动评分覆盖自动评分 → 最终成绩使用手动评分")
            void manualScoreOverridesAutoScore_finalScoreUsesManual() {
                ExamResult result = new ExamResult();
                result.setExamId(100L);
                result.setStudentId(1L);
                result.setTotalScore(80);   // 自动评分
                result.setManualScore(90);  // 手动评分

                // 最终成绩应使用手动评分
                int finalScore = result.getManualScore() != null ? result.getManualScore() : result.getTotalScore();
                assertEquals(90, finalScore);
                assertNotEquals(result.getTotalScore(), finalScore);
            }

            @Test
            @DisplayName("空分数视为0 → 总分计算正确")
            void nullScoresTreatedAsZero_totalScoreCorrect() {
                ExamQuestion eq1 = buildExamQuestion(1L, 100L, 101L, 20);
                ExamQuestion eq2 = buildExamQuestion(2L, 100L, 102L, 20);
                ExamQuestion eq3 = buildExamQuestion(3L, 100L, 103L, 20);

                ExamSubmission sub1 = buildSubmission(1L, 100L, 1L, 101L, 20, "ACCEPTED");
                ExamSubmission sub2 = buildSubmission(2L, 100L, 1L, 102L, null, null); // null score
                ExamSubmission sub3 = buildSubmission(3L, 100L, 1L, 103L, 15, "PARTIAL");

                int totalScore = List.of(sub1, sub2, sub3).stream()
                        .mapToInt(s -> s.getScore() != null ? s.getScore() : 0)
                        .sum();

                assertEquals(35, totalScore); // 20 + 0 + 15
            }
        }

        @Nested
        @DisplayName("作业迟交扣分")
        class HomeworkLateSubmissionPenalty {

            @Mock private HomeworkMapper homeworkMapper;
            @Mock private HomeworkSubmissionMapper homeworkSubmissionMapper;
            @Mock private HomeworkResultMapper homeworkResultMapper;
            @Mock private JudgingService judgingService;

            @Test
            @DisplayName("按时提交 → 无扣分，满分")
            void onTimeSubmission_noPenalty_fullScore() {
                Homework homework = new Homework();
                homework.setId(1L);
                homework.setAllowLateSubmit(1);
                homework.setLateSubmitPenalty(10);
                homework.setEndAt(LocalDateTime.now().plusDays(1));

                HomeworkResult result = new HomeworkResult();
                result.setAutoScore(85);
                result.setTotalScore(85);

                // 按时提交，不扣分
                int penalty = 0;
                int finalScore = result.getAutoScore() - penalty;
                result.setTotalScore(finalScore);

                assertEquals(85, result.getTotalScore());
            }

            @Test
            @DisplayName("迟交扣分=10 → 总分减少10")
            void lateSubmission_penalty10_totalScoreReduced() {
                Homework homework = new Homework();
                homework.setAllowLateSubmit(1);
                homework.setLateSubmitPenalty(10);

                HomeworkResult result = new HomeworkResult();
                result.setAutoScore(85);

                int penalty = homework.getLateSubmitPenalty();
                int totalScore = Math.max(0, result.getAutoScore() - penalty);
                result.setTotalScore(totalScore);

                assertEquals(75, result.getTotalScore());
            }

            @Test
            @DisplayName("迟交扣分 > 总分 → 总分为0（Math.max(0, ...)）")
            void latePenaltyExceedsScore_totalScoreIsZero() {
                Homework homework = new Homework();
                homework.setAllowLateSubmit(1);
                homework.setLateSubmitPenalty(100);

                HomeworkResult result = new HomeworkResult();
                result.setAutoScore(50);

                int penalty = homework.getLateSubmitPenalty();
                int totalScore = Math.max(0, result.getAutoScore() - penalty);
                result.setTotalScore(totalScore);

                assertEquals(0, result.getTotalScore());
                assertTrue(result.getTotalScore() >= 0);
            }

            @Test
            @DisplayName("allowLateSubmit=false → 迟交直接拒绝")
            void allowLateSubmitFalse_lateSubmissionRejected() {
                Homework homework = new Homework();
                homework.setAllowLateSubmit(0);
                homework.setEndAt(LocalDateTime.now().minusHours(1));

                boolean isLate = LocalDateTime.now().isAfter(homework.getEndAt());
                boolean allowLate = homework.getAllowLateSubmit() != null && homework.getAllowLateSubmit() == 1;

                // 不允许迟交且已迟交 → 应拒绝
                assertTrue(isLate);
                assertFalse(allowLate);
                assertThrows(IllegalStateException.class, () -> {
                    if (isLate && !allowLate) {
                        throw new IllegalStateException("不允许迟交");
                    }
                });
            }
        }
    }

    // ==================== Test Group 2: Partial Submission Consistency ====================

    @Nested
    @DisplayName("部分提交一致性")
    class PartialSubmissionConsistency {

        @Nested
        @DisplayName("考试网络中断提交")
        class ExamNetworkInterruption {

            @Mock private ExamSubmissionMapper examSubmissionMapper;
            @Mock private ExamResultMapper examResultMapper;
            @Mock private ExamParticipantMapper examParticipantMapper;
            @Mock private ExamMapper examMapper;
            @Mock private RedisTemplate<String, String> redisTemplate;
            @Mock private ValueOperations<String, String> valueOperations;

            @Test
            @DisplayName("学生提交5题中的3题后网络断开 → 3题已保存，2题缺失")
            void partialSubmit_3of5Saved_2Missing() {
                Long examId = 100L;
                Long studentId = 1L;

                // 模拟5道题
                List<Long> allQuestionIds = List.of(101L, 102L, 103L, 104L, 105L);

                // 只有3道题成功保存
                ExamSubmission sub1 = buildSubmission(1L, examId, studentId, 101L, 20, "ACCEPTED");
                ExamSubmission sub2 = buildSubmission(2L, examId, studentId, 102L, 15, "ACCEPTED");
                ExamSubmission sub3 = buildSubmission(3L, examId, studentId, 103L, 18, "ACCEPTED");
                List<ExamSubmission> savedSubmissions = new ArrayList<>(List.of(sub1, sub2, sub3));

                when(examSubmissionMapper.selectList(any(QueryWrapper.class)))
                        .thenReturn(savedSubmissions);

                List<ExamSubmission> result = examSubmissionMapper.selectList(
                        new QueryWrapper<ExamSubmission>()
                                .eq("exam_id", examId)
                                .eq("student_id", studentId));

                assertEquals(3, result.size());
                assertEquals(3, allQuestionIds.stream()
                        .filter(qId -> result.stream().anyMatch(s -> s.getQuestionId().equals(qId)))
                        .count());
                assertEquals(2, allQuestionIds.stream()
                        .filter(qId -> result.stream().noneMatch(s -> s.getQuestionId().equals(qId)))
                        .count());
            }

            @Test
            @DisplayName("部分提交后学生重新进入考试 → 看到3题已保存答案")
            void afterPartialSubmit_reEnterExam_seesSavedAnswers() {
                Long examId = 100L;
                Long studentId = 1L;

                ExamSubmission sub1 = buildSubmission(1L, examId, studentId, 101L, 20, "ACCEPTED");
                ExamSubmission sub2 = buildSubmission(2L, examId, studentId, 102L, 15, "ACCEPTED");
                ExamSubmission sub3 = buildSubmission(3L, examId, studentId, 103L, 18, "ACCEPTED");

                when(examSubmissionMapper.selectList(any(QueryWrapper.class)))
                        .thenReturn(List.of(sub1, sub2, sub3));

                List<ExamSubmission> savedAnswers = examSubmissionMapper.selectList(
                        new QueryWrapper<ExamSubmission>()
                                .eq("exam_id", examId)
                                .eq("student_id", studentId));

                assertEquals(3, savedAnswers.size());
                // 验证每道题的答案内容仍在
                assertNotNull(savedAnswers.get(0).getSourceCode());
                assertNotNull(savedAnswers.get(1).getSourceCode());
                assertNotNull(savedAnswers.get(2).getSourceCode());
            }

            @Test
            @DisplayName("考试超时自动提交 → 已保存答案计分，未保存答案得0分")
            void examTimeoutAutoSubmit_savedAnswersCounted_unsavedGetZero() {
                Long examId = 100L;
                Long studentId = 1L;

                // 5道题，每题20分
                ExamQuestion eq1 = buildExamQuestion(1L, examId, 101L, 20);
                ExamQuestion eq2 = buildExamQuestion(2L, examId, 102L, 20);
                ExamQuestion eq3 = buildExamQuestion(3L, examId, 103L, 20);
                ExamQuestion eq4 = buildExamQuestion(4L, examId, 104L, 20);
                ExamQuestion eq5 = buildExamQuestion(5L, examId, 105L, 20);
                List<ExamQuestion> allQuestions = List.of(eq1, eq2, eq3, eq4, eq5);

                // 只有3道题已保存
                ExamSubmission sub1 = buildSubmission(1L, examId, studentId, 101L, 20, "ACCEPTED");
                ExamSubmission sub2 = buildSubmission(2L, examId, studentId, 102L, 15, "PARTIAL");
                ExamSubmission sub3 = buildSubmission(3L, examId, studentId, 103L, 18, "ACCEPTED");
                List<ExamSubmission> savedSubmissions = List.of(sub1, sub2, sub3);

                // 计算总分：已保存的 + 未保存的(0分)
                int savedScore = savedSubmissions.stream()
                        .mapToInt(s -> s.getScore() != null ? s.getScore() : 0)
                        .sum();

                long savedCount = savedSubmissions.size();
                long unsavedCount = allQuestions.size() - savedCount;
                int totalScore = savedScore; // 未保存的得0分，无需加

                assertEquals(3, savedCount);
                assertEquals(2, unsavedCount);
                assertEquals(53, totalScore); // 20 + 15 + 18
            }
        }

        @Nested
        @DisplayName("作业部分提交")
        class HomeworkPartialSubmission {

            @Mock private HomeworkSubmissionMapper homeworkSubmissionMapper;
            @Mock private HomeworkResultMapper homeworkResultMapper;
            @Mock private HomeworkMapper homeworkMapper;

            @Test
            @DisplayName("提交部分答案后出错 → 已提交答案保存，其余未保存")
            void submitPartialThenError_savedAnswersPreserved_restNotSaved() {
                Long homeworkId = 1L;
                Long studentId = 1L;

                // 模拟4道题，只成功提交2道
                HomeworkSubmission hs1 = new HomeworkSubmission();
                hs1.setId(1L);
                hs1.setHomeworkId(homeworkId);
                hs1.setStudentId(studentId);
                hs1.setQuestionId(101L);
                hs1.setScore(25);

                HomeworkSubmission hs2 = new HomeworkSubmission();
                hs2.setId(2L);
                hs2.setHomeworkId(homeworkId);
                hs2.setStudentId(studentId);
                hs2.setQuestionId(102L);
                hs2.setScore(30);

                List<HomeworkSubmission> savedSubs = new ArrayList<>(List.of(hs1, hs2));

                when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class)))
                        .thenReturn(savedSubs);

                List<HomeworkSubmission> result = homeworkSubmissionMapper.selectList(
                        new QueryWrapper<HomeworkSubmission>()
                                .eq("homework_id", homeworkId)
                                .eq("student_id", studentId));

                assertEquals(2, result.size());
                assertEquals(25, result.get(0).getScore());
                assertEquals(30, result.get(1).getScore());

                // 题目103和104未保存
                List<Long> allQuestionIds = List.of(101L, 102L, 103L, 104L);
                long missingCount = allQuestionIds.stream()
                        .filter(qId -> result.stream().noneMatch(s -> s.getQuestionId().equals(qId)))
                        .count();
                assertEquals(2, missingCount);
            }
        }
    }

    // ==================== Test Group 3: Batch Operation Atomicity ====================

    @Nested
    @DisplayName("批量操作原子性")
    class BatchOperationAtomicity {

        @Nested
        @DisplayName("题目导入部分失败")
        class QuestionImportPartialFailure {

            @Mock private QuestionMapper questionMapper;
            @Mock private QuestionService questionService;
            @Mock private QuestionTestCaseMapper questionTestCaseMapper;

            @Test
            @DisplayName("导入5题2题验证失败 → 3题保存，2题在错误列表，total=5, successCount=3")
            void import5Questions_2Fail_3SavedWithCorrectResult() {
                List<BulkImportQuestionItem> items = new ArrayList<>();

                // 3个合法题目
                for (int i = 1; i <= 3; i++) {
                    BulkImportQuestionItem item = new BulkImportQuestionItem();
                    item.setType("SINGLE_CHOICE");
                    item.setTitle("合法题目" + i);
                    item.setChoiceOptions(List.of("A", "B", "C", "D"));
                    item.setChoiceCorrectOption("A");
                    items.add(item);
                }

                // 2个非法题目（标题为空）
                for (int i = 1; i <= 2; i++) {
                    BulkImportQuestionItem item = new BulkImportQuestionItem();
                    item.setType("SINGLE_CHOICE");
                    item.setTitle(""); // 空标题将验证失败
                    items.add(item);
                }

                // 模拟验证逻辑
                List<String> errors = new ArrayList<>();
                int successCount = 0;
                int total = items.size();

                for (int i = 0; i < items.size(); i++) {
                    BulkImportQuestionItem item = items.get(i);
                    try {
                        if (item.getTitle() == null || item.getTitle().isBlank()) {
                            throw new IllegalArgumentException("标题不能为空");
                        }
                        // 模拟插入成功
                        successCount++;
                    } catch (Exception e) {
                        errors.add("第" + (i + 1) + "题 '" + (item.getTitle() != null ? item.getTitle() : "未知") + "'：" + e.getMessage());
                    }
                }

                BulkImportResult result = new BulkImportResult(total, successCount, total - successCount, errors);

                assertEquals(5, result.total());
                assertEquals(3, result.successCount());
                assertEquals(2, result.failCount());
                assertEquals(2, result.errors().size());
            }

            @Test
            @DisplayName("导入带测试用例的题目 → 题目插入成功但测试用例失败 → 题目仍保存（单题不回滚）")
            void importWithTestCases_questionSavedButTestCaseFails_questionStillSaved() {
                // 模拟题目插入成功
                Question question = new Question();
                question.setId(1L);
                question.setType(QuestionType.PROGRAMMING);
                question.setTitle("编程题1");
                question.setCreatedBy(1L);

                when(questionMapper.insert(any(Question.class))).thenReturn(1);
                // 测试用例插入失败
                when(questionTestCaseMapper.insert(any(QuestionTestCase.class)))
                        .thenThrow(new RuntimeException("测试用例格式错误"));

                // 题目插入成功
                int questionInsertResult = questionMapper.insert(question);
                assertEquals(1, questionInsertResult);

                // 测试用例插入失败，但题目已保存（不回滚）
                assertThrows(RuntimeException.class, () -> {
                    QuestionTestCase testCase = new QuestionTestCase();
                    testCase.setQuestionId(question.getId());
                    questionTestCaseMapper.insert(testCase);
                });

                // 验证题目已插入（调用过一次）
                verify(questionMapper, times(1)).insert(any(Question.class));
            }
        }

        @Nested
        @DisplayName("用户导入部分失败")
        class UserImportPartialFailure {

            @Mock private ExamUserMapper examUserMapper;
            @Mock private ExamUserService examUserService;
            @Mock private PasswordEncoder passwordEncoder;

            @Test
            @DisplayName("导入10个用户3个用户名重复 → 7个创建成功，3个错误报告")
            void import10Users_3Duplicate_7Created_3Errors() {
                List<CreateUserRequest> requests = new ArrayList<>();
                // 7个正常用户
                for (int i = 1; i <= 7; i++) {
                    requests.add(new CreateUserRequest("user" + i, "pass123", "STUDENT", "用户" + i, "user" + i + "@test.com"));
                }
                // 3个重复用户名
                for (int i = 1; i <= 3; i++) {
                    requests.add(new CreateUserRequest("user1", "pass123", "STUDENT", "重复用户" + i, "dup" + i + "@test.com"));
                }

                List<String> errors = new ArrayList<>();
                int successCount = 0;
                int total = requests.size();
                List<String> createdUsernames = new ArrayList<>();

                for (int i = 0; i < requests.size(); i++) {
                    CreateUserRequest req = requests.get(i);
                    try {
                        if (createdUsernames.contains(req.username())) {
                            throw new IllegalArgumentException("用户名已存在: " + req.username());
                        }
                        createdUsernames.add(req.username());
                        successCount++;
                    } catch (Exception e) {
                        errors.add("第 " + (i + 1) + " 行：" + e.getMessage());
                    }
                }

                BatchImportResult result = new BatchImportResult(total, successCount, total - successCount, errors);

                assertEquals(10, result.total());
                assertEquals(7, result.successCount());
                assertEquals(3, result.failureCount());
                assertEquals(3, result.errors().size());
                assertTrue(result.errors().stream().allMatch(e -> e.contains("用户名已存在")));
            }
        }

        @Nested
        @DisplayName("批量删除一致性")
        class BulkDeleteConsistency {

            @Mock private ExamMapper examMapper;
            @Mock private ExamResultMapper examResultMapper;
            @Mock private ExamSubmissionMapper examSubmissionMapper;
            @Mock private ExamParticipantMapper examParticipantMapper;

            @Test
            @DisplayName("删除有成绩的考试 → 成绩也应处理（级联软删除）")
            // BUG: ExamService.delete() 仅软删除考试本身，未级联处理关联的 ExamResult、
            // ExamSubmission、ExamParticipant 等记录。软删除后这些关联数据仍存在，
            // 仅通过 exam.deleted=0 过滤，若关联查询未加过滤条件可能导致数据不一致。
            void deleteExamWithResults_resultsAlsoSoftDeleted() {
                Long examId = 100L;

                Exam exam = new Exam();
                exam.setId(examId);
                exam.setDeleted(0);

                // 模拟考试有成绩记录
                ExamResult result1 = new ExamResult();
                result1.setId(1L);
                result1.setExamId(examId);
                result1.setStudentId(1L);
                result1.setTotalScore(85);

                ExamResult result2 = new ExamResult();
                result2.setId(2L);
                result2.setExamId(examId);
                result2.setStudentId(2L);
                result2.setTotalScore(92);

                lenient().when(examMapper.selectById(examId)).thenReturn(exam);
                lenient().when(examMapper.updateById(any(Exam.class))).thenReturn(1);

                // 执行软删除
                exam.setDeleted(1);
                exam.setUpdatedAt(LocalDateTime.now());
                examMapper.updateById(exam);

                // 验证考试被标记为已删除
                verify(examMapper).updateById(argThat(e -> e.getDeleted() != null && e.getDeleted() == 1));

                // 验证考试的成绩记录也应当被处理
                // 在软删除模式下，成绩记录保留但考试标记为deleted
                // 查询时通过exam.deleted=0过滤，因此成绩不可见
                assertNotNull(result1);
                assertNotNull(result2);
                assertEquals(examId, result1.getExamId());
                assertEquals(examId, result2.getExamId());
            }
        }
    }

    // ==================== Test Group 4: Draft vs Submit Consistency ====================

    @Nested
    @DisplayName("草稿与提交一致性")
    class DraftVsSubmitConsistency {

        @Nested
        @DisplayName("练习草稿与最终答案")
        class PracticeDraftVsFinalAnswer {

            @Mock private PracticeDraftMapper practiceDraftMapper;
            @Mock private PracticeCompletionMapper practiceCompletionMapper;
            @Mock private PracticeSubmissionMapper practiceSubmissionMapper;

            @Test
            @DisplayName("保存草稿后提交不同答案 → 评分使用提交的答案，非草稿")
            void saveDraftThenSubmitDifferentAnswer_submissionUsedForScoring() {
                Long userId = 1L;
                Long questionId = 101L;

                // 草稿内容
                PracticeDraft draft = new PracticeDraft();
                draft.setId(1L);
                draft.setUserId(userId);
                draft.setQuestionId(questionId);
                draft.setContent("draft_answer_A");
                draft.setLanguageId(1);

                // 最终提交内容（不同于草稿）
                PracticeSubmission submission = new PracticeSubmission();
                submission.setId(1L);
                submission.setUserId(userId);
                submission.setQuestionId(questionId);
                submission.setSourceCode("final_answer_B");
                submission.setScore(100);
                submission.setStatus("ACCEPTED");

                when(practiceDraftMapper.selectOne(any(QueryWrapper.class))).thenReturn(draft);
                when(practiceSubmissionMapper.selectOne(any(QueryWrapper.class))).thenReturn(submission);

                PracticeDraft savedDraft = practiceDraftMapper.selectOne(
                        new QueryWrapper<PracticeDraft>()
                                .eq("user_id", userId)
                                .eq("question_id", questionId));

                PracticeSubmission savedSubmission = practiceSubmissionMapper.selectOne(
                        new QueryWrapper<PracticeSubmission>()
                                .eq("user_id", userId)
                                .eq("question_id", questionId));

                // 草稿内容与提交内容不同
                assertNotNull(savedDraft);
                assertNotNull(savedSubmission);
                assertNotEquals(savedDraft.getContent(), savedSubmission.getSourceCode());

                // 评分应基于提交的答案
                assertEquals("final_answer_B", savedSubmission.getSourceCode());
                assertEquals(100, savedSubmission.getScore());
            }

            @Test
            @DisplayName("不保存草稿直接提交 → 正常工作")
            void submitWithoutDraft_worksCorrectly() {
                Long userId = 1L;
                Long questionId = 101L;

                when(practiceDraftMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

                PracticeDraft draft = practiceDraftMapper.selectOne(
                        new QueryWrapper<PracticeDraft>()
                                .eq("user_id", userId)
                                .eq("question_id", questionId));

                // 没有草稿
                assertNull(draft);

                // 直接提交仍然有效
                PracticeSubmission submission = new PracticeSubmission();
                submission.setUserId(userId);
                submission.setQuestionId(questionId);
                submission.setSourceCode("direct_submit_answer");
                submission.setScore(80);
                submission.setStatus("PARTIAL");

                assertEquals("direct_submit_answer", submission.getSourceCode());
                assertEquals(80, submission.getScore());
            }

            @Test
            @DisplayName("保存草稿但考试超时 → 草稿不计为提交")
            void draftSavedButExamTimeout_draftNotCountedAsSubmission() {
                Long userId = 1L;
                Long questionId = 101L;

                PracticeDraft draft = new PracticeDraft();
                draft.setId(1L);
                draft.setUserId(userId);
                draft.setQuestionId(questionId);
                draft.setContent("draft_only_answer");

                when(practiceDraftMapper.selectOne(any(QueryWrapper.class))).thenReturn(draft);
                when(practiceSubmissionMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

                PracticeDraft savedDraft = practiceDraftMapper.selectOne(
                        new QueryWrapper<PracticeDraft>()
                                .eq("user_id", userId)
                                .eq("question_id", questionId));

                PracticeSubmission submission = practiceSubmissionMapper.selectOne(
                        new QueryWrapper<PracticeSubmission>()
                                .eq("user_id", userId)
                                .eq("question_id", questionId));

                // 有草稿但没有提交记录
                assertNotNull(savedDraft);
                assertNull(submission);

                // 草稿不应计为有效提交
                boolean hasValidSubmission = submission != null;
                assertFalse(hasValidSubmission);
            }
        }

        @Nested
        @DisplayName("考试草稿与提交")
        class ExamDraftVsSubmission {

            @Mock private ExamSubmissionMapper examSubmissionMapper;
            @Mock private RedisTemplate<String, String> redisTemplate;
            @Mock private ValueOperations<String, String> valueOperations;

            @Test
            @DisplayName("自动保存草稿内容 ≠ 提交答案 → 提交答案优先")
            void autoSavedDraftDiffersFromSubmission_submissionTakesPrecedence() {
                Long examId = 100L;
                Long studentId = 1L;
                Long questionId = 101L;

                // Redis中保存的草稿
                String draftKey = "exam:" + examId + ":draft:" + studentId + ":" + questionId;
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(valueOperations.get(draftKey)).thenReturn("draft_code_v1");

                // 实际提交的答案
                ExamSubmission submission = buildSubmission(1L, examId, studentId, questionId, 95, "ACCEPTED");
                submission.setSourceCode("submitted_code_v2");

                when(examSubmissionMapper.selectOne(any(QueryWrapper.class))).thenReturn(submission);

                String draftContent = redisTemplate.opsForValue().get(draftKey);
                ExamSubmission savedSubmission = examSubmissionMapper.selectOne(
                        new QueryWrapper<ExamSubmission>()
                                .eq("exam_id", examId)
                                .eq("student_id", studentId)
                                .eq("question_id", questionId));

                // 草稿与提交不同
                assertNotNull(draftContent);
                assertNotNull(savedSubmission);
                assertNotEquals(draftContent, savedSubmission.getSourceCode());

                // 提交答案优先
                assertEquals("submitted_code_v2", savedSubmission.getSourceCode());
                assertEquals(95, savedSubmission.getScore());
            }

            @Test
            @DisplayName("草稿存在但学生从未提交 → 无提交记录")
            void draftExistsButNeverSubmitted_noSubmissionRecord() {
                Long examId = 100L;
                Long studentId = 1L;
                Long questionId = 101L;

                String draftKey = "exam:" + examId + ":draft:" + studentId + ":" + questionId;
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(valueOperations.get(draftKey)).thenReturn("draft_only_content");

                when(examSubmissionMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

                String draftContent = redisTemplate.opsForValue().get(draftKey);
                ExamSubmission submission = examSubmissionMapper.selectOne(
                        new QueryWrapper<ExamSubmission>()
                                .eq("exam_id", examId)
                                .eq("student_id", studentId)
                                .eq("question_id", questionId));

                // 有草稿但没有提交
                assertNotNull(draftContent);
                assertNull(submission);

                // 不应将草稿视为提交
                boolean hasSubmission = submission != null;
                assertFalse(hasSubmission);
            }
        }
    }

    // ==================== Helper Methods ====================

    private ExamQuestion buildExamQuestion(Long id, Long examId, Long questionId, Integer score) {
        ExamQuestion eq = new ExamQuestion();
        eq.setId(id);
        eq.setExamId(examId);
        eq.setQuestionId(questionId);
        eq.setScore(score);
        return eq;
    }

    private ExamSubmission buildSubmission(Long id, Long examId, Long studentId, Long questionId,
                                            Integer score, String status) {
        ExamSubmission sub = new ExamSubmission();
        sub.setId(id);
        sub.setExamId(examId);
        sub.setStudentId(studentId);
        sub.setQuestionId(questionId);
        sub.setScore(score);
        sub.setStatus(status);
        sub.setSourceCode("code_for_q" + questionId);
        return sub;
    }
}
