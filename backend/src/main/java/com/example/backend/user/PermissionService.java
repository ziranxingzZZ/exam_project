package com.example.backend.user;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.AuditLog;
import com.example.backend.course.Course;
import com.example.backend.exam.Exam;
import com.example.backend.mapper.CourseMapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.mapper.ResourcePermissionMapper;
import com.example.backend.mapper.RolePermissionMapper;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class PermissionService {
    private final RolePermissionMapper rolePermissionMapper;
    private final ResourcePermissionMapper resourcePermissionMapper;
    private final ExamMapper examMapper;
    private final CourseMapper courseMapper;
    private final QuestionMapper questionMapper;

    public PermissionService(RolePermissionMapper rolePermissionMapper,
                             ResourcePermissionMapper resourcePermissionMapper,
                             ExamMapper examMapper,
                             CourseMapper courseMapper,
                             QuestionMapper questionMapper) {
        this.rolePermissionMapper = rolePermissionMapper;
        this.resourcePermissionMapper = resourcePermissionMapper;
        this.examMapper = examMapper;
        this.courseMapper = courseMapper;
        this.questionMapper = questionMapper;
    }

    public Set<String> getPermissionsForRole(String role) {
        return rolePermissionMapper.selectList(
                new QueryWrapper<RolePermission>().eq("role", role)
        ).stream().map(RolePermission::getPermission).collect(Collectors.toSet());
    }

    public boolean hasPermission(ExamUserDetails user, String permission) {
        Set<String> permissions = getPermissionsForRole(user.getRole().getValue());
        return permissions.contains(permission);
    }

    @Transactional
    @AuditLog(module = "权限管理", operation = "添加角色权限")
    public void addPermissionToRole(String role, String permission, String module, String description) {
        long exists = rolePermissionMapper.selectCount(
                new QueryWrapper<RolePermission>()
                        .eq("role", role)
                        .eq("permission", permission)
        );
        if (exists > 0) {
            return;
        }
        RolePermission rp = new RolePermission();
        rp.setRole(role);
        rp.setPermission(permission);
        rp.setModule(module);
        rp.setDescription(description);
        rp.setCreatedAt(LocalDateTime.now());
        rolePermissionMapper.insert(rp);
    }

    @Transactional
    @AuditLog(module = "权限管理", operation = "移除角色权限")
    public void removePermissionFromRole(String role, String permission) {
        rolePermissionMapper.delete(
                new QueryWrapper<RolePermission>()
                        .eq("role", role)
                        .eq("permission", permission)
        );
    }

    public List<RolePermission> listPermissionsForRole(String role) {
        return rolePermissionMapper.selectList(
                new QueryWrapper<RolePermission>().eq("role", role)
        );
    }

    public List<RolePermission> listAllPermissions() {
        return rolePermissionMapper.selectList(new QueryWrapper<>());
    }

    @Transactional
    @AuditLog(module = "权限管理", operation = "授予资源权限")
    public void grantResourcePermission(String resourceType, Long resourceId, Long userId,
                                         String permissionType, ExamUserDetails actor) {
        assertCanManageResource(actor, resourceType, resourceId);
        long exists = resourcePermissionMapper.selectCount(
                new QueryWrapper<ResourcePermission>()
                        .eq("resource_type", resourceType)
                        .eq("resource_id", resourceId)
                        .eq("user_id", userId)
                        .eq("permission_type", permissionType)
        );
        if (exists > 0) {
            return;
        }
        ResourcePermission rp = new ResourcePermission();
        rp.setResourceType(resourceType);
        rp.setResourceId(resourceId);
        rp.setUserId(userId);
        rp.setPermissionType(permissionType);
        rp.setGrantedBy(actor.getUserId());
        rp.setCreatedAt(LocalDateTime.now());
        resourcePermissionMapper.insert(rp);
    }

    @Transactional
    @AuditLog(module = "权限管理", operation = "撤销资源权限")
    public void revokeResourcePermission(String resourceType, Long resourceId, Long userId, String permissionType, ExamUserDetails actor) {
        assertCanManageResource(actor, resourceType, resourceId);
        resourcePermissionMapper.delete(
                new QueryWrapper<ResourcePermission>()
                        .eq("resource_type", resourceType)
                        .eq("resource_id", resourceId)
                        .eq("user_id", userId)
                        .eq("permission_type", permissionType)
        );
    }

    public void assertCanManageResource(ExamUserDetails actor, String resourceType, Long resourceId) {
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        Long creatorId = resolveResourceCreator(resourceType, resourceId);
        if (creatorId == null || !creatorId.equals(actor.getUserId())) {
            throw new IllegalStateException("仅资源的创建者或超级管理员可管理该资源权限");
        }
    }

    private Long resolveResourceCreator(String resourceType, Long resourceId) {
        return switch (resourceType.toUpperCase()) {
            case "EXAM" -> {
                Exam exam = examMapper.selectById(resourceId);
                yield exam != null ? exam.getCreatedBy() : null;
            }
            case "COURSE" -> {
                Course course = courseMapper.selectById(resourceId);
                yield course != null ? course.getCreatedBy() : null;
            }
            case "QUESTION" -> {
                Question question = questionMapper.selectById(resourceId);
                yield question != null ? question.getCreatedBy() : null;
            }
            default -> throw new IllegalArgumentException("不支持的资源类型: " + resourceType);
        };
    }

    public boolean hasResourcePermission(Long userId, String resourceType, Long resourceId, String permissionType) {
        return resourcePermissionMapper.selectCount(
                new QueryWrapper<ResourcePermission>()
                        .eq("user_id", userId)
                        .eq("resource_type", resourceType)
                        .eq("resource_id", resourceId)
                        .eq("permission_type", permissionType)
        ) > 0;
    }

    public List<ResourcePermission> listResourcePermissions(String resourceType, Long resourceId) {
        QueryWrapper<ResourcePermission> qw = new QueryWrapper<>();
        if (resourceType != null && !resourceType.isBlank()) {
            qw.eq("resource_type", resourceType);
        }
        if (resourceId != null && resourceId > 0) {
            qw.eq("resource_id", resourceId);
        }
        return resourcePermissionMapper.selectList(qw);
    }

    public List<ResourcePermission> listResourcePermissionsForUser(Long userId, String resourceType) {
        QueryWrapper<ResourcePermission> qw = new QueryWrapper<>();
        qw.eq("user_id", userId);
        if (resourceType != null && !resourceType.isBlank()) {
            qw.eq("resource_type", resourceType);
        }
        return resourcePermissionMapper.selectList(qw);
    }
}
