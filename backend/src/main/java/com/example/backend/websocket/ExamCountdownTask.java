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

                long remainingSeconds = Duration.between(now, exam.getEndAt()).getSeconds();
                if (remainingSeconds < 0) continue;

                wsService.sendExamCountdown(exam.getId(), remainingSeconds);

                if (remainingSeconds <= 300 && remainingSeconds > 0) {
                    List<ExamParticipant> participants = participantMapper.selectList(
                            new QueryWrapper<ExamParticipant>()
                                    .eq("exam_id", exam.getId())
                                    .isNull("finished_at")
                    );
                    for (ExamParticipant p : participants) {
                        if (p.getDeadlineAt() == null) continue;
                        long personalRemaining = Duration.between(now, p.getDeadlineAt()).getSeconds();
                        if (personalRemaining <= 300 && personalRemaining > 0) {
                            try {
                                wsService.sendToUser(p.getStudentId(), "EXAM_ENDING_SOON",
                                        java.util.Map.of("examId", exam.getId(), "remainingSeconds", personalRemaining));
                            } catch (Exception e) {
                                log.warn("推送考试即将结束提醒失败, studentId={}: {}", p.getStudentId(), e.getMessage());
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("推送考试倒计时失败, examId={}: {}", exam.getId(), e.getMessage());
            }
        }
    }
}
