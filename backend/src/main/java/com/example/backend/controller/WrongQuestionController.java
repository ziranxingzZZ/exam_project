package com.example.backend.controller;

import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wrong-questions")
@PreAuthorize("hasRole('STUDENT')")
public class WrongQuestionController {
    private final WrongQuestionService wrongQuestionService;

    public WrongQuestionController(WrongQuestionService wrongQuestionService) {
        this.wrongQuestionService = wrongQuestionService;
    }

    @GetMapping("/list")
    public Result<List<Question>> getWrongQuestions(
            @AuthenticationPrincipal ExamUserDetails user,
            @RequestParam(required = false, defaultValue = "false") boolean includeMastered) {
        List<Question> questions = wrongQuestionService.getWrongQuestionDetails(user.getUserId(), includeMastered);
        return Result.ok(questions);
    }

    @GetMapping("/list/page")
    public PageResult<Question> getWrongQuestionsPaged(
            @AuthenticationPrincipal ExamUserDetails user,
            @RequestParam(required = false, defaultValue = "false") boolean includeMastered,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return wrongQuestionService.getWrongQuestionDetailsPaged(user.getUserId(), includeMastered, page, size);
    }

    @GetMapping("/count")
    public Result<Map<String, Object>> getWrongQuestionCount(
            @AuthenticationPrincipal ExamUserDetails user,
            @RequestParam(required = false, defaultValue = "false") boolean includeMastered) {
        int count = wrongQuestionService.countWrongQuestions(user.getUserId(), includeMastered);
        Map<String, Object> data = new HashMap<>();
        data.put("count", count);
        return Result.ok(data);
    }

    @GetMapping("/detail/{questionId}")
    public Result<WrongQuestion> getWrongQuestionDetail(
            @AuthenticationPrincipal ExamUserDetails user,
            @PathVariable Long questionId) {
        WrongQuestion wrongQuestion = wrongQuestionService.getWrongQuestion(user.getUserId(), questionId);
        return Result.ok(wrongQuestion);
    }

    @PostMapping("/mark-mastered/{questionId}")
    public Result<Void> markAsMastered(
            @AuthenticationPrincipal ExamUserDetails user,
            @PathVariable Long questionId) {
        wrongQuestionService.markAsMastered(user.getUserId(), questionId);
        return Result.ok(null);
    }

    @PostMapping("/update-note/{questionId}")
    public Result<Void> updateNote(
            @AuthenticationPrincipal ExamUserDetails user,
            @PathVariable Long questionId,
            @RequestBody Map<String, String> request) {
        String note = request.get("note");
        wrongQuestionService.updateNote(user.getUserId(), questionId, note);
        return Result.ok(null);
    }

    @PostMapping("/add/{questionId}")
    public Result<Void> addToWrongBook(
            @AuthenticationPrincipal ExamUserDetails user,
            @PathVariable Long questionId) {
        wrongQuestionService.recordWrongAnswer(user.getUserId(), questionId);
        return Result.ok(null);
    }

    @DeleteMapping("/remove/{questionId}")
    public Result<Void> removeFromWrongBook(
            @AuthenticationPrincipal ExamUserDetails user,
            @PathVariable Long questionId) {
        wrongQuestionService.removeFromWrongBook(user.getUserId(), questionId);
        return Result.ok(null);
    }

    @PostMapping("/star/{questionId}")
    public Result<Void> toggleStar(
            @AuthenticationPrincipal ExamUserDetails user,
            @PathVariable Long questionId) {
        wrongQuestionService.toggleStar(user.getUserId(), questionId);
        return Result.ok(null);
    }

    @GetMapping("/starred")
    public Result<List<WrongQuestion>> getStarredWrongQuestions(
            @AuthenticationPrincipal ExamUserDetails user) {
        List<WrongQuestion> starred = wrongQuestionService.getStarredWrongQuestions(user.getUserId());
        return Result.ok(starred);
    }

    @GetMapping("/knowledge-point-analysis")
    public Result<List<Map<String, Object>>> getKnowledgePointAnalysis(
            @AuthenticationPrincipal ExamUserDetails user) {
        List<Map<String, Object>> analysis = wrongQuestionService.getKnowledgePointAnalysis(user.getUserId(), false);
        return Result.ok(analysis);
    }

    @GetMapping("/practice")
    public Result<List<Question>> getWrongQuestionsForPractice(
            @AuthenticationPrincipal ExamUserDetails user,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String type,
            @RequestParam(required = false, defaultValue = "false") boolean includeMastered,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String knowledgePoint,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        List<Question> questions = wrongQuestionService.getWrongQuestionsByFilters(
                user.getUserId(), difficulty, type, includeMastered, courseId, knowledgePoint, startTime, endTime);
        return Result.ok(questions);
    }
}
