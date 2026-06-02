package com.example.backend.controller;

import com.example.backend.common.OperationLog;
import com.example.backend.common.PageResult;
import com.example.backend.common.OperationLogService;
import com.example.backend.common.Result;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {
    private final OperationLogService operationLogService;

    public AuditLogController(OperationLogService operationLogService) {
        this.operationLogService = operationLogService;
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<OperationLog>> list(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<OperationLog> logs = operationLogService.search(actor, userId, module, startTime, endTime);
        return Result.ok(logs);
    }

    @GetMapping("/page")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public PageResult<OperationLog> page(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        return operationLogService.searchPaged(actor, userId, module, startTime, endTime, page, size);
    }

    @GetMapping("/{logId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<OperationLog> get(@PathVariable Long logId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        OperationLog log = operationLogService.getByIdOrThrow(actor, logId);
        return Result.ok(log);
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<OperationLog>> listByUser(@PathVariable Long userId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<OperationLog> logs = operationLogService.listByUserId(actor, userId);
        return Result.ok(logs);
    }

    @GetMapping("/module/{module}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<OperationLog>> listByModule(@PathVariable String module) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<OperationLog> logs = operationLogService.listByModule(actor, module);
        return Result.ok(logs);
    }

    @DeleteMapping("/clean")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> cleanOldLogs(@RequestParam(defaultValue = "90") int retainDays) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        int deleted = operationLogService.cleanOldLogs(actor, retainDays);
        Map<String, Object> data = new HashMap<>();
        data.put("deletedCount", deleted);
        data.put("retainDays", retainDays);
        return Result.ok(data);
    }

    @GetMapping("/archive/stats")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> getArchiveStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("olderThan30Days", operationLogService.countLogsOlderThan(30));
        stats.put("olderThan90Days", operationLogService.countLogsOlderThan(90));
        stats.put("olderThan180Days", operationLogService.countLogsOlderThan(180));
        return Result.ok(stats);
    }
}
