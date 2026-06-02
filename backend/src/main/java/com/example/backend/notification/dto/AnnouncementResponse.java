package com.example.backend.notification.dto;

import com.example.backend.notification.SystemAnnouncement;

public record AnnouncementResponse(
    Long id,
    String title,
    String content,
    String type,
    String targetRole,
    Integer published,
    String publishedAt,
    String createdAt
) {
    public static AnnouncementResponse fromEntity(SystemAnnouncement a) {
        return new AnnouncementResponse(
            a.getId(),
            a.getTitle(),
            a.getContent(),
            a.getType(),
            a.getTargetRole(),
            a.getPublished(),
            a.getPublishedAt() != null ? a.getPublishedAt().toString() : null,
            a.getCreatedAt() != null ? a.getCreatedAt().toString() : null
        );
    }
}
