package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.user.UserPrivacySettings;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserPrivacySettingsMapper extends BaseMapper<UserPrivacySettings> {
}
