package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.user.UserPreferences;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserPreferencesMapper extends BaseMapper<UserPreferences> {
}
