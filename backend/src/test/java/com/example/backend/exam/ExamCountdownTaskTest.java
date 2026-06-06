package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamParticipantMapper;
import com.example.backend.websocket.ExamCountdownTask;
import com.example.backend.websocket.WebSocketNotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExamCountdownTask 单元测试")
class ExamCountdownTaskTest {

    @Mock
    private ExamMapper examMapper;

    @Mock
    private ExamParticipantMapper participantMapper;

    @Mock
    private WebSocketNotificationService wsService;

    @InjectMocks
    private ExamCountdownTask task;

    private Exam buildExam(Long id, String status, LocalDateTime startAt, LocalDateTime endAt) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setStatus(status);
        exam.setStartAt(startAt);
        exam.setEndAt(endAt);
        exam.setPublished(1);
        return exam;
    }

    private ExamParticipant buildParticipant(Long examId, Long studentId,
                                              LocalDateTime deadlineAt, LocalDateTime finishedAt) {
        ExamParticipant p = new ExamParticipant();
        p.setExamId(examId);
        p.setStudentId(studentId);
        p.setDeadlineAt(deadlineAt);
        p.setFinishedAt(finishedAt);
        return p;
    }

    @Nested
    @DisplayName("pushCountdown 基础流程测试")
    class PushCountdownBasicTest {

        @Test
        @DisplayName("没有活跃考试时，不推送任何倒计时")
        void noActiveExams_shouldDoNothing() {
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.pushCountdown();

            verify(wsService, never()).sendExamCountdown(anyLong(), anyLong());
            verify(participantMapper, never()).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("活跃考试状态为IN_PROGRESS时，推送倒计时")
        void activeExamInProgress_shouldPushCountdown() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "IN_PROGRESS", now.minusHours(1), now.plusHours(1));

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));

            task.pushCountdown();

            verify(wsService).sendExamCountdown(eq(1L), anyLong());
        }

        @Test
        @DisplayName("活跃考试状态为PUBLISHED时，推送倒计时")
        void activeExamPublished_shouldPushCountdown() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "PUBLISHED", now.minusHours(1), now.plusHours(1));

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));

            task.pushCountdown();

            verify(wsService).sendExamCountdown(eq(1L), anyLong());
        }

        @Test
        @DisplayName("考试状态不是IN_PROGRESS或PUBLISHED时，跳过该考试")
        void examWithOtherStatus_shouldSkip() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "DRAFT", now.minusHours(1), now.plusHours(1));

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));

            task.pushCountdown();

            verify(wsService, never()).sendExamCountdown(anyLong(), anyLong());
        }
    }

    @Nested
    @DisplayName("endAt 为空及剩余时间为负的测试")
    class EndAtAndRemainingTest {

        @Test
        @DisplayName("考试endAt为null时，跳过该考试")
        void examWithNullEndAt_shouldSkip() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "IN_PROGRESS", now.minusHours(1), null);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));

            task.pushCountdown();

            verify(wsService, never()).sendExamCountdown(anyLong(), anyLong());
        }

        @Test
        @DisplayName("考试剩余时间为负数时，跳过该考试")
        void examWithNegativeRemaining_shouldSkip() {
            LocalDateTime now = LocalDateTime.now();
            // endAt 在过去，剩余时间为负
            Exam exam = buildExam(1L, "IN_PROGRESS", now.minusHours(2), now.minusHours(1));

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));

            task.pushCountdown();

            verify(wsService, never()).sendExamCountdown(anyLong(), anyLong());
        }
    }

    @Nested
    @DisplayName("考试即将结束（5分钟内）提醒测试")
    class ExamEndingSoonTest {

        @Test
        @DisplayName("剩余时间在5分钟内，查询未完成参与者并发送个人提醒")
        void remainingWithin5Minutes_shouldSendPersonalReminder() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endAt = now.plusMinutes(3);
            Exam exam = buildExam(1L, "IN_PROGRESS", now.minusHours(1), endAt);

            ExamParticipant p = buildParticipant(1L, 10L, now.plusMinutes(2), null);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p));

            task.pushCountdown();

            verify(wsService).sendToUser(eq(10L), eq("EXAM_ENDING_SOON"), any());
        }

        @Test
        @DisplayName("参与者deadlineAt为null时，使用全局剩余时间发送个人倒计时")
        void participantWithNullDeadlineAt_shouldUseGlobalRemainingTime() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endAt = now.plusMinutes(3);
            Exam exam = buildExam(1L, "IN_PROGRESS", now.minusHours(1), endAt);

            ExamParticipant p = buildParticipant(1L, 10L, null, null);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p));

            task.pushCountdown();

            // deadlineAt为null时回退到全局剩余时间，应发送COUNTDOWN和EXAM_ENDING_SOON
            verify(wsService).sendToUser(eq(10L), eq("COUNTDOWN"), any());
            verify(wsService).sendToUser(eq(10L), eq("EXAM_ENDING_SOON"), any());
        }

        @Test
        @DisplayName("参与者个人剩余时间超过5分钟时，不发送个人提醒")
        void participantPersonalRemainingMoreThan5Minutes_shouldSkipPersonalReminder() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endAt = now.plusMinutes(3);
            Exam exam = buildExam(1L, "IN_PROGRESS", now.minusHours(1), endAt);

            // 个人截止时间远超5分钟
            ExamParticipant p = buildParticipant(1L, 10L, now.plusMinutes(30), null);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p));

            task.pushCountdown();

            verify(wsService, never()).sendToUser(anyLong(), eq("EXAM_ENDING_SOON"), any());
        }

        @Test
        @DisplayName("参与者个人剩余时间为0或负数时，不发送个人提醒")
        void participantPersonalRemainingZeroOrNegative_shouldSkipPersonalReminder() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endAt = now.plusMinutes(3);
            Exam exam = buildExam(1L, "IN_PROGRESS", now.minusHours(1), endAt);

            // 个人截止时间已过
            ExamParticipant p = buildParticipant(1L, 10L, now.minusMinutes(1), null);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p));

            task.pushCountdown();

            verify(wsService, never()).sendToUser(anyLong(), eq("EXAM_ENDING_SOON"), any());
        }
    }

    @Nested
    @DisplayName("异常处理与多考试测试")
    class ExceptionAndMultiExamTest {

        @Test
        @DisplayName("单个考试推送异常不影响其他考试")
        void exceptionInOneExam_shouldNotAffectOthers() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam1 = buildExam(1L, "IN_PROGRESS", now.minusHours(1), now.plusHours(1));
            Exam exam2 = buildExam(2L, "IN_PROGRESS", now.minusHours(1), now.plusHours(1));

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam1, exam2));
            // 第一个考试推送倒计时时抛出异常
            doThrow(new RuntimeException("WebSocket推送失败")).when(wsService).sendExamCountdown(eq(1L), anyLong());

            task.pushCountdown();

            // 第二个考试仍应被推送
            verify(wsService).sendExamCountdown(eq(2L), anyLong());
        }

        @Test
        @DisplayName("推送个人倒计时异常时，不影响其他参与者")
        void exceptionInPersonalReminder_shouldNotAffectOtherParticipants() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endAt = now.plusMinutes(3);
            Exam exam = buildExam(1L, "IN_PROGRESS", now.minusHours(1), endAt);

            ExamParticipant p1 = buildParticipant(1L, 10L, now.plusMinutes(2), null);
            ExamParticipant p2 = buildParticipant(1L, 11L, now.plusMinutes(2), null);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p1, p2));
            // 第一个参与者推送COUNTDOWN失败
            doThrow(new RuntimeException("推送失败"))
                    .when(wsService).sendToUser(eq(10L), eq("COUNTDOWN"), any());

            task.pushCountdown();

            // 第二个参与者仍应收到倒计时
            verify(wsService).sendToUser(eq(11L), eq("COUNTDOWN"), any());
        }

        @Test
        @DisplayName("剩余时间超过5分钟时，仍查询参与者并发送个人倒计时，但不发送即将结束提醒")
        void remainingMoreThan5Minutes_shouldQueryParticipantsButNotSendEndingSoon() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "IN_PROGRESS", now.minusHours(1), now.plusHours(1));

            ExamParticipant p = buildParticipant(1L, 10L, now.plusMinutes(30), null);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p));

            task.pushCountdown();

            verify(wsService).sendExamCountdown(eq(1L), anyLong());
            verify(participantMapper).selectList(any(QueryWrapper.class));
            // 个人剩余时间超过5分钟，应发送COUNTDOWN但不发送EXAM_ENDING_SOON
            verify(wsService).sendToUser(eq(10L), eq("COUNTDOWN"), any());
            verify(wsService, never()).sendToUser(anyLong(), eq("EXAM_ENDING_SOON"), any());
        }
    }
}
