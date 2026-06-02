package com.example.backend.exam.dto;

import jakarta.validation.constraints.NotNull;

public record ManualScoreRequest(
        @NotNull Integer manualScore
) {
}
