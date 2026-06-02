package com.example.backend.notification.dto;

import java.util.List;

public record BatchClassNotificationRequest(
    List<Long> classIds,
    String title,
    String content,
    String type,
    String referenceType,
    Long referenceId
) {}
