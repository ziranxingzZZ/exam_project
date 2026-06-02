package com.example.backend.controller;

import com.example.backend.common.AuditLog;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionService;
import com.example.backend.question.dto.BatchUpdateQuestionRequest;
import com.example.backend.question.dto.BatchUpdateQuestionResult;
import com.example.backend.question.dto.BulkImportQuestionItem;
import com.example.backend.question.dto.BulkImportResult;
import com.example.backend.question.dto.CreateQuestionRequest;
import com.example.backend.question.dto.QuestionResponse;
import com.example.backend.question.dto.TestCaseRequest;
import com.example.backend.question.dto.TestCaseResponse;
import com.example.backend.question.dto.UpdateQuestionRequest;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.validation.Valid;
import lombok.Data;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/questions")
public class QuestionController {
    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<List<QuestionResponse>> list() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<QuestionResponse> questions = questionService.listForActor(actor).stream()
                .map(QuestionResponse::fromEntity)
                .toList();
        return Result.ok(questions);
    }

    @GetMapping("/page")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public PageResult<QuestionResponse> listPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long knowledgePointId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        PageResult<Question> pr = questionService.listForActorPaged(actor, page, size, keyword, type, difficulty, courseId, knowledgePointId);
        List<QuestionResponse> records = pr.getRecords().stream().map(QuestionResponse::fromEntity).toList();
        return PageResult.ok(records, pr.getTotal(), pr.getPage(), pr.getSize());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN','STUDENT')")
    public Result<QuestionResponse> get(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        if (!questionService.canViewQuestion(actor, id)) {
            throw new IllegalStateException("无权访问该题目");
        }
        Question question = questionService.getByIdOrThrow(id);
        return Result.ok(QuestionResponse.fromEntity(question));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "创建题目")
    public Result<QuestionResponse> create(@Valid @RequestBody CreateQuestionRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Question question = questionService.create(actor, request);
        return Result.ok("题目创建成功", QuestionResponse.fromEntity(question));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "更新题目")
    public Result<QuestionResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateQuestionRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Question question = questionService.update(actor, id, request);
        return Result.ok("题目更新成功", QuestionResponse.fromEntity(question));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "删除题目")
    public Result<Void> delete(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionService.delete(actor, id);
        return Result.ok("题目删除成功", null);
    }

    @DeleteMapping("/batch")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "批量删除题目")
    @Transactional
    public Result<Void> batchDelete(@RequestBody List<Long> ids) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        for (Long id : ids) {
            questionService.delete(actor, id);
        }
        return Result.ok("批量删除成功", null);
    }

    @PutMapping("/batch/publish")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "批量上架题目")
    public Result<Void> batchPublish(@RequestBody List<Long> ids) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionService.batchPublish(actor, ids);
        return Result.ok("批量上架成功", null);
    }

    @PutMapping("/batch/unpublish")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "批量下架题目")
    public Result<Void> batchUnpublish(@RequestBody List<Long> ids) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionService.batchUnpublish(actor, ids);
        return Result.ok("批量下架成功", null);
    }

    @PutMapping("/batch/update")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "批量编辑题目")
    public Result<BatchUpdateQuestionResult> batchUpdate(@Valid @RequestBody BatchUpdateQuestionRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        BatchUpdateQuestionResult result = questionService.batchUpdate(actor, request);
        String message = String.format("批量编辑完成：成功 %d / %d", result.successCount(), result.total());
        return Result.ok(message, result);
    }

    @GetMapping("/{id}/testcases")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<List<TestCaseResponse>> listTestCases(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<TestCaseResponse> testCases = questionService.listTestCasesForOwner(actor, id).stream()
                .map(TestCaseResponse::fromEntity)
                .toList();
        return Result.ok(testCases);
    }

    @PutMapping("/{id}/testcases")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<Void> replaceTestCases(@PathVariable Long id, @Valid @RequestBody List<TestCaseRequest> testCases) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionService.replaceTestCases(actor, id, testCases);
        return Result.ok("测试用例更新成功", null);
    }

    @PostMapping("/import-json")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<List<QuestionResponse>> batchImport(@Valid @RequestBody List<CreateQuestionRequest> requests) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<QuestionResponse> created = requests.stream()
                .map(req -> QuestionResponse.fromEntity(questionService.create(actor, req)))
                .toList();
        return Result.ok("批量导入成功", created);
    }

    @PostMapping("/bulk-import")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "从JSON批量导入题目")
    public Result<BulkImportResult> bulkImportFromJson(@Valid @RequestBody List<BulkImportQuestionItem> items) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        BulkImportResult result = questionService.bulkImport(actor, items);
        String message = String.format("批量导入完成：成功 %d / %d", result.successCount(), result.total());
        return Result.ok(message, result);
    }

    @PostMapping("/{id}/share-to-user")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "分享题目")
    public Result<Void> shareQuestion(@PathVariable Long id, @Valid @RequestBody ShareQuestionRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionService.shareQuestion(actor, id, request.getTargetUserId(), request.getPermissionType());
        return Result.ok("题目分享成功", null);
    }

    @DeleteMapping("/{id}/share/{targetUserId}/{permissionType}")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "题库管理", operation = "取消分享题目")
    public Result<Void> unshareQuestion(
            @PathVariable Long id,
            @PathVariable Long targetUserId,
            @PathVariable String permissionType) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        questionService.unshareQuestion(actor, id, targetUserId, permissionType);
        return Result.ok("取消分享成功", null);
    }

    @Data
    public static class ShareQuestionRequest {
        private Long targetUserId;
        private String permissionType;
    }
}

