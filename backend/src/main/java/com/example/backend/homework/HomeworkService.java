package com.example.backend.homework;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.homework.dto.*;
import com.example.backend.course.ClassStudent;
import com.example.backend.homework.HomeworkClass;
import com.example.backend.judge.JudgingService;
import com.example.backend.mapper.*;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.notification.NotificationService;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.question.QuestionType;
import com.example.backend.question.QuestionService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.similarity.CodeSimilarityResult;
import com.example.backend.similarity.CodeSimilarityService;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Slf4j
@Service
public class HomeworkService {
    private final HomeworkMapper homeworkMapper;
    private final HomeworkQuestionMapper homeworkQuestionMapper;
    private final HomeworkStudentMapper homeworkStudentMapper;
    private final HomeworkSubmissionMapper homeworkSubmissionMapper;
    private final HomeworkResultMapper homeworkResultMapper;
    private final HomeworkClassMapper homeworkClassMapper;
    private final ClassStudentMapper classStudentMapper;
    private final QuestionMapper questionMapper;
    private final QuestionService questionService;
    private final JudgingService judgingService;
    private final WrongQuestionService wrongQuestionService;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;
    private final ExamUserMapper userMapper;
    private final CodeSimilarityService codeSimilarityService;
    private final CodeSimilarityResultMapper codeSimilarityResultMapper;
    private final StringRedisTemplate redisTemplate;

    public HomeworkService(
            HomeworkMapper homeworkMapper,
            HomeworkQuestionMapper homeworkQuestionMapper,
            HomeworkStudentMapper homeworkStudentMapper,
            HomeworkSubmissionMapper homeworkSubmissionMapper,
            HomeworkResultMapper homeworkResultMapper,
            HomeworkClassMapper homeworkClassMapper,
            ClassStudentMapper classStudentMapper,
            QuestionMapper questionMapper,
            QuestionService questionService,
            JudgingService judgingService,
            WrongQuestionService wrongQuestionService,
            NotificationService notificationService,
            ObjectMapper objectMapper,
            ExamUserMapper userMapper,
            CodeSimilarityService codeSimilarityService,
            CodeSimilarityResultMapper codeSimilarityResultMapper,
            StringRedisTemplate redisTemplate) {
        this.homeworkMapper = homeworkMapper;
        this.homeworkQuestionMapper = homeworkQuestionMapper;
        this.homeworkStudentMapper = homeworkStudentMapper;
        this.homeworkSubmissionMapper = homeworkSubmissionMapper;
        this.homeworkResultMapper = homeworkResultMapper;
        this.homeworkClassMapper = homeworkClassMapper;
        this.classStudentMapper = classStudentMapper;
        this.questionMapper = questionMapper;
        this.questionService = questionService;
        this.judgingService = judgingService;
        this.wrongQuestionService = wrongQuestionService;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
        this.userMapper = userMapper;
        this.codeSimilarityService = codeSimilarityService;
        this.codeSimilarityResultMapper = codeSimilarityResultMapper;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public Homework create(ExamUserDetails actor, CreateHomeworkRequest request) {
        assertTeacherOrAdmin(actor);
        Homework homework = new Homework();
        homework.setName(request.name());
        homework.setCourseId(request.courseId());
        homework.setDescription(request.description());
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startAt = request.startAt() != null ? request.startAt() : now;
        LocalDateTime endAt = request.endAt();
        if (endAt == null && homework.getEndAt() == null) {
            endAt = now.plusDays(7);
        }
        homework.setStartAt(startAt);
        homework.setEndAt(endAt);
        homework.setTotalScore(request.totalScore() != null ? request.totalScore() : 100);
        homework.setMaxSubmitCount(request.maxSubmitCount() != null ? request.maxSubmitCount() : -1);
        homework.setGradingMode(request.gradingMode() != null ? request.gradingMode() : "AUTO");
        homework.setAllowLateSubmit(Boolean.TRUE.equals(request.allowLateSubmit()) ? 1 : 0);
        homework.setLateSubmitPenalty(request.lateSubmitPenalty() != null ? request.lateSubmitPenalty() : 0);
        homework.setPublished(0);
        homework.setCreatedBy(actor.getUserId());
        homework.setCreatedAt(LocalDateTime.now());
        homework.setUpdatedAt(LocalDateTime.now());
        homework.setDeleted(0);
        validateHomework(homework);
        homeworkMapper.insert(homework);
        return homework;
    }

    @Transactional
    public Homework update(ExamUserDetails actor, Long homeworkId, UpdateHomeworkRequest request) {
        assertTeacherOrAdmin(actor);
        Homework homework = getForEdit(actor, homeworkId);
        homework.setName(request.name());
        homework.setCourseId(request.courseId());
        homework.setDescription(request.description());
        homework.setStartAt(request.startAt());
        homework.setEndAt(request.endAt());
        homework.setTotalScore(request.totalScore());
        homework.setMaxSubmitCount(request.maxSubmitCount());
        homework.setGradingMode(request.gradingMode());
        homework.setAllowLateSubmit(Boolean.TRUE.equals(request.allowLateSubmit()) ? 1 : 0);
        homework.setLateSubmitPenalty(request.lateSubmitPenalty());
        homework.setUpdatedAt(LocalDateTime.now());
        validateHomework(homework);
        homeworkMapper.updateById(homework);
        return homework;
    }

    @Transactional
    public void delete(ExamUserDetails actor, Long homeworkId) {
        assertTeacherOrAdmin(actor);
        Homework homework = getForEdit(actor, homeworkId);
        homework.setDeleted(1);
        homework.setUpdatedAt(LocalDateTime.now());
        homeworkMapper.updateById(homework);
    }

    public Homework getForEdit(ExamUserDetails actor, Long homeworkId) {
        assertTeacherOrAdmin(actor);
        Homework homework = homeworkMapper.selectById(homeworkId);
        if (homework == null || (homework.getDeleted() != null && homework.getDeleted() == 1)) {
            throw new IllegalArgumentException("作业不存在");
        }
        if (isAdmin(actor)) {
            return homework;
        }
        if (!actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("仅创建者可管理");
        }
        return homework;
    }

    public List<Homework> listForActor(ExamUserDetails actor) {
        QueryWrapper<Homework> qw = new QueryWrapper<Homework>().eq("deleted", 0);
        if (actor.getRole() == Role.STUDENT) {
            List<Long> homeworkIds = homeworkStudentMapper.selectList(
                    new QueryWrapper<HomeworkStudent>().eq("student_id", actor.getUserId()))
                    .stream()
                    .map(HomeworkStudent::getHomeworkId)
                    .toList();
            if (homeworkIds.isEmpty()) {
                return List.of();
            }
            qw.in("id", homeworkIds).eq("published", 1);
            return homeworkMapper.selectList(qw.orderByDesc("id"));
        }
        assertTeacherOrAdmin(actor);
        if (!isAdmin(actor)) {
            qw.eq("created_by", actor.getUserId());
        }
        return homeworkMapper.selectList(qw.orderByDesc("id"));
    }

    public PageResult<Homework> listForActorPaged(ExamUserDetails actor, long page, long size, String keyword, Long courseId) {
        QueryWrapper<Homework> qw = new QueryWrapper<Homework>().eq("deleted", 0);
        if (keyword != null && !keyword.isBlank()) {
            qw.like("name", keyword);
        }
        if (courseId != null) {
            qw.eq("course_id", courseId);
        }
        if (actor.getRole() == Role.STUDENT) {
            List<Long> homeworkIds = homeworkStudentMapper.selectList(
                    new QueryWrapper<HomeworkStudent>().eq("student_id", actor.getUserId()))
                    .stream().map(HomeworkStudent::getHomeworkId).toList();
            if (homeworkIds.isEmpty()) {
                return PageResult.ok(List.of(), 0, page, size);
            }
            qw.in("id", homeworkIds).eq("published", 1);
        } else {
            assertTeacherOrAdmin(actor);
            if (!isAdmin(actor)) {
                qw.eq("created_by", actor.getUserId());
            }
        }
        Page<Homework> pageResult = homeworkMapper.selectPage(new Page<>(page, size), qw.orderByDesc("id"));
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), page, size);
    }

    public Homework getByIdOrThrow(Long homeworkId) {
        Homework homework = homeworkMapper.selectById(homeworkId);
        if (homework == null || (homework.getDeleted() != null && homework.getDeleted() == 1)) {
            throw new IllegalArgumentException("作业不存在");
        }
        return homework;
    }

    @Transactional
    public void setHomeworkQuestions(ExamUserDetails actor, Long homeworkId, SetHomeworkQuestionsRequest request) {
        Homework homework = getForEdit(actor, homeworkId);
        if (homework.getPublished() != null && homework.getPublished() == 1) {
            throw new IllegalStateException("已发布作业不可修改题目");
        }
        homeworkQuestionMapper.delete(new QueryWrapper<HomeworkQuestion>().eq("homework_id", homeworkId));
        int i = 0;
        int sum = 0;
        for (HomeworkQuestionItemRequest item : request.questions()) {
            Question question = questionMapper.selectById(item.questionId());
            if (question == null || (question.getDeleted() != null && question.getDeleted() == 1)) {
                throw new IllegalArgumentException("题目不存在: " + item.questionId());
            }
            HomeworkQuestion hq = new HomeworkQuestion();
            hq.setHomeworkId(homeworkId);
            hq.setQuestionId(item.questionId());
            hq.setScore(item.score());
            hq.setOrderIndex(item.orderIndex() == null ? i : item.orderIndex());
            homeworkQuestionMapper.insert(hq);
            sum += item.score();
            i++;
        }
        homework.setTotalScore(sum);
        homework.setUpdatedAt(LocalDateTime.now());
        homeworkMapper.updateById(homework);
    }

    @Transactional
    public void setHomeworkStudents(ExamUserDetails actor, Long homeworkId, SetHomeworkStudentsRequest request) {
        Homework homework = getForEdit(actor, homeworkId);
        if (homework.getPublished() != null && homework.getPublished() == 1) {
            throw new IllegalStateException("已发布作业不可修改学生范围");
        }
        homeworkStudentMapper.delete(new QueryWrapper<HomeworkStudent>().eq("homework_id", homeworkId));
        if (request.studentIds() == null || request.studentIds().isEmpty()) {
            return; // 清空场景
        }
        // 校验：所有 studentId 必须是学生角色且未被禁用
        List<Long> studentIds = request.studentIds().stream().distinct().toList();
        List<ExamUser> validStudents = userMapper.selectBatchIds(studentIds).stream()
                .filter(u -> u.getRole() == Role.STUDENT)
                .filter(u -> u.getEnabled() == null || u.getEnabled() == 1)
                .toList();
        for (ExamUser u : validStudents) {
            HomeworkStudent hs = new HomeworkStudent();
            hs.setHomeworkId(homeworkId);
            hs.setStudentId(u.getId());
            homeworkStudentMapper.insert(hs);
        }
    }

    /**
     * 列出作业已授权的学生（带用户名/学号），供教师端授权对话框渲染
     */
    public List<HomeworkStudentInfo> listHomeworkStudentsWithUserInfo(Long homeworkId) {
        List<HomeworkStudent> hsList = homeworkStudentMapper.selectList(
                new QueryWrapper<HomeworkStudent>().eq("homework_id", homeworkId));
        if (hsList.isEmpty()) return List.of();
        List<Long> studentIds = hsList.stream().map(HomeworkStudent::getStudentId).toList();
        Map<Long, ExamUser> userMap = userMapper.selectBatchIds(studentIds).stream()
                .collect(Collectors.toMap(ExamUser::getId, u -> u, (a, b) -> a));
        return hsList.stream()
                .map(hs -> {
                    ExamUser u = userMap.get(hs.getStudentId());
                    if (u == null) return null;
                    return new HomeworkStudentInfo(
                            hs.getId(),
                            hs.getHomeworkId(),
                            u.getId(),
                            u.getUsername(),
                            u.getRealName(),
                            u.getStudentNumber(),
                            null,
                            null,
                            null
                    );
                })
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional
    public void removeHomeworkStudent(ExamUserDetails actor, Long homeworkId, Long studentId) {
        Homework homework = getForEdit(actor, homeworkId);
        if (homework.getPublished() != null && homework.getPublished() == 1) {
            throw new IllegalStateException("已发布作业不可修改学生范围");
        }
        homeworkStudentMapper.delete(new QueryWrapper<HomeworkStudent>()
                .eq("homework_id", homeworkId)
                .eq("student_id", studentId));
    }

    @Transactional
    public void publish(ExamUserDetails actor, Long homeworkId) {
        Homework homework = getForEdit(actor, homeworkId);
        if (homework.getPublished() != null && homework.getPublished() == 1) {
            return;
        }
        long count = homeworkQuestionMapper.selectCount(new QueryWrapper<HomeworkQuestion>().eq("homework_id", homeworkId));
        if (count == 0) {
            throw new IllegalStateException("请先设置作业题目");
        }

        // 确保 startAt 和 endAt 已设置
        LocalDateTime now = LocalDateTime.now();
        if (homework.getStartAt() == null) {
            homework.setStartAt(now);
        }
        if (homework.getEndAt() == null) {
            homework.setEndAt(now.plusDays(7));
        }

        List<Long> classIds = homeworkClassMapper.selectList(
                new QueryWrapper<HomeworkClass>().eq("homework_id", homeworkId))
                .stream().map(HomeworkClass::getClassId).toList();

        if (!classIds.isEmpty()) {
            // 收集所有班级的学生ID（去重）
            Set<Long> classStudentIds = new LinkedHashSet<>();
            for (Long classId : classIds) {
                List<ClassStudent> classStudents = classStudentMapper.selectList(
                        new QueryWrapper<ClassStudent>().eq("class_id", classId));
                for (ClassStudent cs : classStudents) {
                    classStudentIds.add(cs.getStudentId());
                }
            }

            // 获取当前已授权的学生ID
            List<Long> currentStudentIds = homeworkStudentMapper.selectList(
                    new QueryWrapper<HomeworkStudent>().eq("homework_id", homeworkId))
                    .stream().map(HomeworkStudent::getStudentId).toList();

            // 添加班级中还没有授权的学生（保留手动添加的学生）
            for (Long studentId : classStudentIds) {
                if (!currentStudentIds.contains(studentId)) {
                    HomeworkStudent hs = new HomeworkStudent();
                    hs.setHomeworkId(homeworkId);
                    hs.setStudentId(studentId);
                    homeworkStudentMapper.insert(hs);
                }
            }
        }

        homework.setPublished(1);
        homework.setUpdatedAt(LocalDateTime.now());
        homeworkMapper.updateById(homework);

        List<Long> studentIds = homeworkStudentMapper.selectList(
                new QueryWrapper<HomeworkStudent>().eq("homework_id", homeworkId))
                .stream().map(HomeworkStudent::getStudentId).toList();
        if (!studentIds.isEmpty()) {
            notificationService.sendHomeworkPublishedNotification(
                    homeworkId, homework.getName(),
                    homework.getEndAt() != null ? homework.getEndAt().toString() : "未设置",
                    studentIds);
        }
    }

    public void setHomeworkClasses(ExamUserDetails actor, Long homeworkId, List<Long> classIds) {
        Homework homework = getForEdit(actor, homeworkId);
        if (homework.getPublished() != null && homework.getPublished() == 1) {
            throw new IllegalStateException("已发布作业不可修改班级范围");
        }
        homeworkClassMapper.delete(new QueryWrapper<HomeworkClass>().eq("homework_id", homeworkId));
        for (Long classId : classIds) {
            HomeworkClass hc = new HomeworkClass();
            hc.setHomeworkId(homeworkId);
            hc.setClassId(classId);
            homeworkClassMapper.insert(hc);
        }
    }

    public List<Long> getHomeworkClassIds(Long homeworkId) {
        return homeworkClassMapper.selectList(
                new QueryWrapper<HomeworkClass>().eq("homework_id", homeworkId))
                .stream().map(HomeworkClass::getClassId).toList();
    }

    @Transactional
    public void unpublish(ExamUserDetails actor, Long homeworkId) {
        Homework homework = getForEdit(actor, homeworkId);
        homework.setPublished(0);
        homework.setUpdatedAt(LocalDateTime.now());
        homeworkMapper.updateById(homework);
    }

    public List<HomeworkQuestion> listHomeworkQuestions(Long homeworkId) {
        return homeworkQuestionMapper.selectList(
                new QueryWrapper<HomeworkQuestion>().eq("homework_id", homeworkId).orderByAsc("order_index").orderByAsc("id"));
    }

    @Transactional
    public HomeworkSubmission submitAnswer(ExamUserDetails actor, Long homeworkId, HomeworkSubmitRequest request) {
        assertStudent(actor);
        Homework homework = getByIdOrThrow(homeworkId);
        assertAuthorized(actor.getUserId(), homeworkId);

        // 使用 Redis 分布式锁防止并发重复提交
        String lockKey = "homework_submit:" + homeworkId + ":" + actor.getUserId() + ":" + request.questionId();
        Boolean locked = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", java.time.Duration.ofSeconds(30));
        if (locked == null || !locked) {
            throw new IllegalStateException("正在提交中，请勿重复操作");
        }

        try {
        if (homework.getPublished() == null || homework.getPublished() != 1) {
            throw new IllegalStateException("作业未发布");
        }

        LocalDateTime now = LocalDateTime.now();
        if (homework.getStartAt() != null && now.isBefore(homework.getStartAt())) {
            throw new IllegalStateException("作业未开始");
        }
        
        boolean isLate = homework.getEndAt() != null && now.isAfter(homework.getEndAt());
        if (isLate && (homework.getAllowLateSubmit() == null || homework.getAllowLateSubmit() != 1)) {
            throw new IllegalStateException("作业已截止，不允许迟交");
        }

        assertQuestionInHomework(homeworkId, request.questionId());

        if (homework.getMaxSubmitCount() != null && homework.getMaxSubmitCount() > 0) {
            int submitCount = homeworkSubmissionMapper.selectCount(
                    new QueryWrapper<HomeworkSubmission>()
                            .eq("homework_id", homeworkId)
                            .eq("student_id", actor.getUserId())
                            .eq("question_id", request.questionId())
            ).intValue();
            if (submitCount >= homework.getMaxSubmitCount()) {
                throw new IllegalStateException("已达到最大提交次数限制");
            }
        }

        Question question = questionMapper.selectById(request.questionId());
        if (question == null) {
            throw new IllegalArgumentException("题目不存在");
        }

        HomeworkQuestion hq = homeworkQuestionMapper.selectOne(
                new QueryWrapper<HomeworkQuestion>()
                        .eq("homework_id", homeworkId)
                        .eq("question_id", request.questionId()));
        if (hq == null) {
            throw new IllegalStateException("题目不在作业中");
        }

        HomeworkSubmission submission = new HomeworkSubmission();
        submission.setHomeworkId(homeworkId);
        submission.setStudentId(actor.getUserId());
        submission.setQuestionId(request.questionId());
        submission.setCreatedAt(now);

        int existingCount = homeworkSubmissionMapper.selectCount(
                new QueryWrapper<HomeworkSubmission>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", actor.getUserId())
                        .eq("question_id", request.questionId())
        ).intValue();
        submission.setSubmitCount(existingCount + 1);

        boolean isManual = "MANUAL".equals(homework.getGradingMode());

        if (question.getType() == QuestionType.SINGLE_CHOICE) {
            if (request.selectedOption() == null || request.selectedOption().isBlank()) {
                throw new IllegalArgumentException("请选择答案");
            }
            submission.setSelectedOption(request.selectedOption().trim());
            submission.setLanguageId(null);
            submission.setSourceCode(null);
            if (isManual) {
                submission.setStatus("PENDING");
                submission.setScore(0);
            } else {
                boolean correct = request.selectedOption().trim().equalsIgnoreCase(question.getChoiceCorrectOption());
                submission.setStatus(correct ? "AC" : "WA");
                submission.setScore(correct ? hq.getScore() : 0);
                Map<String, Object> detail = Map.of(
                        "type", "SINGLE_CHOICE",
                        "selected", submission.getSelectedOption(),
                        "passed", correct
                );
                submission.setDetailJson(toJson(detail));
            }
        } else if (question.getType() == QuestionType.MULTIPLE_CHOICE) {
            if (request.selectedOption() == null || request.selectedOption().isBlank()) {
                throw new IllegalArgumentException("请选择答案");
            }
            String selected = request.selectedOption().trim().toUpperCase();
            // 排序后存储，确保比较一致性
            List<String> sortedSelected = parseChoiceOptions(selected);
            Collections.sort(sortedSelected);
            selected = String.join(",", sortedSelected);
            submission.setSelectedOption(selected);
            submission.setLanguageId(null);
            submission.setSourceCode(null);
            if (isManual) {
                submission.setStatus("PENDING");
                submission.setScore(0);
            } else {
                String correct = question.getChoiceCorrectOption() == null ? "" : question.getChoiceCorrectOption().trim().toUpperCase();
                List<String> selectedList = parseChoiceOptions(selected);
                List<String> correctList = parseChoiceOptions(correct);
                Collections.sort(selectedList);
                Collections.sort(correctList);
                boolean allCorrect = selectedList.containsAll(correctList) && correctList.containsAll(selectedList);
                submission.setStatus(allCorrect ? "AC" : "WA");
                submission.setScore(allCorrect ? hq.getScore() : 0);
                Map<String, Object> detail = Map.of(
                        "type", "MULTIPLE_CHOICE",
                        "selected", selected,
                        "passed", allCorrect
                );
                submission.setDetailJson(toJson(detail));
            }
        } else if (question.getType() == QuestionType.TRUE_FALSE) {
            if (request.selectedOption() == null || request.selectedOption().isBlank()) {
                throw new IllegalArgumentException("请选择答案");
            }
            submission.setSelectedOption(request.selectedOption().trim());
            if (isManual) {
                submission.setLanguageId(null);
                submission.setSourceCode(null);
                submission.setStatus("PENDING");
                submission.setScore(0);
            } else {
                boolean correct = request.selectedOption().trim().equalsIgnoreCase(question.getChoiceCorrectOption());
                submission.setStatus(correct ? "AC" : "WA");
                submission.setScore(correct ? hq.getScore() : 0);
            }
        } else if (question.getType() == QuestionType.FILL_BLANK) {
            if (request.selectedOption() == null || request.selectedOption().isBlank()) {
                throw new IllegalArgumentException("请填写答案");
            }
            String studentAnswer = request.selectedOption().trim();
            submission.setSelectedOption(studentAnswer);
            if (isManual) {
                submission.setLanguageId(null);
                submission.setSourceCode(null);
                submission.setStatus("PENDING");
                submission.setScore(0);
            } else {
                String correctAnswer = question.getChoiceCorrectOption();
                boolean correct = false;
                if (correctAnswer != null) {
                    String[] acceptedAnswers = correctAnswer.split("\\|");
                    for (String accepted : acceptedAnswers) {
                        if (studentAnswer.equalsIgnoreCase(accepted.trim())) {
                            correct = true;
                            break;
                        }
                    }
                }
                submission.setStatus(correct ? "AC" : "WA");
                submission.setScore(correct ? hq.getScore() : 0);
            }
        } else if (question.getType() == QuestionType.PROGRAMMING) {
            if (request.languageId() == null || request.sourceCode() == null || request.sourceCode().isBlank()) {
                throw new IllegalArgumentException("请提交代码");
            }
            submission.setLanguageId(request.languageId());
            submission.setSourceCode(request.sourceCode());
            if (isManual) {
                submission.setStatus("PENDING");
                submission.setScore(0);
            } else {
                List<QuestionTestCase> allCases = questionService.listAllTestCases(question.getId());
                JudgingService.JudgeOutcome outcome = judgingService.judgeForScore(question, allCases, request.sourceCode(), request.languageId(), hq.getScore());
                submission.setStatus(toShortStatus(outcome.statusId()));
                submission.setScore(outcome.earnedScore());
                submission.setDetailJson(toJson(outcome));
            }
        }

        homeworkSubmissionMapper.insert(submission);

        // Asynchronous plagiarism check for PROGRAMMING questions
        if (question.getType() == QuestionType.PROGRAMMING) {
            CompletableFuture.runAsync(() -> checkPlagiarismOnSubmit(homework, submission, question));
        }

        return submission;
        } finally {
            redisTemplate.delete(lockKey);
        }
    }

    @Transactional
    public void manualGrade(ExamUserDetails actor, Long submissionId, ManualGradeRequest request) {
        assertTeacherOrAdmin(actor);
        HomeworkSubmission submission = homeworkSubmissionMapper.selectById(submissionId);
        if (submission == null) {
            throw new IllegalArgumentException("提交记录不存在");
        }
        Homework homework = getByIdOrThrow(submission.getHomeworkId());
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权批改");
        }

        HomeworkQuestion hq = homeworkQuestionMapper.selectOne(
                new QueryWrapper<HomeworkQuestion>()
                        .eq("homework_id", submission.getHomeworkId())
                        .eq("question_id", submission.getQuestionId()));
        if (hq != null) {
            int fullScore = hq.getScore() != null ? hq.getScore() : 0;
            if (request.score() != null && (request.score() < 0 || request.score() > fullScore)) {
                throw new IllegalArgumentException("分数必须在0到" + fullScore + "之间");
            }
        }
        
        submission.setManualScore(request.score());
        submission.setComment(request.comment());
        submission.setGradedAt(LocalDateTime.now());
        submission.setGradedBy(actor.getUserId());
        homeworkSubmissionMapper.updateById(submission);

        recalculateHomeworkResult(submission.getHomeworkId(), submission.getStudentId());

        // Send grade notification to the student
        HomeworkResult result = homeworkResultMapper.selectOne(
                new QueryWrapper<HomeworkResult>()
                        .eq("homework_id", submission.getHomeworkId())
                        .eq("student_id", submission.getStudentId()));
        int totalScore = result != null ? result.getTotalScore() : 0;
        String gradeContent = "您的作业「" + homework.getName() + "」已被批改，得分：" + totalScore + "分";
        if (submission.getComment() != null && !submission.getComment().isBlank()) {
            gradeContent += "，教师评语：" + submission.getComment();
        }
        notificationService.sendToUser(
                submission.getStudentId(),
                "作业批改通知",
                gradeContent,
                "GRADE",
                "HOMEWORK",
                submission.getHomeworkId());
    }

    private void recalculateHomeworkResult(Long homeworkId, Long studentId) {
        List<HomeworkQuestion> homeworkQuestions = homeworkQuestionMapper.selectList(
                new QueryWrapper<HomeworkQuestion>().eq("homework_id", homeworkId));
        if (homeworkQuestions.isEmpty()) return;

        Map<Long, Integer> scoreByQuestion = homeworkQuestions.stream()
                .collect(Collectors.toMap(HomeworkQuestion::getQuestionId, HomeworkQuestion::getScore));

        List<HomeworkSubmission> submissions = homeworkSubmissionMapper.selectList(
                new QueryWrapper<HomeworkSubmission>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", studentId));

        Map<Long, List<HomeworkSubmission>> byQuestion = submissions.stream()
                .collect(Collectors.groupingBy(HomeworkSubmission::getQuestionId));

        int autoScore = 0;
        int manualScore = 0;
        List<Map<String, Object>> detailItems = new ArrayList<>();

        for (Map.Entry<Long, Integer> entry : scoreByQuestion.entrySet()) {
            Long qid = entry.getKey();
            Integer fullScore = entry.getValue();
            List<HomeworkSubmission> questionSubmissions = byQuestion.getOrDefault(qid, Collections.emptyList());
            // 人工批改分应替换自动评分，而非叠加
            HomeworkSubmission best = questionSubmissions.stream()
                    .max(Comparator.comparingInt(s -> {
                        int base = s.getScore() == null ? 0 : s.getScore();
                        int manual = s.getManualScore() == null ? 0 : s.getManualScore();
                        // 有人工分时用人工分，否则用自动分
                        return manual > 0 ? Math.min(manual, fullScore) : base;
                    }))
                    .orElse(null);
            int earned = 0;
            int manual = 0;
            if (best != null) {
                earned = best.getScore() == null ? 0 : best.getScore();
                manual = best.getManualScore() == null ? 0 : best.getManualScore();
            }
            autoScore += earned;
            manualScore += manual;

            // 有人工分时用人工分，否则用自动分
            int questionTotal = manual > 0 ? Math.min(manual, fullScore) : earned;
            Map<String, Object> item = new HashMap<>();
            item.put("questionId", qid);
            item.put("fullScore", fullScore);
            item.put("autoScore", earned);
            item.put("manualScore", manual);
            item.put("earnedScore", questionTotal);
            detailItems.add(item);
        }

        Homework homework = getByIdOrThrow(homeworkId);
        // 总分 = 各题得分之和（已考虑人工分替换自动分）
        int totalScore = detailItems.stream()
                .mapToInt(item -> (int) item.get("earnedScore"))
                .sum();
        totalScore = Math.min(totalScore, homework.getTotalScore());

        HomeworkResult result = homeworkResultMapper.selectOne(
                new QueryWrapper<HomeworkResult>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", studentId));
        if (result != null) {
            result.setTotalScore(totalScore);
            result.setAutoScore(autoScore);
            result.setManualScore(manualScore);
            result.setDetailJson(toJson(detailItems));
            result.setUpdatedAt(LocalDateTime.now());
            homeworkResultMapper.updateById(result);
        }
    }

    @Transactional
    public HomeworkResult finishHomework(ExamUserDetails actor, Long homeworkId) {
        assertStudent(actor);
        Homework homework = getByIdOrThrow(homeworkId);
        assertAuthorized(actor.getUserId(), homeworkId);

        // 防止重复finish覆盖已有成绩
        HomeworkResult existingResult = homeworkResultMapper.selectOne(
                new QueryWrapper<HomeworkResult>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", actor.getUserId()));
        if (existingResult != null && existingResult.getSubmittedAt() != null) {
            throw new IllegalStateException("作业已提交，不能重复提交");
        }

        List<HomeworkQuestion> homeworkQuestions = listHomeworkQuestions(homeworkId);
        if (homeworkQuestions.isEmpty()) {
            throw new IllegalStateException("作业没有题目");
        }

        Map<Long, Integer> scoreByQuestion = homeworkQuestions.stream()
                .collect(Collectors.toMap(HomeworkQuestion::getQuestionId, HomeworkQuestion::getScore));

        List<HomeworkSubmission> submissions = homeworkSubmissionMapper.selectList(
                new QueryWrapper<HomeworkSubmission>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", actor.getUserId()));

        Map<Long, List<HomeworkSubmission>> byQuestion = submissions.stream()
                .collect(Collectors.groupingBy(HomeworkSubmission::getQuestionId));

        int autoScore = 0;
        int manualScore = 0;
        List<Map<String, Object>> detailItems = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (Map.Entry<Long, Integer> entry : scoreByQuestion.entrySet()) {
            Long qid = entry.getKey();
            Integer fullScore = entry.getValue();
            
            List<HomeworkSubmission> questionSubmissions = byQuestion.getOrDefault(qid, Collections.emptyList());
            // 人工批改分应替换自动评分，而非叠加
            HomeworkSubmission best = questionSubmissions.stream()
                    .max(Comparator.comparingInt(s -> {
                        int base = s.getScore() == null ? 0 : s.getScore();
                        int manual = s.getManualScore() == null ? 0 : s.getManualScore();
                        return manual > 0 ? Math.min(manual, fullScore) : base;
                    }))
                    .orElse(null);

            int earned = 0;
            int manual = 0;
            if (best != null) {
                earned = best.getScore() == null ? 0 : best.getScore();
                manual = best.getManualScore() == null ? 0 : best.getManualScore();
            }
            // 有人工分时用人工分，否则用自动分
            int questionTotal = manual > 0 ? Math.min(manual, fullScore) : earned;
            autoScore += earned;
            manualScore += manual;

            if (questionTotal < fullScore) {
                wrongQuestionService.recordWrongAnswer(actor.getUserId(), qid);
            }

            Map<String, Object> item = new HashMap<>();
            item.put("questionId", qid);
            item.put("fullScore", fullScore);
            item.put("autoScore", earned);
            item.put("manualScore", manual);
            item.put("earnedScore", questionTotal);
            detailItems.add(item);
        }

        // 总分 = 各题得分之和（已考虑人工分替换自动分）
        int totalScore = detailItems.stream()
                .mapToInt(item -> (int) item.get("earnedScore"))
                .sum();
        totalScore = Math.min(totalScore, homework.getTotalScore());

        boolean isLate = homework.getEndAt() != null && now.isAfter(homework.getEndAt());
        if (isLate && homework.getLateSubmitPenalty() != null && homework.getLateSubmitPenalty() > 0) {
            totalScore = Math.max(0, totalScore - homework.getLateSubmitPenalty());
        }

        HomeworkResult result = homeworkResultMapper.selectOne(
                new QueryWrapper<HomeworkResult>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", actor.getUserId()));

        if (result == null) {
            result = new HomeworkResult();
            result.setHomeworkId(homeworkId);
            result.setStudentId(actor.getUserId());
            result.setTotalScore(totalScore);
            result.setAutoScore(autoScore);
            result.setManualScore(manualScore);
            result.setDetailJson(toJson(detailItems));
            result.setSubmitCount(submissions.size());
            result.setSubmittedAt(now);
            result.setCreatedAt(now);
            result.setUpdatedAt(now);
            homeworkResultMapper.insert(result);
        } else {
            result.setTotalScore(totalScore);
            result.setAutoScore(autoScore);
            result.setManualScore(manualScore);
            result.setDetailJson(toJson(detailItems));
            result.setSubmitCount(submissions.size());
            result.setSubmittedAt(now);
            result.setUpdatedAt(now);
            homeworkResultMapper.updateById(result);
        }

        return result;
    }

    public HomeworkResult getMyResult(ExamUserDetails actor, Long homeworkId) {
        assertStudent(actor);
        assertAuthorized(actor.getUserId(), homeworkId);
        HomeworkResult result = homeworkResultMapper.selectOne(
                new QueryWrapper<HomeworkResult>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", actor.getUserId()));
        return result;
    }

    public List<HomeworkResult> listResults(ExamUserDetails actor, Long homeworkId) {
        assertTeacherOrAdmin(actor);
        Homework homework = getByIdOrThrow(homeworkId);
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权查看");
        }
        return homeworkResultMapper.selectList(
                new QueryWrapper<HomeworkResult>().eq("homework_id", homeworkId).orderByDesc("total_score"));
    }

    public List<HomeworkSubmission> listSubmissions(ExamUserDetails actor, Long homeworkId, Long studentId) {
        assertTeacherOrAdmin(actor);
        Homework homework = getByIdOrThrow(homeworkId);
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权查看");
        }
        return homeworkSubmissionMapper.selectList(
                new QueryWrapper<HomeworkSubmission>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", studentId)
                        .orderByDesc("created_at"));
    }

    public List<HomeworkSubmission> listMySubmissions(ExamUserDetails actor, Long homeworkId) {
        assertStudent(actor);
        assertAuthorized(actor.getUserId(), homeworkId);
        return homeworkSubmissionMapper.selectList(
                new QueryWrapper<HomeworkSubmission>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", actor.getUserId())
                        .orderByDesc("created_at"));
    }

    public List<Map<String, Object>> getUnsubmittedStudents(ExamUserDetails actor, Long homeworkId) {
        assertTeacherOrAdmin(actor);
        Homework homework = getByIdOrThrow(homeworkId);
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权查看");
        }

        List<HomeworkStudent> assignedStudents = homeworkStudentMapper.selectList(
                new QueryWrapper<HomeworkStudent>().eq("homework_id", homeworkId));

        List<Long> assignedStudentIds = assignedStudents.stream()
                .map(HomeworkStudent::getStudentId)
                .toList();

        if (assignedStudentIds.isEmpty()) {
            return List.of();
        }

        List<HomeworkResult> submittedResults = homeworkResultMapper.selectList(
                new QueryWrapper<HomeworkResult>().eq("homework_id", homeworkId));

        List<Long> submittedStudentIds = submittedResults.stream()
                .map(HomeworkResult::getStudentId)
                .toList();

        List<Long> unsubmittedIds = assignedStudentIds.stream()
                .filter(id -> !submittedStudentIds.contains(id))
                .toList();

        List<Map<String, Object>> result = new ArrayList<>();
        for (Long studentId : unsubmittedIds) {
            ExamUser user = userMapper.selectById(studentId);
            if (user != null) {
                Map<String, Object> item = new HashMap<>();
                item.put("studentId", studentId);
                item.put("username", user.getUsername());
                item.put("realName", user.getRealName());
                result.add(item);
            }
        }
        return result;
    }

    public int urgeHomework(ExamUserDetails actor, Long homeworkId, String message) {
        assertTeacherOrAdmin(actor);
        Homework homework = getByIdOrThrow(homeworkId);
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权催交");
        }

        List<Map<String, Object>> unsubmitted = getUnsubmittedStudents(actor, homeworkId);
        if (unsubmitted.isEmpty()) {
            return 0;
        }

        String urgeMessage = message != null && !message.isBlank() ? message :
                String.format("【催交提醒】作业《%s》即将截止，请尽快完成并提交。截止时间为：%s",
                        homework.getName(),
                        homework.getEndAt() != null ? homework.getEndAt().toString() : "未设置");

        int count = 0;
        for (Map<String, Object> student : unsubmitted) {
            Long studentId = (Long) student.get("studentId");
            notificationService.sendToUser(studentId, "作业催交提醒", urgeMessage, "HOMEWORK", "HOMEWORK", homeworkId);
            count++;
        }

        log.info("教师 {} 对作业 {} 催交了 {} 名学生", actor.getUserId(), homeworkId, count);
        return count;
    }

    public Map<String, Object> getHomeworkStats(ExamUserDetails actor, Long homeworkId) {
        assertTeacherOrAdmin(actor);
        Homework homework = getByIdOrThrow(homeworkId);

        List<HomeworkStudent> assignedStudents = homeworkStudentMapper.selectList(
                new QueryWrapper<HomeworkStudent>().eq("homework_id", homeworkId));
        long totalStudents = assignedStudents.size();

        List<HomeworkResult> results = homeworkResultMapper.selectList(
                new QueryWrapper<HomeworkResult>().eq("homework_id", homeworkId));
        long submittedCount = results.size();
        long unsubmittedCount = totalStudents - submittedCount;

        double avgScore = results.isEmpty() ? 0.0 : results.stream().mapToInt(HomeworkResult::getTotalScore).average().orElse(0.0);
        double maxScore = results.isEmpty() ? 0 : results.stream().mapToInt(HomeworkResult::getTotalScore).max().orElse(0);
        double minScore = results.isEmpty() ? 0 : results.stream().mapToInt(HomeworkResult::getTotalScore).min().orElse(0);
        double passRate = totalStudents > 0 ? (submittedCount * 100.0 / totalStudents) : 0;

        Map<String, Object> stats = new HashMap<>();
        stats.put("homeworkId", homeworkId);
        stats.put("homeworkName", homework.getName());
        stats.put("totalStudents", totalStudents);
        stats.put("submittedCount", submittedCount);
        stats.put("unsubmittedCount", unsubmittedCount);
        stats.put("submissionRate", String.format("%.1f%%", passRate));
        stats.put("avgScore", String.format("%.1f", avgScore));
        stats.put("maxScore", maxScore);
        stats.put("minScore", minScore);
        return stats;
    }

    private void checkPlagiarismOnSubmit(Homework homework, HomeworkSubmission newSubmission, Question question) {
        try {
            double plagiarismThreshold = 0.8;

            // Get all other students' submissions for the same homework+question
            List<HomeworkSubmission> otherSubmissions = homeworkSubmissionMapper.selectList(
                    new QueryWrapper<HomeworkSubmission>()
                            .eq("homework_id", homework.getId())
                            .eq("question_id", question.getId())
                            .ne("student_id", newSubmission.getStudentId())
                            .isNotNull("source_code")
                            .orderByDesc("created_at")
            );

            if (otherSubmissions.isEmpty()) {
                return;
            }

            // Keep only the latest submission per student
            Map<Long, HomeworkSubmission> latestByStudent = new LinkedHashMap<>();
            for (HomeworkSubmission sub : otherSubmissions) {
                if (!latestByStudent.containsKey(sub.getStudentId())) {
                    latestByStudent.put(sub.getStudentId(), sub);
                }
            }

            String newCode = newSubmission.getSourceCode();
            if (newCode == null || newCode.isBlank()) {
                return;
            }

            boolean plagiarismDetected = false;
            double maxSimilarity = 0.0;
            Long matchedStudentId = null;

            for (HomeworkSubmission other : latestByStudent.values()) {
                String otherCode = other.getSourceCode();
                if (otherCode == null || otherCode.isBlank()) {
                    continue;
                }

                // Use Jaccard similarity via CodeSimilarityService's calculateSimilarity logic
                double similarity = codeSimilarityService.calculateSimilarity(newCode, otherCode, "jaccard");

                // Record result if above threshold
                if (similarity >= plagiarismThreshold) {
                    plagiarismDetected = true;
                    if (similarity > maxSimilarity) {
                        maxSimilarity = similarity;
                        matchedStudentId = other.getStudentId();
                    }

                    CodeSimilarityResult result = new CodeSimilarityResult();
                    result.setExamId(homework.getId());
                    result.setSourceType("HOMEWORK");
                    result.setQuestionId(question.getId());
                    result.setSubmission1Id(newSubmission.getId());
                    result.setSubmission2Id(other.getId());
                    result.setStudent1Id(newSubmission.getStudentId());
                    result.setStudent2Id(other.getStudentId());
                    result.setSimilarityScore(similarity);
                    result.setAlgorithm("jaccard");
                    result.setCreatedAt(LocalDateTime.now());
                    codeSimilarityResultMapper.insert(result);
                }
            }

            // Notify the teacher if plagiarism detected
            if (plagiarismDetected && homework.getCreatedBy() != null) {
                ExamUser student = userMapper.selectById(newSubmission.getStudentId());
                String studentName = student != null
                        ? (student.getRealName() != null ? student.getRealName() : student.getUsername())
                        : "未知学生";

                String matchedStudentName = "";
                if (matchedStudentId != null) {
                    ExamUser matchedStudent = userMapper.selectById(matchedStudentId);
                    matchedStudentName = matchedStudent != null
                            ? (matchedStudent.getRealName() != null ? matchedStudent.getRealName() : matchedStudent.getUsername())
                            : "其他学生";
                }

                notificationService.sendToUser(
                        homework.getCreatedBy(),
                        "作业抄袭预警",
                        "学生 " + studentName + " 在作业「" + homework.getName()
                                + "」中提交的代码与" + matchedStudentName + "相似度超过"
                                + (int) (plagiarismThreshold * 100) + "%（最高相似度："
                                + String.format("%.1f%%", maxSimilarity * 100) + "），请及时核查。",
                        "WARNING",
                        "HOMEWORK",
                        homework.getId()
                );

                log.warn("Plagiarism detected: student {} in homework {} has similarity {}% with student {}",
                        newSubmission.getStudentId(), homework.getId(),
                        String.format("%.1f", maxSimilarity * 100), matchedStudentId);
            }
        } catch (Exception e) {
            log.error("Error during plagiarism check for homework {} submission {}: {}",
                    homework.getId(), newSubmission.getId(), e.getMessage(), e);
        }
    }

    private void validateHomework(Homework homework) {
        if (homework.getStartAt() == null || homework.getEndAt() == null) {
            throw new IllegalArgumentException("作业时间范围不能为空");
        }
        if (homework.getStartAt().isAfter(homework.getEndAt())) {
            throw new IllegalArgumentException("作业时间范围不合法");
        }
    }

    private void assertTeacherOrAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权限");
        }
    }

    private void assertStudent(ExamUserDetails actor) {
        if (actor.getRole() != Role.STUDENT) {
            throw new IllegalStateException("仅学生可提交作业");
        }
    }

    private boolean isAdmin(ExamUserDetails actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }

    private void assertAuthorized(Long studentId, Long homeworkId) {
        // 1. 先检查 homework_students 表（直接授权）
        long ok = homeworkStudentMapper.selectCount(
                new QueryWrapper<HomeworkStudent>()
                        .eq("homework_id", homeworkId)
                        .eq("student_id", studentId));
        if (ok > 0) {
            return;
        }

        // 2. 再检查 homework_classes 表（通过班级间接授权）
        List<HomeworkClass> homeworkClasses = homeworkClassMapper.selectList(
                new QueryWrapper<HomeworkClass>().eq("homework_id", homeworkId));
        for (HomeworkClass hc : homeworkClasses) {
            long classOk = classStudentMapper.selectCount(
                    new QueryWrapper<ClassStudent>()
                            .eq("class_id", hc.getClassId())
                            .eq("student_id", studentId));
            if (classOk > 0) {
                // 学生属于作业关联的班级，自动添加到 homework_students 并放行
                HomeworkStudent hs = new HomeworkStudent();
                hs.setHomeworkId(homeworkId);
                hs.setStudentId(studentId);
                homeworkStudentMapper.insert(hs);
                return;
            }
        }

        throw new IllegalStateException("无权访问该作业");
    }

    private void assertQuestionInHomework(Long homeworkId, Long questionId) {
        long ok = homeworkQuestionMapper.selectCount(
                new QueryWrapper<HomeworkQuestion>()
                        .eq("homework_id", homeworkId)
                        .eq("question_id", questionId));
        if (ok == 0) {
            throw new IllegalArgumentException("题目不在作业中");
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("JSON序列化失败", e);
        }
    }

    private static String toShortStatus(Integer judge0StatusId) {
        if (judge0StatusId == null) return "UNKNOWN";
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
        if (options == null || options.isBlank()) return new ArrayList<>();
        return Arrays.stream(options.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .map(String::toUpperCase)
                .collect(Collectors.toList());
    }
}
