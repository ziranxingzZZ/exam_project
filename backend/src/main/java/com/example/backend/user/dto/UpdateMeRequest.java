package com.example.backend.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateMeRequest(
        @Size(max = 64) String realName,
        @Size(max = 64) String studentNumber,
        @Size(max = 128) String email,
        @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,
        @Size(max = 512) String avatar,
        String oldPassword,
        @Size(min = 6, max = 128, message = "新密码长度必须在 6-128 位之间")
        String newPassword
) {
}
