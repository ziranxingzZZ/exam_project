package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.config.CacheService;
import com.example.backend.course.ClassStudent;
import com.example.backend.mapper.*;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionService;
import com.example.backend.question.QuestionType;
import com.example.backend.question.dto.TestCaseResponse;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.example.backend.user.dto.UserResponse;
import com.example.backend.exam.dto.ExamPreviewQuestionResponse;
import com.example.backend.exam.dto.ExamPreviewResponse;
import com.example.backend.exam.dto.CreateExamRequest;
import com.example.backend.exam.dto.ExamQuestionItemRequest;
import com.example.backend.exam.dto.ExamResponse;
import com.example.backend.exam.dto.SetExamQuestionsRequest;
import com.example.backend.exam.dto.SetExamStudentsRequest;
import com.example.backend.exam.dto.UpdateExamRequest;
import com.example.backend.notification.NotificationService;
import com.example.backend.websocket.WebSocketNotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ExamService {
    private final ExamMapper examMapper;
    private final ExamQuestionMapper examQuestionMapper;
    private final ExamStudentMapper examStudentMapper;
    private final QuestionMapper questionMapper;
    private final ExamUserMapper userMapper;
    private final ExamParticipantMapper participantMapper;
    private final ExamClassMapper examClassMapper;
    private final ClassStudentMapper classStudentMapper;
    private final NotificationService notificationService;
    private final QuestionService questionService;
    private final ExamSubmissionMapper submissionMapper;
    private final ExamDraftMapper draftMapper;
    private final ExamResultMapper resultMapper;
    private final ExamIncidentMapper examIncidentMapper;
    private final ExamMonitoringMapper examMonitoringMapper;
    private final ExamSubmissionCooldownMapper examSubmissionCooldownMapper;
    private final WebSocketNotificationService wsService;
    private final CacheService cacheService;

    public ExamService(ExamMapper examMapper, ExamQuestionMapper examQuestionMapper, ExamStudentMapper examStudentMapper, QuestionMapper questionMapper, ExamUserMapper userMapper, ExamParticipantMapper participantMapper, ExamClassMapper examClassMapper, ClassStudentMapper classStudentMapper, NotificationService notificationService, QuestionService questionService, ExamSubmissionMapper submissionMapper, ExamDraftMapper draftMapper, ExamResultMapper resultMapper, ExamIncidentMapper examIncidentMapper, ExamMonitoringMapper examMonitoringMapper, ExamSubmissionCooldownMapper examSubmissionCooldownMapper, WebSocketNotificationService wsService, CacheService cacheService) {
        this.examMapper = examMapper;
        this.examQuestionMapper = examQuestionMapper;
        this.examStudentMapper = examStudentMapper;
        this.questionMapper = questionMapper;
        this.userMapper = userMapper;
        this.participantMapper = participantMapper;
        this.examClassMapper = examClassMapper;
        this.classStudentMapper = classStudentMapper;
        this.notificationService = notificationService;
        this.questionService = questionService;
        this.submissionMapper = submissionMapper;
        this.draftMapper = draftMapper;
        this.resultMapper = resultMapper;
        this.examIncidentMapper = examIncidentMapper;
        this.examMonitoringMapper = examMonitoringMapper;
        this.examSubmissionCooldownMapper = examSubmissionCooldownMapper;
        this.wsService = wsService;
        this.cacheService = cacheService;
    }

    public Exam create(ExamUserDetails actor, CreateExamRequest request) {
        assertTeacherOrAdmin(actor);
        Exam exam = new Exam();
        applyExamFields(exam, request.name(), request.mode(), request.startAt(), request.endAt(), request.durationMinutes(), request.totalScore(),
                request.allowResubmit(), request.allowResume(), request.randomCount(), request.randomDifficulties(), request.randomKnowledgePoints(), request.randomTypes(),
                request.enableFullscreen(), request.maxSwitchCount(), request.autoSubmitOnViolation(), request.lateToleranceMinutes(), request.maxSubmitCount());
        exam.setCreatedBy(actor.getUserId());
        exam.setPublished(0);
        exam.setStatus(ExamStatus.DRAFT.getValue());
        exam.setDeleted(0);
        exam.setCreatedAt(LocalDateTime.now());
        exam.setUpdatedAt(LocalDateTime.now());
        validateExam(exam);
        examMapper.insert(exam);
        return exam;
    }

    public Exam update(ExamUserDetails actor, Long examId, UpdateExamRequest request) {
        assertTeacherOrAdmin(actor);
        Exam exam = getForEdit(actor, examId);
        applyExamFields(exam, request.name(), request.mode(), request.startAt(), request.endAt(), request.durationMinutes(), request.totalScore(),
                request.allowResubmit(), request.allowResume(), request.randomCount(), request.randomDifficulties(), request.randomKnowledgePoints(), request.randomTypes(),
                request.enableFullscreen(), request.maxSwitchCount(), request.autoSubmitOnViolation(), request.lateToleranceMinutes(), request.maxSubmitCount());
        exam.setUpdatedAt(LocalDateTime.now());
        validateExam(exam);
        examMapper.updateById(exam);
        cacheService.evictExam(examId);
        return exam;
    }

    @Transactional
    public void delete(ExamUserDetails actor, Long examId) {
        assertTeacherOrAdmin(actor);
        Exam exam = getForEdit(actor, examId);
        exam.setDeleted(1);
        exam.setUpdatedAt(LocalDateTime.now());
        examMapper.updateById(exam);
        cacheService.evictExam(examId);
    }

    public Exam getForEdit(ExamUserDetails actor, Long examId) {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("试卷不存在");
        }
        if (isAdmin(actor)) {
            return exam;
        }
        if (!actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("仅创建者可管理");
        }
        return exam;
    }

    public List<Exam> listForActor(ExamUserDetails actor) {
        QueryWrapper<Exam> qw = new QueryWrapper<Exam>().eq("deleted", 0);
        if (actor.getRole() == Role.STUDENT) {
            // 直接授权的考试
            List<Long> examIds = examStudentMapper.selectList(new QueryWrapper<ExamStudent>().eq("student_id", actor.getUserId()))
                    .stream()
                    .map(ExamStudent::getExamId)
                    .collect(Collectors.toList());

            // 通过班级间接授权的考试
            List<Long> classIds = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>().eq("student_id", actor.getUserId()))
                    .stream().map(ClassStudent::getClassId).toList();
            if (!classIds.isEmpty()) {
                List<Long> classExamIds = examClassMapper.selectList(
                        new QueryWrapper<ExamClass>().in("class_id", classIds))
                        .stream().map(ExamClass::getExamId).toList();
                for (Long eid : classExamIds) {
                    if (!examIds.contains(eid)) {
                        examIds.add(eid);
                    }
                }
            }

            if (examIds.isEmpty()) {
                return List.of();
            }
            qw.in("id", examIds).eq("published", 1);
            return examMapper.selectList(qw.orderByDesc("id"));
        }

        assertTeacherOrAdmin(actor);
        if (!isAdmin(actor)) {
            qw.eq("created_by", actor.getUserId());
        }
        return examMapper.selectList(qw.orderByDesc("id"));
    }

    public PageResult<Exam> listForActorPaged(ExamUserDetails actor, long page, long size, String keyword, String status) {
        QueryWrapper<Exam> qw = new QueryWrapper<Exam>().eq("deleted", 0);
        if (keyword != null && !keyword.isBlank()) {
            qw.like("name", keyword);
        }
        if (status != null && !status.isBlank()) {
            qw.eq("status", status);
        }
        if (actor.getRole() == Role.STUDENT) {
            // 直接授权的考试
            List<Long> examIds = examStudentMapper.selectList(new QueryWrapper<ExamStudent>().eq("student_id", actor.getUserId()))
                    .stream().map(ExamStudent::getExamId).collect(Collectors.toList());

            // 通过班级间接授权的考试
            List<Long> classIds = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>().eq("student_id", actor.getUserId()))
                    .stream().map(ClassStudent::getClassId).toList();
            if (!classIds.isEmpty()) {
                List<Long> classExamIds = examClassMapper.selectList(
                        new QueryWrapper<ExamClass>().in("class_id", classIds))
                        .stream().map(ExamClass::getExamId).toList();
                for (Long eid : classExamIds) {
                    if (!examIds.contains(eid)) {
                        examIds.add(eid);
                    }
                }
            }

            if (examIds.isEmpty()) {
                return PageResult.ok(List.of(), 0, page, size);
            }
            qw.in("id", examIds).eq("published", 1);
        } else {
            assertTeacherOrAdmin(actor);
            if (!isAdmin(actor)) {
                qw.eq("created_by", actor.getUserId());
            }
        }
        Page<Exam> pageResult = examMapper.selectPage(new Page<>(page, size), qw.orderByDesc("id"));
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), page, size);
    }

    @Transactional
    public void setExamQuestions(ExamUserDetails actor, Long examId, SetExamQuestionsRequest request) {
        Exam exam = getForEdit(actor, examId);
        if (exam.getPublished() != null && exam.getPublished() == 1) {
            throw new IllegalStateException("已发布试卷不可修改题目");
        }
        if (exam.getMode() != ExamMode.FIXED) {
            throw new IllegalStateException("随机组卷试卷不支持手动选题");
        }
        examQuestionMapper.delete(new QueryWrapper<ExamQuestion>().eq("exam_id", examId));
        int i = 0;
        int sum = 0;
        for (ExamQuestionItemRequest item : request.questions()) {
            Question question = questionMapper.selectById(item.questionId());
            if (question == null || (question.getDeleted() != null && question.getDeleted() == 1)) {
                throw new IllegalArgumentException("题目不存在: " + item.questionId());
            }
            ExamQuestion eq = new ExamQuestion();
            eq.setExamId(examId);
            eq.setQuestionId(item.questionId());
            eq.setScore(item.score());
            eq.setOrderIndex(item.orderIndex() == null ? i : item.orderIndex());
            examQuestionMapper.insert(eq);
            sum += item.score();
            i++;
        }
        exam.setTotalScore(sum);
        exam.setUpdatedAt(LocalDateTime.now());
        examMapper.updateById(exam);
        cacheService.evictExam(examId);
    }

    @Transactional
    public void setExamStudents(ExamUserDetails actor, Long examId, SetExamStudentsRequest request) {
        Exam exam = getForEdit(actor, examId);
        if (exam.getPublished() != null && exam.getPublished() == 1) {
            throw new IllegalStateException("已发布试卷不可修改学生范围");
        }
        examStudentMapper.delete(new QueryWrapper<ExamStudent>().eq("exam_id", examId));
        for (Long studentId : request.studentIds()) {
            ExamStudent es = new ExamStudent();
            es.setExamId(examId);
            es.setStudentId(studentId);
            examStudentMapper.insert(es);
        }
    }

    @Transactional
    public void setExamClasses(ExamUserDetails actor, Long examId, List<Long> classIds) {
        Exam exam = getForEdit(actor, examId);
        if (exam.getPublished() != null && exam.getPublished() == 1) {
            throw new IllegalStateException("已发布试卷不可修改班级范围");
        }

        // 1. 更新班级关联（先删后增）
        examClassMapper.delete(new QueryWrapper<ExamClass>().eq("exam_id", examId));
        for (Long classId : classIds) {
            ExamClass ec = new ExamClass();
            ec.setExamId(examId);
            ec.setClassId(classId);
            examClassMapper.insert(ec);
        }

        // 2. 收集所有班级的学生ID
        List<Long> classStudentIds = new ArrayList<>();
        for (Long classId : classIds) {
            List<ClassStudent> classStudents = classStudentMapper.selectList(
                    new QueryWrapper<ClassStudent>().eq("class_id", classId));
            for (ClassStudent cs : classStudents) {
                if (!classStudentIds.contains(cs.getStudentId())) {
                    classStudentIds.add(cs.getStudentId());
                }
            }
        }

        // 3. 获取当前已授权的学生，区分手动添加和班级关联的
        List<ExamStudent> currentStudents = examStudentMapper.selectList(
                new QueryWrapper<ExamStudent>().eq("exam_id", examId));
        List<Long> currentStudentIds = currentStudents.stream()
                .map(ExamStudent::getStudentId).collect(Collectors.toList());

        // 4. 删除不再属于任何关联班级的学生（但保留可能是手动添加的）
        // 策略：只删除不在新班级学生列表中的、且之前是通过班级添加的学生
        // 简化策略：删除不在新班级学生列表中的学生，然后重新添加班级学生
        // 但为了保留手动添加的学生，我们只删除"之前在班级中但现在不在"的学生
        for (ExamStudent es : currentStudents) {
            if (!classStudentIds.contains(es.getStudentId())) {
                // 这个学生不在新班级列表中，保留（可能是手动添加的）
            }
        }

        // 5. 添加班级中还没有授权的学生
        for (Long studentId : classStudentIds) {
            if (!currentStudentIds.contains(studentId)) {
                ExamStudent es = new ExamStudent();
                es.setExamId(examId);
                es.setStudentId(studentId);
                examStudentMapper.insert(es);
            }
        }
    }

    public List<Long> getExamClassIds(Long examId) {
        return examClassMapper.selectList(
                new QueryWrapper<ExamClass>().eq("exam_id", examId))
                .stream().map(ExamClass::getClassId).collect(Collectors.toList());
    }

    @Transactional
    public void publish(ExamUserDetails actor, Long examId) {
        Exam exam = getForEdit(actor, examId);
        if (exam.getPublished() != null && exam.getPublished() == 1) {
            return;
        }
        if (exam.getMode() == ExamMode.FIXED) {
            long count = examQuestionMapper.selectCount(new QueryWrapper<ExamQuestion>().eq("exam_id", examId));
            if (count == 0) {
                throw new IllegalStateException("固定组卷必须先选题");
            }
        }
        if (exam.getMode() == ExamMode.RANDOM) {
            // 验证随机组卷题目池是否有足够题目
            QueryWrapper<Question> qw = new QueryWrapper<Question>()
                    .eq("deleted", 0)
                    .eq("published", 1);
            if (exam.getRandomTypes() != null && !exam.getRandomTypes().isEmpty()) {
                qw.in("type", exam.getRandomTypes().split(","));
            }
            if (exam.getRandomDifficulties() != null && !exam.getRandomDifficulties().isEmpty()) {
                qw.in("difficulty", exam.getRandomDifficulties().split(","));
            }
            long availableCount = questionMapper.selectCount(qw);
            int requiredCount = exam.getRandomCount() != null ? exam.getRandomCount() : 0;
            if (availableCount < requiredCount) {
                throw new IllegalStateException("随机组卷题目池不足：需要 " + requiredCount + " 道题，当前仅有 " + availableCount + " 道符合条件的题目");
            }
        }
        exam.setPublished(1);
        exam.setStatus(ExamStatus.PUBLISHED.getValue());
        exam.setUpdatedAt(LocalDateTime.now());
        examMapper.updateById(exam);
        cacheService.evictExam(examId);

        List<Long> studentIds = examStudentMapper.selectList(
                new QueryWrapper<ExamStudent>().eq("exam_id", examId))
                .stream().map(ExamStudent::getStudentId).toList();
        if (!studentIds.isEmpty()) {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            notificationService.sendExamPublishedNotification(
                    examId, exam.getName(),
                    exam.getStartAt().format(fmt),
                    exam.getEndAt().format(fmt),
                    studentIds);
        }
    }

    @Transactional
    public void unpublish(ExamUserDetails actor, Long examId) {
        Exam exam = getForEdit(actor, examId);
        if ("IN_PROGRESS".equals(exam.getStatus()) || "PAUSED".equals(exam.getStatus())) {
            throw new IllegalStateException("考试进行中，无法取消发布，请先暂停或结束考试");
        }
        exam.setPublished(0);
        exam.setStatus(ExamStatus.DRAFT.getValue());
        exam.setUpdatedAt(LocalDateTime.now());
        examMapper.updateById(exam);
        cacheService.evictExam(examId);
    }

    @Transactional
    public void pause(ExamUserDetails actor, Long examId) {
        Exam exam = getForEdit(actor, examId);
        if (!"IN_PROGRESS".equals(exam.getStatus()) && !"PUBLISHED".equals(exam.getStatus())) {
            throw new IllegalStateException("只有进行中的考试才能暂停");
        }
        exam.setStatus(ExamStatus.PAUSED.getValue());
        exam.setUpdatedAt(LocalDateTime.now());
        examMapper.updateById(exam);
        cacheService.evictExam(examId);
        wsService.sendExamPaused(examId);
    }

    @Transactional
    public void resume(ExamUserDetails actor, Long examId) {
        Exam exam = getForEdit(actor, examId);
        if (!"PAUSED".equals(exam.getStatus())) {
            throw new IllegalStateException("只有暂停的考试才能恢复");
        }
        exam.setStatus(ExamStatus.IN_PROGRESS.getValue());
        exam.setUpdatedAt(LocalDateTime.now());
        examMapper.updateById(exam);
        cacheService.evictExam(examId);
        wsService.sendExamResumed(examId);
    }

    @Transactional
    public void forceEnd(ExamUserDetails actor, Long examId) {
        Exam exam = getForEdit(actor, examId);
        List<ExamParticipant> active = participantMapper.selectList(
                new QueryWrapper<ExamParticipant>().eq("exam_id", examId).isNull("finished_at")
        );
        LocalDateTime now = LocalDateTime.now();
        for (ExamParticipant p : active) {
            p.setFinishedAt(now);
            participantMapper.updateById(p);
        }
        exam.setEndAt(now);
        exam.setStatus(ExamStatus.ENDED.getValue());
        exam.setUpdatedAt(now);
        examMapper.updateById(exam);
        cacheService.evictExam(examId);

        List<Long> allStudentIds = examStudentMapper.selectList(
                new QueryWrapper<ExamStudent>().eq("exam_id", examId))
                .stream().map(ExamStudent::getStudentId).toList();
        if (!allStudentIds.isEmpty()) {
            notificationService.sendToUsers(allStudentIds,
                    "考试已结束", "考试【" + exam.getName() + "】已被监考教师强制结束",
                    "EXAM", "EXAM", examId);
        }
    }

    @Transactional
    public void reopen(ExamUserDetails actor, Long examId) {
        Exam exam = getForEdit(actor, examId);
        LocalDateTime now = LocalDateTime.now();
        exam.setPublished(1);
        exam.setStatus(ExamStatus.IN_PROGRESS.getValue());
        exam.setStartAt(now);
        exam.setEndAt(now.plusMinutes(exam.getDurationMinutes()));
        exam.setUpdatedAt(now);
        examMapper.updateById(exam);
        cacheService.evictExam(examId);

        List<Long> studentIds = examStudentMapper.selectList(
                new QueryWrapper<ExamStudent>().eq("exam_id", examId))
                .stream().map(ExamStudent::getStudentId).toList();

        submissionMapper.delete(new QueryWrapper<ExamSubmission>().eq("exam_id", examId));
        draftMapper.delete(new QueryWrapper<ExamDraft>().eq("exam_id", examId));
        resultMapper.delete(new QueryWrapper<ExamResult>().eq("exam_id", examId));
        // 清理考试事件记录
        examIncidentMapper.delete(new QueryWrapper<ExamIncident>().eq("exam_id", examId));
        // 清理监控记录
        examMonitoringMapper.delete(new QueryWrapper<ExamMonitoring>().eq("exam_id", examId));
        // 清理提交冷却记录
        examSubmissionCooldownMapper.delete(new QueryWrapper<ExamSubmissionCooldown>().eq("exam_id", examId));
        // 清理随机组卷的个人题目（保留基础题目 studentId=0）
        examQuestionMapper.delete(new QueryWrapper<ExamQuestion>().eq("exam_id", examId).ne("student_id", 0));

        List<ExamParticipant> participants = participantMapper.selectList(
                new QueryWrapper<ExamParticipant>().eq("exam_id", examId));
        for (ExamParticipant p : participants) {
            p.setFinishedAt(null);
            p.setDeadlineAt(now.plusMinutes(exam.getDurationMinutes()));
            p.setStartedAt(null);
            participantMapper.updateById(p);
        }

        if (!studentIds.isEmpty()) {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            notificationService.sendToUsers(studentIds,
                    "考试已重新开放", "考试【" + exam.getName() + "】已重新开放，截止时间：" + exam.getEndAt().format(fmt),
                    "EXAM", "EXAM", examId);
        }
    }

    @Transactional
    public Exam copy(ExamUserDetails actor, Long examId) {
        Exam source = getForEdit(actor, examId);
        Exam target = new Exam();
        target.setName(source.getName() + "-复制");
        target.setMode(source.getMode());
        target.setStartAt(source.getStartAt());
        target.setEndAt(source.getEndAt());
        target.setDurationMinutes(source.getDurationMinutes());
        target.setTotalScore(source.getTotalScore());
        target.setAllowResubmit(source.getAllowResubmit());
        target.setAllowResume(source.getAllowResume());
        target.setPublished(0);
        target.setRandomCount(source.getRandomCount());
        target.setRandomDifficulties(source.getRandomDifficulties());
        target.setRandomKnowledgePoints(source.getRandomKnowledgePoints());
        target.setRandomTypes(source.getRandomTypes());
        target.setEnableFullscreen(source.getEnableFullscreen());
        target.setMaxSwitchCount(source.getMaxSwitchCount());
        target.setAutoSubmitOnViolation(source.getAutoSubmitOnViolation());
        target.setCreatedBy(actor.getUserId());
        target.setDeleted(0);
        target.setCreatedAt(LocalDateTime.now());
        target.setUpdatedAt(LocalDateTime.now());
        examMapper.insert(target);

        List<ExamQuestion> questions = examQuestionMapper.selectList(new QueryWrapper<ExamQuestion>().eq("exam_id", source.getId()).eq("student_id", 0));
        for (ExamQuestion q : questions) {
            ExamQuestion nq = new ExamQuestion();
            nq.setExamId(target.getId());
            nq.setQuestionId(q.getQuestionId());
            nq.setScore(q.getScore());
            nq.setOrderIndex(q.getOrderIndex());
            examQuestionMapper.insert(nq);
        }

        List<ExamStudent> students = examStudentMapper.selectList(new QueryWrapper<ExamStudent>().eq("exam_id", source.getId()));
        for (ExamStudent s : students) {
            ExamStudent ns = new ExamStudent();
            ns.setExamId(target.getId());
            ns.setStudentId(s.getStudentId());
            examStudentMapper.insert(ns);
        }

        List<ExamClass> classes = examClassMapper.selectList(new QueryWrapper<ExamClass>().eq("exam_id", source.getId()));
        for (ExamClass c : classes) {
            ExamClass nc = new ExamClass();
            nc.setExamId(target.getId());
            nc.setClassId(c.getClassId());
            examClassMapper.insert(nc);
        }

        return target;
    }

    public List<ExamQuestion> listExamQuestions(Long examId) {
        return examQuestionMapper.selectList(new QueryWrapper<ExamQuestion>().eq("exam_id", examId).orderByAsc("order_index").orderByAsc("id"));
    }

    public ExamPreviewResponse previewExam(ExamUserDetails actor, Long examId) {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("试卷不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("仅创建者或管理员可预览");
        }

        List<ExamQuestion> eqs = examQuestionMapper.selectList(new QueryWrapper<ExamQuestion>()
                .eq("exam_id", examId)
                .eq("student_id", 0)
                .orderByAsc("order_index")
                .orderByAsc("id"));

        List<ExamPreviewQuestionResponse> questions = new ArrayList<>();
        for (ExamQuestion eq : eqs) {
            Question q = questionMapper.selectById(eq.getQuestionId());
            if (q == null || (q.getDeleted() != null && q.getDeleted() == 1)) {
                continue;
            }
            List<TestCaseResponse> testCases = List.of();
            if (q.getType() == QuestionType.PROGRAMMING) {
                testCases = questionService.listPublicTestCases(q.getId()).stream()
                        .map(TestCaseResponse::fromEntity)
                        .toList();
            }
            questions.add(ExamPreviewQuestionResponse.from(q, eq.getScore(), eq.getOrderIndex(), testCases));
        }

        return new ExamPreviewResponse(ExamResponse.fromEntity(exam), questions);
    }

    public Exam getByIdOrThrow(Long examId) {
        Exam cached = cacheService.getExam(examId);
        if (cached != null) {
            if (cached.getDeleted() != null && cached.getDeleted() == 1) {
                throw new IllegalArgumentException("试卷不存在");
            }
            return cached;
        }
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("试卷不存在");
        }
        cacheService.putExam(exam);
        return exam;
    }

    /**
     * 与 getByIdOrThrow 不同的"软取"：考试不存在或已删除时返回 null 而非抛异常。
     * 用于成绩列表等可以容忍部分脏数据的场景。
     */
    public Exam getByIdOrNull(Long examId) {
        if (examId == null) return null;
        Exam cached = cacheService.getExam(examId);
        if (cached != null) {
            if (cached.getDeleted() != null && cached.getDeleted() == 1) {
                return null;
            }
            return cached;
        }
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            return null;
        }
        cacheService.putExam(exam);
        return exam;
    }

    private void applyExamFields(
            Exam exam,
            String name,
            String mode,
            LocalDateTime startAt,
            LocalDateTime endAt,
            Integer durationMinutes,
            Integer totalScore,
            Boolean allowResubmit,
            Boolean allowResume,
            Integer randomCount,
            String randomDifficulties,
            String randomKnowledgePoints,
            String randomTypes,
            Boolean enableFullscreen,
            Integer maxSwitchCount,
            Boolean autoSubmitOnViolation,
            Integer lateToleranceMinutes,
            Integer maxSubmitCount
    ) {
        exam.setName(name);
        exam.setMode(parseMode(mode));
        LocalDateTime now = LocalDateTime.now();
        if (startAt != null) {
            exam.setStartAt(startAt);
        } else if (exam.getStartAt() == null) {
            exam.setStartAt(now);
        }
        if (endAt != null) {
            exam.setEndAt(endAt);
        } else if (exam.getEndAt() == null && durationMinutes != null) {
            exam.setEndAt(now.plusMinutes(durationMinutes));
        } else if (exam.getEndAt() == null && exam.getDurationMinutes() != null) {
            exam.setEndAt(now.plusMinutes(exam.getDurationMinutes()));
        }
        exam.setDurationMinutes(durationMinutes);
        exam.setTotalScore(totalScore);
        exam.setAllowResubmit(Boolean.TRUE.equals(allowResubmit) ? 1 : 0);
        exam.setAllowResume(Boolean.TRUE.equals(allowResume) ? 1 : 0);
        exam.setRandomCount(randomCount);
        exam.setRandomDifficulties(randomDifficulties);
        exam.setRandomKnowledgePoints(randomKnowledgePoints);
        exam.setRandomTypes(randomTypes);
        exam.setEnableFullscreen(Boolean.TRUE.equals(enableFullscreen) ? 1 : 0);
        exam.setMaxSwitchCount(maxSwitchCount != null ? maxSwitchCount : 3);
        exam.setAutoSubmitOnViolation(Boolean.TRUE.equals(autoSubmitOnViolation) ? 1 : 0);
        if (lateToleranceMinutes != null) {
            exam.setLateToleranceMinutes(lateToleranceMinutes);
        }
        if (maxSubmitCount != null) {
            exam.setMaxSubmitCount(maxSubmitCount);
        }
    }

    private static ExamMode parseMode(String mode) {
        try {
            return ExamMode.valueOf(mode.trim().toUpperCase());
        } catch (Exception e) {
            throw new IllegalArgumentException("不支持的组卷方式: " + mode);
        }
    }

    private void validateExam(Exam exam) {
        if (exam.getStartAt() == null || exam.getEndAt() == null) {
            throw new IllegalArgumentException("考试时间范围不能为空");
        }
        if (exam.getStartAt().isAfter(exam.getEndAt())) {
            throw new IllegalArgumentException("考试时间范围不合法");
        }
        if (exam.getDurationMinutes() == null || exam.getDurationMinutes() <= 0) {
            throw new IllegalArgumentException("考试时长必须大于0");
        }
        if (exam.getMode() == ExamMode.RANDOM) {
            if (exam.getRandomCount() == null || exam.getRandomCount() <= 0) {
                throw new IllegalArgumentException("随机组卷必须设置抽题数量");
            }
        }
    }

    private static List<String> splitCsv(String input) {
        if (input == null || input.isBlank()) {
            return List.of();
        }
        String[] parts = input.split(",");
        List<String> out = new ArrayList<>();
        for (String p : parts) {
            if (p != null && !p.isBlank()) {
                out.add(p.trim().toUpperCase());
            }
        }
        return out;
    }

    private void assertTeacherOrAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权限");
        }
    }

    private boolean isAdmin(ExamUserDetails actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }

    public List<UserResponse> getExamStudents(ExamUserDetails actor, Long examId) {
        getForEdit(actor, examId);
        List<ExamStudent> examStudents = examStudentMapper.selectList(new QueryWrapper<ExamStudent>().eq("exam_id", examId));
        if (examStudents.isEmpty()) {
            return List.of();
        }
        List<Long> studentIds = examStudents.stream().map(ExamStudent::getStudentId).toList();
        List<ExamUser> users = userMapper.selectBatchIds(studentIds);
        return users.stream().map(UserResponse::fromEntity).toList();
    }
}

