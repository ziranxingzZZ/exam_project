package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.ClassGroup;
import com.example.backend.course.ClassService;
import com.example.backend.course.ClassStudent;
import com.example.backend.course.Course;
import com.example.backend.course.CourseService;
import com.example.backend.course.ClassGroupMember;
import com.example.backend.mapper.ClassGroupMapper;
import com.example.backend.mapper.ClassGroupMemberMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.dto.UserResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeacherStudentPermissionServiceTest {

    @Mock
    private ClassService classService;

    @Mock
    private CourseService courseService;

    @Mock
    private ClassStudentMapper classStudentMapper;

    @Mock
    private ClassGroupMapper classGroupMapper;

    @Mock
    private ClassGroupMemberMapper classGroupMemberMapper;

    @Mock
    private ExamUserService userService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private TeacherStudentPermissionService service;

    // ========== 辅助方法 ==========

    private ExamUserDetails buildUser(Long id, String username, Role role) {
        return new ExamUserDetails(id, username, "hashedPwd", role, 1, null, List.of());
    }

    private com.example.backend.course.Class buildClass(Long id, Long courseId) {
        com.example.backend.course.Class clazz = new com.example.backend.course.Class();
        clazz.setId(id);
        clazz.setCourseId(courseId);
        clazz.setName("班级" + id);
        clazz.setDeleted(0);
        return clazz;
    }

    private Course buildCourse(Long id) {
        Course course = new Course();
        course.setId(id);
        course.setName("课程" + id);
        return course;
    }

    private ClassStudent buildClassStudent(Long classId, Long studentId) {
        ClassStudent cs = new ClassStudent();
        cs.setClassId(classId);
        cs.setStudentId(studentId);
        return cs;
    }

    private ClassGroup buildClassGroup(Long id, Long classId) {
        ClassGroup group = new ClassGroup();
        group.setId(id);
        group.setClassId(classId);
        group.setName("分组" + id);
        return group;
    }

    private ClassGroupMember buildClassGroupMember(Long id, Long groupId, Long studentId) {
        ClassGroupMember member = new ClassGroupMember();
        member.setId(id);
        member.setGroupId(groupId);
        member.setStudentId(studentId);
        return member;
    }

    private UserResponse buildUserResponse(Long id, String username) {
        return new UserResponse(id, username, Role.STUDENT, "姓名" + id, null, null, null, null, 1);
    }

    private ExamUser buildExamUser(Long id, String username) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash("oldHash");
        user.setRole(Role.STUDENT);
        user.setLoginFailCount(3);
        user.setLockedUntil(null);
        return user;
    }

    /**
     * 模拟教师拥有指定课程和班级的辅助方法
     */
    private void mockTeacherClassSetup(ExamUserDetails teacher, Long courseId, Long classId) {
        Course course = buildCourse(courseId);
        com.example.backend.course.Class clazz = buildClass(classId, courseId);
        when(courseService.listForActor(teacher)).thenReturn(List.of(course));
        when(classService.listForActor(teacher)).thenReturn(List.of(clazz));
    }

    /**
     * 模拟 isTeacherOfClass 返回 true 的辅助方法
     */
    private void mockIsTeacherOfClass(Long classId, Long courseId, Long teacherId) {
        com.example.backend.course.Class clazz = buildClass(classId, courseId);
        Course course = buildCourse(courseId);
        when(classService.getByIdOrThrow(classId)).thenReturn(clazz);
        when(courseService.getByIdOrThrow(courseId)).thenReturn(course);
        when(courseService.getTeacherIdsForCourse(courseId)).thenReturn(List.of(teacherId));
    }

    // ========== isTeacherOfStudent ==========

    @Nested
    @DisplayName("isTeacherOfStudent() - 判断教师是否为某学生的任课教师")
    class IsTeacherOfStudentTests {

        @Test
        @DisplayName("教师班级中包含该学生时返回true")
        void teacherHasStudent_shouldReturnTrue() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            mockTeacherClassSetup(teacher, 100L, 10L);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            boolean result = service.isTeacherOfStudent(teacher, 50L);

            assertTrue(result);
        }

        @Test
        @DisplayName("教师班级中不包含该学生时返回false")
        void teacherNoStudent_shouldReturnFalse() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            mockTeacherClassSetup(teacher, 100L, 10L);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            boolean result = service.isTeacherOfStudent(teacher, 50L);

            assertFalse(result);
        }

        @Test
        @DisplayName("教师没有任何班级时返回false")
        void teacherNoClasses_shouldReturnFalse() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            when(courseService.listForActor(teacher)).thenReturn(List.of());

            boolean result = service.isTeacherOfStudent(teacher, 50L);

            assertFalse(result);
        }
    }

    // ========== getStudentsForTeacher ==========

    @Nested
    @DisplayName("getStudentsForTeacher() - 获取教师管理的所有学生")
    class GetStudentsForTeacherTests {

        @Test
        @DisplayName("超级管理员获取所有学生")
        void superAdmin_shouldReturnAllStudents() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            List<UserResponse> allStudents = List.of(
                    buildUserResponse(10L, "stu1"),
                    buildUserResponse(11L, "stu2")
            );
            when(userService.searchStudents("")).thenReturn(allStudents);

            List<UserResponse> result = service.getStudentsForTeacher(admin);

            assertEquals(2, result.size());
            verify(userService).searchStudents("");
        }

        @Test
        @DisplayName("教师获取自己班级的学生列表")
        void teacherWithClasses_shouldReturnStudents() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            mockTeacherClassSetup(teacher, 100L, 10L);

            ClassStudent cs1 = buildClassStudent(10L, 50L);
            ClassStudent cs2 = buildClassStudent(10L, 51L);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs1, cs2));

            List<UserResponse> students = List.of(
                    buildUserResponse(50L, "stu1"),
                    buildUserResponse(51L, "stu2")
            );
            when(userService.getByIds(List.of(50L, 51L))).thenReturn(students);

            List<UserResponse> result = service.getStudentsForTeacher(teacher);

            assertEquals(2, result.size());
            verify(userService).getByIds(List.of(50L, 51L));
        }

        @Test
        @DisplayName("教师无班级时返回空列表")
        void teacherNoClasses_shouldReturnEmpty() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            when(courseService.listForActor(teacher)).thenReturn(List.of());

            List<UserResponse> result = service.getStudentsForTeacher(teacher);

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("同一学生在多个班级时去重")
        void duplicateStudent_shouldDeduplicate() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            Course course = buildCourse(100L);
            com.example.backend.course.Class c1 = buildClass(10L, 100L);
            com.example.backend.course.Class c2 = buildClass(11L, 100L);
            when(courseService.listForActor(teacher)).thenReturn(List.of(course));
            when(classService.listForActor(teacher)).thenReturn(List.of(c1, c2));

            ClassStudent cs1 = buildClassStudent(10L, 50L);
            ClassStudent cs2 = buildClassStudent(11L, 50L);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs1, cs2));

            List<UserResponse> students = List.of(buildUserResponse(50L, "stu1"));
            when(userService.getByIds(List.of(50L))).thenReturn(students);

            List<UserResponse> result = service.getStudentsForTeacher(teacher);

            assertEquals(1, result.size());
            verify(userService).getByIds(List.of(50L));
        }
    }

    // ========== getStudentsForClass ==========

    @Nested
    @DisplayName("getStudentsForClass() - 获取指定班级的学生列表")
    class GetStudentsForClassTests {

        @Test
        @DisplayName("超级管理员可获取任意班级学生")
        void superAdmin_shouldReturnStudents() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(classService.getByIdOrThrow(10L)).thenReturn(buildClass(10L, 100L));
            when(classService.getStudentIdsForClass(10L)).thenReturn(List.of(50L, 51L));
            when(userService.getByIds(List.of(50L, 51L))).thenReturn(List.of(
                    buildUserResponse(50L, "stu1"),
                    buildUserResponse(51L, "stu2")
            ));

            List<UserResponse> result = service.getStudentsForClass(admin, 10L);

            assertEquals(2, result.size());
        }

        @Test
        @DisplayName("班级任课教师可获取班级学生")
        void teacherOfClass_shouldReturnStudents() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            mockIsTeacherOfClass(10L, 100L, 2L);
            when(classService.getStudentIdsForClass(10L)).thenReturn(List.of(50L));
            when(userService.getByIds(List.of(50L))).thenReturn(List.of(buildUserResponse(50L, "stu1")));

            List<UserResponse> result = service.getStudentsForClass(teacher, 10L);

            assertEquals(1, result.size());
        }

        @Test
        @DisplayName("非任课教师无权访问班级学生")
        void notTeacherOfClass_shouldThrow() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            mockIsTeacherOfClass(10L, 100L, 999L); // 999L 不是该教师

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.getStudentsForClass(teacher, 10L));
            assertTrue(ex.getMessage().contains("无权访问该班级"));
        }
    }

    // ========== searchStudents ==========

    @Nested
    @DisplayName("searchStudents() - 搜索学生")
    class SearchStudentsTests {

        @Test
        @DisplayName("教师可搜索学生")
        void teacher_shouldSearch() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            List<UserResponse> results = List.of(buildUserResponse(50L, "stu1"));
            when(userService.searchStudents("张")).thenReturn(results);

            List<UserResponse> result = service.searchStudents(teacher, "张");

            assertEquals(1, result.size());
            verify(userService).searchStudents("张");
        }

        @Test
        @DisplayName("超级管理员可搜索学生")
        void superAdmin_shouldSearch() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(userService.searchStudents("")).thenReturn(List.of());

            List<UserResponse> result = service.searchStudents(admin, "");

            assertNotNull(result);
            verify(userService).searchStudents("");
        }

        @Test
        @DisplayName("学生无权搜索学生")
        void student_shouldThrow() {
            ExamUserDetails student = buildUser(3L, "stu1", Role.STUDENT);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.searchStudents(student, "张"));
            assertTrue(ex.getMessage().contains("无权搜索学生"));
        }

        @Test
        @DisplayName("关键词为null时按空字符串搜索")
        void nullKeyword_shouldSearchEmpty() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            when(userService.searchStudents("")).thenReturn(List.of());

            service.searchStudents(teacher, null);

            verify(userService).searchStudents("");
        }
    }

    // ========== searchMyStudents ==========

    @Nested
    @DisplayName("searchMyStudents() - 搜索我管理的学生")
    class SearchMyStudentsTests {

        @Test
        @DisplayName("超级管理员搜索所有学生")
        void superAdmin_shouldSearchAll() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            List<UserResponse> all = List.of(buildUserResponse(50L, "stu1"));
            when(userService.searchStudents("张")).thenReturn(all);

            List<UserResponse> result = service.searchMyStudents(admin, "张");

            assertEquals(1, result.size());
        }

        @Test
        @DisplayName("教师搜索自己管理的学生")
        void teacher_shouldFilterOwnStudents() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            mockTeacherClassSetup(teacher, 100L, 10L);

            ClassStudent cs = buildClassStudent(10L, 50L);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));

            UserResponse myStudent = buildUserResponse(50L, "stu1");
            UserResponse otherStudent = buildUserResponse(99L, "stu2");
            when(userService.searchStudents("张")).thenReturn(List.of(myStudent, otherStudent));

            List<UserResponse> result = service.searchMyStudents(teacher, "张");

            assertEquals(1, result.size());
            assertEquals(50L, result.get(0).id());
        }

        @Test
        @DisplayName("教师无班级时返回空列表")
        void teacherNoClasses_shouldReturnEmpty() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            when(courseService.listForActor(teacher)).thenReturn(List.of());

            List<UserResponse> result = service.searchMyStudents(teacher, "张");

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("教师班级中无学生时返回空列表")
        void teacherNoStudents_shouldReturnEmpty() {
            ExamUserDetails teacher = buildUser(1L, "teacher1", Role.TEACHER);
            mockTeacherClassSetup(teacher, 100L, 10L);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<UserResponse> result = service.searchMyStudents(teacher, "张");

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("学生无权搜索学生")
        void student_shouldThrow() {
            ExamUserDetails student = buildUser(3L, "stu1", Role.STUDENT);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.searchMyStudents(student, "张"));
            assertTrue(ex.getMessage().contains("无权搜索学生"));
        }
    }

    // ========== removeStudentFromClass ==========

    @Nested
    @DisplayName("removeStudentFromClass() - 从班级移除学生")
    class RemoveStudentFromClassTests {

        @Test
        @DisplayName("超级管理员可移除学生")
        void superAdmin_shouldRemove() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(1);

            service.removeStudentFromClass(admin, 10L, 50L);

            verify(classStudentMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("任课教师可移除学生")
        void teacherOfClass_shouldRemove() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            mockIsTeacherOfClass(10L, 100L, 2L);
            when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(1);

            service.removeStudentFromClass(teacher, 10L, 50L);

            verify(classStudentMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("非任课教师无权移除学生")
        void notTeacherOfClass_shouldThrow() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            mockIsTeacherOfClass(10L, 100L, 999L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.removeStudentFromClass(teacher, 10L, 50L));
            assertTrue(ex.getMessage().contains("无权操作该班级"));
            verify(classStudentMapper, never()).delete(any());
        }
    }

    // ========== disableStudentInClass ==========

    @Nested
    @DisplayName("disableStudentInClass() - 禁用班级中的学生")
    class DisableStudentInClassTests {

        @Test
        @DisplayName("超级管理员禁用学生应同时移除班级和分组")
        void superAdmin_shouldRemoveFromClassAndGroups() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(1);

            ClassGroup g1 = buildClassGroup(200L, 10L);
            ClassGroup g2 = buildClassGroup(201L, 10L);
            when(classGroupMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(g1, g2));
            when(classGroupMemberMapper.delete(any(QueryWrapper.class))).thenReturn(1);

            service.disableStudentInClass(admin, 10L, 50L);

            verify(classStudentMapper).delete(any(QueryWrapper.class));
            verify(classGroupMemberMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("任课教师禁用学生应成功")
        void teacherOfClass_shouldDisable() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            mockIsTeacherOfClass(10L, 100L, 2L);
            when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(1);
            when(classGroupMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            service.disableStudentInClass(teacher, 10L, 50L);

            verify(classStudentMapper).delete(any(QueryWrapper.class));
            verify(classGroupMemberMapper, never()).delete(any());
        }

        @Test
        @DisplayName("班级无分组时不删除分组成员")
        void noGroups_shouldNotDeleteGroupMembers() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(1);
            when(classGroupMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            service.disableStudentInClass(admin, 10L, 50L);

            verify(classGroupMemberMapper, never()).delete(any());
        }

        @Test
        @DisplayName("非任课教师无权禁用学生")
        void notTeacherOfClass_shouldThrow() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            mockIsTeacherOfClass(10L, 100L, 999L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.disableStudentInClass(teacher, 10L, 50L));
            assertTrue(ex.getMessage().contains("无权操作该班级"));
            verify(classStudentMapper, never()).delete(any());
        }
    }

    // ========== enableStudentInClass ==========

    @Nested
    @DisplayName("enableStudentInClass() - 启用班级中的学生")
    class EnableStudentInClassTests {

        @Test
        @DisplayName("学生不在班级中时重新添加")
        void notExists_shouldInsert() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

            service.enableStudentInClass(admin, 10L, 50L);

            verify(classStudentMapper).insert(any(ClassStudent.class));
        }

        @Test
        @DisplayName("学生已在班级中时不重复添加")
        void alreadyExists_shouldNotInsert() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            service.enableStudentInClass(admin, 10L, 50L);

            verify(classStudentMapper, never()).insert(any());
        }

        @Test
        @DisplayName("任课教师可启用学生")
        void teacherOfClass_shouldEnable() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            mockIsTeacherOfClass(10L, 100L, 2L);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

            service.enableStudentInClass(teacher, 10L, 50L);

            verify(classStudentMapper).insert(any(ClassStudent.class));
        }

        @Test
        @DisplayName("非任课教师无权启用学生")
        void notTeacherOfClass_shouldThrow() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            mockIsTeacherOfClass(10L, 100L, 999L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.enableStudentInClass(teacher, 10L, 50L));
            assertTrue(ex.getMessage().contains("无权操作该班级"));
        }
    }

    // ========== resetStudentPassword ==========

    @Nested
    @DisplayName("resetStudentPassword() - 重置学生密码")
    class ResetStudentPasswordTests {

        @Test
        @DisplayName("超级管理员重置学生密码应成功")
        void superAdmin_shouldReset() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            ExamUser student = buildExamUser(50L, "stu1");

            // mock isTeacherOfClass (SUPER_ADMIN bypasses)
            // mock isTeacherOfStudent
            mockTeacherClassSetup(admin, 100L, 10L);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            when(userService.getByIdOrThrow(50L)).thenReturn(student);
            when(passwordEncoder.encode("newPass123")).thenReturn("encodedNewPass");

            service.resetStudentPassword(admin, 10L, 50L, "newPass123");

            assertEquals("encodedNewPass", student.getPasswordHash());
            assertEquals(0, student.getLoginFailCount());
            assertNull(student.getLockedUntil());
            verify(userService).updateUser(student);
        }

        @Test
        @DisplayName("任课教师重置自己学生的密码应成功")
        void teacherOfStudent_shouldReset() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            ExamUser student = buildExamUser(50L, "stu1");

            // mock isTeacherOfClass
            mockIsTeacherOfClass(10L, 100L, 2L);

            // mock isTeacherOfStudent
            mockTeacherClassSetup(teacher, 100L, 10L);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            when(userService.getByIdOrThrow(50L)).thenReturn(student);
            when(passwordEncoder.encode("654321")).thenReturn("encoded654321");

            service.resetStudentPassword(teacher, 10L, 50L, "654321");

            assertEquals("encoded654321", student.getPasswordHash());
            assertEquals(0, student.getLoginFailCount());
            assertNull(student.getLockedUntil());
            verify(userService).updateUser(student);
        }

        @Test
        @DisplayName("非任课教师无权重置密码")
        void notTeacherOfClass_shouldThrow() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            mockIsTeacherOfClass(10L, 100L, 999L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.resetStudentPassword(teacher, 10L, 50L, "newPass123"));
            assertTrue(ex.getMessage().contains("无权操作该班级"));
            verify(userService, never()).updateUser(any());
        }

        @Test
        @DisplayName("学生不在教师管理范围内时抛出异常")
        void notTeacherOfStudent_shouldThrow() {
            ExamUserDetails teacher = buildUser(2L, "teacher1", Role.TEACHER);
            // isTeacherOfClass passes
            mockIsTeacherOfClass(10L, 100L, 2L);

            // isTeacherOfStudent returns false
            mockTeacherClassSetup(teacher, 100L, 10L);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.resetStudentPassword(teacher, 10L, 50L, "newPass123"));
            assertTrue(ex.getMessage().contains("该学生不在您的管理范围内"));
        }

        @Test
        @DisplayName("密码少于6位时抛出异常")
        void shortPassword_shouldThrow() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            // isTeacherOfClass bypassed for SUPER_ADMIN
            // isTeacherOfStudent
            mockTeacherClassSetup(admin, 100L, 10L);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.resetStudentPassword(admin, 10L, 50L, "12345"));
            assertTrue(ex.getMessage().contains("新密码长度不能少于6位"));
        }

        @Test
        @DisplayName("密码为null时抛出异常")
        void nullPassword_shouldThrow() {
            ExamUserDetails admin = buildUser(1L, "admin", Role.SUPER_ADMIN);
            mockTeacherClassSetup(admin, 100L, 10L);
            when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.resetStudentPassword(admin, 10L, 50L, null));
            assertTrue(ex.getMessage().contains("新密码长度不能少于6位"));
        }
    }
}
