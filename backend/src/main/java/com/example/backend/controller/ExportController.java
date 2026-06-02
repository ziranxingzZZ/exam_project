package com.example.backend.controller;

import com.example.backend.export.AnalyticsReportExportService;
import com.example.backend.export.ExportService;
import com.example.backend.export.PdfExportService;
import com.example.backend.export.WordExportService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

@RestController
@RequestMapping("/api/export")
public class ExportController {

    private final ExportService exportService;
    private final PdfExportService pdfExportService;
    private final WordExportService wordExportService;
    private final AnalyticsReportExportService analyticsReportExportService;

    public ExportController(ExportService exportService, PdfExportService pdfExportService, WordExportService wordExportService, AnalyticsReportExportService analyticsReportExportService) {
        this.exportService = exportService;
        this.pdfExportService = pdfExportService;
        this.wordExportService = wordExportService;
        this.analyticsReportExportService = analyticsReportExportService;
    }

    @GetMapping("/exam/{examId}/results")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportExamResults(@PathVariable Long examId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        exportService.exportExamResults(actor, examId, response);
    }

    @GetMapping("/homework/{homeworkId}/results")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportHomeworkResults(@PathVariable Long homeworkId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        exportService.exportHomeworkResults(actor, homeworkId, response);
    }

    @GetMapping("/exam/{examId}/results/pdf")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportExamResultsPdf(@PathVariable Long examId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        pdfExportService.exportExamResultsPdf(actor, examId, response);
    }

    @GetMapping("/homework/{homeworkId}/results/pdf")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportHomeworkResultsPdf(@PathVariable Long homeworkId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        pdfExportService.exportHomeworkResultsPdf(actor, homeworkId, response);
    }

    @GetMapping("/exam/{examId}/results/word")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportExamResultsWord(@PathVariable Long examId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        wordExportService.exportExamResultsWord(actor, examId, response);
    }

    @GetMapping("/homework/{homeworkId}/results/word")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportHomeworkResultsWord(@PathVariable Long homeworkId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        wordExportService.exportHomeworkResultsWord(actor, homeworkId, response);
    }

    @GetMapping("/questions")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportQuestions(@RequestParam(required = false) Long courseId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        exportService.exportQuestions(actor, courseId, response);
    }

    @GetMapping("/exam/{examId}/records")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportExamRecords(@PathVariable Long examId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        exportService.exportExamRecords(actor, examId, response);
    }

    @GetMapping("/exam/{examId}/analytics/pdf")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportExamAnalyticsPdf(@PathVariable Long examId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        analyticsReportExportService.exportExamAnalyticsReportPdf(actor, examId, response);
    }

    @GetMapping("/exam/{examId}/analytics/word")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportExamAnalyticsWord(@PathVariable Long examId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        analyticsReportExportService.exportExamAnalyticsReportWord(actor, examId, response);
    }

    @GetMapping("/class/{classId}/analytics/pdf")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportClassAnalyticsPdf(@PathVariable Long classId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        analyticsReportExportService.exportClassAnalyticsReportPdf(actor, classId, response);
    }

    @GetMapping("/class/{classId}/analytics/word")
    @PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
    public void exportClassAnalyticsWord(@PathVariable Long classId, HttpServletResponse response) throws IOException {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        analyticsReportExportService.exportClassAnalyticsReportWord(actor, classId, response);
    }
}
