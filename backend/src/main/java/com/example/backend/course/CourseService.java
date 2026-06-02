package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.course.dto.CreateCourseRequest;
import com.example.backend.course.dto.UpdateCourseRequest;
import com.example.backend.mapper.ClassGroupMapper;
import com.example.backend.mapper.ClassGroupMemberMapper;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseMapper;
import com.example.backend.mapper.CourseNoticeMapper;
import com.example.backend.mapper.CourseNoticeReadMapper;
import com.example.backend.mapper.CourseOutlineMapper;
import com.example.backend.mapper.CourseTeacherMapper;
import com.example.backend.mapper.ExamClassMapper;
import com.example.backend.mapper.KnowledgePointMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class CourseService {
    private final CourseMapper courseMapper;
    private final CourseTeacherMapper courseTeacherMapper;
    private final ClassMapper classMapper;
    private final ClassStudentMapper classStudentMapper;
    private final ClassGroupMapper classGroupMapper;
    private final ClassGroupMemberMapper classGroupMemberMapper;
    private final CourseOutlineMapper courseOutlineMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final CourseNoticeMapper courseNoticeMapper;
    private final CourseNoticeReadMapper courseNoticeReadMapper;
    private final ExamClassMapper examClassMapper;

    public CourseService(CourseMapper courseMapper,
                         CourseTeacherMapper courseTeacherMapper,
                         ClassMapper classMapper,
                         ClassStudentMapper classStudentMapper,
                         ClassGroupMapper classGroupMapper,
                         ClassGroupMemberMapper classGroupMemberMapper,
                         CourseOutlineMapper courseOutlineMapper,
                         KnowledgePointMapper knowledgePointMapper,
                         CourseNoticeMapper courseNoticeMapper,
                         CourseNoticeReadMapper courseNoticeReadMapper,
                         ExamClassMapper examClassMapper) {
        this.courseMapper = courseMapper;
        this.courseTeacherMapper = courseTeacherMapper;
        this.classMapper = classMapper;
        this.classStudentMapper = classStudentMapper;
        this.classGroupMapper = classGroupMapper;
        this.classGroupMemberMapper = classGroupMemberMapper;
        this.courseOutlineMapper = courseOutlineMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.courseNoticeMapper = courseNoticeMapper;
        this.courseNoticeReadMapper = courseNoticeReadMapper;
        this.examClassMapper = examClassMapper;
    }

    public Course create(ExamUserDetails actor, CreateCourseRequest request) {
        assertAdminOrTeacher(actor);
        long codeExists = courseMapper.selectCount(
                new QueryWrapper<Course>().eq("code", request.code()).eq("deleted", 0));
        if (codeExists > 0) {
            throw new IllegalArgumentException("课程编码已存在: " + request.code());
        }
        
        Course deletedCourse = courseMapper.selectOne(
                new QueryWrapper<Course>().eq("code", request.code()).eq("deleted", 1));
        if (deletedCourse != null) {
            courseMapper.deleteById(deletedCourse.getId());
        }
        
        Course course = new Course();
        course.setName(request.name());
        course.setCode(request.code());
        course.setDescription(request.description());
        course.setCredit(request.credit());
        course.setCreatedBy(actor.getUserId());
        course.setCreatedAt(LocalDateTime.now());
        course.setUpdatedAt(LocalDateTime.now());
        course.setDeleted(0);
        course.setPublished(request.published() != null && request.published() ? 1 : 0);
        courseMapper.insert(course);
        
        if (actor.getRole() == Role.TEACHER) {
            addTeacherToCourse(course.getId(), actor.getUserId());
        }
        return course;
    }

    public Course update(ExamUserDetails actor, Long courseId, UpdateCourseRequest request) {
        assertAdminOrTeacher(actor);
        Course course = getByIdOrThrow(courseId);
        assertCanEdit(actor, course);
        if (request.code() != null && !request.code().equals(course.getCode())) {
            long codeExists = courseMapper.selectCount(
                    new QueryWrapper<Course>().eq("code", request.code()).eq("deleted", 0).ne("id", courseId));
            if (codeExists > 0) {
                throw new IllegalArgumentException("课程编码已存在: " + request.code());
            }
        }
        if (request.name() != null && !request.name().isBlank()) course.setName(request.name());
        if (request.description() != null) course.setDescription(request.description());
        if (request.credit() != null) course.setCredit(request.credit());
        if (request.code() != null && !request.code().isBlank()) {
            if (!request.code().equals(course.getCode())) {
                long codeExists = courseMapper.selectCount(
                        new QueryWrapper<Course>().eq("code", request.code()).eq("deleted", 0).ne("id", courseId));
                if (codeExists > 0) {
                    throw new IllegalArgumentException("课程编码已存在: " + request.code());
                }
                course.setCode(request.code());
            }
        }
        course.setUpdatedAt(LocalDateTime.now());
        courseMapper.updateById(course);
        return course;
    }

    @Transactional
    public void delete(ExamUserDetails actor, Long courseId) {
        assertAdminOrTeacher(actor);
        Course course = getByIdOrThrow(courseId);
        assertCanEdit(actor, course);

        List<Class> classes = classMapper.selectList(
                new QueryWrapper<Class>().eq("course_id", courseId).eq("deleted", 0));
        List<Long> classIds = classes.stream().map(Class::getId).toList();

        if (!classIds.isEmpty()) {
            classStudentMapper.delete(new QueryWrapper<ClassStudent>().in("class_id", classIds));

            List<ClassGroup> groups = classGroupMapper.selectList(
                    new QueryWrapper<ClassGroup>().in("class_id", classIds));
            List<Long> groupIds = groups.stream().map(ClassGroup::getId).toList();
            if (!groupIds.isEmpty()) {
                classGroupMemberMapper.delete(new QueryWrapper<ClassGroupMember>().in("group_id", groupIds));
            }
            classGroupMapper.delete(new QueryWrapper<ClassGroup>().in("class_id", classIds));

            examClassMapper.delete(new QueryWrapper<com.example.backend.exam.ExamClass>().in("class_id", classIds));

            for (Class clazz : classes) {
                clazz.setDeleted(1);
                clazz.setUpdatedAt(LocalDateTime.now());
                classMapper.updateById(clazz);
            }
        }

        courseOutlineMapper.delete(new QueryWrapper<CourseOutline>().eq("course_id", courseId));
        knowledgePointMapper.delete(new QueryWrapper<KnowledgePoint>().eq("course_id", courseId));

        List<CourseNotice> notices = courseNoticeMapper.selectList(
                new QueryWrapper<CourseNotice>().eq("course_id", courseId));
        List<Long> noticeIds = notices.stream().map(CourseNotice::getId).toList();
        if (!noticeIds.isEmpty()) {
            courseNoticeReadMapper.delete(new QueryWrapper<CourseNoticeRead>().in("notice_id", noticeIds));
        }
        courseNoticeMapper.delete(new QueryWrapper<CourseNotice>().eq("course_id", courseId));

        course.setDeleted(1);
        course.setUpdatedAt(LocalDateTime.now());
        courseMapper.updateById(course);
        courseTeacherMapper.delete(new QueryWrapper<CourseTeacher>().eq("course_id", courseId));
    }

    public Course getByIdOrThrow(Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null || (course.getDeleted() != null && course.getDeleted() == 1)) {
            throw new IllegalArgumentException("课程不存在");
        }
        return course;
    }

    public List<Course> listForActor(ExamUserDetails actor) {
        QueryWrapper<Course> qw = new QueryWrapper<Course>().eq("deleted", 0);
        if (actor.getRole() == Role.TEACHER) {
            List<Long> courseIds = courseTeacherMapper.selectList(
                    new QueryWrapper<CourseTeacher>().eq("teacher_id", actor.getUserId())
            ).stream().map(CourseTeacher::getCourseId).toList();
            if (!courseIds.isEmpty()) {
                qw.in("id", courseIds);
            } else {
                return List.of();
            }
        } else if (actor.getRole() == Role.STUDENT) {
            List<Long> enrolledClassIds = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>().eq("student_id", actor.getUserId())
            ).stream().map(ClassStudent::getClassId).toList();
            if (enrolledClassIds.isEmpty()) {
                return List.of();
            }
            List<Long> validClassIds = classMapper.selectList(
                    new QueryWrapper<Class>().in("id", enrolledClassIds).eq("deleted", 0)
            ).stream().map(Class::getId).toList();
            if (validClassIds.isEmpty()) {
                return List.of();
            }
            List<Long> courseIds = classMapper.selectList(
                    new QueryWrapper<Class>().in("id", validClassIds)
            ).stream().map(Class::getCourseId).distinct().toList();
            if (courseIds.isEmpty()) {
                return List.of();
            }
            qw.in("id", courseIds);
        }
        return courseMapper.selectList(qw.orderByDesc("id"));
    }

    public PageResult<Course> listForActorPaged(ExamUserDetails actor, long page, long size, String keyword) {
        QueryWrapper<Course> qw = new QueryWrapper<Course>().eq("deleted", 0);
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("name", keyword).or().like("code", keyword));
        }
        if (actor.getRole() == Role.TEACHER) {
            List<Long> courseIds = courseTeacherMapper.selectList(
                    new QueryWrapper<CourseTeacher>().eq("teacher_id", actor.getUserId())
            ).stream().map(CourseTeacher::getCourseId).toList();
            if (courseIds.isEmpty()) {
                return PageResult.ok(List.of(), 0, page, size);
            }
            qw.in("id", courseIds);
        } else if (actor.getRole() == Role.STUDENT) {
            List<Long> enrolledClassIds = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>().eq("student_id", actor.getUserId())
            ).stream().map(ClassStudent::getClassId).toList();
            if (enrolledClassIds.isEmpty()) {
                return PageResult.ok(List.of(), 0, page, size);
            }
            List<Long> validClassIds = classMapper.selectList(
                    new QueryWrapper<Class>().in("id", enrolledClassIds).eq("deleted", 0)
            ).stream().map(Class::getId).toList();
            if (validClassIds.isEmpty()) {
                return PageResult.ok(List.of(), 0, page, size);
            }
            List<Long> courseIds = classMapper.selectList(
                    new QueryWrapper<Class>().in("id", validClassIds)
            ).stream().map(Class::getCourseId).distinct().toList();
            if (courseIds.isEmpty()) {
                return PageResult.ok(List.of(), 0, page, size);
            }
            qw.in("id", courseIds);
        }
        Page<Course> pageResult = courseMapper.selectPage(new Page<>(page, size), qw.orderByDesc("id"));
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), page, size);
    }

    @Transactional
    public void addTeacherToCourse(Long courseId, Long teacherId) {
        long exists = courseTeacherMapper.selectCount(
                new QueryWrapper<CourseTeacher>()
                        .eq("course_id", courseId)
                        .eq("teacher_id", teacherId)
        );
        if (exists > 0) {
            return;
        }
        CourseTeacher ct = new CourseTeacher();
        ct.setCourseId(courseId);
        ct.setTeacherId(teacherId);
        courseTeacherMapper.insert(ct);
    }

    @Transactional
    public void removeTeacherFromCourse(Long courseId, Long teacherId) {
        courseTeacherMapper.delete(
                new QueryWrapper<CourseTeacher>()
                        .eq("course_id", courseId)
                        .eq("teacher_id", teacherId)
        );
    }

    public List<Long> getTeacherIdsForCourse(Long courseId) {
        if (courseId == null) {
            return List.of();
        }
        return courseTeacherMapper.selectList(
                new QueryWrapper<CourseTeacher>().eq("course_id", courseId)
        ).stream().map(CourseTeacher::getTeacherId).toList();
    }

    public void publishCourse(ExamUserDetails actor, Long courseId) {
        Course course = getByIdOrThrow(courseId);
        assertCanEdit(actor, course);
        course.setPublished(1);
        course.setUpdatedAt(LocalDateTime.now());
        courseMapper.updateById(course);
    }

    public void unpublishCourse(ExamUserDetails actor, Long courseId) {
        Course course = getByIdOrThrow(courseId);
        assertCanEdit(actor, course);
        course.setPublished(0);
        course.setUpdatedAt(LocalDateTime.now());
        courseMapper.updateById(course);
    }

    public void assertCanViewCourse(ExamUserDetails actor, Long courseId) {
        assertCanViewCourse(actor, getByIdOrThrow(courseId));
    }

    public void assertCanViewCourse(ExamUserDetails actor, Course course) {
        if (!canViewCourse(actor, course)) {
            throw new IllegalStateException("无权查看该课程");
        }
    }

    public boolean canViewCourse(ExamUserDetails actor, Course course) {
        if (isAdmin(actor)) {
            return true;
        }
        if (actor.getRole() == Role.TEACHER) {
            return getTeacherIdsForCourse(course.getId()).contains(actor.getUserId());
        }
        if (actor.getRole() == Role.STUDENT) {
            return isStudentEnrolledInCourse(actor.getUserId(), course.getId());
        }
        return false;
    }

    private void assertAdminOrTeacher(ExamUserDetails actor) {
        if (actor.getRole() != Role.SUPER_ADMIN && actor.getRole() != Role.TEACHER) {
            throw new IllegalStateException("权限不足");
        }
    }

    private void assertCanEdit(ExamUserDetails actor, Course course) {
        if (isAdmin(actor)) {
            return;
        }
        if (actor.getRole() == Role.TEACHER) {
            List<Long> teacherIds = getTeacherIdsForCourse(course.getId());
            if (!teacherIds.contains(actor.getUserId())) {
                throw new IllegalStateException("仅课程教师或管理员可管理");
            }
            return;
        }
        throw new IllegalStateException("权限不足");
    }

    private boolean isAdmin(ExamUserDetails actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }

    private boolean isStudentEnrolledInCourse(Long studentId, Long courseId) {
        List<Long> classIds = classStudentMapper.selectList(
                new QueryWrapper<ClassStudent>().eq("student_id", studentId)
        ).stream().map(ClassStudent::getClassId).toList();
        if (classIds.isEmpty()) {
            return false;
        }
        long validClassCount = classMapper.selectCount(
                new QueryWrapper<Class>()
                        .eq("course_id", courseId)
                        .eq("deleted", 0)
                        .in("id", classIds)
        );
        return validClassCount > 0;
    }
}
