package com.example.backend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamMode;
import com.example.backend.exam.ExamParticipant;
import com.example.backend.exam.ExamQuestion;
import com.example.backend.exam.ExamResult;
import com.example.backend.exam.ExamService;
import com.example.backend.exam.ExamStatus;
import com.example.backend.exam.dto.CreateExamRequest;
import com.example.backend.exam.dto.ExamPreviewResponse;
import com.example.backend.exam.dto.ExamResponse;
import com.example.backend.exam.dto.SetExamQuestionsRequest;
import com.example.backend.exam.dto.SetExamStudentsRequest;
import com.example.backend.exam.dto.UpdateExamRequest;
import com.example.backend.exam.dto.ExamQuestionItemRequest;
import com.example.backend.mapper.ExamParticipantMapper;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import com.example.backend.user.dto.UserResponse;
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
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExamController 单元测试")
class ExamControllerTest {

    @Mock
    private ExamService examService;

    @Mock
    private ExamParticipantMapper participantMapper;

    @Mock
    private ExamResultMapper examResultMapper;

    @InjectMocks
    private ExamController examController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private static final Long TEACHER_ID = 1L;
    private static final Long STUDENT_ID = 10L;
    private static final Long ADMIN_ID = 99L;
    private static final Long EXAM_ID = 100L;

    private ExamUserDetails teacherDetails;
    private ExamUserDetails studentDetails;
    private ExamUserDetails adminDetails;

    @BeforeEach
    void setUp() {
        teacherDetails = new ExamUserDetails(TEACHER_ID, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        studentDetails = new ExamUserDetails(STUDENT_ID, "student1", "hash", Role.STUDENT, 1, null, List.of());
        adminDetails = new ExamUserDetails(ADMIN_ID, "admin1", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        securityUtilMock = mockStatic(SecurityUtil.class);
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
        SecurityContextHolder.clearContext();
    }

    // ── Helper methods ──────────────────────────────────────────────────

    private Exam buildExam(Long id, Long createdBy) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName("测试考试 " + id);
        exam.setMode(ExamMode.FIXED);
        exam.setStatus(ExamStatus.DRAFT.getValue());
        exam.setPublished(0);
        exam.setCreatedBy(createdBy);
        exam.setDurationMinutes(60);
        exam.setTotalScore(100);
        exam.setStartAt(LocalDateTime.now().minusHours(1));
        exam.setEndAt(LocalDateTime.now().plusHours(1));
        exam.setMaxSwitchCount(3);
        exam.setEnableFullscreen(1);
        exam.setAutoSubmitOnViolation(1);
        exam.setAllowResubmit(0);
        exam.setAllowResume(1);
        exam.setDeleted(0);
        exam.setCreatedAt(LocalDateTime.now());
        exam.setUpdatedAt(LocalDateTime.now());
        return exam;
    }

    private ExamParticipant buildParticipant(Long examId, Long studentId, LocalDateTime finishedAt) {
        ExamParticipant p = new ExamParticipant();
        p.setExamId(examId);
        p.setStudentId(studentId);
        p.setFinishedAt(finishedAt);
        return p;
    }

    private ExamResult buildExamResult(Long examId, Long studentId, Integer score) {
        ExamResult r = new ExamResult();
        r.setExamId(examId);
        r.setStudentId(studentId);
        r.setTotalScore(score);
        r.setCreatedAt(LocalDateTime.now());
        return r;
    }

    private CreateExamRequest buildCreateRequest() {
        return new CreateExamRequest(
                "新建考试", "FIXED",
                LocalDateTime.now().plusHours(1), LocalDateTime.now().plusHours(2),
                60, 100, false, true,
                null, null, null, null,
                true, 3, false, 5, 1
        );
    }

    private UpdateExamRequest buildUpdateRequest() {
        return new UpdateExamRequest(
                "更新考试", "FIXED",
                LocalDateTime.now().plusHours(1), LocalDateTime.now().plusHours(2),
                90, 150, false, true,
                null, null, null, null,
                true, 3, false, 5, 1
        );
    }

    // ════════════════════════════════════════════════════════════════════
    //  list() - 获取考试列表
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("获取考试列表 - list()")
    class ListTests {

        @Test
        @DisplayName("教师获取考试列表 - 正常返回")
        void list_asTeacher_shouldReturnExams() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            when(examService.listForActor(teacherDetails)).thenReturn(List.of(exam));

            Result<List<ExamResponse>> result = examController.list();

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertEquals(1, result.getData().size());
            assertEquals(EXAM_ID, result.getData().get(0).id());
        }

        @Test
        @DisplayName("学生获取考试列表 - 包含完成状态")
        void list_asStudent_shouldIncludeCompletedStatus() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            when(examService.listForActor(studentDetails)).thenReturn(List.of(exam));

            ExamParticipant p = buildParticipant(EXAM_ID, STUDENT_ID, LocalDateTime.now());
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p));

            Result<List<ExamResponse>> result = examController.list();

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertEquals(1, result.getData().size());
            assertTrue(result.getData().get(0).completed());
        }

        @Test
        @DisplayName("学生获取考试列表 - 考试未完成时completed为false")
        void list_asStudent_unfinishedExam_shouldReturnFalse() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            when(examService.listForActor(studentDetails)).thenReturn(List.of(exam));

            ExamParticipant p = buildParticipant(EXAM_ID, STUDENT_ID, null);
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p));

            Result<List<ExamResponse>> result = examController.list();

            assertTrue(result.isSuccess());
            assertFalse(result.getData().get(0).completed());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  create() - 创建考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("创建考试 - create()")
    class CreateTests {

        @Test
        @DisplayName("教师创建考试 - 成功")
        void create_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            CreateExamRequest request = buildCreateRequest();
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            when(examService.create(teacherDetails, request)).thenReturn(exam);

            Result<ExamResponse> result = examController.create(request);

            assertTrue(result.isSuccess());
            assertEquals("考试创建成功", result.getMessage());
            assertNotNull(result.getData());
            assertEquals(EXAM_ID, result.getData().id());
        }

        @Test
        @DisplayName("管理员创建考试 - 成功")
        void create_asAdmin_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminDetails);
            CreateExamRequest request = buildCreateRequest();
            Exam exam = buildExam(EXAM_ID, ADMIN_ID);
            when(examService.create(adminDetails, request)).thenReturn(exam);

            Result<ExamResponse> result = examController.create(request);

            assertTrue(result.isSuccess());
            assertEquals("考试创建成功", result.getMessage());
        }

        @Test
        @DisplayName("创建考试 - 名称不能为空时抛出异常")
        void create_blankName_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            CreateExamRequest request = new CreateExamRequest(
                    "", "FIXED",
                    LocalDateTime.now().plusHours(1), LocalDateTime.now().plusHours(2),
                    60, 100, false, true,
                    null, null, null, null,
                    true, 3, false, 5, 1
            );
            when(examService.create(teacherDetails, request)).thenThrow(new IllegalArgumentException("考试名称不能为空"));

            assertThrows(IllegalArgumentException.class, () -> examController.create(request));
        }

        @Test
        @DisplayName("创建考试 - 时长为空时抛出异常")
        void create_nullDuration_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            CreateExamRequest request = new CreateExamRequest(
                    "考试", "FIXED",
                    LocalDateTime.now().plusHours(1), LocalDateTime.now().plusHours(2),
                    null, 100, false, true,
                    null, null, null, null,
                    true, 3, false, 5, 1
            );
            when(examService.create(teacherDetails, request)).thenThrow(new IllegalArgumentException("考试时长必须大于0"));

            assertThrows(IllegalArgumentException.class, () -> examController.create(request));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  update() - 更新考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("更新考试 - update()")
    class UpdateTests {

        @Test
        @DisplayName("教师更新考试 - 成功")
        void update_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UpdateExamRequest request = buildUpdateRequest();
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            exam.setName("更新考试");
            when(examService.update(teacherDetails, EXAM_ID, request)).thenReturn(exam);

            Result<ExamResponse> result = examController.update(EXAM_ID, request);

            assertTrue(result.isSuccess());
            assertEquals("考试更新成功", result.getMessage());
            assertEquals("更新考试", result.getData().name());
        }

        @Test
        @DisplayName("更新不存在的考试 - 抛出异常")
        void update_nonExistingExam_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UpdateExamRequest request = buildUpdateRequest();
            when(examService.update(teacherDetails, 999L, request)).thenThrow(new IllegalArgumentException("试卷不存在"));

            assertThrows(IllegalArgumentException.class, () -> examController.update(999L, request));
        }

        @Test
        @DisplayName("非创建者教师更新考试 - 权限拒绝")
        void update_notOwner_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UpdateExamRequest request = buildUpdateRequest();
            when(examService.update(teacherDetails, EXAM_ID, request)).thenThrow(new IllegalStateException("仅创建者可管理"));

            assertThrows(IllegalStateException.class, () -> examController.update(EXAM_ID, request));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  delete() - 删除考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("删除考试 - delete()")
    class DeleteTests {

        @Test
        @DisplayName("教师删除考试 - 成功")
        void delete_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(examService).delete(teacherDetails, EXAM_ID);

            Result<Void> result = examController.delete(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals("考试删除成功", result.getMessage());
            assertNull(result.getData());
        }

        @Test
        @DisplayName("删除不存在的考试 - 抛出异常")
        void delete_nonExistingExam_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doThrow(new IllegalArgumentException("试卷不存在")).when(examService).delete(teacherDetails, 999L);

            assertThrows(IllegalArgumentException.class, () -> examController.delete(999L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getById() - 根据ID获取考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("根据ID获取考试 - getById()")
    class GetByIdTests {

        @Test
        @DisplayName("教师获取考试详情 - 成功")
        void getById_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(exam);

            Result<ExamResponse> result = examController.getById(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals(EXAM_ID, result.getData().id());
            assertFalse(result.getData().completed());
        }

        @Test
        @DisplayName("学生获取考试详情 - 包含完成状态")
        void getById_asStudent_shouldIncludeCompletedStatus() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(exam);

            ExamParticipant p = buildParticipant(EXAM_ID, STUDENT_ID, LocalDateTime.now());
            when(participantMapper.selectOne(any(QueryWrapper.class))).thenReturn(p);

            Result<ExamResponse> result = examController.getById(EXAM_ID);

            assertTrue(result.isSuccess());
            assertTrue(result.getData().completed());
        }

        @Test
        @DisplayName("获取不存在的考试 - 抛出异常")
        void getById_nonExisting_shouldThrow() {
            when(examService.getByIdOrThrow(999L)).thenThrow(new IllegalArgumentException("试卷不存在"));

            assertThrows(IllegalArgumentException.class, () -> examController.getById(999L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  setQuestions() - 设置考试题目
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("设置考试题目 - setQuestions()")
    class SetQuestionsTests {

        @Test
        @DisplayName("设置考试题目 - 成功")
        void setQuestions_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            SetExamQuestionsRequest request = new SetExamQuestionsRequest(
                    List.of(new ExamQuestionItemRequest(1L, 10, 0))
            );
            doNothing().when(examService).setExamQuestions(teacherDetails, EXAM_ID, request);

            Result<Void> result = examController.setQuestions(EXAM_ID, request);

            assertTrue(result.isSuccess());
            assertEquals("题目设置成功", result.getMessage());
        }

        @Test
        @DisplayName("已发布考试设置题目 - 抛出异常")
        void setQuestions_publishedExam_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            SetExamQuestionsRequest request = new SetExamQuestionsRequest(
                    List.of(new ExamQuestionItemRequest(1L, 10, 0))
            );
            doThrow(new IllegalStateException("已发布试卷不可修改题目"))
                    .when(examService).setExamQuestions(teacherDetails, EXAM_ID, request);

            assertThrows(IllegalStateException.class, () -> examController.setQuestions(EXAM_ID, request));
        }

        @Test
        @DisplayName("题目列表为空 - 校验失败")
        void setQuestions_emptyQuestions_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            SetExamQuestionsRequest request = new SetExamQuestionsRequest(List.of());
            doThrow(new IllegalArgumentException("题目列表不能为空"))
                    .when(examService).setExamQuestions(teacherDetails, EXAM_ID, request);

            assertThrows(IllegalArgumentException.class, () -> examController.setQuestions(EXAM_ID, request));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  setStudents() - 设置考试学生
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("设置考试学生 - setStudents()")
    class SetStudentsTests {

        @Test
        @DisplayName("设置考试学生 - 成功")
        void setStudents_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            SetExamStudentsRequest request = new SetExamStudentsRequest(List.of(10L, 11L));
            doNothing().when(examService).setExamStudents(teacherDetails, EXAM_ID, request);

            Result<Void> result = examController.setStudents(EXAM_ID, request);

            assertTrue(result.isSuccess());
            assertEquals("学生设置成功", result.getMessage());
        }

        @Test
        @DisplayName("学生列表为空 - 校验失败")
        void setStudents_emptyList_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            SetExamStudentsRequest request = new SetExamStudentsRequest(List.of());
            doThrow(new IllegalArgumentException("学生列表不能为空"))
                    .when(examService).setExamStudents(teacherDetails, EXAM_ID, request);

            assertThrows(IllegalArgumentException.class, () -> examController.setStudents(EXAM_ID, request));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  publish() - 发布考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("发布考试 - publish()")
    class PublishTests {

        @Test
        @DisplayName("发布考试 - 成功")
        void publish_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(examService).publish(teacherDetails, EXAM_ID);

            Result<Void> result = examController.publish(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals("考试发布成功", result.getMessage());
        }

        @Test
        @DisplayName("发布未选题的固定组卷 - 抛出异常")
        void publish_fixedExamWithoutQuestions_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doThrow(new IllegalStateException("固定组卷必须先选题"))
                    .when(examService).publish(teacherDetails, EXAM_ID);

            assertThrows(IllegalStateException.class, () -> examController.publish(EXAM_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  preview() - 预览考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("预览考试 - preview()")
    class PreviewTests {

        @Test
        @DisplayName("教师预览考试 - 成功")
        void preview_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            ExamResponse examResponse = ExamResponse.fromEntity(exam);
            ExamPreviewResponse previewResponse = new ExamPreviewResponse(examResponse, List.of());
            when(examService.previewExam(teacherDetails, EXAM_ID)).thenReturn(previewResponse);

            Result<ExamPreviewResponse> result = examController.preview(EXAM_ID);

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertEquals(EXAM_ID, result.getData().exam().id());
        }

        @Test
        @DisplayName("预览不存在的考试 - 抛出异常")
        void preview_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            when(examService.previewExam(teacherDetails, 999L)).thenThrow(new IllegalArgumentException("试卷不存在"));

            assertThrows(IllegalArgumentException.class, () -> examController.preview(999L));
        }

        @Test
        @DisplayName("非创建者教师预览考试 - 权限拒绝")
        void preview_notOwner_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            when(examService.previewExam(teacherDetails, EXAM_ID)).thenThrow(new IllegalStateException("仅创建者或管理员可预览"));

            assertThrows(IllegalStateException.class, () -> examController.preview(EXAM_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  copy() - 复制考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("复制考试 - copy()")
    class CopyTests {

        @Test
        @DisplayName("复制考试 - 成功")
        void copy_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Exam copiedExam = buildExam(200L, TEACHER_ID);
            copiedExam.setName("测试考试 100-复制");
            when(examService.copy(teacherDetails, EXAM_ID)).thenReturn(copiedExam);

            Result<ExamResponse> result = examController.copy(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals("考试复制成功", result.getMessage());
            assertEquals(200L, result.getData().id());
            assertTrue(result.getData().name().contains("复制"));
        }

        @Test
        @DisplayName("复制不存在的考试 - 抛出异常")
        void copy_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            when(examService.copy(teacherDetails, 999L)).thenThrow(new IllegalArgumentException("试卷不存在"));

            assertThrows(IllegalArgumentException.class, () -> examController.copy(999L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getMyResults() - 获取我的成绩
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("获取我的成绩 - getMyResults()")
    class GetMyResultsTests {

        @Test
        @DisplayName("学生获取成绩列表 - 成功")
        void getMyResults_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
            ExamResult examResult = buildExamResult(EXAM_ID, STUDENT_ID, 85);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(examResult));

            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            when(examService.getByIdOrThrow(EXAM_ID)).thenReturn(exam);

            ExamQuestion eq = new ExamQuestion();
            eq.setScore(50);
            when(examService.listExamQuestions(EXAM_ID)).thenReturn(List.of(eq, eq));

            Result<List<Map<String, Object>>> result = examController.getMyResults();

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertEquals(1, result.getData().size());
            assertEquals(85, result.getData().get(0).get("score"));
            assertEquals(100, result.getData().get(0).get("totalScore"));
        }

        @Test
        @DisplayName("学生无成绩记录 - 返回空列表")
        void getMyResults_noResults_shouldReturnEmpty() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            Result<List<Map<String, Object>>> result = examController.getMyResults();

            assertTrue(result.isSuccess());
            assertNotNull(result.getData());
            assertTrue(result.getData().isEmpty());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  forceEnd() - 强制结束考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("强制结束考试 - forceEnd()")
    class ForceEndTests {

        @Test
        @DisplayName("强制结束考试 - 成功")
        void forceEnd_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(examService).forceEnd(teacherDetails, EXAM_ID);

            Result<Void> result = examController.forceEnd(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals("考试已强制结束", result.getMessage());
        }

        @Test
        @DisplayName("强制结束不存在的考试 - 抛出异常")
        void forceEnd_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doThrow(new IllegalArgumentException("试卷不存在")).when(examService).forceEnd(teacherDetails, 999L);

            assertThrows(IllegalArgumentException.class, () -> examController.forceEnd(999L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  unpublish() - 取消发布考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("取消发布考试 - unpublish()")
    class UnpublishTests {

        @Test
        @DisplayName("取消发布考试 - 成功")
        void unpublish_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(examService).unpublish(teacherDetails, EXAM_ID);

            Result<Void> result = examController.unpublish(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals("考试取消发布成功", result.getMessage());
        }

        @Test
        @DisplayName("考试进行中取消发布 - 抛出异常")
        void unpublish_inProgress_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doThrow(new IllegalStateException("考试进行中，无法取消发布，请先暂停或结束考试"))
                    .when(examService).unpublish(teacherDetails, EXAM_ID);

            assertThrows(IllegalStateException.class, () -> examController.unpublish(EXAM_ID));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  pause() / resume() - 暂停/恢复考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("暂停考试 - pause()")
    class PauseTests {

        @Test
        @DisplayName("暂停考试 - 成功")
        void pause_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(examService).pause(teacherDetails, EXAM_ID);

            Result<Void> result = examController.pause(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals("考试已暂停", result.getMessage());
        }
    }

    @Nested
    @DisplayName("恢复考试 - resume()")
    class ResumeTests {

        @Test
        @DisplayName("恢复考试 - 成功")
        void resume_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(examService).resume(teacherDetails, EXAM_ID);

            Result<Void> result = examController.resume(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals("考试已恢复", result.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  setExamClasses() / getExamClasses() - 班级范围
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("班级范围设置 - setExamClasses / getExamClasses")
    class ExamClassesTests {

        @Test
        @DisplayName("设置考试班级范围 - 成功")
        void setExamClasses_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            List<Long> classIds = List.of(1L, 2L);
            doNothing().when(examService).setExamClasses(teacherDetails, EXAM_ID, classIds);

            Result<Void> result = examController.setExamClasses(EXAM_ID, classIds);

            assertTrue(result.isSuccess());
            assertEquals("班级范围设置成功", result.getMessage());
        }

        @Test
        @DisplayName("获取考试班级范围 - 成功")
        void getExamClasses_shouldSucceed() {
            List<Long> classIds = List.of(1L, 2L, 3L);
            when(examService.getExamClassIds(EXAM_ID)).thenReturn(classIds);

            Result<List<Long>> result = examController.getExamClasses(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals(3, result.getData().size());
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  getExamStudents() - 获取考试学生列表
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("获取考试学生列表 - getExamStudents()")
    class GetExamStudentsTests {

        @Test
        @DisplayName("获取考试学生列表 - 成功")
        void getExamStudents_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            UserResponse u1 = new UserResponse(10L, "student1", Role.STUDENT, "张三", "2024001", "z@test.com", null, null, 1);
            UserResponse u2 = new UserResponse(11L, "student2", Role.STUDENT, "李四", "2024002", "l@test.com", null, null, 1);
            when(examService.getExamStudents(teacherDetails, EXAM_ID)).thenReturn(List.of(u1, u2));

            Result<List<UserResponse>> result = examController.getExamStudents(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals(2, result.getData().size());
        }

        @Test
        @DisplayName("获取不存在考试的学生列表 - 抛出异常")
        void getExamStudents_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            when(examService.getExamStudents(teacherDetails, 999L)).thenThrow(new IllegalArgumentException("试卷不存在"));

            assertThrows(IllegalArgumentException.class, () -> examController.getExamStudents(999L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  reopen() - 重新开启考试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("重新开启考试 - reopen()")
    class ReopenTests {

        @Test
        @DisplayName("重新开启考试 - 成功")
        void reopen_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doNothing().when(examService).reopen(teacherDetails, EXAM_ID);

            Result<Void> result = examController.reopen(EXAM_ID);

            assertTrue(result.isSuccess());
            assertEquals("考试已重新开启", result.getMessage());
        }

        @Test
        @DisplayName("重新开启不存在的考试 - 抛出异常")
        void reopen_nonExisting_shouldThrow() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            doThrow(new IllegalArgumentException("试卷不存在")).when(examService).reopen(teacherDetails, 999L);

            assertThrows(IllegalArgumentException.class, () -> examController.reopen(999L));
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  listPaged() - 分页获取考试列表
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("分页获取考试列表 - listPaged()")
    class ListPagedTests {

        @Test
        @DisplayName("教师分页获取考试列表 - 成功")
        void listPaged_asTeacher_shouldSucceed() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            PageResult<Exam> pageResult = PageResult.ok(List.of(exam), 1, 1, 20);
            when(examService.listForActorPaged(teacherDetails, 1, 20, null, null)).thenReturn(pageResult);

            PageResult<ExamResponse> result = examController.listPaged(1, 20, null, null);

            assertTrue(result.isSuccess());
            assertEquals(1, result.getTotal());
            assertEquals(1, result.getRecords().size());
        }

        @Test
        @DisplayName("学生分页获取考试列表 - 包含完成状态")
        void listPaged_asStudent_shouldIncludeCompletedStatus() {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
            Exam exam = buildExam(EXAM_ID, TEACHER_ID);
            PageResult<Exam> pageResult = PageResult.ok(List.of(exam), 1, 1, 20);
            when(examService.listForActorPaged(studentDetails, 1, 20, null, null)).thenReturn(pageResult);

            ExamParticipant p = buildParticipant(EXAM_ID, STUDENT_ID, LocalDateTime.now());
            when(participantMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(p));

            PageResult<ExamResponse> result = examController.listPaged(1, 20, null, null);

            assertTrue(result.isSuccess());
            assertTrue(result.getRecords().get(0).completed());
        }
    }
}
