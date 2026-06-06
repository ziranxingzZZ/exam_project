package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.notification.EmailService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.FieldEncryptor;
import com.example.backend.security.JwtTokenService;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.dto.*;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExamUserServiceTest {

    @Mock
    private ExamUserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private LoginLogService loginLogService;

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private FieldEncryptor fieldEncryptor;

    @Mock
    private EmailService emailService;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private ExamUserService examUserService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(examUserService, "fromEmail", "test@test.com");
    }

    // ════════════════════════════════════════════════════════════════════
    //  辅助方法
    // ════════════════════════════════════════════════════════════════════

    private ExamUser buildUser(Long id, String username, Role role) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash("encodedPassword");
        user.setRole(role);
        user.setEnabled(1);
        user.setRealName("测试用户");
        user.setEmail("encrypted@test.com");
        user.setLoginFailCount(0);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        return user;
    }

    private HttpServletRequest mockRequest(String ip, String userAgent) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        lenient().when(request.getHeader("X-Forwarded-For")).thenReturn(ip);
        lenient().when(request.getHeader("User-Agent")).thenReturn(userAgent);
        lenient().when(request.getRemoteAddr()).thenReturn(ip != null ? ip : "127.0.0.1");
        return request;
    }

    // ════════════════════════════════════════════════════════════════════
    //  register() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("register()")
    class RegisterTests {

        @Test
        @DisplayName("应成功注册用户，默认角色为STUDENT")
        void shouldRegisterWithDefaultRole() {
            RegisterRequest request = new RegisterRequest("newuser", "Pass123", null, null, null, null);
            when(passwordEncoder.encode("Pass123")).thenReturn("encodedPass");
            when(userMapper.insert(any(ExamUser.class))).thenReturn(1);

            UserResponse response = examUserService.register(request);

            assertNotNull(response);
            assertEquals("newuser", response.username());
            assertEquals(Role.STUDENT, response.role());
            verify(passwordEncoder).encode("Pass123");
            verify(userMapper).insert(any(ExamUser.class));
        }

        @Test
        @DisplayName("自注册不允许非STUDENT角色")
        void shouldRejectNonStudentRoleOnRegister() {
            RegisterRequest request = new RegisterRequest("teacher1", "Pass123", "张老师", null, null, "TEACHER");

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.register(request));
            assertTrue(ex.getMessage().contains("自注册仅允许学生角色"));
        }

        @Test
        @DisplayName("角色无效时应抛出异常")
        void shouldThrowWhenRoleIsInvalid() {
            RegisterRequest request = new RegisterRequest("user1", "Pass123", null, null, null, "INVALID_ROLE");

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.register(request));
            assertTrue(ex.getMessage().contains("自注册仅允许学生角色") || ex.getMessage().contains("不支持") || ex.getMessage().contains("无效"));
        }

        @Test
        @DisplayName("用户名已存在时应抛出异常")
        void shouldThrowWhenUsernameExists() {
            RegisterRequest request = new RegisterRequest("existing", "Pass123", null, null, null, null);
            when(passwordEncoder.encode("Pass123")).thenReturn("encodedPass");
            when(userMapper.insert(any(ExamUser.class))).thenThrow(new DuplicateKeyException("duplicate"));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.register(request));
            assertEquals("用户名已存在", ex.getMessage());
        }

        @Test
        @DisplayName("应加密邮箱字段")
        void shouldEncryptEmail() {
            RegisterRequest request = new RegisterRequest("user1", "Pass123", null, null, "test@example.com", null);
            when(passwordEncoder.encode("Pass123")).thenReturn("encodedPass");
            when(fieldEncryptor.encrypt("test@example.com")).thenReturn("ENC:encrypted");
            when(userMapper.insert(any(ExamUser.class))).thenReturn(1);

            UserResponse response = examUserService.register(request);

            verify(fieldEncryptor).encrypt("test@example.com");
        }

        @Test
        @DisplayName("realName为空时应使用username")
        void shouldUseUsernameWhenRealNameIsNull() {
            RegisterRequest request = new RegisterRequest("myuser", "Pass123", null, null, null, null);
            when(passwordEncoder.encode("Pass123")).thenReturn("encodedPass");
            when(userMapper.insert(any(ExamUser.class))).thenReturn(1);

            UserResponse response = examUserService.register(request);

            assertEquals("myuser", response.realName());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  login() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("login()")
    class LoginTests {

        @Test
        @DisplayName("应成功登录并返回token")
        void shouldLoginSuccessfully() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            HttpServletRequest request = mockRequest("192.168.1.1", "Chrome");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(passwordEncoder.matches("Pass123", "encodedPassword")).thenReturn(true);
            when(loginLogService.isNewDevice(1L, "192.168.1.1")).thenReturn(false);
            when(jwtTokenService.createToken(1L, "testuser", Role.STUDENT)).thenReturn("jwt-token");

            LoginResponse response = examUserService.login(new LoginRequest("testuser", "Pass123"), request);

            assertNotNull(response);
            assertEquals("jwt-token", response.token());
            assertEquals("testuser", response.user().username());
            verify(loginLogService).logLoginSuccess(eq(1L), eq("testuser"), eq("192.168.1.1"), eq("Chrome"), isNull());
            verify(userMapper).updateById(any(ExamUser.class));
        }

        @Test
        @DisplayName("用户不存在时应抛出异常")
        void shouldThrowWhenUserNotFound() {
            HttpServletRequest request = mockRequest("192.168.1.1", "Chrome");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.login(new LoginRequest("nouser", "Pass123"), request));
            assertEquals("用户名或密码错误", ex.getMessage());
            verify(loginLogService).logLoginFailure(eq("nouser"), eq("192.168.1.1"), eq("Chrome"), eq("用户不存在"));
        }

        @Test
        @DisplayName("账户被禁用时应抛出异常")
        void shouldThrowWhenAccountDisabled() {
            ExamUser user = buildUser(1L, "disabled", Role.STUDENT);
            user.setEnabled(0);
            HttpServletRequest request = mockRequest("192.168.1.1", "Chrome");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.login(new LoginRequest("disabled", "Pass123"), request));
            assertEquals("账户已被禁用，请联系管理员", ex.getMessage());
            verify(loginLogService).logLoginFailure(eq("disabled"), eq("192.168.1.1"), eq("Chrome"), eq("账户已被禁用"));
        }

        @Test
        @DisplayName("账户被锁定时应抛出异常")
        void shouldThrowWhenAccountLocked() {
            ExamUser user = buildUser(1L, "locked", Role.STUDENT);
            user.setLockedUntil(LocalDateTime.now().plusMinutes(30));
            HttpServletRequest request = mockRequest("192.168.1.1", "Chrome");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.login(new LoginRequest("locked", "Pass123"), request));
            assertTrue(ex.getMessage().contains("临时锁定"));
            verify(loginLogService).logLoginFailure(eq("locked"), eq("192.168.1.1"), eq("Chrome"), eq("账户已被锁定"));
        }

        @Test
        @DisplayName("密码错误时应递增失败计数")
        void shouldIncrementFailCountOnWrongPassword() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            user.setLoginFailCount(2);
            HttpServletRequest request = mockRequest("192.168.1.1", "Chrome");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(passwordEncoder.matches("WrongPass", "encodedPassword")).thenReturn(false);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.login(new LoginRequest("testuser", "WrongPass"), request));
            assertEquals("用户名或密码错误", ex.getMessage());
            verify(userMapper).updateById(argThat(u -> u.getLoginFailCount() == 3));
        }

        @Test
        @DisplayName("失败次数达到5次时应锁定账户30分钟")
        void shouldLockAccountAfterFiveFailures() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            user.setLoginFailCount(4);
            HttpServletRequest request = mockRequest("192.168.1.1", "Chrome");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(passwordEncoder.matches("WrongPass", "encodedPassword")).thenReturn(false);

            assertThrows(IllegalArgumentException.class,
                    () -> examUserService.login(new LoginRequest("testuser", "WrongPass"), request));

            verify(userMapper).updateById(argThat(u ->
                    u.getLoginFailCount() == 5 && u.getLockedUntil() != null
            ));
        }

        @Test
        @DisplayName("登录成功时应重置失败计数和锁定时间")
        void shouldResetFailCountOnSuccess() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            user.setLoginFailCount(3);
            HttpServletRequest request = mockRequest("192.168.1.1", "Chrome");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(passwordEncoder.matches("Pass123", "encodedPassword")).thenReturn(true);
            when(loginLogService.isNewDevice(1L, "192.168.1.1")).thenReturn(false);
            when(jwtTokenService.createToken(1L, "testuser", Role.STUDENT)).thenReturn("token");

            examUserService.login(new LoginRequest("testuser", "Pass123"), request);

            verify(userMapper).updateById(argThat(u ->
                    u.getLoginFailCount() == 0 && u.getLockedUntil() == null
            ));
        }

        @Test
        @DisplayName("新设备登录时应发送提醒邮件")
        void shouldSendNewDeviceAlert() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            HttpServletRequest request = mockRequest("10.0.0.1", "Firefox");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(passwordEncoder.matches("Pass123", "encodedPassword")).thenReturn(true);
            when(loginLogService.isNewDevice(1L, "10.0.0.1")).thenReturn(true);
            when(fieldEncryptor.decrypt("encrypted@test.com")).thenReturn("real@test.com");
            when(jwtTokenService.createToken(1L, "testuser", Role.STUDENT)).thenReturn("token");

            examUserService.login(new LoginRequest("testuser", "Pass123"), request);

            verify(emailService).sendNewDeviceLoginEmail("real@test.com", "测试用户", "10.0.0.1", "Firefox");
        }

        @Test
        @DisplayName("锁定已过期时应允许登录")
        void shouldAllowLoginWhenLockExpired() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            user.setLockedUntil(LocalDateTime.now().minusMinutes(5));
            HttpServletRequest request = mockRequest("192.168.1.1", "Chrome");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(passwordEncoder.matches("Pass123", "encodedPassword")).thenReturn(true);
            when(loginLogService.isNewDevice(1L, "192.168.1.1")).thenReturn(false);
            when(jwtTokenService.createToken(1L, "testuser", Role.STUDENT)).thenReturn("token");

            LoginResponse response = examUserService.login(new LoginRequest("testuser", "Pass123"), request);

            assertNotNull(response);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getByIdOrThrow() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getByIdOrThrow()")
    class GetByIdOrThrowTests {

        @Test
        @DisplayName("应返回存在的用户")
        void shouldReturnExistingUser() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            when(userMapper.selectById(1L)).thenReturn(user);

            ExamUser result = examUserService.getByIdOrThrow(1L);

            assertNotNull(result);
            assertEquals("testuser", result.getUsername());
        }

        @Test
        @DisplayName("用户不存在时应抛出异常")
        void shouldThrowWhenUserNotFound() {
            when(userMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.getByIdOrThrow(999L));
            assertEquals("用户不存在", ex.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getByUsername() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getByUsername()")
    class GetByUsernameTests {

        @Test
        @DisplayName("应返回存在的用户")
        void shouldReturnExistingUser() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);

            ExamUser result = examUserService.getByUsername("testuser");

            assertNotNull(result);
            assertEquals("testuser", result.getUsername());
        }

        @Test
        @DisplayName("用户不存在时应抛出异常")
        void shouldThrowWhenUserNotFound() {
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.getByUsername("nouser"));
            assertEquals("用户不存在", ex.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  updateMe() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("updateMe()")
    class UpdateMeTests {

        @Test
        @DisplayName("应正确更新基本信息")
        void shouldUpdateBasicInfo() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            when(userMapper.selectById(1L)).thenReturn(user);
            when(userMapper.updateById(any(ExamUser.class))).thenReturn(1);

            UserResponse response = examUserService.updateMe(1L,
                    new UpdateMeRequest("新名字", "S001", "new@test.com", null, null, null, null));

            assertEquals("新名字", response.realName());
            verify(fieldEncryptor).encrypt("new@test.com");
            verify(userMapper).updateById(any(ExamUser.class));
        }

        @Test
        @DisplayName("修改密码时需要提供旧密码")
        void shouldRequireOldPasswordForChange() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            when(userMapper.selectById(1L)).thenReturn(user);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.updateMe(1L,
                            new UpdateMeRequest(null, null, null, null, null, null, "NewPass123")));
            assertEquals("修改密码需要提供旧密码", ex.getMessage());
        }

        @Test
        @DisplayName("旧密码不正确时应抛出异常")
        void shouldThrowWhenOldPasswordIncorrect() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            when(userMapper.selectById(1L)).thenReturn(user);
            when(passwordEncoder.matches("WrongOld", "encodedPassword")).thenReturn(false);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.updateMe(1L,
                            new UpdateMeRequest(null, null, null, null, null, "WrongOld", "NewPass123")));
            assertEquals("旧密码不正确", ex.getMessage());
        }

        @Test
        @DisplayName("应正确修改密码")
        void shouldChangePasswordSuccessfully() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            when(userMapper.selectById(1L)).thenReturn(user);
            when(passwordEncoder.matches("OldPass123", "encodedPassword")).thenReturn(true);
            when(passwordEncoder.encode("NewPass123")).thenReturn("newEncodedPass");
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(userMapper.updateById(any(ExamUser.class))).thenReturn(1);

            examUserService.updateMe(1L,
                    new UpdateMeRequest(null, null, null, null, null, "OldPass123", "NewPass123"));

            verify(passwordEncoder).encode("NewPass123");
            verify(userMapper).updateById(argThat(u -> "newEncodedPass".equals(u.getPasswordHash())));
        }

        @Test
        @DisplayName("newPassword为空白时不应修改密码")
        void shouldNotChangePasswordWhenNewPasswordIsBlank() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            when(userMapper.selectById(1L)).thenReturn(user);
            when(userMapper.updateById(any(ExamUser.class))).thenReturn(1);

            examUserService.updateMe(1L,
                    new UpdateMeRequest(null, null, null, null, null, "oldPass", "   "));

            verify(passwordEncoder, never()).encode(anyString());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  changeRole() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("changeRole()")
    class ChangeRoleTests {

        @Test
        @DisplayName("应正确修改角色")
        void shouldChangeRole() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            when(userMapper.selectById(1L)).thenReturn(user);
            when(userMapper.updateById(any(ExamUser.class))).thenReturn(1);

            UserResponse response = examUserService.changeRole(1L, new ChangeRoleRequest("TEACHER"));

            assertEquals(Role.TEACHER, response.role());
        }

        @Test
        @DisplayName("无效角色时应抛出异常")
        void shouldThrowWhenRoleIsInvalid() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            when(userMapper.selectById(1L)).thenReturn(user);

            assertThrows(IllegalArgumentException.class,
                    () -> examUserService.changeRole(1L, new ChangeRoleRequest("INVALID")));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  deleteUser() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("deleteUser()")
    class DeleteUserTests {

        @Test
        @DisplayName("应成功删除普通用户")
        void shouldDeleteNormalUser() {
            ExamUser user = buildUser(2L, "student1", Role.STUDENT);
            when(userMapper.selectById(2L)).thenReturn(user);

            examUserService.deleteUser(2L);

            // 软删除：设置enabled=0，而非硬删除
            assertEquals(0, user.getEnabled());
            verify(userMapper).updateById(user);
            verify(userMapper, never()).deleteById(anyLong());
        }

        @Test
        @DisplayName("不能删除超级管理员")
        void shouldNotDeleteSuperAdmin() {
            ExamUser user = buildUser(1L, "admin", Role.SUPER_ADMIN);
            when(userMapper.selectById(1L)).thenReturn(user);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.deleteUser(1L));
            assertEquals("不能删除超级管理员账户", ex.getMessage());
            verify(userMapper, never()).updateById(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  searchUsers() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("searchUsers()")
    class SearchUsersTests {

        @Test
        @DisplayName("TEACHER角色应能搜索用户")
        void shouldAllowTeacherToSearch() {
            ExamUserDetails userDetails = new ExamUserDetails(1L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
            ExamUser user1 = buildUser(2L, "student1", Role.STUDENT);
            when(userMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(user1));

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(userDetails);

                List<UserResponse> result = examUserService.searchUsers("student");

                assertNotNull(result);
                assertEquals(1, result.size());
            }
        }

        @Test
        @DisplayName("SUPER_ADMIN角色应能搜索用户")
        void shouldAllowSuperAdminToSearch() {
            ExamUserDetails userDetails = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
            when(userMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(userDetails);

                List<UserResponse> result = examUserService.searchUsers("keyword");

                assertNotNull(result);
            }
        }

        @Test
        @DisplayName("STUDENT角色搜索时应抛出异常")
        void shouldDenyStudentToSearch() {
            ExamUserDetails userDetails = new ExamUserDetails(1L, "student", "hash", Role.STUDENT, 1, null, List.of());

            try (MockedStatic<SecurityUtil> mockedStatic = mockStatic(SecurityUtil.class)) {
                mockedStatic.when(SecurityUtil::currentUserOrThrow).thenReturn(userDetails);

                IllegalStateException ex = assertThrows(IllegalStateException.class,
                        () -> examUserService.searchUsers("keyword"));
                assertEquals("无权搜索用户", ex.getMessage());
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  sendPasswordResetCode() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("sendPasswordResetCode()")
    class SendPasswordResetCodeTests {

        @Test
        @DisplayName("应成功发送验证码")
        void shouldSendResetCode() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            user.setEmail("ENC:encrypted");
            ForgotPasswordRequest request = new ForgotPasswordRequest("testuser", "real@test.com");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:rate:testuser")).thenReturn(null);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(fieldEncryptor.decrypt("ENC:encrypted")).thenReturn("real@test.com");
            when(emailService.isEmailConfigured()).thenReturn(true);
            when(emailService.isEmailEnabled()).thenReturn(true);

            examUserService.sendPasswordResetCode(request);

            verify(valueOperations).set(eq("password:reset:testuser"), anyString(), eq(10L), eq(TimeUnit.MINUTES));
            verify(valueOperations).set(eq("password:reset:rate:testuser"), eq("1"), eq(1L), eq(TimeUnit.HOURS));
            verify(emailService).sendVerificationCodeEmail(eq("real@test.com"), eq("测试用户"), anyString(), eq(10));
        }

        @Test
        @DisplayName("请求频率超过限制时应静默返回")
        void shouldReturnSilentlyWhenRateLimited() {
            ForgotPasswordRequest request = new ForgotPasswordRequest("testuser", "test@test.com");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:rate:testuser")).thenReturn("5");

            examUserService.sendPasswordResetCode(request);

            verify(userMapper, never()).selectOne(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("用户不存在时应静默返回")
        void shouldReturnSilentlyWhenUserNotFound() {
            ForgotPasswordRequest request = new ForgotPasswordRequest("nouser", "test@test.com");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:rate:nouser")).thenReturn(null);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            examUserService.sendPasswordResetCode(request);

            verify(valueOperations, never()).set(startsWith("password:reset:nouser"), anyString(), anyLong(), any());
        }

        @Test
        @DisplayName("邮箱不匹配时应静默返回")
        void shouldReturnSilentlyWhenEmailNotMatch() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            user.setEmail("ENC:encrypted");
            ForgotPasswordRequest request = new ForgotPasswordRequest("testuser", "wrong@test.com");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:rate:testuser")).thenReturn(null);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(fieldEncryptor.decrypt("ENC:encrypted")).thenReturn("real@test.com");

            examUserService.sendPasswordResetCode(request);

            verify(valueOperations, never()).set(eq("password:reset:testuser"), anyString(), anyLong(), any());
        }

        @Test
        @DisplayName("邮件未配置时不应发送邮件")
        void shouldNotSendEmailWhenNotConfigured() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            user.setEmail("ENC:encrypted");
            ForgotPasswordRequest request = new ForgotPasswordRequest("testuser", "real@test.com");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:rate:testuser")).thenReturn(null);
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(fieldEncryptor.decrypt("ENC:encrypted")).thenReturn("real@test.com");
            when(emailService.isEmailConfigured()).thenReturn(false);

            examUserService.sendPasswordResetCode(request);

            verify(emailService, never()).sendVerificationCodeEmail(anyString(), anyString(), anyString(), anyInt());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  resetPassword() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("resetPassword()")
    class ResetPasswordTests {

        @Test
        @DisplayName("应成功重置密码")
        void shouldResetPasswordSuccessfully() {
            ExamUser user = buildUser(1L, "testuser", Role.STUDENT);
            ResetPasswordRequest request = new ResetPasswordRequest("testuser", "123456", "NewPass123");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:attempts:testuser")).thenReturn(null);
            when(valueOperations.get("password:reset:testuser")).thenReturn("123456");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(user);
            when(passwordEncoder.encode("NewPass123")).thenReturn("newEncodedPass");

            examUserService.resetPassword(request);

            verify(passwordEncoder).encode("NewPass123");
            verify(userMapper).updateById(any(ExamUser.class));
            verify(redisTemplate).delete("password:reset:testuser");
            verify(redisTemplate).delete("password:reset:attempts:testuser");
        }

        @Test
        @DisplayName("验证码尝试次数过多时应抛出异常")
        void shouldThrowWhenTooManyAttempts() {
            ResetPasswordRequest request = new ResetPasswordRequest("testuser", "123456", "NewPass123");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:attempts:testuser")).thenReturn("5");

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.resetPassword(request));
            assertTrue(ex.getMessage().contains("尝试次数过多"));
        }

        @Test
        @DisplayName("验证码无效时应抛出异常并递增尝试次数")
        void shouldThrowWhenCodeInvalid() {
            ResetPasswordRequest request = new ResetPasswordRequest("testuser", "wrong", "NewPass123");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:attempts:testuser")).thenReturn("2");
            when(valueOperations.get("password:reset:testuser")).thenReturn("123456");

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.resetPassword(request));
            assertTrue(ex.getMessage().contains("验证码无效或已过期"));
            verify(valueOperations).set(eq("password:reset:attempts:testuser"), eq("3"), eq(10L), eq(TimeUnit.MINUTES));
        }

        @Test
        @DisplayName("验证码已过期时应抛出异常")
        void shouldThrowWhenCodeExpired() {
            ResetPasswordRequest request = new ResetPasswordRequest("testuser", "123456", "NewPass123");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:attempts:testuser")).thenReturn(null);
            when(valueOperations.get("password:reset:testuser")).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.resetPassword(request));
            assertTrue(ex.getMessage().contains("验证码无效或已过期"));
        }

        @Test
        @DisplayName("重置密码时用户不存在应抛出异常")
        void shouldThrowWhenUserNotFoundDuringReset() {
            ResetPasswordRequest request = new ResetPasswordRequest("nouser", "123456", "NewPass123");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("password:reset:attempts:nouser")).thenReturn(null);
            when(valueOperations.get("password:reset:nouser")).thenReturn("123456");
            when(userMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> examUserService.resetPassword(request));
            assertEquals("用户不存在", ex.getMessage());
        }
    }
}
