package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.config.SystemConfig;
import com.example.backend.config.SystemConfigService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/configs")
public class SystemConfigController {

    private final SystemConfigService configService;

    public SystemConfigController(SystemConfigService configService) {
        this.configService = configService;
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<SystemConfig>> getAllConfigs() {
        List<SystemConfig> configs = configService.getAllConfigs();
        return Result.ok(configs);
    }

    @GetMapping("/map")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, String>> getConfigsAsMap() {
        Map<String, String> map = configService.getConfigsAsMap();
        return Result.ok(map);
    }

    @GetMapping("/{key}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<String> getConfig(@PathVariable String key) {
        String value = configService.getConfig(key);
        return Result.ok(value);
    }

    @PutMapping("/{key}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Void> setConfig(@PathVariable String key, @RequestBody Map<String, String> body) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        String value = body.get("value");
        configService.setConfig(actor, key, value);
        return Result.ok();
    }

    @DeleteMapping("/{key}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Void> deleteConfig(@PathVariable String key) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        configService.deleteConfig(actor, key);
        return Result.ok();
    }

    @GetMapping("/modules")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Boolean>> getModuleStatus() {
        Map<String, Boolean> modules = new java.util.LinkedHashMap<>();
        String[] moduleNames = {"exam", "homework", "practice", "wrong_question", "analytics", "similarity", "debug", "notification", "export", "backup"};
        for (String name : moduleNames) {
            modules.put(name, configService.isModuleEnabled(name));
        }
        return Result.ok(modules);
    }
}
