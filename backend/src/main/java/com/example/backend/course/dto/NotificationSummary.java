package com.example.backend.course.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class NotificationSummary {
    private Long id;
    private String courseName;
    private String title;
    private String content;
    private boolean read;
    private LocalDateTime publishedAt;
}
