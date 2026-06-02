package com.example.backend.question;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.CourseService;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.mapper.QuestionFavoriteMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.mapper.QuestionSolutionMapper;
import com.example.backend.mapper.QuestionTestCaseMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.PermissionService;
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

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuestionExtendedServiceTest {

    @Mock
    private QuestionMapper questionMapper;
    @Mock
    private QuestionFavoriteMapper questionFavoriteMapper;
    @Mock
    private QuestionSolutionMapper questionSolutionMapper;
    @Mock
    private QuestionTestCaseMapper questionTestCaseMapper;
    @Mock
    private QuestionService questionService;
    @Mock
    private PermissionService permissionService;
    @Mock
    private CourseService courseService;
    @Mock
    private ExamUserMapper userMapper;

    @InjectMocks
    private QuestionExtendedService questionExtendedService;

    private static final Long TEACHER_ID = 1L;
    private static final Long ADMIN_ID = 99L;
    private static final Long STUDENT_ID = 50L;
    private static final Long QUESTION_ID = 100L;

    private ExamUserDetails teacherActor;
    private ExamUserDetails adminActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() {
        teacherActor = new ExamUserDetails(TEACHER_ID, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        adminActor = new ExamUserDetails(ADMIN_ID, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentActor = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
    }

    private Question buildQuestion(Long id) {
        Question q = new Question();
        q.setId(id);
        q.setType(QuestionType.SINGLE_CHOICE);
        q.setTitle("题目" + id);
        q.setDescription("描述" + id);
        q.setDifficulty(Difficulty.EASY);
        q.setPublished(0);
        q.setDeleted(0);
        q.setShared(0);
        q.setCreatedBy(TEACHER_ID);
        q.setCourseId(10L);
        q.setCreatedAt(LocalDateTime.now());
        q.setUpdatedAt(LocalDateTime.now());
        return q;
    }

    private QuestionSolution buildSolution(Long id, Long questionId, int isPrimary) {
        QuestionSolution s = new QuestionSolution();
        s.setId(id);
        s.setQuestionId(questionId);
        s.setLanguageId(1);
        s.setSolutionName("解法" + id);
        s.setSourceCode("code" + id);
        s.setExplanation("解析" + id);
        s.setIsPrimary(isPrimary);
        s.setCreatedBy(TEACHER_ID);
        s.setCreatedAt(LocalDateTime.now());
        s.setUpdatedAt(LocalDateTime.now());
        return s;
    }

    private QuestionFavorite buildFavorite(Long userId, Long questionId) {
        QuestionFavorite f = new QuestionFavorite();
        f.setId(1L);
        f.setUserId(userId);
        f.setQuestionId(questionId);
        f.setCreatedAt(LocalDateTime.now());
        return f;
    }

    // ════════════════════════════════════════════════════════════════════
    //  publishQuestion() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("publishQuestion - 发布题目")
    class PublishQuestionTest {

        @Test
        @DisplayName("成功发布题目，设置published=1并更新")
        void shouldPublishQuestion() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionMapper.updateById(any())).thenReturn(1);

            questionExtendedService.publishQuestion(teacherActor, QUESTION_ID);

            assertEquals(1, question.getPublished());
            assertNotNull(question.getUpdatedAt());
            verify(questionMapper).updateById(question);
        }

        @Test
        @DisplayName("无编辑权限时抛出异常")
        void shouldThrowWhenNoEditPermission() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doThrow(new IllegalStateException("无权编辑")).when(questionService).assertCanEdit(any(), any());

            assertThrows(IllegalStateException.class,
                    () -> questionExtendedService.publishQuestion(teacherActor, QUESTION_ID));
            verify(questionMapper, never()).updateById(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  unpublishQuestion() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("unpublishQuestion - 取消发布题目")
    class UnpublishQuestionTest {

        @Test
        @DisplayName("成功取消发布，设置published=0并更新")
        void shouldUnpublishQuestion() {
            Question question = buildQuestion(QUESTION_ID);
            question.setPublished(1);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionMapper.updateById(any())).thenReturn(1);

            questionExtendedService.unpublishQuestion(teacherActor, QUESTION_ID);

            assertEquals(0, question.getPublished());
            assertNotNull(question.getUpdatedAt());
            verify(questionMapper).updateById(question);
        }

        @Test
        @DisplayName("无编辑权限时抛出异常")
        void shouldThrowWhenNoEditPermission() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doThrow(new IllegalStateException("无权编辑")).when(questionService).assertCanEdit(any(), any());

            assertThrows(IllegalStateException.class,
                    () -> questionExtendedService.unpublishQuestion(teacherActor, QUESTION_ID));
            verify(questionMapper, never()).updateById(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  updateQuestionExplanation() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("updateQuestionExplanation - 更新题目解析")
    class UpdateQuestionExplanationTest {

        @Test
        @DisplayName("成功更新解析文本、图片和PDF链接")
        void shouldUpdateExplanation() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionMapper.updateById(any())).thenReturn(1);

            questionExtendedService.updateQuestionExplanation(teacherActor, QUESTION_ID,
                    "解析内容", "http://img.png", "http://doc.pdf");

            assertEquals("解析内容", question.getExplanationText());
            assertEquals("http://img.png", question.getExplanationImageUrl());
            assertEquals("http://doc.pdf", question.getExplanationPdfUrl());
            assertNotNull(question.getUpdatedAt());
            verify(questionMapper).updateById(question);
        }

        @Test
        @DisplayName("无编辑权限时抛出异常")
        void shouldThrowWhenNoEditPermission() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doThrow(new IllegalStateException("无权编辑")).when(questionService).assertCanEdit(any(), any());

            assertThrows(IllegalStateException.class,
                    () -> questionExtendedService.updateQuestionExplanation(teacherActor, QUESTION_ID,
                            "解析", null, null));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  createSolution() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("createSolution - 创建题目解法")
    class CreateSolutionTest {

        @Test
        @DisplayName("创建非首选解法，不重置其他首选")
        void shouldCreateNonPrimarySolution() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionSolutionMapper.insert(any())).thenReturn(1);

            QuestionSolution result = questionExtendedService.createSolution(
                    teacherActor, QUESTION_ID, 1, "解法1", "code", "解析", false);

            assertNotNull(result);
            assertEquals(QUESTION_ID, result.getQuestionId());
            assertEquals(0, result.getIsPrimary());
            verify(questionSolutionMapper, never()).update(any(), any());
        }

        @Test
        @DisplayName("创建首选解法时，重置其他首选解法")
        void shouldResetPrimaryWhenCreatingPrimarySolution() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionSolutionMapper.update(any(), any())).thenReturn(1);
            when(questionSolutionMapper.insert(any())).thenReturn(1);

            QuestionSolution result = questionExtendedService.createSolution(
                    teacherActor, QUESTION_ID, 1, "首选解法", "code", "解析", true);

            assertEquals(1, result.getIsPrimary());
            verify(questionSolutionMapper).update(any(), any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  updateSolution() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("updateSolution - 更新题目解法")
    class UpdateSolutionTest {

        @Test
        @DisplayName("成功更新解法，设为首选时重置其他")
        void shouldUpdateSolutionAndResetPrimary() {
            QuestionSolution solution = buildSolution(1L, QUESTION_ID, 0);
            Question question = buildQuestion(QUESTION_ID);
            when(questionSolutionMapper.selectById(1L)).thenReturn(solution);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionSolutionMapper.update(any(), any())).thenReturn(1);
            when(questionSolutionMapper.updateById(any())).thenReturn(1);

            QuestionSolution result = questionExtendedService.updateSolution(
                    teacherActor, 1L, 2, "新名称", "newCode", "新解析", true);

            assertEquals(2, result.getLanguageId());
            assertEquals(1, result.getIsPrimary());
            verify(questionSolutionMapper).update(any(), any());
        }

        @Test
        @DisplayName("解法不存在时抛出异常")
        void shouldThrowWhenSolutionNotFound() {
            when(questionSolutionMapper.selectById(999L)).thenReturn(null);

            assertThrows(IllegalArgumentException.class,
                    () -> questionExtendedService.updateSolution(teacherActor, 999L,
                            1, "name", "code", "exp", false));
        }

        @Test
        @DisplayName("更新解法时isPrimary为null不修改首选状态")
        void shouldNotChangePrimaryWhenIsNull() {
            QuestionSolution solution = buildSolution(1L, QUESTION_ID, 1);
            Question question = buildQuestion(QUESTION_ID);
            when(questionSolutionMapper.selectById(1L)).thenReturn(solution);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionSolutionMapper.updateById(any())).thenReturn(1);

            QuestionSolution result = questionExtendedService.updateSolution(
                    teacherActor, 1L, 2, "新名称", "newCode", "新解析", null);

            assertEquals(1, result.getIsPrimary());
            verify(questionSolutionMapper, never()).update(any(), any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  deleteSolution() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("deleteSolution - 删除题目解法")
    class DeleteSolutionTest {

        @Test
        @DisplayName("成功删除解法")
        void shouldDeleteSolution() {
            QuestionSolution solution = buildSolution(1L, QUESTION_ID, 0);
            Question question = buildQuestion(QUESTION_ID);
            when(questionSolutionMapper.selectById(1L)).thenReturn(solution);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionSolutionMapper.deleteById(1L)).thenReturn(1);

            questionExtendedService.deleteSolution(teacherActor, 1L);

            verify(questionSolutionMapper).deleteById(1L);
        }

        @Test
        @DisplayName("解法不存在时抛出异常")
        void shouldThrowWhenSolutionNotFound() {
            when(questionSolutionMapper.selectById(999L)).thenReturn(null);

            assertThrows(IllegalArgumentException.class,
                    () -> questionExtendedService.deleteSolution(teacherActor, 999L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  setPrimarySolution() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("setPrimarySolution - 设置首选解法")
    class SetPrimarySolutionTest {

        @Test
        @DisplayName("设置首选解法时重置所有其他首选")
        void shouldSetPrimaryAndResetOthers() {
            QuestionSolution target = buildSolution(1L, QUESTION_ID, 0);
            QuestionSolution currentPrimary = buildSolution(2L, QUESTION_ID, 1);
            Question question = buildQuestion(QUESTION_ID);

            when(questionSolutionMapper.selectById(1L)).thenReturn(target);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionSolutionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(currentPrimary, target));
            when(questionSolutionMapper.updateById(any())).thenReturn(1);

            questionExtendedService.setPrimarySolution(teacherActor, 1L);

            assertEquals(0, currentPrimary.getIsPrimary());
            assertEquals(1, target.getIsPrimary());
            verify(questionSolutionMapper, times(2)).updateById(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listSolutionsForQuestion() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listSolutionsForQuestion - 列出题目解法")
    class ListSolutionsForQuestionTest {

        @Test
        @DisplayName("有查看权限时返回解法列表")
        void shouldReturnSolutionsWhenCanView() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            when(questionService.canViewQuestion(any(), eq(QUESTION_ID))).thenReturn(true);
            List<QuestionSolution> solutions = List.of(
                    buildSolution(1L, QUESTION_ID, 1),
                    buildSolution(2L, QUESTION_ID, 0)
            );
            when(questionSolutionMapper.selectList(any(QueryWrapper.class))).thenReturn(solutions);

            List<QuestionSolution> result = questionExtendedService.listSolutionsForQuestion(teacherActor, QUESTION_ID);

            assertEquals(2, result.size());
        }

        @Test
        @DisplayName("无查看权限时抛出异常")
        void shouldThrowWhenCannotView() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            when(questionService.canViewQuestion(any(), eq(QUESTION_ID))).thenReturn(false);

            assertThrows(IllegalStateException.class,
                    () -> questionExtendedService.listSolutionsForQuestion(studentActor, QUESTION_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  favoriteQuestion() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("favoriteQuestion - 收藏题目")
    class FavoriteQuestionTest {

        @Test
        @DisplayName("成功收藏题目")
        void shouldFavoriteQuestion() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            when(questionService.canViewQuestion(any(), eq(QUESTION_ID))).thenReturn(true);
            when(questionFavoriteMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(questionFavoriteMapper.insert(any())).thenReturn(1);

            questionExtendedService.favoriteQuestion(teacherActor, QUESTION_ID);

            ArgumentCaptor<QuestionFavorite> captor = ArgumentCaptor.forClass(QuestionFavorite.class);
            verify(questionFavoriteMapper).insert(captor.capture());
            assertEquals(TEACHER_ID, captor.getValue().getUserId());
            assertEquals(QUESTION_ID, captor.getValue().getQuestionId());
        }

        @Test
        @DisplayName("已收藏时不重复插入")
        void shouldNotInsertWhenAlreadyFavorited() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            when(questionService.canViewQuestion(any(), eq(QUESTION_ID))).thenReturn(true);
            when(questionFavoriteMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            questionExtendedService.favoriteQuestion(teacherActor, QUESTION_ID);

            verify(questionFavoriteMapper, never()).insert(any());
        }

        @Test
        @DisplayName("无查看权限时抛出异常")
        void shouldThrowWhenCannotView() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            when(questionService.canViewQuestion(any(), eq(QUESTION_ID))).thenReturn(false);

            assertThrows(IllegalStateException.class,
                    () -> questionExtendedService.favoriteQuestion(studentActor, QUESTION_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  unfavoriteQuestion() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("unfavoriteQuestion - 取消收藏题目")
    class UnfavoriteQuestionTest {

        @Test
        @DisplayName("成功取消收藏")
        void shouldUnfavoriteQuestion() {
            when(questionFavoriteMapper.delete(any(QueryWrapper.class))).thenReturn(1);

            questionExtendedService.unfavoriteQuestion(teacherActor, QUESTION_ID);

            verify(questionFavoriteMapper).delete(any(QueryWrapper.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  isQuestionFavorited() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("isQuestionFavorited - 判断是否已收藏")
    class IsQuestionFavoritedTest {

        @Test
        @DisplayName("已收藏返回true")
        void shouldReturnTrueWhenFavorited() {
            when(questionFavoriteMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            assertTrue(questionExtendedService.isQuestionFavorited(teacherActor, QUESTION_ID));
        }

        @Test
        @DisplayName("未收藏返回false")
        void shouldReturnFalseWhenNotFavorited() {
            when(questionFavoriteMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

            assertFalse(questionExtendedService.isQuestionFavorited(teacherActor, QUESTION_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listFavoriteQuestions() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listFavoriteQuestions - 列出收藏题目")
    class ListFavoriteQuestionsTest {

        @Test
        @DisplayName("有收藏时返回题目列表（过滤已删除）")
        void shouldReturnFavoritedQuestions() {
            QuestionFavorite fav1 = buildFavorite(TEACHER_ID, 100L);
            QuestionFavorite fav2 = buildFavorite(TEACHER_ID, 101L);
            when(questionFavoriteMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(fav1, fav2));

            Question q1 = buildQuestion(100L);
            q1.setDeleted(0);
            Question q2 = buildQuestion(101L);
            q2.setDeleted(1);
            when(questionMapper.selectBatchIds(List.of(100L, 101L)))
                    .thenReturn(List.of(q1, q2));

            List<Question> result = questionExtendedService.listFavoriteQuestions(teacherActor);

            assertEquals(1, result.size());
            assertEquals(100L, result.get(0).getId());
        }

        @Test
        @DisplayName("无收藏时返回空列表")
        void shouldReturnEmptyWhenNoFavorites() {
            when(questionFavoriteMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            List<Question> result = questionExtendedService.listFavoriteQuestions(teacherActor);

            assertTrue(result.isEmpty());
            verify(questionMapper, never()).selectBatchIds(any());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  searchQuestions() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("searchQuestions - 搜索题目")
    class SearchQuestionsTest {

        @Test
        @DisplayName("超级管理员可查看所有题目")
        void shouldReturnAllForSuperAdmin() {
            Question q1 = buildQuestion(1L);
            Question q2 = buildQuestion(2L);
            when(questionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(q1, q2));

            List<Question> result = questionExtendedService.searchQuestions(
                    adminActor, null, null, null, null, null, null, null);

            assertEquals(2, result.size());
            verify(questionService, never()).canViewQuestion(any(), any());
        }

        @Test
        @DisplayName("非管理员只能查看有权限的题目")
        void shouldFilterByCanViewForNonAdmin() {
            Question q1 = buildQuestion(1L);
            Question q2 = buildQuestion(2L);
            when(questionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(q1, q2));
            when(questionService.canViewQuestion(teacherActor, 1L)).thenReturn(true);
            when(questionService.canViewQuestion(teacherActor, 2L)).thenReturn(false);

            List<Question> result = questionExtendedService.searchQuestions(
                    teacherActor, null, null, null, null, null, null, null);

            assertEquals(1, result.size());
            assertEquals(1L, result.get(0).getId());
        }

        @Test
        @DisplayName("带关键词搜索时构建正确的查询条件")
        void shouldSearchWithKeyword() {
            when(questionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            questionExtendedService.searchQuestions(
                    adminActor, null, null, null, null, "测试", null, null);

            verify(questionMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("带课程ID和难度过滤搜索")
        void shouldSearchWithCourseAndDifficulty() {
            when(questionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            questionExtendedService.searchQuestions(
                    adminActor, 10L, QuestionType.PROGRAMMING, Difficulty.HARD,
                    1, null, null, null);

            verify(questionMapper).selectList(any(QueryWrapper.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  importQuestionsFromJson() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("importQuestionsFromJson - 从JSON导入题目")
    class ImportQuestionsFromJsonTest {

        @Test
        @DisplayName("成功导入有效题目")
        void shouldImportValidQuestions() {
            QuestionExtendedService.QuestionImportDto dto =
                    new QuestionExtendedService.QuestionImportDto(
                            "SINGLE_CHOICE", "测试题", "描述", null, null,
                            "EASY", null, null, "知识点", null, null,
                            "[\"A\",\"B\"]", "A", null
                    );
            doNothing().when(questionService).validateQuestionPayload(any());
            when(questionMapper.insert(any())).thenReturn(1);

            QuestionExtendedService.QuestionImportResult result =
                    questionExtendedService.importQuestionsFromJson(
                            teacherActor, List.of(dto), 10L);

            assertEquals(1, result.total());
            assertEquals(1, result.successCount());
            assertTrue(result.errors().isEmpty());
        }

        @Test
        @DisplayName("标题为空时记录错误")
        void shouldReportErrorWhenTitleBlank() {
            QuestionExtendedService.QuestionImportDto dto =
                    new QuestionExtendedService.QuestionImportDto(
                            "SINGLE_CHOICE", "", "描述", null, null,
                            "EASY", null, null, null, null, null, null, null, null
                    );

            QuestionExtendedService.QuestionImportResult result =
                    questionExtendedService.importQuestionsFromJson(
                            teacherActor, List.of(dto), 10L);

            assertEquals(1, result.total());
            assertEquals(0, result.successCount());
            assertFalse(result.errors().isEmpty());
        }

        @Test
        @DisplayName("无效题型时记录错误")
        void shouldReportErrorWhenInvalidType() {
            QuestionExtendedService.QuestionImportDto dto =
                    new QuestionExtendedService.QuestionImportDto(
                            "INVALID_TYPE", "标题", "描述", null, null,
                            "EASY", null, null, null, null, null, null, null, null
                    );

            QuestionExtendedService.QuestionImportResult result =
                    questionExtendedService.importQuestionsFromJson(
                            teacherActor, List.of(dto), 10L);

            assertEquals(0, result.successCount());
            assertFalse(result.errors().isEmpty());
        }

        @Test
        @DisplayName("编程题导入时创建测试用例")
        void shouldCreateTestCasesForProgrammingQuestion() {
            QuestionExtendedService.TestCaseImportDto tcDto =
                    new QuestionExtendedService.TestCaseImportDto("input1", "output1", true);
            QuestionExtendedService.QuestionImportDto dto =
                    new QuestionExtendedService.QuestionImportDto(
                            "PROGRAMMING", "编程题", "描述", "输入描述", "输出描述",
                            "MEDIUM", 2000, 128, "知识点", "样例输入", "样例输出",
                            null, null, List.of(tcDto)
                    );
            doNothing().when(questionService).validateQuestionPayload(any());
            when(questionMapper.insert(any())).thenReturn(1);
            when(questionTestCaseMapper.insert(any())).thenReturn(1);

            QuestionExtendedService.QuestionImportResult result =
                    questionExtendedService.importQuestionsFromJson(
                            teacherActor, List.of(dto), 10L);

            assertEquals(1, result.successCount());
            verify(questionTestCaseMapper).insert(any());
        }

        @Test
        @DisplayName("验证失败时记录错误")
        void shouldReportErrorWhenValidationFails() {
            QuestionExtendedService.QuestionImportDto dto =
                    new QuestionExtendedService.QuestionImportDto(
                            "SINGLE_CHOICE", "标题", "描述", null, null,
                            "EASY", null, null, null, null, null, null, null, null
                    );
            doThrow(new IllegalArgumentException("选项不能为空")).when(questionService).validateQuestionPayload(any());

            QuestionExtendedService.QuestionImportResult result =
                    questionExtendedService.importQuestionsFromJson(
                            teacherActor, List.of(dto), 10L);

            assertEquals(0, result.successCount());
            assertFalse(result.errors().isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  exportQuestions() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("exportQuestions - 导出题目为Excel")
    class ExportQuestionsTest {

        @Test
        @DisplayName("成功导出题目为Excel字节数组")
        void shouldExportQuestionsToExcel() throws IOException {
            Question q1 = buildQuestion(1L);
            q1.setType(QuestionType.SINGLE_CHOICE);
            q1.setDifficulty(Difficulty.EASY);
            when(questionService.getByIdOrThrow(1L)).thenReturn(q1);
            when(questionService.canViewQuestion(any(), eq(1L))).thenReturn(true);

            byte[] result = questionExtendedService.exportQuestions(teacherActor, List.of(1L));

            assertNotNull(result);
            assertTrue(result.length > 0);
        }

        @Test
        @DisplayName("无查看权限的题目被过滤")
        void shouldFilterQuestionsWithoutViewPermission() throws IOException {
            Question q1 = buildQuestion(1L);
            Question q2 = buildQuestion(2L);
            when(questionService.getByIdOrThrow(1L)).thenReturn(q1);
            when(questionService.getByIdOrThrow(2L)).thenReturn(q2);
            when(questionService.canViewQuestion(any(), eq(1L))).thenReturn(true);
            when(questionService.canViewQuestion(any(), eq(2L))).thenReturn(false);

            byte[] result = questionExtendedService.exportQuestions(teacherActor, List.of(1L, 2L));

            assertNotNull(result);
            assertTrue(result.length > 0);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  shareQuestion() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("shareQuestion - 共享题目")
    class ShareQuestionTest {

        @Test
        @DisplayName("成功共享题目，设置shared=1")
        void shouldShareQuestion() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionMapper.updateById(any())).thenReturn(1);

            questionExtendedService.shareQuestion(teacherActor, QUESTION_ID);

            assertEquals(1, question.getShared());
            assertNotNull(question.getUpdatedAt());
            verify(questionMapper).updateById(question);
        }

        @Test
        @DisplayName("无编辑权限时抛出异常")
        void shouldThrowWhenNoEditPermission() {
            Question question = buildQuestion(QUESTION_ID);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doThrow(new IllegalStateException("无权编辑")).when(questionService).assertCanEdit(any(), any());

            assertThrows(IllegalStateException.class,
                    () -> questionExtendedService.shareQuestion(teacherActor, QUESTION_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  unshareQuestion() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("unshareQuestion - 取消共享题目")
    class UnshareQuestionTest {

        @Test
        @DisplayName("成功取消共享，设置shared=0")
        void shouldUnshareQuestion() {
            Question question = buildQuestion(QUESTION_ID);
            question.setShared(1);
            when(questionService.getByIdOrThrow(QUESTION_ID)).thenReturn(question);
            doNothing().when(questionService).assertCanEdit(any(), any());
            when(questionMapper.updateById(any())).thenReturn(1);

            questionExtendedService.unshareQuestion(teacherActor, QUESTION_ID);

            assertEquals(0, question.getShared());
            verify(questionMapper).updateById(question);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listMySharedQuestions() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listMySharedQuestions - 列出我的共享题目")
    class ListMySharedQuestionsTest {

        @Test
        @DisplayName("返回当前用户创建的已共享已发布题目")
        void shouldReturnMySharedQuestions() {
            Question q1 = buildQuestion(1L);
            q1.setShared(1);
            q1.setPublished(1);
            q1.setCreatedBy(TEACHER_ID);
            when(questionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(q1));

            List<Question> result = questionExtendedService.listMySharedQuestions(teacherActor);

            assertEquals(1, result.size());
            assertEquals("teacher1", result.get(0).getSharedBy());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listSharedQuestions() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("listSharedQuestions - 列出共享题目")
    class ListSharedQuestionsTest {

        @Test
        @DisplayName("返回所有共享已发布题目并填充共享者信息")
        void shouldReturnSharedQuestionsWithSharerInfo() {
            Question q1 = buildQuestion(1L);
            q1.setShared(1);
            q1.setPublished(1);
            q1.setCreatedBy(TEACHER_ID);
            when(questionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(q1));
            ExamUser creator = new ExamUser();
            creator.setId(TEACHER_ID);
            creator.setRealName("张老师");
            when(userMapper.selectById(TEACHER_ID)).thenReturn(creator);

            List<Question> result = questionExtendedService.listSharedQuestions(
                    teacherActor, null, null, null, null);

            assertEquals(1, result.size());
            assertEquals("张老师", result.get(0).getSharedBy());
        }

        @Test
        @DisplayName("带过滤条件查询共享题目")
        void shouldFilterSharedQuestions() {
            when(questionMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(Collections.emptyList());

            questionExtendedService.listSharedQuestions(
                    teacherActor, 10L, QuestionType.PROGRAMMING, Difficulty.HARD, "算法");

            verify(questionMapper).selectList(any(QueryWrapper.class));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getSharedQuestionDetail() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("getSharedQuestionDetail - 获取共享题目详情")
    class GetSharedQuestionDetailTest {

        @Test
        @DisplayName("共享题目返回详情和共享者姓名")
        void shouldReturnDetailWithSharerName() {
            Question question = buildQuestion(QUESTION_ID);
            question.setShared(1);
            question.setCreatedBy(TEACHER_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);
            ExamUser creator = new ExamUser();
            creator.setId(TEACHER_ID);
            creator.setRealName("张老师");
            when(userMapper.selectById(TEACHER_ID)).thenReturn(creator);

            QuestionExtendedService.SharedQuestionDetail result =
                    questionExtendedService.getSharedQuestionDetail(QUESTION_ID);

            assertNotNull(result);
            assertEquals(question, result.question());
            assertEquals("张老师", result.sharerName());
        }

        @Test
        @DisplayName("非共享题目返回null")
        void shouldReturnNullWhenNotShared() {
            Question question = buildQuestion(QUESTION_ID);
            question.setShared(0);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);

            QuestionExtendedService.SharedQuestionDetail result =
                    questionExtendedService.getSharedQuestionDetail(QUESTION_ID);

            assertNull(result);
        }

        @Test
        @DisplayName("题目不存在返回null")
        void shouldReturnNullWhenNotFound() {
            when(questionMapper.selectById(999L)).thenReturn(null);

            QuestionExtendedService.SharedQuestionDetail result =
                    questionExtendedService.getSharedQuestionDetail(999L);

            assertNull(result);
        }

        @Test
        @DisplayName("共享题目创建者不存在时sharerName为null")
        void shouldReturnNullSharerNameWhenCreatorNotFound() {
            Question question = buildQuestion(QUESTION_ID);
            question.setShared(1);
            question.setCreatedBy(TEACHER_ID);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);
            when(userMapper.selectById(TEACHER_ID)).thenReturn(null);

            QuestionExtendedService.SharedQuestionDetail result =
                    questionExtendedService.getSharedQuestionDetail(QUESTION_ID);

            assertNotNull(result);
            assertNull(result.sharerName());
        }
    }
}
