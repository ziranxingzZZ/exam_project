package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.dto.UpdateMeRequest;
import com.example.backend.user.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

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
}
