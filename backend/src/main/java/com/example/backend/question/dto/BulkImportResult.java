package com.example.backend.question.dto;

import java.util.List;

public record BulkImportResult(
        int total,
        int successCount,
        int failCount,
        List<String> errors
) {
}
