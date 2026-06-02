package com.example.backend.exam;

import com.example.backend.mapper.ExamSubmissionCooldownMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import jakarta.servlet.http.HttpServletRequest;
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
class AntiCheatServiceTest {

    @Mock
    private ExamSubmissionCooldownMapper cooldownMapper;

    @Mock
    private ExamMonitoringService monitoringService;

    @InjectMocks
    private AntiCheatService antiCheatService;

    private static final Long STUDENT_ID = 10L;
    private static final Long EXAM_ID = 100L;
    private static final Long QUESTION_ID = 200L;

    private ExamUserDetails studentActor;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        studentActor = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
        request = mock(HttpServletRequest.class);
    }

    // ════════════════════════════════════════════════════════════════════
    //  recordViolation() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("recordViolation()")
    class RecordViolationTests {

        @Test
        @DisplayName("Should record violation with correct parameters")
        void recordViolation_shouldCallMonitoringService() {
            when(request.getHeader("User-Agent")).thenReturn("TestBrowser/1.0");
            when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");

            antiCheatService.recordViolation(studentActor, EXAM_ID, "SWITCH_SCREEN", "切换屏幕", System.currentTimeMillis(), request);

            verify(monitoringService).recordViolationWithPenalty(
                    eq(EXAM_ID), eq(STUDENT_ID), eq("SWITCH_SCREEN"), eq("切换屏幕"),
                    eq("切换屏幕"), eq("192.168.1.1"), eq("TestBrowser/1.0"), isNull());
        }

        @Test
        @DisplayName("Should extract IP from X-Forwarded-For header")
        void recordViolation_shouldExtractIpFromXForwardedFor() {
            when(request.getHeader("User-Agent")).thenReturn("Browser");
            when(request.getHeader("X-Forwarded-For")).thenReturn("10.0.0.1, 10.0.0.2");

            antiCheatService.recordViolation(studentActor, EXAM_ID, "COPY_PASTE", "复制粘贴", System.currentTimeMillis(), request);

            ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);
            verify(monitoringService).recordViolationWithPenalty(
                    eq(EXAM_ID), eq(STUDENT_ID), eq("COPY_PASTE"), eq("复制粘贴"),
                    eq("复制粘贴"), ipCaptor.capture(), eq("Browser"), isNull());
            assertEquals("10.0.0.1", ipCaptor.getValue());
        }

        @Test
        @DisplayName("Should fall back to remote address when no proxy headers present")
        void recordViolation_shouldFallBackToRemoteAddr() {
            when(request.getHeader(anyString())).thenReturn(null);
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");

            antiCheatService.recordViolation(studentActor, EXAM_ID, "SWITCH_SCREEN", "detail", System.currentTimeMillis(), request);

            ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);
            verify(monitoringService).recordViolationWithPenalty(
                    eq(EXAM_ID), eq(STUDENT_ID), eq("SWITCH_SCREEN"), eq("detail"),
                    eq("detail"), ipCaptor.capture(), isNull(), isNull());
            assertEquals("127.0.0.1", ipCaptor.getValue());
        }

        @Test
        @DisplayName("Should skip 'unknown' proxy headers and fall back")
        void recordViolation_shouldSkipUnknownProxyHeaders() {
            when(request.getHeader("X-Forwarded-For")).thenReturn("unknown");
            when(request.getHeader("Proxy-Client-IP")).thenReturn("unknown");
            when(request.getHeader("WL-Proxy-Client-IP")).thenReturn(null);
            when(request.getHeader("HTTP_CLIENT_IP")).thenReturn(null);
            when(request.getHeader("HTTP_X_FORWARDED_FOR")).thenReturn(null);
            when(request.getRemoteAddr()).thenReturn("172.16.0.1");

            antiCheatService.recordViolation(studentActor, EXAM_ID, "SWITCH_SCREEN", "detail", System.currentTimeMillis(), request);

            ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);
            verify(monitoringService).recordViolationWithPenalty(
                    anyLong(), anyLong(), anyString(), anyString(), anyString(),
                    ipCaptor.capture(), isNull(), isNull());
            assertEquals("172.16.0.1", ipCaptor.getValue());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  countViolations() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("countViolations()")
    class CountViolationsTests {

        @Test
        @DisplayName("Should delegate to monitoringService.countIncidents")
        void countViolations_shouldDelegateToMonitoringService() {
            when(monitoringService.countIncidents(EXAM_ID, STUDENT_ID)).thenReturn(3);

            int count = antiCheatService.countViolations(EXAM_ID, STUDENT_ID);

            assertEquals(3, count);
            verify(monitoringService).countIncidents(EXAM_ID, STUDENT_ID);
        }

        @Test
        @DisplayName("Should return zero when no violations")
        void countViolations_noViolations_shouldReturnZero() {
            when(monitoringService.countIncidents(EXAM_ID, STUDENT_ID)).thenReturn(0);

            int count = antiCheatService.countViolations(EXAM_ID, STUDENT_ID);

            assertEquals(0, count);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  calculateViolationPenalty() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("calculateViolationPenalty()")
    class CalculateViolationPenaltyTests {

        @Test
        @DisplayName("Should delegate to monitoringService.calculateViolationPenalty")
        void calculateViolationPenalty_shouldDelegateToMonitoringService() {
            when(monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(15);

            int penalty = antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);

            assertEquals(15, penalty);
            verify(monitoringService).calculateViolationPenalty(EXAM_ID, STUDENT_ID);
        }

        @Test
        @DisplayName("Should return zero when no violations exist")
        void calculateViolationPenalty_noViolations_shouldReturnZero() {
            when(monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(0);

            int penalty = antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);

            assertEquals(0, penalty);
        }

        @Test
        @DisplayName("Should return capped penalty at 50")
        void calculateViolationPenalty_shouldReturnCappedPenalty() {
            when(monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID)).thenReturn(50);

            int penalty = antiCheatService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);

            assertEquals(50, penalty);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  checkSubmitCooldown() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("checkSubmitCooldown()")
    class CheckSubmitCooldownTests {

        @Test
        @DisplayName("Should create new cooldown when none exists")
        void checkSubmitCooldown_noExistingCooldown_shouldCreateNew() {
            when(cooldownMapper.selectOne(any())).thenReturn(null);

            antiCheatService.checkSubmitCooldown(EXAM_ID, STUDENT_ID, QUESTION_ID);

            ArgumentCaptor<ExamSubmissionCooldown> captor = ArgumentCaptor.forClass(ExamSubmissionCooldown.class);
            verify(cooldownMapper).insert(captor.capture());
            ExamSubmissionCooldown created = captor.getValue();
            assertEquals(EXAM_ID, created.getExamId());
            assertEquals(STUDENT_ID, created.getStudentId());
            assertEquals(QUESTION_ID, created.getQuestionId());
            assertEquals(1, created.getSubmitCount());
            assertNotNull(created.getLastSubmitAt());
            assertNotNull(created.getFirstSubmitAt());
        }

        @Test
        @DisplayName("Should throw when submitting too quickly (within cooldown)")
        void checkSubmitCooldown_withinCooldown_shouldThrow() {
            ExamSubmissionCooldown existing = new ExamSubmissionCooldown();
            existing.setLastSubmitAt(LocalDateTime.now().minusSeconds(3));
            existing.setFirstSubmitAt(LocalDateTime.now().minusSeconds(30));
            existing.setSubmitCount(2);
            when(cooldownMapper.selectOne(any())).thenReturn(existing);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> antiCheatService.checkSubmitCooldown(EXAM_ID, STUDENT_ID, QUESTION_ID));
            assertTrue(ex.getMessage().contains("提交太频繁"));
        }

        @Test
        @DisplayName("Should allow submit after cooldown period")
        void checkSubmitCooldown_afterCooldown_shouldAllow() {
            ExamSubmissionCooldown existing = new ExamSubmissionCooldown();
            existing.setLastSubmitAt(LocalDateTime.now().minusSeconds(15));
            existing.setFirstSubmitAt(LocalDateTime.now().minusSeconds(30));
            existing.setSubmitCount(2);
            when(cooldownMapper.selectOne(any())).thenReturn(existing);

            antiCheatService.checkSubmitCooldown(EXAM_ID, STUDENT_ID, QUESTION_ID);

            verify(cooldownMapper).updateById(existing);
            assertEquals(3, existing.getSubmitCount());
            assertNotNull(existing.getLastSubmitAt());
        }

        @Test
        @DisplayName("Should throw when exceeding max submits per minute")
        void checkSubmitCooldown_exceedMaxPerMinute_shouldThrow() {
            ExamSubmissionCooldown existing = new ExamSubmissionCooldown();
            existing.setLastSubmitAt(LocalDateTime.now().minusSeconds(15));
            existing.setFirstSubmitAt(LocalDateTime.now().minusSeconds(30));
            existing.setSubmitCount(5);
            when(cooldownMapper.selectOne(any())).thenReturn(existing);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> antiCheatService.checkSubmitCooldown(EXAM_ID, STUDENT_ID, QUESTION_ID));
            assertTrue(ex.getMessage().contains("提交过于频繁"));
        }

        @Test
        @DisplayName("Should reset submit count when first submit was over a minute ago")
        void checkSubmitCooldown_overMinuteSinceFirst_shouldResetCount() {
            ExamSubmissionCooldown existing = new ExamSubmissionCooldown();
            existing.setLastSubmitAt(LocalDateTime.now().minusSeconds(15));
            existing.setFirstSubmitAt(LocalDateTime.now().minusSeconds(70));
            existing.setSubmitCount(5);
            when(cooldownMapper.selectOne(any())).thenReturn(existing);

            antiCheatService.checkSubmitCooldown(EXAM_ID, STUDENT_ID, QUESTION_ID);

            assertEquals(1, existing.getSubmitCount());
            assertNotNull(existing.getFirstSubmitAt());
            verify(cooldownMapper).updateById(existing);
        }
    }
}
