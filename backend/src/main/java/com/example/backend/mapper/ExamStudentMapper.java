package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.exam.ExamStudent;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ExamStudentMapper extends BaseMapper<ExamStudent> {
}
