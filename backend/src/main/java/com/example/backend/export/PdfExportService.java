package com.example.backend.export;

import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.*;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class PdfExportService {

    private final ExamMapper examMapper;
    private final ExamResultMapper examResultMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkResultMapper homeworkResultMapper;
    private final ExamUserMapper userMapper;

    public PdfExportService(
            ExamMapper examMapper,
            ExamResultMapper examResultMapper,
            HomeworkMapper homeworkMapper,
            HomeworkResultMapper homeworkResultMapper,
            ExamUserMapper userMapper) {
        this.examMapper = examMapper;
        this.examResultMapper = examResultMapper;
        this.homeworkMapper = homeworkMapper;
        this.homeworkResultMapper = homeworkResultMapper;
        this.userMapper = userMapper;
    }

    public void exportExamResultsPdf(ExamUserDetails actor, Long examId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("无权导出");
        }

        List<ExamResult> results = examResultMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ExamResult>().eq("exam_id", examId));

        results.sort((a, b) -> {
            int scoreA = (a.getTotalScore() != null ? a.getTotalScore() : 0) + (a.getManualScore() != null ? a.getManualScore() : 0);
            int scoreB = (b.getTotalScore() != null ? b.getTotalScore() : 0) + (b.getManualScore() != null ? b.getManualScore() : 0);
            return Integer.compare(scoreB, scoreA);
        });

        Document document = new Document(PageSize.A4, 36, 36, 54, 36);
        setPdfResponseHeaders(response, "考试成绩_" + exam.getName() + "_" + formatDate(LocalDateTime.now()) + ".pdf");
        PdfWriter.getInstance(document, response.getOutputStream());
        document.open();

        BaseFont baseFont = BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
        Font titleFont = new Font(baseFont, 18, Font.BOLD);
        Font headerFont = new Font(baseFont, 12, Font.BOLD);
        Font normalFont = new Font(baseFont, 10, Font.NORMAL);
        Font smallFont = new Font(baseFont, 9, Font.NORMAL);

        Paragraph title = new Paragraph("考试成绩报告", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(20);
        document.add(title);

        document.add(new Paragraph("考试名称：" + exam.getName(), normalFont));
        document.add(new Paragraph("导出时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")), smallFont));
        document.add(new Paragraph(" ", normalFont));

        PdfPTable table = new PdfPTable(6);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1, 3, 3, 2, 2, 3});

        String[] headers = {"排名", "用户名", "姓名", "分数", "人工分", "提交时间"};
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
            cell.setBackgroundColor(new Color(220, 220, 220));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            cell.setPadding(6);
            table.addCell(cell);
        }

        int rank = 1;
        for (ExamResult result : results) {
            ExamUser user = userMapper.selectById(result.getStudentId());
            int totalScore = (result.getTotalScore() != null ? result.getTotalScore() : 0)
                    + (result.getManualScore() != null ? result.getManualScore() : 0);

            addCell(table, String.valueOf(rank), normalFont, Element.ALIGN_CENTER);
            addCell(table, user != null ? user.getUsername() : "未知", normalFont, Element.ALIGN_CENTER);
            addCell(table, user != null ? user.getRealName() : "未知", normalFont, Element.ALIGN_CENTER);
            addCell(table, String.valueOf(totalScore), normalFont, Element.ALIGN_CENTER);
            addCell(table, result.getManualScore() != null ? String.valueOf(result.getManualScore()) : "-", normalFont, Element.ALIGN_CENTER);
            addCell(table, result.getCreatedAt() != null ? result.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : "-", smallFont, Element.ALIGN_CENTER);
            rank++;
        }

        document.add(table);

        if (!results.isEmpty()) {
            document.add(new Paragraph(" ", normalFont));
            addStatisticsSection(document, results, exam.getTotalScore(), baseFont);
        }

        document.close();
    }

    public void exportHomeworkResultsPdf(ExamUserDetails actor, Long homeworkId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        Homework homework = homeworkMapper.selectById(homeworkId);
        if (homework == null || (homework.getDeleted() != null && homework.getDeleted() == 1)) {
            throw new IllegalArgumentException("作业不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权导出");
        }

        List<HomeworkResult> results = homeworkResultMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<HomeworkResult>().eq("homework_id", homeworkId));

        results.sort((a, b) -> {
            int scoreA = (a.getTotalScore() != null ? a.getTotalScore() : 0) + (a.getManualScore() != null ? a.getManualScore() : 0);
            int scoreB = (b.getTotalScore() != null ? b.getTotalScore() : 0) + (b.getManualScore() != null ? b.getManualScore() : 0);
            return Integer.compare(scoreB, scoreA);
        });

        Document document = new Document(PageSize.A4, 36, 36, 54, 36);
        setPdfResponseHeaders(response, "作业成绩_" + homework.getName() + "_" + formatDate(LocalDateTime.now()) + ".pdf");
        PdfWriter.getInstance(document, response.getOutputStream());
        document.open();

        BaseFont baseFont = BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
        Font titleFont = new Font(baseFont, 18, Font.BOLD);
        Font headerFont = new Font(baseFont, 12, Font.BOLD);
        Font normalFont = new Font(baseFont, 10, Font.NORMAL);
        Font smallFont = new Font(baseFont, 9, Font.NORMAL);

        Paragraph title = new Paragraph("作业成绩报告", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(20);
        document.add(title);

        document.add(new Paragraph("作业名称：" + homework.getName(), normalFont));
        document.add(new Paragraph("导出时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")), smallFont));
        document.add(new Paragraph(" ", normalFont));

        PdfPTable table = new PdfPTable(6);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1, 3, 3, 2, 2, 3});

        String[] headers = {"排名", "用户名", "姓名", "分数", "人工分", "提交时间"};
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
            cell.setBackgroundColor(new Color(220, 220, 220));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            cell.setPadding(6);
            table.addCell(cell);
        }

        int rank = 1;
        for (HomeworkResult result : results) {
            ExamUser user = userMapper.selectById(result.getStudentId());
            int totalScore = (result.getTotalScore() != null ? result.getTotalScore() : 0)
                    + (result.getManualScore() != null ? result.getManualScore() : 0);

            addCell(table, String.valueOf(rank), normalFont, Element.ALIGN_CENTER);
            addCell(table, user != null ? user.getUsername() : "未知", normalFont, Element.ALIGN_CENTER);
            addCell(table, user != null ? user.getRealName() : "未知", normalFont, Element.ALIGN_CENTER);
            addCell(table, String.valueOf(totalScore), normalFont, Element.ALIGN_CENTER);
            addCell(table, result.getManualScore() != null ? String.valueOf(result.getManualScore()) : "-", normalFont, Element.ALIGN_CENTER);
            addCell(table, result.getSubmittedAt() != null ? result.getSubmittedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : "-", smallFont, Element.ALIGN_CENTER);
            rank++;
        }

        document.add(table);
        document.close();
    }

    private void addStatisticsSection(Document document, List<ExamResult> results, int totalScore, BaseFont baseFont) throws DocumentException {
        Font sectionFont = new Font(baseFont, 14, Font.BOLD);
        Font normalFont = new Font(baseFont, 10, Font.NORMAL);

        Paragraph sectionTitle = new Paragraph("统计分析", sectionFont);
        sectionTitle.setSpacingBefore(10);
        sectionTitle.setSpacingAfter(10);
        document.add(sectionTitle);

        List<Integer> scores = results.stream()
                .map(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                .toList();

        double average = scores.stream().mapToInt(Integer::intValue).average().orElse(0);
        int max = scores.stream().mapToInt(Integer::intValue).max().orElse(0);
        int min = scores.stream().mapToInt(Integer::intValue).min().orElse(0);
        long passCount = scores.stream().filter(s -> s >= totalScore * 0.6).count();
        double passRate = (double) passCount / scores.size() * 100;

        document.add(new Paragraph("参考人数：" + results.size(), normalFont));
        document.add(new Paragraph("平均分：" + String.format("%.1f", average), normalFont));
        document.add(new Paragraph("最高分：" + max, normalFont));
        document.add(new Paragraph("最低分：" + min, normalFont));
        document.add(new Paragraph("及格人数：" + passCount, normalFont));
        document.add(new Paragraph("及格率：" + String.format("%.1f%%", passRate), normalFont));
    }

    private void addCell(PdfPTable table, String text, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(5);
        table.addCell(cell);
    }

    private void setPdfResponseHeaders(HttpServletResponse response, String filename) {
        response.setContentType("application/pdf");
        response.setCharacterEncoding("utf-8");
        response.setHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(filename, StandardCharsets.UTF_8));
    }

    private String formatDate(LocalDateTime dateTime) {
        return dateTime.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
    }

    private void assertTeacherOrAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权限");
        }
    }

    private boolean isAdmin(ExamUserDetails actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }
}
