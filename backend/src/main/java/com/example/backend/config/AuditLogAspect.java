package com.example.backend.config;

import com.example.backend.common.AuditLog;
import com.example.backend.common.OperationLog;
import com.example.backend.common.OperationLogService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.Arrays;

@Slf4j
@Aspect
@Component
public class AuditLogAspect {
    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;

    public AuditLogAspect(OperationLogService operationLogService, ObjectMapper objectMapper) {
        this.operationLogService = operationLogService;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(com.example.backend.common.AuditLog)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTime = System.currentTimeMillis();
        OperationLog auditLog = new OperationLog();
        
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                auditLog.setIpAddress(getClientIp(request));
                auditLog.setUserAgent(request.getHeader("User-Agent"));
            }

            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            AuditLog auditLogAnnotation = method.getAnnotation(AuditLog.class);
            
            if (auditLogAnnotation != null) {
                auditLog.setModule(auditLogAnnotation.module());
                auditLog.setOperation(auditLogAnnotation.operation());
            }
            
            auditLog.setMethod(signature.getDeclaringTypeName() + "." + signature.getName());
            
            try {
                Object[] args = joinPoint.getArgs();
                if (args.length > 0) {
                    String paramsStr = Arrays.toString(args);
                    if (paramsStr.length() > 2000) {
                        paramsStr = paramsStr.substring(0, 2000) + "...(truncated)";
                    }
                    paramsStr = paramsStr.replaceAll("(?i)(password|token|secret|key|credential)\\s*=\\s*[^,}\\]]+", "$1=***");
                    auditLog.setParams(paramsStr);
                }
            } catch (Exception e) {
                log.warn("Failed to serialize params", e);
            }

            try {
                ExamUserDetails currentUser = SecurityUtil.currentUserOrThrow();
                auditLog.setUserId(currentUser.getUserId());
                auditLog.setUsername(currentUser.getUsername());
            } catch (Exception e) {
                log.debug("No authenticated user found for audit log");
            }

            Object result = joinPoint.proceed();
            
            auditLog.setStatus(1);
            auditLog.setExecutionTime(System.currentTimeMillis() - startTime);
            try {
                operationLogService.save(auditLog);
            } catch (Exception saveEx) {
                log.error("Failed to save audit log", saveEx);
            }
            
            return result;
        } catch (Throwable e) {
            auditLog.setStatus(0);
            String errorMsg = e.getMessage();
            if (errorMsg != null && errorMsg.length() > 200) {
                errorMsg = errorMsg.substring(0, 200);
            }
            auditLog.setErrorMessage(errorMsg);
            auditLog.setExecutionTime(System.currentTimeMillis() - startTime);
            try {
                operationLogService.save(auditLog);
            } catch (Exception saveEx) {
                log.error("Failed to save audit log", saveEx);
            }
            throw e;
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
