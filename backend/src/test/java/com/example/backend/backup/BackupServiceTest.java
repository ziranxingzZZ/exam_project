package com.example.backend.backup;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.BackupRecordMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BackupServiceTest {

    @Mock
    private BackupRecordMapper backupRecordMapper;

    @InjectMocks
    private BackupService backupService;

    private ExamUserDetails adminUser() {
        return new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
    }

    private ExamUserDetails teacherUser() {
        return new ExamUserDetails(2L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
    }

    private ExamUserDetails studentUser() {
        return new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());
    }

    private BackupRecord buildCompletedRecord(Long id, String filename, String filePath) {
        BackupRecord record = new BackupRecord();
        record.setId(id);
        record.setFilename(filename);
        record.setFilePath(filePath);
        record.setBackupType("FULL");
        record.setStatus("COMPLETED");
        record.setFileSize(1024L);
        record.setCreatedBy(1L);
        record.setCreatedAt(LocalDateTime.now());
        return record;
    }

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(backupService, "dbUrl",
                "jdbc:mysql://localhost:3306/exam_db?useSSL=false");
        ReflectionTestUtils.setField(backupService, "dbUsername", "root");
        ReflectionTestUtils.setField(backupService, "dbPassword", "123456");
        ReflectionTestUtils.setField(backupService, "backupStoragePath", "./backups");
        ReflectionTestUtils.setField(backupService, "mysqldumpPath", "mysqldump");
        ReflectionTestUtils.setField(backupService, "mysqlPath", "mysql");
    }

    // ════════════════════════════════════════════════════════════════════
    //  createBackup() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("createBackup - 创建备份")
    class CreateBackupTests {

        @Test
        @DisplayName("非管理员创建备份时应抛出异常")
        void shouldThrowWhenNonAdminCreatesBackup() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.createBackup(teacherUser(), "FULL"));
            assertEquals("仅管理员可以执行此操作", ex.getMessage());
        }

        @Test
        @DisplayName("学生创建备份时应抛出异常")
        void shouldThrowWhenStudentCreatesBackup() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.createBackup(studentUser(), "FULL"));
            assertEquals("仅管理员可以执行此操作", ex.getMessage());
        }

        @Test
        @DisplayName("备份目录创建失败时应抛出异常")
        void shouldThrowWhenBackupDirectoryCreationFails() {
            try (MockedStatic<Files> filesMock = mockStatic(Files.class)) {
                filesMock.when(() -> Files.createDirectories(any(Path.class)))
                        .thenThrow(new IOException("权限不足"));

                RuntimeException ex = assertThrows(RuntimeException.class,
                        () -> backupService.createBackup(adminUser(), "FULL"));
                assertTrue(ex.getMessage().contains("无法创建备份目录"));
            }
        }

        @Test
        @DisplayName("创建备份时应先插入PENDING状态记录")
        void shouldInsertPendingRecordFirst() {
            try (MockedStatic<Files> filesMock = mockStatic(Files.class)) {
                filesMock.when(() -> Files.createDirectories(any(Path.class)))
                        .thenReturn(Paths.get("./backups"));

                // 使用 Answer 在 insert 时立即捕获状态，因为同一对象后续会被 updateById 修改
                final String[] capturedStatus = {null};
                final String[] capturedBackupType = {null};
                final Long[] capturedCreatedBy = {null};
                final String[] capturedFilename = {null};
                when(backupRecordMapper.insert(any(BackupRecord.class))).thenAnswer(invocation -> {
                    BackupRecord r = invocation.getArgument(0);
                    capturedStatus[0] = r.getStatus();
                    capturedBackupType[0] = r.getBackupType();
                    capturedCreatedBy[0] = r.getCreatedBy();
                    capturedFilename[0] = r.getFilename();
                    return 1;
                });
                when(backupRecordMapper.updateById(any(BackupRecord.class))).thenReturn(1);

                // executeBackup 是 private 且涉及 ProcessBuilder，直接调用会失败走失败路径
                assertThrows(RuntimeException.class,
                        () -> backupService.createBackup(adminUser(), "FULL"));

                assertEquals("PENDING", capturedStatus[0]);
                assertEquals("FULL", capturedBackupType[0]);
                assertEquals(1L, capturedCreatedBy[0]);
                assertTrue(capturedFilename[0].startsWith("backup_FULL_"));
                assertTrue(capturedFilename[0].endsWith(".sql"));
            }
        }

        @Test
        @DisplayName("备份执行失败时应将状态更新为FAILED并抛出异常")
        void shouldUpdateStatusToFailedWhenBackupFails() {
            try (MockedStatic<Files> filesMock = mockStatic(Files.class)) {
                filesMock.when(() -> Files.createDirectories(any(Path.class)))
                        .thenReturn(Paths.get("./backups"));

                when(backupRecordMapper.insert(any(BackupRecord.class))).thenReturn(1);
                when(backupRecordMapper.updateById(any(BackupRecord.class))).thenReturn(1);

                RuntimeException ex = assertThrows(RuntimeException.class,
                        () -> backupService.createBackup(adminUser(), "FULL"));
                assertTrue(ex.getMessage().contains("备份失败"));

                ArgumentCaptor<BackupRecord> captor = ArgumentCaptor.forClass(BackupRecord.class);
                verify(backupRecordMapper, times(1)).updateById(captor.capture());
                assertEquals("FAILED", captor.getValue().getStatus());
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  restoreBackup() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("restoreBackup - 恢复备份")
    class RestoreBackupTests {

        @Test
        @DisplayName("非管理员恢复备份时应抛出异常")
        void shouldThrowWhenNonAdminRestoresBackup() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.restoreBackup(teacherUser(), 1L));
            assertEquals("仅管理员可以执行此操作", ex.getMessage());
        }

        @Test
        @DisplayName("备份记录不存在时应抛出异常")
        void shouldThrowWhenBackupRecordNotFound() {
            when(backupRecordMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> backupService.restoreBackup(adminUser(), 999L));
            assertEquals("备份记录不存在", ex.getMessage());
        }

        @Test
        @DisplayName("备份状态非COMPLETED时应抛出异常")
        void shouldThrowWhenBackupStatusNotCompleted() {
            BackupRecord record = buildCompletedRecord(1L, "backup.sql", "/tmp/backup.sql");
            record.setStatus("PENDING");
            when(backupRecordMapper.selectById(1L)).thenReturn(record);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.restoreBackup(adminUser(), 1L));
            assertEquals("该备份不可用于恢复", ex.getMessage());
        }

        @Test
        @DisplayName("FAILED状态的备份不可用于恢复")
        void shouldThrowWhenBackupStatusIsFailed() {
            BackupRecord record = buildCompletedRecord(1L, "backup.sql", "/tmp/backup.sql");
            record.setStatus("FAILED");
            when(backupRecordMapper.selectById(1L)).thenReturn(record);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.restoreBackup(adminUser(), 1L));
            assertEquals("该备份不可用于恢复", ex.getMessage());
        }

        @Test
        @DisplayName("备份文件不存在时应抛出异常")
        void shouldThrowWhenBackupFileNotExists() {
            BackupRecord record = buildCompletedRecord(1L, "backup.sql",
                    "/nonexistent_path/backup.sql");
            when(backupRecordMapper.selectById(1L)).thenReturn(record);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.restoreBackup(adminUser(), 1L));
            assertEquals("备份文件不存在", ex.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listBackups() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listBackups - 列出备份")
    class ListBackupsTests {

        @Test
        @DisplayName("非管理员列出备份时应抛出异常")
        void shouldThrowWhenNonAdminListsBackups() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.listBackups(studentUser()));
            assertEquals("仅管理员可以执行此操作", ex.getMessage());
        }

        @Test
        @DisplayName("管理员列出备份时应返回备份列表")
        void shouldReturnBackupListForAdmin() {
            List<BackupRecord> mockList = List.of(
                    buildCompletedRecord(1L, "backup1.sql", "/tmp/backup1.sql"),
                    buildCompletedRecord(2L, "backup2.sql", "/tmp/backup2.sql")
            );
            when(backupRecordMapper.selectList(any(QueryWrapper.class))).thenReturn(mockList);

            List<BackupRecord> result = backupService.listBackups(adminUser());

            assertEquals(2, result.size());
            verify(backupRecordMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("没有备份记录时应返回空列表")
        void shouldReturnEmptyListWhenNoBackups() {
            when(backupRecordMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<BackupRecord> result = backupService.listBackups(adminUser());

            assertTrue(result.isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  deleteBackup() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("deleteBackup - 删除备份")
    class DeleteBackupTests {

        @Test
        @DisplayName("非管理员删除备份时应抛出异常")
        void shouldThrowWhenNonAdminDeletesBackup() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.deleteBackup(teacherUser(), 1L));
            assertEquals("仅管理员可以执行此操作", ex.getMessage());
        }

        @Test
        @DisplayName("删除不存在的备份记录时应抛出异常")
        void shouldThrowWhenDeletingNonExistentRecord() {
            when(backupRecordMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> backupService.deleteBackup(adminUser(), 999L));
            assertEquals("备份记录不存在", ex.getMessage());
        }

        @Test
        @DisplayName("删除备份时应同时删除数据库记录和文件")
        void shouldDeleteBothRecordAndFile() throws Exception {
            // 创建临时文件模拟备份文件
            File tempFile = File.createTempFile("backup_test_", ".sql");
            tempFile.deleteOnExit();

            BackupRecord record = buildCompletedRecord(1L, "backup.sql", tempFile.getAbsolutePath());
            when(backupRecordMapper.selectById(1L)).thenReturn(record);
            when(backupRecordMapper.deleteById(1L)).thenReturn(1);

            backupService.deleteBackup(adminUser(), 1L);

            verify(backupRecordMapper).deleteById(1L);
            assertFalse(tempFile.exists());
        }

        @Test
        @DisplayName("备份文件不存在时仍应删除数据库记录")
        void shouldDeleteRecordEvenWhenFileMissing() {
            BackupRecord record = buildCompletedRecord(1L, "backup.sql",
                    "/nonexistent_path/backup.sql");
            when(backupRecordMapper.selectById(1L)).thenReturn(record);
            when(backupRecordMapper.deleteById(1L)).thenReturn(1);

            backupService.deleteBackup(adminUser(), 1L);

            verify(backupRecordMapper).deleteById(1L);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  downloadBackup() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("downloadBackup - 下载备份")
    class DownloadBackupTests {

        @Test
        @DisplayName("非管理员下载备份时应抛出异常")
        void shouldThrowWhenNonAdminDownloadsBackup() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.downloadBackup(studentUser(), 1L));
            assertEquals("仅管理员可以执行此操作", ex.getMessage());
        }

        @Test
        @DisplayName("下载不存在的备份记录时应抛出异常")
        void shouldThrowWhenDownloadingNonExistentRecord() {
            when(backupRecordMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> backupService.downloadBackup(adminUser(), 999L));
            assertEquals("备份记录不存在", ex.getMessage());
        }

        @Test
        @DisplayName("备份文件不存在时应抛出异常")
        void shouldThrowWhenDownloadFileNotExists() {
            BackupRecord record = buildCompletedRecord(1L, "backup.sql",
                    "/nonexistent_path/backup.sql");
            when(backupRecordMapper.selectById(1L)).thenReturn(record);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> backupService.downloadBackup(adminUser(), 1L));
            assertEquals("备份文件不存在", ex.getMessage());
        }

        @Test
        @DisplayName("下载存在的备份文件时应返回File对象")
        void shouldReturnFileWhenBackupExists() throws Exception {
            File tempFile = File.createTempFile("backup_download_", ".sql");
            tempFile.deleteOnExit();

            BackupRecord record = buildCompletedRecord(1L, "backup.sql", tempFile.getAbsolutePath());
            when(backupRecordMapper.selectById(1L)).thenReturn(record);

            File result = backupService.downloadBackup(adminUser(), 1L);

            assertEquals(tempFile.getAbsolutePath(), result.getAbsolutePath());
        }
    }
}
