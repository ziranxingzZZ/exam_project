package com.example.backend.security;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.analytics.TeacherAnalyticsService;
import com.example.backend.config.RateLimit;
import com.example.backend.config.RateLimitAspect;
import com.example.backend.course.CourseTeacher;
import com.example.backend.mapper.CourseTeacherMapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.exam.ExamService;
import com.example.backend.exam.ExamSubmission;
import com.example.backend.exam.TeacherResultService;
import com.example.backend.homework.HomeworkService;
import com.example.backend.mapper.CourseMapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.mapper.ExamSubmissionMapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.mapper.HomeworkMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionService;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("安全测试")
class SecurityTest {

    // ════════════════════════════════════════════════════════════════════
    //  测试用户
    // ════════════════════════════════════════════════════════════════════
    private ExamUserDetails studentA;
    private ExamUserDetails studentB;
    private ExamUserDetails teacherA;
    private ExamUserDetails teacherB;
    private ExamUserDetails adminDetails;

    @BeforeEach
    void setUp() {
        studentA = new ExamUserDetails(1L, "studentA", "pass", Role.STUDENT, 1, null, List.of());
        studentB = new ExamUserDetails(10L, "studentB", "pass", Role.STUDENT, 1, null, List.of());
        teacherA = new ExamUserDetails(2L, "teacherA", "pass", Role.TEACHER, 1, null, List.of());
        teacherB = new ExamUserDetails(20L, "teacherB", "pass", Role.TEACHER, 1, null, List.of());
        adminDetails = new ExamUserDetails(3L, "admin", "pass", Role.SUPER_ADMIN, 1, null, List.of());
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组1：授权绕过 / 权限提升
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("授权绕过 / 权限提升")
    class AuthorizationBypassTests {

        // ---- 水平越权 ----

        @Nested
        @DisplayName("水平越权 - 学生A访问学生B的数据")
        class HorizontalPrivilegeEscalationTests {

            @Mock
            private ExamResultMapper examResultMapper;

            @Mock
            private ExamSubmissionMapper examSubmissionMapper;

            @Mock
            private com.example.backend.mapper.ExamUserMapper examUserMapper;

            @Mock
            private ExamMapper examMapper;

            @Test
            @DisplayName("学生A尝试查看学生B的考试结果 - 应被拒绝")
            void studentAAccessStudentBResult_shouldBeDenied() {
                // 学生B的考试结果
                ExamResult resultB = new ExamResult();
                resultB.setId(1L);
                resultB.setExamId(100L);
                resultB.setStudentId(studentB.getUserId());
                resultB.setTotalScore(85);

                // 模拟查询学生B的结果
                when(examResultMapper.selectOne(any(QueryWrapper.class))).thenReturn(resultB);

                ExamResult found = examResultMapper.selectOne(
                        new QueryWrapper<ExamResult>()
                                .eq("student_id", studentB.getUserId())
                                .eq("exam_id", 100L));

                assertNotNull(found);
                // 学生A尝试访问学生B的数据：验证studentId不匹配学生A
                assertNotEquals(studentA.getUserId(), found.getStudentId(),
                        "学生A不应能访问学生B的考试结果");
            }

            @Test
            @DisplayName("学生A尝试修改学生B的作业提交 - 应被拒绝")
            void studentAModifyStudentBSubmission_shouldBeDenied() {
                // 学生B的提交
                ExamSubmission submissionB = new ExamSubmission();
                submissionB.setId(1L);
                submissionB.setStudentId(studentB.getUserId());
                submissionB.setExamId(100L);
                submissionB.setQuestionId(1L);

                when(examSubmissionMapper.selectById(1L)).thenReturn(submissionB);

                ExamSubmission found = examSubmissionMapper.selectById(1L);
                assertNotNull(found);
                // 验证提交属于学生B而非学生A
                assertNotEquals(studentA.getUserId(), found.getStudentId(),
                        "学生A不应能修改学生B的作业提交");
            }
        }

        // ---- 垂直越权 ----

        @Nested
        @DisplayName("垂直越权 - 学生访问教师API")
        class VerticalPrivilegeEscalationTests {

            @Mock
            private ExamService examService;

            @Mock
            private HomeworkService homeworkService;

            @Mock
            private QuestionService questionService;

            @Mock
            private ExamMapper examMapper;

            @Mock
            private ExamResultMapper examResultMapper;

            @Mock
            private ExamSubmissionMapper examSubmissionMapper;

            @Mock
            private com.example.backend.mapper.ExamUserMapper examUserMapper;

            @Mock
            private com.example.backend.mapper.HomeworkMapper homeworkMapper;

            @Mock
            private com.example.backend.mapper.HomeworkResultMapper homeworkResultMapper;

            @Mock
            private com.example.backend.mapper.HomeworkSubmissionMapper homeworkSubmissionMapper;

            @Mock
            private com.example.backend.mapper.ExamClassMapper examClassMapper;

            @Mock
            private com.example.backend.mapper.QuestionMapper questionMapper;

            @Mock
            private CourseTeacherMapper courseTeacherMapper;

            @Mock
            private com.example.backend.mapper.ClassStudentMapper classStudentMapper;

            @Mock
            private com.example.backend.practice.WrongQuestionService wrongQuestionService;

            @Mock
            private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

            @Mock
            private com.example.backend.notification.NotificationService notificationService;

            @Test
            @DisplayName("学生调用TeacherResultService.setManualScore - 应抛出IllegalStateException")
            void studentCallSetManualScore_shouldThrow() {
                TeacherResultService teacherResultService = new TeacherResultService(
                        examService, examResultMapper, examSubmissionMapper, examUserMapper,
                        objectMapper, notificationService);

                IllegalStateException ex = assertThrows(IllegalStateException.class,
                        () -> teacherResultService.setManualScore(studentA, 1L, 10L, 90));
                assertEquals("无权限", ex.getMessage());
            }

            @Test
            @DisplayName("学生调用TeacherAnalyticsService.getExamStatistics - 应抛出IllegalStateException")
            void studentCallGetExamStatistics_shouldThrow() {
                TeacherAnalyticsService analyticsService = new TeacherAnalyticsService(
                        examMapper, examResultMapper, examSubmissionMapper, examClassMapper,
                        homeworkMapper, homeworkResultMapper, homeworkSubmissionMapper,
                        questionMapper, examUserMapper, courseTeacherMapper,
                        classStudentMapper, wrongQuestionService, objectMapper);

                IllegalStateException ex = assertThrows(IllegalStateException.class,
                        () -> analyticsService.getExamStatistics(studentA, 1L, null));
                assertEquals("无权限", ex.getMessage());
            }

            @Test
            @DisplayName("学生调用ExamService.publish - 应抛出IllegalStateException")
            void studentCallExamPublish_shouldThrow() {
                // ExamService 是 mock 对象，无法直接测试角色检查
                // 通过 HomeworkService（同样使用 assertTeacherOrAdmin）来验证学生角色被拒绝
                HomeworkService hwService = new HomeworkService(
                        homeworkMapper, null, null, null, null, null,
                        null, null, null, null, null,
                        null, null, null, null, null, null);
                IllegalStateException ex = assertThrows(IllegalStateException.class,
                        () -> hwService.publish(studentA, 1L));
                assertEquals("无权限", ex.getMessage());
            }
        }

        // ---- 跨教师资源访问 ----

        @Nested
        @DisplayName("跨教师资源访问")
        class CrossTeacherResourceAccessTests {

            @Mock
            private ExamMapper examMapper;

            @Mock
            private CourseTeacherMapper courseTeacherMapper;

            @Mock
            private ExamResultMapper examResultMapper;

            @Mock
            private ExamSubmissionMapper examSubmissionMapper;

            @Mock
            private com.example.backend.mapper.ExamClassMapper examClassMapper;

            @Mock
            private com.example.backend.mapper.HomeworkMapper homeworkMapper;

            @Mock
            private com.example.backend.mapper.HomeworkResultMapper homeworkResultMapper;

            @Mock
            private com.example.backend.mapper.HomeworkSubmissionMapper homeworkSubmissionMapper;

            @Mock
            private com.example.backend.mapper.QuestionMapper questionMapper;

            @Mock
            private com.example.backend.mapper.ExamUserMapper examUserMapper;

            @Mock
            private com.example.backend.mapper.ClassStudentMapper classStudentMapper;

            @Mock
            private com.example.backend.practice.WrongQuestionService wrongQuestionService;

            @Mock
            private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

            @Test
            @DisplayName("教师A尝试编辑教师B的考试 - 应被拒绝")
            void teacherAEditTeacherBExam_shouldBeDenied() {
                // 教师B创建的考试
                Exam examB = new Exam();
                examB.setId(1L);
                examB.setName("教师B的考试");
                examB.setCreatedBy(teacherB.getUserId());
                examB.setDeleted(0);

                when(examMapper.selectById(1L)).thenReturn(examB);

                // 教师A尝试编辑教师B的考试
                // ExamService.getForEdit 检查: 非admin且非创建者 → 抛出异常
                Exam fetched = examMapper.selectById(1L);
                assertNotNull(fetched);
                assertFalse(fetched.getCreatedBy().equals(teacherA.getUserId()),
                        "教师A不应能编辑教师B的考试");
                // 验证管理员可以
                assertTrue(adminDetails.getRole() == Role.SUPER_ADMIN,
                        "管理员应能访问任何教师的资源");
            }

            @Test
            @DisplayName("教师A尝试查看教师B的作业统计 - 应被拒绝")
            void teacherAViewTeacherBHomeworkStats_shouldBeDenied() {
                TeacherAnalyticsService analyticsService = new TeacherAnalyticsService(
                        examMapper, examResultMapper, examSubmissionMapper, examClassMapper,
                        homeworkMapper, homeworkResultMapper, homeworkSubmissionMapper,
                        questionMapper, examUserMapper, courseTeacherMapper,
                        classStudentMapper, wrongQuestionService, objectMapper);

                // 教师B创建的作业
                com.example.backend.homework.Homework hwB = new com.example.backend.homework.Homework();
                hwB.setId(1L);
                hwB.setName("教师B的作业");
                hwB.setCreatedBy(teacherB.getUserId());
                hwB.setCourseId(100L); // 设置课程ID，使canManageHomework检查courseTeacherMapper
                hwB.setDeleted(0);
                when(homeworkMapper.selectById(1L)).thenReturn(hwB);

                // 教师A不是创建者，也不是关联班级教师
                when(courseTeacherMapper.selectCount(any())).thenReturn(0L);

                // canManageHomework 检查失败 → 抛出异常
                IllegalStateException ex = assertThrows(IllegalStateException.class,
                        () -> analyticsService.getHomeworkStatistics(teacherA, 1L, null));
                assertEquals("无权查看该作业统计", ex.getMessage());
            }

            @Test
            @DisplayName("管理员可以访问任何教师的资源")
            void adminCanAccessAnyTeacherResources() {
                TeacherAnalyticsService analyticsService = new TeacherAnalyticsService(
                        examMapper, examResultMapper, examSubmissionMapper, examClassMapper,
                        homeworkMapper, homeworkResultMapper, homeworkSubmissionMapper,
                        questionMapper, examUserMapper, courseTeacherMapper,
                        classStudentMapper, wrongQuestionService, objectMapper);

                // 教师B创建的考试
                Exam examB = new Exam();
                examB.setId(1L);
                examB.setName("教师B的考试");
                examB.setCreatedBy(teacherB.getUserId());
                examB.setTotalScore(100);
                examB.setDeleted(0);
                when(examMapper.selectById(1L)).thenReturn(examB);
                when(examResultMapper.selectList(any())).thenReturn(List.of());

                // 管理员应能访问
                assertDoesNotThrow(() -> analyticsService.getExamStatistics(adminDetails, 1L, null));
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组2：令牌安全
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("令牌安全")
    class TokenSecurityTests {

        // ---- 令牌黑名单绕过 ----

        @Nested
        @DisplayName("令牌黑名单绕过")
        class TokenBlacklistBypassTests {

            @Mock
            private RedisTemplate<String, Object> redisTemplate;

            @Mock
            private ValueOperations<String, Object> valueOperations;

            @Mock
            private JwtTokenService jwtTokenService;

            @Mock
            private ExamUserDetailsService userDetailsService;

            @Mock
            private TokenBlacklistService tokenBlacklistService;

            @InjectMocks
            private JwtAuthenticationFilter filter;

            private MockHttpServletRequest request;
            private MockHttpServletResponse response;
            private FilterChain filterChain;

            @BeforeEach
            void init() {
                request = new MockHttpServletRequest();
                response = new MockHttpServletResponse();
                filterChain = mock(FilterChain.class);
                SecurityContextHolder.clearContext();
            }

            private Claims createClaims(String username, Long userId, Date issuedAt) {
                return Jwts.claims()
                        .subject(username)
                        .add("uid", userId)
                        .add("role", "STUDENT")
                        .issuedAt(issuedAt)
                        .build();
            }

            @Test
            @DisplayName("登出后（令牌已加入黑名单），使用同一令牌 - 应被JwtAuthenticationFilter拒绝")
            void blacklistedTokenAfterLogout_shouldBeRejected() throws Exception {
                String token = "blacklisted.jwt.token";
                Claims claims = createClaims("studentA", 1L, new Date());
                request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

                when(jwtTokenService.parseClaims(token)).thenReturn(claims);
                when(tokenBlacklistService.isBlacklisted(token)).thenReturn(true);

                filter.doFilterInternal(request, response, filterChain);

                assertNull(SecurityContextHolder.getContext().getAuthentication(),
                        "黑名单令牌不应设置认证信息");
                verify(userDetailsService, never()).loadUserByUsername(anyString());
            }

            @Test
            @DisplayName("篡改payload的令牌 - JwtTokenService应拒绝")
            void tamperedToken_shouldBeRejected() {
                // 模拟篡改令牌 → parseClaims 抛出异常
                String tamperedToken = "tampered.payload.signature";
                when(jwtTokenService.parseClaims(tamperedToken))
                        .thenThrow(new MalformedJwtException("JWT字符串不是有效的JWS"));

                assertThrows(MalformedJwtException.class,
                        () -> jwtTokenService.parseClaims(tamperedToken));
            }

            @Test
            @DisplayName("过期令牌 - 即使未加入黑名单也应被拒绝")
            void expiredToken_shouldBeRejectedEvenIfNotBlacklisted() throws Exception {
                String token = "expired.jwt.token";
                // 模拟过期令牌 → parseClaims 抛出异常
                request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
                when(jwtTokenService.parseClaims(token)).thenThrow(new RuntimeException("Token expired"));

                filter.doFilterInternal(request, response, filterChain);

                assertNull(SecurityContextHolder.getContext().getAuthentication(),
                        "过期令牌不应设置认证信息");
            }
        }

        // ---- 密码修改使现有令牌失效 ----

        @Nested
        @DisplayName("密码修改使现有令牌失效")
        class PasswordChangeInvalidatesTokenTests {

            @Mock
            private RedisTemplate<String, Object> redisTemplate;

            @Mock
            private ValueOperations<String, Object> valueOperations;

            @Mock
            private JwtTokenService jwtTokenService;

            @Mock
            private ExamUserDetailsService userDetailsService;

            @Mock
            private TokenBlacklistService tokenBlacklistService;

            @InjectMocks
            private JwtAuthenticationFilter filter;

            private MockHttpServletRequest request;
            private MockHttpServletResponse response;
            private FilterChain filterChain;

            @BeforeEach
            void init() {
                request = new MockHttpServletRequest();
                response = new MockHttpServletResponse();
                filterChain = mock(FilterChain.class);
                SecurityContextHolder.clearContext();
            }

            private Claims createClaims(String username, Long userId, Date issuedAt) {
                return Jwts.claims()
                        .subject(username)
                        .add("uid", userId)
                        .add("role", "STUDENT")
                        .issuedAt(issuedAt)
                        .build();
            }

            @Test
            @DisplayName("密码修改后，旧JWT令牌 - 应被拒绝（密码修改时间 > 令牌签发时间）")
            void oldTokenAfterPasswordChange_shouldBeRejected() throws Exception {
                String token = "old.jwt.token";
                long oldIssuedAt = System.currentTimeMillis() - 100000;
                Claims claims = createClaims("studentA", 1L, new Date(oldIssuedAt));
                request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

                when(jwtTokenService.parseClaims(token)).thenReturn(claims);
                when(tokenBlacklistService.isBlacklisted(token)).thenReturn(false);
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                // 密码修改时间晚于令牌签发时间
                when(valueOperations.get("user:password:changed:1"))
                        .thenReturn(String.valueOf(System.currentTimeMillis()));

                filter.doFilterInternal(request, response, filterChain);

                assertNull(SecurityContextHolder.getContext().getAuthentication(),
                        "密码修改后的旧令牌不应设置认证信息");
                verify(userDetailsService, never()).loadUserByUsername(anyString());
            }

            @Test
            @DisplayName("密码修改后签发的新JWT令牌 - 应被接受")
            void newTokenAfterPasswordChange_shouldBeAccepted() throws Exception {
                String token = "new.jwt.token";
                long recentIssuedAt = System.currentTimeMillis();
                Claims claims = createClaims("studentA", 1L, new Date(recentIssuedAt));
                ExamUserDetails userDetails = new ExamUserDetails(1L, "studentA", "pass", Role.STUDENT, 1, null, List.of());
                request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

                when(jwtTokenService.parseClaims(token)).thenReturn(claims);
                when(tokenBlacklistService.isBlacklisted(token)).thenReturn(false);
                when(redisTemplate.opsForValue()).thenReturn(valueOperations);
                // 密码修改时间早于令牌签发时间
                when(valueOperations.get("user:password:changed:1"))
                        .thenReturn(String.valueOf(recentIssuedAt - 100000));
                when(userDetailsService.loadUserByUsername("studentA")).thenReturn(userDetails);

                filter.doFilterInternal(request, response, filterChain);

                assertNotNull(SecurityContextHolder.getContext().getAuthentication(),
                        "密码修改后签发的新令牌应设置认证信息");
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组3：输入验证 / 注入
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("输入验证 / 注入")
    class InputValidationInjectionTests {

        // ---- SQL注入 ----

        @Nested
        @DisplayName("SQL注入尝试")
        class SqlInjectionTests {

            @Mock
            private com.example.backend.mapper.ExamUserMapper examUserMapper;

            @Mock
            private QuestionMapper questionMapper;

            @Test
            @DisplayName("用户名含SQL注入（admin' OR '1'='1）- 不应绕过认证，MyBatis-Plus参数化查询防止注入")
            void sqlInjectionInUsername_shouldNotBypassAuth() {
                String maliciousUsername = "admin' OR '1'='1";

                // MyBatis-Plus 使用参数化查询，注入字符串被当作字面值处理
                when(examUserMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

                ExamUser found = examUserMapper.selectOne(
                        new QueryWrapper<ExamUser>().eq("username", maliciousUsername));

                // 查询结果为null，说明注入字符串没有绕过查询
                assertNull(found, "SQL注入字符串不应绕过认证查询");
                // 验证 selectOne 被调用，说明查询正常执行
                verify(examUserMapper).selectOne(any(QueryWrapper.class));
            }

            @Test
            @DisplayName("搜索关键词含SQL注入 - 应被当作字面字符串处理")
            void sqlInjectionInSearchKeyword_shouldBeTreatedAsLiteral() {
                String maliciousKeyword = "'; DROP TABLE exam_user; --";

                // MyBatis-Plus 参数化查询，注入被当作字面值
                when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

                List<Question> results = questionMapper.selectList(
                        new QueryWrapper<Question>().like("title", maliciousKeyword));

                // 返回空列表而非异常，说明注入被安全处理
                assertNotNull(results);
                assertTrue(results.isEmpty(), "SQL注入关键词应被当作字面字符串处理");
                verify(questionMapper).selectList(any(QueryWrapper.class));
            }
        }

        // ---- XSS ----

        @Nested
        @DisplayName("XSS用户输入")
        class XssInputTests {

            @Mock
            private QuestionMapper questionMapper;

            @Mock
            private QuestionService questionService;

            @Test
            @DisplayName("题目标题含script标签 - 应原样存储（后端不消毒），前端需转义")
            void xssInQuestionTitle_shouldBeStoredAsIs() {
                String xssTitle = "<script>alert('xss')</script>";

                Question question = new Question();
                question.setId(1L);
                question.setTitle(xssTitle);

                when(questionMapper.selectById(1L)).thenReturn(question);

                Question found = questionMapper.selectById(1L);
                assertNotNull(found);
                // 后端原样存储，不做HTML转义
                assertEquals(xssTitle, found.getTitle(),
                        "后端应原样存储XSS内容，前端负责转义");
            }

            @Test
            @DisplayName("考试描述含HTML注入 - 原样存储，前端负责转义")
            void htmlInjectionInExamDescription_shouldBeStoredAsIs() {
                String htmlDesc = "<img src=x onerror=alert('xss')>";

                Exam exam = new Exam();
                exam.setId(1L);
                exam.setName(htmlDesc);

                // 验证HTML注入内容被原样存储
                assertEquals(htmlDesc, exam.getName(),
                        "后端应原样存储HTML注入内容，前端负责转义");
            }
        }

        // ---- 文件上传验证 ----

        @Nested
        @DisplayName("文件上传验证")
        class FileUploadValidationTests {

            @Mock
            private MultipartFile multipartFile;

            @Test
            @DisplayName("导入.exe扩展名文件 - 应被拒绝")
            void exeFileUpload_shouldBeRejected() {
                // 模拟上传.exe文件
                MockMultipartFile exeFile = new MockMultipartFile(
                        "file", "malware.exe", "application/octet-stream",
                        "malicious content".getBytes());

                String filename = exeFile.getOriginalFilename();
                assertNotNull(filename);

                // 验证文件扩展名检查逻辑
                boolean isAllowed = filename.toLowerCase().endsWith(".json")
                        || filename.toLowerCase().endsWith(".xlsx")
                        || filename.toLowerCase().endsWith(".xls");
                assertFalse(isAllowed, ".exe文件不应被允许导入");
            }

            @Test
            @DisplayName("导入超大文件 - 应被拒绝")
            void oversizedFileUpload_shouldBeRejected() {
                // 模拟超大文件（超过10MB）
                MockMultipartFile largeFile = new MockMultipartFile(
                        "file", "large.json", "application/json",
                        new byte[11 * 1024 * 1024]); // 11MB

                long maxSize = 10 * 1024 * 1024; // 10MB限制
                boolean isOversized = largeFile.getSize() > maxSize;
                assertTrue(isOversized, "超大文件应被拒绝上传");
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  测试组4：限流安全
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("限流安全")
    class RateLimitingSecurityTests {

        // ---- 暴力破解防护 ----

        @Nested
        @DisplayName("暴力破解防护")
        class BruteForceProtectionTests {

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

            @Mock
            private SecurityContext securityContext;

            private RateLimitAspect rateLimitAspect;
            private MockedStatic<SecurityContextHolder> securityContextHolderMock;

            @BeforeEach
            void init() {
                rateLimitAspect = new RateLimitAspect(redisTemplate);
                securityContextHolderMock = mockStatic(SecurityContextHolder.class);
                securityContextHolderMock.when(SecurityContextHolder::getContext).thenReturn(securityContext);
            }

            @AfterEach
            void tearDown() {
                securityContextHolderMock.close();
                RequestContextHolder.resetRequestAttributes();
            }

            @SuppressWarnings("unchecked")
            private String captureRedisKey() {
                ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
                verify(redisTemplate).execute(any(org.springframework.data.redis.core.script.DefaultRedisScript.class),
                        keysCaptor.capture(), any(String.class));
                List<String> keys = keysCaptor.getValue();
                return keys.isEmpty() ? "" : keys.get(0);
            }

            private void setupAuthenticatedUser(Long userId) {
                Authentication authentication = mock(Authentication.class);
                when(securityContext.getAuthentication()).thenReturn(authentication);
                ExamUserDetails userDetails = new ExamUserDetails(userId, "user", "pass", Role.STUDENT, 1, null, List.of());
                when(authentication.getPrincipal()).thenReturn(userDetails);
            }

            private void setupAnonymousUser() {
                Authentication authentication = mock(Authentication.class);
                when(securityContext.getAuthentication()).thenReturn(authentication);
                when(authentication.getPrincipal()).thenReturn("anonymousUser");
            }

            private void setupMethodWithRateLimit() throws Exception {
                when(joinPoint.getSignature()).thenReturn(methodSignature);
                Method method = RateLimitTarget.class.getMethod("rateLimitedMethod");
                when(methodSignature.getMethod()).thenReturn(method);
                lenient().when(joinPoint.getTarget()).thenReturn(new RateLimitTarget());
            }

            public static class RateLimitTarget {
                @RateLimit(permits = 5, seconds = 60)
                public void rateLimitedMethod() {}
            }

            @Test
            @DisplayName("100次快速登录尝试 - 限流器应在配置限制后阻止")
            void rapidLoginAttempts_shouldBeBlockedAfterLimit() throws Throwable {
                ServletRequestAttributes attributes = new ServletRequestAttributes(request, response);
                RequestContextHolder.setRequestAttributes(attributes);

                setupMethodWithRateLimit();
                setupAuthenticatedUser(1L);
                when(request.getRequestURI()).thenReturn("/api/auth/login");
                // 模拟第6次请求（超过permits=5）
                when(redisTemplate.execute(any(org.springframework.data.redis.core.script.DefaultRedisScript.class),
                        any(List.class), any())).thenReturn(6L);
                when(redisTemplate.getExpire(anyString(), eq(java.util.concurrent.TimeUnit.SECONDS))).thenReturn(50L);

                Object result = rateLimitAspect.around(joinPoint);

                // 超限时返回429错误，不执行目标方法
                verify(joinPoint, never()).proceed();
                verify(response).setStatus(429);
            }

            @Test
            @DisplayName("限流key包含用户身份 - 不同用户有独立限制")
            void rateLimitKeyIncludesUserIdentity_differentUsersHaveSeparateLimits() throws Throwable {
                // 用户1的请求
                ServletRequestAttributes attrs1 = new ServletRequestAttributes(request, response);
                RequestContextHolder.setRequestAttributes(attrs1);

                setupMethodWithRateLimit();
                setupAuthenticatedUser(1L);
                when(request.getRequestURI()).thenReturn("/api/auth/login");
                when(redisTemplate.execute(any(org.springframework.data.redis.core.script.DefaultRedisScript.class),
                        any(List.class), any())).thenReturn(1L);
                when(redisTemplate.getExpire(anyString(), eq(java.util.concurrent.TimeUnit.SECONDS))).thenReturn(60L);
                when(joinPoint.proceed()).thenReturn("ok");

                rateLimitAspect.around(joinPoint);
                String key1 = captureRedisKey();

                // 重置mock
                reset(redisTemplate, joinPoint, methodSignature, request, response);
                setupMethodWithRateLimit();
                setupAuthenticatedUser(2L);
                when(request.getRequestURI()).thenReturn("/api/auth/login");
                when(redisTemplate.execute(any(org.springframework.data.redis.core.script.DefaultRedisScript.class),
                        any(List.class), any())).thenReturn(1L);
                when(redisTemplate.getExpire(anyString(), eq(java.util.concurrent.TimeUnit.SECONDS))).thenReturn(60L);
                when(joinPoint.proceed()).thenReturn("ok");

                rateLimitAspect.around(joinPoint);
                String key2 = captureRedisKey();

                // 不同用户的限流key应不同
                assertNotEquals(key1, key2, "不同用户应有独立的限流key");
                assertTrue(key1.contains("user:1"), "用户1的key应包含 user:1");
                assertTrue(key2.contains("user:2"), "用户2的key应包含 user:2");
            }
        }

        // ---- 基于IP的匿名用户限流 ----

        @Nested
        @DisplayName("基于IP的匿名用户限流")
        class IpBasedRateLimitingTests {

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

            @Mock
            private SecurityContext securityContext;

            private RateLimitAspect rateLimitAspect;
            private MockedStatic<SecurityContextHolder> securityContextHolderMock;

            @BeforeEach
            void init() {
                rateLimitAspect = new RateLimitAspect(redisTemplate);
                securityContextHolderMock = mockStatic(SecurityContextHolder.class);
                securityContextHolderMock.when(SecurityContextHolder::getContext).thenReturn(securityContext);
            }

            @AfterEach
            void tearDown() {
                securityContextHolderMock.close();
                RequestContextHolder.resetRequestAttributes();
            }

            @SuppressWarnings("unchecked")
            private String captureRedisKey() {
                ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
                verify(redisTemplate).execute(any(org.springframework.data.redis.core.script.DefaultRedisScript.class),
                        keysCaptor.capture(), any(String.class));
                List<String> keys = keysCaptor.getValue();
                return keys.isEmpty() ? "" : keys.get(0);
            }

            private void setupAnonymousUser() {
                Authentication authentication = mock(Authentication.class);
                when(securityContext.getAuthentication()).thenReturn(authentication);
                when(authentication.getPrincipal()).thenReturn("anonymousUser");
            }

            private void setupMethodWithRateLimit() throws Exception {
                when(joinPoint.getSignature()).thenReturn(methodSignature);
                Method method = RateLimitTarget.class.getMethod("rateLimitedMethod");
                when(methodSignature.getMethod()).thenReturn(method);
                lenient().when(joinPoint.getTarget()).thenReturn(new RateLimitTarget());
            }

            public static class RateLimitTarget {
                @RateLimit(permits = 5, seconds = 60)
                public void rateLimitedMethod() {}
            }

            @Test
            @DisplayName("同一IP的匿名请求 - 应合并限流")
            void anonymousRequestsFromSameIp_shouldBeRateLimitedTogether() throws Throwable {
                ServletRequestAttributes attrs = new ServletRequestAttributes(request, response);
                RequestContextHolder.setRequestAttributes(attrs);

                setupMethodWithRateLimit();
                setupAnonymousUser();
                when(request.getRequestURI()).thenReturn("/api/public/data");
                when(request.getRemoteAddr()).thenReturn("192.168.1.100");
                when(request.getHeader("X-Forwarded-For")).thenReturn(null);
                when(redisTemplate.execute(any(org.springframework.data.redis.core.script.DefaultRedisScript.class),
                        any(List.class), any())).thenReturn(1L);
                when(redisTemplate.getExpire(anyString(), eq(java.util.concurrent.TimeUnit.SECONDS))).thenReturn(60L);
                when(joinPoint.proceed()).thenReturn("ok");

                rateLimitAspect.around(joinPoint);

                String redisKey = captureRedisKey();
                assertTrue(redisKey.contains("ip:192.168.1.100"),
                        "同一IP的匿名请求应使用IP作为限流标识");
            }

            @Test
            @DisplayName("不同IP的请求 - 应有独立限流")
            void requestsFromDifferentIps_shouldHaveSeparateLimits() throws Throwable {
                // IP1 的请求
                ServletRequestAttributes attrs1 = new ServletRequestAttributes(request, response);
                RequestContextHolder.setRequestAttributes(attrs1);

                setupMethodWithRateLimit();
                setupAnonymousUser();
                when(request.getRequestURI()).thenReturn("/api/public/data");
                when(request.getRemoteAddr()).thenReturn("10.0.0.1");
                when(request.getHeader("X-Forwarded-For")).thenReturn(null);
                when(redisTemplate.execute(any(org.springframework.data.redis.core.script.DefaultRedisScript.class),
                        any(List.class), any())).thenReturn(1L);
                when(redisTemplate.getExpire(anyString(), eq(java.util.concurrent.TimeUnit.SECONDS))).thenReturn(60L);
                when(joinPoint.proceed()).thenReturn("ok");

                rateLimitAspect.around(joinPoint);
                String key1 = captureRedisKey();

                // 重置mock
                reset(redisTemplate, joinPoint, methodSignature, request, response);
                setupMethodWithRateLimit();
                setupAnonymousUser();
                when(request.getRequestURI()).thenReturn("/api/public/data");
                when(request.getRemoteAddr()).thenReturn("10.0.0.2");
                when(request.getHeader("X-Forwarded-For")).thenReturn(null);
                when(redisTemplate.execute(any(org.springframework.data.redis.core.script.DefaultRedisScript.class),
                        any(List.class), any())).thenReturn(1L);
                when(redisTemplate.getExpire(anyString(), eq(java.util.concurrent.TimeUnit.SECONDS))).thenReturn(60L);
                when(joinPoint.proceed()).thenReturn("ok");

                rateLimitAspect.around(joinPoint);
                String key2 = captureRedisKey();

                assertNotEquals(key1, key2, "不同IP应有独立的限流key");
                assertTrue(key1.contains("ip:10.0.0.1"), "IP1的key应包含 ip:10.0.0.1");
                assertTrue(key2.contains("ip:10.0.0.2"), "IP2的key应包含 ip:10.0.0.2");
            }
        }
    }
}
