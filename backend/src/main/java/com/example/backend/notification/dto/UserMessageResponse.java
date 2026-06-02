package com.example.backend.notification.dto;

import com.example.backend.notification.UserMessage;

public record UserMessageResponse(
    Long id,
    String title,
    String content,
    String type,
    String referenceType,
    Long referenceId,
    Boolean isRead,
    String createdAt
) {
    public static UserMessageResponse fromEntity(UserMessage m) {
        return new UserMessageResponse(
            m.getId(),
            m.getTitle(),
            m.getContent(),
            m.getType(),
            m.getReferenceType(),
            m.getReferenceId(),
            m.getIsRead() != null && m.getIsRead() == 1,
            m.getCreatedAt() != null ? m.getCreatedAt().toString() : null
        );
    }
}
