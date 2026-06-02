package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.question.QuestionSolution;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface QuestionSolutionMapper extends BaseMapper<QuestionSolution> {
}
