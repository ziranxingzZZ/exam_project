package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.config.RateLimit;
import com.example.backend.security.JwtTokenService;
import com.example.backend.security.TokenBlacklistService;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.dto.ForgotPasswordRequest;
import com.example.backend.user.dto.LoginRequest;
import com.example.backend.user.dto.LoginResponse;
import com.example.backend.user.dto.RegisterRequest;
import com.example.backend.user.dto.ResetPasswordRequest;
import com.example.backend.user.dto.UserResponse;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final ExamUserService userService;
    private final TokenBlacklistService tokenBlacklistService;
    private final JwtTokenService jwtTokenService;

    public AuthController(ExamUserService userService, TokenBlacklistService tokenBlacklistService, JwtTokenService jwtTokenService) {
        this.userService = userService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.jwtTokenService = jwtTokenService;
    }

    @PostMapping("/register")
    @RateLimit(permits = 3, seconds = 60)
    public Result<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse user = userService.register(request);
        return Result.ok("注册成功", user);
    }

    @PostMapping("/login")
    @RateLimit(permits = 10, seconds = 60, key = "/api/auth/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        LoginResponse response = userService.login(request, httpRequest);
        return Result.ok("登录成功", response);
    }

    @PostMapping("/forgot-password")
    @RateLimit(permits = 3, seconds = 60)
    public Result<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        userService.sendPasswordResetCode(request);
        return Result.ok("如果用户名存在，验证码已发送到注册邮箱", null);
    }

    @PostMapping("/reset-password")
    public Result<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(request);
        return Result.ok("密码重置成功", null);
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    public Result<Void> logout(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return Result.fail("未提供有效的认证信息");
        }
        String token = authHeader.substring(7);
        Claims claims = jwtTokenService.parseClaims(token);
        long remainingSeconds = (claims.getExpiration().getTime() - System.currentTimeMillis()) / 1000;
        tokenBlacklistService.blacklistToken(token, remainingSeconds);
        return Result.ok("登出成功", null);
    }
}
