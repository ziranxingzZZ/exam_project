package com.example.backend.homework;

import java.time.LocalDateTime;

/**
 * 作业学生授权列表 - 包含学生基本信息
 */
public record HomeworkStudentInfo(
        Long id,
        Long homeworkId,
        Long studentId,
        String username,
        String realName,
        String studentNumber,
        Long classId,
        String className,
        LocalDateTime createdAt
) {
}
