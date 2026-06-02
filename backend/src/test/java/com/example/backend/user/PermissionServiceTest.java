package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.Course;
import com.example.backend.exam.Exam;
import com.example.backend.mapper.CourseMapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.mapper.ResourcePermissionMapper;
import com.example.backend.mapper.RolePermissionMapper;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {

    @Mock
    private RolePermissionMapper rolePermissionMapper;

    @Mock
    private ResourcePermissionMapper resourcePermissionMapper;

    @Mock
    private ExamMapper examMapper;

    @Mock
    private CourseMapper courseMapper;

    @Mock
    private QuestionMapper questionMapper;

    @InjectMocks
    private PermissionService permissionService;

    // ========== 辅助方法 ==========

    private ExamUserDetails buildUser(Long id, String username, Role role) {
        return new ExamUserDetails(id, username, "hashedPwd", role, 1, null, List.of());
    }

    private RolePermission buildRolePermission(Long id, String role, String permission, String module, String description) {
        RolePermission rp = new RolePermission();
        rp.setId(id);
        rp.setRole(role);
        rp.setPermission(permission);
        rp.setModule(module);
        rp.setDescription(description);
        rp.setCreatedAt(LocalDateTime.now());
        return rp;
    }

    private Exam buildExam(Long id, Long createdBy) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setCreatedBy(createdBy);
        return exam;
    }

    private Course buildCourse(Long id, Long createdBy) {
        Course course = new Course();
        course.setId(id);
        course.setCreatedBy(createdBy);
        return course;
    }

    private Question buildQuestion(Long id, Long createdBy) {
        Question question = new Question();
        question.setId(id);
        question.setCreatedBy(createdBy);
        return question;
    }

    // ========== getPermissionsForRole ==========

    @Nested
    @DisplayName("getPermissionsForRole() - 获取角色权限集合")
    class GetPermissionsForRoleTests {

        @Test
        @DisplayName("角色有权限时返回权限名称集合")
        void getPermissionsForRole_hasPermissions_shouldReturnPermissionSet() {
            List<RolePermission> rps = List.of(
                    buildRolePermission(1L, "TEACHER", "exam:create", "考试", "创建考试"),
                    buildRolePermission(2L, "TEACHER", "question:create", "题目", "创建题目")
            );
            when(rolePermissionMapper.selectList(any(QueryWrapper.class))).thenReturn(rps);

            Set<String> result = permissionService.getPermissionsForRole("TEACHER");

            assertEquals(2, result.size());
            assertTrue(result.contains("exam:create"));
            assertTrue(result.contains("question:create"));
        }

        @Test
        @DisplayName("角色无权限时返回空集合")
        void getPermissionsForRole_noPermissions_shouldReturnEmptySet() {
            when(rolePermissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            Set<String> result = permissionService.getPermissionsForRole("STUDENT");

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("重复权限只返回一个")
        void getPermissionsForRole_duplicatePermissions_shouldReturnDistinct() {
            List<RolePermission> rps = List.of(
                    buildRolePermission(1L, "TEACHER", "exam:create", "考试", "创建考试"),
                    buildRolePermission(2L, "TEACHER", "exam:create", "考试", "创建考试(重复)")
            );
            when(rolePermissionMapper.selectList(any(QueryWrapper.class))).thenReturn(rps);

            Set<String> result = permissionService.getPermissionsForRole("TEACHER");

            assertEquals(1, result.size());
            assertTrue(result.contains("exam:create"));
        }
    }

    // ========== hasPermission ==========

    @Nested
    @DisplayName("hasPermission() - 判断用户是否拥有权限")
    class HasPermissionTests {

        @Test
        @DisplayName("用户拥有指定权限时返回true")
        void hasPermission_userHasPermission_shouldReturnTrue() {
            ExamUserDetails user = buildUser(1L, "teacher1", Role.TEACHER);
            when(rolePermissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(
                    buildRolePermission(1L, "TEACHER", "exam:create", "考试", "创建考试")
            ));

            assertTrue(permissionService.hasPermission(user, "exam:create"));
        }

        @Test
        @DisplayName("用户不拥有指定权限时返回false")
        void hasPermission_userLacksPermission_shouldReturnFalse() {
            ExamUserDetails user = buildUser(2L, "student1", Role.STUDENT);
            when(rolePermissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(
                    buildRolePermission(1L, "STUDENT", "exam:take", "考试", "参加考试")
            ));

            assertFalse(permissionService.hasPermission(user, "exam:create"));
        }

        @Test
        @DisplayName("角色无任何权限时返回false")
        void hasPermission_noPermissions_shouldReturnFalse() {
            ExamUserDetails user = buildUser(3L, "student2", Role.STUDENT);
            when(rolePermissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            assertFalse(permissionService.hasPermission(user, "any:permission"));
        }
    }

    // ========== addPermissionToRole ==========

    @Nested
    @DisplayName("addPermissionToRole() - 添加角色权限")
    class AddPermissionToRoleTests {

        @Test
        @DisplayName("权限不存在时插入新权限")
        void addPermissionToRole_notExists_shouldInsert() {
            when(rolePermissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            permissionService.addPermissionToRole("TEACHER", "exam:publish", "考试", "发布考试");

            verify(rolePermissionMapper).insert(any(RolePermission.class));
        }

        @Test
        @DisplayName("权限已存在时不插入")
        void addPermissionToRole_alreadyExists_shouldNotInsert() {
            when(rolePermissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            permissionService.addPermissionToRole("TEACHER", "exam:create", "考试", "创建考试");

            verify(rolePermissionMapper, never()).insert(any(RolePermission.class));
        }
    }

    // ========== removePermissionFromRole ==========

    @Nested
    @DisplayName("removePermissionFromRole() - 移除角色权限")
    class RemovePermissionFromRoleTests {

        @Test
        @DisplayName("移除权限时调用delete方法")
        void removePermissionFromRole_shouldCallDelete() {
            permissionService.removePermissionFromRole("TEACHER", "exam:create");

            verify(rolePermissionMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("删除操作仅执行一次")
        void removePermissionFromRole_shouldDeleteOnce() {
            permissionService.removePermissionFromRole("STUDENT", "exam:take");

            verify(rolePermissionMapper, times(1)).delete(any(QueryWrapper.class));
        }
    }

    // ========== grantResourcePermission ==========

    @Nested
    @DisplayName("grantResourcePermission() - 授予资源权限")
    class GrantResourcePermissionTests {

        @Test
        @DisplayName("超级管理员可授予任意考试资源权限")
        void grantResourcePermission_superAdmin_shouldGrant() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(resourcePermissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            permissionService.grantResourcePermission("EXAM", 100L, 2L, "VIEW", admin);

            verify(resourcePermissionMapper).insert(any(ResourcePermission.class));
        }

        @Test
        @DisplayName("资源创建者可授予权限")
        void grantResourcePermission_creator_shouldGrant() {
            ExamUserDetails teacher = buildUser(10L, "teacher1", Role.TEACHER);
            Exam exam = buildExam(100L, 10L);
            when(examMapper.selectById(100L)).thenReturn(exam);
            when(resourcePermissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            permissionService.grantResourcePermission("EXAM", 100L, 2L, "VIEW", teacher);

            verify(resourcePermissionMapper).insert(any(ResourcePermission.class));
        }

        @Test
        @DisplayName("非创建者教师授予考试权限时抛出异常")
        void grantResourcePermission_notCreator_shouldThrow() {
            ExamUserDetails teacher = buildUser(10L, "teacher1", Role.TEACHER);
            Exam exam = buildExam(100L, 99L);
            when(examMapper.selectById(100L)).thenReturn(exam);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> permissionService.grantResourcePermission("EXAM", 100L, 2L, "VIEW", teacher));

            assertTrue(ex.getMessage().contains("仅资源的创建者或超级管理员"));
            verify(resourcePermissionMapper, never()).insert(any(ResourcePermission.class));
        }

        @Test
        @DisplayName("权限已存在时不重复插入")
        void grantResourcePermission_alreadyExists_shouldNotInsert() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(resourcePermissionMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            permissionService.grantResourcePermission("EXAM", 100L, 2L, "VIEW", admin);

            verify(resourcePermissionMapper, never()).insert(any(ResourcePermission.class));
        }

        @Test
        @DisplayName("学生无法授予资源权限")
        void grantResourcePermission_student_shouldThrow() {
            ExamUserDetails student = buildUser(5L, "student1", Role.STUDENT);
            Exam exam = buildExam(100L, 10L);
            when(examMapper.selectById(100L)).thenReturn(exam);

            assertThrows(IllegalStateException.class,
                    () -> permissionService.grantResourcePermission("EXAM", 100L, 2L, "VIEW", student));
        }
    }

    // ========== revokeResourcePermission ==========

    @Nested
    @DisplayName("revokeResourcePermission() - 撤销资源权限")
    class RevokeResourcePermissionTests {

        @Test
        @DisplayName("超级管理员可撤销资源权限")
        void revokeResourcePermission_superAdmin_shouldRevoke() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);

            permissionService.revokeResourcePermission("EXAM", 100L, 2L, "VIEW", admin);

            verify(resourcePermissionMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("资源创建者可撤销权限")
        void revokeResourcePermission_creator_shouldRevoke() {
            ExamUserDetails teacher = buildUser(10L, "teacher1", Role.TEACHER);
            Course course = buildCourse(200L, 10L);
            when(courseMapper.selectById(200L)).thenReturn(course);

            permissionService.revokeResourcePermission("COURSE", 200L, 2L, "EDIT", teacher);

            verify(resourcePermissionMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("非创建者撤销权限时抛出异常")
        void revokeResourcePermission_notCreator_shouldThrow() {
            ExamUserDetails teacher = buildUser(10L, "teacher1", Role.TEACHER);
            Course course = buildCourse(200L, 99L);
            when(courseMapper.selectById(200L)).thenReturn(course);

            assertThrows(IllegalStateException.class,
                    () -> permissionService.revokeResourcePermission("COURSE", 200L, 2L, "EDIT", teacher));

            verify(resourcePermissionMapper, never()).delete(any(QueryWrapper.class));
        }
    }

    // ========== assertCanManageResource ==========

    @Nested
    @DisplayName("assertCanManageResource() - 断言可管理资源")
    class AssertCanManageResourceTests {

        @Test
        @DisplayName("超级管理员可管理任何考试资源")
        void assertCanManageResource_superAdmin_exam_shouldPass() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);

            assertDoesNotThrow(() -> permissionService.assertCanManageResource(admin, "EXAM", 100L));
        }

        @Test
        @DisplayName("超级管理员可管理任何课程资源")
        void assertCanManageResource_superAdmin_course_shouldPass() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);

            assertDoesNotThrow(() -> permissionService.assertCanManageResource(admin, "COURSE", 200L));
        }

        @Test
        @DisplayName("创建者教师可管理自己的题目资源")
        void assertCanManageResource_creatorTeacher_shouldPass() {
            ExamUserDetails teacher = buildUser(10L, "teacher1", Role.TEACHER);
            Question question = buildQuestion(300L, 10L);
            when(questionMapper.selectById(300L)).thenReturn(question);

            assertDoesNotThrow(() -> permissionService.assertCanManageResource(teacher, "QUESTION", 300L));
        }

        @Test
        @DisplayName("非创建者教师不能管理考试资源")
        void assertCanManageResource_notCreatorTeacher_shouldThrow() {
            ExamUserDetails teacher = buildUser(10L, "teacher1", Role.TEACHER);
            Exam exam = buildExam(100L, 99L);
            when(examMapper.selectById(100L)).thenReturn(exam);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> permissionService.assertCanManageResource(teacher, "EXAM", 100L));
            assertTrue(ex.getMessage().contains("仅资源的创建者或超级管理员"));
        }

        @Test
        @DisplayName("学生不能管理非自己创建的资源")
        void assertCanManageResource_student_shouldThrow() {
            ExamUserDetails student = buildUser(5L, "student1", Role.STUDENT);
            Exam exam = buildExam(101L, 99L);
            when(examMapper.selectById(101L)).thenReturn(exam);

            assertThrows(IllegalStateException.class,
                    () -> permissionService.assertCanManageResource(student, "EXAM", 101L));
        }

        @Test
        @DisplayName("资源不存在时创建者为null，抛出异常")
        void assertCanManageResource_resourceNotFound_shouldThrow() {
            ExamUserDetails teacher = buildUser(10L, "teacher1", Role.TEACHER);
            when(examMapper.selectById(999L)).thenReturn(null);

            assertThrows(IllegalStateException.class,
                    () -> permissionService.assertCanManageResource(teacher, "EXAM", 999L));
        }

        @Test
        @DisplayName("不支持的资源类型抛出IllegalArgumentException")
        void assertCanManageResource_unsupportedResourceType_shouldThrow() {
            ExamUserDetails teacher = buildUser(10L, "teacher1", Role.TEACHER);

            assertThrows(IllegalArgumentException.class,
                    () -> permissionService.assertCanManageResource(teacher, "UNKNOWN", 1L));
        }

        @Test
        @DisplayName("学生是资源创建者时可以管理该资源")
        void assertCanManageResource_studentIsCreator_shouldPass() {
            ExamUserDetails student = buildUser(5L, "student1", Role.STUDENT);
            Exam exam = buildExam(100L, 5L);
            when(examMapper.selectById(100L)).thenReturn(exam);

            assertDoesNotThrow(() -> permissionService.assertCanManageResource(student, "EXAM", 100L));
        }
    }
}
