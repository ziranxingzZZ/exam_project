package com.example.backend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.common.PracticeResult;
import com.example.backend.common.Result;
import com.example.backend.judge.JudgingService;
import com.example.backend.mapper.PracticeCompletionMapper;
import com.example.backend.mapper.PracticeSubmissionMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.practice.PracticeCompletion;
import com.example.backend.practice.PracticeDraft;
import com.example.backend.practice.PracticeDraftService;
import com.example.backend.practice.PracticeSubmission;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.QuestionService;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.question.QuestionType;
import com.example.backend.question.Question;
import com.example.backend.question.Difficulty;
import com.example.backend.question.dto.QuestionResponse;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PracticeController 单元测试")
class PracticeControllerTest {

    @Mock private QuestionService questionService;
    @Mock private QuestionMapper questionMapper;
    @Mock private JudgingService judgingService;
    @Mock private ObjectMapper objectMapper;
    @Mock private PracticeSubmissionMapper practiceSubmissionMapper;
    @Mock private PracticeCompletionMapper practiceCompletionMapper;
    @Mock private WrongQuestionService wrongQuestionService;
    @Mock private PracticeDraftService practiceDraftService;

    @InjectMocks
    private PracticeController practiceController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private ExamUserDetails studentUser;
    private ExamUserDetails teacherUser;

    @BeforeEach
    void setUp() {
        securityUtilMock = mockStatic(SecurityUtil.class);
        studentUser = new ExamUserDetails(10L, "student", "hash", Role.STUDENT, 1, null, List.of());
        teacherUser = new ExamUserDetails(20L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
    }

    private Question buildQuestion(Long id, QuestionType type) {
        Question q = new Question();
        q.setId(id);
        q.setType(type);
        q.setTitle("题目" + id);
        q.setDescription("描述" + id);
        q.setDifficulty(Difficulty.EASY);
        q.setTimeLimitMs(1000);
        q.setMemoryLimitMb(128);
        q.setPublished(1);
        q.setDeleted(0);
        q.setCreatedBy(1L);
        q.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0, 0));
        return q;
    }

    private QuestionTestCase buildTestCase(Long questionId, String input, String output, int hidden) {
        QuestionTestCase tc = new QuestionTestCase();
        tc.setQuestionId(questionId);
        tc.setInputData(input);
        tc.setExpectedOutput(output);
        tc.setHidden(hidden);
        return tc;
    }

    private PracticeSubmission buildSubmission(Long id, Long questionId, String status, Integer score) {
        PracticeSubmission s = new PracticeSubmission();
        s.setId(id);
        s.setUserId(10L);
        s.setQuestionId(questionId);
        s.setLanguageId(71);
        s.setSourceCode("print('hello')");
        s.setStatus(status);
        s.setScore(score);
        s.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0, 0));
        return s;
    }

    // ==================== 列出题目 ====================

    @Nested
    @DisplayName("列出练习题目接口")
    class ListQuestions {

        @Test
        @DisplayName("学生获取题目列表 - 成功")
        void listQuestions_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.PROGRAMMING);
            when(questionService.listVisibleQuestionsForStudent(studentUser, null, null, null))
                    .thenReturn(List.of(q));
            when(questionService.listPublicTestCases(1L))
                    .thenReturn(List.of(buildTestCase(1L, "1 2", "3", 0)));

            Result<List<QuestionResponse>> result = practiceController.listQuestions(null, null, null);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(1);
        }

        @Test
        @DisplayName("非学生角色获取题目 - 抛异常")
        void listQuestions_notStudent_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            when(questionService.listVisibleQuestionsForStudent(teacherUser, null, null, null))
                    .thenThrow(new IllegalStateException("仅学生可查看练习题"));

            assertThatThrownBy(() -> practiceController.listQuestions(null, null, null))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("仅学生可查看练习题");
        }
    }

    // ==================== 获取单个题目 ====================

    @Nested
    @DisplayName("获取单个题目接口")
    class GetQuestion {

        @Test
        @DisplayName("学生获取题目详情 - 成功")
        void getQuestion_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.PROGRAMMING);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);
            when(questionService.listPublicTestCases(1L))
                    .thenReturn(List.of(buildTestCase(1L, "1 2", "3", 0)));

            Result<QuestionResponse> result = practiceController.getQuestion(1L);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().id()).isEqualTo(1L);
        }

        @Test
        @DisplayName("获取不存在或未开放的题目 - 抛异常")
        void getQuestion_notFound_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(questionService.getVisibleQuestionForStudent(studentUser, 999L))
                    .thenThrow(new IllegalArgumentException("题目不存在或暂未开放"));

            assertThatThrownBy(() -> practiceController.getQuestion(999L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("题目不存在或暂未开放");
        }
    }

    // ==================== 运行代码 ====================

    @Nested
    @DisplayName("运行代码接口")
    class RunCode {

        @Test
        @DisplayName("运行编程题代码 - 成功")
        void runCode_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.PROGRAMMING);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);
            JudgingService.SingleRunResult runResult = new JudgingService.SingleRunResult(
                    "Accepted", 3, "3", "", "", "100ms", "10MB"
            );
            when(judgingService.runSingle("print(1+2)", "", 71, 1000, 128)).thenReturn(runResult);

            PracticeController.RunCodeRequest request = new PracticeController.RunCodeRequest(1L, "print(1+2)", 71, null);
            Result<PracticeResult> result = practiceController.runCode(request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().getStatus()).isEqualTo("Accepted");
        }

        @Test
        @DisplayName("对非编程题运行代码 - 抛异常")
        void runCode_notProgramming_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.SINGLE_CHOICE);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);

            PracticeController.RunCodeRequest request = new PracticeController.RunCodeRequest(1L, "code", 71, null);
            assertThatThrownBy(() -> practiceController.runCode(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("仅编程题支持运行代码");
        }
    }

    // ==================== 提交代码 ====================

    @Nested
    @DisplayName("提交代码接口")
    class SubmitCode {

        @Test
        @DisplayName("提交编程题代码 - 全部通过")
        void submitCode_allPassed_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.PROGRAMMING);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);

            List<QuestionTestCase> testCases = List.of(
                    buildTestCase(1L, "1 2", "3", 0),
                    buildTestCase(1L, "3 4", "7", 0)
            );
            when(questionService.listAllTestCases(1L)).thenReturn(testCases);

            List<JudgingService.CaseDetail> caseDetails = List.of(
                    new JudgingService.CaseDetail(0, false, 3, "Accepted", true, "1 2", "3", "3", "", "", "100ms", "10MB"),
                    new JudgingService.CaseDetail(1, false, 3, "Accepted", true, "3 4", "7", "7", "", "", "100ms", "10MB")
            );
            JudgingService.JudgeOutcome outcome = new JudgingService.JudgeOutcome("Accepted", 3, 2, 2, 100, caseDetails);
            when(judgingService.judgeForScore(eq(q), eq(testCases), eq("code"), eq(71), eq(100))).thenReturn(outcome);
            when(judgingService.toJson(any())).thenReturn("{}");
            when(practiceSubmissionMapper.insert(any())).thenReturn(1);
            when(practiceCompletionMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            when(practiceCompletionMapper.insert(any())).thenReturn(1);

            PracticeController.SubmitCodeRequest request = new PracticeController.SubmitCodeRequest(1L, "code", 71);
            Result<PracticeResult> result = practiceController.submitCode(request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().getScore()).isEqualTo(100);
            verify(wrongQuestionService, never()).recordWrongAnswer(anyLong(), anyLong());
        }

        @Test
        @DisplayName("提交编程题代码 - 部分通过记录错题")
        void submitCode_partialPass_recordsWrong() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.PROGRAMMING);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);

            List<QuestionTestCase> testCases = List.of(
                    buildTestCase(1L, "1 2", "3", 0),
                    buildTestCase(1L, "3 4", "7", 1)
            );
            when(questionService.listAllTestCases(1L)).thenReturn(testCases);

            List<JudgingService.CaseDetail> caseDetails = List.of(
                    new JudgingService.CaseDetail(0, false, 3, "Accepted", true, "1 2", "3", "3", "", "", "100ms", "10MB"),
                    new JudgingService.CaseDetail(1, true, 4, "Wrong Answer", false, "***", "***", "***", "", "", "100ms", "10MB")
            );
            JudgingService.JudgeOutcome outcome = new JudgingService.JudgeOutcome("Wrong Answer", 4, 1, 2, 50, caseDetails);
            when(judgingService.judgeForScore(eq(q), eq(testCases), eq("code"), eq(71), eq(100))).thenReturn(outcome);
            when(judgingService.toJson(any())).thenReturn("{}");
            when(practiceSubmissionMapper.insert(any())).thenReturn(1);
            doNothing().when(wrongQuestionService).recordWrongAnswer(10L, 1L);

            PracticeController.SubmitCodeRequest request = new PracticeController.SubmitCodeRequest(1L, "code", 71);
            Result<PracticeResult> result = practiceController.submitCode(request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().getScore()).isEqualTo(50);
            verify(wrongQuestionService).recordWrongAnswer(10L, 1L);
        }

        @Test
        @DisplayName("对非编程题提交代码 - 抛异常")
        void submitCode_notProgramming_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.SINGLE_CHOICE);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);

            PracticeController.SubmitCodeRequest request = new PracticeController.SubmitCodeRequest(1L, "code", 71);
            assertThatThrownBy(() -> practiceController.submitCode(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("仅编程题支持代码提交判题");
        }
    }

    // ==================== 提交选择题 ====================

    @Nested
    @DisplayName("提交选择题接口")
    class SubmitChoice {

        @Test
        @DisplayName("提交单选题 - 回答正确")
        void submitChoice_singleCorrect_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.SINGLE_CHOICE);
            q.setChoiceCorrectOption("A");
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);
            when(practiceSubmissionMapper.insert(any())).thenReturn(1);
            when(practiceCompletionMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            when(practiceCompletionMapper.insert(any())).thenReturn(1);

            PracticeController.SubmitChoiceRequest request = new PracticeController.SubmitChoiceRequest(1L, "A");
            Result<PracticeResult> result = practiceController.submitChoice(request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().getCorrect()).isTrue();
            assertThat(result.getData().getScore()).isEqualTo(100);
        }

        @Test
        @DisplayName("提交单选题 - 回答错误记录错题")
        void submitChoice_singleWrong_recordsWrong() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.SINGLE_CHOICE);
            q.setChoiceCorrectOption("A");
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);
            when(practiceSubmissionMapper.insert(any())).thenReturn(1);
            doNothing().when(wrongQuestionService).recordWrongAnswer(10L, 1L);

            PracticeController.SubmitChoiceRequest request = new PracticeController.SubmitChoiceRequest(1L, "B");
            Result<PracticeResult> result = practiceController.submitChoice(request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().getCorrect()).isFalse();
            assertThat(result.getData().getScore()).isEqualTo(0);
            verify(wrongQuestionService).recordWrongAnswer(10L, 1L);
        }

        @Test
        @DisplayName("提交多选题 - 全部选对")
        void submitChoice_multipleCorrect_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.MULTIPLE_CHOICE);
            q.setChoiceCorrectOption("A,B");
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);
            when(practiceSubmissionMapper.insert(any())).thenReturn(1);
            when(practiceCompletionMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            when(practiceCompletionMapper.insert(any())).thenReturn(1);

            PracticeController.SubmitChoiceRequest request = new PracticeController.SubmitChoiceRequest(1L, "B,A");
            Result<PracticeResult> result = practiceController.submitChoice(request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().getCorrect()).isTrue();
        }

        @Test
        @DisplayName("提交填空题 - 回答正确")
        void submitChoice_fillBlankCorrect_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.FILL_BLANK);
            q.setChoiceCorrectOption("hello|world");
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);
            when(practiceSubmissionMapper.insert(any())).thenReturn(1);
            when(practiceCompletionMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            when(practiceCompletionMapper.insert(any())).thenReturn(1);

            PracticeController.SubmitChoiceRequest request = new PracticeController.SubmitChoiceRequest(1L, "world");
            Result<PracticeResult> result = practiceController.submitChoice(request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().getCorrect()).isTrue();
        }

        @Test
        @DisplayName("提交答案为空 - 抛异常")
        void submitChoice_emptyAnswer_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.SINGLE_CHOICE);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);

            PracticeController.SubmitChoiceRequest request = new PracticeController.SubmitChoiceRequest(1L, "");
            assertThatThrownBy(() -> practiceController.submitChoice(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("请选择答案");
        }

        @Test
        @DisplayName("对编程题提交选择答案 - 抛异常")
        void submitChoice_programming_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.PROGRAMMING);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);

            PracticeController.SubmitChoiceRequest request = new PracticeController.SubmitChoiceRequest(1L, "A");
            assertThatThrownBy(() -> practiceController.submitChoice(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("该题目类型不支持选择/填空作答");
        }
    }

    // ==================== 统计 ====================

    @Nested
    @DisplayName("练习统计接口")
    class GetStatistics {

        @Test
        @DisplayName("获取练习统计 - 成功")
        void getStatistics_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(questionService.listVisibleQuestionsForStudent(studentUser, null, null, null))
                    .thenReturn(List.of(buildQuestion(1L, QuestionType.PROGRAMMING), buildQuestion(2L, QuestionType.SINGLE_CHOICE)));
            when(practiceCompletionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            Result<Map<String, Object>> result = practiceController.getStatistics();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("total")).isEqualTo(2);
            assertThat(result.getData().get("solved")).isEqualTo(1);
        }
    }

    // ==================== 标记完成 ====================

    @Nested
    @DisplayName("标记完成接口")
    class MarkCompleted {

        @Test
        @DisplayName("标记题目完成 - 成功")
        void markCompleted_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.PROGRAMMING);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);
            when(practiceCompletionMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            when(practiceCompletionMapper.insert(any())).thenReturn(1);

            Result<Void> result = practiceController.markCompleted(1L);

            assertThat(result.isSuccess()).isTrue();
            verify(practiceCompletionMapper).insert(any(PracticeCompletion.class));
        }

        @Test
        @DisplayName("取消标记完成 - 成功")
        void unmarkCompleted_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(practiceCompletionMapper.delete(any(QueryWrapper.class))).thenReturn(1);

            Result<Void> result = practiceController.unmarkCompleted(1L);

            assertThat(result.isSuccess()).isTrue();
            verify(practiceCompletionMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("获取已完成题目列表 - 成功")
        void getCompletedQuestions_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            PracticeCompletion c1 = new PracticeCompletion();
            c1.setQuestionId(1L);
            PracticeCompletion c2 = new PracticeCompletion();
            c2.setQuestionId(2L);
            when(practiceCompletionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(c1, c2));

            Result<List<Long>> result = practiceController.getCompletedQuestions();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).containsExactly(1L, 2L);
        }
    }

    // ==================== 草稿 ====================

    @Nested
    @DisplayName("草稿接口")
    class Drafts {

        @Test
        @DisplayName("获取草稿列表 - 成功")
        void listDrafts_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(practiceDraftService.listDrafts(10L)).thenReturn(Map.of(1L, "code1", 2L, "code2"));

            Result<Map<Long, String>> result = practiceController.listDrafts();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(2);
        }

        @Test
        @DisplayName("获取单个草稿 - 存在")
        void getDraft_exists() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            PracticeDraft draft = new PracticeDraft();
            draft.setQuestionId(1L);
            draft.setContent("code");
            draft.setLanguageId(71);
            draft.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 12, 0, 0));
            when(practiceDraftService.getDraft(10L, 1L)).thenReturn(draft);

            Result<Map<String, Object>> result = practiceController.getDraft(1L);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isNotNull();
            assertThat(result.getData().get("content")).isEqualTo("code");
        }

        @Test
        @DisplayName("获取单个草稿 - 不存在返回null")
        void getDraft_notExists() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(practiceDraftService.getDraft(10L, 1L)).thenReturn(null);

            Result<Map<String, Object>> result = practiceController.getDraft(1L);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isNull();
        }

        @Test
        @DisplayName("保存草稿 - 成功")
        void saveDraft_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Question q = buildQuestion(1L, QuestionType.PROGRAMMING);
            when(questionService.getVisibleQuestionForStudent(studentUser, 1L)).thenReturn(q);
            doNothing().when(practiceDraftService).saveDraft(10L, 1L, "code", 71);

            PracticeController.SaveDraftRequest request = new PracticeController.SaveDraftRequest("code", 71);
            Result<Void> result = practiceController.saveDraft(1L, request);

            assertThat(result.isSuccess()).isTrue();
            verify(practiceDraftService).saveDraft(10L, 1L, "code", 71);
        }

        @Test
        @DisplayName("删除草稿 - 成功")
        void deleteDraft_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doNothing().when(practiceDraftService).deleteDraft(10L, 1L);

            Result<Void> result = practiceController.deleteDraft(1L);

            assertThat(result.isSuccess()).isTrue();
            verify(practiceDraftService).deleteDraft(10L, 1L);
        }
    }
}
