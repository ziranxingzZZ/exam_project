package com.example.backend.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateQuestionRequest(
        @NotBlank String type,
        @NotBlank @Size(max = 255) String title,
        @NotBlank String description,
        String inputDesc,
        String outputDesc,
        @NotBlank String difficulty,
        String knowledgePoints,
        @NotNull Integer timeLimitMs,
        @NotNull Integer memoryLimitMb,
        String choiceOptionsJson,
        String choiceCorrectOption,
        List<TestCaseRequest> testCases,
        String sampleInput,
        String sampleOutput
) {
}
