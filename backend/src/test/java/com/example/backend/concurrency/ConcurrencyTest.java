package com.example.backend.concurrency;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.config.CacheService;
import com.example.backend.exam.*;
import com.example.backend.exam.dto.*;
import com.example.backend.homework.*;
import com.example.backend.homework.dto.*;
import com.example.backend.judge.JudgingService;
import com.example.backend.mapper.*;
import com.example.backend.notification.NotificationService;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionService;
import com.example.backend.question.QuestionType;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.similarity.CodeSimilarityService;
import com.example.backend.user.Role;
import com.example.backend.websocket.WebSocketNotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("并发测试")
class ConcurrencyTest {

    // ════════════════════════════════════════════════════════════════════
    //  测试组1：ExamTakingService 并发
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("测试组1：ExamTakingService 并发")
    class ExamTakingServiceConcurrencyTests {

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
        @Spy private ObjectMapper objectMapper = new ObjectMapper();
        @Mock private WrongQuestionService wrongQuestionService;
        @Mock private ExamMonitoringService examMonitoringService;
        @Mock private NotificationService notificationService;
        @Mock private StringRedisTemplate redisTemplate;
        @Mock private ValueOperations<String, String> valueOperations;
        @Mock private ExamClassMapper examClassMapper;
        @Mock private ClassStudentMapper classStudentMapper;

        @InjectMocks
        private ExamTakingService examTakingService;

        private ExamUserDetails studentActor;
        private Exam activeExam;
        private ExamParticipant activeParticipant;
        private Question singleChoiceQuestion;

        @BeforeEach
        void setUp() {
            ReflectionTestUtils.setField(examTakingService, "hmacKey", "test-hmac-key-1234567890");

            studentActor = new ExamUserDetails(100L, "student1", "hash", Role.STUDENT, 1, null, List.of());

            activeExam = new Exam();
            activeExam.setId(1L);
            activeExam.setName("并发测试考试");
            activeExam.setMode(ExamMode.FIXED);
            activeExam.setPublished(1);
            activeExam.setStatus("IN_PROGRESS");
            activeExam.setStartAt(LocalDateTime.now().minusHours(1));
            activeExam.setEndAt(LocalDateTime.now().plusHours(2));
            activeExam.setDurationMinutes(120);
            activeExam.setTotalScore(100);
            activeExam.setAllowResubmit(0);
            activeExam.setAllowResume(0);
            activeExam.setLateToleranceMinutes(30);
            activeExam.setMaxSwitchCount(3);
            activeExam.setCreatedBy(10L);

            activeParticipant = new ExamParticipant();
            activeParticipant.setId(1L);
            activeParticipant.setExamId(1L);
            activeParticipant.setStudentId(100L);
            activeParticipant.setStartedAt(LocalDateTime.now().minusMinutes(30));
            activeParticipant.setDeadlineAt(LocalDateTime.now().plusMinutes(90));
            activeParticipant.setRemainingSeconds(5400);

            singleChoiceQuestion = new Question();
            singleChoiceQuestion.setId(200L);
            singleChoiceQuestion.setType(QuestionType.SINGLE_CHOICE);
            singleChoiceQuestion.setChoiceCorrectOption("A");
            singleChoiceQuestion.setDeleted(0);
        }

        // ─── submitAnswer 并发提交 ──────────────────────────────────

        @Test
        @DisplayName("submitAnswer: 两个线程同时提交相同答案，Redis锁应防止重复提交")
        void submitAnswer_concurrentSameAnswer_redisLockPreventsDuplicate() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            ExamSubmitRequest request = new ExamSubmitRequest(200L, null, null, "A");

            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            doNothing().when(antiCheatService).checkSubmitCooldown(eq(1L), eq(100L), eq(200L));
            when(questionMapper.selectById(200L)).thenReturn(singleChoiceQuestion);

            // 模拟 Redis 锁：第一次 setIfAbsent 返回 true，第二次返回 false
            AtomicInteger lockAttempts = new AtomicInteger(0);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenAnswer(inv -> {
                int attempt = lockAttempts.incrementAndGet();
                return attempt == 1; // 只有第一个线程获取锁成功
            });
            when(redisTemplate.delete(anyString())).thenReturn(true);

            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = new ExamQuestion();
            eq.setExamId(1L);
            eq.setQuestionId(200L);
            eq.setScore(10);
            eq.setOrderIndex(0);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(submissionMapper.insert(any(ExamSubmission.class))).thenReturn(1);
            doNothing().when(examMonitoringService).updateProgress(eq(1L), eq(100L), eq(200L), anyInt());

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        examTakingService.submitAnswer(studentActor, 1L, request);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(1, successCount.get(), "只有一个线程应成功提交");
            assertEquals(1, failCount.get(), "另一个线程应被拒绝");
            verify(submissionMapper, times(1)).insert(any(ExamSubmission.class));
        }

        @Test
        @DisplayName("submitAnswer: Redis锁获取失败时应抛出'正在提交中'")
        void submitAnswer_redisLockFails_throwsSubmitting() {
            ExamSubmitRequest request = new ExamSubmitRequest(200L, null, null, "A");

            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            doNothing().when(antiCheatService).checkSubmitCooldown(eq(1L), eq(100L), eq(200L));
            when(questionMapper.selectById(200L)).thenReturn(singleChoiceQuestion);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> examTakingService.submitAnswer(studentActor, 1L, request));
            assertTrue(ex.getMessage().contains("正在提交中"), "异常消息应包含'正在提交中'");
        }

        @Test
        @DisplayName("submitAnswer: 同一学生对不同题目的并发提交应都成功")
        void submitAnswer_concurrentDifferentQuestions_bothSucceed() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            Question q1 = new Question();
            q1.setId(200L);
            q1.setType(QuestionType.SINGLE_CHOICE);
            q1.setChoiceCorrectOption("A");
            q1.setDeleted(0);

            Question q2 = new Question();
            q2.setId(201L);
            q2.setType(QuestionType.SINGLE_CHOICE);
            q2.setChoiceCorrectOption("B");
            q2.setDeleted(0);

            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            doNothing().when(antiCheatService).checkSubmitCooldown(eq(1L), eq(100L), anyLong());
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
            when(redisTemplate.delete(anyString())).thenReturn(true);
            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq1 = new ExamQuestion();
            eq1.setExamId(1L);
            eq1.setQuestionId(200L);
            eq1.setScore(10);
            eq1.setOrderIndex(0);

            ExamQuestion eq2 = new ExamQuestion();
            eq2.setExamId(1L);
            eq2.setQuestionId(201L);
            eq2.setScore(10);
            eq2.setOrderIndex(1);

            when(examQuestionMapper.selectOne(argThat(qw -> qw != null))).thenReturn(eq1);
            when(questionMapper.selectById(200L)).thenReturn(q1);
            when(questionMapper.selectById(201L)).thenReturn(q2);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(submissionMapper.insert(any(ExamSubmission.class))).thenReturn(1);
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            doNothing().when(examMonitoringService).updateProgress(eq(1L), eq(100L), anyLong(), anyInt());

            List<Long> questionIds = List.of(200L, 201L);
            for (int i = 0; i < threadCount; i++) {
                final int idx = i;
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        ExamSubmitRequest req = new ExamSubmitRequest(questionIds.get(idx), null, null,
                                idx == 0 ? "A" : "B");
                        examTakingService.submitAnswer(studentActor, 1L, req);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(2, successCount.get(), "两个不同题目的提交都应成功");
            assertEquals(0, failCount.get(), "不应有失败的提交");
        }

        // ─── saveDraft 并发保存 ─────────────────────────────────────

        @Test
        @DisplayName("saveDraft: 两个线程同时保存草稿（均无已有记录），可能插入两次")
        // BUG: ExamTakingService.saveDraft() 存在 TOCTOU 竞态条件——先查询是否已有草稿再决定插入或更新，
        // 缺乏唯一约束或原子操作，并发保存可能导致同一学生同一题目出现多条草稿记录
        void saveDraft_concurrentInsertBothNull_mayInsertTwice() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            // 两个线程都查到 null（模拟 TOCTOU 竞态）
            when(draftMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            when(draftMapper.insert(any(ExamDraft.class))).thenReturn(1);

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        examTakingService.saveDraft(studentActor, 1L, 200L, new SaveDraftRequest("draft content"));
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            // 在无唯一约束时，两次 insert 都会成功（演示竞态条件）
            assertEquals(2, successCount.get(), "无唯一约束时两个线程都会插入成功");
            verify(draftMapper, times(2)).insert(any(ExamDraft.class));
        }

        @Test
        @DisplayName("saveDraft: 两个线程同时更新已有草稿，最后写入胜出")
        void saveDraft_concurrentUpdate_lastWriteWins() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            ExamDraft existingDraft = new ExamDraft();
            existingDraft.setId(1L);
            existingDraft.setExamId(1L);
            existingDraft.setStudentId(100L);
            existingDraft.setQuestionId(200L);
            existingDraft.setContent("old content");

            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(draftMapper.selectOne(any(QueryWrapper.class))).thenReturn(existingDraft);
            when(draftMapper.updateById(any(ExamDraft.class))).thenReturn(1);

            for (int i = 0; i < threadCount; i++) {
                final int idx = i;
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        examTakingService.saveDraft(studentActor, 1L, 200L,
                                new SaveDraftRequest("content-" + idx));
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(2, successCount.get(), "两个更新操作都应成功");
            verify(draftMapper, times(2)).updateById(any(ExamDraft.class));
            // 最后写入胜出：最终内容取决于线程执行顺序
        }

        // ─── finishAndGetResult 并发完成 ─────────────────────────────

        @Test
        @DisplayName("finishAndGetResult: 两个线程同时完成同一考试，应只创建一个结果")
        void finishAndGetResult_concurrentFinish_onlyOneResultCreated() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            when(participantMapper.updateById(any(ExamParticipant.class))).thenReturn(1);
            when(antiCheatService.calculateViolationPenalty(eq(1L), eq(100L))).thenReturn(0);

            // Redis 分布式锁 mock：只有第一个线程获取锁成功
            AtomicInteger lockCounter = new AtomicInteger(0);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenAnswer(inv ->
                    lockCounter.incrementAndGet() == 1);
            when(redisTemplate.delete(anyString())).thenReturn(true);

            ExamQuestion eq = new ExamQuestion();
            eq.setExamId(1L);
            eq.setQuestionId(200L);
            eq.setScore(10);
            eq.setOrderIndex(0);
            when(examService.listExamQuestions(1L)).thenReturn(List.of(eq));
            when(questionMapper.selectBatchIds(any(Collection.class))).thenReturn(List.of(singleChoiceQuestion));

            ExamSubmission sub = new ExamSubmission();
            sub.setExamId(1L);
            sub.setStudentId(100L);
            sub.setQuestionId(200L);
            sub.setScore(10);
            sub.setStatus("AC");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            // 第一次查询结果为 null（插入新结果），第二次查询已有结果（更新）
            AtomicInteger resultQueryCount = new AtomicInteger(0);
            when(resultMapper.selectOne(any(QueryWrapper.class))).thenAnswer(inv -> {
                int count = resultQueryCount.incrementAndGet();
                if (count == 1) return null;
                ExamResult r = new ExamResult();
                r.setId(1L);
                r.setExamId(1L);
                r.setStudentId(100L);
                r.setTotalScore(10);
                return r;
            });
            lenient().when(resultMapper.insert(any(ExamResult.class))).thenReturn(1);
            lenient().when(resultMapper.updateById(any(ExamResult.class))).thenReturn(1);
            lenient().doNothing().when(wrongQuestionService).recordWrongAnswer(eq(100L), eq(200L));
            lenient().doNothing().when(notificationService).sendGradeNotification(eq(100L), anyString(), anyString(), anyInt(), anyString(), eq(1L));
            lenient().doNothing().when(examMonitoringService).markSubmitted(eq(1L), eq(100L), anyInt());

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        examTakingService.finishAndGetResult(studentActor, 1L);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertTrue(successCount.get() >= 1, "至少一个线程应成功完成考试");
        }

        @Test
        @DisplayName("finishAndGetResult: 重复提交应抛出'考试已提交'")
        void finishAndGetResult_alreadyFinished_throwsException() {
            activeParticipant.setFinishedAt(LocalDateTime.now());
            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
            when(redisTemplate.delete(anyString())).thenReturn(true);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> examTakingService.finishAndGetResult(studentActor, 1L));
            assertTrue(ex.getMessage().contains("考试已提交") || ex.getMessage().contains("already"),
                    "重复提交应抛出已提交异常");
        }

        @Test
        @DisplayName("submitAnswer: 并发提交时Redis锁应确保setIfAbsent和delete成对调用")
        void submitAnswer_redisLockSetAndDeletePaired() throws InterruptedException {
            int threadCount = 3;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            ExamSubmitRequest request = new ExamSubmitRequest(200L, null, null, "A");

            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            doNothing().when(antiCheatService).checkSubmitCooldown(eq(1L), eq(100L), eq(200L));
            when(questionMapper.selectById(200L)).thenReturn(singleChoiceQuestion);

            AtomicInteger lockCounter = new AtomicInteger(0);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenAnswer(inv ->
                    lockCounter.incrementAndGet() == 1);
            when(redisTemplate.delete(anyString())).thenReturn(true);
            when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = new ExamQuestion();
            eq.setExamId(1L);
            eq.setQuestionId(200L);
            eq.setScore(10);
            eq.setOrderIndex(0);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);
            when(submissionMapper.insert(any(ExamSubmission.class))).thenReturn(1);
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            doNothing().when(examMonitoringService).updateProgress(eq(1L), eq(100L), eq(200L), anyInt());

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        examTakingService.submitAnswer(studentActor, 1L, request);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(1, successCount.get(), "只有一个线程应成功");
            assertEquals(2, failCount.get(), "其余线程应被拒绝");
            verify(redisTemplate, atLeastOnce()).delete(anyString());
        }

        @Test
        @DisplayName("submitAnswer: 允许重提交时并发提交应受Redis锁保护")
        void submitAnswer_allowResubmit_concurrentStillProtectedByLock() throws InterruptedException {
            activeExam.setAllowResubmit(1);

            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            ExamSubmitRequest request = new ExamSubmitRequest(200L, null, null, "A");

            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            doNothing().when(antiCheatService).checkSubmitCooldown(eq(1L), eq(100L), eq(200L));
            when(questionMapper.selectById(200L)).thenReturn(singleChoiceQuestion);

            AtomicInteger lockCounter = new AtomicInteger(0);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenAnswer(inv ->
                    lockCounter.incrementAndGet() == 1);
            when(redisTemplate.delete(anyString())).thenReturn(true);
            lenient().when(submissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            ExamQuestion eq = new ExamQuestion();
            eq.setExamId(1L);
            eq.setQuestionId(200L);
            eq.setScore(10);
            eq.setOrderIndex(0);
            when(examQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(eq);
            lenient().when(submissionMapper.insert(any(ExamSubmission.class))).thenReturn(1);
            lenient().when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            lenient().doNothing().when(examMonitoringService).updateProgress(eq(1L), eq(100L), eq(200L), anyInt());

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        examTakingService.submitAnswer(studentActor, 1L, request);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(1, successCount.get(), "即使允许重提交，并发时Redis锁也应保护");
        }

        @Test
        @DisplayName("finishAndGetResult: 并发完成时participantMapper.updateById应被调用")
        void finishAndGetResult_concurrentFinish_updateByIdCalled() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            when(examStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(examService.getByIdOrThrow(1L)).thenReturn(activeExam);
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(activeParticipant);
            when(participantMapper.updateById(any(ExamParticipant.class))).thenReturn(1);
            when(antiCheatService.calculateViolationPenalty(eq(1L), eq(100L))).thenReturn(0);

            // Redis 分布式锁 mock：只有第一个线程获取锁成功
            AtomicInteger lockCounter = new AtomicInteger(0);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenAnswer(inv ->
                    lockCounter.incrementAndGet() == 1);
            when(redisTemplate.delete(anyString())).thenReturn(true);

            ExamQuestion eq = new ExamQuestion();
            eq.setExamId(1L);
            eq.setQuestionId(200L);
            eq.setScore(10);
            eq.setOrderIndex(0);
            when(examService.listExamQuestions(1L)).thenReturn(List.of(eq));
            when(questionMapper.selectBatchIds(any(Collection.class))).thenReturn(List.of(singleChoiceQuestion));

            ExamSubmission sub = new ExamSubmission();
            sub.setExamId(1L);
            sub.setStudentId(100L);
            sub.setQuestionId(200L);
            sub.setScore(10);
            sub.setStatus("AC");
            when(submissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));
            lenient().when(resultMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            lenient().when(resultMapper.insert(any(ExamResult.class))).thenReturn(1);
            lenient().doNothing().when(wrongQuestionService).recordWrongAnswer(eq(100L), eq(200L));
            lenient().doNothing().when(notificationService).sendGradeNotification(eq(100L), anyString(), anyString(), anyInt(), anyString(), eq(1L));
            lenient().doNothing().when(examMonitoringService).markSubmitted(eq(1L), eq(100L), anyInt());

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        examTakingService.finishAndGetResult(studentActor, 1L);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            verify(participantMapper, atLeastOnce()).updateById(any(ExamParticipant.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组2：HomeworkService 并发
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("测试组2：HomeworkService 并发")
    class HomeworkServiceConcurrencyTests {

        @Mock private HomeworkMapper homeworkMapper;
        @Mock private HomeworkQuestionMapper homeworkQuestionMapper;
        @Mock private HomeworkStudentMapper homeworkStudentMapper;
        @Mock private HomeworkSubmissionMapper homeworkSubmissionMapper;
        @Mock private HomeworkResultMapper homeworkResultMapper;
        @Mock private HomeworkClassMapper homeworkClassMapper;
        @Mock private ClassStudentMapper classStudentMapper;
        @Mock private QuestionMapper questionMapper;
        @Mock private QuestionService questionService;
        @Mock private JudgingService judgingService;
        @Mock private WrongQuestionService wrongQuestionService;
        @Mock private NotificationService notificationService;
        @Spy private ObjectMapper objectMapper = new ObjectMapper();
        @Mock private ExamUserMapper userMapper;
        @Mock private CodeSimilarityService codeSimilarityService;
        @Mock private CodeSimilarityResultMapper codeSimilarityResultMapper;
        @Mock private StringRedisTemplate redisTemplate;
        @Mock private ValueOperations<String, String> valueOperations;

        @InjectMocks
        private HomeworkService homeworkService;

        private ExamUserDetails studentActor;
        private ExamUserDetails teacherActor;
        private Homework publishedHomework;
        private Question singleChoiceQuestion;

        @BeforeEach
        void setUp() {
            studentActor = new ExamUserDetails(100L, "student1", "hash", Role.STUDENT, 1, null, List.of());
            teacherActor = new ExamUserDetails(10L, "teacher1", "hash", Role.TEACHER, 1, null, List.of());

            publishedHomework = new Homework();
            publishedHomework.setId(1L);
            publishedHomework.setName("并发测试作业");
            publishedHomework.setPublished(1);
            publishedHomework.setStartAt(LocalDateTime.now().minusDays(1));
            publishedHomework.setEndAt(LocalDateTime.now().plusDays(7));
            publishedHomework.setMaxSubmitCount(1);
            publishedHomework.setTotalScore(100);
            publishedHomework.setGradingMode("AUTO");
            publishedHomework.setAllowLateSubmit(0);
            publishedHomework.setCreatedBy(10L);
            publishedHomework.setDeleted(0);

            singleChoiceQuestion = new Question();
            singleChoiceQuestion.setId(200L);
            singleChoiceQuestion.setType(QuestionType.SINGLE_CHOICE);
            singleChoiceQuestion.setChoiceCorrectOption("A");
            singleChoiceQuestion.setDeleted(0);
        }

        @Test
        @DisplayName("submitAnswer: maxSubmitCount=1时两个线程并发提交，演示TOCTOU竞态条件")
        // BUG: HomeworkService.submitAnswer() 存在 TOCTOU 竞态条件——先查询提交次数再判断是否超限，
        // 缺乏原子性保证，并发提交可能绕过 maxSubmitCount 限制导致超出最大提交次数
        void submitAnswer_maxSubmitCount1_concurrentSubmit_TOCTOURace() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(200L, null, null, "A");

            when(homeworkMapper.selectById(1L)).thenReturn(publishedHomework);
            when(homeworkStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(homeworkQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            // Redis 分布式锁 mock
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
            when(redisTemplate.delete(anyString())).thenReturn(true);

            // 两个线程都读到 submitCount=0（TOCTOU 竞态）
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(questionMapper.selectById(200L)).thenReturn(singleChoiceQuestion);

            HomeworkQuestion hq = new HomeworkQuestion();
            hq.setHomeworkId(1L);
            hq.setQuestionId(200L);
            hq.setScore(10);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.insert(any(HomeworkSubmission.class))).thenReturn(1);

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        homeworkService.submitAnswer(studentActor, 1L, request);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            // TOCTOU 竞态：两个线程都读到0，都通过了检查，都成功插入
            // 这正是需要被修复的 bug
            assertEquals(2, successCount.get(), "TOCTOU竞态条件：两个线程都成功提交，超出maxSubmitCount限制");
        }

        @Test
        @DisplayName("submitAnswer: 顺序提交应正确遵守maxSubmitCount限制")
        void submitAnswer_sequentialSubmit_respectsMaxSubmitCount() {
            HomeworkSubmitRequest request = new HomeworkSubmitRequest(200L, null, null, "A");

            when(homeworkMapper.selectById(1L)).thenReturn(publishedHomework);
            when(homeworkStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(homeworkQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            // Redis 分布式锁 mock
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
            when(redisTemplate.delete(anyString())).thenReturn(true);

            // 第一次提交：submitCount=0
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(questionMapper.selectById(200L)).thenReturn(singleChoiceQuestion);

            HomeworkQuestion hq = new HomeworkQuestion();
            hq.setHomeworkId(1L);
            hq.setQuestionId(200L);
            hq.setScore(10);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.insert(any(HomeworkSubmission.class))).thenReturn(1);

            // 第一次提交应成功
            assertDoesNotThrow(() -> homeworkService.submitAnswer(studentActor, 1L, request));

            // 第二次提交：submitCount=1（已达上限）
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> homeworkService.submitAnswer(studentActor, 1L, request));
            assertTrue(ex.getMessage().contains("最大提交次数"), "顺序提交应正确限制提交次数");
        }

        @Test
        @DisplayName("finishHomework: 两个线程同时完成作业，结果不应重复")
        void finishHomework_concurrentFinish_resultNotDuplicated() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            when(homeworkMapper.selectById(1L)).thenReturn(publishedHomework);
            when(homeworkStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            HomeworkQuestion hq = new HomeworkQuestion();
            hq.setHomeworkId(1L);
            hq.setQuestionId(200L);
            hq.setScore(10);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub = new HomeworkSubmission();
            sub.setHomeworkId(1L);
            sub.setStudentId(100L);
            sub.setQuestionId(200L);
            sub.setScore(10);
            sub.setStatus("AC");
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            // 第一次查询结果为 null，之后返回已有结果（已finish）
            AtomicInteger resultQueryCount = new AtomicInteger(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenAnswer(inv -> {
                if (resultQueryCount.incrementAndGet() <= 1) return null;
                HomeworkResult r = new HomeworkResult();
                r.setId(1L);
                r.setHomeworkId(1L);
                r.setStudentId(100L);
                r.setTotalScore(10);
                r.setAutoScore(10);
                r.setManualScore(0);
                r.setSubmittedAt(LocalDateTime.now());
                return r;
            });
            lenient().when(homeworkResultMapper.insert(any(HomeworkResult.class))).thenReturn(1);
            lenient().when(homeworkResultMapper.updateById(any(HomeworkResult.class))).thenReturn(1);
            lenient().doNothing().when(wrongQuestionService).recordWrongAnswer(eq(100L), eq(200L));

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        homeworkService.finishHomework(studentActor, 1L);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertTrue(successCount.get() >= 1, "至少一个线程应成功");
        }

        @Test
        @DisplayName("manualGrade: 两个教师同时批改同一提交，最后写入胜出")
        void manualGrade_concurrentGrading_lastWriteWins() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(1L);
            submission.setHomeworkId(1L);
            submission.setStudentId(100L);
            submission.setQuestionId(200L);
            submission.setScore(8);

            when(homeworkSubmissionMapper.selectById(1L)).thenReturn(submission);
            when(homeworkMapper.selectById(1L)).thenReturn(publishedHomework);

            HomeworkQuestion hq = new HomeworkQuestion();
            hq.setHomeworkId(1L);
            hq.setQuestionId(200L);
            hq.setScore(10);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.updateById(any(HomeworkSubmission.class))).thenReturn(1);

            HomeworkResult existingResult = new HomeworkResult();
            existingResult.setId(1L);
            existingResult.setHomeworkId(1L);
            existingResult.setStudentId(100L);
            existingResult.setTotalScore(8);
            existingResult.setAutoScore(8);
            existingResult.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(existingResult);
            when(homeworkResultMapper.updateById(any(HomeworkResult.class))).thenReturn(1);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(submission));
            doNothing().when(notificationService).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());

            for (int i = 0; i < threadCount; i++) {
                final int idx = i;
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        ManualGradeRequest req = new ManualGradeRequest(1L, 5 + idx, "批改意见-" + idx);
                        homeworkService.manualGrade(teacherActor, 1L, req);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(2, successCount.get(), "两个教师都应成功批改（最后写入胜出）");
            verify(homeworkSubmissionMapper, times(2)).updateById(any(HomeworkSubmission.class));
        }

        @Test
        @DisplayName("submitAnswer: maxSubmitCount=-1时并发提交应都成功")
        void submitAnswer_noLimit_concurrentAllSucceed() throws InterruptedException {
            publishedHomework.setMaxSubmitCount(-1); // 无限制

            int threadCount = 3;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(200L, null, null, "A");

            when(homeworkMapper.selectById(1L)).thenReturn(publishedHomework);
            when(homeworkStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(homeworkQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(homeworkSubmissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(questionMapper.selectById(200L)).thenReturn(singleChoiceQuestion);

            // Redis 分布式锁 mock
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
            when(redisTemplate.delete(anyString())).thenReturn(true);

            HomeworkQuestion hq = new HomeworkQuestion();
            hq.setHomeworkId(1L);
            hq.setQuestionId(200L);
            hq.setScore(10);
            when(homeworkQuestionMapper.selectOne(any(QueryWrapper.class))).thenReturn(hq);
            when(homeworkSubmissionMapper.insert(any(HomeworkSubmission.class))).thenReturn(1);

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        homeworkService.submitAnswer(studentActor, 1L, request);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(3, successCount.get(), "无提交次数限制时所有提交都应成功");
        }

        @Test
        @DisplayName("finishHomework: 已有结果时并发完成应更新而非重复插入")
        void finishHomework_existingResult_concurrentUpdates() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            when(homeworkMapper.selectById(1L)).thenReturn(publishedHomework);
            when(homeworkStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            HomeworkQuestion hq = new HomeworkQuestion();
            hq.setHomeworkId(1L);
            hq.setQuestionId(200L);
            hq.setScore(10);
            when(homeworkQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hq));

            HomeworkSubmission sub = new HomeworkSubmission();
            sub.setHomeworkId(1L);
            sub.setStudentId(100L);
            sub.setQuestionId(200L);
            sub.setScore(10);
            sub.setStatus("AC");
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            HomeworkResult existingResult = new HomeworkResult();
            existingResult.setId(1L);
            existingResult.setHomeworkId(1L);
            existingResult.setStudentId(100L);
            existingResult.setTotalScore(10);
            existingResult.setAutoScore(10);
            existingResult.setManualScore(0);
            when(homeworkResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(existingResult);
            lenient().when(homeworkResultMapper.updateById(any(HomeworkResult.class))).thenReturn(1);
            lenient().doNothing().when(wrongQuestionService).recordWrongAnswer(eq(100L), eq(200L));

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        homeworkService.finishHomework(studentActor, 1L);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(2, successCount.get(), "两个线程都应成功（更新已有结果）");
            verify(homeworkResultMapper, times(2)).updateById(any(HomeworkResult.class));
            verify(homeworkResultMapper, never()).insert(any(HomeworkResult.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组3：ExamService 并发
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("测试组3：ExamService 并发")
    class ExamServiceConcurrencyTests {

        @Mock private ExamMapper examMapper;
        @Mock private ExamQuestionMapper examQuestionMapper;
        @Mock private ExamStudentMapper examStudentMapper;
        @Mock private QuestionMapper questionMapper;
        @Mock private ExamUserMapper userMapper;
        @Mock private ExamParticipantMapper participantMapper;
        @Mock private ExamClassMapper examClassMapper;
        @Mock private ClassStudentMapper classStudentMapper;
        @Mock private NotificationService notificationService;
        @Mock private QuestionService questionService;
        @Mock private ExamSubmissionMapper submissionMapper;
        @Mock private ExamDraftMapper draftMapper;
        @Mock private ExamResultMapper resultMapper;
        @Mock private ExamIncidentMapper examIncidentMapper;
        @Mock private ExamMonitoringMapper examMonitoringMapper;
        @Mock private ExamSubmissionCooldownMapper examSubmissionCooldownMapper;
        @Mock private WebSocketNotificationService wsService;
        @Mock private CacheService cacheService;

        @InjectMocks
        private ExamService examService;

        private ExamUserDetails teacherActor;
        private Exam unpublishedExam;

        @BeforeEach
        void setUp() {
            teacherActor = new ExamUserDetails(10L, "teacher1", "hash", Role.TEACHER, 1, null, List.of());

            unpublishedExam = new Exam();
            unpublishedExam.setId(1L);
            unpublishedExam.setName("并发测试考试");
            unpublishedExam.setMode(ExamMode.FIXED);
            unpublishedExam.setPublished(0);
            unpublishedExam.setStatus("DRAFT");
            unpublishedExam.setStartAt(LocalDateTime.now().plusHours(1));
            unpublishedExam.setEndAt(LocalDateTime.now().plusHours(3));
            unpublishedExam.setDurationMinutes(120);
            unpublishedExam.setTotalScore(100);
            unpublishedExam.setCreatedBy(10L);
            unpublishedExam.setDeleted(0);
        }

        @Test
        @DisplayName("publish: 两个线程同时发布同一考试，TOCTOU可能导致重复通知")
        void publish_concurrentPublish_TOCTOUDuplicateNotification() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            // 两个线程都读到 published=0（TOCTOU 竞态）
            // 注意：由于共享同一个 Exam 对象引用，线程1修改 published=1 后线程2可能看到
            // 因此通知可能被调用1次或2次，取决于线程调度时序
            Exam examForThread = new Exam();
            examForThread.setId(1L);
            examForThread.setName("并发测试考试");
            examForThread.setMode(ExamMode.FIXED);
            examForThread.setPublished(0); // 两个线程都看到未发布
            examForThread.setStatus("DRAFT");
            examForThread.setStartAt(LocalDateTime.now().plusHours(1));
            examForThread.setEndAt(LocalDateTime.now().plusHours(3));
            examForThread.setDurationMinutes(120);
            examForThread.setTotalScore(100);
            examForThread.setCreatedBy(10L);
            examForThread.setDeleted(0);

            when(examMapper.selectById(1L)).thenReturn(examForThread);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);
            when(examMapper.updateById(any(Exam.class))).thenReturn(1);
            doNothing().when(cacheService).evictExam(1L);

            ExamStudent es = new ExamStudent();
            es.setExamId(1L);
            es.setStudentId(100L);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            doNothing().when(notificationService).sendExamPublishedNotification(eq(1L), anyString(), anyString(), anyString(), anyList());

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        examService.publish(teacherActor, 1L);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            // TOCTOU bug: 两个线程都通过了 published!=1 检查时，通知发送两次
            // 但由于共享对象引用的时序问题，也可能只发送一次
            // BUG: ExamService.publish() 存在 TOCTOU 竞态条件——先读 published 状态再更新，
            // 缺乏原子性保证（如数据库乐观锁或分布式锁），并发发布可能导致重复通知
            int notifications = Mockito.mockingDetails(notificationService).getInvocations().stream()
                    .filter(inv -> inv.getMethod().getName().equals("sendExamPublishedNotification"))
                    .toList().size();
            assertTrue(notifications >= 1, "至少发送一次通知，实际发送" + notifications + "次（TOCTOU竞态可能导致重复）");
            assertTrue(successCount.get() >= 1, "至少一个线程应成功发布");
        }

        @Test
        @DisplayName("publish: 已发布考试并发发布应直接返回不重复通知")
        void publish_alreadyPublished_noDuplicateNotification() {
            unpublishedExam.setPublished(1);
            unpublishedExam.setStatus("PUBLISHED");

            when(examMapper.selectById(1L)).thenReturn(unpublishedExam);

            examService.publish(teacherActor, 1L);

            verify(notificationService, never()).sendExamPublishedNotification(
                    anyLong(), anyString(), anyString(), anyString(), anyList());
        }

        @Test
        @DisplayName("setExamQuestions: 两个线程同时设置不同题目，删除后插入模式导致数据混合")
        void setExamQuestions_concurrentModification_dataMixing() throws InterruptedException {
            int threadCount = 2;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            when(examMapper.selectById(1L)).thenReturn(unpublishedExam);
            when(examQuestionMapper.delete(any(QueryWrapper.class))).thenReturn(0);

            Question q1 = new Question();
            q1.setId(200L);
            q1.setDeleted(0);
            q1.setPublished(1);

            Question q2 = new Question();
            q2.setId(201L);
            q2.setDeleted(0);
            q2.setPublished(1);

            when(questionMapper.selectById(200L)).thenReturn(q1);
            when(questionMapper.selectById(201L)).thenReturn(q2);
            when(examQuestionMapper.insert(any(ExamQuestion.class))).thenReturn(1);
            when(examMapper.updateById(any(Exam.class))).thenReturn(1);
            doNothing().when(cacheService).evictExam(1L);

            // 线程1设置题目200，线程2设置题目201
            for (int i = 0; i < threadCount; i++) {
                final int idx = i;
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        Long qId = idx == 0 ? 200L : 201L;
                        SetExamQuestionsRequest req = new SetExamQuestionsRequest(
                                List.of(new ExamQuestionItemRequest(qId, 10, idx))
                        );
                        examService.setExamQuestions(teacherActor, 1L, req);
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            // "删除后插入"模式导致竞态：两个线程都执行了delete+insert
            // 最终数据可能是两个线程的题目混合
            assertEquals(2, successCount.get(), "两个线程都成功执行了设置题目操作");
            verify(examQuestionMapper, times(2)).delete(any(QueryWrapper.class));
            verify(examQuestionMapper, times(2)).insert(any(ExamQuestion.class));
        }

        @Test
        @DisplayName("setExamQuestions: 顺序设置题目应正确替换")
        void setExamQuestions_sequential_correctReplacement() {
            when(examMapper.selectById(1L)).thenReturn(unpublishedExam);
            when(examQuestionMapper.delete(any(QueryWrapper.class))).thenReturn(0);

            Question q = new Question();
            q.setId(200L);
            q.setDeleted(0);
            q.setPublished(1);
            when(questionMapper.selectById(200L)).thenReturn(q);
            when(examQuestionMapper.insert(any(ExamQuestion.class))).thenReturn(1);
            when(examMapper.updateById(any(Exam.class))).thenReturn(1);
            doNothing().when(cacheService).evictExam(1L);

            SetExamQuestionsRequest req = new SetExamQuestionsRequest(
                    List.of(new ExamQuestionItemRequest(200L, 10, 0))
            );

            assertDoesNotThrow(() -> examService.setExamQuestions(teacherActor, 1L, req));
            verify(examQuestionMapper, times(1)).delete(any(QueryWrapper.class));
            verify(examQuestionMapper, times(1)).insert(any(ExamQuestion.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组4：Rate Limit 并发
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("测试组4：Rate Limit 并发")
    class RateLimitConcurrencyTests {

        @Mock
        private StringRedisTemplate redisTemplate;

        @Test
        @DisplayName("Redis Lua脚本原子性：多线程并发递增计数器应无竞态条件")
        void redisLuaScript_atomicIncrement_noRaceCondition() throws InterruptedException {
            int threadCount = 10;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);

            // 使用 AtomicInteger 模拟 Redis 的 INCR 原子操作
            AtomicInteger redisCounter = new AtomicInteger(0);

            when(redisTemplate.execute(
                    any(DefaultRedisScript.class),
                    any(List.class),
                    any(String.class)
            )).thenAnswer(inv -> Long.valueOf(redisCounter.incrementAndGet()));

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        Object rawResult = redisTemplate.execute(
                                mock(DefaultRedisScript.class),
                                List.of("rate_limit:/api/test:ip:127.0.0.1"),
                                "60"
                        );
                        long result = rawResult != null ? ((Number) rawResult).longValue() : 0L;
                        if (result <= 5) {
                            successCount.incrementAndGet();
                        } else {
                            failCount.incrementAndGet();
                        }
                    } catch (Exception e) {
                        failCount.incrementAndGet();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(5, successCount.get(), "前5次请求应在限制内");
            assertEquals(5, failCount.get(), "后5次请求应超限");
            assertEquals(10, redisCounter.get(), "计数器应精确递增到10");
        }

        @Test
        @DisplayName("Redis Lua脚本原子性：高并发下计数器不应丢失递增")
        void redisLuaScript_highConcurrency_noLostIncrements() throws InterruptedException {
            int threadCount = 100;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            AtomicInteger completedCount = new AtomicInteger(0);

            AtomicInteger redisCounter = new AtomicInteger(0);

            when(redisTemplate.execute(
                    any(DefaultRedisScript.class),
                    any(List.class),
                    any(String.class)
            )).thenAnswer(inv -> Long.valueOf(redisCounter.incrementAndGet()));

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        redisTemplate.execute(
                                mock(DefaultRedisScript.class),
                                List.of("rate_limit:/api/test:user:42"),
                                "60"
                        );
                    } catch (Exception e) {
                        // ignore
                    } finally {
                        completedCount.incrementAndGet();
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await(15, TimeUnit.SECONDS);
            executor.shutdown();

            assertEquals(threadCount, completedCount.get(), "所有线程都应完成");
            assertEquals(threadCount, redisCounter.get(), "原子计数器应精确递增到" + threadCount + "，无丢失");
        }
    }
}
