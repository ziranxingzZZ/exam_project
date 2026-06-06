package com.example.backend.notification;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.Class;
import com.example.backend.course.ClassStudent;
import com.example.backend.course.CourseNotice;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseNoticeMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
public class CourseNoticePublishTask {

    private final CourseNoticeMapper noticeMapper;
    private final ClassMapper classMapper;
    private final ClassStudentMapper classStudentMapper;
    private final NotificationService notificationService;

    public CourseNoticePublishTask(CourseNoticeMapper noticeMapper,
                                   ClassMapper classMapper,
                                   ClassStudentMapper classStudentMapper,
                                   NotificationService notificationService) {
        this.noticeMapper = noticeMapper;
        this.classMapper = classMapper;
        this.classStudentMapper = classStudentMapper;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelay = 60000)
    public void autoPublishNotices() {
        try {
            LocalDateTime now = LocalDateTime.now();
            List<CourseNotice> notices = noticeMapper.selectList(
                    new QueryWrapper<CourseNotice>()
                            .eq("published", 0)
                            .isNotNull("publish_at")
                            .le("publish_at", now));
            for (CourseNotice notice : notices) {
                // Send notifications first, then mark as published
                Set<Long> notifiedStudents = new HashSet<>();
                List<Class> classes = classMapper.selectList(
                        new QueryWrapper<Class>().eq("course_id", notice.getCourseId()).eq("deleted", 0));
                for (Class cls : classes) {
                    List<ClassStudent> students = classStudentMapper.selectList(
                            new QueryWrapper<ClassStudent>().eq("class_id", cls.getId()));
                    for (ClassStudent cs : students) {
                        Long sid = cs.getStudentId();
                        if (notifiedStudents.add(sid)) {
                            notificationService.sendToUser(
                                    sid,
                                    notice.getTitle(),
                                    notice.getContent(),
                                    "SYSTEM",
                                    "COURSE_NOTICE",
                                    notice.getId());
                        }
                    }
                }

                // Mark as published after notifications are sent
                notice.setPublished(1);
                notice.setUpdatedAt(now);
                noticeMapper.updateById(notice);

                log.info("课程通知自动发布并通知学生: noticeId={}, courseId={}, 通知{}名学生",
                        notice.getId(), notice.getCourseId(), notifiedStudents.size());
            }
        } catch (Exception e) {
            log.error("课程通知自动发布任务执行失败", e);
        }
    }
}
