package com.example.backend.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record TestCaseRequest(
        @NotBlank String inputData,
        @NotBlank String expectedOutput,
        @NotNull Boolean hidden,
        Integer orderIndex
) {
}
