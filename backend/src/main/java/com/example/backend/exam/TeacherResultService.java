package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.mapper.ExamSubmissionMapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.notification.NotificationService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TeacherResultService {
    private final ExamService examService;
    private final ExamResultMapper resultMapper;
    private final ExamSubmissionMapper submissionMapper;
    private final ExamUserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    public TeacherResultService(ExamService examService, ExamResultMapper resultMapper, ExamSubmissionMapper submissionMapper, ExamUserMapper userMapper, ObjectMapper objectMapper, NotificationService notificationService) {
        this.examService = examService;
        this.resultMapper = resultMapper;
        this.submissionMapper = submissionMapper;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
    }

    public List<Map<String, Object>> listResults(ExamUserDetails actor, Long examId) {
        assertTeacherOrAdmin(actor);
        Exam exam = examService.getForEdit(actor, examId);
        List<ExamResult> results = resultMapper.selectList(new QueryWrapper<ExamResult>().eq("exam_id", exam.getId()));
        return results.stream().map(r -> {
            ExamUser u = userMapper.selectById(r.getStudentId());
            String username = u == null ? null : u.getUsername();
            int totalScore = r.getTotalScore() != null ? r.getTotalScore() : 0;
            Integer manualScore = r.getManualScore();
            int finalScore = manualScore != null ? manualScore : totalScore;
            Map<String, Object> item = new HashMap<>();
            item.put("studentId", r.getStudentId());
            item.put("username", username);
            item.put("totalScore", totalScore);
            item.put("manualScore", manualScore);
            item.put("finalScore", finalScore);
            return item;
        }).toList();
    }

    public PageResult<Map<String, Object>> listResultsPaged(ExamUserDetails actor, Long examId, long page, long size) {
        assertTeacherOrAdmin(actor);
        Exam exam = examService.getForEdit(actor, examId);
        Page<ExamResult> pageResult = resultMapper.selectPage(new Page<>(page, size),
                new QueryWrapper<ExamResult>().eq("exam_id", exam.getId()).orderByDesc("total_score"));
        List<Map<String, Object>> records = pageResult.getRecords().stream().map(r -> {
            ExamUser u = userMapper.selectById(r.getStudentId());
            String username = u == null ? null : u.getUsername();
            int totalScore = r.getTotalScore() != null ? r.getTotalScore() : 0;
            Integer manualScore = r.getManualScore();
            int finalScore = manualScore != null ? manualScore : totalScore;
            Map<String, Object> item = new HashMap<>();
            item.put("studentId", r.getStudentId());
            item.put("username", username);
            item.put("totalScore", totalScore);
            item.put("manualScore", manualScore);
            item.put("finalScore", finalScore);
            return item;
        }).toList();
        return PageResult.ok(records, pageResult.getTotal(), page, size);
    }

    public void setManualScore(ExamUserDetails actor, Long examId, Long studentId, Integer manualScore) {
        assertTeacherOrAdmin(actor);
        Exam exam = examService.getForEdit(actor, examId);
        ExamResult result = resultMapper.selectOne(new QueryWrapper<ExamResult>()
                .eq("exam_id", exam.getId())
                .eq("student_id", studentId));
        if (result == null) {
            throw new IllegalArgumentException("成绩不存在");
        }
        result.setManualScore(manualScore);
        resultMapper.updateById(result);

        // 发送成绩通知给学生
        int finalScore = manualScore != null ? manualScore : (result.getTotalScore() != null ? result.getTotalScore() : 0);
        notificationService.sendGradeNotification(
            studentId, "考试", exam.getName(),
            finalScore, "EXAM", examId);
    }

    public List<Map<String, Object>> listSubmissions(ExamUserDetails actor, Long examId, Long studentId) {
        assertTeacherOrAdmin(actor);
        Exam exam = examService.getForEdit(actor, examId);
        QueryWrapper<ExamSubmission> qw = new QueryWrapper<ExamSubmission>().eq("exam_id", exam.getId());
        if (studentId != null) {
            qw.eq("student_id", studentId);
        }
        List<ExamSubmission> submissions = submissionMapper.selectList(qw.orderByDesc("created_at"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (ExamSubmission s : submissions) {
            ExamUser u = userMapper.selectById(s.getStudentId());
            Map<String, Object> item = new HashMap<>();
            item.put("id", s.getId());
            item.put("studentId", s.getStudentId());
            item.put("username", u == null ? null : u.getUsername());
            item.put("questionId", s.getQuestionId());
            item.put("languageId", s.getLanguageId());
            item.put("status", s.getStatus());
            item.put("score", s.getScore());
            item.put("selectedOption", s.getSelectedOption());
            item.put("sourceCode", s.getSourceCode());
            item.put("createdAt", s.getCreatedAt());
            item.put("detail", parseJson(s.getDetailJson()));
            out.add(item);
        }
        return out;
    }

    public byte[] exportExcel(ExamUserDetails actor, Long examId) {
        List<Map<String, Object>> rows = listResults(actor, examId);
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("results");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("studentId");
            header.createCell(1).setCellValue("username");
            header.createCell(2).setCellValue("totalScore");
            header.createCell(3).setCellValue("manualScore");
            header.createCell(4).setCellValue("finalScore");

            int r = 1;
            for (Map<String, Object> item : rows) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(item.get("studentId") == null ? "" : item.get("studentId").toString());
                row.createCell(1).setCellValue(item.get("username") == null ? "" : item.get("username").toString());
                row.createCell(2).setCellValue(item.get("totalScore") == null ? "" : item.get("totalScore").toString());
                row.createCell(3).setCellValue(item.get("manualScore") == null ? "" : item.get("manualScore").toString());
                row.createCell(4).setCellValue(item.get("finalScore") == null ? "" : item.get("finalScore").toString());
            }
            workbook.write(baos);
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("导出失败", e);
        }
    }

    private Object parseJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return null;
        }
    }

    private static void assertTeacherOrAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权限");
        }
    }
}
