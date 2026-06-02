package com.example.backend.analytics;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.ClassStudent;
import com.example.backend.course.CourseTeacher;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamClass;
import com.example.backend.exam.ExamResult;
import com.example.backend.exam.ExamSubmission;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.homework.HomeworkSubmission;
import com.example.backend.mapper.*;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Question;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import com.example.backend.user.ExamUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class TeacherAnalyticsService {

    private final ExamMapper examMapper;
    private final ExamResultMapper examResultMapper;
    private final ExamSubmissionMapper examSubmissionMapper;
    private final ExamClassMapper examClassMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkResultMapper homeworkResultMapper;
    private final HomeworkSubmissionMapper homeworkSubmissionMapper;
    private final QuestionMapper questionMapper;
    private final ExamUserMapper userMapper;
    private final CourseTeacherMapper courseTeacherMapper;
    private final ClassStudentMapper classStudentMapper;
    private final WrongQuestionService wrongQuestionService;
    private final ObjectMapper objectMapper;

    public TeacherAnalyticsService(
            ExamMapper examMapper,
            ExamResultMapper examResultMapper,
            ExamSubmissionMapper examSubmissionMapper,
            ExamClassMapper examClassMapper,
            HomeworkMapper homeworkMapper,
            HomeworkResultMapper homeworkResultMapper,
            HomeworkSubmissionMapper homeworkSubmissionMapper,
            QuestionMapper questionMapper,
            ExamUserMapper userMapper,
            CourseTeacherMapper courseTeacherMapper,
            ClassStudentMapper classStudentMapper,
            WrongQuestionService wrongQuestionService,
            ObjectMapper objectMapper) {
        this.examMapper = examMapper;
        this.examResultMapper = examResultMapper;
        this.examSubmissionMapper = examSubmissionMapper;
        this.examClassMapper = examClassMapper;
        this.homeworkMapper = homeworkMapper;
        this.homeworkResultMapper = homeworkResultMapper;
        this.homeworkSubmissionMapper = homeworkSubmissionMapper;
        this.questionMapper = questionMapper;
        this.userMapper = userMapper;
        this.courseTeacherMapper = courseTeacherMapper;
        this.classStudentMapper = classStudentMapper;
        this.wrongQuestionService = wrongQuestionService;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> getExamStatistics(ExamUserDetails actor, Long examId, Long classId) {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!canManageExam(actor, exam)) {
            throw new IllegalStateException("无权查看该考试统计");
        }

        List<ExamResult> results = examResultMapper.selectList(
                new QueryWrapper<ExamResult>().eq("exam_id", examId));

        if (classId != null) {
            List<Long> studentIds = getStudentIdsInClass(classId);
            results = results.stream()
                    .filter(r -> studentIds.contains(r.getStudentId()))
                    .collect(Collectors.toList());
        }

        return calculateStatistics(results, exam.getTotalScore());
    }

    public Map<String, Object> getHomeworkStatistics(ExamUserDetails actor, Long homeworkId, Long classId) {
        assertTeacherOrAdmin(actor);
        Homework homework = homeworkMapper.selectById(homeworkId);
        if (homework == null || (homework.getDeleted() != null && homework.getDeleted() == 1)) {
            throw new IllegalArgumentException("作业不存在");
        }
        if (!canManageHomework(actor, homework)) {
            throw new IllegalStateException("无权查看该作业统计");
        }

        List<HomeworkResult> results = homeworkResultMapper.selectList(
                new QueryWrapper<HomeworkResult>().eq("homework_id", homeworkId));

        if (classId != null) {
            List<Long> studentIds = getStudentIdsInClass(classId);
            results = results.stream()
                    .filter(r -> studentIds.contains(r.getStudentId()))
                    .collect(Collectors.toList());
        }

        List<ExamResult> examResults = results.stream().map(hr -> {
            ExamResult er = new ExamResult();
            er.setTotalScore(hr.getTotalScore());
            er.setManualScore(hr.getManualScore());
            er.setStudentId(hr.getStudentId());
            return er;
        }).collect(Collectors.toList());

        return calculateStatistics(examResults, homework.getTotalScore());
    }

    private Map<String, Object> calculateStatistics(List<ExamResult> results, int totalScore) {
        Map<String, Object> data = new HashMap<>();

        if (results.isEmpty()) {
            data.put("count", 0);
            data.put("average", 0);
            data.put("max", 0);
            data.put("min", 0);
            data.put("passRate", 0);
            data.put("excellentRate", 0);
            data.put("distribution", createEmptyDistribution());
            data.put("students", Collections.emptyList());
            return data;
        }

        List<Integer> scores = results.stream()
                .map(r -> r.getTotalScore() != null ? r.getTotalScore() : 0)
                .collect(Collectors.toList());

        double average = scores.stream().mapToInt(Integer::intValue).average().orElse(0);
        int max = scores.stream().mapToInt(Integer::intValue).max().orElse(0);
        int min = scores.stream().mapToInt(Integer::intValue).min().orElse(0);

        int passCount = (int) scores.stream().filter(s -> s >= totalScore * 0.6).count();
        int excellentCount = (int) scores.stream().filter(s -> s >= totalScore * 0.9).count();

        double passRate = (double) passCount / scores.size() * 100;
        double excellentRate = (double) excellentCount / scores.size() * 100;

        Map<String, Integer> distribution = new LinkedHashMap<>();
        distribution.put("0-59", 0);
        distribution.put("60-69", 0);
        distribution.put("70-79", 0);
        distribution.put("80-89", 0);
        distribution.put("90-100", 0);

        for (int score : scores) {
            double percent = (double) score / totalScore * 100;
            if (percent < 60) distribution.merge("0-59", 1, Integer::sum);
            else if (percent < 70) distribution.merge("60-69", 1, Integer::sum);
            else if (percent < 80) distribution.merge("70-79", 1, Integer::sum);
            else if (percent < 90) distribution.merge("80-89", 1, Integer::sum);
            else distribution.merge("90-100", 1, Integer::sum);
        }

        List<Long> studentIds = results.stream()
                .map(ExamResult::getStudentId)
                .distinct()
                .collect(Collectors.toList());
        
        Map<Long, ExamUser> userMap = new HashMap<>();
        if (!studentIds.isEmpty()) {
            List<ExamUser> users = userMapper.selectBatchIds(studentIds);
            userMap = users.stream().collect(Collectors.toMap(ExamUser::getId, u -> u));
        }

        List<Map<String, Object>> students = new ArrayList<>();
        for (ExamResult r : results) {
            Map<String, Object> student = new HashMap<>();
            student.put("studentId", r.getStudentId());
            student.put("score", r.getTotalScore() != null ? r.getTotalScore() : 0);
            
            ExamUser user = userMap.get(r.getStudentId());
            student.put("username", user != null ? user.getUsername() : "未知");
            student.put("realName", user != null ? user.getRealName() : "未知");
            students.add(student);
        }
        students.sort((a, b) -> Integer.compare((Integer) b.get("score"), (Integer) a.get("score")));

        data.put("count", results.size());
        data.put("average", Math.round(average * 10.0) / 10.0);
        data.put("max", max);
        data.put("min", min);
        data.put("passRate", Math.round(passRate * 10.0) / 10.0);
        data.put("excellentRate", Math.round(excellentRate * 10.0) / 10.0);
        data.put("distribution", distribution);
        data.put("students", students);

        return data;
    }

    public List<Map<String, Object>> getQuestionCorrectRate(ExamUserDetails actor, Long examId, Long classId) {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!canManageExam(actor, exam)) {
            throw new IllegalStateException("无权查看");
        }

        List<ExamSubmission> submissions = examSubmissionMapper.selectList(
                new QueryWrapper<ExamSubmission>().eq("exam_id", examId));

        if (classId != null) {
            List<Long> studentIds = getStudentIdsInClass(classId);
            submissions = submissions.stream()
                    .filter(s -> studentIds.contains(s.getStudentId()))
                    .collect(Collectors.toList());
        }

        Map<Long, List<ExamSubmission>> byQuestion = submissions.stream()
                .collect(Collectors.groupingBy(ExamSubmission::getQuestionId));

        List<Long> questionIds = new ArrayList<>(byQuestion.keySet());
        Map<Long, Question> questionMap = new HashMap<>();
        if (!questionIds.isEmpty()) {
            List<Question> questions = questionMapper.selectBatchIds(questionIds);
            questionMap = questions.stream().collect(Collectors.toMap(Question::getId, q -> q));
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<Long, List<ExamSubmission>> entry : byQuestion.entrySet()) {
            Long questionId = entry.getKey();
            List<ExamSubmission> questionSubmissions = entry.getValue();

            Question question = questionMap.get(questionId);
            if (question == null) continue;

            int total = questionSubmissions.size();
            int correct = (int) questionSubmissions.stream()
                    .filter(s -> "AC".equals(s.getStatus()) || (s.getScore() != null && s.getScore() > 0))
                    .count();
            double rate = total > 0 ? (double) correct / total * 100 : 0;

            Map<String, Object> item = new HashMap<>();
            item.put("questionId", questionId);
            item.put("title", question.getTitle());
            item.put("type", question.getType().name());
            item.put("total", total);
            item.put("correct", correct);
            item.put("rate", Math.round(rate * 10.0) / 10.0);
            result.add(item);
        }

        result.sort((a, b) -> Double.compare((Double) a.get("rate"), (Double) b.get("rate")));
        return result;
    }

    public List<Map<String, Object>> getHighFrequencyWrongQuestions(ExamUserDetails actor, int limit) {
        assertTeacherOrAdmin(actor);

        List<WrongQuestion> allWrong;
        if (isAdmin(actor)) {
            allWrong = wrongQuestionService.getAllWrongQuestions();
        } else {
            List<Long> managedCourseIds = courseTeacherMapper.selectList(
                    new QueryWrapper<CourseTeacher>().eq("teacher_id", actor.getUserId())
            ).stream().map(CourseTeacher::getCourseId).toList();
            
            if (managedCourseIds.isEmpty()) {
                return List.of();
            }
            
            List<Question> managedQuestions = questionMapper.selectList(
                    new QueryWrapper<Question>().in("course_id", managedCourseIds)
            );
            Set<Long> managedQuestionIds = managedQuestions.stream()
                    .map(Question::getId)
                    .collect(Collectors.toSet());
            
            allWrong = wrongQuestionService.getAllWrongQuestions().stream()
                    .filter(wq -> managedQuestionIds.contains(wq.getQuestionId()))
                    .toList();
        }

        Map<Long, Integer> countByQuestion = new HashMap<>();
        for (WrongQuestion wq : allWrong) {
            countByQuestion.merge(wq.getQuestionId(), 1, Integer::sum);
        }

        List<Long> questionIds = new ArrayList<>(countByQuestion.keySet());
        Map<Long, Question> questionMap = new HashMap<>();
        if (!questionIds.isEmpty()) {
            List<Question> questions = questionMapper.selectBatchIds(questionIds);
            questionMap = questions.stream().collect(Collectors.toMap(Question::getId, q -> q));
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : countByQuestion.entrySet()) {
            Long questionId = entry.getKey();
            int count = entry.getValue();

            Question question = questionMap.get(questionId);
            if (question == null) continue;

            Map<String, Object> item = new HashMap<>();
            item.put("questionId", questionId);
            item.put("title", question.getTitle());
            item.put("type", question.getType().name());
            item.put("difficulty", question.getDifficulty() != null ? question.getDifficulty().name() : "MEDIUM");
            item.put("wrongCount", count);
            result.add(item);
        }

        result.sort((a, b) -> Integer.compare((Integer) b.get("wrongCount"), (Integer) a.get("wrongCount")));
        if (limit > 0 && result.size() > limit) {
            result = result.subList(0, limit);
        }

        return result;
    }

    public List<Map<String, Object>> getKnowledgePointMastery(ExamUserDetails actor, Long examId, Long classId) {
        assertTeacherOrAdmin(actor);
        Exam exam = examMapper.selectById(examId);
        if (exam == null) {
            throw new IllegalArgumentException("考试不存在");
        }
        if (!canManageExam(actor, exam)) {
            throw new IllegalStateException("无权查看");
        }

        List<ExamSubmission> submissions = examSubmissionMapper.selectList(
                new QueryWrapper<ExamSubmission>().eq("exam_id", examId));

        if (classId != null) {
            List<Long> studentIds = getStudentIdsInClass(classId);
            submissions = submissions.stream()
                    .filter(s -> studentIds.contains(s.getStudentId()))
                    .collect(Collectors.toList());
        }

        Map<Long, Question> questionMap = new HashMap<>();
        Map<Long, List<ExamSubmission>> byQuestion = submissions.stream()
                .collect(Collectors.groupingBy(ExamSubmission::getQuestionId));

        List<Long> questionIds = new ArrayList<>(byQuestion.keySet());
        if (!questionIds.isEmpty()) {
            List<Question> questions = questionMapper.selectBatchIds(questionIds);
            questionMap = questions.stream().collect(Collectors.toMap(Question::getId, q -> q));
        }

        Map<String, Map<String, Integer>> kpStats = new HashMap<>();

        for (Map.Entry<Long, List<ExamSubmission>> entry : byQuestion.entrySet()) {
            Long questionId = entry.getKey();
            List<ExamSubmission> questionSubmissions = entry.getValue();

            Question question = questionMap.get(questionId);
            if (question == null || question.getKnowledgePoints() == null) continue;

            Set<Long> correctStudentIds = questionSubmissions.stream()
                    .filter(s -> "AC".equals(s.getStatus()) || (s.getScore() != null && s.getScore() > 0))
                    .map(ExamSubmission::getStudentId)
                    .collect(Collectors.toSet());
            
            Set<Long> allStudentIds = questionSubmissions.stream()
                    .map(ExamSubmission::getStudentId)
                    .collect(Collectors.toSet());

            String[] kps = question.getKnowledgePoints().split(",");
            for (String kp : kps) {
                kp = kp.trim();
                if (kp.isBlank()) continue;

                kpStats.putIfAbsent(kp, new HashMap<>());
                Map<String, Integer> stats = kpStats.get(kp);
                stats.put("total", stats.getOrDefault("total", 0) + allStudentIds.size());
                stats.put("correct", stats.getOrDefault("correct", 0) + correctStudentIds.size());
            }
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, Map<String, Integer>> entry : kpStats.entrySet()) {
            String kp = entry.getKey();
            Map<String, Integer> stats = entry.getValue();

            int total = stats.getOrDefault("total", 0);
            int correct = stats.getOrDefault("correct", 0);
            double rate = total > 0 ? (double) correct / total * 100 : 0;

            Map<String, Object> item = new HashMap<>();
            item.put("name", kp);
            item.put("total", total);
            item.put("correct", correct);
            item.put("masteryRate", Math.round(rate * 10.0) / 10.0);
            result.add(item);
        }

        result.sort((a, b) -> Double.compare((Double) a.get("masteryRate"), (Double) b.get("masteryRate")));
        return result;
    }

    public Map<String, Object> getTeacherOverview(ExamUserDetails actor) {
        assertTeacherOrAdmin(actor);

        Map<String, Object> data = new HashMap<>();

        QueryWrapper<Exam> examQw = new QueryWrapper<>();
        if (!isAdmin(actor)) {
            examQw.eq("created_by", actor.getUserId());
        }
        examQw.eq("deleted", 0);
        Long totalExams = examMapper.selectCount(examQw);
        data.put("totalExams", totalExams != null ? totalExams.intValue() : 0);

        QueryWrapper<Homework> hwQw = new QueryWrapper<>();
        if (!isAdmin(actor)) {
            hwQw.eq("created_by", actor.getUserId());
        }
        hwQw.eq("deleted", 0);
        Long totalHomeworks = homeworkMapper.selectCount(hwQw);
        data.put("totalHomeworks", totalHomeworks != null ? totalHomeworks.intValue() : 0);

        QueryWrapper<Exam> publishedExamQw = new QueryWrapper<>();
        if (!isAdmin(actor)) {
            publishedExamQw.eq("created_by", actor.getUserId());
        }
        publishedExamQw.eq("deleted", 0);
        publishedExamQw.eq("published", 1);
        Long publishedExams = examMapper.selectCount(publishedExamQw);
        data.put("publishedExams", publishedExams != null ? publishedExams.intValue() : 0);

        QueryWrapper<ExamResult> resultQw = new QueryWrapper<>();
        if (!isAdmin(actor)) {
            List<Long> examIds = examMapper.selectList(
                    new QueryWrapper<Exam>().eq("created_by", actor.getUserId()).select("id"))
                    .stream().map(Exam::getId).collect(Collectors.toList());
            if (examIds.isEmpty()) {
                resultQw.eq("1", "0");
            } else {
                resultQw.in("exam_id", examIds);
            }
        }
        Long totalSubmissions = examResultMapper.selectCount(resultQw);
        data.put("totalSubmissions", totalSubmissions != null ? totalSubmissions.intValue() : 0);

        return data;
    }

    private List<Long> getStudentIdsInClass(Long classId) {
        List<ClassStudent> classStudents = classStudentMapper.selectList(
                new QueryWrapper<ClassStudent>().eq("class_id", classId));
        return classStudents.stream()
                .map(ClassStudent::getStudentId)
                .collect(Collectors.toList());
    }

    private Map<String, Integer> createEmptyDistribution() {
        Map<String, Integer> distribution = new LinkedHashMap<>();
        distribution.put("0-59", 0);
        distribution.put("60-69", 0);
        distribution.put("70-79", 0);
        distribution.put("80-89", 0);
        distribution.put("90-100", 0);
        return distribution;
    }

    private void assertTeacherOrAdmin(ExamUserDetails actor) {
        if (actor.getRole() != Role.TEACHER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new IllegalStateException("无权限");
        }
    }

    private boolean isAdmin(ExamUserDetails actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }

    private boolean canManageExam(ExamUserDetails actor, Exam exam) {
        if (isAdmin(actor)) {
            return true;
        }
        if (actor.getUserId().equals(exam.getCreatedBy())) {
            return true;
        }
        List<ExamClass> examClasses = examClassMapper.selectList(
                new QueryWrapper<ExamClass>().eq("exam_id", exam.getId())
        );
        if (examClasses.isEmpty()) {
            return false;
        }
        List<Long> classIds = examClasses.stream().map(ExamClass::getClassId).toList();
        long count = courseTeacherMapper.selectCount(
                new QueryWrapper<CourseTeacher>()
                        .eq("teacher_id", actor.getUserId())
                        .in("class_id", classIds)
        );
        return count > 0;
    }

    private boolean canManageHomework(ExamUserDetails actor, Homework homework) {
        if (isAdmin(actor)) {
            return true;
        }
        if (actor.getUserId().equals(homework.getCreatedBy())) {
            return true;
        }
        if (homework.getCourseId() == null) {
            return false;
        }
        long count = courseTeacherMapper.selectCount(
                new QueryWrapper<CourseTeacher>()
                        .eq("teacher_id", actor.getUserId())
                        .eq("course_id", homework.getCourseId())
        );
        return count > 0;
    }
}
