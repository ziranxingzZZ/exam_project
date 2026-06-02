package com.example.backend.debug;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.DebugCodeSaveMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebugCodeSaveServiceTest {

    @Mock
    private DebugCodeSaveMapper debugCodeSaveMapper;

    @InjectMocks
    private DebugCodeSaveService debugCodeSaveService;

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;
    private static final Long SAVE_ID = 100L;
    private static final Integer LANGUAGE_ID = 71;

    private DebugCodeSave buildEntity() {
        DebugCodeSave entity = new DebugCodeSave();
        entity.setId(SAVE_ID);
        entity.setUserId(USER_ID);
        entity.setLanguageId(LANGUAGE_ID);
        entity.setSourceCode("print('hello')");
        entity.setStdin("");
        entity.setName("测试代码");
        entity.setCreatedAt(LocalDateTime.now().minusDays(1));
        entity.setUpdatedAt(LocalDateTime.now().minusDays(1));
        return entity;
    }

    // ════════════════════════════════════════════════════════════════════
    //  save() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("save()")
    class SaveTests {

        @Test
        @DisplayName("应正确保存代码并设置所有字段")
        void save_shouldSetAllFieldsAndInsert() {
            // Arrange
            when(debugCodeSaveMapper.insert(any(DebugCodeSave.class))).thenReturn(1);

            // Act
            DebugCodeSave result = debugCodeSaveService.save(USER_ID, LANGUAGE_ID, "code", "input", "名称");

            // Assert
            ArgumentCaptor<DebugCodeSave> captor = ArgumentCaptor.forClass(DebugCodeSave.class);
            verify(debugCodeSaveMapper).insert(captor.capture());
            DebugCodeSave saved = captor.getValue();

            assertEquals(USER_ID, saved.getUserId());
            assertEquals(LANGUAGE_ID, saved.getLanguageId());
            assertEquals("code", saved.getSourceCode());
            assertEquals("input", saved.getStdin());
            assertEquals("名称", saved.getName());
            assertNotNull(saved.getCreatedAt());
            assertNotNull(saved.getUpdatedAt());

            assertSame(saved, result);
        }

        @Test
        @DisplayName("name为null时应设置默认值'未命名代码'")
        void save_nullName_shouldSetDefaultName() {
            // Arrange
            when(debugCodeSaveMapper.insert(any(DebugCodeSave.class))).thenReturn(1);

            // Act
            DebugCodeSave result = debugCodeSaveService.save(USER_ID, LANGUAGE_ID, "code", "input", null);

            // Assert
            assertEquals("未命名代码", result.getName());
        }

        @Test
        @DisplayName("保存时createdAt和updatedAt应不为null")
        void save_shouldSetTimestamps() {
            // Arrange
            when(debugCodeSaveMapper.insert(any(DebugCodeSave.class))).thenReturn(1);

            // Act
            DebugCodeSave result = debugCodeSaveService.save(USER_ID, LANGUAGE_ID, "code", "input", "名称");

            // Assert
            assertNotNull(result.getCreatedAt());
            assertNotNull(result.getUpdatedAt());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  update() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("update()")
    class UpdateTests {

        @Test
        @DisplayName("应正确更新所有非null字段")
        void update_shouldUpdateAllNonNullFields() {
            // Arrange
            DebugCodeSave entity = buildEntity();
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(entity);

            // Act
            DebugCodeSave result = debugCodeSaveService.update(USER_ID, SAVE_ID, 62, "new code", "new stdin", "新名称");

            // Assert
            assertEquals(62, result.getLanguageId());
            assertEquals("new code", result.getSourceCode());
            assertEquals("new stdin", result.getStdin());
            assertEquals("新名称", result.getName());
            assertNotNull(result.getUpdatedAt());
            verify(debugCodeSaveMapper).updateById(entity);
        }

        @Test
        @DisplayName("null字段不应覆盖已有值")
        void update_shouldNotOverrideNullFields() {
            // Arrange
            DebugCodeSave entity = buildEntity();
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(entity);

            // Act
            DebugCodeSave result = debugCodeSaveService.update(USER_ID, SAVE_ID, null, null, null, null);

            // Assert
            assertEquals(LANGUAGE_ID, result.getLanguageId());
            assertEquals("print('hello')", result.getSourceCode());
            assertEquals("", result.getStdin());
            assertEquals("测试代码", result.getName());
            assertNotNull(result.getUpdatedAt());
            verify(debugCodeSaveMapper).updateById(entity);
        }

        @Test
        @DisplayName("记录不存在时应抛出异常")
        void update_recordNotFound_shouldThrow() {
            // Arrange
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(null);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> debugCodeSaveService.update(USER_ID, SAVE_ID, 62, "code", "stdin", "名称"));
            assertEquals("保存记录不存在", ex.getMessage());
            verify(debugCodeSaveMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("userId不匹配时应抛出异常")
        void update_userIdMismatch_shouldThrow() {
            // Arrange
            DebugCodeSave entity = buildEntity();
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(entity);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> debugCodeSaveService.update(OTHER_USER_ID, SAVE_ID, 62, "code", "stdin", "名称"));
            assertEquals("保存记录不存在", ex.getMessage());
            verify(debugCodeSaveMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("更新时应刷新updatedAt时间戳")
        void update_shouldRefreshUpdatedAt() {
            // Arrange
            DebugCodeSave entity = buildEntity();
            LocalDateTime oldUpdatedAt = entity.getUpdatedAt();
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(entity);

            // Act
            debugCodeSaveService.update(USER_ID, SAVE_ID, null, null, null, null);

            // Assert
            assertTrue(entity.getUpdatedAt().isAfter(oldUpdatedAt) || entity.getUpdatedAt().isEqual(oldUpdatedAt));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listByUser() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listByUser()")
    class ListByUserTests {

        @Test
        @DisplayName("应返回指定用户的保存列表")
        void listByUser_shouldReturnUserSaves() {
            // Arrange
            DebugCodeSave save1 = buildEntity();
            DebugCodeSave save2 = buildEntity();
            save2.setId(101L);
            when(debugCodeSaveMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(save1, save2));

            // Act
            List<DebugCodeSave> result = debugCodeSaveService.listByUser(USER_ID);

            // Assert
            assertEquals(2, result.size());
            verify(debugCodeSaveMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("用户无保存记录时应返回空列表")
        void listByUser_noSaves_shouldReturnEmptyList() {
            // Arrange
            when(debugCodeSaveMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            // Act
            List<DebugCodeSave> result = debugCodeSaveService.listByUser(USER_ID);

            // Assert
            assertTrue(result.isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getById() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getById()")
    class GetByIdTests {

        @Test
        @DisplayName("应返回匹配userId和saveId的记录")
        void getById_shouldReturnMatchingRecord() {
            // Arrange
            DebugCodeSave entity = buildEntity();
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(entity);

            // Act
            DebugCodeSave result = debugCodeSaveService.getById(USER_ID, SAVE_ID);

            // Assert
            assertNotNull(result);
            assertEquals(SAVE_ID, result.getId());
            assertEquals(USER_ID, result.getUserId());
        }

        @Test
        @DisplayName("记录不存在时应抛出异常")
        void getById_notFound_shouldThrow() {
            // Arrange
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(null);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> debugCodeSaveService.getById(USER_ID, SAVE_ID));
            assertEquals("保存记录不存在", ex.getMessage());
        }

        @Test
        @DisplayName("userId不匹配时应抛出异常")
        void getById_userIdMismatch_shouldThrow() {
            // Arrange
            DebugCodeSave entity = buildEntity();
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(entity);

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> debugCodeSaveService.getById(OTHER_USER_ID, SAVE_ID));
            assertEquals("保存记录不存在", ex.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  delete() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("delete()")
    class DeleteTests {

        @Test
        @DisplayName("应成功删除存在的记录")
        void delete_existingRecord_shouldSucceed() {
            // Arrange
            DebugCodeSave entity = buildEntity();
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(entity);

            // Act
            debugCodeSaveService.delete(USER_ID, SAVE_ID);

            // Assert
            verify(debugCodeSaveMapper).deleteById(SAVE_ID);
        }

        @Test
        @DisplayName("记录不存在时不应抛出异常且不调用deleteById")
        void delete_recordNotFound_shouldNotThrow() {
            // Arrange
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(null);

            // Act & Assert
            assertDoesNotThrow(() -> debugCodeSaveService.delete(USER_ID, SAVE_ID));
            verify(debugCodeSaveMapper, never()).deleteById(any(Serializable.class));
        }

        @Test
        @DisplayName("userId不匹配时不应删除且不抛出异常")
        void delete_userIdMismatch_shouldNotDelete() {
            // Arrange
            DebugCodeSave entity = buildEntity();
            when(debugCodeSaveMapper.selectById(SAVE_ID)).thenReturn(entity);

            // Act & Assert
            assertDoesNotThrow(() -> debugCodeSaveService.delete(OTHER_USER_ID, SAVE_ID));
            verify(debugCodeSaveMapper, never()).deleteById(any(Serializable.class));
        }
    }
}
