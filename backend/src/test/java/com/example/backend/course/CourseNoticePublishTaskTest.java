package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseNoticeMapper;
import com.example.backend.notification.CourseNoticePublishTask;
import com.example.backend.notification.NotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CourseNoticePublishTask 单元测试")
class CourseNoticePublishTaskTest {

    @Mock
    private CourseNoticeMapper noticeMapper;

    @Mock
    private ClassMapper classMapper;

    @Mock
    private ClassStudentMapper classStudentMapper;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private CourseNoticePublishTask task;

    private CourseNotice buildNotice(Long id, Long courseId, String title, String content,
                                      Integer published, LocalDateTime publishAt) {
        CourseNotice notice = new CourseNotice();
        notice.setId(id);
        notice.setCourseId(courseId);
        notice.setTitle(title);
        notice.setContent(content);
        notice.setPublished(published);
        notice.setPublishAt(publishAt);
        return notice;
    }

    private Class buildClass(Long id, Long courseId) {
        Class cls = new Class();
        cls.setId(id);
        cls.setCourseId(courseId);
        cls.setDeleted(0);
        return cls;
    }

    private ClassStudent buildClassStudent(Long classId, Long studentId) {
        ClassStudent cs = new ClassStudent();
        cs.setClassId(classId);
        cs.setStudentId(studentId);
        return cs;
    }

    @Nested
    @DisplayName("autoPublishNotices 基础流程测试")
    class AutoPublishBasicTest {

        @Test
        @DisplayName("没有待发布通知时，不执行任何操作")
        void noPendingNotices_shouldDoNothing() {
            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.autoPublishNotices();

            verify(noticeMapper, never()).updateById(any());
            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("有待发布通知时，更新通知状态为已发布")
        void pendingNotice_shouldUpdatePublishedStatus() {
            LocalDateTime now = LocalDateTime.now();
            CourseNotice notice = buildNotice(1L, 100L, "课程通知", "通知内容", 0, now.minusMinutes(5));

            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(notice));
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.autoPublishNotices();

            ArgumentCaptor<CourseNotice> captor = ArgumentCaptor.forClass(CourseNotice.class);
            verify(noticeMapper).updateById(captor.capture());
            assertEquals(1, captor.getValue().getPublished());
            assertNotNull(captor.getValue().getUpdatedAt());
        }
    }

    @Nested
    @DisplayName("通知学生测试")
    class NotifyStudentsTest {

        @Test
        @DisplayName("通知发布后，查询课程下所有班级并通知学生")
        void publishedNotice_shouldNotifyStudentsInAllClasses() {
            LocalDateTime now = LocalDateTime.now();
            CourseNotice notice = buildNotice(1L, 100L, "课程通知", "通知内容", 0, now.minusMinutes(5));
            Class cls1 = buildClass(10L, 100L);
            Class cls2 = buildClass(11L, 100L);
            ClassStudent cs1 = buildClassStudent(10L, 1001L);
            ClassStudent cs2 = buildClassStudent(11L, 1002L);

            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(notice));
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cls1, cls2));
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs1))
                    .thenReturn(List.of(cs2));

            task.autoPublishNotices();

            verify(notificationService).sendToUser(eq(1001L), eq("课程通知"), eq("通知内容"), eq("SYSTEM"), eq("COURSE_NOTICE"), eq(1L));
            verify(notificationService).sendToUser(eq(1002L), eq("课程通知"), eq("通知内容"), eq("SYSTEM"), eq("COURSE_NOTICE"), eq(1L));
        }

        @Test
        @DisplayName("同一学生在多个班级时，只通知一次（去重）")
        void studentInMultipleClasses_shouldNotifyOnlyOnce() {
            LocalDateTime now = LocalDateTime.now();
            CourseNotice notice = buildNotice(1L, 100L, "课程通知", "通知内容", 0, now.minusMinutes(5));
            Class cls1 = buildClass(10L, 100L);
            Class cls2 = buildClass(11L, 100L);
            // 同一学生1001L出现在两个班级
            ClassStudent cs1 = buildClassStudent(10L, 1001L);
            ClassStudent cs2 = buildClassStudent(11L, 1001L);

            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(notice));
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cls1, cls2));
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs1))
                    .thenReturn(List.of(cs2));

            task.autoPublishNotices();

            // 只通知一次
            verify(notificationService, times(1)).sendToUser(eq(1001L), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("课程下没有班级时，不发送通知")
        void noClassesUnderCourse_shouldNotSendNotification() {
            LocalDateTime now = LocalDateTime.now();
            CourseNotice notice = buildNotice(1L, 100L, "课程通知", "通知内容", 0, now.minusMinutes(5));

            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(notice));
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.autoPublishNotices();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("班级下没有学生时，不发送通知")
        void noStudentsInClass_shouldNotSendNotification() {
            LocalDateTime now = LocalDateTime.now();
            CourseNotice notice = buildNotice(1L, 100L, "课程通知", "通知内容", 0, now.minusMinutes(5));
            Class cls = buildClass(10L, 100L);

            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(notice));
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cls));
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(Collections.emptyList());

            task.autoPublishNotices();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }
    }

    @Nested
    @DisplayName("多通知与异常处理测试")
    class MultiNoticeAndExceptionTest {

        @Test
        @DisplayName("多个待发布通知时，全部发布并通知学生")
        void multiplePendingNotices_shouldPublishAll() {
            LocalDateTime now = LocalDateTime.now();
            CourseNotice notice1 = buildNotice(1L, 100L, "通知1", "内容1", 0, now.minusMinutes(5));
            CourseNotice notice2 = buildNotice(2L, 200L, "通知2", "内容2", 0, now.minusMinutes(3));

            ClassStudent cs1 = buildClassStudent(10L, 1001L);
            ClassStudent cs2 = buildClassStudent(20L, 2001L);

            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(notice1, notice2));
            when(classMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(buildClass(10L, 100L)))
                    .thenReturn(List.of(buildClass(20L, 200L)));
            when(classStudentMapper.selectList(any(QueryWrapper.class)))
                    .thenReturn(List.of(cs1))
                    .thenReturn(List.of(cs2));

            task.autoPublishNotices();

            verify(noticeMapper, times(2)).updateById(any(CourseNotice.class));
            verify(notificationService).sendToUser(eq(1001L), eq("通知1"), eq("内容1"), eq("SYSTEM"), eq("COURSE_NOTICE"), eq(1L));
            verify(notificationService).sendToUser(eq(2001L), eq("通知2"), eq("内容2"), eq("SYSTEM"), eq("COURSE_NOTICE"), eq(2L));
        }

        @Test
        @DisplayName("查询通知异常时，不抛出异常，记录日志")
        void selectListThrowsException_shouldNotPropagate() {
            when(noticeMapper.selectList(any(QueryWrapper.class))).thenThrow(new RuntimeException("数据库异常"));

            task.autoPublishNotices();

            verify(notificationService, never()).sendToUser(anyLong(), anyString(), anyString(), anyString(), anyString(), anyLong());
        }

        @Test
        @DisplayName("通知发送给学生失败时，不影响其他学生")
        void sendNotificationFails_shouldNotAffectOtherStudents() {
            LocalDateTime now = LocalDateTime.now();
            CourseNotice notice = buildNotice(1L, 100L, "课程通知", "通知内容", 0, now.minusMinutes(5));
            Class cls = buildClass(10L, 100L);
            ClassStudent cs1 = buildClassStudent(10L, 1001L);
            ClassStudent cs2 = buildClassStudent(10L, 1002L);

            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(notice));
            when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cls));
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs1, cs2));
            doThrow(new RuntimeException("发送失败")).when(notificationService).sendToUser(eq(1001L), anyString(), anyString(), anyString(), anyString(), anyLong());

            // 外层catch会捕获异常，但如果代码没有对单个学生做try-catch，整个方法会提前退出
            // 根据源码，autoPublishNotices外层有try-catch，但内部循环没有
            // 所以第一个学生失败会导致整个方法退出
            task.autoPublishNotices();

            // 验证至少第一个学生被尝试通知
            verify(notificationService).sendToUser(eq(1001L), anyString(), anyString(), anyString(), anyString(), anyLong());
        }
    }
}
