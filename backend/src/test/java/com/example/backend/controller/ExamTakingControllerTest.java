package com.example.backend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.exam.AntiCheatService;
import com.example.backend.exam.ExamIncident;
import com.example.backend.exam.ExamTakingService;
import com.example.backend.exam.dto.*;
import com.example.backend.mapper.ExamIncidentMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("考试作答控制器测试")
class ExamTakingControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ExamTakingService examTakingService;

    @Mock
    private AntiCheatService antiCheatService;

    @Mock
    private ExamIncidentMapper incidentMapper;

    @InjectMocks
    private ExamTakingController controller;

    private ExamUserDetails studentDetails;
    private ExamUserDetails teacherDetails;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        studentDetails = new ExamUserDetails(1L, "student1", "hash", Role.STUDENT, 1, null, List.of());
        teacherDetails = new ExamUserDetails(2L, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
    }

    // ========== 进入考试 ==========

    @Nested
    @DisplayName("进入考试 - POST /api/exams/{examId}/enter")
    class EnterExam {

        @Test
        @DisplayName("成功进入考试并获取试卷")
        void enter_success() throws Exception {
            ExamPaperResponse paper = new ExamPaperResponse(
                    new ExamResponse(1L, "Java考试", null, null, null, 60, 100,
                            true, true, true, null, null, null, 1L, false, true, 3, true, 30, null),
                    LocalDateTime.now(), LocalDateTime.now().plusMinutes(60), null, List.of()
            );
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.enterAndGetPaper(eq(studentDetails), eq(1L), any(HttpServletRequest.class))).thenReturn(paper);

                mockMvc.perform(post("/api/exams/1/enter"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.exam.id").value(1))
                        .andExpect(jsonPath("$.data.exam.name").value("Java考试"));
            }
        }

        @Test
        @DisplayName("教师角色无权进入考试")
        void enter_teacherRejected() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherDetails);
                when(examTakingService.enterAndGetPaper(eq(teacherDetails), eq(1L), any(HttpServletRequest.class)))
                        .thenThrow(new IllegalStateException("Student role required"));

                mockMvc.perform(post("/api/exams/1/enter"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false))
                        .andExpect(jsonPath("$.code").value(400));
            }
        }

        @Test
        @DisplayName("考试不存在时返回错误")
        void enter_examNotFound() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.enterAndGetPaper(eq(studentDetails), eq(999L), any(HttpServletRequest.class)))
                        .thenThrow(new IllegalStateException("Exam not found"));

                mockMvc.perform(post("/api/exams/999/enter"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false))
                        .andExpect(jsonPath("$.message").value("Exam not found"));
            }
        }

        @Test
        @DisplayName("考试未开始时拒绝进入")
        void enter_examNotStarted() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.enterAndGetPaper(eq(studentDetails), eq(1L), any(HttpServletRequest.class)))
                        .thenThrow(new IllegalStateException("Exam has not started yet"));

                mockMvc.perform(post("/api/exams/1/enter"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false));
            }
        }
    }

    // ========== 草稿列表 ==========

    @Nested
    @DisplayName("获取草稿列表 - GET /api/exams/{examId}/drafts")
    class ListDrafts {

        @Test
        @DisplayName("成功获取草稿列表")
        void drafts_success() throws Exception {
            Map<Long, String> draftMap = Map.of(10L, "int a = 1;", 20L, "String s = \"hello\";");
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.listDrafts(studentDetails, 1L)).thenReturn(draftMap);

                mockMvc.perform(get("/api/exams/1/drafts"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.10").value("int a = 1;"))
                        .andExpect(jsonPath("$.data.20").value("String s = \"hello\";"));
            }
        }

        @Test
        @DisplayName("未授权学生获取草稿列表失败")
        void drafts_notAuthorized() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.listDrafts(studentDetails, 1L))
                        .thenThrow(new IllegalStateException("Not authorized to take this exam"));

                mockMvc.perform(get("/api/exams/1/drafts"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false));
            }
        }
    }

    // ========== 获取单题草稿 ==========

    @Nested
    @DisplayName("获取单题草稿 - GET /api/exams/{examId}/drafts/{questionId}")
    class GetDraft {

        @Test
        @DisplayName("成功获取单题草稿")
        void getDraft_success() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.getDraft(studentDetails, 1L, 10L)).thenReturn("public class Main {}");

                mockMvc.perform(get("/api/exams/1/drafts/10"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data").value("public class Main {}"));
            }
        }

        @Test
        @DisplayName("草稿不存在时返回空字符串")
        void getDraft_emptyWhenNotExists() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.getDraft(studentDetails, 1L, 99L)).thenReturn("");

                mockMvc.perform(get("/api/exams/1/drafts/99"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data").value(""));
            }
        }
    }

    // ========== 保存草稿 ==========

    @Nested
    @DisplayName("保存草稿 - PUT /api/exams/{examId}/drafts/{questionId}")
    class SaveDraft {

        @Test
        @DisplayName("成功保存草稿")
        void saveDraft_success() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                doNothing().when(examTakingService).saveDraft(eq(studentDetails), eq(1L), eq(10L), any(SaveDraftRequest.class));

                mockMvc.perform(put("/api/exams/1/drafts/10")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"content\":\"int x = 5;\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true));
            }
        }

        @Test
        @DisplayName("考试暂停时无法保存草稿")
        void saveDraft_examPaused() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                doThrow(new IllegalStateException("考试已暂停，无法保存草稿"))
                        .when(examTakingService).saveDraft(eq(studentDetails), eq(1L), eq(10L), any(SaveDraftRequest.class));

                mockMvc.perform(put("/api/exams/1/drafts/10")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"content\":\"int x = 5;\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false))
                        .andExpect(jsonPath("$.message").value("考试已暂停，无法保存草稿"));
            }
        }
    }

    // ========== 运行代码 ==========

    @Nested
    @DisplayName("运行代码 - POST /api/exams/{examId}/run")
    class RunCode {

        @Test
        @DisplayName("成功运行代码并返回结果")
        void run_success() throws Exception {
            Object runResult = Map.of("status", "Accepted", "passedCount", 3, "totalCount", 3);
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.runPublicCases(eq(studentDetails), eq(1L), any(ExamRunRequest.class))).thenReturn(runResult);

                mockMvc.perform(post("/api/exams/1/run")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"questionId\":10,\"languageId\":71,\"sourceCode\":\"print('hello')\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.status").value("Accepted"));
            }
        }

        @Test
        @DisplayName("缺少必填字段时校验失败")
        void run_validationError() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                mockMvc.perform(post("/api/exams/1/run")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"questionId\":10}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false));
            }
        }

        @Test
        @DisplayName("考试未进行中无法运行代码")
        void run_examNotInProgress() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.runPublicCases(eq(studentDetails), eq(1L), any(ExamRunRequest.class)))
                        .thenThrow(new IllegalStateException("Exam not started"));

                mockMvc.perform(post("/api/exams/1/run")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"questionId\":10,\"languageId\":71,\"sourceCode\":\"code\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false));
            }
        }
    }

    // ========== 提交答案 ==========

    @Nested
    @DisplayName("提交答案 - POST /api/exams/{examId}/submit")
    class SubmitAnswer {

        @Test
        @DisplayName("成功提交选择题答案")
        void submit_choiceSuccess() throws Exception {
            ExamSubmissionResponse response = new ExamSubmissionResponse(
                    100L, 10L, "AC", 10, LocalDateTime.now(), Map.of("passed", true));
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.submitAnswer(eq(studentDetails), eq(1L), any(ExamSubmitRequest.class))).thenReturn(response);

                mockMvc.perform(post("/api/exams/1/submit")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"questionId\":10,\"selectedOption\":\"A\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.status").value("AC"))
                        .andExpect(jsonPath("$.data.score").value(10));
            }
        }

        @Test
        @DisplayName("questionId为空时校验失败")
        void submit_validationError() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                mockMvc.perform(post("/api/exams/1/submit")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"selectedOption\":\"A\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false));
            }
        }

        @Test
        @DisplayName("考试已结束无法提交")
        void submit_examEnded() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.submitAnswer(eq(studentDetails), eq(1L), any(ExamSubmitRequest.class)))
                        .thenThrow(new IllegalStateException("Exam has ended"));

                mockMvc.perform(post("/api/exams/1/submit")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"questionId\":10,\"selectedOption\":\"A\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false));
            }
        }
    }

    // ========== 提交记录列表 ==========

    @Nested
    @DisplayName("获取提交记录 - GET /api/exams/{examId}/submissions")
    class ListSubmissions {

        @Test
        @DisplayName("成功获取提交记录列表")
        void submissions_success() throws Exception {
            List<ExamSubmissionResponse> list = List.of(
                    new ExamSubmissionResponse(100L, 10L, "AC", 10, LocalDateTime.now(), Map.of("passed", true)),
                    new ExamSubmissionResponse(101L, 20L, "WA", 0, LocalDateTime.now(), Map.of("passed", false))
            );
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.listMySubmissions(studentDetails, 1L)).thenReturn(list);

                mockMvc.perform(get("/api/exams/1/submissions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.length()").value(2));
            }
        }

        @Test
        @DisplayName("未授权学生无法查看提交记录")
        void submissions_notAuthorized() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.listMySubmissions(studentDetails, 1L))
                        .thenThrow(new IllegalStateException("Not authorized to take this exam"));

                mockMvc.perform(get("/api/exams/1/submissions"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false));
            }
        }
    }

    // ========== 完成考试 ==========

    @Nested
    @DisplayName("完成考试 - POST /api/exams/{examId}/finish")
    class FinishExam {

        @Test
        @DisplayName("成功完成考试并获取成绩")
        void finish_success() throws Exception {
            ExamResultResponse result = new ExamResultResponse(1L, 1L, 85, null, 85, List.of());
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.finishAndGetResult(studentDetails, 1L)).thenReturn(result);

                mockMvc.perform(post("/api/exams/1/finish"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.totalScore").value(85))
                        .andExpect(jsonPath("$.data.finalScore").value(85));
            }
        }

        @Test
        @DisplayName("重复完成考试被拒绝")
        void finish_alreadyFinished() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.finishAndGetResult(studentDetails, 1L))
                        .thenThrow(new IllegalStateException("考试已提交，请勿重复操作"));

                mockMvc.perform(post("/api/exams/1/finish"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false))
                        .andExpect(jsonPath("$.message").value("考试已提交，请勿重复操作"));
            }
        }
    }

    // ========== 查看成绩 ==========

    @Nested
    @DisplayName("查看考试成绩 - GET /api/exams/{examId}/result")
    class GetResult {

        @Test
        @DisplayName("成功获取考试成绩")
        void getResult_success() throws Exception {
            ExamResultResponse result = new ExamResultResponse(1L, 1L, 90, 5, 90, Map.of());
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.getMyResult(studentDetails, 1L)).thenReturn(result);

                mockMvc.perform(get("/api/exams/1/result"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.totalScore").value(90));
            }
        }

        @Test
        @DisplayName("考试未完成时成绩为null")
        void getResult_notFinished() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(examTakingService.getMyResult(studentDetails, 1L)).thenReturn(null);

                mockMvc.perform(get("/api/exams/1/result"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data").isEmpty());
            }
        }
    }

    // ========== 上报违规 ==========

    @Nested
    @DisplayName("上报违规 - POST /api/exams/report-violation")
    class ReportViolation {

        @Test
        @DisplayName("成功上报违规行为")
        void reportViolation_success() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                doNothing().when(antiCheatService).recordViolation(eq(studentDetails), eq(1L), eq("SWITCH_TAB"), any(), anyLong(), any(HttpServletRequest.class));

                mockMvc.perform(post("/api/exams/report-violation")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"examId\":1,\"violationType\":\"SWITCH_TAB\",\"detail\":\"切换标签页\",\"timestamp\":1700000000000}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true));
            }
        }

        @Test
        @DisplayName("缺少必填字段时校验失败")
        void reportViolation_validationError() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);

                mockMvc.perform(post("/api/exams/report-violation")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"detail\":\"some detail\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(false));
            }
        }
    }

    // ========== 获取违规记录 ==========

    @Nested
    @DisplayName("获取违规记录 - GET /api/exams/{examId}/incidents")
    class GetIncidents {

        @Test
        @DisplayName("成功获取违规记录列表")
        void incidents_success() throws Exception {
            ExamIncident incident = new ExamIncident();
            incident.setId(1L);
            incident.setExamId(1L);
            incident.setStudentId(1L);
            incident.setType("SWITCH_TAB");
            incident.setDescription("切换标签页");
            incident.setCreatedAt(LocalDateTime.now());

            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(incident));

                mockMvc.perform(get("/api/exams/1/incidents"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.length()").value(1))
                        .andExpect(jsonPath("$.data[0].type").value("SWITCH_TAB"));
            }
        }

        @Test
        @DisplayName("无违规记录时返回空列表")
        void incidents_emptyList() throws Exception {
            try (MockedStatic<SecurityUtil> mocked = mockStatic(SecurityUtil.class)) {
                mocked.when(SecurityUtil::currentUserOrThrow).thenReturn(studentDetails);
                when(incidentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

                mockMvc.perform(get("/api/exams/1/incidents"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.length()").value(0));
            }
        }
    }
}
