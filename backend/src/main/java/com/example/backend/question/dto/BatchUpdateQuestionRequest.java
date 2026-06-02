package com.example.backend.question.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record BatchUpdateQuestionRequest(
        @NotEmpty(message = "题目ID列表不能为空")
        List<Long> ids,

        String difficulty,
        String type,
        String knowledgePoints,
        Integer timeLimitMs,
        Integer memoryLimitMb,
        Boolean published
) {
}
