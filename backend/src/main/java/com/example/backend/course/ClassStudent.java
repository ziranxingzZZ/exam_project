package com.example.backend.course;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("class_students")
public class ClassStudent {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long classId;

    private Long studentId;
}
