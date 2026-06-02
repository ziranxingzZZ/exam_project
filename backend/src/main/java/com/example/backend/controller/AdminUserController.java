package com.example.backend.controller;

import com.example.backend.common.AuditLog;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.UserImportService;
import com.example.backend.user.dto.BatchImportResult;
import com.example.backend.user.dto.ChangeRoleRequest;
import com.example.backend.user.dto.CreateUserRequest;
import com.example.backend.user.dto.UpdateMeRequest;
import com.example.backend.user.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {
    private final ExamUserService userService;
    private final UserImportService userImportService;

    public AdminUserController(ExamUserService userService, UserImportService userImportService) {
        this.userService = userService;
        this.userImportService = userImportService;
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<UserResponse>> list() {
        List<UserResponse> users = userService.listUsers();
        return Result.ok(users);
    }

    @GetMapping("/page")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public PageResult<UserResponse> listPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role) {
        return userService.listUsersPaged(page, size, keyword, role);
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "用户管理", operation = "创建用户")
    public Result<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        UserResponse user = userService.createUser(request);
        return Result.ok("用户创建成功", user);
    }

    @PutMapping("/{userId}/role")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "用户管理", operation = "修改用户角色")
    public Result<UserResponse> changeRole(@PathVariable Long userId, @Valid @RequestBody ChangeRoleRequest request) {
        UserResponse user = userService.changeRole(userId, request);
        return Result.ok("角色修改成功", user);
    }

    @PutMapping("/{userId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "用户管理", operation = "编辑用户信息")
    public Result<UserResponse> updateUser(@PathVariable Long userId, @RequestBody UpdateMeRequest request) {
        UserResponse user = userService.adminUpdateUser(userId, request);
        return Result.ok("用户信息更新成功", user);
    }

    @PutMapping("/{userId}/reset-password")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "用户管理", operation = "重置用户密码")
    public Result<String> resetPassword(@PathVariable Long userId) {
        String tempPassword = userService.adminResetPassword(userId);
        return Result.ok("密码已重置", tempPassword);
    }

    @DeleteMapping("/{userId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "用户管理", operation = "删除用户")
    public Result<Void> deleteUser(@PathVariable Long userId) {
        userService.deleteUser(userId);
        return Result.ok("用户删除成功", null);
    }

    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    public Result<List<UserResponse>> searchUsers(@RequestParam String keyword) {
        List<UserResponse> users = userService.searchUsers(keyword);
        return Result.ok(users);
    }

    @PostMapping("/by-ids")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    public Result<List<UserResponse>> getByIds(@RequestBody List<Long> ids) {
        List<UserResponse> users = userService.getByIds(ids);
        return Result.ok(users);
    }

    @PostMapping("/import")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "用户管理", operation = "批量导入用户")
    public Result<BatchImportResult> importUsers(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "defaultRole", defaultValue = "STUDENT") String defaultRole) {
        BatchImportResult result = userImportService.importUsers(file, defaultRole);
        return Result.ok("导入完成", result);
    }
}
