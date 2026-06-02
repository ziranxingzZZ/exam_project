package com.example.backend.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateQuestionRequest(
        @NotBlank String title,
        @NotBlank String description,
        String inputDesc,
        String outputDesc,
        @NotBlank String difficulty,
        String type,
        String knowledgePoints,
        @NotNull Integer timeLimitMs,
        @NotNull Integer memoryLimitMb,
        String choiceOptionsJson,
        String choiceCorrectOption,
        String sampleInput,
        String sampleOutput
) {
}
