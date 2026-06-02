package com.example.backend.homework.dto;

import jakarta.validation.constraints.NotNull;

public record HomeworkSubmitRequest(
    @NotNull(message = "题目ID不能为空") Long questionId,
    Integer languageId,
    String sourceCode,
    String selectedOption
) {}
