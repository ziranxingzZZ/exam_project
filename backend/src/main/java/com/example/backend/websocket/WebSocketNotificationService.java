package com.example.backend.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
public class WebSocketNotificationService {

    private final ExamWebSocketHandler webSocketHandler;

    public WebSocketNotificationService(ExamWebSocketHandler webSocketHandler) {
        this.webSocketHandler = webSocketHandler;
    }

    public void sendToUser(Long userId, String type, Object data) {
        try {
            webSocketHandler.sendToUser(userId, type, data);
        } catch (Exception e) {
            log.warn("WebSocket推送失败, userId={}, type={}: {}", userId, type, e.getMessage());
        }
    }

    public void sendToExamRoom(Long examId, String type, Object data) {
        try {
            webSocketHandler.sendToExamRoom(examId, type, data);
        } catch (Exception e) {
            log.warn("WebSocket推送失败, examId={}, type={}: {}", examId, type, e.getMessage());
        }
    }

    public void sendExamCountdown(Long examId, long remainingSeconds) {
        sendToExamRoom(examId, "COUNTDOWN", Map.of("examId", examId, "remainingSeconds", remainingSeconds));
    }

    public void sendExamPaused(Long examId) {
        sendToExamRoom(examId, "EXAM_PAUSED", Map.of("examId", examId));
    }

    public void sendExamResumed(Long examId) {
        sendToExamRoom(examId, "EXAM_RESUMED", Map.of("examId", examId));
    }

    public void sendExamEnded(Long examId) {
        sendToExamRoom(examId, "EXAM_ENDED", Map.of("examId", examId));
    }

    public void sendAnomalyAlert(Long teacherId, Long examId, Long studentId, String anomalyType, String description) {
        Map<String, Object> data = Map.of(
                "examId", examId,
                "studentId", studentId,
                "anomalyType", anomalyType,
                "description", description
        );
        sendToUser(teacherId, "ANOMALY_ALERT", data);
    }

    public void sendNewNotification(Long userId, Long notificationId, String title, String content) {
        Map<String, Object> data = new java.util.HashMap<>();
        data.put("id", notificationId);
        data.put("title", title);
        data.put("content", content);
        sendToUser(userId, "NEW_NOTIFICATION", data);
    }
}
