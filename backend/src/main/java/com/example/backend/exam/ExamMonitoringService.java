package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.*;
import com.example.backend.notification.NotificationService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.example.backend.websocket.WebSocketNotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ExamMonitoringService {

    private final ExamMonitoringMapper monitoringMapper;
    private final ExamIncidentMapper incidentMapper;
    private final ExamMapper examMapper;
    private final ExamQuestionMapper examQuestionMapper;
    private final ExamStudentMapper examStudentMapper;
    private final ExamSubmissionMapper submissionMapper;
    private final ExamUserMapper userMapper;
    private final NotificationService notificationService;
    private final WebSocketNotificationService wsService;

    public ExamMonitoringService(
            ExamMonitoringMapper monitoringMapper,
            ExamIncidentMapper incidentMapper,
            ExamMapper examMapper,
            ExamQuestionMapper examQuestionMapper,
            ExamStudentMapper examStudentMapper,
            ExamSubmissionMapper submissionMapper,
            ExamUserMapper userMapper,
            NotificationService notificationService,
            WebSocketNotificationService wsService) {
        this.monitoringMapper = monitoringMapper;
        this.incidentMapper = incidentMapper;
        this.examMapper = examMapper;
        this.examQuestionMapper = examQuestionMapper;
        this.examStudentMapper = examStudentMapper;
        this.submissionMapper = submissionMapper;
        this.userMapper = userMapper;
        this.notificationService = notificationService;
        this.wsService = wsService;
    }

    public Map<String, Object> getMonitoringDashboard(ExamUserDetails actor, Long examId) {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("无权监控该考试");
        }

        Map<String, Object> dashboard = new HashMap<>();
        dashboard.put("exam", exam);

        List<ExamStudent> examStudents = examStudentMapper.selectList(
                new QueryWrapper<ExamStudent>().eq("exam_id", examId));
        List<Long> studentIds = examStudents.stream().map(ExamStudent::getStudentId).collect(Collectors.toList());

        int totalStudents = studentIds.size();
        dashboard.put("totalStudents", totalStudents);

        List<ExamMonitoring> monitorings = monitoringMapper.selectList(
                new QueryWrapper<ExamMonitoring>().eq("exam_id", examId));

        long notStarted = monitorings.stream().filter(m -> "NOT_STARTED".equals(m.getStatus())).count();
        long inProgress = monitorings.stream().filter(m -> "IN_PROGRESS".equals(m.getStatus())).count();
        long submitted = monitorings.stream().filter(m -> "SUBMITTED".equals(m.getStatus())).count();

        dashboard.put("notStartedCount", notStarted);
        dashboard.put("inProgressCount", inProgress);
        dashboard.put("submittedCount", submitted);

        long incidentCount = incidentMapper.selectCount(
                new QueryWrapper<ExamIncident>().eq("exam_id", examId));
        dashboard.put("incidentCount", incidentCount);

        int totalQuestions = examQuestionMapper.selectCount(
                new QueryWrapper<ExamQuestion>().eq("exam_id", examId)).intValue();
        dashboard.put("totalQuestions", totalQuestions);

        List<Map<String, Object>> studentStatusList = new ArrayList<>();

        Map<Long, ExamUser> userMap = new HashMap<>();
        if (!studentIds.isEmpty()) {
            List<ExamUser> users = userMapper.selectBatchIds(studentIds);
            for (ExamUser user : users) {
                userMap.put(user.getId(), user);
            }
        }

        List<ExamIncident> allIncidents = incidentMapper.selectList(
                new QueryWrapper<ExamIncident>().eq("exam_id", examId));
        Map<Long, Integer> incidentCountMap = new HashMap<>();
        for (ExamIncident inc : allIncidents) {
            if (inc.getStudentId() != null) {
                incidentCountMap.merge(inc.getStudentId(), 1, Integer::sum);
            }
        }

        for (Long studentId : studentIds) {
            Map<String, Object> studentStatus = new HashMap<>();

            ExamUser user = userMap.get(studentId);
            studentStatus.put("studentId", studentId);
            studentStatus.put("username", user != null ? user.getUsername() : "未知");
            studentStatus.put("realName", user != null ? user.getRealName() : "未知");

            ExamMonitoring monitoring = monitorings.stream()
                    .filter(m -> m.getStudentId().equals(studentId))
                    .findFirst()
                    .orElse(null);

            if (monitoring != null) {
                studentStatus.put("status", monitoring.getStatus());
                studentStatus.put("answeredCount", monitoring.getAnsweredCount());
                studentStatus.put("totalQuestions", monitoring.getTotalQuestions() != null ? monitoring.getTotalQuestions() : totalQuestions);
                studentStatus.put("progress", calculateProgress(monitoring.getAnsweredCount(), monitoring.getTotalQuestions() != null ? monitoring.getTotalQuestions() : totalQuestions));
                studentStatus.put("startTime", monitoring.getStartTime());
                studentStatus.put("lastActivityTime", monitoring.getLastActivityTime());
                studentStatus.put("score", monitoring.getScore());
            } else {
                studentStatus.put("status", "NOT_STARTED");
                studentStatus.put("answeredCount", 0);
                studentStatus.put("totalQuestions", totalQuestions);
                studentStatus.put("progress", 0);
            }

            studentStatus.put("incidentCount", incidentCountMap.getOrDefault(studentId, 0));

            studentStatusList.add(studentStatus);
        }

        studentStatusList.sort((a, b) -> {
            int incidentA = a.get("incidentCount") instanceof Integer ? (Integer) a.get("incidentCount") : 0;
            int incidentB = b.get("incidentCount") instanceof Integer ? (Integer) b.get("incidentCount") : 0;
            int incidentCompare = Integer.compare(incidentB, incidentA);
            if (incidentCompare != 0) return incidentCompare;
            String statusA = a.get("status") instanceof String ? (String) a.get("status") : "";
            String statusB = b.get("status") instanceof String ? (String) b.get("status") : "";
            return statusA.compareTo(statusB);
        });

        dashboard.put("students", studentStatusList);
        return dashboard;
    }

    public List<Map<String, Object>> getAnomalies(ExamUserDetails actor, Long examId) {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("无权查看");
        }

        List<ExamIncident> incidents = incidentMapper.selectList(
                new QueryWrapper<ExamIncident>().eq("exam_id", examId).orderByDesc("created_at"));

        List<Map<String, Object>> result = new ArrayList<>();
        for (ExamIncident incident : incidents) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", incident.getId());
            item.put("examId", incident.getExamId());
            item.put("studentId", incident.getStudentId());
            item.put("type", incident.getType());
            item.put("description", incident.getDescription());
            item.put("detailJson", incident.getDetailJson());
            item.put("ipAddress", incident.getIpAddress());
            item.put("userAgent", incident.getUserAgent());
            item.put("durationSeconds", incident.getDurationSeconds());
            item.put("penaltyScore", incident.getPenaltyScore());
            item.put("incidentTime", incident.getIncidentTime());
            item.put("createdAt", incident.getCreatedAt());

            ExamUser user = userMapper.selectById(incident.getStudentId());
            item.put("username", user != null ? user.getUsername() : "未知");
            item.put("realName", user != null ? user.getRealName() : "未知");

            result.add(item);
        }

        return result;
    }

    @Transactional
    public void recordIncident(Long examId, Long studentId, String type, String description,
                                String detail, String ipAddress, String userAgent,
                                Integer durationSeconds, Integer penaltyScore) {
        ExamIncident incident = new ExamIncident();
        incident.setExamId(examId);
        incident.setStudentId(studentId);
        incident.setType(type);
        incident.setDescription(description);
        incident.setDetailJson(detail);
        incident.setIpAddress(ipAddress);
        incident.setUserAgent(userAgent);
        incident.setDurationSeconds(durationSeconds);
        incident.setPenaltyScore(penaltyScore);
        incident.setIncidentTime(LocalDateTime.now());
        incident.setCreatedAt(LocalDateTime.now());
        incidentMapper.insert(incident);

        Exam exam = examMapper.selectById(examId);
        if (exam != null && exam.getCreatedBy() != null) {
            ExamUser student = userMapper.selectById(studentId);
            String studentName = student != null ? student.getRealName() : "学生";

            notificationService.sendCheatWarning(studentId, examId, exam.getName(), description);

            notificationService.sendToUser(
                    exam.getCreatedBy(),
                    "考试异常预警",
                    String.format("学生【%s】在考试【%s】中发生异常行为：%s", studentName, exam.getName(), description),
                    "WARNING", "EXAM", examId);

            wsService.sendAnomalyAlert(exam.getCreatedBy(), examId, studentId, type, description);
        }
    }

    public void recordAnomaly(Long examId, Long studentId, String type, String description, String detail, String ipAddress) {
        recordIncident(examId, studentId, type, description, detail, ipAddress, null, null, null);
    }

    public void recordAnomaly(Long examId, Long studentId, String type, String description, String ipAddress, Integer durationSeconds) {
        recordIncident(examId, studentId, type, description, null, ipAddress, null, durationSeconds, null);
    }

    public void recordViolationWithPenalty(Long examId, Long studentId, String type, String description,
                                            String detail, String ipAddress, String userAgent, Integer penaltyScore) {
        recordIncident(examId, studentId, type, description, detail, ipAddress, userAgent, null, penaltyScore);
    }

    public ExamMonitoring getStudentMonitoring(Long examId, Long studentId) {
        return monitoringMapper.selectOne(
                new QueryWrapper<ExamMonitoring>()
                        .eq("exam_id", examId)
                        .eq("student_id", studentId));
    }

    @Transactional
    public ExamMonitoring startExam(Long examId, Long studentId, String ipAddress, String userAgent) {
        ExamMonitoring monitoring = monitoringMapper.selectOne(
                new QueryWrapper<ExamMonitoring>()
                        .eq("exam_id", examId)
                        .eq("student_id", studentId));

        int totalQuestions = examQuestionMapper.selectCount(
                new QueryWrapper<ExamQuestion>().eq("exam_id", examId)).intValue();

        if (monitoring == null) {
            monitoring = new ExamMonitoring();
            monitoring.setExamId(examId);
            monitoring.setStudentId(studentId);
            monitoring.setStatus("IN_PROGRESS");
            monitoring.setAnsweredCount(0);
            monitoring.setTotalQuestions(totalQuestions);
            monitoring.setStartTime(LocalDateTime.now());
            monitoring.setLastActivityTime(LocalDateTime.now());
            monitoring.setIpAddress(ipAddress);
            monitoring.setUserAgent(userAgent);
            monitoring.setCreatedAt(LocalDateTime.now());
            monitoring.setUpdatedAt(LocalDateTime.now());
            monitoringMapper.insert(monitoring);
        } else {
            monitoring.setStatus("IN_PROGRESS");
            monitoring.setLastActivityTime(LocalDateTime.now());
            monitoring.setIpAddress(ipAddress);
            monitoring.setUserAgent(userAgent);
            monitoring.setUpdatedAt(LocalDateTime.now());
            if (monitoring.getStartTime() == null) {
                monitoring.setStartTime(LocalDateTime.now());
            }
            monitoringMapper.updateById(monitoring);
        }

        return monitoring;
    }

    @Transactional
    public void updateProgress(Long examId, Long studentId, Long currentQuestionId, int answeredCount) {
        ExamMonitoring monitoring = monitoringMapper.selectOne(
                new QueryWrapper<ExamMonitoring>()
                        .eq("exam_id", examId)
                        .eq("student_id", studentId));

        if (monitoring != null) {
            monitoring.setCurrentQuestionId(currentQuestionId);
            monitoring.setAnsweredCount(answeredCount);
            monitoring.setLastActivityTime(LocalDateTime.now());
            monitoring.setUpdatedAt(LocalDateTime.now());
            monitoringMapper.updateById(monitoring);
        }
    }

    @Transactional
    public void markSubmitted(Long examId, Long studentId, Integer score) {
        ExamMonitoring monitoring = monitoringMapper.selectOne(
                new QueryWrapper<ExamMonitoring>()
                        .eq("exam_id", examId)
                        .eq("student_id", studentId));

        if (monitoring != null) {
            monitoring.setStatus("SUBMITTED");
            monitoring.setScore(score);
            monitoring.setSubmitTime(LocalDateTime.now());
            monitoring.setLastActivityTime(LocalDateTime.now());
            monitoring.setUpdatedAt(LocalDateTime.now());
            monitoringMapper.updateById(monitoring);
        }
    }

    public void recordScreenSwitch(Long examId, Long studentId, String ipAddress) {
        recordAnomaly(examId, studentId, "SWITCH_SCREEN", "学生切换了屏幕/窗口", null, ipAddress);
    }

    public Map<String, Object> checkScreenSwitchLimit(Long examId, Long studentId) {
        Exam exam = examMapper.selectById(examId);
        if (exam == null) {
            throw new IllegalArgumentException("考试不存在");
        }

        int maxSwitchCount = exam.getMaxSwitchCount() != null ? exam.getMaxSwitchCount() : 3;
        boolean autoSubmit = exam.getAutoSubmitOnViolation() != null && exam.getAutoSubmitOnViolation() == 1;

        int currentSwitchCount = incidentMapper.selectCount(
                new QueryWrapper<ExamIncident>()
                        .eq("exam_id", examId)
                        .eq("student_id", studentId)
                        .eq("type", "SWITCH_SCREEN")
        ).intValue();

        boolean exceeded = currentSwitchCount >= maxSwitchCount;

        Map<String, Object> result = new HashMap<>();
        result.put("currentCount", currentSwitchCount);
        result.put("maxCount", maxSwitchCount);
        result.put("exceeded", exceeded);
        result.put("autoSubmit", autoSubmit && exceeded);
        result.put("remaining", Math.max(0, maxSwitchCount - currentSwitchCount));

        return result;
    }

    public void recordCopyPaste(Long examId, Long studentId, String ipAddress) {
        recordAnomaly(examId, studentId, "COPY_PASTE", "学生尝试复制或粘贴内容", null, ipAddress);
    }

    public void recordMultipleLogin(Long examId, Long studentId, String ipAddress, String detail) {
        recordAnomaly(examId, studentId, "MULTIPLE_LOGIN", "检测到多地登录", detail, ipAddress);
    }

    public int countIncidents(Long examId, Long studentId) {
        Long count = incidentMapper.selectCount(new QueryWrapper<ExamIncident>()
                .eq("exam_id", examId)
                .eq("student_id", studentId));
        return count != null ? count.intValue() : 0;
    }

    private static final int MAX_VIOLATION_PENALTY = 50;

    public int calculateViolationPenalty(Long examId, Long studentId) {
        List<ExamIncident> incidents = incidentMapper.selectList(new QueryWrapper<ExamIncident>()
                .eq("exam_id", examId)
                .eq("student_id", studentId)
                .orderByAsc("created_at"));
        int penalty = 0;
        for (int i = 0; i < incidents.size(); i++) {
            ExamIncident inc = incidents.get(i);
            if (inc.getPenaltyScore() != null && inc.getPenaltyScore() > 0) {
                penalty += inc.getPenaltyScore();
            } else {
                String incidentType = inc.getType();
                int typePenalty = getPenaltyByType(incidentType, i);
                penalty += typePenalty;
            }
        }
        return Math.min(penalty, MAX_VIOLATION_PENALTY);
    }

    private int getPenaltyByType(String type, int incidentIndex) {
        int basePenalty = switch (type) {
            case "SWITCH_SCREEN" -> 5;
            case "COPY_PASTE" -> 10;
            case "MULTIPLE_LOGIN" -> 15;
            default -> 5;
        };
        if (incidentIndex == 0) return basePenalty;
        if (incidentIndex == 1) return basePenalty + 5;
        return basePenalty + 10;
    }

    private double calculateProgress(Integer answered, Integer total) {
        if (total == null || total == 0) return 0;
        if (answered == null) return 0;
        return Math.round((double) answered / total * 1000) / 10.0;
    }

    private void assertTeacherOrAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权限");
        }
    }

    private boolean isAdmin(ExamUserDetails actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }
}
