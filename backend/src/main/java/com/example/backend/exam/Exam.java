package com.example.backend.exam;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("exams")
public class Exam {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private ExamMode mode;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    private Integer durationMinutes;

    private Integer totalScore;

    private Integer allowResubmit;

    private Integer allowResume;

    private Integer published;

    private String status;

    private Integer randomCount;

    private String randomDifficulties;

    private String randomKnowledgePoints;

    private String randomTypes;

    private Long createdBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;

    private Integer enableFullscreen;

    private Integer maxSwitchCount;

    private Integer autoSubmitOnViolation;
    private Integer lateToleranceMinutes;
    private Integer maxSubmitCount;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ExamMode getMode() {
        return mode;
    }

    public void setMode(ExamMode mode) {
        this.mode = mode;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public void setStartAt(LocalDateTime startAt) {
        this.startAt = startAt;
    }

    public LocalDateTime getEndAt() {
        return endAt;
    }

    public void setEndAt(LocalDateTime endAt) {
        this.endAt = endAt;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public Integer getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(Integer totalScore) {
        this.totalScore = totalScore;
    }

    public Integer getAllowResubmit() {
        return allowResubmit;
    }

    public void setAllowResubmit(Integer allowResubmit) {
        this.allowResubmit = allowResubmit;
    }

    public Integer getAllowResume() {
        return allowResume;
    }

    public void setAllowResume(Integer allowResume) {
        this.allowResume = allowResume;
    }

    public Integer getPublished() {
        return published;
    }

    public void setPublished(Integer published) {
        this.published = published;
    }

    public Integer getRandomCount() {
        return randomCount;
    }

    public void setRandomCount(Integer randomCount) {
        this.randomCount = randomCount;
    }

    public String getRandomDifficulties() {
        return randomDifficulties;
    }

    public void setRandomDifficulties(String randomDifficulties) {
        this.randomDifficulties = randomDifficulties;
    }

    public String getRandomKnowledgePoints() {
        return randomKnowledgePoints;
    }

    public void setRandomKnowledgePoints(String randomKnowledgePoints) {
        this.randomKnowledgePoints = randomKnowledgePoints;
    }

    public String getRandomTypes() {
        return randomTypes;
    }

    public void setRandomTypes(String randomTypes) {
        this.randomTypes = randomTypes;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Integer getDeleted() {
        return deleted;
    }

    public void setDeleted(Integer deleted) {
        this.deleted = deleted;
    }

    public Integer getEnableFullscreen() {
        return enableFullscreen;
    }

    public void setEnableFullscreen(Integer enableFullscreen) {
        this.enableFullscreen = enableFullscreen;
    }

    public Integer getMaxSwitchCount() {
        return maxSwitchCount;
    }

    public void setMaxSwitchCount(Integer maxSwitchCount) {
        this.maxSwitchCount = maxSwitchCount;
    }

    public Integer getAutoSubmitOnViolation() {
        return autoSubmitOnViolation;
    }

    public void setAutoSubmitOnViolation(Integer autoSubmitOnViolation) {
        this.autoSubmitOnViolation = autoSubmitOnViolation;
    }

    public Integer getLateToleranceMinutes() {
        return lateToleranceMinutes;
    }

    public void setLateToleranceMinutes(Integer lateToleranceMinutes) {
        this.lateToleranceMinutes = lateToleranceMinutes;
    }

    public Integer getMaxSubmitCount() {
        return maxSubmitCount;
    }

    public void setMaxSubmitCount(Integer maxSubmitCount) {
        this.maxSubmitCount = maxSubmitCount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
