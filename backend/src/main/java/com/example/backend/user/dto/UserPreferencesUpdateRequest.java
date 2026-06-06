package com.example.backend.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 用户偏好更新请求 - 局部更新，只传需要修改的字段
 */
public record UserPreferencesUpdateRequest(
        @Size(max = 32) String theme,
        @Size(max = 16) String language,
        @Size(max = 16) String fontSize,
        @Size(max = 32) String editorTheme,
        Integer editorFontSize,
        Integer editorTabSize,
        Integer notifyEmail,
        Integer notifyInapp,
        Integer notifyExam,
        Integer notifyHomework,
        Integer notifySystem,
        Integer preferredLanguageId,
        @Size(max = 64) String timezone
) {
}
