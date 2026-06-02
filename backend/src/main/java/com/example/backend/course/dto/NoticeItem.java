package com.example.backend.course.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class NoticeItem {
    private Long id;
    private String title;
    private String content;
    private boolean read;
    private LocalDateTime publishedAt;
}
