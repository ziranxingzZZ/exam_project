package com.example.backend.websocket;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("WebSocket通知服务测试")
class WebSocketNotificationServiceTest {

    @Mock
    private ExamWebSocketHandler webSocketHandler;

    @InjectMocks
    private WebSocketNotificationService notificationService;

    @Nested
    @DisplayName("发送消息给用户")
    class SendToUser {

        @Test
        @DisplayName("成功发送消息给指定用户")
        void successSendToUser() {
            assertDoesNotThrow(() -> notificationService.sendToUser(1L, "TEST_TYPE", "test_data"));
            verify(webSocketHandler).sendToUser(1L, "TEST_TYPE", "test_data");
        }

        @Test
        @DisplayName("发送消息给用户时异常不抛出而是静默处理")
        void exceptionSilentlyHandled() {
            doThrow(new RuntimeException("连接已断开")).when(webSocketHandler).sendToUser(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendToUser(1L, "TEST_TYPE", "data"));
        }

        @Test
        @DisplayName("发送null数据给用户时不抛出异常")
        void nullDataDoesNotThrow() {
            doThrow(new NullPointerException("空数据")).when(webSocketHandler).sendToUser(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendToUser(1L, "TEST_TYPE", null));
        }

        @Test
        @DisplayName("发送给不同用户ID时正确传递参数")
        void differentUserIds() {
            notificationService.sendToUser(1L, "TYPE_A", "data_a");
            notificationService.sendToUser(2L, "TYPE_B", "data_b");

            verify(webSocketHandler).sendToUser(1L, "TYPE_A", "data_a");
            verify(webSocketHandler).sendToUser(2L, "TYPE_B", "data_b");
        }
    }

    @Nested
    @DisplayName("发送消息到考场")
    class SendToExamRoom {

        @Test
        @DisplayName("成功发送消息到指定考场")
        void successSendToExamRoom() {
            assertDoesNotThrow(() -> notificationService.sendToExamRoom(100L, "TEST_TYPE", "test_data"));
            verify(webSocketHandler).sendToExamRoom(100L, "TEST_TYPE", "test_data");
        }

        @Test
        @DisplayName("发送消息到考场时异常不抛出而是静默处理")
        void exceptionSilentlyHandled() {
            doThrow(new RuntimeException("考场不存在")).when(webSocketHandler).sendToExamRoom(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendToExamRoom(100L, "TEST_TYPE", "data"));
        }

        @Test
        @DisplayName("发送null数据到考场时不抛出异常")
        void nullDataDoesNotThrow() {
            doThrow(new NullPointerException("空数据")).when(webSocketHandler).sendToExamRoom(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendToExamRoom(100L, "TEST_TYPE", null));
        }
    }

    @Nested
    @DisplayName("发送考试倒计时")
    class SendExamCountdown {

        @Test
        @DisplayName("成功发送考试倒计时消息")
        void successSendCountdown() {
            notificationService.sendExamCountdown(100L, 300L);

            verify(webSocketHandler).sendToExamRoom(eq(100L), eq("COUNTDOWN"), any(Map.class));
        }

        @Test
        @DisplayName("倒计时为0时正常发送")
        void zeroRemainingSeconds() {
            assertDoesNotThrow(() -> notificationService.sendExamCountdown(100L, 0L));
            verify(webSocketHandler).sendToExamRoom(eq(100L), eq("COUNTDOWN"), any(Map.class));
        }

        @Test
        @DisplayName("发送倒计时底层异常时静默处理")
        void underlyingExceptionSilenced() {
            doThrow(new RuntimeException("推送失败")).when(webSocketHandler).sendToExamRoom(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendExamCountdown(100L, 300L));
        }
    }

    @Nested
    @DisplayName("发送考试暂停通知")
    class SendExamPaused {

        @Test
        @DisplayName("成功发送考试暂停通知")
        void successSendPaused() {
            notificationService.sendExamPaused(100L);

            verify(webSocketHandler).sendToExamRoom(eq(100L), eq("EXAM_PAUSED"), any(Map.class));
        }

        @Test
        @DisplayName("发送暂停通知底层异常时静默处理")
        void underlyingExceptionSilenced() {
            doThrow(new RuntimeException("推送失败")).when(webSocketHandler).sendToExamRoom(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendExamPaused(100L));
        }
    }

    @Nested
    @DisplayName("发送考试恢复通知")
    class SendExamResumed {

        @Test
        @DisplayName("成功发送考试恢复通知")
        void successSendResumed() {
            notificationService.sendExamResumed(100L);

            verify(webSocketHandler).sendToExamRoom(eq(100L), eq("EXAM_RESUMED"), any(Map.class));
        }

        @Test
        @DisplayName("发送恢复通知底层异常时静默处理")
        void underlyingExceptionSilenced() {
            doThrow(new RuntimeException("推送失败")).when(webSocketHandler).sendToExamRoom(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendExamResumed(100L));
        }
    }

    @Nested
    @DisplayName("发送考试结束通知")
    class SendExamEnded {

        @Test
        @DisplayName("成功发送考试结束通知")
        void successSendEnded() {
            notificationService.sendExamEnded(100L);

            verify(webSocketHandler).sendToExamRoom(eq(100L), eq("EXAM_ENDED"), any(Map.class));
        }

        @Test
        @DisplayName("发送结束通知底层异常时静默处理")
        void underlyingExceptionSilenced() {
            doThrow(new RuntimeException("推送失败")).when(webSocketHandler).sendToExamRoom(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendExamEnded(100L));
        }
    }

    @Nested
    @DisplayName("发送异常警告")
    class SendAnomalyAlert {

        @Test
        @DisplayName("成功发送异常警告给教师")
        void successSendAnomalyAlert() {
            notificationService.sendAnomalyAlert(1L, 100L, 50L, "SWITCH_TAB", "频繁切换标签页");

            verify(webSocketHandler).sendToUser(eq(1L), eq("ANOMALY_ALERT"), any(Map.class));
        }

        @Test
        @DisplayName("发送异常警告底层异常时静默处理")
        void underlyingExceptionSilenced() {
            doThrow(new RuntimeException("推送失败")).when(webSocketHandler).sendToUser(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendAnomalyAlert(1L, 100L, 50L, "SWITCH_TAB", "频繁切换标签页"));
        }

        @Test
        @DisplayName("异常类型和描述正确传递")
        void anomalyTypeAndDescriptionPassed() {
            notificationService.sendAnomalyAlert(1L, 100L, 50L, "FULLSCREEN_EXIT", "退出全屏");

            verify(webSocketHandler).sendToUser(eq(1L), eq("ANOMALY_ALERT"), argThat(data -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) data;
                return "FULLSCREEN_EXIT".equals(map.get("anomalyType"))
                        && "退出全屏".equals(map.get("description"));
            }));
        }
    }

    @Nested
    @DisplayName("发送新通知")
    class SendNewNotification {

        @Test
        @DisplayName("成功发送新通知给用户")
        void successSendNewNotification() {
            notificationService.sendNewNotification(1L, 100L, "系统通知", "考试即将开始");

            verify(webSocketHandler).sendToUser(eq(1L), eq("NEW_NOTIFICATION"), any(Map.class));
        }

        @Test
        @DisplayName("发送新通知底层异常时静默处理")
        void underlyingExceptionSilenced() {
            doThrow(new RuntimeException("推送失败")).when(webSocketHandler).sendToUser(anyLong(), anyString(), any());

            assertDoesNotThrow(() -> notificationService.sendNewNotification(1L, 100L, "标题", "内容"));
        }

        @Test
        @DisplayName("通知标题和内容正确传递")
        void titleAndContentPassed() {
            notificationService.sendNewNotification(1L, 100L, "作业提醒", "请按时提交作业");

            verify(webSocketHandler).sendToUser(eq(1L), eq("NEW_NOTIFICATION"), argThat(data -> {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) data;
                return Long.valueOf(100L).equals(map.get("id"))
                        && "作业提醒".equals(map.get("title"))
                        && "请按时提交作业".equals(map.get("content"));
            }));
        }
    }
}
