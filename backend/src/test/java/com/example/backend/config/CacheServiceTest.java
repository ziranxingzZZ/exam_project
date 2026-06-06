package com.example.backend.config;

import com.example.backend.course.Course;
import com.example.backend.exam.Exam;
import com.example.backend.question.Question;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private SetOperations<String, String> setOperations;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private CacheService cacheService;

    // ════════════════════════════════════════════════════════════════════
    //  evictQuestion() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("evictQuestion()")
    class EvictQuestionTests {

        @Test
        @DisplayName("应使用正确的key删除题目缓存")
        void evictQuestion_shouldDeleteWithCorrectKey() {
            Long id = 42L;
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("cache:question:42")).thenReturn(null);
            cacheService.evictQuestion(id);
            verify(redisTemplate).delete("cache:question:42");
        }

        @Test
        @DisplayName("应对不同id使用不同的key")
        void evictQuestion_differentIds_shouldUseDifferentKeys() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("cache:question:1")).thenReturn(null);
            when(valueOperations.get("cache:question:2")).thenReturn(null);
            cacheService.evictQuestion(1L);
            cacheService.evictQuestion(2L);
            verify(redisTemplate).delete("cache:question:1");
            verify(redisTemplate).delete("cache:question:2");
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  evictExam() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("evictExam()")
    class EvictExamTests {

        @Test
        @DisplayName("应使用正确的key删除考试缓存")
        void evictExam_shouldDeleteWithCorrectKey() {
            Long id = 99L;
            cacheService.evictExam(id);
            verify(redisTemplate).delete("cache:exam:99");
        }

        @Test
        @DisplayName("应对不同id使用不同的key")
        void evictExam_differentIds_shouldUseDifferentKeys() {
            cacheService.evictExam(10L);
            cacheService.evictExam(20L);
            verify(redisTemplate).delete("cache:exam:10");
            verify(redisTemplate).delete("cache:exam:20");
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  evictCourse() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("evictCourse()")
    class EvictCourseTests {

        @Test
        @DisplayName("应使用正确的key删除课程缓存")
        void evictCourse_shouldDeleteWithCorrectKey() {
            Long id = 7L;
            cacheService.evictCourse(id);
            verify(redisTemplate).delete("cache:course:7");
        }

        @Test
        @DisplayName("应对不同id使用不同的key")
        void evictCourse_differentIds_shouldUseDifferentKeys() {
            cacheService.evictCourse(5L);
            cacheService.evictCourse(6L);
            verify(redisTemplate).delete("cache:course:5");
            verify(redisTemplate).delete("cache:course:6");
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  putQuestion() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("putQuestion()")
    class PutQuestionTests {

        @Test
        @DisplayName("应使用正确的key和TTL存储题目")
        void putQuestion_shouldSetWithCorrectKeyAndTTL() throws Exception {
            // Arrange
            Question q = new Question();
            q.setId(100L);
            q.setTitle("测试题目");
            String expectedJson = "{\"id\":100,\"title\":\"测试题目\"}";

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(objectMapper.writeValueAsString(q)).thenReturn(expectedJson);

            // Act
            cacheService.putQuestion(q);

            // Assert
            verify(valueOperations).set("cache:question:100", expectedJson, 30, TimeUnit.MINUTES);
        }

        @Test
        @DisplayName("有courseId时应维护课程-题目反向索引")
        void putQuestion_withCourseId_shouldUpdateReverseIndex() throws Exception {
            // Arrange
            Question q = new Question();
            q.setId(100L);
            q.setCourseId(50L);
            String json = "{}";

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(redisTemplate.opsForSet()).thenReturn(setOperations);
            when(objectMapper.writeValueAsString(q)).thenReturn(json);

            // Act
            cacheService.putQuestion(q);

            // Assert
            verify(setOperations).add("cache:course_questions:50", "100");
        }

        @Test
        @DisplayName("courseId为null时不应维护反向索引")
        void putQuestion_withNullCourseId_shouldNotUpdateReverseIndex() throws Exception {
            // Arrange
            Question q = new Question();
            q.setId(100L);
            q.setCourseId(null);
            String json = "{}";

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(objectMapper.writeValueAsString(q)).thenReturn(json);

            // Act
            cacheService.putQuestion(q);

            // Assert
            verify(redisTemplate, never()).opsForSet();
        }

        @Test
        @DisplayName("序列化异常时不应抛出异常")
        void putQuestion_serializationFails_shouldNotThrow() throws Exception {
            // Arrange
            Question q = new Question();
            q.setId(100L);
            when(objectMapper.writeValueAsString(q)).thenThrow(new JsonProcessingException("序列化失败") {});

            // Act & Assert
            assertDoesNotThrow(() -> cacheService.putQuestion(q));
            verify(redisTemplate, never()).opsForValue();
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  putExam() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("putExam()")
    class PutExamTests {

        @Test
        @DisplayName("应使用正确的key和TTL存储考试")
        void putExam_shouldSetWithCorrectKeyAndTTL() throws Exception {
            // Arrange
            Exam exam = new Exam();
            exam.setId(200L);
            exam.setName("期末考试");
            String expectedJson = "{\"id\":200,\"name\":\"期末考试\"}";

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(objectMapper.writeValueAsString(exam)).thenReturn(expectedJson);

            // Act
            cacheService.putExam(exam);

            // Assert
            verify(valueOperations).set("cache:exam:200", expectedJson, 10, TimeUnit.MINUTES);
        }

        @Test
        @DisplayName("序列化异常时不应抛出异常")
        void putExam_serializationFails_shouldNotThrow() throws Exception {
            // Arrange
            Exam exam = new Exam();
            exam.setId(200L);
            when(objectMapper.writeValueAsString(exam)).thenThrow(new JsonProcessingException("序列化失败") {});

            // Act & Assert
            assertDoesNotThrow(() -> cacheService.putExam(exam));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  putCourse() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("putCourse()")
    class PutCourseTests {

        @Test
        @DisplayName("应使用正确的key和TTL存储课程")
        void putCourse_shouldSetWithCorrectKeyAndTTL() throws Exception {
            // Arrange
            Course course = new Course();
            course.setId(300L);
            course.setName("数据结构");
            String expectedJson = "{\"id\":300,\"name\":\"数据结构\"}";

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(objectMapper.writeValueAsString(course)).thenReturn(expectedJson);

            // Act
            cacheService.putCourse(course);

            // Assert
            verify(valueOperations).set("cache:course:300", expectedJson, 30, TimeUnit.MINUTES);
        }

        @Test
        @DisplayName("序列化异常时不应抛出异常")
        void putCourse_serializationFails_shouldNotThrow() throws Exception {
            // Arrange
            Course course = new Course();
            course.setId(300L);
            when(objectMapper.writeValueAsString(course)).thenThrow(new JsonProcessingException("序列化失败") {});

            // Act & Assert
            assertDoesNotThrow(() -> cacheService.putCourse(course));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getQuestion() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getQuestion()")
    class GetQuestionTests {

        @Test
        @DisplayName("缓存命中时应返回反序列化的Question对象")
        void getQuestion_cacheHit_shouldReturnQuestion() throws Exception {
            // Arrange
            Long id = 100L;
            String json = "{\"id\":100,\"title\":\"测试题目\"}";
            Question expected = new Question();
            expected.setId(100L);
            expected.setTitle("测试题目");

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("cache:question:100")).thenReturn(json);
            when(objectMapper.readValue(json, Question.class)).thenReturn(expected);

            // Act
            Question result = cacheService.getQuestion(id);

            // Assert
            assertNotNull(result);
            assertEquals(100L, result.getId());
            assertEquals("测试题目", result.getTitle());
        }

        @Test
        @DisplayName("缓存未命中时应返回null")
        void getQuestion_cacheMiss_shouldReturnNull() {
            // Arrange
            Long id = 999L;
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("cache:question:999")).thenReturn(null);

            // Act
            Question result = cacheService.getQuestion(id);

            // Assert
            assertNull(result);
        }

        @Test
        @DisplayName("反序列化异常时应返回null且不抛出异常")
        void getQuestion_deserializationError_shouldReturnNull() throws Exception {
            // Arrange
            Long id = 100L;
            String json = "invalid json";

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("cache:question:100")).thenReturn(json);
            when(objectMapper.readValue(json, Question.class)).thenThrow(new JsonProcessingException("反序列化失败") {});

            // Act
            Question result = cacheService.getQuestion(id);

            // Assert
            assertNull(result);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  evictQuestionByCourse() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("evictQuestionByCourse()")
    class EvictQuestionByCourseTests {

        @Test
        @DisplayName("应根据反向索引删除该课程下所有题目缓存")
        void evictQuestionByCourse_shouldDeleteAllQuestionCaches() {
            // Arrange
            Long courseId = 50L;
            Set<String> questionIds = Set.of("100", "101", "102");

            when(redisTemplate.opsForSet()).thenReturn(setOperations);
            when(setOperations.members("cache:course_questions:50")).thenReturn(questionIds);

            // Act
            cacheService.evictQuestionByCourse(courseId);

            // Assert
            verify(redisTemplate).delete("cache:question:100");
            verify(redisTemplate).delete("cache:question:101");
            verify(redisTemplate).delete("cache:question:102");
            verify(redisTemplate).delete("cache:course_questions:50");
        }

        @Test
        @DisplayName("反向索引为空时不应删除任何题目缓存")
        void evictQuestionByCourse_emptyIndex_shouldNotDeleteAnyQuestion() {
            // Arrange
            Long courseId = 50L;
            when(redisTemplate.opsForSet()).thenReturn(setOperations);
            when(setOperations.members("cache:course_questions:50")).thenReturn(Set.of());

            // Act
            cacheService.evictQuestionByCourse(courseId);

            // Assert
            verify(redisTemplate, never()).delete(startsWith("cache:question:"));
        }

        @Test
        @DisplayName("反向索引为null时不应删除任何题目缓存")
        void evictQuestionByCourse_nullIndex_shouldNotDeleteAnyQuestion() {
            // Arrange
            Long courseId = 50L;
            when(redisTemplate.opsForSet()).thenReturn(setOperations);
            when(setOperations.members("cache:course_questions:50")).thenReturn(null);

            // Act
            cacheService.evictQuestionByCourse(courseId);

            // Assert
            verify(redisTemplate, never()).delete(startsWith("cache:question:"));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  evictAllQuestions() / evictAllExams() / evictAllCourses() tests
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("evictAllQuestions()")
    class EvictAllQuestionsTests {

        @Test
        @DisplayName("应通过scan匹配模式删除所有题目缓存")
        void evictAllQuestions_shouldScanAndDeleteByPattern() throws Exception {
            // Arrange
            Cursor<String> cursor = mock(Cursor.class);
            when(cursor.hasNext()).thenReturn(true, true, false);
            when(cursor.next()).thenReturn("cache:question:1", "cache:question:2");
            when(redisTemplate.scan(any())).thenReturn(cursor);

            // Act
            cacheService.evictAllQuestions();

            // Assert
            verify(redisTemplate).delete("cache:question:1");
            verify(redisTemplate).delete("cache:question:2");
        }
    }

    @Nested
    @DisplayName("evictAllExams()")
    class EvictAllExamsTests {

        @Test
        @DisplayName("应通过scan匹配模式删除所有考试缓存")
        void evictAllExams_shouldScanAndDeleteByPattern() throws Exception {
            // Arrange
            Cursor<String> cursor = mock(Cursor.class);
            when(cursor.hasNext()).thenReturn(true, false);
            when(cursor.next()).thenReturn("cache:exam:10");
            when(redisTemplate.scan(any())).thenReturn(cursor);

            // Act
            cacheService.evictAllExams();

            // Assert
            verify(redisTemplate).delete("cache:exam:10");
        }
    }

    @Nested
    @DisplayName("evictAllCourses()")
    class EvictAllCoursesTests {

        @Test
        @DisplayName("应通过scan匹配模式删除所有课程缓存")
        void evictAllCourses_shouldScanAndDeleteByPattern() throws Exception {
            // Arrange
            Cursor<String> cursor = mock(Cursor.class);
            when(cursor.hasNext()).thenReturn(true, false);
            when(cursor.next()).thenReturn("cache:course:5");
            when(redisTemplate.scan(any())).thenReturn(cursor);

            // Act
            cacheService.evictAllCourses();

            // Assert
            verify(redisTemplate).delete("cache:course:5");
        }
    }
}
