package com.example.backend.config;

import com.example.backend.common.Result;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RateLimitAspectTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ProceedingJoinPoint joinPoint;

    @Mock
    private MethodSignature methodSignature;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private SecurityContext securityContext;

    private RateLimitAspect rateLimitAspect;

    private MockedStatic<SecurityContextHolder> securityContextHolderMock;

    @BeforeEach
    void setUp() {
        rateLimitAspect = new RateLimitAspect(redisTemplate);
        securityContextHolderMock = mockStatic(SecurityContextHolder.class);
        securityContextHolderMock.when(SecurityContextHolder::getContext).thenReturn(securityContext);
    }

    @AfterEach
    void tearDown() {
        securityContextHolderMock.close();
        RequestContextHolder.resetRequestAttributes();
    }

    // ─── 辅助方法 ───────────────────────────────────────────────

    private ExamUserDetails authenticatedUser() {
        return new ExamUserDetails(42L, "testuser", "hash", Role.STUDENT, 1, null, List.of());
    }

    private void setupRequestContext() {
        ServletRequestAttributes attributes = new ServletRequestAttributes(request, response);
        RequestContextHolder.setRequestAttributes(attributes);
    }

    private void setupMethodWithRateLimit() throws Exception {
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        Method annotatedMethod = RateLimitTarget.class.getMethod("rateLimitedMethod");
        when(methodSignature.getMethod()).thenReturn(annotatedMethod);
        lenient().when(joinPoint.getTarget()).thenReturn(new RateLimitTarget());
    }

    private void setupMethodWithCustomKeyRateLimit() throws Exception {
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        Method annotatedMethod = RateLimitTarget.class.getMethod("customKeyMethod");
        when(methodSignature.getMethod()).thenReturn(annotatedMethod);
        lenient().when(joinPoint.getTarget()).thenReturn(new RateLimitTarget());
    }

    private void setupMethodWithoutRateLimit() throws Exception {
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        Method noAnnotationMethod = RateLimitTarget.class.getMethod("noAnnotationMethod");
        when(methodSignature.getMethod()).thenReturn(noAnnotationMethod);
        lenient().when(joinPoint.getTarget()).thenReturn(new RateLimitTarget());
    }

    private void setupAnonymousUser() {
        when(securityContext.getAuthentication()).thenReturn(null);
    }

    private void setupAuthenticatedUser() {
        ExamUserDetails userDetails = authenticatedUser();
        Authentication authentication = mock(Authentication.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(userDetails);
    }

    private void setupAnonymousAuthentication() {
        Authentication authentication = mock(Authentication.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn("anonymousUser");
    }

    @SuppressWarnings("unchecked")
    private String captureRedisKey() {
        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        verify(redisTemplate).execute(any(DefaultRedisScript.class), keysCaptor.capture(), any(String.class));
        List<String> keys = keysCaptor.getValue();
        return keys.isEmpty() ? "" : keys.get(0);
    }

    // 用于提供带 @RateLimit 注解的方法的辅助类
    public static class RateLimitTarget {
        @RateLimit(permits = 5, seconds = 60)
        public void rateLimitedMethod() {}

        @RateLimit(permits = 10, seconds = 30, key = "custom-api")
        public void customKeyMethod() {}

        public void noAnnotationMethod() {}
    }

    // ════════════════════════════════════════════════════════════════════
    //  未超限场景
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("未超限场景")
    class UnderLimitTests {

        @Test
        @DisplayName("未超限时应正常执行目标方法")
        void shouldProceedWhenUnderLimit() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(60L);
            when(joinPoint.proceed()).thenReturn("执行结果");

            Object result = rateLimitAspect.around(joinPoint);

            assertEquals("执行结果", result);
            verify(joinPoint).proceed();
        }

        @Test
        @DisplayName("未超限时应设置正确的响应头")
        void shouldSetHeadersWhenUnderLimit() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(2L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(55L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            verify(response).setHeader("X-RateLimit-Limit", "5");
            verify(response).setHeader("X-RateLimit-Remaining", "3");
            verify(response).setHeader("X-RateLimit-Reset", "55");
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  超限场景
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("超限场景")
    class OverLimitTests {

        @Test
        @DisplayName("超限时应返回429错误")
        void shouldReturn429WhenOverLimit() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(6L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(50L);

            Object result = rateLimitAspect.around(joinPoint);

            assertInstanceOf(Result.class, result);
            Result<?> errorResult = (Result<?>) result;
            assertEquals(429, errorResult.getCode());
            assertEquals("请求过于频繁，请稍后再试", errorResult.getMessage());
        }

        @Test
        @DisplayName("超限时应设置响应状态码429")
        void shouldSetResponseStatus429WhenOverLimit() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(6L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(50L);

            rateLimitAspect.around(joinPoint);

            verify(response).setStatus(429);
        }

        @Test
        @DisplayName("超限时应设置响应头")
        void shouldSetHeadersWhenOverLimit() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(6L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(50L);

            rateLimitAspect.around(joinPoint);

            verify(response).setHeader("X-RateLimit-Limit", "5");
            verify(response).setHeader("X-RateLimit-Remaining", "0");
            verify(response).setHeader("X-RateLimit-Reset", "50");
        }

        @Test
        @DisplayName("超限时不应执行目标方法")
        void shouldNotProceedWhenOverLimit() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(6L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(50L);

            rateLimitAspect.around(joinPoint);

            verify(joinPoint, never()).proceed();
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  无请求上下文场景
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("无请求上下文场景")
    class NoRequestContextTests {

        @Test
        @DisplayName("无请求上下文时应直接执行目标方法")
        void shouldProceedWithoutRateLimitingWhenNoRequestContext() throws Throwable {
            // 不设置 RequestContextHolder
            setupMethodWithRateLimit();
            when(joinPoint.proceed()).thenReturn("结果");

            Object result = rateLimitAspect.around(joinPoint);

            assertEquals("结果", result);
            verify(joinPoint).proceed();
            verify(redisTemplate, never()).execute(any(DefaultRedisScript.class), any(List.class), any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  无@RateLimit注解场景
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("无@RateLimit注解场景")
    class NoRateLimitAnnotationTests {

        @Test
        @DisplayName("方法无@RateLimit注解时应直接执行目标方法")
        void shouldProceedNormallyWithoutAnnotation() throws Throwable {
            setupRequestContext();
            setupMethodWithoutRateLimit();
            when(joinPoint.proceed()).thenReturn("结果");

            Object result = rateLimitAspect.around(joinPoint);

            assertEquals("结果", result);
            verify(joinPoint).proceed();
            verify(redisTemplate, never()).execute(any(DefaultRedisScript.class), any(List.class), any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  Redis异常场景
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Redis异常场景")
    class RedisExceptionTests {

        @Test
        @DisplayName("Redis异常时应放行请求（fail-open）")
        void shouldProceedWhenRedisException() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any()))
                    .thenThrow(new RuntimeException("Redis连接失败"));
            when(joinPoint.proceed()).thenReturn("执行结果");

            Object result = rateLimitAspect.around(joinPoint);

            assertEquals("执行结果", result);
            verify(joinPoint).proceed();
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  用户身份识别
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("用户身份识别")
    class IdentityResolutionTests {

        @Test
        @DisplayName("已认证用户应使用 user:userId 作为标识")
        void shouldUseUserIdForAuthenticatedUser() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAuthenticatedUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(60L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            String redisKey = captureRedisKey();
            assertTrue(redisKey.contains("user:42"), "Redis key 应包含 user:42，实际为: " + redisKey);
        }

        @Test
        @DisplayName("匿名用户应使用 ip:remoteAddr 作为标识")
        void shouldUseIpForAnonymousUser() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("192.168.1.100");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(60L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            String redisKey = captureRedisKey();
            assertTrue(redisKey.contains("ip:192.168.1.100"), "Redis key 应包含 ip:192.168.1.100，实际为: " + redisKey);
        }

        @Test
        @DisplayName("认证主体非ExamUserDetails时应使用IP标识")
        void shouldUseIpWhenPrincipalIsNotExamUserDetails() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousAuthentication();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("10.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(60L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            String redisKey = captureRedisKey();
            assertTrue(redisKey.contains("ip:10.0.0.1"), "Redis key 应包含 ip:10.0.0.1，实际为: " + redisKey);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  X-Forwarded-For 处理
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("X-Forwarded-For 处理")
    class XForwardedForTests {

        @Test
        @DisplayName("X-Forwarded-For存在时应使用最后一个IP")
        void shouldUseLastIpFromXForwardedFor() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("10.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.50, 70.41.3.18");
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(60L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            String redisKey = captureRedisKey();
            assertTrue(redisKey.contains("ip:70.41.3.18"), "Redis key 应包含最后一个IP 70.41.3.18，实际为: " + redisKey);
        }

        @Test
        @DisplayName("X-Forwarded-For为单个IP时应使用该IP")
        void shouldUseSingleIpFromXForwardedFor() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("10.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.50");
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(60L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            String redisKey = captureRedisKey();
            assertTrue(redisKey.contains("ip:203.0.113.50"), "Redis key 应包含 ip:203.0.113.50，实际为: " + redisKey);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  自定义key后缀
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("自定义key后缀")
    class CustomKeySuffixTests {

        @Test
        @DisplayName("自定义key时应使用自定义key而非URI")
        void shouldUseCustomKeyInsteadOfUri() throws Throwable {
            setupRequestContext();
            setupMethodWithCustomKeyRateLimit();
            setupAnonymousUser();
            lenient().when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(30L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            String redisKey = captureRedisKey();
            assertTrue(redisKey.contains("custom-api"), "Redis key 应包含自定义key custom-api，实际为: " + redisKey);
            assertFalse(redisKey.contains("/api/test"), "Redis key 不应包含URI /api/test，实际为: " + redisKey);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  响应头设置
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("响应头设置")
    class ResponseHeaderTests {

        @Test
        @DisplayName("应正确设置X-RateLimit-Limit响应头")
        void shouldSetRateLimitLimitHeader() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(60L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            verify(response).setHeader("X-RateLimit-Limit", "5");
        }

        @Test
        @DisplayName("应正确设置X-RateLimit-Remaining响应头")
        void shouldSetRateLimitRemainingHeader() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(3L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(45L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            verify(response).setHeader("X-RateLimit-Remaining", "2");
        }

        @Test
        @DisplayName("应正确设置X-RateLimit-Reset响应头")
        void shouldSetRateLimitResetHeader() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/test");
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(58L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            verify(response).setHeader("X-RateLimit-Reset", "58");
        }

        @Test
        @DisplayName("Redis key格式应为 rate_limit:path:identity")
        void shouldBuildCorrectRedisKey() throws Throwable {
            setupRequestContext();
            setupMethodWithRateLimit();
            setupAnonymousUser();
            when(request.getRequestURI()).thenReturn("/api/exams");
            when(request.getRemoteAddr()).thenReturn("192.168.1.1");
            when(request.getHeader("X-Forwarded-For")).thenReturn(null);
            when(redisTemplate.execute(any(DefaultRedisScript.class), any(List.class), any())).thenReturn(1L);
            when(redisTemplate.getExpire(anyString(), eq(TimeUnit.SECONDS))).thenReturn(60L);
            when(joinPoint.proceed()).thenReturn("结果");

            rateLimitAspect.around(joinPoint);

            String redisKey = captureRedisKey();
            assertEquals("rate_limit:/api/exams:ip:192.168.1.1", redisKey);
        }
    }
}
