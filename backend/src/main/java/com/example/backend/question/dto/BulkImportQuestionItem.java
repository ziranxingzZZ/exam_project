package com.example.backend.question.dto;

import java.util.List;

public class BulkImportQuestionItem {
    private String type;
    private String title;
    private String description;
    private String inputDesc;
    private String outputDesc;
    private String difficulty;
    private Integer timeLimitMs;
    private Integer memoryLimitMb;
    private String knowledgePoints;
    private List<String> choiceOptions;
    private String choiceCorrectOption;
    private List<TestCaseRequest> testCases;
    private String sampleInput;
    private String sampleOutput;

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getInputDesc() { return inputDesc; }
    public void setInputDesc(String inputDesc) { this.inputDesc = inputDesc; }

    public String getOutputDesc() { return outputDesc; }
    public void setOutputDesc(String outputDesc) { this.outputDesc = outputDesc; }

    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }

    public Integer getTimeLimitMs() { return timeLimitMs; }
    public void setTimeLimitMs(Integer timeLimitMs) { this.timeLimitMs = timeLimitMs; }

    public Integer getMemoryLimitMb() { return memoryLimitMb; }
    public void setMemoryLimitMb(Integer memoryLimitMb) { this.memoryLimitMb = memoryLimitMb; }

    public String getKnowledgePoints() { return knowledgePoints; }
    public void setKnowledgePoints(String knowledgePoints) { this.knowledgePoints = knowledgePoints; }

    public List<String> getChoiceOptions() { return choiceOptions; }
    public void setChoiceOptions(List<String> choiceOptions) { this.choiceOptions = choiceOptions; }

    public String getChoiceCorrectOption() { return choiceCorrectOption; }
    public void setChoiceCorrectOption(String choiceCorrectOption) { this.choiceCorrectOption = choiceCorrectOption; }

    public List<TestCaseRequest> getTestCases() { return testCases; }
    public void setTestCases(List<TestCaseRequest> testCases) { this.testCases = testCases; }

    public String getSampleInput() { return sampleInput; }
    public void setSampleInput(String sampleInput) { this.sampleInput = sampleInput; }

    public String getSampleOutput() { return sampleOutput; }
    public void setSampleOutput(String sampleOutput) { this.sampleOutput = sampleOutput; }
}
