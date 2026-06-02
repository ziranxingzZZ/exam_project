package com.example.backend.exam.dto;

import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import com.example.backend.question.dto.TestCaseResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

public record ExamPreviewQuestionResponse(
        Long id,
        QuestionType type,
        String title,
        String description,
        String inputDesc,
        String outputDesc,
        String sampleInput,
        String sampleOutput,
        Difficulty difficulty,
        String knowledgePoints,
        Integer timeLimitMs,
        Integer memoryLimitMb,
        List<String> choiceOptions,
        Integer score,
        Integer orderIndex,
        List<TestCaseResponse> testCases
) {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static ExamPreviewQuestionResponse from(Question question, Integer score, Integer orderIndex, List<TestCaseResponse> testCases) {
        List<String> options = new ArrayList<>();
        if (question.getChoiceOptionsJson() != null && !question.getChoiceOptionsJson().isBlank()) {
            try {
                options = objectMapper.readValue(question.getChoiceOptionsJson(), new TypeReference<List<String>>() {});
            } catch (Exception e) {
                options = new ArrayList<>();
            }
        }
        return new ExamPreviewQuestionResponse(
                question.getId(),
                question.getType(),
                question.getTitle(),
                question.getDescription(),
                question.getInputDesc(),
                question.getOutputDesc(),
                question.getSampleInput(),
                question.getSampleOutput(),
                question.getDifficulty(),
                question.getKnowledgePoints(),
                question.getTimeLimitMs(),
                question.getMemoryLimitMb(),
                options,
                score,
                orderIndex,
                testCases
        );
    }
}
