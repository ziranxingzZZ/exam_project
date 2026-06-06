package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.BaseServiceTest;
import com.example.backend.TestDataBuilder;
import com.example.backend.exam.dto.ExamResultResponse;
import com.example.backend.exam.dto.ExamRunRequest;
import com.example.backend.exam.dto.ExamSubmissionResponse;
import com.example.backend.exam.dto.ExamSubmitRequest;
import com.example.backend.exam.dto.SaveDraftRequest;
import com.example.backend.judge.JudgingService;
import com.example.backend.mapper.*;
import com.example.backend.notification.NotificationService;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionService;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.question.QuestionType;
import com.example.backend.TestDataBuilder;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ExamTakingServiceTest extends BaseServiceTest {

    @Mock private ExamService examService;
    @Mock private ExamStudentMapper examStudentMapper;
    @Mock private ExamParticipantMapper participantMapper;
    @Mock private ExamQuestionMapper examQuestionMapper;
    @Mock private QuestionMapper questionMapper;
    @Mock private ExamDraftMapper draftMapper;
    @Mock private ExamSubmissionMapper submissionMapper;
    @Mock private ExamResultMapper resultMapper;
    @Mock private QuestionService questionService;
    @Mock private JudgingService judgingService;
    @Mock private AntiCheatService antiCheatService;
    @Mock private ObjectMapper objectMapper;
    @Mock private WrongQuestionService wrongQuestionService;
    @Mock private ExamMonitoringService examMonitoringService;
    @Mock private NotificationService notificationService;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private ExamClassMapper examClassMapper;
    @Mock private ClassStudentMapper classStudentMapper;

    @InjectMocks
    private ExamTakingService examTakingService;

    private static final Long EXAM_ID = 1L;
    private static final Long STUDENT_ID = 100L;
    private static final Long QUESTION_ID = 200L;
    private static final Long TEACHER_ID = 10L;

    private ExamUserDetails studentActor;
    private Exam activeExam;

    @BeforeEach
    void setUp() {
        studentActor = TestDataBuilder.buildUserDetails(STUDENT_ID, "student1", Role.STUDENT);
        ReflectionTestUtils.setField(examTakingService, "hmacKey", "TestHmacKey123!");

        activeExam = TestDataBuilder.buildExam(EXAM_ID, TEACHER_ID);
        activeExam.setPublished(1);
        activeExam.setStatus(ExamStatus.IN_PROGRESS.getValue());
        activeExam.setStartAt(LocalDateTime.now().minusHours(1));
        activeExam.setEndAt(LocalDateTime.now().plusHours(1));
        activeExam.setDurationMinutes(60);
        activeExam.setMode(ExamMode.FIXED);
        activeExam.setAllowResubmit(0);
        activeExam.setAllowResume(0);
        activeExam.setLateToleranceMinutes(30);

        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        lenient().when(redisTemplate.delete(anyString())).thenReturn(true);
        lenient().when(examClassMapper.selectList(any())).thenReturn(List.of());
        lenient().when(participantMapper.updateById(any(ExamParticipant.class))).thenReturn(1);
    }

    private ExamParticipant buildActiveParticipant() {
        ExamParticipant p = new ExamParticipant();
        p.setId(1L);
        p.setExamId(EXAM_ID);
        p.setStudentId(STUDENT_ID);
        p.setStartedAt(LocalDateTime.now().minusMinutes(30));
        p.setDeadlineAt(LocalDateTime.now().plusMinutes(30));
        p.setRemainingSeconds(1800);
        p.setUpdatedAt(LocalDateTime.now());
        return p;
    }

    private ExamQuestion buildExamQuestion(Long questionId, int score) {
        ExamQuestion eq = new ExamQuestion();
        eq.setId(1L);
        eq.setExamId(EXAM_ID);
        eq.setQuestionId(questionId);
        eq.setScore(score);
        eq.setOrderIndex(0);
        eq.setStudentId(0L);
        return eq;
    }

    private Question buildSingleChoiceQuestion(Long id, String correctOption) {
        Question q = TestDataBuilder.buildQuestion(id, QuestionType.SINGLE_CHOICE, Difficulty.EASY);
        q.setChoiceCorrectOption(correctOption);
        return q;
    }

    private Question buildMultipleChoiceQuestion(Long id, String correctOption) {
        Question q = TestDataBuilder.buildQuestion(id, QuestionType.MULTIPLE_CHOICE, Difficulty.MEDIUM);
        q.setChoiceCorrectOption(correctOption);
        return q;
    }

    private Question buildProgrammingQuestion(Long id) {
        return TestDataBuilder.buildQuestion(id, QuestionType.PROGRAMMING, Difficulty.MEDIUM);
    }

    private void setupAuthorizedStudent() {
        when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
    }

    private void setupActiveParticipant() {
        when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildActiveParticipant());
    }

    private void setupQuestionInExam() {
        when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
    }

    private void setupScreenSwitchNotExceeded() {
        Map<String, Object> limitCheck = Map.of(
                "exceeded", false,
                "autoSubmit", false,
                "remaining", 3,
                "maxCount", 5,
                "currentCount", 2
        );
        when(examMonitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID)).thenReturn(limitCheck);
    }

    // ==================== submitAnswer() tests ====================

    @Nested
    @DisplayName("submitAnswer()")
    class SubmitAnswerTests {

        @Test
        @DisplayName("Should submit programming question answer successfully")
        void submitProgrammingAnswerSuccessfully() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();
            setupScreenSwitchNotExceeded();

            Question progQ = buildProgrammingQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(progQ);

            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = buildExamQuestion(QUESTION_ID, 30);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);

            List<QuestionTestCase> testCases = new ArrayList<>();
            when(questionService.listAllTestCases(QUESTION_ID)).thenReturn(testCases);

            JudgingService.JudgeOutcome outcome = new JudgingService.JudgeOutcome(
                    "Accepted", 3, 3, 3, 30, List.of()
            );
            when(judgingService.judgeForScore(eq(progQ), any(), eq("print('hello')"), eq(71), eq(30)))
                    .thenReturn(outcome);
            when(judgingService.toJson(any())).thenReturn("{}");

            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, 71, "print('hello')", null);

            ExamSubmissionResponse response = examTakingService.submitAnswer(studentActor, EXAM_ID, request);

            assertNotNull(response);
            assertEquals(QUESTION_ID, response.questionId());
            assertEquals("AC", response.status());
            assertEquals(30, response.score());

            verify(submissionMapper).insert(any(ExamSubmission.class));
            verify(examMonitoringService).updateProgress(eq(EXAM_ID), eq(STUDENT_ID), eq(QUESTION_ID), anyInt());
        }

        @Test
        @DisplayName("Should submit single choice answer successfully when correct")
        void submitSingleChoiceCorrectAnswer() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();
            setupScreenSwitchNotExceeded();

            Question choiceQ = buildSingleChoiceQuestion(QUESTION_ID, "A");
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(choiceQ);

            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = buildExamQuestion(QUESTION_ID, 10);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);
            when(judgingService.toJson(any())).thenReturn("{}");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "A");

            ExamSubmissionResponse response = examTakingService.submitAnswer(studentActor, EXAM_ID, request);

            assertNotNull(response);
            assertEquals("AC", response.status());
            assertEquals(10, response.score());

            ArgumentCaptor<ExamSubmission> captor = ArgumentCaptor.forClass(ExamSubmission.class);
            verify(submissionMapper).insert(captor.capture());
            ExamSubmission submitted = captor.getValue();
            assertEquals("A", submitted.getSelectedOption());
            assertNull(submitted.getLanguageId());
            assertNull(submitted.getSourceCode());
        }

        @Test
        @DisplayName("Should submit single choice answer with wrong answer as WA")
        void submitSingleChoiceWrongAnswer() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();
            setupScreenSwitchNotExceeded();

            Question choiceQ = buildSingleChoiceQuestion(QUESTION_ID, "A");
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(choiceQ);

            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = buildExamQuestion(QUESTION_ID, 10);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);
            when(judgingService.toJson(any())).thenReturn("{}");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "B");

            ExamSubmissionResponse response = examTakingService.submitAnswer(studentActor, EXAM_ID, request);

            assertEquals("WA", response.status());
            assertEquals(0, response.score());
        }

        @Test
        @DisplayName("Should submit multiple choice answer successfully when correct")
        void submitMultipleChoiceCorrectAnswer() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();
            setupScreenSwitchNotExceeded();

            Question multiQ = buildMultipleChoiceQuestion(QUESTION_ID, "A,B,C");
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(multiQ);

            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = buildExamQuestion(QUESTION_ID, 15);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);
            when(judgingService.toJson(any())).thenReturn("{}");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "A,B,C");

            ExamSubmissionResponse response = examTakingService.submitAnswer(studentActor, EXAM_ID, request);

            assertEquals("AC", response.status());
            assertEquals(15, response.score());
        }

        @Test
        @DisplayName("Should reject submission when exam is PAUSED")
        void rejectSubmissionWhenExamPaused() {
            activeExam.setStatus("PAUSED");
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "A");

            IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                    examTakingService.submitAnswer(studentActor, EXAM_ID, request));
            assertTrue(ex.getMessage().contains("暂停"));
        }

        @Test
        @DisplayName("Should reject submission after deadline when resume not allowed")
        void rejectSubmissionAfterDeadline() {
            activeExam.setAllowResume(0);
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();

            ExamParticipant p = buildActiveParticipant();
            p.setDeadlineAt(LocalDateTime.now().minusMinutes(10));
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(p);

            setupQuestionInExam();

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "A");

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.submitAnswer(studentActor, EXAM_ID, request));
        }

        @Test
        @DisplayName("Should create ExamSubmission record on submit")
        void createExamSubmissionRecord() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();
            setupScreenSwitchNotExceeded();

            Question choiceQ = buildSingleChoiceQuestion(QUESTION_ID, "C");
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(choiceQ);

            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = buildExamQuestion(QUESTION_ID, 20);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);
            when(judgingService.toJson(any())).thenReturn("{}");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "C");

            examTakingService.submitAnswer(studentActor, EXAM_ID, request);

            ArgumentCaptor<ExamSubmission> captor = ArgumentCaptor.forClass(ExamSubmission.class);
            verify(submissionMapper).insert(captor.capture());

            ExamSubmission submitted = captor.getValue();
            assertEquals(EXAM_ID, submitted.getExamId());
            assertEquals(STUDENT_ID, submitted.getStudentId());
            assertEquals(QUESTION_ID, submitted.getQuestionId());
            assertNotNull(submitted.getCreatedAt());
        }

        @Test
        @DisplayName("Should reject duplicate submission when resubmit not allowed")
        void rejectDuplicateSubmission() {
            activeExam.setAllowResubmit(0);
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();
            setupScreenSwitchNotExceeded();

            Question choiceQ = buildSingleChoiceQuestion(QUESTION_ID, "A");
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(choiceQ);

            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "A");

            IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                    examTakingService.submitAnswer(studentActor, EXAM_ID, request));
            assertTrue(ex.getMessage().contains("已提交"));
        }

        @Test
        @DisplayName("Should reject submission when max submit count reached")
        void rejectWhenMaxSubmitCountReached() {
            activeExam.setAllowResubmit(1);
            activeExam.setMaxSubmitCount(3);
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();
            setupScreenSwitchNotExceeded();

            Question choiceQ = buildSingleChoiceQuestion(QUESTION_ID, "A");
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(choiceQ);

            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(3L);

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "A");

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.submitAnswer(studentActor, EXAM_ID, request));
        }

        @Test
        @DisplayName("Should reject submission when question not in exam")
        void rejectWhenQuestionNotInExam() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "A");

            assertThrows(IllegalArgumentException.class, () ->
                    examTakingService.submitAnswer(studentActor, EXAM_ID, request));
        }

        @Test
        @DisplayName("Should reject when student is not authorized for exam")
        void rejectUnauthorizedStudent() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "A");

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.submitAnswer(studentActor, EXAM_ID, request));
        }

        @Test
        @DisplayName("Should reject when actor is not a student")
        void rejectNonStudentActor() {
            ExamUserDetails teacher = TestDataBuilder.buildUserDetails(TEACHER_ID, "teacher1", Role.TEACHER);

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "A");

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.submitAnswer(teacher, EXAM_ID, request));
        }

        @Test
        @DisplayName("Should reject single choice with blank selected option")
        void rejectBlankSelectedOptionForChoice() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();
            setupScreenSwitchNotExceeded();

            Question choiceQ = buildSingleChoiceQuestion(QUESTION_ID, "A");
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(choiceQ);
            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = buildExamQuestion(QUESTION_ID, 10);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, null, null, "  ");

            assertThrows(IllegalArgumentException.class, () ->
                    examTakingService.submitAnswer(studentActor, EXAM_ID, request));
        }

        @Test
        @DisplayName("Should reject programming submission with blank source code")
        void rejectBlankSourceCodeForProgramming() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();
            setupScreenSwitchNotExceeded();

            Question progQ = buildProgrammingQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(progQ);
            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = buildExamQuestion(QUESTION_ID, 30);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);

            ExamSubmitRequest request = new ExamSubmitRequest(QUESTION_ID, 71, "  ", null);

            assertThrows(IllegalArgumentException.class, () ->
                    examTakingService.submitAnswer(studentActor, EXAM_ID, request));
        }
    }

    // ==================== saveDraft() / getDraft() tests ====================

    @Nested
    @DisplayName("saveDraft() and getDraft()")
    class DraftTests {

        @Test
        @DisplayName("Should save draft successfully when no existing draft")
        void saveDraftSuccessfullyNew() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();

            when(draftMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            SaveDraftRequest request = new SaveDraftRequest("my draft answer");
            examTakingService.saveDraft(studentActor, EXAM_ID, QUESTION_ID, request);

            ArgumentCaptor<ExamDraft> captor = ArgumentCaptor.forClass(ExamDraft.class);
            verify(draftMapper).insert(captor.capture());
            ExamDraft saved = captor.getValue();
            assertEquals(EXAM_ID, saved.getExamId());
            assertEquals(STUDENT_ID, saved.getStudentId());
            assertEquals(QUESTION_ID, saved.getQuestionId());
            assertEquals("my draft answer", saved.getContent());
            assertNotNull(saved.getUpdatedAt());
        }

        @Test
        @DisplayName("Should update existing draft on save")
        void saveDraftUpdateExisting() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();

            ExamDraft existing = new ExamDraft();
            existing.setId(1L);
            existing.setExamId(EXAM_ID);
            existing.setStudentId(STUDENT_ID);
            existing.setQuestionId(QUESTION_ID);
            existing.setContent("old content");
            existing.setUpdatedAt(LocalDateTime.now().minusMinutes(5));
            when(draftMapper.selectOne(any(QueryWrapper.class))).thenReturn(existing);

            SaveDraftRequest request = new SaveDraftRequest("updated content");
            examTakingService.saveDraft(studentActor, EXAM_ID, QUESTION_ID, request);

            verify(draftMapper).updateById(existing);
            assertEquals("updated content", existing.getContent());
        }

        @Test
        @DisplayName("Should retrieve saved draft")
        void retrieveSavedDraft() {
            setupAuthorizedStudent();

            ExamDraft draft = new ExamDraft();
            draft.setContent("saved draft content");
            when(draftMapper.selectOne(any(QueryWrapper.class))).thenReturn(draft);

            String result = examTakingService.getDraft(studentActor, EXAM_ID, QUESTION_ID);

            assertEquals("saved draft content", result);
        }

        @Test
        @DisplayName("Should return empty string when no draft exists")
        void returnEmptyWhenNoDraft() {
            setupAuthorizedStudent();
            when(draftMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            String result = examTakingService.getDraft(studentActor, EXAM_ID, QUESTION_ID);

            assertEquals("", result);
        }

        @Test
        @DisplayName("Should return empty string when draft content is null")
        void returnEmptyWhenDraftContentNull() {
            setupAuthorizedStudent();

            ExamDraft draft = new ExamDraft();
            draft.setContent(null);
            when(draftMapper.selectOne(any(QueryWrapper.class))).thenReturn(draft);

            String result = examTakingService.getDraft(studentActor, EXAM_ID, QUESTION_ID);

            assertEquals("", result);
        }

        @Test
        @DisplayName("Should save draft with empty content when request content is null")
        void saveDraftWithNullContent() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();

            when(draftMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            SaveDraftRequest request = new SaveDraftRequest(null);
            examTakingService.saveDraft(studentActor, EXAM_ID, QUESTION_ID, request);

            ArgumentCaptor<ExamDraft> captor = ArgumentCaptor.forClass(ExamDraft.class);
            verify(draftMapper).insert(captor.capture());
            assertEquals("", captor.getValue().getContent());
        }

        @Test
        @DisplayName("Should reject draft save when exam has ended")
        void rejectDraftSaveAfterExamEnd() {
            activeExam.setEndAt(LocalDateTime.now().minusHours(2));
            activeExam.setLateToleranceMinutes(0);
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();

            SaveDraftRequest request = new SaveDraftRequest("content");

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.saveDraft(studentActor, EXAM_ID, QUESTION_ID, request));
        }
    }

    // ==================== finishAndGetResult() tests ====================

    @Nested
    @DisplayName("finishAndGetResult()")
    class FinishAndGetResultTests {

        private ExamQuestion eq1, eq2;
        private Question q1, q2;

        @BeforeEach
        void finishSetUp() {
            eq1 = buildExamQuestion(201L, 30);
            eq1.setOrderIndex(0);
            eq2 = buildExamQuestion(202L, 20);
            eq2.setOrderIndex(1);

            q1 = buildSingleChoiceQuestion(201L, "A");
            q2 = buildSingleChoiceQuestion(202L, "B");
        }

        @Test
        @DisplayName("Should calculate total score correctly for all questions")
        void calculateTotalScoreCorrectly() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1, eq2));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1, q2));

            ExamSubmission sub1 = new ExamSubmission();
            sub1.setId(1L);
            sub1.setQuestionId(201L);
            sub1.setScore(30);
            sub1.setStatus("AC");
            ExamSubmission sub2 = new ExamSubmission();
            sub2.setId(2L);
            sub2.setQuestionId(202L);
            sub2.setScore(15);
            sub2.setStatus("WA");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1, sub2));

            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(0);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            ExamResultResponse response = examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            assertNotNull(response);
            assertEquals(45, response.totalScore());
            assertEquals(EXAM_ID, response.examId());
            assertEquals(STUDENT_ID, response.studentId());
        }

        @Test
        @DisplayName("Should mark exam as completed for student")
        void markExamAsCompleted() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();

            ExamParticipant p = buildActiveParticipant();
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(p);

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(0);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            assertNotNull(p.getFinishedAt());
            verify(participantMapper).updateById(p);
        }

        @Test
        @DisplayName("Should throw when exam is PAUSED")
        void throwWhenExamPaused() {
            activeExam.setStatus("PAUSED");
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.finishAndGetResult(studentActor, EXAM_ID));
        }

        @Test
        @DisplayName("Should handle partial submissions with unanswered questions")
        void handlePartialSubmissions() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1, eq2));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1, q2));

            // Only one submission for question 1, none for question 2
            ExamSubmission sub1 = new ExamSubmission();
            sub1.setId(1L);
            sub1.setQuestionId(201L);
            sub1.setScore(25);
            sub1.setStatus("WA");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1));

            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(0);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            ExamResultResponse response = examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            assertEquals(25, response.totalScore());
        }

        @Test
        @DisplayName("Should apply violation penalty to final score")
        void applyViolationPenalty() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));

            ExamSubmission sub1 = new ExamSubmission();
            sub1.setId(1L);
            sub1.setQuestionId(201L);
            sub1.setScore(30);
            sub1.setStatus("AC");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1));

            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(10);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            ExamResultResponse response = examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            assertEquals(20, response.totalScore()); // 30 - 10 penalty
        }

        @Test
        @DisplayName("Should not let final score go below zero with penalty")
        void finalScoreNotBelowZero() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));

            ExamSubmission sub1 = new ExamSubmission();
            sub1.setId(1L);
            sub1.setQuestionId(201L);
            sub1.setScore(5);
            sub1.setStatus("WA");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1));

            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(50);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            ExamResultResponse response = examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            assertEquals(0, response.totalScore()); // max(0, 5 - 50)
        }

        @Test
        @DisplayName("Should send grade notification after finishing")
        void sendGradeNotificationAfterFinishing() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(0);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            verify(notificationService).sendGradeNotification(
                    eq(STUDENT_ID), eq("考试"), eq(activeExam.getName()),
                    anyInt(), eq("EXAM"), eq(EXAM_ID));
        }

        @Test
        @DisplayName("Should record wrong answers for incorrectly answered questions")
        void recordWrongAnswers() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));

            ExamSubmission sub1 = new ExamSubmission();
            sub1.setId(1L);
            sub1.setQuestionId(201L);
            sub1.setScore(0);
            sub1.setStatus("WA");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1));

            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(0);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            verify(wrongQuestionService).recordWrongAnswer(STUDENT_ID, 201L);
        }

        @Test
        @DisplayName("Should not record wrong answer for fully correct questions")
        void notRecordWrongAnswerForCorrectQuestions() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));

            ExamSubmission sub1 = new ExamSubmission();
            sub1.setId(1L);
            sub1.setQuestionId(201L);
            sub1.setScore(30);
            sub1.setStatus("AC");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1));

            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(0);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            verify(wrongQuestionService, never()).recordWrongAnswer(anyLong(), anyLong());
        }

        @Test
        @DisplayName("Should update existing result if already present")
        void updateExistingResult() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(0);

            ExamResult existingResult = new ExamResult();
            existingResult.setId(1L);
            existingResult.setExamId(EXAM_ID);
            existingResult.setStudentId(STUDENT_ID);
            existingResult.setTotalScore(50);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(existingResult);
            when(resultMapper.updateById(any(ExamResult.class))).thenReturn(1);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            verify(resultMapper).updateById(existingResult);
            verify(resultMapper, never()).insert(any());
        }

        @Test
        @DisplayName("Should throw when no exam questions found")
        void throwWhenNoExamQuestions() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(Collections.emptyList());

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.finishAndGetResult(studentActor, EXAM_ID));
        }

        @Test
        @DisplayName("Should throw when no valid questions (all deleted)")
        void throwWhenNoValidQuestions() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1));
            q1.setDeleted(1);
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.finishAndGetResult(studentActor, EXAM_ID));
        }

        @Test
        @DisplayName("Should mark monitoring as submitted")
        void markMonitoringAsSubmitted() throws Exception {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();

            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq1));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(0);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ObjectMapper realMapper = new ObjectMapper();
            when(objectMapper.writeValueAsString(any())).thenAnswer(inv -> realMapper.writeValueAsString(inv.getArgument(0)));

            examTakingService.finishAndGetResult(studentActor, EXAM_ID);

            verify(examMonitoringService).markSubmitted(eq(EXAM_ID), eq(STUDENT_ID), anyInt());
        }
    }

    // ==================== runPublicCases() tests ====================

    @Nested
    @DisplayName("runPublicCases()")
    class RunPublicCasesTests {

        @Test
        @DisplayName("Should delegate to judgingService for code execution")
        void delegateToJudgingService() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();

            Question progQ = buildProgrammingQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(progQ);

            List<QuestionTestCase> publicCases = new ArrayList<>();
            QuestionTestCase tc = new QuestionTestCase();
            tc.setId(1L);
            tc.setInputData("1 2");
            tc.setExpectedOutput("3");
            tc.setHidden(0);
            publicCases.add(tc);
            when(questionService.listPublicTestCases(QUESTION_ID)).thenReturn(publicCases);

            JudgingService.JudgeOutcome outcome = new JudgingService.JudgeOutcome(
                    "Accepted", 3, 1, 1, 0,
                    List.of(new JudgingService.CaseDetail(
                            0, false, 3, "Accepted", true,
                            "1 2", "3", "3", "", "", "0.01", "1024"
                    ))
            );
            when(judgingService.runOnlyPublic(eq(progQ), eq(publicCases), eq("print(1+2)"), eq(71)))
                    .thenReturn(outcome);

            ExamRunRequest request = new ExamRunRequest(QUESTION_ID, 71, "print(1+2)");

            Object result = examTakingService.runPublicCases(studentActor, EXAM_ID, request);

            assertNotNull(result);
            verify(judgingService).runOnlyPublic(progQ, publicCases, "print(1+2)", 71);
        }

        @Test
        @DisplayName("Should return execution result with sanitized output")
        void returnExecutionResult() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();

            Question progQ = buildProgrammingQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(progQ);

            List<QuestionTestCase> publicCases = new ArrayList<>();
            QuestionTestCase tc = new QuestionTestCase();
            tc.setId(1L);
            tc.setInputData("hello");
            tc.setExpectedOutput("world");
            tc.setHidden(0);
            publicCases.add(tc);
            when(questionService.listPublicTestCases(QUESTION_ID)).thenReturn(publicCases);

            JudgingService.JudgeOutcome outcome = new JudgingService.JudgeOutcome(
                    "Wrong Answer", 4, 0, 1, 0,
                    List.of(new JudgingService.CaseDetail(
                            0, false, 4, "Wrong Answer", false,
                            "hello", "world", "wrong", "", "", "0.01", "1024"
                    ))
            );
            when(judgingService.runOnlyPublic(any(), any(), anyString(), anyInt())).thenReturn(outcome);

            ExamRunRequest request = new ExamRunRequest(QUESTION_ID, 71, "code");

            Object result = examTakingService.runPublicCases(studentActor, EXAM_ID, request);

            assertNotNull(result);
            assertTrue(result instanceof Map);
        }

        @Test
        @DisplayName("Should reject running code for non-programming question")
        void rejectNonProgrammingQuestion() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();

            Question choiceQ = buildSingleChoiceQuestion(QUESTION_ID, "A");
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(choiceQ);

            ExamRunRequest request = new ExamRunRequest(QUESTION_ID, 71, "code");

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.runPublicCases(studentActor, EXAM_ID, request));
        }

        @Test
        @DisplayName("Should reject when no public test cases available")
        void rejectWhenNoPublicTestCases() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();

            Question progQ = buildProgrammingQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(progQ);
            when(questionService.listPublicTestCases(QUESTION_ID)).thenReturn(Collections.emptyList());

            ExamRunRequest request = new ExamRunRequest(QUESTION_ID, 71, "code");

            assertThrows(IllegalStateException.class, () ->
                    examTakingService.runPublicCases(studentActor, EXAM_ID, request));
        }

        @Test
        @DisplayName("Should reject when question does not exist")
        void rejectWhenQuestionDoesNotExist() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();

            when(questionMapper.selectById(QUESTION_ID)).thenReturn(null);

            ExamRunRequest request = new ExamRunRequest(QUESTION_ID, 71, "code");

            assertThrows(IllegalArgumentException.class, () ->
                    examTakingService.runPublicCases(studentActor, EXAM_ID, request));
        }

        @Test
        @DisplayName("Should wrap execution failure in RuntimeException")
        void wrapExecutionFailure() {
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(activeExam);
            setupAuthorizedStudent();
            setupActiveParticipant();
            setupQuestionInExam();

            Question progQ = buildProgrammingQuestion(QUESTION_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(progQ);

            List<QuestionTestCase> publicCases = new ArrayList<>();
            QuestionTestCase tc = new QuestionTestCase();
            tc.setId(1L);
            tc.setInputData("in");
            tc.setExpectedOutput("out");
            tc.setHidden(0);
            publicCases.add(tc);
            when(questionService.listPublicTestCases(QUESTION_ID)).thenReturn(publicCases);

            when(judgingService.runOnlyPublic(any(), any(), anyString(), anyInt()))
                    .thenThrow(new RuntimeException("Judge0 unavailable"));

            ExamRunRequest request = new ExamRunRequest(QUESTION_ID, 71, "code");

            RuntimeException ex = assertThrows(RuntimeException.class, () ->
                    examTakingService.runPublicCases(studentActor, EXAM_ID, request));
            assertTrue(ex.getMessage().contains("Code execution failed"));
        }
    }
}
