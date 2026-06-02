package com.example.backend.user.dto;

import java.util.List;

public record BatchImportResult(
        int total,
        int successCount,
        int failureCount,
        List<String> errors
) {
}
