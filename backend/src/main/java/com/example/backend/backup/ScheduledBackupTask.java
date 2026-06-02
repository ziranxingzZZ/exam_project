package com.example.backend.backup;

import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
public class ScheduledBackupTask {

    private final BackupService backupService;
    private final ExamUserMapper userMapper;

    @Value("${backup.auto.enabled:true}")
    private boolean autoBackupEnabled;

    @Value("${backup.auto.retention.days:7}")
    private int retentionDays;

    public ScheduledBackupTask(BackupService backupService, ExamUserMapper userMapper) {
        this.backupService = backupService;
        this.userMapper = userMapper;
    }

    @Scheduled(cron = "${backup.auto.cron:0 0 2 * * ?}")
    public void autoBackup() {
        if (!autoBackupEnabled) {
            log.info("自动备份已禁用，跳过本次备份");
            return;
        }

        try {
            log.info("开始执行定时自动备份任务...");

            ExamUser adminUser = findAdminUser();
            if (adminUser == null) {
                log.error("未找到管理员用户，无法执行自动备份");
                return;
            }

            ExamUserDetails actor = new ExamUserDetails(
                    adminUser.getId(),
                    adminUser.getUsername(),
                    adminUser.getPasswordHash(),
                    Role.SUPER_ADMIN,
                    adminUser.getEnabled(),
                    adminUser.getLockedUntil(),
                    List.of()
            );

            BackupRecord record = backupService.createBackup(actor, "AUTO");
            log.info("定时自动备份完成: {}, 文件: {}", record.getId(), record.getFilename());

            cleanupOldBackups(actor);
        } catch (Exception e) {
            log.error("定时自动备份失败", e);
        }
    }

    private void cleanupOldBackups(ExamUserDetails actor) {
        try {
            List<BackupRecord> backups = backupService.listBackups(actor);
            LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);

            int deleted = 0;
            for (BackupRecord record : backups) {
                if ("AUTO".equals(record.getBackupType()) && record.getCreatedAt() != null && record.getCreatedAt().isBefore(cutoff)) {
                    backupService.deleteBackup(actor, record.getId());
                    deleted++;
                }
            }

            if (deleted > 0) {
                log.info("自动清理了 {} 个过期备份文件", deleted);
            }
        } catch (Exception e) {
            log.error("清理过期备份失败", e);
        }
    }

    private ExamUser findAdminUser() {
        try {
            return userMapper.selectOne(
                    new QueryWrapper<ExamUser>().eq("role", Role.SUPER_ADMIN.name()).orderByAsc("id").last("LIMIT 1")
            );
        } catch (Exception e) {
            return null;
        }
    }
}
