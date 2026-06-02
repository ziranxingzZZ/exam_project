package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.course.dto.CreateClassRequest;
import com.example.backend.course.dto.UpdateClassRequest;
import com.example.backend.mapper.ClassGroupMapper;
import com.example.backend.mapper.ClassGroupMemberMapper;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class ClassService {
    private final ClassMapper classMapper;
    private final ClassStudentMapper classStudentMapper;
    private final ClassGroupMapper classGroupMapper;
    private final ClassGroupMemberMapper classGroupMemberMapper;
    private final CourseMapper courseMapper;
    private final CourseService courseService;

    public ClassService(ClassMapper classMapper, ClassStudentMapper classStudentMapper,
                        ClassGroupMapper classGroupMapper, ClassGroupMemberMapper classGroupMemberMapper,
                        CourseMapper courseMapper, CourseService courseService) {
        this.classMapper = classMapper;
        this.classStudentMapper = classStudentMapper;
        this.classGroupMapper = classGroupMapper;
        this.classGroupMemberMapper = classGroupMemberMapper;
        this.courseMapper = courseMapper;
        this.courseService = courseService;
    }

    public Class create(ExamUserDetails actor, CreateClassRequest request) {
        assertAdminOrTeacher(actor);
        Course course = courseService.getByIdOrThrow(request.courseId());
        assertCanManageCourse(actor, course);
        
        long codeExists = classMapper.selectCount(
                new QueryWrapper<Class>().eq("code", request.code()).eq("deleted", 0));
        if (codeExists > 0) {
            throw new IllegalArgumentException("班级编码已存在: " + request.code());
        }
        
        Class deletedClass = classMapper.selectOne(
                new QueryWrapper<Class>().eq("code", request.code()).eq("deleted", 1));
        if (deletedClass != null) {
            classMapper.deleteById(deletedClass.getId());
        }
        
        Class clazz = new Class();
        clazz.setName(request.name());
        clazz.setCode(request.code());
        clazz.setCourseId(request.courseId());
        clazz.setCreatedBy(actor.getUserId());
        clazz.setCreatedAt(LocalDateTime.now());
        clazz.setUpdatedAt(LocalDateTime.now());
        clazz.setDeleted(0);
        classMapper.insert(clazz);
        return clazz;
    }

    public Class update(ExamUserDetails actor, Long classId, UpdateClassRequest request) {
        assertAdminOrTeacher(actor);
        Class clazz = getByIdOrThrow(classId);
        assertCanEdit(actor, clazz);

        if (request.name() != null && !request.name().isBlank()) clazz.setName(request.name());
        if (request.code() != null && !request.code().isBlank()) {
            if (!request.code().equals(clazz.getCode())) {
                long codeExists = classMapper.selectCount(
                        new QueryWrapper<Class>().eq("code", request.code()).eq("deleted", 0).ne("id", classId));
                if (codeExists > 0) {
                    throw new IllegalArgumentException("班级编码已存在: " + request.code());
                }
                clazz.setCode(request.code());
            }
        }
        if (request.courseId() != null && !request.courseId().equals(clazz.getCourseId())) {
            long studentCount = classStudentMapper.selectCount(
                    new QueryWrapper<ClassStudent>().eq("class_id", classId));
            if (studentCount > 0) {
                throw new IllegalStateException("班级已有学生，不允许修改所属课程");
            }
            Course course = courseService.getByIdOrThrow(request.courseId());
            assertCanManageCourse(actor, course);
            clazz.setCourseId(request.courseId());
        }
        clazz.setUpdatedAt(LocalDateTime.now());
        classMapper.updateById(clazz);
        return clazz;
    }

    @Transactional
    public void delete(ExamUserDetails actor, Long classId) {
        assertAdminOrTeacher(actor);
        Class clazz = getByIdOrThrow(classId);
        assertCanEdit(actor, clazz);

        classStudentMapper.delete(new QueryWrapper<ClassStudent>().eq("class_id", classId));

        List<ClassGroup> groups = classGroupMapper.selectList(
                new QueryWrapper<ClassGroup>().eq("class_id", classId));
        List<Long> groupIds = groups.stream().map(ClassGroup::getId).toList();
        if (!groupIds.isEmpty()) {
            classGroupMemberMapper.delete(new QueryWrapper<ClassGroupMember>().in("group_id", groupIds));
        }
        classGroupMapper.delete(new QueryWrapper<ClassGroup>().eq("class_id", classId));

        clazz.setDeleted(1);
        clazz.setUpdatedAt(LocalDateTime.now());
        classMapper.updateById(clazz);
    }

    public Class getByIdOrThrow(Long classId) {
        Class clazz = classMapper.selectById(classId);
        if (clazz == null || (clazz.getDeleted() != null && clazz.getDeleted() == 1)) {
            throw new IllegalArgumentException("班级不存在");
        }
        return clazz;
    }

    public List<Class> listForActor(ExamUserDetails actor) {
        QueryWrapper<Class> qw = new QueryWrapper<Class>().eq("deleted", 0);
        
        if (actor.getRole() == Role.TEACHER) {
            List<Course> allCourses = courseService.listForActor(actor);
            List<Long> courseIds = allCourses.stream().map(Course::getId).toList();
            if (!courseIds.isEmpty()) {
                qw.in("course_id", courseIds);
            } else {
                return List.of();
            }
        } else if (actor.getRole() == Role.STUDENT) {
            List<Long> enrolledClassIds = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>().eq("student_id", actor.getUserId())
            ).stream().map(ClassStudent::getClassId).toList();
            if (!enrolledClassIds.isEmpty()) {
                List<Long> validClassIds = classMapper.selectList(
                        new QueryWrapper<Class>().in("id", enrolledClassIds).eq("deleted", 0)
                ).stream().map(Class::getId).toList();
                if (!validClassIds.isEmpty()) {
                    qw.in("id", validClassIds);
                } else {
                    return List.of();
                }
            } else {
                return List.of();
            }
        }
        
        return classMapper.selectList(qw.orderByDesc("id"));
    }

    public PageResult<Class> listForActorPaged(ExamUserDetails actor, long page, long size, Long courseId, String keyword) {
        QueryWrapper<Class> qw = new QueryWrapper<Class>().eq("deleted", 0);
        if (courseId != null) {
            qw.eq("course_id", courseId);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.like("name", keyword);
        }
        if (actor.getRole() == Role.TEACHER) {
            List<Course> allCourses = courseService.listForActor(actor);
            List<Long> courseIds = allCourses.stream().map(Course::getId).toList();
            if (!courseIds.isEmpty()) {
                qw.in("course_id", courseIds);
            } else {
                return PageResult.ok(List.of(), 0, page, size);
            }
        } else if (actor.getRole() == Role.STUDENT) {
            List<Long> enrolledClassIds = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>().eq("student_id", actor.getUserId())
            ).stream().map(ClassStudent::getClassId).toList();
            if (!enrolledClassIds.isEmpty()) {
                List<Long> validClassIds = classMapper.selectList(
                        new QueryWrapper<Class>().in("id", enrolledClassIds).eq("deleted", 0)
                ).stream().map(Class::getId).toList();
                if (!validClassIds.isEmpty()) {
                    qw.in("id", validClassIds);
                } else {
                    return PageResult.ok(List.of(), 0, page, size);
                }
            } else {
                return PageResult.ok(List.of(), 0, page, size);
            }
        }
        Page<Class> pageResult = classMapper.selectPage(new Page<>(page, size), qw.orderByDesc("id"));
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), page, size);
    }

    public List<Class> listByCourse(ExamUserDetails actor, Long courseId) {
        Course course = courseService.getByIdOrThrow(courseId);
        if (isAdmin(actor) || actor.getRole() == Role.TEACHER) {
            courseService.assertCanViewCourse(actor, course);
            return classMapper.selectList(
                    new QueryWrapper<Class>()
                            .eq("course_id", courseId)
                            .eq("deleted", 0)
                            .orderByDesc("id")
            );
        }
        courseService.assertCanViewCourse(actor, course);
        List<Long> enrolledClassIds = classStudentMapper.selectList(
                new QueryWrapper<ClassStudent>().eq("student_id", actor.getUserId())
        ).stream().map(ClassStudent::getClassId).toList();
        if (enrolledClassIds.isEmpty()) {
            return List.of();
        }
        return classMapper.selectList(
                new QueryWrapper<Class>()
                        .eq("course_id", courseId)
                        .eq("deleted", 0)
                        .in("id", enrolledClassIds)
                        .orderByDesc("id")
        );
    }

    public void assertCanViewClass(ExamUserDetails actor, Long classId) {
        assertCanViewClass(actor, getByIdOrThrow(classId));
    }

    public void assertCanViewClass(ExamUserDetails actor, Class clazz) {
        if (!canViewClass(actor, clazz)) {
            throw new IllegalStateException("无权查看该班级");
        }
    }

    public boolean canViewClass(ExamUserDetails actor, Class clazz) {
        if (clazz.getDeleted() != null && clazz.getDeleted() == 1) {
            return false;
        }
        if (isAdmin(actor)) {
            return true;
        }
        if (actor.getRole() == Role.TEACHER) {
            Course course = courseService.getByIdOrThrow(clazz.getCourseId());
            return courseService.canViewCourse(actor, course);
        }
        if (actor.getRole() == Role.STUDENT) {
            return classStudentMapper.selectCount(
                    new QueryWrapper<ClassStudent>()
                            .eq("class_id", clazz.getId())
                            .eq("student_id", actor.getUserId())
            ) > 0;
        }
        return false;
    }

    @Transactional
    public void addStudentToClass(Long classId, Long studentId) {
        long exists = classStudentMapper.selectCount(
                new QueryWrapper<ClassStudent>()
                        .eq("class_id", classId)
                        .eq("student_id", studentId)
        );
        if (exists > 0) {
            return;
        }
        ClassStudent cs = new ClassStudent();
        cs.setClassId(classId);
        cs.setStudentId(studentId);
        classStudentMapper.insert(cs);
    }

    @Transactional
    public void addStudentToClass(ExamUserDetails actor, Long classId, Long studentId) {
        Class clazz = getByIdOrThrow(classId);
        assertCanEdit(actor, clazz);
        addStudentToClass(classId, studentId);
    }

    @Transactional
    public void removeStudentFromClass(Long classId, Long studentId) {
        classStudentMapper.delete(
                new QueryWrapper<ClassStudent>()
                        .eq("class_id", classId)
                        .eq("student_id", studentId)
        );
    }

    @Transactional
    public void removeStudentFromClass(ExamUserDetails actor, Long classId, Long studentId) {
        Class clazz = getByIdOrThrow(classId);
        assertCanEdit(actor, clazz);
        removeStudentFromClass(classId, studentId);
    }

    @Transactional
    public void batchAddStudentsToClass(Long classId, List<Long> studentIds) {
        for (Long studentId : studentIds) {
            addStudentToClass(classId, studentId);
        }
    }

    @Transactional
    public void batchAddStudentsToClass(ExamUserDetails actor, Long classId, List<Long> studentIds) {
        Class clazz = getByIdOrThrow(classId);
        assertCanEdit(actor, clazz);
        batchAddStudentsToClass(classId, studentIds);
    }

    public List<Long> getStudentIdsForClass(Long classId) {
        return classStudentMapper.selectList(
                new QueryWrapper<ClassStudent>().eq("class_id", classId)
        ).stream().map(ClassStudent::getStudentId).toList();
    }

    public List<Long> getStudentIdsForClass(ExamUserDetails actor, Long classId) {
        assertCanViewClass(actor, classId);
        return getStudentIdsForClass(classId);
    }

    private void assertAdminOrTeacher(ExamUserDetails actor) {
        if (actor.getRole() != Role.SUPER_ADMIN && actor.getRole() != Role.TEACHER) {
            throw new IllegalStateException("权限不足");
        }
    }

    private void assertCanEdit(ExamUserDetails actor, Class clazz) {
        if (isAdmin(actor)) {
            return;
        }
        Course course = courseService.getByIdOrThrow(clazz.getCourseId());
        assertCanManageCourse(actor, course);
    }

    private void assertCanManageCourse(ExamUserDetails actor, Course course) {
        if (isAdmin(actor)) {
            return;
        }
        if (actor.getRole() == Role.TEACHER) {
            List<Long> teacherIds = courseService.getTeacherIdsForCourse(course.getId());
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
}
