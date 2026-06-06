package com.example.backend.user.dto;

import jakarta.validation.constraints.Size;

public record UserPrivacySettingsUpdateRequest(
        @Size(max = 32) String profileVisibility,
        Integer showRealName,
        Integer showEmail,
        Integer showPhone,
        Integer showStudentNumber,
        Integer showLearningData,
        Integer showOnlineStatus,
        Integer allowDirectMessage,
        Integer allowSearch
) {
}
