package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.Role;
import com.example.backend.user.dto.UpdateMeRequest;
import com.example.backend.user.dto.UserResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private ExamUserService userService;

    private UserController userController;

    private ExamUserDetails studentDetails;
    private ExamUserDetails teacherDetails;
    private ExamUserDetails adminDetails;

    @BeforeEach
    void setUp() {
        userController = new UserController(userService, null, null, null, null, null);

        studentDetails = new ExamUserDetails(1L, "student1", "hash", Role.STUDENT, 1, null, List.of());
        teacherDetails = new ExamUserDetails(2L, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminDetails = new ExamUserDetails(3L, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
    }

    // ==================== 获取当前用户信息 ====================

    @Nested
    @DisplayName("获取当前用户信息 - GET /api/users/me")
    class MeTests {

        @Test
        @DisplayName("正常获取 - 学生用户获取自己的信息")
        void me_studentUser_returnsUserInfo() {
            UserResponse userResponse = new UserResponse(1L, "student1", Role.STUDENT, "张三", "2024001", "stu@test.com", null, null, 1);
            when(userService.getMe(1L)).thenReturn(userResponse);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                Result<UserResponse> result = userController.me();

                assertTrue(result.isSuccess());
                assertEquals(200, result.getCode());
                assertNotNull(result.getData());
                assertEquals(1L, result.getData().id());
                assertEquals("student1", result.getData().username());
                assertEquals(Role.STUDENT, result.getData().role());
                assertEquals("张三", result.getData().realName());
                verify(userService).getMe(1L);
            }
        }

        @Test
        @DisplayName("正常获取 - 教师用户获取自己的信息")
        void me_teacherUser_returnsUserInfo() {
            UserResponse userResponse = new UserResponse(2L, "teacher1", Role.TEACHER, "李老师", null, "tch@test.com", null, null, 1);
            when(userService.getMe(2L)).thenReturn(userResponse);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);

                Result<UserResponse> result = userController.me();

                assertTrue(result.isSuccess());
                assertEquals(2L, result.getData().id());
                assertEquals(Role.TEACHER, result.getData().role());
                verify(userService).getMe(2L);
            }
        }

        @Test
        @DisplayName("正常获取 - 管理员获取自己的信息")
        void me_adminUser_returnsUserInfo() {
            UserResponse userResponse = new UserResponse(3L, "admin1", Role.SUPER_ADMIN, "管理员", null, "admin@test.com", null, null, 1);
            when(userService.getMe(3L)).thenReturn(userResponse);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);

                Result<UserResponse> result = userController.me();

                assertTrue(result.isSuccess());
                assertEquals(3L, result.getData().id());
                assertEquals(Role.SUPER_ADMIN, result.getData().role());
                verify(userService).getMe(3L);
            }
        }

        @Test
        @DisplayName("未登录 - 抛出IllegalStateException")
        void me_notLoggedIn_throwsException() {
            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow)
                        .thenThrow(new IllegalStateException("未登录"));

                IllegalStateException exception = assertThrows(IllegalStateException.class,
                        () -> userController.me());
                assertEquals("未登录", exception.getMessage());
                verify(userService, never()).getMe(anyLong());
            }
        }

        @Test
        @DisplayName("用户不存在 - 服务层抛出异常")
        void me_userNotFound_throwsException() {
            when(userService.getMe(1L)).thenThrow(new IllegalArgumentException("用户不存在"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> userController.me());
                assertEquals("用户不存在", exception.getMessage());
            }
        }
    }

    // ==================== 更新当前用户信息 ====================

    @Nested
    @DisplayName("更新当前用户信息 - PUT /api/users/me")
    class UpdateMeTests {

        @Test
        @DisplayName("正常更新 - 修改真实姓名")
        void updateMe_updateRealName_returnsUpdatedUser() {
            UpdateMeRequest request = new UpdateMeRequest("新名字", null, null, null, null, null, null);
            UserResponse updatedResponse = new UserResponse(1L, "student1", Role.STUDENT, "新名字", "2024001", "stu@test.com", null, null, 1);
            when(userService.updateMe(1L, request)).thenReturn(updatedResponse);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                Result<UserResponse> result = userController.updateMe(request);

                assertTrue(result.isSuccess());
                assertEquals(200, result.getCode());
                assertEquals("更新成功", result.getMessage());
                assertEquals("新名字", result.getData().realName());
                verify(userService).updateMe(1L, request);
            }
        }

        @Test
        @DisplayName("正常更新 - 修改邮箱")
        void updateMe_updateEmail_returnsUpdatedUser() {
            UpdateMeRequest request = new UpdateMeRequest(null, null, "new@test.com", null, null, null, null);
            UserResponse updatedResponse = new UserResponse(1L, "student1", Role.STUDENT, "张三", "2024001", "new@test.com", null, null, 1);
            when(userService.updateMe(1L, request)).thenReturn(updatedResponse);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                Result<UserResponse> result = userController.updateMe(request);

                assertTrue(result.isSuccess());
                assertEquals("new@test.com", result.getData().email());
                verify(userService).updateMe(1L, request);
            }
        }

        @Test
        @DisplayName("正常更新 - 修改学号")
        void updateMe_updateStudentNumber_returnsUpdatedUser() {
            UpdateMeRequest request = new UpdateMeRequest(null, "2024999", null, null, null, null, null);
            UserResponse updatedResponse = new UserResponse(1L, "student1", Role.STUDENT, "张三", "2024999", "stu@test.com", null, null, 1);
            when(userService.updateMe(1L, request)).thenReturn(updatedResponse);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                Result<UserResponse> result = userController.updateMe(request);

                assertTrue(result.isSuccess());
                assertEquals("2024999", result.getData().studentNumber());
                verify(userService).updateMe(1L, request);
            }
        }

        @Test
        @DisplayName("正常更新 - 修改密码（提供旧密码和新密码）")
        void updateMe_updatePassword_returnsUpdatedUser() {
            UpdateMeRequest request = new UpdateMeRequest(null, null, null, null, null, "oldPass123", "newPass456");
            UserResponse updatedResponse = new UserResponse(1L, "student1", Role.STUDENT, "张三", "2024001", "stu@test.com", null, null, 1);
            when(userService.updateMe(1L, request)).thenReturn(updatedResponse);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                Result<UserResponse> result = userController.updateMe(request);

                assertTrue(result.isSuccess());
                assertEquals("更新成功", result.getMessage());
                verify(userService).updateMe(1L, request);
            }
        }

        @Test
        @DisplayName("更新失败 - 修改密码时未提供旧密码")
        void updateMe_changePasswordWithoutOldPassword_throwsException() {
            UpdateMeRequest request = new UpdateMeRequest(null, null, null, null, null, null, "newPass456");
            when(userService.updateMe(1L, request))
                    .thenThrow(new IllegalArgumentException("修改密码需要提供旧密码"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> userController.updateMe(request));
                assertEquals("修改密码需要提供旧密码", exception.getMessage());
            }
        }

        @Test
        @DisplayName("更新失败 - 旧密码不正确")
        void updateMe_wrongOldPassword_throwsException() {
            UpdateMeRequest request = new UpdateMeRequest(null, null, null, null, null, "wrongOldPass", "newPass456");
            when(userService.updateMe(1L, request))
                    .thenThrow(new IllegalArgumentException("旧密码不正确"));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> userController.updateMe(request));
                assertEquals("旧密码不正确", exception.getMessage());
            }
        }

        @Test
        @DisplayName("未登录 - 更新时抛出IllegalStateException")
        void updateMe_notLoggedIn_throwsException() {
            UpdateMeRequest request = new UpdateMeRequest("新名字", null, null, null, null, null, null);

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow)
                        .thenThrow(new IllegalStateException("未登录"));

                IllegalStateException exception = assertThrows(IllegalStateException.class,
                        () -> userController.updateMe(request));
                assertEquals("未登录", exception.getMessage());
                verify(userService, never()).updateMe(anyLong(), any());
            }
        }
    }
}
