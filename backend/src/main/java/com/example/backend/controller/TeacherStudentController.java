package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.course.ClassStudentImportService;
import com.example.backend.course.ClassStudentImportService.ClassStudentImportResult;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.TeacherStudentPermissionService;
import com.example.backend.user.dto.UserResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teacher/students")
public class TeacherStudentController {
    private final TeacherStudentPermissionService teacherStudentPermissionService;
    private final ClassStudentImportService classStudentImportService;

    public TeacherStudentController(TeacherStudentPermissionService teacherStudentPermissionService, ClassStudentImportService classStudentImportService) {
        this.teacherStudentPermissionService = teacherStudentPermissionService;
        this.classStudentImportService = classStudentImportService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<UserResponse>> getMyStudents() {
        ExamUserDetails teacher = SecurityUtil.currentUserOrThrow();
        List<UserResponse> students = teacherStudentPermissionService.getStudentsForTeacher(teacher);
        return Result.ok(students);
    }

    @GetMapping("/class/{classId}")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<UserResponse>> getStudentsByClass(@PathVariable Long classId) {
        ExamUserDetails teacher = SecurityUtil.currentUserOrThrow();
        List<UserResponse> students = teacherStudentPermissionService.getStudentsForClass(teacher, classId);
        return Result.ok(students);
    }

    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<UserResponse>> searchStudents(@RequestParam String keyword) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<UserResponse> students = teacherStudentPermissionService.searchStudents(actor, keyword);
        return Result.ok(students);
    }

    @PostMapping("/class/{classId}/import")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<ClassStudentImportResult> importStudents(
            @PathVariable Long classId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "createIfNotExists", defaultValue = "true") boolean createIfNotExists) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ClassStudentImportResult result = classStudentImportService.importStudentsToClass(actor, classId, file, createIfNotExists);
        return Result.ok(result);
    }

    @DeleteMapping("/class/{classId}/student/{studentId}")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> removeStudentFromClass(@PathVariable Long classId, @PathVariable Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        teacherStudentPermissionService.removeStudentFromClass(actor, classId, studentId);
        return Result.ok(null);
    }

    @PutMapping("/class/{classId}/student/{studentId}/disable")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> disableStudent(@PathVariable Long classId, @PathVariable Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        teacherStudentPermissionService.disableStudentInClass(actor, classId, studentId);
        return Result.ok(null);
    }

    @PutMapping("/class/{classId}/student/{studentId}/enable")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> enableStudent(@PathVariable Long classId, @PathVariable Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        teacherStudentPermissionService.enableStudentInClass(actor, classId, studentId);
        return Result.ok(null);
    }

    @PostMapping("/class/{classId}/reset-password/{studentId}")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> resetStudentPassword(
            @PathVariable Long classId,
            @PathVariable Long studentId,
            @RequestBody Map<String, String> body) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String newPassword = body.get("newPassword");
        teacherStudentPermissionService.resetStudentPassword(actor, classId, studentId, newPassword);
        return Result.ok(null);
    }
}
