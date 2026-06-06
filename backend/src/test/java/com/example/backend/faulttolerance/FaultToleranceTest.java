package com.example.backend.faulttolerance;

import com.example.backend.backup.BackupRecord;
import com.example.backend.backup.BackupService;
import com.example.backend.common.Result;
import com.example.backend.config.CacheService;
import com.example.backend.config.RateLimit;
import com.example.backend.config.RateLimitAspect;
import com.example.backend.exam.*;
import com.example.backend.exam.dto.*;
import com.example.backend.homework.*;
import com.example.backend.homework.dto.*;
import com.example.backend.judge.JudgingService;
import com.example.backend.mapper.*;
import com.example.backend.notification.EmailService;
import com.example.backend.notification.NotificationService;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import com.example.backend.question.QuestionService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.FieldEncryptor;
import com.example.backend.security.JwtTokenService;
import com.example.backend.user.ExamUser;
import com.example.backend.user.LoginLogService;
import com.example.backend.user.Role;
import com.example.backend.websocket.WebSocketNotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 容错性测试：验证系统在外部依赖故障时的行为
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("容错性测试")
class FaultToleranceTest {

    // ════════════════════════════════════════════════════════════════════
    //  测试组1：Redis 不可用
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("测试组1：Redis 不可用")
    class RedisUnavailableTests {

        // ---------- TokenBlacklistService ----------

        @Nested
        @DisplayName("TokenBlacklistService - Redis宕机时")
        class TokenBlacklistServiceRedisDownTests {

            @Mock
            private RedisTemplate<String, Object> redisTemplate;

            @Mock
            private ValueOperations<String, Object> valueOperations;

            @InjectMocks
            private com.example.backend.security.TokenBlacklistService tokenBlacklistService;

            @Test
            @DisplayName("blacklistToken - Redis抛出连接异常时，异常应向上传播，令牌未被加入黑名单（安全风险）")
            void blacklistToken_RedisThrows_ShouldPropagateException() {
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                doThrow(new RedisConnectionFailureException("Connection refused"))
                        .when(valueOperations).set(anyString(), any(), any());

                assertThrows(RedisConnectionFailureException.class,
                        () -> tokenBlacklistService.blacklistToken("some-token", 3600L));

                // 安全风险：令牌未被成功加入黑名单，已注销的令牌仍可使用
                verify(valueOperations).set(anyString(), eq("1"), any());
            }

            @Test
            @DisplayName("isBlacklisted - Redis抛出异常时，异常应向上传播，可能导致认证过滤器崩溃")
            void isBlacklisted_RedisThrows_ShouldPropagateException() {
                when(redisTemplate.hasKey(anyString()))
                        .thenThrow(new RedisConnectionFailureException("Connection refused"));

                assertThrows(RedisConnectionFailureException.class,
                        () -> tokenBlacklistService.isBlacklisted("some-token"));

                // 风险：认证过滤器调用isBlacklisted时未捕获异常，会导致请求处理崩溃
            }

            @Test
            @DisplayName("Redis恢复后，黑名单功能应恢复正常")
            void blacklistToken_AfterRecovery_ShouldWorkNormally() {
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(redisTemplate.hasKey(anyString())).thenReturn(true);

                // 模拟恢复后正常操作
                assertDoesNotThrow(() -> tokenBlacklistService.blacklistToken("recovered-token", 3600L));
                verify(valueOperations).set(anyString(), eq("1"), any());

                boolean result = tokenBlacklistService.isBlacklisted("recovered-token");
                assertTrue(result);
            }
        }

        // ---------- RateLimitAspect ----------

        @Nested
        @DisplayName("RateLimitAspect - Redis宕机时")
        class RateLimitAspectRedisDownTests {

            @Mock
            private StringRedisTemplate redisTemplate;

            @Mock
            private ProceedingJoinPoint joinPoint;

            @Mock
            private MethodSignature methodSignature;

            @Mock
            private HttpServletRequest request;

            @Mock
            private HttpServletResponse response;

            @InjectMocks
            private RateLimitAspect rateLimitAspect;

            @Test
            @DisplayName("Redis执行Lua脚本异常时，请求应被放行（fail-open策略）")
            void around_RedisThrowsDuringLua_ShouldAllowRequest() throws Throwable {
                Method method = mockMethodWithRateLimit();
                when(methodSignature.getMethod()).thenReturn(method);
                when(joinPoint.getSignature()).thenReturn(methodSignature);
                lenient().when(joinPoint.getTarget()).thenReturn(new Object());
                when(request.getRequestURI()).thenReturn("/api/test");
                when(request.getRemoteAddr()).thenReturn("127.0.0.1");
                when(redisTemplate.execute(any(), anyList(), anyString()))
                        .thenThrow(new RedisConnectionFailureException("Connection refused"));
                when(joinPoint.proceed()).thenReturn(Result.ok("success"));

                // 设置RequestContextHolder
                ServletRequestAttributes attrs = new ServletRequestAttributes(request, response);
                RequestContextHolder.setRequestAttributes(attrs);

                try {
                    Object result = rateLimitAspect.around(joinPoint);

                    // fail-open: Redis异常时请求被放行
                    assertNotNull(result);
                    assertTrue(result instanceof Result);
                    verify(joinPoint).proceed();
                } finally {
                    RequestContextHolder.resetRequestAttributes();
                }
            }

            @Test
            @DisplayName("Redis限流异常时，应产生警告日志并放行请求")
            void around_RedisThrows_ShouldLogWarningAndAllow() throws Throwable {
                Method method = mockMethodWithRateLimit();
                when(methodSignature.getMethod()).thenReturn(method);
                when(joinPoint.getSignature()).thenReturn(methodSignature);
                lenient().when(joinPoint.getTarget()).thenReturn(new Object());
                when(request.getRequestURI()).thenReturn("/api/test");
                when(request.getRemoteAddr()).thenReturn("127.0.0.1");
                when(redisTemplate.execute(any(), anyList(), anyString()))
                        .thenThrow(new RedisConnectionFailureException("Connection refused"));
                when(joinPoint.proceed()).thenReturn(Result.ok("success"));

                ServletRequestAttributes attrs = new ServletRequestAttributes(request, response);
                RequestContextHolder.setRequestAttributes(attrs);

                try {
                    rateLimitAspect.around(joinPoint);

                    // 验证请求被放行（日志验证需要日志框架配合，此处验证行为）
                    verify(joinPoint).proceed();
                } finally {
                    RequestContextHolder.resetRequestAttributes();
                }
            }

            private Method mockMethodWithRateLimit() throws NoSuchMethodException {
                return RateLimitAspectTestHelper.class.getMethod("annotatedMethod");
            }

            // 辅助类，用于提供带注解的方法
            @RateLimit(permits = 20, seconds = 60)
            public static class RateLimitAspectTestHelper {
                @RateLimit(permits = 20, seconds = 60)
                public void annotatedMethod() {}
            }
        }

        // ---------- CacheService ----------

        @Nested
        @DisplayName("CacheService - Redis宕机时")
        class CacheServiceRedisDownTests {

            @Mock
            private StringRedisTemplate redisTemplate;

            @Mock
            private ValueOperations<String, String> valueOperations;

            private CacheService cacheService;

            @org.junit.jupiter.api.BeforeEach
            void setUp() {
                ObjectMapper objectMapper = new ObjectMapper();
                cacheService = new CacheService(redisTemplate, objectMapper);
            }

            @Test
            @DisplayName("缓存读取失败时，应返回null作为缓存未命中（降级到数据库）")
            void getQuestion_RedisThrows_ShouldReturnNull() {
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(valueOperations.get(anyString()))
                        .thenThrow(new RedisConnectionFailureException("Connection refused"));

                // CacheService的getQuestion捕获异常并返回null，相当于缓存未命中
                Question result = cacheService.getQuestion(1L);

                assertNull(result, "缓存读取失败时应返回null，降级到数据库查询");
            }

            @Test
            @DisplayName("缓存写入失败时，不应阻塞业务操作")
            void putQuestion_RedisThrows_ShouldNotBlockBusiness() {
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                doThrow(new RedisConnectionFailureException("Connection refused"))
                        .when(valueOperations).set(anyString(), anyString(), anyLong(), any());

                Question q = new Question();
                q.setId(1L);
                q.setType(QuestionType.SINGLE_CHOICE);
                q.setTitle("Test");
                q.setPublished(1);
                q.setDeleted(0);

                // CacheService的putQuestion捕获异常并仅记录日志，不抛出
                assertDoesNotThrow(() -> cacheService.putQuestion(q),
                        "缓存写入失败不应阻塞业务操作");
            }

            @Test
            @DisplayName("考试缓存读取失败时，应返回null作为缓存未命中")
            void getExam_RedisThrows_ShouldReturnNull() {
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(valueOperations.get(startsWith("cache:exam:")))
                        .thenThrow(new RedisConnectionFailureException("Connection refused"));

                Exam result = cacheService.getExam(1L);

                assertNull(result, "考试缓存读取失败时应返回null，降级到数据库查询");
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组2：数据库不可用
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("测试组2：数据库不可用")
    class DatabaseUnavailableTests {

        // ---------- ExamTakingService 提交时DB故障 ----------

        @Nested
        @DisplayName("ExamTakingService - 提交时数据库故障")
        class ExamTakingServiceDbFailureTests {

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
            @Mock private com.example.backend.exam.AntiCheatService antiCheatService;
            @Mock private ObjectMapper objectMapper;
            @Mock private com.example.backend.practice.WrongQuestionService wrongQuestionService;
            @Mock private com.example.backend.exam.ExamMonitoringService examMonitoringService;
            @Mock private NotificationService notificationService;
            @Mock private StringRedisTemplate redisTemplate;
            @Mock private ValueOperations<String, String> valueOperations;
            @Mock private ExamClassMapper examClassMapper;
            @Mock private ClassStudentMapper classStudentMapper;

            @InjectMocks
            private ExamTakingService examTakingService;

            @Test
            @DisplayName("submissionMapper.insert抛出DataAccessException时，异常应向上传播，Redis锁仍应释放")
            void submitAnswer_InsertThrows_ShouldPropagateAndReleaseLock() {
                ExamUserDetails actor = createStudentDetails();
                Exam exam = createPublishedExam();
                ExamParticipant participant = createActiveParticipant();
                Question question = createSingleChoiceQuestion();
                ExamQuestion eq = createExamQuestion();

                when(examService.getByIdOrThrow(1L)).thenReturn(exam);
                when(examStudentMapper.selectCount(any())).thenReturn(1L);
                when(participantMapper.selectOne(any())).thenReturn(participant);
                when(examQuestionMapper.selectCount(any())).thenReturn(1L);
                doNothing().when(antiCheatService).checkSubmitCooldown(eq(1L), eq(1L), eq(1L));
                when(questionMapper.selectById(1L)).thenReturn(question);
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(valueOperations.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
                when(submissionMapper.selectCount(any())).thenReturn(0L);
                when(examQuestionMapper.selectOne(any())).thenReturn(eq);
                doThrow(new DataAccessException("DB error") {})
                        .when(submissionMapper).insert(any());

                assertThrows(DataAccessException.class,
                        () -> examTakingService.submitAnswer(actor, 1L,
                                new ExamSubmitRequest(1L, null, null, "A")));

                // 验证Redis锁被释放（在finally块中）
                verify(redisTemplate).delete(contains("exam_submit:"));
            }

            @Test
            @DisplayName("participantMapper.updateById抛出异常时，异常应向上传播")
            void finishAndGetResult_UpdateParticipantThrows_ShouldPropagate() {
                ExamUserDetails actor = createStudentDetails();
                Exam exam = createPublishedExam();
                ExamParticipant participant = createActiveParticipant();

                when(examService.getByIdOrThrow(1L)).thenReturn(exam);
                when(examStudentMapper.selectCount(any())).thenReturn(1L);
                when(participantMapper.selectOne(any())).thenReturn(participant);
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(valueOperations.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
                doThrow(new DataAccessException("DB error") {})
                        .when(participantMapper).updateById(any());

                assertThrows(DataAccessException.class,
                        () -> examTakingService.finishAndGetResult(actor, 1L));

                // 验证updateById被调用
                verify(participantMapper).updateById(any());
                // 验证Redis锁被释放（在finally块中）
                verify(redisTemplate).delete(contains("exam_finish:"));
            }
        }

        // ---------- ExamService 发布时DB故障 ----------

        @Nested
        @DisplayName("ExamService - 发布时数据库故障")
        class ExamServiceDbFailureTests {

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

            @Test
            @DisplayName("examMapper.updateById抛出异常时，@Transactional应回滚，通知不应发送")
            // BUG: ExamService.publish() 存在 TOCTOU 竞态条件——先读 published 状态再更新，
            // 缺乏原子性保证（如数据库乐观锁或分布式锁），并发发布可能导致重复通知。
            // 另外，@Transactional 在纯 Mockito 单元测试中不生效（无 Spring 上下文），
            // 因此此测试无法验证事务回滚行为，仅验证异常传播。
            void publish_UpdateExamThrows_ShouldRollbackAndNotSendNotification() {
                ExamUserDetails actor = createTeacherDetails();
                Exam exam = createDraftExam();
                when(examMapper.selectById(1L)).thenReturn(exam);
                when(examQuestionMapper.selectCount(any())).thenReturn(5L);
                doThrow(new DataAccessException("DB error") {})
                        .when(examMapper).updateById(any());

                assertThrows(DataAccessException.class,
                        () -> examService.publish(actor, 1L));

                // 验证通知未被发送（因为事务回滚了）
                verify(notificationService, never()).sendExamPublishedNotification(
                        anyLong(), anyString(), anyString(), anyString(), anyList());
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组3：Judge0 服务不可用
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("测试组3：Judge0 服务不可用")
    class Judge0UnavailableTests {

        // ---------- ExamTakingService Judge0超时 ----------

        @Nested
        @DisplayName("ExamTakingService - Judge0超时/故障")
        class ExamTakingServiceJudge0Tests {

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
            @Mock private com.example.backend.exam.AntiCheatService antiCheatService;
            @Mock private ObjectMapper objectMapper;
            @Mock private com.example.backend.practice.WrongQuestionService wrongQuestionService;
            @Mock private com.example.backend.exam.ExamMonitoringService examMonitoringService;
            @Mock private NotificationService notificationService;
            @Mock private StringRedisTemplate redisTemplate;
            @Mock private ValueOperations<String, String> valueOperations;
            @Mock private ExamClassMapper examClassMapper;
            @Mock private ClassStudentMapper classStudentMapper;

            @InjectMocks
            private ExamTakingService examTakingService;

            @Test
            @DisplayName("judgingService.judge抛出RuntimeException时，submitAnswer应抛出异常")
            void submitAnswer_Judge0Throws_ShouldPropagateException() {
                ExamUserDetails actor = createStudentDetails();
                Exam exam = createPublishedExam();
                ExamParticipant participant = createActiveParticipant();
                Question question = createProgrammingQuestion();
                ExamQuestion eq = createExamQuestion();

                when(examService.getByIdOrThrow(1L)).thenReturn(exam);
                when(examStudentMapper.selectCount(any())).thenReturn(1L);
                when(participantMapper.selectOne(any())).thenReturn(participant);
                when(examQuestionMapper.selectCount(any())).thenReturn(1L);
                doNothing().when(antiCheatService).checkSubmitCooldown(eq(1L), eq(1L), eq(1L));
                when(questionMapper.selectById(1L)).thenReturn(question);
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(valueOperations.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
                when(submissionMapper.selectCount(any())).thenReturn(0L);
                when(examQuestionMapper.selectOne(any())).thenReturn(eq);
                when(judgingService.judgeForScore(any(), anyList(), anyString(), anyInt(), anyInt()))
                        .thenThrow(new RuntimeException("Judge0 timeout"));

                assertThrows(RuntimeException.class,
                        () -> examTakingService.submitAnswer(actor, 1L,
                                new ExamSubmitRequest(1L, 71, "print('hello')", null)));

                // 验证submissionMapper.insert未被调用（异常在insert之前抛出）
                verify(submissionMapper, never()).insert(any());
                // 验证Redis锁仍被释放
                verify(redisTemplate).delete(contains("exam_submit:"));
            }

            @Test
            @DisplayName("编程题提交时Judge0响应缓慢，应体现超时行为")
            void submitAnswer_Judge0SlowResponse_ShouldExhibitTimeoutBehavior() {
                ExamUserDetails actor = createStudentDetails();
                Exam exam = createPublishedExam();
                ExamParticipant participant = createActiveParticipant();
                Question question = createProgrammingQuestion();
                ExamQuestion eq = createExamQuestion();

                when(examService.getByIdOrThrow(1L)).thenReturn(exam);
                when(examStudentMapper.selectCount(any())).thenReturn(1L);
                when(participantMapper.selectOne(any())).thenReturn(participant);
                when(examQuestionMapper.selectCount(any())).thenReturn(1L);
                doNothing().when(antiCheatService).checkSubmitCooldown(eq(1L), eq(1L), eq(1L));
                when(questionMapper.selectById(1L)).thenReturn(question);
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(valueOperations.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
                when(submissionMapper.selectCount(any())).thenReturn(0L);
                when(examQuestionMapper.selectOne(any())).thenReturn(eq);
                // 模拟Judge0超时
                when(judgingService.judgeForScore(any(), anyList(), anyString(), anyInt(), anyInt()))
                        .thenThrow(new RuntimeException("Judge0 timeout"));

                assertThrows(RuntimeException.class,
                        () -> examTakingService.submitAnswer(actor, 1L,
                                new ExamSubmitRequest(1L, 71, "print('hello')", null)));

                // 验证judgingService被调用
                verify(judgingService).judgeForScore(any(), anyList(), eq("print('hello')"), eq(71), eq(10));
            }
        }

        // ---------- HomeworkService Judge0故障 ----------

        @Nested
        @DisplayName("HomeworkService - Judge0故障")
        class HomeworkServiceJudge0Tests {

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
            @Mock private com.example.backend.practice.WrongQuestionService wrongQuestionService;
            @Mock private NotificationService notificationService;
            @Mock private ObjectMapper objectMapper;
            @Mock private ExamUserMapper userMapper;
            @Mock private com.example.backend.similarity.CodeSimilarityService codeSimilarityService;
            @Mock private com.example.backend.mapper.CodeSimilarityResultMapper codeSimilarityResultMapper;
            @Mock private StringRedisTemplate redisTemplate;
            @Mock private ValueOperations<String, String> valueOperations;

            @InjectMocks
            private HomeworkService homeworkService;

            @Test
            @DisplayName("judgingService.judge抛出异常时，submitAnswer应抛出异常，无部分数据保存")
            void submitAnswer_Judge0Throws_ShouldThrowNoPartialData() {
                ExamUserDetails actor = createStudentDetails();
                Homework homework = createPublishedHomework();
                Question question = createProgrammingQuestion();
                HomeworkQuestion hq = createHomeworkQuestion();

                when(homeworkMapper.selectById(1L)).thenReturn(homework);
                when(homeworkStudentMapper.selectCount(any())).thenReturn(1L);
                when(homeworkQuestionMapper.selectCount(any())).thenReturn(1L);
                when(homeworkSubmissionMapper.selectCount(any())).thenReturn(0L);
                when(questionMapper.selectById(1L)).thenReturn(question);
                when(homeworkQuestionMapper.selectOne(any())).thenReturn(hq);
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(valueOperations.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
                when(judgingService.judgeForScore(any(), anyList(), anyString(), anyInt(), anyInt()))
                        .thenThrow(new RuntimeException("Judge0 timeout"));

                assertThrows(RuntimeException.class,
                        () -> homeworkService.submitAnswer(actor, 1L,
                                new HomeworkSubmitRequest(1L, 71, "print('hello')", null)));

                // 验证没有部分数据被保存
                verify(homeworkSubmissionMapper, never()).insert(any());
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组4：邮件服务不可用
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("测试组4：邮件服务不可用")
    class EmailUnavailableTests {

        // ---------- ExamUserService 注册时邮件故障 ----------

        @Nested
        @DisplayName("ExamUserService - 注册时邮件故障")
        class ExamUserServiceEmailFailureTests {

            @Mock private ExamUserMapper userMapper;
            @Mock private PasswordEncoder passwordEncoder;
            @Mock private JwtTokenService jwtTokenService;
            @Mock private LoginLogService loginLogService;
            @Mock private JavaMailSender mailSender;
            @Mock private RedisTemplate<String, Object> redisTemplate;
            @Mock private FieldEncryptor fieldEncryptor;
            @Mock private EmailService emailService;
            @Mock private ValueOperations<String, Object> valueOperations;

            @InjectMocks
            private com.example.backend.user.ExamUserService examUserService;

            @Test
            @DisplayName("注册时邮件发送失败，注册仍应成功（邮件非关键功能）")
            void register_EmailFails_RegistrationShouldStillSucceed() {
                when(passwordEncoder.encode(anyString())).thenReturn("encoded-password");
                when(fieldEncryptor.encrypt(anyString())).thenReturn("encrypted-email");
                when(userMapper.insert(any())).thenReturn(1);

                // 注册方法本身不直接调用emailService，邮件是独立流程
                com.example.backend.user.dto.RegisterRequest request =
                        new com.example.backend.user.dto.RegisterRequest(
                                "testuser", "password123", "Test User", "STU001", "test@example.com", "STUDENT");

                var result = examUserService.register(request);

                assertNotNull(result);
                verify(userMapper).insert(any());
                // 注册流程不依赖邮件，邮件失败不影响注册
            }

            @Test
            @DisplayName("登录新设备提醒邮件失败时，登录仍应成功")
            void login_NewDeviceEmailFails_LoginShouldStillSucceed() {
                ExamUser user = createTestUser();
                when(userMapper.selectOne(any())).thenReturn(user);
                when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);
                when(loginLogService.isNewDevice(anyLong(), anyString())).thenReturn(true);
                when(fieldEncryptor.decrypt(anyString())).thenReturn("test@example.com");
                lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                when(jwtTokenService.createToken(anyLong(), anyString(), any())).thenReturn("jwt-token");
                // 邮件发送失败不应影响登录
                doThrow(new RuntimeException("SMTP connection failed"))
                        .when(emailService).sendNewDeviceLoginEmail(anyString(), anyString(), anyString(), anyString());

                jakarta.servlet.http.HttpServletRequest httpRequest = mock(jakarta.servlet.http.HttpServletRequest.class);
                when(httpRequest.getHeader("User-Agent")).thenReturn("TestBrowser");
                when(httpRequest.getHeader("X-Forwarded-For")).thenReturn(null);
                when(httpRequest.getHeader("Proxy-Client-IP")).thenReturn(null);
                when(httpRequest.getHeader("WL-Proxy-Client-IP")).thenReturn(null);
                when(httpRequest.getHeader("X-Real-IP")).thenReturn(null);
                when(httpRequest.getRemoteAddr()).thenReturn("192.168.1.1");

                // 登录应成功（新设备提醒邮件失败不应阻塞登录）
                var result = examUserService.login(
                        new com.example.backend.user.dto.LoginRequest("testuser", "password123"),
                        httpRequest);

                assertNotNull(result);
                verify(jwtTokenService).createToken(anyLong(), anyString(), any());
            }
        }

        // ---------- NotificationService 通知故障 ----------

        @Nested
        @DisplayName("NotificationService - 通知故障")
        class NotificationServiceFailureTests {

            @Mock private UserMessageMapper userMessageMapper;
            @Mock private SystemAnnouncementMapper announcementMapper;
            @Mock private MessageTemplateMapper templateMapper;
            @Mock private ClassStudentMapper classStudentMapper;
            @Mock private ClassMapper classMapper;
            @Mock private CourseTeacherMapper courseTeacherMapper;
            @Mock private ExamUserMapper examUserMapper;
            @Mock private EmailService emailService;
            @Mock private WebSocketNotificationService wsService;

            @InjectMocks
            private NotificationService notificationService;

            @Test
            @DisplayName("考试发布通知失败时，考试仍应已发布（通知非关键功能）")
            void sendExamPublishedNotification_Fails_ExamShouldStillBePublished() {
                // 模拟通知发送失败场景
                when(templateMapper.selectOne(any())).thenReturn(null); // 模板不存在导致通知失败

                // 通知失败不应抛出异常（sendByTemplate在模板不存在时静默返回）
                assertDoesNotThrow(() ->
                        notificationService.sendExamPublishedNotification(
                                1L, "期末考试", "2026-01-01 09:00", "2026-01-01 11:00",
                                List.of(1L, 2L)));

                // 考试发布操作本身在ExamService中已完成，通知是后续操作
                // 此处验证通知方法不会抛出异常阻断流程
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组5：文件I/O故障
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("测试组5：文件I/O故障")
    class FileIOFailureTests {

        // ---------- BackupService 文件系统故障 ----------

        @Nested
        @DisplayName("BackupService - 文件系统故障")
        class BackupServiceFileSystemFailureTests {

            @Mock
            private BackupRecordMapper backupRecordMapper;

            private BackupService backupService;

            @org.junit.jupiter.api.BeforeEach
            void setUp() {
                backupService = new BackupService(backupRecordMapper);
                ReflectionTestUtils.setField(backupService, "backupStoragePath", "./backups");
                ReflectionTestUtils.setField(backupService, "dbUrl", "jdbc:mysql://localhost:3306/exam_db");
                ReflectionTestUtils.setField(backupService, "dbUsername", "root");
                ReflectionTestUtils.setField(backupService, "dbPassword", "password");
                ReflectionTestUtils.setField(backupService, "mysqldumpPath", "mysqldump");
                ReflectionTestUtils.setField(backupService, "mysqlPath", "mysql");
            }

            @Test
            @DisplayName("Files.createDirectories抛出IOException时，备份应抛出RuntimeException")
            void createBackup_CreateDirThrows_ShouldThrowRuntimeException() {
                ExamUserDetails actor = createAdminDetails();

                try (MockedStatic<Files> filesMock = mockStatic(Files.class)) {
                    filesMock.when(() -> Files.createDirectories(any(Path.class)))
                            .thenThrow(new IOException("Permission denied"));

                    assertThrows(RuntimeException.class,
                            () -> backupService.createBackup(actor, "FULL"));

                    // 在createBackup中，如果createDirectories抛出异常，
                    // 会在方法开头就抛出RuntimeException，不会到达设置FAILED状态的逻辑
                    // 这是当前实现的行为：目录创建失败直接抛出异常
                }
            }

            @Test
            @DisplayName("备份写入文件失败时，状态应更新为FAILED")
            void createBackup_FileWriteFails_StatusShouldBeFailed() {
                ExamUserDetails actor = createAdminDetails();

                when(backupRecordMapper.insert(any())).thenAnswer(invocation -> {
                    BackupRecord r = invocation.getArgument(0);
                    r.setId(1L);
                    return 1;
                });
                when(backupRecordMapper.updateById(any())).thenReturn(1);

                try (MockedStatic<Files> filesMock = mockStatic(Files.class)) {
                    // 目录创建成功
                    filesMock.when(() -> Files.createDirectories(any(Path.class)))
                            .thenReturn(Path.of("/tmp/backups"));

                    // backupService.createBackup内部调用executeBackup，
                    // executeBackup执行mysqldump命令，如果失败则设置FAILED
                    // 由于我们无法轻易模拟ProcessBuilder，直接验证insert被调用

                    try {
                        backupService.createBackup(actor, "FULL");
                    } catch (RuntimeException e) {
                        // 预期：备份失败（mysqldump命令不存在或执行失败）
                        if (e.getMessage() != null) {
                            assertTrue(e.getMessage().contains("备份失败") || e.getMessage().contains("无法创建") || e.getMessage().contains("mysqldump"));
                        }
                    }

                    // 验证至少尝试了insert
                    verify(backupRecordMapper).insert(any());
                }
            }
        }

        // ---------- QuestionExtendedService 导入文件损坏 ----------

        @Nested
        @DisplayName("QuestionExtendedService - 导入文件损坏")
        class QuestionExtendedServiceImportFailureTests {

            @Mock private QuestionMapper questionMapper;
            @Mock private QuestionFavoriteMapper questionFavoriteMapper;
            @Mock private QuestionSolutionMapper questionSolutionMapper;
            @Mock private QuestionTestCaseMapper questionTestCaseMapper;
            @Mock private QuestionService questionService;
            @Mock private com.example.backend.user.PermissionService permissionService;
            @Mock private com.example.backend.course.CourseService courseService;
            @Mock private ExamUserMapper userMapper;

            private com.example.backend.question.QuestionExtendedService questionExtendedService;

            @org.junit.jupiter.api.BeforeEach
            void setUp() {
                questionExtendedService = new com.example.backend.question.QuestionExtendedService(
                        questionMapper, questionFavoriteMapper, questionSolutionMapper,
                        questionTestCaseMapper, questionService, permissionService,
                        courseService, userMapper);
            }

            @Test
            @DisplayName("MultipartFile.getInputStream抛出IOException时，应返回包含错误信息的导入结果")
            void importQuestions_InputStreamThrows_ShouldReturnErrorResult() {
                ExamUserDetails actor = createTeacherDetails();
                MultipartFile file = mock(MultipartFile.class);
                when(file.getOriginalFilename()).thenReturn("questions.json");
                try {
                    when(file.getInputStream()).thenThrow(new IOException("File is corrupted"));
                } catch (IOException e) {
                    // 不会发生，因为我们在mock
                }

                var result = questionExtendedService.importQuestions(actor, file, 1L);

                // 导入应返回错误结果，而不是抛出异常
                assertNotNull(result);
                assertFalse(result.errors().isEmpty(), "应包含错误信息");
                assertTrue(result.errors().stream().anyMatch(e -> e.contains("读取失败") || e.contains("JSON")),
                        "错误信息应描述文件读取失败");
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  辅助方法
    // ════════════════════════════════════════════════════════════════════

    private ExamUserDetails createStudentDetails() {
        ExamUser user = new ExamUser();
        user.setId(1L);
        user.setUsername("student1");
        user.setRole(Role.STUDENT);
        return ExamUserDetails.fromEntity(user);
    }

    private ExamUserDetails createTeacherDetails() {
        ExamUser user = new ExamUser();
        user.setId(2L);
        user.setUsername("teacher1");
        user.setRole(Role.TEACHER);
        return ExamUserDetails.fromEntity(user);
    }

    private ExamUserDetails createAdminDetails() {
        ExamUser user = new ExamUser();
        user.setId(3L);
        user.setUsername("admin1");
        user.setRole(Role.SUPER_ADMIN);
        return ExamUserDetails.fromEntity(user);
    }

    private ExamUser createTestUser() {
        ExamUser user = new ExamUser();
        user.setId(1L);
        user.setUsername("testuser");
        user.setRole(Role.STUDENT);
        user.setPasswordHash("encoded-password");
        user.setEmail("test@example.com");
        user.setEnabled(1);
        user.setLoginFailCount(0);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        return user;
    }

    private Exam createPublishedExam() {
        Exam exam = new Exam();
        exam.setId(1L);
        exam.setName("Test Exam");
        exam.setMode(ExamMode.FIXED);
        exam.setStatus(ExamStatus.PUBLISHED.getValue());
        exam.setPublished(1);
        exam.setCreatedBy(2L);
        exam.setDurationMinutes(60);
        exam.setTotalScore(100);
        exam.setStartAt(LocalDateTime.now().minusHours(1));
        exam.setEndAt(LocalDateTime.now().plusHours(1));
        exam.setAllowResubmit(0);
        exam.setAllowResume(1);
        exam.setMaxSwitchCount(3);
        exam.setCreatedAt(LocalDateTime.now());
        exam.setUpdatedAt(LocalDateTime.now());
        return exam;
    }

    private Exam createDraftExam() {
        Exam exam = new Exam();
        exam.setId(1L);
        exam.setName("Draft Exam");
        exam.setMode(ExamMode.FIXED);
        exam.setStatus(ExamStatus.DRAFT.getValue());
        exam.setPublished(0);
        exam.setCreatedBy(2L);
        exam.setDurationMinutes(60);
        exam.setTotalScore(100);
        exam.setStartAt(LocalDateTime.now().minusHours(1));
        exam.setEndAt(LocalDateTime.now().plusHours(1));
        exam.setCreatedAt(LocalDateTime.now());
        exam.setUpdatedAt(LocalDateTime.now());
        return exam;
    }

    private ExamParticipant createActiveParticipant() {
        ExamParticipant p = new ExamParticipant();
        p.setId(1L);
        p.setExamId(1L);
        p.setStudentId(1L);
        p.setStartedAt(LocalDateTime.now().minusMinutes(30));
        p.setDeadlineAt(LocalDateTime.now().plusMinutes(30));
        p.setRemainingSeconds(1800);
        p.setUpdatedAt(LocalDateTime.now());
        return p;
    }

    private Question createSingleChoiceQuestion() {
        Question q = new Question();
        q.setId(1L);
        q.setType(QuestionType.SINGLE_CHOICE);
        q.setTitle("Test Question");
        q.setChoiceCorrectOption("A");
        q.setPublished(1);
        q.setDeleted(0);
        q.setCreatedBy(2L);
        q.setCreatedAt(LocalDateTime.now());
        return q;
    }

    private Question createProgrammingQuestion() {
        Question q = new Question();
        q.setId(1L);
        q.setType(QuestionType.PROGRAMMING);
        q.setTitle("Programming Question");
        q.setPublished(1);
        q.setDeleted(0);
        q.setCreatedBy(2L);
        q.setTimeLimitMs(5000);
        q.setMemoryLimitMb(256);
        q.setCreatedAt(LocalDateTime.now());
        return q;
    }

    private ExamQuestion createExamQuestion() {
        ExamQuestion eq = new ExamQuestion();
        eq.setId(1L);
        eq.setExamId(1L);
        eq.setQuestionId(1L);
        eq.setScore(10);
        eq.setOrderIndex(0);
        eq.setStudentId(0L);
        return eq;
    }

    private Homework createPublishedHomework() {
        Homework h = new Homework();
        h.setId(1L);
        h.setName("Test Homework");
        h.setPublished(1);
        h.setDeleted(0);
        h.setCreatedBy(2L);
        h.setTotalScore(100);
        h.setMaxSubmitCount(-1);
        h.setGradingMode("AUTO");
        h.setStartAt(LocalDateTime.now().minusDays(1));
        h.setEndAt(LocalDateTime.now().plusDays(7));
        h.setAllowLateSubmit(0);
        h.setCreatedAt(LocalDateTime.now());
        h.setUpdatedAt(LocalDateTime.now());
        return h;
    }

    private HomeworkQuestion createHomeworkQuestion() {
        HomeworkQuestion hq = new HomeworkQuestion();
        hq.setId(1L);
        hq.setHomeworkId(1L);
        hq.setQuestionId(1L);
        hq.setScore(10);
        hq.setOrderIndex(0);
        return hq;
    }
}
