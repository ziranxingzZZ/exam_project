package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.security.JwtTokenService;
import com.example.backend.security.TokenBlacklistService;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.Role;
import com.example.backend.user.dto.*;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private ExamUserService userService;

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private HttpServletRequest httpServletRequest;

    private AuthController authController;

    @BeforeEach
    void setUp() {
        authController = new AuthController(userService, tokenBlacklistService, jwtTokenService);
    }

    // ==================== 注册接口 ====================

    @Nested
    @DisplayName("注册接口 - POST /api/auth/register")
    class RegisterTests {

        @Test
        @DisplayName("正常注册 - 返回成功及用户信息")
        void register_happyPath_returnsSuccess() {
            RegisterRequest request = new RegisterRequest("testuser", "abc123", "张三", "2024001", "test@example.com", "STUDENT");
            UserResponse userResponse = new UserResponse(1L, "testuser", Role.STUDENT, "张三", "2024001", "test@example.com", null, null, 1);

            when(userService.register(request)).thenReturn(userResponse);

            Result<UserResponse> result = authController.register(request);

            assertTrue(result.isSuccess());
            assertEquals(200, result.getCode());
            assertEquals("注册成功", result.getMessage());
            assertNotNull(result.getData());
            assertEquals("testuser", result.getData().username());
            assertEquals(Role.STUDENT, result.getData().role());
            verify(userService).register(request);
        }

        @Test
        @DisplayName("注册失败 - 用户名已存在")
        void register_duplicateUsername_returnsError() {
            RegisterRequest request = new RegisterRequest("existuser", "abc123", "张三", null, null, null);

            when(userService.register(request)).thenThrow(new IllegalArgumentException("用户名已存在"));

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> authController.register(request));
            assertEquals("用户名已存在", exception.getMessage());
        }

        @Test
        @DisplayName("注册失败 - 无效角色类型")
        void register_invalidRole_returnsError() {
            RegisterRequest request = new RegisterRequest("newuser", "abc123", null, null, null, "INVALID_ROLE");

            when(userService.register(request)).thenThrow(new IllegalArgumentException("无效的角色类型，仅支持: STUDENT, TEACHER"));

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> authController.register(request));
            assertEquals("无效的角色类型，仅支持: STUDENT, TEACHER", exception.getMessage());
        }
    }

    // ==================== 登录接口 ====================

    @Nested
    @DisplayName("登录接口 - POST /api/auth/login")
    class LoginTests {

        @Test
        @DisplayName("正常登录 - 返回token和用户信息")
        void login_happyPath_returnsTokenAndUser() {
            LoginRequest request = new LoginRequest("testuser", "abc123");
            UserResponse userResponse = new UserResponse(1L, "testuser", Role.STUDENT, "张三", "2024001", "test@example.com", null, null, 1);
            LoginResponse loginResponse = new LoginResponse("jwt-token-xxx", userResponse);

            when(userService.login(request, httpServletRequest)).thenReturn(loginResponse);

            Result<LoginResponse> result = authController.login(request, httpServletRequest);

            assertTrue(result.isSuccess());
            assertEquals(200, result.getCode());
            assertEquals("登录成功", result.getMessage());
            assertNotNull(result.getData());
            assertEquals("jwt-token-xxx", result.getData().token());
            assertEquals("testuser", result.getData().user().username());
            verify(userService).login(request, httpServletRequest);
        }

        @Test
        @DisplayName("登录失败 - 用户名或密码错误")
        void login_wrongCredentials_returnsError() {
            LoginRequest request = new LoginRequest("testuser", "wrongpwd");

            when(userService.login(request, httpServletRequest))
                    .thenThrow(new IllegalArgumentException("用户名或密码错误"));

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> authController.login(request, httpServletRequest));
            assertEquals("用户名或密码错误", exception.getMessage());
        }

        @Test
        @DisplayName("登录失败 - 账户已被禁用")
        void login_disabledAccount_returnsError() {
            LoginRequest request = new LoginRequest("disableduser", "abc123");

            when(userService.login(request, httpServletRequest))
                    .thenThrow(new IllegalArgumentException("账户已被禁用，请联系管理员"));

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> authController.login(request, httpServletRequest));
            assertEquals("账户已被禁用，请联系管理员", exception.getMessage());
        }

        @Test
        @DisplayName("登录失败 - 账户已被锁定")
        void login_lockedAccount_returnsError() {
            LoginRequest request = new LoginRequest("lockeduser", "abc123");

            when(userService.login(request, httpServletRequest))
                    .thenThrow(new IllegalArgumentException("登录失败次数过多，账户已被临时锁定，请稍后再试"));

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> authController.login(request, httpServletRequest));
            assertEquals("登录失败次数过多，账户已被临时锁定，请稍后再试", exception.getMessage());
        }
    }

    // ==================== 忘记密码接口 ====================

    @Nested
    @DisplayName("忘记密码接口 - POST /api/auth/forgot-password")
    class ForgotPasswordTests {

        @Test
        @DisplayName("正常请求 - 返回成功提示")
        void forgotPassword_happyPath_returnsSuccess() {
            ForgotPasswordRequest request = new ForgotPasswordRequest("testuser", "test@example.com");

            doNothing().when(userService).sendPasswordResetCode(request);

            Result<Void> result = authController.forgotPassword(request);

            assertTrue(result.isSuccess());
            assertEquals(200, result.getCode());
            assertEquals("如果用户名存在，验证码已发送到注册邮箱", result.getMessage());
            assertNull(result.getData());
            verify(userService).sendPasswordResetCode(request);
        }

        @Test
        @DisplayName("用户不存在时 - 仍返回相同提示（防止用户枚举）")
        void forgotPassword_userNotExist_returnsSameMessage() {
            ForgotPasswordRequest request = new ForgotPasswordRequest("nonexistent", "no@example.com");

            // sendPasswordResetCode 对不存在的用户静默返回，不抛异常
            doNothing().when(userService).sendPasswordResetCode(request);

            Result<Void> result = authController.forgotPassword(request);

            assertTrue(result.isSuccess());
            assertEquals("如果用户名存在，验证码已发送到注册邮箱", result.getMessage());
            verify(userService).sendPasswordResetCode(request);
        }
    }

    // ==================== 重置密码接口 ====================

    @Nested
    @DisplayName("重置密码接口 - POST /api/auth/reset-password")
    class ResetPasswordTests {

        @Test
        @DisplayName("正常重置密码 - 返回成功")
        void resetPassword_happyPath_returnsSuccess() {
            ResetPasswordRequest request = new ResetPasswordRequest("testuser", "123456", "newpass123");

            doNothing().when(userService).resetPassword(request);

            Result<Void> result = authController.resetPassword(request);

            assertTrue(result.isSuccess());
            assertEquals(200, result.getCode());
            assertEquals("密码重置成功", result.getMessage());
            assertNull(result.getData());
            verify(userService).resetPassword(request);
        }

        @Test
        @DisplayName("重置失败 - 验证码无效或已过期")
        void resetPassword_invalidCode_returnsError() {
            ResetPasswordRequest request = new ResetPasswordRequest("testuser", "wrongcode", "newpass123");

            doThrow(new IllegalArgumentException("验证码无效或已过期")).when(userService).resetPassword(request);

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> authController.resetPassword(request));
            assertEquals("验证码无效或已过期", exception.getMessage());
        }

        @Test
        @DisplayName("重置失败 - 验证码尝试次数过多")
        void resetPassword_tooManyAttempts_returnsError() {
            ResetPasswordRequest request = new ResetPasswordRequest("testuser", "123456", "newpass123");

            doThrow(new IllegalArgumentException("验证码尝试次数过多，请重新获取验证码")).when(userService).resetPassword(request);

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> authController.resetPassword(request));
            assertEquals("验证码尝试次数过多，请重新获取验证码", exception.getMessage());
        }

        @Test
        @DisplayName("重置失败 - 用户不存在")
        void resetPassword_userNotExist_returnsError() {
            ResetPasswordRequest request = new ResetPasswordRequest("ghost", "123456", "newpass123");

            doThrow(new IllegalArgumentException("用户不存在")).when(userService).resetPassword(request);

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> authController.resetPassword(request));
            assertEquals("用户不存在", exception.getMessage());
        }
    }

    // ==================== 登出接口 ====================

    @Nested
    @DisplayName("登出接口 - POST /api/auth/logout")
    class LogoutTests {

        @Test
        @DisplayName("正常登出 - token加入黑名单")
        void logout_happyPath_blacklistsToken() {
            String token = "valid.jwt.token";
            when(httpServletRequest.getHeader("Authorization")).thenReturn("Bearer " + token);

            Claims claims = mock(Claims.class);
            Date expiration = new Date(System.currentTimeMillis() + 3600_000); // 1小时后过期
            when(claims.getExpiration()).thenReturn(expiration);
            when(jwtTokenService.parseClaims(token)).thenReturn(claims);

            Result<Void> result = authController.logout(httpServletRequest);

            assertTrue(result.isSuccess());
            assertEquals(200, result.getCode());
            assertEquals("登出成功", result.getMessage());
            assertNull(result.getData());
            verify(tokenBlacklistService).blacklistToken(eq(token), anyLong());
        }

        @Test
        @DisplayName("登出失败 - 未提供Authorization头")
        void logout_noAuthHeader_returnsError() {
            when(httpServletRequest.getHeader("Authorization")).thenReturn(null);

            Result<Void> result = authController.logout(httpServletRequest);

            assertFalse(result.isSuccess());
            assertEquals(400, result.getCode());
            assertEquals("未提供有效的认证信息", result.getMessage());
            verify(tokenBlacklistService, never()).blacklistToken(anyString(), anyLong());
        }

        @Test
        @DisplayName("登出失败 - Authorization头格式不正确（无Bearer前缀）")
        void logout_invalidAuthFormat_returnsError() {
            when(httpServletRequest.getHeader("Authorization")).thenReturn("Basic abc123");

            Result<Void> result = authController.logout(httpServletRequest);

            assertFalse(result.isSuccess());
            assertEquals(400, result.getCode());
            assertEquals("未提供有效的认证信息", result.getMessage());
            verify(tokenBlacklistService, never()).blacklistToken(anyString(), anyLong());
        }

        @Test
        @DisplayName("登出失败 - Authorization头为空Bearer后无token")
        void logout_bearerWithEmptyToken_throwsException() {
            when(httpServletRequest.getHeader("Authorization")).thenReturn("Bearer ");

            // Bearer 后为空字符串，substring(7)得到空字符串，parseClaims会抛异常
            when(jwtTokenService.parseClaims("")).thenThrow(new RuntimeException("Invalid token"));

            assertThrows(RuntimeException.class, () -> authController.logout(httpServletRequest));
        }
    }
}
