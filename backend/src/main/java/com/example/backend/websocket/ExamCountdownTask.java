package com.example.backend.websocket;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamParticipant;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamParticipantMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
public class ExamCountdownTask {

    private final ExamMapper examMapper;
    private final ExamParticipantMapper participantMapper;
    private final WebSocketNotificationService wsService;

    public ExamCountdownTask(ExamMapper examMapper,
                             ExamParticipantMapper participantMapper,
                             WebSocketNotificationService wsService) {
        this.examMapper = examMapper;
        this.participantMapper = participantMapper;
        this.wsService = wsService;
    }

    @Scheduled(fixedDelay = 30000)
    public void pushCountdown() {
        LocalDateTime now = LocalDateTime.now();
        List<Exam> activeExams = examMapper.selectList(
                new QueryWrapper<Exam>()
                        .eq("published", 1)
                        .ne("status", "PAUSED")
                        .ne("status", "ENDED")
                        .le("start_at", now)
                        .ge("end_at", now)
        );

        for (Exam exam : activeExams) {
            try {
                if (!"IN_PROGRESS".equals(exam.getStatus()) && !"PUBLISHED".equals(exam.getStatus())) {
                    continue;
                }

                if (exam.getEndAt() == null) continue;

                long globalRemainingSeconds = Duration.between(now, exam.getEndAt()).getSeconds();

                // 向考试房间推送全局倒计时
                if (globalRemainingSeconds >= 0) {
                    wsService.sendExamCountdown(exam.getId(), globalRemainingSeconds);
                }

                // 向每个未交卷的学生推送个人倒计时
                List<ExamParticipant> participants = participantMapper.selectList(
                        new QueryWrapper<ExamParticipant>()
                                .eq("exam_id", exam.getId())
                                .isNull("finished_at")
                );

                for (ExamParticipant p : participants) {
                    try {
                        long personalRemaining;
                        if (p.getDeadlineAt() != null) {
                            personalRemaining = Duration.between(now, p.getDeadlineAt()).getSeconds();
                        } else {
                            personalRemaining = globalRemainingSeconds;
                        }

                        // 推送个人倒计时校准
                        if (personalRemaining > 0) {
                            wsService.sendToUser(p.getStudentId(), "COUNTDOWN",
                                    java.util.Map.of("examId", exam.getId(), "remainingSeconds", personalRemaining));
                        }

                        // 即将结束提醒（5分钟内）
                        if (personalRemaining <= 300 && personalRemaining > 0) {
                            wsService.sendToUser(p.getStudentId(), "EXAM_ENDING_SOON",
                                    java.util.Map.of("examId", exam.getId(), "remainingSeconds", personalRemaining));
                        }

                        // 个人时间已到，发送考试结束事件
                        if (personalRemaining <= 0) {
                            wsService.sendToUser(p.getStudentId(), "EXAM_ENDED",
                                    java.util.Map.of("examId", exam.getId(), "message", "考试时间已到，系统自动交卷"));
                        }
                    } catch (Exception e) {
                        log.warn("推送个人倒计时失败, studentId={}: {}", p.getStudentId(), e.getMessage());
                    }
                }
            } catch (Exception e) {
                log.warn("推送考试倒计时失败, examId={}: {}", exam.getId(), e.getMessage());
            }
        }
    }
}
