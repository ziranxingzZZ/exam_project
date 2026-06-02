package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.Class;
import com.example.backend.course.ClassService;
import com.example.backend.course.ClassGroup;
import com.example.backend.course.ClassGroupMember;
import com.example.backend.course.Course;
import com.example.backend.course.CourseService;
import com.example.backend.mapper.ClassGroupMapper;
import com.example.backend.mapper.ClassGroupMemberMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class ClassGroupService {
    private final ClassGroupMapper classGroupMapper;
    private final ClassGroupMemberMapper classGroupMemberMapper;
    private final ClassService classService;
    private final CourseService courseService;

    public ClassGroupService(ClassGroupMapper classGroupMapper,
                              ClassGroupMemberMapper classGroupMemberMapper,
                              ClassService classService,
                              CourseService courseService) {
        this.classGroupMapper = classGroupMapper;
        this.classGroupMemberMapper = classGroupMemberMapper;
        this.classService = classService;
        this.courseService = courseService;
    }

    public ClassGroup createGroup(ExamUserDetails actor, Long classId, String name, String description) {
        Class clazz = classService.getByIdOrThrow(classId);
        assertCanManageClass(actor, clazz);

        ClassGroup group = new ClassGroup();
        group.setClassId(classId);
        group.setName(name);
        group.setDescription(description);
        group.setCreatedBy(actor.getUserId());
        group.setCreatedAt(LocalDateTime.now());
        group.setUpdatedAt(LocalDateTime.now());
        classGroupMapper.insert(group);
        return group;
    }

    public ClassGroup updateGroup(ExamUserDetails actor, Long groupId, String name, String description) {
        ClassGroup group = getGroupByIdOrThrow(groupId);
        Class clazz = classService.getByIdOrThrow(group.getClassId());
        assertCanManageClass(actor, clazz);

        group.setName(name);
        group.setDescription(description);
        group.setUpdatedAt(LocalDateTime.now());
        classGroupMapper.updateById(group);
        return group;
    }

    public void deleteGroup(ExamUserDetails actor, Long groupId) {
        ClassGroup group = getGroupByIdOrThrow(groupId);
        Class clazz = classService.getByIdOrThrow(group.getClassId());
        assertCanManageClass(actor, clazz);
        
        classGroupMemberMapper.delete(
                new QueryWrapper<ClassGroupMember>().eq("group_id", groupId)
        );
        classGroupMapper.deleteById(groupId);
    }

    public List<ClassGroup> listGroupsForClass(ExamUserDetails actor, Long classId) {
        Class clazz = classService.getByIdOrThrow(classId);
        if (!canViewClass(actor, clazz)) {
            throw new IllegalStateException("无权查看该班级分组");
        }
        return classGroupMapper.selectList(
                new QueryWrapper<ClassGroup>()
                        .eq("class_id", classId)
                        .orderByAsc("id")
        );
    }

    @Transactional
    public void addMemberToGroup(ExamUserDetails actor, Long groupId, Long studentId) {
        ClassGroup group = getGroupByIdOrThrow(groupId);
        Class clazz = classService.getByIdOrThrow(group.getClassId());
        assertCanManageClass(actor, clazz);
        
        List<Long> classStudents = classService.getStudentIdsForClass(clazz.getId());
        if (!classStudents.contains(studentId)) {
            throw new IllegalArgumentException("学生不在该班级中");
        }

        long exists = classGroupMemberMapper.selectCount(
                new QueryWrapper<ClassGroupMember>()
                        .eq("group_id", groupId)
                        .eq("student_id", studentId)
        );
        if (exists > 0) {
            return;
        }

        ClassGroupMember member = new ClassGroupMember();
        member.setGroupId(groupId);
        member.setStudentId(studentId);
        member.setCreatedAt(LocalDateTime.now());
        classGroupMemberMapper.insert(member);
    }

    @Transactional
    public void removeMemberFromGroup(ExamUserDetails actor, Long groupId, Long studentId) {
        ClassGroup group = getGroupByIdOrThrow(groupId);
        Class clazz = classService.getByIdOrThrow(group.getClassId());
        assertCanManageClass(actor, clazz);

        classGroupMemberMapper.delete(
                new QueryWrapper<ClassGroupMember>()
                        .eq("group_id", groupId)
                        .eq("student_id", studentId)
        );
    }

    @Transactional
    public void batchAddMembersToGroup(ExamUserDetails actor, Long groupId, List<Long> studentIds) {
        for (Long studentId : studentIds) {
            addMemberToGroup(actor, groupId, studentId);
        }
    }

    public List<Long> getMembersForGroup(Long groupId) {
        return classGroupMemberMapper.selectList(
                new QueryWrapper<ClassGroupMember>().eq("group_id", groupId)
        ).stream().map(ClassGroupMember::getStudentId).toList();
    }

    public ClassGroup getGroupByIdOrThrow(Long groupId) {
        ClassGroup group = classGroupMapper.selectById(groupId);
        if (group == null) {
            throw new IllegalArgumentException("班级分组不存在");
        }
        return group;
    }

    private void assertCanManageClass(ExamUserDetails actor, Class clazz) {
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (actor.getRole() == Role.TEACHER) {
            Course course = courseService.getByIdOrThrow(clazz.getCourseId());
            List<Long> teacherIds = courseService.getTeacherIdsForCourse(course.getId());
            if (teacherIds.contains(actor.getUserId())) {
                return;
            }
        }
        throw new IllegalStateException("无权管理该班级");
    }

    private boolean canViewClass(ExamUserDetails actor, Class clazz) {
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        if (actor.getRole() == Role.TEACHER) {
            Course course = courseService.getByIdOrThrow(clazz.getCourseId());
            List<Long> teacherIds = courseService.getTeacherIdsForCourse(course.getId());
            return teacherIds.contains(actor.getUserId());
        }
        if (actor.getRole() == Role.STUDENT) {
            List<Long> studentIds = classService.getStudentIdsForClass(clazz.getId());
            return studentIds.contains(actor.getUserId());
        }
        return false;
    }
}
