package com.example.backend.controller;

import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.notification.EmailService;
import com.example.backend.notification.NotificationService;
import com.example.backend.notification.SystemAnnouncement;
import com.example.backend.notification.UserMessage;
import com.example.backend.notification.dto.*;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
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
@DisplayName("NotificationController 单元测试")
class NotificationControllerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private NotificationController notificationController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private ExamUserDetails studentUser;
    private ExamUserDetails teacherUser;
    private ExamUserDetails adminUser;

    @BeforeEach
    void setUp() {
        securityUtilMock = mockStatic(SecurityUtil.class);
        studentUser = new ExamUserDetails(10L, "student", "hash", Role.STUDENT, 1, null, List.of());
        teacherUser = new ExamUserDetails(20L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        adminUser = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
    }

    private UserMessage buildMessage(Long id, String title, String type, int isRead) {
        UserMessage msg = new UserMessage();
        msg.setId(id);
        msg.setUserId(10L);
        msg.setTitle(title);
        msg.setContent("内容" + id);
        msg.setType(type);
        msg.setIsRead(isRead);
        msg.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0, 0));
        return msg;
    }

    private SystemAnnouncement buildAnnouncement(Long id, String title, int published) {
        SystemAnnouncement a = new SystemAnnouncement();
        a.setId(id);
        a.setTitle(title);
        a.setContent("公告内容" + id);
        a.setType("INFO");
        a.setTargetRole("ALL");
        a.setPublished(published);
        a.setPublishedAt(published == 1 ? LocalDateTime.of(2026, 1, 1, 12, 0, 0) : null);
        a.setCreatedBy(1L);
        a.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0, 0));
        a.setDeleted(0);
        return a;
    }

    // ==================== 获取消息列表 ====================

    @Nested
    @DisplayName("获取消息列表接口")
    class GetMyMessages {

        @Test
        @DisplayName("获取所有消息 - 成功")
        void getMyMessages_all_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            List<UserMessage> messages = List.of(
                    buildMessage(1L, "通知1", "SYSTEM", 0),
                    buildMessage(2L, "通知2", "EXAM", 1)
            );
            when(notificationService.getUserMessages(10L, null, null)).thenReturn(messages);

            Result<List<UserMessageResponse>> result = notificationController.getMyMessages(null, null);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(2);
        }

        @Test
        @DisplayName("仅获取未读消息 - 成功")
        void getMyMessages_unreadOnly_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            List<UserMessage> messages = List.of(buildMessage(1L, "通知1", "SYSTEM", 0));
            when(notificationService.getUserMessages(10L, true, null)).thenReturn(messages);

            Result<List<UserMessageResponse>> result = notificationController.getMyMessages(true, null);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(1);
            assertThat(result.getData().get(0).isRead()).isFalse();
        }

        @Test
        @DisplayName("按类型筛选消息 - 成功")
        void getMyMessages_filterByType_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            List<UserMessage> messages = List.of(buildMessage(1L, "考试通知", "EXAM", 0));
            when(notificationService.getUserMessages(10L, null, "EXAM")).thenReturn(messages);

            Result<List<UserMessageResponse>> result = notificationController.getMyMessages(null, "EXAM");

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(1);
            assertThat(result.getData().get(0).type()).isEqualTo("EXAM");
        }
    }

    // ==================== 获取未读数量 ====================

    @Nested
    @DisplayName("获取未读消息数量接口")
    class GetUnreadCount {

        @Test
        @DisplayName("获取未读数量 - 成功")
        void getUnreadCount_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(notificationService.getUnreadCount(10L)).thenReturn(5);

            Result<Map<String, Integer>> result = notificationController.getUnreadCount();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("count")).isEqualTo(5);
        }

        @Test
        @DisplayName("无未读消息时返回0")
        void getUnreadCount_zero() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(notificationService.getUnreadCount(10L)).thenReturn(0);

            Result<Map<String, Integer>> result = notificationController.getUnreadCount();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("count")).isEqualTo(0);
        }
    }

    // ==================== 标记已读 ====================

    @Nested
    @DisplayName("标记消息已读接口")
    class MarkAsRead {

        @Test
        @DisplayName("标记单条消息已读 - 成功")
        void markAsRead_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doNothing().when(notificationService).markAsRead(10L, 1L);

            Result<Void> result = notificationController.markAsRead(1L);

            assertThat(result.isSuccess()).isTrue();
            verify(notificationService).markAsRead(10L, 1L);
        }

        @Test
        @DisplayName("标记全部消息已读 - 成功")
        void markAllAsRead_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doNothing().when(notificationService).markAllAsRead(10L);

            Result<Void> result = notificationController.markAllAsRead();

            assertThat(result.isSuccess()).isTrue();
            verify(notificationService).markAllAsRead(10L);
        }
    }

    // ==================== 删除消息 ====================

    @Nested
    @DisplayName("删除消息接口")
    class DeleteMessage {

        @Test
        @DisplayName("删除单条消息 - 成功")
        void deleteMessage_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doNothing().when(notificationService).deleteMessage(10L, 1L);

            Result<Void> result = notificationController.deleteMessage(1L);

            assertThat(result.isSuccess()).isTrue();
            verify(notificationService).deleteMessage(10L, 1L);
        }

        @Test
        @DisplayName("批量删除消息 - 成功")
        void batchDeleteMessages_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doNothing().when(notificationService).batchDeleteMessages(eq(10L), anyList());

            Result<Void> result = notificationController.batchDeleteMessages(List.of(1L, 2L, 3L));

            assertThat(result.isSuccess()).isTrue();
            verify(notificationService).batchDeleteMessages(10L, List.of(1L, 2L, 3L));
        }
    }

    // ==================== 公告接口 ====================

    @Nested
    @DisplayName("公告接口")
    class Announcements {

        @Test
        @DisplayName("学生获取已发布公告 - 仅看到STUDENT和ALL角色公告")
        void getAnnouncements_student_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            List<SystemAnnouncement> announcements = List.of(
                    buildAnnouncement(1L, "学生公告", 1)
            );
            when(notificationService.getPublishedAnnouncements("STUDENT")).thenReturn(announcements);

            Result<List<AnnouncementResponse>> result = notificationController.getAnnouncements();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(1);
            verify(notificationService).getPublishedAnnouncements("STUDENT");
        }

        @Test
        @DisplayName("教师获取已发布公告 - 仅看到TEACHER和ALL角色公告")
        void getAnnouncements_teacher_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            when(notificationService.getPublishedAnnouncements("TEACHER")).thenReturn(List.of());

            Result<List<AnnouncementResponse>> result = notificationController.getAnnouncements();

            assertThat(result.isSuccess()).isTrue();
            verify(notificationService).getPublishedAnnouncements("TEACHER");
        }

        @Test
        @DisplayName("管理员获取所有公告 - 成功")
        void getAllAnnouncements_admin_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            when(notificationService.getAllAnnouncements(adminUser)).thenReturn(
                    List.of(buildAnnouncement(1L, "公告1", 1), buildAnnouncement(2L, "公告2", 0))
            );

            Result<List<AnnouncementResponse>> result = notificationController.getAllAnnouncements();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(2);
        }

        @Test
        @DisplayName("管理员创建公告 - 成功")
        void createAnnouncement_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            SystemAnnouncement announcement = buildAnnouncement(1L, "新公告", 0);
            when(notificationService.createAnnouncement(adminUser, "新公告", "内容", "INFO", "ALL"))
                    .thenReturn(announcement);

            CreateAnnouncementRequest request = new CreateAnnouncementRequest("新公告", "内容", "INFO", "ALL");
            Result<AnnouncementResponse> result = notificationController.createAnnouncement(request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().title()).isEqualTo("新公告");
        }

        @Test
        @DisplayName("管理员发布公告 - 成功")
        void publishAnnouncement_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doNothing().when(notificationService).publishAnnouncement(adminUser, 1L);

            Result<Void> result = notificationController.publishAnnouncement(1L);

            assertThat(result.isSuccess()).isTrue();
            verify(notificationService).publishAnnouncement(adminUser, 1L);
        }

        @Test
        @DisplayName("发布公告不存在 - 抛异常")
        void publishAnnouncement_notFound_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doThrow(new IllegalArgumentException("公告不存在"))
                    .when(notificationService).publishAnnouncement(adminUser, 999L);

            assertThatThrownBy(() -> notificationController.publishAnnouncement(999L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("公告不存在");
        }

        @Test
        @DisplayName("管理员删除公告 - 成功")
        void deleteAnnouncement_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doNothing().when(notificationService).deleteAnnouncement(adminUser, 1L);

            Result<Void> result = notificationController.deleteAnnouncement(1L);

            assertThat(result.isSuccess()).isTrue();
            verify(notificationService).deleteAnnouncement(adminUser, 1L);
        }

        @Test
        @DisplayName("管理员更新公告 - 成功")
        void updateAnnouncement_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doNothing().when(notificationService).updateAnnouncement(eq(adminUser), eq(1L), eq("新标题"), eq("新内容"), isNull(), isNull());

            Result<Void> result = notificationController.updateAnnouncement(1L, Map.of("title", "新标题", "content", "新内容"));

            assertThat(result.isSuccess()).isTrue();
            verify(notificationService).updateAnnouncement(adminUser, 1L, "新标题", "新内容", null, null);
        }
    }

    // ==================== 发送通知 ====================

    @Nested
    @DisplayName("发送通知接口")
    class SendNotification {

        @Test
        @DisplayName("教师发送通知给用户 - 成功")
        void sendNotification_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(notificationService).sendToUser(10L, "标题", "内容", "SYSTEM", null, null);

            SendNotificationRequest request = new SendNotificationRequest(10L, "标题", "内容", "SYSTEM", null, null);
            Result<Void> result = notificationController.sendNotification(request);

            assertThat(result.isSuccess()).isTrue();
            verify(notificationService).sendToUser(10L, "标题", "内容", "SYSTEM", null, null);
        }

        @Test
        @DisplayName("教师发送班级通知 - 成功")
        void sendToClasses_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            when(notificationService.sendToClassStudents(teacherUser, List.of(1L, 2L), "标题", "内容", "SYSTEM", null, null))
                    .thenReturn(30);

            BatchClassNotificationRequest request = new BatchClassNotificationRequest(List.of(1L, 2L), "标题", "内容", "SYSTEM", null, null);
            Result<Map<String, Object>> result = notificationController.sendToClasses(request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("sentCount")).isEqualTo(30);
        }

        @Test
        @DisplayName("班级通知班级ID为空 - 抛异常")
        void sendToClasses_emptyClassIds_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            when(notificationService.sendToClassStudents(teacherUser, List.of(), "标题", "内容", "SYSTEM", null, null))
                    .thenThrow(new IllegalArgumentException("班级ID不能为空"));

            BatchClassNotificationRequest request = new BatchClassNotificationRequest(List.of(), "标题", "内容", "SYSTEM", null, null);
            assertThatThrownBy(() -> notificationController.sendToClasses(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("班级ID不能为空");
        }
    }

    // ==================== 邮件状态 ====================

    @Nested
    @DisplayName("邮件状态接口")
    class EmailStatus {

        @Test
        @DisplayName("获取邮件状态 - 成功")
        void getEmailStatus_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            when(emailService.isEmailEnabled()).thenReturn(true);
            when(emailService.isEmailConfigured()).thenReturn(true);

            Result<Map<String, Object>> result = notificationController.getEmailStatus();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("emailEnabled")).isEqualTo(true);
            assertThat(result.getData().get("emailConfigured")).isEqualTo(true);
        }

        @Test
        @DisplayName("测试邮件 - 收件人为空抛异常")
        void testEmail_emptyTo_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);

            assertThatThrownBy(() -> notificationController.testEmail(Map.of()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("收件人邮箱不能为空");
        }

        @Test
        @DisplayName("测试邮件 - 邮件服务未配置")
        void testEmail_notConfigured() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            when(emailService.isEmailConfigured()).thenReturn(false);

            Result<Map<String, Object>> result = notificationController.testEmail(Map.of("to", "test@example.com"));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("success")).isEqualTo(false);
            assertThat((String) result.getData().get("message")).contains("邮件服务未配置");
        }

        @Test
        @DisplayName("测试邮件 - 邮件通知未启用")
        void testEmail_notEnabled() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            when(emailService.isEmailConfigured()).thenReturn(true);
            when(emailService.isEmailEnabled()).thenReturn(false);

            Result<Map<String, Object>> result = notificationController.testEmail(Map.of("to", "test@example.com"));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("success")).isEqualTo(false);
            assertThat((String) result.getData().get("message")).contains("邮件通知未启用");
        }

        @Test
        @DisplayName("测试邮件 - 发送成功")
        void testEmail_sendSuccess() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            when(emailService.isEmailConfigured()).thenReturn(true);
            when(emailService.isEmailEnabled()).thenReturn(true);
            doNothing().when(emailService).sendSimpleEmailSync(anyString(), anyString(), anyString());

            Result<Map<String, Object>> result = notificationController.testEmail(Map.of("to", "test@example.com"));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("success")).isEqualTo(true);
        }

        @Test
        @DisplayName("测试邮件 - 发送失败返回错误信息")
        void testEmail_sendFail() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            when(emailService.isEmailConfigured()).thenReturn(true);
            when(emailService.isEmailEnabled()).thenReturn(true);
            doThrow(new RuntimeException("SMTP连接失败"))
                    .when(emailService).sendSimpleEmailSync(anyString(), anyString(), anyString());

            Result<Map<String, Object>> result = notificationController.testEmail(Map.of("to", "test@example.com"));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("success")).isEqualTo(false);
            assertThat((String) result.getData().get("message")).contains("发送失败");
        }
    }
}
