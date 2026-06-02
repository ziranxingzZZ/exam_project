package com.example.backend.exam.dto;

import jakarta.validation.constraints.NotNull;

public record ExamSubmitRequest(
        @NotNull Long questionId,
        Integer languageId,
        String sourceCode,
        String selectedOption
) {
}
