package com.example.backend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.analytics.StudentAnalyticsService;
import com.example.backend.analytics.dto.StudentReportResponse;
import com.example.backend.common.Result;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.mapper.HomeworkMapper;
import com.example.backend.mapper.HomeworkResultMapper;
import com.example.backend.mapper.PracticeCompletionMapper;
import com.example.backend.mapper.PracticeSubmissionMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.practice.PracticeCompletion;
import com.example.backend.practice.PracticeSubmission;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/analytics")
@PreAuthorize("hasRole('STUDENT')")
public class AnalyticsController {

    private final PracticeCompletionMapper practiceCompletionMapper;
    private final PracticeSubmissionMapper practiceSubmissionMapper;
    private final QuestionMapper questionMapper;
    private final WrongQuestionService wrongQuestionService;
    private final ExamMapper examMapper;
    private final ExamResultMapper examResultMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkResultMapper homeworkResultMapper;
    private final StudentAnalyticsService studentAnalyticsService;

    public AnalyticsController(PracticeCompletionMapper practiceCompletionMapper,
                               PracticeSubmissionMapper practiceSubmissionMapper,
                               QuestionMapper questionMapper,
                               WrongQuestionService wrongQuestionService,
                               ExamMapper examMapper,
                               ExamResultMapper examResultMapper,
                               HomeworkMapper homeworkMapper,
                               HomeworkResultMapper homeworkResultMapper,
                               StudentAnalyticsService studentAnalyticsService) {
        this.practiceCompletionMapper = practiceCompletionMapper;
        this.practiceSubmissionMapper = practiceSubmissionMapper;
        this.questionMapper = questionMapper;
        this.wrongQuestionService = wrongQuestionService;
        this.examMapper = examMapper;
        this.examResultMapper = examResultMapper;
        this.homeworkMapper = homeworkMapper;
        this.homeworkResultMapper = homeworkResultMapper;
        this.studentAnalyticsService = studentAnalyticsService;
    }

    @GetMapping("/student/report")
    public Result<StudentReportResponse> getStudentReport() {
        Long userId = SecurityUtil.currentUserOrThrow().getUserId();
        StudentReportResponse report = studentAnalyticsService.getStudentReport(userId);
        return Result.ok("获取学习报告成功", report);
    }

    @GetMapping("/overview")
    public Result<Map<String, Object>> getOverview() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Long userId = user.getUserId();

        Map<String, Object> data = new HashMap<>();

        // 总题目数
        QueryWrapper<Question> qwQuestions = new QueryWrapper<>();
        qwQuestions.eq("deleted", 0);
        Long totalQuestions = questionMapper.selectCount(qwQuestions);
        data.put("totalQuestions", totalQuestions != null ? totalQuestions.intValue() : 0);

        // 已完成题目数
        QueryWrapper<PracticeCompletion> qwCompleted = new QueryWrapper<>();
        qwCompleted.eq("user_id", userId);
        Long completedCount = practiceCompletionMapper.selectCount(qwCompleted);
        data.put("completedCount", completedCount != null ? completedCount.intValue() : 0);

        // 完成率
        int total = totalQuestions != null ? totalQuestions.intValue() : 0;
        double completionRate = total > 0 ? (double) (completedCount != null ? completedCount : 0) / total * 100 : 0;
        data.put("completionRate", Math.round(completionRate * 10.0) / 10.0);

        // 错题数
        int wrongCount = wrongQuestionService.countWrongQuestions(userId, false);
        data.put("wrongCount", wrongCount);

        // 今日提交数
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrowStart = todayStart.plusDays(1);
        QueryWrapper<PracticeSubmission> qwToday = new QueryWrapper<>();
        qwToday.eq("user_id", userId)
               .ge("created_at", todayStart)
               .lt("created_at", tomorrowStart);
        Long todaySubmissions = practiceSubmissionMapper.selectCount(qwToday);
        data.put("todaySubmissions", todaySubmissions != null ? todaySubmissions.intValue() : 0);

        // 总提交数
        QueryWrapper<PracticeSubmission> qwTotal = new QueryWrapper<>();
        qwTotal.eq("user_id", userId);
        Long totalSubmissions = practiceSubmissionMapper.selectCount(qwTotal);
        data.put("totalSubmissions", totalSubmissions != null ? totalSubmissions.intValue() : 0);

        return Result.ok(data);
    }

    @GetMapping("/exam-scores")
    public Result<List<Map<String, Object>>> getExamScores() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Long userId = user.getUserId();

        List<ExamResult> results = examResultMapper.selectList(
                new QueryWrapper<ExamResult>().eq("student_id", userId).orderByAsc("exam_id"));

        List<Map<String, Object>> scoreList = new ArrayList<>();
        for (ExamResult result : results) {
            Exam exam = examMapper.selectById(result.getExamId());
            if (exam == null) continue;

            Map<String, Object> item = new HashMap<>();
            item.put("examId", result.getExamId());
            item.put("examName", exam.getName());
            item.put("score", result.getTotalScore() != null ? result.getTotalScore() : 0);
            item.put("totalScore", exam.getTotalScore());
            item.put("percentage", exam.getTotalScore() > 0 
                    ? Math.round((double) result.getTotalScore() / exam.getTotalScore() * 1000) / 10.0 
                    : 0);
            item.put("date", result.getCreatedAt() != null ? result.getCreatedAt().toString() : "");
            scoreList.add(item);
        }

        return Result.ok(scoreList);
    }

    @GetMapping("/homework-scores")
    public Result<List<Map<String, Object>>> getHomeworkScores() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Long userId = user.getUserId();

        List<HomeworkResult> results = homeworkResultMapper.selectList(
                new QueryWrapper<HomeworkResult>().eq("student_id", userId).orderByAsc("homework_id"));

        List<Map<String, Object>> scoreList = new ArrayList<>();
        for (HomeworkResult result : results) {
            Homework homework = homeworkMapper.selectById(result.getHomeworkId());
            if (homework == null || (homework.getDeleted() != null && homework.getDeleted() == 1)) continue;

            Map<String, Object> item = new HashMap<>();
            item.put("homeworkId", result.getHomeworkId());
            item.put("homeworkName", homework.getName());
            item.put("score", result.getTotalScore() != null ? result.getTotalScore() : 0);
            item.put("totalScore", homework.getTotalScore());
            item.put("percentage", homework.getTotalScore() > 0 
                    ? Math.round((double) result.getTotalScore() / homework.getTotalScore() * 1000) / 10.0 
                    : 0);
            item.put("date", result.getSubmittedAt() != null ? result.getSubmittedAt().toString() : "");
            scoreList.add(item);
        }

        return Result.ok(scoreList);
    }

    @GetMapping("/weekly-activity")
    public Result<List<Map<String, Object>>> getWeeklyActivity() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Long userId = user.getUserId();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime weekStart = now.minusDays(6).toLocalDate().atStartOfDay();

        QueryWrapper<PracticeSubmission> qw = new QueryWrapper<>();
        qw.eq("user_id", userId)
          .ge("created_at", weekStart);
        List<PracticeSubmission> submissions = practiceSubmissionMapper.selectList(qw);

        // 按日期统计
        Map<LocalDate, Integer> dateCounts = new HashMap<>();
        for (int i = 0; i < 7; i++) {
            LocalDate date = weekStart.plusDays(i).toLocalDate();
            dateCounts.put(date, 0);
        }

        for (PracticeSubmission submission : submissions) {
            LocalDate date = submission.getCreatedAt().toLocalDate();
            if (dateCounts.containsKey(date)) {
                dateCounts.put(date, dateCounts.get(date) + 1);
            }
        }

        // 转换为列表
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate date = weekStart.plusDays(i).toLocalDate();
            Map<String, Object> item = new HashMap<>();
            item.put("date", date.toString());
            item.put("count", dateCounts.get(date));
            item.put("label", getDayLabel(date));
            result.add(item);
        }

        return Result.ok(result);
    }

    @GetMapping("/difficulty-distribution")
    public Result<Map<String, Object>> getDifficultyDistribution() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Long userId = user.getUserId();

        // 获取所有题目
        QueryWrapper<Question> qwQuestions = new QueryWrapper<>();
        qwQuestions.eq("deleted", 0);
        List<Question> allQuestions = questionMapper.selectList(qwQuestions);

        // 获取已完成题目
        QueryWrapper<PracticeCompletion> qwCompleted = new QueryWrapper<>();
        qwCompleted.eq("user_id", userId);
        List<PracticeCompletion> completions = practiceCompletionMapper.selectList(qwCompleted);
        Set<Long> completedQuestionIds = completions.stream()
                .map(PracticeCompletion::getQuestionId)
                .collect(Collectors.toSet());

        // 统计难度分布
        Map<String, Integer> totalByDifficulty = new HashMap<>();
        Map<String, Integer> completedByDifficulty = new HashMap<>();

        for (Question q : allQuestions) {
            String difficulty = q.getDifficulty() != null ? q.getDifficulty().getValue() : "MEDIUM";
            totalByDifficulty.put(difficulty, totalByDifficulty.getOrDefault(difficulty, 0) + 1);

            if (completedQuestionIds.contains(q.getId())) {
                completedByDifficulty.put(difficulty, completedByDifficulty.getOrDefault(difficulty, 0) + 1);
            }
        }

        Map<String, Object> data = new HashMap<>();
        data.put("total", totalByDifficulty);
        data.put("completed", completedByDifficulty);

        return Result.ok(data);
    }

    @GetMapping("/knowledge-points")
    public Result<List<Map<String, Object>>> getKnowledgePoints() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Long userId = user.getUserId();

        // 获取所有题目
        QueryWrapper<Question> qwQuestions = new QueryWrapper<>();
        qwQuestions.eq("deleted", 0);
        List<Question> allQuestions = questionMapper.selectList(qwQuestions);

        // 获取已完成题目
        QueryWrapper<PracticeCompletion> qwCompleted = new QueryWrapper<>();
        qwCompleted.eq("user_id", userId);
        List<PracticeCompletion> completions = practiceCompletionMapper.selectList(qwCompleted);
        Set<Long> completedQuestionIds = completions.stream()
                .map(PracticeCompletion::getQuestionId)
                .collect(Collectors.toSet());

        // 获取错题
        List<WrongQuestion> wrongQuestions = wrongQuestionService.getWrongQuestions(userId, false);
        Set<Long> wrongQuestionIds = wrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());

        // 按知识点统计
        Map<String, Map<String, Integer>> knowledgeStats = new HashMap<>();

        for (Question q : allQuestions) {
            String kpStr = q.getKnowledgePoints();
            if (kpStr == null || kpStr.isBlank()) continue;

            String[] knowledgePoints = kpStr.split(",");
            for (String kp : knowledgePoints) {
                kp = kp.trim();
                if (kp.isBlank()) continue;

                knowledgeStats.putIfAbsent(kp, new HashMap<>());
                Map<String, Integer> stats = knowledgeStats.get(kp);
                stats.put("total", stats.getOrDefault("total", 0) + 1);

                if (completedQuestionIds.contains(q.getId())) {
                    stats.put("completed", stats.getOrDefault("completed", 0) + 1);
                }
                if (wrongQuestionIds.contains(q.getId())) {
                    stats.put("wrong", stats.getOrDefault("wrong", 0) + 1);
                }
            }
        }

        // 转换为列表
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, Map<String, Integer>> entry : knowledgeStats.entrySet()) {
            Map<String, Object> item = new HashMap<>();
            item.put("name", entry.getKey());
            item.put("total", entry.getValue().getOrDefault("total", 0));
            item.put("completed", entry.getValue().getOrDefault("completed", 0));
            item.put("wrong", entry.getValue().getOrDefault("wrong", 0));

            int total = entry.getValue().getOrDefault("total", 0);
            int completed = entry.getValue().getOrDefault("completed", 0);
            double masteryRate = total > 0 ? (double) completed / total * 100 : 0;
            item.put("masteryRate", Math.round(masteryRate * 10.0) / 10.0);

            result.add(item);
        }

        // 按完成率排序
        result.sort((a, b) -> {
            Object rateAObj = a.get("masteryRate");
            Object rateBObj = b.get("masteryRate");
            double rateA = rateAObj instanceof Double ? (Double) rateAObj : 0.0;
            double rateB = rateBObj instanceof Double ? (Double) rateBObj : 0.0;
            return Double.compare(rateA, rateB);
        });

        return Result.ok(result);
    }

    @GetMapping("/score-trend")
    public Result<List<Map<String, Object>>> getScoreTrend() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Long userId = user.getUserId();

        // 获取最近30天的提交
        LocalDateTime thirtyDaysAgo = LocalDate.now().minusDays(29).atStartOfDay();
        QueryWrapper<PracticeSubmission> qw = new QueryWrapper<>();
        qw.eq("user_id", userId)
          .ge("created_at", thirtyDaysAgo)
          .orderByAsc("created_at");
        List<PracticeSubmission> submissions = practiceSubmissionMapper.selectList(qw);

        // 按日期计算平均得分
        Map<LocalDate, List<Integer>> dailyScores = new HashMap<>();
        for (int i = 0; i < 30; i++) {
            LocalDate date = thirtyDaysAgo.plusDays(i).toLocalDate();
            dailyScores.put(date, new ArrayList<>());
        }

        for (PracticeSubmission submission : submissions) {
            LocalDate date = submission.getCreatedAt().toLocalDate();
            if (dailyScores.containsKey(date) && submission.getScore() != null) {
                dailyScores.get(date).add(submission.getScore());
            }
        }

        // 计算每日平均分
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            LocalDate date = thirtyDaysAgo.plusDays(i).toLocalDate();
            List<Integer> scores = dailyScores.get(date);

            Map<String, Object> item = new HashMap<>();
            item.put("date", date.toString());
            item.put("label", date.getMonthValue() + "/" + date.getDayOfMonth());

            if (!scores.isEmpty()) {
                double avgScore = scores.stream().mapToInt(Integer::intValue).average().orElse(0);
                item.put("score", Math.round(avgScore * 10.0) / 10.0);
            } else {
                item.put("score", null);
            }

            result.add(item);
        }

        return Result.ok(result);
    }

    private String getDayLabel(LocalDate date) {
        String[] days = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
        return days[date.getDayOfWeek().getValue() % 7];
    }
}
