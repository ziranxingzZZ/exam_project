package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.LoginLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class LoginLogService {
    private static final String LOGIN_FAILURE_KEY = "login:failure:";
    private static final String LOGIN_IP_KEY = "login:last_ip:";
    private static final int MAX_FAILURE_COUNT = 5;
    private static final int LOCK_MINUTES = 30;
    private static final int MAX_RECENT_LOGIN_LIMIT = 100;

    private final LoginLogMapper loginLogMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    public LoginLogService(LoginLogMapper loginLogMapper, RedisTemplate<String, Object> redisTemplate) {
        this.loginLogMapper = loginLogMapper;
        this.redisTemplate = redisTemplate;
    }

    public void logLoginSuccess(Long userId, String username, String ipAddress, String userAgent, String location) {
        LoginLog loginLog = new LoginLog();
        loginLog.setUserId(userId);
        loginLog.setUsername(username);
        loginLog.setIpAddress(ipAddress);
        loginLog.setUserAgent(userAgent);
        loginLog.setLocation(location);
        loginLog.setLoginStatus(1);
        loginLog.setCreatedAt(LocalDateTime.now());
        loginLogMapper.insert(loginLog);

        String key = LOGIN_FAILURE_KEY + username;
        redisTemplate.delete(key);
        redisTemplate.opsForValue().set(LOGIN_IP_KEY + userId, ipAddress, 7, TimeUnit.DAYS);
    }

    public void logLoginFailure(String username, String ipAddress, String userAgent, String failureReason) {
        LoginLog loginLog = new LoginLog();
        loginLog.setUsername(username);
        loginLog.setIpAddress(ipAddress);
        loginLog.setUserAgent(userAgent);
        loginLog.setLoginStatus(0);
        loginLog.setFailureReason(failureReason);
        loginLog.setCreatedAt(LocalDateTime.now());
        loginLogMapper.insert(loginLog);

        String key = LOGIN_FAILURE_KEY + username;
        Long count = redisTemplate.opsForValue().increment(key);
        if (count == 1) {
            redisTemplate.expire(key, LOCK_MINUTES, TimeUnit.MINUTES);
        }
    }

    public boolean isAccountLocked(String username) {
        String key = LOGIN_FAILURE_KEY + username;
        Object count = redisTemplate.opsForValue().get(key);
        if (count != null) {
            return ((Number) count).longValue() >= MAX_FAILURE_COUNT;
        }
        return false;
    }

    public boolean isNewDevice(Long userId, String ipAddress) {
        Object lastIp = redisTemplate.opsForValue().get(LOGIN_IP_KEY + userId);
        if (lastIp == null) {
            return true;
        }
        return !lastIp.equals(ipAddress);
    }

    public List<LoginLog> getRecentLogins(Long userId, int limit) {
        int safeLimit = normalizeRecentLoginLimit(limit);
        return loginLogMapper.selectList(
                new QueryWrapper<LoginLog>()
                        .eq("user_id", userId)
                        .orderByDesc("created_at")
                        .last("LIMIT " + safeLimit)
        );
    }

    public List<LoginLog> getAllLogins(String username, Integer status, LocalDateTime startTime, LocalDateTime endTime) {
        QueryWrapper<LoginLog> qw = buildAllLoginsWrapper(username, status, startTime, endTime);
        qw.orderByDesc("created_at");
        return loginLogMapper.selectList(qw);
    }

    public PageResult<LoginLog> getAllLoginsPaged(String username,
                                                  Integer status,
                                                  LocalDateTime startTime,
                                                  LocalDateTime endTime,
                                                  long page,
                                                  long size) {
        long safePage = normalizePage(page);
        long safeSize = normalizePageSize(size);

        QueryWrapper<LoginLog> countQw = buildAllLoginsWrapper(username, status, startTime, endTime);
        long total = loginLogMapper.selectCount(countQw);
        long offset = (safePage - 1) * safeSize;

        QueryWrapper<LoginLog> pageQw = buildAllLoginsWrapper(username, status, startTime, endTime);
        pageQw.orderByDesc("created_at").last("LIMIT " + safeSize + " OFFSET " + offset);
        List<LoginLog> records = loginLogMapper.selectList(pageQw);
        return PageResult.ok(records, total, safePage, safeSize);
    }

    private QueryWrapper<LoginLog> buildAllLoginsWrapper(String username, Integer status, LocalDateTime startTime, LocalDateTime endTime) {
        QueryWrapper<LoginLog> qw = new QueryWrapper<>();
        if (username != null && !username.isBlank()) {
            qw.eq("username", username);
        }
        if (status != null) {
            qw.eq("login_status", status);
        }
        if (startTime != null) {
            qw.ge("created_at", startTime);
        }
        if (endTime != null) {
            qw.le("created_at", endTime);
        }
        return qw;
    }

    private int normalizeRecentLoginLimit(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit 必须大于 0");
        }
        return Math.min(limit, MAX_RECENT_LOGIN_LIMIT);
    }

    private long normalizePage(long page) {
        return page <= 0 ? 1 : page;
    }

    private long normalizePageSize(long size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, 200);
    }
}
