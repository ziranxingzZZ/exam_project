package com.example.backend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.Result;
import com.example.backend.exam.AntiCheatService;
import com.example.backend.exam.ExamIncident;
import com.example.backend.exam.ExamTakingService;
import com.example.backend.exam.dto.ExamPaperResponse;
import com.example.backend.exam.dto.ExamResultResponse;
import com.example.backend.exam.dto.ExamRunRequest;
import com.example.backend.exam.dto.ExamSubmissionResponse;
import com.example.backend.exam.dto.ExamSubmitRequest;
import com.example.backend.exam.dto.SaveDraftRequest;
import com.example.backend.exam.dto.ViolationReportRequest;
import com.example.backend.mapper.ExamIncidentMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/exams")
@PreAuthorize("hasRole('STUDENT')")
public class ExamTakingController {
    private final ExamTakingService examTakingService;
    private final AntiCheatService antiCheatService;
    private final ExamIncidentMapper incidentMapper;

    public ExamTakingController(ExamTakingService examTakingService, AntiCheatService antiCheatService, ExamIncidentMapper incidentMapper) {
        this.examTakingService = examTakingService;
        this.antiCheatService = antiCheatService;
        this.incidentMapper = incidentMapper;
    }

    @PostMapping("/{examId}/enter")
    public Result<ExamPaperResponse> enter(@PathVariable Long examId, HttpServletRequest httpRequest) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ExamPaperResponse paper = examTakingService.enterAndGetPaper(actor, examId, httpRequest);
        return Result.ok(paper);
    }

    @GetMapping("/{examId}/drafts")
    public Result<Map<Long, String>> drafts(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        return Result.ok(examTakingService.listDrafts(actor, examId));
    }

    @GetMapping("/{examId}/drafts/{questionId}")
    public Result<String> getDraft(@PathVariable Long examId, @PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String content = examTakingService.getDraft(actor, examId, questionId);
        return Result.ok(content);
    }

    @PutMapping("/{examId}/drafts/{questionId}")
    public Result<Void> saveDraft(@PathVariable Long examId, @PathVariable Long questionId, @Valid @RequestBody SaveDraftRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examTakingService.saveDraft(actor, examId, questionId, request);
        return Result.ok();
    }

    @PostMapping("/{examId}/run")
    public Result<Object> run(@PathVariable Long examId, @Valid @RequestBody ExamRunRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Object result = examTakingService.runPublicCases(actor, examId, request);
        return Result.ok(result);
    }

    @PostMapping("/{examId}/submit")
    public Result<ExamSubmissionResponse> submit(@PathVariable Long examId, @Valid @RequestBody ExamSubmitRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ExamSubmissionResponse submission = examTakingService.submitAnswer(actor, examId, request);
        return Result.ok(submission);
    }

    @GetMapping("/{examId}/submissions")
    public Result<List<ExamSubmissionResponse>> submissions(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        return Result.ok(examTakingService.listMySubmissions(actor, examId));
    }

    @PostMapping("/{examId}/finish")
    public Result<ExamResultResponse> finish(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ExamResultResponse result = examTakingService.finishAndGetResult(actor, examId);
        return Result.ok(result);
    }

    @GetMapping("/{examId}/result")
    public Result<ExamResultResponse> getResult(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ExamResultResponse result = examTakingService.getMyResult(actor, examId);
        return Result.ok(result);
    }

    @PostMapping("/report-violation")
    public Result<Void> reportViolation(@Valid @RequestBody ViolationReportRequest request, HttpServletRequest httpRequest) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        antiCheatService.recordViolation(actor, request.getExamId(), request.getViolationType(),
                request.getDetail(), request.getTimestamp(), httpRequest);
        return Result.ok();
    }

    @GetMapping("/{examId}/incidents")
    public Result<List<ExamIncident>> getIncidents(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<ExamIncident> incidents = incidentMapper.selectList(
                new QueryWrapper<ExamIncident>()
                        .eq("exam_id", examId)
                        .eq("student_id", actor.getUserId())
                        .orderByDesc("created_at"));
        return Result.ok(incidents);
    }
}
