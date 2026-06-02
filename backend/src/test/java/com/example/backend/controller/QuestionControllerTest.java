package com.example.backend.controller;

import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionService;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.question.QuestionType;
import com.example.backend.question.dto.BatchUpdateQuestionRequest;
import com.example.backend.question.dto.BatchUpdateQuestionResult;
import com.example.backend.question.dto.BulkImportQuestionItem;
import com.example.backend.question.dto.BulkImportResult;
import com.example.backend.question.dto.CreateQuestionRequest;
import com.example.backend.question.dto.QuestionResponse;
import com.example.backend.question.dto.TestCaseRequest;
import com.example.backend.question.dto.TestCaseResponse;
import com.example.backend.question.dto.UpdateQuestionRequest;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("QuestionController 单元测试")
class QuestionControllerTest {

    @Mock
    private QuestionService questionService;

    @InjectMocks
    private QuestionController questionController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private static final Long TEACHER_ID = 1L;
    private static final Long ADMIN_ID = 99L;
    private static final Long STUDENT_ID = 10L;
    private static final Long QUESTION_ID = 100L;

    private ExamUserDetails teacherDetails;
    private ExamUserDetails adminDetails;
    private ExamUserDetails studentDetails;

    @BeforeEach
    void setUp() {
        teacherDetails = new ExamUserDetails(TEACHER_ID, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminDetails = new ExamUserDetails(ADMIN_ID, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentDetails = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
        securityUtilMock = mockStatic(SecurityUtil.class);
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
    }

    // ── Helper methods ──────────────────────────────────────────────────

    private Question buildQuestion(Long id, Long createdBy) {
        Question q = new Question();
        q.setId(id);
        q.setType(QuestionType.PROGRAMMING);
        q.setTitle("测试题目 " + id);
        q.setDescription("题目描述");
        q.setDifficulty(Difficulty.EASY);
        q.setCreatedBy(createdBy);
        q.setTimeLimitMs(1000);
        q.setMemoryLimitMb(64);
        q.setPublished(0);
        q.setDeleted(0);
        q.setCreatedAt(LocalDateTime.now());
        q.setUpdatedAt(LocalDateTime.now());
        return q;
    }

    private CreateQuestionRequest buildCreateRequest() {
        return new CreateQuestionRequest(
                "PROGRAMMING", "测试题目", "题目描述",
                "输入描述", "输出描述", "EASY",
                "知识点", 1000, 64,
                null, null, null,
                "1 2", "3"
        );
    }

    private UpdateQuestionRequest buildUpdateRequest() {
        return new UpdateQuestionRequest(
                "更新题目", "更新描述",
                "输入描述", "输出描述", "MEDIUM",
                "PROGRAMMING", "知识点",
                2000, 128,
                null, null,
                "1 2", "3"
        );
    }

    // ════════════════════════════════════════════════════════════════════
    //  list() - 获取题目列表
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("获取题目列表 - list()")
    class ListTests {

        @Test
        @DisplayName("教师获取题目列表 - 正常返回")
        void list_asTeacher_shouldReturnQuestions() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Question q = buildQuestion(QUESTION_ID, TEACHER_ID);
            when(questionService.listForActor(teacherDetails)).thenReturn(List.of(q));

            Result<List<QuestionResponse>> result = questionController.list();

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertEquals(1, result.getData().size());
            assertEquals(QUESTION_ID, result.getData().get(0).id());
        }

        @Test
        @DisplayName("管理员获取题目列表 - 正常返回")
        void list_asAdmin_shouldReturnQuestions() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            Question q1 = buildQuestion(1L, TEACHER_ID);
            Question q2 = buildQuestion(2L, ADMIN_ID);
            when(questionService.listForActor(adminDetails)).thenReturn(List.of(q1, q2));

            Result<List<QuestionResponse>> result = questionController.list();

            assertTrue(result.isSuccess());
            assertEquals(2, result.getData().size());
        }

        @Test
        @DisplayName("题目列表为空 - 返回空列表")
        void list_empty_shouldReturnEmptyList() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            when(questionService.listForActor(teacherDetails)).thenReturn(List.of());

            Result<List<QuestionResponse>> result = questionController.list();

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertTrue(result.getData().isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listPaged() - 分页获取题目列表
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("分页获取题目列表 - listPaged()")
    class ListPagedTests {

        @Test
        @DisplayName("教师分页获取题目列表 - 正常返回")
        void listPaged_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Question q = buildQuestion(QUESTION_ID, TEACHER_ID);
            PageResult<Question> pageResult = PageResult.ok(List.of(q), 1, 1, 20);
            when(questionService.listForActorPaged(teacherDetails, 1, 20, null, null, null, null, null))
                    .thenReturn(pageResult);

            PageResult<QuestionResponse> result = questionController.listPaged(1, 20, null, null, null, null, null);

            assertTrue(result.isSuccess());
            assertEquals(1, result.getTotal());
            assertEquals(1, result.getRecords().size());
        }

        @Test
        @DisplayName("带筛选条件分页查询 - 正常返回")
        void listPaged_withFilters_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Question q = buildQuestion(QUESTION_ID, TEACHER_ID);
            PageResult<Question> pageResult = PageResult.ok(List.of(q), 1, 1, 20);
            when(questionService.listForActorPaged(teacherDetails, 1, 20, "关键字", "PROGRAMMING", "EASY", 1L, 2L))
                    .thenReturn(pageResult);

            PageResult<QuestionResponse> result = questionController.listPaged(1, 20, "关键字", "PROGRAMMING", "EASY", 1L, 2L);

            assertTrue(result.isSuccess());
            assertEquals(1, result.getRecords().size());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  get() - 根据ID获取题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("根据ID获取题目 - get()")
    class GetTests {

        @Test
        @DisplayName("教师获取题目详情 - 成功")
        void get_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Question q = buildQuestion(QUESTION_ID, TEACHER_ID);
            when(questionService.canViewQuestion(teacherDetails, QUESTION_ID)).thenReturn(true);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(q);

            Result<QuestionResponse> result = questionController.get(QUESTION_ID);

            assertTrue(result.isSuccess());
            assertEquals(QUESTION_ID, result.getData().id());
        }

        @Test
        @DisplayName("无权访问题目 - 抛出异常")
        void get_noPermission_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            when(questionService.canViewQuestion(teacherDetails, QUESTION_ID)).thenReturn(false);

            assertThrows(IllegalStateException.class, () -> questionController.get(QUESTION_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  create() - 创建题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("创建题目 - create()")
    class CreateTests {

        @Test
        @DisplayName("教师创建题目 - 成功")
        void create_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            CreateQuestionRequest request = buildCreateRequest();
            Question q = buildQuestion(QUESTION_ID, TEACHER_ID);
            when(questionService.create(teacherDetails, request)).thenReturn(q);

            Result<QuestionResponse> result = questionController.create(request);

            assertTrue(result.isSuccess());
            assertEquals("题目创建成功", result.getMessage());
            assertNotNull(result.getData());
            assertEquals(QUESTION_ID, result.getData().id());
        }

        @Test
        @DisplayName("管理员创建题目 - 成功")
        void create_asAdmin_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            CreateQuestionRequest request = buildCreateRequest();
            Question q = buildQuestion(QUESTION_ID, ADMIN_ID);
            when(questionService.create(adminDetails, request)).thenReturn(q);

            Result<QuestionResponse> result = questionController.create(request);

            assertTrue(result.isSuccess());
            assertEquals("题目创建成功", result.getMessage());
        }

        @Test
        @DisplayName("创建题目 - 选择题缺少选项时抛出异常")
        void create_choiceWithoutOptions_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            CreateQuestionRequest request = buildCreateRequest();
            when(questionService.create(teacherDetails, request))
                    .thenThrow(new IllegalArgumentException("选择题必须提供选项"));

            assertThrows(IllegalArgumentException.class, () -> questionController.create(request));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  update() - 更新题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("更新题目 - update()")
    class UpdateTests {

        @Test
        @DisplayName("教师更新题目 - 成功")
        void update_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UpdateQuestionRequest request = buildUpdateRequest();
            Question q = buildQuestion(QUESTION_ID, TEACHER_ID);
            q.setTitle("更新题目");
            when(questionService.update(teacherDetails, QUESTION_ID, request)).thenReturn(q);

            Result<QuestionResponse> result = questionController.update(QUESTION_ID, request);

            assertTrue(result.isSuccess());
            assertEquals("题目更新成功", result.getMessage());
            assertEquals("更新题目", result.getData().title());
        }

        @Test
        @DisplayName("更新不存在的题目 - 抛出异常")
        void update_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UpdateQuestionRequest request = buildUpdateRequest();
            when(questionService.update(teacherDetails, 999L, request))
                    .thenThrow(new IllegalArgumentException("题目不存在"));

            assertThrows(IllegalArgumentException.class, () -> questionController.update(999L, request));
        }

        @Test
        @DisplayName("非创建者更新题目 - 权限拒绝")
        void update_notOwner_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UpdateQuestionRequest request = buildUpdateRequest();
            when(questionService.update(teacherDetails, QUESTION_ID, request))
                    .thenThrow(new IllegalStateException("仅创建者可编辑"));

            assertThrows(IllegalStateException.class, () -> questionController.update(QUESTION_ID, request));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  delete() - 删除题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("删除题目 - delete()")
    class DeleteTests {

        @Test
        @DisplayName("教师删除题目 - 成功")
        void delete_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(questionService).delete(teacherDetails, QUESTION_ID);

            Result<Void> result = questionController.delete(QUESTION_ID);

            assertTrue(result.isSuccess());
            assertEquals("题目删除成功", result.getMessage());
            assertNull(result.getData());
        }

        @Test
        @DisplayName("删除不存在的题目 - 抛出异常")
        void delete_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doThrow(new IllegalArgumentException("题目不存在")).when(questionService).delete(teacherDetails, 999L);

            assertThrows(IllegalArgumentException.class, () -> questionController.delete(999L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  batchDelete() - 批量删除题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("批量删除题目 - batchDelete()")
    class BatchDeleteTests {

        @Test
        @DisplayName("批量删除题目 - 成功")
        void batchDelete_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            List<Long> ids = List.of(1L, 2L, 3L);
            doNothing().when(questionService).delete(any(ExamUserDetails.class), anyLong());

            Result<Void> result = questionController.batchDelete(ids);

            assertTrue(result.isSuccess());
            assertEquals("批量删除成功", result.getMessage());
            verify(questionService, times(3)).delete(eq(teacherDetails), anyLong());
        }

        @Test
        @DisplayName("批量删除 - 部分题目不存在时抛出异常")
        void batchDelete_partialNonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            List<Long> ids = List.of(1L, 2L);
            doNothing().when(questionService).delete(teacherDetails, 1L);
            doThrow(new IllegalArgumentException("题目不存在")).when(questionService).delete(teacherDetails, 2L);

            assertThrows(IllegalArgumentException.class, () -> questionController.batchDelete(ids));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  batchPublish() / batchUnpublish() - 批量上架/下架题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("批量上架题目 - batchPublish()")
    class BatchPublishTests {

        @Test
        @DisplayName("批量上架题目 - 成功")
        void batchPublish_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            List<Long> ids = List.of(1L, 2L);
            doNothing().when(questionService).batchPublish(teacherDetails, ids);

            Result<Void> result = questionController.batchPublish(ids);

            assertTrue(result.isSuccess());
            assertEquals("批量上架成功", result.getMessage());
        }
    }

    @Nested
    @DisplayName("批量下架题目 - batchUnpublish()")
    class BatchUnpublishTests {

        @Test
        @DisplayName("批量下架题目 - 成功")
        void batchUnpublish_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            List<Long> ids = List.of(1L, 2L);
            doNothing().when(questionService).batchUnpublish(teacherDetails, ids);

            Result<Void> result = questionController.batchUnpublish(ids);

            assertTrue(result.isSuccess());
            assertEquals("批量下架成功", result.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  batchUpdate() - 批量编辑题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("批量编辑题目 - batchUpdate()")
    class BatchUpdateTests {

        @Test
        @DisplayName("批量编辑题目 - 全部成功")
        void batchUpdate_allSuccess_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            BatchUpdateQuestionRequest request = new BatchUpdateQuestionRequest(
                    List.of(1L, 2L), "MEDIUM", null, null, null, null, null
            );
            BatchUpdateQuestionResult batchResult = new BatchUpdateQuestionResult(2, 2, 0, List.of());
            when(questionService.batchUpdate(teacherDetails, request)).thenReturn(batchResult);

            Result<BatchUpdateQuestionResult> result = questionController.batchUpdate(request);

            assertTrue(result.isSuccess());
            assertEquals("批量编辑完成：成功 2 / 2", result.getMessage());
            assertEquals(2, result.getData().successCount());
        }

        @Test
        @DisplayName("批量编辑题目 - 部分失败")
        void batchUpdate_partialFail_shouldReturnResult() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            BatchUpdateQuestionRequest request = new BatchUpdateQuestionRequest(
                    List.of(1L, 2L, 3L), "HARD", null, null, null, null, null
            );
            BatchUpdateQuestionResult batchResult = new BatchUpdateQuestionResult(3, 2, 1, List.of("题目 #3：已删除"));
            when(questionService.batchUpdate(teacherDetails, request)).thenReturn(batchResult);

            Result<BatchUpdateQuestionResult> result = questionController.batchUpdate(request);

            assertTrue(result.isSuccess());
            assertEquals("批量编辑完成：成功 2 / 3", result.getMessage());
            assertEquals(1, result.getData().failCount());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listTestCases() / replaceTestCases() - 测试用例管理
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("获取测试用例 - listTestCases()")
    class ListTestCasesTests {

        @Test
        @DisplayName("获取题目测试用例 - 成功")
        void listTestCases_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            QuestionTestCase tc = new QuestionTestCase();
            tc.setId(1L);
            tc.setQuestionId(QUESTION_ID);
            tc.setInputData("1 2");
            tc.setExpectedOutput("3");
            tc.setHidden(0);
            tc.setOrderIndex(0);
            when(questionService.listTestCasesForOwner(teacherDetails, QUESTION_ID)).thenReturn(List.of(tc));

            Result<List<TestCaseResponse>> result = questionController.listTestCases(QUESTION_ID);

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertEquals(1, result.getData().size());
            assertEquals("1 2", result.getData().get(0).inputData());
        }
    }

    @Nested
    @DisplayName("替换测试用例 - replaceTestCases()")
    class ReplaceTestCasesTests {

        @Test
        @DisplayName("替换测试用例 - 成功")
        void replaceTestCases_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            List<TestCaseRequest> testCases = List.of(
                    new TestCaseRequest("1 2", "3", false, 0)
            );
            doNothing().when(questionService).replaceTestCases(teacherDetails, QUESTION_ID, testCases);

            Result<Void> result = questionController.replaceTestCases(QUESTION_ID, testCases);

            assertTrue(result.isSuccess());
            assertEquals("测试用例更新成功", result.getMessage());
        }

        @Test
        @DisplayName("替换测试用例 - 空列表抛出异常")
        void replaceTestCases_emptyList_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            List<TestCaseRequest> testCases = List.of();
            doThrow(new IllegalArgumentException("测试用例列表不能为空"))
                    .when(questionService).replaceTestCases(teacherDetails, QUESTION_ID, testCases);

            assertThrows(IllegalArgumentException.class, () -> questionController.replaceTestCases(QUESTION_ID, testCases));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  batchImport() - JSON批量导入题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("JSON批量导入题目 - batchImport()")
    class BatchImportTests {

        @Test
        @DisplayName("批量导入题目 - 成功")
        void batchImport_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            CreateQuestionRequest req1 = buildCreateRequest();
            CreateQuestionRequest req2 = buildCreateRequest();
            List<CreateQuestionRequest> requests = List.of(req1, req2);

            Question q1 = buildQuestion(1L, TEACHER_ID);
            Question q2 = buildQuestion(2L, TEACHER_ID);
            when(questionService.create(teacherDetails, req1)).thenReturn(q1);
            when(questionService.create(teacherDetails, req2)).thenReturn(q2);

            Result<List<QuestionResponse>> result = questionController.batchImport(requests);

            assertTrue(result.isSuccess());
            assertEquals("批量导入成功", result.getMessage());
            assertEquals(2, result.getData().size());
        }

        @Test
        @DisplayName("批量导入 - 部分失败时抛出异常")
        void batchImport_partialFail_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            CreateQuestionRequest req1 = buildCreateRequest();
            CreateQuestionRequest req2 = buildCreateRequest();
            List<CreateQuestionRequest> requests = List.of(req1, req2);

            Question q1 = buildQuestion(1L, TEACHER_ID);
            when(questionService.create(teacherDetails, req1)).thenReturn(q1);
            when(questionService.create(teacherDetails, req2))
                    .thenThrow(new IllegalArgumentException("选择题必须提供选项"));

            assertThrows(IllegalArgumentException.class, () -> questionController.batchImport(requests));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  bulkImportFromJson() - 从JSON批量导入题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("从JSON批量导入题目 - bulkImportFromJson()")
    class BulkImportFromJsonTests {

        @Test
        @DisplayName("批量导入 - 全部成功")
        void bulkImport_allSuccess_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            BulkImportQuestionItem item = new BulkImportQuestionItem();
            item.setType("PROGRAMMING");
            item.setTitle("导入题目");
            item.setDescription("描述");
            item.setDifficulty("EASY");
            List<BulkImportQuestionItem> items = List.of(item);

            BulkImportResult importResult = new BulkImportResult(1, 1, 0, List.of());
            when(questionService.bulkImport(teacherDetails, items)).thenReturn(importResult);

            Result<BulkImportResult> result = questionController.bulkImportFromJson(items);

            assertTrue(result.isSuccess());
            assertEquals("批量导入完成：成功 1 / 1", result.getMessage());
            assertEquals(1, result.getData().successCount());
        }

        @Test
        @DisplayName("批量导入 - 部分失败")
        void bulkImport_partialFail_shouldReturnResult() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            BulkImportQuestionItem item1 = new BulkImportQuestionItem();
            item1.setType("PROGRAMMING");
            item1.setTitle("成功题目");
            item1.setDescription("描述");
            item1.setDifficulty("EASY");

            BulkImportQuestionItem item2 = new BulkImportQuestionItem();
            item2.setType("INVALID_TYPE");
            item2.setTitle("失败题目");
            item2.setDescription("描述");
            item2.setDifficulty("EASY");

            List<BulkImportQuestionItem> items = List.of(item1, item2);
            BulkImportResult importResult = new BulkImportResult(2, 1, 1, List.of("第2题 '失败题目'：不支持的题型: INVALID_TYPE"));
            when(questionService.bulkImport(teacherDetails, items)).thenReturn(importResult);

            Result<BulkImportResult> result = questionController.bulkImportFromJson(items);

            assertTrue(result.isSuccess());
            assertEquals("批量导入完成：成功 1 / 2", result.getMessage());
            assertEquals(1, result.getData().failCount());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  shareQuestion() / unshareQuestion() - 题目分享
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("分享题目 - shareQuestion()")
    class ShareQuestionTests {

        @Test
        @DisplayName("分享题目 - 成功")
        void shareQuestion_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            QuestionController.ShareQuestionRequest request = new QuestionController.ShareQuestionRequest();
            request.setTargetUserId(2L);
            request.setPermissionType("VIEW");
            doNothing().when(questionService).shareQuestion(teacherDetails, QUESTION_ID, 2L, "VIEW");

            Result<Void> result = questionController.shareQuestion(QUESTION_ID, request);

            assertTrue(result.isSuccess());
            assertEquals("题目分享成功", result.getMessage());
        }

        @Test
        @DisplayName("分享不存在的题目 - 抛出异常")
        void shareQuestion_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            QuestionController.ShareQuestionRequest request = new QuestionController.ShareQuestionRequest();
            request.setTargetUserId(2L);
            request.setPermissionType("VIEW");
            doThrow(new IllegalArgumentException("题目不存在"))
                    .when(questionService).shareQuestion(teacherDetails, 999L, 2L, "VIEW");

            assertThrows(IllegalArgumentException.class, () -> questionController.shareQuestion(999L, request));
        }
    }

    @Nested
    @DisplayName("取消分享题目 - unshareQuestion()")
    class UnshareQuestionTests {

        @Test
        @DisplayName("取消分享题目 - 成功")
        void unshareQuestion_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(questionService).unshareQuestion(teacherDetails, QUESTION_ID, 2L, "VIEW");

            Result<Void> result = questionController.unshareQuestion(QUESTION_ID, 2L, "VIEW");

            assertTrue(result.isSuccess());
            assertEquals("取消分享成功", result.getMessage());
        }

        @Test
        @DisplayName("取消分享不存在的题目 - 抛出异常")
        void unshareQuestion_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doThrow(new IllegalArgumentException("题目不存在"))
                    .when(questionService).unshareQuestion(teacherDetails, 999L, 2L, "VIEW");

            assertThrows(IllegalArgumentException.class, () -> questionController.unshareQuestion(999L, 2L, "VIEW"));
        }
    }
}
