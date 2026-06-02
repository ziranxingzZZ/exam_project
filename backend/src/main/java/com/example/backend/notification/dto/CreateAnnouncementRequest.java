package com.example.backend.notification.dto;

public record CreateAnnouncementRequest(
    String title,
    String content,
    String type,
    String targetRole
) {}
