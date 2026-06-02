package com.example.backend.homework.dto;

import com.example.backend.homework.Homework;

public record HomeworkResponse(
    Long id,
    String name,
    Long courseId,
    String description,
    String startAt,
    String endAt,
    Integer totalScore,
    Integer maxSubmitCount,
    String gradingMode,
    Boolean allowLateSubmit,
    Integer lateSubmitPenalty,
    Integer published,
    Long createdBy,
    String createdAt
) {
    public static HomeworkResponse fromEntity(Homework h) {
        return new HomeworkResponse(
            h.getId(),
            h.getName(),
            h.getCourseId(),
            h.getDescription(),
            h.getStartAt() != null ? h.getStartAt().toString() : null,
            h.getEndAt() != null ? h.getEndAt().toString() : null,
            h.getTotalScore(),
            h.getMaxSubmitCount(),
            h.getGradingMode(),
            h.getAllowLateSubmit() != null && h.getAllowLateSubmit() == 1,
            h.getLateSubmitPenalty(),
            h.getPublished(),
            h.getCreatedBy(),
            h.getCreatedAt() != null ? h.getCreatedAt().toString() : null
        );
    }
}
