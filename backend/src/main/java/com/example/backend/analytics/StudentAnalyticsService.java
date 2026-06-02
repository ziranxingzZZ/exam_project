package com.example.backend.analytics;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.analytics.dto.StudentReportResponse;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamResult;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.*;
import com.example.backend.practice.PracticeCompletion;
import com.example.backend.practice.PracticeSubmission;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Question;
import com.example.backend.user.ExamUser;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StudentAnalyticsService {

    private final ExamResultMapper examResultMapper;
    private final HomeworkResultMapper homeworkResultMapper;
    private final ExamMapper examMapper;
    private final HomeworkMapper homeworkMapper;
    private final WrongQuestionService wrongQuestionService;
    private final QuestionMapper questionMapper;
    private final ExamUserMapper examUserMapper;
    private final PracticeCompletionMapper practiceCompletionMapper;
    private final PracticeSubmissionMapper practiceSubmissionMapper;

    public StudentAnalyticsService(
            ExamResultMapper examResultMapper,
            HomeworkResultMapper homeworkResultMapper,
            ExamMapper examMapper,
            HomeworkMapper homeworkMapper,
            WrongQuestionService wrongQuestionService,
            QuestionMapper questionMapper,
            ExamUserMapper examUserMapper,
            PracticeCompletionMapper practiceCompletionMapper,
            PracticeSubmissionMapper practiceSubmissionMapper) {
        this.examResultMapper = examResultMapper;
        this.homeworkResultMapper = homeworkResultMapper;
        this.examMapper = examMapper;
        this.homeworkMapper = homeworkMapper;
        this.wrongQuestionService = wrongQuestionService;
        this.questionMapper = questionMapper;
        this.examUserMapper = examUserMapper;
        this.practiceCompletionMapper = practiceCompletionMapper;
        this.practiceSubmissionMapper = practiceSubmissionMapper;
    }

    public StudentReportResponse getStudentReport(Long userId) {
        ExamUser user = examUserMapper.selectById(userId);
        String username = user != null ? user.getUsername() : "";
        String realName = user != null ? user.getRealName() : "";

        // 1. 获取考试结果
        List<ExamResult> examResults = examResultMapper.selectList(
                new QueryWrapper<ExamResult>().eq("student_id", userId));

        // 2. 获取作业结果
        List<HomeworkResult> homeworkResults = homeworkResultMapper.selectList(
                new QueryWrapper<HomeworkResult>().eq("student_id", userId));

        // 3. 获取错题
        List<WrongQuestion> wrongQuestions = wrongQuestionService.getWrongQuestions(userId, true);
        List<WrongQuestion> unmasteredWrongQuestions = wrongQuestionService.getWrongQuestions(userId, false);

        // 4. 获取练习完成和提交数据
        List<PracticeCompletion> completions = practiceCompletionMapper.selectList(
                new QueryWrapper<PracticeCompletion>().eq("user_id", userId));
        List<PracticeSubmission> submissions = practiceSubmissionMapper.selectList(
                new QueryWrapper<PracticeSubmission>().eq("user_id", userId));

        // 构建总体统计
        StudentReportResponse.OverallStats overallStats = buildOverallStats(
                examResults, homeworkResults, wrongQuestions, unmasteredWrongQuestions, submissions);

        // 构建成绩趋势
        List<StudentReportResponse.ScoreTrendItem> scoreTrend = buildScoreTrend(examResults, homeworkResults);

        // 构建知识点掌握
        List<StudentReportResponse.KnowledgePointItem> knowledgePoints = buildKnowledgePoints(
                completions, wrongQuestions);

        // 构建错题分布
        StudentReportResponse.WrongQuestionDistribution wrongDist = buildWrongQuestionDistribution(
                wrongQuestions, unmasteredWrongQuestions);

        // 生成学习建议
        List<String> studySuggestions = generateStudySuggestions(overallStats, knowledgePoints);

        return new StudentReportResponse(
                userId, username, realName,
                overallStats, scoreTrend, knowledgePoints, wrongDist, studySuggestions);
    }

    private StudentReportResponse.OverallStats buildOverallStats(
            List<ExamResult> examResults,
            List<HomeworkResult> homeworkResults,
            List<WrongQuestion> allWrongQuestions,
            List<WrongQuestion> unmasteredWrongQuestions,
            List<PracticeSubmission> submissions) {

        int totalExams = examResults.size();
        int totalHomework = homeworkResults.size();

        // 计算考试平均分和最高分（百分比制）
        List<Double> examPercentages = new ArrayList<>();
        double highestScore = 0;

        for (ExamResult er : examResults) {
            Exam exam = examMapper.selectById(er.getExamId());
            if (exam == null || exam.getTotalScore() == null || exam.getTotalScore() <= 0) continue;
            double score = er.getTotalScore() != null ? er.getTotalScore() : 0;
            double percentage = score / exam.getTotalScore() * 100;
            examPercentages.add(percentage);
            if (percentage > highestScore) {
                highestScore = percentage;
            }
        }

        // 计算作业平均分和最高分
        for (HomeworkResult hr : homeworkResults) {
            Homework hw = homeworkMapper.selectById(hr.getHomeworkId());
            if (hw == null || hw.getTotalScore() == null || hw.getTotalScore() <= 0) continue;
            if (hw.getDeleted() != null && hw.getDeleted() == 1) continue;
            double score = hr.getTotalScore() != null ? hr.getTotalScore() : 0;
            double percentage = score / hw.getTotalScore() * 100;
            examPercentages.add(percentage);
            if (percentage > highestScore) {
                highestScore = percentage;
            }
        }

        double averageScore = examPercentages.isEmpty() ? 0
                : Math.round(examPercentages.stream().mapToDouble(Double::doubleValue).average().orElse(0) * 10.0) / 10.0;
        highestScore = Math.round(highestScore * 10.0) / 10.0;

        // 及格率（60%为及格线）
        long passCount = examPercentages.stream().filter(p -> p >= 60).count();
        double passRate = examPercentages.isEmpty() ? 0
                : Math.round((double) passCount / examPercentages.size() * 100 * 10.0) / 10.0;

        // 错题统计
        int totalWrongQuestions = allWrongQuestions.size();
        int masteredWrongQuestions = totalWrongQuestions - unmasteredWrongQuestions.size();

        // 正确率（基于练习提交）
        long totalSubmissions = submissions.size();
        long correctSubmissions = submissions.stream()
                .filter(s -> "AC".equals(s.getStatus()) || (s.getScore() != null && s.getScore() > 0))
                .count();
        double accuracyRate = totalSubmissions > 0
                ? Math.round((double) correctSubmissions / totalSubmissions * 100 * 10.0) / 10.0
                : 0;

        return new StudentReportResponse.OverallStats(
                totalExams, totalHomework, averageScore, highestScore, passRate,
                totalWrongQuestions, masteredWrongQuestions, accuracyRate);
    }

    private List<StudentReportResponse.ScoreTrendItem> buildScoreTrend(
            List<ExamResult> examResults,
            List<HomeworkResult> homeworkResults) {

        List<StudentReportResponse.ScoreTrendItem> trend = new ArrayList<>();

        // 考试成绩
        for (ExamResult er : examResults) {
            Exam exam = examMapper.selectById(er.getExamId());
            if (exam == null) continue;
            String date = er.getCreatedAt() != null ? er.getCreatedAt().toLocalDate().toString() : "";
            double score = er.getTotalScore() != null ? er.getTotalScore() : 0;
            double totalScore = exam.getTotalScore() != null ? exam.getTotalScore() : 0;
            trend.add(new StudentReportResponse.ScoreTrendItem(date, exam.getName(), score, totalScore, "exam"));
        }

        // 作业成绩
        for (HomeworkResult hr : homeworkResults) {
            Homework hw = homeworkMapper.selectById(hr.getHomeworkId());
            if (hw == null || (hw.getDeleted() != null && hw.getDeleted() == 1)) continue;
            String date = hr.getSubmittedAt() != null ? hr.getSubmittedAt().toLocalDate().toString() : "";
            double score = hr.getTotalScore() != null ? hr.getTotalScore() : 0;
            double totalScore = hw.getTotalScore() != null ? hw.getTotalScore() : 0;
            trend.add(new StudentReportResponse.ScoreTrendItem(date, hw.getName(), score, totalScore, "homework"));
        }

        // 按日期排序
        trend.sort(Comparator.comparing(StudentReportResponse.ScoreTrendItem::date));

        return trend;
    }

    private List<StudentReportResponse.KnowledgePointItem> buildKnowledgePoints(
            List<PracticeCompletion> completions,
            List<WrongQuestion> allWrongQuestions) {

        // 获取所有题目
        List<Question> allQuestions = questionMapper.selectList(
                new QueryWrapper<Question>().eq("deleted", 0));

        Set<Long> completedQuestionIds = completions.stream()
                .map(PracticeCompletion::getQuestionId)
                .collect(Collectors.toSet());

        Set<Long> wrongQuestionIds = allWrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());

        // 按知识点统计
        Map<String, int[]> kpStats = new HashMap<>(); // [total, correct]

        for (Question q : allQuestions) {
            String kpStr = q.getKnowledgePoints();
            if (kpStr == null || kpStr.isBlank()) continue;

            String[] knowledgePoints = kpStr.split(",");
            for (String kp : knowledgePoints) {
                kp = kp.trim();
                if (kp.isBlank()) continue;

                kpStats.putIfAbsent(kp, new int[]{0, 0});
                int[] stats = kpStats.get(kp);
                stats[0]++; // total

                if (completedQuestionIds.contains(q.getId()) && !wrongQuestionIds.contains(q.getId())) {
                    stats[1]++; // correct (completed and not wrong)
                }
            }
        }

        List<StudentReportResponse.KnowledgePointItem> result = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : kpStats.entrySet()) {
            String name = entry.getKey();
            int total = entry.getValue()[0];
            int correct = entry.getValue()[1];
            double masteryRate = total > 0 ? Math.round((double) correct / total * 100 * 10.0) / 10.0 : 0;

            String level;
            if (masteryRate < 40) {
                level = "薄弱";
            } else if (masteryRate < 60) {
                level = "待加强";
            } else {
                level = "已掌握";
            }

            result.add(new StudentReportResponse.KnowledgePointItem(name, masteryRate, total, correct, level));
        }

        // 按掌握率升序排列（薄弱的排前面）
        result.sort(Comparator.comparingDouble(StudentReportResponse.KnowledgePointItem::masteryRate));

        return result;
    }

    private StudentReportResponse.WrongQuestionDistribution buildWrongQuestionDistribution(
            List<WrongQuestion> allWrongQuestions,
            List<WrongQuestion> unmasteredWrongQuestions) {

        Set<Long> wrongQuestionIds = allWrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());

        Map<Long, Question> questionMap = new HashMap<>();
        if (!wrongQuestionIds.isEmpty()) {
            List<Question> questions = questionMapper.selectList(
                    new QueryWrapper<Question>().in("id", wrongQuestionIds).eq("deleted", 0));
            questionMap = questions.stream().collect(Collectors.toMap(Question::getId, q -> q));
        }

        Map<String, Integer> byType = new HashMap<>();
        Map<String, Integer> byDifficulty = new HashMap<>();
        Map<String, Integer> byKnowledgePoint = new HashMap<>();

        for (WrongQuestion wq : allWrongQuestions) {
            Question question = questionMap.get(wq.getQuestionId());
            if (question == null) continue;

            // 按题型
            String type = question.getType() != null ? question.getType().name() : "UNKNOWN";
            byType.merge(type, 1, Integer::sum);

            // 按难度
            String difficulty = question.getDifficulty() != null ? question.getDifficulty().name() : "MEDIUM";
            byDifficulty.merge(difficulty, 1, Integer::sum);

            // 按知识点
            String kpStr = question.getKnowledgePoints();
            if (kpStr != null && !kpStr.isBlank()) {
                String[] kps = kpStr.split(",");
                for (String kp : kps) {
                    kp = kp.trim();
                    if (!kp.isBlank()) {
                        byKnowledgePoint.merge(kp, 1, Integer::sum);
                    }
                }
            }
        }

        int total = allWrongQuestions.size();
        int mastered = total - unmasteredWrongQuestions.size();

        return new StudentReportResponse.WrongQuestionDistribution(
                byType, byDifficulty, byKnowledgePoint, total, mastered);
    }

    private List<String> generateStudySuggestions(
            StudentReportResponse.OverallStats overallStats,
            List<StudentReportResponse.KnowledgePointItem> knowledgePoints) {

        List<String> suggestions = new ArrayList<>();

        if (overallStats.passRate() < 60) {
            suggestions.add("建议加强基础知识学习");
        }

        List<String> weakPoints = knowledgePoints.stream()
                .filter(kp -> kp.masteryRate() < 40)
                .map(StudentReportResponse.KnowledgePointItem::name)
                .collect(Collectors.toList());
        if (!weakPoints.isEmpty()) {
            suggestions.add("建议重点复习: " + String.join("、", weakPoints));
        }

        if (overallStats.totalWrongQuestions() > 20) {
            suggestions.add("错题较多，建议使用错题重练功能");
        }

        if (overallStats.accuracyRate() < 50) {
            suggestions.add("做题正确率偏低，建议从基础题开始练习");
        }

        if (suggestions.isEmpty()) {
            suggestions.add("学习状态良好，继续保持！");
        }

        return suggestions;
    }
}
