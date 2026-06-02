package com.example.backend.exam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ExamRunRequest(
        @NotNull Long questionId,
        @NotNull Integer languageId,
        @NotBlank String sourceCode
) {
}
