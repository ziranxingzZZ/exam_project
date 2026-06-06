package com.example.backend.practice;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.PageResult;
import com.example.backend.mapper.QuestionMapper;
import com.example.backend.mapper.WrongQuestionMapper;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class WrongQuestionService {
    private final WrongQuestionMapper wrongQuestionMapper;
    private final QuestionMapper questionMapper;

    public WrongQuestionService(WrongQuestionMapper wrongQuestionMapper, QuestionMapper questionMapper) {
        this.wrongQuestionMapper = wrongQuestionMapper;
        this.questionMapper = questionMapper;
    }

    public void recordWrongAnswer(Long userId, Long questionId) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId)
          .eq("question_id", questionId);
        
        WrongQuestion wrongQuestion = wrongQuestionMapper.selectOne(qw);
        
        LocalDateTime now = LocalDateTime.now();
        
        if (wrongQuestion == null) {
            wrongQuestion = new WrongQuestion();
            wrongQuestion.setUserId(userId);
            wrongQuestion.setQuestionId(questionId);
            wrongQuestion.setWrongCount(1);
            wrongQuestion.setFirstWrongAt(now);
            wrongQuestion.setLastWrongAt(now);
            wrongQuestionMapper.insert(wrongQuestion);
        } else {
            wrongQuestion.setWrongCount(wrongQuestion.getWrongCount() + 1);
            wrongQuestion.setLastWrongAt(now);
            wrongQuestion.setMasteredAt(null);
            wrongQuestionMapper.updateById(wrongQuestion);
        }
    }

    public void markAsMastered(Long userId, Long questionId) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId)
          .eq("question_id", questionId);
        
        WrongQuestion wrongQuestion = wrongQuestionMapper.selectOne(qw);
        if (wrongQuestion != null) {
            wrongQuestion.setMasteredAt(LocalDateTime.now());
            wrongQuestionMapper.updateById(wrongQuestion);
        }
    }

    public void updateNote(Long userId, Long questionId, String note) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId)
          .eq("question_id", questionId);
        
        WrongQuestion wrongQuestion = wrongQuestionMapper.selectOne(qw);
        if (wrongQuestion != null) {
            wrongQuestion.setNote(note);
            wrongQuestionMapper.updateById(wrongQuestion);
        }
    }

    public void removeFromWrongBook(Long userId, Long questionId) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId)
          .eq("question_id", questionId);
        wrongQuestionMapper.delete(qw);
    }

    public List<WrongQuestion> getWrongQuestions(Long userId, boolean includeMastered) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId);
        if (!includeMastered) {
            qw.isNull("mastered_at");
        }
        qw.orderByDesc("last_wrong_at");
        return wrongQuestionMapper.selectList(qw);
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

    public List<Question> getWrongQuestionDetails(Long userId, boolean includeMastered) {
        List<WrongQuestion> wrongQuestions = getWrongQuestions(userId, includeMastered);
        Set<Long> questionIds = wrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());
        
        Map<Long, Question> questionMap = batchGetValidQuestions(questionIds);
        
        List<Question> result = new ArrayList<>();
        for (WrongQuestion wq : wrongQuestions) {
            Question question = questionMap.get(wq.getQuestionId());
            if (question != null) {
                result.add(question);
            }
        }
        return result;
    }

    public PageResult<Question> getWrongQuestionDetailsPaged(Long userId, boolean includeMastered, long page, long size) {
        QueryWrapper<WrongQuestion> wqQw = new QueryWrapper<WrongQuestion>()
                .eq("user_id", userId)
                .orderByDesc("last_wrong_at");
        if (!includeMastered) {
            wqQw.isNull("mastered_at");
        }
        
        List<WrongQuestion> allWrongQuestions = wrongQuestionMapper.selectList(wqQw);
        
        Set<Long> questionIds = allWrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());
        
        Map<Long, Question> validQuestionMap = batchGetValidQuestions(questionIds);
        
        List<Long> validWrongQuestionIds = allWrongQuestions.stream()
                .filter(wq -> validQuestionMap.containsKey(wq.getQuestionId()))
                .map(WrongQuestion::getId)
                .collect(Collectors.toList());
        
        long total = validWrongQuestionIds.size();
        
        long fromIndex = (page - 1) * size;
        long toIndex = Math.min(fromIndex + size, total);
        
        List<Long> pagedWrongQuestionIds = new ArrayList<>();
        if (fromIndex < total) {
            pagedWrongQuestionIds = validWrongQuestionIds.subList((int) fromIndex, (int) toIndex);
        }
        
        Map<Long, WrongQuestion> wrongQuestionMap = allWrongQuestions.stream()
                .collect(Collectors.toMap(WrongQuestion::getId, wq -> wq));
        
        List<Question> questions = new ArrayList<>();
        for (Long id : pagedWrongQuestionIds) {
            WrongQuestion wq = wrongQuestionMap.get(id);
            if (wq != null) {
                Question question = validQuestionMap.get(wq.getQuestionId());
                if (question != null) {
                    questions.add(question);
                }
            }
        }
        
        return PageResult.ok(questions, total, page, size);
    }

    public WrongQuestion getWrongQuestion(Long userId, Long questionId) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId)
          .eq("question_id", questionId);
        return wrongQuestionMapper.selectOne(qw);
    }

    public int countWrongQuestions(Long userId, boolean includeMastered) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId);
        if (!includeMastered) {
            qw.isNull("mastered_at");
        }
        
        List<WrongQuestion> wrongQuestions = wrongQuestionMapper.selectList(qw);
        
        Set<Long> questionIds = wrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());
        
        Map<Long, Question> validQuestionMap = batchGetValidQuestions(questionIds);
        
        return (int) wrongQuestions.stream()
                .filter(wq -> validQuestionMap.containsKey(wq.getQuestionId()))
                .count();
    }

    public List<WrongQuestion> getAllWrongQuestions() {
        return wrongQuestionMapper.selectList(new QueryWrapper<>());
    }

    public List<Question> getWrongQuestionsByFilters(Long userId, String difficulty, String type, boolean includeMastered,
                                                      Long courseId, String knowledgePoint, String startTime, String endTime) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId);
        if (!includeMastered) {
            qw.isNull("mastered_at");
        }
        if (startTime != null && !startTime.isBlank()) {
            qw.ge("last_wrong_at", startTime);
        }
        if (endTime != null && !endTime.isBlank()) {
            qw.le("last_wrong_at", endTime);
        }
        qw.orderByDesc("last_wrong_at");
        
        List<WrongQuestion> wrongQuestions = wrongQuestionMapper.selectList(qw);
        
        Set<Long> questionIds = wrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());
        
        Map<Long, Question> questionMap = batchGetValidQuestions(questionIds);
        
        Set<String> difficultySet = null;
        if (difficulty != null && !difficulty.isBlank()) {
            difficultySet = Set.of(difficulty.toUpperCase().split(","));
        }
        
        Set<String> typeSet = null;
        if (type != null && !type.isBlank()) {
            typeSet = Set.of(type.toUpperCase().split(","));
        }
        
        List<Question> questions = new ArrayList<>();
        for (WrongQuestion wq : wrongQuestions) {
            Question question = questionMap.get(wq.getQuestionId());
            if (question == null) continue;
            
            boolean matchDifficulty = (difficultySet == null || difficultySet.isEmpty()) 
                || (question.getDifficulty() != null && difficultySet.contains(question.getDifficulty().name()));
            boolean matchType = (typeSet == null || typeSet.isEmpty())
                || (question.getType() != null && typeSet.contains(question.getType().name()));
            
            boolean matchCourse = courseId == null
                || (question.getCourseId() != null && question.getCourseId().equals(courseId));
            boolean matchKnowledge = knowledgePoint == null || knowledgePoint.isBlank()
                || (question.getKnowledgePoints() != null && question.getKnowledgePoints().toLowerCase().contains(knowledgePoint.toLowerCase()));
            
            if (matchDifficulty && matchType && matchCourse && matchKnowledge) {
                questions.add(question);
            }
        }
        
        return questions;
    }

    public void toggleStar(Long userId, Long questionId) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId).eq("question_id", questionId);
        WrongQuestion wq = wrongQuestionMapper.selectOne(qw);
        if (wq != null) {
            wq.setStarred(Integer.valueOf(1).equals(wq.getStarred()) ? 0 : 1);
            wrongQuestionMapper.updateById(wq);
        }
    }

    public List<WrongQuestion> getStarredWrongQuestions(Long userId) {
        QueryWrapper<WrongQuestion> qw = new QueryWrapper<>();
        qw.eq("user_id", userId).eq("starred", 1).orderByDesc("last_wrong_at");
        return wrongQuestionMapper.selectList(qw);
    }

    public Map<String, Integer> getWrongCountByKnowledgePoint(Long userId, boolean includeMastered) {
        List<WrongQuestion> wrongQuestions = getWrongQuestions(userId, includeMastered);
        
        Set<Long> questionIds = wrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());
        
        Map<Long, Question> questionMap = batchGetValidQuestions(questionIds);
        
        Map<String, Integer> countByKnowledgePoint = new HashMap<>();
        
        for (WrongQuestion wq : wrongQuestions) {
            Question question = questionMap.get(wq.getQuestionId());
            if (question == null || question.getKnowledgePoints() == null) continue;
            
            String[] kps = question.getKnowledgePoints().split(",");
            for (String kp : kps) {
                String trimmed = kp.trim();
                if (!trimmed.isEmpty()) {
                    countByKnowledgePoint.merge(trimmed, 1, Integer::sum);
                }
            }
        }
        
        return countByKnowledgePoint;
    }

    public List<Map<String, Object>> getKnowledgePointAnalysis(Long userId, boolean includeMastered) {
        Map<String, Integer> wrongCountByKp = getWrongCountByKnowledgePoint(userId, includeMastered);
        
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : wrongCountByKp.entrySet()) {
            Map<String, Object> item = new HashMap<>();
            item.put("knowledgePoint", entry.getKey());
            item.put("wrongCount", entry.getValue());
            item.put("priority", calculateReviewPriority(entry.getValue()));
            result.add(item);
        }
        
        result.sort((a, b) -> Integer.compare((Integer) b.get("priority"), (Integer) a.get("priority")));
        return result;
    }

    public int calculateReviewPriority(int wrongCount) {
        if (wrongCount >= 5) return 5;
        if (wrongCount >= 4) return 4;
        if (wrongCount >= 3) return 3;
        if (wrongCount >= 2) return 2;
        return 1;
    }

    public List<Map<String, Object>> getReviewPlan(Long userId, int limit) {
        List<WrongQuestion> wrongQuestions = getWrongQuestions(userId, false);
        
        Set<Long> questionIds = wrongQuestions.stream()
                .map(WrongQuestion::getQuestionId)
                .collect(Collectors.toSet());
        
        Map<Long, Question> questionMap = batchGetValidQuestions(questionIds);
        
        List<Map<String, Object>> result = new ArrayList<>();
        for (WrongQuestion wq : wrongQuestions) {
            Question question = questionMap.get(wq.getQuestionId());
            if (question == null) continue;
            
            LocalDateTime lastWrong = wq.getLastWrongAt();
            if (lastWrong == null) continue;
            
            long daysSinceWrong = java.time.Duration.between(lastWrong, LocalDateTime.now()).toDays();
            int wrongCount = wq.getWrongCount() != null ? wq.getWrongCount() : 1;
            
            boolean shouldReview = daysSinceWrong >= 1 && daysSinceWrong <= getReviewInterval(wrongCount);
            
            if (shouldReview) {
                Map<String, Object> item = new HashMap<>();
                item.put("question", question);
                item.put("wrongCount", wrongCount);
                item.put("daysSinceWrong", daysSinceWrong);
                item.put("priority", calculateReviewPriority(wrongCount));
                item.put("reviewInterval", getReviewInterval(wrongCount));
                result.add(item);
            }
        }
        
        result.sort((a, b) -> Integer.compare((Integer) b.get("priority"), (Integer) a.get("priority")));
        
        if (result.size() > limit) {
            result = result.subList(0, limit);
        }
        
        return result;
    }

    public List<Question> applyScopeFilter(Long userId, List<Question> questions, String scope) {
        if (scope == null || scope.isBlank() || "all".equalsIgnoreCase(scope)) {
            return questions;
        }

        Set<Long> questionIds = questions.stream().map(Question::getId).collect(Collectors.toSet());
        if (questionIds.isEmpty()) {
            return questions;
        }

        List<WrongQuestion> wrongQuestions = wrongQuestionMapper.selectList(
                new QueryWrapper<WrongQuestion>()
                        .eq("user_id", userId)
                        .in("question_id", questionIds)
        );
        Map<Long, WrongQuestion> wqMap = wrongQuestions.stream()
                .collect(Collectors.toMap(WrongQuestion::getQuestionId, wq -> wq));

        return questions.stream().filter(q -> {
            WrongQuestion wq = wqMap.get(q.getId());
            if (wq == null) return true;

            switch (scope.toLowerCase()) {
                case "recent":
                    return wq.getLastWrongAt() != null
                            && wq.getLastWrongAt().isAfter(LocalDateTime.now().minusDays(7));
                case "frequent":
                    return wq.getWrongCount() != null && wq.getWrongCount() >= 3;
                default:
                    return true;
            }
        }).collect(Collectors.toList());
    }

    private int getReviewInterval(int wrongCount) {
        if (wrongCount >= 5) return 1;
        if (wrongCount >= 4) return 2;
        if (wrongCount >= 3) return 3;
        if (wrongCount >= 2) return 5;
        return 7;
    }
}
