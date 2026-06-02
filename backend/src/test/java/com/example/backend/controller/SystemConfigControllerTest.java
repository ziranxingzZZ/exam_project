package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.config.SystemConfig;
import com.example.backend.config.SystemConfigService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SystemConfigController 单元测试")
class SystemConfigControllerTest {

    @Mock
    private SystemConfigService configService;

    @InjectMocks
    private SystemConfigController systemConfigController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private ExamUserDetails adminUser;
    private ExamUserDetails teacherUser;
    private ExamUserDetails studentUser;

    @BeforeEach
    void setUp() {
        securityUtilMock = mockStatic(SecurityUtil.class);
        adminUser = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        teacherUser = new ExamUserDetails(2L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        studentUser = new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
    }

    private SystemConfig buildConfig(Long id, String key, String value, String description) {
        SystemConfig config = new SystemConfig();
        config.setId(id);
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setDescription(description);
        config.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0, 0));
        config.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 0, 0, 0));
        return config;
    }

    // ==================== 获取所有配置 ====================

    @Nested
    @DisplayName("获取所有配置接口")
    class GetAllConfigs {

        @Test
        @DisplayName("管理员获取所有配置 - 成功")
        void getAllConfigs_asAdmin_success() {
            List<SystemConfig> configs = List.of(
                    buildConfig(1L, "site.name", "在线考试系统", "网站名称"),
                    buildConfig(2L, "exam.max_screen_switch", "3", "考试最大切屏次数")
            );
            when(configService.getAllConfigs()).thenReturn(configs);

            Result<List<SystemConfig>> result = systemConfigController.getAllConfigs();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(2);
            assertThat(result.getData().get(0).getConfigKey()).isEqualTo("site.name");
        }

        @Test
        @DisplayName("无配置时返回空列表")
        void getAllConfigs_empty() {
            when(configService.getAllConfigs()).thenReturn(List.of());

            Result<List<SystemConfig>> result = systemConfigController.getAllConfigs();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isEmpty();
        }
    }

    // ==================== 获取配置Map ====================

    @Nested
    @DisplayName("获取配置Map接口")
    class GetConfigsAsMap {

        @Test
        @DisplayName("管理员获取配置Map - 成功")
        void getConfigsAsMap_success() {
            Map<String, String> map = new LinkedHashMap<>();
            map.put("site.name", "在线考试系统");
            map.put("exam.max_screen_switch", "3");
            when(configService.getConfigsAsMap()).thenReturn(map);

            Result<Map<String, String>> result = systemConfigController.getConfigsAsMap();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).containsEntry("site.name", "在线考试系统");
            assertThat(result.getData()).containsEntry("exam.max_screen_switch", "3");
        }

        @Test
        @DisplayName("无配置时返回空Map")
        void getConfigsAsMap_empty() {
            when(configService.getConfigsAsMap()).thenReturn(Map.of());

            Result<Map<String, String>> result = systemConfigController.getConfigsAsMap();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isEmpty();
        }
    }

    // ==================== 获取单个配置 ====================

    @Nested
    @DisplayName("获取单个配置接口")
    class GetConfig {

        @Test
        @DisplayName("管理员获取单个配置 - 成功")
        void getConfig_success() {
            when(configService.getConfig("site.name")).thenReturn("在线考试系统");

            Result<String> result = systemConfigController.getConfig("site.name");

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isEqualTo("在线考试系统");
        }

        @Test
        @DisplayName("获取不存在的配置 - 返回null")
        void getConfig_notFound_null() {
            when(configService.getConfig("nonexistent.key")).thenReturn(null);

            Result<String> result = systemConfigController.getConfig("nonexistent.key");

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isNull();
        }
    }

    // ==================== 设置配置 ====================

    @Nested
    @DisplayName("设置配置接口")
    class SetConfig {

        @Test
        @DisplayName("管理员设置配置 - 成功")
        void setConfig_asAdmin_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doNothing().when(configService).setConfig(adminUser, "site.name", "新系统名称");

            Result<Void> result = systemConfigController.setConfig("site.name", Map.of("value", "新系统名称"));

            assertThat(result.isSuccess()).isTrue();
            verify(configService).setConfig(adminUser, "site.name", "新系统名称");
        }

        @Test
        @DisplayName("非管理员设置配置 - 权限不足抛异常")
        void setConfig_notAdmin_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalStateException("仅管理员可以执行此操作"))
                    .when(configService).setConfig(teacherUser, "site.name", "新名称");

            assertThatThrownBy(() -> systemConfigController.setConfig("site.name", Map.of("value", "新名称")))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("仅管理员可以执行此操作");
        }

        @Test
        @DisplayName("学生设置配置 - 权限不足抛异常")
        void setConfig_asStudent_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doThrow(new IllegalStateException("仅管理员可以执行此操作"))
                    .when(configService).setConfig(studentUser, "site.name", "新名称");

            assertThatThrownBy(() -> systemConfigController.setConfig("site.name", Map.of("value", "新名称")))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("仅管理员可以执行此操作");
        }

        @Test
        @DisplayName("设置新配置项 - 成功创建")
        void setConfig_newKey_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doNothing().when(configService).setConfig(adminUser, "custom.key", "custom_value");

            Result<Void> result = systemConfigController.setConfig("custom.key", Map.of("value", "custom_value"));

            assertThat(result.isSuccess()).isTrue();
            verify(configService).setConfig(adminUser, "custom.key", "custom_value");
        }
    }

    // ==================== 删除配置 ====================

    @Nested
    @DisplayName("删除配置接口")
    class DeleteConfig {

        @Test
        @DisplayName("管理员删除配置 - 成功")
        void deleteConfig_asAdmin_success() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doNothing().when(configService).deleteConfig(adminUser, "custom.key");

            Result<Void> result = systemConfigController.deleteConfig("custom.key");

            assertThat(result.isSuccess()).isTrue();
            verify(configService).deleteConfig(adminUser, "custom.key");
        }

        @Test
        @DisplayName("非管理员删除配置 - 权限不足抛异常")
        void deleteConfig_notAdmin_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalStateException("仅管理员可以执行此操作"))
                    .when(configService).deleteConfig(teacherUser, "site.name");

            assertThatThrownBy(() -> systemConfigController.deleteConfig("site.name"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("仅管理员可以执行此操作");
        }

        @Test
        @DisplayName("学生删除配置 - 权限不足抛异常")
        void deleteConfig_asStudent_throws() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doThrow(new IllegalStateException("仅管理员可以执行此操作"))
                    .when(configService).deleteConfig(studentUser, "site.name");

            assertThatThrownBy(() -> systemConfigController.deleteConfig("site.name"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("仅管理员可以执行此操作");
        }
    }

    // ==================== 获取模块状态 ====================

    @Nested
    @DisplayName("获取模块状态接口")
    class GetModuleStatus {

        @Test
        @DisplayName("获取模块状态 - 所有模块启用")
        void getModuleStatus_allEnabled() {
            when(configService.isModuleEnabled(anyString())).thenReturn(true);

            Result<Map<String, Boolean>> result = systemConfigController.getModuleStatus();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(10);
            assertThat(result.getData().values()).allMatch(v -> v);
        }

        @Test
        @DisplayName("获取模块状态 - 部分模块禁用")
        void getModuleStatus_someDisabled() {
            when(configService.isModuleEnabled("exam")).thenReturn(true);
            when(configService.isModuleEnabled("homework")).thenReturn(true);
            when(configService.isModuleEnabled("practice")).thenReturn(false);
            when(configService.isModuleEnabled("wrong_question")).thenReturn(true);
            when(configService.isModuleEnabled("analytics")).thenReturn(true);
            when(configService.isModuleEnabled("similarity")).thenReturn(false);
            when(configService.isModuleEnabled("debug")).thenReturn(true);
            when(configService.isModuleEnabled("notification")).thenReturn(true);
            when(configService.isModuleEnabled("export")).thenReturn(true);
            when(configService.isModuleEnabled("backup")).thenReturn(true);

            Result<Map<String, Boolean>> result = systemConfigController.getModuleStatus();

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).hasSize(10);
            assertThat(result.getData().get("practice")).isFalse();
            assertThat(result.getData().get("similarity")).isFalse();
            assertThat(result.getData().get("exam")).isTrue();
        }

        @Test
        @DisplayName("获取模块状态 - 包含所有10个模块")
        void getModuleStatus_containsAllModules() {
            when(configService.isModuleEnabled(anyString())).thenReturn(true);

            Result<Map<String, Boolean>> result = systemConfigController.getModuleStatus();

            assertThat(result.getData()).containsKeys(
                    "exam", "homework", "practice", "wrong_question", "analytics",
                    "similarity", "debug", "notification", "export", "backup");
        }
    }
}
