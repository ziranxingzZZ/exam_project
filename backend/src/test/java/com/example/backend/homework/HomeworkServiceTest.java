package com.example.backend.homework;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.ClassStudent;
import com.example.backend.homework.dto.HomeworkSubmitRequest;
import com.example.backend.homework.dto.ManualGradeRequest;
import com.example.backend.judge.JudgingService;
import com.example.backend.mapper.*;
import com.example.backend.notification.NotificationService;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionService;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.question.QuestionType;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.similarity.CodeSimilarityService;
import com.example.backend.similarity.CodeSimilarityResult;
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
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HomeworkServiceTest {

    @Mock
    private HomeworkMapper homeworkMapper;
    @Mock
    private HomeworkQuestionMapper homeworkQuestionMapper;
    @Mock
    private HomeworkStudentMapper homeworkStudentMapper;
    @Mock
    private HomeworkSubmissionMapper homeworkSubmissionMapper;
    @Mock
    private HomeworkResultMapper homeworkResultMapper;
    @Mock
    private HomeworkClassMapper homeworkClassMapper;
    @Mock
    private ClassStudentMapper classStudentMapper;
    @Mock
    private QuestionMapper questionMapper;
    @Mock
    private QuestionService questionService;
    @Mock
    private JudgingService judgingService;
    @Mock
    private WrongQuestionService wrongQuestionService;
    @Mock
    private NotificationService notificationService;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();
    @Mock
    private ExamUserMapper userMapper;
    @Mock
    private CodeSimilarityService codeSimilarityService;
    @Mock
    private CodeSimilarityResultMapper codeSimilarityResultMapper;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private HomeworkService homeworkService;

    private static final Long TEACHER_ID = 1L;
    private static final Long STUDENT_ID = 10L;
    private static final Long ADMIN_ID = 99L;
    private static final Long HOMEWORK_ID = 100L;
    private static final Long QUESTION_ID = 200L;

    private ExamUserDetails teacherActor;
    private ExamUserDetails studentActor;
    private ExamUserDetails adminActor;

    @BeforeEach
    void setUp() {
        teacherActor = new ExamUserDetails(TEACHER_ID, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        studentActor = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
        adminActor = new ExamUserDetails(ADMIN_ID, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());

        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        lenient().when(redisTemplate.delete(anyString())).thenReturn(true);
        lenient().when(homeworkClassMapper.selectList(any())).thenReturn(List.of());
    }

    // ── Helper methods ──────────────────────────────────────────────────

    private Homework buildPublishedHomework() {
        Homework hw = new Homework();
        hw.setId(HOMEWORK_ID);
        hw.setName("Test Homework");
        hw.setCourseId(1L);
        hw.setStartAt(LocalDateTime.now().minusDays(1));
        hw.setEndAt(LocalDateTime.now().plusDays(7));
        hw.setTotalScore(100);
        hw.setMaxSubmitCount(-1);
        hw.setGradingMode("AUTO");
        hw.setAllowLateSubmit(0);
        hw.setLateSubmitPenalty(0);
        hw.setPublished(1);
        hw.setCreatedBy(TEACHER_ID);
        hw.setDeleted(0);
        return hw;
    }

    private Homework buildUnpublishedHomework() {
        Homework hw = buildPublishedHomework();
        hw.setPublished(0);
        return hw;
    }

    private HomeworkQuestion buildHomeworkQuestion(Long questionId, int score) {
        HomeworkQuestion hq = new HomeworkQuestion();
        hq.setId(1L);
        hq.setHomeworkId(HOMEWORK_ID);
        hq.setQuestionId(questionId);
        hq.setScore(score);
        hq.setOrderIndex(0);
        return hq;
    }

    private Question buildSingleChoiceQuestion(Long id) {
        Question q = new Question();
        q.setId(id);
        q.setType(QuestionType.SINGLE_CHOICE);
        q.setTitle("Single Choice Q");
        q.setChoiceCorrectOption("A");
        q.setDeleted(0);
        return q;
    }

    private Question buildMultipleChoiceQuestion(Long id) {
        Question q = new Question();
        q.setId(id);
        q.setType(QuestionType.MULTIPLE_CHOICE);
        q.setTitle("Multiple Choice Q");
        q.setChoiceCorrectOption("A,B");
        q.setDeleted(0);
        return q;
    }

    private Question buildProgrammingQuestion(Long id) {
        Question q = new Question();
        q.setId(id);
        q.setType(QuestionType.PROGRAMMING);
        q.setTitle("Programming Q");
        q.setDeleted(0);
        return q;
    }

    private Question buildFillBlankQuestion(Long id) {
        Question q = new Question();
        q.setId(id);
        q.setType(QuestionType.FILL_BLANK);
        q.setTitle("Fill Blank Q");
        q.setChoiceCorrectOption("answer1|answer2");
        q.setDeleted(0);
        return q;
    }

    private Question buildTrueFalseQuestion(Long id) {
        Question q = new Question();
        q.setId(id);
        q.setType(QuestionType.TRUE_FALSE);
        q.setTitle("True/False Q");
        q.setChoiceCorrectOption("TRUE");
        q.setDeleted(0);
        return q;
    }

    private void mockStudentAuthorized() {
        when(homeworkStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
    }

    private void mockQuestionInHomework() {
        when(homeworkQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
    }

    // ════════════════════════════════════════════════════════════════════
    //  submitAnswer() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("submitAnswer()")
    class SubmitAnswerTests {

        @Test
        @DisplayName("Should submit single choice answer successfully with correct answer")
        void submitAnswer_singleChoiceCorrect_shouldReturnAC() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildSingleChoiceQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act
            HomeworkSubmission result = homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request);

            // Assert
            assertEquals("AC", result.getStatus());
            assertEquals(20, result.getScore());
            assertEquals("A", result.getSelectedOption());
            verify(homeworkSubmissionMapper).insert(any(HomeworkSubmission.class));
        }

        @Test
        @DisplayName("Should submit single choice answer with wrong answer and get WA")
        void submitAnswer_singleChoiceWrong_shouldReturnWA() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildSingleChoiceQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "B");

            // Act
            HomeworkSubmission result = homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request);

            // Assert
            assertEquals("WA", result.getStatus());
            assertEquals(0, result.getScore());
        }

        @Test
        @DisplayName("Should submit multiple choice answer successfully")
        void submitAnswer_multipleChoiceCorrect_shouldReturnAC() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildMultipleChoiceQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 30);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A,B");

            // Act
            HomeworkSubmission result = homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request);

            // Assert
            assertEquals("AC", result.getStatus());
            assertEquals(30, result.getScore());
        }

        @Test
        @DisplayName("Should submit fill blank answer with accepted alternative answer")
        void submitAnswer_fillBlankAcceptedAlternative_shouldReturnAC() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildFillBlankQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 15);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "answer2");

            // Act
            HomeworkSubmission result = homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request);

            // Assert
            assertEquals("AC", result.getStatus());
            assertEquals(15, result.getScore());
        }

        @Test
        @DisplayName("Should submit true/false answer successfully")
        void submitAnswer_trueFalseCorrect_shouldReturnAC() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildTrueFalseQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 10);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "TRUE");

            // Act
            HomeworkSubmission result = homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request);

            // Assert
            assertEquals("AC", result.getStatus());
            assertEquals(10, result.getScore());
        }

        @Test
        @DisplayName("Should trigger plagiarism check for programming questions")
        void submitAnswer_programmingQuestion_shouldTriggerPlagiarismCheck() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildProgrammingQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            List<QuestionTestCase> testCases = List.of();
            when(questionService.listAllTestCases(QUESTION_ID)).thenReturn(testCases);

            JudgingService.JudgeOutcome outcome = new JudgingService.JudgeOutcome(
                    "Accepted", 3, 3, 3, 50, List.of());
            when(judgingService.judgeForScore(eq(question), eq(testCases), eq("print('hello')"), eq(71), eq(50)))
                    .thenReturn(outcome);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, 71, "print('hello')", null);

            // Act
            HomeworkSubmission result = homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request);

            // Assert
            assertEquals("AC", result.getStatus());
            assertEquals(50, result.getScore());
            assertEquals(71, result.getLanguageId());
            assertEquals("print('hello')", result.getSourceCode());
            verify(homeworkSubmissionMapper).insert(any(HomeworkSubmission.class));
        }

        @Test
        @DisplayName("Should reject submission when homework is not published")
        void submitAnswer_unpublishedHomework_shouldThrow() {
            // Arrange
            Homework hw = buildUnpublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request));
            assertEquals("作业未发布", ex.getMessage());
            verify(homeworkSubmissionMapper, never()).insert(any());
        }

        @Test
        @DisplayName("Should reject submission after deadline when late submit not allowed")
        void submitAnswer_afterDeadlineNotAllowed_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setEndAt(LocalDateTime.now().minusDays(1));
            hw.setAllowLateSubmit(0);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request));
            assertEquals("作业已截止，不允许迟交", ex.getMessage());
            verify(homeworkSubmissionMapper, never()).insert(any());
        }

        @Test
        @DisplayName("Should allow submission after deadline when late submit is allowed")
        void submitAnswer_afterDeadlineAllowed_shouldSucceed() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setEndAt(LocalDateTime.now().minusDays(1));
            hw.setAllowLateSubmit(1);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildSingleChoiceQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act
            HomeworkSubmission result = homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request);

            // Assert
            assertEquals("AC", result.getStatus());
            verify(homeworkSubmissionMapper).insert(any(HomeworkSubmission.class));
        }

        @Test
        @DisplayName("Should reject submission when max submit count exceeded")
        void submitAnswer_maxSubmitCountExceeded_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setMaxSubmitCount(3);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(3L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request));
            assertEquals("已达到最大提交次数限制", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject submission by non-student")
        void submitAnswer_teacher_shouldThrow() {
            // Arrange
            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.submitAnswer(teacherActor, HOMEWORK_ID, request));
            assertEquals("仅学生可提交作业", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject submission when student not authorized for homework")
        void submitAnswer_unauthorizedStudent_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            when(homeworkStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request));
            assertEquals("无权访问该作业", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject submission when question not in homework")
        void submitAnswer_questionNotInHomework_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            when(homeworkQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request));
            assertEquals("题目不在作业中", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject single choice submission without selected option")
        void submitAnswer_singleChoiceNoOption_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildSingleChoiceQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, null);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request));
            assertEquals("请选择答案", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject programming submission without source code")
        void submitAnswer_programmingNoCode_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildProgrammingQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, 71, null, null);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request));
            assertEquals("请提交代码", ex.getMessage());
        }

        @Test
        @DisplayName("Should set PENDING status for manual grading mode single choice")
        void submitAnswer_manualGradingSingleChoice_shouldSetPending() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setGradingMode("MANUAL");
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildSingleChoiceQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act
            HomeworkSubmission result = homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request);

            // Assert
            assertEquals("PENDING", result.getStatus());
            assertEquals(0, result.getScore());
        }

        @Test
        @DisplayName("Should reject submission before homework start time")
        void submitAnswer_beforeStartTime_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setStartAt(LocalDateTime.now().plusDays(1));
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request));
            assertEquals("作业未开始", ex.getMessage());
        }

        @Test
        @DisplayName("Should set submit count correctly based on existing submissions")
        void submitAnswer_shouldSetCorrectSubmitCount() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            mockQuestionInHomework();

            Question question = buildSingleChoiceQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(2L);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(QUESTION_ID, null, null, "A");

            // Act
            HomeworkSubmission result = homeworkService.submitAnswer(studentActor, HOMEWORK_ID, request);

            // Assert
            assertEquals(3, result.getSubmitCount());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  manualGrade() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("manualGrade()")
    class ManualGradeTests {

        @Test
        @DisplayName("Should update manual score correctly")
        void manualGrade_shouldUpdateManualScore() {
            // Arrange
            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(HOMEWORK_ID);
            submission.setStudentId(STUDENT_ID);
            submission.setQuestionId(QUESTION_ID);
            submission.setScore(0);
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);

            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);

            // Mock recalculateHomeworkResult dependencies
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(submission));

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(HOMEWORK_ID);
            result.setStudentId(STUDENT_ID);
            result.setTotalScore(0);
            result.setAutoScore(0);
            result.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            ManualGradeRequest request = new ManualGradeRequest(1L, 15, "Good work");

            // Act
            homeworkService.manualGrade(teacherActor, 1L, request);

            // Assert
            assertEquals(15, submission.getManualScore());
            assertEquals("Good work", submission.getComment());
            assertNotNull(submission.getGradedAt());
            assertEquals(TEACHER_ID, submission.getGradedBy());
            verify(homeworkSubmissionMapper).updateById(submission);
        }

        @Test
        @DisplayName("Should recalculate total score after manual grading")
        void manualGrade_shouldRecalculateTotalScore() {
            // Arrange
            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(HOMEWORK_ID);
            submission.setStudentId(STUDENT_ID);
            submission.setQuestionId(QUESTION_ID);
            submission.setScore(10);
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);

            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);

            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(submission));

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(HOMEWORK_ID);
            result.setStudentId(STUDENT_ID);
            result.setTotalScore(10);
            result.setAutoScore(10);
            result.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            ManualGradeRequest request = new ManualGradeRequest(1L, 8, null);

            // Act
            homeworkService.manualGrade(teacherActor, 1L, request);

            // Assert - manualScore=8 > 0, totalScore = min(manualScore, 100) = 8 (manual replaces auto)
            assertEquals(8, result.getTotalScore());
            assertEquals(10, result.getAutoScore());
            assertEquals(8, result.getManualScore());
            verify(homeworkResultMapper).updateById(result);
        }

        @Test
        @DisplayName("Should update detailJson after recalculation")
        void manualGrade_shouldUpdateDetailJson() {
            // Arrange
            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(HOMEWORK_ID);
            submission.setStudentId(STUDENT_ID);
            submission.setQuestionId(QUESTION_ID);
            submission.setScore(10);
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);

            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);

            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(submission));

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(HOMEWORK_ID);
            result.setStudentId(STUDENT_ID);
            result.setTotalScore(10);
            result.setAutoScore(10);
            result.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            ManualGradeRequest request = new ManualGradeRequest(1L, 5, null);

            // Act
            homeworkService.manualGrade(teacherActor, 1L, request);

            // Assert
            assertNotNull(result.getDetailJson());
            verify(homeworkResultMapper).updateById(result);
        }

        @Test
        @DisplayName("Should send notification to student after grading")
        void manualGrade_shouldSendNotification() {
            // Arrange
            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(HOMEWORK_ID);
            submission.setStudentId(STUDENT_ID);
            submission.setQuestionId(QUESTION_ID);
            submission.setScore(10);
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);

            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);

            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(submission));

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(HOMEWORK_ID);
            result.setStudentId(STUDENT_ID);
            result.setTotalScore(15);
            result.setAutoScore(10);
            result.setManualScore(5);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            ManualGradeRequest request = new ManualGradeRequest(1L, 5, "Well done");

            // Act
            homeworkService.manualGrade(teacherActor, 1L, request);

            // Assert
            verify(notificationService).sendToUser(
                    eq(STUDENT_ID),
                    eq("作业批改通知"),
                    contains("Test Homework"),
                    eq("GRADE"),
                    eq("HOMEWORK"),
                    eq(HOMEWORK_ID));
        }

        @Test
        @DisplayName("Should reject manual grade with score exceeding full score")
        void manualGrade_scoreExceedsFullScore_shouldThrow() {
            // Arrange
            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(HOMEWORK_ID);
            submission.setStudentId(STUDENT_ID);
            submission.setQuestionId(QUESTION_ID);
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);

            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);

            ManualGradeRequest request = new ManualGradeRequest(1L, 25, null);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> homeworkService.manualGrade(teacherActor, 1L, request));
            assertTrue(ex.getMessage().contains("分数必须在0到20之间"));
        }

        @Test
        @DisplayName("Should reject manual grade by non-teacher/non-admin")
        void manualGrade_student_shouldThrow() {
            // Arrange
            ManualGradeRequest request = new ManualGradeRequest(1L, 10, null);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.manualGrade(studentActor, 1L, request));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject manual grade by non-creator teacher")
        void manualGrade_nonCreatorTeacher_shouldThrow() {
            // Arrange
            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(HOMEWORK_ID);
            submission.setStudentId(STUDENT_ID);
            submission.setQuestionId(QUESTION_ID);
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);

            Homework hw = buildPublishedHomework();
            hw.setCreatedBy(999L); // different teacher
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            ManualGradeRequest request = new ManualGradeRequest(1L, 10, null);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.manualGrade(teacherActor, 1L, request));
            assertEquals("无权批改", ex.getMessage());
        }

        @Test
        @DisplayName("Should allow admin to grade any homework")
        void manualGrade_admin_shouldSucceed() {
            // Arrange
            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(HOMEWORK_ID);
            submission.setStudentId(STUDENT_ID);
            submission.setQuestionId(QUESTION_ID);
            submission.setScore(0);
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);

            Homework hw = buildPublishedHomework();
            hw.setCreatedBy(999L);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);

            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(submission));

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(HOMEWORK_ID);
            result.setStudentId(STUDENT_ID);
            result.setTotalScore(0);
            result.setAutoScore(0);
            result.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            ManualGradeRequest request = new ManualGradeRequest(1L, 15, null);

            // Act
            homeworkService.manualGrade(adminActor, 1L, request);

            // Assert
            assertEquals(15, submission.getManualScore());
            verify(homeworkSubmissionMapper).updateById(submission);
        }

        @Test
        @DisplayName("Should throw when submission not found")
        void manualGrade_submissionNotFound_shouldThrow() {
            // Arrange
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(null);

            ManualGradeRequest request = new ManualGradeRequest(1L, 10, null);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> homeworkService.manualGrade(teacherActor, 1L, request));
            assertEquals("提交记录不存在", ex.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  recalculateHomeworkResult() tests (tested indirectly via manualGrade)
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("recalculateHomeworkResult()")
    class RecalculateTests {

        @Test
        @DisplayName("Should recalculate scores correctly with auto and manual scores")
        void recalculate_shouldComputeCorrectScores() {
            // Arrange - set up manualGrade which calls recalculate
            HomeworkSubmission sub1 = new HomeworkSubmission();
            sub1.setId(1L);
            sub1.setHomeworkId(HOMEWORK_ID);
            sub1.setStudentId(STUDENT_ID);
            sub1.setQuestionId(200L);
            sub1.setScore(15); // auto score
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(sub1);

            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq1 = buildHomeworkQuestion(200L, 30);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq1);

            // Two questions in homework
            HomeworkQuestion hq2 = buildHomeworkQuestion(201L, 70);
            hq2.setQuestionId(201L);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq1, hq2));

            // Submissions for both questions
            HomeworkSubmission sub2 = new HomeworkSubmission();
            sub2.setHomeworkId(HOMEWORK_ID);
            sub2.setStudentId(STUDENT_ID);
            sub2.setQuestionId(201L);
            sub2.setScore(50);

            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1, sub2));

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(HOMEWORK_ID);
            result.setStudentId(STUDENT_ID);
            result.setTotalScore(0);
            result.setAutoScore(0);
            result.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            ManualGradeRequest request = new ManualGradeRequest(1L, 10, null);

            // Act
            homeworkService.manualGrade(teacherActor, 1L, request);

            // Assert - autoScore = 15 + 50 = 65, manualScore = 10 (only for q200)
            // totalScore = sum of questionTotal = min(10,30) + 50 = 60 (BUG-016 fix: sum of questionTotal instead of manualScore)
            assertEquals(65, result.getAutoScore());
            assertEquals(10, result.getManualScore());
            assertEquals(60, result.getTotalScore());
        }

        @Test
        @DisplayName("Should cap total score at homework total score")
        void recalculate_shouldCapTotalScore() {
            // Arrange
            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(HOMEWORK_ID);
            submission.setStudentId(STUDENT_ID);
            submission.setQuestionId(QUESTION_ID);
            submission.setScore(80);
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);

            Homework hw = buildPublishedHomework();
            hw.setTotalScore(50); // total score is only 50
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 60);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);

            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(submission));

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(HOMEWORK_ID);
            result.setStudentId(STUDENT_ID);
            result.setTotalScore(0);
            result.setAutoScore(0);
            result.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            ManualGradeRequest request = new ManualGradeRequest(1L, 30, null);

            // Act
            homeworkService.manualGrade(teacherActor, 1L, request);

            // Assert - manualScore=30 > 0, totalScore = min(manualScore, 50) = 30 (manual replaces auto)
            assertEquals(30, result.getTotalScore());
        }

        @Test
        @DisplayName("Should handle auto-graded and manually-graded questions separately")
        void recalculate_shouldHandleAutoAndManualSeparately() {
            // Arrange
            HomeworkSubmission sub1 = new HomeworkSubmission();
            sub1.setId(1L);
            sub1.setHomeworkId(HOMEWORK_ID);
            sub1.setStudentId(STUDENT_ID);
            sub1.setQuestionId(200L);
            sub1.setScore(20); // auto-graded score
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(sub1);

            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq1 = buildHomeworkQuestion(200L, 30);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq1);

            // Another question that was manually graded
            HomeworkQuestion hq2 = buildHomeworkQuestion(201L, 70);
            hq2.setQuestionId(201L);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq1, hq2));

            HomeworkSubmission sub2 = new HomeworkSubmission();
            sub2.setHomeworkId(HOMEWORK_ID);
            sub2.setStudentId(STUDENT_ID);
            sub2.setQuestionId(201L);
            sub2.setScore(0);  // auto score was 0 (e.g. fill blank)
            sub2.setManualScore(60); // manually graded

            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1, sub2));

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(HOMEWORK_ID);
            result.setStudentId(STUDENT_ID);
            result.setTotalScore(0);
            result.setAutoScore(0);
            result.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            ManualGradeRequest request = new ManualGradeRequest(1L, 5, null);

            // Act
            homeworkService.manualGrade(teacherActor, 1L, request);

            // Assert - autoScore = 20 + 0 = 20, manualScore = 5 + 60 = 65
            // totalScore = min(manualScore, 100) = 65 (manual replaces auto)
            assertEquals(20, result.getAutoScore());
            assertEquals(65, result.getManualScore());
            assertEquals(65, result.getTotalScore());
        }

        @Test
        @DisplayName("Should not create new result when result already exists")
        void recalculate_existingResult_shouldUpdateNotInsert() {
            // Arrange
            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(HOMEWORK_ID);
            submission.setStudentId(STUDENT_ID);
            submission.setQuestionId(QUESTION_ID);
            submission.setScore(10);
            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);

            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 20);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);

            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(submission));

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(HOMEWORK_ID);
            result.setStudentId(STUDENT_ID);
            result.setTotalScore(10);
            result.setAutoScore(10);
            result.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(result);

            ManualGradeRequest request = new ManualGradeRequest(1L, 5, null);

            // Act
            homeworkService.manualGrade(teacherActor, 1L, request);

            // Assert
            verify(homeworkResultMapper).updateById(result);
            verify(homeworkResultMapper, never()).insert(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  publish() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("publish()")
    class PublishTests {

        @Test
        @DisplayName("Should publish homework successfully")
        void publish_shouldSetPublishedToOne() {
            // Arrange
            Homework hw = buildUnpublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            when(homeworkQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(3L);
            when(homeworkClassMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            homeworkService.publish(teacherActor, HOMEWORK_ID);

            // Assert
            assertEquals(1, hw.getPublished());
            verify(homeworkMapper).updateById(hw);
        }

        @Test
        @DisplayName("Should reject publishing without questions")
        void publish_noQuestions_shouldThrow() {
            // Arrange
            Homework hw = buildUnpublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            when(homeworkQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.publish(teacherActor, HOMEWORK_ID));
            assertEquals("请先设置作业题目", ex.getMessage());
            verify(homeworkMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("Should not re-publish already published homework")
        void publish_alreadyPublished_shouldReturnEarly() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            // Act
            homeworkService.publish(teacherActor, HOMEWORK_ID);

            // Assert - should not check questions or update
            verify(homeworkQuestionMapper, never()).selectCount(any());
            verify(homeworkMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("Should populate students from class when classes are set")
        void publish_withClasses_shouldPopulateStudents() {
            // Arrange
            Homework hw = buildUnpublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            when(homeworkQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(3L);

            HomeworkClass hc = new HomeworkClass();
            hc.setHomeworkId(HOMEWORK_ID);
            hc.setClassId(50L);
            when(homeworkClassMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hc));

            ClassStudent cs1 = new ClassStudent();
            cs1.setClassId(50L);
            cs1.setStudentId(10L);
            ClassStudent cs2 = new ClassStudent();
            cs2.setClassId(50L);
            cs2.setStudentId(11L);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs1, cs2));

            // First call returns empty (no current students), second call returns students (after inserts, for notification)
            HomeworkStudent hs1 = new HomeworkStudent();
            hs1.setHomeworkId(HOMEWORK_ID);
            hs1.setStudentId(10L);
            HomeworkStudent hs2 = new HomeworkStudent();
            hs2.setHomeworkId(HOMEWORK_ID);
            hs2.setStudentId(11L);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of())
                    .thenReturn(List.of(hs1, hs2));

            // Act
            homeworkService.publish(teacherActor, HOMEWORK_ID);

            // Assert - adds class students that aren't already in the list (preserves manually-added students)
            verify(homeworkStudentMapper, never()).delete(any(QueryWrapper.class));
            verify(homeworkStudentMapper, times(2)).insert(any(HomeworkStudent.class));
            verify(notificationService).sendHomeworkPublishedNotification(
                    eq(HOMEWORK_ID), eq("Test Homework"), anyString(), eq(List.of(10L, 11L)));
        }

        @Test
        @DisplayName("Should set default startAt and endAt when null")
        void publish_nullTimes_shouldSetDefaults() {
            // Arrange
            Homework hw = buildUnpublishedHomework();
            hw.setStartAt(null);
            hw.setEndAt(null);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            when(homeworkQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(3L);
            when(homeworkClassMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            homeworkService.publish(teacherActor, HOMEWORK_ID);

            // Assert
            assertNotNull(hw.getStartAt());
            assertNotNull(hw.getEndAt());
            assertEquals(1, hw.getPublished());
        }

        @Test
        @DisplayName("Should reject publish by student")
        void publish_student_shouldThrow() {
            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.publish(studentActor, HOMEWORK_ID));
            assertEquals("无权限", ex.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  finishHomework() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("finishHomework()")
    class FinishHomeworkTests {

        @Test
        @DisplayName("Should calculate final score correctly")
        void finishHomework_shouldCalculateFinalScore() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub = new HomeworkSubmission();
            sub.setHomeworkId(HOMEWORK_ID);
            sub.setStudentId(STUDENT_ID);
            sub.setQuestionId(QUESTION_ID);
            sub.setScore(40);
            sub.setManualScore(0);
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            // Act
            HomeworkResult result = homeworkService.finishHomework(studentActor, HOMEWORK_ID);

            // Assert
            assertEquals(40, result.getTotalScore());
            assertEquals(40, result.getAutoScore());
            assertEquals(0, result.getManualScore());
        }

        @Test
        @DisplayName("Should create result record when no existing result")
        void finishHomework_noExistingResult_shouldCreateNew() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub = new HomeworkSubmission();
            sub.setHomeworkId(HOMEWORK_ID);
            sub.setStudentId(STUDENT_ID);
            sub.setQuestionId(QUESTION_ID);
            sub.setScore(30);
            sub.setManualScore(0);
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            // Act
            HomeworkResult result = homeworkService.finishHomework(studentActor, HOMEWORK_ID);

            // Assert
            verify(homeworkResultMapper).insert(any(HomeworkResult.class));
            verify(homeworkResultMapper, never()).updateById(any());
            assertEquals(30, result.getTotalScore());
            assertNotNull(result.getDetailJson());
        }

        @Test
        @DisplayName("Should update existing result record")
        void finishHomework_existingResult_shouldUpdate() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub = new HomeworkSubmission();
            sub.setHomeworkId(HOMEWORK_ID);
            sub.setStudentId(STUDENT_ID);
            sub.setQuestionId(QUESTION_ID);
            sub.setScore(30);
            sub.setManualScore(0);
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            HomeworkResult existingResult = new HomeworkResult();
            existingResult.setId(1L);
            existingResult.setHomeworkId(HOMEWORK_ID);
            existingResult.setStudentId(STUDENT_ID);
            existingResult.setTotalScore(20);
            existingResult.setAutoScore(20);
            existingResult.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(existingResult);

            // Act
            HomeworkResult result = homeworkService.finishHomework(studentActor, HOMEWORK_ID);

            // Assert
            verify(homeworkResultMapper).updateById(existingResult);
            verify(homeworkResultMapper, never()).insert(any());
            assertEquals(30, result.getTotalScore());
        }

        @Test
        @DisplayName("Should create wrong question records for incorrect answers")
        void finishHomework_incorrectAnswer_shouldRecordWrongQuestion() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub = new HomeworkSubmission();
            sub.setHomeworkId(HOMEWORK_ID);
            sub.setStudentId(STUDENT_ID);
            sub.setQuestionId(QUESTION_ID);
            sub.setScore(30);  // earned 30 out of 50 -> incorrect
            sub.setManualScore(0);
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            // Act
            homeworkService.finishHomework(studentActor, HOMEWORK_ID);

            // Assert
            verify(wrongQuestionService).recordWrongAnswer(STUDENT_ID, QUESTION_ID);
        }

        @Test
        @DisplayName("Should not create wrong question records for fully correct answers")
        void finishHomework_correctAnswer_shouldNotRecordWrongQuestion() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub = new HomeworkSubmission();
            sub.setHomeworkId(HOMEWORK_ID);
            sub.setStudentId(STUDENT_ID);
            sub.setQuestionId(QUESTION_ID);
            sub.setScore(50);  // full score -> correct
            sub.setManualScore(0);
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            // Act
            homeworkService.finishHomework(studentActor, HOMEWORK_ID);

            // Assert
            verify(wrongQuestionService, never()).recordWrongAnswer(anyLong(), anyLong());
        }

        @Test
        @DisplayName("Should apply late submit penalty when submitted after deadline")
        void finishHomework_lateSubmit_shouldApplyPenalty() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setEndAt(LocalDateTime.now().minusDays(1));
            hw.setLateSubmitPenalty(10);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub = new HomeworkSubmission();
            sub.setHomeworkId(HOMEWORK_ID);
            sub.setStudentId(STUDENT_ID);
            sub.setQuestionId(QUESTION_ID);
            sub.setScore(40);
            sub.setManualScore(0);
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            // Act
            HomeworkResult result = homeworkService.finishHomework(studentActor, HOMEWORK_ID);

            // Assert - totalScore = 40 - 10 = 30
            assertEquals(30, result.getTotalScore());
        }

        @Test
        @DisplayName("Should not reduce total score below 0 with late penalty")
        void finishHomework_penaltyExceedsScore_shouldNotGoBelowZero() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setEndAt(LocalDateTime.now().minusDays(1));
            hw.setLateSubmitPenalty(100);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub = new HomeworkSubmission();
            sub.setHomeworkId(HOMEWORK_ID);
            sub.setStudentId(STUDENT_ID);
            sub.setQuestionId(QUESTION_ID);
            sub.setScore(5);
            sub.setManualScore(0);
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            // Act
            HomeworkResult result = homeworkService.finishHomework(studentActor, HOMEWORK_ID);

            // Assert - totalScore = max(0, 5 - 100) = 0
            assertEquals(0, result.getTotalScore());
        }

        @Test
        @DisplayName("Should throw when homework has no questions")
        void finishHomework_noQuestions_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.finishHomework(studentActor, HOMEWORK_ID));
            assertEquals("作业没有题目", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject finishHomework by non-student")
        void finishHomework_teacher_shouldThrow() {
            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.finishHomework(teacherActor, HOMEWORK_ID));
            assertEquals("仅学生可提交作业", ex.getMessage());
        }

        @Test
        @DisplayName("Should select best submission per question")
        void finishHomework_multipleSubmissions_shouldSelectBest() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);
            mockStudentAuthorized();

            HomeworkQuestion hq = buildHomeworkQuestion(QUESTION_ID, 50);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub1 = new HomeworkSubmission();
            sub1.setHomeworkId(HOMEWORK_ID);
            sub1.setStudentId(STUDENT_ID);
            sub1.setQuestionId(QUESTION_ID);
            sub1.setScore(20);
            sub1.setManualScore(0);

            HomeworkSubmission sub2 = new HomeworkSubmission();
            sub2.setHomeworkId(HOMEWORK_ID);
            sub2.setStudentId(STUDENT_ID);
            sub2.setQuestionId(QUESTION_ID);
            sub2.setScore(40);
            sub2.setManualScore(0);

            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1, sub2));
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            // Act
            HomeworkResult result = homeworkService.finishHomework(studentActor, HOMEWORK_ID);

            // Assert - should use best submission (40 points)
            assertEquals(40, result.getTotalScore());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getByIdOrThrow() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getByIdOrThrow()")
    class GetByIdOrThrowTests {

        @Test
        @DisplayName("Should return homework when it exists")
        void getByIdOrThrow_exists_shouldReturn() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            // Act
            Homework result = homeworkService.getByIdOrThrow(HOMEWORK_ID);

            // Assert
            assertEquals(HOMEWORK_ID, result.getId());
        }

        @Test
        @DisplayName("Should throw when homework does not exist")
        void getByIdOrThrow_notExists_shouldThrow() {
            // Arrange
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(null);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> homeworkService.getByIdOrThrow(HOMEWORK_ID));
            assertEquals("作业不存在", ex.getMessage());
        }

        @Test
        @DisplayName("Should throw when homework is deleted")
        void getByIdOrThrow_deleted_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setDeleted(1);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> homeworkService.getByIdOrThrow(HOMEWORK_ID));
            assertEquals("作业不存在", ex.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getForEdit() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getForEdit()")
    class GetForEditTests {

        @Test
        @DisplayName("Should allow creator teacher to edit")
        void getForEdit_creatorTeacher_shouldReturn() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            // Act
            Homework result = homeworkService.getForEdit(teacherActor, HOMEWORK_ID);

            // Assert
            assertEquals(HOMEWORK_ID, result.getId());
        }

        @Test
        @DisplayName("Should allow admin to edit any homework")
        void getForEdit_admin_shouldReturn() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setCreatedBy(999L);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            // Act
            Homework result = homeworkService.getForEdit(adminActor, HOMEWORK_ID);

            // Assert
            assertEquals(HOMEWORK_ID, result.getId());
        }

        @Test
        @DisplayName("Should reject non-creator teacher")
        void getForEdit_nonCreatorTeacher_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setCreatedBy(999L);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.getForEdit(teacherActor, HOMEWORK_ID));
            assertEquals("仅创建者可管理", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject student")
        void getForEdit_student_shouldThrow() {
            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.getForEdit(studentActor, HOMEWORK_ID));
            assertEquals("无权限", ex.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  unpublish() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("unpublish()")
    class UnpublishTests {

        @Test
        @DisplayName("Should unpublish homework successfully")
        void unpublish_shouldSetPublishedToZero() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            // Act
            homeworkService.unpublish(teacherActor, HOMEWORK_ID);

            // Assert
            assertEquals(0, hw.getPublished());
            verify(homeworkMapper).updateById(hw);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listResults() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listResults()")
    class ListResultsTests {

        @Test
        @DisplayName("Should list results for creator teacher")
        void listResults_creatorTeacher_shouldReturn() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkResult r1 = new HomeworkResult();
            r1.setTotalScore(80);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(r1));

            // Act
            List<HomeworkResult> results = homeworkService.listResults(teacherActor, HOMEWORK_ID);

            // Assert
            assertEquals(1, results.size());
        }

        @Test
        @DisplayName("Should reject non-creator teacher from listing results")
        void listResults_nonCreatorTeacher_shouldThrow() {
            // Arrange
            Homework hw = buildPublishedHomework();
            hw.setCreatedBy(999L);
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.listResults(teacherActor, HOMEWORK_ID));
            assertEquals("无权查看", ex.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getUnsubmittedStudents() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getUnsubmittedStudents()")
    class GetUnsubmittedStudentsTests {

        @Test
        @DisplayName("Should return empty list when all students submitted")
        void getUnsubmittedStudents_allSubmitted_shouldReturnEmpty() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkStudent hs = new HomeworkStudent();
            hs.setStudentId(STUDENT_ID);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hs));

            HomeworkResult result = new HomeworkResult();
            result.setStudentId(STUDENT_ID);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(result));

            // Act
            List<Map<String, Object>> unsubmitted = homeworkService.getUnsubmittedStudents(teacherActor, HOMEWORK_ID);

            // Assert
            assertTrue(unsubmitted.isEmpty());
        }

        @Test
        @DisplayName("Should return unsubmitted students with user info")
        void getUnsubmittedStudents_someUnsubmitted_shouldReturnThem() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkStudent hs1 = new HomeworkStudent();
            hs1.setStudentId(10L);
            HomeworkStudent hs2 = new HomeworkStudent();
            hs2.setStudentId(11L);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hs1, hs2));

            HomeworkResult result = new HomeworkResult();
            result.setStudentId(10L); // only student 10 submitted
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(result));

            com.example.backend.user.ExamUser user = new com.example.backend.user.ExamUser();
            user.setId(11L);
            user.setUsername("student11");
            user.setRealName("Student Eleven");
            when(userMapper.selectById(11L)).thenReturn(user);

            // Act
            List<Map<String, Object>> unsubmitted = homeworkService.getUnsubmittedStudents(teacherActor, HOMEWORK_ID);

            // Assert
            assertEquals(1, unsubmitted.size());
            assertEquals(11L, unsubmitted.get(0).get("studentId"));
            assertEquals("student11", unsubmitted.get(0).get("username"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  urgeHomework() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("urgeHomework()")
    class UrgeHomeworkTests {

        @Test
        @DisplayName("Should send notification to unsubmitted students")
        void urgeHomework_shouldNotifyUnsubmittedStudents() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkStudent hs1 = new HomeworkStudent();
            hs1.setStudentId(10L);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hs1));

            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            com.example.backend.user.ExamUser user = new com.example.backend.user.ExamUser();
            user.setId(10L);
            user.setUsername("student10");
            user.setRealName("Student Ten");
            when(userMapper.selectById(10L)).thenReturn(user);

            // Act
            int count = homeworkService.urgeHomework(teacherActor, HOMEWORK_ID, "Hurry up!");

            // Assert
            assertEquals(1, count);
            verify(notificationService).sendToUser(
                    eq(10L), eq("作业催交提醒"), eq("Hurry up!"),
                    eq("HOMEWORK"), eq("HOMEWORK"), eq(HOMEWORK_ID));
        }

        @Test
        @DisplayName("Should return 0 when all students submitted")
        void urgeHomework_allSubmitted_shouldReturnZero() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkStudent hs1 = new HomeworkStudent();
            hs1.setStudentId(STUDENT_ID);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hs1));

            HomeworkResult result = new HomeworkResult();
            result.setStudentId(STUDENT_ID);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(result));

            // Act
            int count = homeworkService.urgeHomework(teacherActor, HOMEWORK_ID, null);

            // Assert
            assertEquals(0, count);
            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getHomeworkStats() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getHomeworkStats()")
    class GetHomeworkStatsTests {

        @Test
        @DisplayName("Should return correct statistics")
        void getHomeworkStats_shouldReturnCorrectStats() {
            // Arrange
            Homework hw = buildPublishedHomework();
            when(homeworkMapper.selectById(HOMEWORK_ID)).thenReturn(hw);

            HomeworkStudent hs1 = new HomeworkStudent();
            hs1.setStudentId(10L);
            HomeworkStudent hs2 = new HomeworkStudent();
            hs2.setStudentId(11L);
            HomeworkStudent hs3 = new HomeworkStudent();
            hs3.setStudentId(12L);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hs1, hs2, hs3));

            HomeworkResult r1 = new HomeworkResult();
            r1.setTotalScore(80);
            HomeworkResult r2 = new HomeworkResult();
            r2.setTotalScore(60);
            when(homeworkResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(r1, r2));

            // Act
            java.util.Map<String, Object> stats = homeworkService.getHomeworkStats(teacherActor, HOMEWORK_ID);

            // Assert
            assertEquals(3L, stats.get("totalStudents"));
            assertEquals(2L, stats.get("submittedCount"));
            assertEquals(1L, stats.get("unsubmittedCount"));
            assertEquals(HOMEWORK_ID, stats.get("homeworkId"));
            assertEquals("Test Homework", stats.get("homeworkName"));
        }
    }
}
