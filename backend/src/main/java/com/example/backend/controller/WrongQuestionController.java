package com.example.backend.controller;

import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import com.example.backend.question.dto.QuestionResponse;
import com.example.backend.security.ExamUserDetails;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@RestController
@RequestMapping("/api/wrong-questions")
@PreAuthorize("hasRole('STUDENT')")
public class WrongQuestionController {
    private final WrongQuestionService wrongQuestionService;
    private final QuestionMapper questionMapper;

    public WrongQuestionController(WrongQuestionService wrongQuestionService, QuestionMapper questionMapper) {
        this.wrongQuestionService = wrongQuestionService;
        this.questionMapper = questionMapper;
    }

    @GetMapping("/list")
    public Result<List<QuestionResponse>> getWrongQuestions(
            @AuthenticationPrincipal ExamUserDetails user,
            @RequestParam(required = false, defaultValue = "false") boolean includeMastered) {
        List<Question> questions = wrongQuestionService.getWrongQuestionDetails(user.getUserId(), includeMastered);
        List<QuestionResponse> responses = questions.stream().map(QuestionResponse::forStudent).toList();
        return Result.ok(responses);
    }

    @GetMapping("/list/page")
    public PageResult<QuestionResponse> getWrongQuestionsPaged(
            @AuthenticationPrincipal ExamUserDetails user,
            @RequestParam(required = false, defaultValue = "false") boolean includeMastered,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        PageResult<Question> raw = wrongQuestionService.getWrongQuestionDetailsPaged(user.getUserId(), includeMastered, page, size);
        List<QuestionResponse> responses = raw.getRecords().stream().map(QuestionResponse::forStudent).toList();
        return PageResult.ok(responses, raw.getTotal(), raw.getPage(), raw.getSize());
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
    public Result<Map<String, Object>> getWrongQuestionDetail(
            @AuthenticationPrincipal ExamUserDetails user,
            @PathVariable Long questionId) {
        WrongQuestion wrongQuestion = wrongQuestionService.getWrongQuestion(user.getUserId(), questionId);
        Question question = questionMapper.selectById(questionId);
        Map<String, Object> detail = new HashMap<>();
        detail.put("wrongQuestion", wrongQuestion);
        if (question != null) {
            detail.put("explanationText", question.getExplanationText());
            detail.put("explanationImageUrl", question.getExplanationImageUrl());
        }
        return Result.ok(detail);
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
    public Result<List<QuestionResponse>> getWrongQuestionsForPractice(
            @AuthenticationPrincipal ExamUserDetails user,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String type,
            @RequestParam(required = false, defaultValue = "false") boolean includeMastered,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String knowledgePoint,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime,
            @RequestParam(required = false) String scope) {
        List<Question> questions = wrongQuestionService.getWrongQuestionsByFilters(
                user.getUserId(), difficulty, type, includeMastered, courseId, knowledgePoint, startTime, endTime);
        if (scope != null && !scope.isBlank()) {
            questions = wrongQuestionService.applyScopeFilter(user.getUserId(), questions, scope);
        }
        List<QuestionResponse> responses = questions.stream().map(QuestionResponse::forStudent).toList();
        return Result.ok(responses);
    }

    @PostMapping("/practice/submit")
    public Result<Map<String, Object>> submitPracticeAnswer(
            @RequestBody Map<String, Object> request,
            @AuthenticationPrincipal ExamUserDetails user) {
        Long questionId = Long.valueOf(request.get("questionId").toString());
        String answer = (String) request.get("answer");

        Question question = questionMapper.selectById(questionId);
        if (question == null) {
            return Result.error(404, "题目不存在");
        }

        boolean correct = false;
        String correctAnswer = null;

        switch (question.getType()) {
            case SINGLE_CHOICE, TRUE_FALSE -> {
                correctAnswer = question.getChoiceCorrectOption();
                correct = answer != null && answer.equals(correctAnswer);
            }
            case MULTIPLE_CHOICE -> {
                correctAnswer = question.getChoiceCorrectOption();
                if (answer != null && correctAnswer != null) {
                    Set<String> answerSet = new TreeSet<>(Arrays.asList(answer.split(",")));
                    Set<String> correctSet = new TreeSet<>(Arrays.asList(correctAnswer.split(",")));
                    correct = answerSet.equals(correctSet);
                }
            }
            case FILL_BLANK -> {
                correctAnswer = question.getChoiceCorrectOption();
                if (answer != null && correctAnswer != null) {
                    String[] alternatives = correctAnswer.split("\\|");
                    for (String alt : alternatives) {
                        if (answer.trim().equalsIgnoreCase(alt.trim())) {
                            correct = true;
                            break;
                        }
                    }
                }
            }
            default -> {
                // PROGRAMMING - can't auto-check on server easily
            }
        }

        if (correct) {
            wrongQuestionService.markAsMastered(user.getUserId(), questionId);
        } else {
            wrongQuestionService.recordWrongAnswer(user.getUserId(), questionId);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("correct", correct);
        result.put("explanationText", question.getExplanationText());
        result.put("explanationImageUrl", question.getExplanationImageUrl());
        return Result.ok(result);
    }
}
