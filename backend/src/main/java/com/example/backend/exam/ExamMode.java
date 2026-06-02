package com.example.backend.exam;

import com.baomidou.mybatisplus.annotation.IEnum;

public enum ExamMode implements IEnum<String> {
    FIXED("FIXED"),
    RANDOM("RANDOM");

    private final String value;

    ExamMode(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return value;
    }
}
