package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamUserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class AdminBootstrap implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private final ExamUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${ADMIN_INIT_PASSWORD:admin123456}")
    private String adminInitPassword;

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    public AdminBootstrap(ExamUserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if ("prod".equals(activeProfile) && "admin123456".equals(adminInitPassword)) {
            throw new IllegalStateException("生产环境必须设置 ADMIN_INIT_PASSWORD 环境变量");
        }

        long adminCount = userMapper.selectCount(new QueryWrapper<ExamUser>().eq("role", Role.SUPER_ADMIN));
        if (adminCount > 0) {
            return;
        }
        String username = envOrDefault("ADMIN_INIT_USERNAME", "admin");
        String password = adminInitPassword;

        if ("admin123456".equals(password)) {
            log.warn("⚠️ 管理员使用默认密码，请在生产环境中设置 ADMIN_INIT_PASSWORD 环境变量！");
        }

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
