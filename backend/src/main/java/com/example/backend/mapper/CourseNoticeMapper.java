package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.course.CourseNotice;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CourseNoticeMapper extends BaseMapper<CourseNotice> {
}
