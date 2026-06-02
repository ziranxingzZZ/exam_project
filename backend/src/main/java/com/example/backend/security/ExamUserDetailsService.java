package com.example.backend.security;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.user.ExamUser;
import com.example.backend.user.PermissionService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.ArrayList;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ExamUserDetailsService implements UserDetailsService {
    private final ExamUserMapper userMapper;
    private final PermissionService permissionService;

    public ExamUserDetailsService(ExamUserMapper userMapper, PermissionService permissionService) {
        this.userMapper = userMapper;
        this.permissionService = permissionService;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        ExamUser user = userMapper.selectOne(new QueryWrapper<ExamUser>().eq("username", username));
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在");
        }
        List<String> permissions = new ArrayList<>(permissionService.getPermissionsForRole(user.getRole().name()));
        return ExamUserDetails.fromEntity(user, permissions);
    }
}
