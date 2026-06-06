package com.example.backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Date;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private static final String PASSWORD_CHANGED_KEY = "user:password:changed:";
    private static final String KICKED_KEY_PREFIX = "user:session:kicked:";
    private final JwtTokenService jwtTokenService;
    private final ExamUserDetailsService userDetailsService;
    private final TokenBlacklistService tokenBlacklistService;
    private final RedisTemplate<String, Object> redisTemplate;

    public JwtAuthenticationFilter(JwtTokenService jwtTokenService,
                                    ExamUserDetailsService userDetailsService,
                                    TokenBlacklistService tokenBlacklistService,
                                    RedisTemplate<String, Object> redisTemplate) {
        this.jwtTokenService = jwtTokenService;
        this.userDetailsService = userDetailsService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.redisTemplate = redisTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring("Bearer ".length()).trim();
            try {
                Claims claims = jwtTokenService.parseClaims(token);
                if (tokenBlacklistService.isBlacklisted(token)) {
                    SecurityContextHolder.clearContext();
                } else if (isTokenRevokedByPasswordChange(claims)) {
                    SecurityContextHolder.clearContext();
                } else if (isTokenRevokedByKick(claims)) {
                    SecurityContextHolder.clearContext();
                } else {
                    String username = claims.getSubject();
                    if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                        UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                        if (!userDetails.isEnabled()) {
                            SecurityContextHolder.clearContext();
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.getWriter().write("{\"code\":401,\"message\":\"账号已被禁用\"}");
                            return;
                        }
                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                }
            } catch (Exception e) {
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean isTokenRevokedByPasswordChange(Claims claims) {
        Object uidObj = claims.get("uid");
        if (uidObj == null) {
            return false;
        }
        Long userId;
        if (uidObj instanceof Number) {
            userId = ((Number) uidObj).longValue();
        } else {
            try {
                userId = Long.parseLong(uidObj.toString());
            } catch (NumberFormatException e) {
                return false;
            }
        }
        Object changedAtObj = redisTemplate.opsForValue().get(PASSWORD_CHANGED_KEY + userId);
        if (changedAtObj == null) {
            return false;
        }
        long changedAt;
        try {
            changedAt = Long.parseLong(changedAtObj.toString());
        } catch (NumberFormatException e) {
            return false;
        }
        Date issuedAt = claims.getIssuedAt();
        if (issuedAt == null) {
            return false;
        }
        return issuedAt.getTime() < changedAt;
    }

    private boolean isTokenRevokedByKick(Claims claims) {
        Object uidObj = claims.get("uid");
        if (uidObj == null) {
            return false;
        }
        Long userId;
        if (uidObj instanceof Number) {
            userId = ((Number) uidObj).longValue();
        } else {
            try {
                userId = Long.parseLong(uidObj.toString());
            } catch (NumberFormatException e) {
                return false;
            }
        }
        Object kickedAtObj = redisTemplate.opsForValue().get(KICKED_KEY_PREFIX + userId);
        if (kickedAtObj == null) {
            return false;
        }
        long kickedAt;
        try {
            kickedAt = Long.parseLong(kickedAtObj.toString());
        } catch (NumberFormatException e) {
            return false;
        }
        Date issuedAt = claims.getIssuedAt();
        if (issuedAt == null) {
            return false;
        }
        return issuedAt.getTime() < kickedAt;
    }
}
