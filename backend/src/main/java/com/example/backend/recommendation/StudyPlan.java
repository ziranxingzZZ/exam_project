package com.example.backend.recommendation;

import java.util.List;

public class StudyPlan {
    private List<String> focusAreas;
    private List<String> dailySuggestions;
    private int estimatedDailyTime;

    public List<String> getFocusAreas() {
        return focusAreas;
    }

    public void setFocusAreas(List<String> focusAreas) {
        this.focusAreas = focusAreas;
    }

    public List<String> getDailySuggestions() {
        return dailySuggestions;
    }

    public void setDailySuggestions(List<String> dailySuggestions) {
        this.dailySuggestions = dailySuggestions;
    }

    public int getEstimatedDailyTime() {
        return estimatedDailyTime;
    }

    public void setEstimatedDailyTime(int estimatedDailyTime) {
        this.estimatedDailyTime = estimatedDailyTime;
    }
}
