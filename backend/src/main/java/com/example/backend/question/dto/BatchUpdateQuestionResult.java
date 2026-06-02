package com.example.backend.question.dto;

import java.util.List;

public record BatchUpdateQuestionResult(
        int total,
        int successCount,
        int failCount,
        List<String> errors
) {
}
