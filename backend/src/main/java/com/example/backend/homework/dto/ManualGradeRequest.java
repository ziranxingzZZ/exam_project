package com.example.backend.homework.dto;

public record ManualGradeRequest(
    Long submissionId,
    Integer score,
    String comment
) {}
