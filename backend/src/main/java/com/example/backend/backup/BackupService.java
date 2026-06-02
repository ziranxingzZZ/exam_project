package com.example.backend.backup;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.BackupRecordMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Service
public class BackupService {

    private final BackupRecordMapper backupRecordMapper;

    @Value("${spring.datasource.url}")
    private String dbUrl;

    @Value("${spring.datasource.username}")
    private String dbUsername;

    @Value("${spring.datasource.password}")
    private String dbPassword;

    @Value("${backup.storage.path:./backups}")
    private String backupStoragePath;

    @Value("${backup.mysqldump.path:mysqldump}")
    private String mysqldumpPath;

    @Value("${backup.mysql.path:mysql}")
    private String mysqlPath;

    public BackupService(BackupRecordMapper backupRecordMapper) {
        this.backupRecordMapper = backupRecordMapper;
    }

    public BackupRecord createBackup(ExamUserDetails actor, String backupType) {
        assertAdmin(actor);

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String filename = String.format("backup_%s_%s.sql", backupType, timestamp);
        
        Path backupDir = Paths.get(backupStoragePath);
        try {
            Files.createDirectories(backupDir);
        } catch (IOException e) {
            throw new RuntimeException("无法创建备份目录: " + e.getMessage());
        }

        String filePath = backupDir.resolve(filename).toString();
        
        BackupRecord record = new BackupRecord();
        record.setFilename(filename);
        record.setFilePath(filePath);
        record.setBackupType(backupType);
        record.setStatus("PENDING");
        record.setFileSize(0L);
        record.setCreatedBy(actor.getUserId());
        record.setCreatedAt(LocalDateTime.now());
        backupRecordMapper.insert(record);

        try {
            executeBackup(filePath);
            
            File backupFile = new File(filePath);
            record.setFileSize(backupFile.length());
            record.setStatus("COMPLETED");
            backupRecordMapper.updateById(record);
            
            return record;
        } catch (Exception e) {
            record.setStatus("FAILED");
            backupRecordMapper.updateById(record);
            log.error("数据库备份失败", e);
            throw new RuntimeException("备份失败: " + e.getMessage());
        }
    }

    private void executeBackup(String filePath) throws Exception {
        String dbName = extractDatabaseName(dbUrl);
        String dbHost = extractDatabaseHost(dbUrl);
        String dbPort = extractDatabasePort(dbUrl);
        
        List<String> command = List.of(
                mysqldumpPath,
                "-h" + dbHost,
                "-P" + dbPort,
                "-u" + dbUsername,
                "--single-transaction",
                "--routines",
                "--triggers",
                dbName
        );

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectOutput(new File(filePath));
        pb.redirectErrorStream(false);

        Process process = pb.start();
        
        OutputStream os = process.getOutputStream();
        os.write((dbPassword + "\n").getBytes(StandardCharsets.UTF_8));
        os.flush();
        os.close();

        StringBuilder errorOutput = new StringBuilder();
        try (BufferedReader errorReader = new BufferedReader(
                new InputStreamReader(process.getErrorStream()))) {
            String line;
            while ((line = errorReader.readLine()) != null) {
                if (!line.contains("Using a password on the command line")) {
                    errorOutput.append(line).append("\n");
                }
            }
        }

        int exitCode = process.waitFor();

        if (exitCode != 0) {
            throw new RuntimeException("mysqldump 执行失败，退出码: " + exitCode + ", 错误: " + errorOutput);
        }
    }

    public void restoreBackup(ExamUserDetails actor, Long backupId) {
        assertAdmin(actor);

        BackupRecord record = backupRecordMapper.selectById(backupId);
        if (record == null) {
            throw new IllegalArgumentException("备份记录不存在");
        }

        if (!"COMPLETED".equals(record.getStatus())) {
            throw new IllegalStateException("该备份不可用于恢复");
        }

        File backupFile = new File(record.getFilePath());
        if (!backupFile.exists()) {
            throw new IllegalStateException("备份文件不存在");
        }

        try {
            executeRestore(record.getFilePath());
        } catch (Exception e) {
            log.error("数据库恢复失败", e);
            throw new RuntimeException("恢复失败: " + e.getMessage());
        }
    }

    private void executeRestore(String filePath) throws Exception {
        String dbName = extractDatabaseName(dbUrl);
        String dbHost = extractDatabaseHost(dbUrl);
        String dbPort = extractDatabasePort(dbUrl);
        
        List<String> command = List.of(
                mysqlPath,
                "-h" + dbHost,
                "-P" + dbPort,
                "-u" + dbUsername,
                dbName
        );
        
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectInput(new File(filePath));
        pb.redirectErrorStream(false);

        Process process = pb.start();
        
        OutputStream os = process.getOutputStream();
        os.write((dbPassword + "\n").getBytes(StandardCharsets.UTF_8));
        os.flush();
        os.close();

        StringBuilder errorOutput = new StringBuilder();
        try (BufferedReader errorReader = new BufferedReader(
                new InputStreamReader(process.getErrorStream()))) {
            String line;
            while ((line = errorReader.readLine()) != null) {
                if (!line.contains("Using a password on the command line")) {
                    errorOutput.append(line).append("\n");
                }
            }
        }

        int exitCode = process.waitFor();
        
        if (exitCode != 0) {
            throw new RuntimeException("mysql 执行失败，退出码: " + exitCode + ", 错误: " + errorOutput);
        }
    }

    public List<BackupRecord> listBackups(ExamUserDetails actor) {
        assertAdmin(actor);
        return backupRecordMapper.selectList(
                new QueryWrapper<BackupRecord>().orderByDesc("created_at")
        );
    }

    public void deleteBackup(ExamUserDetails actor, Long backupId) {
        assertAdmin(actor);

        BackupRecord record = backupRecordMapper.selectById(backupId);
        if (record == null) {
            throw new IllegalArgumentException("备份记录不存在");
        }

        File backupFile = new File(record.getFilePath());
        if (backupFile.exists()) {
            backupFile.delete();
        }

        backupRecordMapper.deleteById(backupId);
    }

    public File downloadBackup(ExamUserDetails actor, Long backupId) {
        assertAdmin(actor);

        BackupRecord record = backupRecordMapper.selectById(backupId);
        if (record == null) {
            throw new IllegalArgumentException("备份记录不存在");
        }

        File backupFile = new File(record.getFilePath());
        if (!backupFile.exists()) {
            throw new IllegalStateException("备份文件不存在");
        }

        return backupFile;
    }

    private String extractDatabaseName(String url) {
        int lastSlash = url.lastIndexOf('/');
        int questionMark = url.indexOf('?', lastSlash);
        if (questionMark > 0) {
            return url.substring(lastSlash + 1, questionMark);
        }
        return url.substring(lastSlash + 1);
    }

    private String extractDatabaseHost(String url) {
        String hostPrefix = "jdbc:mysql://";
        int startIndex = url.indexOf(hostPrefix) + hostPrefix.length();
        int colonIndex = url.indexOf(':', startIndex);
        return url.substring(startIndex, colonIndex);
    }

    private String extractDatabasePort(String url) {
        String hostPrefix = "jdbc:mysql://";
        int startIndex = url.indexOf(hostPrefix) + hostPrefix.length();
        int colonIndex = url.indexOf(':', startIndex);
        int slashIndex = url.indexOf('/', colonIndex);
        return url.substring(colonIndex + 1, slashIndex);
    }

    private void assertAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("仅管理员可以执行此操作");
        }
    }
}
