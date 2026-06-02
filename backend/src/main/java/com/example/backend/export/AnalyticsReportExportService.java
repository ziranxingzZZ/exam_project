package com.example.backend.export;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.Class;
import com.example.backend.course.ClassStudent;
import com.example.backend.course.Course;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.exam.ExamSubmission;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.homework.HomeworkSubmission;
import com.example.backend.mapper.*;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class AnalyticsReportExportService {

    private final ExamMapper examMapper;
    private final ExamResultMapper examResultMapper;
    private final ExamSubmissionMapper examSubmissionMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkResultMapper homeworkResultMapper;
    private final HomeworkSubmissionMapper homeworkSubmissionMapper;
    private final QuestionMapper questionMapper;
    private final ExamUserMapper examUserMapper;
    private final ClassMapper classMapper;
    private final ClassStudentMapper classStudentMapper;
    private final CourseMapper courseMapper;

    public AnalyticsReportExportService(
            ExamMapper examMapper,
            ExamResultMapper examResultMapper,
            ExamSubmissionMapper examSubmissionMapper,
            HomeworkMapper homeworkMapper,
            HomeworkResultMapper homeworkResultMapper,
            HomeworkSubmissionMapper homeworkSubmissionMapper,
            QuestionMapper questionMapper,
            ExamUserMapper examUserMapper,
            ClassMapper classMapper,
            ClassStudentMapper classStudentMapper,
            CourseMapper courseMapper) {
        this.examMapper = examMapper;
        this.examResultMapper = examResultMapper;
        this.examSubmissionMapper = examSubmissionMapper;
        this.homeworkMapper = homeworkMapper;
        this.homeworkResultMapper = homeworkResultMapper;
        this.homeworkSubmissionMapper = homeworkSubmissionMapper;
        this.questionMapper = questionMapper;
        this.examUserMapper = examUserMapper;
        this.classMapper = classMapper;
        this.classStudentMapper = classStudentMapper;
        this.courseMapper = courseMapper;
    }

    public void exportExamAnalyticsReportPdf(ExamUserDetails actor, Long examId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("无权导出");
        }

        List<ExamResult> results = examResultMapper.selectList(
                new QueryWrapper<ExamResult>().eq("exam_id", examId));
        List<ExamSubmission> submissions = examSubmissionMapper.selectList(
                new QueryWrapper<ExamSubmission>().eq("exam_id", examId));

        int totalScore = exam.getTotalScore() != null ? exam.getTotalScore() : 100;

        Document document = new Document(PageSize.A4, 36, 36, 54, 36);
        setPdfResponseHeaders(response, "学情分析_" + exam.getName() + "_" + formatDate(LocalDateTime.now()) + ".pdf");
        PdfWriter.getInstance(document, response.getOutputStream());
        document.open();

        BaseFont baseFont = BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
        Font titleFont = new Font(baseFont, 22, Font.BOLD);
        Font sectionFont = new Font(baseFont, 16, Font.BOLD);
        Font headerFont = new Font(baseFont, 12, Font.BOLD);
        Font normalFont = new Font(baseFont, 10, Font.NORMAL);
        Font smallFont = new Font(baseFont, 9, Font.NORMAL);

        Paragraph coverTitle = new Paragraph("学情分析报告", titleFont);
        coverTitle.setAlignment(Element.ALIGN_CENTER);
        coverTitle.setSpacingBefore(150);
        coverTitle.setSpacingAfter(40);
        document.add(coverTitle);

        Paragraph coverExamName = new Paragraph("考试名称：" + exam.getName(), new Font(baseFont, 14, Font.NORMAL));
        coverExamName.setAlignment(Element.ALIGN_CENTER);
        coverExamName.setSpacingAfter(20);
        document.add(coverExamName);

        ExamUser exporter = examUserMapper.selectById(actor.getUserId());
        String exporterName = exporter != null ? (exporter.getRealName() != null ? exporter.getRealName() : exporter.getUsername()) : "未知";
        Paragraph coverTime = new Paragraph("导出时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")), new Font(baseFont, 12, Font.NORMAL));
        coverTime.setAlignment(Element.ALIGN_CENTER);
        coverTime.setSpacingAfter(10);
        document.add(coverTime);

        Paragraph coverExporter = new Paragraph("导出人：" + exporterName, new Font(baseFont, 12, Font.NORMAL));
        coverExporter.setAlignment(Element.ALIGN_CENTER);
        document.add(coverExporter);

        document.newPage();

        addScoreOverviewPdf(document, results, totalScore, baseFont, sectionFont, headerFont, normalFont, smallFont);
        addScoreDistributionPdf(document, results, totalScore, baseFont, sectionFont, normalFont);
        addQuestionAnalysisPdf(document, submissions, baseFont, sectionFont, headerFont, normalFont, smallFont);
        addKnowledgeAnalysisPdf(document, submissions, baseFont, sectionFont, headerFont, normalFont, smallFont);
        addFrequentWrongQuestionsPdf(document, submissions, baseFont, sectionFont, headerFont, normalFont, smallFont);

        document.close();
    }

    public void exportExamAnalyticsReportWord(ExamUserDetails actor, Long examId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("无权导出");
        }

        List<ExamResult> results = examResultMapper.selectList(
                new QueryWrapper<ExamResult>().eq("exam_id", examId));
        List<ExamSubmission> submissions = examSubmissionMapper.selectList(
                new QueryWrapper<ExamSubmission>().eq("exam_id", examId));

        int totalScore = exam.getTotalScore() != null ? exam.getTotalScore() : 100;

        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph coverTitle = doc.createParagraph();
            coverTitle.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun coverTitleRun = coverTitle.createRun();
            coverTitleRun.setText("学情分析报告");
            coverTitleRun.setBold(true);
            coverTitleRun.setFontSize(22);

            XWPFParagraph coverExamName = doc.createParagraph();
            coverExamName.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun coverExamNameRun = coverExamName.createRun();
            coverExamNameRun.setText("考试名称：" + exam.getName());
            coverExamNameRun.setFontSize(14);

            ExamUser exporter = examUserMapper.selectById(actor.getUserId());
            String exporterName = exporter != null ? (exporter.getRealName() != null ? exporter.getRealName() : exporter.getUsername()) : "未知";

            XWPFParagraph coverTime = doc.createParagraph();
            coverTime.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun coverTimeRun = coverTime.createRun();
            coverTimeRun.setText("导出时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            coverTimeRun.setFontSize(12);

            XWPFParagraph coverExporter = doc.createParagraph();
            coverExporter.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun coverExporterRun = coverExporter.createRun();
            coverExporterRun.setText("导出人：" + exporterName);
            coverExporterRun.setFontSize(12);

            addPageBreak(doc);

            addScoreOverviewWord(doc, results, totalScore);
            addScoreDistributionWord(doc, results, totalScore);
            addQuestionAnalysisWord(doc, submissions);
            addKnowledgeAnalysisWord(doc, submissions);
            addFrequentWrongQuestionsWord(doc, submissions);

            response.setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            response.setHeader("Content-Disposition", "attachment; filename=" + URLEncoder.encode(
                    "学情分析_" + exam.getName() + "_" + formatDate(LocalDateTime.now()) + ".docx", StandardCharsets.UTF_8));
            doc.write(response.getOutputStream());
        }
    }

    public void exportClassAnalyticsReportPdf(ExamUserDetails actor, Long classId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        Class clazz = classMapper.selectById(classId);
        if (clazz == null || (clazz.getDeleted() != null && clazz.getDeleted() == 1)) {
            throw new IllegalArgumentException("班级不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(clazz.getCreatedBy())) {
            throw new IllegalStateException("无权导出");
        }

        List<ClassStudent> classStudents = classStudentMapper.selectList(
                new QueryWrapper<ClassStudent>().eq("class_id", classId));
        List<Long> studentIds = classStudents.stream().map(ClassStudent::getStudentId).collect(Collectors.toList());

        Course course = clazz.getCourseId() != null ? courseMapper.selectById(clazz.getCourseId()) : null;

        List<Exam> exams = examMapper.selectList(
                new QueryWrapper<Exam>().eq("created_by", clazz.getCreatedBy()).eq("deleted", 0));
        List<Homework> homeworks = homeworkMapper.selectList(
                new QueryWrapper<Homework>().eq("created_by", clazz.getCreatedBy()).eq("deleted", 0));

        List<ExamResult> allExamResults = new ArrayList<>();
        for (Exam exam : exams) {
            List<ExamResult> examResults = examResultMapper.selectList(
                    new QueryWrapper<ExamResult>().eq("exam_id", exam.getId()).in("student_id", studentIds));
            allExamResults.addAll(examResults);
        }

        List<HomeworkResult> allHomeworkResults = new ArrayList<>();
        for (Homework hw : homeworks) {
            List<HomeworkResult> hwResults = homeworkResultMapper.selectList(
                    new QueryWrapper<HomeworkResult>().eq("homework_id", hw.getId()).in("student_id", studentIds));
            allHomeworkResults.addAll(hwResults);
        }

        Document document = new Document(PageSize.A4, 36, 36, 54, 36);
        setPdfResponseHeaders(response, "班级学情分析_" + clazz.getName() + "_" + formatDate(LocalDateTime.now()) + ".pdf");
        PdfWriter.getInstance(document, response.getOutputStream());
        document.open();

        BaseFont baseFont = BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
        Font titleFont = new Font(baseFont, 22, Font.BOLD);
        Font sectionFont = new Font(baseFont, 16, Font.BOLD);
        Font headerFont = new Font(baseFont, 12, Font.BOLD);
        Font normalFont = new Font(baseFont, 10, Font.NORMAL);
        Font smallFont = new Font(baseFont, 9, Font.NORMAL);

        Paragraph coverTitle = new Paragraph("班级学情分析报告", titleFont);
        coverTitle.setAlignment(Element.ALIGN_CENTER);
        coverTitle.setSpacingBefore(150);
        coverTitle.setSpacingAfter(40);
        document.add(coverTitle);

        Paragraph coverClassName = new Paragraph("班级名称：" + clazz.getName(), new Font(baseFont, 14, Font.NORMAL));
        coverClassName.setAlignment(Element.ALIGN_CENTER);
        coverClassName.setSpacingAfter(10);
        document.add(coverClassName);

        if (course != null) {
            Paragraph coverCourse = new Paragraph("所属课程：" + course.getName(), new Font(baseFont, 14, Font.NORMAL));
            coverCourse.setAlignment(Element.ALIGN_CENTER);
            coverCourse.setSpacingAfter(10);
            document.add(coverCourse);
        }

        ExamUser exporter = examUserMapper.selectById(actor.getUserId());
        String exporterName = exporter != null ? (exporter.getRealName() != null ? exporter.getRealName() : exporter.getUsername()) : "未知";
        Paragraph coverTime = new Paragraph("导出时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")), new Font(baseFont, 12, Font.NORMAL));
        coverTime.setAlignment(Element.ALIGN_CENTER);
        coverTime.setSpacingAfter(10);
        document.add(coverTime);

        Paragraph coverExporter = new Paragraph("导出人：" + exporterName, new Font(baseFont, 12, Font.NORMAL));
        coverExporter.setAlignment(Element.ALIGN_CENTER);
        document.add(coverExporter);

        document.newPage();

        addClassSummaryPdf(document, exams, homeworks, allExamResults, allHomeworkResults, studentIds.size(), baseFont, sectionFont, headerFont, normalFont, smallFont);
        addClassStudentRankingPdf(document, studentIds, exams, allExamResults, baseFont, sectionFont, headerFont, normalFont, smallFont);

        document.close();
    }

    public void exportClassAnalyticsReportWord(ExamUserDetails actor, Long classId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        Class clazz = classMapper.selectById(classId);
        if (clazz == null || (clazz.getDeleted() != null && clazz.getDeleted() == 1)) {
            throw new IllegalArgumentException("班级不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(clazz.getCreatedBy())) {
            throw new IllegalStateException("无权导出");
        }

        List<ClassStudent> classStudents = classStudentMapper.selectList(
                new QueryWrapper<ClassStudent>().eq("class_id", classId));
        List<Long> studentIds = classStudents.stream().map(ClassStudent::getStudentId).collect(Collectors.toList());

        Course course = clazz.getCourseId() != null ? courseMapper.selectById(clazz.getCourseId()) : null;

        List<Exam> exams = examMapper.selectList(
                new QueryWrapper<Exam>().eq("created_by", clazz.getCreatedBy()).eq("deleted", 0));
        List<Homework> homeworks = homeworkMapper.selectList(
                new QueryWrapper<Homework>().eq("created_by", clazz.getCreatedBy()).eq("deleted", 0));

        List<ExamResult> allExamResults = new ArrayList<>();
        for (Exam exam : exams) {
            List<ExamResult> examResults = examResultMapper.selectList(
                    new QueryWrapper<ExamResult>().eq("exam_id", exam.getId()).in("student_id", studentIds));
            allExamResults.addAll(examResults);
        }

        List<HomeworkResult> allHomeworkResults = new ArrayList<>();
        for (Homework hw : homeworks) {
            List<HomeworkResult> hwResults = homeworkResultMapper.selectList(
                    new QueryWrapper<HomeworkResult>().eq("homework_id", hw.getId()).in("student_id", studentIds));
            allHomeworkResults.addAll(hwResults);
        }

        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph coverTitle = doc.createParagraph();
            coverTitle.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun coverTitleRun = coverTitle.createRun();
            coverTitleRun.setText("班级学情分析报告");
            coverTitleRun.setBold(true);
            coverTitleRun.setFontSize(22);

            XWPFParagraph coverClassName = doc.createParagraph();
            coverClassName.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun coverClassNameRun = coverClassName.createRun();
            coverClassNameRun.setText("班级名称：" + clazz.getName());
            coverClassNameRun.setFontSize(14);

            if (course != null) {
                XWPFParagraph coverCourse = doc.createParagraph();
                coverCourse.setAlignment(ParagraphAlignment.CENTER);
                XWPFRun coverCourseRun = coverCourse.createRun();
                coverCourseRun.setText("所属课程：" + course.getName());
                coverCourseRun.setFontSize(14);
            }

            ExamUser exporter = examUserMapper.selectById(actor.getUserId());
            String exporterName = exporter != null ? (exporter.getRealName() != null ? exporter.getRealName() : exporter.getUsername()) : "未知";

            XWPFParagraph coverTime = doc.createParagraph();
            coverTime.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun coverTimeRun = coverTime.createRun();
            coverTimeRun.setText("导出时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            coverTimeRun.setFontSize(12);

            XWPFParagraph coverExporter = doc.createParagraph();
            coverExporter.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun coverExporterRun = coverExporter.createRun();
            coverExporterRun.setText("导出人：" + exporterName);
            coverExporterRun.setFontSize(12);

            addPageBreak(doc);

            addClassSummaryWord(doc, exams, homeworks, allExamResults, allHomeworkResults, studentIds.size());
            addClassStudentRankingWord(doc, studentIds, exams, allExamResults);

            response.setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            response.setHeader("Content-Disposition", "attachment; filename=" + URLEncoder.encode(
                    "班级学情分析_" + clazz.getName() + "_" + formatDate(LocalDateTime.now()) + ".docx", StandardCharsets.UTF_8));
            doc.write(response.getOutputStream());
        }
    }

    private void addScoreOverviewPdf(Document document, List<ExamResult> results, int totalScore,
                                     BaseFont baseFont, Font sectionFont, Font headerFont, Font normalFont, Font smallFont) throws DocumentException {
        Paragraph sectionTitle = new Paragraph("一、成绩概况", sectionFont);
        sectionTitle.setSpacingBefore(10);
        sectionTitle.setSpacingAfter(10);
        document.add(sectionTitle);

        if (results.isEmpty()) {
            document.add(new Paragraph("暂无成绩数据", normalFont));
            return;
        }

        List<Integer> scores = results.stream()
                .map(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                .toList();

        double average = scores.stream().mapToInt(Integer::intValue).average().orElse(0);
        int max = scores.stream().mapToInt(Integer::intValue).max().orElse(0);
        int min = scores.stream().mapToInt(Integer::intValue).min().orElse(0);
        long passCount = scores.stream().filter(s -> s >= totalScore * 0.6).count();
        double passRate = (double) passCount / scores.size() * 100;

        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(60);
        table.setWidths(new float[]{2, 1});
        table.setHorizontalAlignment(Element.ALIGN_LEFT);

        String[][] data = {
                {"参考人数", String.valueOf(results.size())},
                {"平均分", String.format("%.1f", average)},
                {"最高分", String.valueOf(max)},
                {"最低分", String.valueOf(min)},
                {"及格人数", String.valueOf(passCount)},
                {"及格率", String.format("%.1f%%", passRate)}
        };

        for (String[] row : data) {
            PdfPCell labelCell = new PdfPCell(new Phrase(row[0], headerFont));
            labelCell.setBackgroundColor(new Color(220, 220, 220));
            labelCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            labelCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            labelCell.setPadding(6);
            table.addCell(labelCell);

            PdfPCell valueCell = new PdfPCell(new Phrase(row[1], normalFont));
            valueCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            valueCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            valueCell.setPadding(6);
            table.addCell(valueCell);
        }

        document.add(table);
        document.add(new Paragraph(" ", smallFont));
    }

    private void addScoreDistributionPdf(Document document, List<ExamResult> results, int totalScore,
                                         BaseFont baseFont, Font sectionFont, Font normalFont) throws DocumentException {
        Paragraph sectionTitle = new Paragraph("二、分数段分布", sectionFont);
        sectionTitle.setSpacingBefore(10);
        sectionTitle.setSpacingAfter(10);
        document.add(sectionTitle);

        if (results.isEmpty()) {
            document.add(new Paragraph("暂无数据", normalFont));
            return;
        }

        List<Integer> scores = results.stream()
                .map(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                .toList();

        LinkedHashMap<String, Long> distribution = new LinkedHashMap<>();
        distribution.put("不及格(0-59%)", scores.stream().filter(s -> s < totalScore * 0.6).count());
        distribution.put("及格(60-69%)", scores.stream().filter(s -> s >= totalScore * 0.6 && s < totalScore * 0.7).count());
        distribution.put("中等(70-79%)", scores.stream().filter(s -> s >= totalScore * 0.7 && s < totalScore * 0.8).count());
        distribution.put("良好(80-89%)", scores.stream().filter(s -> s >= totalScore * 0.8 && s < totalScore * 0.9).count());
        distribution.put("优秀(90-100%)", scores.stream().filter(s -> s >= totalScore * 0.9).count());

        for (Map.Entry<String, Long> entry : distribution.entrySet()) {
            double percentage = (double) entry.getValue() / scores.size() * 100;
            document.add(new Paragraph(entry.getKey() + "：" + entry.getValue() + "人（占比" + String.format("%.1f%%", percentage) + "）", normalFont));
        }
        document.add(new Paragraph(" ", normalFont));
    }

    private void addQuestionAnalysisPdf(Document document, List<ExamSubmission> submissions,
                                        BaseFont baseFont, Font sectionFont, Font headerFont, Font normalFont, Font smallFont) throws DocumentException {
        Paragraph sectionTitle = new Paragraph("三、题目分析", sectionFont);
        sectionTitle.setSpacingBefore(10);
        sectionTitle.setSpacingAfter(10);
        document.add(sectionTitle);

        if (submissions.isEmpty()) {
            document.add(new Paragraph("暂无题目提交数据", normalFont));
            return;
        }

        Map<Long, List<ExamSubmission>> byQuestion = submissions.stream()
                .collect(Collectors.groupingBy(ExamSubmission::getQuestionId));

        List<Long> sortedQuestionIds = byQuestion.keySet().stream().sorted().collect(Collectors.toList());

        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1, 4, 2, 2});

        String[] headers = {"序号", "题目名称", "提交人数", "正确率"};
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
            cell.setBackgroundColor(new Color(220, 220, 220));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            cell.setPadding(6);
            table.addCell(cell);
        }

        int index = 1;
        for (Long qId : sortedQuestionIds) {
            List<ExamSubmission> qSubmissions = byQuestion.get(qId);
            Question question = questionMapper.selectById(qId);
            String qTitle = question != null && question.getTitle() != null ? question.getTitle() : "题目" + qId;
            int total = qSubmissions.size();
            long correct = qSubmissions.stream().filter(s -> s.getScore() != null && s.getScore() > 0).count();
            double rate = total > 0 ? (double) correct / total * 100 : 0;

            addCell(table, String.valueOf(index), normalFont, Element.ALIGN_CENTER);
            addCell(table, qTitle, normalFont, Element.ALIGN_LEFT);
            addCell(table, String.valueOf(total), normalFont, Element.ALIGN_CENTER);
            addCell(table, String.format("%.1f%%", rate), normalFont, Element.ALIGN_CENTER);
            index++;
        }

        document.add(table);
        document.add(new Paragraph(" ", smallFont));
    }

    private void addKnowledgeAnalysisPdf(Document document, List<ExamSubmission> submissions,
                                         BaseFont baseFont, Font sectionFont, Font headerFont, Font normalFont, Font smallFont) throws DocumentException {
        Paragraph sectionTitle = new Paragraph("四、知识点分析", sectionFont);
        sectionTitle.setSpacingBefore(10);
        sectionTitle.setSpacingAfter(10);
        document.add(sectionTitle);

        if (submissions.isEmpty()) {
            document.add(new Paragraph("暂无知识点数据", normalFont));
            return;
        }

        Map<String, List<ExamSubmission>> byKnowledge = new LinkedHashMap<>();
        for (ExamSubmission sub : submissions) {
            Question question = questionMapper.selectById(sub.getQuestionId());
            if (question == null || question.getKnowledgePoints() == null || question.getKnowledgePoints().isBlank()) {
                byKnowledge.computeIfAbsent("未分类", k -> new ArrayList<>()).add(sub);
            } else {
                String[] points = question.getKnowledgePoints().split("[,，;；]");
                for (String point : points) {
                    String trimmed = point.trim();
                    if (!trimmed.isEmpty()) {
                        byKnowledge.computeIfAbsent(trimmed, k -> new ArrayList<>()).add(sub);
                    }
                }
            }
        }

        PdfPTable table = new PdfPTable(3);
        table.setWidthPercentage(80);
        table.setWidths(new float[]{3, 2, 2});

        String[] headers = {"知识点", "提交人次", "掌握度"};
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
            cell.setBackgroundColor(new Color(220, 220, 220));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            cell.setPadding(6);
            table.addCell(cell);
        }

        for (Map.Entry<String, List<ExamSubmission>> entry : byKnowledge.entrySet()) {
            List<ExamSubmission> subs = entry.getValue();
            int total = subs.size();
            long correct = subs.stream().filter(s -> s.getScore() != null && s.getScore() > 0).count();
            double mastery = total > 0 ? (double) correct / total * 100 : 0;

            addCell(table, entry.getKey(), normalFont, Element.ALIGN_LEFT);
            addCell(table, String.valueOf(total), normalFont, Element.ALIGN_CENTER);
            addCell(table, String.format("%.1f%%", mastery), normalFont, Element.ALIGN_CENTER);
        }

        document.add(table);
        document.add(new Paragraph(" ", smallFont));
    }

    private void addFrequentWrongQuestionsPdf(Document document, List<ExamSubmission> submissions,
                                              BaseFont baseFont, Font sectionFont, Font headerFont, Font normalFont, Font smallFont) throws DocumentException {
        Paragraph sectionTitle = new Paragraph("五、高频错题列表", sectionFont);
        sectionTitle.setSpacingBefore(10);
        sectionTitle.setSpacingAfter(10);
        document.add(sectionTitle);

        if (submissions.isEmpty()) {
            document.add(new Paragraph("暂无错题数据", normalFont));
            return;
        }

        Map<Long, List<ExamSubmission>> byQuestion = submissions.stream()
                .collect(Collectors.groupingBy(ExamSubmission::getQuestionId));

        List<Map.Entry<Long, List<ExamSubmission>>> sorted = byQuestion.entrySet().stream()
                .sorted((a, b) -> {
                    double rateA = a.getValue().isEmpty() ? 1.0 : (double) a.getValue().stream().filter(s -> s.getScore() != null && s.getScore() > 0).count() / a.getValue().size();
                    double rateB = b.getValue().isEmpty() ? 1.0 : (double) b.getValue().stream().filter(s -> s.getScore() != null && s.getScore() > 0).count() / b.getValue().size();
                    return Double.compare(rateA, rateB);
                })
                .collect(Collectors.toList());

        List<Map.Entry<Long, List<ExamSubmission>>> wrongQuestions = sorted.stream()
                .filter(e -> {
                    double rate = e.getValue().isEmpty() ? 1.0 : (double) e.getValue().stream().filter(s -> s.getScore() != null && s.getScore() > 0).count() / e.getValue().size();
                    return rate < 0.6;
                })
                .limit(10)
                .collect(Collectors.toList());

        if (wrongQuestions.isEmpty()) {
            document.add(new Paragraph("无高频错题（所有题目正确率均≥60%）", normalFont));
            return;
        }

        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1, 4, 2, 2});

        String[] headers = {"序号", "题目名称", "错误人数", "正确率"};
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
            cell.setBackgroundColor(new Color(220, 220, 220));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            cell.setPadding(6);
            table.addCell(cell);
        }

        int index = 1;
        for (Map.Entry<Long, List<ExamSubmission>> entry : wrongQuestions) {
            Question question = questionMapper.selectById(entry.getKey());
            String qTitle = question != null && question.getTitle() != null ? question.getTitle() : "题目" + entry.getKey();
            int total = entry.getValue().size();
            long correct = entry.getValue().stream().filter(s -> s.getScore() != null && s.getScore() > 0).count();
            long wrong = total - correct;
            double rate = total > 0 ? (double) correct / total * 100 : 0;

            addCell(table, String.valueOf(index), normalFont, Element.ALIGN_CENTER);
            addCell(table, qTitle, normalFont, Element.ALIGN_LEFT);
            addCell(table, String.valueOf(wrong), normalFont, Element.ALIGN_CENTER);
            addCell(table, String.format("%.1f%%", rate), normalFont, Element.ALIGN_CENTER);
            index++;
        }

        document.add(table);
    }

    private void addClassSummaryPdf(Document document, List<Exam> exams, List<Homework> homeworks,
                                    List<ExamResult> examResults, List<HomeworkResult> homeworkResults,
                                    int studentCount, BaseFont baseFont, Font sectionFont, Font headerFont,
                                    Font normalFont, Font smallFont) throws DocumentException {
        Paragraph sectionTitle = new Paragraph("一、班级汇总统计", sectionFont);
        sectionTitle.setSpacingBefore(10);
        sectionTitle.setSpacingAfter(10);
        document.add(sectionTitle);

        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(60);
        table.setWidths(new float[]{2, 1});
        table.setHorizontalAlignment(Element.ALIGN_LEFT);

        String[][] data = {
                {"班级人数", String.valueOf(studentCount)},
                {"考试数量", String.valueOf(exams.size())},
                {"作业数量", String.valueOf(homeworks.size())},
                {"考试提交人次", String.valueOf(examResults.size())},
                {"作业提交人次", String.valueOf(homeworkResults.size())}
        };

        if (!examResults.isEmpty()) {
            double examAvg = examResults.stream()
                    .mapToInt(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                    .average().orElse(0);
            data = Arrays.copyOf(data, data.length + 1);
            data[data.length - 1] = new String[]{"考试平均分", String.format("%.1f", examAvg)};
        }

        if (!homeworkResults.isEmpty()) {
            double hwAvg = homeworkResults.stream()
                    .mapToInt(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                    .average().orElse(0);
            data = Arrays.copyOf(data, data.length + 1);
            data[data.length - 1] = new String[]{"作业平均分", String.format("%.1f", hwAvg)};
        }

        for (String[] row : data) {
            PdfPCell labelCell = new PdfPCell(new Phrase(row[0], headerFont));
            labelCell.setBackgroundColor(new Color(220, 220, 220));
            labelCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            labelCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            labelCell.setPadding(6);
            table.addCell(labelCell);

            PdfPCell valueCell = new PdfPCell(new Phrase(row[1], normalFont));
            valueCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            valueCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            valueCell.setPadding(6);
            table.addCell(valueCell);
        }

        document.add(table);
        document.add(new Paragraph(" ", smallFont));

        if (!exams.isEmpty()) {
            Paragraph examDetailTitle = new Paragraph("各考试概况", new Font(baseFont, 13, Font.BOLD));
            examDetailTitle.setSpacingBefore(10);
            examDetailTitle.setSpacingAfter(10);
            document.add(examDetailTitle);

            PdfPTable examTable = new PdfPTable(5);
            examTable.setWidthPercentage(100);
            examTable.setWidths(new float[]{3, 2, 2, 2, 2});

            String[] examHeaders = {"考试名称", "参考人数", "平均分", "最高分", "最低分"};
            for (String h : examHeaders) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
                cell.setBackgroundColor(new Color(220, 220, 220));
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
                cell.setPadding(6);
                examTable.addCell(cell);
            }

            for (Exam exam : exams) {
                List<ExamResult> examResultsForExam = examResults.stream()
                        .filter(r -> r.getExamId().equals(exam.getId()))
                        .collect(Collectors.toList());

                if (examResultsForExam.isEmpty()) continue;

                List<Integer> scores = examResultsForExam.stream()
                        .map(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                        .toList();

                addCell(examTable, exam.getName(), normalFont, Element.ALIGN_LEFT);
                addCell(examTable, String.valueOf(scores.size()), normalFont, Element.ALIGN_CENTER);
                addCell(examTable, String.format("%.1f", scores.stream().mapToInt(Integer::intValue).average().orElse(0)), normalFont, Element.ALIGN_CENTER);
                addCell(examTable, String.valueOf(scores.stream().mapToInt(Integer::intValue).max().orElse(0)), normalFont, Element.ALIGN_CENTER);
                addCell(examTable, String.valueOf(scores.stream().mapToInt(Integer::intValue).min().orElse(0)), normalFont, Element.ALIGN_CENTER);
            }

            document.add(examTable);
            document.add(new Paragraph(" ", smallFont));
        }
    }

    private void addClassStudentRankingPdf(Document document, List<Long> studentIds, List<Exam> exams,
                                           List<ExamResult> allExamResults, BaseFont baseFont, Font sectionFont,
                                           Font headerFont, Font normalFont, Font smallFont) throws DocumentException {
        Paragraph sectionTitle = new Paragraph("二、班级学生排名", sectionFont);
        sectionTitle.setSpacingBefore(10);
        sectionTitle.setSpacingAfter(10);
        document.add(sectionTitle);

        if (studentIds.isEmpty()) {
            document.add(new Paragraph("班级暂无学生", normalFont));
            return;
        }

        Map<Long, Integer> studentTotalScores = new HashMap<>();
        Map<Long, Integer> studentExamCount = new HashMap<>();
        for (Long sid : studentIds) {
            studentTotalScores.put(sid, 0);
            studentExamCount.put(sid, 0);
        }

        for (ExamResult result : allExamResults) {
            Long sid = result.getStudentId();
            int score = (result.getTotalScore() != null ? result.getTotalScore() : 0) + (result.getManualScore() != null ? result.getManualScore() : 0);
            studentTotalScores.merge(sid, score, Integer::sum);
            studentExamCount.merge(sid, 1, Integer::sum);
        }

        List<Map.Entry<Long, Integer>> sorted = studentTotalScores.entrySet().stream()
                .sorted(Map.Entry.<Long, Integer>comparingByValue().reversed())
                .collect(Collectors.toList());

        PdfPTable table = new PdfPTable(5);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1, 3, 3, 2, 2});

        String[] headers = {"排名", "用户名", "姓名", "总得分", "参考次数"};
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
            cell.setBackgroundColor(new Color(220, 220, 220));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            cell.setPadding(6);
            table.addCell(cell);
        }

        int rank = 1;
        for (Map.Entry<Long, Integer> entry : sorted) {
            ExamUser user = examUserMapper.selectById(entry.getKey());
            addCell(table, String.valueOf(rank), normalFont, Element.ALIGN_CENTER);
            addCell(table, user != null ? user.getUsername() : "未知", normalFont, Element.ALIGN_CENTER);
            addCell(table, user != null && user.getRealName() != null ? user.getRealName() : "未知", normalFont, Element.ALIGN_CENTER);
            addCell(table, String.valueOf(entry.getValue()), normalFont, Element.ALIGN_CENTER);
            addCell(table, String.valueOf(studentExamCount.getOrDefault(entry.getKey(), 0)), normalFont, Element.ALIGN_CENTER);
            rank++;
        }

        document.add(table);
    }

    private void addScoreOverviewWord(XWPFDocument doc, List<ExamResult> results, int totalScore) {
        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("一、成绩概况");
        headingRun.setBold(true);
        headingRun.setFontSize(16);

        if (results.isEmpty()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun r = p.createRun();
            r.setText("暂无成绩数据");
            return;
        }

        List<Integer> scores = results.stream()
                .map(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                .toList();

        double average = scores.stream().mapToInt(Integer::intValue).average().orElse(0);
        int max = scores.stream().mapToInt(Integer::intValue).max().orElse(0);
        int min = scores.stream().mapToInt(Integer::intValue).min().orElse(0);
        long passCount = scores.stream().filter(s -> s >= totalScore * 0.6).count();
        double passRate = (double) passCount / scores.size() * 100;

        XWPFTable table = doc.createTable(6, 2);
        setCellText(table, 0, 0, "参考人数");
        setCellText(table, 0, 1, String.valueOf(results.size()));
        setCellText(table, 1, 0, "平均分");
        setCellText(table, 1, 1, String.format("%.1f", average));
        setCellText(table, 2, 0, "最高分");
        setCellText(table, 2, 1, String.valueOf(max));
        setCellText(table, 3, 0, "最低分");
        setCellText(table, 3, 1, String.valueOf(min));
        setCellText(table, 4, 0, "及格人数");
        setCellText(table, 4, 1, String.valueOf(passCount));
        setCellText(table, 5, 0, "及格率");
        setCellText(table, 5, 1, String.format("%.1f%%", passRate));
    }

    private void addScoreDistributionWord(XWPFDocument doc, List<ExamResult> results, int totalScore) {
        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("二、分数段分布");
        headingRun.setBold(true);
        headingRun.setFontSize(16);

        if (results.isEmpty()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun r = p.createRun();
            r.setText("暂无数据");
            return;
        }

        List<Integer> scores = results.stream()
                .map(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                .toList();

        LinkedHashMap<String, Long> distribution = new LinkedHashMap<>();
        distribution.put("不及格(0-59%)", scores.stream().filter(s -> s < totalScore * 0.6).count());
        distribution.put("及格(60-69%)", scores.stream().filter(s -> s >= totalScore * 0.6 && s < totalScore * 0.7).count());
        distribution.put("中等(70-79%)", scores.stream().filter(s -> s >= totalScore * 0.7 && s < totalScore * 0.8).count());
        distribution.put("良好(80-89%)", scores.stream().filter(s -> s >= totalScore * 0.8 && s < totalScore * 0.9).count());
        distribution.put("优秀(90-100%)", scores.stream().filter(s -> s >= totalScore * 0.9).count());

        for (Map.Entry<String, Long> entry : distribution.entrySet()) {
            double percentage = (double) entry.getValue() / scores.size() * 100;
            XWPFParagraph p = doc.createParagraph();
            XWPFRun r = p.createRun();
            r.setText(entry.getKey() + "：" + entry.getValue() + "人（占比" + String.format("%.1f%%", percentage) + "）");
        }
    }

    private void addQuestionAnalysisWord(XWPFDocument doc, List<ExamSubmission> submissions) {
        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("三、题目分析");
        headingRun.setBold(true);
        headingRun.setFontSize(16);

        if (submissions.isEmpty()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun r = p.createRun();
            r.setText("暂无题目提交数据");
            return;
        }

        Map<Long, List<ExamSubmission>> byQuestion = submissions.stream()
                .collect(Collectors.groupingBy(ExamSubmission::getQuestionId));
        List<Long> sortedQuestionIds = byQuestion.keySet().stream().sorted().collect(Collectors.toList());

        XWPFTable table = doc.createTable(sortedQuestionIds.size() + 1, 4);
        setCellText(table, 0, 0, "序号");
        setCellText(table, 0, 1, "题目名称");
        setCellText(table, 0, 2, "提交人数");
        setCellText(table, 0, 3, "正确率");

        int index = 1;
        for (Long qId : sortedQuestionIds) {
            List<ExamSubmission> qSubmissions = byQuestion.get(qId);
            Question question = questionMapper.selectById(qId);
            String qTitle = question != null && question.getTitle() != null ? question.getTitle() : "题目" + qId;
            int total = qSubmissions.size();
            long correct = qSubmissions.stream().filter(s -> s.getScore() != null && s.getScore() > 0).count();
            double rate = total > 0 ? (double) correct / total * 100 : 0;

            setCellText(table, index, 0, String.valueOf(index));
            setCellText(table, index, 1, qTitle);
            setCellText(table, index, 2, String.valueOf(total));
            setCellText(table, index, 3, String.format("%.1f%%", rate));
            index++;
        }
    }

    private void addKnowledgeAnalysisWord(XWPFDocument doc, List<ExamSubmission> submissions) {
        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("四、知识点分析");
        headingRun.setBold(true);
        headingRun.setFontSize(16);

        if (submissions.isEmpty()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun r = p.createRun();
            r.setText("暂无知识点数据");
            return;
        }

        Map<String, List<ExamSubmission>> byKnowledge = new LinkedHashMap<>();
        for (ExamSubmission sub : submissions) {
            Question question = questionMapper.selectById(sub.getQuestionId());
            if (question == null || question.getKnowledgePoints() == null || question.getKnowledgePoints().isBlank()) {
                byKnowledge.computeIfAbsent("未分类", k -> new ArrayList<>()).add(sub);
            } else {
                String[] points = question.getKnowledgePoints().split("[,，;；]");
                for (String point : points) {
                    String trimmed = point.trim();
                    if (!trimmed.isEmpty()) {
                        byKnowledge.computeIfAbsent(trimmed, k -> new ArrayList<>()).add(sub);
                    }
                }
            }
        }

        XWPFTable table = doc.createTable(byKnowledge.size() + 1, 3);
        setCellText(table, 0, 0, "知识点");
        setCellText(table, 0, 1, "提交人次");
        setCellText(table, 0, 2, "掌握度");

        int rowIndex = 1;
        for (Map.Entry<String, List<ExamSubmission>> entry : byKnowledge.entrySet()) {
            List<ExamSubmission> subs = entry.getValue();
            int total = subs.size();
            long correct = subs.stream().filter(s -> s.getScore() != null && s.getScore() > 0).count();
            double mastery = total > 0 ? (double) correct / total * 100 : 0;

            setCellText(table, rowIndex, 0, entry.getKey());
            setCellText(table, rowIndex, 1, String.valueOf(total));
            setCellText(table, rowIndex, 2, String.format("%.1f%%", mastery));
            rowIndex++;
        }
    }

    private void addFrequentWrongQuestionsWord(XWPFDocument doc, List<ExamSubmission> submissions) {
        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("五、高频错题列表");
        headingRun.setBold(true);
        headingRun.setFontSize(16);

        if (submissions.isEmpty()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun r = p.createRun();
            r.setText("暂无错题数据");
            return;
        }

        Map<Long, List<ExamSubmission>> byQuestion = submissions.stream()
                .collect(Collectors.groupingBy(ExamSubmission::getQuestionId));

        List<Map.Entry<Long, List<ExamSubmission>>> sorted = byQuestion.entrySet().stream()
                .sorted((a, b) -> {
                    double rateA = a.getValue().isEmpty() ? 1.0 : (double) a.getValue().stream().filter(s -> s.getScore() != null && s.getScore() > 0).count() / a.getValue().size();
                    double rateB = b.getValue().isEmpty() ? 1.0 : (double) b.getValue().stream().filter(s -> s.getScore() != null && s.getScore() > 0).count() / b.getValue().size();
                    return Double.compare(rateA, rateB);
                })
                .collect(Collectors.toList());

        List<Map.Entry<Long, List<ExamSubmission>>> wrongQuestions = sorted.stream()
                .filter(e -> {
                    double rate = e.getValue().isEmpty() ? 1.0 : (double) e.getValue().stream().filter(s -> s.getScore() != null && s.getScore() > 0).count() / e.getValue().size();
                    return rate < 0.6;
                })
                .limit(10)
                .collect(Collectors.toList());

        if (wrongQuestions.isEmpty()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun r = p.createRun();
            r.setText("无高频错题（所有题目正确率均≥60%）");
            return;
        }

        XWPFTable table = doc.createTable(wrongQuestions.size() + 1, 4);
        setCellText(table, 0, 0, "序号");
        setCellText(table, 0, 1, "题目名称");
        setCellText(table, 0, 2, "错误人数");
        setCellText(table, 0, 3, "正确率");

        int index = 1;
        for (Map.Entry<Long, List<ExamSubmission>> entry : wrongQuestions) {
            Question question = questionMapper.selectById(entry.getKey());
            String qTitle = question != null && question.getTitle() != null ? question.getTitle() : "题目" + entry.getKey();
            int total = entry.getValue().size();
            long correct = entry.getValue().stream().filter(s -> s.getScore() != null && s.getScore() > 0).count();
            long wrong = total - correct;
            double rate = total > 0 ? (double) correct / total * 100 : 0;

            setCellText(table, index, 0, String.valueOf(index));
            setCellText(table, index, 1, qTitle);
            setCellText(table, index, 2, String.valueOf(wrong));
            setCellText(table, index, 3, String.format("%.1f%%", rate));
            index++;
        }
    }

    private void addClassSummaryWord(XWPFDocument doc, List<Exam> exams, List<Homework> homeworks,
                                     List<ExamResult> examResults, List<HomeworkResult> homeworkResults,
                                     int studentCount) {
        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("一、班级汇总统计");
        headingRun.setBold(true);
        headingRun.setFontSize(16);

        int rowCount = 5;
        if (!examResults.isEmpty()) rowCount++;
        if (!homeworkResults.isEmpty()) rowCount++;

        XWPFTable table = doc.createTable(rowCount, 2);
        int row = 0;
        setCellText(table, row, 0, "班级人数");
        setCellText(table, row, 1, String.valueOf(studentCount));
        row++;
        setCellText(table, row, 0, "考试数量");
        setCellText(table, row, 1, String.valueOf(exams.size()));
        row++;
        setCellText(table, row, 0, "作业数量");
        setCellText(table, row, 1, String.valueOf(homeworks.size()));
        row++;
        setCellText(table, row, 0, "考试提交人次");
        setCellText(table, row, 1, String.valueOf(examResults.size()));
        row++;
        setCellText(table, row, 0, "作业提交人次");
        setCellText(table, row, 1, String.valueOf(homeworkResults.size()));
        row++;

        if (!examResults.isEmpty()) {
            double examAvg = examResults.stream()
                    .mapToInt(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                    .average().orElse(0);
            setCellText(table, row, 0, "考试平均分");
            setCellText(table, row, 1, String.format("%.1f", examAvg));
            row++;
        }

        if (!homeworkResults.isEmpty()) {
            double hwAvg = homeworkResults.stream()
                    .mapToInt(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                    .average().orElse(0);
            setCellText(table, row, 0, "作业平均分");
            setCellText(table, row, 1, String.format("%.1f", hwAvg));
        }

        if (!exams.isEmpty()) {
            XWPFParagraph examDetailHeading = doc.createParagraph();
            XWPFRun examDetailRun = examDetailHeading.createRun();
            examDetailRun.setText("各考试概况");
            examDetailRun.setBold(true);
            examDetailRun.setFontSize(13);

            long examWithData = exams.stream()
                    .filter(e -> examResults.stream().anyMatch(r -> r.getExamId().equals(e.getId())))
                    .count();

            XWPFTable examTable = doc.createTable((int) examWithData + 1, 5);
            setCellText(examTable, 0, 0, "考试名称");
            setCellText(examTable, 0, 1, "参考人数");
            setCellText(examTable, 0, 2, "平均分");
            setCellText(examTable, 0, 3, "最高分");
            setCellText(examTable, 0, 4, "最低分");

            int examRow = 1;
            for (Exam exam : exams) {
                List<ExamResult> examResultsForExam = examResults.stream()
                        .filter(r -> r.getExamId().equals(exam.getId()))
                        .collect(Collectors.toList());

                if (examResultsForExam.isEmpty()) continue;

                List<Integer> scores = examResultsForExam.stream()
                        .map(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) + (r.getManualScore() != null ? r.getManualScore() : 0))
                        .toList();

                setCellText(examTable, examRow, 0, exam.getName());
                setCellText(examTable, examRow, 1, String.valueOf(scores.size()));
                setCellText(examTable, examRow, 2, String.format("%.1f", scores.stream().mapToInt(Integer::intValue).average().orElse(0)));
                setCellText(examTable, examRow, 3, String.valueOf(scores.stream().mapToInt(Integer::intValue).max().orElse(0)));
                setCellText(examTable, examRow, 4, String.valueOf(scores.stream().mapToInt(Integer::intValue).min().orElse(0)));
                examRow++;
            }
        }
    }

    private void addClassStudentRankingWord(XWPFDocument doc, List<Long> studentIds, List<Exam> exams,
                                            List<ExamResult> allExamResults) {
        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("二、班级学生排名");
        headingRun.setBold(true);
        headingRun.setFontSize(16);

        if (studentIds.isEmpty()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun r = p.createRun();
            r.setText("班级暂无学生");
            return;
        }

        Map<Long, Integer> studentTotalScores = new HashMap<>();
        Map<Long, Integer> studentExamCount = new HashMap<>();
        for (Long sid : studentIds) {
            studentTotalScores.put(sid, 0);
            studentExamCount.put(sid, 0);
        }

        for (ExamResult result : allExamResults) {
            Long sid = result.getStudentId();
            int score = (result.getTotalScore() != null ? result.getTotalScore() : 0) + (result.getManualScore() != null ? result.getManualScore() : 0);
            studentTotalScores.merge(sid, score, Integer::sum);
            studentExamCount.merge(sid, 1, Integer::sum);
        }

        List<Map.Entry<Long, Integer>> sorted = studentTotalScores.entrySet().stream()
                .sorted(Map.Entry.<Long, Integer>comparingByValue().reversed())
                .collect(Collectors.toList());

        XWPFTable table = doc.createTable(sorted.size() + 1, 5);
        setCellText(table, 0, 0, "排名");
        setCellText(table, 0, 1, "用户名");
        setCellText(table, 0, 2, "姓名");
        setCellText(table, 0, 3, "总得分");
        setCellText(table, 0, 4, "参考次数");

        int rank = 1;
        for (Map.Entry<Long, Integer> entry : sorted) {
            ExamUser user = examUserMapper.selectById(entry.getKey());
            setCellText(table, rank, 0, String.valueOf(rank));
            setCellText(table, rank, 1, user != null ? user.getUsername() : "未知");
            setCellText(table, rank, 2, user != null && user.getRealName() != null ? user.getRealName() : "未知");
            setCellText(table, rank, 3, String.valueOf(entry.getValue()));
            setCellText(table, rank, 4, String.valueOf(studentExamCount.getOrDefault(entry.getKey(), 0)));
            rank++;
        }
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

    private void setCellText(XWPFTable table, int row, int col, String text) {
        XWPFTableRow tableRow = table.getRow(row);
        if (tableRow == null) return;
        XWPFTableCell cell = tableRow.getCell(col);
        if (cell == null) return;
        cell.setText(text);
    }

    private void addPageBreak(XWPFDocument doc) {
        XWPFParagraph p = doc.createParagraph();
        p.setPageBreak(true);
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
