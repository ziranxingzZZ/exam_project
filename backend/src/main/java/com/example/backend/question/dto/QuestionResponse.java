package com.example.backend.question.dto;

import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;

public record QuestionResponse(
        Long id,
        String type,
        String title,
        String description,
        String inputDesc,
        String outputDesc,
        String difficulty,
        String knowledgePoints,
        Integer timeLimitMs,
        Integer memoryLimitMb,
        List<String> choiceOptions,
        String choiceCorrectOption,
        Long createdBy,
        String sampleInput,
        String sampleOutput,
        Integer published,
        String explanationText,
        String explanationImageUrl,
        String explanationPdfUrl,
        Long courseId
) {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static QuestionResponse fromEntity(Question question) {
        List<String> choiceOptions = null;
        if (question.getChoiceOptionsJson() != null && !question.getChoiceOptionsJson().isBlank()) {
            try {
                choiceOptions = objectMapper.readValue(question.getChoiceOptionsJson(), new TypeReference<List<String>>() {});
            } catch (Exception e) {
            }
        }

        return new QuestionResponse(
                question.getId(),
                question.getType() != null ? question.getType().name() : null,
                question.getTitle(),
                question.getDescription(),
                question.getInputDesc(),
                question.getOutputDesc(),
                question.getDifficulty() != null ? question.getDifficulty().name() : null,
                question.getKnowledgePoints(),
                question.getTimeLimitMs(),
                question.getMemoryLimitMb(),
                choiceOptions,
                question.getChoiceCorrectOption(),
                question.getCreatedBy(),
                question.getSampleInput(),
                question.getSampleOutput(),
                question.getPublished(),
                question.getExplanationText(),
                question.getExplanationImageUrl(),
                question.getExplanationPdfUrl(),
                question.getCourseId()
        );
    }

    public static QuestionResponse forStudent(Question question) {
        List<String> choiceOptions = null;
        if (question.getChoiceOptionsJson() != null && !question.getChoiceOptionsJson().isBlank()) {
            try {
                choiceOptions = objectMapper.readValue(question.getChoiceOptionsJson(), new TypeReference<List<String>>() {});
            } catch (Exception e) {
            }
        }

        String sampleInput = question.getSampleInput();
        String sampleOutput = question.getSampleOutput();

        return new QuestionResponse(
                question.getId(),
                question.getType() != null ? question.getType().name() : null,
                question.getTitle(),
                question.getDescription(),
                question.getInputDesc(),
                question.getOutputDesc(),
                question.getDifficulty() != null ? question.getDifficulty().name() : null,
                question.getKnowledgePoints(),
                question.getTimeLimitMs(),
                question.getMemoryLimitMb(),
                choiceOptions,
                null,
                question.getCreatedBy(),
                sampleInput,
                sampleOutput,
                question.getPublished(),
                null,
                null,
                null,
                question.getCourseId()
        );
    }

    public static QuestionResponse forStudent(Question question, String fallbackInput, String fallbackOutput) {
        QuestionResponse base = forStudent(question);
        String sampleInput = base.sampleInput() != null && !base.sampleInput().isBlank()
                ? base.sampleInput() : fallbackInput;
        String sampleOutput = base.sampleOutput() != null && !base.sampleOutput().isBlank()
                ? base.sampleOutput() : fallbackOutput;

        return new QuestionResponse(
                base.id(),
                base.type(),
                base.title(),
                base.description(),
                base.inputDesc(),
                base.outputDesc(),
                base.difficulty(),
                base.knowledgePoints(),
                base.timeLimitMs(),
                base.memoryLimitMb(),
                base.choiceOptions(),
                null,
                base.createdBy(),
                sampleInput,
                sampleOutput,
                base.published(),
                null,
                null,
                null,
                base.courseId()
        );
    }
}
