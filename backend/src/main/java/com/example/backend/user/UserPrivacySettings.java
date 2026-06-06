package com.example.backend.user;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("user_privacy_settings")
public class UserPrivacySettings {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private String profileVisibility;
    private Integer showRealName;
    private Integer showEmail;
    private Integer showPhone;
    private Integer showStudentNumber;
    private Integer showLearningData;
    private Integer showOnlineStatus;
    private Integer allowDirectMessage;
    private Integer allowSearch;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static UserPrivacySettings defaults(Long userId) {
        UserPrivacySettings p = new UserPrivacySettings();
        p.userId = userId;
        p.profileVisibility = "classmates";
        p.showRealName = 1;
        p.showEmail = 0;
        p.showPhone = 0;
        p.showStudentNumber = 1;
        p.showLearningData = 1;
        p.showOnlineStatus = 0;
        p.allowDirectMessage = 1;
        p.allowSearch = 1;
        return p;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getProfileVisibility() { return profileVisibility; }
    public void setProfileVisibility(String profileVisibility) { this.profileVisibility = profileVisibility; }
    public Integer getShowRealName() { return showRealName; }
    public void setShowRealName(Integer showRealName) { this.showRealName = showRealName; }
    public Integer getShowEmail() { return showEmail; }
    public void setShowEmail(Integer showEmail) { this.showEmail = showEmail; }
    public Integer getShowPhone() { return showPhone; }
    public void setShowPhone(Integer showPhone) { this.showPhone = showPhone; }
    public Integer getShowStudentNumber() { return showStudentNumber; }
    public void setShowStudentNumber(Integer showStudentNumber) { this.showStudentNumber = showStudentNumber; }
    public Integer getShowLearningData() { return showLearningData; }
    public void setShowLearningData(Integer showLearningData) { this.showLearningData = showLearningData; }
    public Integer getShowOnlineStatus() { return showOnlineStatus; }
    public void setShowOnlineStatus(Integer showOnlineStatus) { this.showOnlineStatus = showOnlineStatus; }
    public Integer getAllowDirectMessage() { return allowDirectMessage; }
    public void setAllowDirectMessage(Integer allowDirectMessage) { this.allowDirectMessage = allowDirectMessage; }
    public Integer getAllowSearch() { return allowSearch; }
    public void setAllowSearch(Integer allowSearch) { this.allowSearch = allowSearch; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
