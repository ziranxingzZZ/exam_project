package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.question.QuestionFavorite;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface QuestionFavoriteMapper extends BaseMapper<QuestionFavorite> {
}
