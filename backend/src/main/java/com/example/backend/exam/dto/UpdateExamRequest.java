package com.example.backend.exam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record UpdateExamRequest(
        @NotBlank String name,
        @NotBlank String mode,
        @NotNull LocalDateTime startAt,
        @NotNull LocalDateTime endAt,
        @NotNull Integer durationMinutes,
        @NotNull Integer totalScore,
        @NotNull Boolean allowResubmit,
        @NotNull Boolean allowResume,
        Integer randomCount,
        String randomDifficulties,
        String randomKnowledgePoints,
        String randomTypes,
        Boolean enableFullscreen,
        Integer maxSwitchCount,
        Boolean autoSubmitOnViolation,
        Integer lateToleranceMinutes,
        Integer maxSubmitCount
) {
}
