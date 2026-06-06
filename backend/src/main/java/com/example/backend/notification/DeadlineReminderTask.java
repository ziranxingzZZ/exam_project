package com.example.backend.notification;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.ClassStudent;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamStudent;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkStudent;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamStudentMapper;
import com.example.backend.mapper.HomeworkMapper;
import com.example.backend.mapper.HomeworkStudentMapper;
import com.example.backend.user.ExamUser;
import com.example.backend.mapper.ExamUserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Component
public class DeadlineReminderTask {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ExamMapper examMapper;
    private final ExamStudentMapper examStudentMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkStudentMapper homeworkStudentMapper;
    private final ExamUserMapper examUserMapper;
    private final NotificationService notificationService;
    private final RedisTemplate<String, Object> redisTemplate;

    public DeadlineReminderTask(ExamMapper examMapper,
                                ExamStudentMapper examStudentMapper,
                                HomeworkMapper homeworkMapper,
                                HomeworkStudentMapper homeworkStudentMapper,
                                ExamUserMapper examUserMapper,
                                NotificationService notificationService,
                                RedisTemplate<String, Object> redisTemplate) {
        this.examMapper = examMapper;
        this.examStudentMapper = examStudentMapper;
        this.homeworkMapper = homeworkMapper;
        this.homeworkStudentMapper = homeworkStudentMapper;
        this.examUserMapper = examUserMapper;
        this.notificationService = notificationService;
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(cron = "0 0 * * * ?")
    public void remindUpcomingExams() {
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime threshold = now.plusHours(24);

            List<Exam> exams = examMapper.selectList(
                    new QueryWrapper<Exam>()
                            .eq("published", 1)
                            .gt("start_at", now)
                            .le("start_at", threshold));

            for (Exam exam : exams) {
            String dedupKey = "reminder:exam:" + exam.getId() + ":" + now.toLocalDate();
            Boolean set = redisTemplate.opsForValue().setIfAbsent(dedupKey, "1", 25, java.util.concurrent.TimeUnit.HOURS);
            if (!Boolean.TRUE.equals(set)) {
                continue;
            }
            remindExam(exam);
        }
        } catch (Exception e) {
            log.error("考试提醒任务执行失败", e);
        }
    }

    private void remindExam(Exam exam) {
        List<ExamStudent> students = examStudentMapper.selectList(
                new QueryWrapper<ExamStudent>().eq("exam_id", exam.getId()));

        String startTime = exam.getStartAt().format(FMT);
        String endTime = exam.getEndAt() != null ? exam.getEndAt().format(FMT) : "";

        for (ExamStudent es : students) {
            try {
                ExamUser user = examUserMapper.selectById(es.getStudentId());
                if (user == null) continue;

                String content = "您有一场考试将于 " + startTime + " 开始";
                if (!endTime.isEmpty()) {
                    content += "，结束时间 " + endTime;
                }
                content += "，请提前做好准备。";

                // NotificationService.sendToUser 内部已通过 sendEmailIfNeeded 发送邮件，无需重复调用
                notificationService.sendToUser(
                        user.getId(),
                        "考试提醒：" + exam.getName(),
                        content,
                        "EXAM", "EXAM", exam.getId());
            } catch (Exception e) {
                log.warn("发送考试提醒失败, examId={}, studentId={}", exam.getId(), es.getStudentId(), e);
            }
        }
    }

    @Scheduled(cron = "0 30 * * * ?")
    public void remindUpcomingHomework() {
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime threshold = now.plusHours(24);

            List<Homework> homeworks = homeworkMapper.selectList(
                    new QueryWrapper<Homework>()
                            .gt("end_at", now)
                            .le("end_at", threshold));

            for (Homework hw : homeworks) {
                String dedupKey = "reminder:homework:" + hw.getId() + ":" + now.toLocalDate();
                Boolean set = redisTemplate.opsForValue().setIfAbsent(dedupKey, "1", 25, java.util.concurrent.TimeUnit.HOURS);
                if (!Boolean.TRUE.equals(set)) {
                    continue;
                }
                remindHomework(hw);
            }
        } catch (Exception e) {
            log.error("作业提醒任务执行失败", e);
        }
    }

    private void remindHomework(Homework hw) {
        List<HomeworkStudent> homeworkStudents = homeworkStudentMapper.selectList(
                new QueryWrapper<HomeworkStudent>().eq("homework_id", hw.getId()));

        String deadline = hw.getEndAt().format(FMT);

        for (HomeworkStudent hs : homeworkStudents) {
            try {
                // Skip students who have already submitted
                if (hs.getSubmittedAt() != null) {
                    continue;
                }

                ExamUser user = examUserMapper.selectById(hs.getStudentId());
                if (user == null) continue;

                // NotificationService.sendToUser 内部已通过 sendEmailIfNeeded 发送邮件，无需重复调用
                notificationService.sendToUser(
                        user.getId(),
                        "作业截止提醒：" + hw.getName(),
                        "作业「" + hw.getName() + "」将于 " + deadline + " 截止，请尽快提交。",
                        "HOMEWORK", "HOMEWORK", hw.getId());
            } catch (Exception e) {
                log.warn("发送作业提醒失败, homeworkId={}, studentId={}", hw.getId(), hs.getStudentId(), e);
            }
        }
    }
}
