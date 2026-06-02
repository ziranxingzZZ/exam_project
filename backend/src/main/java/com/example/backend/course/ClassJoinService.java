package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.ClassJoinRequestMapper;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseMapper;
import com.example.backend.mapper.CourseTeacherMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class ClassJoinService {
    private final ClassJoinRequestMapper joinRequestMapper;
    private final ClassMapper classMapper;
    private final ClassStudentMapper classStudentMapper;
    private final CourseMapper courseMapper;
    private final CourseTeacherMapper courseTeacherMapper;
    private final ExamUserService userService;

    public ClassJoinService(ClassJoinRequestMapper joinRequestMapper,
                            ClassMapper classMapper,
                            ClassStudentMapper classStudentMapper,
                            CourseMapper courseMapper,
                            CourseTeacherMapper courseTeacherMapper,
                            ExamUserService userService) {
        this.joinRequestMapper = joinRequestMapper;
        this.classMapper = classMapper;
        this.classStudentMapper = classStudentMapper;
        this.courseMapper = courseMapper;
        this.courseTeacherMapper = courseTeacherMapper;
        this.userService = userService;
    }

    public PageResult<Map<String, Object>> searchPublishedCourses(String keyword, long page, long size) {
        QueryWrapper<Course> qw = new QueryWrapper<Course>()
                .eq("deleted", 0)
                .eq("published", 1);
        
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("name", keyword).or().like("code", keyword));
        }
        
        Page<Course> coursePage = courseMapper.selectPage(new Page<>(page, size), qw.orderByDesc("id"));
        
        List<Map<String, Object>> results = coursePage.getRecords().stream().map(course -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", course.getId());
            item.put("name", course.getName());
            item.put("code", course.getCode());
            item.put("description", course.getDescription());
            item.put("credit", course.getCredit());
            
            List<com.example.backend.course.Class> classes = classMapper.selectList(
                    new QueryWrapper<com.example.backend.course.Class>()
                            .eq("course_id", course.getId())
                            .eq("deleted", 0));
            item.put("classCount", classes.size());
            
            return item;
        }).toList();
        
        return PageResult.ok(results, coursePage.getTotal(), page, size);
    }

    public List<Map<String, Object>> searchClassesByCourse(Long courseId, Long studentId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null || (course.getDeleted() != null && course.getDeleted() == 1)) {
            throw new IllegalArgumentException("课程不存在");
        }
        if (course.getPublished() == null || course.getPublished() != 1) {
            throw new IllegalStateException("该课程未发布");
        }
        
        List<com.example.backend.course.Class> classes = classMapper.selectList(
                new QueryWrapper<com.example.backend.course.Class>()
                        .eq("course_id", courseId)
                        .eq("deleted", 0)
                        .orderByDesc("id"));
        
        return classes.stream().map(clazz -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", clazz.getId());
            item.put("name", clazz.getName());
            item.put("code", clazz.getCode());
            item.put("courseId", clazz.getCourseId());
            item.put("courseName", course.getName());
            
            long studentCount = classStudentMapper.selectCount(
                    new QueryWrapper<ClassStudent>().eq("class_id", clazz.getId()));
            item.put("studentCount", studentCount);
            
            if (studentId != null) {
                boolean isEnrolled = classStudentMapper.selectCount(
                        new QueryWrapper<ClassStudent>()
                                .eq("class_id", clazz.getId())
                                .eq("student_id", studentId)) > 0;
                item.put("isEnrolled", isEnrolled);
                
                ClassJoinRequest pendingRequest = joinRequestMapper.selectOne(
                        new QueryWrapper<ClassJoinRequest>()
                                .eq("class_id", clazz.getId())
                                .eq("student_id", studentId)
                                .eq("status", "PENDING"));
                item.put("hasPendingRequest", pendingRequest != null);
            }
            
            return item;
        }).toList();
    }

    public List<Map<String, Object>> searchClasses(String keyword, Long studentId) {
        QueryWrapper<com.example.backend.course.Class> qw = new QueryWrapper<com.example.backend.course.Class>()
                .eq("deleted", 0);
        
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("name", keyword).or().like("code", keyword));
        }
        
        List<com.example.backend.course.Class> classes = classMapper.selectList(qw.orderByDesc("id"));
        
        return classes.stream()
                .filter(clazz -> {
                    Course course = courseMapper.selectById(clazz.getCourseId());
                    return course != null 
                            && (course.getDeleted() == null || course.getDeleted() == 0)
                            && course.getPublished() != null 
                            && course.getPublished() == 1;
                })
                .map(clazz -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("id", clazz.getId());
                    item.put("name", clazz.getName());
                    item.put("code", clazz.getCode());
                    item.put("courseId", clazz.getCourseId());
                    
                    Course course = courseMapper.selectById(clazz.getCourseId());
                    if (course != null) {
                        item.put("courseName", course.getName());
                        item.put("courseCode", course.getCode());
                    }
            
            long studentCount = classStudentMapper.selectCount(
                    new QueryWrapper<ClassStudent>().eq("class_id", clazz.getId()));
            item.put("studentCount", studentCount);
            
            if (studentId != null) {
                boolean isEnrolled = classStudentMapper.selectCount(
                        new QueryWrapper<ClassStudent>()
                                .eq("class_id", clazz.getId())
                                .eq("student_id", studentId)) > 0;
                item.put("isEnrolled", isEnrolled);
                
                ClassJoinRequest pendingRequest = joinRequestMapper.selectOne(
                        new QueryWrapper<ClassJoinRequest>()
                                .eq("class_id", clazz.getId())
                                .eq("student_id", studentId)
                                .eq("status", "PENDING"));
                item.put("hasPendingRequest", pendingRequest != null);
            }
            
            return item;
        }).toList();
    }

    @Transactional
    public ClassJoinRequest submitJoinRequest(Long studentId, Long classId, String message) {
        com.example.backend.course.Class clazz = classMapper.selectById(classId);
        if (clazz == null || (clazz.getDeleted() != null && clazz.getDeleted() == 1)) {
            throw new IllegalArgumentException("班级不存在");
        }
        
        Course course = courseMapper.selectById(clazz.getCourseId());
        if (course == null || (course.getDeleted() != null && course.getDeleted() == 1)) {
            throw new IllegalArgumentException("课程不存在");
        }
        if (course.getPublished() == null || course.getPublished() != 1) {
            throw new IllegalStateException("该课程未发布，无法加入");
        }
        
        long alreadyEnrolled = classStudentMapper.selectCount(
                new QueryWrapper<ClassStudent>()
                        .eq("class_id", classId)
                        .eq("student_id", studentId));
        if (alreadyEnrolled > 0) {
            throw new IllegalStateException("您已经是该班级的成员");
        }
        
        ClassJoinRequest existingRequest = joinRequestMapper.selectOne(
                new QueryWrapper<ClassJoinRequest>()
                        .eq("class_id", classId)
                        .eq("student_id", studentId)
                        .eq("status", "PENDING"));
        if (existingRequest != null) {
            throw new IllegalStateException("您已提交过申请，请等待审核");
        }
        
        ClassJoinRequest rejectedRequest = joinRequestMapper.selectOne(
                new QueryWrapper<ClassJoinRequest>()
                        .eq("class_id", classId)
                        .eq("student_id", studentId)
                        .eq("status", "REJECTED")
                        .orderByDesc("created_at")
                        .last("LIMIT 1"));
        
        ClassJoinRequest request = new ClassJoinRequest();
        request.setClassId(classId);
        request.setStudentId(studentId);
        request.setStatus("PENDING");
        request.setMessage(message);
        request.setCreatedAt(LocalDateTime.now());
        request.setUpdatedAt(LocalDateTime.now());
        joinRequestMapper.insert(request);
        
        return request;
    }

    @Transactional
    public void approveJoinRequest(ExamUserDetails actor, Long requestId) {
        ClassJoinRequest request = joinRequestMapper.selectById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("申请不存在");
        }
        if (!"PENDING".equals(request.getStatus())) {
            throw new IllegalStateException("该申请已被处理");
        }
        
        assertCanManageClass(actor, request.getClassId());
        
        request.setStatus("APPROVED");
        request.setReviewedBy(actor.getUserId());
        request.setReviewedAt(LocalDateTime.now());
        request.setUpdatedAt(LocalDateTime.now());
        joinRequestMapper.updateById(request);
        
        ClassStudent cs = new ClassStudent();
        cs.setClassId(request.getClassId());
        cs.setStudentId(request.getStudentId());
        classStudentMapper.insert(cs);
    }

    @Transactional
    public void rejectJoinRequest(ExamUserDetails actor, Long requestId, String reason) {
        ClassJoinRequest request = joinRequestMapper.selectById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("申请不存在");
        }
        if (!"PENDING".equals(request.getStatus())) {
            throw new IllegalStateException("该申请已被处理");
        }
        
        assertCanManageClass(actor, request.getClassId());
        
        request.setStatus("REJECTED");
        request.setRejectReason(reason);
        request.setReviewedBy(actor.getUserId());
        request.setReviewedAt(LocalDateTime.now());
        request.setUpdatedAt(LocalDateTime.now());
        joinRequestMapper.updateById(request);
    }

    public PageResult<Map<String, Object>> getMyJoinRequests(Long studentId, long page, long size) {
        QueryWrapper<ClassJoinRequest> qw = new QueryWrapper<ClassJoinRequest>()
                .eq("student_id", studentId)
                .orderByDesc("created_at");
        
        Page<ClassJoinRequest> requestPage = joinRequestMapper.selectPage(new Page<>(page, size), qw);
        
        List<Map<String, Object>> results = requestPage.getRecords().stream().map(req -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", req.getId());
            item.put("status", req.getStatus());
            item.put("message", req.getMessage());
            item.put("rejectReason", req.getRejectReason());
            item.put("createdAt", req.getCreatedAt());
            item.put("reviewedAt", req.getReviewedAt());
            
            com.example.backend.course.Class clazz = classMapper.selectById(req.getClassId());
            if (clazz != null) {
                item.put("classId", clazz.getId());
                item.put("className", clazz.getName());
                item.put("classCode", clazz.getCode());
                
                Course course = courseMapper.selectById(clazz.getCourseId());
                if (course != null) {
                    item.put("courseId", course.getId());
                    item.put("courseName", course.getName());
                }
            }
            
            return item;
        }).toList();
        
        return PageResult.ok(results, requestPage.getTotal(), page, size);
    }

    public PageResult<Map<String, Object>> getPendingRequestsForTeacher(ExamUserDetails actor, Long classId, long page, long size) {
        if (classId != null) {
            assertCanManageClass(actor, classId);
        }
        
        List<Long> manageableClassIds = getManageableClassIds(actor);
        if (manageableClassIds.isEmpty()) {
            return PageResult.ok(List.of(), 0, page, size);
        }
        
        QueryWrapper<ClassJoinRequest> qw = new QueryWrapper<ClassJoinRequest>()
                .eq("status", "PENDING")
                .in("class_id", manageableClassIds);
        
        if (classId != null) {
            qw.eq("class_id", classId);
        }
        
        qw.orderByAsc("created_at");
        
        Page<ClassJoinRequest> requestPage = joinRequestMapper.selectPage(new Page<>(page, size), qw);
        
        List<Map<String, Object>> results = requestPage.getRecords().stream().map(req -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", req.getId());
            item.put("message", req.getMessage());
            item.put("createdAt", req.getCreatedAt());
            
            ExamUser student = userService.getByIdOrThrow(req.getStudentId());
            item.put("studentId", student.getId());
            item.put("studentUsername", student.getUsername());
            item.put("studentRealName", student.getRealName());
            
            com.example.backend.course.Class clazz = classMapper.selectById(req.getClassId());
            if (clazz != null) {
                item.put("classId", clazz.getId());
                item.put("className", clazz.getName());
                
                Course course = courseMapper.selectById(clazz.getCourseId());
                if (course != null) {
                    item.put("courseId", course.getId());
                    item.put("courseName", course.getName());
                }
            }
            
            return item;
        }).toList();
        
        return PageResult.ok(results, requestPage.getTotal(), page, size);
    }

    @Transactional
    public void addStudentByUsername(ExamUserDetails actor, Long classId, String username) {
        assertCanManageClass(actor, classId);
        
        ExamUser student = userService.getByUsername(username);
        if (student == null) {
            throw new IllegalArgumentException("用户不存在: " + username);
        }
        if (student.getRole() != Role.STUDENT) {
            throw new IllegalArgumentException("该用户不是学生: " + username);
        }
        
        long alreadyEnrolled = classStudentMapper.selectCount(
                new QueryWrapper<ClassStudent>()
                        .eq("class_id", classId)
                        .eq("student_id", student.getId()));
        if (alreadyEnrolled > 0) {
            throw new IllegalStateException("该学生已在班级中");
        }
        
        ClassStudent cs = new ClassStudent();
        cs.setClassId(classId);
        cs.setStudentId(student.getId());
        classStudentMapper.insert(cs);
    }

    @Transactional
    public void batchAddStudentsByUsernames(ExamUserDetails actor, Long classId, List<String> usernames) {
        assertCanManageClass(actor, classId);
        
        for (String username : usernames) {
            if (username == null || username.isBlank()) continue;
            
            ExamUser student = userService.getByUsername(username.trim());
            if (student == null) {
                log.warn("批量添加学生时用户不存在: {}", username);
                continue;
            }
            if (student.getRole() != Role.STUDENT) {
                log.warn("批量添加学生时用户不是学生: {}", username);
                continue;
            }
            
            long alreadyEnrolled = classStudentMapper.selectCount(
                    new QueryWrapper<ClassStudent>()
                            .eq("class_id", classId)
                            .eq("student_id", student.getId()));
            if (alreadyEnrolled > 0) {
                continue;
            }
            
            ClassStudent cs = new ClassStudent();
            cs.setClassId(classId);
            cs.setStudentId(student.getId());
            classStudentMapper.insert(cs);
        }
    }

    public List<Map<String, Object>> searchPlatformStudents(String keyword) {
        return userService.searchStudents(keyword).stream().map(dto -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", dto.id());
            item.put("username", dto.username());
            item.put("realName", dto.realName());
            return item;
        }).toList();
    }

    private void assertCanManageClass(ExamUserDetails actor, Long classId) {
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        
        com.example.backend.course.Class clazz = classMapper.selectById(classId);
        if (clazz == null) {
            throw new IllegalArgumentException("班级不存在");
        }
        
        Course course = courseMapper.selectById(clazz.getCourseId());
        if (course == null) {
            throw new IllegalArgumentException("课程不存在");
        }
        
        long isTeacher = courseTeacherMapper.selectCount(
                new QueryWrapper<CourseTeacher>()
                        .eq("course_id", course.getId())
                        .eq("teacher_id", actor.getUserId()));
        
        if (isTeacher == 0) {
            throw new IllegalStateException("您没有权限管理该班级");
        }
    }

    private List<Long> getManageableClassIds(ExamUserDetails actor) {
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return classMapper.selectList(
                    new QueryWrapper<com.example.backend.course.Class>().eq("deleted", 0)
            ).stream().map(com.example.backend.course.Class::getId).toList();
        }
        
        List<Long> courseIds = courseTeacherMapper.selectList(
                new QueryWrapper<CourseTeacher>().eq("teacher_id", actor.getUserId())
        ).stream().map(CourseTeacher::getCourseId).toList();
        
        if (courseIds.isEmpty()) {
            return List.of();
        }
        
        return classMapper.selectList(
                new QueryWrapper<com.example.backend.course.Class>()
                        .eq("deleted", 0)
                        .in("course_id", courseIds)
        ).stream().map(com.example.backend.course.Class::getId).toList();
    }
}
