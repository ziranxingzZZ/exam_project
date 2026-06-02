package com.example.backend.config;

import com.example.backend.course.Course;
import com.example.backend.exam.Exam;
import com.example.backend.question.Question;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class CacheService {

    private static final Logger log = LoggerFactory.getLogger(CacheService.class);

    private static final String QUESTION_KEY_PREFIX = "cache:question:";
    private static final String EXAM_KEY_PREFIX = "cache:exam:";
    private static final String COURSE_KEY_PREFIX = "cache:course:";

    private static final long QUESTION_TTL_MINUTES = 30;
    private static final long EXAM_TTL_MINUTES = 10;
    private static final long COURSE_TTL_MINUTES = 30;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public CacheService(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    // ==================== Question ====================

    public Question getQuestion(Long id) {
        try {
            String json = redisTemplate.opsForValue().get(QUESTION_KEY_PREFIX + id);
            if (json == null) {
                log.debug("Cache miss for question id={}", id);
                return null;
            }
            log.debug("Cache hit for question id={}", id);
            return objectMapper.readValue(json, Question.class);
        } catch (Exception e) {
            log.warn("Failed to get question from cache, id={}: {}", id, e.getMessage());
            return null;
        }
    }

    public void putQuestion(Question q) {
        try {
            String json = objectMapper.writeValueAsString(q);
            redisTemplate.opsForValue().set(QUESTION_KEY_PREFIX + q.getId(), json, QUESTION_TTL_MINUTES, TimeUnit.MINUTES);
            log.debug("Cached question id={}", q.getId());
            // 维护课程-题目反向索引
            if (q.getCourseId() != null) {
                try {
                    redisTemplate.opsForSet().add("cache:course_questions:" + q.getCourseId(), String.valueOf(q.getId()));
                } catch (Exception ex) {
                    log.warn("Failed to update course-question index for question id={}: {}", q.getId(), ex.getMessage());
                }
            }
        } catch (Exception e) {
            log.warn("Failed to cache question id={}: {}", q.getId(), e.getMessage());
        }
    }

    public void evictQuestion(Long id) {
        try {
            String json = redisTemplate.opsForValue().get(QUESTION_KEY_PREFIX + id);
            if (json != null) {
                try {
                    Question q = objectMapper.readValue(json, Question.class);
                    if (q.getCourseId() != null) {
                        redisTemplate.opsForSet().remove(
                            "cache:course_questions:" + q.getCourseId(),
                            String.valueOf(id)
                        );
                    }
                } catch (Exception e) {
                    log.warn("Failed to clean course-question index for question id={}: {}", id, e.getMessage());
                }
            }
            redisTemplate.delete(QUESTION_KEY_PREFIX + id);
            log.debug("Evicted question cache id={}", id);
        } catch (Exception e) {
            log.warn("Failed to evict question cache id={}: {}", id, e.getMessage());
        }
    }

    public void evictQuestionByCourse(Long courseId) {
        try {
            // 使用反向索引获取该课程下的题目ID列表
            String indexKey = "cache:course_questions:" + courseId;
            java.util.Set<String> questionIdStrs = redisTemplate.opsForSet().members(indexKey);
            if (questionIdStrs != null && !questionIdStrs.isEmpty()) {
                for (String qidStr : questionIdStrs) {
                    redisTemplate.delete(QUESTION_KEY_PREFIX + qidStr);
                }
                redisTemplate.delete(indexKey);
            }
            log.debug("Evicted questions by courseId={}, count={}", courseId, questionIdStrs != null ? questionIdStrs.size() : 0);
        } catch (Exception e) {
            log.warn("Failed to evict questions by courseId={}: {}", courseId, e.getMessage());
        }
    }

    public void evictAllQuestions() {
        evictByPattern(QUESTION_KEY_PREFIX + "*");
    }

    // ==================== Exam ====================

    public Exam getExam(Long id) {
        try {
            String json = redisTemplate.opsForValue().get(EXAM_KEY_PREFIX + id);
            if (json == null) {
                log.debug("Cache miss for exam id={}", id);
                return null;
            }
            log.debug("Cache hit for exam id={}", id);
            return objectMapper.readValue(json, Exam.class);
        } catch (Exception e) {
            log.warn("Failed to get exam from cache, id={}: {}", id, e.getMessage());
            return null;
        }
    }

    public void putExam(Exam exam) {
        try {
            String json = objectMapper.writeValueAsString(exam);
            redisTemplate.opsForValue().set(EXAM_KEY_PREFIX + exam.getId(), json, EXAM_TTL_MINUTES, TimeUnit.MINUTES);
            log.debug("Cached exam id={}", exam.getId());
        } catch (Exception e) {
            log.warn("Failed to cache exam id={}: {}", exam.getId(), e.getMessage());
        }
    }

    public void evictExam(Long id) {
        try {
            redisTemplate.delete(EXAM_KEY_PREFIX + id);
            log.debug("Evicted exam cache id={}", id);
        } catch (Exception e) {
            log.warn("Failed to evict exam cache id={}: {}", id, e.getMessage());
        }
    }

    public void evictAllExams() {
        evictByPattern(EXAM_KEY_PREFIX + "*");
    }

    // ==================== Course ====================

    public Course getCourse(Long id) {
        try {
            String json = redisTemplate.opsForValue().get(COURSE_KEY_PREFIX + id);
            if (json == null) {
                log.debug("Cache miss for course id={}", id);
                return null;
            }
            log.debug("Cache hit for course id={}", id);
            return objectMapper.readValue(json, Course.class);
        } catch (Exception e) {
            log.warn("Failed to get course from cache, id={}: {}", id, e.getMessage());
            return null;
        }
    }

    public void putCourse(Course course) {
        try {
            String json = objectMapper.writeValueAsString(course);
            redisTemplate.opsForValue().set(COURSE_KEY_PREFIX + course.getId(), json, COURSE_TTL_MINUTES, TimeUnit.MINUTES);
            log.debug("Cached course id={}", course.getId());
        } catch (Exception e) {
            log.warn("Failed to cache course id={}: {}", course.getId(), e.getMessage());
        }
    }

    public void evictCourse(Long courseId) {
        try {
            redisTemplate.delete(COURSE_KEY_PREFIX + courseId);
            log.debug("Evicted course cache id={}", courseId);
        } catch (Exception e) {
            log.warn("Failed to evict course cache id={}: {}", courseId, e.getMessage());
        }
    }

    public void evictAllCourses() {
        evictByPattern(COURSE_KEY_PREFIX + "*");
    }

    // ==================== Bulk helpers ====================

    private void evictByPattern(String pattern) {
        try (Cursor<String> cursor = redisTemplate.scan(
                ScanOptions.scanOptions().match(pattern).count(200).build())) {
            while (cursor.hasNext()) {
                String key = cursor.next();
                redisTemplate.delete(key);
            }
            log.debug("Evicted all caches matching pattern={}", pattern);
        } catch (Exception e) {
            log.warn("Failed to evict caches by pattern={}: {}", pattern, e.getMessage());
        }
    }
}
