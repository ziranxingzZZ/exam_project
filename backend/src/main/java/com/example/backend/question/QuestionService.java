package com.example.backend.question;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.course.KnowledgePoint;
import com.example.backend.mapper.KnowledgePointMapper;
import com.example.backend.mapper.QuestionKnowledgePointMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.mapper.QuestionTestCaseMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.PermissionService;
import com.example.backend.user.ResourcePermission;
import com.example.backend.user.Role;
import com.example.backend.question.dto.BatchUpdateQuestionRequest;
import com.example.backend.question.dto.BatchUpdateQuestionResult;
import com.example.backend.question.dto.BulkImportQuestionItem;
import com.example.backend.question.dto.BulkImportResult;
import com.example.backend.question.dto.CreateQuestionRequest;
import com.example.backend.question.dto.TestCaseRequest;
import com.example.backend.question.dto.UpdateQuestionRequest;
import com.example.backend.config.CacheService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class QuestionService {
    private final QuestionMapper questionMapper;
    private final QuestionTestCaseMapper testCaseMapper;
    private final PermissionService permissionService;
    private final KnowledgePointMapper knowledgePointMapper;
    private final QuestionKnowledgePointMapper questionKnowledgePointMapper;
    private final CacheService cacheService;

    public QuestionService(QuestionMapper questionMapper, QuestionTestCaseMapper testCaseMapper, PermissionService permissionService, KnowledgePointMapper knowledgePointMapper, QuestionKnowledgePointMapper questionKnowledgePointMapper, CacheService cacheService) {
        this.questionMapper = questionMapper;
        this.testCaseMapper = testCaseMapper;
        this.permissionService = permissionService;
        this.knowledgePointMapper = knowledgePointMapper;
        this.questionKnowledgePointMapper = questionKnowledgePointMapper;
        this.cacheService = cacheService;
    }

    @Transactional
    public Question create(ExamUserDetails actor, CreateQuestionRequest request) {
        assertTeacherOrAdmin(actor);
        QuestionType type = parseType(request.type());
        Difficulty difficulty = parseDifficulty(request.difficulty());

        Question question = new Question();
        question.setType(type);
        question.setTitle(request.title());
        question.setDescription(request.description());
        question.setInputDesc(request.inputDesc());
        question.setOutputDesc(request.outputDesc());
        question.setDifficulty(difficulty);
        question.setKnowledgePoints(request.knowledgePoints());
        question.setTimeLimitMs(request.timeLimitMs());
        question.setMemoryLimitMb(request.memoryLimitMb());
        question.setChoiceOptionsJson(request.choiceOptionsJson());
        question.setChoiceCorrectOption(request.choiceCorrectOption());
        question.setSampleInput(request.sampleInput());
        question.setSampleOutput(request.sampleOutput());
        question.setCreatedBy(actor.getUserId());
        question.setCreatedAt(LocalDateTime.now());
        question.setUpdatedAt(LocalDateTime.now());
        question.setDeleted(0);
        question.setPublished(0);

        validateQuestionPayload(question);
        questionMapper.insert(question);
        syncKnowledgePoints(question.getId(), question.getKnowledgePoints());

        if (request.testCases() != null && !request.testCases().isEmpty()) {
            replaceTestCases(actor, question.getId(), request.testCases());
        }
        return question;
    }

    @Transactional
    public Question update(ExamUserDetails actor, Long questionId, UpdateQuestionRequest request) {
        assertTeacherOrAdmin(actor);
        Question question = getByIdOrThrow(questionId);
        assertCanEdit(actor, question);

        question.setTitle(request.title());
        question.setDescription(request.description());
        question.setInputDesc(request.inputDesc());
        question.setOutputDesc(request.outputDesc());
        question.setDifficulty(parseDifficulty(request.difficulty()));
        question.setType(parseType(request.type()));
        question.setKnowledgePoints(request.knowledgePoints());
        question.setTimeLimitMs(request.timeLimitMs());
        question.setMemoryLimitMb(request.memoryLimitMb());
        question.setChoiceOptionsJson(request.choiceOptionsJson());
        question.setChoiceCorrectOption(request.choiceCorrectOption());
        question.setSampleInput(request.sampleInput());
        question.setSampleOutput(request.sampleOutput());
        question.setUpdatedAt(LocalDateTime.now());

        validateQuestionPayload(question);
        questionMapper.updateById(question);
        syncKnowledgePoints(question.getId(), question.getKnowledgePoints());
        cacheService.evictQuestion(questionId);
        return question;
    }

    public void delete(ExamUserDetails actor, Long questionId) {
        assertTeacherOrAdmin(actor);
        Question question = getByIdOrThrow(questionId);
        assertCanEdit(actor, question);
        question.setDeleted(1);
        question.setUpdatedAt(LocalDateTime.now());
        questionMapper.updateById(question);
        cacheService.evictQuestion(questionId);
    }

    public void batchPublish(ExamUserDetails actor, List<Long> ids) {
        assertTeacherOrAdmin(actor);
        for (Long id : ids) {
            Question q = questionMapper.selectById(id);
            if (q != null && q.getDeleted() == 0) {
                assertCanEdit(actor, q);
                q.setPublished(1);
                q.setUpdatedAt(LocalDateTime.now());
                questionMapper.updateById(q);
                cacheService.evictQuestion(id);
            }
        }
    }

    public void batchUnpublish(ExamUserDetails actor, List<Long> ids) {
        assertTeacherOrAdmin(actor);
        for (Long id : ids) {
            Question q = questionMapper.selectById(id);
            if (q != null && q.getDeleted() == 0) {
                assertCanEdit(actor, q);
                q.setPublished(0);
                q.setUpdatedAt(LocalDateTime.now());
                questionMapper.updateById(q);
                cacheService.evictQuestion(id);
            }
        }
    }

    @Transactional
    public BatchUpdateQuestionResult batchUpdate(ExamUserDetails actor, BatchUpdateQuestionRequest request) {
        assertTeacherOrAdmin(actor);
        List<String> errors = new ArrayList<>();
        int successCount = 0;
        int total = request.ids().size();

        Difficulty newDifficulty = null;
        if (request.difficulty() != null && !request.difficulty().isBlank()) {
            newDifficulty = parseDifficulty(request.difficulty());
        }

        QuestionType newType = null;
        if (request.type() != null && !request.type().isBlank()) {
            newType = parseType(request.type());
        }

        for (Long id : request.ids()) {
            try {
                Question question = getByIdOrThrow(id);
                if (question.getDeleted() != null && question.getDeleted() == 1) {
                    errors.add("题目 #" + id + "：已删除");
                    continue;
                }
                assertCanEdit(actor, question);

                boolean updated = false;

                if (newDifficulty != null) {
                    question.setDifficulty(newDifficulty);
                    updated = true;
                }
                if (newType != null) {
                    question.setType(newType);
                    updated = true;
                }
                if (request.knowledgePoints() != null) {
                    question.setKnowledgePoints(request.knowledgePoints());
                    updated = true;
                }
                if (request.timeLimitMs() != null) {
                    question.setTimeLimitMs(request.timeLimitMs());
                    updated = true;
                }
                if (request.memoryLimitMb() != null) {
                    question.setMemoryLimitMb(request.memoryLimitMb());
                    updated = true;
                }
                if (request.published() != null) {
                    question.setPublished(request.published() ? 1 : 0);
                    updated = true;
                }

                if (updated) {
                    question.setUpdatedAt(LocalDateTime.now());
                    questionMapper.updateById(question);
                    cacheService.evictQuestion(id);
                }
                successCount++;
            } catch (Exception e) {
                errors.add("题目 #" + id + "：" + e.getMessage());
            }
        }

        return new BatchUpdateQuestionResult(total, successCount, total - successCount, errors);
    }

    public List<Question> listForActor(ExamUserDetails actor) {
        assertTeacherOrAdmin(actor);
        QueryWrapper<Question> qw = new QueryWrapper<Question>().eq("deleted", 0);
        applyTeacherScope(qw, actor);
        return questionMapper.selectList(qw.orderByDesc("id"));
    }

    public PageResult<Question> listVisibleQuestionsForStudentPaged(ExamUserDetails actor, String keyword, String difficulty, String type, long page, long size) {
        if (actor.getRole() != Role.STUDENT) {
            throw new IllegalStateException("仅学生可查看练习题");
        }
        QueryWrapper<Question> qw = new QueryWrapper<Question>().eq("deleted", 0);
        List<Long> sharedResourceIds = permissionService.listResourcePermissionsForUser(actor.getUserId(), "QUESTION")
                .stream().map(ResourcePermission::getResourceId).distinct().toList();
        if (sharedResourceIds.isEmpty()) {
            qw.eq("published", 1);
        } else {
            qw.and(w -> w.eq("published", 1).or().in("id", sharedResourceIds));
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("title", keyword).or().like("description", keyword));
        }
        if (difficulty != null && !difficulty.isBlank()) {
            qw.eq("difficulty", difficulty);
        }
        if (type != null && !type.isBlank()) {
            qw.eq("type", type);
        }
        Page<Question> pageResult = questionMapper.selectPage(new Page<>(page, size), qw.orderByDesc("id"));
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), page, size);
    }

    public PageResult<Question> listForActorPaged(ExamUserDetails actor, long page, long size,
                                                    String keyword, String type, String difficulty, Long courseId, Long knowledgePointId) {
        assertTeacherOrAdmin(actor);
        QueryWrapper<Question> qw = new QueryWrapper<Question>().eq("deleted", 0);
        applyTeacherScope(qw, actor);
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("title", keyword).or().like("description", keyword));
        }
        if (type != null && !type.isBlank()) {
            qw.eq("type", type);
        }
        if (difficulty != null && !difficulty.isBlank()) {
            qw.eq("difficulty", difficulty);
        }
        if (courseId != null) {
            qw.eq("course_id", courseId);
        }
        if (knowledgePointId != null) {
            List<Long> questionIds = questionKnowledgePointMapper.selectList(
                    new QueryWrapper<QuestionKnowledgePoint>().eq("knowledge_point_id", knowledgePointId))
                    .stream().map(QuestionKnowledgePoint::getQuestionId).collect(Collectors.toList());
            if (questionIds.isEmpty()) {
                return PageResult.ok(List.of(), 0, page, size);
            }
            qw.in("id", questionIds);
        }
        Page<Question> pageResult = questionMapper.selectPage(new Page<>(page, size), qw.orderByDesc("id"));
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), page, size);
    }

    public Question getForActor(ExamUserDetails actor, Long questionId) {
        assertTeacherOrAdmin(actor);
        QueryWrapper<Question> qw = new QueryWrapper<Question>()
                .eq("id", questionId)
                .eq("deleted", 0);
        if (!isAdmin(actor)) {
            qw.eq("created_by", actor.getUserId());
        }
        Question question = questionMapper.selectOne(qw);
        if (question == null) {
            throw new IllegalArgumentException("题目不存在");
        }
        return question;
    }

    public List<QuestionTestCase> listTestCasesForOwner(ExamUserDetails actor, Long questionId) {
        assertTeacherOrAdmin(actor);
        Question question = getByIdOrThrow(questionId);
        assertCanEdit(actor, question);
        return testCaseMapper.selectList(new QueryWrapper<QuestionTestCase>()
                .eq("question_id", questionId)
                .orderByAsc("order_index")
                .orderByAsc("id"));
    }

    public List<QuestionTestCase> listPublicTestCases(Long questionId) {
        Question question = getByIdOrThrow(questionId);
        if (question.getDeleted() != null && question.getDeleted() == 1) {
            throw new IllegalArgumentException("题目不存在");
        }
        return testCaseMapper.selectList(new QueryWrapper<QuestionTestCase>()
                .eq("question_id", questionId)
                .eq("hidden", 0)
                .orderByAsc("order_index")
                .orderByAsc("id"));
    }

    public List<QuestionTestCase> listAllTestCases(Long questionId) {
        Question question = getByIdOrThrow(questionId);
        if (question.getDeleted() != null && question.getDeleted() == 1) {
            throw new IllegalArgumentException("题目不存在");
        }
        return testCaseMapper.selectList(new QueryWrapper<QuestionTestCase>()
                .eq("question_id", questionId)
                .orderByAsc("order_index")
                .orderByAsc("id"));
    }

    @Transactional
    public void replaceTestCases(ExamUserDetails actor, Long questionId, List<TestCaseRequest> testCases) {
        assertTeacherOrAdmin(actor);
        Question question = getByIdOrThrow(questionId);
        assertCanEdit(actor, question);

        if (testCases == null || testCases.isEmpty()) {
            throw new IllegalArgumentException("测试用例列表不能为空");
        }

        for (int i = 0; i < testCases.size(); i++) {
            TestCaseRequest tc = testCases.get(i);
            if (tc.inputData() == null || tc.inputData().isBlank()) {
                throw new IllegalArgumentException("第" + (i + 1) + "个测试用例的输入数据不能为空");
            }
            if (tc.expectedOutput() == null || tc.expectedOutput().isBlank()) {
                throw new IllegalArgumentException("第" + (i + 1) + "个测试用例的期望输出不能为空");
            }
        }

        long publicCount = testCases.stream().filter(tc -> !Boolean.TRUE.equals(tc.hidden())).count();
        if (publicCount == 0) {
            throw new IllegalArgumentException("至少需要一个公开测试用例");
        }

        testCaseMapper.delete(new QueryWrapper<QuestionTestCase>().eq("question_id", questionId));
        int i = 0;
        for (TestCaseRequest tc : testCases) {
            QuestionTestCase entity = new QuestionTestCase();
            entity.setQuestionId(questionId);
            entity.setInputData(tc.inputData());
            entity.setExpectedOutput(tc.expectedOutput());
            entity.setHidden(Boolean.TRUE.equals(tc.hidden()) ? 1 : 0);
            entity.setOrderIndex(tc.orderIndex() == null ? i : tc.orderIndex());
            entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            testCaseMapper.insert(entity);
            i++;
        }
        cacheService.evictQuestion(questionId);
    }

    public Question getByIdOrThrow(Long questionId) {
        Question cached = cacheService.getQuestion(questionId);
        if (cached != null) {
            if (cached.getDeleted() != null && cached.getDeleted() == 1) {
                throw new IllegalArgumentException("题目不存在");
            }
            return cached;
        }
        Question question = questionMapper.selectById(questionId);
        if (question == null || (question.getDeleted() != null && question.getDeleted() == 1)) {
            throw new IllegalArgumentException("题目不存在");
        }
        cacheService.putQuestion(question);
        return question;
    }

    public List<Question> listVisibleQuestionsForStudent(ExamUserDetails actor, String keyword, String difficulty, String type) {
        if (actor.getRole() != Role.STUDENT) {
            throw new IllegalStateException("仅学生可查看练习题");
        }

        QueryWrapper<Question> qw = new QueryWrapper<Question>()
                .eq("deleted", 0);

        List<Long> sharedResourceIds = permissionService.listResourcePermissionsForUser(actor.getUserId(), "QUESTION")
                .stream()
                .map(ResourcePermission::getResourceId)
                .distinct()
                .toList();

        if (sharedResourceIds.isEmpty()) {
            qw.eq("published", 1);
        } else {
            qw.and(w -> w.eq("published", 1).or().in("id", sharedResourceIds));
        }

        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("title", keyword).or().like("description", keyword));
        }
        if (difficulty != null && !difficulty.isBlank()) {
            qw.eq("difficulty", difficulty);
        }
        if (type != null && !type.isBlank()) {
            qw.eq("type", type);
        }

        return questionMapper.selectList(qw.orderByDesc("id"));
    }

    public Question getVisibleQuestionForStudent(ExamUserDetails actor, Long questionId) {
        if (actor.getRole() != Role.STUDENT) {
            throw new IllegalStateException("仅学生可查看练习题");
        }

        Question question = getByIdOrThrow(questionId);
        if (Integer.valueOf(1).equals(question.getDeleted())) {
            throw new IllegalArgumentException("题目不存在");
        }

        if (Integer.valueOf(1).equals(question.getPublished())) {
            return question;
        }

        boolean sharedToStudent = permissionService.listResourcePermissionsForUser(actor.getUserId(), "QUESTION")
                .stream()
                .anyMatch(rp -> questionId.equals(rp.getResourceId()));
        if (sharedToStudent) {
            return question;
        }

        throw new IllegalArgumentException("题目不存在或暂未开放");
    }

    private static QuestionType parseType(String type) {
        try {
            return QuestionType.valueOf(type.trim().toUpperCase());
        } catch (Exception e) {
            throw new IllegalArgumentException("不支持的题型: " + type);
        }
    }

    private static Difficulty parseDifficulty(String difficulty) {
        try {
            return Difficulty.valueOf(difficulty.trim().toUpperCase());
        } catch (Exception e) {
            throw new IllegalArgumentException("不支持的难度: " + difficulty);
        }
    }

    private void assertTeacherOrAdmin(ExamUserDetails actor) {
        Role role = actor.getRole();
        if (role != Role.TEACHER && role != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权限");
        }
    }

    private boolean isAdmin(ExamUserDetails actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }

    /**
     * 教师可见题库范围：自己创建的 + 已发布的公共题 + 显式共享给自己的题目。
     * 写操作（编辑/删除/上下架）仍由 assertCanEdit 限制为只能操作自己创建的题，列表可见性放宽不会越权。
     */
    private void applyTeacherScope(QueryWrapper<Question> qw, ExamUserDetails actor) {
        if (isAdmin(actor)) {
            return;
        }
        List<Long> sharedQuestionIds = permissionService
                .listResourcePermissionsForUser(actor.getUserId(), "QUESTION")
                .stream()
                .map(ResourcePermission::getResourceId)
                .distinct()
                .toList();
        qw.and(w -> w.eq("created_by", actor.getUserId())
                .or().eq("published", 1));
        if (!sharedQuestionIds.isEmpty()) {
            qw.or().in("id", sharedQuestionIds);
        }
    }

    public void assertCanEdit(ExamUserDetails actor, Question question) {
        if (isAdmin(actor)) {
            return;
        }
        if (!actor.getUserId().equals(question.getCreatedBy())) {
            throw new IllegalStateException("仅创建者可编辑");
        }
    }

    private void syncKnowledgePoints(Long questionId, String knowledgePoints) {
        questionKnowledgePointMapper.delete(
                new QueryWrapper<QuestionKnowledgePoint>().eq("question_id", questionId));
        if (knowledgePoints != null && !knowledgePoints.isBlank()) {
            String[] names = knowledgePoints.split(",");
            for (String name : names) {
                String trimmed = name.trim();
                if (trimmed.isEmpty()) continue;
                KnowledgePoint kp = knowledgePointMapper.selectOne(
                        new QueryWrapper<KnowledgePoint>().eq("name", trimmed));
                if (kp != null) {
                    QuestionKnowledgePoint rel = new QuestionKnowledgePoint();
                    rel.setQuestionId(questionId);
                    rel.setKnowledgePointId(kp.getId());
                    questionKnowledgePointMapper.insert(rel);
                }
            }
        }
    }

    public void validateQuestionPayload(Question question) {
        if (question.getType() == QuestionType.SINGLE_CHOICE || question.getType() == QuestionType.MULTIPLE_CHOICE) {
            if (question.getChoiceOptionsJson() == null || question.getChoiceOptionsJson().isBlank()) {
                throw new IllegalArgumentException("选择题必须提供选项");
            }
            if (question.getChoiceCorrectOption() == null || question.getChoiceCorrectOption().isBlank()) {
                throw new IllegalArgumentException("选择题必须提供正确选项");
            }
        }
        if (question.getType() == QuestionType.TRUE_FALSE) {
            if (question.getChoiceCorrectOption() == null || question.getChoiceCorrectOption().isBlank()) {
                throw new IllegalArgumentException("判断题必须提供正确答案");
            }
            question.setChoiceOptionsJson(null);
        }
        if (question.getType() == QuestionType.FILL_BLANK) {
            if (question.getChoiceCorrectOption() == null || question.getChoiceCorrectOption().isBlank()) {
                throw new IllegalArgumentException("填空题必须提供正确答案");
            }
            question.setChoiceOptionsJson(null);
        }
        if (question.getType() == QuestionType.PROGRAMMING) {
            question.setChoiceOptionsJson(null);
            question.setChoiceCorrectOption(null);
            if (question.getTimeLimitMs() == null || question.getTimeLimitMs() <= 0) {
                question.setTimeLimitMs(1000);
            }
            if (question.getMemoryLimitMb() == null || question.getMemoryLimitMb() <= 0) {
                question.setMemoryLimitMb(64);
            }
        }
    }

    @Transactional
    public void shareQuestion(ExamUserDetails actor, Long questionId, Long targetUserId, String permissionType) {
        Question question = getByIdOrThrow(questionId);
        assertCanEdit(actor, question);
        
        permissionService.grantResourcePermission(
                "QUESTION",
                questionId,
                targetUserId,
                permissionType,
                actor
        );
    }

    @Transactional
    public void unshareQuestion(ExamUserDetails actor, Long questionId, Long targetUserId, String permissionType) {
        Question question = getByIdOrThrow(questionId);
        assertCanEdit(actor, question);
        
        permissionService.revokeResourcePermission("QUESTION", questionId, targetUserId, permissionType, actor);
    }

    public List<Question> listSharedQuestions(ExamUserDetails actor) {
        List<Long> sharedResourceIds = permissionService.listResourcePermissionsForUser(actor.getUserId(), "QUESTION")
                .stream()
                .map(rp -> rp.getResourceId())
                .distinct()
                .toList();
        
        if (sharedResourceIds.isEmpty()) {
            return List.of();
        }
        
        return questionMapper.selectList(
                new QueryWrapper<Question>()
                        .eq("deleted", 0)
                        .in("id", sharedResourceIds)
        );
    }

    public boolean canViewQuestion(ExamUserDetails actor, Long questionId) {
        Question question = getByIdOrThrow(questionId);
        if (isAdmin(actor)) {
            return true;
        }
        if (actor.getRole() == Role.STUDENT) {
            return Integer.valueOf(1).equals(question.getPublished())
                    || permissionService.listResourcePermissionsForUser(actor.getUserId(), "QUESTION")
                    .stream()
                    .anyMatch(rp -> questionId.equals(rp.getResourceId()));
        }
        // 教师：自己创建的、已发布的公共题、共享给自己的题，都可读
        if (question.getCreatedBy() != null && question.getCreatedBy().equals(actor.getUserId())) {
            return true;
        }
        if (Integer.valueOf(1).equals(question.getPublished())) {
            return true;
        }
        return permissionService.listResourcePermissionsForUser(actor.getUserId(), "QUESTION")
                .stream()
                .anyMatch(rp -> questionId.equals(rp.getResourceId()));
    }

    @Transactional
    public BulkImportResult bulkImport(ExamUserDetails actor, List<BulkImportQuestionItem> items) {
        assertTeacherOrAdmin(actor);
        ObjectMapper objectMapper = new ObjectMapper();
        List<String> errors = new ArrayList<>();
        int successCount = 0;
        int total = items.size();

        for (int i = 0; i < items.size(); i++) {
            BulkImportQuestionItem item = items.get(i);
            int lineNum = i + 1;
            try {
                QuestionType type = parseType(item.getType());
                Difficulty difficulty = parseDifficulty(item.getDifficulty());

                Question question = new Question();
                question.setType(type);
                question.setTitle(item.getTitle());
                question.setDescription(item.getDescription());
                question.setInputDesc(item.getInputDesc());
                question.setOutputDesc(item.getOutputDesc());
                question.setDifficulty(difficulty);
                question.setKnowledgePoints(item.getKnowledgePoints());
                question.setTimeLimitMs(item.getTimeLimitMs() != null ? item.getTimeLimitMs() : 1000);
                question.setMemoryLimitMb(item.getMemoryLimitMb() != null ? item.getMemoryLimitMb() : 64);
                question.setSampleInput(item.getSampleInput());
                question.setSampleOutput(item.getSampleOutput());

                if (type == QuestionType.SINGLE_CHOICE || type == QuestionType.MULTIPLE_CHOICE) {
                    if (item.getChoiceOptions() != null && !item.getChoiceOptions().isEmpty()) {
                        try {
                            question.setChoiceOptionsJson(objectMapper.writeValueAsString(item.getChoiceOptions()));
                        } catch (JsonProcessingException e) {
                            throw new IllegalArgumentException("选项格式错误: " + e.getMessage());
                        }
                    }
                    question.setChoiceCorrectOption(item.getChoiceCorrectOption());
                } else if (type == QuestionType.TRUE_FALSE || type == QuestionType.FILL_BLANK) {
                    question.setChoiceCorrectOption(item.getChoiceCorrectOption());
                }

                question.setCreatedBy(actor.getUserId());
                question.setCreatedAt(LocalDateTime.now());
                question.setUpdatedAt(LocalDateTime.now());
                question.setDeleted(0);
                question.setPublished(0);

                validateQuestionPayload(question);
                questionMapper.insert(question);

                if (item.getTestCases() != null && !item.getTestCases().isEmpty()) {
                    replaceTestCases(actor, question.getId(), item.getTestCases());
                }

                successCount++;
            } catch (Exception e) {
                errors.add("第" + lineNum + "题 '" + (item.getTitle() != null ? item.getTitle() : "未知") + "'：" + e.getMessage());
            }
        }

        return new BulkImportResult(total, successCount, total - successCount, errors);
    }
}
