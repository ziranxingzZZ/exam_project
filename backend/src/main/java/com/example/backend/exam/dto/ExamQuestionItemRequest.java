package com.example.backend.exam.dto;

import jakarta.validation.constraints.NotNull;

public record ExamQuestionItemRequest(
        @NotNull Long questionId,
        @NotNull Integer score,
        Integer orderIndex
) {
}
