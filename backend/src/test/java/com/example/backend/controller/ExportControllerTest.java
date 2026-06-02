package com.example.backend.controller;

import com.example.backend.export.AnalyticsReportExportService;
import com.example.backend.export.ExportService;
import com.example.backend.export.PdfExportService;
import com.example.backend.export.WordExportService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.example.backend.user.Role;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExportController 单元测试")
class ExportControllerTest {

    @Mock
    private ExportService exportService;

    @Mock
    private PdfExportService pdfExportService;

    @Mock
    private WordExportService wordExportService;

    @Mock
    private AnalyticsReportExportService analyticsReportExportService;

    @InjectMocks
    private ExportController exportController;

    private MockedStatic<SecurityUtil> securityUtilMock;

    private ExamUserDetails teacherUser;
    private ExamUserDetails adminUser;
    private ExamUserDetails studentUser;

    @Mock
    private HttpServletResponse response;

    @BeforeEach
    void setUp() {
        securityUtilMock = mockStatic(SecurityUtil.class);
        teacherUser = new ExamUserDetails(1L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        adminUser = new ExamUserDetails(2L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        studentUser = new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());
    }

    @AfterEach
    void tearDown() {
        securityUtilMock.close();
    }

    // ==================== 导出考试成绩Excel ====================

    @Nested
    @DisplayName("导出考试成绩Excel接口")
    class ExportExamResults {

        @Test
        @DisplayName("教师导出考试成绩 - 成功")
        void exportExamResults_asTeacher_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(exportService).exportExamResults(teacherUser, 1L, response);

            exportController.exportExamResults(1L, response);

            verify(exportService).exportExamResults(teacherUser, 1L, response);
        }

        @Test
        @DisplayName("管理员导出考试成绩 - 成功")
        void exportExamResults_asAdmin_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(adminUser);
            doNothing().when(exportService).exportExamResults(adminUser, 1L, response);

            exportController.exportExamResults(1L, response);

            verify(exportService).exportExamResults(adminUser, 1L, response);
        }

        @Test
        @DisplayName("导出不存在考试的成绩 - 抛出异常")
        void exportExamResults_notFound_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalArgumentException("考试不存在"))
                    .when(exportService).exportExamResults(teacherUser, 999L, response);

            assertThatThrownBy(() -> exportController.exportExamResults(999L, response))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("考试不存在");
        }

        @Test
        @DisplayName("学生导出考试成绩 - 权限不足抛异常")
        void exportExamResults_asStudent_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doThrow(new IllegalStateException("无权限"))
                    .when(exportService).exportExamResults(studentUser, 1L, response);

            assertThatThrownBy(() -> exportController.exportExamResults(1L, response))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("无权限");
        }
    }

    // ==================== 导出作业成绩Excel ====================

    @Nested
    @DisplayName("导出作业成绩Excel接口")
    class ExportHomeworkResults {

        @Test
        @DisplayName("教师导出作业成绩 - 成功")
        void exportHomeworkResults_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(exportService).exportHomeworkResults(teacherUser, 1L, response);

            exportController.exportHomeworkResults(1L, response);

            verify(exportService).exportHomeworkResults(teacherUser, 1L, response);
        }

        @Test
        @DisplayName("导出不存在作业的成绩 - 抛出异常")
        void exportHomeworkResults_notFound_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalArgumentException("作业不存在"))
                    .when(exportService).exportHomeworkResults(teacherUser, 999L, response);

            assertThatThrownBy(() -> exportController.exportHomeworkResults(999L, response))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("作业不存在");
        }
    }

    // ==================== 导出考试成绩PDF ====================

    @Nested
    @DisplayName("导出考试成绩PDF接口")
    class ExportExamResultsPdf {

        @Test
        @DisplayName("教师导出考试成绩PDF - 成功")
        void exportExamResultsPdf_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(pdfExportService).exportExamResultsPdf(teacherUser, 1L, response);

            exportController.exportExamResultsPdf(1L, response);

            verify(pdfExportService).exportExamResultsPdf(teacherUser, 1L, response);
        }

        @Test
        @DisplayName("导出不存在考试PDF - 抛出异常")
        void exportExamResultsPdf_notFound_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalArgumentException("考试不存在"))
                    .when(pdfExportService).exportExamResultsPdf(teacherUser, 999L, response);

            assertThatThrownBy(() -> exportController.exportExamResultsPdf(999L, response))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("考试不存在");
        }
    }

    // ==================== 导出作业成绩PDF ====================

    @Nested
    @DisplayName("导出作业成绩PDF接口")
    class ExportHomeworkResultsPdf {

        @Test
        @DisplayName("教师导出作业成绩PDF - 成功")
        void exportHomeworkResultsPdf_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(pdfExportService).exportHomeworkResultsPdf(teacherUser, 1L, response);

            exportController.exportHomeworkResultsPdf(1L, response);

            verify(pdfExportService).exportHomeworkResultsPdf(teacherUser, 1L, response);
        }
    }

    // ==================== 导出考试成绩Word ====================

    @Nested
    @DisplayName("导出考试成绩Word接口")
    class ExportExamResultsWord {

        @Test
        @DisplayName("教师导出考试成绩Word - 成功")
        void exportExamResultsWord_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(wordExportService).exportExamResultsWord(teacherUser, 1L, response);

            exportController.exportExamResultsWord(1L, response);

            verify(wordExportService).exportExamResultsWord(teacherUser, 1L, response);
        }

        @Test
        @DisplayName("导出不存在考试Word - 抛出异常")
        void exportExamResultsWord_notFound_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalArgumentException("考试不存在"))
                    .when(wordExportService).exportExamResultsWord(teacherUser, 999L, response);

            assertThatThrownBy(() -> exportController.exportExamResultsWord(999L, response))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("考试不存在");
        }
    }

    // ==================== 导出作业成绩Word ====================

    @Nested
    @DisplayName("导出作业成绩Word接口")
    class ExportHomeworkResultsWord {

        @Test
        @DisplayName("教师导出作业成绩Word - 成功")
        void exportHomeworkResultsWord_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(wordExportService).exportHomeworkResultsWord(teacherUser, 1L, response);

            exportController.exportHomeworkResultsWord(1L, response);

            verify(wordExportService).exportHomeworkResultsWord(teacherUser, 1L, response);
        }
    }

    // ==================== 导出题库 ====================

    @Nested
    @DisplayName("导出题库接口")
    class ExportQuestions {

        @Test
        @DisplayName("教师导出全部题库 - 成功")
        void exportQuestions_all_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(exportService).exportQuestions(teacherUser, null, response);

            exportController.exportQuestions(null, response);

            verify(exportService).exportQuestions(teacherUser, null, response);
        }

        @Test
        @DisplayName("教师按课程导出题库 - 成功")
        void exportQuestions_byCourse_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(exportService).exportQuestions(teacherUser, 10L, response);

            exportController.exportQuestions(10L, response);

            verify(exportService).exportQuestions(teacherUser, 10L, response);
        }

        @Test
        @DisplayName("学生导出题库 - 权限不足抛异常")
        void exportQuestions_asStudent_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(studentUser);
            doThrow(new IllegalStateException("无权限"))
                    .when(exportService).exportQuestions(studentUser, null, response);

            assertThatThrownBy(() -> exportController.exportQuestions(null, response))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("无权限");
        }
    }

    // ==================== 导出考试记录 ====================

    @Nested
    @DisplayName("导出考试记录接口")
    class ExportExamRecords {

        @Test
        @DisplayName("教师导出考试记录 - 成功")
        void exportExamRecords_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(exportService).exportExamRecords(teacherUser, 1L, response);

            exportController.exportExamRecords(1L, response);

            verify(exportService).exportExamRecords(teacherUser, 1L, response);
        }

        @Test
        @DisplayName("导出不存在考试的记录 - 抛出异常")
        void exportExamRecords_notFound_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalArgumentException("考试不存在"))
                    .when(exportService).exportExamRecords(teacherUser, 999L, response);

            assertThatThrownBy(() -> exportController.exportExamRecords(999L, response))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("考试不存在");
        }

        @Test
        @DisplayName("非创建者教师导出考试记录 - 权限不足抛异常")
        void exportExamRecords_notOwner_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalStateException("无权导出"))
                    .when(exportService).exportExamRecords(teacherUser, 1L, response);

            assertThatThrownBy(() -> exportController.exportExamRecords(1L, response))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("无权导出");
        }
    }

    // ==================== 导出考试分析报告 ====================

    @Nested
    @DisplayName("导出考试分析报告接口")
    class ExportExamAnalytics {

        @Test
        @DisplayName("教师导出考试分析PDF - 成功")
        void exportExamAnalyticsPdf_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(analyticsReportExportService).exportExamAnalyticsReportPdf(teacherUser, 1L, response);

            exportController.exportExamAnalyticsPdf(1L, response);

            verify(analyticsReportExportService).exportExamAnalyticsReportPdf(teacherUser, 1L, response);
        }

        @Test
        @DisplayName("教师导出考试分析Word - 成功")
        void exportExamAnalyticsWord_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(analyticsReportExportService).exportExamAnalyticsReportWord(teacherUser, 1L, response);

            exportController.exportExamAnalyticsWord(1L, response);

            verify(analyticsReportExportService).exportExamAnalyticsReportWord(teacherUser, 1L, response);
        }

        @Test
        @DisplayName("导出不存在考试的分析报告 - 抛出异常")
        void exportExamAnalytics_notFound_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalArgumentException("考试不存在"))
                    .when(analyticsReportExportService).exportExamAnalyticsReportPdf(teacherUser, 999L, response);

            assertThatThrownBy(() -> exportController.exportExamAnalyticsPdf(999L, response))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("考试不存在");
        }
    }

    // ==================== 导出班级分析报告 ====================

    @Nested
    @DisplayName("导出班级分析报告接口")
    class ExportClassAnalytics {

        @Test
        @DisplayName("教师导出班级分析PDF - 成功")
        void exportClassAnalyticsPdf_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(analyticsReportExportService).exportClassAnalyticsReportPdf(teacherUser, 1L, response);

            exportController.exportClassAnalyticsPdf(1L, response);

            verify(analyticsReportExportService).exportClassAnalyticsReportPdf(teacherUser, 1L, response);
        }

        @Test
        @DisplayName("教师导出班级分析Word - 成功")
        void exportClassAnalyticsWord_success() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doNothing().when(analyticsReportExportService).exportClassAnalyticsReportWord(teacherUser, 1L, response);

            exportController.exportClassAnalyticsWord(1L, response);

            verify(analyticsReportExportService).exportClassAnalyticsReportWord(teacherUser, 1L, response);
        }

        @Test
        @DisplayName("导出不存在班级的分析报告 - 抛出异常")
        void exportClassAnalytics_notFound_throws() throws IOException {
            securityUtilMock.when(SecurityUtil::currentUserOrThrow).thenReturn(teacherUser);
            doThrow(new IllegalArgumentException("班级不存在"))
                    .when(analyticsReportExportService).exportClassAnalyticsReportPdf(teacherUser, 999L, response);

            assertThatThrownBy(() -> exportController.exportClassAnalyticsPdf(999L, response))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("班级不存在");
        }
    }
}
