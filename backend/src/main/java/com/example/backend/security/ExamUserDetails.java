package com.example.backend.security;

import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class ExamUserDetails implements UserDetails {
    private final Long userId;
    private final String username;
    private final String passwordHash;
    private final Role role;
    private final Integer enabled;
    private final LocalDateTime lockedUntil;
    private final List<String> permissions;

    public ExamUserDetails(Long userId, String username, String passwordHash, Role role, Integer enabled, LocalDateTime lockedUntil, List<String> permissions) {
        this.userId = userId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.enabled = enabled;
        this.lockedUntil = lockedUntil;
        this.permissions = permissions != null ? permissions : List.of();
    }

    public static ExamUserDetails fromEntity(ExamUser user) {
        return new ExamUserDetails(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getRole(),
                user.getEnabled(),
                user.getLockedUntil(),
                List.of()
        );
    }

    public static ExamUserDetails fromEntity(ExamUser user, List<String> permissions) {
        return new ExamUserDetails(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getRole(),
                user.getEnabled(),
                user.getLockedUntil(),
                permissions
        );
    }

    public Long getUserId() {
        return userId;
    }

    public Role getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
        for (String perm : permissions) {
            authorities.add(new SimpleGrantedAuthority(perm));
        }
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        if (lockedUntil == null) {
            return true;
        }
        return lockedUntil.isBefore(LocalDateTime.now());
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled != null && enabled == 1;
    }
}
