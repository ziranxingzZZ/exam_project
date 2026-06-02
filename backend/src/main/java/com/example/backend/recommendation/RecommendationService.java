package com.example.backend.recommendation;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.*;
import com.example.backend.practice.PracticeSubmission;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RecommendationService {

    private final WrongQuestionMapper wrongQuestionMapper;
    private final PracticeSubmissionMapper practiceSubmissionMapper;
    private final QuestionMapper questionMapper;
    private final ExamUserMapper userMapper;

    public RecommendationService(
            WrongQuestionMapper wrongQuestionMapper,
            PracticeSubmissionMapper practiceSubmissionMapper,
            QuestionMapper questionMapper,
            ExamUserMapper userMapper) {
        this.wrongQuestionMapper = wrongQuestionMapper;
        this.practiceSubmissionMapper = practiceSubmissionMapper;
        this.questionMapper = questionMapper;
        this.userMapper = userMapper;
    }

    public RecommendationResponse getPersonalizedRecommendations(ExamUserDetails actor) {
        Long userId = actor.getUserId();

        List<WrongQuestion> wrongQuestions = wrongQuestionMapper.selectList(
                new QueryWrapper<WrongQuestion>().eq("user_id", userId).isNull("mastered_at")
        );

        List<PracticeSubmission> recentSubmissions = practiceSubmissionMapper.selectList(
                new QueryWrapper<PracticeSubmission>()
                        .eq("user_id", userId)
                        .orderByDesc("created_at")
                        .last("LIMIT 50")
        );

        Set<Long> allQuestionIds = new HashSet<>();
        for (WrongQuestion wq : wrongQuestions) {
            allQuestionIds.add(wq.getQuestionId());
        }
        for (PracticeSubmission sub : recentSubmissions) {
            allQuestionIds.add(sub.getQuestionId());
        }

        Map<Long, Question> questionMap = batchGetValidQuestions(allQuestionIds);

        Map<String, Integer> knowledgePointErrors = new HashMap<>();
        Map<String, Integer> knowledgePointAttempts = new HashMap<>();
        Map<String, Integer> difficultyErrors = new HashMap<>();

        for (WrongQuestion wq : wrongQuestions) {
            Question question = questionMap.get(wq.getQuestionId());
            if (question != null) {
                String kp = question.getKnowledgePoints();
                if (kp != null && !kp.isEmpty()) {
                    for (String single : kp.split("[,，]")) {
                        String trimmed = single.trim();
                        if (!trimmed.isEmpty()) {
                            knowledgePointErrors.merge(trimmed, wq.getWrongCount(), Integer::sum);
                        }
                    }
                }
                Difficulty diff = question.getDifficulty();
                if (diff != null) {
                    difficultyErrors.merge(diff.getValue(), 1, Integer::sum);
                }
            }
        }

        for (PracticeSubmission sub : recentSubmissions) {
            Question question = questionMap.get(sub.getQuestionId());
            if (question != null) {
                String kp = question.getKnowledgePoints();
                if (kp != null && !kp.isEmpty()) {
                    for (String single : kp.split("[,，]")) {
                        String trimmed = single.trim();
                        if (!trimmed.isEmpty()) {
                            knowledgePointAttempts.merge(trimmed, 1, Integer::sum);
                        }
                    }
                }
            }
        }

        List<KnowledgePointAnalysis> weakPoints = analyzeWeakKnowledgePoints(
                knowledgePointErrors, knowledgePointAttempts
        );

        List<QuestionRecommendation> recommendedQuestions = recommendQuestions(
                userId, weakPoints, wrongQuestions, questionMap
        );

        StudyPlan studyPlan = generateStudyPlan(weakPoints, wrongQuestions.size());

        RecommendationResponse response = new RecommendationResponse();
        response.setWeakKnowledgePoints(weakPoints);
        response.setRecommendedQuestions(recommendedQuestions);
        response.setStudyPlan(studyPlan);
        response.setTotalWrongQuestions(wrongQuestions.size());
        response.setRecentAccuracy(calculateRecentAccuracy(recentSubmissions));

        return response;
    }

    private Map<Long, Question> batchGetValidQuestions(Set<Long> questionIds) {
        if (questionIds.isEmpty()) {
            return Map.of();
        }
        List<Question> questions = questionMapper.selectList(
                new QueryWrapper<Question>().in("id", questionIds).eq("deleted", 0)
        );
        return questions.stream().collect(Collectors.toMap(Question::getId, q -> q));
    }

    private List<KnowledgePointAnalysis> analyzeWeakKnowledgePoints(
            Map<String, Integer> errors,
            Map<String, Integer> attempts) {
        
        List<KnowledgePointAnalysis> result = new ArrayList<>();
        Set<String> allPoints = new HashSet<>();
        allPoints.addAll(errors.keySet());
        allPoints.addAll(attempts.keySet());

        for (String kp : allPoints) {
            int errorCount = errors.getOrDefault(kp, 0);
            int attemptCount = attempts.getOrDefault(kp, 0);
            
            if (errorCount > 0) {
                KnowledgePointAnalysis analysis = new KnowledgePointAnalysis();
                analysis.setKnowledgePoint(kp);
                analysis.setErrorCount(errorCount);
                analysis.setAttemptCount(attemptCount);
                analysis.setMasteryLevel(calculateMasteryLevel(errorCount, attemptCount));
                analysis.setPriority(calculatePriority(errorCount, attemptCount));
                result.add(analysis);
            }
        }

        return result.stream()
                .sorted(Comparator.comparingInt(KnowledgePointAnalysis::getPriority).reversed())
                .limit(10)
                .collect(Collectors.toList());
    }

    private int calculateMasteryLevel(int errors, int attempts) {
        if (attempts == 0) return 0;
        double correctRate = 1.0 - ((double) errors / attempts);
        return (int) Math.max(0, Math.min(100, correctRate * 100));
    }

    private int calculatePriority(int errors, int attempts) {
        return errors * 10 + (attempts > 0 ? (attempts - errors) : 0);
    }

    private List<QuestionRecommendation> recommendQuestions(
            Long userId,
            List<KnowledgePointAnalysis> weakPoints,
            List<WrongQuestion> wrongQuestions,
            Map<Long, Question> questionMap) {
        
        List<QuestionRecommendation> recommendations = new ArrayList<>();
        Set<Long> wrongQuestionIds = wrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());

        for (KnowledgePointAnalysis wp : weakPoints) {
            QueryWrapper<Question> wrapper = new QueryWrapper<>();
            wrapper.eq("deleted", 0);
            wrapper.like("knowledge_points", wp.getKnowledgePoint());
            if (!wrongQuestionIds.isEmpty()) {
                wrapper.notIn("id", wrongQuestionIds);
            }
            wrapper.last("LIMIT 3");
            
            List<Question> questions = questionMapper.selectList(wrapper);
            
            for (Question q : questions) {
                QuestionRecommendation rec = new QuestionRecommendation();
                rec.setQuestionId(q.getId());
                rec.setTitle(q.getTitle());
                rec.setDifficulty(q.getDifficulty() != null ? q.getDifficulty().getValue() : null);
                rec.setKnowledgePoint(q.getKnowledgePoints());
                rec.setReason("巩固薄弱知识点: " + wp.getKnowledgePoint());
                rec.setPriority(wp.getPriority());
                recommendations.add(rec);
            }
        }

        if (recommendations.size() < 10) {
            QueryWrapper<Question> wrapper = new QueryWrapper<>();
            wrapper.eq("deleted", 0);
            wrapper.eq("difficulty", Difficulty.EASY);
            if (!wrongQuestionIds.isEmpty()) {
                wrapper.notIn("id", wrongQuestionIds);
            }
            wrapper.last("LIMIT " + (10 - recommendations.size()));
            
            List<Question> easyQuestions = questionMapper.selectList(wrapper);
            for (Question q : easyQuestions) {
                QuestionRecommendation rec = new QuestionRecommendation();
                rec.setQuestionId(q.getId());
                rec.setTitle(q.getTitle());
                rec.setDifficulty(q.getDifficulty() != null ? q.getDifficulty().getValue() : null);
                rec.setKnowledgePoint(q.getKnowledgePoints());
                rec.setReason("基础练习，巩固知识点");
                rec.setPriority(1);
                recommendations.add(rec);
            }
        }

        return recommendations.stream()
                .sorted(Comparator.comparingInt(QuestionRecommendation::getPriority).reversed())
                .limit(15)
                .collect(Collectors.toList());
    }

    private StudyPlan generateStudyPlan(List<KnowledgePointAnalysis> weakPoints, int totalWrong) {
        StudyPlan plan = new StudyPlan();
        
        List<String> focusAreas = weakPoints.stream()
                .limit(5)
                .map(KnowledgePointAnalysis::getKnowledgePoint)
                .collect(Collectors.toList());
        plan.setFocusAreas(focusAreas);

        List<String> suggestions = new ArrayList<>();
        if (totalWrong > 20) {
            suggestions.add("错题较多，建议每天复习5-10道错题");
            suggestions.add("重点关注高频错题的知识点");
        } else if (totalWrong > 10) {
            suggestions.add("建议每天复习3-5道错题");
            suggestions.add("尝试总结错误原因，避免重复犯错");
        } else if (totalWrong > 0) {
            suggestions.add("错题较少，继续保持");
            suggestions.add("建议将错题彻底掌握后标记为已掌握");
        } else {
            suggestions.add("暂无错题，可以尝试挑战更难的题目");
        }

        if (!weakPoints.isEmpty()) {
            suggestions.add("优先复习: " + weakPoints.get(0).getKnowledgePoint());
        }

        plan.setDailySuggestions(suggestions);
        plan.setEstimatedDailyTime(Math.max(15, totalWrong * 3));

        return plan;
    }

    private double calculateRecentAccuracy(List<PracticeSubmission> submissions) {
        if (submissions.isEmpty()) return 100.0;
        
        long correctCount = submissions.stream()
                .filter(s -> "AC".equals(s.getStatus()))
                .count();
        
        return (double) correctCount / submissions.size() * 100;
    }

    /**
     * 根据指定条件生成专项练习卷
     */
    public List<Question> generatePracticePaper(ExamUserDetails actor, Long courseId,
                                                  String type, String difficulty,
                                                  String knowledgePoint, int count) {
        QueryWrapper<Question> qw = new QueryWrapper<>();
        qw.eq("deleted", 0);
        qw.eq("published", 1);

        if (courseId != null) {
            qw.eq("course_id", courseId);
        }
        if (type != null && !type.isBlank()) {
            qw.eq("type", com.example.backend.question.QuestionType.valueOf(type.toUpperCase()));
        }
        if (difficulty != null && !difficulty.isBlank()) {
            qw.eq("difficulty", com.example.backend.question.Difficulty.valueOf(difficulty.toUpperCase()));
        }
        if (knowledgePoint != null && !knowledgePoint.isBlank()) {
            qw.like("knowledge_points", knowledgePoint);
        }

        // 优先推荐学生未做过的题目
        List<PracticeSubmission> submissions = practiceSubmissionMapper.selectList(
                new QueryWrapper<PracticeSubmission>().eq("user_id", actor.getUserId())
        );
        Set<Long> doneIds = submissions.stream()
                .map(PracticeSubmission::getQuestionId)
                .collect(Collectors.toSet());

        if (!doneIds.isEmpty()) {
            qw.notIn("id", doneIds);
        }

        qw.orderByAsc("id");
        qw.last("LIMIT " + Math.min(count, 50));

        List<Question> questions = questionMapper.selectList(qw);

        // 如果未做过的题目不足，则补充已做过的题目
        if (questions.size() < count && !doneIds.isEmpty()) {
            QueryWrapper<Question> qw2 = new QueryWrapper<>();
            qw2.eq("deleted", 0);
            qw2.eq("published", 1);
            qw2.in("id", doneIds);
            if (courseId != null) qw2.eq("course_id", courseId);
            if (type != null && !type.isBlank()) qw2.eq("type", com.example.backend.question.QuestionType.valueOf(type.toUpperCase()));
            if (difficulty != null && !difficulty.isBlank()) qw2.eq("difficulty", com.example.backend.question.Difficulty.valueOf(difficulty.toUpperCase()));
            if (knowledgePoint != null && !knowledgePoint.isBlank()) qw2.like("knowledge_points", knowledgePoint);
            qw2.orderByDesc("id");
            qw2.last("LIMIT " + (count - questions.size()));
            questions.addAll(questionMapper.selectList(qw2));
        }

        return questions;
    }
}
