package com.example.backend.websocket;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamParticipantMapper;
import com.example.backend.exam.ExamParticipant;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class ExamWebSocketHandler extends TextWebSocketHandler {

    private static final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private static final Map<Long, Map<String, WebSocketSession>> examRooms = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExamParticipantMapper participantMapper;

    public ExamWebSocketHandler(ExamParticipantMapper participantMapper) {
        this.participantMapper = participantMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String userId = extractUserId(session);
        if (userId != null) {
            sessions.put(userId, session);
        }
        log.debug("WebSocket连接建立: userId={}", userId);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String userId = extractUserId(session);
        if (userId != null) {
            sessions.remove(userId);
            examRooms.values().forEach(room -> room.remove(userId));
        }
        log.debug("WebSocket连接关闭: userId={}, status={}", userId, status);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        try {
            Map<String, Object> payload = objectMapper.readValue(message.getPayload(), Map.class);
            String type = (String) payload.get("type");

            if ("JOIN_EXAM".equals(type)) {
                Long examId = ((Number) payload.get("examId")).longValue();
                String userId = extractUserId(session);
                if (userId != null && isAuthorizedForExam(Long.valueOf(userId), examId)) {
                    joinExamRoom(userId, examId);
                } else {
                    log.warn("用户未授权加入考试房间: userId={}, examId={}", userId, examId);
                }
            } else if ("LEAVE_EXAM".equals(type)) {
                Long examId = ((Number) payload.get("examId")).longValue();
                leaveExamRoom(extractUserId(session), examId);
            }
        } catch (Exception e) {
            log.warn("处理WebSocket消息失败: {}", e.getMessage());
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        log.warn("WebSocket传输错误: {}", exception.getMessage());
    }

    public void sendToUser(Long userId, String type, Object data) {
        WebSocketSession session = sessions.get(userId.toString());
        if (session != null && session.isOpen()) {
            sendMessage(session, type, data);
        }
    }

    public void sendToExamRoom(Long examId, String type, Object data) {
        Map<String, WebSocketSession> room = examRooms.get(examId);
        if (room != null) {
            for (WebSocketSession session : room.values()) {
                if (session.isOpen()) {
                    sendMessage(session, type, data);
                }
            }
        }
    }

    private void sendMessage(WebSocketSession session, String type, Object data) {
        try {
            Map<String, Object> message = Map.of(
                    "type", type,
                    "data", data,
                    "timestamp", System.currentTimeMillis()
            );
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
        } catch (IOException e) {
            log.warn("发送WebSocket消息失败: {}", e.getMessage());
        }
    }

    private boolean isAuthorizedForExam(Long userId, Long examId) {
        Long count = participantMapper.selectCount(
                new QueryWrapper<ExamParticipant>()
                        .eq("exam_id", examId)
                        .eq("student_id", userId)
        );
        return count > 0;
    }

    private void joinExamRoom(String userId, Long examId) {
        examRooms.computeIfAbsent(examId, k -> new ConcurrentHashMap<>());
        WebSocketSession session = sessions.get(userId);
        if (session != null) {
            examRooms.get(examId).put(userId, session);
        }
    }

    private void leaveExamRoom(String userId, Long examId) {
        Map<String, WebSocketSession> room = examRooms.get(examId);
        if (room != null) {
            room.remove(userId);
        }
    }

    private String extractUserId(WebSocketSession session) {
        Object userId = session.getAttributes().get("userId");
        return userId != null ? userId.toString() : null;
    }
}
