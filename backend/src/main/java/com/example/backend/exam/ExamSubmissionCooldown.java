package com.example.backend.exam;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("exam_submission_cooldown")
public class ExamSubmissionCooldown {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long examId;

    private Long studentId;

    private Long questionId;

    private LocalDateTime lastSubmitAt;

    private LocalDateTime firstSubmitAt;

    private Integer submitCount;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getExamId() {
        return examId;
    }

    public void setExamId(Long examId) {
        this.examId = examId;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public LocalDateTime getLastSubmitAt() {
        return lastSubmitAt;
    }

    public void setLastSubmitAt(LocalDateTime lastSubmitAt) {
        this.lastSubmitAt = lastSubmitAt;
    }

    public LocalDateTime getFirstSubmitAt() {
        return firstSubmitAt;
    }

    public void setFirstSubmitAt(LocalDateTime firstSubmitAt) {
        this.firstSubmitAt = firstSubmitAt;
    }

    public Integer getSubmitCount() {
        return submitCount;
    }

    public void setSubmitCount(Integer submitCount) {
        this.submitCount = submitCount;
    }
}