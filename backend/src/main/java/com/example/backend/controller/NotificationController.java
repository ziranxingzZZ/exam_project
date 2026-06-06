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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final EmailService emailService;

    public NotificationController(NotificationService notificationService, EmailService emailService) {
        this.notificationService = notificationService;
        this.emailService = emailService;
    }

    @GetMapping("/messages")
    public Result<List<UserMessageResponse>> getMyMessages(
            @RequestParam(required = false) Boolean unreadOnly,
            @RequestParam(required = false) String type) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<UserMessage> messages = notificationService.getUserMessages(actor.getUserId(), unreadOnly, type);
        List<UserMessageResponse> responses = messages.stream()
                .map(UserMessageResponse::fromEntity)
                .collect(Collectors.toList());
        return Result.ok(responses);
    }

    @GetMapping("/messages/page")
    public PageResult<UserMessageResponse> getMyMessagesPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) Boolean unreadOnly,
            @RequestParam(required = false) String type) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        PageResult<UserMessage> pr = notificationService.getUserMessagesPaged(actor.getUserId(), unreadOnly, type, page, size);
        List<UserMessageResponse> records = pr.getRecords().stream().map(UserMessageResponse::fromEntity).collect(Collectors.toList());
        return PageResult.ok(records, pr.getTotal(), pr.getPage(), pr.getSize());
    }

    @GetMapping("/unread-count")
    public Result<Map<String, Integer>> getUnreadCount() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        int count = notificationService.getUnreadCount(actor.getUserId());
        return Result.ok(Map.of("count", count));
    }

    @PostMapping("/messages/{id}/read")
    public Result<Void> markAsRead(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        notificationService.markAsRead(actor.getUserId(), id);
        return Result.ok(null);
    }

    @PostMapping("/messages/read-all")
    public Result<Void> markAllAsRead() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        notificationService.markAllAsRead(actor.getUserId());
        return Result.ok(null);
    }

    @DeleteMapping("/messages/{id}")
    public Result<Void> deleteMessage(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        notificationService.deleteMessage(actor.getUserId(), id);
        return Result.ok(null);
    }

    @DeleteMapping("/messages/batch")
    public Result<Void> batchDeleteMessages(@RequestBody List<Long> ids) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        notificationService.batchDeleteMessages(actor.getUserId(), ids);
        return Result.ok(null);
    }

    @GetMapping("/announcements")
    public Result<List<AnnouncementResponse>> getAnnouncements() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String targetRole = null;
        if (actor.getRole() == Role.STUDENT) {
            targetRole = "STUDENT";
        } else if (actor.getRole() == Role.TEACHER) {
            targetRole = "TEACHER";
        }
        List<SystemAnnouncement> announcements = notificationService.getPublishedAnnouncements(targetRole);
        List<AnnouncementResponse> responses = announcements.stream()
                .map(AnnouncementResponse::fromEntity)
                .collect(Collectors.toList());
        return Result.ok(responses);
    }

    @GetMapping("/admin/announcements")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<AnnouncementResponse>> getAllAnnouncements() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<SystemAnnouncement> announcements = notificationService.getAllAnnouncements(actor);
        List<AnnouncementResponse> responses = announcements.stream()
                .map(AnnouncementResponse::fromEntity)
                .collect(Collectors.toList());
        return Result.ok(responses);
    }

    @PostMapping("/admin/announcements")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<AnnouncementResponse> createAnnouncement(@RequestBody CreateAnnouncementRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        SystemAnnouncement announcement = notificationService.createAnnouncement(
                actor, request.title(), request.content(), request.type(), request.targetRole());
        return Result.ok(AnnouncementResponse.fromEntity(announcement));
    }

    @PostMapping("/admin/announcements/{id}/publish")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Void> publishAnnouncement(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        notificationService.publishAnnouncement(actor, id);
        return Result.ok(null);
    }

    @DeleteMapping("/admin/announcements/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Void> deleteAnnouncement(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        notificationService.deleteAnnouncement(actor, id);
        return Result.ok(null);
    }

    @PutMapping("/admin/announcements/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Void> updateAnnouncement(@PathVariable Long id, @RequestBody Map<String, String> request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        notificationService.updateAnnouncement(
                actor, id,
                request.get("title"),
                request.get("content"),
                request.get("type"),
                request.get("targetRole"));
        return Result.ok(null);
    }

    @PostMapping("/admin/send")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> sendNotification(@RequestBody SendNotificationRequest request) {
        notificationService.sendToUser(
                request.userId(),
                request.title(),
                request.content(),
                request.type(),
                request.referenceType(),
                request.referenceId());
        return Result.ok(null);
    }

    @PostMapping("/teacher/send-to-classes")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Map<String, Object>> sendToClasses(@RequestBody BatchClassNotificationRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        int sentCount = notificationService.sendToClassStudents(
                actor, request.classIds(), request.title(), request.content(),
                request.type(), request.referenceType(), request.referenceId());
        return Result.ok(Map.of("sentCount", sentCount));
    }

    @GetMapping("/email/status")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> getEmailStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("emailEnabled", emailService.isEmailEnabled());
        status.put("emailConfigured", emailService.isEmailConfigured());
        return Result.ok(status);
    }

    @PostMapping("/email/test")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> testEmail(@RequestBody Map<String, String> body) {
        String to = body.get("to");
        if (to == null || to.isBlank()) {
            throw new IllegalArgumentException("收件人邮箱不能为空");
        }
        if (!emailService.isEmailConfigured()) {
            return Result.ok(Map.of("success", false, "message", "邮件服务未配置，请先在环境变量中设置 MAIL_USERNAME 和 MAIL_PASSWORD"));
        }
        if (!emailService.isEmailEnabled()) {
            return Result.ok(Map.of("success", false, "message", "邮件通知未启用，请在系统参数配置中开启 email.notification_enabled"));
        }
        try {
            emailService.sendSimpleEmailSync(to, "【在线考试平台】邮件测试", "这是一封测试邮件，如果您收到此邮件，说明邮件服务配置成功！");
            return Result.ok(Map.of("success", true, "message", "测试邮件已发送，请检查收件箱"));
        } catch (Exception e) {
            return Result.ok(Map.of("success", false, "message", "发送失败: " + e.getMessage()));
        }
    }
}
