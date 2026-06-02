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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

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

    @Value("${app.notification.email-enabled:false}")
    private boolean emailNotificationEnabled;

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

        webSocketNotificationService.sendNewNotification(userId, title, content);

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

            // sendEmailIfNeeded 只有标题和内容，缺少结构化数据（如考试时间、分数等）
            // 统一使用简单邮件模板，结构化邮件应由具体业务方法直接调用 EmailService 发送
            emailService.sendSimpleEmail(email, title, content);
        } catch (Exception e) {
            log.warn("发送邮件通知失败, userId={}, error={}", userId, e.getMessage());
        }
    }

    public void sendToUsers(List<Long> userIds, String title, String content, String type, String referenceType, Long referenceId) {
        for (Long userId : userIds) {
            sendToUser(userId, title, content, type, referenceType, referenceId);
        }
    }

    public void sendByTemplate(Long userId, String templateCode, Map<String, String> params, String referenceType, Long referenceId) {
        MessageTemplate template = templateMapper.selectOne(
                new QueryWrapper<MessageTemplate>().eq("code", templateCode).eq("enabled", 1));
        
        if (template == null) {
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

        int totalSent = 0;
        for (Long classId : classIds) {
            List<ClassStudent> students = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>().eq("class_id", classId));

            for (ClassStudent student : students) {
                sendToUser(student.getStudentId(), title, content, type, referenceType, referenceId);
                totalSent++;
            }
        }
        return totalSent;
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

    private void assertAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("仅管理员可操作");
        }
    }
}
