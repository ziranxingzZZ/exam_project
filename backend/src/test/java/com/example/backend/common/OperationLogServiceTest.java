package com.example.backend.common;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.OperationLogMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OperationLogServiceTest {

    @Mock
    private OperationLogMapper operationLogMapper;

    @InjectMocks
    private OperationLogService operationLogService;

    private ExamUserDetails adminActor;
    private ExamUserDetails teacherActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() {
        adminActor = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        teacherActor = new ExamUserDetails(2L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        studentActor = new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());
    }

    // ==================== save 测试 ====================

    @Nested
    @DisplayName("保存日志")
    class SaveTest {

        @Test
        @DisplayName("保存日志应调用insert并设置时间")
        void save_shouldInsertAndSetTime() {
            OperationLog log = buildOperationLog(null);

            operationLogService.save(log);

            assertNotNull(log.getCreatedAt());
            verify(operationLogMapper).insert(log);
        }
    }

    // ==================== list 测试 ====================

    @Nested
    @DisplayName("查询日志列表")
    class ListTest {

        @Test
        @DisplayName("管理员查询日志列表应返回结果")
        void list_asAdmin_shouldReturnList() {
            OperationLog log = buildOperationLog(1L);
            when(operationLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(log));

            List<OperationLog> result = operationLogService.list(adminActor);

            assertEquals(1, result.size());
            verify(operationLogMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("非管理员查询日志列表应抛出异常")
        void list_asNonAdmin_shouldThrow() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> operationLogService.list(teacherActor));
            assertTrue(ex.getMessage().contains("权限不足"));
        }
    }

    // ==================== search 测试 ====================

    @Nested
    @DisplayName("搜索日志")
    class SearchTest {

        @Test
        @DisplayName("按用户ID搜索日志")
        void search_byUserId_shouldFilter() {
            OperationLog log = buildOperationLog(1L);
            when(operationLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(log));

            List<OperationLog> result = operationLogService.search(adminActor, 2L, null, null, null);

            assertEquals(1, result.size());
            verify(operationLogMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("按模块搜索日志")
        void search_byModule_shouldFilter() {
            when(operationLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<OperationLog> result = operationLogService.search(adminActor, null, "user", null, null);

            assertTrue(result.isEmpty());
            verify(operationLogMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("按时间范围搜索日志")
        void search_byTimeRange_shouldFilter() {
            LocalDateTime start = LocalDateTime.now().minusDays(7);
            LocalDateTime end = LocalDateTime.now();
            when(operationLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<OperationLog> result = operationLogService.search(adminActor, null, null, start, end);

            assertTrue(result.isEmpty());
            verify(operationLogMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("组合条件搜索日志")
        void search_withAllFilters_shouldApplyAllConditions() {
            OperationLog log = buildOperationLog(1L);
            when(operationLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(log));

            List<OperationLog> result = operationLogService.search(adminActor, 2L, "auth",
                    LocalDateTime.now().minusDays(30), LocalDateTime.now());

            assertEquals(1, result.size());
        }

        @Test
        @DisplayName("非管理员搜索应抛出异常")
        void search_asNonAdmin_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.search(studentActor, null, null, null, null));
        }
    }

    // ==================== searchPaged 测试 ====================

    @Nested
    @DisplayName("分页搜索日志")
    class SearchPagedTest {

        @Test
        @DisplayName("分页搜索应返回分页结果")
        void searchPaged_shouldReturnPageResult() {
            OperationLog log = buildOperationLog(1L);
            when(operationLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(10L);
            when(operationLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(log));

            PageResult<OperationLog> result = operationLogService.searchPaged(
                    adminActor, null, null, null, null, 1, 10);

            assertTrue(result.isSuccess());
            assertEquals(10, result.getTotal());
            assertEquals(1, result.getPage());
            assertEquals(10, result.getSize());
            assertEquals(1, result.getRecords().size());
        }

        @Test
        @DisplayName("页码小于等于0时应归一化为1")
        void searchPaged_pageLessThanOne_shouldNormalizeTo1() {
            when(operationLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);
            when(operationLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            PageResult<OperationLog> result = operationLogService.searchPaged(
                    adminActor, null, null, null, null, 0, 10);

            assertEquals(1, result.getPage());
        }

        @Test
        @DisplayName("每页大小超过上限时应限制为200")
        void searchPaged_sizeOverMax_shouldNormalizeTo200() {
            when(operationLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(100L);
            when(operationLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            PageResult<OperationLog> result = operationLogService.searchPaged(
                    adminActor, null, null, null, null, 1, 500);

            assertEquals(200, result.getSize());
        }

        @Test
        @DisplayName("非管理员分页搜索应抛出异常")
        void searchPaged_asNonAdmin_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.searchPaged(teacherActor, null, null, null, null, 1, 10));
        }
    }

    // ==================== getByIdOrThrow 测试 ====================

    @Nested
    @DisplayName("根据ID获取日志")
    class GetByIdOrThrowTest {

        @Test
        @DisplayName("存在的日志ID应返回日志对象")
        void getByIdOrThrow_existingId_shouldReturnLog() {
            OperationLog log = buildOperationLog(1L);
            when(operationLogMapper.selectById(1L)).thenReturn(log);

            OperationLog result = operationLogService.getByIdOrThrow(adminActor, 1L);

            assertEquals(1L, result.getId());
        }

        @Test
        @DisplayName("不存在的日志ID应抛出异常")
        void getByIdOrThrow_nonExistentId_shouldThrow() {
            when(operationLogMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> operationLogService.getByIdOrThrow(adminActor, 999L));

            assertTrue(ex.getMessage().contains("日志不存在"));
        }

        @Test
        @DisplayName("非管理员获取日志应抛出异常")
        void getByIdOrThrow_asNonAdmin_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.getByIdOrThrow(studentActor, 1L));
        }
    }

    // ==================== cleanOldLogs 测试 ====================

    @Nested
    @DisplayName("清理旧日志")
    class CleanOldLogsTest {

        @Test
        @DisplayName("清理旧日志应删除指定天数前的记录")
        void cleanOldLogs_shouldDeleteOldRecords() {
            when(operationLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(50L);
            when(operationLogMapper.delete(any(QueryWrapper.class))).thenReturn(50);

            int count = operationLogService.cleanOldLogs(adminActor, 90);

            assertEquals(50, count);
            verify(operationLogMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("无旧日志时不应调用删除")
        void cleanOldLogs_noOldLogs_shouldNotDelete() {
            when(operationLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            int count = operationLogService.cleanOldLogs(adminActor, 90);

            assertEquals(0, count);
            verify(operationLogMapper, never()).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("保留天数不大于0时应抛出异常")
        void cleanOldLogs_invalidRetainDays_shouldThrow() {
            assertThrows(IllegalArgumentException.class,
                    () -> operationLogService.cleanOldLogs(adminActor, 0));
            assertThrows(IllegalArgumentException.class,
                    () -> operationLogService.cleanOldLogs(adminActor, -1));
        }

        @Test
        @DisplayName("非管理员清理日志应抛出异常")
        void cleanOldLogs_asNonAdmin_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.cleanOldLogs(teacherActor, 30));
        }
    }

    // ==================== archiveOldLogs 测试 ====================

    @Nested
    @DisplayName("归档旧日志")
    class ArchiveOldLogsTest {

        @Test
        @DisplayName("归档旧日志应返回符合条件的记录数")
        void archiveOldLogs_shouldReturnCount() {
            when(operationLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(100L);

            int count = operationLogService.archiveOldLogs(adminActor, 180);

            assertEquals(100, count);
            verify(operationLogMapper).selectCount(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("归档天数不大于0时应抛出异常")
        void archiveOldLogs_invalidDays_shouldThrow() {
            assertThrows(IllegalArgumentException.class,
                    () -> operationLogService.archiveOldLogs(adminActor, 0));
            assertThrows(IllegalArgumentException.class,
                    () -> operationLogService.archiveOldLogs(adminActor, -5));
        }

        @Test
        @DisplayName("非管理员归档日志应抛出异常")
        void archiveOldLogs_asNonAdmin_shouldThrow() {
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.archiveOldLogs(studentActor, 365));
        }
    }

    // ==================== 权限校验测试 ====================

    @Nested
    @DisplayName("权限校验")
    class AssertAdminTest {

        @Test
        @DisplayName("教师角色调用受保护方法应抛出异常")
        void teacherRole_shouldThrowForProtectedMethods() {
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.list(teacherActor));
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.search(teacherActor, null, null, null, null));
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.getByIdOrThrow(teacherActor, 1L));
        }

        @Test
        @DisplayName("学生角色调用受保护方法应抛出异常")
        void studentRole_shouldThrowForProtectedMethods() {
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.list(studentActor));
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.searchPaged(studentActor, null, null, null, null, 1, 10));
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.cleanOldLogs(studentActor, 30));
            assertThrows(IllegalStateException.class,
                    () -> operationLogService.archiveOldLogs(studentActor, 180));
        }

        @Test
        @DisplayName("超级管理员角色调用所有方法正常通过")
        void superAdminRole_shouldPassAllChecks() {
            when(operationLogMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
            when(operationLogMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(operationLogMapper.selectById(any())).thenReturn(buildOperationLog(1L));

            assertDoesNotThrow(() -> operationLogService.list(adminActor));
            assertDoesNotThrow(() -> operationLogService.search(adminActor, null, null, null, null));
            assertDoesNotThrow(() -> operationLogService.searchPaged(adminActor, null, null, null, null, 1, 10));
            assertDoesNotThrow(() -> operationLogService.getByIdOrThrow(adminActor, 1L));
            assertDoesNotThrow(() -> operationLogService.cleanOldLogs(adminActor, 30));
            assertDoesNotThrow(() -> operationLogService.archiveOldLogs(adminActor, 180));
        }
    }

    // ==================== 辅助方法 ====================

    private OperationLog buildOperationLog(Long id) {
        OperationLog log = new OperationLog();
        log.setId(id);
        log.setUserId(1L);
        log.setUsername("admin");
        log.setModule("auth");
        log.setOperation("login");
        log.setMethod("POST /api/auth/login");
        log.setIpAddress("127.0.0.1");
        return log;
    }
}
