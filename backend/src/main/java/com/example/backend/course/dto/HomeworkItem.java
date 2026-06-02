package com.example.backend.course.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HomeworkItem {
    private Long id;
    private String name;
    private LocalDateTime endAt;
    private int totalScore;
    private int maxSubmitCount;
}
