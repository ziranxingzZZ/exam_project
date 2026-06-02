package com.example.backend.recommendation;

import java.util.List;

public class RecommendationResponse {
    private List<KnowledgePointAnalysis> weakKnowledgePoints;
    private List<QuestionRecommendation> recommendedQuestions;
    private StudyPlan studyPlan;
    private int totalWrongQuestions;
    private double recentAccuracy;

    public List<KnowledgePointAnalysis> getWeakKnowledgePoints() {
        return weakKnowledgePoints;
    }

    public void setWeakKnowledgePoints(List<KnowledgePointAnalysis> weakKnowledgePoints) {
        this.weakKnowledgePoints = weakKnowledgePoints;
    }

    public List<QuestionRecommendation> getRecommendedQuestions() {
        return recommendedQuestions;
    }

    public void setRecommendedQuestions(List<QuestionRecommendation> recommendedQuestions) {
        this.recommendedQuestions = recommendedQuestions;
    }

    public StudyPlan getStudyPlan() {
        return studyPlan;
    }

    public void setStudyPlan(StudyPlan studyPlan) {
        this.studyPlan = studyPlan;
    }

    public int getTotalWrongQuestions() {
        return totalWrongQuestions;
    }

    public void setTotalWrongQuestions(int totalWrongQuestions) {
        this.totalWrongQuestions = totalWrongQuestions;
    }

    public double getRecentAccuracy() {
        return recentAccuracy;
    }

    public void setRecentAccuracy(double recentAccuracy) {
        this.recentAccuracy = recentAccuracy;
    }
}
