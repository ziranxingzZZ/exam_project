package com.example.backend.config;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.SystemConfigMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SystemConfigService {

    private final SystemConfigMapper configMapper;

    public SystemConfigService(SystemConfigMapper configMapper) {
        this.configMapper = configMapper;
        initDefaultConfigs();
    }

    private void initDefaultConfigs() {
        initConfigIfNotExists("site.name", "在线考试系统", "网站名称");
        initConfigIfNotExists("exam.max_screen_switch", "3", "考试最大切屏次数");
        initConfigIfNotExists("exam.auto_submit_on_switch", "false", "切屏超限是否自动交卷");
        initConfigIfNotExists("exam.fullscreen_required", "true", "是否强制全屏考试");
        initConfigIfNotExists("login.max_failure", "5", "最大登录失败次数");
        initConfigIfNotExists("login.lock_minutes", "30", "账户锁定时长(分钟)");
        initConfigIfNotExists("email.notification_enabled", "true", "是否启用邮件通知");
        initConfigIfNotExists("backup.auto_backup_enabled", "false", "是否启用自动备份");
        initConfigIfNotExists("backup.auto_backup_cron", "0 0 2 * * ?", "自动备份定时表达式");
        initConfigIfNotExists("module.exam.enabled", "true", "考试模块开关");
        initConfigIfNotExists("module.homework.enabled", "true", "作业模块开关");
        initConfigIfNotExists("module.practice.enabled", "true", "练习模块开关");
        initConfigIfNotExists("module.wrong_question.enabled", "true", "错题本模块开关");
        initConfigIfNotExists("module.analytics.enabled", "true", "学情分析模块开关");
        initConfigIfNotExists("module.similarity.enabled", "true", "代码相似度检测模块开关");
        initConfigIfNotExists("module.debug.enabled", "true", "在线调试模块开关");
        initConfigIfNotExists("module.notification.enabled", "true", "消息通知模块开关");
        initConfigIfNotExists("module.export.enabled", "true", "数据导出模块开关");
        initConfigIfNotExists("module.backup.enabled", "true", "数据备份模块开关");
    }

    private void initConfigIfNotExists(String key, String value, String description) {
        QueryWrapper<SystemConfig> wrapper = new QueryWrapper<>();
        wrapper.eq("config_key", key);
        if (configMapper.selectCount(wrapper) == 0) {
            SystemConfig config = new SystemConfig();
            config.setConfigKey(key);
            config.setConfigValue(value);
            config.setDescription(description);
            configMapper.insert(config);
        }
    }

    public String getConfig(String key) {
        QueryWrapper<SystemConfig> wrapper = new QueryWrapper<>();
        wrapper.eq("config_key", key);
        SystemConfig config = configMapper.selectOne(wrapper);
        return config != null ? config.getConfigValue() : null;
    }

    public String getConfig(String key, String defaultValue) {
        String value = getConfig(key);
        return value != null ? value : defaultValue;
    }

    public int getConfigAsInt(String key, int defaultValue) {
        String value = getConfig(key);
        if (value != null) {
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    public boolean getConfigAsBoolean(String key, boolean defaultValue) {
        String value = getConfig(key);
        if (value != null) {
            return "true".equalsIgnoreCase(value) || "1".equals(value);
        }
        return defaultValue;
    }

    public List<SystemConfig> getAllConfigs() {
        return configMapper.selectList(new QueryWrapper<>());
    }

    public void setConfig(ExamUserDetails actor, String key, String value) {
        assertAdmin(actor);
        QueryWrapper<SystemConfig> wrapper = new QueryWrapper<>();
        wrapper.eq("config_key", key);
        SystemConfig config = configMapper.selectOne(wrapper);
        if (config != null) {
            config.setConfigValue(value);
            configMapper.updateById(config);
        } else {
            config = new SystemConfig();
            config.setConfigKey(key);
            config.setConfigValue(value);
            configMapper.insert(config);
        }
    }

    public void deleteConfig(ExamUserDetails actor, String key) {
        assertAdmin(actor);
        QueryWrapper<SystemConfig> wrapper = new QueryWrapper<>();
        wrapper.eq("config_key", key);
        configMapper.delete(wrapper);
    }

    public Map<String, String> getConfigsAsMap() {
        Map<String, String> map = new HashMap<>();
        for (SystemConfig config : getAllConfigs()) {
            map.put(config.getConfigKey(), config.getConfigValue());
        }
        return map;
    }

    public boolean isModuleEnabled(String moduleName) {
        return getConfigAsBoolean("module." + moduleName + ".enabled", true);
    }

    public void assertModuleEnabled(String moduleName) {
        if (!isModuleEnabled(moduleName)) {
            throw new IllegalStateException("模块【" + moduleName + "】已关闭，请联系管理员开启");
        }
    }

    private void assertAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("仅管理员可以执行此操作");
        }
    }
}
