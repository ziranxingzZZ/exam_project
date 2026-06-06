package com.example.backend.notification;

import com.example.backend.config.SystemConfigService;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.security.FieldEncryptor;
import com.example.backend.user.ExamUser;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private ExamUserMapper examUserMapper;

    @Mock
    private FieldEncryptor fieldEncryptor;

    @Mock
    private SystemConfigService systemConfigService;

    @InjectMocks
    private EmailService emailService;

    private static final Long USER_ID = 1L;
    private static final String MAIL_FROM = "noreply@example.com";
    private static final String SITE_NAME = "在线考试平台";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(emailService, "mailFrom", MAIL_FROM);
        ReflectionTestUtils.setField(emailService, "siteName", SITE_NAME);
        ReflectionTestUtils.setField(emailService, "self", emailService);
    }

    // ════════════════════════════════════════════════════════════════════
    //  isEmailEnabled() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("isEmailEnabled()")
    class IsEmailEnabledTests {

        @Test
        @DisplayName("配置为true时应返回true")
        void shouldReturnTrueWhenEnabled() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);

            assertTrue(emailService.isEmailEnabled());
        }

        @Test
        @DisplayName("配置为false时应返回false")
        void shouldReturnFalseWhenDisabled() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(false);

            assertFalse(emailService.isEmailEnabled());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  isEmailConfigured() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("isEmailConfigured()")
    class IsEmailConfiguredTests {

        @Test
        @DisplayName("mailFrom不为空时应返回true")
        void shouldReturnTrueWhenMailFromIsSet() {
            assertTrue(emailService.isEmailConfigured());
        }

        @Test
        @DisplayName("mailFrom为null时应返回false")
        void shouldReturnFalseWhenMailFromIsNull() {
            ReflectionTestUtils.setField(emailService, "mailFrom", (String) null);

            assertFalse(emailService.isEmailConfigured());
        }

        @Test
        @DisplayName("mailFrom为空白字符串时应返回false")
        void shouldReturnFalseWhenMailFromIsBlank() {
            ReflectionTestUtils.setField(emailService, "mailFrom", "   ");

            assertFalse(emailService.isEmailConfigured());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getDecryptedEmail() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getDecryptedEmail()")
    class GetDecryptedEmailTests {

        @Test
        @DisplayName("用户存在且邮箱有效时应返回解密后的邮箱")
        void shouldReturnDecryptedEmail() {
            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setEmail("encrypted_email");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(fieldEncryptor.decrypt("encrypted_email")).thenReturn("user@example.com");

            String result = emailService.getDecryptedEmail(USER_ID);

            assertEquals("user@example.com", result);
        }

        @Test
        @DisplayName("用户不存在时应返回null")
        void shouldReturnNullWhenUserNotFound() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(null);

            assertNull(emailService.getDecryptedEmail(USER_ID));
        }

        @Test
        @DisplayName("用户邮箱为null时应返回null")
        void shouldReturnNullWhenEmailIsNull() {
            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setEmail(null);
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);

            assertNull(emailService.getDecryptedEmail(USER_ID));
        }

        @Test
        @DisplayName("用户邮箱为空白时应返回null")
        void shouldReturnNullWhenEmailIsBlank() {
            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setEmail("   ");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);

            assertNull(emailService.getDecryptedEmail(USER_ID));
        }

        @Test
        @DisplayName("解密后邮箱以ENC:开头时应返回null")
        void shouldReturnNullWhenDecryptedEmailStartsWithENC() {
            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setEmail("encrypted");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(fieldEncryptor.decrypt("encrypted")).thenReturn("ENC:something");

            assertNull(emailService.getDecryptedEmail(USER_ID));
        }

        @Test
        @DisplayName("解密后邮箱为空白时应返回null")
        void shouldReturnNullWhenDecryptedEmailIsBlank() {
            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setEmail("encrypted");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(fieldEncryptor.decrypt("encrypted")).thenReturn("  ");

            assertNull(emailService.getDecryptedEmail(USER_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendSimpleEmail() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendSimpleEmail()")
    class SendSimpleEmailTests {

        @Test
        @DisplayName("邮件启用且已配置时应发送简单邮件")
        void shouldSendSimpleEmailWhenEnabledAndConfigured() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);

            emailService.sendSimpleEmail("to@example.com", "测试主题", "测试内容");

            verify(mailSender).send(any(SimpleMailMessage.class));
        }

        @Test
        @DisplayName("邮件未启用时不应发送")
        void shouldNotSendWhenDisabled() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(false);

            emailService.sendSimpleEmail("to@example.com", "测试主题", "测试内容");

            verify(mailSender, never()).send(any(SimpleMailMessage.class));
        }

        @Test
        @DisplayName("邮件未配置时不应发送")
        void shouldNotSendWhenNotConfigured() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);
            ReflectionTestUtils.setField(emailService, "mailFrom", (String) null);

            emailService.sendSimpleEmail("to@example.com", "测试主题", "测试内容");

            verify(mailSender, never()).send(any(SimpleMailMessage.class));
        }

        @Test
        @DisplayName("发送失败时不应抛出异常")
        void shouldNotThrowWhenSendFails() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);
            doThrow(new RuntimeException("发送失败")).when(mailSender).send(any(SimpleMailMessage.class));

            assertDoesNotThrow(() -> emailService.sendSimpleEmail("to@example.com", "主题", "内容"));
        }

        @Test
        @DisplayName("发送的邮件应包含正确的发件人、收件人、主题和内容")
        void shouldSetCorrectFieldsInMessage() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);

            emailService.sendSimpleEmail("to@example.com", "主题", "内容");

            ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
            verify(mailSender).send(captor.capture());

            SimpleMailMessage msg = captor.getValue();
            assertEquals(MAIL_FROM, msg.getFrom());
            assertArrayEquals(new String[]{"to@example.com"}, msg.getTo());
            assertEquals("主题", msg.getSubject());
            assertEquals("内容", msg.getText());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendHtmlEmail() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendHtmlEmail()")
    class SendHtmlEmailTests {

        @Test
        @DisplayName("邮件启用且已配置时应发送HTML邮件")
        void shouldSendHtmlEmailWhenEnabledAndConfigured() throws Exception {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);
            MimeMessage mimeMessage = mock(MimeMessage.class);
            when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

            emailService.sendHtmlEmail("to@example.com", "HTML主题", "<h1>内容</h1>");

            verify(mailSender).send(mimeMessage);
        }

        @Test
        @DisplayName("邮件未启用时不应发送HTML邮件")
        void shouldNotSendHtmlWhenDisabled() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(false);

            emailService.sendHtmlEmail("to@example.com", "HTML主题", "<h1>内容</h1>");

            verify(mailSender, never()).send(any(MimeMessage.class));
            verify(mailSender, never()).createMimeMessage();
        }

        @Test
        @DisplayName("发送HTML邮件失败时不应抛出异常")
        void shouldNotThrowWhenHtmlSendFails() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);
            MimeMessage mimeMessage = mock(MimeMessage.class);
            when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
            doThrow(new RuntimeException("SMTP错误")).when(mailSender).send(any(MimeMessage.class));

            assertDoesNotThrow(() -> emailService.sendHtmlEmail("to@example.com", "主题", "<p>内容</p>"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendEmailToUser() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendEmailToUser()")
    class SendEmailToUserTests {

        @Test
        @DisplayName("有HTML内容时应发送HTML邮件")
        void shouldSendHtmlEmailWhenHtmlContentProvided() {
            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setEmail("encrypted");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(fieldEncryptor.decrypt("encrypted")).thenReturn("user@example.com");
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);
            MimeMessage mimeMessage = mock(MimeMessage.class);
            when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

            emailService.sendEmailToUser(USER_ID, "主题", "纯文本", "<h1>HTML</h1>");

            verify(mailSender).send(mimeMessage);
        }

        @Test
        @DisplayName("无HTML内容时应发送简单邮件")
        void shouldSendSimpleEmailWhenNoHtmlContent() {
            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setEmail("encrypted");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(fieldEncryptor.decrypt("encrypted")).thenReturn("user@example.com");
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);

            emailService.sendEmailToUser(USER_ID, "主题", "纯文本", null);

            verify(mailSender).send(any(SimpleMailMessage.class));
        }

        @Test
        @DisplayName("HTML内容为空白时应发送简单邮件")
        void shouldSendSimpleEmailWhenHtmlContentIsBlank() {
            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setEmail("encrypted");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(fieldEncryptor.decrypt("encrypted")).thenReturn("user@example.com");
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);

            emailService.sendEmailToUser(USER_ID, "主题", "纯文本", "   ");

            verify(mailSender).send(any(SimpleMailMessage.class));
        }

        @Test
        @DisplayName("用户无有效邮箱时不应发送邮件")
        void shouldNotSendWhenNoValidEmail() {
            when(examUserMapper.selectById(USER_ID)).thenReturn(null);

            emailService.sendEmailToUser(USER_ID, "主题", "纯文本", "<h1>HTML</h1>");

            verify(mailSender, never()).send(any(SimpleMailMessage.class));
            verify(mailSender, never()).send(any(MimeMessage.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendVerificationCodeEmail() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendVerificationCodeEmail()")
    class SendVerificationCodeEmailTests {

        @Test
        @DisplayName("应发送包含验证码的HTML邮件")
        void shouldSendHtmlEmailWithVerificationCode() {
            when(systemConfigService.getConfigAsBoolean("email.notification_enabled", false)).thenReturn(true);
            MimeMessage mimeMessage = mock(MimeMessage.class);
            when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

            emailService.sendVerificationCodeEmail("user@example.com", "张三", "123456", 5);

            verify(mailSender).send(mimeMessage);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  maskEmail() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("maskEmail()")
    class MaskEmailTests {

        private String invokeMaskEmail(String email) throws Exception {
            Method method = EmailService.class.getDeclaredMethod("maskEmail", String.class);
            method.setAccessible(true);
            return (String) method.invoke(emailService, email);
        }

        @Test
        @DisplayName("null输入应返回***")
        void shouldReturnAsterisksWhenNull() throws Exception {
            assertEquals("***", invokeMaskEmail(null));
        }

        @Test
        @DisplayName("不含@的输入应返回***")
        void shouldReturnAsterisksWhenNoAtSign() throws Exception {
            assertEquals("***", invokeMaskEmail("invalidemail"));
        }

        @Test
        @DisplayName("本地部分长度大于2时应遮掩中间部分")
        void shouldMaskMiddleWhenLocalPartLongerThan2() throws Exception {
            assertEquals("t***r@example.com", invokeMaskEmail("testuser@example.com"));
        }

        @Test
        @DisplayName("本地部分长度为2时应只显示首字符")
        void shouldShowFirstCharWhenLocalPartIs2() throws Exception {
            assertEquals("a***@example.com", invokeMaskEmail("ab@example.com"));
        }

        @Test
        @DisplayName("本地部分长度为1时应只显示首字符")
        void shouldShowFirstCharWhenLocalPartIs1() throws Exception {
            assertEquals("a***@example.com", invokeMaskEmail("a@example.com"));
        }
    }
}
