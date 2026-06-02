package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.*;
import com.example.backend.notification.NotificationService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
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
class ExamMonitoringServiceTest {

    @Mock
    private ExamMonitoringMapper monitoringMapper;
    @Mock
    private ExamIncidentMapper incidentMapper;
    @Mock
    private ExamMapper examMapper;
    @Mock
    private ExamQuestionMapper examQuestionMapper;
    @Mock
    private ExamStudentMapper examStudentMapper;
    @Mock
    private ExamSubmissionMapper submissionMapper;
    @Mock
    private ExamUserMapper userMapper;
    @Mock
    private NotificationService notificationService;
    @Mock
    private WebSocketNotificationService wsService;

    @InjectMocks
    private ExamMonitoringService monitoringService;

    private static final Long TEACHER_ID = 1L;
    private static final Long ADMIN_ID = 99L;
    private static final Long STUDENT_ID = 100L;
    private static final Long EXAM_ID = 200L;

    private ExamUserDetails teacherActor;
    private ExamUserDetails adminActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() {
        teacherActor = new ExamUserDetails(TEACHER_ID, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminActor = new ExamUserDetails(ADMIN_ID, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentActor = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
    }

    private Exam buildExam() {
        Exam exam = new Exam();
        exam.setId(EXAM_ID);
        exam.setName("测试考试");
        exam.setCreatedBy(TEACHER_ID);
        exam.setDeleted(0);
        exam.setMaxSwitchCount(3);
        exam.setAutoSubmitOnViolation(1);
        return exam;
    }

    private ExamUser buildStudent() {
        ExamUser user = new ExamUser();
        user.setId(STUDENT_ID);
        user.setUsername("student1");
        user.setRealName("张三");
        return user;
    }

    private ExamMonitoring buildMonitoring() {
        ExamMonitoring m = new ExamMonitoring();
        m.setId(1L);
        m.setExamId(EXAM_ID);
        m.setStudentId(STUDENT_ID);
        m.setStatus("IN_PROGRESS");
        m.setAnsweredCount(5);
        m.setTotalQuestions(10);
        m.setStartTime(LocalDateTime.now().minusMinutes(30));
        m.setLastActivityTime(LocalDateTime.now());
        return m;
    }

    private ExamIncident buildIncident(String type, Integer penaltyScore) {
        ExamIncident inc = new ExamIncident();
        inc.setId(1L);
        inc.setExamId(EXAM_ID);
        inc.setStudentId(STUDENT_ID);
        inc.setType(type);
        inc.setDescription("异常行为");
        inc.setPenaltyScore(penaltyScore);
        inc.setCreatedAt(LocalDateTime.now());
        return inc;
    }

    // ==================== recordIncident ====================

    @Nested
    @DisplayName("recordIncident - 记录违规事件")
    class RecordIncidentTests {

        @Test
        @DisplayName("应正确插入违规事件并发送通知")
        void shouldInsertIncidentAndSendNotifications() {
            Exam exam = buildExam();
            ExamUser student = buildStudent();
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(userMapper.selectById(STUDENT_ID)).thenReturn(student);

            monitoringService.recordIncident(EXAM_ID, STUDENT_ID, "SWITCH_SCREEN",
                    "切换屏幕", null, "192.168.1.1", "Chrome", null, null);

            ArgumentCaptor<ExamIncident> captor = ArgumentCaptor.forClass(ExamIncident.class);
            verify(incidentMapper).insert(captor.capture());
            ExamIncident inserted = captor.getValue();
            assertEquals(EXAM_ID, inserted.getExamId());
            assertEquals(STUDENT_ID, inserted.getStudentId());
            assertEquals("SWITCH_SCREEN", inserted.getType());
            assertEquals("切换屏幕", inserted.getDescription());
            assertEquals("192.168.1.1", inserted.getIpAddress());
            assertEquals("Chrome", inserted.getUserAgent());
            assertNotNull(inserted.getIncidentTime());
            assertNotNull(inserted.getCreatedAt());

            verify(notificationService).sendCheatWarning(eq(STUDENT_ID), eq(EXAM_ID), eq("测试考试"), eq("切换屏幕"));
            verify(notificationService).sendToUser(eq(TEACHER_ID), eq("考试异常预警"), contains("张三"), eq("WARNING"), eq("EXAM"), eq(EXAM_ID));
            verify(wsService).sendAnomalyAlert(eq(TEACHER_ID), eq(EXAM_ID), eq(STUDENT_ID), eq("SWITCH_SCREEN"), eq("切换屏幕"));
        }

        @Test
        @DisplayName("考试不存在时不应发送通知")
        void shouldNotSendNotificationWhenExamIsNull() {
            when(examMapper.selectById(EXAM_ID)).thenReturn(null);

            monitoringService.recordIncident(EXAM_ID, STUDENT_ID, "COPY_PASTE",
                    "复制粘贴", null, "10.0.0.1", null, null, null);

            verify(incidentMapper).insert(any(ExamIncident.class));
            verify(notificationService, never()).sendCheatWarning(anyLong(), anyLong(), anyString(), anyString());
            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
            verify(wsService, never()).sendAnomalyAlert(anyLong(), anyLong(), anyLong(), anyString(), anyString());
        }

        @Test
        @DisplayName("考试createdBy为null时不应发送通知")
        void shouldNotSendNotificationWhenCreatedByIsNull() {
            Exam exam = buildExam();
            exam.setCreatedBy(null);
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);

            monitoringService.recordIncident(EXAM_ID, STUDENT_ID, "COPY_PASTE",
                    "复制粘贴", null, "10.0.0.1", null, null, null);

            verify(incidentMapper).insert(any(ExamIncident.class));
            verify(notificationService, never()).sendCheatWarning(anyLong(), anyLong(), anyString(), anyString());
        }

        @Test
        @DisplayName("学生不存在时通知应使用默认名称")
        void shouldUseDefaultNameWhenStudentIsNull() {
            Exam exam = buildExam();
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(userMapper.selectById(STUDENT_ID)).thenReturn(null);

            monitoringService.recordIncident(EXAM_ID, STUDENT_ID, "SWITCH_SCREEN",
                    "切换屏幕", null, "10.0.0.1", null, null, null);

            verify(notificationService).sendToUser(eq(TEACHER_ID), eq("考试异常预警"), contains("学生"), eq("WARNING"), eq("EXAM"), eq(EXAM_ID));
        }

        @Test
        @DisplayName("应正确设置penaltyScore")
        void shouldSetPenaltyScore() {
            Exam exam = buildExam();
            ExamUser student = buildStudent();
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(userMapper.selectById(STUDENT_ID)).thenReturn(student);

            monitoringService.recordIncident(EXAM_ID, STUDENT_ID, "COPY_PASTE",
                    "复制粘贴", null, "10.0.0.1", null, null, 20);

            ArgumentCaptor<ExamIncident> captor = ArgumentCaptor.forClass(ExamIncident.class);
            verify(incidentMapper).insert(captor.capture());
            assertEquals(20, captor.getValue().getPenaltyScore());
        }
    }

    // ==================== recordAnomaly ====================

    @Nested
    @DisplayName("recordAnomaly - 记录异常行为")
    class RecordAnomalyTests {

        @Test
        @DisplayName("6参数版本应委托给recordIncident")
        void sixParamVersionShouldDelegateToRecordIncident() {
            Exam exam = buildExam();
            ExamUser student = buildStudent();
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(userMapper.selectById(STUDENT_ID)).thenReturn(student);

            monitoringService.recordAnomaly(EXAM_ID, STUDENT_ID, "MULTIPLE_LOGIN",
                    "多地登录", "detail", "10.0.0.1");

            ArgumentCaptor<ExamIncident> captor = ArgumentCaptor.forClass(ExamIncident.class);
            verify(incidentMapper).insert(captor.capture());
            ExamIncident inserted = captor.getValue();
            assertEquals("MULTIPLE_LOGIN", inserted.getType());
            assertEquals("detail", inserted.getDetailJson());
            assertEquals("10.0.0.1", inserted.getIpAddress());
            assertNull(inserted.getUserAgent());
            assertNull(inserted.getDurationSeconds());
            assertNull(inserted.getPenaltyScore());
        }

        @Test
        @DisplayName("6参数含durationSeconds版本应委托给recordIncident")
        void sixParamWithDurationShouldDelegateToRecordIncident() {
            Exam exam = buildExam();
            ExamUser student = buildStudent();
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(userMapper.selectById(STUDENT_ID)).thenReturn(student);

            monitoringService.recordAnomaly(EXAM_ID, STUDENT_ID, "SWITCH_SCREEN",
                    "切换屏幕", "10.0.0.1", 30);

            ArgumentCaptor<ExamIncident> captor = ArgumentCaptor.forClass(ExamIncident.class);
            verify(incidentMapper).insert(captor.capture());
            ExamIncident inserted = captor.getValue();
            assertEquals("SWITCH_SCREEN", inserted.getType());
            assertNull(inserted.getDetailJson());
            assertEquals("10.0.0.1", inserted.getIpAddress());
            assertNull(inserted.getUserAgent());
            assertEquals(30, inserted.getDurationSeconds());
            assertNull(inserted.getPenaltyScore());
        }
    }

    // ==================== recordViolationWithPenalty ====================

    @Nested
    @DisplayName("recordViolationWithPenalty - 记录带罚分的违规")
    class RecordViolationWithPenaltyTests {

        @Test
        @DisplayName("应委托给recordIncident并传入penaltyScore")
        void shouldDelegateToRecordIncidentWithPenaltyScore() {
            Exam exam = buildExam();
            ExamUser student = buildStudent();
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(userMapper.selectById(STUDENT_ID)).thenReturn(student);

            monitoringService.recordViolationWithPenalty(EXAM_ID, STUDENT_ID, "COPY_PASTE",
                    "复制粘贴", "detail", "10.0.0.1", "Firefox", 15);

            ArgumentCaptor<ExamIncident> captor = ArgumentCaptor.forClass(ExamIncident.class);
            verify(incidentMapper).insert(captor.capture());
            ExamIncident inserted = captor.getValue();
            assertEquals("COPY_PASTE", inserted.getType());
            assertEquals("detail", inserted.getDetailJson());
            assertEquals("10.0.0.1", inserted.getIpAddress());
            assertEquals("Firefox", inserted.getUserAgent());
            assertNull(inserted.getDurationSeconds());
            assertEquals(15, inserted.getPenaltyScore());
        }
    }

    // ==================== startExam ====================

    @Nested
    @DisplayName("startExam - 开始考试监控")
    class StartExamTests {

        @Test
        @DisplayName("无已有监控记录时应新建并插入")
        void shouldCreateNewMonitoringWhenNotExists() {
            when(monitoringMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(10L);

            ExamMonitoring result = monitoringService.startExam(EXAM_ID, STUDENT_ID, "192.168.1.1", "Chrome");

            assertNotNull(result);
            assertEquals(EXAM_ID, result.getExamId());
            assertEquals(STUDENT_ID, result.getStudentId());
            assertEquals("IN_PROGRESS", result.getStatus());
            assertEquals(0, result.getAnsweredCount());
            assertEquals(10, result.getTotalQuestions());
            assertEquals("192.168.1.1", result.getIpAddress());
            assertEquals("Chrome", result.getUserAgent());
            assertNotNull(result.getStartTime());
            assertNotNull(result.getLastActivityTime());
            assertNotNull(result.getCreatedAt());
            assertNotNull(result.getUpdatedAt());
            verify(monitoringMapper).insert(any(ExamMonitoring.class));
            verify(monitoringMapper, never()).updateById(any(ExamMonitoring.class));
        }

        @Test
        @DisplayName("已有监控记录时应更新状态")
        void shouldUpdateExistingMonitoring() {
            ExamMonitoring existing = buildMonitoring();
            existing.setStartTime(LocalDateTime.now().minusMinutes(10));
            when(monitoringMapper.selectOne(any(QueryWrapper.class))).thenReturn(existing);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(10L);

            ExamMonitoring result = monitoringService.startExam(EXAM_ID, STUDENT_ID, "10.0.0.1", "Firefox");

            assertEquals("IN_PROGRESS", result.getStatus());
            assertEquals("10.0.0.1", result.getIpAddress());
            assertEquals("Firefox", result.getUserAgent());
            assertNotNull(result.getLastActivityTime());
            assertNotNull(result.getUpdatedAt());
            verify(monitoringMapper).updateById(existing);
            verify(monitoringMapper, never()).insert(any(ExamMonitoring.class));
        }

        @Test
        @DisplayName("已有监控记录且startTime为null时应设置startTime")
        void shouldSetStartTimeWhenNull() {
            ExamMonitoring existing = buildMonitoring();
            existing.setStartTime(null);
            when(monitoringMapper.selectOne(any(QueryWrapper.class))).thenReturn(existing);
            when(examQuestionMapper.selectCount(any(QueryWrapper.class))).thenReturn(10L);

            ExamMonitoring result = monitoringService.startExam(EXAM_ID, STUDENT_ID, "10.0.0.1", "Firefox");

            assertNotNull(result.getStartTime());
            verify(monitoringMapper).updateById(existing);
        }
    }

    // ==================== updateProgress ====================

    @Nested
    @DisplayName("updateProgress - 更新答题进度")
    class UpdateProgressTests {

        @Test
        @DisplayName("应更新当前题目和已答题数")
        void shouldUpdateProgress() {
            ExamMonitoring monitoring = buildMonitoring();
            when(monitoringMapper.selectOne(any(QueryWrapper.class))).thenReturn(monitoring);

            monitoringService.updateProgress(EXAM_ID, STUDENT_ID, 5L, 7);

            assertEquals(5L, monitoring.getCurrentQuestionId());
            assertEquals(7, monitoring.getAnsweredCount());
            assertNotNull(monitoring.getLastActivityTime());
            assertNotNull(monitoring.getUpdatedAt());
            verify(monitoringMapper).updateById(monitoring);
        }

        @Test
        @DisplayName("监控记录不存在时不应操作")
        void shouldDoNothingWhenMonitoringNotExists() {
            when(monitoringMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            monitoringService.updateProgress(EXAM_ID, STUDENT_ID, 5L, 7);

            verify(monitoringMapper, never()).updateById(any(ExamMonitoring.class));
        }
    }

    // ==================== markSubmitted ====================

    @Nested
    @DisplayName("markSubmitted - 标记已提交")
    class MarkSubmittedTests {

        @Test
        @DisplayName("应将状态设为SUBMITTED并记录分数")
        void shouldMarkAsSubmitted() {
            ExamMonitoring monitoring = buildMonitoring();
            when(monitoringMapper.selectOne(any(QueryWrapper.class))).thenReturn(monitoring);

            monitoringService.markSubmitted(EXAM_ID, STUDENT_ID, 85);

            assertEquals("SUBMITTED", monitoring.getStatus());
            assertEquals(85, monitoring.getScore());
            assertNotNull(monitoring.getSubmitTime());
            assertNotNull(monitoring.getLastActivityTime());
            assertNotNull(monitoring.getUpdatedAt());
            verify(monitoringMapper).updateById(monitoring);
        }

        @Test
        @DisplayName("监控记录不存在时不应操作")
        void shouldDoNothingWhenMonitoringNotExists() {
            when(monitoringMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            monitoringService.markSubmitted(EXAM_ID, STUDENT_ID, 85);

            verify(monitoringMapper, never()).updateById(any(ExamMonitoring.class));
        }
    }

    // ==================== checkScreenSwitchLimit ====================

    @Nested
    @DisplayName("checkScreenSwitchLimit - 检查切屏次数限制")
    class CheckScreenSwitchLimitTests {

        @Test
        @DisplayName("未超过限制时应返回exceeded=false")
        void shouldReturnNotExceededWhenUnderLimit() {
            Exam exam = buildExam();
            exam.setMaxSwitchCount(3);
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(incidentMapper.selectCount(any(QueryWrapper.class))).thenReturn(2L);

            var result = monitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID);

            assertEquals(2, result.get("currentCount"));
            assertEquals(3, result.get("maxCount"));
            assertEquals(false, result.get("exceeded"));
            assertEquals(false, result.get("autoSubmit"));
            assertEquals(1, result.get("remaining"));
        }

        @Test
        @DisplayName("已达到限制时应返回exceeded=true")
        void shouldReturnExceededWhenAtLimit() {
            Exam exam = buildExam();
            exam.setMaxSwitchCount(3);
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(incidentMapper.selectCount(any(QueryWrapper.class))).thenReturn(3L);

            var result = monitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID);

            assertEquals(3, result.get("currentCount"));
            assertEquals(true, result.get("exceeded"));
            assertEquals(true, result.get("autoSubmit"));
            assertEquals(0, result.get("remaining"));
        }

        @Test
        @DisplayName("超过限制时remaining应为0")
        void shouldReturnZeroRemainingWhenOverLimit() {
            Exam exam = buildExam();
            exam.setMaxSwitchCount(3);
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(incidentMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);

            var result = monitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID);

            assertEquals(5, result.get("currentCount"));
            assertEquals(true, result.get("exceeded"));
            assertEquals(0, result.get("remaining"));
        }

        @Test
        @DisplayName("考试不存在时应抛出异常")
        void shouldThrowWhenExamNotFound() {
            when(examMapper.selectById(EXAM_ID)).thenReturn(null);

            assertThrows(IllegalArgumentException.class,
                    () -> monitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID));
        }

        @Test
        @DisplayName("maxSwitchCount为null时默认为3")
        void shouldDefaultMaxSwitchCountTo3() {
            Exam exam = buildExam();
            exam.setMaxSwitchCount(null);
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(incidentMapper.selectCount(any(QueryWrapper.class))).thenReturn(2L);

            var result = monitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID);

            assertEquals(3, result.get("maxCount"));
            assertEquals(false, result.get("exceeded"));
        }

        @Test
        @DisplayName("autoSubmitOnViolation为0时即使超限autoSubmit也为false")
        void shouldReturnAutoSubmitFalseWhenNotEnabled() {
            Exam exam = buildExam();
            exam.setAutoSubmitOnViolation(0);
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(incidentMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);

            var result = monitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID);

            assertEquals(true, result.get("exceeded"));
            assertEquals(false, result.get("autoSubmit"));
        }
    }

    // ==================== calculateViolationPenalty ====================

    @Nested
    @DisplayName("calculateViolationPenalty - 计算违规罚分")
    class CalculateViolationPenaltyTests {

        @Test
        @DisplayName("无违规事件时罚分为0")
        void shouldReturnZeroWhenNoIncidents() {
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);

            assertEquals(0, penalty);
        }

        @Test
        @DisplayName("有显式penaltyScore的事件应直接累加")
        void shouldSumExplicitPenaltyScores() {
            ExamIncident inc1 = buildIncident("SWITCH_SCREEN", 10);
            ExamIncident inc2 = buildIncident("COPY_PASTE", 15);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc1, inc2));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);

            assertEquals(25, penalty);
        }

        @Test
        @DisplayName("无显式penaltyScore的事件应按类型计算")
        void shouldCalculateByTypeWhenNoExplicitPenalty() {
            ExamIncident inc1 = buildIncident("SWITCH_SCREEN", null);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc1));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);

            assertEquals(5, penalty); // SWITCH_SCREEN base = 5, index 0
        }

        @Test
        @DisplayName("罚分总和不应超过最大值50")
        void shouldCapAtMaxPenalty() {
            ExamIncident inc1 = buildIncident("COPY_PASTE", 30);
            ExamIncident inc2 = buildIncident("MULTIPLE_LOGIN", 25);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc1, inc2));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);

            assertEquals(50, penalty); // 30 + 25 = 55, capped at 50
        }

        @Test
        @DisplayName("penaltyScore为0时应按类型计算")
        void shouldCalculateByTypeWhenPenaltyScoreIsZero() {
            ExamIncident inc = buildIncident("COPY_PASTE", 0);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);

            assertEquals(10, penalty); // COPY_PASTE base = 10, index 0
        }

        @Test
        @DisplayName("重复违规罚分应递增")
        void shouldIncreasePenaltyForRepeatViolations() {
            ExamIncident inc1 = buildIncident("SWITCH_SCREEN", null);
            ExamIncident inc2 = buildIncident("SWITCH_SCREEN", null);
            ExamIncident inc3 = buildIncident("SWITCH_SCREEN", null);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc1, inc2, inc3));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);

            // index 0: 5, index 1: 5+5=10, index 2: 5+10=15 => total 30
            assertEquals(30, penalty);
        }
    }

    // ==================== getPenaltyByType ====================

    @Nested
    @DisplayName("getPenaltyByType - 按类型获取罚分")
    class GetPenaltyByTypeTests {

        @Test
        @DisplayName("SWITCH_SCREEN首次违规罚分为5")
        void switchScreenFirstOffense() {
            // Use calculateViolationPenalty with a single incident of type SWITCH_SCREEN and no explicit penalty
            ExamIncident inc = buildIncident("SWITCH_SCREEN", null);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);
            assertEquals(5, penalty);
        }

        @Test
        @DisplayName("COPY_PASTE首次违规罚分为10")
        void copyPasteFirstOffense() {
            ExamIncident inc = buildIncident("COPY_PASTE", null);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);
            assertEquals(10, penalty);
        }

        @Test
        @DisplayName("MULTIPLE_LOGIN首次违规罚分为15")
        void multipleLoginFirstOffense() {
            ExamIncident inc = buildIncident("MULTIPLE_LOGIN", null);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);
            assertEquals(15, penalty);
        }

        @Test
        @DisplayName("未知类型首次违规罚分为5")
        void unknownTypeFirstOffense() {
            ExamIncident inc = buildIncident("UNKNOWN_TYPE", null);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);
            assertEquals(5, penalty);
        }

        @Test
        @DisplayName("第二次违规罚分应增加5")
        void secondOffenseShouldAdd5() {
            ExamIncident inc1 = buildIncident("SWITCH_SCREEN", null);
            ExamIncident inc2 = buildIncident("SWITCH_SCREEN", null);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc1, inc2));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);
            // index 0: 5, index 1: 5+5=10 => total 15
            assertEquals(15, penalty);
        }

        @Test
        @DisplayName("第三次及以后违规罚分应增加10")
        void thirdAndLaterOffenseShouldAdd10() {
            ExamIncident inc1 = buildIncident("COPY_PASTE", null);
            ExamIncident inc2 = buildIncident("COPY_PASTE", null);
            ExamIncident inc3 = buildIncident("COPY_PASTE", null);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(inc1, inc2, inc3));

            int penalty = monitoringService.calculateViolationPenalty(EXAM_ID, STUDENT_ID);
            // index 0: 10, index 1: 10+5=15, index 2: 10+10=20 => total 45
            assertEquals(45, penalty);
        }
    }

    // ==================== countIncidents ====================

    @Nested
    @DisplayName("countIncidents - 统计违规次数")
    class CountIncidentsTests {

        @Test
        @DisplayName("应返回正确的违规次数")
        void shouldReturnCorrectCount() {
            when(incidentMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);

            int count = monitoringService.countIncidents(EXAM_ID, STUDENT_ID);

            assertEquals(5, count);
        }

        @Test
        @DisplayName("count为null时应返回0")
        void shouldReturnZeroWhenCountIsNull() {
            when(incidentMapper.selectCount(any(QueryWrapper.class))).thenReturn(null);

            int count = monitoringService.countIncidents(EXAM_ID, STUDENT_ID);

            assertEquals(0, count);
        }
    }

    // ==================== recordScreenSwitch ====================

    @Nested
    @DisplayName("recordScreenSwitch - 记录切屏")
    class RecordScreenSwitchTests {

        @Test
        @DisplayName("应委托给recordAnomaly并传入SWITCH_SCREEN类型")
        void shouldDelegateToRecordAnomalyWithSwitchScreenType() {
            Exam exam = buildExam();
            ExamUser student = buildStudent();
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(userMapper.selectById(STUDENT_ID)).thenReturn(student);

            monitoringService.recordScreenSwitch(EXAM_ID, STUDENT_ID, "192.168.1.1");

            ArgumentCaptor<ExamIncident> captor = ArgumentCaptor.forClass(ExamIncident.class);
            verify(incidentMapper).insert(captor.capture());
            ExamIncident inserted = captor.getValue();
            assertEquals("SWITCH_SCREEN", inserted.getType());
            assertEquals("学生切换了屏幕/窗口", inserted.getDescription());
            assertEquals("192.168.1.1", inserted.getIpAddress());
        }
    }

    // ==================== recordCopyPaste ====================

    @Nested
    @DisplayName("recordCopyPaste - 记录复制粘贴")
    class RecordCopyPasteTests {

        @Test
        @DisplayName("应委托给recordAnomaly并传入COPY_PASTE类型")
        void shouldDelegateToRecordAnomalyWithCopyPasteType() {
            Exam exam = buildExam();
            ExamUser student = buildStudent();
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(userMapper.selectById(STUDENT_ID)).thenReturn(student);

            monitoringService.recordCopyPaste(EXAM_ID, STUDENT_ID, "10.0.0.1");

            ArgumentCaptor<ExamIncident> captor = ArgumentCaptor.forClass(ExamIncident.class);
            verify(incidentMapper).insert(captor.capture());
            ExamIncident inserted = captor.getValue();
            assertEquals("COPY_PASTE", inserted.getType());
            assertEquals("学生尝试复制或粘贴内容", inserted.getDescription());
            assertEquals("10.0.0.1", inserted.getIpAddress());
        }
    }

    // ==================== getStudentMonitoring ====================

    @Nested
    @DisplayName("getStudentMonitoring - 获取学生监控记录")
    class GetStudentMonitoringTests {

        @Test
        @DisplayName("应返回对应考试和学生的监控记录")
        void shouldReturnMonitoringRecord() {
            ExamMonitoring monitoring = buildMonitoring();
            when(monitoringMapper.selectOne(any(QueryWrapper.class))).thenReturn(monitoring);

            ExamMonitoring result = monitoringService.getStudentMonitoring(EXAM_ID, STUDENT_ID);

            assertNotNull(result);
            assertEquals(EXAM_ID, result.getExamId());
            assertEquals(STUDENT_ID, result.getStudentId());
        }

        @Test
        @DisplayName("无记录时应返回null")
        void shouldReturnNullWhenNotFound() {
            when(monitoringMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            ExamMonitoring result = monitoringService.getStudentMonitoring(EXAM_ID, STUDENT_ID);

            assertNull(result);
        }
    }

    // ==================== getAnomalies ====================

    @Nested
    @DisplayName("getAnomalies - 获取异常列表")
    class GetAnomaliesTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void shouldThrowWhenStudentRole() {
            assertThrows(IllegalStateException.class,
                    () -> monitoringService.getAnomalies(studentActor, EXAM_ID));
        }

        @Test
        @DisplayName("考试不存在时应抛出异常")
        void shouldThrowWhenExamNotFound() {
            when(examMapper.selectById(EXAM_ID)).thenReturn(null);

            assertThrows(IllegalArgumentException.class,
                    () -> monitoringService.getAnomalies(teacherActor, EXAM_ID));
        }

        @Test
        @DisplayName("非创建者非管理员应抛出无权查看异常")
        void shouldThrowWhenNotCreator() {
            Exam exam = buildExam();
            exam.setCreatedBy(999L); // different teacher
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);

            assertThrows(IllegalStateException.class,
                    () -> monitoringService.getAnomalies(teacherActor, EXAM_ID));
        }

        @Test
        @DisplayName("管理员应能查看任何考试的异常")
        void adminShouldViewAnyExam() {
            Exam exam = buildExam();
            exam.setCreatedBy(999L);
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);
            when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            var result = monitoringService.getAnomalies(adminActor, EXAM_ID);

            assertNotNull(result);
        }
    }

    // ==================== getMonitoringDashboard ====================

    @Nested
    @DisplayName("getMonitoringDashboard - 获取监控面板")
    class GetMonitoringDashboardTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void shouldThrowWhenStudentRole() {
            assertThrows(IllegalStateException.class,
                    () -> monitoringService.getMonitoringDashboard(studentActor, EXAM_ID));
        }

        @Test
        @DisplayName("考试不存在时应抛出异常")
        void shouldThrowWhenExamNotFound() {
            when(examMapper.selectById(EXAM_ID)).thenReturn(null);

            assertThrows(IllegalArgumentException.class,
                    () -> monitoringService.getMonitoringDashboard(teacherActor, EXAM_ID));
        }

        @Test
        @DisplayName("非创建者非管理员应抛出无权监控异常")
        void shouldThrowWhenNotCreator() {
            Exam exam = buildExam();
            exam.setCreatedBy(999L);
            when(examMapper.selectById(EXAM_ID)).thenReturn(exam);

            assertThrows(IllegalStateException.class,
                    () -> monitoringService.getMonitoringDashboard(teacherActor, EXAM_ID));
        }
    }
}
