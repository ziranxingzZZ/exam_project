package com.example.backend.exam;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ExamMapper;
import com.example.backend.mapper.ExamResultMapper;
import com.example.backend.mapper.ExamStudentMapper;
import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.notification.NotificationService;
import com.example.backend.user.ExamUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExamTimeoutWarningTask 单元测试")
class ExamTimeoutWarningTaskTest {

    @Mock
    private ExamMapper examMapper;

    @Mock
    private ExamStudentMapper examStudentMapper;

    @Mock
    private ExamResultMapper examResultMapper;

    @Mock
    private ExamUserMapper examUserMapper;

    @Mock
    private NotificationService notificationService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private ExamTimeoutWarningTask task;

    private Exam buildExam(Long id, String name, LocalDateTime startAt, LocalDateTime endAt, Long createdBy) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName(name);
        exam.setStartAt(startAt);
        exam.setEndAt(endAt);
        exam.setPublished(1);
        exam.setCreatedBy(createdBy);
        return exam;
    }

    private ExamStudent buildExamStudent(Long id, Long examId, Long studentId) {
        ExamStudent es = new ExamStudent();
        es.setId(id);
        es.setExamId(examId);
        es.setStudentId(studentId);
        return es;
    }

    private ExamResult buildExamResult(Long id, Long examId, Long studentId) {
        ExamResult er = new ExamResult();
        er.setId(id);
        er.setExamId(examId);
        er.setStudentId(studentId);
        return er;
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
    @DisplayName("checkExamTimeouts 方法测试")
    class CheckExamTimeoutsTest {

        @Test
        @DisplayName("没有活跃考试时，不执行任何检查")
        void noActiveExams_shouldDoNothing() {
            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.checkExamTimeouts();

            verify(examStudentMapper, never()).selectList(any(QueryWrapper.class));
            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("单个考试检查异常不影响其他考试的检查")
        void exceptionInOneExam_shouldNotAffectOthers() {
            Exam exam1 = buildExam(1L, "考试1", LocalDateTime.now().minusHours(1), LocalDateTime.now().plusMinutes(3), 100L);
            Exam exam2 = buildExam(2L, "考试2", LocalDateTime.now().minusHours(1), LocalDateTime.now().plusMinutes(3), 101L);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam1, exam2));
            // 第一个考试查询学生时抛出异常
            when(examStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenThrow(new RuntimeException("数据库异常"))
                    .thenReturn(List.of(buildExamStudent(1L, 2L, 10L)));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(buildUser(10L, "student1", "学生1"));
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);

            task.checkExamTimeouts();

            // 第二个考试的通知应该正常发送
            verify(notificationService, atLeastOnce()).sendToUser(eq(10L), anyString(), anyString(), eq("WARNING"), eq("EXAM"), eq(2L));
        }
    }

    @Nested
    @DisplayName("考试超时预警测试")
    class TimeoutWarningTest {

        @Test
        @DisplayName("考试已超时且学生未提交，发送超时预警通知给考试创建者")
        void overdueExam_unsubmittedStudent_shouldSendTimeoutWarning() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.minusHours(2), now.minusMinutes(10), 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);
            ExamUser student = buildUser(10L, "student1", "张三");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(student);
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);

            task.checkExamTimeouts();

            ArgumentCaptor<String> titleCaptor = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
            verify(notificationService).sendToUser(eq(100L), titleCaptor.capture(), contentCaptor.capture(), eq("WARNING"), eq("EXAM"), eq(1L));

            assertEquals("考试超时未提交预警", titleCaptor.getValue());
            assertTrue(contentCaptor.getValue().contains("张三"));
            assertTrue(contentCaptor.getValue().contains("期末考试"));
            assertTrue(contentCaptor.getValue().contains("超时未提交"));
        }

        @Test
        @DisplayName("超时预警Redis key格式正确，包含考试ID、学生ID和日期")
        void overdueExam_redisKeyFormat() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.minusHours(2), now.minusMinutes(10), 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);
            ExamUser student = buildUser(10L, "student1", "张三");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(student);
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);

            task.checkExamTimeouts();

            verify(valueOperations).setIfAbsent(
                    eq("exam:timeout:warning:1:10:" + java.time.LocalDate.now()),
                    eq("1"),
                    eq(24L),
                    eq(TimeUnit.HOURS)
            );
        }

        @Test
        @DisplayName("超时预警已发送过（Redis中已存在），不重复发送")
        void overdueExam_warningAlreadySent_shouldNotResend() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.minusHours(2), now.minusMinutes(10), 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);
            ExamUser student = buildUser(10L, "student1", "张三");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(student);
            // Redis中已存在该key，setIfAbsent返回false
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(false);

            task.checkExamTimeouts();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), eq("WARNING"), eq("EXAM"), eq(1L));
        }
    }

    @Nested
    @DisplayName("考试截止预警测试")
    class DeadlineWarningTest {

        @Test
        @DisplayName("考试即将到期（5分钟内），发送截止预警通知给学生")
        void nearDeadlineExam_unsubmittedStudent_shouldSendDeadlineWarning() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endAt = now.plusMinutes(3);
            Exam exam = buildExam(1L, "期中考试", now.minusHours(1), endAt, 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);
            ExamUser student = buildUser(10L, "student1", "李四");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(student);
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);

            task.checkExamTimeouts();

            ArgumentCaptor<String> titleCaptor = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
            // 截止预警发送给学生本人
            verify(notificationService).sendToUser(eq(10L), titleCaptor.capture(), contentCaptor.capture(), eq("WARNING"), eq("EXAM"), eq(1L));

            assertEquals("考试即将结束提醒", titleCaptor.getValue());
            assertTrue(contentCaptor.getValue().contains("期中考试"));
            assertTrue(contentCaptor.getValue().contains("分钟后结束"));
        }

        @Test
        @DisplayName("截止预警Redis key格式正确，包含deadline标识")
        void nearDeadlineExam_redisKeyFormat() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endAt = now.plusMinutes(3);
            Exam exam = buildExam(1L, "期中考试", now.minusHours(1), endAt, 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);
            ExamUser student = buildUser(10L, "student1", "李四");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(student);
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);

            task.checkExamTimeouts();

            verify(valueOperations).setIfAbsent(
                    eq("exam:deadline:warning:1:10:" + java.time.LocalDate.now()),
                    eq("1"),
                    eq(24L),
                    eq(TimeUnit.HOURS)
            );
        }

        @Test
        @DisplayName("截止预警已发送过，不重复发送")
        void nearDeadlineExam_warningAlreadySent_shouldNotResend() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endAt = now.plusMinutes(3);
            Exam exam = buildExam(1L, "期中考试", now.minusHours(1), endAt, 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);
            ExamUser student = buildUser(10L, "student1", "李四");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(student);
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(false);

            task.checkExamTimeouts();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), eq("WARNING"), eq("EXAM"), eq(1L));
        }
    }

    @Nested
    @DisplayName("学生筛选与边界条件测试")
    class StudentFilterAndEdgeCaseTest {

        @Test
        @DisplayName("考试没有学生时不发送通知")
        void examWithNoStudents_shouldNotSendNotification() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "空考试", now.minusHours(1), now.plusMinutes(3), 100L);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.checkExamTimeouts();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("所有学生都已提交时不发送通知")
        void allStudentsSubmitted_shouldNotSendNotification() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "已完成考试", now.minusHours(1), now.plusMinutes(3), 100L);

            ExamStudent es1 = buildExamStudent(1L, 1L, 10L);
            ExamStudent es2 = buildExamStudent(2L, 1L, 11L);
            ExamResult er1 = buildExamResult(1L, 1L, 10L);
            ExamResult er2 = buildExamResult(2L, 1L, 11L);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es1, es2));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(er1, er2));

            task.checkExamTimeouts();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("部分学生已提交时，仅对未提交学生发送通知")
        void someStudentsSubmitted_shouldOnlyNotifyUnsubmitted() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "部分完成考试", now.minusHours(1), now.plusMinutes(3), 100L);

            ExamStudent es1 = buildExamStudent(1L, 1L, 10L);
            ExamStudent es2 = buildExamStudent(2L, 1L, 11L);
            // 只有学生10已提交
            ExamResult er1 = buildExamResult(1L, 1L, 10L);

            ExamUser student2 = buildUser(11L, "student2", "王五");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es1, es2));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(er1));
            when(examUserMapper.selectById(11L)).thenReturn(student2);
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);

            task.checkExamTimeouts();

            // 只对学生11发送通知，不查询学生10的用户信息
            verify(examUserMapper).selectById(11L);
            verify(examUserMapper, never()).selectById(10L);
            verify(notificationService).sendToUser(eq(11L), anyString(), anyString(), eq("WARNING"), eq("EXAM"), eq(1L));
        }

        @Test
        @DisplayName("学生用户不存在时跳过该学生，不发送通知")
        void studentUserNotFound_shouldSkip() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "考试", now.minusHours(1), now.plusMinutes(3), 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(null);

            task.checkExamTimeouts();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("考试endAt为null时，不发送任何预警")
        void examWithNullEndAt_shouldNotSendWarning() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "无截止时间考试", now.minusHours(1), null, 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.checkExamTimeouts();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("考试距离截止时间超过5分钟时，不发送截止预警")
        void examMoreThan5MinutesToDeadline_shouldNotSendDeadlineWarning() {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime endAt = now.plusMinutes(30);
            Exam exam = buildExam(1L, "充足时间考试", now.minusHours(1), endAt, 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.checkExamTimeouts();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }
    }

    @Nested
    @DisplayName("通知内容测试")
    class NotificationContentTest {

        @Test
        @DisplayName("超时预警中学生有realName时使用realName")
        void timeoutWarning_studentWithRealName_shouldUseRealName() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.minusHours(2), now.minusMinutes(10), 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);
            ExamUser student = buildUser(10L, "student1", "张三");

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(student);
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);

            task.checkExamTimeouts();

            ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
            verify(notificationService).sendToUser(eq(100L), anyString(), contentCaptor.capture(), eq("WARNING"), eq("EXAM"), eq(1L));

            assertTrue(contentCaptor.getValue().contains("张三"));
            assertFalse(contentCaptor.getValue().contains("student1"));
        }

        @Test
        @DisplayName("超时预警中学生没有realName时使用username")
        void timeoutWarning_studentWithoutRealName_shouldUseUsername() {
            LocalDateTime now = LocalDateTime.now();
            Exam exam = buildExam(1L, "期末考试", now.minusHours(2), now.minusMinutes(10), 100L);

            ExamStudent es = buildExamStudent(1L, 1L, 10L);
            ExamUser student = buildUser(10L, "student1", null);

            when(examMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(exam));
            when(examStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(es));
            when(examResultMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());
            when(examUserMapper.selectById(10L)).thenReturn(student);
            when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(true);

            task.checkExamTimeouts();

            ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
            verify(notificationService).sendToUser(eq(100L), anyString(), contentCaptor.capture(), eq("WARNING"), eq("EXAM"), eq(1L));

            assertTrue(contentCaptor.getValue().contains("student1"));
        }
    }
}
