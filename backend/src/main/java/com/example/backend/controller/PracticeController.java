package com.example.backend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.common.PracticeResult;
import com.example.backend.judge.JudgingService;
import com.example.backend.mapper.PracticeCompletionMapper;
import com.example.backend.mapper.PracticeSubmissionMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.pojo.JudgeResult;
import com.example.backend.practice.PracticeCompletion;
import com.example.backend.practice.PracticeDraft;
import com.example.backend.practice.PracticeDraftService;
import com.example.backend.practice.PracticeSubmission;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.*;
import com.example.backend.question.dto.QuestionResponse;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/practice")
@PreAuthorize("hasRole('STUDENT')")
public class PracticeController {

    private final QuestionService questionService;
    private final QuestionMapper questionMapper;
    private final JudgingService judgingService;
    private final ObjectMapper objectMapper;
    private final PracticeSubmissionMapper practiceSubmissionMapper;
    private final PracticeCompletionMapper practiceCompletionMapper;
    private final WrongQuestionService wrongQuestionService;
    private final PracticeDraftService practiceDraftService;

    public PracticeController(QuestionService questionService,
                              QuestionMapper questionMapper,
                              JudgingService judgingService,
                              ObjectMapper objectMapper,
                              PracticeSubmissionMapper practiceSubmissionMapper,
                              PracticeCompletionMapper practiceCompletionMapper,
                              WrongQuestionService wrongQuestionService,
                              PracticeDraftService practiceDraftService) {
        this.questionService = questionService;
        this.questionMapper = questionMapper;
        this.judgingService = judgingService;
        this.objectMapper = objectMapper;
        this.practiceSubmissionMapper = practiceSubmissionMapper;
        this.practiceCompletionMapper = practiceCompletionMapper;
        this.wrongQuestionService = wrongQuestionService;
        this.practiceDraftService = practiceDraftService;
    }

    @GetMapping("/questions")
    public Result<List<QuestionResponse>> listQuestions(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String type
    ) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        List<Question> questions = questionService.listVisibleQuestionsForStudent(actor, keyword, difficulty, type);
        List<QuestionResponse> questionResponses = questions.stream()
            .map(q -> {
                List<QuestionTestCase> publicCases = questionService.listPublicTestCases(q.getId());
                String sampleInput = publicCases.isEmpty() ? null : publicCases.get(0).getInputData();
                String sampleOutput = publicCases.isEmpty() ? null : publicCases.get(0).getExpectedOutput();
                return QuestionResponse.forStudent(q, sampleInput, sampleOutput);
            })
            .toList();
        return Result.ok(questionResponses);
    }

    @GetMapping("/questions/page")
    public PageResult<QuestionResponse> listQuestionsPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String type
    ) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        PageResult<Question> pr = questionService.listVisibleQuestionsForStudentPaged(actor, keyword, difficulty, type, page, size);
        List<QuestionResponse> records = pr.getRecords().stream()
            .map(q -> {
                List<QuestionTestCase> publicCases = questionService.listPublicTestCases(q.getId());
                String sampleInput = publicCases.isEmpty() ? null : publicCases.get(0).getInputData();
                String sampleOutput = publicCases.isEmpty() ? null : publicCases.get(0).getExpectedOutput();
                return QuestionResponse.forStudent(q, sampleInput, sampleOutput);
            })
            .toList();
        return PageResult.ok(records, pr.getTotal(), pr.getPage(), pr.getSize());
    }

    @GetMapping("/questions/statistics")
    public Result<Map<String, Object>> getStatistics() {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Long userId = actor.getUserId();
        List<Question> allQuestions = questionService.listVisibleQuestionsForStudent(actor, null, null, null);
        int total = allQuestions.size();
        
        Long solvedCount = practiceCompletionMapper.selectCount(
            new QueryWrapper<PracticeCompletion>()
                .eq("user_id", userId)
        );
        
        return Result.ok(Map.of("total", total, "solved", solvedCount != null ? solvedCount.intValue() : 0));
    }

    @GetMapping("/questions/{id}")
    public Result<QuestionResponse> getQuestion(@PathVariable Long id) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Question question = questionService.getVisibleQuestionForStudent(actor, id);
        List<QuestionTestCase> publicCases = questionService.listPublicTestCases(id);
        String sampleInput = publicCases.isEmpty() ? null : publicCases.get(0).getInputData();
        String sampleOutput = publicCases.isEmpty() ? null : publicCases.get(0).getExpectedOutput();
        return Result.ok(QuestionResponse.forStudent(question, sampleInput, sampleOutput));
    }

    @PostMapping("/run")
    public Result<PracticeResult> runCode(@RequestBody RunCodeRequest request) {
        ExamUserDetails actor = SecurityUtil.currentUserOrThrow();
        Question question = questionService.getVisibleQuestionForStudent(actor, request.questionId());
        if (question.getType() != QuestionType.PROGRAMMING) {
            throw new IllegalArgumentException("仅编程题支持运行代码");
        }

        JudgingService.SingleRunResult result = judgingService.runSingle(
            request.sourceCode(),
            request.input() != null ? request.input() : "",
            request.languageId(),
            question.getTimeLimitMs(),
            question.getMemoryLimitMb()
        );

        PracticeResult practiceResult = PracticeResult.runOk(
            result.status(),
            result.stdout(),
            result.stderr(),
            result.compileOutput(),
            result.time(),
            result.memory()
        );
        return Result.ok(practiceResult);
    }

    @PostMapping("/submit")
    public Result<PracticeResult> submitCode(@RequestBody SubmitCodeRequest request) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Question question = questionService.getVisibleQuestionForStudent(user, request.questionId());
        if (question.getType() != QuestionType.PROGRAMMING) {
            throw new IllegalArgumentException("仅编程题支持代码提交判题");
        }

        List<QuestionTestCase> testCases = questionService.listAllTestCases(request.questionId());
        JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(
            question,
            testCases,
            request.sourceCode(),
            request.languageId(),
            100
        );

        List<PracticeResult.CaseDetail> caseDetails = outcome.cases().stream()
            .filter(c -> !Boolean.TRUE.equals(c.hidden()))
            .map(c -> {
                PracticeResult.CaseDetail cd = new PracticeResult.CaseDetail();
                cd.setIndex(c.index());
                cd.setPassed(c.passed());
                cd.setInput(c.input());
                cd.setExpectedOutput(c.expectedOutput());
                cd.setActualOutput(c.stdout());
                cd.setStatus(c.status());
                cd.setTime(c.time());
                cd.setMemory(c.memory());
                return cd;
            })
            .toList();

        PracticeResult result = PracticeResult.submitOk(
            outcome.status(),
            outcome.earnedScore(),
            outcome.passedCount(),
            outcome.totalCount(),
            caseDetails
        );

        PracticeSubmission submission = new PracticeSubmission();
        submission.setUserId(user.getUserId());
        submission.setQuestionId(request.questionId());
        submission.setLanguageId(request.languageId());
        submission.setSourceCode(request.sourceCode());
        submission.setStatus(outcome.status());
        submission.setScore(outcome.earnedScore());
        // 存储时也过滤隐藏用例的敏感信息
        JudgingService.JudgeOutcome sanitizedOutcome = new JudgingService.JudgeOutcome(
            outcome.status(), outcome.statusId(), outcome.earnedScore(),
            outcome.passedCount(), outcome.totalCount(),
            outcome.cases().stream()
                .map(c -> Boolean.TRUE.equals(c.hidden())
                    ? new JudgingService.CaseDetail(c.index(), c.hidden(), c.statusId(), c.status(), c.passed(), "***", "***", "***", c.stderr(), c.compileOutput(), c.time(), c.memory())
                    : c)
                .toList()
        );
        submission.setDetailJson(judgingService.toJson(sanitizedOutcome));
        submission.setCreatedAt(LocalDateTime.now());
        practiceSubmissionMapper.insert(submission);

        if (outcome.passedCount() != null && outcome.passedCount().equals(outcome.totalCount())) {
            markCompletedInternal(user.getUserId(), request.questionId());
        } else {
            // 记录到错题本
            wrongQuestionService.recordWrongAnswer(user.getUserId(), request.questionId());
        }

        return Result.ok(result);
    }

    @PostMapping("/submit-choice")
    public Result<PracticeResult> submitChoice(@RequestBody SubmitChoiceRequest request) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Question question = questionService.getVisibleQuestionForStudent(user, request.questionId());

        if (request.answer() == null || request.answer().isBlank()) {
            throw new IllegalArgumentException("请选择答案");
        }

        boolean correct;
        if (question.getType() == QuestionType.SINGLE_CHOICE) {
            String correctOption = question.getChoiceCorrectOption();
            correct = correctOption != null && request.answer().trim().equalsIgnoreCase(correctOption.trim());
        } else if (question.getType() == QuestionType.MULTIPLE_CHOICE) {
            String selected = request.answer().trim().toUpperCase();
            String correctOptions = question.getChoiceCorrectOption() == null ? "" : question.getChoiceCorrectOption().trim().toUpperCase();
            List<String> selectedList = parseChoiceOptions(selected);
            List<String> correctList = parseChoiceOptions(correctOptions);
            correct = selectedList.containsAll(correctList) && correctList.containsAll(selectedList);
        } else if (question.getType() == QuestionType.TRUE_FALSE) {
            String correctOption = question.getChoiceCorrectOption();
            correct = correctOption != null && request.answer().trim().equalsIgnoreCase(correctOption.trim());
        } else if (question.getType() == QuestionType.FILL_BLANK) {
            String correctOption = question.getChoiceCorrectOption();
            if (correctOption == null) {
                correct = false;
            } else {
                String[] correctParts = correctOption.split("\\|");
                correct = false;
                for (String part : correctParts) {
                    if (part.trim().equalsIgnoreCase(request.answer().trim())) {
                        correct = true;
                        break;
                    }
                }
            }
        } else {
            throw new IllegalArgumentException("该题目类型不支持选择/填空作答");
        }

        PracticeResult result = PracticeResult.choiceOk(correct, correct ? 100 : 0);

        PracticeSubmission submission = new PracticeSubmission();
        submission.setUserId(user.getUserId());
        submission.setQuestionId(request.questionId());
        submission.setSelectedOption(request.answer());
        submission.setStatus(correct ? "AC" : "WA");
        submission.setScore(correct ? 100 : 0);
        submission.setCreatedAt(LocalDateTime.now());
        practiceSubmissionMapper.insert(submission);

        if (correct) {
            markCompletedInternal(user.getUserId(), request.questionId());
        } else {
            // 记录到错题本
            wrongQuestionService.recordWrongAnswer(user.getUserId(), request.questionId());
        }

        return Result.ok(result);
    }

    @GetMapping("/submissions")
    public Result<List<Map<String, Object>>> getSubmissions(@RequestParam(required = false) Long questionId) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        QueryWrapper<PracticeSubmission> qw = new QueryWrapper<PracticeSubmission>()
            .eq("user_id", user.getUserId())
            .orderByDesc("created_at");
        
        if (questionId != null) {
            qw.eq("question_id", questionId);
        }
        
        List<PracticeSubmission> submissions = practiceSubmissionMapper.selectList(qw);
        List<Map<String, Object>> result = new ArrayList<>();
        
        for (PracticeSubmission s : submissions) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", s.getId());
            item.put("questionId", s.getQuestionId());
            item.put("languageId", s.getLanguageId());
            item.put("sourceCode", s.getSourceCode());
            item.put("selectedOption", s.getSelectedOption());
            item.put("status", s.getStatus());
            item.put("score", s.getScore());
            item.put("createdAt", s.getCreatedAt());
            item.put("detail", parseJson(s.getDetailJson()));
            result.add(item);
        }
        
        return Result.ok(result);
    }

    @GetMapping("/submissions/page")
    public PageResult<Map<String, Object>> getSubmissionsPaged(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) Long questionId) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        QueryWrapper<PracticeSubmission> qw = new QueryWrapper<PracticeSubmission>()
            .eq("user_id", user.getUserId())
            .orderByDesc("created_at");
        if (questionId != null) {
            qw.eq("question_id", questionId);
        }
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<PracticeSubmission> pageResult = practiceSubmissionMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size), qw);
        List<Map<String, Object>> records = new ArrayList<>();
        for (PracticeSubmission s : pageResult.getRecords()) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", s.getId());
            item.put("questionId", s.getQuestionId());
            item.put("languageId", s.getLanguageId());
            item.put("sourceCode", s.getSourceCode());
            item.put("selectedOption", s.getSelectedOption());
            item.put("status", s.getStatus());
            item.put("score", s.getScore());
            item.put("createdAt", s.getCreatedAt());
            item.put("detail", parseJson(s.getDetailJson()));
            records.add(item);
        }
        return PageResult.ok(records, pageResult.getTotal(), page, size);
    }

    @PostMapping("/questions/{questionId}/complete")
    public Result<Void> markCompleted(@PathVariable Long questionId) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        questionService.getVisibleQuestionForStudent(user, questionId);
        markCompletedInternal(user.getUserId(), questionId);
        return Result.ok();
    }

    @GetMapping("/completed")
    public Result<List<Long>> getCompletedQuestions() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        List<PracticeCompletion> completions = practiceCompletionMapper.selectList(
                new QueryWrapper<PracticeCompletion>().eq("user_id", user.getUserId())
        );
        List<Long> questionIds = completions.stream().map(PracticeCompletion::getQuestionId).toList();
        return Result.ok(questionIds);
    }

    @DeleteMapping("/questions/{questionId}/complete")
    public Result<Void> unmarkCompleted(@PathVariable Long questionId) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        practiceCompletionMapper.delete(
            new QueryWrapper<PracticeCompletion>()
                .eq("user_id", user.getUserId())
                .eq("question_id", questionId)
        );
        return Result.ok();
    }

    @GetMapping("/drafts")
    public Result<Map<Long, String>> listDrafts() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        Map<Long, String> drafts = practiceDraftService.listDrafts(user.getUserId());
        return Result.ok(drafts);
    }

    @GetMapping("/drafts/{questionId}")
    public Result<Map<String, Object>> getDraft(@PathVariable Long questionId) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        PracticeDraft draft = practiceDraftService.getDraft(user.getUserId(), questionId);
        if (draft == null) {
            return Result.ok(null);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("questionId", draft.getQuestionId());
        result.put("content", draft.getContent());
        result.put("languageId", draft.getLanguageId());
        result.put("updatedAt", draft.getUpdatedAt());
        return Result.ok(result);
    }

    @PutMapping("/drafts/{questionId}")
    public Result<Void> saveDraft(@PathVariable Long questionId, @RequestBody SaveDraftRequest request) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        questionService.getVisibleQuestionForStudent(user, questionId);
        practiceDraftService.saveDraft(user.getUserId(), questionId, request.content(), request.languageId());
        return Result.ok();
    }

    @DeleteMapping("/drafts/{questionId}")
    public Result<Void> deleteDraft(@PathVariable Long questionId) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        practiceDraftService.deleteDraft(user.getUserId(), questionId);
        return Result.ok();
    }
    
    private void markCompletedInternal(Long userId, Long questionId) {
        PracticeCompletion existing = practiceCompletionMapper.selectOne(
            new QueryWrapper<PracticeCompletion>()
                .eq("user_id", userId)
                .eq("question_id", questionId)
        );
        if (existing == null) {
            PracticeCompletion completion = new PracticeCompletion();
            completion.setUserId(userId);
            completion.setQuestionId(questionId);
            completion.setCompletedAt(LocalDateTime.now());
            practiceCompletionMapper.insert(completion);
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

    private static List<String> parseChoiceOptions(String options) {
        if (options == null || options.isBlank()) {
            return new ArrayList<>();
        }
        String[] parts = options.split(",");
        List<String> result = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim().toUpperCase();
            if (!trimmed.isBlank()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    public record RunCodeRequest(Long questionId, String sourceCode, Integer languageId, String input) {}
    public record SubmitCodeRequest(Long questionId, String sourceCode, Integer languageId) {}
    public record SubmitChoiceRequest(Long questionId, String answer) {}
    public record SaveDraftRequest(String content, Integer languageId) {}
}
