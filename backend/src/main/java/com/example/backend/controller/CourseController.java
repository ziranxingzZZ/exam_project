package com.example.backend.controller;

import com.example.backend.common.AuditLog;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.course.Course;
import com.example.backend.course.CourseService;
import com.example.backend.course.dto.CreateCourseRequest;
import com.example.backend.course.dto.UpdateCourseRequest;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/courses")
public class CourseController {
    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping
    public Result<List<Course>> list() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Course> courses = courseService.listForActor(actor);
        return Result.ok(courses);
    }

    @GetMapping("/page")
    public PageResult<Course> listPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        return courseService.listForActorPaged(actor, page, size, keyword);
    }

    @GetMapping("/{courseId}")
    public Result<Course> get(@PathVariable Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseService.assertCanViewCourse(actor, courseId);
        Course course = courseService.getByIdOrThrow(courseId);
        return Result.ok(course);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "创建课程")
    public Result<Course> create(@Valid @RequestBody CreateCourseRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Course course = courseService.create(actor, request);
        return Result.ok("课程创建成功", course);
    }

    @PutMapping("/{courseId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "更新课程")
    public Result<Course> update(@PathVariable Long courseId, @Valid @RequestBody UpdateCourseRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Course course = courseService.update(actor, courseId, request);
        return Result.ok("课程更新成功", course);
    }

    @DeleteMapping("/{courseId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "删除课程")
    public Result<Void> delete(@PathVariable Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseService.delete(actor, courseId);
        return Result.ok("课程删除成功", null);
    }

    @PostMapping("/{courseId}/teachers/{teacherId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "课程管理", operation = "添加课程教师")
    public Result<Void> addTeacher(@PathVariable Long courseId, @PathVariable Long teacherId) {
        courseService.addTeacherToCourse(courseId, teacherId);
        return Result.ok("教师添加成功", null);
    }

    @DeleteMapping("/{courseId}/teachers/{teacherId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "课程管理", operation = "移除课程教师")
    public Result<Void> removeTeacher(@PathVariable Long courseId, @PathVariable Long teacherId) {
        courseService.removeTeacherFromCourse(courseId, teacherId);
        return Result.ok("教师移除成功", null);
    }

    @GetMapping("/{courseId}/teachers")
    public Result<List<Long>> getTeachers(@PathVariable Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseService.assertCanViewCourse(actor, courseId);
        List<Long> teacherIds = courseService.getTeacherIdsForCourse(courseId);
        return Result.ok(teacherIds);
    }

    @PostMapping("/{courseId}/publish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "发布课程")
    public Result<Void> publishCourse(@PathVariable Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseService.publishCourse(actor, courseId);
        return Result.ok("课程发布成功", null);
    }

    @PostMapping("/{courseId}/unpublish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "课程管理", operation = "取消发布课程")
    public Result<Void> unpublishCourse(@PathVariable Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        courseService.unpublishCourse(actor, courseId);
        return Result.ok("课程取消发布成功", null);
    }
}
