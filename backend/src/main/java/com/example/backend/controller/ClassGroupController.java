package com.example.backend.controller;

import com.example.backend.common.AuditLog;
import com.example.backend.common.Result;
import com.example.backend.course.ClassGroup;
import com.example.backend.course.ClassGroupService;
import com.example.backend.course.ClassStudentImportService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.validation.Valid;
import lombok.Data;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.homework.*;
import com.example.backend.mapper.HomeworkStudentMapper;
import com.example.backend.mapper.HomeworkResultMapper;
import com.example.backend.mapper.HomeworkClassMapper;

@RestController
@RequestMapping("/api/classes")
public class ClassGroupController {
    private final ClassGroupService classGroupService;
    private final ClassStudentImportService classStudentImportService;
    private final HomeworkResultMapper homeworkResultMapper;
    private final HomeworkClassMapper homeworkClassMapper;

    public ClassGroupController(ClassGroupService classGroupService,
                                  ClassStudentImportService classStudentImportService,
                                  HomeworkResultMapper homeworkResultMapper,
                                  HomeworkClassMapper homeworkClassMapper) {
        this.classGroupService = classGroupService;
        this.classStudentImportService = classStudentImportService;
        this.homeworkResultMapper = homeworkResultMapper;
        this.homeworkClassMapper = homeworkClassMapper;
    }

    @GetMapping("/{classId}/groups")
    public Result<List<ClassGroup>> listGroups(@PathVariable Long classId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<ClassGroup> groups = classGroupService.listGroupsForClass(actor, classId);
        return Result.ok(groups);
    }

    @PostMapping("/{classId}/groups")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "创建班级分组")
    public Result<ClassGroup> createGroup(@PathVariable Long classId, @Valid @RequestBody CreateGroupRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ClassGroup group = classGroupService.createGroup(actor, classId, request.getName(), request.getDescription());
        return Result.ok("班级分组创建成功", group);
    }

    @PutMapping("/groups/{groupId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "更新班级分组")
    public Result<ClassGroup> updateGroup(@PathVariable Long groupId, @Valid @RequestBody UpdateGroupRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ClassGroup group = classGroupService.updateGroup(actor, groupId, request.getName(), request.getDescription());
        return Result.ok("班级分组更新成功", group);
    }

    @DeleteMapping("/groups/{groupId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "删除班级分组")
    public Result<Void> deleteGroup(@PathVariable Long groupId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classGroupService.deleteGroup(actor, groupId);
        return Result.ok("班级分组删除成功", null);
    }

    @GetMapping("/groups/{groupId}/members")
    public Result<List<Long>> getGroupMembers(@PathVariable Long groupId) {
        List<Long> members = classGroupService.getMembersForGroup(groupId);
        return Result.ok(members);
    }

    @PostMapping("/groups/{groupId}/members/{studentId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "添加分组成员")
    public Result<Void> addGroupMember(@PathVariable Long groupId, @PathVariable Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classGroupService.addMemberToGroup(actor, groupId, studentId);
        return Result.ok("成员添加成功", null);
    }

    @DeleteMapping("/groups/{groupId}/members/{studentId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "移除分组成员")
    public Result<Void> removeGroupMember(@PathVariable Long groupId, @PathVariable Long studentId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classGroupService.removeMemberFromGroup(actor, groupId, studentId);
        return Result.ok("成员移除成功", null);
    }

    @PostMapping("/groups/{groupId}/members/batch")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "批量添加分组成员")
    public Result<Void> batchAddGroupMembers(@PathVariable Long groupId, @RequestBody List<Long> studentIds) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        classGroupService.batchAddMembersToGroup(actor, groupId, studentIds);
        return Result.ok("批量添加成功", null);
    }

    @PostMapping("/{classId}/students/import")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "班级管理", operation = "批量导入班级学生")
    public Result<ClassStudentImportService.ClassStudentImportResult> importStudents(
            @PathVariable Long classId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "createIfNotExists", defaultValue = "false") boolean createIfNotExists) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ClassStudentImportService.ClassStudentImportResult result = classStudentImportService.importStudentsToClass(actor, classId, file, createIfNotExists);
        return Result.ok("导入完成", result);
    }

    @Data
    public static class CreateGroupRequest {
        private String name;
        private String description;
    }

    @Data
    public static class UpdateGroupRequest {
        private String name;
        private String description;
    }

    /**
     * 获取分组作业成绩统计
     */
    @GetMapping("/groups/{groupId}/homework-stats")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    public Result<List<Map<String, Object>>> getGroupHomeworkStats(@PathVariable Long groupId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        ClassGroup group = classGroupService.getGroupByIdOrThrow(groupId);
        // Verify the actor can manage the class this group belongs to
        classGroupService.listGroupsForClass(actor, group.getClassId());

        List<Long> memberIds = classGroupService.getMembersForGroup(groupId);
        if (memberIds.isEmpty()) {
            return Result.ok(List.of());
        }

        // 查询该分组所属班级的作业成绩
        List<HomeworkResult> allResults = homeworkResultMapper.selectList(
                new QueryWrapper<HomeworkResult>().in("student_id", memberIds)
        );

        // 按作业分组统计
        Map<Long, List<HomeworkResult>> byHomework = allResults.stream()
                .collect(Collectors.groupingBy(HomeworkResult::getHomeworkId));

        List<Map<String, Object>> stats = new java.util.ArrayList<>();
        for (Map.Entry<Long, List<HomeworkResult>> entry : byHomework.entrySet()) {
            List<HomeworkResult> results = entry.getValue();
            Map<String, Object> stat = new HashMap<>();
            stat.put("homeworkId", entry.getKey());
            stat.put("submittedCount", results.size());
            stat.put("avgScore", results.stream().mapToInt(HomeworkResult::getTotalScore).average().orElse(0.0));
            stat.put("maxScore", results.stream().mapToInt(HomeworkResult::getTotalScore).max().orElse(0));
            stat.put("minScore", results.stream().mapToInt(HomeworkResult::getTotalScore).min().orElse(0));

            // 每个成员的成绩
            List<Map<String, Object>> memberScores = results.stream().map(r -> {
                Map<String, Object> m = new HashMap<>();
                m.put("studentId", r.getStudentId());
                m.put("score", r.getTotalScore());
                return m;
            }).collect(Collectors.toList());
            stat.put("memberScores", memberScores);
            stats.add(stat);
        }

        return Result.ok(stats);
    }
}
