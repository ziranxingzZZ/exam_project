package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.similarity.CodeSimilarityService;
import com.example.backend.similarity.OpenSourceSimilarityService;
import com.example.backend.similarity.dto.SimilarityCheckRequest;
import com.example.backend.similarity.dto.SimilarityResultResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/similarity")
@PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
public class CodeSimilarityController {

    private final CodeSimilarityService similarityService;
    private final OpenSourceSimilarityService openSourceSimilarityService;

    public CodeSimilarityController(CodeSimilarityService similarityService,
                                    OpenSourceSimilarityService openSourceSimilarityService) {
        this.similarityService = similarityService;
        this.openSourceSimilarityService = openSourceSimilarityService;
    }

    @PostMapping("/check")
    public Result<List<SimilarityResultResponse>> checkSimilarity(@RequestBody SimilarityCheckRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<SimilarityResultResponse> results = similarityService.checkSimilarity(actor, request);
        return Result.ok(results);
    }

    @GetMapping("/results/{examId}")
    public Result<List<SimilarityResultResponse>> getSimilarityResults(
            @PathVariable Long examId,
            @RequestParam(required = false) Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<SimilarityResultResponse> results = similarityService.getSimilarityResults(actor, examId, questionId);
        return Result.ok(results);
    }

    @PostMapping("/homework/check")
    public Result<List<SimilarityResultResponse>> checkHomeworkSimilarity(@RequestBody SimilarityCheckRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<SimilarityResultResponse> results = similarityService.checkHomeworkSimilarity(actor, request);
        return Result.ok(results);
    }

    @GetMapping("/homework/results/{homeworkId}")
    public Result<List<SimilarityResultResponse>> getHomeworkSimilarityResults(
            @PathVariable Long homeworkId,
            @RequestParam(required = false) Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<SimilarityResultResponse> results = similarityService.getHomeworkSimilarityResults(actor, homeworkId, questionId);
        return Result.ok(results);
    }

    @PostMapping("/open-source/check")
    public Result<List<SimilarityResultResponse>> checkOpenSource(
            @RequestParam Long examId,
            @RequestParam(required = false) Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<SimilarityResultResponse> results = openSourceSimilarityService.checkAgainstOpenSource(actor, examId, questionId);
        return Result.ok(results);
    }

    @GetMapping("/open-source/results/{examId}")
    public Result<List<SimilarityResultResponse>> getOpenSourceResults(
            @PathVariable Long examId,
            @RequestParam(required = false) Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<SimilarityResultResponse> results = similarityService.getSimilarityResults(actor, examId, questionId);
        return Result.ok(results);
    }

    @PostMapping("/open-source/homework/check")
    public Result<List<SimilarityResultResponse>> checkHomeworkOpenSource(
            @RequestParam Long homeworkId,
            @RequestParam(required = false) Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<SimilarityResultResponse> results = openSourceSimilarityService.checkHomeworkAgainstOpenSource(actor, homeworkId, questionId);
        return Result.ok(results);
    }

    @GetMapping("/open-source/homework/results/{homeworkId}")
    public Result<List<SimilarityResultResponse>> getHomeworkOpenSourceResults(
            @PathVariable Long homeworkId,
            @RequestParam(required = false) Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<SimilarityResultResponse> results = similarityService.getHomeworkSimilarityResults(actor, homeworkId, questionId);
        return Result.ok(results);
    }
}
