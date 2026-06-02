package com.example.backend.course.dto;

import com.example.backend.course.Course;
import com.example.backend.course.StudentViewService.UserSummary;
import lombok.Data;

import java.util.List;

@Data
public class CourseDashboard {
    private Course course;
    private List<UserSummary> teachers;
    private List<NoticeItem> recentNotices;
    private List<ExamItem> activeExams;
    private List<HomeworkItem> activeHomeworks;
    private int unreadNoticeCount;
}
