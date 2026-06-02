package com.example.backend.config;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.SystemConfigMapper;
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
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SystemConfigServiceTest {

    @Mock
    private SystemConfigMapper configMapper;

    @InjectMocks
    private SystemConfigService systemConfigService;

    // 构造辅助方法

    private ExamUserDetails adminUser() {
        return new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
    }

    private ExamUserDetails teacherUser() {
        return new ExamUserDetails(2L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
    }

    private SystemConfig buildConfig(String key, String value) {
        SystemConfig config = new SystemConfig();
        config.setId(1L);
        config.setConfigKey(key);
        config.setConfigValue(value);
        return config;
    }

    // ════════════════════════════════════════════════════════════════════
    //  getConfig(String key) 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getConfig(String key)")
    class GetConfigTests {

        @Test
        @DisplayName("配置存在时应返回配置值")
        void shouldReturnValueWhenConfigExists() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("site.name", "在线考试系统"));

            String result = systemConfigService.getConfig("site.name");

            assertEquals("在线考试系统", result);
        }

        @Test
        @DisplayName("配置不存在时应返回null")
        void shouldReturnNullWhenConfigNotFound() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            String result = systemConfigService.getConfig("nonexistent.key");

            assertNull(result);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getConfig(String key, String defaultValue) 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getConfig(String key, String defaultValue)")
    class GetConfigWithDefaultTests {

        @Test
        @DisplayName("配置存在时应返回配置值")
        void shouldReturnValueWhenConfigExists() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("site.name", "在线考试系统"));

            String result = systemConfigService.getConfig("site.name", "默认值");

            assertEquals("在线考试系统", result);
        }

        @Test
        @DisplayName("配置不存在时应返回默认值")
        void shouldReturnDefaultWhenConfigNotFound() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            String result = systemConfigService.getConfig("nonexistent.key", "默认值");

            assertEquals("默认值", result);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getConfigAsInt() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getConfigAsInt()")
    class GetConfigAsIntTests {

        @Test
        @DisplayName("配置为有效整数时应正确解析")
        void shouldParseValidInteger() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("exam.max_screen_switch", "3"));

            int result = systemConfigService.getConfigAsInt("exam.max_screen_switch", 0);

            assertEquals(3, result);
        }

        @Test
        @DisplayName("配置不存在时应返回默认值")
        void shouldReturnDefaultWhenConfigNotFound() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            int result = systemConfigService.getConfigAsInt("nonexistent.key", 10);

            assertEquals(10, result);
        }

        @Test
        @DisplayName("配置值不是整数时应返回默认值")
        void shouldReturnDefaultWhenValueIsNotInteger() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("site.name", "不是数字"));

            int result = systemConfigService.getConfigAsInt("site.name", 5);

            assertEquals(5, result);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getConfigAsBoolean() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getConfigAsBoolean()")
    class GetConfigAsBooleanTests {

        @Test
        @DisplayName("配置值为true时应返回true")
        void shouldReturnTrueWhenValueIsTrue() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("exam.fullscreen_required", "true"));

            assertTrue(systemConfigService.getConfigAsBoolean("exam.fullscreen_required", false));
        }

        @Test
        @DisplayName("配置值为TRUE(大写)时应返回true")
        void shouldReturnTrueWhenValueIsUpperCaseTrue() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("exam.fullscreen_required", "TRUE"));

            assertTrue(systemConfigService.getConfigAsBoolean("exam.fullscreen_required", false));
        }

        @Test
        @DisplayName("配置值为1时应返回true")
        void shouldReturnTrueWhenValueIsOne() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("some.flag", "1"));

            assertTrue(systemConfigService.getConfigAsBoolean("some.flag", false));
        }

        @Test
        @DisplayName("配置值为false时应返回false")
        void shouldReturnFalseWhenValueIsFalse() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("exam.auto_submit_on_switch", "false"));

            assertFalse(systemConfigService.getConfigAsBoolean("exam.auto_submit_on_switch", true));
        }

        @Test
        @DisplayName("配置不存在时应返回默认值")
        void shouldReturnDefaultWhenConfigNotFound() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            assertTrue(systemConfigService.getConfigAsBoolean("nonexistent.key", true));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getAllConfigs() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getAllConfigs()")
    class GetAllConfigsTests {

        @Test
        @DisplayName("应返回所有配置列表")
        void shouldReturnAllConfigs() {
            SystemConfig config1 = buildConfig("site.name", "在线考试系统");
            SystemConfig config2 = buildConfig("exam.max_screen_switch", "3");
            when(configMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(config1, config2));

            List<SystemConfig> result = systemConfigService.getAllConfigs();

            assertEquals(2, result.size());
            verify(configMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("无配置时应返回空列表")
        void shouldReturnEmptyListWhenNoConfigs() {
            when(configMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<SystemConfig> result = systemConfigService.getAllConfigs();

            assertTrue(result.isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  setConfig() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("setConfig()")
    class SetConfigTests {

        @BeforeEach
        void resetMocks() {
            reset(configMapper);
        }

        @Test
        @DisplayName("管理员更新已有配置时应调用updateById")
        void shouldUpdateExistingConfigWhenAdmin() {
            SystemConfig existing = buildConfig("site.name", "旧名称");
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(existing);
            when(configMapper.updateById(any(SystemConfig.class))).thenReturn(1);

            systemConfigService.setConfig(adminUser(), "site.name", "新名称");

            ArgumentCaptor<SystemConfig> captor = ArgumentCaptor.forClass(SystemConfig.class);
            verify(configMapper).updateById(captor.capture());
            assertEquals("新名称", captor.getValue().getConfigValue());
        }

        @Test
        @DisplayName("管理员新增配置时应调用insert")
        void shouldInsertNewConfigWhenAdmin() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
            when(configMapper.insert(any(SystemConfig.class))).thenReturn(1);

            systemConfigService.setConfig(adminUser(), "new.key", "新值");

            ArgumentCaptor<SystemConfig> captor = ArgumentCaptor.forClass(SystemConfig.class);
            verify(configMapper).insert(captor.capture());
            assertEquals("new.key", captor.getValue().getConfigKey());
            assertEquals("新值", captor.getValue().getConfigValue());
        }

        @Test
        @DisplayName("非管理员设置配置时应抛出异常")
        void shouldThrowWhenNonAdminSetsConfig() {
            assertThrows(IllegalStateException.class,
                    () -> systemConfigService.setConfig(teacherUser(), "site.name", "值"));

            verify(configMapper, never()).updateById(any());
            verify(configMapper, never()).insert(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  deleteConfig() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("deleteConfig()")
    class DeleteConfigTests {

        @Test
        @DisplayName("管理员删除配置时应调用delete")
        void shouldDeleteConfigWhenAdmin() {
            when(configMapper.delete(any(QueryWrapper.class))).thenReturn(1);

            systemConfigService.deleteConfig(adminUser(), "site.name");

            verify(configMapper).delete(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("非管理员删除配置时应抛出异常")
        void shouldThrowWhenNonAdminDeletesConfig() {
            assertThrows(IllegalStateException.class,
                    () -> systemConfigService.deleteConfig(teacherUser(), "site.name"));

            verify(configMapper, never()).delete(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getConfigsAsMap() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getConfigsAsMap()")
    class GetConfigsAsMapTests {

        @Test
        @DisplayName("应将配置列表转换为Map")
        void shouldConvertConfigsToMap() {
            SystemConfig config1 = buildConfig("site.name", "在线考试系统");
            SystemConfig config2 = buildConfig("exam.max_screen_switch", "3");
            when(configMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(config1, config2));

            Map<String, String> result = systemConfigService.getConfigsAsMap();

            assertEquals(2, result.size());
            assertEquals("在线考试系统", result.get("site.name"));
            assertEquals("3", result.get("exam.max_screen_switch"));
        }

        @Test
        @DisplayName("无配置时应返回空Map")
        void shouldReturnEmptyMapWhenNoConfigs() {
            when(configMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            Map<String, String> result = systemConfigService.getConfigsAsMap();

            assertTrue(result.isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  isModuleEnabled() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("isModuleEnabled()")
    class IsModuleEnabledTests {

        @Test
        @DisplayName("模块配置为true时应返回true")
        void shouldReturnTrueWhenModuleEnabled() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("module.exam.enabled", "true"));

            assertTrue(systemConfigService.isModuleEnabled("exam"));
        }

        @Test
        @DisplayName("模块配置为false时应返回false")
        void shouldReturnFalseWhenModuleDisabled() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("module.homework.enabled", "false"));

            assertFalse(systemConfigService.isModuleEnabled("homework"));
        }

        @Test
        @DisplayName("模块配置不存在时默认返回true")
        void shouldReturnTrueByDefaultWhenModuleConfigNotFound() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);

            assertTrue(systemConfigService.isModuleEnabled("unknown"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  assertModuleEnabled() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("assertModuleEnabled()")
    class AssertModuleEnabledTests {

        @Test
        @DisplayName("模块已启用时不应抛出异常")
        void shouldNotThrowWhenModuleEnabled() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("module.exam.enabled", "true"));

            assertDoesNotThrow(() -> systemConfigService.assertModuleEnabled("exam"));
        }

        @Test
        @DisplayName("模块已关闭时应抛出IllegalStateException")
        void shouldThrowWhenModuleDisabled() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("module.homework.enabled", "false"));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> systemConfigService.assertModuleEnabled("homework"));
            assertTrue(ex.getMessage().contains("homework"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  assertAdmin() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("assertAdmin()")
    class AssertAdminTests {

        @Test
        @DisplayName("SUPER_ADMIN用户不应抛出异常")
        void shouldNotThrowForSuperAdmin() {
            when(configMapper.selectOne(any(QueryWrapper.class))).thenReturn(buildConfig("site.name", "值"));
            when(configMapper.updateById(any(SystemConfig.class))).thenReturn(1);

            assertDoesNotThrow(() -> systemConfigService.setConfig(adminUser(), "site.name", "新值"));
        }

        @Test
        @DisplayName("TEACHER用户应抛出IllegalStateException")
        void shouldThrowForTeacher() {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> systemConfigService.setConfig(teacherUser(), "site.name", "值"));
            assertEquals("仅管理员可以执行此操作", ex.getMessage());
        }

        @Test
        @DisplayName("STUDENT用户应抛出IllegalStateException")
        void shouldThrowForStudent() {
            ExamUserDetails student = new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> systemConfigService.deleteConfig(student, "site.name"));
            assertEquals("仅管理员可以执行此操作", ex.getMessage());
        }
    }
}
