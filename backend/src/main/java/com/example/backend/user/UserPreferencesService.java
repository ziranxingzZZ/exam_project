package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.UserPreferencesMapper;
import com.example.backend.user.dto.UserPreferencesResponse;
import com.example.backend.user.dto.UserPreferencesUpdateRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class UserPreferencesService {

    private static final String[] ALLOWED_THEMES = {"light", "dark", "auto"};
    private static final String[] ALLOWED_LANGUAGES = {"zh-CN", "en-US"};
    private static final String[] ALLOWED_FONT_SIZES = {"small", "medium", "large"};

    private final UserPreferencesMapper preferencesMapper;

    public UserPreferencesService(UserPreferencesMapper preferencesMapper) {
        this.preferencesMapper = preferencesMapper;
    }

    public UserPreferencesResponse getOrDefault(Long userId) {
        UserPreferences p = findOrCreate(userId);
        return UserPreferencesResponse.fromEntity(p);
    }

    public UserPreferencesResponse update(Long userId, UserPreferencesUpdateRequest req) {
        UserPreferences p = findOrCreate(userId);

        if (req.theme() != null) {
            validateOption("主题", req.theme(), ALLOWED_THEMES);
            p.setTheme(req.theme());
        }
        if (req.language() != null) {
            validateOption("语言", req.language(), ALLOWED_LANGUAGES);
            p.setLanguage(req.language());
        }
        if (req.fontSize() != null) {
            validateOption("字号", req.fontSize(), ALLOWED_FONT_SIZES);
            p.setFontSize(req.fontSize());
        }
        if (req.editorTheme() != null) p.setEditorTheme(req.editorTheme());
        if (req.editorFontSize() != null) {
            if (req.editorFontSize() < 10 || req.editorFontSize() > 32) {
                throw new IllegalArgumentException("编辑器字号必须在 10-32 之间");
            }
            p.setEditorFontSize(req.editorFontSize());
        }
        if (req.editorTabSize() != null) {
            if (req.editorTabSize() < 1 || req.editorTabSize() > 8) {
                throw new IllegalArgumentException("Tab 宽度必须在 1-8 之间");
            }
            p.setEditorTabSize(req.editorTabSize());
        }
        if (req.notifyEmail() != null) p.setNotifyEmail(clamp01(req.notifyEmail()));
        if (req.notifyInapp() != null) p.setNotifyInapp(clamp01(req.notifyInapp()));
        if (req.notifyExam() != null) p.setNotifyExam(clamp01(req.notifyExam()));
        if (req.notifyHomework() != null) p.setNotifyHomework(clamp01(req.notifyHomework()));
        if (req.notifySystem() != null) p.setNotifySystem(clamp01(req.notifySystem()));
        if (req.preferredLanguageId() != null) p.setPreferredLanguageId(req.preferredLanguageId());
        if (req.timezone() != null) p.setTimezone(req.timezone());

        p.setUpdatedAt(LocalDateTime.now());
        preferencesMapper.updateById(p);
        return UserPreferencesResponse.fromEntity(p);
    }

    public UserPreferences findOrCreate(Long userId) {
        UserPreferences p = preferencesMapper.selectOne(
                new QueryWrapper<UserPreferences>().eq("user_id", userId)
        );
        if (p == null) {
            p = UserPreferences.defaults(userId);
            p.setCreatedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            preferencesMapper.insert(p);
        }
        return p;
    }

    private void validateOption(String fieldName, String value, String[] allowed) {
        for (String a : allowed) {
            if (a.equalsIgnoreCase(value)) return;
        }
        throw new IllegalArgumentException(fieldName + " 必须是 " + String.join("/", allowed) + " 之一");
    }

    private Integer clamp01(Integer v) {
        if (v == null) return null;
        return v != 0 ? 1 : 0;
    }
}
