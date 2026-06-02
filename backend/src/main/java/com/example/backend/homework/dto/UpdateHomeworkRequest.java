package com.example.backend.homework.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record UpdateHomeworkRequest(
    @NotBlank(message = "作业名称不能为空") String name,
    Long courseId,
    String description,
    @NotNull(message = "开始时间不能为空") LocalDateTime startAt,
    @NotNull(message = "结束时间不能为空") LocalDateTime endAt,
    Integer totalScore,
    Integer maxSubmitCount,
    String gradingMode,
    Boolean allowLateSubmit,
    Integer lateSubmitPenalty
) {}
