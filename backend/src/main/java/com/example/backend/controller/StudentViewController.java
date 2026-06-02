package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.course.Class;
import com.example.backend.course.Course;
import com.example.backend.course.StudentViewService;
import com.example.backend.course.dto.CourseDashboard;
import com.example.backend.course.dto.NotificationSummary;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/student")
@PreAuthorize("hasRole('STUDENT')")
public class StudentViewController {
    private final StudentViewService studentViewService;

    public StudentViewController(StudentViewService studentViewService) {
        this.studentViewService = studentViewService;
    }

    @GetMapping("/courses")
    public Result<List<Course>> getMyCourses() {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        List<Course> courses = studentViewService.getStudentEnrolledCourses(student);
        return Result.ok(courses);
    }

    @GetMapping("/classes")
    public Result<List<Class>> getMyClasses() {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        List<Class> classes = studentViewService.getStudentEnrolledClasses(student);
        return Result.ok(classes);
    }

    @GetMapping("/courses/{courseId}/detail")
    public Result<StudentViewService.StudentCourseDetail> getCourseDetail(@PathVariable Long courseId) {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        StudentViewService.StudentCourseDetail detail = studentViewService.getStudentCourseDetail(student, courseId);
        return Result.ok(detail);
    }

    @GetMapping("/classes/{classId}/detail")
    public Result<StudentViewService.StudentClassDetail> getClassDetail(@PathVariable Long classId) {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        StudentViewService.StudentClassDetail detail = studentViewService.getStudentClassDetail(student, classId);
        return Result.ok(detail);
    }

    @GetMapping("/classes/{classId}/classmates")
    public Result<List<StudentViewService.UserSummary>> getClassmates(@PathVariable Long classId) {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        List<StudentViewService.UserSummary> classmates = studentViewService.getClassmates(student, classId);
        return Result.ok(classmates);
    }

    @GetMapping("/courses/{courseId}/dashboard")
    public Result<CourseDashboard> getCourseDashboard(@PathVariable Long courseId) {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        CourseDashboard dashboard = studentViewService.getCourseDashboard(student, courseId);
        return Result.ok(dashboard);
    }

    @GetMapping("/notifications")
    public Result<List<NotificationSummary>> getMyNotifications(
            @RequestParam(defaultValue = "20") int limit) {
        ExamUserDetails student = SecurityUtil.currentUserOrThrow();
        List<NotificationSummary> notifications = studentViewService.getMyNotifications(student, limit);
        return Result.ok(notifications);
    }
}
