package com.example.backend.exam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record CreateExamRequest(
        @NotBlank String name,
        @NotBlank String mode,
        LocalDateTime startAt,
        LocalDateTime endAt,
        @NotNull Integer durationMinutes,
        @NotNull Integer totalScore,
        Boolean allowResubmit,
        Boolean allowResume,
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
