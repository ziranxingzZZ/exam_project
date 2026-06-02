package com.example.backend.security;

import com.example.backend.user.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.IOException;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("JwtAuthenticationFilter 单元测试")
class JwtAuthenticationFilterTest {

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private ExamUserDetailsService userDetailsService;

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private JwtAuthenticationFilter filter;

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        filterChain = mock(FilterChain.class);
        SecurityContextHolder.clearContext();
    }

    private Claims createClaims(String username, Long userId, Date issuedAt) {
        var builder = Jwts.claims().subject(username);
        if (userId != null) {
            builder.add("uid", userId);
        }
        if (issuedAt != null) {
            builder.issuedAt(issuedAt);
        }
        return builder.build();
    }

    private ExamUserDetails createEnabledUserDetails(String username) {
        return new ExamUserDetails(1L, username, "hash", Role.STUDENT, 1, null, List.of());
    }

    private ExamUserDetails createDisabledUserDetails(String username) {
        return new ExamUserDetails(1L, username, "hash", Role.STUDENT, 0, null, List.of());
    }

    @Nested
    @DisplayName("有效Token场景")
    class ValidTokenTests {

        @Test
        @DisplayName("有效Token应设置SecurityContext")
        void validToken_setsSecurityContext() throws ServletException, IOException {
            String token = "valid.jwt.token";
            Claims claims = createClaims("testuser", 1L, new Date());
            ExamUserDetails userDetails = createEnabledUserDetails("testuser");

            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            when(jwtTokenService.parseClaims(token)).thenReturn(claims);
            when(tokenBlacklistService.isBlacklisted(token)).thenReturn(false);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(anyString())).thenReturn(null);
            when(userDetailsService.loadUserByUsername("testuser")).thenReturn(userDetails);

            filter.doFilterInternal(request, response, filterChain);

            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            assertNotNull(authentication, "有效Token应设置认证信息");
            assertEquals("testuser", authentication.getName(), "认证用户名应匹配");
            verify(filterChain).doFilter(request, response);
        }
    }

    @Nested
    @DisplayName("无Authorization头场景")
    class NoAuthHeaderTests {

        @Test
        @DisplayName("无Authorization头应继续过滤器链且不设置认证")
        void noAuthHeader_continuesWithoutAuth() throws ServletException, IOException {
            filter.doFilterInternal(request, response, filterChain);

            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "无Authorization头不应设置认证信息");
            verify(filterChain).doFilter(request, response);
            verifyNoInteractions(jwtTokenService, userDetailsService, tokenBlacklistService);
        }
    }

    @Nested
    @DisplayName("无效Token格式场景")
    class InvalidTokenFormatTests {

        @Test
        @DisplayName("无效Token格式应清除SecurityContext并继续过滤器链")
        void invalidTokenFormat_clearsContextAndContinues() throws ServletException, IOException {
            String token = "invalid.token";
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            when(jwtTokenService.parseClaims(token)).thenThrow(new RuntimeException("Invalid token"));

            filter.doFilterInternal(request, response, filterChain);

            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "无效Token不应设置认证信息");
            verify(filterChain).doFilter(request, response);
        }
    }

    @Nested
    @DisplayName("过期Token场景")
    class ExpiredTokenTests {

        @Test
        @DisplayName("过期Token应清除SecurityContext并继续过滤器链")
        void expiredToken_clearsContextAndContinues() throws ServletException, IOException {
            String token = "expired.jwt.token";
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            when(jwtTokenService.parseClaims(token)).thenThrow(new RuntimeException("Token expired"));

            filter.doFilterInternal(request, response, filterChain);

            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "过期Token不应设置认证信息");
            verify(filterChain).doFilter(request, response);
        }
    }

    @Nested
    @DisplayName("黑名单Token场景")
    class BlacklistedTokenTests {

        @Test
        @DisplayName("黑名单Token应清除SecurityContext并继续过滤器链")
        void blacklistedToken_clearsContextAndContinues() throws ServletException, IOException {
            String token = "blacklisted.jwt.token";
            Claims claims = createClaims("testuser", 1L, new Date());
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            when(jwtTokenService.parseClaims(token)).thenReturn(claims);
            when(tokenBlacklistService.isBlacklisted(token)).thenReturn(true);

            filter.doFilterInternal(request, response, filterChain);

            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "黑名单Token不应设置认证信息");
            verify(filterChain).doFilter(request, response);
            verify(userDetailsService, never()).loadUserByUsername(anyString());
        }
    }

    @Nested
    @DisplayName("公共路径场景")
    class PublicPathTests {

        @Test
        @DisplayName("公共路径应跳过认证直接继续过滤器链")
        void publicPath_skipsAuthentication() throws ServletException, IOException {
            request.setRequestURI("/api/auth/login");

            filter.doFilterInternal(request, response, filterChain);

            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "公共路径不应设置认证信息");
            verify(filterChain).doFilter(request, response);
            verifyNoInteractions(jwtTokenService, userDetailsService, tokenBlacklistService);
        }
    }

    @Nested
    @DisplayName("无Bearer前缀场景")
    class NoBearerPrefixTests {

        @Test
        @DisplayName("Token无Bearer前缀应继续过滤器链且不设置认证")
        void tokenWithoutBearerPrefix_continuesWithoutAuth() throws ServletException, IOException {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz");

            filter.doFilterInternal(request, response, filterChain);

            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "无Bearer前缀不应设置认证信息");
            verify(filterChain).doFilter(request, response);
            verifyNoInteractions(jwtTokenService, userDetailsService, tokenBlacklistService);
        }
    }

    @Nested
    @DisplayName("密码修改导致Token失效场景")
    class PasswordChangeRevokedTokenTests {

        @Test
        @DisplayName("密码修改后签发的旧Token应清除SecurityContext")
        void tokenRevokedByPasswordChange_clearsContext() throws ServletException, IOException {
            String token = "revoked.jwt.token";
            long oldIssuedAt = System.currentTimeMillis() - 100000;
            Claims claims = createClaims("testuser", 1L, new Date(oldIssuedAt));
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

            when(jwtTokenService.parseClaims(token)).thenReturn(claims);
            when(tokenBlacklistService.isBlacklisted(token)).thenReturn(false);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("user:password:changed:1")).thenReturn(String.valueOf(System.currentTimeMillis()));

            filter.doFilterInternal(request, response, filterChain);

            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "密码修改后的旧Token不应设置认证信息");
            verify(filterChain).doFilter(request, response);
            verify(userDetailsService, never()).loadUserByUsername(anyString());
        }

        @Test
        @DisplayName("密码修改前签发的Token应正常设置认证")
        void tokenBeforePasswordChange_setsAuth() throws ServletException, IOException {
            String token = "valid.jwt.token";
            long recentIssuedAt = System.currentTimeMillis();
            Claims claims = createClaims("testuser", 1L, new Date(recentIssuedAt));
            ExamUserDetails userDetails = createEnabledUserDetails("testuser");
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

            when(jwtTokenService.parseClaims(token)).thenReturn(claims);
            when(tokenBlacklistService.isBlacklisted(token)).thenReturn(false);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("user:password:changed:1")).thenReturn(String.valueOf(recentIssuedAt - 100000));
            when(userDetailsService.loadUserByUsername("testuser")).thenReturn(userDetails);

            filter.doFilterInternal(request, response, filterChain);

            assertNotNull(SecurityContextHolder.getContext().getAuthentication(),
                    "密码修改前签发的Token应设置认证信息");
            verify(filterChain).doFilter(request, response);
        }
    }

    @Nested
    @DisplayName("禁用用户场景")
    class DisabledUserTests {

        @Test
        @DisplayName("禁用用户Token应返回401且中断过滤器链")
        void disabledUser_returns401AndStopsChain() throws ServletException, IOException {
            String token = "disabled.user.token";
            Claims claims = createClaims("disableduser", 1L, new Date());
            ExamUserDetails userDetails = createDisabledUserDetails("disableduser");
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

            when(jwtTokenService.parseClaims(token)).thenReturn(claims);
            when(tokenBlacklistService.isBlacklisted(token)).thenReturn(false);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get(anyString())).thenReturn(null);
            when(userDetailsService.loadUserByUsername("disableduser")).thenReturn(userDetails);

            filter.doFilterInternal(request, response, filterChain);

            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "禁用用户不应设置认证信息");
            assertEquals(401, response.getStatus(), "禁用用户应返回401状态码");
            verify(filterChain, never()).doFilter(request, response);
        }
    }
}
