package com.example.backend.exam.dto;

import com.example.backend.exam.ExamResult;

public record ExamResultResponse(
        Long examId,
        Long studentId,
        Integer totalScore,
        Integer manualScore,
        Integer finalScore,
        Object detail
) {
    public static ExamResultResponse fromEntity(ExamResult result, Object detail) {
        Integer finalScore = result.getManualScore() != null ? result.getManualScore() : result.getTotalScore();
        return new ExamResultResponse(
                result.getExamId(),
                result.getStudentId(),
                result.getTotalScore(),
                result.getManualScore(),
                finalScore,
                detail
        );
    }
}
