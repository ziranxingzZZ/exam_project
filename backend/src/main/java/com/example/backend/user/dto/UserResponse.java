package com.example.backend.user.dto;

import com.example.backend.security.FieldEncryptor;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;

public record UserResponse(
        Long id,
        String username,
        Role role,
        String realName,
        String studentNumber,
        String email,
        String phone,
        String avatar,
        Integer enabled
) {
    public static UserResponse fromEntity(ExamUser user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.getRealName(),
                user.getStudentNumber(),
                user.getEmail(), // 未解密，用于不需要邮箱明文的场景
                user.getPhone(),
                user.getAvatar(),
                user.getEnabled()
        );
    }

    public static UserResponse fromEntity(ExamUser user, FieldEncryptor encryptor) {
        String decryptedEmail = null;
        if (user.getEmail() != null && !user.getEmail().isEmpty()) {
            try {
                decryptedEmail = encryptor.decrypt(user.getEmail());
            } catch (Exception e) {
                decryptedEmail = user.getEmail(); // 解密失败返回原值
            }
        }
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.getRealName(),
                user.getStudentNumber(),
                decryptedEmail,
                user.getPhone(),
                user.getAvatar(),
                user.getEnabled()
        );
    }
}
