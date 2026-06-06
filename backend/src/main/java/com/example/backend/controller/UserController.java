package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.dto.UpdateMeRequest;
import com.example.backend.user.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final ExamUserService userService;

    public UserController(ExamUserService userService) {
        this.userService = userService;
    }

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
        return Result.ok("密码修改成功", null);
    }
}
