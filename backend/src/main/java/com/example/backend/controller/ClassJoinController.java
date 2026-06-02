package com.example.backend.controller;

import com.example.backend.common.AuditLog;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.course.ClassJoinRequest;
import com.example.backend.course.ClassJoinService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/class-join")
public class ClassJoinController {
    private final ClassJoinService classJoinService;

    public ClassJoinController(ClassJoinService classJoinService) {
        this.classJoinService = classJoinService;
    }

    @GetMapping("/courses/search")
    @PreAuthorize("hasRole('STUDENT')")
    public PageResult<Map<String, Object>> searchPublishedCourses(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return classJoinService.searchPublishedCourses(keyword, page, size);
    }

    @GetMapping("/classes/search")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> searchClasses(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long courseId) {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        if (courseId != null) {
            return Result.ok(classJoinService.searchClassesByCourse(courseId, student.getUserId()));
        }
        return Result.ok(classJoinService.searchClasses(keyword, student.getUserId()));
    }

    @GetMapping("/courses/{courseId}/classes")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> getClassesByCourse(@PathVariable Long courseId) {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        return Result.ok(classJoinService.searchClassesByCourse(courseId, student.getUserId()));
    }

    @PostMapping("/requests")
    @PreAuthorize("hasRole('STUDENT')")
    @AuditLog(module = "班级加入", operation = "提交加入申请")
    public Result<ClassJoinRequest> submitJoinRequest(
            @RequestParam Long classId,
            @RequestParam(required = false) String message) {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        ClassJoinRequest request = classJoinService.submitJoinRequest(student.getUserId(), classId, message);
        return Result.ok("申请已提交，请等待审核", request);
    }

    @GetMapping("/my-requests")
    @PreAuthorize("hasRole('STUDENT')")
    public PageResult<Map<String, Object>> getMyJoinRequests(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        return classJoinService.getMyJoinRequests(student.getUserId(), page, size);
    }

    @GetMapping("/pending-requests")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public PageResult<Map<String, Object>> getPendingRequests(
            @RequestParam(required = false) Long classId,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        return classJoinService.getPendingRequestsForTeacher(actor, classId, page, size);
    }

    @PostMapping("/requests/{requestId}/approve")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    @AuditLog(module = "班级加入", operation = "批准加入申请")
    public Result<Void> approveJoinRequest(@PathVariable Long requestId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classJoinService.approveJoinRequest(actor, requestId);
        return Result.ok("已批准申请", null);
    }

    @PostMapping("/requests/{requestId}/reject")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    @AuditLog(module = "班级加入", operation = "拒绝加入申请")
    public Result<Void> rejectJoinRequest(
            @PathVariable Long requestId,
            @RequestParam(required = false) String reason) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classJoinService.rejectJoinRequest(actor, requestId, reason);
        return Result.ok("已拒绝申请", null);
    }

    @PostMapping("/classes/{classId}/students/by-username")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    @AuditLog(module = "班级管理", operation = "通过用户名添加学生")
    public Result<Void> addStudentByUsername(
            @PathVariable Long classId,
            @RequestParam String username) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classJoinService.addStudentByUsername(actor, classId, username);
        return Result.ok("学生添加成功", null);
    }

    @PostMapping("/classes/{classId}/students/batch-by-usernames")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    @AuditLog(module = "班级管理", operation = "批量通过用户名添加学生")
    public Result<Void> batchAddStudentsByUsernames(
            @PathVariable Long classId,
            @RequestBody List<String> usernames) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classJoinService.batchAddStudentsByUsernames(actor, classId, usernames);
        return Result.ok("学生批量添加成功", null);
    }

    @GetMapping("/students/search")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<Map<String, Object>>> searchPlatformStudents(
            @RequestParam(required = false) String keyword) {
        return Result.ok(classJoinService.searchPlatformStudents(keyword));
    }
}
