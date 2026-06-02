package com.example.backend.controller;

import com.example.backend.common.AuditLog;
import com.example.backend.common.Result;
import com.example.backend.course.CourseExtendedService;
import com.example.backend.course.CourseOutline;
import com.example.backend.course.KnowledgePoint;
import com.example.backend.course.CourseNotice;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.validation.Valid;
import lombok.Data;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/courses")
public class CourseExtendedController {
    private final CourseExtendedService courseExtendedService;

    public CourseExtendedController(CourseExtendedService courseExtendedService) {
        this.courseExtendedService = courseExtendedService;
    }

    @GetMapping("/{courseId}/outlines")
    public Result<List<CourseOutline>> listOutlines(@PathVariable Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<CourseOutline> outlines = courseExtendedService.listOutlinesForCourse(actor, courseId);
        return Result.ok(outlines);
    }

    @PostMapping("/{courseId}/outlines")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "创建课程大纲")
    public Result<CourseOutline> createOutline(@PathVariable Long courseId, @Valid @RequestBody CreateOutlineRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        CourseOutline outline = courseExtendedService.createOutline(actor, courseId, request.getTitle(), request.getContent(), request.getVersion());
        return Result.ok("课程大纲创建成功", outline);
    }

    @PutMapping("/outlines/{outlineId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "更新课程大纲")
    public Result<CourseOutline> updateOutline(@PathVariable Long outlineId, @Valid @RequestBody UpdateOutlineRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        CourseOutline outline = courseExtendedService.updateOutline(actor, outlineId, request.getTitle(), request.getContent(), request.getVersion());
        return Result.ok("课程大纲更新成功", outline);
    }

    @DeleteMapping("/outlines/{outlineId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "删除课程大纲")
    public Result<Void> deleteOutline(@PathVariable Long outlineId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseExtendedService.deleteOutline(actor, outlineId);
        return Result.ok("课程大纲删除成功", null);
    }

    @GetMapping("/{courseId}/knowledge-points")
    public Result<List<KnowledgePoint>> listKnowledgePoints(@PathVariable Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<KnowledgePoint> points = courseExtendedService.listKnowledgePointsForCourse(actor, courseId);
        return Result.ok(points);
    }

    @PostMapping("/{courseId}/knowledge-points")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "创建知识点")
    public Result<KnowledgePoint> createKnowledgePoint(@PathVariable Long courseId, @Valid @RequestBody CreateKnowledgePointRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        KnowledgePoint point = courseExtendedService.createKnowledgePoint(actor, courseId, request.getParentId(), request.getName(), request.getDescription(), request.getOrderIndex());
        return Result.ok("知识点创建成功", point);
    }

    @PutMapping("/knowledge-points/{kpId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "更新知识点")
    public Result<KnowledgePoint> updateKnowledgePoint(@PathVariable Long kpId, @Valid @RequestBody UpdateKnowledgePointRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        KnowledgePoint point = courseExtendedService.updateKnowledgePoint(actor, kpId, request.getParentId(), request.getName(), request.getDescription(), request.getOrderIndex());
        return Result.ok("知识点更新成功", point);
    }

    @DeleteMapping("/knowledge-points/{kpId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "删除知识点")
    public Result<Void> deleteKnowledgePoint(@PathVariable Long kpId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseExtendedService.deleteKnowledgePoint(actor, kpId);
        return Result.ok("知识点删除成功", null);
    }

    @GetMapping("/{courseId}/notices")
    public Result<List<CourseNotice>> listNotices(@PathVariable Long courseId, @RequestParam(required = false) String noticeType) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<CourseNotice> notices = courseExtendedService.listNoticesForCourse(actor, courseId, noticeType);
        return Result.ok(notices);
    }

    @PostMapping("/{courseId}/notices")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "创建课程通知")
    public Result<CourseNotice> createNotice(@PathVariable Long courseId, @Valid @RequestBody CreateNoticeRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        CourseNotice notice = courseExtendedService.createNotice(actor, courseId, request.getTitle(), request.getContent(), request.getNoticeType(), request.getPriority(), request.getPublishAt());
        return Result.ok("课程通知创建成功", notice);
    }

    @PutMapping("/notices/{noticeId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "更新课程通知")
    public Result<CourseNotice> updateNotice(@PathVariable Long noticeId, @Valid @RequestBody UpdateNoticeRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        CourseNotice notice = courseExtendedService.updateNotice(actor, noticeId, request.getTitle(), request.getContent(), request.getNoticeType(), request.getPriority(), request.getPublishAt());
        return Result.ok("课程通知更新成功", notice);
    }

    @PostMapping("/notices/{noticeId}/publish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "发布课程通知")
    public Result<Void> publishNotice(@PathVariable Long noticeId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseExtendedService.publishNotice(actor, noticeId);
        return Result.ok("课程通知发布成功", null);
    }

    @DeleteMapping("/notices/{noticeId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "删除课程通知")
    public Result<Void> deleteNotice(@PathVariable Long noticeId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseExtendedService.deleteNotice(actor, noticeId);
        return Result.ok("课程通知删除成功", null);
    }

    @PostMapping("/notices/{noticeId}/read")
    public Result<Void> markNoticeRead(@PathVariable Long noticeId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseExtendedService.markNoticeRead(actor, noticeId);
        return Result.ok("已标记为已读", null);
    }

    @Data
    public static class CreateOutlineRequest {
        @jakarta.validation.constraints.NotBlank(message = "大纲标题不能为空")
        private String title;
        private String content;
        private String version;
    }

    @Data
    public static class UpdateOutlineRequest {
        @jakarta.validation.constraints.NotBlank(message = "大纲标题不能为空")
        private String title;
        private String content;
        private String version;
    }

    @Data
    public static class CreateKnowledgePointRequest {
        private Long parentId;
        @jakarta.validation.constraints.NotBlank(message = "知识点名称不能为空")
        private String name;
        private String description;
        private Integer orderIndex;
    }

    @Data
    public static class UpdateKnowledgePointRequest {
        private Long parentId;
        @jakarta.validation.constraints.NotBlank(message = "知识点名称不能为空")
        private String name;
        private String description;
        private Integer orderIndex;
    }

    @Data
    public static class CreateNoticeRequest {
        @jakarta.validation.constraints.NotBlank(message = "通知标题不能为空")
        private String title;
        @jakarta.validation.constraints.NotBlank(message = "通知内容不能为空")
        private String content;
        private String noticeType;
        private String priority;
        private LocalDateTime publishAt;
    }

    @Data
    public static class UpdateNoticeRequest {
        @jakarta.validation.constraints.NotBlank(message = "通知标题不能为空")
        private String title;
        @jakarta.validation.constraints.NotBlank(message = "通知内容不能为空")
        private String content;
        private String noticeType;
        private String priority;
        private LocalDateTime publishAt;
    }
}
