package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.Class;
import com.example.backend.course.ClassService;
import com.example.backend.course.Course;
import com.example.backend.course.CourseService;
import com.example.backend.course.CourseTeacher;
import com.example.backend.course.CourseNotice;
import com.example.backend.course.CourseNoticeRead;
import com.example.backend.course.dto.CourseDashboard;
import com.example.backend.course.dto.ExamItem;
import com.example.backend.course.dto.HomeworkItem;
import com.example.backend.course.dto.NoticeItem;
import com.example.backend.course.dto.NotificationSummary;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamClass;
import com.example.backend.homework.Homework;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.CourseTeacherMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseNoticeMapper;
import com.example.backend.mapper.CourseNoticeReadMapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamClassMapper;
import com.example.backend.mapper.HomeworkMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.dto.UserResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class StudentViewService {
    private final CourseService courseService;
    private final ClassService classService;
    private final ExamUserService userService;
    private final ClassMapper classMapper;
    private final CourseTeacherMapper courseTeacherMapper;
    private final ClassStudentMapper classStudentMapper;
    private final CourseNoticeMapper courseNoticeMapper;
    private final CourseNoticeReadMapper courseNoticeReadMapper;
    private final ExamMapper examMapper;
    private final ExamClassMapper examClassMapper;
    private final HomeworkMapper homeworkMapper;

    public StudentViewService(CourseService courseService,
                               ClassService classService,
                               ExamUserService userService,
                               ClassMapper classMapper,
                               CourseTeacherMapper courseTeacherMapper,
                               ClassStudentMapper classStudentMapper,
                               CourseNoticeMapper courseNoticeMapper,
                               CourseNoticeReadMapper courseNoticeReadMapper,
                               ExamMapper examMapper,
                               ExamClassMapper examClassMapper,
                               HomeworkMapper homeworkMapper) {
        this.courseService = courseService;
        this.classService = classService;
        this.userService = userService;
        this.classMapper = classMapper;
        this.courseTeacherMapper = courseTeacherMapper;
        this.classStudentMapper = classStudentMapper;
        this.courseNoticeMapper = courseNoticeMapper;
        this.courseNoticeReadMapper = courseNoticeReadMapper;
        this.examMapper = examMapper;
        this.examClassMapper = examClassMapper;
        this.homeworkMapper = homeworkMapper;
    }

    public StudentCourseDetail getStudentCourseDetail(ExamUserDetails student, Long courseId) {
        Course course = courseService.getByIdOrThrow(courseId);
        
        List<Class> enrolledClasses = getStudentEnrolledClasses(student);
        boolean isEnrolled = enrolledClasses.stream()
                .anyMatch(c -> c.getCourseId().equals(courseId));
        
        if (!isEnrolled) {
            throw new IllegalStateException("未选修该课程");
        }

        List<Long> teacherIds = courseService.getTeacherIdsForCourse(courseId);
        List<UserSummary> teachers = toUserSummaries(teacherIds);

        List<Class> courseClasses = enrolledClasses.stream()
                .filter(c -> c.getCourseId().equals(courseId))
                .toList();

        return new StudentCourseDetail(course, teachers, courseClasses);
    }

    public StudentClassDetail getStudentClassDetail(ExamUserDetails student, Long classId) {
        Class clazz = classService.getByIdOrThrow(classId);
        classService.assertCanViewClass(student, clazz);

        Course course = courseService.getByIdOrThrow(clazz.getCourseId());
        List<Long> teacherIds = courseService.getTeacherIdsForCourse(course.getId());
        List<UserSummary> teachers = toUserSummaries(teacherIds);
        List<UserSummary> classmates = getClassmates(student, classId);

        return new StudentClassDetail(clazz, course, teachers, classmates);
    }

    public List<UserSummary> getClassmates(ExamUserDetails student, Long classId) {
        Class clazz = classService.getByIdOrThrow(classId);
        classService.assertCanViewClass(student, clazz);
        List<Long> studentIds = classService.getStudentIdsForClass(classId);
        return toUserSummaries(studentIds);
    }

    public List<Course> getStudentEnrolledCourses(ExamUserDetails student) {
        List<Class> classes = getStudentEnrolledClasses(student);
        List<Long> courseIds = classes.stream()
                .map(Class::getCourseId)
                .distinct()
                .toList();
        
        if (courseIds.isEmpty()) {
            return List.of();
        }
        
        return courseIds.stream()
                .map(courseService::getByIdOrThrow)
                .collect(Collectors.toList());
    }

    public List<Class> getStudentEnrolledClasses(ExamUserDetails student) {
        List<Long> classIds = classStudentMapper.selectList(
                new QueryWrapper<ClassStudent>()
                        .eq("student_id", student.getUserId())
        ).stream().map(ClassStudent::getClassId).toList();

        if (classIds.isEmpty()) { return List.of(); }

        return classMapper.selectList(
                new QueryWrapper<Class>()
                        .in("id", classIds)
                        .eq("deleted", 0)
        );
    }

    public CourseDashboard getCourseDashboard(ExamUserDetails student, Long courseId) {
        Course course = courseService.getByIdOrThrow(courseId);

        List<Class> enrolledClasses = getStudentEnrolledClasses(student);
        boolean isEnrolled = enrolledClasses.stream()
                .anyMatch(c -> c.getCourseId().equals(courseId));

        if (!isEnrolled) {
            throw new IllegalStateException("未选修该课程");
        }

        List<Long> teacherIds = courseService.getTeacherIdsForCourse(courseId);
        List<UserSummary> teachers = toUserSummaries(teacherIds);

        List<CourseNotice> notices = courseNoticeMapper.selectList(
                new QueryWrapper<CourseNotice>()
                        .eq("course_id", courseId)
                        .eq("published", 1)
                        .le("publish_at", LocalDateTime.now())
                        .orderByDesc("publish_at")
                        .last("LIMIT 5")
        );

        Long studentId = student.getUserId();
        Set<Long> readNoticeIds = courseNoticeReadMapper.selectList(
                new QueryWrapper<CourseNoticeRead>()
                        .eq("student_id", studentId)
        ).stream().map(CourseNoticeRead::getNoticeId).collect(Collectors.toSet());

        List<NoticeItem> recentNotices = notices.stream().map(n -> {
            NoticeItem item = new NoticeItem();
            item.setId(n.getId());
            item.setTitle(n.getTitle());
            item.setContent(n.getContent());
            item.setRead(readNoticeIds.contains(n.getId()));
            item.setPublishedAt(n.getPublishAt());
            return item;
        }).toList();

        long unreadNoticeCount;
        if (readNoticeIds.isEmpty()) {
            unreadNoticeCount = courseNoticeMapper.selectCount(
                    new QueryWrapper<CourseNotice>()
                            .eq("course_id", courseId)
                            .eq("published", 1)
                            .le("publish_at", LocalDateTime.now())
            );
        } else {
            unreadNoticeCount = courseNoticeMapper.selectCount(
                    new QueryWrapper<CourseNotice>()
                            .eq("course_id", courseId)
                            .eq("published", 1)
                            .le("publish_at", LocalDateTime.now())
                            .notIn("id", readNoticeIds)
            );
        }

        List<Long> classIds = enrolledClasses.stream()
                .filter(c -> c.getCourseId().equals(courseId))
                .map(Class::getId)
                .toList();

        List<ExamItem> activeExams = List.of();
        if (!classIds.isEmpty()) {
            List<Long> examIds = examClassMapper.selectList(
                    new QueryWrapper<ExamClass>()
                            .in("class_id", classIds)
            ).stream().map(ExamClass::getExamId).distinct().toList();

            if (!examIds.isEmpty()) {
                LocalDateTime now = LocalDateTime.now();
                List<Exam> exams = examMapper.selectList(
                        new QueryWrapper<Exam>()
                                .in("id", examIds)
                                .eq("published", 1)
                                .gt("end_at", now)
                                .eq("deleted", 0)
                );
                activeExams = exams.stream().map(e -> {
                    ExamItem item = new ExamItem();
                    item.setId(e.getId());
                    item.setName(e.getName());
                    item.setStartAt(e.getStartAt());
                    item.setEndAt(e.getEndAt());
                    item.setDurationMinutes(e.getDurationMinutes() != null ? e.getDurationMinutes() : 0);
                    item.setTotalScore(e.getTotalScore() != null ? e.getTotalScore() : 0);
                    return item;
                }).toList();
            }
        }

        LocalDateTime now = LocalDateTime.now();
        List<Homework> homeworks = homeworkMapper.selectList(
                new QueryWrapper<Homework>()
                        .eq("course_id", courseId)
                        .eq("published", 1)
                        .gt("end_at", now)
                        .eq("deleted", 0)
        );
        List<HomeworkItem> activeHomeworks = homeworks.stream().map(h -> {
            HomeworkItem item = new HomeworkItem();
            item.setId(h.getId());
            item.setName(h.getName());
            item.setEndAt(h.getEndAt());
            item.setTotalScore(h.getTotalScore() != null ? h.getTotalScore() : 0);
            item.setMaxSubmitCount(h.getMaxSubmitCount() != null ? h.getMaxSubmitCount() : 0);
            return item;
        }).toList();

        CourseDashboard dashboard = new CourseDashboard();
        dashboard.setCourse(course);
        dashboard.setTeachers(teachers);
        dashboard.setRecentNotices(recentNotices);
        dashboard.setActiveExams(activeExams);
        dashboard.setActiveHomeworks(activeHomeworks);
        dashboard.setUnreadNoticeCount((int) unreadNoticeCount);
        return dashboard;
    }

    public List<NotificationSummary> getMyNotifications(ExamUserDetails student, int limit) {
        List<Course> courses = getStudentEnrolledCourses(student);
        if (courses.isEmpty()) {
            return List.of();
        }

        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        Map<Long, String> courseNameMap = courses.stream()
                .collect(Collectors.toMap(Course::getId, Course::getName));

        List<CourseNotice> notices = courseNoticeMapper.selectList(
                new QueryWrapper<CourseNotice>()
                        .in("course_id", courseIds)
                        .eq("published", 1)
                        .le("publish_at", LocalDateTime.now())
                        .orderByDesc("publish_at")
                        .last("LIMIT " + limit)
        );

        Long studentId = student.getUserId();
        Set<Long> readNoticeIds = courseNoticeReadMapper.selectList(
                new QueryWrapper<CourseNoticeRead>()
                        .eq("student_id", studentId)
        ).stream().map(CourseNoticeRead::getNoticeId).collect(Collectors.toSet());

        return notices.stream().map(n -> {
            NotificationSummary summary = new NotificationSummary();
            summary.setId(n.getId());
            summary.setCourseName(courseNameMap.getOrDefault(n.getCourseId(), ""));
            summary.setTitle(n.getTitle());
            summary.setContent(n.getContent());
            summary.setRead(readNoticeIds.contains(n.getId()));
            summary.setPublishedAt(n.getPublishAt());
            return summary;
        }).toList();
    }

    private List<UserSummary> toUserSummaries(List<Long> userIds) {
        return userService.getExamUsersByIds(userIds).stream()
                .map(UserSummary::fromEntity)
                .toList();
    }

    public record StudentCourseDetail(
            Course course,
            List<UserSummary> teachers,
            List<Class> classes
    ) {}

    public record StudentClassDetail(
            Class clazz,
            Course course,
            List<UserSummary> teachers,
            List<UserSummary> classmates
    ) {}

    public record UserSummary(
            Long id,
            String username,
            String realName,
            String role
    ) {
        public static UserSummary fromEntity(ExamUser user) {
            return new UserSummary(
                    user.getId(),
                    user.getUsername(),
                    user.getRealName(),
                    user.getRole() != null ? user.getRole().name() : null
            );
        }
    }
}
