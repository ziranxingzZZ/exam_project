package com.example.backend.export;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.*;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
public class WordExportService {

    private final ExamResultMapper examResultMapper;
    private final HomeworkResultMapper homeworkResultMapper;
    private final ExamUserMapper userMapper;
    private final ExamMapper examMapper;
    private final HomeworkMapper homeworkMapper;

    public WordExportService(ExamResultMapper examResultMapper,
                             HomeworkResultMapper homeworkResultMapper,
                             ExamUserMapper userMapper,
                             ExamMapper examMapper,
                             HomeworkMapper homeworkMapper) {
        this.examResultMapper = examResultMapper;
        this.homeworkResultMapper = homeworkResultMapper;
        this.userMapper = userMapper;
        this.examMapper = examMapper;
        this.homeworkMapper = homeworkMapper;
    }

    public void exportExamResultsWord(ExamUserDetails actor, Long examId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        int totalScore = exam != null && exam.getTotalScore() != null ? exam.getTotalScore() : 100;

        List<ExamResult> results = examResultMapper.selectList(
                new QueryWrapper<ExamResult>().eq("exam_id", examId));

        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph title = doc.createParagraph();
            title.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun titleRun = title.createRun();
            titleRun.setText("考试成绩报告");
            titleRun.setBold(true);
            titleRun.setFontSize(18);

            addStatisticsSection(doc, results, totalScore);
            addStudentDetailSection(doc, results, totalScore);

            response.setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            response.setHeader("Content-Disposition", "attachment; filename=exam_results.docx");
            doc.write(response.getOutputStream());
        }
    }

    public void exportHomeworkResultsWord(ExamUserDetails actor, Long homeworkId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        Homework homework = homeworkMapper.selectById(homeworkId);
        int totalScore = homework != null && homework.getTotalScore() != null ? homework.getTotalScore() : 100;

        List<HomeworkResult> results = homeworkResultMapper.selectList(
                new QueryWrapper<HomeworkResult>().eq("homework_id", homeworkId));

        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph title = doc.createParagraph();
            title.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun titleRun = title.createRun();
            titleRun.setText("作业成绩报告");
            titleRun.setBold(true);
            titleRun.setFontSize(18);

            addHomeworkStatisticsSection(doc, results, totalScore);
            addHomeworkDetailSection(doc, results, totalScore);

            response.setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            response.setHeader("Content-Disposition", "attachment; filename=homework_results.docx");
            doc.write(response.getOutputStream());
        }
    }

    private void addStatisticsSection(XWPFDocument doc, List<ExamResult> results, int totalScore) {
        if (results.isEmpty()) return;

        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("统计摘要");
        headingRun.setBold(true);
        headingRun.setFontSize(14);

        double avg = results.stream().mapToInt(r -> r.getTotalScore() != null ? r.getTotalScore() : 0).average().orElse(0);
        int max = results.stream().mapToInt(r -> r.getTotalScore() != null ? r.getTotalScore() : 0).max().orElse(0);
        int min = results.stream().mapToInt(r -> r.getTotalScore() != null ? r.getTotalScore() : 0).min().orElse(0);
        long passCount = results.stream().filter(r -> {
            int s = r.getTotalScore() != null ? r.getTotalScore() : 0;
            return s >= totalScore * 0.6;
        }).count();
        double passRate = (double) passCount / results.size() * 100;

        XWPFTable table = doc.createTable(5, 2);
        setCellText(table, 0, 0, "参考人数");
        setCellText(table, 0, 1, String.valueOf(results.size()));
        setCellText(table, 1, 0, "平均分");
        setCellText(table, 1, 1, String.format("%.1f", avg));
        setCellText(table, 2, 0, "最高分");
        setCellText(table, 2, 1, String.valueOf(max));
        setCellText(table, 3, 0, "最低分");
        setCellText(table, 3, 1, String.valueOf(min));
        setCellText(table, 4, 0, "及格率");
        setCellText(table, 4, 1, String.format("%.1f%%", passRate));
    }

    private void addStudentDetailSection(XWPFDocument doc, List<ExamResult> results, int totalScore) {
        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("学生成绩明细");
        headingRun.setBold(true);
        headingRun.setFontSize(14);

        results.sort((a, b) -> {
            int sa = a.getTotalScore() != null ? a.getTotalScore() : 0;
            int sb = b.getTotalScore() != null ? b.getTotalScore() : 0;
            return Integer.compare(sb, sa);
        });

        XWPFTable table = doc.createTable(results.size() + 1, 4);
        setCellText(table, 0, 0, "排名");
        setCellText(table, 0, 1, "学生");
        setCellText(table, 0, 2, "总分");
        setCellText(table, 0, 3, "得分率");

        int rowIndex = 1;
        int rank = 0;
        int prevScore = -1;
        for (ExamResult r : results) {
            int score = r.getTotalScore() != null ? r.getTotalScore() : 0;
            if (score != prevScore) {
                rank = rowIndex;
                prevScore = score;
            }

            ExamUser user = userMapper.selectById(r.getStudentId());
            String name = user != null ? (user.getRealName() != null ? user.getRealName() : user.getUsername()) : "未知";

            setCellText(table, rowIndex, 0, String.valueOf(rank));
            setCellText(table, rowIndex, 1, name);
            setCellText(table, rowIndex, 2, String.valueOf(score));
            setCellText(table, rowIndex, 3, String.format("%.1f%%", totalScore > 0 ? (double) score / totalScore * 100 : 0));
            rowIndex++;
        }
    }

    private void addHomeworkStatisticsSection(XWPFDocument doc, List<HomeworkResult> results, int totalScore) {
        if (results.isEmpty()) return;

        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("统计摘要");
        headingRun.setBold(true);
        headingRun.setFontSize(14);

        double avg = results.stream().mapToInt(r -> r.getTotalScore() != null ? r.getTotalScore() : 0).average().orElse(0);
        int max = results.stream().mapToInt(r -> r.getTotalScore() != null ? r.getTotalScore() : 0).max().orElse(0);
        int min = results.stream().mapToInt(r -> r.getTotalScore() != null ? r.getTotalScore() : 0).min().orElse(0);

        XWPFTable table = doc.createTable(4, 2);
        setCellText(table, 0, 0, "提交人数");
        setCellText(table, 0, 1, String.valueOf(results.size()));
        setCellText(table, 1, 0, "平均分");
        setCellText(table, 1, 1, String.format("%.1f", avg));
        setCellText(table, 2, 0, "最高分");
        setCellText(table, 2, 1, String.valueOf(max));
        setCellText(table, 3, 0, "最低分");
        setCellText(table, 3, 1, String.valueOf(min));
    }

    private void addHomeworkDetailSection(XWPFDocument doc, List<HomeworkResult> results, int totalScore) {
        XWPFParagraph heading = doc.createParagraph();
        XWPFRun headingRun = heading.createRun();
        headingRun.setText("学生成绩明细");
        headingRun.setBold(true);
        headingRun.setFontSize(14);

        results.sort((a, b) -> {
            int sa = a.getTotalScore() != null ? a.getTotalScore() : 0;
            int sb = b.getTotalScore() != null ? b.getTotalScore() : 0;
            return Integer.compare(sb, sa);
        });

        XWPFTable table = doc.createTable(results.size() + 1, 4);
        setCellText(table, 0, 0, "排名");
        setCellText(table, 0, 1, "学生");
        setCellText(table, 0, 2, "总分");
        setCellText(table, 0, 3, "得分率");

        int rowIndex = 1;
        int rank = 0;
        int prevScore = -1;
        for (HomeworkResult r : results) {
            int score = r.getTotalScore() != null ? r.getTotalScore() : 0;
            if (score != prevScore) {
                rank = rowIndex;
                prevScore = score;
            }

            ExamUser user = userMapper.selectById(r.getStudentId());
            String name = user != null ? (user.getRealName() != null ? user.getRealName() : user.getUsername()) : "未知";

            setCellText(table, rowIndex, 0, String.valueOf(rank));
            setCellText(table, rowIndex, 1, name);
            setCellText(table, rowIndex, 2, String.valueOf(score));
            setCellText(table, rowIndex, 3, String.format("%.1f%%", totalScore > 0 ? (double) score / totalScore * 100 : 0));
            rowIndex++;
        }
    }

    private void setCellText(XWPFTable table, int row, int col, String text) {
        XWPFTableRow tableRow = table.getRow(row);
        if (tableRow == null) return;
        XWPFTableCell cell = tableRow.getCell(col);
        if (cell == null) return;
        cell.setText(text);
    }

    private void assertTeacherOrAdmin(ExamUserDetails actor) {
        if (actor.getRole() != com.example.backend.user.Role.TEACHER
                && actor.getRole() != com.example.backend.user.Role.SUPER_ADMIN) {
            throw new IllegalStateException("权限不足");
        }
    }
}
