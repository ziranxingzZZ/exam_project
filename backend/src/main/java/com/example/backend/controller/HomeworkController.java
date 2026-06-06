package com.example.backend.controller;

import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.homework.*;
import com.example.backend.homework.dto.*;
import com.example.backend.mapper.HomeworkResultMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import com.example.backend.user.dto.UserResponse;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/homework")
public class HomeworkController {
    private final HomeworkService homeworkService;
    private final HomeworkResultMapper homeworkResultMapper;
    private final ObjectMapper objectMapper;

    public HomeworkController(HomeworkService homeworkService, HomeworkResultMapper homeworkResultMapper, ObjectMapper objectMapper) {
        this.homeworkService = homeworkService;
        this.homeworkResultMapper = homeworkResultMapper;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<HomeworkResponse> create(@Valid @RequestBody CreateHomeworkRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Homework homework = homeworkService.create(actor, request);
        return Result.ok(HomeworkResponse.fromEntity(homework));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<HomeworkResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateHomeworkRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Homework homework = homeworkService.update(actor, id, request);
        return Result.ok(HomeworkResponse.fromEntity(homework));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        homeworkService.delete(actor, id);
        return Result.ok(null);
    }

    @GetMapping
    public Result<List<HomeworkResponse>> list() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Homework> homeworks = homeworkService.listForActor(actor);
        List<HomeworkResponse> responses;
        if (actor.getRole() == Role.STUDENT) {
            responses = homeworks.stream().map(h -> {
                HomeworkResult result = homeworkResultMapper.selectOne(
                        new QueryWrapper<HomeworkResult>()
                                .eq("homework_id", h.getId())
                                .eq("student_id", actor.getUserId()));
                return HomeworkResponse.fromEntityWithStudentResult(h, result);
            }).toList();
        } else {
            responses = homeworks.stream().map(HomeworkResponse::fromEntity).toList();
        }
        return Result.ok(responses);
    }

    @GetMapping("/page")
    public PageResult<HomeworkResponse> listPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long courseId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        PageResult<Homework> pr = homeworkService.listForActorPaged(actor, page, size, keyword, courseId);
        List<HomeworkResponse> records;
        if (actor.getRole() == Role.STUDENT) {
            records = pr.getRecords().stream().map(h -> {
                HomeworkResult result = homeworkResultMapper.selectOne(
                        new QueryWrapper<HomeworkResult>()
                                .eq("homework_id", h.getId())
                                .eq("student_id", actor.getUserId()));
                return HomeworkResponse.fromEntityWithStudentResult(h, result);
            }).toList();
        } else {
            records = pr.getRecords().stream().map(HomeworkResponse::fromEntity).toList();
        }
        return PageResult.ok(records, pr.getTotal(), pr.getPage(), pr.getSize());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','SUPER_ADMIN')")
    public Result<HomeworkResponse> get(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Homework homework = homeworkService.getByIdOrThrow(id);
        if (actor.getRole() == Role.STUDENT) {
            HomeworkResult result = homeworkResultMapper.selectOne(
                    new QueryWrapper<HomeworkResult>()
                            .eq("homework_id", id)
                            .eq("student_id", actor.getUserId()));
            return Result.ok(HomeworkResponse.fromEntityWithStudentResult(homework, result));
        }
        return Result.ok(HomeworkResponse.fromEntity(homework));
    }

    @PostMapping("/{id}/questions")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> setQuestions(@PathVariable Long id, @RequestBody SetHomeworkQuestionsRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        homeworkService.setHomeworkQuestions(actor, id, request);
        return Result.ok(null);
    }

    @GetMapping("/{id}/questions")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','SUPER_ADMIN')")
    public Result<List<HomeworkQuestion>> getQuestions(@PathVariable Long id) {
        List<HomeworkQuestion> questions = homeworkService.listHomeworkQuestions(id);
        return Result.ok(questions);
    }

    @PostMapping("/{id}/students")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> setStudents(@PathVariable Long id, @RequestBody SetHomeworkStudentsRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        homeworkService.setHomeworkStudents(actor, id, request);
        return Result.ok(null);
    }

    @GetMapping("/{id}/students")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<HomeworkStudentInfo>> getStudents(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Homework homework = homeworkService.getByIdOrThrow(id);
        if (!actor.getUserId().equals(homework.getCreatedBy()) && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权查看该作业的学生列表");
        }
        List<HomeworkStudentInfo> result = homeworkService.listHomeworkStudentsWithUserInfo(id);
        return Result.ok(result);
    }

    @DeleteMapping("/{id}/students/{studentId}")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> removeStudent(@PathVariable Long id, @PathVariable Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        homeworkService.removeHomeworkStudent(actor, id, studentId);
        return Result.ok(null);
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> publish(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        homeworkService.publish(actor, id);
        return Result.ok(null);
    }

    @PostMapping("/{id}/unpublish")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> unpublish(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        homeworkService.unpublish(actor, id);
        return Result.ok(null);
    }

    @PutMapping("/{id}/classes")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> setHomeworkClasses(@PathVariable Long id, @RequestBody List<Long> classIds) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        homeworkService.setHomeworkClasses(actor, id, classIds);
        return Result.ok("班级范围设置成功", null);
    }

    @GetMapping("/{id}/classes")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<Long>> getHomeworkClasses(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Homework homework = homeworkService.getByIdOrThrow(id);
        if (!actor.getUserId().equals(homework.getCreatedBy()) && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("仅创建者或管理员可查看");
        }
        List<Long> classIds = homeworkService.getHomeworkClassIds(id);
        return Result.ok(classIds);
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<HomeworkSubmissionResponse> submit(@PathVariable Long id, @Valid @RequestBody HomeworkSubmitRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        HomeworkSubmission submission = homeworkService.submitAnswer(actor, id, request);
        Object detail = parseDetail(submission.getDetailJson());
        return Result.ok(HomeworkSubmissionResponse.fromEntity(submission, detail));
    }

    @GetMapping("/{id}/my-submissions")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<HomeworkSubmissionResponse>> getMySubmissions(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<HomeworkSubmission> submissions = homeworkService.listMySubmissions(actor, id);
        List<HomeworkSubmissionResponse> responses = submissions.stream()
                .map(s -> HomeworkSubmissionResponse.fromEntity(s, parseDetail(s.getDetailJson())))
                .toList();
        return Result.ok(responses);
    }

    @PostMapping("/{id}/finish")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<HomeworkResultResponse> finish(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        HomeworkResult result = homeworkService.finishHomework(actor, id);
        Object detail = parseDetail(result.getDetailJson());
        return Result.ok(HomeworkResultResponse.fromEntity(result, detail));
    }

    @GetMapping("/{id}/my-result")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<HomeworkResultResponse> getMyResult(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        HomeworkResult result = homeworkService.getMyResult(actor, id);
        if (result == null) {
            return Result.ok(null);
        }
        Object detail = parseDetail(result.getDetailJson());
        return Result.ok(HomeworkResultResponse.fromEntity(result, detail));
    }

    @GetMapping("/{id}/results")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<HomeworkResult>> getResults(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<HomeworkResult> results = homeworkService.listResults(actor, id);
        return Result.ok(results);
    }

    @GetMapping("/{id}/submissions/{studentId}")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<HomeworkSubmissionResponse>> getStudentSubmissions(
            @PathVariable Long id,
            @PathVariable Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<HomeworkSubmission> submissions = homeworkService.listSubmissions(actor, id, studentId);
        List<HomeworkSubmissionResponse> responses = submissions.stream()
                .map(s -> HomeworkSubmissionResponse.fromEntity(s, parseDetail(s.getDetailJson())))
                .toList();
        return Result.ok(responses);
    }

    @PostMapping("/submissions/{submissionId}/grade")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> manualGrade(@PathVariable Long submissionId, @RequestBody ManualGradeRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        homeworkService.manualGrade(actor, submissionId, request);
        return Result.ok(null);
    }

    @PostMapping("/{id}/batch-grade")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Void> batchGrade(@PathVariable Long id, @RequestBody List<ManualGradeRequest> grades) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        for (ManualGradeRequest request : grades) {
            if (request.submissionId() != null) {
                homeworkService.manualGrade(actor, request.submissionId(), request);
            }
        }
        return Result.ok("批量批改完成", null);
    }

    @GetMapping("/{id}/unsubmitted-students")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<Map<String, Object>>> getUnsubmittedStudents(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Map<String, Object>> students = homeworkService.getUnsubmittedStudents(actor, id);
        return Result.ok(students);
    }

    @GetMapping("/{id}/stats")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Map<String, Object>> getStats(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Map<String, Object> stats = homeworkService.getHomeworkStats(actor, id);
        return Result.ok(stats);
    }

    @PostMapping("/{id}/remind")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Map<String, Object>> remindStudents(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String message = body != null ? body.get("message") : null;
        int count = homeworkService.urgeHomework(actor, id, message);
        return Result.ok(Map.of("remindedCount", count));
    }

    @PostMapping("/{id}/urge")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Map<String, Object>> urgeHomework(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String message = body != null ? body.get("message") : null;
        int count = homeworkService.urgeHomework(actor, id, message);
        return Result.ok(Map.of("urgedCount", count));
    }

    private Object parseDetail(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return null;
        }
    }
}
