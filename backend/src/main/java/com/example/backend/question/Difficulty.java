package com.example.backend.question;

import com.baomidou.mybatisplus.annotation.IEnum;

public enum Difficulty implements IEnum<String> {
    EASY("EASY"),
    MEDIUM("MEDIUM"),
    HARD("HARD");

    private final String value;

    Difficulty(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return value;
    }
}
