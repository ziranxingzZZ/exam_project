package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamSubmissionCooldownMapper;
import com.example.backend.security.ExamUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class AntiCheatService {
    private final ExamSubmissionCooldownMapper cooldownMapper;
    private final ExamMonitoringService monitoringService;

    private static final int SUBMIT_COOLDOWN_SECONDS = 10;
    private static final int MAX_SUBMITS_PER_MINUTE = 5;

    public AntiCheatService(ExamSubmissionCooldownMapper cooldownMapper,
                            ExamMonitoringService monitoringService) {
        this.cooldownMapper = cooldownMapper;
        this.monitoringService = monitoringService;
    }

    public void recordViolation(ExamUserDetails user, Long examId, String violationType,
                                 String detail, Long timestamp, HttpServletRequest request) {
        String ipAddress = getClientIp(request);
        String userAgent = request.getHeader("User-Agent");
        monitoringService.recordViolationWithPenalty(
                examId, user.getUserId(), violationType, detail, detail, ipAddress, userAgent, null);
    }

    public int countViolations(Long examId, Long studentId) {
        return monitoringService.countIncidents(examId, studentId);
    }

    public int calculateViolationPenalty(Long examId, Long studentId) {
        return monitoringService.calculateViolationPenalty(examId, studentId);
    }

    public void checkSubmitCooldown(Long examId, Long studentId, Long questionId) {
        ExamSubmissionCooldown cooldown = cooldownMapper.selectOne(new QueryWrapper<ExamSubmissionCooldown>()
                .eq("exam_id", examId)
                .eq("student_id", studentId)
                .eq("question_id", questionId));

        if (cooldown != null) {
            LocalDateTime lastSubmit = cooldown.getLastSubmitAt();
            long secondsSinceLastSubmit = java.time.Duration.between(lastSubmit, LocalDateTime.now()).getSeconds();

            if (secondsSinceLastSubmit < SUBMIT_COOLDOWN_SECONDS) {
                throw new IllegalStateException("提交太频繁，请" + (SUBMIT_COOLDOWN_SECONDS - secondsSinceLastSubmit) + "秒后再试");
            }

            LocalDateTime firstSubmitTime = cooldown.getFirstSubmitAt();
            long secondsSinceFirstSubmit = java.time.Duration.between(firstSubmitTime, LocalDateTime.now()).getSeconds();

            if (secondsSinceFirstSubmit <= 60) {
                if (cooldown.getSubmitCount() >= MAX_SUBMITS_PER_MINUTE) {
                    throw new IllegalStateException("提交过于频繁，请稍后再试");
                }
                cooldown.setSubmitCount(cooldown.getSubmitCount() + 1);
            } else {
                cooldown.setSubmitCount(1);
                cooldown.setFirstSubmitAt(LocalDateTime.now());
            }

            cooldown.setLastSubmitAt(LocalDateTime.now());
            cooldownMapper.updateById(cooldown);
        } else {
            ExamSubmissionCooldown newCooldown = new ExamSubmissionCooldown();
            newCooldown.setExamId(examId);
            newCooldown.setStudentId(studentId);
            newCooldown.setQuestionId(questionId);
            newCooldown.setLastSubmitAt(LocalDateTime.now());
            newCooldown.setFirstSubmitAt(LocalDateTime.now());
            newCooldown.setSubmitCount(1);
            cooldownMapper.insert(newCooldown);
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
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
