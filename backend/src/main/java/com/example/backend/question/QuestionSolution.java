package com.example.backend.question;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("question_solutions")
public class QuestionSolution {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long questionId;
    private Integer languageId;
    private String solutionName;
    private String sourceCode;
    private String explanation;
    private Integer isPrimary;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
