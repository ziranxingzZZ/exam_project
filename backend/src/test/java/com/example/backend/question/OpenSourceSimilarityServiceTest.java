package com.example.backend.question;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamSubmission;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkSubmission;
import com.example.backend.mapper.*;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.similarity.CodeSimilarityResult;
import com.example.backend.similarity.OpenSourceSimilarityService;
import com.example.backend.similarity.PlagiarismCheckConfig;
import com.example.backend.similarity.dto.SimilarityResultResponse;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OpenSourceSimilarityServiceTest {

    @Mock
    private PlagiarismCheckConfig plagiarismCheckConfig;
    @Mock
    private ExamUserMapper userMapper;
    @Mock
    private QuestionMapper questionMapper;
    @Mock
    private ExamMapper examMapper;
    @Mock
    private ExamSubmissionMapper examSubmissionMapper;
    @Mock
    private HomeworkMapper homeworkMapper;
    @Mock
    private HomeworkSubmissionMapper homeworkSubmissionMapper;
    @Mock
    private CodeSimilarityResultMapper similarityResultMapper;
    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private OpenSourceSimilarityService openSourceSimilarityService;

    private ExamUserDetails teacherDetails;
    private ExamUserDetails adminDetails;
    private ExamUserDetails studentDetails;

    @BeforeEach
    void setUp() {
        teacherDetails = new ExamUserDetails(1L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        adminDetails = new ExamUserDetails(2L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentDetails = new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());
    }

    // ════════════════════════════════════════════════════════════════════
    //  checkAgainstOpenSource() 公开方法测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("考试开源代码检测 - checkAgainstOpenSource")
    class CheckAgainstOpenSourceTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void checkAgainstOpenSource_studentRole_shouldThrow() {
            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> openSourceSimilarityService.checkAgainstOpenSource(studentDetails, 1L, 1L));
            assertEquals("无权限", exception.getMessage());
        }

        @Test
        @DisplayName("检测功能未启用时应抛出异常")
        void checkAgainstOpenSource_disabled_shouldThrow() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(false);

            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, 1L));
            assertEquals("开源代码检测功能未启用", exception.getMessage());
        }

        @Test
        @DisplayName("考试不存在时应抛出异常")
        void checkAgainstOpenSource_examNotFound_shouldThrow() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(examMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 999L, 1L));
            assertEquals("考试不存在", exception.getMessage());
        }

        @Test
        @DisplayName("考试已删除时应抛出异常")
        void checkAgainstOpenSource_examDeleted_shouldThrow() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            Exam deletedExam = new Exam();
            deletedExam.setId(1L);
            deletedExam.setDeleted(1);
            when(examMapper.selectById(1L)).thenReturn(deletedExam);

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, 1L));
            assertEquals("考试不存在", exception.getMessage());
        }

        @Test
        @DisplayName("非创建者且非管理员应抛出无权异常")
        void checkAgainstOpenSource_notCreator_shouldThrow() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(99L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);

            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, 1L));
            assertEquals("无权进行开源代码检测", exception.getMessage());
        }

        @Test
        @DisplayName("管理员可以检测非自己创建的考试")
        void checkAgainstOpenSource_adminCanCheckOtherExam() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(99L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkAgainstOpenSource(adminDetails, 1L, null);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("无提交记录时应返回空列表")
        void checkAgainstOpenSource_noSubmissions_shouldReturnEmpty() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(1L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, null);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("有匹配的开源代码时应返回检测结果")
        void checkAgainstOpenSource_withMatchingCode_shouldReturnResults() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(plagiarismCheckConfig.getServiceUrl()).thenReturn(null);

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(1L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission submission = new ExamSubmission();
            submission.setId(100L);
            submission.setExamId(1L);
            submission.setStudentId(10L);
            submission.setQuestionId(1L);
            submission.setLanguageId(8);
            submission.setSourceCode("void quickSort(int[] arr, int low, int high) { " +
                    "if (low < high) { int pi = partition(arr, low, high); " +
                    "quickSort(arr, low, pi - 1); quickSort(arr, pi + 1, high); } }");
            submission.setCreatedAt(LocalDateTime.now());

            when(examSubmissionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(submission));
            when(similarityResultMapper.insert(any(CodeSimilarityResult.class))).thenReturn(1);

            ExamUser user = new ExamUser();
            user.setId(10L);
            user.setUsername("student1");
            user.setRealName("张三");
            when(userMapper.selectById(10L)).thenReturn(user);

            Question question = new Question();
            question.setId(1L);
            question.setTitle("排序题");
            when(questionMapper.selectById(1L)).thenReturn(question);

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, 1L);

            assertNotNull(result);
            assertFalse(result.isEmpty());
            assertEquals("张三", result.get(0).getStudent1Name());
            assertEquals("排序题", result.get(0).getQuestionTitle());
        }

        @Test
        @DisplayName("同一学生多次提交只取最新一次")
        void checkAgainstOpenSource_sameStudentMultipleSubmissions_shouldTakeLatest() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(plagiarismCheckConfig.getServiceUrl()).thenReturn(null);

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(1L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission sub1 = new ExamSubmission();
            sub1.setId(100L);
            sub1.setExamId(1L);
            sub1.setStudentId(10L);
            sub1.setQuestionId(1L);
            sub1.setLanguageId(8);
            sub1.setSourceCode("int x = 1;");
            sub1.setCreatedAt(LocalDateTime.now().minusHours(2));

            ExamSubmission sub2 = new ExamSubmission();
            sub2.setId(101L);
            sub2.setExamId(1L);
            sub2.setStudentId(10L);
            sub2.setQuestionId(1L);
            sub2.setLanguageId(8);
            sub2.setSourceCode("void bubbleSort(int[] arr) { int n = arr.length; }");
            sub2.setCreatedAt(LocalDateTime.now().minusHours(1));

            when(examSubmissionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(sub2, sub1));
            when(similarityResultMapper.insert(any(CodeSimilarityResult.class))).thenReturn(1);

            openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, null);

            verify(similarityResultMapper, atMostOnce()).insert(any(CodeSimilarityResult.class));
        }

        @Test
        @DisplayName("检测前应删除该考试的旧开源检测结果")
        void checkAgainstOpenSource_shouldDeleteOldResults() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            lenient().when(plagiarismCheckConfig.getServiceUrl()).thenReturn(null);

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(1L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, 1L);

            verify(similarityResultMapper).delete(any(QueryWrapper.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  checkHomeworkAgainstOpenSource() 公开方法测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("作业开源代码检测 - checkHomeworkAgainstOpenSource")
    class CheckHomeworkAgainstOpenSourceTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void checkHomework_studentRole_shouldThrow() {
            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> openSourceSimilarityService.checkHomeworkAgainstOpenSource(studentDetails, 1L, 1L));
            assertEquals("无权限", exception.getMessage());
        }

        @Test
        @DisplayName("检测功能未启用时应抛出异常")
        void checkHomework_disabled_shouldThrow() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(false);

            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> openSourceSimilarityService.checkHomeworkAgainstOpenSource(teacherDetails, 1L, 1L));
            assertEquals("开源代码检测功能未启用", exception.getMessage());
        }

        @Test
        @DisplayName("作业不存在时应抛出异常")
        void checkHomework_homeworkNotFound_shouldThrow() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(homeworkMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> openSourceSimilarityService.checkHomeworkAgainstOpenSource(teacherDetails, 999L, 1L));
            assertEquals("作业不存在", exception.getMessage());
        }

        @Test
        @DisplayName("作业已删除时应抛出异常")
        void checkHomework_homeworkDeleted_shouldThrow() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            Homework deletedHomework = new Homework();
            deletedHomework.setId(1L);
            deletedHomework.setDeleted(1);
            when(homeworkMapper.selectById(1L)).thenReturn(deletedHomework);

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> openSourceSimilarityService.checkHomeworkAgainstOpenSource(teacherDetails, 1L, 1L));
            assertEquals("作业不存在", exception.getMessage());
        }

        @Test
        @DisplayName("非创建者且非管理员应抛出无权异常")
        void checkHomework_notCreator_shouldThrow() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            Homework homework = new Homework();
            homework.setId(1L);
            homework.setCreatedBy(99L);
            homework.setDeleted(0);
            when(homeworkMapper.selectById(1L)).thenReturn(homework);

            IllegalStateException exception = assertThrows(IllegalStateException.class,
                    () -> openSourceSimilarityService.checkHomeworkAgainstOpenSource(teacherDetails, 1L, 1L));
            assertEquals("无权进行开源代码检测", exception.getMessage());
        }

        @Test
        @DisplayName("有匹配的开源代码时应返回检测结果")
        void checkHomework_withMatchingCode_shouldReturnResults() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(plagiarismCheckConfig.getServiceUrl()).thenReturn(null);

            Homework homework = new Homework();
            homework.setId(1L);
            homework.setCreatedBy(1L);
            homework.setDeleted(0);
            when(homeworkMapper.selectById(1L)).thenReturn(homework);

            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(200L);
            submission.setHomeworkId(1L);
            submission.setStudentId(10L);
            submission.setQuestionId(1L);
            submission.setLanguageId(8);
            submission.setSourceCode("void bubbleSort(int[] arr) { int n = arr.length; " +
                    "for (int i = 0; i < n - 1; i++) { for (int j = 0; j < n - i - 1; j++) { " +
                    "if (arr[j] > arr[j + 1]) { int temp = arr[j]; arr[j] = arr[j + 1]; " +
                    "arr[j + 1] = temp; } } } }");
            submission.setCreatedAt(LocalDateTime.now());

            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(submission));
            when(similarityResultMapper.insert(any(CodeSimilarityResult.class))).thenReturn(1);

            ExamUser user = new ExamUser();
            user.setId(10L);
            user.setUsername("student1");
            user.setRealName("李四");
            when(userMapper.selectById(10L)).thenReturn(user);

            Question question = new Question();
            question.setId(1L);
            question.setTitle("冒泡排序");
            when(questionMapper.selectById(1L)).thenReturn(question);

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkHomeworkAgainstOpenSource(teacherDetails, 1L, 1L);

            assertNotNull(result);
            assertFalse(result.isEmpty());
            assertEquals("李四", result.get(0).getStudent1Name());
            assertEquals("冒泡排序", result.get(0).getQuestionTitle());
        }

        @Test
        @DisplayName("管理员可以检测非自己创建的作业")
        void checkHomework_adminCanCheckOtherHomework() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            Homework homework = new Homework();
            homework.setId(1L);
            homework.setCreatedBy(99L);
            homework.setDeleted(0);
            when(homeworkMapper.selectById(1L)).thenReturn(homework);
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkHomeworkAgainstOpenSource(adminDetails, 1L, null);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("作业检测前应删除该作业的旧开源检测结果")
        void checkHomework_shouldDeleteOldResults() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            lenient().when(plagiarismCheckConfig.getServiceUrl()).thenReturn(null);

            Homework homework = new Homework();
            homework.setId(1L);
            homework.setCreatedBy(1L);
            homework.setDeleted(0);
            when(homeworkMapper.selectById(1L)).thenReturn(homework);
            when(homeworkSubmissionMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            openSourceSimilarityService.checkHomeworkAgainstOpenSource(teacherDetails, 1L, 1L);

            verify(similarityResultMapper).delete(any(QueryWrapper.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  外部API调用检测测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("外部API调用检测")
    class ExternalApiTests {

        @Test
        @DisplayName("配置了外部API时应调用RestTemplate并返回分数")
        void externalApi_shouldCallRestTemplate() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(plagiarismCheckConfig.getServiceUrl()).thenReturn("http://check-service/api/check");
            when(plagiarismCheckConfig.getApiKey()).thenReturn("test-api-key");

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(1L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission submission = new ExamSubmission();
            submission.setId(100L);
            submission.setExamId(1L);
            submission.setStudentId(10L);
            submission.setQuestionId(1L);
            submission.setLanguageId(8);
            submission.setSourceCode("int x = 1;");
            submission.setCreatedAt(LocalDateTime.now());

            when(examSubmissionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(submission));

            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("similarity_score", 0.85);
            ResponseEntity<Map> responseEntity = new ResponseEntity<>(responseBody, HttpStatus.OK);
            when(restTemplate.postForEntity(anyString(), any(), eq(Map.class)))
                    .thenReturn(responseEntity);
            when(similarityResultMapper.insert(any(CodeSimilarityResult.class))).thenReturn(1);

            ExamUser user = new ExamUser();
            user.setId(10L);
            user.setUsername("student1");
            user.setRealName("王五");
            when(userMapper.selectById(10L)).thenReturn(user);

            Question question = new Question();
            question.setId(1L);
            question.setTitle("测试题");
            when(questionMapper.selectById(1L)).thenReturn(question);

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, 1L);

            verify(restTemplate).postForEntity(eq("http://check-service/api/check"), any(), eq(Map.class));
            assertNotNull(result);
            assertFalse(result.isEmpty());
            assertEquals(0.85, result.get(0).getSimilarityScore(), 0.001);
        }

        @Test
        @DisplayName("外部API异常时应返回空结果而不崩溃")
        void externalApi_exception_shouldNotCrash() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(plagiarismCheckConfig.getServiceUrl()).thenReturn("http://check-service/api/check");
            when(plagiarismCheckConfig.getApiKey()).thenReturn("test-api-key");

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(1L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission submission = new ExamSubmission();
            submission.setId(100L);
            submission.setExamId(1L);
            submission.setStudentId(10L);
            submission.setQuestionId(1L);
            submission.setLanguageId(8);
            submission.setSourceCode("int x = 1;");
            submission.setCreatedAt(LocalDateTime.now());

            when(examSubmissionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(submission));
            when(restTemplate.postForEntity(anyString(), any(), eq(Map.class)))
                    .thenThrow(new RuntimeException("Connection refused"));

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, 1L);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("外部API返回非2xx状态码时分数应为0")
        void externalApi_non2xx_shouldReturnZeroScore() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(plagiarismCheckConfig.getServiceUrl()).thenReturn("http://check-service/api/check");
            when(plagiarismCheckConfig.getApiKey()).thenReturn("test-api-key");

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(1L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission submission = new ExamSubmission();
            submission.setId(100L);
            submission.setExamId(1L);
            submission.setStudentId(10L);
            submission.setQuestionId(1L);
            submission.setLanguageId(8);
            submission.setSourceCode("int x = 1;");
            submission.setCreatedAt(LocalDateTime.now());

            when(examSubmissionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(submission));

            ResponseEntity<Map> responseEntity = new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
            when(restTemplate.postForEntity(anyString(), any(), eq(Map.class)))
                    .thenReturn(responseEntity);

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, 1L);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  结果转换与排序测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("结果转换与排序")
    class ResultConversionTests {

        @Test
        @DisplayName("结果应按相似度分数降序排列")
        void result_shouldBeSortedByScoreDescending() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(plagiarismCheckConfig.getServiceUrl()).thenReturn("http://check-service/api/check");
            when(plagiarismCheckConfig.getApiKey()).thenReturn("test-api-key");

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(1L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission sub1 = new ExamSubmission();
            sub1.setId(100L);
            sub1.setExamId(1L);
            sub1.setStudentId(10L);
            sub1.setQuestionId(1L);
            sub1.setLanguageId(8);
            sub1.setSourceCode("code1");
            sub1.setCreatedAt(LocalDateTime.now());

            ExamSubmission sub2 = new ExamSubmission();
            sub2.setId(101L);
            sub2.setExamId(1L);
            sub2.setStudentId(11L);
            sub2.setQuestionId(2L);
            sub2.setLanguageId(8);
            sub2.setSourceCode("code2");
            sub2.setCreatedAt(LocalDateTime.now());

            when(examSubmissionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(sub1, sub2));

            Map<String, Object> lowScoreBody = new HashMap<>();
            lowScoreBody.put("similarity_score", 0.3);
            Map<String, Object> highScoreBody = new HashMap<>();
            highScoreBody.put("similarity_score", 0.9);

            when(restTemplate.postForEntity(anyString(), any(), eq(Map.class)))
                    .thenReturn(new ResponseEntity<>(lowScoreBody, HttpStatus.OK))
                    .thenReturn(new ResponseEntity<>(highScoreBody, HttpStatus.OK));
            when(similarityResultMapper.insert(any(CodeSimilarityResult.class))).thenReturn(1);

            ExamUser user1 = new ExamUser();
            user1.setId(10L);
            user1.setUsername("s1");
            user1.setRealName("学生1");
            when(userMapper.selectById(10L)).thenReturn(user1);

            ExamUser user2 = new ExamUser();
            user2.setId(11L);
            user2.setUsername("s2");
            user2.setRealName("学生2");
            when(userMapper.selectById(11L)).thenReturn(user2);

            Question q1 = new Question();
            q1.setId(1L);
            q1.setTitle("题目1");
            when(questionMapper.selectById(1L)).thenReturn(q1);

            Question q2 = new Question();
            q2.setId(2L);
            q2.setTitle("题目2");
            when(questionMapper.selectById(2L)).thenReturn(q2);

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, null);

            assertTrue(result.size() >= 2);
            assertTrue(result.get(0).getSimilarityScore() >= result.get(1).getSimilarityScore());
        }

        @Test
        @DisplayName("用户realName为空时应使用username作为显示名")
        void result_userRealNameNull_shouldUseUsername() {
            when(plagiarismCheckConfig.isEnabled()).thenReturn(true);
            when(plagiarismCheckConfig.getServiceUrl()).thenReturn("http://check-service/api/check");
            when(plagiarismCheckConfig.getApiKey()).thenReturn("test-api-key");

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setCreatedBy(1L);
            exam.setDeleted(0);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission submission = new ExamSubmission();
            submission.setId(100L);
            submission.setExamId(1L);
            submission.setStudentId(10L);
            submission.setQuestionId(1L);
            submission.setLanguageId(8);
            submission.setSourceCode("code");
            submission.setCreatedAt(LocalDateTime.now());

            when(examSubmissionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(submission));

            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("similarity_score", 0.5);
            when(restTemplate.postForEntity(anyString(), any(), eq(Map.class)))
                    .thenReturn(new ResponseEntity<>(responseBody, HttpStatus.OK));
            when(similarityResultMapper.insert(any(CodeSimilarityResult.class))).thenReturn(1);

            ExamUser user = new ExamUser();
            user.setId(10L);
            user.setUsername("student_no_name");
            user.setRealName(null);
            when(userMapper.selectById(10L)).thenReturn(user);

            Question question = new Question();
            question.setId(1L);
            question.setTitle("题目");
            when(questionMapper.selectById(1L)).thenReturn(question);

            List<SimilarityResultResponse> result =
                    openSourceSimilarityService.checkAgainstOpenSource(teacherDetails, 1L, 1L);

            assertFalse(result.isEmpty());
            assertEquals("student_no_name", result.get(0).getStudent1Name());
        }
    }
}
