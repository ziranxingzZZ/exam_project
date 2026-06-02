package com.example.backend.homework.dto;

import com.example.backend.homework.HomeworkSubmission;

public record HomeworkSubmissionResponse(
    Long id,
    Long homeworkId,
    Long questionId,
    Integer languageId,
    String status,
    Integer score,
    Integer manualScore,
    String comment,
    Object detail,
    Integer submitCount,
    String createdAt,
    String gradedAt
) {
    public static HomeworkSubmissionResponse fromEntity(HomeworkSubmission s, Object detail) {
        return new HomeworkSubmissionResponse(
            s.getId(),
            s.getHomeworkId(),
            s.getQuestionId(),
            s.getLanguageId(),
            s.getStatus(),
            s.getScore(),
            s.getManualScore(),
            s.getComment(),
            detail,
            s.getSubmitCount(),
            s.getCreatedAt() != null ? s.getCreatedAt().toString() : null,
            s.getGradedAt() != null ? s.getGradedAt().toString() : null
        );
    }
}
