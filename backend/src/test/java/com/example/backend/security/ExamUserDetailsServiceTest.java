package com.example.backend.security;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.user.ExamUser;
import com.example.backend.user.PermissionService;
import com.example.backend.user.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExamUserDetailsServiceTest {

    @Mock
    private ExamUserMapper userMapper;

    @Mock
    private PermissionService permissionService;

    @InjectMocks
    private ExamUserDetailsService examUserDetailsService;

    private ExamUser buildUser(Long id, String username, String passwordHash, Role role, Integer enabled) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash(passwordHash);
        user.setRole(role);
        user.setEnabled(enabled);
        user.setRealName("测试" + username);
        return user;
    }

    @Nested
    @DisplayName("loadUserByUsername() - 成功加载用户")
    class LoadUserSuccessTests {

        @Test
        @DisplayName("根据用户名成功加载用户并返回UserDetails")
        void loadUserByUsername_userExists_shouldReturnUserDetails() {
            ExamUser user = buildUser(1L, "testuser", "hashedPwd", Role.STUDENT, 1);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(permissionService.getPermissionsForRole("STUDENT")).thenReturn(Set.of("exam:take"));

            UserDetails result = examUserDetailsService.loadUserByUsername("testuser");

            assertNotNull(result);
            assertEquals("testuser", result.getUsername());
            assertEquals("hashedPwd", result.getPassword());
            verify(userMapper).selectOne(any(QueryWrapper.class));
            verify(permissionService).getPermissionsForRole("STUDENT");
        }

        @Test
        @DisplayName("加载的用户包含角色权限")
        void loadUserByUsername_shouldIncludeRoleAuthority() {
            ExamUser user = buildUser(1L, "teacher1", "hash", Role.TEACHER, 1);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(permissionService.getPermissionsForRole("TEACHER")).thenReturn(Set.of());

            UserDetails result = examUserDetailsService.loadUserByUsername("teacher1");

            boolean hasRoleTeacher = result.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .anyMatch(auth -> auth.equals("ROLE_TEACHER"));
            assertTrue(hasRoleTeacher, "应包含 ROLE_TEACHER 角色");
        }

        @Test
        @DisplayName("加载的用户包含具体权限")
        void loadUserByUsername_shouldIncludePermissions() {
            ExamUser user = buildUser(1L, "admin1", "hash", Role.SUPER_ADMIN, 1);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(permissionService.getPermissionsForRole("SUPER_ADMIN"))
                    .thenReturn(Set.of("user:manage", "exam:manage", "question:manage"));

            UserDetails result = examUserDetailsService.loadUserByUsername("admin1");

            List<String> authorities = result.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList();
            assertTrue(authorities.contains("user:manage"), "应包含 user:manage 权限");
            assertTrue(authorities.contains("exam:manage"), "应包含 exam:manage 权限");
            assertTrue(authorities.contains("question:manage"), "应包含 question:manage 权限");
        }
    }

    @Nested
    @DisplayName("loadUserByUsername() - 用户不存在")
    class LoadUserNotFoundTests {

        @Test
        @DisplayName("用户不存在时抛出UsernameNotFoundException")
        void loadUserByUsername_userNotFound_shouldThrow() {
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            UsernameNotFoundException ex = assertThrows(UsernameNotFoundException.class,
                    () -> examUserDetailsService.loadUserByUsername("nonexistent"));

            assertTrue(ex.getMessage().contains("用户不存在"));
            verify(permissionService, never()).getPermissionsForRole(anyString());
        }
    }

    @Nested
    @DisplayName("loadUserByUsername() - 各角色权限加载")
    class PermissionByRoleTests {

        @Test
        @DisplayName("SUPER_ADMIN角色正确加载权限")
        void loadUserByUsername_superAdmin_shouldLoadPermissions() {
            ExamUser user = buildUser(99L, "superadmin", "hash", Role.SUPER_ADMIN, 1);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(permissionService.getPermissionsForRole("SUPER_ADMIN"))
                    .thenReturn(Set.of("user:manage", "exam:manage", "question:manage", "course:manage"));

            UserDetails result = examUserDetailsService.loadUserByUsername("superadmin");

            List<String> authorities = result.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList();
            assertTrue(authorities.contains("ROLE_SUPER_ADMIN"));
            assertTrue(authorities.contains("user:manage"));
            assertTrue(authorities.contains("exam:manage"));
            assertTrue(authorities.contains("question:manage"));
            assertTrue(authorities.contains("course:manage"));
        }

        @Test
        @DisplayName("TEACHER角色正确加载权限")
        void loadUserByUsername_teacher_shouldLoadPermissions() {
            ExamUser user = buildUser(2L, "teacher1", "hash", Role.TEACHER, 1);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(permissionService.getPermissionsForRole("TEACHER"))
                    .thenReturn(Set.of("exam:create", "question:create", "course:view"));

            UserDetails result = examUserDetailsService.loadUserByUsername("teacher1");

            List<String> authorities = result.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList();
            assertTrue(authorities.contains("ROLE_TEACHER"));
            assertTrue(authorities.contains("exam:create"));
            assertTrue(authorities.contains("question:create"));
            assertTrue(authorities.contains("course:view"));
        }

        @Test
        @DisplayName("STUDENT角色正确加载权限")
        void loadUserByUsername_student_shouldLoadPermissions() {
            ExamUser user = buildUser(3L, "student1", "hash", Role.STUDENT, 1);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(permissionService.getPermissionsForRole("STUDENT"))
                    .thenReturn(Set.of("exam:take", "course:view"));

            UserDetails result = examUserDetailsService.loadUserByUsername("student1");

            List<String> authorities = result.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList();
            assertTrue(authorities.contains("ROLE_STUDENT"));
            assertTrue(authorities.contains("exam:take"));
            assertTrue(authorities.contains("course:view"));
        }

        @Test
        @DisplayName("角色无权限时仍能正常加载")
        void loadUserByUsername_noPermissions_shouldStillLoad() {
            ExamUser user = buildUser(4L, "student2", "hash", Role.STUDENT, 1);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(permissionService.getPermissionsForRole("STUDENT")).thenReturn(Set.of());

            UserDetails result = examUserDetailsService.loadUserByUsername("student2");

            assertNotNull(result);
            List<String> authorities = result.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList();
            assertTrue(authorities.contains("ROLE_STUDENT"));
            assertEquals(1, authorities.size(), "无权限时只应有角色权限");
        }
    }
}
