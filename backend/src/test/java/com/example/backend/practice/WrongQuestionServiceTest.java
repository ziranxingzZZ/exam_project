package com.example.backend.practice;

import com.example.backend.BaseServiceTest;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.mapper.WrongQuestionMapper;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WrongQuestionServiceTest extends BaseServiceTest {

    @Mock
    private WrongQuestionMapper wrongQuestionMapper;

    @Mock
    private QuestionMapper questionMapper;

    @InjectMocks
    private WrongQuestionService wrongQuestionService;

    // ---- recordWrongAnswer ----

    @Nested
    @DisplayName("recordWrongAnswer()")
    class RecordWrongAnswerTests {

        @Test
        @DisplayName("should insert new wrong question record when not exists")
        void insertNewRecord() {
            when(wrongQuestionMapper.selectOne(any())).thenReturn(null);
            when(wrongQuestionMapper.insert(any())).thenReturn(1);

            wrongQuestionService.recordWrongAnswer(1L, 100L);

            verify(wrongQuestionMapper).selectOne(any());
            verify(wrongQuestionMapper).insert(any());
            verify(wrongQuestionMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("should increment wrong count when record already exists")
        void incrementExistingRecord() {
            WrongQuestion existing = new WrongQuestion();
            existing.setId(1L);
            existing.setUserId(1L);
            existing.setQuestionId(100L);
            existing.setWrongCount(2);
            existing.setLastWrongAt(LocalDateTime.now().minusDays(1));

            when(wrongQuestionMapper.selectOne(any())).thenReturn(existing);

            wrongQuestionService.recordWrongAnswer(1L, 100L);

            assertEquals(3, existing.getWrongCount());
            assertNotNull(existing.getLastWrongAt());
            assertNull(existing.getMasteredAt());
            verify(wrongQuestionMapper).updateById(existing);
            verify(wrongQuestionMapper, never()).insert(any());
        }

        @Test
        @DisplayName("should clear masteredAt when re-answering wrong after mastered")
        void clearMasteredAtOnNewWrongAnswer() {
            WrongQuestion existing = new WrongQuestion();
            existing.setId(1L);
            existing.setUserId(1L);
            existing.setQuestionId(100L);
            existing.setWrongCount(1);
            existing.setMasteredAt(LocalDateTime.now().minusDays(1));

            when(wrongQuestionMapper.selectOne(any())).thenReturn(existing);

            wrongQuestionService.recordWrongAnswer(1L, 100L);

            assertNull(existing.getMasteredAt());
            assertEquals(2, existing.getWrongCount());
        }
    }

    // ---- markAsMastered ----

    @Nested
    @DisplayName("markAsMastered()")
    class MarkAsMasteredTests {

        @Test
        @DisplayName("should set masteredAt on existing wrong question")
        void markMastered() {
            WrongQuestion existing = new WrongQuestion();
            existing.setId(1L);
            existing.setUserId(1L);
            existing.setQuestionId(100L);

            when(wrongQuestionMapper.selectOne(any())).thenReturn(existing);

            wrongQuestionService.markAsMastered(1L, 100L);

            assertNotNull(existing.getMasteredAt());
            verify(wrongQuestionMapper).updateById(existing);
        }

        @Test
        @DisplayName("should do nothing when wrong question not found")
        void markMasteredNotFound() {
            when(wrongQuestionMapper.selectOne(any())).thenReturn(null);

            wrongQuestionService.markAsMastered(1L, 100L);

            verify(wrongQuestionMapper, never()).updateById(any());
        }
    }

    // ---- updateNote ----

    @Nested
    @DisplayName("updateNote()")
    class UpdateNoteTests {

        @Test
        @DisplayName("should update note on existing wrong question")
        void updateNote() {
            WrongQuestion existing = new WrongQuestion();
            existing.setId(1L);
            existing.setUserId(1L);
            existing.setQuestionId(100L);

            when(wrongQuestionMapper.selectOne(any())).thenReturn(existing);

            wrongQuestionService.updateNote(1L, 100L, "review this");

            assertEquals("review this", existing.getNote());
            verify(wrongQuestionMapper).updateById(existing);
        }

        @Test
        @DisplayName("should do nothing when wrong question not found")
        void updateNoteNotFound() {
            when(wrongQuestionMapper.selectOne(any())).thenReturn(null);

            wrongQuestionService.updateNote(1L, 100L, "note");

            verify(wrongQuestionMapper, never()).updateById(any());
        }
    }

    // ---- removeFromWrongBook ----

    @Nested
    @DisplayName("removeFromWrongBook()")
    class RemoveFromWrongBookTests {

        @Test
        @DisplayName("should delete wrong question record")
        void removeWrongQuestion() {
            wrongQuestionService.removeFromWrongBook(1L, 100L);

            verify(wrongQuestionMapper).delete(any());
        }
    }

    // ---- getWrongQuestions ----

    @Nested
    @DisplayName("getWrongQuestions()")
    class GetWrongQuestionsTests {

        @Test
        @DisplayName("should return all wrong questions when includeMastered=true")
        void includeMastered() {
            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of());

            List<WrongQuestion> result = wrongQuestionService.getWrongQuestions(1L, true);

            assertNotNull(result);
            verify(wrongQuestionMapper).selectList(any());
        }

        @Test
        @DisplayName("should filter mastered when includeMastered=false")
        void excludeMastered() {
            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of());

            wrongQuestionService.getWrongQuestions(1L, false);

            verify(wrongQuestionMapper).selectList(any());
        }
    }

    // ---- getWrongQuestionDetails ----

    @Nested
    @DisplayName("getWrongQuestionDetails()")
    class GetWrongQuestionDetailsTests {

        @Test
        @DisplayName("should return question details for valid questions")
        void returnsDetailsForValidQuestions() {
            WrongQuestion wq = new WrongQuestion();
            wq.setId(1L);
            wq.setUserId(1L);
            wq.setQuestionId(100L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq));

            Question q = new Question();
            q.setId(100L);
            q.setDeleted(0);
            when(questionMapper.selectList(any())).thenReturn(List.of(q));

            List<Question> result = wrongQuestionService.getWrongQuestionDetails(1L, false);

            assertEquals(1, result.size());
            assertEquals(100L, result.get(0).getId());
        }

        @Test
        @DisplayName("should skip questions that no longer exist")
        void skipsDeletedQuestions() {
            WrongQuestion wq = new WrongQuestion();
            wq.setId(1L);
            wq.setUserId(1L);
            wq.setQuestionId(999L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq));
            when(questionMapper.selectList(any())).thenReturn(List.of());

            List<Question> result = wrongQuestionService.getWrongQuestionDetails(1L, false);

            assertTrue(result.isEmpty());
        }
    }

    // ---- getWrongQuestionDetailsPaged ----

    @Nested
    @DisplayName("getWrongQuestionDetailsPaged()")
    class GetWrongQuestionDetailsPagedTests {

        @Test
        @DisplayName("should return paged results")
        void pagedResults() {
            WrongQuestion wq1 = new WrongQuestion();
            wq1.setId(1L);
            wq1.setQuestionId(100L);
            WrongQuestion wq2 = new WrongQuestion();
            wq2.setId(2L);
            wq2.setQuestionId(101L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq1, wq2));

            Question q1 = new Question();
            q1.setId(100L);
            q1.setDeleted(0);
            Question q2 = new Question();
            q2.setId(101L);
            q2.setDeleted(0);

            when(questionMapper.selectList(any())).thenReturn(List.of(q1, q2));

            PageResult<Question> result = wrongQuestionService.getWrongQuestionDetailsPaged(1L, false, 1, 10);

            assertTrue(result.isSuccess());
            assertEquals(2, result.getTotal());
            assertEquals(2, result.getRecords().size());
        }

        @Test
        @DisplayName("should return empty page when no wrong questions")
        void emptyPage() {
            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of());

            PageResult<Question> result = wrongQuestionService.getWrongQuestionDetailsPaged(1L, false, 1, 10);

            assertTrue(result.isSuccess());
            assertEquals(0, result.getTotal());
            assertTrue(result.getRecords().isEmpty());
        }
    }

    // ---- getWrongQuestion ----

    @Nested
    @DisplayName("getWrongQuestion()")
    class GetWrongQuestionTests {

        @Test
        @DisplayName("should return wrong question by userId and questionId")
        void found() {
            WrongQuestion wq = new WrongQuestion();
            wq.setId(1L);
            wq.setUserId(1L);
            wq.setQuestionId(100L);
            when(wrongQuestionMapper.selectOne(any())).thenReturn(wq);

            WrongQuestion result = wrongQuestionService.getWrongQuestion(1L, 100L);

            assertNotNull(result);
            assertEquals(100L, result.getQuestionId());
        }

        @Test
        @DisplayName("should return null when not found")
        void notFound() {
            when(wrongQuestionMapper.selectOne(any())).thenReturn(null);

            WrongQuestion result = wrongQuestionService.getWrongQuestion(1L, 999L);

            assertNull(result);
        }
    }

    // ---- countWrongQuestions ----

    @Nested
    @DisplayName("countWrongQuestions()")
    class CountWrongQuestionsTests {

        @Test
        @DisplayName("should count only valid questions")
        void countValidQuestions() {
            WrongQuestion wq1 = new WrongQuestion();
            wq1.setId(1L);
            wq1.setQuestionId(100L);
            WrongQuestion wq2 = new WrongQuestion();
            wq2.setId(2L);
            wq2.setQuestionId(101L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq1, wq2));

            Question q1 = new Question();
            q1.setId(100L);
            q1.setDeleted(0);
            when(questionMapper.selectList(any())).thenReturn(List.of(q1));

            int count = wrongQuestionService.countWrongQuestions(1L, false);

            assertEquals(1, count);
        }

        @Test
        @DisplayName("should return 0 when no wrong questions")
        void countZero() {
            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of());

            int count = wrongQuestionService.countWrongQuestions(1L, false);

            assertEquals(0, count);
        }
    }

    // ---- getAllWrongQuestions ----

    @Nested
    @DisplayName("getAllWrongQuestions()")
    class GetAllWrongQuestionsTests {

        @Test
        @DisplayName("should return all wrong questions")
        void returnsAll() {
            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of());

            List<WrongQuestion> result = wrongQuestionService.getAllWrongQuestions();

            assertNotNull(result);
            verify(wrongQuestionMapper).selectList(any());
        }
    }

    // ---- toggleStar ----

    @Nested
    @DisplayName("toggleStar()")
    class ToggleStarTests {

        @Test
        @DisplayName("should star an unstarred wrong question")
        void starUnstarred() {
            WrongQuestion wq = new WrongQuestion();
            wq.setId(1L);
            wq.setStarred(0);

            when(wrongQuestionMapper.selectOne(any())).thenReturn(wq);

            wrongQuestionService.toggleStar(1L, 100L);

            assertEquals(1, wq.getStarred());
            verify(wrongQuestionMapper).updateById(wq);
        }

        @Test
        @DisplayName("should unstar a starred wrong question")
        void unstarStarred() {
            WrongQuestion wq = new WrongQuestion();
            wq.setId(1L);
            wq.setStarred(1);

            when(wrongQuestionMapper.selectOne(any())).thenReturn(wq);

            wrongQuestionService.toggleStar(1L, 100L);

            assertEquals(0, wq.getStarred());
            verify(wrongQuestionMapper).updateById(wq);
        }

        @Test
        @DisplayName("should do nothing when wrong question not found")
        void toggleStarNotFound() {
            when(wrongQuestionMapper.selectOne(any())).thenReturn(null);

            wrongQuestionService.toggleStar(1L, 100L);

            verify(wrongQuestionMapper, never()).updateById(any());
        }
    }

    // ---- getStarredWrongQuestions ----

    @Nested
    @DisplayName("getStarredWrongQuestions()")
    class GetStarredWrongQuestionsTests {

        @Test
        @DisplayName("should return starred wrong questions")
        void returnsStarred() {
            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of());

            List<WrongQuestion> result = wrongQuestionService.getStarredWrongQuestions(1L);

            assertNotNull(result);
            verify(wrongQuestionMapper).selectList(any());
        }
    }

    // ---- getWrongCountByKnowledgePoint ----

    @Nested
    @DisplayName("getWrongCountByKnowledgePoint()")
    class GetWrongCountByKnowledgePointTests {

        @Test
        @DisplayName("should aggregate wrong count by knowledge point")
        void aggregateByKnowledgePoint() {
            WrongQuestion wq1 = new WrongQuestion();
            wq1.setId(1L);
            wq1.setQuestionId(100L);
            WrongQuestion wq2 = new WrongQuestion();
            wq2.setId(2L);
            wq2.setQuestionId(101L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq1, wq2));

            Question q1 = new Question();
            q1.setId(100L);
            q1.setDeleted(0);
            q1.setKnowledgePoints("算法,数组");

            Question q2 = new Question();
            q2.setId(101L);
            q2.setDeleted(0);
            q2.setKnowledgePoints("算法,链表");

            when(questionMapper.selectList(any())).thenReturn(List.of(q1, q2));

            Map<String, Integer> result = wrongQuestionService.getWrongCountByKnowledgePoint(1L, false);

            assertEquals(2, result.get("算法"));
            assertEquals(1, result.get("数组"));
            assertEquals(1, result.get("链表"));
        }

        @Test
        @DisplayName("should skip questions with null knowledge points")
        void skipNullKnowledgePoints() {
            WrongQuestion wq = new WrongQuestion();
            wq.setId(1L);
            wq.setQuestionId(100L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq));

            Question q = new Question();
            q.setId(100L);
            q.setDeleted(0);
            q.setKnowledgePoints(null);

            when(questionMapper.selectList(any())).thenReturn(List.of(q));

            Map<String, Integer> result = wrongQuestionService.getWrongCountByKnowledgePoint(1L, false);

            assertTrue(result.isEmpty());
        }
    }

    // ---- getKnowledgePointAnalysis ----

    @Nested
    @DisplayName("getKnowledgePointAnalysis()")
    class GetKnowledgePointAnalysisTests {

        @Test
        @DisplayName("should return analysis sorted by priority descending")
        void analysisSortedByPriority() {
            WrongQuestion wq1 = new WrongQuestion();
            wq1.setId(1L);
            wq1.setQuestionId(100L);
            WrongQuestion wq2 = new WrongQuestion();
            wq2.setId(2L);
            wq2.setQuestionId(101L);
            WrongQuestion wq3 = new WrongQuestion();
            wq3.setId(3L);
            wq3.setQuestionId(102L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq1, wq2, wq3));

            Question q1 = new Question();
            q1.setId(100L);
            q1.setDeleted(0);
            q1.setKnowledgePoints("算法");

            Question q2 = new Question();
            q2.setId(101L);
            q2.setDeleted(0);
            q2.setKnowledgePoints("算法");

            Question q3 = new Question();
            q3.setId(102L);
            q3.setDeleted(0);
            q3.setKnowledgePoints("数组");

            when(questionMapper.selectList(any())).thenReturn(List.of(q1, q2, q3));

            List<Map<String, Object>> result = wrongQuestionService.getKnowledgePointAnalysis(1L, false);

            assertFalse(result.isEmpty());
            // "算法" has wrongCount=2, "数组" has wrongCount=1
            assertEquals("算法", result.get(0).get("knowledgePoint"));
            assertEquals(2, result.get(0).get("wrongCount"));
        }
    }

    // ---- calculateReviewPriority ----

    @Nested
    @DisplayName("calculateReviewPriority()")
    class CalculateReviewPriorityTests {

        @Test
        @DisplayName("should return 5 for wrongCount >= 5")
        void priority5() {
            assertEquals(5, wrongQuestionService.calculateReviewPriority(5));
            assertEquals(5, wrongQuestionService.calculateReviewPriority(10));
        }

        @Test
        @DisplayName("should return 4 for wrongCount = 4")
        void priority4() {
            assertEquals(4, wrongQuestionService.calculateReviewPriority(4));
        }

        @Test
        @DisplayName("should return 3 for wrongCount = 3")
        void priority3() {
            assertEquals(3, wrongQuestionService.calculateReviewPriority(3));
        }

        @Test
        @DisplayName("should return 2 for wrongCount = 2")
        void priority2() {
            assertEquals(2, wrongQuestionService.calculateReviewPriority(2));
        }

        @Test
        @DisplayName("should return 1 for wrongCount = 1")
        void priority1() {
            assertEquals(1, wrongQuestionService.calculateReviewPriority(1));
        }
    }

    // ---- getWrongQuestionsByFilters ----

    @Nested
    @DisplayName("getWrongQuestionsByFilters()")
    class GetWrongQuestionsByFiltersTests {

        @Test
        @DisplayName("should filter by difficulty")
        void filterByDifficulty() {
            WrongQuestion wq1 = new WrongQuestion();
            wq1.setId(1L);
            wq1.setQuestionId(100L);
            WrongQuestion wq2 = new WrongQuestion();
            wq2.setId(2L);
            wq2.setQuestionId(101L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq1, wq2));

            Question q1 = new Question();
            q1.setId(100L);
            q1.setDeleted(0);
            q1.setDifficulty(Difficulty.HARD);
            q1.setType(QuestionType.PROGRAMMING);

            Question q2 = new Question();
            q2.setId(101L);
            q2.setDeleted(0);
            q2.setDifficulty(Difficulty.EASY);
            q2.setType(QuestionType.PROGRAMMING);

            when(questionMapper.selectList(any())).thenReturn(List.of(q1, q2));

            List<Question> result = wrongQuestionService.getWrongQuestionsByFilters(
                    1L, "HARD", null, false, null, null, null, null);

            assertEquals(1, result.size());
            assertEquals(Difficulty.HARD, result.get(0).getDifficulty());
        }

        @Test
        @DisplayName("should filter by type")
        void filterByType() {
            WrongQuestion wq1 = new WrongQuestion();
            wq1.setId(1L);
            wq1.setQuestionId(100L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq1));

            Question q1 = new Question();
            q1.setId(100L);
            q1.setDeleted(0);
            q1.setDifficulty(Difficulty.EASY);
            q1.setType(QuestionType.SINGLE_CHOICE);

            when(questionMapper.selectList(any())).thenReturn(List.of(q1));

            List<Question> result = wrongQuestionService.getWrongQuestionsByFilters(
                    1L, null, "SINGLE_CHOICE", false, null, null, null, null);

            assertEquals(1, result.size());
            assertEquals(QuestionType.SINGLE_CHOICE, result.get(0).getType());
        }

        @Test
        @DisplayName("should filter by knowledge point substring")
        void filterByKnowledgePoint() {
            WrongQuestion wq1 = new WrongQuestion();
            wq1.setId(1L);
            wq1.setQuestionId(100L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq1));

            Question q1 = new Question();
            q1.setId(100L);
            q1.setDeleted(0);
            q1.setDifficulty(Difficulty.EASY);
            q1.setType(QuestionType.PROGRAMMING);
            q1.setKnowledgePoints("二叉树,递归");

            when(questionMapper.selectList(any())).thenReturn(List.of(q1));

            List<Question> result = wrongQuestionService.getWrongQuestionsByFilters(
                    1L, null, null, false, null, "二叉树", null, null);

            assertEquals(1, result.size());
        }

        @Test
        @DisplayName("should return empty when no questions match filter")
        void noMatchReturnsEmpty() {
            WrongQuestion wq1 = new WrongQuestion();
            wq1.setId(1L);
            wq1.setQuestionId(100L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq1));

            Question q1 = new Question();
            q1.setId(100L);
            q1.setDeleted(0);
            q1.setDifficulty(Difficulty.EASY);
            q1.setType(QuestionType.PROGRAMMING);

            when(questionMapper.selectList(any())).thenReturn(List.of(q1));

            List<Question> result = wrongQuestionService.getWrongQuestionsByFilters(
                    1L, "HARD", null, false, null, null, null, null);

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("should return all when no filters applied")
        void noFiltersReturnsAll() {
            WrongQuestion wq1 = new WrongQuestion();
            wq1.setId(1L);
            wq1.setQuestionId(100L);

            when(wrongQuestionMapper.selectList(any())).thenReturn(List.of(wq1));

            Question q1 = new Question();
            q1.setId(100L);
            q1.setDeleted(0);
            q1.setDifficulty(Difficulty.EASY);
            q1.setType(QuestionType.PROGRAMMING);

            when(questionMapper.selectList(any())).thenReturn(List.of(q1));

            List<Question> result = wrongQuestionService.getWrongQuestionsByFilters(
                    1L, null, null, false, null, null, null, null);

            assertEquals(1, result.size());
        }
    }
}
