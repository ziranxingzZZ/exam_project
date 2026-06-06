package com.example.backend.controller;

import com.example.backend.backup.BackupRecord;
import com.example.backend.backup.BackupService;
import com.example.backend.common.Result;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/backup")
public class BackupController {

    private final BackupService backupService;

    public BackupController(BackupService backupService) {
        this.backupService = backupService;
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<BackupRecord> createBackup(@RequestBody Map<String, String> request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String backupType = request.getOrDefault("backupType", "FULL");
        BackupRecord record = backupService.createBackup(actor, backupType);
        return Result.ok(record);
    }

    @PostMapping("/restore/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Void> restoreBackup(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        backupService.restoreBackup(actor, id);
        return Result.ok();
    }

    @GetMapping("/list")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<BackupRecord>> listBackups() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<BackupRecord> records = backupService.listBackups(actor);
        return Result.ok(records);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Void> deleteBackup(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        backupService.deleteBackup(actor, id);
        return Result.ok();
    }

    @GetMapping("/download/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Resource> downloadBackup(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        File file = backupService.downloadBackup(actor, id);
        
        Resource resource = new FileSystemResource(file);
        String encodedFilename = URLEncoder.encode(file.getName(), StandardCharsets.UTF_8);
        
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + encodedFilename + "\"")
                .body(resource);
    }
}
