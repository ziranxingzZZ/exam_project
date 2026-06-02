package com.example.backend.controller;

import com.example.backend.analytics.TeacherAnalyticsService;
import com.example.backend.common.Result;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teacher/analytics")
@PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
public class TeacherAnalyticsController {

    private final TeacherAnalyticsService teacherAnalyticsService;

    public TeacherAnalyticsController(TeacherAnalyticsService teacherAnalyticsService) {
        this.teacherAnalyticsService = teacherAnalyticsService;
    }

    @GetMapping("/overview")
    public Result<Map<String, Object>> getOverview() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Map<String, Object> data = teacherAnalyticsService.getTeacherOverview(actor);
        return Result.ok(data);
    }

    @GetMapping("/exam/{examId}")
    public Result<Map<String, Object>> getExamStatistics(@PathVariable Long examId,
                                                         @RequestParam(required = false) Long classId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Map<String, Object> data = teacherAnalyticsService.getExamStatistics(actor, examId, classId);
        return Result.ok(data);
    }

    @GetMapping("/homework/{homeworkId}")
    public Result<Map<String, Object>> getHomeworkStatistics(@PathVariable Long homeworkId,
                                                              @RequestParam(required = false) Long classId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Map<String, Object> data = teacherAnalyticsService.getHomeworkStatistics(actor, homeworkId, classId);
        return Result.ok(data);
    }

    @GetMapping("/exam/{examId}/questions")
    public Result<List<Map<String, Object>>> getQuestionCorrectRate(@PathVariable Long examId,
                                                                     @RequestParam(required = false) Long classId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Map<String, Object>> data = teacherAnalyticsService.getQuestionCorrectRate(actor, examId, classId);
        return Result.ok(data);
    }

    @GetMapping("/exam/{examId}/knowledge-points")
    public Result<List<Map<String, Object>>> getKnowledgePointMastery(@PathVariable Long examId,
                                                                       @RequestParam(required = false) Long classId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Map<String, Object>> data = teacherAnalyticsService.getKnowledgePointMastery(actor, examId, classId);
        return Result.ok(data);
    }

    @GetMapping("/wrong-questions")
    public Result<List<Map<String, Object>>> getHighFrequencyWrongQuestions(
            @RequestParam(defaultValue = "20") int limit) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Map<String, Object>> data = teacherAnalyticsService.getHighFrequencyWrongQuestions(actor, limit);
        return Result.ok(data);
    }
}
