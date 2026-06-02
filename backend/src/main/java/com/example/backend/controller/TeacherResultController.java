package com.example.backend.controller;

import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.exam.TeacherResultService;
import com.example.backend.exam.dto.ManualScoreRequest;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teacher/exams")
@PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
public class TeacherResultController {
    private final TeacherResultService teacherResultService;

    public TeacherResultController(TeacherResultService teacherResultService) {
        this.teacherResultService = teacherResultService;
    }

    @GetMapping("/{examId}/results")
    public Result<List<Map<String, Object>>> list(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Map<String, Object>> results = teacherResultService.listResults(actor, examId);
        return Result.ok(results);
    }

    @GetMapping("/{examId}/results/page")
    public PageResult<Map<String, Object>> listPaged(
            @PathVariable Long examId,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        return teacherResultService.listResultsPaged(actor, examId, page, size);
    }

    @GetMapping("/{examId}/submissions")
    public Result<List<Map<String, Object>>> submissions(@PathVariable Long examId, @RequestParam(required = false) Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Map<String, Object>> submissions = teacherResultService.listSubmissions(actor, examId, studentId);
        return Result.ok(submissions);
    }

    @PutMapping("/{examId}/results/{studentId}")
    public Result<Void> setManualScore(@PathVariable Long examId, @PathVariable Long studentId, @Valid @RequestBody ManualScoreRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        teacherResultService.setManualScore(actor, examId, studentId, request.manualScore());
        return Result.ok("人工评分成功", null);
    }

    @GetMapping("/{examId}/results/export")
    public ResponseEntity<byte[]> export(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        byte[] bytes = teacherResultService.exportExcel(actor, examId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=results.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }
}
