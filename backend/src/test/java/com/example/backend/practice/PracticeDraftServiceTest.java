package com.example.backend.practice;

import com.example.backend.BaseServiceTest;
import com.example.backend.mapper.PracticeDraftMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PracticeDraftServiceTest extends BaseServiceTest {

    @Mock
    private PracticeDraftMapper practiceDraftMapper;

    @InjectMocks
    private PracticeDraftService practiceDraftService;

    // ---- saveDraft ----

    @Nested
    @DisplayName("saveDraft()")
    class SaveDraftTests {

        @Test
        @DisplayName("should insert new draft when not exists")
        void insertNewDraft() {
            when(practiceDraftMapper.selectOne(any())).thenReturn(null);
            when(practiceDraftMapper.insert(any())).thenReturn(1);

            practiceDraftService.saveDraft(1L, 100L, "code", 1);

            verify(practiceDraftMapper).selectOne(any());
            verify(practiceDraftMapper).insert(any());
            verify(practiceDraftMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("should update existing draft when already exists")
        void updateExistingDraft() {
            PracticeDraft existing = new PracticeDraft();
            existing.setId(1L);
            existing.setUserId(1L);
            existing.setQuestionId(100L);
            existing.setContent("old code");
            existing.setLanguageId(1);

            when(practiceDraftMapper.selectOne(any())).thenReturn(existing);

            practiceDraftService.saveDraft(1L, 100L, "new code", 2);

            assertEquals("new code", existing.getContent());
            assertEquals(2, existing.getLanguageId());
            assertNotNull(existing.getUpdatedAt());
            verify(practiceDraftMapper).updateById(existing);
            verify(practiceDraftMapper, never()).insert(any());
        }
    }

    // ---- getDraft ----

    @Nested
    @DisplayName("getDraft()")
    class GetDraftTests {

        @Test
        @DisplayName("should return draft when found")
        void found() {
            PracticeDraft draft = new PracticeDraft();
            draft.setId(1L);
            draft.setUserId(1L);
            draft.setQuestionId(100L);
            draft.setContent("code");
            draft.setLanguageId(1);

            when(practiceDraftMapper.selectOne(any())).thenReturn(draft);

            PracticeDraft result = practiceDraftService.getDraft(1L, 100L);

            assertNotNull(result);
            assertEquals(100L, result.getQuestionId());
            assertEquals("code", result.getContent());
        }

        @Test
        @DisplayName("should return null when not found")
        void notFound() {
            when(practiceDraftMapper.selectOne(any())).thenReturn(null);

            PracticeDraft result = practiceDraftService.getDraft(1L, 999L);

            assertNull(result);
        }
    }

    // ---- listDrafts ----

    @Nested
    @DisplayName("listDrafts()")
    class ListDraftsTests {

        @Test
        @DisplayName("should return map of questionId to content")
        void returnsMap() {
            PracticeDraft draft1 = new PracticeDraft();
            draft1.setQuestionId(100L);
            draft1.setContent("code1");

            PracticeDraft draft2 = new PracticeDraft();
            draft2.setQuestionId(101L);
            draft2.setContent("code2");

            when(practiceDraftMapper.selectList(any())).thenReturn(List.of(draft1, draft2));

            Map<Long, String> result = practiceDraftService.listDrafts(1L);

            assertEquals(2, result.size());
            assertEquals("code1", result.get(100L));
            assertEquals("code2", result.get(101L));
        }

        @Test
        @DisplayName("should return empty map when no drafts")
        void emptyMap() {
            when(practiceDraftMapper.selectList(any())).thenReturn(List.of());

            Map<Long, String> result = practiceDraftService.listDrafts(1L);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }
    }

    // ---- deleteDraft ----

    @Nested
    @DisplayName("deleteDraft()")
    class DeleteDraftTests {

        @Test
        @DisplayName("should delete draft by userId and questionId")
        void deleteDraft() {
            practiceDraftService.deleteDraft(1L, 100L);

            verify(practiceDraftMapper).delete(any());
        }
    }
}
