package com.example.backend.notification;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.*;
import com.example.backend.user.ExamUser;
import com.example.backend.websocket.WebSocketNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private UserMessageMapper userMessageMapper;
    @Mock
    private SystemAnnouncementMapper announcementMapper;
    @Mock
    private MessageTemplateMapper templateMapper;
    @Mock
    private ClassStudentMapper classStudentMapper;
    @Mock
    private ClassMapper classMapper;
    @Mock
    private CourseTeacherMapper courseTeacherMapper;
    @Mock
    private ExamUserMapper examUserMapper;
    @Mock
    private EmailService emailService;
    @Mock
    private WebSocketNotificationService webSocketNotificationService;

    @InjectMocks
    private NotificationService notificationService;

    private static final Long USER_ID = 1L;
    private static final Long EXAM_ID = 100L;

    private MessageTemplate gradeTemplate;
    private MessageTemplate examTemplate;

    @BeforeEach
    void setUp() {
        gradeTemplate = new MessageTemplate();
        gradeTemplate.setId(1L);
        gradeTemplate.setCode("GRADE_PUBLISHED");
        gradeTemplate.setTitle("成绩发布通知");
        gradeTemplate.setContentTemplate("您的{type}「{name}」成绩已发布，得分：{score}");
        gradeTemplate.setType("GRADE");
        gradeTemplate.setEnabled(1);

        examTemplate = new MessageTemplate();
        examTemplate.setId(2L);
        examTemplate.setCode("EXAM_PUBLISHED");
        examTemplate.setTitle("考试通知");
        examTemplate.setContentTemplate("考试「{examName}」将于{startTime}开始，{endTime}结束");
        examTemplate.setType("EXAM");
        examTemplate.setEnabled(1);
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendToUser() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendToUser()")
    class SendToUserTests {

        @Test
        @DisplayName("Should create notification record in database")
        void sendToUser_shouldCreateNotificationRecord() {
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.sendToUser(USER_ID, "Test Title", "Test Content", "SYSTEM", null, null);

            ArgumentCaptor<UserMessage> captor = ArgumentCaptor.forClass(UserMessage.class);
            verify(userMessageMapper).insert(captor.capture());

            UserMessage message = captor.getValue();
            assertEquals(USER_ID, message.getUserId());
            assertEquals("Test Title", message.getTitle());
            assertEquals("Test Content", message.getContent());
            assertEquals("SYSTEM", message.getType());
            assertEquals(0, message.getIsRead());
            assertNotNull(message.getCreatedAt());
        }

        @Test
        @DisplayName("Should send email if email-enabled is true")
        void sendToUser_emailEnabled_shouldSendEmail() {
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(true);

            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setUsername("testuser");
            user.setRealName("Test User");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(emailService.getDecryptedEmail(USER_ID)).thenReturn("test@example.com");

            notificationService.sendToUser(USER_ID, "Title", "Content", "SYSTEM", null, null);

            verify(emailService).sendHtmlEmail(eq("test@example.com"), eq("Title"), anyString());
        }

        @Test
        @DisplayName("Should not send email if email-enabled is false")
        void sendToUser_emailDisabled_shouldNotSendEmail() {
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.sendToUser(USER_ID, "Title", "Content", "SYSTEM", null, null);

            verify(emailService, never()).sendHtmlEmail(anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("Should send WebSocket notification")
        void sendToUser_shouldSendWebSocketNotification() {
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.sendToUser(USER_ID, "Title", "Content", "SYSTEM", null, null);

            verify(webSocketNotificationService).sendNewNotification(eq(USER_ID), anyLong(), eq("Title"), eq("Content"));
        }

        @Test
        @DisplayName("Should handle email sending failure gracefully")
        void sendToUser_emailSendFailure_shouldNotThrow() {
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(true);

            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setUsername("testuser");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(emailService.getDecryptedEmail(USER_ID)).thenThrow(new RuntimeException("DB error"));

            assertDoesNotThrow(() ->
                    notificationService.sendToUser(USER_ID, "Title", "Content", "SYSTEM", null, null));
        }

        @Test
        @DisplayName("Should not send email when user not found")
        void sendToUser_userNotFound_shouldNotSendEmail() {
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(true);
            when(examUserMapper.selectById(USER_ID)).thenReturn(null);

            notificationService.sendToUser(USER_ID, "Title", "Content", "SYSTEM", null, null);

            verify(emailService, never()).sendHtmlEmail(anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("Should not send email when decrypted email is null")
        void sendToUser_noDecryptedEmail_shouldNotSendEmail() {
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(true);

            ExamUser user = new ExamUser();
            user.setId(USER_ID);
            user.setUsername("testuser");
            when(examUserMapper.selectById(USER_ID)).thenReturn(user);
            when(emailService.getDecryptedEmail(USER_ID)).thenReturn(null);

            notificationService.sendToUser(USER_ID, "Title", "Content", "SYSTEM", null, null);

            verify(emailService, never()).sendHtmlEmail(anyString(), anyString(), anyString());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendToUsers() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendToUsers()")
    class SendToUsersTests {

        @Test
        @DisplayName("Should handle multiple recipients")
        void sendToUsers_multipleRecipients_shouldSendToEach() {
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(false);

            List<Long> userIds = List.of(1L, 2L, 3L);
            notificationService.sendToUsers(userIds, "Title", "Content", "SYSTEM", null, null);

            verify(userMessageMapper, times(3)).insert(any(UserMessage.class));
            verify(webSocketNotificationService, times(3)).sendNewNotification(anyLong(), anyLong(), eq("Title"), eq("Content"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  markAsRead() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("markAsRead()")
    class MarkAsReadTests {

        @Test
        @DisplayName("Should update notification read status")
        void markAsRead_shouldUpdateReadStatus() {
            Long messageId = 10L;
            UserMessage message = new UserMessage();
            message.setId(messageId);
            message.setUserId(USER_ID);
            message.setIsRead(0);

            when(userMessageMapper.selectById(messageId)).thenReturn(message);

            notificationService.markAsRead(USER_ID, messageId);

            assertEquals(1, message.getIsRead());
            assertNotNull(message.getReadAt());
            verify(userMessageMapper).updateById(message);
        }

        @Test
        @DisplayName("Should handle already-read notification")
        void markAsRead_alreadyRead_shouldStillUpdate() {
            Long messageId = 10L;
            UserMessage message = new UserMessage();
            message.setId(messageId);
            message.setUserId(USER_ID);
            message.setIsRead(1);

            when(userMessageMapper.selectById(messageId)).thenReturn(message);

            notificationService.markAsRead(USER_ID, messageId);

            assertEquals(1, message.getIsRead());
            verify(userMessageMapper).updateById(message);
        }

        @Test
        @DisplayName("Should not update when message does not exist")
        void markAsRead_messageNotFound_shouldNotUpdate() {
            Long messageId = 999L;
            when(userMessageMapper.selectById(messageId)).thenReturn(null);

            notificationService.markAsRead(USER_ID, messageId);

            verify(userMessageMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("Should not update when userId does not match")
        void markAsRead_wrongUser_shouldNotUpdate() {
            Long messageId = 10L;
            UserMessage message = new UserMessage();
            message.setId(messageId);
            message.setUserId(999L); // different user
            message.setIsRead(0);

            when(userMessageMapper.selectById(messageId)).thenReturn(message);

            notificationService.markAsRead(USER_ID, messageId);

            verify(userMessageMapper, never()).updateById(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getUnreadCount() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getUnreadCount()")
    class GetUnreadCountTests {

        @Test
        @DisplayName("Should return correct count of unread notifications")
        void getUnreadCount_shouldReturnCorrectCount() {
            when(userMessageMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);

            int count = notificationService.getUnreadCount(USER_ID);

            assertEquals(5, count);
        }

        @Test
        @DisplayName("Should return 0 when no unread notifications")
        void getUnreadCount_noUnread_shouldReturnZero() {
            when(userMessageMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            int count = notificationService.getUnreadCount(USER_ID);

            assertEquals(0, count);
        }

        @Test
        @DisplayName("Should return 0 when selectCount returns null")
        void getUnreadCount_nullResult_shouldReturnZero() {
            when(userMessageMapper.selectCount(any(QueryWrapper.class))).thenReturn(null);

            int count = notificationService.getUnreadCount(USER_ID);

            assertEquals(0, count);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendGradeNotification() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendGradeNotification()")
    class SendGradeNotificationTests {

        @Test
        @DisplayName("Should create grade notification with correct content")
        void sendGradeNotification_shouldCreateWithCorrectContent() {
            when(templateMapper.selectOne(any(QueryWrapper.class))).thenReturn(gradeTemplate);
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.sendGradeNotification(USER_ID, "考试", "Java测试", 85, "EXAM", EXAM_ID);

            ArgumentCaptor<UserMessage> captor = ArgumentCaptor.forClass(UserMessage.class);
            verify(userMessageMapper).insert(captor.capture());

            UserMessage message = captor.getValue();
            assertEquals("成绩发布通知", message.getTitle());
            assertTrue(message.getContent().contains("考试"));
            assertTrue(message.getContent().contains("Java测试"));
            assertTrue(message.getContent().contains("85"));
            assertEquals("GRADE", message.getType());
            assertEquals("EXAM", message.getReferenceType());
            assertEquals(EXAM_ID, message.getReferenceId());
        }

        @Test
        @DisplayName("Should include score in notification content")
        void sendGradeNotification_shouldIncludeScore() {
            when(templateMapper.selectOne(any(QueryWrapper.class))).thenReturn(gradeTemplate);
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.sendGradeNotification(USER_ID, "作业", "Python作业", 92, "HOMEWORK", 200L);

            ArgumentCaptor<UserMessage> captor = ArgumentCaptor.forClass(UserMessage.class);
            verify(userMessageMapper).insert(captor.capture());

            UserMessage message = captor.getValue();
            assertTrue(message.getContent().contains("92"));
        }

        @Test
        @DisplayName("Should not send when template not found")
        void sendGradeNotification_templateNotFound_shouldNotSend() {
            when(templateMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            notificationService.sendGradeNotification(USER_ID, "考试", "Java测试", 85, "EXAM", EXAM_ID);

            verify(userMessageMapper, never()).insert(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendExamPublishedNotification() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendExamPublishedNotification()")
    class SendExamPublishedNotificationTests {

        @Test
        @DisplayName("Should create exam notification for all students in exam")
        void sendExamPublishedNotification_shouldNotifyAllStudents() {
            List<Long> studentIds = List.of(10L, 20L, 30L);

            when(templateMapper.selectOne(any(QueryWrapper.class))).thenReturn(examTemplate);
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.sendExamPublishedNotification(EXAM_ID, "期末考试", "2024-01-01 09:00", "2024-01-01 11:00", studentIds);

            verify(userMessageMapper, times(3)).insert(any(UserMessage.class));
        }

        @Test
        @DisplayName("Should include exam name and time in notification content")
        void sendExamPublishedNotification_shouldIncludeExamDetails() {
            List<Long> studentIds = List.of(10L);

            when(templateMapper.selectOne(any(QueryWrapper.class))).thenReturn(examTemplate);
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.sendExamPublishedNotification(EXAM_ID, "期末考试", "2024-01-01 09:00", "2024-01-01 11:00", studentIds);

            ArgumentCaptor<UserMessage> captor = ArgumentCaptor.forClass(UserMessage.class);
            verify(userMessageMapper).insert(captor.capture());

            UserMessage message = captor.getValue();
            assertEquals("考试通知", message.getTitle());
            assertTrue(message.getContent().contains("期末考试"));
            assertTrue(message.getContent().contains("2024-01-01 09:00"));
            assertTrue(message.getContent().contains("2024-01-01 11:00"));
            assertEquals("EXAM", message.getReferenceType());
            assertEquals(EXAM_ID, message.getReferenceId());
        }

        @Test
        @DisplayName("Should not send when template not found")
        void sendExamPublishedNotification_templateNotFound_shouldNotSend() {
            List<Long> studentIds = List.of(10L);
            when(templateMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            notificationService.sendExamPublishedNotification(EXAM_ID, "期末考试", "09:00", "11:00", studentIds);

            verify(userMessageMapper, never()).insert(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendByTemplate() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendByTemplate()")
    class SendByTemplateTests {

        @Test
        @DisplayName("Should replace template placeholders with params")
        void sendByTemplate_shouldReplacePlaceholders() {
            when(templateMapper.selectOne(any(QueryWrapper.class))).thenReturn(gradeTemplate);
            when(userMessageMapper.insert(any(UserMessage.class))).thenAnswer(invocation -> { UserMessage m = invocation.getArgument(0); m.setId(System.nanoTime()); return 1; });
            when(emailService.isEmailEnabled()).thenReturn(false);

            notificationService.sendByTemplate(USER_ID, "GRADE_PUBLISHED",
                    Map.of("type", "考试", "name", "Java测试", "score", "95"),
                    "EXAM", EXAM_ID);

            ArgumentCaptor<UserMessage> captor = ArgumentCaptor.forClass(UserMessage.class);
            verify(userMessageMapper).insert(captor.capture());

            UserMessage message = captor.getValue();
            assertTrue(message.getContent().contains("考试"));
            assertTrue(message.getContent().contains("Java测试"));
            assertTrue(message.getContent().contains("95"));
            assertFalse(message.getContent().contains("{type}"));
            assertFalse(message.getContent().contains("{name}"));
            assertFalse(message.getContent().contains("{score}"));
        }

        @Test
        @DisplayName("Should not send when template is disabled")
        void sendByTemplate_disabledTemplate_shouldNotSend() {
            gradeTemplate.setEnabled(0);
            when(templateMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            notificationService.sendByTemplate(USER_ID, "GRADE_PUBLISHED",
                    Map.of("type", "考试", "name", "Java测试", "score", "95"),
                    "EXAM", EXAM_ID);

            verify(userMessageMapper, never()).insert(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getUserMessages() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getUserMessages()")
    class GetUserMessagesTests {

        @Test
        @DisplayName("Should return all messages for user")
        void getUserMessages_shouldReturnAllMessages() {
            UserMessage msg1 = new UserMessage();
            msg1.setId(1L);
            msg1.setUserId(USER_ID);
            UserMessage msg2 = new UserMessage();
            msg2.setId(2L);
            msg2.setUserId(USER_ID);

            when(userMessageMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(msg1, msg2));

            List<UserMessage> result = notificationService.getUserMessages(USER_ID, false, null);

            assertEquals(2, result.size());
        }

        @Test
        @DisplayName("Should filter by unread only")
        void getUserMessages_unreadOnly_shouldFilter() {
            UserMessage msg = new UserMessage();
            msg.setId(1L);
            msg.setUserId(USER_ID);
            msg.setIsRead(0);

            when(userMessageMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(msg));

            List<UserMessage> result = notificationService.getUserMessages(USER_ID, true, null);

            assertEquals(1, result.size());
        }

        @Test
        @DisplayName("Should filter by type")
        void getUserMessages_filterByType_shouldFilter() {
            UserMessage msg = new UserMessage();
            msg.setId(1L);
            msg.setUserId(USER_ID);
            msg.setType("EXAM");

            when(userMessageMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(msg));

            List<UserMessage> result = notificationService.getUserMessages(USER_ID, false, "EXAM");

            assertEquals(1, result.size());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  markAllAsRead() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("markAllAsRead()")
    class MarkAllAsReadTests {

        @Test
        @DisplayName("Should mark all unread messages as read")
        void markAllAsRead_shouldMarkAllAsRead() {
            notificationService.markAllAsRead(USER_ID);

            verify(userMessageMapper).update(isNull(), any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  deleteMessage() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("deleteMessage()")
    class DeleteMessageTests {

        @Test
        @DisplayName("Should delete message when userId matches")
        void deleteMessage_shouldDeleteWhenUserMatches() {
            Long messageId = 10L;
            UserMessage message = new UserMessage();
            message.setId(messageId);
            message.setUserId(USER_ID);

            when(userMessageMapper.selectById(messageId)).thenReturn(message);

            notificationService.deleteMessage(USER_ID, messageId);

            verify(userMessageMapper).deleteById(messageId);
        }

        @Test
        @DisplayName("Should not delete message when userId does not match")
        void deleteMessage_wrongUser_shouldNotDelete() {
            Long messageId = 10L;
            UserMessage message = new UserMessage();
            message.setId(messageId);
            message.setUserId(999L);

            when(userMessageMapper.selectById(messageId)).thenReturn(message);

            notificationService.deleteMessage(USER_ID, messageId);

            verify(userMessageMapper, never()).deleteById((java.io.Serializable) any());
        }
    }
}
