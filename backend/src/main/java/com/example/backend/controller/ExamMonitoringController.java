package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.exam.ExamMonitoring;
import com.example.backend.exam.ExamMonitoringService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/exam/monitoring")
public class ExamMonitoringController {

    private final ExamMonitoringService monitoringService;

    public ExamMonitoringController(ExamMonitoringService monitoringService) {
        this.monitoringService = monitoringService;
    }

    @GetMapping("/{examId}/dashboard")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<Map<String, Object>> getDashboard(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Map<String, Object> dashboard = monitoringService.getMonitoringDashboard(actor, examId);
        return Result.ok(dashboard);
    }

    @GetMapping("/{examId}/anomalies")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public Result<List<Map<String, Object>>> getAnomalies(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Map<String, Object>> anomalies = monitoringService.getAnomalies(actor, examId);
        return Result.ok(anomalies);
    }

    @PostMapping("/{examId}/start")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Map<String, Object>> startExam(
            @PathVariable Long examId,
            HttpServletRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String ipAddress = getClientIp(request);
        String userAgent = request.getHeader("User-Agent");

        ExamMonitoring existing = monitoringService.getStudentMonitoring(examId, actor.getUserId());
        if (existing != null && existing.getIpAddress() != null && !existing.getIpAddress().equals(ipAddress)) {
            monitoringService.recordMultipleLogin(examId, actor.getUserId(), ipAddress,
                    "IP变化: " + existing.getIpAddress() + " -> " + ipAddress);
        }
        
        ExamMonitoring monitoring = monitoringService.startExam(
                examId, actor.getUserId(), ipAddress, userAgent);
        
        return Result.ok(Map.of(
                "status", monitoring.getStatus(),
                "startTime", monitoring.getStartTime()
        ));
    }

    @PostMapping("/{examId}/heartbeat")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Void> heartbeat(
            @PathVariable Long examId,
            @RequestParam(required = false) Long currentQuestionId,
            @RequestParam(required = false, defaultValue = "0") int answeredCount) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        monitoringService.updateProgress(examId, actor.getUserId(), currentQuestionId, answeredCount);
        return Result.ok(null);
    }

    @PostMapping("/{examId}/switch-screen")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Map<String, Object>> recordScreenSwitch(
            @PathVariable Long examId,
            HttpServletRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String ipAddress = getClientIp(request);
        monitoringService.recordScreenSwitch(examId, actor.getUserId(), ipAddress);
        Map<String, Object> limitCheck = monitoringService.checkScreenSwitchLimit(examId, actor.getUserId());
        return Result.ok(limitCheck);
    }

    @GetMapping("/{examId}/switch-limit")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Map<String, Object>> getSwitchLimit(@PathVariable Long examId) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Map<String, Object> limitCheck = monitoringService.checkScreenSwitchLimit(examId, actor.getUserId());
        return Result.ok(limitCheck);
    }

    @PostMapping("/{examId}/copy-paste")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Void> recordCopyPaste(
            @PathVariable Long examId,
            HttpServletRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String ipAddress = getClientIp(request);
        monitoringService.recordCopyPaste(examId, actor.getUserId(), ipAddress);
        return Result.ok();
    }

    @PostMapping("/{examId}/anomaly")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Void> recordAnomaly(
            @PathVariable Long examId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String type = (String) body.getOrDefault("type", "UNKNOWN");
        String description = (String) body.getOrDefault("description", "");
        Integer durationSeconds = body.get("durationSeconds") != null ? ((Number) body.get("durationSeconds")).intValue() : null;
        String ipAddress = getClientIp(request);
        monitoringService.recordAnomaly(examId, actor.getUserId(), type, description, ipAddress, durationSeconds);
        return Result.ok();
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
