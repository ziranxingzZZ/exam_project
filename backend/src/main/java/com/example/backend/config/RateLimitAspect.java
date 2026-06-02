package com.example.backend.config;

import com.example.backend.common.Result;
import com.example.backend.security.ExamUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

@Aspect
@Component
@Slf4j
public class RateLimitAspect {

    private final StringRedisTemplate redisTemplate;

    public RateLimitAspect(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Around("@annotation(com.example.backend.config.RateLimit) || @within(com.example.backend.config.RateLimit)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();

            RateLimit rateLimit = method.getAnnotation(RateLimit.class);
            if (rateLimit == null) {
                rateLimit = joinPoint.getTarget().getClass().getAnnotation(RateLimit.class);
            }
            if (rateLimit == null) {
                return joinPoint.proceed();
            }

            int permits = rateLimit.permits();
            int seconds = rateLimit.seconds();
            String keySuffix = rateLimit.key();

            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) {
                return joinPoint.proceed();
            }
            HttpServletRequest request = attributes.getRequest();
            HttpServletResponse response = attributes.getResponse();

            String path = keySuffix.isEmpty() ? request.getRequestURI() : keySuffix;

            String identity = resolveIdentity(request);

            String redisKey = "rate_limit:" + path + ":" + identity;

            String luaScript = "local current = redis.call('INCR', KEYS[1]) " +
                               "if current == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end " +
                               "return current";
            Long counter = redisTemplate.execute(
                new org.springframework.data.redis.core.script.DefaultRedisScript<>(luaScript, Long.class),
                java.util.List.of(redisKey),
                String.valueOf(seconds)
            );

            Long ttl = redisTemplate.getExpire(redisKey, TimeUnit.SECONDS);

            if (response != null) {
                response.setHeader("X-RateLimit-Limit", String.valueOf(permits));
                response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(0, permits - (counter != null ? counter : 0))));
                response.setHeader("X-RateLimit-Reset", ttl != null ? String.valueOf(ttl) : String.valueOf(seconds));
            }

            if (counter != null && counter > permits) {
                if (response != null) {
                    response.setStatus(429);
                }
                return Result.error(429, "请求过于频繁，请稍后再试");
            }
        } catch (Exception e) {
            log.warn("Rate limit aspect exception, allowing request: {}", e.getMessage());
        }

        return joinPoint.proceed();
    }

    private String resolveIdentity(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof ExamUserDetails userDetails) {
            return "user:" + userDetails.getUserId();
        }
        // 未登录使用 IP - 优先使用直接连接的远程地址，避免 X-Forwarded-For 伪造
        String ip = request.getRemoteAddr();
        // 仅在存在反向代理时信任 X-Forwarded-For 的最后一个 IP（由最近的代理添加）
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] ips = forwarded.split(",");
            if (ips.length > 0) {
                ip = ips[ips.length - 1].trim();
            }
        }
        return "ip:" + ip;
    }
}
