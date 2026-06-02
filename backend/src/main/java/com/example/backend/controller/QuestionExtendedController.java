package com.example.backend.controller;

import com.example.backend.common.AuditLog;
import com.example.backend.common.Result;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionExtendedService;
import com.example.backend.question.QuestionSolution;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.question.QuestionType;
import com.example.backend.question.QuestionService;
import com.example.backend.question.dto.TestCaseResponse;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.validation.Valid;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/questions")
public class QuestionExtendedController {
    private final QuestionExtendedService questionExtendedService;
    private final QuestionService questionService;

    public QuestionExtendedController(QuestionExtendedService questionExtendedService, QuestionService questionService) {
        this.questionExtendedService = questionExtendedService;
        this.questionService = questionService;
    }

    @GetMapping("/{questionId}/public-testcases")
    public Result<List<TestCaseResponse>> listPublicTestCases(@PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        if (!questionService.canViewQuestion(actor, questionId)) {
            throw new IllegalStateException("无权访问该题目");
        }
        List<TestCaseResponse> testCases = questionService.listPublicTestCases(questionId).stream()
                .map(TestCaseResponse::fromEntity)
                .toList();
        return Result.ok(testCases);
    }

    @PostMapping("/{questionId}/publish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "发布题目")
    public Result<Void> publishQuestion(@PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionExtendedService.publishQuestion(actor, questionId);
        return Result.ok("题目发布成功", null);
    }

    @PostMapping("/{questionId}/unpublish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "取消发布题目")
    public Result<Void> unpublishQuestion(@PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionExtendedService.unpublishQuestion(actor, questionId);
        return Result.ok("题目取消发布成功", null);
    }

    @PutMapping("/{questionId}/explanation")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "更新题目解析")
    public Result<Void> updateExplanation(@PathVariable Long questionId, @Valid @RequestBody UpdateExplanationRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionExtendedService.updateQuestionExplanation(actor, questionId, request.getExplanationText(), request.getExplanationImageUrl(), request.getExplanationPdfUrl());
        return Result.ok("题目解析更新成功", null);
    }

    @GetMapping("/{questionId}/solutions")
    public Result<List<QuestionSolution>> listSolutions(@PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<QuestionSolution> solutions = questionExtendedService.listSolutionsForQuestion(actor, questionId);
        return Result.ok(solutions);
    }

    @PostMapping("/{questionId}/solutions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "创建题目解法")
    public Result<QuestionSolution> createSolution(@PathVariable Long questionId, @Valid @RequestBody CreateSolutionRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        QuestionSolution solution = questionExtendedService.createSolution(actor, questionId, request.getLanguageId(), request.getSolutionName(), request.getSourceCode(), request.getExplanation(), request.getIsPrimary());
        return Result.ok("题目解法创建成功", solution);
    }

    @PutMapping("/solutions/{solutionId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "更新题目解法")
    public Result<QuestionSolution> updateSolution(@PathVariable Long solutionId, @Valid @RequestBody UpdateSolutionRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        QuestionSolution solution = questionExtendedService.updateSolution(actor, solutionId, request.getLanguageId(), request.getSolutionName(), request.getSourceCode(), request.getExplanation(), request.getIsPrimary());
        return Result.ok("题目解法更新成功", solution);
    }

    @DeleteMapping("/solutions/{solutionId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "删除题目解法")
    public Result<Void> deleteSolution(@PathVariable Long solutionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionExtendedService.deleteSolution(actor, solutionId);
        return Result.ok("题目解法删除成功", null);
    }

    @PutMapping("/solutions/{solutionId}/primary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "设置主解法")
    public Result<Void> setPrimarySolution(@PathVariable Long solutionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionExtendedService.setPrimarySolution(actor, solutionId);
        return Result.ok("设置主解法成功", null);
    }

    @PostMapping("/{questionId}/favorite")
    @AuditLog(module = "题库管理", operation = "收藏题目")
    public Result<Void> favoriteQuestion(@PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionExtendedService.favoriteQuestion(actor, questionId);
        return Result.ok("题目收藏成功", null);
    }

    @DeleteMapping("/{questionId}/favorite")
    @AuditLog(module = "题库管理", operation = "取消收藏题目")
    public Result<Void> unfavoriteQuestion(@PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionExtendedService.unfavoriteQuestion(actor, questionId);
        return Result.ok("题目取消收藏成功", null);
    }

    @GetMapping("/{questionId}/favorite")
    public Result<Boolean> isQuestionFavorited(@PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        boolean favorited = questionExtendedService.isQuestionFavorited(actor, questionId);
        return Result.ok(favorited);
    }

    @GetMapping("/favorites")
    public Result<List<Question>> listFavoriteQuestions() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Question> questions = questionExtendedService.listFavoriteQuestions(actor);
        return Result.ok(questions);
    }

    @GetMapping("/search")
    public Result<List<Question>> searchQuestions(
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) QuestionType type,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) Integer published,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Question> questions = questionExtendedService.searchQuestions(actor, courseId, type, difficulty, published, keyword, startTime, endTime);
        return Result.ok(questions);
    }

    @PostMapping("/{questionId}/share")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "共享题目")
    public Result<Void> shareQuestion(@PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionExtendedService.shareQuestion(actor, questionId);
        return Result.ok("题目已共享", null);
    }

    @DeleteMapping("/{questionId}/share")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "取消共享题目")
    public Result<Void> unshareQuestion(@PathVariable Long questionId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionExtendedService.unshareQuestion(actor, questionId);
        return Result.ok("已取消共享", null);
    }

    @GetMapping("/shared/my")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    public Result<List<Question>> listMySharedQuestions() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Question> questions = questionExtendedService.listMySharedQuestions(actor);
        return Result.ok(questions);
    }

    @GetMapping("/shared")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    public Result<List<Question>> listSharedQuestions(
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) QuestionType type,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) String keyword) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Question> questions = questionExtendedService.listSharedQuestions(actor, courseId, type, difficulty, keyword);
        return Result.ok(questions);
    }

    @PostMapping("/import-file")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "批量导入题目")
    public Result<QuestionExtendedService.QuestionImportResult> importQuestions(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        QuestionExtendedService.QuestionImportResult result = questionExtendedService.importQuestions(actor, file, courseId);
        return Result.ok("导入完成", result);
    }

    @PostMapping("/import-extended-json")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "题库管理", operation = "JSON批量导入题目")
    public Result<QuestionExtendedService.QuestionImportResult> importQuestionsFromJson(
            @RequestBody List<QuestionExtendedService.QuestionImportDto> questions,
            @RequestParam(required = false) Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        QuestionExtendedService.QuestionImportResult result = questionExtendedService.importQuestionsFromJson(actor, questions, courseId);
        return Result.ok("导入完成", result);
    }

    @PostMapping("/export")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    public ResponseEntity<byte[]> exportQuestions(@RequestBody List<Long> questionIds) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        byte[] data = questionExtendedService.exportQuestions(actor, questionIds);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", "questions.xlsx");
        
        return ResponseEntity.ok()
                .headers(headers)
                .body(data);
    }

    @Data
    public static class UpdateExplanationRequest {
        private String explanationText;
        private String explanationImageUrl;
        private String explanationPdfUrl;
    }

    @Data
    public static class CreateSolutionRequest {
        private Integer languageId;
        private String solutionName;
        private String sourceCode;
        private String explanation;
        private Boolean isPrimary;
    }

    @Data
    public static class UpdateSolutionRequest {
        private Integer languageId;
        private String solutionName;
        private String sourceCode;
        private String explanation;
        private Boolean isPrimary;
    }
}
