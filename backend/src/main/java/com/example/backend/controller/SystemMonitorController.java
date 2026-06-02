package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.config.DatabaseMaintenanceService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.RuntimeMXBean;
import java.sql.Connection;
import java.util.*;

@RestController
@RequestMapping("/api/admin/monitor")
public class SystemMonitorController {

    private final DataSource dataSource;
    private final RedisConnectionFactory redisConnectionFactory;
    private final DatabaseMaintenanceService databaseMaintenanceService;

    @Value("${spring.application.name:exam-backend}")
    private String applicationName;

    public SystemMonitorController(DataSource dataSource, RedisConnectionFactory redisConnectionFactory, DatabaseMaintenanceService databaseMaintenanceService) {
        this.dataSource = dataSource;
        this.redisConnectionFactory = redisConnectionFactory;
        this.databaseMaintenanceService = databaseMaintenanceService;
    }

    @GetMapping("/status")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> getSystemStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        
        status.put("application", getApplicationInfo());
        status.put("jvm", getJvmInfo());
        status.put("memory", getMemoryInfo());
        status.put("os", getOsInfo());
        status.put("database", getDatabaseStatus());
        status.put("redis", getRedisStatus());

        return Result.ok(status);
    }

    @GetMapping("/health")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> getHealthStatus() {
        Map<String, Object> health = new LinkedHashMap<>();
        
        health.put("status", "UP");
        health.put("database", checkDatabaseConnection() ? "UP" : "DOWN");
        health.put("redis", checkRedisConnection() ? "UP" : "DOWN");
        
        return Result.ok(health);
    }

    @GetMapping("/tables")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<Map<String, Object>>> getTableStatus() {
        return Result.ok(databaseMaintenanceService.getTableStatus());
    }

    @PostMapping("/tables/{tableName}/analyze")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> analyzeTable(@PathVariable String tableName) {
        return Result.ok(databaseMaintenanceService.analyzeTable(tableName));
    }

    @PostMapping("/tables/{tableName}/optimize")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> optimizeTable(@PathVariable String tableName) {
        return Result.ok(databaseMaintenanceService.optimizeTable(tableName));
    }

    @GetMapping("/tables/{tableName}/indexes")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<Map<String, Object>>> getIndexInfo(@PathVariable String tableName) {
        return Result.ok(databaseMaintenanceService.getIndexInfo(tableName));
    }

    @GetMapping("/tables/{tableName}/columns")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> getTableColumns(@PathVariable String tableName) {
        return Result.ok(databaseMaintenanceService.getTableColumns(tableName));
    }

    @GetMapping("/slow-queries")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<List<Map<String, Object>>> getSlowQueries() {
        return Result.ok(databaseMaintenanceService.getSlowQueries());
    }

    @PostMapping("/clean-orphan-data")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Result<Map<String, Object>> cleanOrphanData() {
        return Result.ok(databaseMaintenanceService.cleanOrphanData());
    }

    private Map<String, Object> getApplicationInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
        
        info.put("name", applicationName);
        info.put("startTime", new Date(runtime.getStartTime()));
        info.put("uptime", formatUptime(runtime.getUptime()));
        info.put("javaVersion", System.getProperty("java.version"));
        info.put("javaVendor", System.getProperty("java.vendor"));
        
        return info;
    }

    private Map<String, Object> getJvmInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        Runtime runtime = Runtime.getRuntime();
        
        info.put("maxMemory", formatBytes(runtime.maxMemory()));
        info.put("totalMemory", formatBytes(runtime.totalMemory()));
        info.put("freeMemory", formatBytes(runtime.freeMemory()));
        info.put("usedMemory", formatBytes(runtime.totalMemory() - runtime.freeMemory()));
        info.put("availableProcessors", runtime.availableProcessors());
        
        return info;
    }

    private Map<String, Object> getMemoryInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        
        Map<String, Object> heap = new LinkedHashMap<>();
        heap.put("used", formatBytes(memoryBean.getHeapMemoryUsage().getUsed()));
        heap.put("committed", formatBytes(memoryBean.getHeapMemoryUsage().getCommitted()));
        heap.put("max", formatBytes(memoryBean.getHeapMemoryUsage().getMax()));
        info.put("heap", heap);
        
        Map<String, Object> nonHeap = new LinkedHashMap<>();
        nonHeap.put("used", formatBytes(memoryBean.getNonHeapMemoryUsage().getUsed()));
        nonHeap.put("committed", formatBytes(memoryBean.getNonHeapMemoryUsage().getCommitted()));
        info.put("nonHeap", nonHeap);
        
        return info;
    }

    private Map<String, Object> getOsInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();
        
        info.put("name", osBean.getName());
        info.put("version", osBean.getVersion());
        info.put("arch", osBean.getArch());
        info.put("availableProcessors", osBean.getAvailableProcessors());
        info.put("systemLoadAverage", osBean.getSystemLoadAverage());
        
        return info;
    }

    private Map<String, Object> getDatabaseStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("connected", checkDatabaseConnection());
        
        if (checkDatabaseConnection()) {
            try (Connection conn = dataSource.getConnection()) {
                status.put("database", conn.getCatalog());
                status.put("driver", conn.getMetaData().getDatabaseProductName() + " " + conn.getMetaData().getDatabaseProductVersion());
            } catch (Exception e) {
                status.put("error", e.getMessage());
            }
        }
        
        return status;
    }

    private Map<String, Object> getRedisStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("connected", checkRedisConnection());
        
        if (checkRedisConnection()) {
            try {
                String pong = redisConnectionFactory.getConnection().ping();
                status.put("ping", pong);
            } catch (Exception e) {
                status.put("error", e.getMessage());
            }
        }
        
        return status;
    }

    private boolean checkDatabaseConnection() {
        try (Connection conn = dataSource.getConnection()) {
            return conn.isValid(3);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean checkRedisConnection() {
        try {
            return "PONG".equalsIgnoreCase(redisConnectionFactory.getConnection().ping());
        } catch (Exception e) {
            return false;
        }
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        String pre = "KMGTPE".charAt(exp - 1) + "B";
        return String.format("%.1f %s", bytes / Math.pow(1024, exp), pre);
    }

    private String formatUptime(long uptimeMs) {
        long seconds = uptimeMs / 1000;
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(days).append("d ");
        if (hours > 0) sb.append(hours).append("h ");
        if (minutes > 0) sb.append(minutes).append("m ");
        sb.append(secs).append("s");
        
        return sb.toString();
    }
}
