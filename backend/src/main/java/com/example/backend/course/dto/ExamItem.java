package com.example.backend.course.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ExamItem {
    private Long id;
    private String name;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private int durationMinutes;
    private int totalScore;
}
