package com.example.backend.common;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Nested
    @DisplayName("handleBusinessException() - 业务异常处理")
    class HandleBusinessExceptionTests {

        @Test
        @DisplayName("返回BusinessException中的code和message")
        void handleBusinessException_shouldReturnCorrectCodeAndMessage() {
            BusinessException ex = new BusinessException(404, "资源不存在");

            ResponseEntity<Result<Void>> response = handler.handleBusinessException(ex);
            Result<Void> result = response.getBody();

            assertNotNull(result);
            assertFalse(result.isSuccess());
            assertEquals(404, result.getCode());
            assertEquals("资源不存在", result.getMessage());
            assertNull(result.getData());
            assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        }

        @Test
        @DisplayName("BusinessException使用默认code时返回400")
        void handleBusinessException_defaultCode_shouldReturn400() {
            BusinessException ex = new BusinessException("参数错误");

            ResponseEntity<Result<Void>> response = handler.handleBusinessException(ex);
            Result<Void> result = response.getBody();

            assertNotNull(result);
            assertFalse(result.isSuccess());
            assertEquals(400, result.getCode());
            assertEquals("参数错误", result.getMessage());
        }
    }

    @Nested
    @DisplayName("handleIllegalState() - 非法状态异常处理")
    class HandleIllegalStateTests {

        @Test
        @DisplayName("返回code 400和异常message")
        void handleIllegalState_shouldReturnCode400() {
            IllegalStateException ex = new IllegalStateException("状态非法");

            ResponseEntity<Result<Void>> response = handler.handleIllegalState(ex);
            Result<Void> result = response.getBody();

            assertNotNull(result);
            assertFalse(result.isSuccess());
            assertEquals(400, result.getCode());
            assertEquals("状态非法", result.getMessage());
            assertNull(result.getData());
            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        }
    }

    @Nested
    @DisplayName("handleIllegalArgument() - 非法参数异常处理")
    class HandleIllegalArgumentTests {

        @Test
        @DisplayName("返回code 400和异常message")
        void handleIllegalArgument_shouldReturnCode400() {
            IllegalArgumentException ex = new IllegalArgumentException("参数不合法");

            ResponseEntity<Result<Void>> response = handler.handleIllegalArgument(ex);
            Result<Void> result = response.getBody();

            assertNotNull(result);
            assertFalse(result.isSuccess());
            assertEquals(400, result.getCode());
            assertEquals("参数不合法", result.getMessage());
            assertNull(result.getData());
            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        }
    }

    @Nested
    @DisplayName("handleAccessDenied() - 权限不足异常处理")
    class HandleAccessDeniedTests {

        @Test
        @DisplayName("返回code 403和权限不足提示")
        void handleAccessDenied_shouldReturnCode403() {
            AccessDeniedException ex = new AccessDeniedException("Access is denied");

            ResponseEntity<Result<Void>> response = handler.handleAccessDenied(ex);
            Result<Void> result = response.getBody();

            assertNotNull(result);
            assertFalse(result.isSuccess());
            assertEquals(403, result.getCode());
            assertEquals("权限不足", result.getMessage());
            assertNull(result.getData());
            assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        }
    }

    @Nested
    @DisplayName("handleRuntime() - 运行时异常处理")
    class HandleRuntimeTests {

        @Test
        @DisplayName("返回code 500和服务器内部错误提示")
        void handleRuntime_shouldReturnCode500() {
            RuntimeException ex = new RuntimeException("数据库连接失败");

            ResponseEntity<Result<Void>> response = handler.handleRuntime(ex);
            Result<Void> result = response.getBody();

            assertNotNull(result);
            assertFalse(result.isSuccess());
            assertEquals(500, result.getCode());
            assertEquals("服务器内部错误", result.getMessage());
            assertNull(result.getData());
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        }
    }

    @Nested
    @DisplayName("handleOther() - 其他异常处理")
    class HandleOtherTests {

        @Test
        @DisplayName("返回code 500和服务器内部错误提示")
        void handleOther_shouldReturnCode500() {
            Exception ex = new Exception("未知错误");

            ResponseEntity<Result<Void>> response = handler.handleOther(ex);
            Result<Void> result = response.getBody();

            assertNotNull(result);
            assertFalse(result.isSuccess());
            assertEquals(500, result.getCode());
            assertEquals("服务器内部错误", result.getMessage());
            assertNull(result.getData());
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        }
    }
}
