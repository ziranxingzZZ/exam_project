package com.example.backend.homework;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("homeworks")
public class Homework {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private Long courseId;

    private String description;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    private Integer totalScore;

    private Integer maxSubmitCount;

    private String gradingMode;

    private Integer allowLateSubmit;

    private Integer lateSubmitPenalty;

    private Integer published;

    private Long createdBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;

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

    public Long getCourseId() {
        return courseId;
    }

    public void setCourseId(Long courseId) {
        this.courseId = courseId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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

    public Integer getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(Integer totalScore) {
        this.totalScore = totalScore;
    }

    public Integer getMaxSubmitCount() {
        return maxSubmitCount;
    }

    public void setMaxSubmitCount(Integer maxSubmitCount) {
        this.maxSubmitCount = maxSubmitCount;
    }

    public String getGradingMode() {
        return gradingMode;
    }

    public void setGradingMode(String gradingMode) {
        this.gradingMode = gradingMode;
    }

    public Integer getAllowLateSubmit() {
        return allowLateSubmit;
    }

    public void setAllowLateSubmit(Integer allowLateSubmit) {
        this.allowLateSubmit = allowLateSubmit;
    }

    public Integer getLateSubmitPenalty() {
        return lateSubmitPenalty;
    }

    public void setLateSubmitPenalty(Integer lateSubmitPenalty) {
        this.lateSubmitPenalty = lateSubmitPenalty;
    }

    public Integer getPublished() {
        return published;
    }

    public void setPublished(Integer published) {
        this.published = published;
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
}
