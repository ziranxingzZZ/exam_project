package com.example.backend.course;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("class_join_requests")
public class ClassJoinRequest {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long classId;

    private Long studentId;

    private String status;

    private String message;

    private String rejectReason;

    private Long reviewedBy;

    private LocalDateTime reviewedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
