package com.example.backend.recommendation;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.mapper.PracticeSubmissionMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.mapper.WrongQuestionMapper;
import com.example.backend.practice.PracticeSubmission;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private WrongQuestionMapper wrongQuestionMapper;
    @Mock
    private PracticeSubmissionMapper practiceSubmissionMapper;
    @Mock
    private QuestionMapper questionMapper;
    @Mock
    private ExamUserMapper userMapper;

    @InjectMocks
    private RecommendationService recommendationService;

    private static final Long STUDENT_ID = 10L;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() {
        studentActor = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
    }

    private WrongQuestion buildWrongQuestion(Long id, Long questionId, int wrongCount) {
        WrongQuestion wq = new WrongQuestion();
        wq.setId(id);
        wq.setUserId(STUDENT_ID);
        wq.setQuestionId(questionId);
        wq.setWrongCount(wrongCount);
        wq.setFirstWrongAt(LocalDateTime.now().minusDays(5));
        wq.setLastWrongAt(LocalDateTime.now().minusDays(1));
        return wq;
    }

    private Question buildQuestion(Long id, String title, Difficulty difficulty, String knowledgePoints) {
        Question q = new Question();
        q.setId(id);
        q.setTitle(title);
        q.setDifficulty(difficulty);
        q.setKnowledgePoints(knowledgePoints);
        q.setDeleted(0);
        q.setPublished(1);
        q.setType(QuestionType.PROGRAMMING);
        return q;
    }

    private PracticeSubmission buildSubmission(Long id, Long questionId, String status) {
        PracticeSubmission sub = new PracticeSubmission();
        sub.setId(id);
        sub.setUserId(STUDENT_ID);
        sub.setQuestionId(questionId);
        sub.setStatus(status);
        sub.setCreatedAt(LocalDateTime.now().minusDays(1));
        return sub;
    }

    @Nested
    @DisplayName("getPersonalizedRecommendations")
    class GetPersonalizedRecommendations {

        @Test
        @DisplayName("should return recommendations based on weak knowledge points")
        void shouldReturnRecommendationsBasedOnWeaknesses() {
            WrongQuestion wq1 = buildWrongQuestion(1L, 101L, 3);
            WrongQuestion wq2 = buildWrongQuestion(2L, 102L, 2);
            List<WrongQuestion> wrongQuestions = List.of(wq1, wq2);

            Question q1 = buildQuestion(101L, "数组遍历", Difficulty.EASY, "数组");
            Question q2 = buildQuestion(102L, "链表操作", Difficulty.MEDIUM, "链表");

            PracticeSubmission sub1 = buildSubmission(1L, 101L, "WA");
            PracticeSubmission sub2 = buildSubmission(2L, 102L, "AC");

            when(wrongQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(wrongQuestions);
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub1, sub2));
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q1, q2));

            RecommendationResponse response = recommendationService.getPersonalizedRecommendations(studentActor);

            assertNotNull(response);
            assertEquals(2, response.getTotalWrongQuestions());
            assertFalse(response.getWeakKnowledgePoints().isEmpty());
            assertNotNull(response.getStudyPlan());
        }

        @Test
        @DisplayName("should handle student with no wrong questions - empty recommendations")
        void shouldHandleNoWrongQuestions() {
            when(wrongQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            RecommendationResponse response = recommendationService.getPersonalizedRecommendations(studentActor);

            assertNotNull(response);
            assertEquals(0, response.getTotalWrongQuestions());
            assertTrue(response.getWeakKnowledgePoints().isEmpty());
            assertEquals(100.0, response.getRecentAccuracy(), 0.01);
            assertNotNull(response.getStudyPlan());
            assertTrue(response.getStudyPlan().getDailySuggestions().stream()
                    .anyMatch(s -> s.contains("暂无错题")));
        }

        @Test
        @DisplayName("should calculate recent accuracy correctly")
        void shouldCalculateRecentAccuracy() {
            WrongQuestion wq = buildWrongQuestion(1L, 101L, 1);
            when(wrongQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(wq));

            PracticeSubmission ac1 = buildSubmission(1L, 101L, "AC");
            PracticeSubmission ac2 = buildSubmission(2L, 102L, "AC");
            PracticeSubmission wa1 = buildSubmission(3L, 103L, "WA");
            List<PracticeSubmission> submissions = List.of(ac1, ac2, wa1);
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(submissions);

            Question q = buildQuestion(101L, "测试题", Difficulty.EASY, "基础");
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q));

            RecommendationResponse response = recommendationService.getPersonalizedRecommendations(studentActor);

            // 2 AC out of 3 = 66.67%
            assertEquals(66.67, response.getRecentAccuracy(), 0.5);
        }

        @Test
        @DisplayName("should limit weak knowledge points to 10")
        void shouldLimitWeakKnowledgePoints() {
            // Create 12 wrong questions with different knowledge points
            List<WrongQuestion> wrongQuestions = java.util.stream.IntStream.rangeClosed(1, 12)
                    .mapToObj(i -> buildWrongQuestion((long) i, 100L + i, i))
                    .toList();

            List<PracticeSubmission> submissions = Collections.emptyList();

            when(wrongQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(wrongQuestions);
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(submissions);

            // Each wrong question has a unique knowledge point
            List<Question> questions = java.util.stream.IntStream.rangeClosed(1, 12)
                    .mapToObj(i -> buildQuestion(100L + i, "题" + i, Difficulty.MEDIUM, "知识点" + i))
                    .toList();
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(questions);

            RecommendationResponse response = recommendationService.getPersonalizedRecommendations(studentActor);

            assertTrue(response.getWeakKnowledgePoints().size() <= 10);
        }

        @Test
        @DisplayName("should sort weak points by priority descending")
        void shouldSortWeakPointsByPriority() {
            WrongQuestion wq1 = buildWrongQuestion(1L, 101L, 5);
            WrongQuestion wq2 = buildWrongQuestion(2L, 102L, 1);
            List<WrongQuestion> wrongQuestions = List.of(wq1, wq2);

            Question q1 = buildQuestion(101L, "高错题", Difficulty.HARD, "高频错点");
            Question q2 = buildQuestion(102L, "低错题", Difficulty.EASY, "低频错点");

            when(wrongQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(wrongQuestions);
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q1, q2));

            RecommendationResponse response = recommendationService.getPersonalizedRecommendations(studentActor);

            List<KnowledgePointAnalysis> weakPoints = response.getWeakKnowledgePoints();
            if (weakPoints.size() >= 2) {
                assertTrue(weakPoints.get(0).getPriority() >= weakPoints.get(1).getPriority());
            }
        }

        @Test
        @DisplayName("should generate study plan with correct suggestions for many wrong questions")
        void shouldGenerateStudyPlanWithManyWrongQuestions() {
            List<WrongQuestion> wrongQuestions = java.util.stream.IntStream.rangeClosed(1, 25)
                    .mapToObj(i -> buildWrongQuestion((long) i, 100L + i, i))
                    .toList();

            when(wrongQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(wrongQuestions);
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            List<Question> questions = java.util.stream.IntStream.rangeClosed(1, 25)
                    .mapToObj(i -> buildQuestion(100L + i, "题" + i, Difficulty.MEDIUM, "知识点" + i))
                    .toList();
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(questions);

            RecommendationResponse response = recommendationService.getPersonalizedRecommendations(studentActor);

            StudyPlan plan = response.getStudyPlan();
            assertNotNull(plan);
            assertTrue(plan.getDailySuggestions().stream()
                    .anyMatch(s -> s.contains("每天复习5-10道错题")));
            assertTrue(plan.getEstimatedDailyTime() >= 15);
        }

        @Test
        @DisplayName("should split comma-separated knowledge points")
        void shouldSplitCommaSeparatedKnowledgePoints() {
            WrongQuestion wq = buildWrongQuestion(1L, 101L, 3);
            when(wrongQuestionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(wq));
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            // Knowledge points with Chinese comma
            Question q = buildQuestion(101L, "综合题", Difficulty.MEDIUM, "数组，链表");
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q));

            RecommendationResponse response = recommendationService.getPersonalizedRecommendations(studentActor);

            // Should split "数组，链表" into two knowledge points
            List<KnowledgePointAnalysis> weakPoints = response.getWeakKnowledgePoints();
            assertTrue(weakPoints.size() >= 2);
        }
    }

    @Nested
    @DisplayName("generatePracticePaper")
    class GeneratePracticePaper {

        @Test
        @DisplayName("should generate practice paper with recommended questions")
        void shouldGeneratePracticePaper() {
            Question q1 = buildQuestion(201L, "练习题1", Difficulty.EASY, "数组");
            Question q2 = buildQuestion(202L, "练习题2", Difficulty.MEDIUM, "链表");
            List<Question> questions = List.of(q1, q2);

            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(questions);

            List<Question> result = recommendationService.generatePracticePaper(
                    studentActor, null, null, null, null, 5);

            assertNotNull(result);
            assertFalse(result.isEmpty());
        }

        @Test
        @DisplayName("should filter by difficulty")
        void shouldFilterByDifficulty() {
            Question easyQ = buildQuestion(201L, "简单题", Difficulty.EASY, "基础");
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(easyQ));

            List<Question> result = recommendationService.generatePracticePaper(
                    studentActor, null, null, "EASY", null, 5);

            assertNotNull(result);
            verify(questionMapper, atLeastOnce()).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("should filter by question type")
        void shouldFilterByType() {
            Question choiceQ = buildQuestion(201L, "选择题", Difficulty.EASY, "基础");
            choiceQ.setType(QuestionType.SINGLE_CHOICE);
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(choiceQ));

            List<Question> result = recommendationService.generatePracticePaper(
                    studentActor, null, "SINGLE_CHOICE", null, null, 5);

            assertNotNull(result);
            verify(questionMapper, atLeastOnce()).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("should filter by knowledge point")
        void shouldFilterByKnowledgePoint() {
            Question q = buildQuestion(201L, "数组题", Difficulty.EASY, "数组遍历");
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(q));

            List<Question> result = recommendationService.generatePracticePaper(
                    studentActor, null, null, null, "数组", 5);

            assertNotNull(result);
            verify(questionMapper, atLeastOnce()).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("should limit count to max 50")
        void shouldLimitCountToMax50() {
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            recommendationService.generatePracticePaper(
                    studentActor, null, null, null, null, 100);

            // The LIMIT in the query should be capped at 50
            verify(questionMapper, atLeastOnce()).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("should prefer unanswered questions and supplement with done ones if insufficient")
        void shouldSupplementWithDoneQuestionsIfInsufficient() {
            PracticeSubmission sub = buildSubmission(1L, 201L, "AC");
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(sub));

            // First call returns only 1 new question (insufficient), second call supplements
            Question newQ = buildQuestion(202L, "新题", Difficulty.EASY, "基础");
            Question doneQ = buildQuestion(201L, "已做题目", Difficulty.EASY, "基础");

            when(questionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(new ArrayList<>(List.of(newQ)))
                    .thenReturn(new ArrayList<>(List.of(doneQ)));

            List<Question> result = recommendationService.generatePracticePaper(
                    studentActor, null, null, null, null, 5);

            assertNotNull(result);
            // Should have supplemented with done question
            assertTrue(result.size() > 1);
        }

        @Test
        @DisplayName("should return empty list when no questions match")
        void shouldReturnEmptyWhenNoQuestionsMatch() {
            when(practiceSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(questionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            List<Question> result = recommendationService.generatePracticePaper(
                    studentActor, null, null, "HARD", null, 5);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }
    }
}
