package com.example.backend.homework.dto;

import com.example.backend.homework.HomeworkResult;

public record HomeworkResultResponse(
    Long id,
    Long homeworkId,
    Integer totalScore,
    Integer autoScore,
    Integer manualScore,
    Object detail,
    Integer submitCount,
    String submittedAt,
    String gradedAt
) {
    public static HomeworkResultResponse fromEntity(HomeworkResult r, Object detail) {
        return new HomeworkResultResponse(
            r.getId(),
            r.getHomeworkId(),
            r.getTotalScore(),
            r.getAutoScore(),
            r.getManualScore(),
            detail,
            r.getSubmitCount(),
            r.getSubmittedAt() != null ? r.getSubmittedAt().toString() : null,
            r.getGradedAt() != null ? r.getGradedAt().toString() : null
        );
    }
}
