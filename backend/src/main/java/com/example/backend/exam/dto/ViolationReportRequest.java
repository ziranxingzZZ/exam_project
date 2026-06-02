package com.example.backend.exam.dto;

import jakarta.validation.constraints.NotNull;

public class ViolationReportRequest {
    @NotNull(message = "examId is required")
    private Long examId;
    
    @NotNull(message = "violationType is required")
    private String violationType;
    
    private String detail;
    
    @NotNull(message = "timestamp is required")
    private Long timestamp;

    public Long getExamId() {
        return examId;
    }

    public void setExamId(Long examId) {
        this.examId = examId;
    }

    public String getViolationType() {
        return violationType;
    }

    public void setViolationType(String violationType) {
        this.violationType = violationType;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }
}