package com.example.backend.exam.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ExamPaperResponse(
        ExamResponse exam,
        LocalDateTime startedAt,
        LocalDateTime deadlineAt,
        LocalDateTime finishedAt,
        List<ExamPaperQuestionResponse> questions
) {
}
