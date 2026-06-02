package com.example.backend.user.dto;

import jakarta.validation.constraints.Size;

public record UpdateMeRequest(
        @Size(max = 64) String realName,
        @Size(max = 64) String studentNumber,
        @Size(max = 128) String email,
        String oldPassword,
        @Size(min = 6, max = 128) String newPassword
) {
}
