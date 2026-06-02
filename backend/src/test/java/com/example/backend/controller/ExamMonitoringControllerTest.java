package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.exam.ExamMonitoring;
import com.example.backend.exam.ExamMonitoringService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExamMonitoringController 单元测试")
class ExamMonitoringControllerTest {

    @Mock
    private ExamMonitoringService monitoringService;

    @InjectMocks
    private ExamMonitoringController examMonitoringController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private ExamUserDetails teacherUser;
    private ExamUserDetails adminUser;
    private ExamUserDetails studentUser;

    @Mock
    private HttpServletRequest request;

    private static final Long EXAM_ID = 100L;
    private static final Long STUDENT_ID = 10L;

    @BeforeEach
    void setUp() {
        securityUtilMock = mockStatic(SecurityUtil.class);
        teacherUser = new ExamUserDetails(1L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        adminUser = new ExamUserDetails(2L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentUser = new ExamUserDetails(STUDENT_ID, "student", "hash", Role.STUDENT, 1, null, List.of());
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
    }

    private ExamMonitoring buildMonitoring(Long examId, Long studentId, String status, String ipAddress) {
        ExamMonitoring m = new ExamMonitoring();
        m.setExamId(examId);
        m.setStudentId(studentId);
        m.setStatus(status);
        m.setIpAddress(ipAddress);
        m.setStartTime(LocalDateTime.now());
        m.setAnsweredCount(0);
        m.setTotalQuestions(10);
        return m;
    }

    // ==================== 获取监控仪表盘 ====================

    @Nested
    @DisplayName("获取监控仪表盘接口")
    class GetDashboard {

        @Test
        @DisplayName("教师获取监控仪表盘 - 成功")
        void getDashboard_asTeacher_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            Map<String, Object> dashboard = Map.of(
                    "totalStudents", 30,
                    "inProgressCount", 20,
                    "submittedCount", 5
            );
            when(monitoringService.getMonitoringDashboard(teacherUser, EXAM_ID)).thenReturn(dashboard);

            Result<Map<String, Object>> result = examMonitoringController.getDashboard(EXAM_ID);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("totalStudents")).isEqualTo(30);
            assertThat(result.getData().get("inProgressCount")).isEqualTo(20);
        }

        @Test
        @DisplayName("管理员获取监控仪表盘 - 成功")
        void getDashboard_asAdmin_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            Map<String, Object> dashboard = Map.of("totalStudents", 50);
            when(monitoringService.getMonitoringDashboard(adminUser, EXAM_ID)).thenReturn(dashboard);

            Result<Map<String, Object>> result = examMonitoringController.getDashboard(EXAM_ID);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("totalStudents")).isEqualTo(50);
        }

        @Test
        @DisplayName("获取不存在考试的仪表盘 - 抛出异常")
        void getDashboard_notFound_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            when(monitoringService.getMonitoringDashboard(teacherUser, 999L))
                    .thenThrow(new IllegalArgumentException("考试不存在"));

            assertThatThrownBy(() -> examMonitoringController.getDashboard(999L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("考试不存在");
        }

        @Test
        @DisplayName("非创建者教师获取仪表盘 - 权限不足抛异常")
        void getDashboard_notOwner_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            when(monitoringService.getMonitoringDashboard(teacherUser, EXAM_ID))
                    .thenThrow(new IllegalStateException("无权监控该考试"));

            assertThatThrownBy(() -> examMonitoringController.getDashboard(EXAM_ID))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("无权监控该考试");
        }
    }

    // ==================== 获取异常记录 ====================

    @Nested
    @DisplayName("获取异常记录接口")
    class GetAnomalies {

        @Test
        @DisplayName("教师获取异常记录 - 成功")
        void getAnomalies_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            List<Map<String, Object>> anomalies = List.of(
                    Map.of("type", "SWITCH_SCREEN", "studentId", 10L, "description", "切换屏幕")
            );
            when(monitoringService.getAnomalies(teacherUser, EXAM_ID)).thenReturn(anomalies);

            Result<List<Map<String, Object>>> result = examMonitoringController.getAnomalies(EXAM_ID);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(1);
            assertThat(result.getData().get(0).get("type")).isEqualTo("SWITCH_SCREEN");
        }

        @Test
        @DisplayName("获取不存在考试的异常记录 - 抛出异常")
        void getAnomalies_notFound_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            when(monitoringService.getAnomalies(teacherUser, 999L))
                    .thenThrow(new IllegalArgumentException("考试不存在"));

            assertThatThrownBy(() -> examMonitoringController.getAnomalies(999L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("考试不存在");
        }

        @Test
        @DisplayName("无权限获取异常记录 - 抛出异常")
        void getAnomalies_noPermission_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            when(monitoringService.getAnomalies(teacherUser, EXAM_ID))
                    .thenThrow(new IllegalStateException("无权查看"));

            assertThatThrownBy(() -> examMonitoringController.getAnomalies(EXAM_ID))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("无权查看");
        }
    }

    // ==================== 开始考试 ====================

    @Nested
    @DisplayName("开始考试接口")
    class StartExam {

        @Test
        @DisplayName("学生开始考试 - 成功")
        void startExam_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
            when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");

            when(monitoringService.getStudentMonitoring(EXAM_ID, STUDENT_ID)).thenReturn(null);

            ExamMonitoring monitoring = buildMonitoring(EXAM_ID, STUDENT_ID, "IN_PROGRESS", "192.168.1.1");
            when(monitoringService.startExam(EXAM_ID, STUDENT_ID, "192.168.1.1", "Mozilla/5.0"))
                    .thenReturn(monitoring);

            Result<Map<String, Object>> result = examMonitoringController.startExam(EXAM_ID, request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("status")).isEqualTo("IN_PROGRESS");
            assertThat(result.getData().get("startTime")).isNotNull();
        }

        @Test
        @DisplayName("学生开始考试 - IP变化时记录多地登录")
        void startExam_ipChange_recordsMultipleLogin() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
            when(request.getHeader("X-Forwarded-For")).thenReturn("10.0.0.1");

            ExamMonitoring existing = buildMonitoring(EXAM_ID, STUDENT_ID, "IN_PROGRESS", "192.168.1.1");
            when(monitoringService.getStudentMonitoring(EXAM_ID, STUDENT_ID)).thenReturn(existing);

            ExamMonitoring newMonitoring = buildMonitoring(EXAM_ID, STUDENT_ID, "IN_PROGRESS", "10.0.0.1");
            when(monitoringService.startExam(EXAM_ID, STUDENT_ID, "10.0.0.1", "Mozilla/5.0"))
                    .thenReturn(newMonitoring);

            Result<Map<String, Object>> result = examMonitoringController.startExam(EXAM_ID, request);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).recordMultipleLogin(eq(EXAM_ID), eq(STUDENT_ID), eq("10.0.0.1"), contains("IP变化"));
        }

        @Test
        @DisplayName("学生开始考试 - 使用X-Real-IP获取客户端IP")
        void startExam_xRealIp() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("User-Agent")).thenReturn("Chrome");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(request.getHeader("X-Real-IP")).thenReturn("172.16.0.1");

            when(monitoringService.getStudentMonitoring(EXAM_ID, STUDENT_ID)).thenReturn(null);

            ExamMonitoring monitoring = buildMonitoring(EXAM_ID, STUDENT_ID, "IN_PROGRESS", "172.16.0.1");
            when(monitoringService.startExam(EXAM_ID, STUDENT_ID, "172.16.0.1", "Chrome"))
                    .thenReturn(monitoring);

            Result<Map<String, Object>> result = examMonitoringController.startExam(EXAM_ID, request);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).startExam(EXAM_ID, STUDENT_ID, "172.16.0.1", "Chrome");
        }

        @Test
        @DisplayName("学生开始考试 - 使用RemoteAddr获取客户端IP")
        void startExam_remoteAddr() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("User-Agent")).thenReturn("Edge");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(request.getHeader("X-Real-IP")).thenReturn(null);
            when(request.getRemoteAddr()).thenReturn("192.168.0.100");

            when(monitoringService.getStudentMonitoring(EXAM_ID, STUDENT_ID)).thenReturn(null);

            ExamMonitoring monitoring = buildMonitoring(EXAM_ID, STUDENT_ID, "IN_PROGRESS", "192.168.0.100");
            when(monitoringService.startExam(EXAM_ID, STUDENT_ID, "192.168.0.100", "Edge"))
                    .thenReturn(monitoring);

            Result<Map<String, Object>> result = examMonitoringController.startExam(EXAM_ID, request);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).startExam(EXAM_ID, STUDENT_ID, "192.168.0.100", "Edge");
        }

        @Test
        @DisplayName("学生开始考试 - X-Forwarded-For含逗号时取第一个IP")
        void startExam_forwardedForComma() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("User-Agent")).thenReturn("Safari");
            when(request.getHeader("X-Forwarded-For")).thenReturn("10.0.0.1, 10.0.0.2");

            when(monitoringService.getStudentMonitoring(EXAM_ID, STUDENT_ID)).thenReturn(null);

            ExamMonitoring monitoring = buildMonitoring(EXAM_ID, STUDENT_ID, "IN_PROGRESS", "10.0.0.1");
            when(monitoringService.startExam(EXAM_ID, STUDENT_ID, "10.0.0.1", "Safari"))
                    .thenReturn(monitoring);

            Result<Map<String, Object>> result = examMonitoringController.startExam(EXAM_ID, request);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).startExam(EXAM_ID, STUDENT_ID, "10.0.0.1", "Safari");
        }
    }

    // ==================== 心跳接口 ====================

    @Nested
    @DisplayName("心跳接口")
    class Heartbeat {

        @Test
        @DisplayName("学生发送心跳 - 成功")
        void heartbeat_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doNothing().when(monitoringService).updateProgress(EXAM_ID, STUDENT_ID, 5L, 3);

            Result<Void> result = examMonitoringController.heartbeat(EXAM_ID, 5L, 3);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).updateProgress(EXAM_ID, STUDENT_ID, 5L, 3);
        }

        @Test
        @DisplayName("学生发送心跳 - 无当前题目ID")
        void heartbeat_noCurrentQuestion() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doNothing().when(monitoringService).updateProgress(EXAM_ID, STUDENT_ID, null, 0);

            Result<Void> result = examMonitoringController.heartbeat(EXAM_ID, null, 0);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).updateProgress(EXAM_ID, STUDENT_ID, null, 0);
        }
    }

    // ==================== 记录切屏 ====================

    @Nested
    @DisplayName("记录切屏接口")
    class RecordScreenSwitch {

        @Test
        @DisplayName("学生记录切屏 - 成功")
        void recordScreenSwitch_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");

            doNothing().when(monitoringService).recordScreenSwitch(EXAM_ID, STUDENT_ID, "192.168.1.1");
            Map<String, Object> limitCheck = Map.of("exceeded", false, "remaining", 2);
            when(monitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID)).thenReturn(limitCheck);

            Result<Map<String, Object>> result = examMonitoringController.recordScreenSwitch(EXAM_ID, request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("exceeded")).isEqualTo(false);
            verify(monitoringService).recordScreenSwitch(EXAM_ID, STUDENT_ID, "192.168.1.1");
        }

        @Test
        @DisplayName("学生切屏超限 - 返回超限状态")
        void recordScreenSwitch_exceeded() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");

            doNothing().when(monitoringService).recordScreenSwitch(EXAM_ID, STUDENT_ID, "192.168.1.1");
            Map<String, Object> limitCheck = Map.of("exceeded", true, "autoSubmit", true, "remaining", 0);
            when(monitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID)).thenReturn(limitCheck);

            Result<Map<String, Object>> result = examMonitoringController.recordScreenSwitch(EXAM_ID, request);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("exceeded")).isEqualTo(true);
            assertThat(result.getData().get("autoSubmit")).isEqualTo(true);
        }
    }

    // ==================== 获取切屏限制 ====================

    @Nested
    @DisplayName("获取切屏限制接口")
    class GetSwitchLimit {

        @Test
        @DisplayName("学生获取切屏限制 - 未超限")
        void getSwitchLimit_notExceeded() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            Map<String, Object> limitCheck = Map.of(
                    "currentCount", 1, "maxCount", 3, "exceeded", false, "remaining", 2
            );
            when(monitoringService.checkScreenSwitchLimit(EXAM_ID, STUDENT_ID)).thenReturn(limitCheck);

            Result<Map<String, Object>> result = examMonitoringController.getSwitchLimit(EXAM_ID);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().get("exceeded")).isEqualTo(false);
            assertThat(result.getData().get("remaining")).isEqualTo(2);
        }

        @Test
        @DisplayName("学生获取切屏限制 - 考试不存在抛异常")
        void getSwitchLimit_examNotFound_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(monitoringService.checkScreenSwitchLimit(999L, STUDENT_ID))
                    .thenThrow(new IllegalArgumentException("考试不存在"));

            assertThatThrownBy(() -> examMonitoringController.getSwitchLimit(999L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("考试不存在");
        }
    }

    // ==================== 记录复制粘贴 ====================

    @Nested
    @DisplayName("记录复制粘贴接口")
    class RecordCopyPaste {

        @Test
        @DisplayName("学生记录复制粘贴 - 成功")
        void recordCopyPaste_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");

            doNothing().when(monitoringService).recordCopyPaste(EXAM_ID, STUDENT_ID, "192.168.1.1");

            Result<Void> result = examMonitoringController.recordCopyPaste(EXAM_ID, request);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).recordCopyPaste(EXAM_ID, STUDENT_ID, "192.168.1.1");
        }
    }

    // ==================== 记录异常行为 ====================

    @Nested
    @DisplayName("记录异常行为接口")
    class RecordAnomaly {

        @Test
        @DisplayName("学生记录异常行为 - 成功")
        void recordAnomaly_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");

            Map<String, Object> body = Map.of(
                    "type", "SWITCH_SCREEN",
                    "description", "切换到其他应用",
                    "durationSeconds", 5
            );

            doNothing().when(monitoringService).recordAnomaly(
                    eq(EXAM_ID), eq(STUDENT_ID), eq("SWITCH_SCREEN"),
                    eq("切换到其他应用"), eq("192.168.1.1"), eq(5));

            Result<Void> result = examMonitoringController.recordAnomaly(EXAM_ID, body, request);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).recordAnomaly(EXAM_ID, STUDENT_ID, "SWITCH_SCREEN",
                    "切换到其他应用", "192.168.1.1", 5);
        }

        @Test
        @DisplayName("学生记录异常行为 - 默认类型为UNKNOWN且无持续时间")
        void recordAnomaly_defaultType() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(request.getHeader("X-Real-IP")).thenReturn(null);
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");

            Map<String, Object> body = Map.of();

            // Use doNothing with explicit type cast to resolve overload ambiguity
            doNothing().when(monitoringService).recordAnomaly(
                    anyLong(), anyLong(), anyString(), anyString(), anyString(), (Integer) any());

            Result<Void> result = examMonitoringController.recordAnomaly(EXAM_ID, body, request);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).recordAnomaly(eq(EXAM_ID), eq(STUDENT_ID), eq("UNKNOWN"),
                    eq(""), eq("127.0.0.1"), (Integer) isNull());
        }

        @Test
        @DisplayName("学生记录异常行为 - 包含持续时间")
        void recordAnomaly_withDuration() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.1");

            Map<String, Object> body = Map.of(
                    "type", "FULLSCREEN_EXIT",
                    "description", "退出全屏模式",
                    "durationSeconds", 30
            );

            doNothing().when(monitoringService).recordAnomaly(
                    eq(EXAM_ID), eq(STUDENT_ID), eq("FULLSCREEN_EXIT"),
                    eq("退出全屏模式"), eq("192.168.1.1"), eq(30));

            Result<Void> result = examMonitoringController.recordAnomaly(EXAM_ID, body, request);

            assertThat(result.isSuccess()).isTrue();
            verify(monitoringService).recordAnomaly(EXAM_ID, STUDENT_ID, "FULLSCREEN_EXIT",
                    "退出全屏模式", "192.168.1.1", 30);
        }
    }
}
