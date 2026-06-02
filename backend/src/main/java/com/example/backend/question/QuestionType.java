package com.example.backend.question;

import com.baomidou.mybatisplus.annotation.IEnum;

public enum QuestionType implements IEnum<String> {
    PROGRAMMING("PROGRAMMING"),
    SINGLE_CHOICE("SINGLE_CHOICE"),
    MULTIPLE_CHOICE("MULTIPLE_CHOICE"),
    TRUE_FALSE("TRUE_FALSE"),
    FILL_BLANK("FILL_BLANK");

    private final String value;

    QuestionType(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return value;
    }
}
