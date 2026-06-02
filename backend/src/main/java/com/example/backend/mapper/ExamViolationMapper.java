package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.exam.ExamViolation;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ExamViolationMapper extends BaseMapper<ExamViolation> {
}