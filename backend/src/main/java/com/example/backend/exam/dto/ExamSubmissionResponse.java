package com.example.backend.exam.dto;

import com.example.backend.exam.ExamSubmission;

import java.time.LocalDateTime;

public record ExamSubmissionResponse(
        Long id,
        Long questionId,
        String status,
        Integer score,
        LocalDateTime createdAt,
        Object detail
) {
    public static ExamSubmissionResponse fromEntity(ExamSubmission submission, Object detail) {
        return new ExamSubmissionResponse(
                submission.getId(),
                submission.getQuestionId(),
                submission.getStatus(),
                submission.getScore(),
                submission.getCreatedAt(),
                detail
        );
    }
}
