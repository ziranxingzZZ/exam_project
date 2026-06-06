package com.example.backend.user.dto;

import com.example.backend.user.UserPrivacySettings;

public record UserPrivacySettingsResponse(
        Long userId,
        String profileVisibility,
        Integer showRealName,
        Integer showEmail,
        Integer showPhone,
        Integer showStudentNumber,
        Integer showLearningData,
        Integer showOnlineStatus,
        Integer allowDirectMessage,
        Integer allowSearch
) {
    public static UserPrivacySettingsResponse fromEntity(UserPrivacySettings p) {
        return new UserPrivacySettingsResponse(
                p.getUserId(),
                p.getProfileVisibility(),
                p.getShowRealName(),
                p.getShowEmail(),
                p.getShowPhone(),
                p.getShowStudentNumber(),
                p.getShowLearningData(),
                p.getShowOnlineStatus(),
                p.getAllowDirectMessage(),
                p.getAllowSearch()
        );
    }
}
