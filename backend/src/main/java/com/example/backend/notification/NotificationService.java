package com.example.backend.notification;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.course.Class;
import com.example.backend.course.ClassStudent;
import com.example.backend.course.CourseTeacher;
import com.example.backend.mapper.*;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.websocket.WebSocketNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class NotificationService {

    private final UserMessageMapper userMessageMapper;
    private final SystemAnnouncementMapper announcementMapper;
    private final MessageTemplateMapper templateMapper;
    private final ClassStudentMapper classStudentMapper;
    private final ClassMapper classMapper;
    private final CourseTeacherMapper courseTeacherMapper;
    private final ExamUserMapper examUserMapper;
    private final EmailService emailService;
    private final WebSocketNotificationService webSocketNotificationService;

    public NotificationService(
            UserMessageMapper userMessageMapper,
            SystemAnnouncementMapper announcementMapper,
            MessageTemplateMapper templateMapper,
            ClassStudentMapper classStudentMapper,
            ClassMapper classMapper,
            CourseTeacherMapper courseTeacherMapper,
            ExamUserMapper examUserMapper,
            EmailService emailService,
            WebSocketNotificationService webSocketNotificationService) {
        this.userMessageMapper = userMessageMapper;
        this.announcementMapper = announcementMapper;
        this.templateMapper = templateMapper;
        this.classStudentMapper = classStudentMapper;
        this.classMapper = classMapper;
        this.courseTeacherMapper = courseTeacherMapper;
        this.examUserMapper = examUserMapper;
        this.emailService = emailService;
        this.webSocketNotificationService = webSocketNotificationService;
    }

    public void sendToUser(Long userId, String title, String content, String type, String referenceType, Long referenceId) {
        UserMessage message = new UserMessage();
        message.setUserId(userId);
        message.setTitle(title);
        message.setContent(content);
        message.setType(type);
        message.setReferenceType(referenceType);
        message.setReferenceId(referenceId);
        message.setIsRead(0);
        message.setCreatedAt(LocalDateTime.now());
        userMessageMapper.insert(message);

        webSocketNotificationService.sendNewNotification(userId, message.getId(), title, content);

        sendEmailIfNeeded(userId, title, content, type);
    }

    private void sendEmailIfNeeded(Long userId, String title, String content, String type) {
        if (!emailService.isEmailEnabled()) {
            return;
        }
        try {
            ExamUser user = examUserMapper.selectById(userId);
            if (user == null) {
                return;
            }
            String email = emailService.getDecryptedEmail(userId);
            if (email == null) {
                return;
            }
            String realName = user.getRealName() != null ? user.getRealName() : user.getUsername();

            // 使用 HTML 邮件确保 UTF-8 编码，避免中文乱码
            String htmlContent = buildNotificationHtml(title, content, realName);
            emailService.sendHtmlEmail(email, title, htmlContent);
        } catch (Exception e) {
            log.warn("发送邮件通知失败, userId={}, error={}", userId, e.getMessage());
        }
    }

    private String buildNotificationHtml(String title, String content, String realName) {
        String escapedTitle = escapeHtml(title);
        String escapedContent = escapeHtml(content);
        String escapedName = escapeHtml(realName);
        String template = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"></head>
            <body style="font-family:'Microsoft YaHei','Helvetica Neue',Arial,sans-serif;margin:0;padding:20px;background:#f5f7fa;">
              <div style="max-width:600px;margin:0 auto;background:#fff;border-radius:8px;overflow:hidden;box-shadow:0 2px 12px rgba(0,0,0,0.1);">
                <div style="background:linear-gradient(135deg,#667eea 0%,#764ba2 100%);padding:24px;color:#fff;">
                  <h2 style="margin:0;font-size:20px;">__TITLE__</h2>
                </div>
                <div style="padding:24px;">
                  <p style="color:#666;margin:0 0 8px;">__NAME__，您好：</p>
                  <div style="background:#f5f7fa;border-radius:6px;padding:16px;margin:16px 0;color:#333;line-height:1.6;">__CONTENT__</div>
                  <p style="color:#999;font-size:12px;margin-top:24px;">此邮件由系统自动发送，请勿回复</p>
                </div>
              </div>
            </body>
            </html>
            """;
        return template
                .replace("__TITLE__", escapedTitle)
                .replace("__NAME__", escapedName)
                .replace("__CONTENT__", escapedContent);
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public void sendToUsers(List<Long> userIds, String title, String content, String type, String referenceType, Long referenceId) {
        if (userIds == null || userIds.isEmpty()) return;
        LocalDateTime now = LocalDateTime.now();
        List<UserMessage> messages = new ArrayList<>();
        for (Long userId : userIds) {
            UserMessage message = new UserMessage();
            message.setUserId(userId);
            message.setTitle(title);
            message.setContent(content);
            message.setType(type);
            message.setReferenceType(referenceType);
            message.setReferenceId(referenceId);
            message.setIsRead(0);
            message.setCreatedAt(now);
            messages.add(message);
        }
        // Batch insert
        for (UserMessage msg : messages) {
            userMessageMapper.insert(msg);
        }
        // Send WebSocket and email notifications
        for (UserMessage msg : messages) {
            webSocketNotificationService.sendNewNotification(msg.getUserId(), msg.getId(), title, content);
            sendEmailIfNeeded(msg.getUserId(), title, content, type);
        }
    }

    public void sendByTemplate(Long userId, String templateCode, Map<String, String> params, String referenceType, Long referenceId) {
        MessageTemplate template = templateMapper.selectOne(
                new QueryWrapper<MessageTemplate>().eq("code", templateCode).eq("enabled", 1));
        
        if (template == null) {
            log.warn("消息模板未找到或已禁用: templateCode={}", templateCode);
            return;
        }

        String content = template.getContentTemplate();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            content = content.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        sendToUser(userId, template.getTitle(), content, template.getType(), referenceType, referenceId);
    }

    public void sendExamPublishedNotification(Long examId, String examName, String startTime, String endTime, List<Long> studentIds) {
        for (Long studentId : studentIds) {
            sendByTemplate(studentId, "EXAM_PUBLISHED", Map.of(
                    "examName", examName,
                    "startTime", startTime,
                    "endTime", endTime
            ), "EXAM", examId);
        }
    }

    public void sendHomeworkPublishedNotification(Long homeworkId, String homeworkName, String endTime, List<Long> studentIds) {
        for (Long studentId : studentIds) {
            sendByTemplate(studentId, "HOMEWORK_PUBLISHED", Map.of(
                    "homeworkName", homeworkName,
                    "endTime", endTime
            ), "HOMEWORK", homeworkId);
        }
    }

    public void sendGradeNotification(Long userId, String type, String name, Integer score, String referenceType, Long referenceId) {
        sendByTemplate(userId, "GRADE_PUBLISHED", Map.of(
                "type", type,
                "name", name,
                "score", String.valueOf(score)
        ), referenceType, referenceId);
    }

    public void sendCheatWarning(Long userId, Long examId, String examName, String reason) {
        sendByTemplate(userId, "CHEAT_WARNING", Map.of(
                "examName", examName,
                "reason", reason
        ), "EXAM", examId);
    }

    public void sendSystemNotification(Long userId, String content) {
        sendByTemplate(userId, "SYSTEM_NOTICE", Map.of("content", content), null, null);
    }

    public List<UserMessage> getUserMessages(Long userId, Boolean unreadOnly, String type) {
        QueryWrapper<UserMessage> qw = new QueryWrapper<UserMessage>()
                .eq("user_id", userId)
                .orderByDesc("created_at");
        
        if (Boolean.TRUE.equals(unreadOnly)) {
            qw.eq("is_read", 0);
        }
        if (type != null && !type.isBlank()) {
            qw.eq("type", type);
        }
        
        return userMessageMapper.selectList(qw);
    }

    public PageResult<UserMessage> getUserMessagesPaged(Long userId, Boolean unreadOnly, String type, long page, long size) {
        QueryWrapper<UserMessage> qw = new QueryWrapper<UserMessage>()
                .eq("user_id", userId)
                .orderByDesc("created_at");
        if (Boolean.TRUE.equals(unreadOnly)) {
            qw.eq("is_read", 0);
        }
        if (type != null && !type.isBlank()) {
            qw.eq("type", type);
        }
        Page<UserMessage> pageResult = userMessageMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), page, size);
    }

    public int getUnreadCount(Long userId) {
        Long count = userMessageMapper.selectCount(
                new QueryWrapper<UserMessage>().eq("user_id", userId).eq("is_read", 0));
        return count != null ? count.intValue() : 0;
    }

    @Transactional
    public void markAsRead(Long userId, Long messageId) {
        UserMessage message = userMessageMapper.selectById(messageId);
        if (message != null && message.getUserId().equals(userId)) {
            message.setIsRead(1);
            message.setReadAt(LocalDateTime.now());
            userMessageMapper.updateById(message);
        }
    }

    @Transactional
    public void markAllAsRead(Long userId) {
        userMessageMapper.update(null,
                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<UserMessage>()
                        .eq("user_id", userId)
                        .eq("is_read", 0)
                        .set("is_read", 1)
                        .set("read_at", LocalDateTime.now()));
    }

    public void deleteMessage(Long userId, Long messageId) {
        UserMessage message = userMessageMapper.selectById(messageId);
        if (message != null && message.getUserId().equals(userId)) {
            userMessageMapper.deleteById(messageId);
        }
    }

    @Transactional
    public void batchDeleteMessages(Long userId, List<Long> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) {
            return;
        }
        userMessageMapper.delete(
                new QueryWrapper<UserMessage>()
                        .in("id", messageIds)
                        .eq("user_id", userId));
    }

    public SystemAnnouncement createAnnouncement(ExamUserDetails actor, String title, String content, String type, String targetRole) {
        assertAdmin(actor);
        SystemAnnouncement announcement = new SystemAnnouncement();
        announcement.setTitle(title);
        announcement.setContent(content);
        announcement.setType(type != null ? type : "INFO");
        announcement.setTargetRole(targetRole != null ? targetRole : "ALL");
        announcement.setPublished(0);
        announcement.setCreatedBy(actor.getUserId());
        announcement.setCreatedAt(LocalDateTime.now());
        announcement.setUpdatedAt(LocalDateTime.now());
        announcement.setDeleted(0);
        announcementMapper.insert(announcement);
        return announcement;
    }

    public void publishAnnouncement(ExamUserDetails actor, Long announcementId) {
        assertAdmin(actor);
        SystemAnnouncement announcement = announcementMapper.selectById(announcementId);
        if (announcement == null || (announcement.getDeleted() != null && announcement.getDeleted() == 1)) {
            throw new IllegalArgumentException("公告不存在");
        }
        announcement.setPublished(1);
        announcement.setPublishedAt(LocalDateTime.now());
        announcement.setUpdatedAt(LocalDateTime.now());
        announcementMapper.updateById(announcement);
        // Send notifications to users based on target role
        sendAnnouncementNotification(announcement);
    }

    public void deleteAnnouncement(ExamUserDetails actor, Long announcementId) {
        assertAdmin(actor);
        SystemAnnouncement announcement = announcementMapper.selectById(announcementId);
        if (announcement != null) {
            announcement.setDeleted(1);
            announcement.setUpdatedAt(LocalDateTime.now());
            announcementMapper.updateById(announcement);
        }
    }

    public void updateAnnouncement(ExamUserDetails actor, Long announcementId, String title, String content, String type, String targetRole) {
        assertAdmin(actor);
        SystemAnnouncement announcement = announcementMapper.selectById(announcementId);
        if (announcement == null || (announcement.getDeleted() != null && announcement.getDeleted() == 1)) {
            throw new IllegalArgumentException("公告不存在");
        }
        if (title != null && !title.isBlank()) announcement.setTitle(title);
        if (content != null && !content.isBlank()) announcement.setContent(content);
        if (type != null) announcement.setType(type);
        if (targetRole != null) announcement.setTargetRole(targetRole);
        announcement.setUpdatedAt(LocalDateTime.now());
        announcementMapper.updateById(announcement);
    }

    public List<SystemAnnouncement> getPublishedAnnouncements(String targetRole) {
        QueryWrapper<SystemAnnouncement> qw = new QueryWrapper<SystemAnnouncement>()
                .eq("published", 1)
                .eq("deleted", 0)
                .orderByDesc("published_at");
        
        if (targetRole != null && !"ALL".equals(targetRole)) {
            qw.and(w -> w.eq("target_role", "ALL").or().eq("target_role", targetRole));
        }
        
        return announcementMapper.selectList(qw);
    }

    public List<SystemAnnouncement> getAllAnnouncements(ExamUserDetails actor) {
        assertAdmin(actor);
        return announcementMapper.selectList(
                new QueryWrapper<SystemAnnouncement>()
                        .eq("deleted", 0)
                        .orderByDesc("created_at"));
    }

    public int sendToClassStudents(ExamUserDetails actor, List<Long> classIds, String title, String content,
                                    String type, String referenceType, Long referenceId) {
        if (classIds == null || classIds.isEmpty()) {
            throw new IllegalArgumentException("班级ID不能为空");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("通知标题不能为空");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("通知内容不能为空");
        }

        if (actor.getRole() != Role.SUPER_ADMIN) {
            for (Long classId : classIds) {
                if (!canManageClass(actor.getUserId(), classId)) {
                    throw new IllegalStateException("您没有权限向班级 " + classId + " 发送通知");
                }
            }
        }

        Set<Long> studentIds = new LinkedHashSet<>();
        for (Long classId : classIds) {
            List<ClassStudent> students = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>().eq("class_id", classId));
            for (ClassStudent student : students) {
                studentIds.add(student.getStudentId());
            }
        }

        List<Long> studentIdList = new ArrayList<>(studentIds);
        sendToUsers(studentIdList, title, content, type, referenceType, referenceId);
        return studentIdList.size();
    }

    private boolean canManageClass(Long userId, Long classId) {
        Class clazz = classMapper.selectById(classId);
        if (clazz == null || (clazz.getDeleted() != null && clazz.getDeleted() == 1)) {
            return false;
        }
        
        Long courseId = clazz.getCourseId();
        if (courseId == null) {
            return false;
        }
        
        long count = courseTeacherMapper.selectCount(
                new QueryWrapper<CourseTeacher>()
                        .eq("course_id", courseId)
                        .eq("teacher_id", userId));
        return count > 0;
    }

    private void sendAnnouncementNotification(SystemAnnouncement announcement) {
        String targetRole = announcement.getTargetRole();
        List<ExamUser> users;
        if ("ALL".equals(targetRole) || targetRole == null) {
            users = examUserMapper.selectList(null);
        } else {
            users = examUserMapper.selectList(
                    new QueryWrapper<ExamUser>().eq("role", targetRole));
        }
        List<Long> userIds = users.stream().map(ExamUser::getId).collect(Collectors.toList());
        sendToUsers(userIds, announcement.getTitle(), announcement.getContent(), "SYSTEM", "ANNOUNCEMENT", announcement.getId());
    }

    private void assertAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("仅管理员可操作");
        }
    }
}
