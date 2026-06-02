package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.common.PageResult;
import com.example.backend.user.LoginLog;
import com.example.backend.user.LoginLogService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/login-logs")
public class LoginLogController {
    private final LoginLogService loginLogService;

    public LoginLogController(LoginLogService loginLogService) {
        this.loginLogService = loginLogService;
    }

    @GetMapping("/users/{userId}/recent")
    @PreAuthorize("hasRole('SUPER_ADMIN') or #userId == authentication.principal.userId")
    public Result<List<LoginLog>> getRecentLogins(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "10") int limit) {
        List<LoginLog> logs = loginLogService.getRecentLogins(userId, limit);
        return Result.ok(logs);
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<LoginLog>> getAllLogins(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        List<LoginLog> logs = loginLogService.getAllLogins(username, status, startTime, endTime);
        return Result.ok(logs);
    }

    @GetMapping("/page")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public PageResult<LoginLog> getAllLoginsPaged(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return loginLogService.getAllLoginsPaged(username, status, startTime, endTime, page, size);
    }
}
