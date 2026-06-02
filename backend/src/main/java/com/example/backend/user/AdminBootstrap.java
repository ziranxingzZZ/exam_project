package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamUserMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class AdminBootstrap implements CommandLineRunner {
    private final ExamUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(ExamUserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        long adminCount = userMapper.selectCount(new QueryWrapper<ExamUser>().eq("role", Role.SUPER_ADMIN));
        if (adminCount > 0) {
            return;
        }
        String username = envOrDefault("ADMIN_INIT_USERNAME", "admin");
        String password = envOrDefault("ADMIN_INIT_PASSWORD", "admin123456");

        ExamUser user = new ExamUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(Role.SUPER_ADMIN);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.insert(user);
    }

    private static String envOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value;
    }
}
