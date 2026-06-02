package com.example.backend.export;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.*;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ExportService {

    private final ExamMapper examMapper;
    private final ExamResultMapper examResultMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkResultMapper homeworkResultMapper;
    private final ExamUserMapper userMapper;
    private final QuestionMapper questionMapper;

    public ExportService(
            ExamMapper examMapper,
            ExamResultMapper examResultMapper,
            HomeworkMapper homeworkMapper,
            HomeworkResultMapper homeworkResultMapper,
            ExamUserMapper userMapper,
            QuestionMapper questionMapper) {
        this.examMapper = examMapper;
        this.examResultMapper = examResultMapper;
        this.homeworkMapper = homeworkMapper;
        this.homeworkResultMapper = homeworkResultMapper;
        this.userMapper = userMapper;
        this.questionMapper = questionMapper;
    }

    public void exportExamResults(ExamUserDetails actor, Long examId, HttpServletResponse response) throws IOException {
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

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("考试成绩");

            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle dateStyle = workbook.createCellStyle();
            CreationHelper creationHelper = workbook.getCreationHelper();
            dateStyle.setDataFormat(creationHelper.createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss"));

            Row headerRow = sheet.createRow(0);
            String[] headers = {"排名", "学生ID", "用户名", "姓名", "分数", "自动判分", "人工分", "提交时间"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            results.sort((a, b) -> {
                int scoreA = (a.getTotalScore() != null ? a.getTotalScore() : 0) + (a.getManualScore() != null ? a.getManualScore() : 0);
                int scoreB = (b.getTotalScore() != null ? b.getTotalScore() : 0) + (b.getManualScore() != null ? b.getManualScore() : 0);
                return Integer.compare(scoreB, scoreA);
            });

            int rowIndex = 1;
            int rank = 0;
            int prevScore = -1;
            int sameRankCount = 0;
            for (ExamResult result : results) {
                Row row = sheet.createRow(rowIndex);

                ExamUser user = userMapper.selectById(result.getStudentId());

                int totalScore = (result.getTotalScore() != null ? result.getTotalScore() : 0)
                        + (result.getManualScore() != null ? result.getManualScore() : 0);

                if (totalScore != prevScore) {
                    rank = rowIndex;
                    prevScore = totalScore;
                }

                row.createCell(0).setCellValue(rank);
                row.createCell(1).setCellValue(result.getStudentId());
                row.createCell(2).setCellValue(user != null ? user.getUsername() : "未知");
                row.createCell(3).setCellValue(user != null ? user.getRealName() : "未知");
                row.createCell(4).setCellValue(totalScore);
                row.createCell(5).setCellValue(result.getTotalScore() != null ? result.getTotalScore() : 0);
                row.createCell(6).setCellValue(result.getManualScore() != null ? result.getManualScore() : 0);

                Cell timeCell = row.createCell(7);
                if (result.getCreatedAt() != null) {
                    timeCell.setCellValue(result.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                } else {
                    timeCell.setCellValue("-");
                }

                rowIndex++;
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            addStatisticsSheet(workbook, results, exam.getTotalScore());

            setResponseHeaders(response, "考试成绩_" + exam.getName() + "_" + formatDate(LocalDateTime.now()) + ".xlsx");
            workbook.write(response.getOutputStream());
        }
    }

    public void exportHomeworkResults(ExamUserDetails actor, Long homeworkId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        Homework homework = homeworkMapper.selectById(homeworkId);
        if (homework == null || (homework.getDeleted() != null && homework.getDeleted() == 1)) {
            throw new IllegalArgumentException("作业不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权导出");
        }

        List<HomeworkResult> results = homeworkResultMapper.selectList(
                new QueryWrapper<HomeworkResult>().eq("homework_id", homeworkId));

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("作业成绩");

            CellStyle headerStyle = createHeaderStyle(workbook);

            Row headerRow = sheet.createRow(0);
            String[] headers = {"排名", "学生ID", "用户名", "姓名", "分数", "自动判分", "人工分", "提交次数", "提交时间"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            results.sort((a, b) -> {
                int scoreA = (a.getTotalScore() != null ? a.getTotalScore() : 0) + (a.getManualScore() != null ? a.getManualScore() : 0);
                int scoreB = (b.getTotalScore() != null ? b.getTotalScore() : 0) + (b.getManualScore() != null ? b.getManualScore() : 0);
                return Integer.compare(scoreB, scoreA);
            });

            int rowIndex = 1;
            int rank = 0;
            int prevScore = -1;
            for (HomeworkResult result : results) {
                Row row = sheet.createRow(rowIndex);

                ExamUser user = userMapper.selectById(result.getStudentId());

                int totalScore = (result.getTotalScore() != null ? result.getTotalScore() : 0)
                        + (result.getManualScore() != null ? result.getManualScore() : 0);

                if (totalScore != prevScore) {
                    rank = rowIndex;
                    prevScore = totalScore;
                }

                row.createCell(0).setCellValue(rank);
                row.createCell(1).setCellValue(result.getStudentId());
                row.createCell(2).setCellValue(user != null ? user.getUsername() : "未知");
                row.createCell(3).setCellValue(user != null ? user.getRealName() : "未知");
                row.createCell(4).setCellValue(totalScore);
                row.createCell(5).setCellValue(result.getAutoScore() != null ? result.getAutoScore() : 0);
                row.createCell(6).setCellValue(result.getManualScore() != null ? result.getManualScore() : 0);
                row.createCell(7).setCellValue(result.getSubmitCount() != null ? result.getSubmitCount() : 0);

                Cell timeCell = row.createCell(8);
                if (result.getSubmittedAt() != null) {
                    timeCell.setCellValue(result.getSubmittedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                } else {
                    timeCell.setCellValue("-");
                }

                rowIndex++;
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            setResponseHeaders(response, "作业成绩_" + homework.getName() + "_" + formatDate(LocalDateTime.now()) + ".xlsx");
            workbook.write(response.getOutputStream());
        }
    }

    private void addStatisticsSheet(Workbook workbook, List<ExamResult> results, int totalScore) {
        Sheet sheet = workbook.createSheet("统计分析");

        if (results.isEmpty()) {
            Row row = sheet.createRow(0);
            row.createCell(0).setCellValue("暂无数据");
            return;
        }

        List<Integer> scores = results.stream()
                .map(r -> (r.getTotalScore() != null ? r.getTotalScore() : 0) 
                        + (r.getManualScore() != null ? r.getManualScore() : 0))
                .toList();

        double average = scores.stream().mapToInt(Integer::intValue).average().orElse(0);
        int max = scores.stream().mapToInt(Integer::intValue).max().orElse(0);
        int min = scores.stream().mapToInt(Integer::intValue).min().orElse(0);
        long passCount = scores.stream().filter(s -> s >= totalScore * 0.6).count();
        double passRate = (double) passCount / scores.size() * 100;

        CellStyle headerStyle = createHeaderStyle(workbook);

        Row headerRow = sheet.createRow(0);
        headerRow.createCell(0).setCellValue("统计项目");
        headerRow.createCell(1).setCellValue("数值");
        headerRow.createCell(0).setCellStyle(headerStyle);
        headerRow.createCell(1).setCellStyle(headerStyle);

        int rowNum = 1;
        addStatRow(sheet, rowNum++, "参考人数", String.valueOf(results.size()));
        addStatRow(sheet, rowNum++, "平均分", String.format("%.1f", average));
        addStatRow(sheet, rowNum++, "最高分", String.valueOf(max));
        addStatRow(sheet, rowNum++, "最低分", String.valueOf(min));
        addStatRow(sheet, rowNum++, "及格人数", String.valueOf(passCount));
        addStatRow(sheet, rowNum++, "及格率", String.format("%.1f%%", passRate));

        Map<String, Long> distribution = new LinkedHashMap<>();
        distribution.put("0-59分", scores.stream().filter(s -> s < totalScore * 0.6).count());
        distribution.put("60-69分", scores.stream().filter(s -> s >= totalScore * 0.6 && s < totalScore * 0.7).count());
        distribution.put("70-79分", scores.stream().filter(s -> s >= totalScore * 0.7 && s < totalScore * 0.8).count());
        distribution.put("80-89分", scores.stream().filter(s -> s >= totalScore * 0.8 && s < totalScore * 0.9).count());
        distribution.put("90-100分", scores.stream().filter(s -> s >= totalScore * 0.9).count());

        rowNum++;
        Row distHeader = sheet.createRow(rowNum++);
        distHeader.createCell(0).setCellValue("分数段分布");
        distHeader.createCell(1).setCellValue("人数");
        distHeader.createCell(0).setCellStyle(headerStyle);
        distHeader.createCell(1).setCellStyle(headerStyle);

        for (Map.Entry<String, Long> entry : distribution.entrySet()) {
            Row row = sheet.createRow(rowNum++);
            row.createCell(0).setCellValue(entry.getKey());
            row.createCell(1).setCellValue(entry.getValue());
        }

        for (int i = 0; i < 2; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private void addStatRow(Sheet sheet, int rowNum, String label, String value) {
        Row row = sheet.createRow(rowNum);
        row.createCell(0).setCellValue(label);
        row.createCell(1).setCellValue(value);
    }

    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setAlignment(HorizontalAlignment.CENTER);
        
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        
        return style;
    }

    private void setResponseHeaders(HttpServletResponse response, String filename) {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        response.setHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(filename, StandardCharsets.UTF_8));
    }

    private String formatDate(LocalDateTime dateTime) {
        return dateTime.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
    }

    public void exportQuestions(ExamUserDetails actor, Long courseId, HttpServletResponse response) throws IOException {
        assertTeacherOrAdmin(actor);
        QueryWrapper<Question> qw = new QueryWrapper<Question>().eq("deleted", 0);
        if (!isAdmin(actor)) {
            qw.eq("created_by", actor.getUserId());
        }
        if (courseId != null) {
            qw.eq("course_id", courseId);
        }
        List<Question> questions = questionMapper.selectList(qw.orderByDesc("id"));

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("题库数据");

            CellStyle headerStyle = createHeaderStyle(workbook);
            Row headerRow = sheet.createRow(0);
            String[] headers = {"ID", "题型", "标题", "难度", "知识点", "时间限制(ms)", "内存限制(MB)", "是否发布", "创建时间"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIndex = 1;
            for (Question q : questions) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(q.getId());
                row.createCell(1).setCellValue(q.getType() != null ? q.getType().name() : "");
                row.createCell(2).setCellValue(q.getTitle() != null ? q.getTitle() : "");
                row.createCell(3).setCellValue(q.getDifficulty() != null ? q.getDifficulty().name() : "");
                row.createCell(4).setCellValue(q.getKnowledgePoints() != null ? q.getKnowledgePoints() : "");
                row.createCell(5).setCellValue(q.getTimeLimitMs() != null ? q.getTimeLimitMs() : 0);
                row.createCell(6).setCellValue(q.getMemoryLimitMb() != null ? q.getMemoryLimitMb() : 0);
                row.createCell(7).setCellValue(Integer.valueOf(1).equals(q.getPublished()) ? "已发布" : "未发布");
                row.createCell(8).setCellValue(q.getCreatedAt() != null ? q.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : "");
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            setResponseHeaders(response, "题库数据_" + formatDate(LocalDateTime.now()) + ".xlsx");
            workbook.write(response.getOutputStream());
        }
    }

    public void exportExamRecords(ExamUserDetails actor, Long examId, HttpServletResponse response) throws IOException {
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

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("考试记录");

            CellStyle headerStyle = createHeaderStyle(workbook);
            Row headerRow = sheet.createRow(0);
            String[] headers = {"学生ID", "用户名", "姓名", "总分", "数据完整性", "提交时间"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIndex = 1;
            for (ExamResult result : results) {
                Row row = sheet.createRow(rowIndex++);
                ExamUser user = userMapper.selectById(result.getStudentId());
                row.createCell(0).setCellValue(result.getStudentId());
                row.createCell(1).setCellValue(user != null ? user.getUsername() : "未知");
                row.createCell(2).setCellValue(user != null ? user.getRealName() : "未知");
                row.createCell(3).setCellValue(result.getTotalScore() != null ? result.getTotalScore() : 0);
                row.createCell(4).setCellValue(result.getDataHash() != null ? "已校验" : "未校验");
                row.createCell(5).setCellValue(result.getCreatedAt() != null ? result.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : "");
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            setResponseHeaders(response, "考试记录_" + exam.getName() + "_" + formatDate(LocalDateTime.now()) + ".xlsx");
            workbook.write(response.getOutputStream());
        }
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
