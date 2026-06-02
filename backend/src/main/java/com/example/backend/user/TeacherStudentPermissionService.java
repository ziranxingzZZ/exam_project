package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.ClassGroup;
import com.example.backend.course.ClassService;
import com.example.backend.course.ClassStudent;
import com.example.backend.course.Course;
import com.example.backend.course.CourseService;
import com.example.backend.mapper.ClassGroupMapper;
import com.example.backend.mapper.ClassGroupMemberMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.dto.UserResponse;
import com.example.backend.user.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class TeacherStudentPermissionService {
    private final ClassService classService;
    private final CourseService courseService;
    private final ClassStudentMapper classStudentMapper;
    private final ClassGroupMapper classGroupMapper;
    private final ClassGroupMemberMapper classGroupMemberMapper;
    private final ExamUserService userService;
    private final PasswordEncoder passwordEncoder;

    public TeacherStudentPermissionService(ClassService classService, CourseService courseService,
                                           ClassStudentMapper classStudentMapper,
                                           ClassGroupMapper classGroupMapper,
                                           ClassGroupMemberMapper classGroupMemberMapper,
                                           ExamUserService userService,
                                           PasswordEncoder passwordEncoder) {
        this.classService = classService;
        this.courseService = courseService;
        this.classStudentMapper = classStudentMapper;
        this.classGroupMapper = classGroupMapper;
        this.classGroupMemberMapper = classGroupMemberMapper;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean isTeacherOfStudent(ExamUserDetails teacher, Long studentId) {
        List<Long> teacherClassIds = getTeacherClassIds(teacher);
        if (teacherClassIds.isEmpty()) {
            return false;
        }
        return classStudentMapper.selectCount(
                new QueryWrapper<ClassStudent>()
                        .in("class_id", teacherClassIds)
                        .eq("student_id", studentId)
        ) > 0;
    }

    public List<UserResponse> getStudentsForTeacher(ExamUserDetails teacher) {
        if (teacher.getRole() == Role.SUPER_ADMIN) {
            return userService.searchStudents("");
        }
        List<Long> teacherClassIds = getTeacherClassIds(teacher);
        if (teacherClassIds.isEmpty()) {
            return List.of();
        }
        List<Long> studentIds = classStudentMapper.selectList(
                new QueryWrapper<ClassStudent>()
                        .in("class_id", teacherClassIds)
        ).stream().map(ClassStudent::getStudentId).distinct().toList();
        return userService.getByIds(studentIds);
    }

    public List<UserResponse> getStudentsForClass(ExamUserDetails teacher, Long classId) {
        classService.getByIdOrThrow(classId);
        if (teacher.getRole() != Role.SUPER_ADMIN && !isTeacherOfClass(teacher, classId)) {
            throw new IllegalStateException("无权访问该班级");
        }
        List<Long> studentIds = classService.getStudentIdsForClass(classId);
        return userService.getByIds(studentIds);
    }

    public List<UserResponse> searchStudents(ExamUserDetails actor, String keyword) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权搜索学生");
        }
        String kw = keyword == null ? "" : keyword.trim();
        return userService.searchStudents(kw);
    }

    public List<UserResponse> searchMyStudents(ExamUserDetails actor, String keyword) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权搜索学生");
        }
        String kw = keyword == null ? "" : keyword.trim();
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return userService.searchStudents(kw);
        }
        List<Long> teacherClassIds = getTeacherClassIds(actor);
        if (teacherClassIds.isEmpty()) {
            return List.of();
        }
        List<Long> studentIds = classStudentMapper.selectList(
                new QueryWrapper<ClassStudent>()
                        .in("class_id", teacherClassIds)
        ).stream().map(ClassStudent::getStudentId).distinct().toList();
        if (studentIds.isEmpty()) {
            return List.of();
        }
        return userService.searchStudents(kw).stream()
                .filter(u -> studentIds.contains(u.id()))
                .toList();
    }

    private List<Long> getTeacherClassIds(ExamUserDetails teacher) {
        List<Course> courses = courseService.listForActor(teacher);
        if (courses.isEmpty()) {
            return List.of();
        }
        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        return classService.listForActor(teacher).stream()
                .filter(clazz -> courseIds.contains(clazz.getCourseId()))
                .map(com.example.backend.course.Class::getId)
                .toList();
    }

    private boolean isTeacherOfClass(ExamUserDetails teacher, Long classId) {
        com.example.backend.course.Class clazz = classService.getByIdOrThrow(classId);
        Course course = courseService.getByIdOrThrow(clazz.getCourseId());
        List<Long> teacherIds = courseService.getTeacherIdsForCourse(course.getId());
        return teacherIds.contains(teacher.getUserId());
    }

    @Transactional
    public void removeStudentFromClass(ExamUserDetails actor, Long classId, Long studentId) {
        if (actor.getRole() != Role.SUPER_ADMIN && !isTeacherOfClass(actor, classId)) {
            throw new IllegalStateException("无权操作该班级");
        }
        classStudentMapper.delete(new QueryWrapper<ClassStudent>()
                .eq("class_id", classId)
                .eq("student_id", studentId));
    }

    @Transactional
    public void disableStudentInClass(ExamUserDetails actor, Long classId, Long studentId) {
        if (actor.getRole() != Role.SUPER_ADMIN && !isTeacherOfClass(actor, classId)) {
            throw new IllegalStateException("无权操作该班级");
        }
        classStudentMapper.delete(new QueryWrapper<ClassStudent>()
                .eq("class_id", classId)
                .eq("student_id", studentId));
        List<Long> groupIds = classGroupMapper.selectList(
                new QueryWrapper<ClassGroup>().eq("class_id", classId))
                .stream().map(ClassGroup::getId).toList();
        if (!groupIds.isEmpty()) {
            classGroupMemberMapper.delete(new QueryWrapper<com.example.backend.course.ClassGroupMember>()
                    .in("group_id", groupIds)
                    .eq("student_id", studentId));
        }
    }

    @Transactional
    public void enableStudentInClass(ExamUserDetails actor, Long classId, Long studentId) {
        if (actor.getRole() != Role.SUPER_ADMIN && !isTeacherOfClass(actor, classId)) {
            throw new IllegalStateException("无权操作该班级");
        }
        long exists = classStudentMapper.selectCount(new QueryWrapper<ClassStudent>()
                .eq("class_id", classId)
                .eq("student_id", studentId));
        if (exists == 0) {
            ClassStudent cs = new ClassStudent();
            cs.setClassId(classId);
            cs.setStudentId(studentId);
            classStudentMapper.insert(cs);
        }
    }

    @Transactional
    public void resetStudentPassword(ExamUserDetails actor, Long classId, Long studentId, String newPassword) {
        if (actor.getRole() != Role.SUPER_ADMIN && !isTeacherOfClass(actor, classId)) {
            throw new IllegalStateException("无权操作该班级");
        }
        if (!isTeacherOfStudent(actor, studentId)) {
            throw new IllegalStateException("该学生不在您的管理范围内");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("新密码长度不能少于6位");
        }
        ExamUser student = userService.getByIdOrThrow(studentId);
        student.setPasswordHash(passwordEncoder.encode(newPassword));
        student.setLoginFailCount(0);
        student.setLockedUntil(null);
        userService.updateUser(student);
    }
}
