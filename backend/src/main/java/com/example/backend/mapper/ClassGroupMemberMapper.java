package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.course.ClassGroupMember;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ClassGroupMemberMapper extends BaseMapper<ClassGroupMember> {
}
