package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.notification.EmailService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.FieldEncryptor;
import com.example.backend.security.JwtTokenService;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.dto.ChangeRoleRequest;
import com.example.backend.user.dto.CreateUserRequest;
import com.example.backend.user.dto.ForgotPasswordRequest;
import com.example.backend.user.dto.LoginRequest;
import com.example.backend.user.dto.LoginResponse;
import com.example.backend.user.dto.RegisterRequest;
import com.example.backend.user.dto.ResetPasswordRequest;
import com.example.backend.user.dto.UpdateMeRequest;
import com.example.backend.user.dto.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import org.springframework.dao.DuplicateKeyException;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class ExamUserService {
    private static final String VERIFICATION_CODE_KEY = "password:reset:";
    private static final String VERIFICATION_CODE_ATTEMPTS_KEY = "password:reset:attempts:";
    private static final String VERIFICATION_CODE_RATE_KEY = "password:reset:rate:";
    private static final int VERIFICATION_CODE_EXPIRE_MINUTES = 10;
    private static final int MAX_VERIFICATION_ATTEMPTS = 5;
    private static final int MAX_CODE_REQUEST_PER_HOUR = 5;
    private static final String PASSWORD_CHANGED_KEY = "user:password:changed:";

    private final ExamUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final LoginLogService loginLogService;
    private final JavaMailSender mailSender;
    private final RedisTemplate<String, Object> redisTemplate;
    private final FieldEncryptor fieldEncryptor;
    private final EmailService emailService;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    public ExamUserService(ExamUserMapper userMapper, PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService,
                           LoginLogService loginLogService, JavaMailSender mailSender, RedisTemplate<String, Object> redisTemplate,
                           FieldEncryptor fieldEncryptor, EmailService emailService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.loginLogService = loginLogService;
        this.mailSender = mailSender;
        this.redisTemplate = redisTemplate;
        this.fieldEncryptor = fieldEncryptor;
        this.emailService = emailService;
    }

    public UserResponse register(RegisterRequest request) {
        ExamUser user = new ExamUser();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        // 自注册只允许STUDENT角色，防止恶意注册为教师/管理员
        if (request.role() != null && !request.role().isBlank()) {
            Role requestedRole = Role.fromString(request.role());
            if (requestedRole != Role.STUDENT) {
                throw new IllegalArgumentException("自注册仅允许学生角色，教师/管理员需由管理员创建");
            }
            user.setRole(requestedRole);
        } else {
            user.setRole(Role.STUDENT);
        }
        
        user.setRealName(request.realName() != null ? request.realName() : request.username());
        user.setStudentNumber(request.studentId());
        user.setEmail(request.email() != null ? fieldEncryptor.encrypt(request.email()) : null);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("用户名已存在");
        }
        return UserResponse.fromEntity(user, fieldEncryptor);
    }

    public UserResponse adminUpdateUser(Long userId, UpdateMeRequest request) {
        ExamUser user = getByIdOrThrow(userId);
        if (request.realName() != null) {
            user.setRealName(request.realName());
        }
        if (request.studentNumber() != null) {
            user.setStudentNumber(request.studentNumber());
        }
        if (request.email() != null) {
            user.setEmail(fieldEncryptor.encrypt(request.email()));
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return UserResponse.fromEntity(user, fieldEncryptor);
    }

    public String adminResetPassword(Long userId) {
        ExamUser user = getByIdOrThrow(userId);
        String tempPassword = generateTempPassword();
        user.setPasswordHash(passwordEncoder.encode(tempPassword));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        recordPasswordChange(userId);
        return tempPassword;
    }

    public LoginResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        String ipAddress = getClientIp(httpRequest);
        String userAgent = httpRequest.getHeader("User-Agent");

        ExamUser user = userMapper.selectOne(new QueryWrapper<ExamUser>().eq("username", request.username()));
        if (user == null) {
            loginLogService.logLoginFailure(request.username(), ipAddress, userAgent, "用户不存在");
            throw new IllegalArgumentException("用户名或密码错误");
        }
        if (user.getEnabled() != null && user.getEnabled() == 0) {
            loginLogService.logLoginFailure(request.username(), ipAddress, userAgent, "账户已被禁用");
            throw new IllegalArgumentException("账户已被禁用，请联系管理员");
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now())) {
            loginLogService.logLoginFailure(request.username(), ipAddress, userAgent, "账户已被锁定");
            throw new IllegalArgumentException("登录失败次数过多，账户已被临时锁定，请稍后再试");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int failCount = (user.getLoginFailCount() != null ? user.getLoginFailCount() : 0) + 1;
            user.setLoginFailCount(failCount);
            if (failCount >= 5) {
                user.setLockedUntil(LocalDateTime.now().plusMinutes(30));
            }
            user.setUpdatedAt(LocalDateTime.now());
            userMapper.updateById(user);
            loginLogService.logLoginFailure(request.username(), ipAddress, userAgent, "密码错误");
            throw new IllegalArgumentException("用户名或密码错误");
        }

        boolean isNewDevice = loginLogService.isNewDevice(user.getId(), ipAddress);
        loginLogService.logLoginSuccess(user.getId(), user.getUsername(), ipAddress, userAgent, null);

        user.setLoginFailCount(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);

        if (isNewDevice && user.getEmail() != null && !user.getEmail().isBlank()) {
            sendNewDeviceLoginAlert(user, ipAddress, userAgent);
        }

        String token = jwtTokenService.createToken(user.getId(), user.getUsername(), user.getRole());
        return new LoginResponse(token, UserResponse.fromEntity(user, fieldEncryptor));
    }

    public ExamUser getByIdOrThrow(Long userId) {
        ExamUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        return user;
    }

    public ExamUser getByUsername(String username) {
        ExamUser user = userMapper.selectOne(new QueryWrapper<ExamUser>().eq("username", username));
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        return user;
    }

    public List<ExamUser> getExamUsersByIds(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        return userMapper.selectList(new QueryWrapper<ExamUser>().in("id", userIds));
    }

    public UserResponse getMe(Long userId) {
        return UserResponse.fromEntity(getByIdOrThrow(userId));
    }

    public UserResponse updateMe(Long userId, UpdateMeRequest request) {
        ExamUser user = getByIdOrThrow(userId);
        if (request.realName() != null) {
            user.setRealName(request.realName());
        }
        if (request.studentNumber() != null) {
            user.setStudentNumber(request.studentNumber());
        }
        if (request.email() != null) {
            user.setEmail(fieldEncryptor.encrypt(request.email()));
        }
        if (request.phone() != null) {
            user.setPhone(request.phone());
        }
        if (request.avatar() != null) {
            user.setAvatar(request.avatar());
        }
        if (request.newPassword() != null && !request.newPassword().isBlank()) {
            if (request.oldPassword() == null || request.oldPassword().isBlank()) {
                throw new IllegalArgumentException("修改密码需要提供旧密码");
            }
            if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
                throw new IllegalArgumentException("旧密码不正确");
            }
            // 简单密码强度校验
            if (isWeakPassword(request.newPassword())) {
                throw new IllegalArgumentException("新密码不能为纯数字或顺序字符，至少包含字母和数字");
            }
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
            recordPasswordChange(user.getId());
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return UserResponse.fromEntity(user, fieldEncryptor);
    }

    /**
     * 弱密码检测：纯数字、纯字母、连续/重复字符等。
     */
    private boolean isWeakPassword(String pw) {
        if (pw == null || pw.length() < 6) return true;
        boolean allDigit = pw.chars().allMatch(Character::isDigit);
        boolean allLetter = pw.chars().allMatch(Character::isLetter);
        if (allDigit || allLetter) return true;
        // 连续递增/递减数字
        boolean inc = true, dec = true, same = true;
        for (int i = 1; i < pw.length(); i++) {
            char prev = pw.charAt(i - 1), cur = pw.charAt(i);
            if (cur - prev != 1) inc = false;
            if (prev - cur != 1) dec = false;
            if (cur != prev) same = false;
        }
        return inc || dec || same;
    }

    public void changePassword(Long userId, String oldPassword, String newPassword) {
        ExamUser user = getByIdOrThrow(userId);
        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("旧密码不正确");
        }
        if (isWeakPassword(newPassword)) {
            throw new IllegalArgumentException("新密码不能为纯数字或顺序字符，至少包含字母和数字");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        recordPasswordChange(user.getId());
    }

    public List<UserResponse> listUsers() {
        return userMapper.selectList(new QueryWrapper<>())
                .stream()
                .map(u -> UserResponse.fromEntity(u, fieldEncryptor))
                .toList();
    }

    public PageResult<UserResponse> listUsersPaged(long page, long size, String keyword, String role) {
        QueryWrapper<ExamUser> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("username", keyword).or().like("real_name", keyword));
        }
        if (role != null && !role.isBlank()) {
            qw.eq("role", role);
        }
        qw.orderByDesc("id");
        Page<ExamUser> pageResult = userMapper.selectPage(new Page<>(page, size), qw);
        List<UserResponse> records = pageResult.getRecords().stream().map(u -> UserResponse.fromEntity(u, fieldEncryptor)).toList();
        return PageResult.ok(records, pageResult.getTotal(), page, size);
    }

    public UserResponse changeRole(Long userId, ChangeRoleRequest request) {
        ExamUser user = getByIdOrThrow(userId);
        Role newRole = Role.fromString(request.role());

        // 防止将最后一个SUPER_ADMIN降级
        if (user.getRole() == Role.SUPER_ADMIN && newRole != Role.SUPER_ADMIN) {
            long superAdminCount = userMapper.selectCount(
                    new QueryWrapper<ExamUser>().eq("role", Role.SUPER_ADMIN));
            if (superAdminCount <= 1) {
                throw new IllegalArgumentException("不能降级最后一个超级管理员，系统至少需要一个超级管理员");
            }
        }

        user.setRole(newRole);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return UserResponse.fromEntity(user, fieldEncryptor);
    }

    public void deleteUser(Long userId) {
        ExamUser user = getByIdOrThrow(userId);
        if (user.getRole() == Role.SUPER_ADMIN) {
            throw new IllegalArgumentException("不能删除超级管理员账户");
        }
        // 软删除：设置deleted标志，保留数据完整性
        user.setEnabled(0);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public List<UserResponse> searchUsers(String keyword) {
        ExamUserDetails currentUser = SecurityUtil.currentUserOrThrow();
        Role role = currentUser.getRole();
        if (role != Role.SUPER_ADMIN && role != Role.TEACHER) {
            throw new IllegalStateException("无权搜索用户");
        }
        QueryWrapper<ExamUser> qw = new QueryWrapper<>();
        qw.like("username", keyword)
          .or()
          .like("real_name", keyword)
          .orderByDesc("id")
          .last("LIMIT 50");
        return userMapper.selectList(qw)
                .stream()
                .map(u -> UserResponse.fromEntity(u, fieldEncryptor))
                .toList();
    }

    public List<UserResponse> searchStudents(String keyword) {
        QueryWrapper<ExamUser> qw = new QueryWrapper<ExamUser>()
                .eq("role", Role.STUDENT.name());
        
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim();
            qw.and(w -> w.like("username", kw).or().like("real_name", kw));
        }
        
        qw.orderByDesc("id").last("LIMIT 50");
        return userMapper.selectList(qw)
                .stream()
                .map(u -> UserResponse.fromEntity(u, fieldEncryptor))
                .toList();
    }

    public List<UserResponse> getByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return userMapper.selectBatchIds(ids)
                .stream()
                .map(u -> UserResponse.fromEntity(u, fieldEncryptor))
                .toList();
    }

    public UserResponse createUser(CreateUserRequest request) {
        ExamUser user = new ExamUser();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.fromString(request.role()));
        user.setRealName(request.realName());
        user.setEmail(request.email() != null ? fieldEncryptor.encrypt(request.email()) : null);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("用户名已存在");
        }
        return UserResponse.fromEntity(user, fieldEncryptor);
    }

    public void sendPasswordResetCode(ForgotPasswordRequest request) {
        String rateKey = VERIFICATION_CODE_RATE_KEY + request.username();
        Object rateObj = redisTemplate.opsForValue().get(rateKey);
        int requestCount = rateObj != null ? Integer.parseInt(rateObj.toString()) : 0;
        if (requestCount >= MAX_CODE_REQUEST_PER_HOUR) {
            log.warn("密码重置验证码请求过于频繁: username={}", request.username());
            return;
        }

        ExamUser user = userMapper.selectOne(
                new QueryWrapper<ExamUser>()
                        .eq("username", request.username())
        );
        if (user == null) {
            return;
        }
        String decryptedEmail = fieldEncryptor.decrypt(user.getEmail());
        if (decryptedEmail == null || !decryptedEmail.equalsIgnoreCase(request.email())) {
            return;
        }
        
        String code = generateVerificationCode();
        String key = VERIFICATION_CODE_KEY + request.username();
        redisTemplate.opsForValue().set(key, code, VERIFICATION_CODE_EXPIRE_MINUTES, TimeUnit.MINUTES);
        
        redisTemplate.opsForValue().set(rateKey, String.valueOf(requestCount + 1), 1, TimeUnit.HOURS);
        
        if (emailService.isEmailConfigured() && emailService.isEmailEnabled()) {
            sendPasswordResetEmail(user, code);
        }
    }

    public void resetPassword(ResetPasswordRequest request) {
        String attemptsKey = VERIFICATION_CODE_ATTEMPTS_KEY + request.username();
        Object attemptsObj = redisTemplate.opsForValue().get(attemptsKey);
        int attempts = attemptsObj != null ? Integer.parseInt(attemptsObj.toString()) : 0;
        if (attempts >= MAX_VERIFICATION_ATTEMPTS) {
            throw new IllegalArgumentException("验证码尝试次数过多，请重新获取验证码");
        }

        String key = VERIFICATION_CODE_KEY + request.username();
        Object storedCode = redisTemplate.opsForValue().get(key);
        if (storedCode == null || !storedCode.toString().equals(request.verificationCode())) {
            redisTemplate.opsForValue().set(attemptsKey, String.valueOf(attempts + 1), VERIFICATION_CODE_EXPIRE_MINUTES, TimeUnit.MINUTES);
            throw new IllegalArgumentException("验证码无效或已过期");
        }
        
        ExamUser user = userMapper.selectOne(
                new QueryWrapper<ExamUser>().eq("username", request.username())
        );
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        recordPasswordChange(user.getId());

        redisTemplate.delete(key);
        redisTemplate.delete(attemptsKey);
    }

    private String generateVerificationCode() {
        SecureRandom random = new SecureRandom();
        return String.format("%06d", random.nextInt(1000000));
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    private void sendPasswordResetEmail(ExamUser user, String code) {
        try {
            String email = fieldEncryptor.decrypt(user.getEmail());
            String realName = user.getRealName() != null ? user.getRealName() : user.getUsername();
            emailService.sendVerificationCodeEmail(email, realName, code, VERIFICATION_CODE_EXPIRE_MINUTES);
            log.info("密码重置邮件已发送至: {}", user.getEmail());
        } catch (Exception e) {
            log.error("发送密码重置邮件失败", e);
            throw new RuntimeException("发送邮件失败，请稍后重试或联系管理员");
        }
    }

    private void sendNewDeviceLoginAlert(ExamUser user, String ipAddress, String userAgent) {
        try {
            String email = fieldEncryptor.decrypt(user.getEmail());
            if (email == null || email.isBlank() || email.startsWith("ENC:")) {
                return;
            }
            String realName = user.getRealName() != null ? user.getRealName() : user.getUsername();
            emailService.sendNewDeviceLoginEmail(email, realName, ipAddress, userAgent);
            log.info("新设备登录提醒邮件已发送");
        } catch (Exception e) {
            log.error("发送新设备登录提醒邮件失败", e);
        }
    }

    public void updateUser(ExamUser user) {
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    private void recordPasswordChange(Long userId) {
        redisTemplate.opsForValue().set(PASSWORD_CHANGED_KEY + userId, String.valueOf(System.currentTimeMillis()));
    }

    private String generateTempPassword() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}
