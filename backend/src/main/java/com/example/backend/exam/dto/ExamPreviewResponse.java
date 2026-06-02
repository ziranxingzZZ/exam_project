package com.example.backend.exam.dto;

import java.util.List;

public record ExamPreviewResponse(
        ExamResponse exam,
        List<ExamPreviewQuestionResponse> questions
) {
}
