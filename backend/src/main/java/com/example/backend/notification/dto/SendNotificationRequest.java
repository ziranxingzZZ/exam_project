package com.example.backend.notification.dto;

public record SendNotificationRequest(
    Long userId,
    String title,
    String content,
    String type,
    String referenceType,
    Long referenceId
) {}
