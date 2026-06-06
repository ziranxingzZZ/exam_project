package com.example.backend.controller;

import com.example.backend.TestDataBuilder;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.common.PageResult;
import com.example.backend.homework.*;
import com.example.backend.homework.dto.*;
import com.example.backend.mapper.HomeworkResultMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("作业控制器测试")
class HomeworkControllerTest {

    @Mock
    private HomeworkService homeworkService;

    @Mock
    private HomeworkResultMapper homeworkResultMapper;

    private ObjectMapper objectMapper;
    private HomeworkController controller;
    private MockMvc mockMvc;

    private ExamUserDetails teacher;
    private ExamUserDetails student;
    private ExamUserDetails admin;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        controller = new HomeworkController(homeworkService, homeworkResultMapper, objectMapper);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter(objectMapper);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .setMessageConverters(converter)
                .build();

        teacher = TestDataBuilder.buildUserDetails(1L, "teacher1", Role.TEACHER);
        student = TestDataBuilder.buildUserDetails(2L, "student1", Role.STUDENT);
        admin = TestDataBuilder.buildUserDetails(3L, "admin1", Role.SUPER_ADMIN);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setSecurityContext(ExamUserDetails user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities())
        );
    }

    private Homework buildHomework(Long id, Long createdBy) {
        Homework hw = new Homework();
        hw.setId(id);
        hw.setName("测试作业" + id);
        hw.setCourseId(100L);
        hw.setDescription("作业描述");
        hw.setStartAt(LocalDateTime.of(2026, 1, 1, 8, 0));
        hw.setEndAt(LocalDateTime.of(2026, 1, 8, 23, 59));
        hw.setTotalScore(100);
        hw.setMaxSubmitCount(-1);
        hw.setGradingMode("AUTO");
        hw.setAllowLateSubmit(0);
        hw.setLateSubmitPenalty(0);
        hw.setPublished(0);
        hw.setCreatedBy(createdBy);
        hw.setCreatedAt(LocalDateTime.of(2026, 1, 1, 8, 0));
        hw.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 8, 0));
        hw.setDeleted(0);
        return hw;
    }

    // ==================== 创建作业 ====================

    @Nested
    @DisplayName("创建作业")
    class CreateHomework {

        @Test
        @DisplayName("创建作业成功")
        void create_success() throws Exception {
            setSecurityContext(teacher);

            Homework homework = buildHomework(1L, 1L);
            when(homeworkService.create(any(ExamUserDetails.class), any(CreateHomeworkRequest.class)))
                    .thenReturn(homework);

            CreateHomeworkRequest request = new CreateHomeworkRequest(
                    "测试作业", 100L, "描述",
                    LocalDateTime.of(2026, 1, 1, 8, 0),
                    LocalDateTime.of(2026, 1, 8, 23, 59),
                    100, -1, "AUTO", false, 0
            );

            mockMvc.perform(post("/api/homework")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.name").value("测试作业1"))
                    .andExpect(jsonPath("$.data.courseId").value(100));

            verify(homeworkService).create(any(ExamUserDetails.class), any(CreateHomeworkRequest.class));
        }

        @Test
        @DisplayName("学生无权创建作业")
        void create_studentForbidden() throws Exception {
            setSecurityContext(student);

            when(homeworkService.create(any(ExamUserDetails.class), any(CreateHomeworkRequest.class)))
                    .thenThrow(new IllegalStateException("无权限"));

            CreateHomeworkRequest request = new CreateHomeworkRequest(
                    "测试作业", 100L, "描述",
                    LocalDateTime.of(2026, 1, 1, 8, 0),
                    LocalDateTime.of(2026, 1, 8, 23, 59),
                    100, -1, "AUTO", false, 0
            );

            mockMvc.perform(post("/api/homework")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value(400));
        }

        @Test
        @DisplayName("作业名称不能为空")
        void create_nameBlank() {
            Validator jakartaValidator = Validation.buildDefaultValidatorFactory().getValidator();

            CreateHomeworkRequest request = new CreateHomeworkRequest(
                    "", 100L, "描述",
                    LocalDateTime.of(2026, 1, 1, 8, 0),
                    LocalDateTime.of(2026, 1, 8, 23, 59),
                    100, -1, "AUTO", false, 0
            );

            Set<ConstraintViolation<CreateHomeworkRequest>> violations = jakartaValidator.validate(request);
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("name"));
        }

        @Test
        @DisplayName("开始时间和结束时间不能为空")
        void create_timeNull() {
            Validator jakartaValidator = Validation.buildDefaultValidatorFactory().getValidator();

            CreateHomeworkRequest request = new CreateHomeworkRequest(
                    "测试作业", 100L, "描述",
                    null, null,
                    100, -1, "AUTO", false, 0
            );

            Set<ConstraintViolation<CreateHomeworkRequest>> violations = jakartaValidator.validate(request);
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("startAt"));
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("endAt"));
        }
    }

    // ==================== 更新作业 ====================

    @Nested
    @DisplayName("更新作业")
    class UpdateHomework {

        @Test
        @DisplayName("更新作业成功")
        void update_success() throws Exception {
            setSecurityContext(teacher);

            Homework homework = buildHomework(1L, 1L);
            homework.setName("更新后的作业");
            when(homeworkService.update(any(ExamUserDetails.class), eq(1L), any(UpdateHomeworkRequest.class)))
                    .thenReturn(homework);

            UpdateHomeworkRequest request = new UpdateHomeworkRequest(
                    "更新后的作业", 100L, "新描述",
                    LocalDateTime.of(2026, 1, 1, 8, 0),
                    LocalDateTime.of(2026, 1, 8, 23, 59),
                    100, -1, "AUTO", false, 0
            );

            mockMvc.perform(put("/api/homework/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.name").value("更新后的作业"));

            verify(homeworkService).update(any(ExamUserDetails.class), eq(1L), any(UpdateHomeworkRequest.class));
        }

        @Test
        @DisplayName("作业不存在时更新失败")
        void update_notFound() throws Exception {
            setSecurityContext(teacher);

            when(homeworkService.update(any(ExamUserDetails.class), eq(999L), any(UpdateHomeworkRequest.class)))
                    .thenThrow(new IllegalArgumentException("作业不存在"));

            UpdateHomeworkRequest request = new UpdateHomeworkRequest(
                    "更新后的作业", 100L, "新描述",
                    LocalDateTime.of(2026, 1, 1, 8, 0),
                    LocalDateTime.of(2026, 1, 8, 23, 59),
                    100, -1, "AUTO", false, 0
            );

            mockMvc.perform(put("/api/homework/999")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value("作业不存在"));
        }

        @Test
        @DisplayName("非创建者无权更新作业")
        void update_notCreator() throws Exception {
            setSecurityContext(teacher);

            when(homeworkService.update(any(ExamUserDetails.class), eq(1L), any(UpdateHomeworkRequest.class)))
                    .thenThrow(new IllegalStateException("仅创建者可管理"));

            UpdateHomeworkRequest request = new UpdateHomeworkRequest(
                    "更新后的作业", 100L, "新描述",
                    LocalDateTime.of(2026, 1, 1, 8, 0),
                    LocalDateTime.of(2026, 1, 8, 23, 59),
                    100, -1, "AUTO", false, 0
            );

            mockMvc.perform(put("/api/homework/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value("仅创建者可管理"));
        }
    }

    // ==================== 删除作业 ====================

    @Nested
    @DisplayName("删除作业")
    class DeleteHomework {

        @Test
        @DisplayName("删除作业成功")
        void delete_success() throws Exception {
            setSecurityContext(teacher);

            doNothing().when(homeworkService).delete(any(ExamUserDetails.class), eq(1L));

            mockMvc.perform(delete("/api/homework/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            verify(homeworkService).delete(any(ExamUserDetails.class), eq(1L));
        }

        @Test
        @DisplayName("作业不存在时删除失败")
        void delete_notFound() throws Exception {
            setSecurityContext(teacher);

            doThrow(new IllegalArgumentException("作业不存在"))
                    .when(homeworkService).delete(any(ExamUserDetails.class), eq(999L));

            mockMvc.perform(delete("/api/homework/999"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value("作业不存在"));
        }
    }

    // ==================== 获取作业列表 ====================

    @Nested
    @DisplayName("获取作业列表")
    class ListHomework {

        @Test
        @DisplayName("教师获取作业列表成功")
        void list_teacherSuccess() throws Exception {
            setSecurityContext(teacher);

            Homework hw1 = buildHomework(1L, 1L);
            Homework hw2 = buildHomework(2L, 1L);
            when(homeworkService.listForActor(any(ExamUserDetails.class)))
                    .thenReturn(List.of(hw1, hw2));

            mockMvc.perform(get("/api/homework"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.length()").value(2));

            verify(homeworkService).listForActor(any(ExamUserDetails.class));
        }

        @Test
        @DisplayName("学生获取作业列表成功")
        void list_studentSuccess() throws Exception {
            setSecurityContext(student);

            Homework hw1 = buildHomework(1L, 1L);
            hw1.setPublished(1);
            when(homeworkService.listForActor(any(ExamUserDetails.class)))
                    .thenReturn(List.of(hw1));

            mockMvc.perform(get("/api/homework"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.length()").value(1));

            verify(homeworkService).listForActor(any(ExamUserDetails.class));
        }
    }

    // ==================== 分页获取作业 ====================

    @Nested
    @DisplayName("分页获取作业")
    class ListPagedHomework {

        @Test
        @DisplayName("分页获取作业成功")
        void listPaged_success() throws Exception {
            setSecurityContext(teacher);

            Homework hw1 = buildHomework(1L, 1L);
            PageResult<Homework> pageResult = PageResult.ok(List.of(hw1), 1, 1, 20);
            when(homeworkService.listForActorPaged(any(ExamUserDetails.class), eq(1L), eq(20L), isNull(), isNull()))
                    .thenReturn(pageResult);

            mockMvc.perform(get("/api/homework/page")
                            .param("page", "1")
                            .param("size", "20"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.records.length()").value(1))
                    .andExpect(jsonPath("$.total").value(1));

            verify(homeworkService).listForActorPaged(any(ExamUserDetails.class), eq(1L), eq(20L), isNull(), isNull());
        }
    }

    // ==================== 获取作业详情 ====================

    @Nested
    @DisplayName("获取作业详情")
    class GetHomework {

        @Test
        @DisplayName("获取作业详情成功")
        void get_success() throws Exception {
            setSecurityContext(teacher);

            Homework homework = buildHomework(1L, 1L);
            when(homeworkService.getByIdOrThrow(1L)).thenReturn(homework);

            mockMvc.perform(get("/api/homework/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.id").value(1))
                    .andExpect(jsonPath("$.data.name").value("测试作业1"));

            verify(homeworkService).getByIdOrThrow(1L);
        }

        @Test
        @DisplayName("作业不存在时获取详情失败")
        void get_notFound() throws Exception {
            setSecurityContext(teacher);

            when(homeworkService.getByIdOrThrow(999L))
                    .thenThrow(new IllegalArgumentException("作业不存在"));

            mockMvc.perform(get("/api/homework/999"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value("作业不存在"));
        }
    }

    // ==================== 发布作业 ====================

    @Nested
    @DisplayName("发布作业")
    class PublishHomework {

        @Test
        @DisplayName("发布作业成功")
        void publish_success() throws Exception {
            setSecurityContext(teacher);

            doNothing().when(homeworkService).publish(any(ExamUserDetails.class), eq(1L));

            mockMvc.perform(post("/api/homework/1/publish"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            verify(homeworkService).publish(any(ExamUserDetails.class), eq(1L));
        }

        @Test
        @DisplayName("学生无权发布作业")
        void publish_studentForbidden() throws Exception {
            setSecurityContext(student);

            doThrow(new IllegalStateException("无权限"))
                    .when(homeworkService).publish(any(ExamUserDetails.class), eq(1L));

            mockMvc.perform(post("/api/homework/1/publish"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value(400));
        }
    }

    // ==================== 提交作业 ====================

    @Nested
    @DisplayName("提交作业")
    class SubmitHomework {

        @Test
        @DisplayName("提交作业成功")
        void submit_success() throws Exception {
            setSecurityContext(student);

            HomeworkSubmission submission = new HomeworkSubmission();
            submission.setId(10L);
            submission.setHomeworkId(1L);
            submission.setStudentId(2L);
            submission.setQuestionId(100L);
            submission.setStatus("AC");
            submission.setScore(10);
            submission.setSubmitCount(1);
            submission.setCreatedAt(LocalDateTime.now());
            submission.setDetailJson("{\"type\":\"SINGLE_CHOICE\",\"passed\":true}");

            when(homeworkService.submitAnswer(any(ExamUserDetails.class), eq(1L), any(HomeworkSubmitRequest.class)))
                    .thenReturn(submission);

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(100L, null, null, "A");

            mockMvc.perform(post("/api/homework/1/submit")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.status").value("AC"));

            verify(homeworkService).submitAnswer(any(ExamUserDetails.class), eq(1L), any(HomeworkSubmitRequest.class));
        }

        @Test
        @DisplayName("教师不能提交作业")
        void submit_teacherForbidden() throws Exception {
            setSecurityContext(teacher);

            when(homeworkService.submitAnswer(any(ExamUserDetails.class), eq(1L), any(HomeworkSubmitRequest.class)))
                    .thenThrow(new IllegalStateException("仅学生可提交作业"));

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(100L, null, null, "A");

            mockMvc.perform(post("/api/homework/1/submit")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value("仅学生可提交作业"));
        }

        @Test
        @DisplayName("题目ID不能为空")
        void submit_questionIdNull() {
            Validator jakartaValidator = Validation.buildDefaultValidatorFactory().getValidator();

            HomeworkSubmitRequest request = new HomeworkSubmitRequest(null, null, null, "A");

            Set<ConstraintViolation<HomeworkSubmitRequest>> violations = jakartaValidator.validate(request);
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("questionId"));
        }
    }

    // ==================== 完成作业 ====================

    @Nested
    @DisplayName("完成作业")
    class FinishHomework {

        @Test
        @DisplayName("完成作业成功")
        void finish_success() throws Exception {
            setSecurityContext(student);

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(1L);
            result.setStudentId(2L);
            result.setTotalScore(85);
            result.setAutoScore(85);
            result.setManualScore(0);
            result.setDetailJson("[{\"questionId\":100,\"earnedScore\":85}]");
            result.setSubmitCount(5);
            result.setSubmittedAt(LocalDateTime.now());

            when(homeworkService.finishHomework(any(ExamUserDetails.class), eq(1L)))
                    .thenReturn(result);

            mockMvc.perform(post("/api/homework/1/finish"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.totalScore").value(85));

            verify(homeworkService).finishHomework(any(ExamUserDetails.class), eq(1L));
        }
    }

    // ==================== 获取我的结果 ====================

    @Nested
    @DisplayName("获取我的结果")
    class GetMyResult {

        @Test
        @DisplayName("获取结果成功")
        void getMyResult_success() throws Exception {
            setSecurityContext(student);

            HomeworkResult result = new HomeworkResult();
            result.setId(1L);
            result.setHomeworkId(1L);
            result.setStudentId(2L);
            result.setTotalScore(90);
            result.setAutoScore(90);
            result.setManualScore(0);
            result.setDetailJson("[{\"questionId\":100}]");
            result.setSubmitCount(3);
            result.setSubmittedAt(LocalDateTime.now());

            when(homeworkService.getMyResult(any(ExamUserDetails.class), eq(1L)))
                    .thenReturn(result);

            mockMvc.perform(get("/api/homework/1/my-result"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.totalScore").value(90));
        }

        @Test
        @DisplayName("结果不存在时返回空数据")
        void getMyResult_notFound() throws Exception {
            setSecurityContext(student);

            when(homeworkService.getMyResult(any(ExamUserDetails.class), eq(1L)))
                    .thenReturn(null);

            mockMvc.perform(get("/api/homework/1/my-result"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data").isEmpty());
        }
    }

    // ==================== 手动批改 ====================

    @Nested
    @DisplayName("手动批改")
    class ManualGrade {

        @Test
        @DisplayName("手动批改成功")
        void manualGrade_success() throws Exception {
            setSecurityContext(teacher);

            doNothing().when(homeworkService).manualGrade(any(ExamUserDetails.class), eq(10L), any(ManualGradeRequest.class));

            ManualGradeRequest request = new ManualGradeRequest(10L, 8, "做得不错");

            mockMvc.perform(post("/api/homework/submissions/10/grade")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            verify(homeworkService).manualGrade(any(ExamUserDetails.class), eq(10L), any(ManualGradeRequest.class));
        }

        @Test
        @DisplayName("学生无权批改作业")
        void manualGrade_studentForbidden() throws Exception {
            setSecurityContext(student);

            doThrow(new IllegalStateException("无权限"))
                    .when(homeworkService).manualGrade(any(ExamUserDetails.class), eq(10L), any(ManualGradeRequest.class));

            ManualGradeRequest request = new ManualGradeRequest(10L, 8, "做得不错");

            mockMvc.perform(post("/api/homework/submissions/10/grade")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message").value("无权限"));
        }
    }

    // ==================== 催交作业 ====================

    @Nested
    @DisplayName("催交作业")
    class UrgeHomework {

        @Test
        @DisplayName("催交作业成功")
        void urge_success() throws Exception {
            setSecurityContext(teacher);

            when(homeworkService.urgeHomework(any(ExamUserDetails.class), eq(1L), isNull()))
                    .thenReturn(3);

            mockMvc.perform(post("/api/homework/1/urge")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.urgedCount").value(3));

            verify(homeworkService).urgeHomework(any(ExamUserDetails.class), eq(1L), isNull());
        }
    }

    // ==================== 获取作业统计 ====================

    @Nested
    @DisplayName("获取作业统计")
    class GetHomeworkStats {

        @Test
        @DisplayName("获取作业统计成功")
        void getStats_success() throws Exception {
            setSecurityContext(teacher);

            Map<String, Object> stats = Map.of(
                    "homeworkId", 1L,
                    "homeworkName", "测试作业",
                    "totalStudents", 30,
                    "submittedCount", 25,
                    "unsubmittedCount", 5,
                    "avgScore", "85.0",
                    "maxScore", 100,
                    "minScore", 60
            );

            when(homeworkService.getHomeworkStats(any(ExamUserDetails.class), eq(1L)))
                    .thenReturn(stats);

            mockMvc.perform(get("/api/homework/1/stats"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.homeworkId").value(1))
                    .andExpect(jsonPath("$.data.totalStudents").value(30))
                    .andExpect(jsonPath("$.data.submittedCount").value(25));

            verify(homeworkService).getHomeworkStats(any(ExamUserDetails.class), eq(1L));
        }
    }

    // ==================== 设置作业题目 ====================

    @Nested
    @DisplayName("设置作业题目")
    class SetHomeworkQuestions {

        @Test
        @DisplayName("设置作业题目成功")
        void setQuestions_success() throws Exception {
            setSecurityContext(teacher);

            doNothing().when(homeworkService).setHomeworkQuestions(any(ExamUserDetails.class), eq(1L), any(SetHomeworkQuestionsRequest.class));

            SetHomeworkQuestionsRequest request = new SetHomeworkQuestionsRequest(
                    List.of(new HomeworkQuestionItemRequest(100L, 50, 0))
            );

            mockMvc.perform(post("/api/homework/1/questions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            verify(homeworkService).setHomeworkQuestions(any(ExamUserDetails.class), eq(1L), any(SetHomeworkQuestionsRequest.class));
        }
    }

    // ==================== 获取作业题目 ====================

    @Nested
    @DisplayName("获取作业题目")
    class GetHomeworkQuestions {

        @Test
        @DisplayName("获取作业题目成功")
        void getQuestions_success() throws Exception {
            setSecurityContext(student);

            HomeworkQuestion hq = new HomeworkQuestion();
            hq.setId(1L);
            hq.setHomeworkId(1L);
            hq.setQuestionId(100L);
            hq.setScore(50);
            hq.setOrderIndex(0);

            when(homeworkService.listHomeworkQuestions(1L)).thenReturn(List.of(hq));

            mockMvc.perform(get("/api/homework/1/questions"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].questionId").value(100));

            verify(homeworkService).listHomeworkQuestions(1L);
        }
    }

    // ==================== 取消发布作业 ====================

    @Nested
    @DisplayName("取消发布作业")
    class UnpublishHomework {

        @Test
        @DisplayName("取消发布作业成功")
        void unpublish_success() throws Exception {
            setSecurityContext(teacher);

            doNothing().when(homeworkService).unpublish(any(ExamUserDetails.class), eq(1L));

            mockMvc.perform(post("/api/homework/1/unpublish"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            verify(homeworkService).unpublish(any(ExamUserDetails.class), eq(1L));
        }
    }

    // ==================== 获取未提交学生 ====================

    @Nested
    @DisplayName("获取未提交学生")
    class GetUnsubmittedStudents {

        @Test
        @DisplayName("获取未提交学生成功")
        void getUnsubmitted_success() throws Exception {
            setSecurityContext(teacher);

            List<Map<String, Object>> unsubmitted = List.of(
                    Map.of("studentId", 10L, "username", "stu1", "realName", "学生一")
            );

            when(homeworkService.getUnsubmittedStudents(any(ExamUserDetails.class), eq(1L)))
                    .thenReturn(unsubmitted);

            mockMvc.perform(get("/api/homework/1/unsubmitted-students"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.length()").value(1));

            verify(homeworkService).getUnsubmittedStudents(any(ExamUserDetails.class), eq(1L));
        }
    }
}
