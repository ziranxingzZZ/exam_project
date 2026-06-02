package com.example.backend.exam.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record SetExamQuestionsRequest(
        @NotEmpty List<ExamQuestionItemRequest> questions
) {
}
