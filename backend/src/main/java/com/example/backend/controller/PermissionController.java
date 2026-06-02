package com.example.backend.controller;

import com.example.backend.common.AuditLog;
import com.example.backend.common.Result;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.PermissionService;
import com.example.backend.user.ResourcePermission;
import com.example.backend.user.RolePermission;
import jakarta.validation.Valid;
import lombok.Data;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/permissions")
public class PermissionController {
    private final PermissionService permissionService;

    public PermissionController(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @GetMapping("/roles/{role}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<RolePermission>> listRolePermissions(@PathVariable String role) {
        List<RolePermission> permissions = permissionService.listPermissionsForRole(role);
        return Result.ok(permissions);
    }

    @GetMapping("/roles")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<RolePermission>> listAllPermissions() {
        List<RolePermission> permissions = permissionService.listAllPermissions();
        return Result.ok(permissions);
    }

    @PostMapping("/roles")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "权限管理", operation = "添加角色权限")
    public Result<Void> addPermissionToRole(@Valid @RequestBody AddRolePermissionRequest request) {
        permissionService.addPermissionToRole(request.getRole(), request.getPermission(), request.getModule(), request.getDescription());
        return Result.ok("权限添加成功", null);
    }

    @DeleteMapping("/roles/{role}/{permission}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @AuditLog(module = "权限管理", operation = "删除角色权限")
    public Result<Void> removePermissionFromRole(@PathVariable String role, @PathVariable String permission) {
        permissionService.removePermissionFromRole(role, permission);
        return Result.ok("权限删除成功", null);
    }

    @GetMapping("/resources/{resourceType}/{resourceId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    public Result<List<ResourcePermission>> listResourcePermissions(
            @PathVariable String resourceType,
            @PathVariable Long resourceId) {
        List<ResourcePermission> permissions = permissionService.listResourcePermissions(resourceType, resourceId);
        return Result.ok(permissions);
    }

    @GetMapping("/resources")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    public Result<List<ResourcePermission>> listAllResourcePermissions() {
        List<ResourcePermission> permissions = permissionService.listResourcePermissions(null, null);
        return Result.ok(permissions);
    }

    @PostMapping("/resources")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "权限管理", operation = "授予资源权限")
    public Result<Void> grantResourcePermission(@Valid @RequestBody GrantResourcePermissionRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        permissionService.grantResourcePermission(
                request.getResourceType(),
                request.getResourceId(),
                request.getUserId(),
                request.getPermissionType(),
                actor
        );
        return Result.ok("权限授予成功", null);
    }

    @DeleteMapping("/resources/{resourceType}/{resourceId}/{userId}/{permissionType}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER')")
    @AuditLog(module = "权限管理", operation = "撤销资源权限")
    public Result<Void> revokeResourcePermission(
            @PathVariable String resourceType,
            @PathVariable Long resourceId,
            @PathVariable Long userId,
            @PathVariable String permissionType) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        permissionService.revokeResourcePermission(resourceType, resourceId, userId, permissionType, actor);
        return Result.ok("权限撤销成功", null);
    }

    @Data
    public static class AddRolePermissionRequest {
        private String role;
        private String permission;
        private String module;
        private String description;
    }

    @Data
    public static class GrantResourcePermissionRequest {
        private String resourceType;
        private Long resourceId;
        private Long userId;
        private String permissionType;
        private Long grantedBy;
    }
}
