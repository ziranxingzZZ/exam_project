package com.example.backend.analytics.dto;

import java.util.List;
import java.util.Map;

public record StudentReportResponse(
    // 基本信息
    Long userId,
    String username,
    String realName,

    // 总体统计
    OverallStats overallStats,

    // 成绩趋势
    List<ScoreTrendItem> scoreTrend,

    // 知识点掌握
    List<KnowledgePointItem> knowledgePoints,

    // 错题分布
    WrongQuestionDistribution wrongQuestionDistribution,

    // 学习建议
    List<String> studySuggestions
) {
    public record OverallStats(
        int totalExams,
        int totalHomework,
        double averageScore,
        double highestScore,
        double passRate,
        int totalWrongQuestions,
        int masteredWrongQuestions,
        double accuracyRate
    ) {}

    public record ScoreTrendItem(
        String date,
        String name,
        double score,
        double totalScore,
        String type
    ) {}

    public record KnowledgePointItem(
        String name,
        double masteryRate,
        int totalQuestions,
        int correctQuestions,
        String level
    ) {}

    public record WrongQuestionDistribution(
        Map<String, Integer> byType,
        Map<String, Integer> byDifficulty,
        Map<String, Integer> byKnowledgePoint,
        int total,
        int mastered
    ) {}
}
