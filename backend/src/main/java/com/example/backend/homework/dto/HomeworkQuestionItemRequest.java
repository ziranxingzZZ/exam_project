package com.example.backend.homework.dto;

public record HomeworkQuestionItemRequest(
    Long questionId,
    Integer score,
    Integer orderIndex
) {}
