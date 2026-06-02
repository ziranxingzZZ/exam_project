package com.example.backend.exam;

import com.baomidou.mybatisplus.annotation.IEnum;

public enum ExamStatus implements IEnum<String> {
    DRAFT("DRAFT"),
    PUBLISHED("PUBLISHED"),
    IN_PROGRESS("IN_PROGRESS"),
    PAUSED("PAUSED"),
    ENDED("ENDED");

    private final String value;

    ExamStatus(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return value;
    }
}
