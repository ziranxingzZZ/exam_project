package com.example.backend.analytics;

import com.example.backend.BaseServiceTest;
import com.example.backend.course.ClassStudent;
import com.example.backend.course.CourseTeacher;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamClass;
import com.example.backend.exam.ExamResult;
import com.example.backend.exam.ExamSubmission;
import com.example.backend.homework.Homework;
import com.example.backend.homework.HomeworkResult;
import com.example.backend.mapper.*;
import com.example.backend.practice.WrongQuestion;
import com.example.backend.practice.WrongQuestionService;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TeacherAnalyticsServiceTest extends BaseServiceTest {

    @Mock
    private ExamMapper examMapper;

    @Mock
    private ExamResultMapper examResultMapper;

    @Mock
    private ExamSubmissionMapper examSubmissionMapper;

    @Mock
    private ExamClassMapper examClassMapper;

    @Mock
    private HomeworkMapper homeworkMapper;

    @Mock
    private HomeworkResultMapper homeworkResultMapper;

    @Mock
    private HomeworkSubmissionMapper homeworkSubmissionMapper;

    @Mock
    private QuestionMapper questionMapper;

    @Mock
    private ExamUserMapper userMapper;

    @Mock
    private CourseTeacherMapper courseTeacherMapper;

    @Mock
    private ClassStudentMapper classStudentMapper;

    @Mock
    private WrongQuestionService wrongQuestionService;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private TeacherAnalyticsService teacherAnalyticsService;

    // ---- 辅助方法 ----

    private ExamUserDetails buildAdmin() {
        return new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
    }

    private ExamUserDetails buildTeacher(Long id) {
        return new ExamUserDetails(id, "teacher" + id, "hash", Role.TEACHER, 1, null, List.of());
    }

    private ExamUserDetails buildStudent(Long id) {
        return new ExamUserDetails(id, "student" + id, "hash", Role.STUDENT, 1, null, List.of());
    }

    private Exam buildExam(Long id, String name, Integer totalScore, Long createdBy) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName(name);
        exam.setTotalScore(totalScore);
        exam.setCreatedBy(createdBy);
        exam.setDeleted(0);
        exam.setPublished(1);
        return exam;
    }

    private Homework buildHomework(Long id, String name, Integer totalScore, Long courseId, Long createdBy) {
        Homework hw = new Homework();
        hw.setId(id);
        hw.setName(name);
        hw.setTotalScore(totalScore);
        hw.setCourseId(courseId);
        hw.setCreatedBy(createdBy);
        hw.setDeleted(0);
        return hw;
    }

    private ExamResult buildExamResult(Long examId, Long studentId, Integer totalScore) {
        ExamResult er = new ExamResult();
        er.setExamId(examId);
        er.setStudentId(studentId);
        er.setTotalScore(totalScore);
        return er;
    }

    private HomeworkResult buildHomeworkResult(Long homeworkId, Long studentId, Integer totalScore) {
        HomeworkResult hr = new HomeworkResult();
        hr.setHomeworkId(homeworkId);
        hr.setStudentId(studentId);
        hr.setTotalScore(totalScore);
        return hr;
    }

    private ExamSubmission buildExamSubmission(Long examId, Long studentId, Long questionId, String status, Integer score) {
        ExamSubmission es = new ExamSubmission();
        es.setExamId(examId);
        es.setStudentId(studentId);
        es.setQuestionId(questionId);
        es.setStatus(status);
        es.setScore(score);
        return es;
    }

    private Question buildQuestion(Long id, String title, QuestionType type, Difficulty difficulty, String knowledgePoints) {
        Question q = new Question();
        q.setId(id);
        q.setTitle(title);
        q.setType(type);
        q.setDifficulty(difficulty);
        q.setKnowledgePoints(knowledgePoints);
        return q;
    }

    private WrongQuestion buildWrongQuestion(Long id, Long questionId) {
        WrongQuestion wq = new WrongQuestion();
        wq.setId(id);
        wq.setQuestionId(questionId);
        return wq;
    }

    private ExamUser buildExamUser(Long id, String username, String realName) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setRealName(realName);
        return user;
    }

    private ClassStudent buildClassStudent(Long classId, Long studentId) {
        ClassStudent cs = new ClassStudent();
        cs.setClassId(classId);
        cs.setStudentId(studentId);
        return cs;
    }

    private ExamClass buildExamClass(Long examId, Long classId) {
        ExamClass ec = new ExamClass();
        ec.setExamId(examId);
        ec.setClassId(classId);
        return ec;
    }

    private CourseTeacher buildCourseTeacher(Long courseId, Long teacherId) {
        CourseTeacher ct = new CourseTeacher();
        ct.setCourseId(courseId);
        ct.setTeacherId(teacherId);
        return ct;
    }

    // ---- 权限校验 ----

    @Nested
    @DisplayName("权限校验")
    class PermissionTests {

        @Test
        @DisplayName("学生角色应抛出无权限异常")
        void shouldThrowForStudent() {
            ExamUserDetails student = buildStudent(10L);
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherAnalyticsService.getExamStatistics(student, 1L, null));
            assertEquals("无权限", ex.getMessage());
        }

        @Test
        @DisplayName("教师角色应通过权限校验")
        void shouldPassForTeacher() {
            ExamUserDetails teacher = buildTeacher(2L);
            Exam exam = buildExam(1L, "考试1", 100, 2L);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any())).thenReturn(List.of());

            Map<String, Object> result = teacherAnalyticsService.getExamStatistics(teacher, 1L, null);
            assertNotNull(result);
        }

        @Test
        @DisplayName("管理员角色应通过权限校验")
        void shouldPassForAdmin() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 99L);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any())).thenReturn(List.of());

            Map<String, Object> result = teacherAnalyticsService.getExamStatistics(admin, 1L, null);
            assertNotNull(result);
        }
    }

    // ---- 考试统计 ----

    @Nested
    @DisplayName("getExamStatistics() - 考试统计")
    class ExamStatisticsTests {

        @Test
        @DisplayName("考试不存在时应抛出异常")
        void shouldThrowWhenExamNotFound() {
            ExamUserDetails admin = buildAdmin();
            when(examMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> teacherAnalyticsService.getExamStatistics(admin, 999L, null));
            assertEquals("考试不存在", ex.getMessage());
        }

        @Test
        @DisplayName("无权管理考试时应抛出异常")
        void shouldThrowWhenCannotManageExam() {
            ExamUserDetails teacher = buildTeacher(2L);
            Exam exam = buildExam(1L, "考试1", 100, 99L);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examClassMapper.selectList(any())).thenReturn(List.of());

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherAnalyticsService.getExamStatistics(teacher, 1L, null));
            assertEquals("无权查看该考试统计", ex.getMessage());
        }

        @Test
        @DisplayName("无成绩数据时应返回空统计")
        void shouldReturnEmptyStatsWhenNoResults() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any())).thenReturn(List.of());

            Map<String, Object> data = teacherAnalyticsService.getExamStatistics(admin, 1L, null);

            assertEquals(0, data.get("count"));
            assertEquals(0, data.get("average"));
            assertEquals(0, data.get("max"));
            assertEquals(0, data.get("min"));
            assertEquals(0, data.get("passRate"));
            assertEquals(0, data.get("excellentRate"));
            assertTrue(((Map<?, ?>) data.get("distribution")).isEmpty() == false);
            assertTrue(((List<?>) data.get("students")).isEmpty());
        }

        @Test
        @DisplayName("应正确计算考试统计数据")
        void shouldCalculateExamStatistics() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamResult er1 = buildExamResult(1L, 10L, 90);
            ExamResult er2 = buildExamResult(1L, 20L, 50);
            ExamResult er3 = buildExamResult(1L, 30L, 70);
            when(examResultMapper.selectList(any())).thenReturn(List.of(er1, er2, er3));

            ExamUser u1 = buildExamUser(10L, "stu1", "学生1");
            ExamUser u2 = buildExamUser(20L, "stu2", "学生2");
            ExamUser u3 = buildExamUser(30L, "stu3", "学生3");
            when(userMapper.selectBatchIds(any())).thenReturn(List.of(u1, u2, u3));

            Map<String, Object> data = teacherAnalyticsService.getExamStatistics(admin, 1L, null);

            assertEquals(3, data.get("count"));
            assertEquals(70.0, data.get("average")); // (90+50+70)/3
            assertEquals(90, data.get("max"));
            assertEquals(50, data.get("min"));
            // 及格(>=60): 90,70 => 2/3*100 = 66.7
            assertEquals(66.7, data.get("passRate"));
            // 优秀(>=90): 90 => 1/3*100 = 33.3
            assertEquals(33.3, data.get("excellentRate"));

            Map<?, ?> dist = (Map<?, ?>) data.get("distribution");
            assertEquals(1, dist.get("0-59"));   // 50分 => 50%
            assertEquals(0, dist.get("60-69"));
            assertEquals(1, dist.get("70-79"));  // 70分 => 70%
            assertEquals(0, dist.get("80-89"));
            assertEquals(1, dist.get("90-100")); // 90分 => 90%

            List<?> students = (List<?>) data.get("students");
            assertEquals(3, students.size());
            // 按分数降序排列
            Map<?, ?> first = (Map<?, ?>) students.get(0);
            assertEquals(90, first.get("score"));
        }

        @Test
        @DisplayName("按班级筛选时应只统计该班级学生")
        void shouldFilterByClassId() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamResult er1 = buildExamResult(1L, 10L, 90);
            ExamResult er2 = buildExamResult(1L, 20L, 50);
            when(examResultMapper.selectList(any())).thenReturn(List.of(er1, er2));

            // 班级1只有学生10
            when(classStudentMapper.selectList(any())).thenReturn(List.of(buildClassStudent(1L, 10L)));
            when(userMapper.selectBatchIds(any())).thenReturn(List.of(buildExamUser(10L, "stu1", "学生1")));

            Map<String, Object> data = teacherAnalyticsService.getExamStatistics(admin, 1L, 1L);

            assertEquals(1, data.get("count"));
            assertEquals(90, data.get("max"));
        }

        @Test
        @DisplayName("totalScore为null时应按0分处理")
        void shouldTreatNullScoreAsZero() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamResult er = buildExamResult(1L, 10L, null);
            when(examResultMapper.selectList(any())).thenReturn(List.of(er));
            when(userMapper.selectBatchIds(any())).thenReturn(List.of(buildExamUser(10L, "stu1", "学生1")));

            Map<String, Object> data = teacherAnalyticsService.getExamStatistics(admin, 1L, null);

            assertEquals(0.0, data.get("average"));
            assertEquals(0, data.get("max"));
            assertEquals(0, data.get("min"));
        }
    }

    // ---- 作业统计 ----

    @Nested
    @DisplayName("getHomeworkStatistics() - 作业统计")
    class HomeworkStatisticsTests {

        @Test
        @DisplayName("作业不存在时应抛出异常")
        void shouldThrowWhenHomeworkNotFound() {
            ExamUserDetails admin = buildAdmin();
            when(homeworkMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> teacherAnalyticsService.getHomeworkStatistics(admin, 999L, null));
            assertEquals("作业不存在", ex.getMessage());
        }

        @Test
        @DisplayName("已删除的作业应抛出异常")
        void shouldThrowWhenHomeworkDeleted() {
            ExamUserDetails admin = buildAdmin();
            Homework hw = buildHomework(1L, "作业1", 100, 1L, 1L);
            hw.setDeleted(1);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> teacherAnalyticsService.getHomeworkStatistics(admin, 1L, null));
            assertEquals("作业不存在", ex.getMessage());
        }

        @Test
        @DisplayName("无权管理作业时应抛出异常")
        void shouldThrowWhenCannotManageHomework() {
            ExamUserDetails teacher = buildTeacher(2L);
            Homework hw = buildHomework(1L, "作业1", 100, 10L, 99L);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(courseTeacherMapper.selectCount(any())).thenReturn(0L);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherAnalyticsService.getHomeworkStatistics(teacher, 1L, null));
            assertEquals("无权查看该作业统计", ex.getMessage());
        }

        @Test
        @DisplayName("应正确计算作业统计数据")
        void shouldCalculateHomeworkStatistics() {
            ExamUserDetails admin = buildAdmin();
            Homework hw = buildHomework(1L, "作业1", 100, 1L, 1L);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            HomeworkResult hr1 = buildHomeworkResult(1L, 10L, 80);
            HomeworkResult hr2 = buildHomeworkResult(1L, 20L, 60);
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of(hr1, hr2));

            ExamUser u1 = buildExamUser(10L, "stu1", "学生1");
            ExamUser u2 = buildExamUser(20L, "stu2", "学生2");
            when(userMapper.selectBatchIds(any())).thenReturn(List.of(u1, u2));

            Map<String, Object> data = teacherAnalyticsService.getHomeworkStatistics(admin, 1L, null);

            assertEquals(2, data.get("count"));
            assertEquals(70.0, data.get("average")); // (80+60)/2
            assertEquals(80, data.get("max"));
            assertEquals(60, data.get("min"));
        }

        @Test
        @DisplayName("按班级筛选作业统计时应只统计该班级学生")
        void shouldFilterHomeworkByClassId() {
            ExamUserDetails admin = buildAdmin();
            Homework hw = buildHomework(1L, "作业1", 100, 1L, 1L);
            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            HomeworkResult hr1 = buildHomeworkResult(1L, 10L, 80);
            HomeworkResult hr2 = buildHomeworkResult(1L, 20L, 60);
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of(hr1, hr2));

            when(classStudentMapper.selectList(any())).thenReturn(List.of(buildClassStudent(1L, 10L)));
            when(userMapper.selectBatchIds(any())).thenReturn(List.of(buildExamUser(10L, "stu1", "学生1")));

            Map<String, Object> data = teacherAnalyticsService.getHomeworkStatistics(admin, 1L, 1L);

            assertEquals(1, data.get("count"));
            assertEquals(80, data.get("max"));
        }
    }

    // ---- 题目正确率 ----

    @Nested
    @DisplayName("getQuestionCorrectRate() - 题目正确率")
    class QuestionCorrectRateTests {

        @Test
        @DisplayName("考试不存在时应抛出异常")
        void shouldThrowWhenExamNotFound() {
            ExamUserDetails admin = buildAdmin();
            when(examMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> teacherAnalyticsService.getQuestionCorrectRate(admin, 999L, null));
            assertEquals("考试不存在", ex.getMessage());
        }

        @Test
        @DisplayName("无权管理时应抛出异常")
        void shouldThrowWhenCannotManage() {
            ExamUserDetails teacher = buildTeacher(2L);
            Exam exam = buildExam(1L, "考试1", 100, 99L);
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examClassMapper.selectList(any())).thenReturn(List.of());

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherAnalyticsService.getQuestionCorrectRate(teacher, 1L, null));
            assertEquals("无权查看", ex.getMessage());
        }

        @Test
        @DisplayName("应正确计算题目正确率并按率升序排列")
        void shouldCalculateCorrectRateAndSortAscending() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            // 题目1: 2个AC, 1个WA => 正确率 66.7
            ExamSubmission es1 = buildExamSubmission(1L, 10L, 1L, "AC", 10);
            ExamSubmission es2 = buildExamSubmission(1L, 20L, 1L, "AC", 10);
            ExamSubmission es3 = buildExamSubmission(1L, 30L, 1L, "WA", 0);
            // 题目2: 3个AC => 正确率 100
            ExamSubmission es4 = buildExamSubmission(1L, 10L, 2L, "AC", 10);
            ExamSubmission es5 = buildExamSubmission(1L, 20L, 2L, "AC", 10);
            ExamSubmission es6 = buildExamSubmission(1L, 30L, 2L, "AC", 10);
            when(examSubmissionMapper.selectList(any())).thenReturn(List.of(es1, es2, es3, es4, es5, es6));

            Question q1 = buildQuestion(1L, "题目1", QuestionType.PROGRAMMING, Difficulty.MEDIUM, "算法");
            Question q2 = buildQuestion(2L, "题目2", QuestionType.SINGLE_CHOICE, Difficulty.EASY, "数组");
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1, q2));

            List<Map<String, Object>> result = teacherAnalyticsService.getQuestionCorrectRate(admin, 1L, null);

            assertEquals(2, result.size());
            // 按正确率升序: 题目1(66.7) < 题目2(100.0)
            assertEquals(1L, result.get(0).get("questionId"));
            assertEquals(66.7, result.get(0).get("rate"));
            assertEquals(2L, result.get(1).get("questionId"));
            assertEquals(100.0, result.get(1).get("rate"));
        }

        @Test
        @DisplayName("score>0但状态非AC也应算正确")
        void shouldCountScoreGreaterThanZeroAsCorrect() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission es1 = buildExamSubmission(1L, 10L, 1L, "PARTIAL", 5);
            ExamSubmission es2 = buildExamSubmission(1L, 20L, 1L, "WA", 0);
            when(examSubmissionMapper.selectList(any())).thenReturn(List.of(es1, es2));

            Question q1 = buildQuestion(1L, "题目1", QuestionType.PROGRAMMING, Difficulty.MEDIUM, "算法");
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));

            List<Map<String, Object>> result = teacherAnalyticsService.getQuestionCorrectRate(admin, 1L, null);

            assertEquals(1, result.size());
            assertEquals(1, result.get(0).get("correct")); // PARTIAL+score>0
            assertEquals(2, result.get(0).get("total"));
            assertEquals(50.0, result.get(0).get("rate"));
        }

        @Test
        @DisplayName("按班级筛选时应只统计该班级学生的提交")
        void shouldFilterByClassId() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission es1 = buildExamSubmission(1L, 10L, 1L, "AC", 10);
            ExamSubmission es2 = buildExamSubmission(1L, 20L, 1L, "WA", 0);
            when(examSubmissionMapper.selectList(any())).thenReturn(List.of(es1, es2));

            when(classStudentMapper.selectList(any())).thenReturn(List.of(buildClassStudent(1L, 10L)));

            Question q1 = buildQuestion(1L, "题目1", QuestionType.PROGRAMMING, Difficulty.MEDIUM, "算法");
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));

            List<Map<String, Object>> result = teacherAnalyticsService.getQuestionCorrectRate(admin, 1L, 1L);

            assertEquals(1, result.size());
            assertEquals(1, result.get(0).get("total"));
            assertEquals(1, result.get(0).get("correct"));
            assertEquals(100.0, result.get(0).get("rate"));
        }
    }

    // ---- 高频错题 ----

    @Nested
    @DisplayName("getHighFrequencyWrongQuestions() - 高频错题")
    class HighFrequencyWrongQuestionsTests {

        @Test
        @DisplayName("管理员应获取所有错题并按错误次数降序排列")
        void shouldGetAllWrongQuestionsForAdmin() {
            ExamUserDetails admin = buildAdmin();

            WrongQuestion wq1 = buildWrongQuestion(1L, 100L);
            WrongQuestion wq2 = buildWrongQuestion(2L, 100L);
            WrongQuestion wq3 = buildWrongQuestion(3L, 200L);
            when(wrongQuestionService.getAllWrongQuestions()).thenReturn(List.of(wq1, wq2, wq3));

            Question q100 = buildQuestion(100L, "题目100", QuestionType.PROGRAMMING, Difficulty.HARD, "算法");
            Question q200 = buildQuestion(200L, "题目200", QuestionType.SINGLE_CHOICE, Difficulty.EASY, "数组");
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q100, q200));

            List<Map<String, Object>> result = teacherAnalyticsService.getHighFrequencyWrongQuestions(admin, 10);

            assertEquals(2, result.size());
            // 题目100被错2次, 题目200被错1次, 降序
            assertEquals(100L, result.get(0).get("questionId"));
            assertEquals(2, result.get(0).get("wrongCount"));
            assertEquals(200L, result.get(1).get("questionId"));
            assertEquals(1, result.get(1).get("wrongCount"));
        }

        @Test
        @DisplayName("应按limit限制返回数量")
        void shouldLimitResults() {
            ExamUserDetails admin = buildAdmin();

            WrongQuestion wq1 = buildWrongQuestion(1L, 100L);
            WrongQuestion wq2 = buildWrongQuestion(2L, 100L);
            WrongQuestion wq3 = buildWrongQuestion(3L, 200L);
            when(wrongQuestionService.getAllWrongQuestions()).thenReturn(List.of(wq1, wq2, wq3));

            Question q100 = buildQuestion(100L, "题目100", QuestionType.PROGRAMMING, Difficulty.HARD, "算法");
            Question q200 = buildQuestion(200L, "题目200", QuestionType.SINGLE_CHOICE, Difficulty.EASY, "数组");
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q100, q200));

            List<Map<String, Object>> result = teacherAnalyticsService.getHighFrequencyWrongQuestions(admin, 1);

            assertEquals(1, result.size());
            assertEquals(100L, result.get(0).get("questionId"));
        }

        @Test
        @DisplayName("教师无管理课程时应返回空列表")
        void shouldReturnEmptyWhenTeacherHasNoCourses() {
            ExamUserDetails teacher = buildTeacher(2L);
            when(courseTeacherMapper.selectList(any())).thenReturn(List.of());

            List<Map<String, Object>> result = teacherAnalyticsService.getHighFrequencyWrongQuestions(teacher, 10);

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("教师应只看到自己课程下的错题")
        void shouldFilterByTeacherCourses() {
            ExamUserDetails teacher = buildTeacher(2L);

            CourseTeacher ct = buildCourseTeacher(10L, 2L);
            when(courseTeacherMapper.selectList(any())).thenReturn(List.of(ct));

            // 课程10下的题目
            Question managedQ = buildQuestion(100L, "题目100", QuestionType.PROGRAMMING, Difficulty.HARD, "算法");
            managedQ.setCourseId(10L);
            when(questionMapper.selectList(any())).thenReturn(List.of(managedQ));

            WrongQuestion wq1 = buildWrongQuestion(1L, 100L); // 属于课程10
            WrongQuestion wq2 = buildWrongQuestion(2L, 200L); // 不属于课程10
            when(wrongQuestionService.getAllWrongQuestions()).thenReturn(List.of(wq1, wq2));

            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(managedQ));

            List<Map<String, Object>> result = teacherAnalyticsService.getHighFrequencyWrongQuestions(teacher, 10);

            assertEquals(1, result.size());
            assertEquals(100L, result.get(0).get("questionId"));
        }

        @Test
        @DisplayName("题目不存在时应跳过")
        void shouldSkipWhenQuestionNotFound() {
            ExamUserDetails admin = buildAdmin();

            WrongQuestion wq = buildWrongQuestion(1L, 999L);
            when(wrongQuestionService.getAllWrongQuestions()).thenReturn(List.of(wq));
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of());

            List<Map<String, Object>> result = teacherAnalyticsService.getHighFrequencyWrongQuestions(admin, 10);

            assertTrue(result.isEmpty());
        }
    }

    // ---- 知识点掌握率 ----

    @Nested
    @DisplayName("getKnowledgePointMastery() - 知识点掌握率")
    class KnowledgePointMasteryTests {

        @Test
        @DisplayName("考试不存在时应抛出异常")
        void shouldThrowWhenExamNotFound() {
            ExamUserDetails admin = buildAdmin();
            when(examMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> teacherAnalyticsService.getKnowledgePointMastery(admin, 999L, null));
            assertEquals("考试不存在", ex.getMessage());
        }

        @Test
        @DisplayName("应正确计算知识点掌握率并按掌握率升序排列")
        void shouldCalculateMasteryRateAndSortAscending() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            // 题目1: 知识点"算法" - 2个AC, 1个WA
            ExamSubmission es1 = buildExamSubmission(1L, 10L, 1L, "AC", 10);
            ExamSubmission es2 = buildExamSubmission(1L, 20L, 1L, "AC", 10);
            ExamSubmission es3 = buildExamSubmission(1L, 30L, 1L, "WA", 0);
            // 题目2: 知识点"数组" - 3个AC
            ExamSubmission es4 = buildExamSubmission(1L, 10L, 2L, "AC", 10);
            ExamSubmission es5 = buildExamSubmission(1L, 20L, 2L, "AC", 10);
            ExamSubmission es6 = buildExamSubmission(1L, 30L, 2L, "AC", 10);
            when(examSubmissionMapper.selectList(any())).thenReturn(List.of(es1, es2, es3, es4, es5, es6));

            Question q1 = buildQuestion(1L, "题目1", QuestionType.PROGRAMMING, Difficulty.MEDIUM, "算法");
            Question q2 = buildQuestion(2L, "题目2", QuestionType.SINGLE_CHOICE, Difficulty.EASY, "数组");
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1, q2));

            List<Map<String, Object>> result = teacherAnalyticsService.getKnowledgePointMastery(admin, 1L, null);

            assertEquals(2, result.size());
            // 算法: 2/3*100=66.7, 数组: 3/3*100=100.0, 升序
            assertEquals("算法", result.get(0).get("name"));
            assertEquals(66.7, result.get(0).get("masteryRate"));
            assertEquals("数组", result.get(1).get("name"));
            assertEquals(100.0, result.get(1).get("masteryRate"));
        }

        @Test
        @DisplayName("题目包含多个知识点时应分别统计")
        void shouldSplitMultipleKnowledgePoints() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission es1 = buildExamSubmission(1L, 10L, 1L, "AC", 10);
            ExamSubmission es2 = buildExamSubmission(1L, 20L, 1L, "WA", 0);
            when(examSubmissionMapper.selectList(any())).thenReturn(List.of(es1, es2));

            Question q1 = buildQuestion(1L, "题目1", QuestionType.PROGRAMMING, Difficulty.MEDIUM, "算法,数组");
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));

            List<Map<String, Object>> result = teacherAnalyticsService.getKnowledgePointMastery(admin, 1L, null);

            assertEquals(2, result.size());
            // 两个知识点都有相同的统计: 1个AC学生, 2个总学生
            for (Map<String, Object> item : result) {
                assertEquals(2, item.get("total"));
                assertEquals(1, item.get("correct"));
                assertEquals(50.0, item.get("masteryRate"));
            }
        }

        @Test
        @DisplayName("知识点为null的题目应跳过")
        void shouldSkipWhenKnowledgePointsIsNull() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 1L);
            when(examMapper.selectById(1L)).thenReturn(exam);

            ExamSubmission es1 = buildExamSubmission(1L, 10L, 1L, "AC", 10);
            when(examSubmissionMapper.selectList(any())).thenReturn(List.of(es1));

            Question q1 = buildQuestion(1L, "题目1", QuestionType.PROGRAMMING, Difficulty.MEDIUM, null);
            when(questionMapper.selectBatchIds(any())).thenReturn(List.of(q1));

            List<Map<String, Object>> result = teacherAnalyticsService.getKnowledgePointMastery(admin, 1L, null);

            assertTrue(result.isEmpty());
        }
    }

    // ---- 教师概览 ----

    @Nested
    @DisplayName("getTeacherOverview() - 教师概览")
    class TeacherOverviewTests {

        @Test
        @DisplayName("管理员应查看所有数据")
        void shouldShowAllDataForAdmin() {
            ExamUserDetails admin = buildAdmin();

            when(examMapper.selectCount(any())).thenReturn(10L);
            when(homeworkMapper.selectCount(any())).thenReturn(5L);
            when(examResultMapper.selectCount(any())).thenReturn(50L);

            Map<String, Object> data = teacherAnalyticsService.getTeacherOverview(admin);

            assertEquals(10, data.get("totalExams"));
            assertEquals(5, data.get("totalHomeworks"));
            assertEquals(50, data.get("totalSubmissions"));
        }

        @Test
        @DisplayName("教师应只查看自己创建的数据")
        void shouldFilterByCreatedByForTeacher() {
            ExamUserDetails teacher = buildTeacher(2L);

            when(examMapper.selectCount(any())).thenReturn(3L);
            when(homeworkMapper.selectCount(any())).thenReturn(2L);

            Exam ownExam = new Exam();
            ownExam.setId(1L);
            when(examMapper.selectList(any())).thenReturn(List.of(ownExam));
            when(examResultMapper.selectCount(any())).thenReturn(15L);

            Map<String, Object> data = teacherAnalyticsService.getTeacherOverview(teacher);

            assertEquals(3, data.get("totalExams"));
            assertEquals(2, data.get("totalHomeworks"));
            assertEquals(15, data.get("totalSubmissions"));
        }

        @Test
        @DisplayName("教师无考试时提交数应为0")
        void shouldReturnZeroSubmissionsWhenNoExams() {
            ExamUserDetails teacher = buildTeacher(2L);

            when(examMapper.selectCount(any())).thenReturn(0L);
            when(homeworkMapper.selectCount(any())).thenReturn(0L);
            when(examMapper.selectList(any())).thenReturn(List.of());

            Map<String, Object> data = teacherAnalyticsService.getTeacherOverview(teacher);

            assertEquals(0, data.get("totalExams"));
            assertEquals(0, data.get("totalSubmissions"));
        }

        @Test
        @DisplayName("应正确统计已发布考试数")
        void shouldCountPublishedExams() {
            ExamUserDetails admin = buildAdmin();

            when(examMapper.selectCount(any())).thenReturn(10L);
            when(homeworkMapper.selectCount(any())).thenReturn(5L);
            when(examResultMapper.selectCount(any())).thenReturn(50L);

            Map<String, Object> data = teacherAnalyticsService.getTeacherOverview(admin);

            // 验证publishedExams查询被调用
            verify(examMapper, atLeast(2)).selectCount(any());
        }
    }

    // ---- canManageExam ----

    @Nested
    @DisplayName("canManageExam() - 考试管理权限")
    class CanManageExamTests {

        @Test
        @DisplayName("管理员应始终有权限")
        void adminCanManageAnyExam() {
            ExamUserDetails admin = buildAdmin();
            Exam exam = buildExam(1L, "考试1", 100, 99L);

            // 通过getExamStatistics间接测试canManageExam
            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any())).thenReturn(List.of());

            assertDoesNotThrow(() -> teacherAnalyticsService.getExamStatistics(admin, 1L, null));
        }

        @Test
        @DisplayName("考试创建者应有权限")
        void creatorCanManageExam() {
            ExamUserDetails teacher = buildTeacher(2L);
            Exam exam = buildExam(1L, "考试1", 100, 2L); // createdBy = 2L

            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examResultMapper.selectList(any())).thenReturn(List.of());

            assertDoesNotThrow(() -> teacherAnalyticsService.getExamStatistics(teacher, 1L, null));
        }

        @Test
        @DisplayName("考试关联班级的任课教师应有权限")
        void classTeacherCanManageExam() {
            ExamUserDetails teacher = buildTeacher(2L);
            Exam exam = buildExam(1L, "考试1", 100, 99L);

            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examClassMapper.selectList(any())).thenReturn(List.of(buildExamClass(1L, 10L)));
            when(courseTeacherMapper.selectCount(any())).thenReturn(1L);
            when(examResultMapper.selectList(any())).thenReturn(List.of());

            assertDoesNotThrow(() -> teacherAnalyticsService.getExamStatistics(teacher, 1L, null));
        }

        @Test
        @DisplayName("非创建者且非关联班级教师应无权限")
        void unrelatedTeacherCannotManageExam() {
            ExamUserDetails teacher = buildTeacher(2L);
            Exam exam = buildExam(1L, "考试1", 100, 99L);

            when(examMapper.selectById(1L)).thenReturn(exam);
            when(examClassMapper.selectList(any())).thenReturn(List.of());

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherAnalyticsService.getExamStatistics(teacher, 1L, null));
            assertEquals("无权查看该考试统计", ex.getMessage());
        }
    }

    // ---- canManageHomework ----

    @Nested
    @DisplayName("canManageHomework() - 作业管理权限")
    class CanManageHomeworkTests {

        @Test
        @DisplayName("管理员应始终有权限")
        void adminCanManageAnyHomework() {
            ExamUserDetails admin = buildAdmin();
            Homework hw = buildHomework(1L, "作业1", 100, 99L, 99L);

            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());

            assertDoesNotThrow(() -> teacherAnalyticsService.getHomeworkStatistics(admin, 1L, null));
        }

        @Test
        @DisplayName("作业创建者应有权限")
        void creatorCanManageHomework() {
            ExamUserDetails teacher = buildTeacher(2L);
            Homework hw = buildHomework(1L, "作业1", 100, 10L, 2L);

            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());

            assertDoesNotThrow(() -> teacherAnalyticsService.getHomeworkStatistics(teacher, 1L, null));
        }

        @Test
        @DisplayName("作业关联课程的教师应有权限")
        void courseTeacherCanManageHomework() {
            ExamUserDetails teacher = buildTeacher(2L);
            Homework hw = buildHomework(1L, "作业1", 100, 10L, 99L);

            when(homeworkMapper.selectById(1L)).thenReturn(hw);
            when(courseTeacherMapper.selectCount(any())).thenReturn(1L);
            when(homeworkResultMapper.selectList(any())).thenReturn(List.of());

            assertDoesNotThrow(() -> teacherAnalyticsService.getHomeworkStatistics(teacher, 1L, null));
        }

        @Test
        @DisplayName("作业courseId为null时非创建者无权限")
        void noPermissionWhenCourseIdIsNull() {
            ExamUserDetails teacher = buildTeacher(2L);
            Homework hw = buildHomework(1L, "作业1", 100, null, 99L);

            when(homeworkMapper.selectById(1L)).thenReturn(hw);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> teacherAnalyticsService.getHomeworkStatistics(teacher, 1L, null));
            assertEquals("无权查看该作业统计", ex.getMessage());
        }
    }
}
