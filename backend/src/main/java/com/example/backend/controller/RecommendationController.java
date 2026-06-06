package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.question.dto.QuestionResponse;
import com.example.backend.recommendation.RecommendationResponse;
import com.example.backend.recommendation.RecommendationService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping("/personalized")
    public Result<RecommendationResponse> getPersonalizedRecommendations() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        RecommendationResponse response = recommendationService.getPersonalizedRecommendations(actor);
        return Result.ok(response);
    }

    @GetMapping("/practice-paper")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'TEACHER', 'STUDENT')")
    public Result<List<QuestionResponse>> generatePracticePaper(
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String knowledgePoint,
            @RequestParam(defaultValue = "10") int count) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        int finalCount = Math.min(Math.max(count, 1), 50);
        List<com.example.backend.question.Question> questions = recommendationService.generatePracticePaper(
                actor, courseId, type, difficulty, knowledgePoint, finalCount);
        List<QuestionResponse> responses = questions.stream().map(QuestionResponse::forStudent).toList();
        return Result.ok(responses);
    }
}
