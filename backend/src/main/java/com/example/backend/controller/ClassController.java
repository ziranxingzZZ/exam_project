package com.example.backend.controller;

import com.example.backend.common.AuditLog;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.course.Class;
import com.example.backend.course.ClassService;
import com.example.backend.course.dto.CreateClassRequest;
import com.example.backend.course.dto.UpdateClassRequest;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/classes")
public class ClassController {
    private final ClassService classService;

    public ClassController(ClassService classService) {
        this.classService = classService;
    }

    @GetMapping
    public Result<List<Class>> list() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Class> classes = classService.listForActor(actor);
        return Result.ok(classes);
    }

    @GetMapping("/page")
    public PageResult<Class> listPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String keyword) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        return classService.listForActorPaged(actor, page, size, courseId, keyword);
    }

    @GetMapping("/{classId}")
    public Result<Class> get(@PathVariable Long classId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classService.assertCanViewClass(actor, classId);
        Class clazz = classService.getByIdOrThrow(classId);
        return Result.ok(clazz);
    }

    @GetMapping("/course/{courseId}")
    public Result<List<Class>> listByCourse(@PathVariable Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Class> classes = classService.listByCourse(actor, courseId);
        return Result.ok(classes);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "创建班级")
    public Result<Class> create(@Valid @RequestBody CreateClassRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Class clazz = classService.create(actor, request);
        return Result.ok("班级创建成功", clazz);
    }

    @PutMapping("/{classId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "更新班级")
    public Result<Class> update(@PathVariable Long classId, @Valid @RequestBody UpdateClassRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Class clazz = classService.update(actor, classId, request);
        return Result.ok("班级更新成功", clazz);
    }

    @DeleteMapping("/{classId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "删除班级")
    public Result<Void> delete(@PathVariable Long classId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classService.delete(actor, classId);
        return Result.ok("班级删除成功", null);
    }

    @PostMapping("/{classId}/students/{studentId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "添加班级学生")
    public Result<Void> addStudent(@PathVariable Long classId, @PathVariable Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classService.addStudentToClass(actor, classId, studentId);
        return Result.ok("学生添加成功", null);
    }

    @DeleteMapping("/{classId}/students/{studentId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "移除班级学生")
    public Result<Void> removeStudent(@PathVariable Long classId, @PathVariable Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classService.removeStudentFromClass(actor, classId, studentId);
        return Result.ok("学生移除成功", null);
    }

    @PostMapping("/{classId}/students/batch")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "批量添加班级学生")
    public Result<Void> batchAddStudents(@PathVariable Long classId, @RequestBody List<Long> studentIds) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classService.batchAddStudentsToClass(actor, classId, studentIds);
        return Result.ok("学生批量添加成功", null);
    }

    @GetMapping("/{classId}/students")
    public Result<List<Long>> getStudents(@PathVariable Long classId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Long> studentIds = classService.getStudentIdsForClass(actor, classId);
        return Result.ok(studentIds);
    }
}
