package com.example.backend.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 64) String username,
        @NotBlank @Pattern(regexp = "^(?=.*[a-zA-Z])(?=.*\\d).{6,}$", message = "密码至少6位，需包含字母和数字") String password,
        String realName,
        String studentId,
        String email,
        String role
) {
}
