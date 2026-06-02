package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.exam.ExamSubmissionCooldown;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ExamSubmissionCooldownMapper extends BaseMapper<ExamSubmissionCooldown> {
}