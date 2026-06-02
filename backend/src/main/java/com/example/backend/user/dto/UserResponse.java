package com.example.backend.user.dto;

import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;

public record UserResponse(
        Long id,
        String username,
        Role role,
        String realName,
        String studentNumber,
        String email
) {
    public static UserResponse fromEntity(ExamUser user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.getRealName(),
                user.getStudentNumber(),
                user.getEmail()
        );
    }
}
