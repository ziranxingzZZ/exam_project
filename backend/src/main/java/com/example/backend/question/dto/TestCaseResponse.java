package com.example.backend.question.dto;

import com.example.backend.question.QuestionTestCase;

public record TestCaseResponse(
        Long id,
        String inputData,
        String expectedOutput,
        Boolean hidden,
        Integer orderIndex
) {
    public static TestCaseResponse fromEntity(QuestionTestCase testCase) {
        return new TestCaseResponse(
                testCase.getId(),
                testCase.getInputData(),
                testCase.getExpectedOutput(),
                testCase.getHidden() != null && testCase.getHidden() == 1,
                testCase.getOrderIndex()
        );
    }
}
