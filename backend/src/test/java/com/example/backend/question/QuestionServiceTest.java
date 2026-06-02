package com.example.backend.question;

import com.example.backend.BaseServiceTest;
import com.example.backend.course.KnowledgePoint;
import com.example.backend.mapper.KnowledgePointMapper;
import com.example.backend.mapper.QuestionKnowledgePointMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.mapper.QuestionTestCaseMapper;
import com.example.backend.question.dto.CreateQuestionRequest;
import com.example.backend.question.dto.TestCaseRequest;
import com.example.backend.question.dto.UpdateQuestionRequest;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.config.CacheService;
import com.example.backend.user.PermissionService;
import com.example.backend.user.ResourcePermission;
import com.example.backend.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class QuestionServiceTest extends BaseServiceTest {

    @Mock
    private QuestionMapper questionMapper;

    @Mock
    private QuestionTestCaseMapper testCaseMapper;

    @Mock
    private PermissionService permissionService;

    @Mock
    private KnowledgePointMapper knowledgePointMapper;

    @Mock
    private QuestionKnowledgePointMapper questionKnowledgePointMapper;

    @Mock
    private CacheService cacheService;

    @InjectMocks
    private QuestionService questionService;

    private ExamUserDetails teacher;
    private ExamUserDetails admin;
    private ExamUserDetails student;

    @BeforeEach
    void setUp() {
        teacher = new ExamUserDetails(1L, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        admin = new ExamUserDetails(2L, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        student = new ExamUserDetails(3L, "student1", "hash", Role.STUDENT, 1, null, List.of());
    }

    // ---- create ----

    @Nested
    @DisplayName("create()")
    class CreateTests {

        @Test
        @DisplayName("should create a PROGRAMMING question successfully")
        void createProgrammingQuestion() {
            CreateQuestionRequest request = new CreateQuestionRequest(
                    "PROGRAMMING", "Title", "Desc", "in", "out",
                    "EASY", null, 1000, 64, null, null,
                    null, "sampleIn", "sampleOut"
            );
            when(questionMapper.insert(any(Question.class))).thenAnswer(invocation -> {
                Question q = invocation.getArgument(0);
                q.setId(100L);
                return 1;
            });

            Question result = questionService.create(teacher, request);

            assertNotNull(result);
            assertEquals(QuestionType.PROGRAMMING, result.getType());
            assertEquals("Title", result.getTitle());
            assertEquals(Difficulty.EASY, result.getDifficulty());
            assertEquals(0, result.getDeleted());
            assertEquals(0, result.getPublished());
            assertEquals(1L, result.getCreatedBy());
            verify(questionMapper).insert(any(Question.class));
        }

        @Test
        @DisplayName("should create SINGLE_CHOICE question with options")
        void createSingleChoiceQuestion() {
            CreateQuestionRequest request = new CreateQuestionRequest(
                    "SINGLE_CHOICE", "Choice Q", "Desc", null, null,
                    "MEDIUM", null, null, null,
                    "[\"A\",\"B\",\"C\"]", "A", null, null, null
            );
            when(questionMapper.insert(any(Question.class))).thenAnswer(invocation -> {
                Question q = invocation.getArgument(0);
                q.setId(101L);
                return 1;
            });

            Question result = questionService.create(teacher, request);

            assertEquals(QuestionType.SINGLE_CHOICE, result.getType());
            assertEquals("[\"A\",\"B\",\"C\"]", result.getChoiceOptionsJson());
            assertEquals("A", result.getChoiceCorrectOption());
        }

        @Test
        @DisplayName("should throw when student creates a question")
        void createByStudentThrows() {
            CreateQuestionRequest request = new CreateQuestionRequest(
                    "PROGRAMMING", "Title", "Desc", null, null,
                    "EASY", null, 1000, 64, null, null, null, null, null
            );

            assertThrows(IllegalStateException.class, () -> questionService.create(student, request));
            verify(questionMapper, never()).insert(any());
        }

        @Test
        @DisplayName("should throw for invalid type")
        void createWithInvalidTypeThrows() {
            CreateQuestionRequest request = new CreateQuestionRequest(
                    "INVALID_TYPE", "Title", "Desc", null, null,
                    "EASY", null, 1000, 64, null, null, null, null, null
            );

            assertThrows(IllegalArgumentException.class, () -> questionService.create(teacher, request));
        }

        @Test
        @DisplayName("should throw for invalid difficulty")
        void createWithInvalidDifficultyThrows() {
            CreateQuestionRequest request = new CreateQuestionRequest(
                    "PROGRAMMING", "Title", "Desc", null, null,
                    "INSANE", null, 1000, 64, null, null, null, null, null
            );

            assertThrows(IllegalArgumentException.class, () -> questionService.create(teacher, request));
        }

        @Test
        @DisplayName("should throw when SINGLE_CHOICE missing options")
        void createSingleChoiceMissingOptionsThrows() {
            CreateQuestionRequest request = new CreateQuestionRequest(
                    "SINGLE_CHOICE", "Title", "Desc", null, null,
                    "EASY", null, null, null, null, "A", null, null, null
            );

            assertThrows(IllegalArgumentException.class, () -> questionService.create(teacher, request));
        }

        @Test
        @DisplayName("should throw when SINGLE_CHOICE missing correct option")
        void createSingleChoiceMissingCorrectOptionThrows() {
            CreateQuestionRequest request = new CreateQuestionRequest(
                    "SINGLE_CHOICE", "Title", "Desc", null, null,
                    "EASY", null, null, null, "[\"A\",\"B\"]", null, null, null, null
            );

            assertThrows(IllegalArgumentException.class, () -> questionService.create(teacher, request));
        }

        @Test
        @DisplayName("should set default timeLimitMs=1000 for PROGRAMMING when invalid")
        void createProgrammingDefaultTimeLimit() {
            CreateQuestionRequest request = new CreateQuestionRequest(
                    "PROGRAMMING", "Title", "Desc", null, null,
                    "EASY", null, 0, 0, null, null, null, null, null
            );
            when(questionMapper.insert(any(Question.class))).thenAnswer(invocation -> {
                Question q = invocation.getArgument(0);
                q.setId(104L);
                return 1;
            });

            Question result = questionService.create(teacher, request);

            assertEquals(1000, result.getTimeLimitMs());
            assertEquals(64, result.getMemoryLimitMb());
        }

        @Test
        @DisplayName("should create with test cases")
        void createWithTestCases() {
            List<TestCaseRequest> testCases = List.of(
                    new TestCaseRequest("input1", "output1", false, 0),
                    new TestCaseRequest("input2", "output2", true, 1)
            );
            CreateQuestionRequest request = new CreateQuestionRequest(
                    "PROGRAMMING", "Title", "Desc", null, null,
                    "HARD", null, 2000, 128, null, null, testCases, null, null
            );
            final Question[] captured = new Question[1];
            when(questionMapper.insert(any(Question.class))).thenAnswer(invocation -> {
                Question q = invocation.getArgument(0);
                q.setId(105L);
                captured[0] = q;
                return 1;
            });
            when(questionMapper.selectById(105L)).thenAnswer(invocation -> captured[0]);

            Question result = questionService.create(teacher, request);

            assertNotNull(result);
            verify(testCaseMapper).delete(any());
            verify(testCaseMapper, times(2)).insert(any());
        }
    }

    // ---- update ----

    @Nested
    @DisplayName("update()")
    class UpdateTests {

        @Test
        @DisplayName("should update question fields")
        void updateQuestion() {
            Question existing = new Question();
            existing.setId(1L);
            existing.setCreatedBy(1L);
            existing.setType(QuestionType.PROGRAMMING);
            existing.setDifficulty(Difficulty.EASY);
            when(questionMapper.selectById(1L)).thenReturn(existing);

            UpdateQuestionRequest request = new UpdateQuestionRequest(
                    "Updated Title", "Updated Desc", "in2", "out2",
                    "HARD", "PROGRAMMING", null, 2000, 128,
                    null, null, null, null
            );

            Question result = questionService.update(teacher, 1L, request);

            assertEquals("Updated Title", result.getTitle());
            assertEquals(Difficulty.HARD, result.getDifficulty());
            verify(questionMapper).updateById(existing);
        }

        @Test
        @DisplayName("should throw when non-creator teacher updates")
        void updateByNonCreatorThrows() {
            Question existing = new Question();
            existing.setId(1L);
            existing.setCreatedBy(99L);
            when(questionMapper.selectById(1L)).thenReturn(existing);

            UpdateQuestionRequest request = new UpdateQuestionRequest(
                    "Title", "Desc", null, null, "EASY", "PROGRAMMING",
                    null, 1000, 64, null, null, null, null
            );

            assertThrows(IllegalStateException.class, () -> questionService.update(teacher, 1L, request));
        }

        @Test
        @DisplayName("should allow admin to update any question")
        void updateByAdmin() {
            Question existing = new Question();
            existing.setId(1L);
            existing.setCreatedBy(99L);
            existing.setType(QuestionType.PROGRAMMING);
            existing.setDifficulty(Difficulty.EASY);
            when(questionMapper.selectById(1L)).thenReturn(existing);

            UpdateQuestionRequest request = new UpdateQuestionRequest(
                    "Admin Title", "Desc", null, null, "MEDIUM", "PROGRAMMING",
                    null, 1000, 64, null, null, null, null
            );

            Question result = questionService.update(admin, 1L, request);

            assertEquals("Admin Title", result.getTitle());
            verify(questionMapper).updateById(existing);
        }

        @Test
        @DisplayName("should throw when question not found")
        void updateNotFoundThrows() {
            when(questionMapper.selectById(999L)).thenReturn(null);

            UpdateQuestionRequest request = new UpdateQuestionRequest(
                    "Title", "Desc", null, null, "EASY", "PROGRAMMING",
                    null, 1000, 64, null, null, null, null
            );

            assertThrows(IllegalArgumentException.class, () -> questionService.update(teacher, 999L, request));
        }
    }

    // ---- delete ----

    @Nested
    @DisplayName("delete()")
    class DeleteTests {

        @Test
        @DisplayName("should soft delete question")
        void softDelete() {
            Question existing = new Question();
            existing.setId(1L);
            existing.setCreatedBy(1L);
            when(questionMapper.selectById(1L)).thenReturn(existing);

            questionService.delete(teacher, 1L);

            assertEquals(1, existing.getDeleted());
            assertNotNull(existing.getUpdatedAt());
            verify(questionMapper).updateById(existing);
        }

        @Test
        @DisplayName("should throw when student deletes")
        void deleteByStudentThrows() {
            assertThrows(IllegalStateException.class, () -> questionService.delete(student, 1L));
        }

        @Test
        @DisplayName("should throw when non-creator deletes")
        void deleteByNonCreatorThrows() {
            Question existing = new Question();
            existing.setId(1L);
            existing.setCreatedBy(99L);
            when(questionMapper.selectById(1L)).thenReturn(existing);

            assertThrows(IllegalStateException.class, () -> questionService.delete(teacher, 1L));
        }
    }

    // ---- batchPublish / batchUnpublish ----

    @Nested
    @DisplayName("batchPublish() and batchUnpublish()")
    class BatchPublishTests {

        @Test
        @DisplayName("should publish questions")
        void batchPublish() {
            Question q1 = new Question();
            q1.setId(1L);
            q1.setCreatedBy(1L);
            q1.setDeleted(0);

            Question q2 = new Question();
            q2.setId(2L);
            q2.setCreatedBy(1L);
            q2.setDeleted(0);

            when(questionMapper.selectById(1L)).thenReturn(q1);
            when(questionMapper.selectById(2L)).thenReturn(q2);

            questionService.batchPublish(teacher, List.of(1L, 2L));

            assertEquals(1, q1.getPublished());
            assertEquals(1, q2.getPublished());
            verify(questionMapper, times(2)).updateById(any());
        }

        @Test
        @DisplayName("should skip deleted questions when publishing")
        void batchPublishSkipsDeleted() {
            Question q1 = new Question();
            q1.setId(1L);
            q1.setCreatedBy(1L);
            q1.setDeleted(1);
            q1.setPublished(0);

            when(questionMapper.selectById(1L)).thenReturn(q1);

            questionService.batchPublish(teacher, List.of(1L));

            assertEquals(0, q1.getPublished());
            verify(questionMapper, never()).updateById(any());
        }

        @Test
        @DisplayName("should unpublish questions")
        void batchUnpublish() {
            Question q1 = new Question();
            q1.setId(1L);
            q1.setCreatedBy(1L);
            q1.setDeleted(0);
            q1.setPublished(1);

            when(questionMapper.selectById(1L)).thenReturn(q1);

            questionService.batchUnpublish(teacher, List.of(1L));

            assertEquals(0, q1.getPublished());
            verify(questionMapper).updateById(q1);
        }

        @Test
        @DisplayName("should skip null questions when publishing")
        void batchPublishSkipsNull() {
            when(questionMapper.selectById(999L)).thenReturn(null);

            questionService.batchPublish(teacher, List.of(999L));

            verify(questionMapper, never()).updateById(any());
        }
    }

    // ---- getByIdOrThrow ----

    @Nested
    @DisplayName("getByIdOrThrow()")
    class GetByIdTests {

        @Test
        @DisplayName("should return question when found")
        void found() {
            Question q = new Question();
            q.setId(1L);
            when(questionMapper.selectById(1L)).thenReturn(q);

            Question result = questionService.getByIdOrThrow(1L);

            assertEquals(1L, result.getId());
        }

        @Test
        @DisplayName("should throw when not found")
        void notFound() {
            when(questionMapper.selectById(1L)).thenReturn(null);

            assertThrows(IllegalArgumentException.class, () -> questionService.getByIdOrThrow(1L));
        }
    }

    // ---- getForActor ----

    @Nested
    @DisplayName("getForActor()")
    class GetForActorTests {

        @Test
        @DisplayName("should return question for teacher creator")
        void getForActorCreator() {
            Question q = new Question();
            q.setId(1L);
            q.setCreatedBy(1L);
            q.setDeleted(0);
            when(questionMapper.selectOne(any())).thenReturn(q);

            Question result = questionService.getForActor(teacher, 1L);

            assertNotNull(result);
        }

        @Test
        @DisplayName("should throw when question not visible to teacher")
        void getForActorNotFound() {
            when(questionMapper.selectOne(any())).thenReturn(null);

            assertThrows(IllegalArgumentException.class, () -> questionService.getForActor(teacher, 1L));
        }
    }

    // ---- validateQuestionPayload ----

    @Nested
    @DisplayName("validateQuestionPayload()")
    class ValidatePayloadTests {

        @Test
        @DisplayName("TRUE_FALSE should null out choiceOptionsJson")
        void trueFalseNullsOptions() {
            Question q = new Question();
            q.setType(QuestionType.TRUE_FALSE);
            q.setChoiceOptionsJson("[\"A\"]");
            q.setChoiceCorrectOption("TRUE");

            questionService.validateQuestionPayload(q);

            assertNull(q.getChoiceOptionsJson());
        }

        @Test
        @DisplayName("FILL_BLANK should null out choiceOptionsJson")
        void fillBlankNullsOptions() {
            Question q = new Question();
            q.setType(QuestionType.FILL_BLANK);
            q.setChoiceOptionsJson("[\"A\"]");
            q.setChoiceCorrectOption("answer");

            questionService.validateQuestionPayload(q);

            assertNull(q.getChoiceOptionsJson());
        }

        @Test
        @DisplayName("TRUE_FALSE without correct option throws")
        void trueFalseMissingCorrectOption() {
            Question q = new Question();
            q.setType(QuestionType.TRUE_FALSE);

            assertThrows(IllegalArgumentException.class, () -> questionService.validateQuestionPayload(q));
        }

        @Test
        @DisplayName("FILL_BLANK without correct option throws")
        void fillBlankMissingCorrectOption() {
            Question q = new Question();
            q.setType(QuestionType.FILL_BLANK);

            assertThrows(IllegalArgumentException.class, () -> questionService.validateQuestionPayload(q));
        }

        @Test
        @DisplayName("PROGRAMMING should null out choice fields and set defaults")
        void programmingDefaults() {
            Question q = new Question();
            q.setType(QuestionType.PROGRAMMING);
            q.setChoiceOptionsJson("something");
            q.setChoiceCorrectOption("something");
            q.setTimeLimitMs(0);
            q.setMemoryLimitMb(0);

            questionService.validateQuestionPayload(q);

            assertNull(q.getChoiceOptionsJson());
            assertNull(q.getChoiceCorrectOption());
            assertEquals(1000, q.getTimeLimitMs());
            assertEquals(64, q.getMemoryLimitMb());
        }
    }

    // ---- assertCanEdit ----

    @Nested
    @DisplayName("assertCanEdit()")
    class AssertCanEditTests {

        @Test
        @DisplayName("admin can edit any question")
        void adminCanEdit() {
            Question q = new Question();
            q.setCreatedBy(99L);

            assertDoesNotThrow(() -> questionService.assertCanEdit(admin, q));
        }

        @Test
        @DisplayName("creator can edit their own question")
        void creatorCanEdit() {
            Question q = new Question();
            q.setCreatedBy(1L);

            assertDoesNotThrow(() -> questionService.assertCanEdit(teacher, q));
        }

        @Test
        @DisplayName("non-creator teacher cannot edit")
        void nonCreatorCannotEdit() {
            Question q = new Question();
            q.setCreatedBy(99L);

            assertThrows(IllegalStateException.class, () -> questionService.assertCanEdit(teacher, q));
        }
    }

    // ---- replaceTestCases ----

    @Nested
    @DisplayName("replaceTestCases()")
    class ReplaceTestCasesTests {

        @Test
        @DisplayName("should throw when test case list is empty")
        void emptyTestCasesThrows() {
            Question q = new Question();
            q.setId(1L);
            q.setCreatedBy(1L);
            when(questionMapper.selectById(1L)).thenReturn(q);

            assertThrows(IllegalArgumentException.class,
                    () -> questionService.replaceTestCases(teacher, 1L, List.of()));
        }

        @Test
        @DisplayName("should throw when test case list is null")
        void nullTestCasesThrows() {
            Question q = new Question();
            q.setId(1L);
            q.setCreatedBy(1L);
            when(questionMapper.selectById(1L)).thenReturn(q);

            assertThrows(IllegalArgumentException.class,
                    () -> questionService.replaceTestCases(teacher, 1L, null));
        }

        @Test
        @DisplayName("should throw when all test cases are hidden")
        void allHiddenTestCasesThrows() {
            Question q = new Question();
            q.setId(1L);
            q.setCreatedBy(1L);
            when(questionMapper.selectById(1L)).thenReturn(q);

            List<TestCaseRequest> testCases = List.of(
                    new TestCaseRequest("in1", "out1", true, 0)
            );

            assertThrows(IllegalArgumentException.class,
                    () -> questionService.replaceTestCases(teacher, 1L, testCases));
        }

        @Test
        @DisplayName("should throw when input data is blank")
        void blankInputDataThrows() {
            Question q = new Question();
            q.setId(1L);
            q.setCreatedBy(1L);
            when(questionMapper.selectById(1L)).thenReturn(q);

            List<TestCaseRequest> testCases = List.of(
                    new TestCaseRequest(" ", "out1", false, 0)
            );

            assertThrows(IllegalArgumentException.class,
                    () -> questionService.replaceTestCases(teacher, 1L, testCases));
        }

        @Test
        @DisplayName("should throw when expected output is blank")
        void blankExpectedOutputThrows() {
            Question q = new Question();
            q.setId(1L);
            q.setCreatedBy(1L);
            when(questionMapper.selectById(1L)).thenReturn(q);

            List<TestCaseRequest> testCases = List.of(
                    new TestCaseRequest("in1", " ", false, 0)
            );

            assertThrows(IllegalArgumentException.class,
                    () -> questionService.replaceTestCases(teacher, 1L, testCases));
        }

        @Test
        @DisplayName("should replace test cases successfully")
        void replaceTestCasesSuccess() {
            Question q = new Question();
            q.setId(1L);
            q.setCreatedBy(1L);
            when(questionMapper.selectById(1L)).thenReturn(q);

            List<TestCaseRequest> testCases = List.of(
                    new TestCaseRequest("in1", "out1", false, 0),
                    new TestCaseRequest("in2", "out2", true, 1)
            );

            questionService.replaceTestCases(teacher, 1L, testCases);

            verify(testCaseMapper).delete(any());
            verify(testCaseMapper, times(2)).insert(any());
        }
    }

    // ---- listVisibleQuestionsForStudent ----

    @Nested
    @DisplayName("listVisibleQuestionsForStudent()")
    class ListVisibleForStudentTests {

        @Test
        @DisplayName("should throw when non-student calls")
        void nonStudentThrows() {
            assertThrows(IllegalStateException.class,
                    () -> questionService.listVisibleQuestionsForStudent(teacher, null, null, null));
        }

        @Test
        @DisplayName("should return questions for student")
        void returnsQuestionsForStudent() {
            when(permissionService.listResourcePermissionsForUser(3L, "QUESTION"))
                    .thenReturn(List.of());
            when(questionMapper.selectList(any())).thenReturn(List.of());

            List<Question> result = questionService.listVisibleQuestionsForStudent(student, null, null, null);

            assertNotNull(result);
            verify(questionMapper).selectList(any());
        }
    }

    // ---- getVisibleQuestionForStudent ----

    @Nested
    @DisplayName("getVisibleQuestionForStudent()")
    class GetVisibleForStudentTests {

        @Test
        @DisplayName("should return published question")
        void publishedQuestion() {
            Question q = new Question();
            q.setId(1L);
            q.setDeleted(0);
            q.setPublished(1);
            when(questionMapper.selectById(1L)).thenReturn(q);

            Question result = questionService.getVisibleQuestionForStudent(student, 1L);

            assertNotNull(result);
        }

        @Test
        @DisplayName("should return shared unpublished question")
        void sharedUnpublishedQuestion() {
            Question q = new Question();
            q.setId(1L);
            q.setDeleted(0);
            q.setPublished(0);
            when(questionMapper.selectById(1L)).thenReturn(q);

            ResourcePermission rp = new ResourcePermission();
            rp.setResourceId(1L);
            when(permissionService.listResourcePermissionsForUser(3L, "QUESTION"))
                    .thenReturn(List.of(rp));

            Question result = questionService.getVisibleQuestionForStudent(student, 1L);

            assertNotNull(result);
        }

        @Test
        @DisplayName("should throw for deleted question")
        void deletedQuestionThrows() {
            Question q = new Question();
            q.setId(1L);
            q.setDeleted(1);
            when(questionMapper.selectById(1L)).thenReturn(q);

            assertThrows(IllegalArgumentException.class,
                    () -> questionService.getVisibleQuestionForStudent(student, 1L));
        }

        @Test
        @DisplayName("should throw for unshared unpublished question")
        void unsharedUnpublishedThrows() {
            Question q = new Question();
            q.setId(1L);
            q.setDeleted(0);
            q.setPublished(0);
            when(questionMapper.selectById(1L)).thenReturn(q);
            when(permissionService.listResourcePermissionsForUser(3L, "QUESTION"))
                    .thenReturn(List.of());

            assertThrows(IllegalArgumentException.class,
                    () -> questionService.getVisibleQuestionForStudent(student, 1L));
        }

        @Test
        @DisplayName("should throw when non-student calls")
        void nonStudentThrows() {
            assertThrows(IllegalStateException.class,
                    () -> questionService.getVisibleQuestionForStudent(teacher, 1L));
        }
    }

    // ---- syncKnowledgePoints ----

    @Nested
    @DisplayName("Knowledge point sync during create")
    class SyncKnowledgePointTests {

        @Test
        @DisplayName("should sync knowledge points on create")
        void syncKnowledgePoints() {
            KnowledgePoint kp = new KnowledgePoint();
            kp.setId(10L);
            when(knowledgePointMapper.selectOne(any())).thenReturn(kp);
            when(questionMapper.insert(any(Question.class))).thenAnswer(invocation -> {
                Question q = invocation.getArgument(0);
                q.setId(200L);
                return 1;
            });

            CreateQuestionRequest request = new CreateQuestionRequest(
                    "PROGRAMMING", "Title", "Desc", null, null,
                    "EASY", "算法,数据结构", 1000, 64, null, null, null, null, null
            );

            questionService.create(teacher, request);

            verify(questionKnowledgePointMapper).delete(any());
            verify(questionKnowledgePointMapper, times(2)).insert(any());
        }
    }

    // ---- listPublicTestCases ----

    @Nested
    @DisplayName("listPublicTestCases()")
    class ListPublicTestCasesTests {

        @Test
        @DisplayName("should throw for deleted question")
        void deletedQuestionThrows() {
            Question q = new Question();
            q.setId(1L);
            q.setDeleted(1);
            when(questionMapper.selectById(1L)).thenReturn(q);

            assertThrows(IllegalArgumentException.class,
                    () -> questionService.listPublicTestCases(1L));
        }

        @Test
        @DisplayName("should return only non-hidden test cases")
        void returnsPublicTestCases() {
            Question q = new Question();
            q.setId(1L);
            q.setDeleted(0);
            when(questionMapper.selectById(1L)).thenReturn(q);
            when(testCaseMapper.selectList(any())).thenReturn(List.of());

            List<QuestionTestCase> result = questionService.listPublicTestCases(1L);

            assertNotNull(result);
            verify(testCaseMapper).selectList(any());
        }
    }
}
