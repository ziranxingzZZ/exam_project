package com.example.backend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.common.AuditLog;
import com.example.backend.config.RateLimit;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamParticipant;
import com.example.backend.exam.ExamQuestion;
import com.example.backend.exam.ExamResult;
import com.example.backend.exam.ExamService;
import com.example.backend.exam.dto.CreateExamRequest;
import com.example.backend.exam.dto.ExamPreviewResponse;
import com.example.backend.exam.dto.ExamResponse;
import com.example.backend.exam.dto.SetExamQuestionsRequest;
import com.example.backend.exam.dto.SetExamStudentsRequest;
import com.example.backend.exam.dto.UpdateExamRequest;
import com.example.backend.mapper.ExamParticipantMapper;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/exams")
@RateLimit(permits = 30, seconds = 60)
@Slf4j
public class ExamController {
    private final ExamService examService;
    private final ExamParticipantMapper participantMapper;
    private final ExamResultMapper examResultMapper;

    public ExamController(ExamService examService, ExamParticipantMapper participantMapper, ExamResultMapper examResultMapper) {
        this.examService = examService;
        this.participantMapper = participantMapper;
        this.examResultMapper = examResultMapper;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','SUPER_ADMIN')")
    public Result<List<ExamResponse>> list() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Exam> exams = examService.listForActor(actor);
        
        // 如果是学生，查询每个考试是否已完成
        if (actor.getRole() == com.example.backend.user.Role.STUDENT) {
            Set<Long> examIds = exams.stream().map(Exam::getId).collect(Collectors.toSet());
            if (!examIds.isEmpty()) {
                List<ExamParticipant> participants = participantMapper.selectList(
                        new QueryWrapper<ExamParticipant>()
                                .eq("student_id", actor.getUserId())
                                .in("exam_id", examIds)
                );
                Map<Long, Boolean> completedMap = participants.stream()
                        .collect(Collectors.toMap(
                                ExamParticipant::getExamId,
                                p -> p.getFinishedAt() != null
                        ));
                List<ExamResponse> responses = exams.stream()
                        .map(exam -> ExamResponse.fromEntity(exam, completedMap.getOrDefault(exam.getId(), false)))
                        .toList();
                return Result.ok(responses);
            }
        }
        
        List<ExamResponse> responses = exams.stream()
                .map(ExamResponse::fromEntity)
                .toList();
        return Result.ok(responses);
    }

    @GetMapping("/page")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','SUPER_ADMIN')")
    public PageResult<ExamResponse> listPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        PageResult<Exam> pr = examService.listForActorPaged(actor, page, size, keyword, status);
        List<ExamResponse> records;
        if (actor.getRole() == com.example.backend.user.Role.STUDENT) {
            Set<Long> examIds = pr.getRecords().stream().map(Exam::getId).collect(Collectors.toSet());
            Map<Long, Boolean> completedMap = Map.of();
            if (!examIds.isEmpty()) {
                List<ExamParticipant> participants = participantMapper.selectList(
                        new QueryWrapper<ExamParticipant>().eq("student_id", actor.getUserId()).in("exam_id", examIds));
                completedMap = participants.stream().collect(Collectors.toMap(ExamParticipant::getExamId, p -> p.getFinishedAt() != null));
            }
            Map<Long, Boolean> finalMap = completedMap;
            records = pr.getRecords().stream().map(exam -> ExamResponse.fromEntity(exam, finalMap.getOrDefault(exam.getId(), false))).toList();
        } else {
            records = pr.getRecords().stream().map(ExamResponse::fromEntity).toList();
        }
        return PageResult.ok(records, pr.getTotal(), pr.getPage(), pr.getSize());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "考试管理", operation = "创建考试")
    public Result<ExamResponse> create(@Valid @RequestBody CreateExamRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Exam exam = examService.create(actor, request);
        return Result.ok("考试创建成功", ExamResponse.fromEntity(exam));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "考试管理", operation = "更新考试")
    public Result<ExamResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateExamRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Exam exam = examService.update(actor, id, request);
        return Result.ok("考试更新成功", ExamResponse.fromEntity(exam));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "考试管理", operation = "删除考试")
    public Result<Void> delete(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.delete(actor, id);
        return Result.ok("考试删除成功", null);
    }

    @PutMapping("/{id}/questions")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<Void> setQuestions(@PathVariable Long id, @Valid @RequestBody SetExamQuestionsRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.setExamQuestions(actor, id, request);
        return Result.ok("题目设置成功", null);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','SUPER_ADMIN')")
    public Result<ExamResponse> getById(@PathVariable Long id) {
        Exam exam = examService.getByIdOrThrow(id);
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        boolean completed = false;
        if (actor.getRole() == com.example.backend.user.Role.STUDENT) {
            ExamParticipant p = participantMapper.selectOne(
                    new QueryWrapper<ExamParticipant>()
                            .eq("exam_id", id)
                            .eq("student_id", actor.getUserId()));
            completed = p != null && p.getFinishedAt() != null;
        }
        return Result.ok(ExamResponse.fromEntity(exam, completed));
    }

    @GetMapping("/{id}/preview")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<ExamPreviewResponse> preview(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ExamPreviewResponse preview = examService.previewExam(actor, id);
        return Result.ok(preview);
    }

    @PutMapping("/{id}/students")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<Void> setStudents(@PathVariable Long id, @Valid @RequestBody SetExamStudentsRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.setExamStudents(actor, id, request);
        return Result.ok("学生设置成功", null);
    }

    @PutMapping("/{id}/classes")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<Void> setExamClasses(@PathVariable Long id, @RequestBody List<Long> classIds) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.setExamClasses(actor, id, classIds);
        return Result.ok("班级范围设置成功", null);
    }

    @GetMapping("/{id}/classes")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<List<Long>> getExamClasses(@PathVariable Long id) {
        List<Long> classIds = examService.getExamClassIds(id);
        return Result.ok(classIds);
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "考试管理", operation = "发布考试")
    public Result<Void> publish(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.publish(actor, id);
        return Result.ok("考试发布成功", null);
    }

    @PostMapping("/{id}/unpublish")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<Void> unpublish(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.unpublish(actor, id);
        return Result.ok("考试取消发布成功", null);
    }

    @PostMapping("/{id}/force-end")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "考试管理", operation = "强制结束考试")
    public Result<Void> forceEnd(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.forceEnd(actor, id);
        return Result.ok("考试已强制结束", null);
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "考试管理", operation = "重新开启考试")
    public Result<Void> reopen(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.reopen(actor, id);
        return Result.ok("考试已重新开启", null);
    }

    @PostMapping("/{id}/pause")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "考试管理", operation = "暂停考试")
    public Result<Void> pause(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.pause(actor, id);
        return Result.ok("考试已暂停", null);
    }

    @PostMapping("/{id}/resume")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    @AuditLog(module = "考试管理", operation = "恢复考试")
    public Result<Void> resume(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        examService.resume(actor, id);
        return Result.ok("考试已恢复", null);
    }

    @PostMapping("/{id}/copy")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<ExamResponse> copy(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Exam exam = examService.copy(actor, id);
        return Result.ok("考试复制成功", ExamResponse.fromEntity(exam));
    }

    @GetMapping("/{id}/students")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN')")
    public Result<List<UserResponse>> getExamStudents(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<UserResponse> students = examService.getExamStudents(actor, id);
        return Result.ok(students);
    }

    @GetMapping("/my-results")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> getMyResults() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Long userId = actor.getUserId();

        List<ExamResult> examResults = examResultMapper.selectList(
                new QueryWrapper<ExamResult>()
                        .eq("student_id", userId)
                        .orderByDesc("created_at")
        );

        List<Map<String, Object>> results = new ArrayList<>();
        for (ExamResult examResult : examResults) {
            // 单条脏数据（如考试已软删除）不影响整体列表
            try {
                Exam exam = examService.getByIdOrNull(examResult.getExamId());
                if (exam == null) continue; // 考试已删除，跳过
                Map<String, Object> result = new HashMap<>();
                result.put("examId", examResult.getExamId());
                result.put("examName", exam.getName());
                result.put("score", examResult.getTotalScore());
                result.put("totalScore", calculateTotalScore(examResult.getExamId()));
                result.put("submitTime", examResult.getCreatedAt());
                results.add(result);
            } catch (Exception ex) {
                log.warn("[getMyResults] 跳过脏数据 result_id={} err={}", examResult.getId(), ex.getMessage());
            }
        }

        return Result.ok(results);
    }

    @GetMapping("/my-results/page")
    @PreAuthorize("hasRole('STUDENT')")
    public PageResult<Map<String, Object>> getMyResultsPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Long userId = actor.getUserId();
        QueryWrapper<ExamResult> qw = new QueryWrapper<ExamResult>()
                .eq("student_id", userId)
                .orderByDesc("created_at");
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<ExamResult> pageResult = examResultMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size), qw);
        List<Map<String, Object>> records = new ArrayList<>();
        for (ExamResult examResult : pageResult.getRecords()) {
            try {
                Exam exam = examService.getByIdOrNull(examResult.getExamId());
                if (exam == null) continue; // 考试已删除，跳过
                Map<String, Object> result = new HashMap<>();
                result.put("examId", examResult.getExamId());
                result.put("examName", exam.getName());
                result.put("score", examResult.getTotalScore());
                result.put("totalScore", calculateTotalScore(examResult.getExamId()));
                result.put("submitTime", examResult.getCreatedAt());
                records.add(result);
            } catch (Exception ex) {
                log.warn("[getMyResultsPaged] 跳过脏数据 result_id={} err={}", examResult.getId(), ex.getMessage());
            }
        }
        return PageResult.ok(records, pageResult.getTotal(), page, size);
    }

    private Integer calculateTotalScore(Long examId) {
        List<ExamQuestion> examQuestions = examService.listExamQuestions(examId);
        int total = 0;
        for (ExamQuestion eq : examQuestions) {
            if (eq.getScore() != null) {
                total += eq.getScore();
            }
        }
        return total;
    }
}

