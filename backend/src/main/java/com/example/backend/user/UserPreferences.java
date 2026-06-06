package com.example.backend.user;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("user_preferences")
public class UserPreferences {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private String theme;
    private String language;
    private String fontSize;
    private String editorTheme;
    private Integer editorFontSize;
    private Integer editorTabSize;
    private Integer notifyEmail;
    private Integer notifyInapp;
    private Integer notifyExam;
    private Integer notifyHomework;
    private Integer notifySystem;
    private Integer preferredLanguageId;
    private String timezone;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static UserPreferences defaults(Long userId) {
        UserPreferences p = new UserPreferences();
        p.userId = userId;
        p.theme = "light";
        p.language = "zh-CN";
        p.fontSize = "medium";
        p.editorTheme = "vs";
        p.editorFontSize = 14;
        p.editorTabSize = 4;
        p.notifyEmail = 1;
        p.notifyInapp = 1;
        p.notifyExam = 1;
        p.notifyHomework = 1;
        p.notifySystem = 1;
        p.preferredLanguageId = 62;
        p.timezone = "Asia/Shanghai";
        return p;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getTheme() { return theme; }
    public void setTheme(String theme) { this.theme = theme; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getFontSize() { return fontSize; }
    public void setFontSize(String fontSize) { this.fontSize = fontSize; }
    public String getEditorTheme() { return editorTheme; }
    public void setEditorTheme(String editorTheme) { this.editorTheme = editorTheme; }
    public Integer getEditorFontSize() { return editorFontSize; }
    public void setEditorFontSize(Integer editorFontSize) { this.editorFontSize = editorFontSize; }
    public Integer getEditorTabSize() { return editorTabSize; }
    public void setEditorTabSize(Integer editorTabSize) { this.editorTabSize = editorTabSize; }
    public Integer getNotifyEmail() { return notifyEmail; }
    public void setNotifyEmail(Integer notifyEmail) { this.notifyEmail = notifyEmail; }
    public Integer getNotifyInapp() { return notifyInapp; }
    public void setNotifyInapp(Integer notifyInapp) { this.notifyInapp = notifyInapp; }
    public Integer getNotifyExam() { return notifyExam; }
    public void setNotifyExam(Integer notifyExam) { this.notifyExam = notifyExam; }
    public Integer getNotifyHomework() { return notifyHomework; }
    public void setNotifyHomework(Integer notifyHomework) { this.notifyHomework = notifyHomework; }
    public Integer getNotifySystem() { return notifySystem; }
    public void setNotifySystem(Integer notifySystem) { this.notifySystem = notifySystem; }
    public Integer getPreferredLanguageId() { return preferredLanguageId; }
    public void setPreferredLanguageId(Integer preferredLanguageId) { this.preferredLanguageId = preferredLanguageId; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
