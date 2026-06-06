package com.example.backend.user.dto;

import com.example.backend.user.UserPreferences;

public record UserPreferencesResponse(
        Long userId,
        String theme,
        String language,
        String fontSize,
        String editorTheme,
        Integer editorFontSize,
        Integer editorTabSize,
        Integer notifyEmail,
        Integer notifyInapp,
        Integer notifyExam,
        Integer notifyHomework,
        Integer notifySystem,
        Integer preferredLanguageId,
        String timezone
) {
    public static UserPreferencesResponse fromEntity(UserPreferences p) {
        return new UserPreferencesResponse(
                p.getUserId(),
                p.getTheme(),
                p.getLanguage(),
                p.getFontSize(),
                p.getEditorTheme(),
                p.getEditorFontSize(),
                p.getEditorTabSize(),
                p.getNotifyEmail(),
                p.getNotifyInapp(),
                p.getNotifyExam(),
                p.getNotifyHomework(),
                p.getNotifySystem(),
                p.getPreferredLanguageId(),
                p.getTimezone()
        );
    }
}
