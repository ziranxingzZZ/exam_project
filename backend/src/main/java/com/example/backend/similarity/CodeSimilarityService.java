package com.example.backend.similarity;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamSubmission;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkSubmission;
import com.example.backend.mapper.*;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.similarity.dto.SimilarityCheckRequest;
import com.example.backend.similarity.dto.SimilarityResultResponse;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CodeSimilarityService {

    private final ExamMapper examMapper;
    private final ExamSubmissionMapper examSubmissionMapper;
    private final CodeSimilarityResultMapper similarityResultMapper;
    private final ExamUserMapper userMapper;
    private final QuestionMapper questionMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkSubmissionMapper homeworkSubmissionMapper;

    public CodeSimilarityService(
            ExamMapper examMapper,
            ExamSubmissionMapper examSubmissionMapper,
            CodeSimilarityResultMapper similarityResultMapper,
            ExamUserMapper userMapper,
            QuestionMapper questionMapper,
            HomeworkMapper homeworkMapper,
            HomeworkSubmissionMapper homeworkSubmissionMapper) {
        this.examMapper = examMapper;
        this.examSubmissionMapper = examSubmissionMapper;
        this.similarityResultMapper = similarityResultMapper;
        this.userMapper = userMapper;
        this.questionMapper = questionMapper;
        this.homeworkMapper = homeworkMapper;
        this.homeworkSubmissionMapper = homeworkSubmissionMapper;
    }

    public List<SimilarityResultResponse> checkSimilarity(ExamUserDetails actor, SimilarityCheckRequest request) {
        assertTeacherOrAdmin(actor);

        if (request.getHomeworkId() != null) {
            return checkHomeworkSimilarity(actor, request);
        }

        Exam exam = examMapper.selectById(request.getExamId());
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("无权进行相似度检测");
        }

        double threshold = request.getThreshold() != null ? request.getThreshold() : 0.7;
        String algorithm = request.getAlgorithm() != null ? request.getAlgorithm() : "jaccard";

        similarityResultMapper.delete(new QueryWrapper<CodeSimilarityResult>()
                .eq("exam_id", request.getExamId())
                .eq("source_type", "EXAM")
                .eq(request.getQuestionId() != null, "question_id", request.getQuestionId()));

        QueryWrapper<ExamSubmission> wrapper = new QueryWrapper<>();
        wrapper.eq("exam_id", request.getExamId());
        if (request.getQuestionId() != null) {
            wrapper.eq("question_id", request.getQuestionId());
        }
        wrapper.isNotNull("source_code");
        wrapper.orderByDesc("created_at");

        List<ExamSubmission> submissions = examSubmissionMapper.selectList(wrapper);

        Map<Long, List<ExamSubmission>> submissionsByQuestion = submissions.stream()
                .collect(Collectors.groupingBy(ExamSubmission::getQuestionId));

        List<CodeSimilarityResult> results = new ArrayList<>();

        for (Map.Entry<Long, List<ExamSubmission>> entry : submissionsByQuestion.entrySet()) {
            Long questionId = entry.getKey();
            List<ExamSubmission> questionSubmissions = entry.getValue();

            Map<Long, ExamSubmission> latestByStudent = new HashMap<>();
            for (ExamSubmission sub : questionSubmissions) {
                if (!latestByStudent.containsKey(sub.getStudentId())) {
                    latestByStudent.put(sub.getStudentId(), sub);
                }
            }

            List<ExamSubmission> uniqueSubmissions = new ArrayList<>(latestByStudent.values());

            for (int i = 0; i < uniqueSubmissions.size(); i++) {
                for (int j = i + 1; j < uniqueSubmissions.size(); j++) {
                    ExamSubmission sub1 = uniqueSubmissions.get(i);
                    ExamSubmission sub2 = uniqueSubmissions.get(j);

                    double similarity = calculateSimilarity(
                            sub1.getSourceCode(), 
                            sub2.getSourceCode(), 
                            algorithm
                    );

                    if (similarity >= threshold) {
                        CodeSimilarityResult result = new CodeSimilarityResult();
                        result.setExamId(request.getExamId());
                        result.setSourceType("EXAM");
                        result.setQuestionId(questionId);
                        result.setSubmission1Id(sub1.getId());
                        result.setSubmission2Id(sub2.getId());
                        result.setStudent1Id(sub1.getStudentId());
                        result.setStudent2Id(sub2.getStudentId());
                        result.setSimilarityScore(similarity);
                        result.setAlgorithm(algorithm);
                        result.setCreatedAt(LocalDateTime.now());
                        
                        similarityResultMapper.insert(result);
                        results.add(result);
                    }
                }
            }
        }

        return convertToResponse(results);
    }

    public List<SimilarityResultResponse> getSimilarityResults(ExamUserDetails actor, Long examId, Long questionId) {
        assertTeacherOrAdmin(actor);
        
        Exam exam = examMapper.selectById(examId);
        if (exam == null || (exam.getDeleted() != null && exam.getDeleted() == 1)) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(exam.getCreatedBy())) {
            throw new IllegalStateException("无权查看相似度结果");
        }

        List<CodeSimilarityResult> results;
        if (questionId != null) {
            results = similarityResultMapper.findByExamIdAndQuestionId(examId, questionId);
        } else {
            results = similarityResultMapper.findByExamId(examId);
        }

        return convertToResponse(results);
    }

    public double calculateSimilarity(String code1, String code2, String algorithm) {
        if (code1 == null || code2 == null) {
            return 0.0;
        }

        String normalized1 = normalizeCode(code1);
        String normalized2 = normalizeCode(code2);

        return switch (algorithm.toLowerCase()) {
            case "jaccard" -> calculateJaccardSimilarity(normalized1, normalized2);
            case "levenshtein" -> calculateLevenshteinSimilarity(normalized1, normalized2);
            case "ngram" -> calculateNgramSimilarity(normalized1, normalized2, 3);
            default -> calculateJaccardSimilarity(normalized1, normalized2);
        };
    }

    private String normalizeCode(String code) {
        String normalized = code.replaceAll("//.*", "");
        normalized = normalized.replaceAll("/\\*[\\s\\S]*?\\*/", "");
        normalized = normalized.replaceAll("\\s+", " ");
        normalized = normalized.trim();
        return normalized.toLowerCase();
    }

    private double calculateJaccardSimilarity(String s1, String s2) {
        Set<String> tokens1 = new HashSet<>(Arrays.asList(s1.split("\\s+")));
        Set<String> tokens2 = new HashSet<>(Arrays.asList(s2.split("\\s+")));

        Set<String> intersection = new HashSet<>(tokens1);
        intersection.retainAll(tokens2);

        Set<String> union = new HashSet<>(tokens1);
        union.addAll(tokens2);

        if (union.isEmpty()) {
            return 0.0;
        }

        return (double) intersection.size() / union.size();
    }

    private double calculateLevenshteinSimilarity(String s1, String s2) {
        int distance = levenshteinDistance(s1, s2);
        int maxLength = Math.max(s1.length(), s2.length());
        
        if (maxLength == 0) {
            return 1.0;
        }
        
        return 1.0 - (double) distance / maxLength;
    }

    private int levenshteinDistance(String s1, String s2) {
        int m = s1.length();
        int n = s2.length();

        int[][] dp = new int[m + 1][n + 1];

        for (int i = 0; i <= m; i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= n; j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1];
                } else {
                    dp[i][j] = Math.min(
                            Math.min(dp[i - 1][j], dp[i][j - 1]),
                            dp[i - 1][j - 1]
                    ) + 1;
                }
            }
        }

        return dp[m][n];
    }

    private double calculateNgramSimilarity(String s1, String s2, int n) {
        Set<String> ngrams1 = generateNgrams(s1, n);
        Set<String> ngrams2 = generateNgrams(s2, n);

        Set<String> intersection = new HashSet<>(ngrams1);
        intersection.retainAll(ngrams2);

        Set<String> union = new HashSet<>(ngrams1);
        union.addAll(ngrams2);

        if (union.isEmpty()) {
            return 0.0;
        }

        return (double) intersection.size() / union.size();
    }

    private Set<String> generateNgrams(String s, int n) {
        Set<String> ngrams = new HashSet<>();
        for (int i = 0; i <= s.length() - n; i++) {
            ngrams.add(s.substring(i, i + n));
        }
        return ngrams;
    }

    private List<SimilarityResultResponse> convertToResponse(List<CodeSimilarityResult> results) {
        Map<Long, ExamUser> userCache = new HashMap<>();
        Map<Long, Question> questionCache = new HashMap<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        return results.stream().map(result -> {
            SimilarityResultResponse response = new SimilarityResultResponse();
            response.setId(result.getId());
            response.setExamId(result.getExamId());
            response.setQuestionId(result.getQuestionId());
            response.setStudent1Id(result.getStudent1Id());
            response.setStudent2Id(result.getStudent2Id());
            response.setSimilarityScore(result.getSimilarityScore());
            response.setAlgorithm(result.getAlgorithm());
            
            if (result.getCreatedAt() != null) {
                response.setCreatedAt(result.getCreatedAt().format(formatter));
            }

            ExamUser user1 = userCache.computeIfAbsent(result.getStudent1Id(), 
                    id -> userMapper.selectById(id));
            ExamUser user2 = userCache.computeIfAbsent(result.getStudent2Id(), 
                    id -> userMapper.selectById(id));
            
            if (user1 != null) {
                response.setStudent1Name(user1.getRealName() != null ? user1.getRealName() : user1.getUsername());
            }
            if (user2 != null) {
                response.setStudent2Name(user2.getRealName() != null ? user2.getRealName() : user2.getUsername());
            }

            Question question = questionCache.computeIfAbsent(result.getQuestionId(),
                    id -> questionMapper.selectById(id));
            if (question != null) {
                response.setQuestionTitle(question.getTitle());
            }

            return response;
        }).sorted((a, b) -> Double.compare(b.getSimilarityScore(), a.getSimilarityScore()))
          .collect(Collectors.toList());
    }

    private void assertTeacherOrAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权限");
        }
    }

    private boolean isAdmin(ExamUserDetails actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }

    public List<SimilarityResultResponse> checkHomeworkSimilarity(ExamUserDetails actor, SimilarityCheckRequest request) {
        assertTeacherOrAdmin(actor);

        Homework homework = homeworkMapper.selectById(request.getHomeworkId());
        if (homework == null || (homework.getDeleted() != null && homework.getDeleted() == 1)) {
            throw new IllegalArgumentException("作业不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权进行相似度检测");
        }

        double threshold = request.getThreshold() != null ? request.getThreshold() : 0.7;
        String algorithm = request.getAlgorithm() != null ? request.getAlgorithm() : "jaccard";

        similarityResultMapper.delete(new QueryWrapper<CodeSimilarityResult>()
                .eq("exam_id", request.getHomeworkId())
                .eq("source_type", "HOMEWORK")
                .eq(request.getQuestionId() != null, "question_id", request.getQuestionId()));

        QueryWrapper<HomeworkSubmission> wrapper = new QueryWrapper<>();
        wrapper.eq("homework_id", request.getHomeworkId());
        if (request.getQuestionId() != null) {
            wrapper.eq("question_id", request.getQuestionId());
        }
        wrapper.isNotNull("source_code");
        wrapper.orderByDesc("created_at");

        List<HomeworkSubmission> submissions = homeworkSubmissionMapper.selectList(wrapper);

        Map<Long, List<HomeworkSubmission>> submissionsByQuestion = submissions.stream()
                .collect(Collectors.groupingBy(HomeworkSubmission::getQuestionId));

        List<CodeSimilarityResult> results = new ArrayList<>();

        for (Map.Entry<Long, List<HomeworkSubmission>> entry : submissionsByQuestion.entrySet()) {
            Long questionId = entry.getKey();
            List<HomeworkSubmission> questionSubmissions = entry.getValue();

            Map<Long, HomeworkSubmission> latestByStudent = new HashMap<>();
            for (HomeworkSubmission sub : questionSubmissions) {
                if (!latestByStudent.containsKey(sub.getStudentId())) {
                    latestByStudent.put(sub.getStudentId(), sub);
                }
            }

            List<HomeworkSubmission> uniqueSubmissions = new ArrayList<>(latestByStudent.values());

            for (int i = 0; i < uniqueSubmissions.size(); i++) {
                for (int j = i + 1; j < uniqueSubmissions.size(); j++) {
                    HomeworkSubmission sub1 = uniqueSubmissions.get(i);
                    HomeworkSubmission sub2 = uniqueSubmissions.get(j);

                    double similarity = calculateSimilarity(
                            sub1.getSourceCode(),
                            sub2.getSourceCode(),
                            algorithm
                    );

                    if (similarity >= threshold) {
                        CodeSimilarityResult result = new CodeSimilarityResult();
                        result.setExamId(request.getHomeworkId());
                        result.setSourceType("HOMEWORK");
                        result.setQuestionId(questionId);
                        result.setSubmission1Id(sub1.getId());
                        result.setSubmission2Id(sub2.getId());
                        result.setStudent1Id(sub1.getStudentId());
                        result.setStudent2Id(sub2.getStudentId());
                        result.setSimilarityScore(similarity);
                        result.setAlgorithm(algorithm);
                        result.setCreatedAt(LocalDateTime.now());

                        similarityResultMapper.insert(result);
                        results.add(result);
                    }
                }
            }
        }

        return convertToResponse(results);
    }

    public List<SimilarityResultResponse> getHomeworkSimilarityResults(ExamUserDetails actor, Long homeworkId, Long questionId) {
        assertTeacherOrAdmin(actor);

        Homework homework = homeworkMapper.selectById(homeworkId);
        if (homework == null || (homework.getDeleted() != null && homework.getDeleted() == 1)) {
            throw new IllegalArgumentException("作业不存在");
        }
        if (!isAdmin(actor) && !actor.getUserId().equals(homework.getCreatedBy())) {
            throw new IllegalStateException("无权查看相似度结果");
        }

        List<CodeSimilarityResult> results;
        if (questionId != null) {
            results = similarityResultMapper.findByExamIdAndQuestionId(homeworkId, questionId);
        } else {
            results = similarityResultMapper.findByExamId(homeworkId);
        }

        return convertToResponse(results);
    }
}
