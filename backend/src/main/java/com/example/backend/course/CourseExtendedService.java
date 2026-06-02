package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.Course;
import com.example.backend.course.CourseService;
import com.example.backend.course.CourseOutline;
import com.example.backend.course.KnowledgePoint;
import com.example.backend.course.CourseNotice;
import com.example.backend.course.CourseNoticeRead;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseOutlineMapper;
import com.example.backend.mapper.KnowledgePointMapper;
import com.example.backend.mapper.CourseNoticeMapper;
import com.example.backend.mapper.CourseNoticeReadMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class CourseExtendedService {
    private final CourseOutlineMapper outlineMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final CourseNoticeMapper noticeMapper;
    private final CourseNoticeReadMapper noticeReadMapper;
    private final CourseService courseService;
    private final ClassMapper classMapper;
    private final ClassStudentMapper classStudentMapper;

    public CourseExtendedService(CourseOutlineMapper outlineMapper,
                                  KnowledgePointMapper knowledgePointMapper,
                                  CourseNoticeMapper noticeMapper,
                                  CourseNoticeReadMapper noticeReadMapper,
                                  CourseService courseService,
                                  ClassMapper classMapper,
                                  ClassStudentMapper classStudentMapper) {
        this.outlineMapper = outlineMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.noticeMapper = noticeMapper;
        this.noticeReadMapper = noticeReadMapper;
        this.courseService = courseService;
        this.classMapper = classMapper;
        this.classStudentMapper = classStudentMapper;
    }

    public CourseOutline createOutline(ExamUserDetails actor, Long courseId, String title, String content, String version) {
        Course course = courseService.getByIdOrThrow(courseId);
        assertCanManageCourse(actor, course);

        CourseOutline outline = new CourseOutline();
        outline.setCourseId(courseId);
        outline.setTitle(title);
        outline.setContent(content);
        outline.setVersion(version);
        outline.setCreatedBy(actor.getUserId());
        outline.setCreatedAt(LocalDateTime.now());
        outline.setUpdatedAt(LocalDateTime.now());
        outlineMapper.insert(outline);
        return outline;
    }

    public CourseOutline updateOutline(ExamUserDetails actor, Long outlineId, String title, String content, String version) {
        CourseOutline outline = getOutlineByIdOrThrow(outlineId);
        Course course = courseService.getByIdOrThrow(outline.getCourseId());
        assertCanManageCourse(actor, course);

        outline.setTitle(title);
        outline.setContent(content);
        outline.setVersion(version);
        outline.setUpdatedAt(LocalDateTime.now());
        outlineMapper.updateById(outline);
        return outline;
    }

    public void deleteOutline(ExamUserDetails actor, Long outlineId) {
        CourseOutline outline = getOutlineByIdOrThrow(outlineId);
        Course course = courseService.getByIdOrThrow(outline.getCourseId());
        assertCanManageCourse(actor, course);
        outlineMapper.deleteById(outlineId);
    }

    public List<CourseOutline> listOutlinesForCourse(ExamUserDetails actor, Long courseId) {
        Course course = courseService.getByIdOrThrow(courseId);
        if (!canViewCourse(actor, course)) {
            throw new IllegalStateException("无权查看该课程大纲");
        }
        return outlineMapper.selectList(
                new QueryWrapper<CourseOutline>()
                        .eq("course_id", courseId)
                        .orderByDesc("created_at")
        );
    }

    public KnowledgePoint createKnowledgePoint(ExamUserDetails actor, Long courseId, Long parentId, 
                                                String name, String description, Integer orderIndex) {
        Course course = courseService.getByIdOrThrow(courseId);
        assertCanManageCourse(actor, course);

        KnowledgePoint kp = new KnowledgePoint();
        kp.setCourseId(courseId);
        kp.setParentId(parentId);
        kp.setName(name);
        kp.setDescription(description);
        kp.setOrderIndex(orderIndex != null ? orderIndex : 0);
        kp.setCreatedAt(LocalDateTime.now());
        kp.setUpdatedAt(LocalDateTime.now());
        knowledgePointMapper.insert(kp);
        return kp;
    }

    public KnowledgePoint updateKnowledgePoint(ExamUserDetails actor, Long kpId, Long parentId,
                                                String name, String description, Integer orderIndex) {
        KnowledgePoint kp = getKnowledgePointByIdOrThrow(kpId);
        Course course = courseService.getByIdOrThrow(kp.getCourseId());
        assertCanManageCourse(actor, course);

        kp.setParentId(parentId);
        kp.setName(name);
        kp.setDescription(description);
        kp.setOrderIndex(orderIndex);
        kp.setUpdatedAt(LocalDateTime.now());
        knowledgePointMapper.updateById(kp);
        return kp;
    }

    public void deleteKnowledgePoint(ExamUserDetails actor, Long kpId) {
        KnowledgePoint kp = getKnowledgePointByIdOrThrow(kpId);
        Course course = courseService.getByIdOrThrow(kp.getCourseId());
        assertCanManageCourse(actor, course);
        knowledgePointMapper.delete(
                new QueryWrapper<KnowledgePoint>().eq("parent_id", kpId));
        knowledgePointMapper.deleteById(kpId);
    }

    public List<KnowledgePoint> listKnowledgePointsForCourse(ExamUserDetails actor, Long courseId) {
        Course course = courseService.getByIdOrThrow(courseId);
        if (!canViewCourse(actor, course)) {
            throw new IllegalStateException("无权查看该课程知识点");
        }
        return knowledgePointMapper.selectList(
                new QueryWrapper<KnowledgePoint>()
                        .eq("course_id", courseId)
                        .orderByAsc("order_index")
                        .orderByAsc("id")
        );
    }

    public CourseNotice createNotice(ExamUserDetails actor, Long courseId, String title, String content,
                                      String noticeType, String priority, LocalDateTime publishAt) {
        Course course = courseService.getByIdOrThrow(courseId);
        assertCanManageCourse(actor, course);

        CourseNotice notice = new CourseNotice();
        notice.setCourseId(courseId);
        notice.setTitle(title);
        notice.setContent(content);
        notice.setNoticeType(noticeType);
        notice.setPriority(priority != null ? priority : "NORMAL");
        notice.setPublished(0);
        notice.setPublishAt(publishAt);
        notice.setCreatedBy(actor.getUserId());
        notice.setCreatedAt(LocalDateTime.now());
        notice.setUpdatedAt(LocalDateTime.now());
        noticeMapper.insert(notice);
        return notice;
    }

    public CourseNotice updateNotice(ExamUserDetails actor, Long noticeId, String title, String content,
                                      String noticeType, String priority, LocalDateTime publishAt) {
        CourseNotice notice = getNoticeByIdOrThrow(noticeId);
        Course course = courseService.getByIdOrThrow(notice.getCourseId());
        assertCanManageCourse(actor, course);

        notice.setTitle(title);
        notice.setContent(content);
        notice.setNoticeType(noticeType);
        notice.setPriority(priority);
        notice.setPublishAt(publishAt);
        notice.setUpdatedAt(LocalDateTime.now());
        noticeMapper.updateById(notice);
        return notice;
    }

    @Transactional
    public void publishNotice(ExamUserDetails actor, Long noticeId) {
        CourseNotice notice = getNoticeByIdOrThrow(noticeId);
        Course course = courseService.getByIdOrThrow(notice.getCourseId());
        assertCanManageCourse(actor, course);

        notice.setPublished(1);
        if (notice.getPublishAt() == null) {
            notice.setPublishAt(LocalDateTime.now());
        }
        notice.setUpdatedAt(LocalDateTime.now());
        noticeMapper.updateById(notice);
    }

    public void deleteNotice(ExamUserDetails actor, Long noticeId) {
        CourseNotice notice = getNoticeByIdOrThrow(noticeId);
        Course course = courseService.getByIdOrThrow(notice.getCourseId());
        assertCanManageCourse(actor, course);
        noticeMapper.deleteById(noticeId);
    }

    public List<CourseNotice> listNoticesForCourse(ExamUserDetails actor, Long courseId, String noticeType) {
        Course course = courseService.getByIdOrThrow(courseId);
        if (!canViewCourse(actor, course)) {
            throw new IllegalStateException("无权查看该课程通知");
        }

        QueryWrapper<CourseNotice> qw = new QueryWrapper<CourseNotice>()
                .eq("course_id", courseId);
        
        if (actor.getRole() == Role.STUDENT) {
            qw.eq("published", 1);
        }
        
        if (noticeType != null && !noticeType.isBlank()) {
            qw.eq("notice_type", noticeType);
        }
        
        qw.orderByDesc("created_at");
        return noticeMapper.selectList(qw);
    }

    @Transactional
    public void markNoticeRead(ExamUserDetails actor, Long noticeId) {
        CourseNotice notice = getNoticeByIdOrThrow(noticeId);
        Course course = courseService.getByIdOrThrow(notice.getCourseId());
        if (!canViewCourse(actor, course)) {
            throw new IllegalStateException("无权查看该通知");
        }

        long exists = noticeReadMapper.selectCount(
                new QueryWrapper<CourseNoticeRead>()
                        .eq("notice_id", noticeId)
                        .eq("student_id", actor.getUserId())
        );
        if (exists > 0) {
            return;
        }

        CourseNoticeRead read = new CourseNoticeRead();
        read.setNoticeId(noticeId);
        read.setStudentId(actor.getUserId());
        read.setReadAt(LocalDateTime.now());
        noticeReadMapper.insert(read);
    }

    private CourseOutline getOutlineByIdOrThrow(Long outlineId) {
        CourseOutline outline = outlineMapper.selectById(outlineId);
        if (outline == null) {
            throw new IllegalArgumentException("课程大纲不存在");
        }
        return outline;
    }

    private KnowledgePoint getKnowledgePointByIdOrThrow(Long kpId) {
        KnowledgePoint kp = knowledgePointMapper.selectById(kpId);
        if (kp == null) {
            throw new IllegalArgumentException("知识点不存在");
        }
        return kp;
    }

    private CourseNotice getNoticeByIdOrThrow(Long noticeId) {
        CourseNotice notice = noticeMapper.selectById(noticeId);
        if (notice == null) {
            throw new IllegalArgumentException("课程通知不存在");
        }
        return notice;
    }

    private void assertCanManageCourse(ExamUserDetails actor, Course course) {
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (actor.getRole() == Role.TEACHER) {
            List<Long> teacherIds = courseService.getTeacherIdsForCourse(course.getId());
            if (teacherIds.contains(actor.getUserId())) {
                return;
            }
        }
        throw new IllegalStateException("无权管理该课程");
    }

    private boolean canViewCourse(ExamUserDetails actor, Course course) {
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        if (actor.getRole() == Role.TEACHER) {
            List<Long> teacherIds = courseService.getTeacherIdsForCourse(course.getId());
            return teacherIds.contains(actor.getUserId());
        }
        if (actor.getRole() == Role.STUDENT) {
            List<Long> classIds = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>()
                            .eq("student_id", actor.getUserId())
            ).stream().map(ClassStudent::getClassId).toList();
            if (classIds.isEmpty()) {
                return false;
            }
            return classMapper.selectCount(
                    new QueryWrapper<Class>()
                            .eq("course_id", course.getId())
                            .eq("deleted", 0)
                            .in("id", classIds)
            ) > 0;
        }
        return false;
    }
}
