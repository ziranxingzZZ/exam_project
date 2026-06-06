package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.UserPrivacySettingsMapper;
import com.example.backend.user.dto.UserPrivacySettingsResponse;
import com.example.backend.user.dto.UserPrivacySettingsUpdateRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class UserPrivacySettingsService {

    private static final String[] ALLOWED_VISIBILITY = {"public", "classmates", "teachers", "private"};

    private final UserPrivacySettingsMapper privacyMapper;

    public UserPrivacySettingsService(UserPrivacySettingsMapper privacyMapper) {
        this.privacyMapper = privacyMapper;
    }

    public UserPrivacySettingsResponse getOrDefault(Long userId) {
        UserPrivacySettings p = findOrCreate(userId);
        return UserPrivacySettingsResponse.fromEntity(p);
    }

    public UserPrivacySettingsResponse update(Long userId, UserPrivacySettingsUpdateRequest req) {
        UserPrivacySettings p = findOrCreate(userId);

        if (req.profileVisibility() != null) {
            boolean ok = false;
            for (String v : ALLOWED_VISIBILITY) {
                if (v.equalsIgnoreCase(req.profileVisibility())) { ok = true; break; }
            }
            if (!ok) {
                throw new IllegalArgumentException("可见性必须是 " + String.join("/", ALLOWED_VISIBILITY) + " 之一");
            }
            p.setProfileVisibility(req.profileVisibility().toLowerCase());
        }
        if (req.showRealName() != null) p.setShowRealName(clamp01(req.showRealName()));
        if (req.showEmail() != null) p.setShowEmail(clamp01(req.showEmail()));
        if (req.showPhone() != null) p.setShowPhone(clamp01(req.showPhone()));
        if (req.showStudentNumber() != null) p.setShowStudentNumber(clamp01(req.showStudentNumber()));
        if (req.showLearningData() != null) p.setShowLearningData(clamp01(req.showLearningData()));
        if (req.showOnlineStatus() != null) p.setShowOnlineStatus(clamp01(req.showOnlineStatus()));
        if (req.allowDirectMessage() != null) p.setAllowDirectMessage(clamp01(req.allowDirectMessage()));
        if (req.allowSearch() != null) p.setAllowSearch(clamp01(req.allowSearch()));

        p.setUpdatedAt(LocalDateTime.now());
        privacyMapper.updateById(p);
        return UserPrivacySettingsResponse.fromEntity(p);
    }

    public UserPrivacySettings findOrCreate(Long userId) {
        UserPrivacySettings p = privacyMapper.selectOne(
                new QueryWrapper<UserPrivacySettings>().eq("user_id", userId)
        );
        if (p == null) {
            p = UserPrivacySettings.defaults(userId);
            p.setCreatedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            privacyMapper.insert(p);
        }
        return p;
    }

    private Integer clamp01(Integer v) {
        return (v == null || v == 0) ? 0 : 1;
    }
}
