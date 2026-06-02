package com.example.backend.exam.dto;

import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamMode;

import java.time.LocalDateTime;

public record ExamResponse(
        Long id,
        String name,
        ExamMode mode,
        LocalDateTime startAt,
        LocalDateTime endAt,
        Integer durationMinutes,
        Integer totalScore,
        Boolean allowResubmit,
        Boolean allowResume,
        Boolean published,
        Integer randomCount,
        String randomDifficulties,
        String randomKnowledgePoints,
        Long createdBy,
        Boolean completed,
        Boolean enableFullscreen,
        Integer maxSwitchCount,
        Boolean autoSubmitOnViolation,
        Integer lateToleranceMinutes,
        Integer maxSubmitCount
) {
    public static ExamResponse fromEntity(Exam exam) {
        return fromEntity(exam, null);
    }

    public static ExamResponse fromEntity(Exam exam, Boolean completed) {
        return new ExamResponse(
                exam.getId(),
                exam.getName(),
                exam.getMode(),
                exam.getStartAt(),
                exam.getEndAt(),
                exam.getDurationMinutes(),
                exam.getTotalScore(),
                exam.getAllowResubmit() != null && exam.getAllowResubmit() == 1,
                exam.getAllowResume() != null && exam.getAllowResume() == 1,
                exam.getPublished() != null && exam.getPublished() == 1,
                exam.getRandomCount(),
                exam.getRandomDifficulties(),
                exam.getRandomKnowledgePoints(),
                exam.getCreatedBy(),
                completed,
                exam.getEnableFullscreen() != null && exam.getEnableFullscreen() == 1,
                exam.getMaxSwitchCount() != null ? exam.getMaxSwitchCount() : 3,
                exam.getAutoSubmitOnViolation() != null && exam.getAutoSubmitOnViolation() == 1,
                exam.getLateToleranceMinutes(),
                exam.getMaxSubmitCount()
        );
    }
}
