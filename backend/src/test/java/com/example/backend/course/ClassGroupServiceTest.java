package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ClassGroupMapper;
import com.example.backend.mapper.ClassGroupMemberMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClassGroupServiceTest {

    @Mock
    private ClassGroupMapper classGroupMapper;

    @Mock
    private ClassGroupMemberMapper classGroupMemberMapper;

    @Mock
    private ClassService classService;

    @Mock
    private CourseService courseService;

    @InjectMocks
    private ClassGroupService classGroupService;

    private ExamUserDetails adminActor;
    private ExamUserDetails teacherActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() {
        adminActor = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        teacherActor = new ExamUserDetails(2L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        studentActor = new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());
    }

    // ---- helpers ----

    private Class buildClass(Long id, String name, Long courseId) {
        Class clazz = new Class();
        clazz.setId(id);
        clazz.setName(name);
        clazz.setCourseId(courseId);
        clazz.setDeleted(0);
        return clazz;
    }

    private Course buildCourse(Long id, String name) {
        Course course = new Course();
        course.setId(id);
        course.setName(name);
        course.setDeleted(0);
        return course;
    }

    private ClassGroup buildGroup(Long id, Long classId, String name) {
        ClassGroup group = new ClassGroup();
        group.setId(id);
        group.setClassId(classId);
        group.setName(name);
        return group;
    }

    private ClassGroupMember buildMember(Long id, Long groupId, Long studentId) {
        ClassGroupMember member = new ClassGroupMember();
        member.setId(id);
        member.setGroupId(groupId);
        member.setStudentId(studentId);
        return member;
    }

    // ==================== createGroup ====================

    @Nested
    @DisplayName("创建分组")
    class CreateGroupTests {

        @Test
        @DisplayName("管理员创建分组应成功")
        void asAdmin_shouldCreateGroup() {
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classGroupMapper.insert(any(ClassGroup.class))).thenReturn(1);

            ClassGroup result = classGroupService.createGroup(adminActor, 10L, "分组1", "描述1");

            assertNotNull(result);
            assertEquals("分组1", result.getName());
            assertEquals("描述1", result.getDescription());
            assertEquals(10L, result.getClassId());
            assertEquals(1L, result.getCreatedBy());
            verify(classGroupMapper).insert(any(ClassGroup.class));
        }

        @Test
        @DisplayName("课程教师创建分组应成功")
        void asTeacher_shouldCreateIfAssigned() {
            Class clazz = buildClass(10L, "班级A", 1L);
            Course course = buildCourse(1L, "课程A");
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);
            when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(2L));
            when(classGroupMapper.insert(any(ClassGroup.class))).thenReturn(1);

            ClassGroup result = classGroupService.createGroup(teacherActor, 10L, "分组1", "描述1");

            assertNotNull(result);
            verify(classGroupMapper).insert(any(ClassGroup.class));
        }

        @Test
        @DisplayName("学生创建分组应抛出异常")
        void asStudent_shouldThrow() {
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classGroupService.createGroup(studentActor, 10L, "分组1", "描述1"));
            assertTrue(ex.getMessage().contains("无权管理"));
        }

        @Test
        @DisplayName("非课程教师创建分组应抛出异常")
        void teacherNotAssigned_shouldThrow() {
            Class clazz = buildClass(10L, "班级A", 1L);
            Course course = buildCourse(1L, "课程A");
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);
            when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(99L));

            assertThrows(IllegalStateException.class,
                    () -> classGroupService.createGroup(teacherActor, 10L, "分组1", "描述1"));
        }
    }

    // ==================== updateGroup ====================

    @Nested
    @DisplayName("更新分组")
    class UpdateGroupTests {

        @Test
        @DisplayName("管理员更新分组应成功")
        void asAdmin_shouldUpdateFields() {
            ClassGroup group = buildGroup(100L, 10L, "旧名称");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classGroupMapper.updateById(any(ClassGroup.class))).thenReturn(1);

            ClassGroup result = classGroupService.updateGroup(adminActor, 100L, "新名称", "新描述");

            assertEquals("新名称", result.getName());
            assertEquals("新描述", result.getDescription());
            verify(classGroupMapper).updateById(any(ClassGroup.class));
        }

        @Test
        @DisplayName("课程教师更新分组应成功")
        void asTeacher_shouldUpdateIfAssigned() {
            ClassGroup group = buildGroup(100L, 10L, "旧名称");
            Class clazz = buildClass(10L, "班级A", 1L);
            Course course = buildCourse(1L, "课程A");
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);
            when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(2L));
            when(classGroupMapper.updateById(any(ClassGroup.class))).thenReturn(1);

            ClassGroup result = classGroupService.updateGroup(teacherActor, 100L, "新名称", "新描述");

            assertEquals("新名称", result.getName());
        }

        @Test
        @DisplayName("学生更新分组应抛出异常")
        void asStudent_shouldThrow() {
            ClassGroup group = buildGroup(100L, 10L, "旧名称");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);

            assertThrows(IllegalStateException.class,
                    () -> classGroupService.updateGroup(studentActor, 100L, "新名称", "新描述"));
        }

        @Test
        @DisplayName("更新不存在的分组应抛出异常")
        void groupNotFound_shouldThrow() {
            when(classGroupMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classGroupService.updateGroup(adminActor, 999L, "新名称", "新描述"));
            assertTrue(ex.getMessage().contains("班级分组不存在"));
        }
    }

    // ==================== deleteGroup ====================

    @Nested
    @DisplayName("删除分组")
    class DeleteGroupTests {

        @Test
        @DisplayName("管理员删除分组应先删成员再删分组")
        void asAdmin_shouldDeleteMembersAndGroup() {
            ClassGroup group = buildGroup(100L, 10L, "分组1");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classGroupMemberMapper.delete(any(QueryWrapper.class))).thenReturn(2);
            when(classGroupMapper.deleteById(100L)).thenReturn(1);

            classGroupService.deleteGroup(adminActor, 100L);

            verify(classGroupMemberMapper).delete(any(QueryWrapper.class));
            verify(classGroupMapper).deleteById(100L);
        }

        @Test
        @DisplayName("学生删除分组应抛出异常")
        void asStudent_shouldThrow() {
            ClassGroup group = buildGroup(100L, 10L, "分组1");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);

            assertThrows(IllegalStateException.class,
                    () -> classGroupService.deleteGroup(studentActor, 100L));
        }
    }

    // ==================== listGroupsForClass ====================

    @Nested
    @DisplayName("查询班级分组列表")
    class ListGroupsForClassTests {

        @Test
        @DisplayName("管理员查看班级分组应成功")
        void asAdmin_shouldReturnGroups() {
            Class clazz = buildClass(10L, "班级A", 1L);
            ClassGroup g1 = buildGroup(1L, 10L, "分组1");
            ClassGroup g2 = buildGroup(2L, 10L, "分组2");
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classGroupMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(g1, g2));

            List<ClassGroup> result = classGroupService.listGroupsForClass(adminActor, 10L);

            assertEquals(2, result.size());
        }

        @Test
        @DisplayName("课程教师查看班级分组应成功")
        void asTeacher_shouldReturnIfAssigned() {
            Class clazz = buildClass(10L, "班级A", 1L);
            Course course = buildCourse(1L, "课程A");
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(courseService.getByIdOrThrow(1L)).thenReturn(course);
            when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(2L));
            when(classGroupMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<ClassGroup> result = classGroupService.listGroupsForClass(teacherActor, 10L);

            assertNotNull(result);
        }

        @Test
        @DisplayName("学生不在班级中查看分组应抛出异常")
        void studentNotInClass_shouldThrow() {
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classService.getStudentIdsForClass(10L)).thenReturn(List.of(99L));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> classGroupService.listGroupsForClass(studentActor, 10L));
            assertTrue(ex.getMessage().contains("无权查看"));
        }

        @Test
        @DisplayName("班级中的学生查看分组应成功")
        void studentInClass_shouldReturnGroups() {
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classService.getStudentIdsForClass(10L)).thenReturn(List.of(3L));
            when(classGroupMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<ClassGroup> result = classGroupService.listGroupsForClass(studentActor, 10L);

            assertNotNull(result);
        }
    }

    // ==================== addMemberToGroup ====================

    @Nested
    @DisplayName("添加分组成员")
    class AddMemberToGroupTests {

        @Test
        @DisplayName("添加班级中学生到分组应成功")
        void studentInClass_shouldInsert() {
            ClassGroup group = buildGroup(100L, 10L, "分组1");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classService.getStudentIdsForClass(10L)).thenReturn(List.of(3L, 4L));
            when(classGroupMemberMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(classGroupMemberMapper.insert(any(ClassGroupMember.class))).thenReturn(1);

            classGroupService.addMemberToGroup(adminActor, 100L, 3L);

            verify(classGroupMemberMapper).insert(any(ClassGroupMember.class));
        }

        @Test
        @DisplayName("添加不在班级中的学生到分组应抛出异常")
        void studentNotInClass_shouldThrow() {
            ClassGroup group = buildGroup(100L, 10L, "分组1");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classService.getStudentIdsForClass(10L)).thenReturn(List.of(99L));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classGroupService.addMemberToGroup(adminActor, 100L, 3L));
            assertTrue(ex.getMessage().contains("学生不在该班级中"));
        }

        @Test
        @DisplayName("添加已存在的成员应不重复插入")
        void alreadyExists_shouldNotInsert() {
            ClassGroup group = buildGroup(100L, 10L, "分组1");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classService.getStudentIdsForClass(10L)).thenReturn(List.of(3L));
            when(classGroupMemberMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            classGroupService.addMemberToGroup(adminActor, 100L, 3L);

            verify(classGroupMemberMapper, never()).insert(any());
        }
    }

    // ==================== removeMemberFromGroup ====================

    @Nested
    @DisplayName("移除分组成员")
    class RemoveMemberFromGroupTests {

        @Test
        @DisplayName("管理员移除成员应成功")
        void asAdmin_shouldDelete() {
            ClassGroup group = buildGroup(100L, 10L, "分组1");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classGroupMemberMapper.delete(any(QueryWrapper.class))).thenReturn(1);

            classGroupService.removeMemberFromGroup(adminActor, 100L, 3L);

            verify(classGroupMemberMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("学生移除成员应抛出异常")
        void asStudent_shouldThrow() {
            ClassGroup group = buildGroup(100L, 10L, "分组1");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);

            assertThrows(IllegalStateException.class,
                    () -> classGroupService.removeMemberFromGroup(studentActor, 100L, 3L));
        }
    }

    // ==================== batchAddMembersToGroup ====================

    @Nested
    @DisplayName("批量添加分组成员")
    class BatchAddMembersToGroupTests {

        @Test
        @DisplayName("批量添加多个学生应全部插入")
        void shouldAddAll() {
            ClassGroup group = buildGroup(100L, 10L, "分组1");
            Class clazz = buildClass(10L, "班级A", 1L);
            when(classGroupMapper.selectById(100L)).thenReturn(group);
            when(classService.getByIdOrThrow(10L)).thenReturn(clazz);
            when(classService.getStudentIdsForClass(10L)).thenReturn(List.of(3L, 4L, 5L));
            when(classGroupMemberMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(classGroupMemberMapper.insert(any(ClassGroupMember.class))).thenReturn(1);

            classGroupService.batchAddMembersToGroup(adminActor, 100L, List.of(3L, 4L, 5L));

            verify(classGroupMemberMapper, times(3)).insert(any(ClassGroupMember.class));
        }
    }

    // ==================== getMembersForGroup ====================

    @Nested
    @DisplayName("获取分组成员列表")
    class GetMembersForGroupTests {

        @Test
        @DisplayName("应返回分组中学生ID列表")
        void shouldReturnStudentIds() {
            ClassGroupMember m1 = buildMember(1L, 100L, 3L);
            ClassGroupMember m2 = buildMember(2L, 100L, 4L);
            when(classGroupMemberMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(m1, m2));

            List<Long> result = classGroupService.getMembersForGroup(100L);

            assertEquals(List.of(3L, 4L), result);
        }

        @Test
        @DisplayName("分组无成员应返回空列表")
        void noMembers_shouldReturnEmpty() {
            when(classGroupMemberMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<Long> result = classGroupService.getMembersForGroup(100L);

            assertTrue(result.isEmpty());
        }
    }

    // ==================== getGroupByIdOrThrow ====================

    @Nested
    @DisplayName("根据ID获取分组")
    class GetGroupByIdOrThrowTests {

        @Test
        @DisplayName("分组存在应返回分组")
        void found_shouldReturn() {
            ClassGroup group = buildGroup(100L, 10L, "分组1");
            when(classGroupMapper.selectById(100L)).thenReturn(group);

            ClassGroup result = classGroupService.getGroupByIdOrThrow(100L);

            assertEquals("分组1", result.getName());
        }

        @Test
        @DisplayName("分组不存在应抛出异常")
        void notFound_shouldThrow() {
            when(classGroupMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> classGroupService.getGroupByIdOrThrow(999L));
            assertTrue(ex.getMessage().contains("班级分组不存在"));
        }
    }
}
