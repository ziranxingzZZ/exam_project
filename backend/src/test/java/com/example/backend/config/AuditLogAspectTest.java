package com.example.backend.config;

import com.example.backend.common.AuditLog;
import com.example.backend.common.OperationLog;
import com.example.backend.common.OperationLogService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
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
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditLogAspectTest {

    @Mock
    private OperationLogService operationLogService;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private ProceedingJoinPoint joinPoint;

    @Mock
    private MethodSignature methodSignature;

    @Mock
    private HttpServletRequest httpServletRequest;

    private AuditLogAspect auditLogAspect;

    private MockedStatic<SecurityUtil> securityUtilMock;

    @BeforeEach
    void setUp() {
        auditLogAspect = new AuditLogAspect(operationLogService, objectMapper);
        securityUtilMock = mockStatic(SecurityUtil.class);
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
        RequestContextHolder.resetRequestAttributes();
    }

    // ─── 辅助方法 ───────────────────────────────────────────────

    private ExamUserDetails currentUser() {
        return new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
    }

    private void setupRequestContext() {
        ServletRequestAttributes attributes = new ServletRequestAttributes(httpServletRequest);
        RequestContextHolder.setRequestAttributes(attributes);
    }

    private void setupMethodSignature() throws Exception {
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getDeclaringTypeName()).thenReturn("com.example.backend.exam.ExamController");
        when(methodSignature.getName()).thenReturn("createExam");

        // 获取一个带有 @AuditLog 注解的真实方法
        Method annotatedMethod = AuditLogTarget.class.getMethod("annotatedMethod");
        when(methodSignature.getMethod()).thenReturn(annotatedMethod);
    }

    private void setupMethodSignatureWithoutAnnotation() throws Exception {
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getDeclaringTypeName()).thenReturn("com.example.backend.exam.ExamController");
        when(methodSignature.getName()).thenReturn("noAnnotationMethod");

        Method noAnnotationMethod = AuditLogTarget.class.getMethod("noAnnotationMethod");
        when(methodSignature.getMethod()).thenReturn(noAnnotationMethod);
    }

    // 用于提供带 @AuditLog 注解的方法的辅助类
    public static class AuditLogTarget {
        @AuditLog(module = "考试管理", operation = "创建考试")
        public void annotatedMethod() {}

        public void noAnnotationMethod() {}
    }

    // ════════════════════════════════════════════════════════════════════
    //  方法正常执行时的日志记录
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("方法正常执行时的日志记录")
    class SuccessfulExecutionTests {

        @Test
        @DisplayName("方法正常执行时应保存操作日志")
        void shouldSaveOperationLogOnSuccess() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{"参数1"});
            when(joinPoint.proceed()).thenReturn("执行结果");
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("192.168.1.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("Mozilla/5.0");

            Object result = auditLogAspect.around(joinPoint);

            assertEquals("执行结果", result);
            verify(operationLogService).save(any(OperationLog.class));
        }

        @Test
        @DisplayName("日志应包含正确的用户信息")
        void shouldContainCorrectUserInfo() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("10.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            OperationLog log = captor.getValue();
            assertEquals(1L, log.getUserId());
            assertEquals("admin", log.getUsername());
        }

        @Test
        @DisplayName("日志应包含正确的方法名")
        void shouldContainCorrectMethodName() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            OperationLog log = captor.getValue();
            assertEquals("com.example.backend.exam.ExamController.createExam", log.getMethod());
        }

        @Test
        @DisplayName("日志应包含正确的IP地址")
        void shouldContainCorrectIpAddress() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn("203.0.113.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            OperationLog log = captor.getValue();
            assertEquals("203.0.113.1", log.getIpAddress());
        }

        @Test
        @DisplayName("日志应包含注解中的模块和操作信息")
        void shouldContainAnnotationModuleAndOperation() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            OperationLog log = captor.getValue();
            assertEquals("考试管理", log.getModule());
            assertEquals("创建考试", log.getOperation());
        }

        @Test
        @DisplayName("日志状态应为1表示成功")
        void shouldSetStatusToSuccess() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertEquals(1, captor.getValue().getStatus());
        }

        @Test
        @DisplayName("日志应记录执行时间")
        void shouldRecordExecutionTime() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertNotNull(captor.getValue().getExecutionTime());
            assertTrue(captor.getValue().getExecutionTime() >= 0);
        }

        @Test
        @DisplayName("日志应记录User-Agent")
        void shouldRecordUserAgent() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("Chrome/120.0");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertEquals("Chrome/120.0", captor.getValue().getUserAgent());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  目标方法抛出异常时的日志记录
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("目标方法抛出异常时的日志记录")
    class ExceptionExecutionTests {

        @Test
        @DisplayName("目标方法抛出异常时仍应保存日志")
        void shouldSaveLogWhenTargetThrows() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenThrow(new RuntimeException("考试创建失败"));
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            assertThrows(RuntimeException.class, () -> auditLogAspect.around(joinPoint));

            verify(operationLogService).save(any(OperationLog.class));
        }

        @Test
        @DisplayName("异常时日志状态应为0表示失败")
        void shouldSetStatusToFailOnException() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenThrow(new RuntimeException("操作失败"));
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            assertThrows(RuntimeException.class, () -> auditLogAspect.around(joinPoint));

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertEquals(0, captor.getValue().getStatus());
        }

        @Test
        @DisplayName("异常时日志应记录错误信息")
        void shouldRecordErrorMessageOnException() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenThrow(new RuntimeException("考试创建失败"));
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            assertThrows(RuntimeException.class, () -> auditLogAspect.around(joinPoint));

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertEquals("考试创建失败", captor.getValue().getErrorMessage());
        }

        @Test
        @DisplayName("异常时应继续向上抛出原始异常")
        void shouldRethrowOriginalException() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            RuntimeException original = new RuntimeException("原始异常");
            when(joinPoint.proceed()).thenThrow(original);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            RuntimeException thrown = assertThrows(RuntimeException.class, () -> auditLogAspect.around(joinPoint));
            assertSame(original, thrown);
        }

        @Test
        @DisplayName("异常信息超过200字符时应截断")
        void shouldTruncateLongErrorMessage() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            String longMsg = "A".repeat(300);
            when(joinPoint.proceed()).thenThrow(new RuntimeException(longMsg));
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            assertThrows(RuntimeException.class, () -> auditLogAspect.around(joinPoint));

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            String errorMsg = captor.getValue().getErrorMessage();
            assertEquals(200, errorMsg.length());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  无认证用户场景
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("无认证用户场景")
    class NoAuthenticatedUserTests {

        @Test
        @DisplayName("无认证用户时应继续执行但不记录用户信息")
        void shouldProceedWithoutUserInfoWhenNoAuth() throws Throwable {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow)
                    .thenThrow(new IllegalStateException("未登录"));
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn("结果");
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            Object result = auditLogAspect.around(joinPoint);

            assertEquals("结果", result);
            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            OperationLog log = captor.getValue();
            assertNull(log.getUserId());
            assertNull(log.getUsername());
        }

        @Test
        @DisplayName("无认证用户时日志状态仍应为1表示成功")
        void shouldStillSetSuccessStatusWithoutAuth() throws Throwable {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow)
                    .thenThrow(new IllegalStateException("未登录"));
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn("结果");
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertEquals(1, captor.getValue().getStatus());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  IP地址解析
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("IP地址解析")
    class IpAddressResolutionTests {

        private void setupSuccessContext() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");
        }

        @Test
        @DisplayName("X-Forwarded-For头存在时应使用该IP")
        void shouldUseXForwardedForIp() throws Throwable {
            setupSuccessContext();
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn("203.0.113.50");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertEquals("203.0.113.50", captor.getValue().getIpAddress());
        }

        @Test
        @DisplayName("X-Forwarded-For包含多个IP时应取第一个")
        void shouldTakeFirstIpFromXForwardedFor() throws Throwable {
            setupSuccessContext();
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn("203.0.113.50, 70.41.3.18");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertEquals("203.0.113.50", captor.getValue().getIpAddress());
        }

        @Test
        @DisplayName("X-Forwarded-For为unknown时应使用X-Real-IP")
        void shouldUseXRealIpWhenXForwardedForIsUnknown() throws Throwable {
            setupSuccessContext();
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn("unknown");
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn("10.0.0.5");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertEquals("10.0.0.5", captor.getValue().getIpAddress());
        }

        @Test
        @DisplayName("代理头都为空时应使用remoteAddr")
        void shouldUseRemoteAddrWhenNoProxyHeaders() throws Throwable {
            setupSuccessContext();
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("192.168.0.100");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertEquals("192.168.0.100", captor.getValue().getIpAddress());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  参数处理
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("参数处理")
    class ParameterHandlingTests {

        private void setupSuccessContext() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");
        }

        @Test
        @DisplayName("有参数时应记录参数信息")
        void shouldRecordParamsWhenPresent() throws Throwable {
            setupSuccessContext();
            when(joinPoint.getArgs()).thenReturn(new Object[]{"考试名称", 100});

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertNotNull(captor.getValue().getParams());
            assertTrue(captor.getValue().getParams().contains("考试名称"));
        }

        @Test
        @DisplayName("无参数时不应记录参数信息")
        void shouldNotRecordParamsWhenEmpty() throws Throwable {
            setupSuccessContext();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertNull(captor.getValue().getParams());
        }

        @Test
        @DisplayName("参数中敏感字段应被脱敏")
        void shouldMaskSensitiveFieldsInParams() throws Throwable {
            setupSuccessContext();
            when(joinPoint.getArgs()).thenReturn(new Object[]{"password=secret123"});

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            String params = captor.getValue().getParams();
            assertNotNull(params);
            assertFalse(params.contains("secret123"));
            assertTrue(params.contains("***"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  无HTTP请求上下文场景
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("无HTTP请求上下文场景")
    class NoRequestContextTests {

        @Test
        @DisplayName("无请求上下文时仍应正常执行并保存日志")
        void shouldProceedWithoutRequestContext() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            // 不设置 RequestContextHolder
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn("结果");

            Object result = auditLogAspect.around(joinPoint);

            assertEquals("结果", result);
            verify(operationLogService).save(any(OperationLog.class));
        }

        @Test
        @DisplayName("无请求上下文时IP地址和User-Agent应为null")
        void shouldHaveNullIpAndUserAgentWithoutRequestContext() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            assertNull(captor.getValue().getIpAddress());
            assertNull(captor.getValue().getUserAgent());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  日志保存失败场景
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("日志保存失败场景")
    class LogSaveFailureTests {

        @Test
        @DisplayName("日志保存失败时不应影响方法正常返回")
        void shouldNotAffectReturnWhenSaveFails() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn("执行结果");
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");
            doThrow(new RuntimeException("数据库异常")).when(operationLogService).save(any(OperationLog.class));

            Object result = auditLogAspect.around(joinPoint);

            assertEquals("执行结果", result);
        }

        @Test
        @DisplayName("日志保存失败时不应吞掉目标方法的异常")
        void shouldStillRethrowWhenSaveFailsOnException() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignature();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenThrow(new RuntimeException("业务异常"));
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");
            doThrow(new RuntimeException("数据库异常")).when(operationLogService).save(any(OperationLog.class));

            RuntimeException thrown = assertThrows(RuntimeException.class, () -> auditLogAspect.around(joinPoint));
            assertEquals("业务异常", thrown.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  无@AuditLog注解场景
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("无@AuditLog注解场景")
    class NoAuditLogAnnotationTests {

        @Test
        @DisplayName("方法无@AuditLog注解时模块和操作应为null")
        void shouldHaveNullModuleAndOperationWithoutAnnotation() throws Throwable {
            ExamUserDetails user = currentUser();
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(user);
            setupRequestContext();
            setupMethodSignatureWithoutAnnotation();
            when(joinPoint.getArgs()).thenReturn(new Object[]{});
            when(joinPoint.proceed()).thenReturn(null);
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getHeader("X-Real-IP")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(httpServletRequest.getHeader("User-Agent")).thenReturn("TestAgent");

            auditLogAspect.around(joinPoint);

            ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogService).save(captor.capture());
            OperationLog log = captor.getValue();
            assertNull(log.getModule());
            assertNull(log.getOperation());
        }
    }
}
