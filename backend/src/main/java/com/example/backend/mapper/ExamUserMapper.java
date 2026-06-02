package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.user.ExamUser;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ExamUserMapper extends BaseMapper<ExamUser> {
}
