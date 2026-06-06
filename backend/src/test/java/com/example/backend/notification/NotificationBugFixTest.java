package com.example.backend.notification;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.config.SystemConfigService;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamStudent;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkStudent;
import com.example.backend.mapper.*;
import com.example.backend.security.FieldEncryptor;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.websocket.WebSocketNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("通知系统Bug修复验证测试")
class NotificationBugFixTest {

    // ════════════════════════════════════════════════════════════════════
    //  BUG-18: XSS in email templates - escapeHtml 验证
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("BUG-18: XSS转义验证")
    class XssEscapeTests {

        @Mock private JavaMailSender mailSender;
        @Mock private ExamUserMapper examUserMapper;
        @Mock private FieldEncryptor fieldEncryptor;
        @Mock private SystemConfigService systemConfigService;

        private EmailService emailService;

        @BeforeEach
        void setUp() {
            emailService = new EmailService(mailSender, examUserMapper, fieldEncryptor, systemConfigService);
            ReflectionTestUtils.setField(emailService, "mailFrom", "test@example.com");
            ReflectionTestUtils.setField(emailService, "siteName", "测试平台");
            ReflectionTestUtils.setField(emailService, "self", emailService);
        }

        private String invokeEscapeHtml(String text) throws Exception {
            Method method = EmailService.class.getDeclaredMethod("escapeHtml", String.class);
            method.setAccessible(true);
            return (String) method.invoke(emailService, text);
        }

        @Test
        @DisplayName("应转义HTML特殊字符 & < > \" '")
        void shouldEscapeHtmlSpecialChars() throws Exception {
            assertEquals("&amp;", invokeEscapeHtml("&"));
            assertEquals("&lt;", invokeEscapeHtml("<"));
            assertEquals("&gt;", invokeEscapeHtml(">"));
            assertEquals("&quot;", invokeEscapeHtml("\""));
            assertEquals("&#39;", invokeEscapeHtml("'"));
        }

        @Test
        @DisplayName("应转义包含XSS攻击向量的字符串")
        void shouldEscapeXssPayload() throws Exception {
            String xss = "<script>alert('xss')</script>";
            String escaped = invokeEscapeHtml(xss);
            assertFalse(escaped.contains("<script>"));
            assertFalse(escaped.contains("</script>"));
            assertTrue(escaped.contains("&lt;script&gt;"));
        }

        @Test
        @DisplayName("null输入应返回空字符串")
        void shouldReturnEmptyForNull() throws Exception {
            assertEquals("", invokeEscapeHtml(null));
        }

        @Test
        @DisplayName("普通文本不应被修改")
        void shouldNotModifyPlainText() throws Exception {
            assertEquals("Hello World", invokeEscapeHtml("Hello World"));
            assertEquals("张三", invokeEscapeHtml("张三"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  BUG-19: maskEmail 多@号处理
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("BUG-19: maskEmail 边界情况")
    class MaskEmailEdgeCaseTests {

        @Mock private JavaMailSender mailSender;
        @Mock private ExamUserMapper examUserMapper;
        @Mock private FieldEncryptor fieldEncryptor;
        @Mock private SystemConfigService systemConfigService;

        private EmailService emailService;

        @BeforeEach
        void setUp() {
            emailService = new EmailService(mailSender, examUserMapper, fieldEncryptor, systemConfigService);
            ReflectionTestUtils.setField(emailService, "self", emailService);
        }

        private String invokeMaskEmail(String email) throws Exception {
            Method method = EmailService.class.getDeclaredMethod("maskEmail", String.class);
            method.setAccessible(true);
            return (String) method.invoke(emailService, email);
        }

        @Test
        @DisplayName("包含多个@号的邮箱应正确处理")
        void shouldHandleMultipleAtSigns() throws Exception {
            // With split("@", 2), "user@domain@extra" -> ["user", "domain@extra"]
            String result = invokeMaskEmail("user@domain@extra");
            assertTrue(result.contains("***"));
            assertTrue(result.endsWith("@domain@extra") || result.contains("domain"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  BUG-15: assertAdmin 应抛 AccessDeniedException
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("BUG-15: assertAdmin 异常类型验证")
    class AssertAdminExceptionTypeTests {

        @Mock private UserMessageMapper userMessageMapper;
        @Mock private SystemAnnouncementMapper announcementMapper;
        @Mock private MessageTemplateMapper templateMapper;
        @Mock private ClassStudentMapper classStudentMapper;
        @Mock private ClassMapper classMapper;
        @Mock private CourseTeacherMapper courseTeacherMapper;
        @Mock private ExamUserMapper examUserMapper;
        @Mock private EmailService emailService;
        @Mock private WebSocketNotificationService webSocketNotificationService;

        private NotificationService notificationService;

        @BeforeEach
        void setUp() {
            notificationService = new NotificationService(
                    userMessageMapper, announcementMapper, templateMapper,
                    classStudentMapper, classMapper, courseTeacherMapper,
                    examUserMapper, emailService, webSocketNotificationService);
        }

        @Test
        @DisplayName("非管理员创建公告应抛AccessDeniedException而非IllegalStateException")
        void nonAdminCreateAnnouncement_shouldThrowAccessDenied() {
            ExamUserDetails teacher = new ExamUserDetails(1L, "teacher", "hash", Role.TEACHER, 1, null, List.of());

            assertThrows(AccessDeniedException.class, () ->
                    notificationService.createAnnouncement(teacher, "标题", "内容", "INFO", "ALL"));
        }

        @Test
        @DisplayName("非管理员发布公告应抛AccessDeniedException")
        void nonAdminPublishAnnouncement_shouldThrowAccessDenied() {
            ExamUserDetails teacher = new ExamUserDetails(1L, "teacher", "hash", Role.TEACHER, 1, null, List.of());

            assertThrows(AccessDeniedException.class, () ->
                    notificationService.publishAnnouncement(teacher, 1L));
        }

        @Test
        @DisplayName("非管理员删除公告应抛AccessDeniedException")
        void nonAdminDeleteAnnouncement_shouldThrowAccessDenied() {
            ExamUserDetails teacher = new ExamUserDetails(1L, "teacher", "hash", Role.TEACHER, 1, null, List.of());

            assertThrows(AccessDeniedException.class, () ->
                    notificationService.deleteAnnouncement(teacher, 1L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  BUG-23: 作业提醒应排除已提交学生
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("BUG-23: 作业提醒排除已提交学生")
    class HomeworkReminderSkipSubmittedTests {

        @Mock private ExamMapper examMapper;
        @Mock private ExamStudentMapper examStudentMapper;
        @Mock private HomeworkMapper homeworkMapper;
        @Mock private HomeworkStudentMapper homeworkStudentMapper;
        @Mock private ExamUserMapper examUserMapper;
        @Mock private NotificationService notificationService;
        @Mock private RedisTemplate<String, Object> redisTemplate;
        @Mock private ValueOperations<String, Object> valueOperations;

        @InjectMocks
        private DeadlineReminderTask task;

        @BeforeEach
        void setUp() {
            lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        }

        @Test
        @DisplayName("已提交作业的学生不应收到截止提醒")
        void submittedStudent_shouldNotReceiveReminder() {
            LocalDateTime now = LocalDateTime.now();
            Homework hw = new Homework();
            hw.setId(1L);
            hw.setName("数据结构作业");
            hw.setEndAt(now.plusHours(12));

            HomeworkStudent submitted = new HomeworkStudent();
            submitted.setHomeworkId(1L);
            submitted.setStudentId(10L);
            submitted.setSubmittedAt(now.minusHours(1)); // 已提交

            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hw));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(submitted));

            task.remindUpcomingHomework();

            verify(notificationService, never()).sendToUser(eq(10L), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("未提交作业的学生应收到截止提醒")
        void unsubmittedStudent_shouldReceiveReminder() {
            LocalDateTime now = LocalDateTime.now();
            Homework hw = new Homework();
            hw.setId(1L);
            hw.setName("数据结构作业");
            hw.setEndAt(now.plusHours(12));

            HomeworkStudent unsubmitted = new HomeworkStudent();
            unsubmitted.setHomeworkId(1L);
            unsubmitted.setStudentId(10L);
            unsubmitted.setSubmittedAt(null); // 未提交

            ExamUser user = new ExamUser();
            user.setId(10L);
            user.setUsername("student1");
            user.setRealName("张三");

            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hw));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(unsubmitted));
            when(examUserMapper.selectById(10L)).thenReturn(user);

            task.remindUpcomingHomework();

            verify(notificationService).sendToUser(eq(10L), contains("数据结构作业"), anyString(), eq("HOMEWORK"), eq("HOMEWORK"), eq(1L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  BUG-37: WebSocket通知应包含通知ID
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("BUG-37: WebSocket通知包含通知ID")
    class WebSocketNotificationIdTests {

        @Mock private UserMessageMapper userMessageMapper;
        @Mock private SystemAnnouncementMapper announcementMapper;
        @Mock private MessageTemplateMapper templateMapper;
        @Mock private ClassStudentMapper classStudentMapper;
        @Mock private ClassMapper classMapper;
        @Mock private CourseTeacherMapper courseTeacherMapper;
        @Mock private ExamUserMapper examUserMapper;
        @Mock private EmailService emailService;
        @Mock private WebSocketNotificationService webSocketNotificationService;

        private NotificationService notificationService;

        @BeforeEach
        void setUp() {
            notificationService = new NotificationService(
                    userMessageMapper, announcementMapper, templateMapper,
                    classStudentMapper, classMapper, courseTeacherMapper,
                    examUserMapper, emailService, webSocketNotificationService);
        }

        @Test
        @DisplayName("sendToUser应通过WebSocket发送通知ID")
        void sendToUser_shouldIncludeNotificationId() {
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> {
                UserMessage msg = invocation.getArgument(0);
                msg.setId(42L); // Simulate auto-generated ID
                return 1;
            });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.sendToUser(1L, "测试标题", "测试内容", "SYSTEM", null, null);

            verify(webSocketNotificationService).sendNewNotification(eq(1L), eq(42L), eq("测试标题"), eq("测试内容"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  BUG-12: 发布公告应发送通知
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("BUG-12: 发布公告发送通知验证")
    class PublishAnnouncementNotificationTests {

        @Mock private UserMessageMapper userMessageMapper;
        @Mock private SystemAnnouncementMapper announcementMapper;
        @Mock private MessageTemplateMapper templateMapper;
        @Mock private ClassStudentMapper classStudentMapper;
        @Mock private ClassMapper classMapper;
        @Mock private CourseTeacherMapper courseTeacherMapper;
        @Mock private ExamUserMapper examUserMapper;
        @Mock private EmailService emailService;
        @Mock private WebSocketNotificationService webSocketNotificationService;

        private NotificationService notificationService;

        @BeforeEach
        void setUp() {
            notificationService = new NotificationService(
                    userMessageMapper, announcementMapper, templateMapper,
                    classStudentMapper, classMapper, courseTeacherMapper,
                    examUserMapper, emailService, webSocketNotificationService);
        }

        @Test
        @DisplayName("发布公告后应向目标用户发送通知")
        void publishAnnouncement_shouldSendNotifications() {
            ExamUserDetails admin = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());

            SystemAnnouncement announcement = new SystemAnnouncement();
            announcement.setId(1L);
            announcement.setTitle("系统维护通知");
            announcement.setContent("系统将于今晚维护");
            announcement.setType("INFO");
            announcement.setTargetRole("ALL");
            announcement.setPublished(0);
            announcement.setCreatedBy(1L);
            announcement.setCreatedAt(LocalDateTime.now());

            when(announcementMapper.selectById(1L)).thenReturn(announcement);
            when(announcementMapper.updateById(any(SystemAnnouncement.class))).thenReturn(1);

            // Mock users for notification
            ExamUser user1 = new ExamUser();
            user1.setId(10L);
            ExamUser user2 = new ExamUser();
            user2.setId(20L);
            when(examUserMapper.selectList(nullable(QueryWrapper.class))).thenReturn(List.of(user1, user2));
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> {
                UserMessage msg = invocation.getArgument(0);
                msg.setId(System.nanoTime()); // Simulate auto-generated ID
                return 1;
            });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.publishAnnouncement(admin, 1L);

            // Verify notifications were sent to users
            verify(userMessageMapper, atLeast(2)).insert(any(UserMessage.class));
            verify(webSocketNotificationService, atLeast(2)).sendNewNotification(anyLong(), anyLong(), eq("系统维护通知"), eq("系统将于今晚维护"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  BUG-21: Redis去重使用原子操作setIfAbsent
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("BUG-21: Redis原子去重验证")
    class RedisAtomicDedupTests {

        @Mock private ExamMapper examMapper;
        @Mock private ExamStudentMapper examStudentMapper;
        @Mock private HomeworkMapper homeworkMapper;
        @Mock private HomeworkStudentMapper homeworkStudentMapper;
        @Mock private ExamUserMapper examUserMapper;
        @Mock private NotificationService notificationService;
        @Mock private RedisTemplate<String, Object> redisTemplate;
        @Mock private ValueOperations<String, Object> valueOperations;

        @InjectMocks
        private DeadlineReminderTask task;

        @BeforeEach
        void setUp() {
            lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        }

        @Test
        @DisplayName("考试提醒应使用setIfAbsent而非hasKey+set")
        void examReminder_shouldUseSetIfAbsent() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = new Exam();
            exam.setId(1L);
            exam.setName("期末考试");
            exam.setStartAt(now.plusHours(12));
            exam.setEndAt(now.plusHours(14));
            exam.setPublished(1);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.remindUpcomingExams();

            verify(valueOperations).setIfAbsent(contains("reminder:exam:"), eq("1"), eq(25L), eq(TimeUnit.HOURS));
            // Should NOT use hasKey
            verify(redisTemplate, never()).hasKey(anyString());
        }
    }
}
