package com.example.backend.homework;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamStudent;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamStudentMapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.mapper.HomeworkMapper;
import com.example.backend.mapper.HomeworkStudentMapper;
import com.example.backend.notification.DeadlineReminderTask;
import com.example.backend.notification.NotificationService;
import com.example.backend.user.ExamUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeadlineReminderTask 单元测试")
class DeadlineReminderTaskTest {

    @Mock
    private ExamMapper examMapper;

    @Mock
    private ExamStudentMapper examStudentMapper;

    @Mock
    private HomeworkMapper homeworkMapper;

    @Mock
    private HomeworkStudentMapper homeworkStudentMapper;

    @Mock
    private ExamUserMapper examUserMapper;

    @Mock
    private NotificationService notificationService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private DeadlineReminderTask task;

    private Exam buildExam(Long id, String name, LocalDateTime startAt, LocalDateTime endAt) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName(name);
        exam.setStartAt(startAt);
        exam.setEndAt(endAt);
        exam.setPublished(1);
        return exam;
    }

    private ExamStudent buildExamStudent(Long examId, Long studentId) {
        ExamStudent es = new ExamStudent();
        es.setExamId(examId);
        es.setStudentId(studentId);
        return es;
    }

    private Homework buildHomework(Long id, String name, LocalDateTime endAt) {
        Homework hw = new Homework();
        hw.setId(id);
        hw.setName(name);
        hw.setEndAt(endAt);
        return hw;
    }

    private HomeworkStudent buildHomeworkStudent(Long homeworkId, Long studentId) {
        HomeworkStudent hs = new HomeworkStudent();
        hs.setHomeworkId(homeworkId);
        hs.setStudentId(studentId);
        return hs;
    }

    private ExamUser buildUser(Long id, String username, String realName) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setRealName(realName);
        return user;
    }

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Nested
    @DisplayName("remindUpcomingExams 考试提醒测试")
    class RemindUpcomingExamsTest {

        @Test
        @DisplayName("没有即将开始的考试时，不发送任何提醒")
        void noUpcomingExams_shouldDoNothing() {
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.remindUpcomingExams();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("有即将开始的考试且未去重时，发送提醒通知")
        void upcomingExamNotDeduplicated_shouldSendReminder() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.plusHours(12), now.plusHours(14));
            ExamStudent es = buildExamStudent(1L, 10L);
            ExamUser user = buildUser(10L, "student1", "张三");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examUserMapper.selectById(10L)).thenReturn(user);

            task.remindUpcomingExams();

            verify(notificationService).sendToUser(eq(10L), contains("期末考试"), anyString(), eq("EXAM"), eq("EXAM"), eq(1L));
        }

        @Test
        @DisplayName("考试提醒已发送过（Redis中已存在key），不重复发送")
        void upcomingExamAlreadyReminded_shouldNotResend() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.plusHours(12), now.plusHours(14));

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(false);

            task.remindUpcomingExams();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("发送考试提醒后，设置Redis去重key并设置25小时过期")
        void upcomingExam_shouldSetDedupKeyWith25HoursTTL() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.plusHours(12), now.plusHours(14));
            ExamStudent es = buildExamStudent(1L, 10L);
            ExamUser user = buildUser(10L, "student1", "张三");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examUserMapper.selectById(10L)).thenReturn(user);

            task.remindUpcomingExams();

            verify(valueOperations).setIfAbsent(contains("reminder:exam:1:"), eq("1"), eq(25L), eq(TimeUnit.HOURS));
        }

        @Test
        @DisplayName("考试学生用户不存在时，跳过该学生不发送通知")
        void examStudentUserNotFound_shouldSkip() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.plusHours(12), now.plusHours(14));
            ExamStudent es = buildExamStudent(1L, 10L);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examUserMapper.selectById(10L)).thenReturn(null);

            task.remindUpcomingExams();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }
    }

    @Nested
    @DisplayName("考试提醒通知内容测试")
    class ExamReminderContentTest {

        @Test
        @DisplayName("考试有结束时间时，通知内容包含开始和结束时间")
        void examWithEndAt_shouldIncludeBothTimes() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime startAt = now.plusHours(12);
            LocalDateTime endAt = now.plusHours(14);
            Exam exam = buildExam(1L, "期末考试", startAt, endAt);
            ExamStudent es = buildExamStudent(1L, 10L);
            ExamUser user = buildUser(10L, "student1", "张三");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examUserMapper.selectById(10L)).thenReturn(user);

            task.remindUpcomingExams();

            verify(notificationService).sendToUser(eq(10L), anyString(), argThat(content ->
                    content.contains("开始") && content.contains("结束时间")
            ), eq("EXAM"), eq("EXAM"), eq(1L));
        }

        @Test
        @DisplayName("考试没有结束时间时，通知内容只包含开始时间")
        void examWithoutEndAt_shouldOnlyIncludeStartTime() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime startAt = now.plusHours(12);
            Exam exam = buildExam(1L, "期末考试", startAt, null);
            ExamStudent es = buildExamStudent(1L, 10L);
            ExamUser user = buildUser(10L, "student1", "张三");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examUserMapper.selectById(10L)).thenReturn(user);

            task.remindUpcomingExams();

            verify(notificationService).sendToUser(eq(10L), anyString(), argThat(content ->
                    content.contains("开始") && !content.contains("结束时间")
            ), eq("EXAM"), eq("EXAM"), eq(1L));
        }
    }

    @Nested
    @DisplayName("remindUpcomingHomework 作业提醒测试")
    class RemindUpcomingHomeworkTest {

        @Test
        @DisplayName("没有即将截止的作业时，不发送任何提醒")
        void noUpcomingHomework_shouldDoNothing() {
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.remindUpcomingHomework();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("有即将截止的作业且未去重时，发送提醒通知")
        void upcomingHomeworkNotDeduplicated_shouldSendReminder() {
            LocalDateTime now = LocalDateTime.now();
            Homework hw = buildHomework(1L, "数据结构作业", now.plusHours(12));
            HomeworkStudent hs = buildHomeworkStudent(1L, 10L);
            ExamUser user = buildUser(10L, "student1", "李四");

            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hw));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hs));
            when(examUserMapper.selectById(10L)).thenReturn(user);

            task.remindUpcomingHomework();

            verify(notificationService).sendToUser(eq(10L), contains("数据结构作业"), anyString(), eq("HOMEWORK"), eq("HOMEWORK"), eq(1L));
        }

        @Test
        @DisplayName("作业提醒已发送过（Redis中已存在key），不重复发送")
        void upcomingHomeworkAlreadyReminded_shouldNotResend() {
            LocalDateTime now = LocalDateTime.now();
            Homework hw = buildHomework(1L, "数据结构作业", now.plusHours(12));

            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hw));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(false);

            task.remindUpcomingHomework();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("作业学生用户不存在时，跳过该学生不发送通知")
        void homeworkStudentUserNotFound_shouldSkip() {
            LocalDateTime now = LocalDateTime.now();
            Homework hw = buildHomework(1L, "数据结构作业", now.plusHours(12));
            HomeworkStudent hs = buildHomeworkStudent(1L, 10L);

            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hw));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hs));
            when(examUserMapper.selectById(10L)).thenReturn(null);

            task.remindUpcomingHomework();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("发送作业提醒后，设置Redis去重key并设置25小时过期")
        void upcomingHomework_shouldSetDedupKeyWith25HoursTTL() {
            LocalDateTime now = LocalDateTime.now();
            Homework hw = buildHomework(1L, "数据结构作业", now.plusHours(12));
            HomeworkStudent hs = buildHomeworkStudent(1L, 10L);
            ExamUser user = buildUser(10L, "student1", "李四");

            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hw));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(homeworkStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(hs));
            when(examUserMapper.selectById(10L)).thenReturn(user);

            task.remindUpcomingHomework();

            verify(valueOperations).setIfAbsent(contains("reminder:homework:1:"), eq("1"), eq(25L), eq(TimeUnit.HOURS));
        }
    }

    @Nested
    @DisplayName("异常处理测试")
    class ExceptionHandlingTest {

        @Test
        @DisplayName("考试提醒查询异常时，不抛出异常，记录日志")
        void examMapperThrowsException_shouldNotPropagate() {
            when(examMapper.selectList(any(QueryWrapper.class))).thenThrow(new RuntimeException("数据库异常"));

            task.remindUpcomingExams();

            // 不抛出异常即可
            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("作业提醒查询异常时，不抛出异常，记录日志")
        void homeworkMapperThrowsException_shouldNotPropagate() {
            when(homeworkMapper.selectList(any(QueryWrapper.class))).thenThrow(new RuntimeException("数据库异常"));

            task.remindUpcomingHomework();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("发送考试提醒给某个学生失败时，不影响其他学生")
        void sendExamReminderToStudentFails_shouldNotAffectOthers() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.plusHours(12), now.plusHours(14));
            ExamStudent es1 = buildExamStudent(1L, 10L);
            ExamStudent es2 = buildExamStudent(1L, 11L);
            ExamUser user1 = buildUser(10L, "student1", "张三");
            ExamUser user2 = buildUser(11L, "student2", "李四");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es1, es2));
            when(examUserMapper.selectById(10L)).thenReturn(user1);
            when(examUserMapper.selectById(11L)).thenReturn(user2);
            doThrow(new RuntimeException("发送失败")).when(notificationService).sendToUser(eq(10L), anyString(), anyString(), anyString(), anyString(), anyLong());

            task.remindUpcomingExams();

            // 第二个学生仍应收到通知
            verify(notificationService).sendToUser(eq(11L), anyString(), anyString(), eq("EXAM"), eq("EXAM"), eq(1L));
        }
    }
}
