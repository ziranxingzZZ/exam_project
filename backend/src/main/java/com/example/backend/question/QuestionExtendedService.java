package com.example.backend.question;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.Course;
import com.example.backend.course.CourseService;
import com.example.backend.mapper.QuestionFavoriteMapper;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.mapper.QuestionSolutionMapper;
import com.example.backend.mapper.QuestionTestCaseMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.PermissionService;
import com.example.backend.user.Role;
import com.example.backend.user.ExamUser;
import com.example.backend.mapper.ExamUserMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class QuestionExtendedService {
    private final QuestionMapper questionMapper;
    private final QuestionFavoriteMapper questionFavoriteMapper;
    private final QuestionSolutionMapper questionSolutionMapper;
    private final QuestionTestCaseMapper questionTestCaseMapper;
    private final QuestionService questionService;
    private final PermissionService permissionService;
    private final CourseService courseService;
    private final ExamUserMapper userMapper;
    private final ObjectMapper objectMapper;

    public QuestionExtendedService(QuestionMapper questionMapper,
                                    QuestionFavoriteMapper questionFavoriteMapper,
                                    QuestionSolutionMapper questionSolutionMapper,
                                    QuestionTestCaseMapper questionTestCaseMapper,
                                    QuestionService questionService,
                                    PermissionService permissionService,
                                    CourseService courseService,
                                    ExamUserMapper userMapper) {
        this.questionMapper = questionMapper;
        this.questionFavoriteMapper = questionFavoriteMapper;
        this.questionSolutionMapper = questionSolutionMapper;
        this.questionTestCaseMapper = questionTestCaseMapper;
        this.questionService = questionService;
        this.permissionService = permissionService;
        this.courseService = courseService;
        this.userMapper = userMapper;
        this.objectMapper = new ObjectMapper();
    }

    @Transactional
    public void publishQuestion(ExamUserDetails actor, Long questionId) {
        Question question = questionService.getByIdOrThrow(questionId);
        questionService.assertCanEdit(actor, question);
        question.setPublished(1);
        question.setUpdatedAt(LocalDateTime.now());
        questionMapper.updateById(question);
    }

    @Transactional
    public void unpublishQuestion(ExamUserDetails actor, Long questionId) {
        Question question = questionService.getByIdOrThrow(questionId);
        questionService.assertCanEdit(actor, question);
        question.setPublished(0);
        question.setUpdatedAt(LocalDateTime.now());
        questionMapper.updateById(question);
    }

    @Transactional
    public void updateQuestionExplanation(ExamUserDetails actor, Long questionId,
                                           String explanationText,
                                           String explanationImageUrl,
                                           String explanationPdfUrl) {
        Question question = questionService.getByIdOrThrow(questionId);
        questionService.assertCanEdit(actor, question);
        question.setExplanationText(explanationText);
        question.setExplanationImageUrl(explanationImageUrl);
        question.setExplanationPdfUrl(explanationPdfUrl);
        question.setUpdatedAt(LocalDateTime.now());
        questionMapper.updateById(question);
    }

    @Transactional
    public QuestionSolution createSolution(ExamUserDetails actor, Long questionId,
                                            Integer languageId, String solutionName,
                                            String sourceCode, String explanation, boolean isPrimary) {
        Question question = questionService.getByIdOrThrow(questionId);
        questionService.assertCanEdit(actor, question);

        if (isPrimary) {
            questionSolutionMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<QuestionSolution>()
                    .eq("question_id", questionId)
                    .set("is_primary", 0));
        }

        QuestionSolution solution = new QuestionSolution();
        solution.setQuestionId(questionId);
        solution.setLanguageId(languageId);
        solution.setSolutionName(solutionName);
        solution.setSourceCode(sourceCode);
        solution.setExplanation(explanation);
        solution.setIsPrimary(isPrimary ? 1 : 0);
        solution.setCreatedBy(actor.getUserId());
        solution.setCreatedAt(LocalDateTime.now());
        solution.setUpdatedAt(LocalDateTime.now());
        questionSolutionMapper.insert(solution);
        return solution;
    }

    public QuestionSolution updateSolution(ExamUserDetails actor, Long solutionId,
                                            Integer languageId, String solutionName,
                                            String sourceCode, String explanation, Boolean isPrimary) {
        QuestionSolution solution = getSolutionByIdOrThrow(solutionId);
        Question question = questionService.getByIdOrThrow(solution.getQuestionId());
        questionService.assertCanEdit(actor, question);

        if (isPrimary != null && isPrimary) {
            questionSolutionMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<QuestionSolution>()
                    .eq("question_id", solution.getQuestionId())
                    .set("is_primary", 0));
        }

        solution.setLanguageId(languageId);
        solution.setSolutionName(solutionName);
        solution.setSourceCode(sourceCode);
        solution.setExplanation(explanation);
        if (isPrimary != null) {
            solution.setIsPrimary(isPrimary ? 1 : 0);
        }
        solution.setUpdatedAt(LocalDateTime.now());
        questionSolutionMapper.updateById(solution);
        return solution;
    }

    public void deleteSolution(ExamUserDetails actor, Long solutionId) {
        QuestionSolution solution = getSolutionByIdOrThrow(solutionId);
        Question question = questionService.getByIdOrThrow(solution.getQuestionId());
        questionService.assertCanEdit(actor, question);
        questionSolutionMapper.deleteById(solutionId);
    }

    @Transactional
    public void setPrimarySolution(ExamUserDetails actor, Long solutionId) {
        QuestionSolution solution = getSolutionByIdOrThrow(solutionId);
        Question question = questionService.getByIdOrThrow(solution.getQuestionId());
        questionService.assertCanEdit(actor, question);

        List<QuestionSolution> allSolutions = questionSolutionMapper.selectList(
                new QueryWrapper<QuestionSolution>().eq("question_id", solution.getQuestionId())
        );
        for (QuestionSolution s : allSolutions) {
            if (s.getIsPrimary() != null && s.getIsPrimary() == 1) {
                s.setIsPrimary(0);
                questionSolutionMapper.updateById(s);
            }
        }
        solution.setIsPrimary(1);
        questionSolutionMapper.updateById(solution);
    }

    public List<QuestionSolution> listSolutionsForQuestion(ExamUserDetails actor, Long questionId) {
        Question question = questionService.getByIdOrThrow(questionId);
        if (!questionService.canViewQuestion(actor, questionId)) {
            throw new IllegalStateException("无权查看该题目的解法");
        }
        return questionSolutionMapper.selectList(
                new QueryWrapper<QuestionSolution>()
                        .eq("question_id", questionId)
                        .orderByDesc("is_primary")
                        .orderByAsc("created_at")
        );
    }

    @Transactional
    public void favoriteQuestion(ExamUserDetails actor, Long questionId) {
        Question question = questionService.getByIdOrThrow(questionId);
        if (!questionService.canViewQuestion(actor, questionId)) {
            throw new IllegalStateException("无权收藏该题目");
        }

        long exists = questionFavoriteMapper.selectCount(
                new QueryWrapper<QuestionFavorite>()
                        .eq("user_id", actor.getUserId())
                        .eq("question_id", questionId)
        );
        if (exists > 0) {
            return;
        }

        QuestionFavorite favorite = new QuestionFavorite();
        favorite.setUserId(actor.getUserId());
        favorite.setQuestionId(questionId);
        favorite.setCreatedAt(LocalDateTime.now());
        questionFavoriteMapper.insert(favorite);
    }

    @Transactional
    public void unfavoriteQuestion(ExamUserDetails actor, Long questionId) {
        questionFavoriteMapper.delete(
                new QueryWrapper<QuestionFavorite>()
                        .eq("user_id", actor.getUserId())
                        .eq("question_id", questionId)
        );
    }

    public boolean isQuestionFavorited(ExamUserDetails actor, Long questionId) {
        return questionFavoriteMapper.selectCount(
                new QueryWrapper<QuestionFavorite>()
                        .eq("user_id", actor.getUserId())
                        .eq("question_id", questionId)
        ) > 0;
    }

    public List<Question> listFavoriteQuestions(ExamUserDetails actor) {
        List<Long> questionIds = questionFavoriteMapper.selectList(
                new QueryWrapper<QuestionFavorite>()
                        .eq("user_id", actor.getUserId())
                        .orderByDesc("created_at")
        ).stream().map(QuestionFavorite::getQuestionId).toList();

        if (questionIds.isEmpty()) {
            return List.of();
        }

        return questionMapper.selectBatchIds(questionIds).stream()
                .filter(q -> q.getDeleted() == null || q.getDeleted() == 0)
                .toList();
    }

    public List<Question> searchQuestions(ExamUserDetails actor, Long courseId,
                                            QuestionType type, Difficulty difficulty,
                                            Integer published, String keyword,
                                            LocalDateTime startTime, LocalDateTime endTime) {
        QueryWrapper<Question> qw = new QueryWrapper<>();
        qw.eq("deleted", 0);

        if (courseId != null) {
            qw.eq("course_id", courseId);
        }
        if (type != null) {
            qw.eq("type", type);
        }
        if (difficulty != null) {
            qw.eq("difficulty", difficulty);
        }
        if (published != null) {
            qw.eq("published", published);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("title", keyword)
                    .or()
                    .like("description", keyword));
        }
        if (startTime != null) {
            qw.ge("created_at", startTime);
        }
        if (endTime != null) {
            qw.le("created_at", endTime);
        }

        qw.orderByDesc("created_at");

        List<Question> allQuestions = questionMapper.selectList(qw);

        if (actor.getRole() == Role.SUPER_ADMIN) {
            return allQuestions;
        }

        return allQuestions.stream()
                .filter(q -> questionService.canViewQuestion(actor, q.getId()))
                .collect(Collectors.toList());
    }

    @Transactional
    public QuestionImportResult importQuestions(ExamUserDetails actor, MultipartFile file, Long courseId) {
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        if (filename.endsWith(".json")) {
            return importQuestionsFromJsonFile(actor, file, courseId);
        }
        return importQuestionsFromExcel(actor, file, courseId);
    }

    private QuestionImportResult importQuestionsFromJsonFile(ExamUserDetails actor, MultipartFile file, Long courseId) {
        List<String> errors = new ArrayList<>();
        try (InputStream is = file.getInputStream()) {
            List<QuestionImportDto> questions = objectMapper.readValue(is, new TypeReference<List<QuestionImportDto>>() {});
            return importQuestionsFromJson(actor, questions, courseId);
        } catch (IOException e) {
            log.error("Failed to read JSON file", e);
            errors.add("JSON文件读取失败：" + e.getMessage());
            return new QuestionImportResult(0, 0, errors);
        }
    }

    private QuestionImportResult importQuestionsFromExcel(ExamUserDetails actor, MultipartFile file, Long courseId) {
        List<String> errors = new ArrayList<>();
        int successCount = 0;
        int total = 0;

        try (InputStream is = file.getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {

            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) {
                    continue;
                }
                total++;

                try {
                    String typeStr = getCellValue(row, 0);
                    String title = getCellValue(row, 1);
                    String description = getCellValue(row, 2);
                    String difficultyStr = getCellValue(row, 3);
                    String knowledgePoints = getCellValue(row, 4);
                    String options = getCellValue(row, 5);
                    String correctAnswer = getCellValue(row, 6);
                    String explanation = getCellValue(row, 7);

                    if (title == null || title.isBlank()) {
                        errors.add("第 " + (i + 1) + " 行：标题不能为空");
                        continue;
                    }

                    if (typeStr == null || typeStr.isBlank()) {
                        errors.add("第 " + (i + 1) + " 行：题型不能为空");
                        continue;
                    }

                    QuestionType type;
                    try {
                        type = QuestionType.valueOf(typeStr.trim().toUpperCase());
                    } catch (IllegalArgumentException e) {
                        errors.add("第 " + (i + 1) + " 行：无效的题型 '" + typeStr + "'");
                        continue;
                    }
                    Difficulty difficulty = difficultyStr != null && !difficultyStr.isBlank() ? Difficulty.valueOf(difficultyStr.trim().toUpperCase()) : Difficulty.EASY;

                    Question question = new Question();
                    question.setType(type);
                    question.setTitle(title);
                    question.setDescription(description);
                    question.setDifficulty(difficulty);
                    question.setKnowledgePoints(knowledgePoints);
                    question.setExplanationText(explanation);
                    question.setCourseId(courseId);
                    question.setPublished(0);
                    question.setDeleted(0);
                    question.setCreatedBy(actor.getUserId());
                    question.setCreatedAt(LocalDateTime.now());
                    question.setUpdatedAt(LocalDateTime.now());
                    question.setTimeLimitMs(1000);
                    question.setMemoryLimitMb(64);

                    if (type == QuestionType.SINGLE_CHOICE || type == QuestionType.MULTIPLE_CHOICE) {
                        question.setChoiceOptionsJson(options);
                        question.setChoiceCorrectOption(correctAnswer);
                    } else if (type == QuestionType.TRUE_FALSE) {
                        question.setChoiceCorrectOption(correctAnswer);
                    } else if (type == QuestionType.FILL_BLANK) {
                        question.setChoiceCorrectOption(correctAnswer);
                    }

                    questionService.validateQuestionPayload(question);
                    questionMapper.insert(question);
                    successCount++;
                } catch (Exception e) {
                    errors.add("第 " + (i + 1) + " 行：" + e.getMessage());
                }
            }
        } catch (IOException e) {
            log.error("Failed to read Excel file", e);
            errors.add("文件读取失败：" + e.getMessage());
        }

        return new QuestionImportResult(total, successCount, errors);
    }

    public byte[] exportQuestions(ExamUserDetails actor, List<Long> questionIds) throws IOException {
        List<Question> questions = questionIds.stream()
                .map(questionService::getByIdOrThrow)
                .filter(q -> questionService.canViewQuestion(actor, q.getId()))
                .toList();

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Questions");

            Row headerRow = sheet.createRow(0);
            String[] headers = {"题型", "标题", "描述", "难度", "知识点", "选项", "正确答案", "解析"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
            }

            int rowNum = 1;
            for (Question question : questions) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(question.getType().getValue());
                row.createCell(1).setCellValue(question.getTitle());
                row.createCell(2).setCellValue(question.getDescription() != null ? question.getDescription() : "");
                row.createCell(3).setCellValue(question.getDifficulty().getValue());
                row.createCell(4).setCellValue(question.getKnowledgePoints() != null ? question.getKnowledgePoints() : "");
                row.createCell(5).setCellValue(question.getChoiceOptionsJson() != null ? question.getChoiceOptionsJson() : "");
                row.createCell(6).setCellValue(question.getChoiceCorrectOption() != null ? question.getChoiceCorrectOption() : "");
                row.createCell(7).setCellValue(question.getExplanationText() != null ? question.getExplanationText() : "");
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            workbook.write(baos);
            return baos.toByteArray();
        }
    }

    private QuestionSolution getSolutionByIdOrThrow(Long solutionId) {
        QuestionSolution solution = questionSolutionMapper.selectById(solutionId);
        if (solution == null) {
            throw new IllegalArgumentException("题目解法不存在");
        }
        return solution;
    }

    private String getCellValue(Row row, int cellIndex) {
        Cell cell = row.getCell(cellIndex);
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.STRING) {
            return cell.getStringCellValue();
        } else if (cell.getCellType() == CellType.NUMERIC) {
            return String.valueOf((long) cell.getNumericCellValue());
        } else if (cell.getCellType() == CellType.BOOLEAN) {
            return String.valueOf(cell.getBooleanCellValue());
        }
        return null;
    }

    @Transactional
    public QuestionImportResult importQuestionsFromJson(ExamUserDetails actor, List<QuestionImportDto> questions, Long courseId) {
        List<String> errors = new ArrayList<>();
        int successCount = 0;
        int total = questions.size();

        for (int i = 0; i < questions.size(); i++) {
            QuestionImportDto dto = questions.get(i);
            try {
                if (dto.title() == null || dto.title().isBlank()) {
                    errors.add("第 " + (i + 1) + " 题：标题不能为空");
                    continue;
                }

                QuestionType type;
                try {
                    type = QuestionType.valueOf(dto.type().toUpperCase());
                } catch (IllegalArgumentException e) {
                    errors.add("第 " + (i + 1) + " 题：无效的题型 " + dto.type());
                    continue;
                }

                Difficulty difficulty = Difficulty.EASY;
                if (dto.difficulty() != null) {
                    try {
                        difficulty = Difficulty.valueOf(dto.difficulty().toUpperCase());
                    } catch (IllegalArgumentException e) {
                        // 使用默认值
                    }
                }

                Question question = new Question();
                question.setType(type);
                question.setTitle(dto.title());
                question.setDescription(dto.description());
                question.setInputDesc(dto.inputDesc());
                question.setOutputDesc(dto.outputDesc());
                question.setDifficulty(difficulty);
                question.setKnowledgePoints(dto.knowledgePoints());
                question.setTimeLimitMs(dto.timeLimitMs() != null ? dto.timeLimitMs() : 1000);
                question.setMemoryLimitMb(dto.memoryLimitMb() != null ? dto.memoryLimitMb() : 64);
                question.setCourseId(courseId);
                question.setPublished(0);
                question.setDeleted(0);
                question.setCreatedBy(actor.getUserId());
                question.setCreatedAt(LocalDateTime.now());
                question.setUpdatedAt(LocalDateTime.now());

                if (dto.sampleInput() != null) {
                    question.setSampleInput(dto.sampleInput());
                }
                if (dto.sampleOutput() != null) {
                    question.setSampleOutput(dto.sampleOutput());
                }

                if (type == QuestionType.SINGLE_CHOICE || type == QuestionType.MULTIPLE_CHOICE) {
                    question.setChoiceOptionsJson(dto.choiceOptionsJson());
                    question.setChoiceCorrectOption(dto.choiceCorrectOption());
                } else if (type == QuestionType.TRUE_FALSE || type == QuestionType.FILL_BLANK) {
                    question.setChoiceCorrectOption(dto.choiceCorrectOption());
                }

                questionService.validateQuestionPayload(question);
                questionMapper.insert(question);

                if (type == QuestionType.PROGRAMMING && dto.testCases() != null && !dto.testCases().isEmpty()) {
                    for (int j = 0; j < dto.testCases().size(); j++) {
                        TestCaseImportDto tc = dto.testCases().get(j);
                        QuestionTestCase testCase = new QuestionTestCase();
                        testCase.setQuestionId(question.getId());
                        testCase.setInputData(tc.inputData());
                        testCase.setExpectedOutput(tc.expectedOutput());
                        testCase.setHidden(tc.hidden() != null && tc.hidden() ? 1 : 0);
                        testCase.setOrderIndex(j);
                        testCase.setCreatedAt(LocalDateTime.now());
                        testCase.setUpdatedAt(LocalDateTime.now());
                        questionTestCaseMapper.insert(testCase);
                    }
                }

                successCount++;
            } catch (Exception e) {
                errors.add("第 " + (i + 1) + " 题：" + e.getMessage());
            }
        }

        return new QuestionImportResult(total, successCount, errors);
    }

    public record QuestionImportResult(int total, int successCount, List<String> errors) {}

    public record QuestionImportDto(
            String type,
            String title,
            String description,
            String inputDesc,
            String outputDesc,
            String difficulty,
            Integer timeLimitMs,
            Integer memoryLimitMb,
            String knowledgePoints,
            String sampleInput,
            String sampleOutput,
            String choiceOptionsJson,
            String choiceCorrectOption,
            List<TestCaseImportDto> testCases
    ) {}

    public record TestCaseImportDto(
            String inputData,
            String expectedOutput,
            Boolean hidden
    ) {}

    /**
     * 共享题目给所有教师（标记为共享状态）
     */
    @Transactional
    public void shareQuestion(ExamUserDetails actor, Long questionId) {
        Question question = questionService.getByIdOrThrow(questionId);
        questionService.assertCanEdit(actor, question);
        question.setShared(1);
        question.setUpdatedAt(LocalDateTime.now());
        questionMapper.updateById(question);
    }

    /**
     * 取消题目共享
     */
    @Transactional
    public void unshareQuestion(ExamUserDetails actor, Long questionId) {
        Question question = questionService.getByIdOrThrow(questionId);
        questionService.assertCanEdit(actor, question);
        question.setShared(0);
        question.setUpdatedAt(LocalDateTime.now());
        questionMapper.updateById(question);
    }

    /**
     * 获取我的共享题目列表
     */
    public List<Question> listMySharedQuestions(ExamUserDetails actor) {
        QueryWrapper<Question> qw = new QueryWrapper<>();
        qw.eq("deleted", 0);
        qw.eq("published", 1);
        qw.eq("shared", 1);
        qw.eq("created_by", actor.getUserId());
        qw.orderByDesc("created_at");
        List<Question> questions = questionMapper.selectList(qw);
        for (Question q : questions) {
            q.setSharedBy(actor.getUsername());
        }
        return questions;
    }

    /**
     * 获取共享题目列表（所有教师可查看共享题目）
     */
    public List<Question> listSharedQuestions(ExamUserDetails actor, Long courseId,
                                                QuestionType type, Difficulty difficulty, String keyword) {
        QueryWrapper<Question> qw = new QueryWrapper<>();
        qw.eq("deleted", 0);
        qw.eq("published", 1);
        qw.eq("shared", 1);

        if (courseId != null) {
            qw.eq("course_id", courseId);
        }
        if (type != null) {
            qw.eq("type", type);
        }
        if (difficulty != null) {
            qw.eq("difficulty", difficulty);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("title", keyword).or().like("description", keyword));
        }
        qw.orderByDesc("created_at");

        return fillSharerInfo(questionMapper.selectList(qw));
    }

    /**
     * 填充共享者信息
     */
    private List<Question> fillSharerInfo(List<Question> questions) {
        for (Question q : questions) {
            if (q.getCreatedBy() != null) {
                ExamUser creator = userMapper.selectById(q.getCreatedBy());
                if (creator != null) {
                    q.setSharedBy(creator.getRealName());
                }
            }
        }
        return questions;
    }

    /**
     * 获取共享题目详情（包含共享者信息）
     */
    public record SharedQuestionDetail(
            Question question,
            String sharerName
    ) {}

    public SharedQuestionDetail getSharedQuestionDetail(Long questionId) {
        Question question = questionMapper.selectById(questionId);
        if (question == null || question.getShared() == null || question.getShared() != 1) {
            return null;
        }
        String sharerName = null;
        if (question.getCreatedBy() != null) {
            ExamUser creator = userMapper.selectById(question.getCreatedBy());
            if (creator != null) {
                sharerName = creator.getRealName();
            }
        }
        return new SharedQuestionDetail(question, sharerName);
    }
}
