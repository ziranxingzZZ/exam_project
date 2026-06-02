package com.example.backend.user;

import com.baomidou.mybatisplus.annotation.IEnum;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Role implements IEnum<String> {
    SUPER_ADMIN("SUPER_ADMIN"),
    TEACHER("TEACHER"),
    STUDENT("STUDENT");

    private final String value;

    Role(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return value;
    }

    @JsonValue
    public String getJsonValue() {
        return value;
    }

    public static Role fromString(String input) {
        if (input == null) {
            throw new IllegalArgumentException("role不能为空");
        }
        String normalized = input.trim().toUpperCase();
        for (Role role : values()) {
            if (role.value.equals(normalized)) {
                return role;
            }
        }
        throw new IllegalArgumentException("不支持的role: " + input);
    }
}
