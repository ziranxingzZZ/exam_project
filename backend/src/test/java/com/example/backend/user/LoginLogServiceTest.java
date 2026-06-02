package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.LoginLogMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoginLogServiceTest {

    @Mock
    private LoginLogMapper loginLogMapper;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private LoginLogService loginLogService;

    private static final String LOGIN_FAILURE_KEY = "login:failure:";
    private static final String LOGIN_IP_KEY = "login:last_ip:";

    // ════════════════════════════════════════════════════════════════════
    //  logLoginSuccess() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("logLoginSuccess()")
    class LogLoginSuccessTests {

        @Test
        @DisplayName("应正确插入登录成功日志")
        void shouldInsertLoginLogWithCorrectFields() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(loginLogMapper.insert(any(LoginLog.class))).thenReturn(1);

            loginLogService.logLoginSuccess(1L, "testuser", "192.168.1.1", "Chrome", "北京");

            ArgumentCaptor<LoginLog> captor = ArgumentCaptor.forClass(LoginLog.class);
            verify(loginLogMapper).insert(captor.capture());
            LoginLog log = captor.getValue();
            assertEquals(1L, log.getUserId());
            assertEquals("testuser", log.getUsername());
            assertEquals("192.168.1.1", log.getIpAddress());
            assertEquals("Chrome", log.getUserAgent());
            assertEquals("北京", log.getLocation());
            assertEquals(1, log.getLoginStatus());
            assertNotNull(log.getCreatedAt());
        }

        @Test
        @DisplayName("应清除失败计数缓存")
        void shouldDeleteFailureKeyOnSuccess() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(loginLogMapper.insert(any(LoginLog.class))).thenReturn(1);

            loginLogService.logLoginSuccess(1L, "testuser", "192.168.1.1", "Chrome", "北京");

            verify(redisTemplate).delete(LOGIN_FAILURE_KEY + "testuser");
        }

        @Test
        @DisplayName("应记录用户IP到Redis")
        void shouldRecordIpToRedis() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(loginLogMapper.insert(any(LoginLog.class))).thenReturn(1);

            loginLogService.logLoginSuccess(1L, "testuser", "192.168.1.1", "Chrome", "北京");

            verify(valueOperations).set(LOGIN_IP_KEY + "1", "192.168.1.1", 7, TimeUnit.DAYS);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  logLoginFailure() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("logLoginFailure()")
    class LogLoginFailureTests {

        @Test
        @DisplayName("应正确插入登录失败日志")
        void shouldInsertFailureLogWithCorrectFields() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.increment(anyString())).thenReturn(1L);
            when(loginLogMapper.insert(any(LoginLog.class))).thenReturn(1);

            loginLogService.logLoginFailure("testuser", "192.168.1.1", "Chrome", "密码错误");

            ArgumentCaptor<LoginLog> captor = ArgumentCaptor.forClass(LoginLog.class);
            verify(loginLogMapper).insert(captor.capture());
            LoginLog log = captor.getValue();
            assertNull(log.getUserId());
            assertEquals("testuser", log.getUsername());
            assertEquals("192.168.1.1", log.getIpAddress());
            assertEquals("Chrome", log.getUserAgent());
            assertEquals(0, log.getLoginStatus());
            assertEquals("密码错误", log.getFailureReason());
            assertNotNull(log.getCreatedAt());
        }

        @Test
        @DisplayName("应递增失败计数")
        void shouldIncrementFailureCount() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.increment(anyString())).thenReturn(1L);
            when(loginLogMapper.insert(any(LoginLog.class))).thenReturn(1);

            loginLogService.logLoginFailure("testuser", "192.168.1.1", "Chrome", "密码错误");

            verify(valueOperations).increment(LOGIN_FAILURE_KEY + "testuser");
        }

        @Test
        @DisplayName("首次失败时应设置过期时间")
        void shouldSetExpireOnFirstFailure() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.increment(anyString())).thenReturn(1L);
            when(loginLogMapper.insert(any(LoginLog.class))).thenReturn(1);

            loginLogService.logLoginFailure("testuser", "192.168.1.1", "Chrome", "密码错误");

            verify(redisTemplate).expire(LOGIN_FAILURE_KEY + "testuser", 30, TimeUnit.MINUTES);
        }

        @Test
        @DisplayName("非首次失败时不应重新设置过期时间")
        void shouldNotSetExpireOnSubsequentFailure() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.increment(anyString())).thenReturn(3L);
            when(loginLogMapper.insert(any(LoginLog.class))).thenReturn(1);

            loginLogService.logLoginFailure("testuser", "192.168.1.1", "Chrome", "密码错误");

            verify(redisTemplate, never()).expire(anyString(), anyLong(), any(TimeUnit.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  isAccountLocked() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("isAccountLocked()")
    class IsAccountLockedTests {

        @Test
        @DisplayName("失败次数达到阈值时应返回锁定")
        void shouldReturnLockedWhenFailureCountReachesThreshold() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(LOGIN_FAILURE_KEY + "testuser")).thenReturn(5);

            assertTrue(loginLogService.isAccountLocked("testuser"));
        }

        @Test
        @DisplayName("失败次数超过阈值时应返回锁定")
        void shouldReturnLockedWhenFailureCountExceedsThreshold() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(LOGIN_FAILURE_KEY + "testuser")).thenReturn(10);

            assertTrue(loginLogService.isAccountLocked("testuser"));
        }

        @Test
        @DisplayName("失败次数未达阈值时应返回未锁定")
        void shouldReturnNotLockedWhenFailureCountBelowThreshold() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(LOGIN_FAILURE_KEY + "testuser")).thenReturn(4);

            assertFalse(loginLogService.isAccountLocked("testuser"));
        }

        @Test
        @DisplayName("无失败记录时应返回未锁定")
        void shouldReturnNotLockedWhenNoFailureRecord() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(LOGIN_FAILURE_KEY + "testuser")).thenReturn(null);

            assertFalse(loginLogService.isAccountLocked("testuser"));
        }

        @Test
        @DisplayName("失败次数为零时应返回未锁定")
        void shouldReturnNotLockedWhenFailureCountIsZero() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(LOGIN_FAILURE_KEY + "testuser")).thenReturn(0);

            assertFalse(loginLogService.isAccountLocked("testuser"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  isNewDevice() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("isNewDevice()")
    class IsNewDeviceTests {

        @Test
        @DisplayName("无历史IP记录时应判断为新设备")
        void shouldReturnTrueWhenNoIpRecord() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(LOGIN_IP_KEY + "1")).thenReturn(null);

            assertTrue(loginLogService.isNewDevice(1L, "192.168.1.1"));
        }

        @Test
        @DisplayName("IP与历史记录不同时应判断为新设备")
        void shouldReturnTrueWhenIpDiffersFromRecord() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(LOGIN_IP_KEY + "1")).thenReturn("10.0.0.1");

            assertTrue(loginLogService.isNewDevice(1L, "192.168.1.1"));
        }

        @Test
        @DisplayName("IP与历史记录相同时应判断为已知设备")
        void shouldReturnFalseWhenIpMatchesRecord() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(LOGIN_IP_KEY + "1")).thenReturn("192.168.1.1");

            assertFalse(loginLogService.isNewDevice(1L, "192.168.1.1"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getRecentLogins() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getRecentLogins()")
    class GetRecentLoginsTests {

        @Test
        @DisplayName("应正确查询最近登录记录")
        void shouldQueryRecentLogins() {
            LoginLog log1 = new LoginLog();
            LoginLog log2 = new LoginLog();
            when(loginLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(log1, log2));

            List<LoginLog> result = loginLogService.getRecentLogins(1L, 10);

            assertEquals(2, result.size());
            verify(loginLogMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("limit超过最大值时应限制为100")
        void shouldCapLimitAtMaxValue() {
            when(loginLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            loginLogService.getRecentLogins(1L, 200);

            verify(loginLogMapper).selectList(argThat(wrapper -> {
                String sql = wrapper.getCustomSqlSegment();
                return sql.contains("LIMIT 100");
            }));
        }

        @Test
        @DisplayName("limit为零时应抛出异常")
        void shouldThrowWhenLimitIsZero() {
            assertThrows(IllegalArgumentException.class,
                    () -> loginLogService.getRecentLogins(1L, 0));
        }

        @Test
        @DisplayName("limit为负数时应抛出异常")
        void shouldThrowWhenLimitIsNegative() {
            assertThrows(IllegalArgumentException.class,
                    () -> loginLogService.getRecentLogins(1L, -1));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getAllLogins() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getAllLogins()")
    class GetAllLoginsTests {

        @Test
        @DisplayName("无筛选条件时应查询所有记录")
        void shouldQueryAllWhenNoFilters() {
            when(loginLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            loginLogService.getAllLogins(null, null, null, null);

            verify(loginLogMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("有筛选条件时应正确查询")
        void shouldQueryWithFilters() {
            when(loginLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            LocalDateTime start = LocalDateTime.now().minusDays(7);
            LocalDateTime end = LocalDateTime.now();

            loginLogService.getAllLogins("testuser", 1, start, end);

            verify(loginLogMapper).selectList(any(QueryWrapper.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getAllLoginsPaged() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getAllLoginsPaged()")
    class GetAllLoginsPagedTests {

        @Test
        @DisplayName("应正确返回分页结果")
        void shouldReturnPagedResult() {
            LoginLog log1 = new LoginLog();
            when(loginLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(25L);
            when(loginLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(log1));

            PageResult<LoginLog> result = loginLogService.getAllLoginsPaged(null, null, null, null, 1, 20);

            assertNotNull(result);
            verify(loginLogMapper).selectCount(any(QueryWrapper.class));
            verify(loginLogMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("page为0时应默认为第1页")
        void shouldDefaultToPage1WhenPageIsZero() {
            when(loginLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(loginLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            loginLogService.getAllLoginsPaged(null, null, null, null, 0, 20);

            verify(loginLogMapper).selectList(argThat(wrapper -> {
                String sql = wrapper.getCustomSqlSegment();
                return sql.contains("OFFSET 0");
            }));
        }

        @Test
        @DisplayName("size超过200时应限制为200")
        void shouldCapSizeAt200() {
            when(loginLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(loginLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            loginLogService.getAllLoginsPaged(null, null, null, null, 1, 500);

            verify(loginLogMapper).selectList(argThat(wrapper -> {
                String sql = wrapper.getCustomSqlSegment();
                return sql.contains("LIMIT 200");
            }));
        }

        @Test
        @DisplayName("size为0时应默认为20")
        void shouldDefaultToSize20WhenSizeIsZero() {
            when(loginLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(loginLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            loginLogService.getAllLoginsPaged(null, null, null, null, 1, 0);

            verify(loginLogMapper).selectList(argThat(wrapper -> {
                String sql = wrapper.getCustomSqlSegment();
                return sql.contains("LIMIT 20");
            }));
        }
    }
}
