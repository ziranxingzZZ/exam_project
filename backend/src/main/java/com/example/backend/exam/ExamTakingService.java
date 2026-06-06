package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.ClassStudent;
import com.example.backend.exam.dto.ExamPaperQuestionResponse;
import com.example.backend.exam.dto.ExamPaperResponse;
import com.example.backend.exam.dto.ExamResultResponse;
import com.example.backend.exam.dto.ExamRunRequest;
import com.example.backend.exam.dto.ExamSubmissionResponse;
import com.example.backend.exam.dto.ExamSubmitRequest;
import com.example.backend.exam.dto.ExamResponse;
import com.example.backend.exam.dto.SaveDraftRequest;
import com.example.backend.judge.JudgingService;
import com.example.backend.mapper.ExamDraftMapper;
import com.example.backend.mapper.ExamClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.notification.NotificationService;
import com.example.backend.mapper.ExamParticipantMapper;
import com.example.backend.mapper.ExamQuestionMapper;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.mapper.ExamStudentMapper;
import com.example.backend.mapper.ExamSubmissionMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.question.QuestionType;
import com.example.backend.question.QuestionService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Slf4j
@Service
public class ExamTakingService {
    private final ExamService examService;
    private final ExamStudentMapper examStudentMapper;
    private final ExamParticipantMapper participantMapper;
    private final ExamQuestionMapper examQuestionMapper;
    private final QuestionMapper questionMapper;
    private final ExamDraftMapper draftMapper;
    private final ExamSubmissionMapper submissionMapper;
    private final ExamResultMapper resultMapper;
    private final QuestionService questionService;
    private final JudgingService judgingService;
    private final AntiCheatService antiCheatService;
    private final ObjectMapper objectMapper;
    private final WrongQuestionService wrongQuestionService;
    private final ExamMonitoringService examMonitoringService;
    private final NotificationService notificationService;
    private final StringRedisTemplate redisTemplate;
    private final ExamClassMapper examClassMapper;
    private final ClassStudentMapper classStudentMapper;

    @Value("${app.encryption.key}")
    private String hmacKey;

    @jakarta.annotation.PostConstruct
    void validateHmacKey() {
        if (hmacKey == null || hmacKey.isBlank()) {
            throw new IllegalStateException("app.encryption.key 配置不能为空，请在 application.yml 中设置");
        }
        if (hmacKey.length() < 16) {
            throw new IllegalStateException("app.encryption.key 长度不能少于16个字符");
        }
        if ("ExamPlatform2024SecureKey!".equals(hmacKey)) {
            log.warn("⚠️ 正在使用默认加密密钥，请在生产环境中通过环境变量 ENCRYPTION_KEY 设置强密钥");
        }
    }

    public ExamTakingService(
            ExamService examService,
            ExamStudentMapper examStudentMapper,
            ExamParticipantMapper participantMapper,
            ExamQuestionMapper examQuestionMapper,
            QuestionMapper questionMapper,
            ExamDraftMapper draftMapper,
            ExamSubmissionMapper submissionMapper,
            ExamResultMapper resultMapper,
            QuestionService questionService,
            JudgingService judgingService,
            AntiCheatService antiCheatService,
            ObjectMapper objectMapper,
            WrongQuestionService wrongQuestionService,
            ExamMonitoringService examMonitoringService,
            NotificationService notificationService,
            StringRedisTemplate redisTemplate,
            ExamClassMapper examClassMapper,
            ClassStudentMapper classStudentMapper
    ) {
        this.examService = examService;
        this.examStudentMapper = examStudentMapper;
        this.participantMapper = participantMapper;
        this.examQuestionMapper = examQuestionMapper;
        this.questionMapper = questionMapper;
        this.draftMapper = draftMapper;
        this.submissionMapper = submissionMapper;
        this.resultMapper = resultMapper;
        this.questionService = questionService;
        this.judgingService = judgingService;
        this.antiCheatService = antiCheatService;
        this.objectMapper = objectMapper;
        this.wrongQuestionService = wrongQuestionService;
        this.examMonitoringService = examMonitoringService;
        this.notificationService = notificationService;
        this.redisTemplate = redisTemplate;
        this.examClassMapper = examClassMapper;
        this.classStudentMapper = classStudentMapper;
    }

    @Transactional
    public ExamPaperResponse enterAndGetPaper(ExamUserDetails actor, Long examId, HttpServletRequest httpRequest) {
        assertStudent(actor);
        Exam exam = examService.getByIdOrThrow(examId);
        if (exam.getPublished() == null || exam.getPublished() != 1) {
            throw new IllegalStateException("Exam not published");
        }
        assertAuthorized(actor.getUserId(), examId);
        LocalDateTime now = LocalDateTime.now();
        int lateTolerance = exam.getLateToleranceMinutes() != null ? exam.getLateToleranceMinutes() : 30;
        LocalDateTime startAt = exam.getStartAt() != null ? exam.getStartAt() : exam.getCreatedAt();
        LocalDateTime endAt = exam.getEndAt() != null ? exam.getEndAt() : startAt.plusMinutes(exam.getDurationMinutes() != null ? exam.getDurationMinutes() : 120);
        LocalDateTime earlyAccessTime = startAt.minusMinutes(5);
        LocalDateTime lateAccessTime = endAt.plusMinutes(lateTolerance);
        if (now.isBefore(earlyAccessTime)) {
            throw new IllegalStateException("Exam has not started yet, start time: " + startAt);
        }
        if (now.isAfter(lateAccessTime)) {
            throw new IllegalStateException("Exam has ended, end time: " + endAt);
        }

        if ("PAUSED".equals(exam.getStatus())) {
            throw new IllegalStateException("Exam is currently paused, please wait for the teacher to resume");
        }

        ExamParticipant participant = participantMapper.selectOne(new QueryWrapper<ExamParticipant>()
                .eq("exam_id", examId)
                .eq("student_id", actor.getUserId()));
        
        if (participant != null && participant.getFinishedAt() != null) {
            throw new IllegalStateException("Exam has already been finished. You can view your result in the student dashboard.");
        }
        
        if (participant == null) {
            participant = new ExamParticipant();
            participant.setExamId(examId);
            participant.setStudentId(actor.getUserId());
            participant.setStartedAt(now);
            LocalDateTime deadline = now.plusMinutes(exam.getDurationMinutes() != null ? exam.getDurationMinutes() : 120);
            if (deadline.isAfter(exam.getEndAt())) {
                deadline = exam.getEndAt();
            }
            participant.setDeadlineAt(deadline);
            participant.setRemainingSeconds((exam.getDurationMinutes() != null ? exam.getDurationMinutes() : 120) * 60);
            participant.setUpdatedAt(now);
            participant.setIpAddress(httpRequest.getRemoteAddr());
            participant.setUserAgent(httpRequest.getHeader("User-Agent"));
            participantMapper.insert(participant);
        } else {
            if (participant.getDeadlineAt().isBefore(now)) {
                if (exam.getAllowResume() != null && exam.getAllowResume() == 1) {
                    if (now.isBefore(lateAccessTime)) {
                        int savedRemaining = participant.getRemainingSeconds() != null ? participant.getRemainingSeconds() : 0;
                        if (savedRemaining <= 0) {
                            LocalDateTime deadline = now.plusMinutes(exam.getDurationMinutes() != null ? exam.getDurationMinutes() : 120);
                            if (deadline.isAfter(exam.getEndAt())) {
                                deadline = exam.getEndAt();
                            }
                            participant.setDeadlineAt(deadline);
                            participant.setRemainingSeconds((exam.getDurationMinutes() != null ? exam.getDurationMinutes() : 120) * 60);
                        } else {
                            long elapsedSeconds = java.time.Duration.between(participant.getUpdatedAt() != null ? participant.getUpdatedAt() : participant.getDeadlineAt(), now).getSeconds();
                            long remaining = Math.max(0, savedRemaining - elapsedSeconds);
                            if (remaining <= 0) {
                                throw new IllegalStateException("Exam time has been fully used and resume is not possible");
                            }
                            LocalDateTime newDeadline = now.plusSeconds(remaining);
                            if (newDeadline.isAfter(exam.getEndAt())) {
                                newDeadline = exam.getEndAt();
                            }
                            participant.setDeadlineAt(newDeadline);
                            participant.setRemainingSeconds((int) remaining);
                        }
                        participant.setUpdatedAt(now);
                        participantMapper.updateById(participant);
                    }
                } else {
                    throw new IllegalStateException("Exam deadline has passed and resume is not allowed");
                }
            } else {
                long remainingSeconds = java.time.Duration.between(now, participant.getDeadlineAt()).getSeconds();
                participant.setRemainingSeconds((int) Math.max(0, remainingSeconds));
                participant.setUpdatedAt(now);
                participantMapper.updateById(participant);
            }
        }

        List<ExamQuestion> eqs;
        if (exam.getMode() == ExamMode.RANDOM) {
            eqs = getOrGenerateRandomQuestions(exam, actor.getUserId());
        } else {
            eqs = examQuestionMapper.selectList(new QueryWrapper<ExamQuestion>()
                    .eq("exam_id", examId)
                    .orderByAsc("order_index")
                    .orderByAsc("id"));
        }
        if (eqs.isEmpty()) {
            throw new IllegalStateException("Exam has no questions");
        }

        List<Long> questionIds = eqs.stream().map(ExamQuestion::getQuestionId).toList();
        Map<Long, Question> questionMap = new HashMap<>();
        if (!questionIds.isEmpty()) {
            for (Question q : questionMapper.selectBatchIds(questionIds)) {
                questionMap.put(q.getId(), q);
            }
        }
        List<ExamPaperQuestionResponse> questions = new ArrayList<>();
        for (ExamQuestion eq : eqs) {
            Question q = questionMap.get(eq.getQuestionId());
            if (q == null || (q.getDeleted() != null && q.getDeleted() == 1)) {
                continue;
            }
            questions.add(ExamPaperQuestionResponse.from(q, eq.getScore(), eq.getOrderIndex()));
        }
        
        if (questions.isEmpty()) {
            throw new IllegalStateException("Exam has no valid questions");
        }

        examMonitoringService.startExam(examId, actor.getUserId(), null, null);

        return new ExamPaperResponse(
                ExamResponse.fromEntity(exam),
                participant.getStartedAt(),
                participant.getDeadlineAt(),
                participant.getFinishedAt(),
                questions
        );
    }

    public Map<Long, String> listDrafts(ExamUserDetails actor, Long examId) {
        assertStudent(actor);
        assertAuthorized(actor.getUserId(), examId);
        List<ExamDraft> drafts = draftMapper.selectList(new QueryWrapper<ExamDraft>()
                .eq("exam_id", examId)
                .eq("student_id", actor.getUserId()));
        Map<Long, String> out = new HashMap<>();
        for (ExamDraft d : drafts) {
            out.put(d.getQuestionId(), d.getContent());
        }
        return out;
    }

    public String getDraft(ExamUserDetails actor, Long examId, Long questionId) {
        assertStudent(actor);
        assertAuthorized(actor.getUserId(), examId);
        ExamDraft draft = draftMapper.selectOne(new QueryWrapper<ExamDraft>()
                .eq("exam_id", examId)
                .eq("student_id", actor.getUserId())
                .eq("question_id", questionId));
        return draft != null && draft.getContent() != null ? draft.getContent() : "";
    }

    public void saveDraft(ExamUserDetails actor, Long examId, Long questionId, SaveDraftRequest request) {
        assertStudent(actor);
        Exam exam = examService.getByIdOrThrow(examId);
        assertAuthorized(actor.getUserId(), examId);
        if ("PAUSED".equals(exam.getStatus())) {
            throw new IllegalStateException("考试已暂停，无法保存草稿");
        }

        LocalDateTime now = LocalDateTime.now();
        int lateTolerance = exam.getLateToleranceMinutes() != null ? exam.getLateToleranceMinutes() : 30;
        LocalDateTime endAt = exam.getEndAt() != null ? exam.getEndAt() : LocalDateTime.now().plusHours(3);
        LocalDateTime lateAccessTime = endAt.plusMinutes(lateTolerance);
        if (now.isAfter(lateAccessTime)) {
            throw new IllegalStateException("Exam has ended, end time: " + endAt);
        }

        ExamParticipant p = getActiveParticipantOrThrow(actor.getUserId(), examId);
        assertQuestionInExamForStudent(examId, questionId, actor.getUserId(), exam.getMode());

        ExamDraft draft = draftMapper.selectOne(new QueryWrapper<ExamDraft>()
                .eq("exam_id", examId)
                .eq("student_id", actor.getUserId())
                .eq("question_id", questionId));
        if (draft == null) {
            draft = new ExamDraft();
            draft.setExamId(examId);
            draft.setStudentId(actor.getUserId());
            draft.setQuestionId(questionId);
            draft.setContent(request.content() != null ? request.content() : "");
            draft.setUpdatedAt(LocalDateTime.now());
            draftMapper.insert(draft);
        } else {
            draft.setContent(request.content() != null ? request.content() : "");
            draft.setUpdatedAt(LocalDateTime.now());
            draftMapper.updateById(draft);
        }
    }

    public Object runPublicCases(ExamUserDetails actor, Long examId, ExamRunRequest request) {
        assertStudent(actor);
        Exam exam = examService.getByIdOrThrow(examId);
        assertAuthorized(actor.getUserId(), examId);
        if ("PAUSED".equals(exam.getStatus())) {
            throw new IllegalStateException("考试已暂停，无法运行代码");
        }

        LocalDateTime now = LocalDateTime.now();
        int lateTolerance = exam.getLateToleranceMinutes() != null ? exam.getLateToleranceMinutes() : 30;
        LocalDateTime endAt = exam.getEndAt() != null ? exam.getEndAt() : LocalDateTime.now().plusHours(3);
        LocalDateTime lateAccessTime = endAt.plusMinutes(lateTolerance);
        if (now.isAfter(lateAccessTime)) {
            throw new IllegalStateException("Exam has ended, end time: " + endAt);
        }

        ExamParticipant p = getActiveParticipantOrThrow(actor.getUserId(), examId);
        assertQuestionInExamForStudent(examId, request.questionId(), actor.getUserId(), exam.getMode());

        Question question = questionMapper.selectById(request.questionId());
        if (question == null) {
            throw new IllegalArgumentException("Question does not exist");
        }
        if (question.getType() != QuestionType.PROGRAMMING) {
            throw new IllegalStateException("Only programming questions can be run");
        }
        
        List<QuestionTestCase> casesToRun = questionService.listPublicTestCases(question.getId());

        if (casesToRun.isEmpty()) {
            throw new IllegalStateException("No public test cases available for this question");
        }

        try {
            JudgingService.JudgeOutcome outcome = judgingService.runOnlyPublic(question, casesToRun, request.sourceCode(), request.languageId());
            return sanitizeOutcome(outcome, true);
        } catch (Exception e) {
            throw new RuntimeException("Code execution failed: " + e.getMessage(), e);
        }
    }

    @Transactional
    public ExamSubmissionResponse submitAnswer(ExamUserDetails actor, Long examId, ExamSubmitRequest request) {
        assertStudent(actor);
        Exam exam = examService.getByIdOrThrow(examId);
        assertAuthorized(actor.getUserId(), examId);
        if ("PAUSED".equals(exam.getStatus())) {
            throw new IllegalStateException("考试已暂停，无法提交答案");
        }
        ExamParticipant p = getActiveParticipantOrThrow(actor.getUserId(), examId);
        assertQuestionInExamForStudent(examId, request.questionId(), actor.getUserId(), exam.getMode());
        
        assertSubmitAllowed(p, exam);

        // 检查切屏次数限制
        assertSwitchScreenAllowed(exam, examId, actor.getUserId());

        antiCheatService.checkSubmitCooldown(examId, actor.getUserId(), request.questionId());

        Question question = questionMapper.selectById(request.questionId());
        if (question == null) {
            throw new IllegalArgumentException("Question does not exist");
        }

        // 使用 Redis 分布式锁防止并发重复提交
        String lockKey = "exam_submit:" + examId + ":" + actor.getUserId() + ":" + request.questionId();
        Boolean locked = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", java.time.Duration.ofSeconds(30));
        if (locked == null || !locked) {
            throw new IllegalStateException("正在提交中，请勿重复操作");
        }

        try {
            if (exam.getAllowResubmit() == null || exam.getAllowResubmit() != 1) {
                long existing = submissionMapper.selectCount(new QueryWrapper<ExamSubmission>()
                        .eq("exam_id", examId)
                        .eq("student_id", actor.getUserId())
                        .eq("question_id", request.questionId()));
                if (existing > 0) {
                    log.warn("重复提交被拒绝: examId={}, studentId={}, questionId={}, existing={}",
                            examId, actor.getUserId(), request.questionId(), existing);
                    throw new IllegalStateException("该题目已提交 (questionId=" + request.questionId() + ")，请勿重复提交");
                }
            }

            if (exam.getMaxSubmitCount() != null && exam.getMaxSubmitCount() > 0) {
                long submittedCount = submissionMapper.selectCount(new QueryWrapper<ExamSubmission>()
                        .eq("exam_id", examId)
                        .eq("student_id", actor.getUserId())
                        .eq("question_id", request.questionId()));
                if (submittedCount >= exam.getMaxSubmitCount()) {
                    throw new IllegalStateException("已达到最大提交次数限制");
                }
            }

        ExamQuestion eq = examQuestionMapper.selectOne(new QueryWrapper<ExamQuestion>()
                .eq("exam_id", examId)
                .eq("question_id", request.questionId())
                .eq(exam.getMode() == ExamMode.RANDOM, "student_id", actor.getUserId())
                .eq(exam.getMode() != ExamMode.RANDOM, "student_id", 0));
        if (eq == null) {
            throw new IllegalStateException("Question not in exam");
        }

        ExamSubmission submission = new ExamSubmission();
        submission.setExamId(examId);
        submission.setStudentId(actor.getUserId());
        submission.setQuestionId(request.questionId());
        submission.setCreatedAt(LocalDateTime.now());

        Object responseDetail;
        if (question.getType() == QuestionType.SINGLE_CHOICE) {
            if (request.selectedOption() == null || request.selectedOption().isBlank()) {
                throw new IllegalArgumentException("Please select an answer");
            }
            boolean correct = request.selectedOption().trim().equalsIgnoreCase(question.getChoiceCorrectOption());
            submission.setSelectedOption(request.selectedOption().trim());
            submission.setLanguageId(null);
            submission.setSourceCode(null);
            submission.setStatus(correct ? "AC" : "WA");
            submission.setScore(correct ? eq.getScore() : 0);
            Map<String, Object> detail = Map.of(
                    "type", "SINGLE_CHOICE",
                    "selected", submission.getSelectedOption(),
                    "passed", correct
            );
            submission.setDetailJson(judgingService.toJson(detail));
            responseDetail = Map.of("passed", correct);
        } else if (question.getType() == QuestionType.MULTIPLE_CHOICE) {
            if (request.selectedOption() == null || request.selectedOption().isBlank()) {
                throw new IllegalArgumentException("Please select answers");
            }
            String selected = request.selectedOption().trim().toUpperCase();
            String correct = question.getChoiceCorrectOption() == null ? "" : question.getChoiceCorrectOption().trim().toUpperCase();
            
            List<String> selectedList = parseChoiceOptions(selected);
            List<String> correctList = parseChoiceOptions(correct);
            Collections.sort(selectedList);
            Collections.sort(correctList);
            
            boolean allCorrect = selectedList.containsAll(correctList) && correctList.containsAll(selectedList);
            submission.setSelectedOption(selected);
            submission.setLanguageId(null);
            submission.setSourceCode(null);
            submission.setStatus(allCorrect ? "AC" : "WA");
            submission.setScore(allCorrect ? eq.getScore() : 0);
            Map<String, Object> detail = Map.of(
                    "type", "MULTIPLE_CHOICE",
                    "selected", selected,
                    "passed", allCorrect
            );
            submission.setDetailJson(judgingService.toJson(detail));
            responseDetail = Map.of("passed", allCorrect);
        } else if (question.getType() == QuestionType.TRUE_FALSE) {
            if (request.selectedOption() == null || request.selectedOption().isBlank()) {
                throw new IllegalArgumentException("请选择答案");
            }
            boolean correct = request.selectedOption().trim().equalsIgnoreCase(question.getChoiceCorrectOption());
            submission.setSelectedOption(request.selectedOption().trim());
            submission.setLanguageId(null);
            submission.setSourceCode(null);
            submission.setStatus(correct ? "AC" : "WA");
            submission.setScore(correct ? eq.getScore() : 0);
            Map<String, Object> detail = Map.of(
                    "type", "TRUE_FALSE",
                    "selected", submission.getSelectedOption(),
                    "passed", correct
            );
            submission.setDetailJson(judgingService.toJson(detail));
            responseDetail = Map.of("passed", correct);
        } else if (question.getType() == QuestionType.FILL_BLANK) {
            if (request.selectedOption() == null || request.selectedOption().isBlank()) {
                throw new IllegalArgumentException("请填写答案");
            }
            String correctOption = question.getChoiceCorrectOption();
            boolean correct = false;
            if (correctOption != null) {
                String[] correctParts = correctOption.split("\\|");
                for (String part : correctParts) {
                    if (part.trim().equalsIgnoreCase(request.selectedOption().trim())) {
                        correct = true;
                        break;
                    }
                }
            }
            submission.setSelectedOption(request.selectedOption().trim());
            submission.setLanguageId(null);
            submission.setSourceCode(null);
            submission.setStatus(correct ? "AC" : "WA");
            submission.setScore(correct ? eq.getScore() : 0);
            Map<String, Object> detail = Map.of(
                    "type", "FILL_BLANK",
                    "selected", submission.getSelectedOption(),
                    "passed", correct
            );
            submission.setDetailJson(judgingService.toJson(detail));
            responseDetail = Map.of("passed", correct);
        } else {
            if (request.languageId() == null || request.sourceCode() == null || request.sourceCode().isBlank()) {
                throw new IllegalArgumentException("Please provide code");
            }
            submission.setLanguageId(request.languageId());
            submission.setSourceCode(request.sourceCode());
            List<QuestionTestCase> allCases = questionService.listAllTestCases(question.getId());
            JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(question, allCases, request.sourceCode(), request.languageId(), eq.getScore());
            submission.setStatus(toShortStatus(outcome.statusId()));
            submission.setScore(outcome.earnedScore());
            submission.setDetailJson(judgingService.toJson(outcome));
            responseDetail = sanitizeOutcome(outcome, false);
        }

        submissionMapper.insert(submission);

        // Count distinct questions answered (avoid selectCount+groupBy which causes MyBatisSystemException)
        List<ExamSubmission> subs = submissionMapper.selectList(new QueryWrapper<ExamSubmission>()
                .eq("exam_id", examId)
                .eq("student_id", actor.getUserId())
                .select("DISTINCT question_id"));
        int answeredCount = subs != null ? subs.size() : 0;
        examMonitoringService.updateProgress(examId, actor.getUserId(), request.questionId(), answeredCount);

        return ExamSubmissionResponse.fromEntity(submission, responseDetail);
        } finally {
            redisTemplate.delete(lockKey);
        }
    }

    public List<ExamSubmissionResponse> listMySubmissions(ExamUserDetails actor, Long examId) {
        assertStudent(actor);
        assertAuthorized(actor.getUserId(), examId);
        List<ExamSubmission> submissions = submissionMapper.selectList(new QueryWrapper<ExamSubmission>()
                .eq("exam_id", examId)
                .eq("student_id", actor.getUserId())
                .orderByDesc("created_at"));
        return submissions.stream()
                .map(s -> ExamSubmissionResponse.fromEntity(s, sanitizeStoredSubmissionDetail(s)))
                .toList();
    }

    @Transactional
    public ExamResultResponse finishAndGetResult(ExamUserDetails actor, Long examId) {
        log.info("=== Finishing exam ===");
        log.info("examId: {}, userId: {}", examId, actor.getUserId());

        assertStudent(actor);
        log.debug("assertStudent passed");

        assertAuthorized(actor.getUserId(), examId);
        log.debug("assertAuthorized passed");

        // 使用 Redis 分布式锁防止并发交卷
        String lockKey = "exam_finish:" + examId + ":" + actor.getUserId();
        Boolean locked = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", java.time.Duration.ofSeconds(60));
        if (locked == null || !locked) {
            throw new IllegalStateException("正在提交中，请勿重复操作");
        }

        try {
        return doFinishAndGetResult(actor, examId);
        } finally {
            redisTemplate.delete(lockKey);
        }
    }

    private ExamResultResponse doFinishAndGetResult(ExamUserDetails actor, Long examId) {

        Exam exam = examService.getByIdOrThrow(examId);
        log.info("Exam name: {}", exam.getName());

        // 检查考试是否已暂停
        if ("PAUSED".equals(exam.getStatus())) {
            throw new IllegalStateException("考试已暂停，无法提交");
        }

        ExamParticipant p = getActiveParticipantOrThrow(actor.getUserId(), examId);
        log.debug("Got active participant");

        // 检查是否已超时（允许超时提交但记录标记）
        if (p.getDeadlineAt() != null && LocalDateTime.now().isAfter(p.getDeadlineAt())) {
            log.warn("Student {} submitting after deadline for exam {}", actor.getUserId(), examId);
        }

        if (p.getFinishedAt() == null) {
            log.debug("Marking exam as finished");
            p.setFinishedAt(LocalDateTime.now());
            int updated = participantMapper.updateById(p);
            if (updated == 0) {
                // 乐观锁冲突，说明并发提交，重新查询
                log.warn("Concurrent finish detected for exam {} student {}, reloading", examId, actor.getUserId());
                p = participantMapper.selectOne(new QueryWrapper<ExamParticipant>()
                        .eq("exam_id", examId)
                        .eq("student_id", actor.getUserId()));
                if (p == null || p.getFinishedAt() != null) {
                    throw new IllegalStateException("考试已提交，请勿重复操作");
                }
                // 重新设置 finishedAt 并更新
                p.setFinishedAt(LocalDateTime.now());
                int retryUpdated = participantMapper.updateById(p);
                if (retryUpdated == 0) {
                    throw new IllegalStateException("考试已提交，请勿重复操作");
                }
            }
        } else {
            log.debug("Exam already finished at: {}", p.getFinishedAt());
            throw new IllegalStateException("考试已提交，请勿重复操作");
        }
        
        log.debug("Loading exam questions...");
        List<ExamQuestion> examQuestions;
        if (exam.getMode() == ExamMode.RANDOM) {
            examQuestions = examQuestionMapper.selectList(new QueryWrapper<ExamQuestion>()
                    .eq("exam_id", examId)
                    .eq("student_id", actor.getUserId())
                    .orderByAsc("order_index"));
        } else {
            examQuestions = examService.listExamQuestions(examId);
        }
        log.info("Found {} exam questions", examQuestions.size());

        if (examQuestions.isEmpty()) {
            throw new IllegalStateException("Exam has no questions");
        }

        List<Long> questionIds = examQuestions.stream().map(ExamQuestion::getQuestionId).toList();
        Map<Long, Question> questionMap = new HashMap<>();
        if (!questionIds.isEmpty()) {
            for (Question q : questionMapper.selectBatchIds(questionIds)) {
                questionMap.put(q.getId(), q);
            }
        }
        Map<Long, Integer> scoreByQuestion = new HashMap<>();
        for (ExamQuestion eq : examQuestions) {
            Question q = questionMap.get(eq.getQuestionId());
            if (q == null || (q.getDeleted() != null && q.getDeleted() == 1)) {
                continue;
            }
            scoreByQuestion.put(eq.getQuestionId(), eq.getScore());
        }
        
        if (scoreByQuestion.isEmpty()) {
            throw new IllegalStateException("Exam has no valid questions to calculate score");
        }

        log.debug("Loading submissions...");
        List<ExamSubmission> submissions = submissionMapper.selectList(new QueryWrapper<ExamSubmission>()
                .eq("exam_id", examId)
                .eq("student_id", actor.getUserId()));
        log.info("Found {} submissions", submissions.size());

        Map<Long, List<ExamSubmission>> byQuestion = new HashMap<>();
        for (ExamSubmission s : submissions) {
            byQuestion.computeIfAbsent(s.getQuestionId(), k -> new ArrayList<>()).add(s);
        }

        int total = 0;
        log.debug("Calculating violation penalty...");
        int violationPenalty = antiCheatService.calculateViolationPenalty(examId, actor.getUserId());
        log.info("Violation penalty: {}", violationPenalty);
        
        log.debug("Processing question details...");
        List<Map<String, Object>> detailItems = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : scoreByQuestion.entrySet()) {
            Long qid = entry.getKey();
            Integer fullScore = entry.getValue();
            log.debug("  Question: {}, full score: {}", qid, fullScore);
            
            List<ExamSubmission> list = byQuestion.getOrDefault(qid, List.of());
            log.debug("    Submissions count: {}", list.size());
            
            ExamSubmission best = list.stream()
                    .max(Comparator.comparingInt(s -> s.getScore() == null ? 0 : s.getScore()))
                    .orElse(null);
            
            int earned = best == null ? 0 : (best.getScore() == null ? 0 : best.getScore());
            total += earned;
            
            String status = best == null ? "NOT_SUBMITTED" : (best.getStatus() != null ? best.getStatus() : "UNKNOWN");
            Long submissionId = best == null ? null : best.getId();
            log.debug("    Earned: {}, status: {}, submissionId: {}", earned, status, submissionId);
            
            Map<String, Object> item = new HashMap<>();
            item.put("questionId", qid);
            item.put("fullScore", fullScore != null ? fullScore : 0);
            item.put("earnedScore", earned);
            item.put("submissionId", submissionId);
            item.put("status", status);
            detailItems.add(item);
        }
        log.info("Processed {} question details", detailItems.size());

        int finalScore = Math.max(0, total - violationPenalty);
        log.info("Final score: {}", finalScore);

        log.debug("Recording wrong answers...");
        for (Map.Entry<Long, Integer> entry : scoreByQuestion.entrySet()) {
            Long qid = entry.getKey();
            Integer fullScore = entry.getValue();
            
            List<ExamSubmission> list = byQuestion.getOrDefault(qid, List.of());
            ExamSubmission best = list.stream()
                    .max(Comparator.comparingInt(s -> s.getScore() == null ? 0 : s.getScore()))
                    .orElse(null);
            
            int earned = best == null ? 0 : (best.getScore() == null ? 0 : best.getScore());
            if (earned < (fullScore != null ? fullScore : 0)) {
                log.debug("  Question {} wrong, recording to wrong questions", qid);
                wrongQuestionService.recordWrongAnswer(actor.getUserId(), qid);
            }
        }
        log.debug("Wrong answers recorded");

        try {
            log.debug("Saving exam result...");
            ExamResult result = resultMapper.selectOne(new QueryWrapper<ExamResult>()
                    .eq("exam_id", examId)
                    .eq("student_id", actor.getUserId()));
            String detailJson = toJson(detailItems);
            String hash = computeDataHash(examId, actor.getUserId(), finalScore, detailJson);
            if (result == null) {
                log.debug("Creating new exam result");
                result = new ExamResult();
                result.setExamId(examId);
                result.setStudentId(actor.getUserId());
                result.setTotalScore(finalScore);
                log.debug("detailJson length: {}", (detailJson != null ? detailJson.length() : 0));
                result.setDetailJson(detailJson);
                result.setDataHash(hash);
                result.setCreatedAt(LocalDateTime.now());
                result.setUpdatedAt(LocalDateTime.now());
                log.debug("Inserting result...");
                resultMapper.insert(result);
                log.debug("Result inserted");
            } else {
                log.debug("Updating existing exam result");
                result.setTotalScore(finalScore);
                log.debug("detailJson length: {}", (detailJson != null ? detailJson.length() : 0));
                result.setDetailJson(detailJson);
                result.setDataHash(hash);
                result.setUpdatedAt(LocalDateTime.now());
                log.debug("Updating result...");
                int updated = resultMapper.updateById(result);
                if (updated == 0) {
                    log.warn("Optimistic lock conflict when updating exam result for exam {} student {}, retrying", examId, actor.getUserId());
                    // 重新读取并更新
                    result = resultMapper.selectOne(new QueryWrapper<ExamResult>()
                            .eq("exam_id", examId)
                            .eq("student_id", actor.getUserId()));
                    if (result != null) {
                        result.setTotalScore(finalScore);
                        result.setDetailJson(detailJson);
                        result.setDataHash(hash);
                        result.setUpdatedAt(LocalDateTime.now());
                        int retryUpdated = resultMapper.updateById(result);
                        if (retryUpdated == 0) {
                            log.error("Failed to update exam result after retry for exam {} student {}", examId, actor.getUserId());
                        }
                    }
                }
                log.debug("Result updated");
            }

            log.debug("Building response...");
            ExamResultResponse response = ExamResultResponse.fromEntity(result, detailItems);
            examMonitoringService.markSubmitted(examId, actor.getUserId(), finalScore);

            // 发送成绩通知给学生
            notificationService.sendGradeNotification(
                actor.getUserId(), "考试", exam.getName(),
                finalScore, "EXAM", examId);

            log.info("=== Exam finished ===");
            return response;
        } catch (Exception e) {
            log.error("Failed to save exam result", e);
            throw new RuntimeException("Failed to save exam result: " + e.getMessage(), e);
        }
    }

    public ExamResultResponse getMyResult(ExamUserDetails actor, Long examId) {
        assertStudent(actor);
        assertAuthorized(actor.getUserId(), examId);
        ExamResult result = resultMapper.selectOne(new QueryWrapper<ExamResult>()
                .eq("exam_id", examId)
                .eq("student_id", actor.getUserId()));
        if (result == null) {
            return null;
        }
        // 验证数据完整性
        if (!verifyResultIntegrity(result)) {
            log.warn("Data integrity check failed for exam result: examId={}, studentId={}", examId, actor.getUserId());
        }
        Object detail = fromJson(result.getDetailJson());
        return ExamResultResponse.fromEntity(result, detail);
    }

    private Object sanitizeStoredSubmissionDetail(ExamSubmission submission) {
        if (submission.getDetailJson() == null || submission.getDetailJson().isBlank()) {
            return null;
        }
        Object raw = fromJson(submission.getDetailJson());
        if (!(raw instanceof Map<?, ?> rawMap)) {
            return raw;
        }
        Map<String, Object> map = new HashMap<>();
        for (Map.Entry<?, ?> e : rawMap.entrySet()) {
            if (e.getKey() instanceof String key) {
                map.put(key, e.getValue());
            }
        }
        Object casesRaw = map.get("cases");
        if (casesRaw instanceof List<?> list) {
            List<Map<String, Object>> filtered = new ArrayList<>();
            for (Object item : list) {
                if (!(item instanceof Map<?, ?> im)) {
                    continue;
                }
                Object hidden = im.get("hidden");
                if (hidden instanceof Boolean b && b) {
                    continue;
                }
                Map<String, Object> c = new HashMap<>();
                Object idx = im.get("index");
                if (idx != null) c.put("index", idx);
                Object status = im.get("status");
                if (status != null) c.put("status", status);
                Object statusId = im.get("statusId");
                if (statusId != null) c.put("statusId", statusId);
                Object passed = im.get("passed");
                if (passed != null) c.put("passed", passed);
                Object stdout = im.get("stdout");
                if (stdout != null) c.put("stdout", stdout);
                Object stderr = im.get("stderr");
                if (stderr != null) c.put("stderr", stderr);
                Object compileOutput = im.get("compileOutput");
                if (compileOutput != null) c.put("compileOutput", compileOutput);
                Object time = im.get("time");
                if (time != null) c.put("time", time);
                Object memory = im.get("memory");
                if (memory != null) c.put("memory", memory);
                filtered.add(c);
            }
            map.put("cases", filtered);
        }
        map.remove("expectedOutput");
        return map;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("JSON serialization failed", e);
        }
    }

    private Object fromJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return null;
        }
    }

    private void assertAuthorized(Long studentId, Long examId) {
        // 1. 先检查 exam_students 表（直接授权）
        long ok = examStudentMapper.selectCount(new QueryWrapper<ExamStudent>()
                .eq("exam_id", examId)
                .eq("student_id", studentId));
        if (ok > 0) {
            return;
        }

        // 2. 再检查 exam_classes 表（通过班级间接授权）
        List<ExamClass> examClasses = examClassMapper.selectList(
                new QueryWrapper<ExamClass>().eq("exam_id", examId));
        for (ExamClass ec : examClasses) {
            long classOk = classStudentMapper.selectCount(
                    new QueryWrapper<ClassStudent>()
                            .eq("class_id", ec.getClassId())
                            .eq("student_id", studentId));
            if (classOk > 0) {
                // 学生属于考试的关联班级，自动添加到 exam_students 并放行
                ExamStudent es = new ExamStudent();
                es.setExamId(examId);
                es.setStudentId(studentId);
                examStudentMapper.insert(es);
                return;
            }
        }

        throw new IllegalStateException("Not authorized to take this exam");
    }

    private ExamParticipant getActiveParticipantOrThrow(Long studentId, Long examId) {
        ExamParticipant p = participantMapper.selectOne(new QueryWrapper<ExamParticipant>()
                .eq("exam_id", examId)
                .eq("student_id", studentId));
        if (p == null) {
            throw new IllegalStateException("Exam not started");
        }
        return p;
    }

    private void assertSubmitAllowed(ExamParticipant participant, Exam exam) {
        LocalDateTime now = LocalDateTime.now();
        int lateTolerance = exam.getLateToleranceMinutes() != null ? exam.getLateToleranceMinutes() : 30;
        LocalDateTime endAt = exam.getEndAt() != null ? exam.getEndAt() : LocalDateTime.now().plusHours(3);
        LocalDateTime lateAccessTime = endAt.plusMinutes(lateTolerance);

        if (participant.getFinishedAt() != null) {
            if (exam.getAllowResume() == null || exam.getAllowResume() != 1) {
                throw new IllegalStateException("Exam has ended");
            }
        }

        // If still within lateAccessTime, allow submission even if deadline has passed
        if (now.isAfter(lateAccessTime)) {
            throw new IllegalStateException("Exam has ended, end time: " + endAt);
        }

        // Only check deadline if resume is not allowed
        if ((exam.getAllowResume() == null || exam.getAllowResume() != 1) && participant.getDeadlineAt() != null && now.isAfter(participant.getDeadlineAt())) {
            throw new IllegalStateException("Exam time has expired");
        }
    }

    private void assertQuestionInExamForStudent(Long examId, Long questionId, Long studentId, ExamMode mode) {
        QueryWrapper<ExamQuestion> qw = new QueryWrapper<ExamQuestion>()
                .eq("exam_id", examId)
                .eq("question_id", questionId);
        if (mode == ExamMode.RANDOM) {
            qw.eq("student_id", studentId);
        } else {
            qw.eq("student_id", 0);
        }
        long ok = examQuestionMapper.selectCount(qw);
        if (ok == 0) {
            throw new IllegalArgumentException("Question not in exam");
        }
    }

    private static void assertStudent(ExamUserDetails actor) {
        if (actor.getRole() != Role.STUDENT) {
            throw new IllegalStateException("Student role required");
        }
    }

    /**
     * 检查切屏次数是否超过限制
     */
    private void assertSwitchScreenAllowed(Exam exam, Long examId, Long studentId) {
        if (exam.getMaxSwitchCount() == null || exam.getMaxSwitchCount() <= 0) {
            return; // 未设置限制
        }
        Map<String, Object> limitCheck = examMonitoringService.checkScreenSwitchLimit(examId, studentId);
        boolean exceeded = (Boolean) limitCheck.getOrDefault("exceeded", false);
        boolean autoSubmit = (Boolean) limitCheck.getOrDefault("autoSubmit", false);
        if (exceeded) {
            if (autoSubmit) {
                log.warn("学生 {} 切屏次数超限，自动提交考试", studentId);
                examMonitoringService.recordViolationWithPenalty(
                        examId, studentId, "SWITCH_SCREEN_EXCEED",
                        "切屏次数超过上限(" + exam.getMaxSwitchCount() + "次)，考试自动终止",
                        null, null, null, exam.getTotalScore());
            }
            throw new IllegalStateException("切屏次数已达上限(" + exam.getMaxSwitchCount() + "次)，请规范考试行为");
        }
        int remaining = (int) limitCheck.getOrDefault("remaining", 0);
        int maxCount = (int) limitCheck.getOrDefault("maxCount", 0);
        int currentCount = (int) limitCheck.getOrDefault("currentCount", 0);
        if (maxCount - currentCount <= 1 && remaining <= 1) {
            log.warn("学生 {} 切屏次数即将超限，当前: {}, 上限: {}", studentId, currentCount, maxCount);
        }
    }

    private Object sanitizeOutcome(JudgingService.JudgeOutcome outcome, boolean includeInput) {
        List<Map<String, Object>> cases = new ArrayList<>();
        for (JudgingService.CaseDetail c : outcome.cases()) {
            if (Boolean.TRUE.equals(c.hidden())) {
                continue;
            }
            Map<String, Object> item = new HashMap<>();
            item.put("index", c.index());
            item.put("status", cleanString(c.status()));
            item.put("statusId", c.statusId());
            item.put("passed", c.passed());
            if (includeInput) {
                item.put("input", cleanString(c.input()));
            }
            item.put("stdout", cleanString(c.stdout()));
            item.put("stderr", cleanString(c.stderr()));
            item.put("compileOutput", cleanString(c.compileOutput()));
            item.put("time", cleanString(c.time()));
            item.put("memory", cleanString(c.memory()));
            cases.add(item);
        }
        return Map.of(
                "status", cleanString(outcome.status()),
                "statusId", outcome.statusId(),
                "passedCount", outcome.passedCount(),
                "totalCount", outcome.totalCount(),
                "cases", cases
        );
    }

    private static String cleanString(String input) {
        if (input == null) {
            return "";
        }

        StringBuilder result = new StringBuilder();
        int garbageCount = 0;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            int charCode = (int) c;
            if ((charCode >= 0x25C6 && charCode <= 0x25CB) ||
                (charCode >= 0x25A0 && charCode <= 0x25A1)) {
                garbageCount++;
                if (garbageCount > 3) {
                    continue;
                }
            } else {
                garbageCount = 0;
            }

            if (c >= 32 && c < 127) {
                result.append(c);
            } else if (c == '\n' || c == '\r' || c == '\t') {
                result.append(c);
            } else if ((charCode >= 0x4E00 && charCode <= 0x9FFF) ||
                       (charCode >= 0x3400 && charCode <= 0x4DBF) ||
                       (charCode >= 0x3000 && charCode <= 0x303F) ||
                       (charCode >= 0xFF00 && charCode <= 0xFFEF)) {
                result.append(c);
            }
        }

        String cleaned = result.toString().trim();

        if (cleaned.isEmpty() || containsMostlyGarbage(input, cleaned)) {
            return "[Output contains undisplayable characters]";
        }

        return cleaned;
    }

    private static boolean containsMostlyGarbage(String original, String cleaned) {
        if (original.length() == 0) return false;
        return cleaned.length() < original.length() * 0.3;
    }

    private static String toShortStatus(Integer judge0StatusId) {
        if (judge0StatusId == null) {
            return "UNKNOWN";
        }
        return switch (judge0StatusId) {
            case 3 -> "AC";
            case 4 -> "WA";
            case 5 -> "TLE";
            case 6 -> "MLE";
            case 7 -> "CE";
            case 8 -> "RE";
            default -> "UNKNOWN";
        };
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

    List<ExamQuestion> getOrGenerateRandomQuestions(Exam exam, Long studentId) {
        // 先检查是否已生成（快速路径）
        List<ExamQuestion> existing = examQuestionMapper.selectList(new QueryWrapper<ExamQuestion>()
                .eq("exam_id", exam.getId())
                .eq("student_id", studentId)
                .orderByAsc("order_index"));
        if (!existing.isEmpty()) {
            return existing;
        }

        // 使用 Redis 分布式锁防止并发生成随机题目
        String lockKey = "exam_random:" + exam.getId() + ":" + studentId;
        Boolean locked = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", java.time.Duration.ofSeconds(30));
        if (locked == null || !locked) {
            // 等待其他线程生成完毕后重试查询
            try { Thread.sleep(500); } catch (InterruptedException ignored) {}
            existing = examQuestionMapper.selectList(new QueryWrapper<ExamQuestion>()
                    .eq("exam_id", exam.getId())
                    .eq("student_id", studentId)
                    .orderByAsc("order_index"));
            if (!existing.isEmpty()) {
                return existing;
            }
            throw new IllegalStateException("随机组卷生成中，请稍后重试");
        }

        try {
        // 双重检查：获取锁后再次确认
        existing = examQuestionMapper.selectList(new QueryWrapper<ExamQuestion>()
                .eq("exam_id", exam.getId())
                .eq("student_id", studentId)
                .orderByAsc("order_index"));
        if (!existing.isEmpty()) {
            return existing;
        }

        List<Question> pool = questionMapper.selectList(new QueryWrapper<Question>()
                .eq("deleted", 0)
                .eq("published", 1));

        List<String> difficulties = splitCsv(exam.getRandomDifficulties());
        List<String> kpFilters = splitCsv(exam.getRandomKnowledgePoints());
        List<String> typeFilters = splitCsv(exam.getRandomTypes());

        List<Question> filtered = new ArrayList<>();
        for (Question q : pool) {
            if (difficulties != null && !difficulties.isEmpty()) {
                if (q.getDifficulty() == null || !difficulties.contains(q.getDifficulty().name())) {
                    continue;
                }
            }
            if (typeFilters != null && !typeFilters.isEmpty()) {
                if (q.getType() == null || !typeFilters.contains(q.getType().name())) {
                    continue;
                }
            }
            if (kpFilters != null && !kpFilters.isEmpty()) {
                String kp = q.getKnowledgePoints() == null ? "" : q.getKnowledgePoints();
                boolean hit = false;
                for (String f : kpFilters) {
                    if (!f.isBlank() && kp.contains(f.trim())) {
                        hit = true;
                        break;
                    }
                }
                if (!hit) {
                    continue;
                }
            }
            filtered.add(q);
        }

        Collections.shuffle(filtered);
        int count = Math.min(exam.getRandomCount(), filtered.size());
        if (count <= 0) {
            throw new IllegalStateException("没有满足条件的题目可用于随机组卷");
        }

        int totalScore = exam.getTotalScore() != null ? exam.getTotalScore() : 100;
        int per = totalScore / count;
        int remainder = totalScore % count;

        List<ExamQuestion> eqs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Question q = filtered.get(i);
            ExamQuestion eq = new ExamQuestion();
            eq.setExamId(exam.getId());
            eq.setQuestionId(q.getId());
            eq.setStudentId(studentId);
            int score = per;
            if (remainder > 0) {
                score += 1;
                remainder--;
            }
            eq.setScore(score);
            eq.setOrderIndex(i);
            examQuestionMapper.insert(eq);
            eqs.add(eq);
        }

        return eqs;
        } finally {
            redisTemplate.delete(lockKey);
        }
    }

    private static List<String> splitCsv(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        List<String> result = new ArrayList<>();
        for (String part : input.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isBlank()) {
                result.add(trimmed);
            }
        }
        return result.isEmpty() ? null : result;
    }

    private String computeDataHash(Long examId, Long studentId, int totalScore, String detailJson) {
        try {
            String raw = examId + ":" + studentId + ":" + totalScore + ":" + (detailJson != null ? detailJson : "");
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(hmacKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] hashBytes = mac.doFinal(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("计算数据哈希失败: {}", e.getMessage());
            return null;
        }
    }

    public boolean verifyResultIntegrity(ExamResult result) {
        if (result == null || result.getDataHash() == null) {
            return false;
        }
        String expected = computeDataHash(result.getExamId(), result.getStudentId(),
                result.getTotalScore() != null ? result.getTotalScore() : 0, result.getDetailJson());
        return expected != null && expected.equals(result.getDataHash());
    }
}
