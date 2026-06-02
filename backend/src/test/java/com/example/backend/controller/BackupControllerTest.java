package com.example.backend.controller;

import com.example.backend.backup.BackupRecord;
import com.example.backend.backup.BackupService;
import com.example.backend.common.Result;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.File;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BackupController 单元测试")
class BackupControllerTest {

    @Mock
    private BackupService backupService;

    @InjectMocks
    private BackupController backupController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private ExamUserDetails adminUser;
    private ExamUserDetails teacherUser;

    @BeforeEach
    void setUp() {
        securityUtilMock = mockStatic(SecurityUtil.class);
        adminUser = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        teacherUser = new ExamUserDetails(2L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
    }

    private BackupRecord buildRecord(Long id, String type, String status) {
        BackupRecord record = new BackupRecord();
        record.setId(id);
        record.setFilename("backup_" + type + "_20260101_120000.sql");
        record.setFilePath("/backups/backup_" + type + "_20260101_120000.sql");
        record.setBackupType(type);
        record.setStatus(status);
        record.setFileSize(1024L);
        record.setCreatedBy(1L);
        record.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0, 0));
        return record;
    }

    // ==================== 创建备份 ====================

    @Nested
    @DisplayName("创建备份接口")
    class CreateBackup {

        @Test
        @DisplayName("管理员创建全量备份 - 成功")
        void createBackup_full_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            BackupRecord record = buildRecord(1L, "FULL", "COMPLETED");
            when(backupService.createBackup(adminUser, "FULL")).thenReturn(record);

            Result<BackupRecord> result = backupController.createBackup(Map.of("backupType", "FULL"));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().getBackupType()).isEqualTo("FULL");
            assertThat(result.getData().getStatus()).isEqualTo("COMPLETED");
            verify(backupService).createBackup(adminUser, "FULL");
        }

        @Test
        @DisplayName("管理员创建增量备份 - 成功")
        void createBackup_incremental_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            BackupRecord record = buildRecord(2L, "INCREMENTAL", "COMPLETED");
            when(backupService.createBackup(adminUser, "INCREMENTAL")).thenReturn(record);

            Result<BackupRecord> result = backupController.createBackup(Map.of("backupType", "INCREMENTAL"));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData().getBackupType()).isEqualTo("INCREMENTAL");
        }

        @Test
        @DisplayName("未指定备份类型时默认为FULL")
        void createBackup_defaultType_full() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            BackupRecord record = buildRecord(3L, "FULL", "COMPLETED");
            when(backupService.createBackup(adminUser, "FULL")).thenReturn(record);

            Result<BackupRecord> result = backupController.createBackup(Map.of());

            verify(backupService).createBackup(adminUser, "FULL");
            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("非管理员创建备份 - 权限不足抛异常")
        void createBackup_notAdmin_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            when(backupService.createBackup(eq(teacherUser), anyString()))
                    .thenThrow(new IllegalStateException("仅管理员可以执行此操作"));

            assertThatThrownBy(() -> backupController.createBackup(Map.of("backupType", "FULL")))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("仅管理员可以执行此操作");
        }
    }

    // ==================== 恢复备份 ====================

    @Nested
    @DisplayName("恢复备份接口")
    class RestoreBackup {

        @Test
        @DisplayName("管理员恢复备份 - 成功")
        void restoreBackup_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doNothing().when(backupService).restoreBackup(adminUser, 1L);

            Result<Void> result = backupController.restoreBackup(1L);

            assertThat(result.isSuccess()).isTrue();
            verify(backupService).restoreBackup(adminUser, 1L);
        }

        @Test
        @DisplayName("恢复不存在的备份 - 抛异常")
        void restoreBackup_notFound_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doThrow(new IllegalArgumentException("备份记录不存在"))
                    .when(backupService).restoreBackup(adminUser, 999L);

            assertThatThrownBy(() -> backupController.restoreBackup(999L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("备份记录不存在");
        }

        @Test
        @DisplayName("恢复未完成的备份 - 抛异常")
        void restoreBackup_notCompleted_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doThrow(new IllegalStateException("该备份不可用于恢复"))
                    .when(backupService).restoreBackup(adminUser, 2L);

            assertThatThrownBy(() -> backupController.restoreBackup(2L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("该备份不可用于恢复");
        }

        @Test
        @DisplayName("非管理员恢复备份 - 权限不足抛异常")
        void restoreBackup_notAdmin_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalStateException("仅管理员可以执行此操作"))
                    .when(backupService).restoreBackup(teacherUser, 1L);

            assertThatThrownBy(() -> backupController.restoreBackup(1L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("仅管理员可以执行此操作");
        }
    }

    // ==================== 列出备份 ====================

    @Nested
    @DisplayName("列出备份接口")
    class ListBackups {

        @Test
        @DisplayName("管理员列出备份 - 成功")
        void listBackups_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            List<BackupRecord> records = List.of(
                    buildRecord(1L, "FULL", "COMPLETED"),
                    buildRecord(2L, "AUTO", "COMPLETED")
            );
            when(backupService.listBackups(adminUser)).thenReturn(records);

            Result<List<BackupRecord>> result = backupController.listBackups();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(2);
        }

        @Test
        @DisplayName("无备份记录时返回空列表")
        void listBackups_empty() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            when(backupService.listBackups(adminUser)).thenReturn(List.of());

            Result<List<BackupRecord>> result = backupController.listBackups();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isEmpty();
        }
    }

    // ==================== 删除备份 ====================

    @Nested
    @DisplayName("删除备份接口")
    class DeleteBackup {

        @Test
        @DisplayName("管理员删除备份 - 成功")
        void deleteBackup_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doNothing().when(backupService).deleteBackup(adminUser, 1L);

            Result<Void> result = backupController.deleteBackup(1L);

            assertThat(result.isSuccess()).isTrue();
            verify(backupService).deleteBackup(adminUser, 1L);
        }

        @Test
        @DisplayName("删除不存在的备份 - 抛异常")
        void deleteBackup_notFound_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doThrow(new IllegalArgumentException("备份记录不存在"))
                    .when(backupService).deleteBackup(adminUser, 999L);

            assertThatThrownBy(() -> backupController.deleteBackup(999L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("备份记录不存在");
        }
    }

    // ==================== 下载备份 ====================

    @Nested
    @DisplayName("下载备份接口")
    class DownloadBackup {

        @Test
        @DisplayName("管理员下载备份 - 成功返回文件")
        void downloadBackup_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            File tempFile = new File("backup_test.sql");
            when(backupService.downloadBackup(adminUser, 1L)).thenReturn(tempFile);

            ResponseEntity<Resource> response = backupController.downloadBackup(1L);

            assertThat(response.getStatusCode().value()).isEqualTo(200);
            assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
            assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("attachment");
        }

        @Test
        @DisplayName("下载不存在的备份记录 - 抛异常")
        void downloadBackup_notFound_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            when(backupService.downloadBackup(adminUser, 999L))
                    .thenThrow(new IllegalArgumentException("备份记录不存在"));

            assertThatThrownBy(() -> backupController.downloadBackup(999L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("备份记录不存在");
        }

        @Test
        @DisplayName("下载备份文件不存在 - 抛异常")
        void downloadBackup_fileNotFound_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            when(backupService.downloadBackup(adminUser, 1L))
                    .thenThrow(new IllegalStateException("备份文件不存在"));

            assertThatThrownBy(() -> backupController.downloadBackup(1L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("备份文件不存在");
        }
    }
}
