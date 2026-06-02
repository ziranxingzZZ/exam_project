package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.mapper.ExamStudentMapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.notification.NotificationService;
import com.example.backend.user.ExamUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Component
public class ExamTimeoutWarningTask {

    private final ExamMapper examMapper;
    private final ExamStudentMapper examStudentMapper;
    private final ExamResultMapper examResultMapper;
    private final ExamUserMapper examUserMapper;
    private final NotificationService notificationService;
    private final RedisTemplate<String, Object> redisTemplate;

    public ExamTimeoutWarningTask(ExamMapper examMapper,
                                  ExamStudentMapper examStudentMapper,
                                  ExamResultMapper examResultMapper,
                                  ExamUserMapper examUserMapper,
                                  NotificationService notificationService,
                                  RedisTemplate<String, Object> redisTemplate) {
        this.examMapper = examMapper;
        this.examStudentMapper = examStudentMapper;
        this.examResultMapper = examResultMapper;
        this.examUserMapper = examUserMapper;
        this.notificationService = notificationService;
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(cron = "0 */2 * * * ?")
    public void checkExamTimeouts() {
        LocalDateTime now = LocalDateTime.now();
        QueryWrapper<Exam> qw = new QueryWrapper<>();
        qw.eq("published", 1)
                .le("start_at", now)
                .ge("end_at", now);
        List<Exam> exams = examMapper.selectList(qw);
        for (Exam exam : exams) {
            try {
                checkExam(exam);
            } catch (Exception e) {
                log.error("检查考试超时预警失败, examId={}", exam.getId(), e);
            }
        }
    }

    private void checkExam(Exam exam) {
        LocalDateTime now = LocalDateTime.now();

        List<ExamStudent> examStudents = examStudentMapper.selectList(
                new QueryWrapper<ExamStudent>().eq("exam_id", exam.getId()));
        if (examStudents.isEmpty()) {
            return;
        }

        List<ExamResult> examResults = examResultMapper.selectList(
                new QueryWrapper<ExamResult>().eq("exam_id", exam.getId()));
        Set<Long> submittedStudentIds = examResults.stream()
                .map(ExamResult::getStudentId)
                .collect(Collectors.toSet());

        List<ExamStudent> unsubmittedStudents = examStudents.stream()
                .filter(es -> !submittedStudentIds.contains(es.getStudentId()))
                .toList();

        if (unsubmittedStudents.isEmpty()) {
            return;
        }

        boolean isOverdue = exam.getEndAt() != null && now.isAfter(exam.getEndAt());
        boolean isNearDeadline = !isOverdue && exam.getEndAt() != null
                && ChronoUnit.MINUTES.between(now, exam.getEndAt()) <= 5
                && ChronoUnit.MINUTES.between(now, exam.getEndAt()) > 0;

        for (ExamStudent es : unsubmittedStudents) {
            ExamUser student = examUserMapper.selectById(es.getStudentId());
            if (student == null) {
                continue;
            }

            if (isOverdue) {
                String redisKey = "exam:timeout:warning:" + exam.getId() + ":" + es.getStudentId() + ":" + LocalDate.now();
                Boolean sent = redisTemplate.opsForValue().setIfAbsent(redisKey, "1", 24, TimeUnit.HOURS);
                if (Boolean.TRUE.equals(sent)) {
                    sendTimeoutWarning(exam, student);
                }
            }

            if (isNearDeadline) {
                String redisKey = "exam:deadline:warning:" + exam.getId() + ":" + es.getStudentId() + ":" + LocalDate.now();
                Boolean sent = redisTemplate.opsForValue().setIfAbsent(redisKey, "1", 24, TimeUnit.HOURS);
                if (Boolean.TRUE.equals(sent)) {
                    sendDeadlineWarning(exam, student);
                }
            }
        }
    }

    private void sendTimeoutWarning(Exam exam, ExamUser student) {
        String studentName = student.getRealName() != null ? student.getRealName() : student.getUsername();
        String title = "考试超时未提交预警";
        String content = "学生【" + studentName + "】在考试【" + exam.getName() + "】中已超时未提交，考试结束时间为" + exam.getEndAt() + "，请及时关注。";
        notificationService.sendToUser(exam.getCreatedBy(), title, content, "WARNING", "EXAM", exam.getId());
    }

    private void sendDeadlineWarning(Exam exam, ExamUser student) {
        String title = "考试即将结束提醒";
        long remainingMinutes = ChronoUnit.MINUTES.between(LocalDateTime.now(), exam.getEndAt());
        String content = "您参加的考试【" + exam.getName() + "】即将在" + remainingMinutes + "分钟后结束，请尽快提交答卷。";
        notificationService.sendToUser(student.getId(), title, content, "WARNING", "EXAM", exam.getId());
    }
}
