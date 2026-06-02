package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.*;
import com.example.backend.notification.NotificationService;
import com.example.backend.question.QuestionService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import com.example.backend.config.CacheService;
import com.example.backend.websocket.WebSocketNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExamServiceTest {

    @Mock
    private ExamMapper examMapper;
    @Mock
    private ExamQuestionMapper examQuestionMapper;
    @Mock
    private ExamStudentMapper examStudentMapper;
    @Mock
    private QuestionMapper questionMapper;
    @Mock
    private ExamUserMapper userMapper;
    @Mock
    private ExamParticipantMapper participantMapper;
    @Mock
    private ExamClassMapper examClassMapper;
    @Mock
    private ClassStudentMapper classStudentMapper;
    @Mock
    private NotificationService notificationService;
    @Mock
    private QuestionService questionService;
    @Mock
    private ExamSubmissionMapper submissionMapper;
    @Mock
    private ExamDraftMapper draftMapper;
    @Mock
    private ExamResultMapper resultMapper;
    @Mock
    private ExamIncidentMapper examIncidentMapper;
    @Mock
    private ExamMonitoringMapper examMonitoringMapper;
    @Mock
    private ExamSubmissionCooldownMapper examSubmissionCooldownMapper;
    @Mock
    private WebSocketNotificationService wsService;
    @Mock
    private CacheService cacheService;

    @InjectMocks
    private ExamService examService;

    private static final Long TEACHER_USER_ID = 1L;
    private static final Long ADMIN_USER_ID = 99L;
    private static final Long EXAM_ID = 100L;

    private ExamUserDetails teacherActor;
    private ExamUserDetails adminActor;

    @BeforeEach
    void setUp() {
        teacherActor = new ExamUserDetails(TEACHER_USER_ID, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminActor = new ExamUserDetails(ADMIN_USER_ID, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
    }

    // ── Helper methods ──────────────────────────────────────────────────

    private Exam buildDraftFixedExam() {
        Exam exam = new Exam();
        exam.setId(EXAM_ID);
        exam.setName("Test Exam");
        exam.setMode(ExamMode.FIXED);
        exam.setPublished(0);
        exam.setStatus(ExamStatus.DRAFT.getValue());
        exam.setCreatedBy(TEACHER_USER_ID);
        exam.setDeleted(0);
        exam.setStartAt(LocalDateTime.now().plusHours(1));
        exam.setEndAt(LocalDateTime.now().plusHours(2));
        exam.setDurationMinutes(60);
        return exam;
    }

    private Exam buildDraftRandomExam() {
        Exam exam = new Exam();
        exam.setId(EXAM_ID);
        exam.setName("Random Exam");
        exam.setMode(ExamMode.RANDOM);
        exam.setPublished(0);
        exam.setStatus(ExamStatus.DRAFT.getValue());
        exam.setCreatedBy(TEACHER_USER_ID);
        exam.setDeleted(0);
        exam.setStartAt(LocalDateTime.now().plusHours(1));
        exam.setEndAt(LocalDateTime.now().plusHours(2));
        exam.setDurationMinutes(60);
        exam.setRandomCount(10);
        return exam;
    }

    private Exam buildPublishedExam() {
        Exam exam = buildDraftFixedExam();
        exam.setPublished(1);
        exam.setStatus(ExamStatus.PUBLISHED.getValue());
        return exam;
    }

    private Exam buildInProgressExam() {
        Exam exam = buildDraftFixedExam();
        exam.setPublished(1);
        exam.setStatus(ExamStatus.IN_PROGRESS.getValue());
        return exam;
    }

    private Exam buildPausedExam() {
        Exam exam = buildDraftFixedExam();
        exam.setPublished(1);
        exam.setStatus(ExamStatus.PAUSED.getValue());
        return exam;
    }

    private Exam buildEndedExam() {
        Exam exam = buildDraftFixedExam();
        exam.setPublished(1);
        exam.setStatus(ExamStatus.ENDED.getValue());
        return exam;
    }

    private void mockGetForEdit(Exam exam) {
        when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
    }

    private ExamStudent buildExamStudent(Long studentId) {
        ExamStudent es = new ExamStudent();
        es.setExamId(EXAM_ID);
        es.setStudentId(studentId);
        return es;
    }

    private ExamParticipant buildParticipant(Long studentId, LocalDateTime finishedAt) {
        ExamParticipant p = new ExamParticipant();
        p.setId(studentId);
        p.setExamId(EXAM_ID);
        p.setStudentId(studentId);
        p.setFinishedAt(finishedAt);
        p.setStartedAt(LocalDateTime.now().minusMinutes(30));
        p.setDeadlineAt(LocalDateTime.now().plusMinutes(30));
        return p;
    }

    // ════════════════════════════════════════════════════════════════════
    //  publish() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("publish()")
    class PublishTests {

        @Test
        @DisplayName("Should publish FIXED exam with questions successfully")
        void publish_fixedExamWithQuestions_shouldSucceed() {
            // Arrange
            Exam exam = buildDraftFixedExam();
            mockGetForEdit(exam);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            examService.publish(teacherActor, EXAM_ID);

            // Assert
            assertEquals(1, exam.getPublished());
            assertEquals(ExamStatus.PUBLISHED.getValue(), exam.getStatus());
            verify(examMapper).updateById(exam);
        }

        @Test
        @DisplayName("Should throw when publishing FIXED exam without questions")
        void publish_fixedExamWithoutQuestions_shouldThrow() {
            // Arrange
            Exam exam = buildDraftFixedExam();
            mockGetForEdit(exam);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> examService.publish(teacherActor, EXAM_ID));
            assertEquals("固定组卷必须先选题", ex.getMessage());
            verify(examMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("Should publish RANDOM exam with sufficient questions in pool")
        void publish_randomExamWithSufficientQuestions_shouldSucceed() {
            // Arrange
            Exam exam = buildDraftRandomExam();
            mockGetForEdit(exam);
            when(questionMapper.selectCount(any(QueryWrapper.class))).thenReturn(20L);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            examService.publish(teacherActor, EXAM_ID);

            // Assert
            assertEquals(1, exam.getPublished());
            assertEquals(ExamStatus.PUBLISHED.getValue(), exam.getStatus());
            verify(examMapper).updateById(exam);
        }

        @Test
        @DisplayName("Should throw when RANDOM exam has insufficient questions in pool")
        void publish_randomExamInsufficientQuestions_shouldThrow() {
            // Arrange
            Exam exam = buildDraftRandomExam();
            exam.setRandomCount(10);
            mockGetForEdit(exam);
            when(questionMapper.selectCount(any(QueryWrapper.class))).thenReturn(3L);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> examService.publish(teacherActor, EXAM_ID));
            assertTrue(ex.getMessage().contains("随机组卷题目池不足"));
            assertTrue(ex.getMessage().contains("需要 10"));
            assertTrue(ex.getMessage().contains("当前仅有 3"));
            verify(examMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("Should not re-publish already published exam")
        void publish_alreadyPublishedExam_shouldNotRepublish() {
            // Arrange
            Exam exam = buildPublishedExam();
            mockGetForEdit(exam);

            // Act
            examService.publish(teacherActor, EXAM_ID);

            // Assert
            verify(examMapper, never()).updateById(any());
            verify(examQuestionMapper, never()).selectCount(any());
        }

        @Test
        @DisplayName("Should send notification to students on publish")
        void publish_withStudents_shouldSendNotification() {
            // Arrange
            Exam exam = buildDraftFixedExam();
            mockGetForEdit(exam);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);
            ExamStudent es1 = buildExamStudent(10L);
            ExamStudent es2 = buildExamStudent(11L);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es1, es2));

            // Act
            examService.publish(teacherActor, EXAM_ID);

            // Assert
            verify(notificationService).sendExamPublishedNotification(
                    eq(EXAM_ID), eq("Test Exam"), anyString(), anyString(), eq(List.of(10L, 11L)));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  pause() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("pause()")
    class PauseTests {

        @Test
        @DisplayName("Should pause IN_PROGRESS exam")
        void pause_inProgressExam_shouldSucceed() {
            // Arrange
            Exam exam = buildInProgressExam();
            mockGetForEdit(exam);

            // Act
            examService.pause(teacherActor, EXAM_ID);

            // Assert
            assertEquals(ExamStatus.PAUSED.getValue(), exam.getStatus());
            verify(examMapper).updateById(exam);
        }

        @Test
        @DisplayName("Should pause PUBLISHED exam")
        void pause_publishedExam_shouldSucceed() {
            // Arrange
            Exam exam = buildPublishedExam();
            mockGetForEdit(exam);

            // Act
            examService.pause(teacherActor, EXAM_ID);

            // Assert
            assertEquals(ExamStatus.PAUSED.getValue(), exam.getStatus());
            verify(examMapper).updateById(exam);
        }

        @Test
        @DisplayName("Should throw when pausing DRAFT exam")
        void pause_draftExam_shouldThrow() {
            // Arrange
            Exam exam = buildDraftFixedExam();
            mockGetForEdit(exam);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> examService.pause(teacherActor, EXAM_ID));
            assertEquals("只有进行中的考试才能暂停", ex.getMessage());
            verify(examMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("Should throw when pausing already PAUSED exam")
        void pause_alreadyPausedExam_shouldThrow() {
            // Arrange
            Exam exam = buildPausedExam();
            mockGetForEdit(exam);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> examService.pause(teacherActor, EXAM_ID));
            assertEquals("只有进行中的考试才能暂停", ex.getMessage());
            verify(examMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("Should send WebSocket notification on pause")
        void pause_shouldSendWebSocketNotification() {
            // Arrange
            Exam exam = buildInProgressExam();
            mockGetForEdit(exam);

            // Act
            examService.pause(teacherActor, EXAM_ID);

            // Assert
            verify(wsService).sendExamPaused(EXAM_ID);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  resume() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("resume()")
    class ResumeTests {

        @Test
        @DisplayName("Should resume PAUSED exam")
        void resume_pausedExam_shouldSucceed() {
            // Arrange
            Exam exam = buildPausedExam();
            mockGetForEdit(exam);

            // Act
            examService.resume(teacherActor, EXAM_ID);

            // Assert
            assertEquals(ExamStatus.IN_PROGRESS.getValue(), exam.getStatus());
            verify(examMapper).updateById(exam);
        }

        @Test
        @DisplayName("Should throw when resuming non-PAUSED exam")
        void resume_nonPausedExam_shouldThrow() {
            // Arrange
            Exam exam = buildInProgressExam();
            mockGetForEdit(exam);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> examService.resume(teacherActor, EXAM_ID));
            assertEquals("只有暂停的考试才能恢复", ex.getMessage());
            verify(examMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("Should throw when resuming DRAFT exam")
        void resume_draftExam_shouldThrow() {
            // Arrange
            Exam exam = buildDraftFixedExam();
            mockGetForEdit(exam);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> examService.resume(teacherActor, EXAM_ID));
            assertEquals("只有暂停的考试才能恢复", ex.getMessage());
        }

        @Test
        @DisplayName("Should throw when resuming ENDED exam")
        void resume_endedExam_shouldThrow() {
            // Arrange
            Exam exam = buildEndedExam();
            mockGetForEdit(exam);

            // Act & Assert
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> examService.resume(teacherActor, EXAM_ID));
            assertEquals("只有暂停的考试才能恢复", ex.getMessage());
        }

        @Test
        @DisplayName("Should send WebSocket notification on resume")
        void resume_shouldSendWebSocketNotification() {
            // Arrange
            Exam exam = buildPausedExam();
            mockGetForEdit(exam);

            // Act
            examService.resume(teacherActor, EXAM_ID);

            // Assert
            verify(wsService).sendExamResumed(EXAM_ID);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  reopen() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("reopen()")
    class ReopenTests {

        @Test
        @DisplayName("Should clear all data on reopen (submissions, drafts, results, incidents, monitoring, cooldown, random questions)")
        void reopen_shouldClearAllData() {
            // Arrange
            Exam exam = buildEndedExam();
            exam.setDurationMinutes(90);
            mockGetForEdit(exam);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            examService.reopen(teacherActor, EXAM_ID);

            // Assert - verify all cleanup deletes were called
            verify(submissionMapper).delete(any(QueryWrapper.class));
            verify(draftMapper).delete(any(QueryWrapper.class));
            verify(resultMapper).delete(any(QueryWrapper.class));
            verify(examIncidentMapper).delete(any(QueryWrapper.class));
            verify(examMonitoringMapper).delete(any(QueryWrapper.class));
            verify(examSubmissionCooldownMapper).delete(any(QueryWrapper.class));
            verify(examQuestionMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("Should reset participant state on reopen")
        void reopen_shouldResetParticipantState() {
            // Arrange
            Exam exam = buildEndedExam();
            exam.setDurationMinutes(60);
            mockGetForEdit(exam);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            ExamParticipant p1 = buildParticipant(10L, LocalDateTime.now());
            ExamParticipant p2 = buildParticipant(11L, LocalDateTime.now());
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p1, p2));

            // Act
            examService.reopen(teacherActor, EXAM_ID);

            // Assert
            assertNull(p1.getFinishedAt());
            assertNull(p1.getStartedAt());
            assertNotNull(p1.getDeadlineAt());
            assertNull(p2.getFinishedAt());
            assertNull(p2.getStartedAt());
            assertNotNull(p2.getDeadlineAt());
            verify(participantMapper, times(2)).updateById(any(ExamParticipant.class));
        }

        @Test
        @DisplayName("Should send notification to students on reopen")
        void reopen_shouldSendNotificationToStudents() {
            // Arrange
            Exam exam = buildEndedExam();
            exam.setDurationMinutes(60);
            mockGetForEdit(exam);
            ExamStudent es1 = buildExamStudent(10L);
            ExamStudent es2 = buildExamStudent(11L);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es1, es2));
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            examService.reopen(teacherActor, EXAM_ID);

            // Assert
            verify(notificationService).sendToUsers(
                    eq(List.of(10L, 11L)),
                    eq("考试已重新开放"),
                    contains("Test Exam"),
                    eq("EXAM"),
                    eq("EXAM"),
                    eq(EXAM_ID));
        }

        @Test
        @DisplayName("Should set status to IN_PROGRESS on reopen")
        void reopen_shouldSetStatusToInProgress() {
            // Arrange
            Exam exam = buildEndedExam();
            exam.setDurationMinutes(60);
            mockGetForEdit(exam);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            examService.reopen(teacherActor, EXAM_ID);

            // Assert
            assertEquals(ExamStatus.IN_PROGRESS.getValue(), exam.getStatus());
            assertEquals(1, exam.getPublished());
            assertNotNull(exam.getStartAt());
            assertNotNull(exam.getEndAt());
            verify(examMapper).updateById(exam);
        }

        @Test
        @DisplayName("Should not send notification when no students assigned")
        void reopen_noStudents_shouldNotSendNotification() {
            // Arrange
            Exam exam = buildEndedExam();
            exam.setDurationMinutes(60);
            mockGetForEdit(exam);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            examService.reopen(teacherActor, EXAM_ID);

            // Assert
            verify(notificationService, never()).sendToUsers(anyList(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  forceEnd() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("forceEnd()")
    class ForceEndTests {

        @Test
        @DisplayName("Should mark all active participants as finished")
        void forceEnd_shouldMarkActiveParticipantsAsFinished() {
            // Arrange
            Exam exam = buildInProgressExam();
            mockGetForEdit(exam);

            ExamParticipant active1 = buildParticipant(10L, null);
            ExamParticipant active2 = buildParticipant(11L, null);
            ExamParticipant finished = buildParticipant(12L, LocalDateTime.now().minusMinutes(5));
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(active1, active2));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            examService.forceEnd(teacherActor, EXAM_ID);

            // Assert
            assertNotNull(active1.getFinishedAt());
            assertNotNull(active2.getFinishedAt());
            verify(participantMapper, times(2)).updateById(any(ExamParticipant.class));
        }

        @Test
        @DisplayName("Should set exam status to ENDED")
        void forceEnd_shouldSetStatusToEnded() {
            // Arrange
            Exam exam = buildInProgressExam();
            mockGetForEdit(exam);
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            examService.forceEnd(teacherActor, EXAM_ID);

            // Assert
            assertEquals(ExamStatus.ENDED.getValue(), exam.getStatus());
            assertNotNull(exam.getEndAt());
            verify(examMapper).updateById(exam);
        }

        @Test
        @DisplayName("Should send notification to students on force end")
        void forceEnd_shouldSendNotificationToStudents() {
            // Arrange
            Exam exam = buildInProgressExam();
            mockGetForEdit(exam);
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            ExamStudent es1 = buildExamStudent(10L);
            ExamStudent es2 = buildExamStudent(11L);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es1, es2));

            // Act
            examService.forceEnd(teacherActor, EXAM_ID);

            // Assert
            verify(notificationService).sendToUsers(
                    eq(List.of(10L, 11L)),
                    eq("考试已结束"),
                    contains("Test Exam"),
                    eq("EXAM"),
                    eq("EXAM"),
                    eq(EXAM_ID));
        }

        @Test
        @DisplayName("Should not send notification when no students assigned")
        void forceEnd_noStudents_shouldNotSendNotification() {
            // Arrange
            Exam exam = buildInProgressExam();
            mockGetForEdit(exam);
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            examService.forceEnd(teacherActor, EXAM_ID);

            // Assert
            verify(notificationService, never()).sendToUsers(anyList(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }
    }
}
