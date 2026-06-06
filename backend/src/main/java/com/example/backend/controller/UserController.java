package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.security.JwtTokenService;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.LoginLog;
import com.example.backend.user.LoginLogService;
import com.example.backend.user.UserPreferencesService;
import com.example.backend.user.UserPrivacySettingsService;
import com.example.backend.user.dto.UpdateMeRequest;
import com.example.backend.user.dto.UserPreferencesResponse;
import com.example.backend.user.dto.UserPreferencesUpdateRequest;
import com.example.backend.user.dto.UserPrivacySettingsResponse;
import com.example.backend.user.dto.UserPrivacySettingsUpdateRequest;
import com.example.backend.user.dto.UserResponse;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private static final long MAX_AVATAR_BYTES = 2 * 1024 * 1024; // 2MB
    private static final Set<String> ALLOWED_AVATAR_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp"
    );
    private static final String KICKED_KEY_PREFIX = "user:session:kicked:";

    private final ExamUserService userService;
    private final UserPreferencesService preferencesService;
    private final UserPrivacySettingsService privacyService;
    private final LoginLogService loginLogService;
    private final JwtTokenService jwtTokenService;
    private final RedisTemplate<String, Object> redisTemplate;

    public UserController(ExamUserService userService,
                          UserPreferencesService preferencesService,
                          UserPrivacySettingsService privacyService,
                          LoginLogService loginLogService,
                          JwtTokenService jwtTokenService,
                          RedisTemplate<String, Object> redisTemplate) {
        this.userService = userService;
        this.preferencesService = preferencesService;
        this.privacyService = privacyService;
        this.loginLogService = loginLogService;
        this.jwtTokenService = jwtTokenService;
        this.redisTemplate = redisTemplate;
    }

    // ========================== 个人信息 ==========================

    @GetMapping("/me")
    public Result<UserResponse> me() {
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        UserResponse user = userService.getMe(userId);
        return Result.ok(user);
    }

    @PutMapping("/me")
    public Result<UserResponse> updateMe(@Valid @RequestBody UpdateMeRequest request) {
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        UserResponse user = userService.updateMe(userId, request);
        return Result.ok("更新成功", user);
    }

    // ========================== 头像 ==========================

    /**
     * 上传头像（Base64）。前端读取 File → base64 → POST。
     * 限制：2MB 内、jpeg/png/gif/webp。
     */
    @PutMapping("/me/avatar")
    public Result<UserResponse> uploadAvatarBase64(@RequestBody Map<String, String> body) {
        String dataUrl = body.get("dataUrl");
        if (dataUrl == null || dataUrl.isBlank()) {
            return Result.error(400, "头像数据不能为空");
        }
        // dataUrl 格式: data:image/png;base64,xxxxx
        String base64;
        String mime;
        int comma = dataUrl.indexOf(',');
        if (comma < 0) {
            // 纯 base64
            base64 = dataUrl;
            mime = "image/png";
        } else {
            String prefix = dataUrl.substring(0, comma);
            base64 = dataUrl.substring(comma + 1);
            int colon = prefix.indexOf(':');
            int semi = prefix.indexOf(';');
            mime = prefix.substring(colon + 1, semi);
        }
        if (!ALLOWED_AVATAR_TYPES.contains(mime.toLowerCase())) {
            return Result.error(400, "头像格式仅支持 jpeg/png/gif/webp");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            return Result.error(400, "头像 Base64 编码不合法");
        }
        if (bytes.length > MAX_AVATAR_BYTES) {
            return Result.error(400, "头像大小不能超过 2MB");
        }
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        UserResponse user = userService.updateMe(userId,
                new UpdateMeRequest(null, null, null, null,
                        "data:" + mime + ";base64," + base64, null, null));
        return Result.ok("头像上传成功", user);
    }

    @DeleteMapping("/me/avatar")
    public Result<UserResponse> removeAvatar() {
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        UserResponse user = userService.updateMe(userId,
                new UpdateMeRequest(null, null, null, null, "", null, null));
        return Result.ok("头像已移除", user);
    }

    // ========================== 密码 ==========================

    @PutMapping("/me/password")
    public Result<Void> changePassword(@RequestBody Map<String, String> request) {
        String oldPassword = request.get("oldPassword");
        String newPassword = request.get("newPassword");
        if (oldPassword == null || oldPassword.isBlank()) {
            return Result.error(400, "旧密码不能为空");
        }
        if (newPassword == null || newPassword.isBlank()) {
            return Result.error(400, "新密码不能为空");
        }
        if (newPassword.length() < 6) {
            return Result.error(400, "新密码长度不能少于6位");
        }
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        userService.changePassword(userId, oldPassword, newPassword);
        return Result.ok("密码修改成功，请重新登录", null);
    }

    // ========================== 偏好设置 ==========================

    @GetMapping("/me/preferences")
    public Result<UserPreferencesResponse> getPreferences() {
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        return Result.ok(preferencesService.getOrDefault(userId));
    }

    @PutMapping("/me/preferences")
    public Result<UserPreferencesResponse> updatePreferences(@Valid @RequestBody UserPreferencesUpdateRequest req) {
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        return Result.ok("偏好已保存", preferencesService.update(userId, req));
    }

    // ========================== 隐私设置 ==========================

    @GetMapping("/me/privacy")
    public Result<UserPrivacySettingsResponse> getPrivacy() {
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        return Result.ok(privacyService.getOrDefault(userId));
    }

    @PutMapping("/me/privacy")
    public Result<UserPrivacySettingsResponse> updatePrivacy(@Valid @RequestBody UserPrivacySettingsUpdateRequest req) {
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        return Result.ok("隐私设置已保存", privacyService.update(userId, req));
    }

    // ========================== 登录历史 ==========================

    /**
     * 获取当前用户最近的登录记录（自己查自己，不需要管理员权限）。
     */
    @GetMapping("/me/login-history")
    public Result<List<LoginLog>> getMyLoginHistory(
            @RequestParam(defaultValue = "20") int limit) {
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        return Result.ok(loginLogService.getRecentLogins(userId, Math.min(limit, 100)));
    }

    // ========================== 设备与会话管理 ==========================

    /**
     * 踢出所有设备（除当前外）。原理：在 Redis 写入 kicked_at 时间戳，
     * JwtAuthenticationFilter 校验 iat < kicked_at 的 token 一律拒绝。
     * 当前 token 也会被拒绝，要求用户重新登录。
     */
    @PostMapping("/me/kickout-others")
    public Result<Void> kickoutOtherDevices(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return Result.error(401, "未提供有效的认证信息");
        }
        String token = header.substring(7);
        Claims claims = jwtTokenService.parseClaims(token);
        Object uidObj = claims.get("uid");
        if (uidObj == null) {
            return Result.error(401, "Token 异常");
        }
        Long userId = ((Number) uidObj).longValue();
        // 记录 kick 时间戳，TTL 24h（与 JWT 默认过期一致）
        redisTemplate.opsForValue().set(
                KICKED_KEY_PREFIX + userId,
                String.valueOf(System.currentTimeMillis()),
                24, TimeUnit.HOURS);
        return Result.ok("已强制使所有会话失效，请重新登录", null);
    }
}
