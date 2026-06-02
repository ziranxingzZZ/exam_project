package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.mapper.ClassMapper;
import com.example.backend.mapper.ClassStudentMapper;
import com.example.backend.mapper.CourseNoticeMapper;
import com.example.backend.mapper.CourseNoticeReadMapper;
import com.example.backend.mapper.CourseOutlineMapper;
import com.example.backend.mapper.KnowledgePointMapper;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseExtendedServiceTest {

    @Mock private CourseOutlineMapper outlineMapper;
    @Mock private KnowledgePointMapper knowledgePointMapper;
    @Mock private CourseNoticeMapper noticeMapper;
    @Mock private CourseNoticeReadMapper noticeReadMapper;
    @Mock private CourseService courseService;
    @Mock private ClassMapper classMapper;
    @Mock private ClassStudentMapper classStudentMapper;

    @InjectMocks
    private CourseExtendedService service;

    private ExamUserDetails adminActor;
    private ExamUserDetails teacherActor;
    private ExamUserDetails studentActor;
    private Course testCourse;

    @BeforeEach
    void setUp() {
        adminActor = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        teacherActor = new ExamUserDetails(2L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        studentActor = new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());

        testCourse = new Course();
        testCourse.setId(100L);
        testCourse.setName("测试课程");
        testCourse.setCode("TEST101");
        testCourse.setDeleted(0);
    }

    // ==================== 大纲相关 ====================

    @Nested
    @DisplayName("课程大纲管理")
    class OutlineTests {

        @Test
        @DisplayName("管理员创建大纲 - 成功")
        void createOutline_asAdmin_shouldInsert() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(outlineMapper.insert(any(CourseOutline.class))).thenReturn(1);

            CourseOutline result = service.createOutline(adminActor, 100L, "第一章", "内容", "v1");

            assertNotNull(result);
            assertEquals(100L, result.getCourseId());
            assertEquals("第一章", result.getTitle());
            assertEquals("内容", result.getContent());
            assertEquals("v1", result.getVersion());
            assertEquals(1L, result.getCreatedBy());
            verify(outlineMapper).insert(any(CourseOutline.class));
        }

        @Test
        @DisplayName("教师创建大纲 - 有权限时成功")
        void createOutline_asTeacherWithPermission_shouldInsert() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(courseService.getTeacherIdsForCourse(100L)).thenReturn(List.of(2L));
            when(outlineMapper.insert(any(CourseOutline.class))).thenReturn(1);

            CourseOutline result = service.createOutline(teacherActor, 100L, "第二章", "内容2", "v2");

            assertNotNull(result);
            assertEquals("第二章", result.getTitle());
            verify(outlineMapper).insert(any(CourseOutline.class));
        }

        @Test
        @DisplayName("学生创建大纲 - 无权限抛异常")
        void createOutline_asStudent_shouldThrow() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.createOutline(studentActor, 100L, "标题", "内容", "v1"));
            assertTrue(ex.getMessage().contains("无权管理该课程"));
        }

        @Test
        @DisplayName("更新大纲 - 成功")
        void updateOutline_shouldUpdate() {
            CourseOutline outline = new CourseOutline();
            outline.setId(1L);
            outline.setCourseId(100L);
            outline.setTitle("旧标题");
            when(outlineMapper.selectById(1L)).thenReturn(outline);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(outlineMapper.updateById(any(CourseOutline.class))).thenReturn(1);

            CourseOutline result = service.updateOutline(adminActor, 1L, "新标题", "新内容", "v2");

            assertEquals("新标题", result.getTitle());
            assertEquals("新内容", result.getContent());
            assertEquals("v2", result.getVersion());
            verify(outlineMapper).updateById(any(CourseOutline.class));
        }

        @Test
        @DisplayName("更新不存在的大纲 - 抛异常")
        void updateOutline_nonExistent_shouldThrow() {
            when(outlineMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.updateOutline(adminActor, 999L, "标题", "内容", "v1"));
            assertTrue(ex.getMessage().contains("课程大纲不存在"));
        }

        @Test
        @DisplayName("删除大纲 - 成功")
        void deleteOutline_shouldDelete() {
            CourseOutline outline = new CourseOutline();
            outline.setId(1L);
            outline.setCourseId(100L);
            when(outlineMapper.selectById(1L)).thenReturn(outline);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(outlineMapper.deleteById(1L)).thenReturn(1);

            service.deleteOutline(adminActor, 1L);

            verify(outlineMapper).deleteById(1L);
        }

        @Test
        @DisplayName("查询课程大纲列表 - 管理员可查看")
        void listOutlinesForCourse_asAdmin_shouldReturn() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            CourseOutline o1 = new CourseOutline();
            o1.setId(1L);
            o1.setCourseId(100L);
            when(outlineMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(o1));

            List<CourseOutline> result = service.listOutlinesForCourse(adminActor, 100L);

            assertEquals(1, result.size());
            verify(outlineMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("查询课程大纲列表 - 学生无权限抛异常")
        void listOutlinesForCourse_asStudentNoPermission_shouldThrow() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.listOutlinesForCourse(studentActor, 100L));
            assertTrue(ex.getMessage().contains("无权查看该课程大纲"));
        }
    }

    // ==================== 知识点相关 ====================

    @Nested
    @DisplayName("知识点管理")
    class KnowledgePointTests {

        @Test
        @DisplayName("创建知识点 - 成功")
        void createKnowledgePoint_shouldInsert() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(knowledgePointMapper.insert(any(KnowledgePoint.class))).thenReturn(1);

            KnowledgePoint result = service.createKnowledgePoint(adminActor, 100L, null, "知识点1", "描述", 1);

            assertNotNull(result);
            assertEquals(100L, result.getCourseId());
            assertEquals("知识点1", result.getName());
            assertEquals("描述", result.getDescription());
            assertEquals(1, result.getOrderIndex());
            verify(knowledgePointMapper).insert(any(KnowledgePoint.class));
        }

        @Test
        @DisplayName("创建知识点 - orderIndex为null时默认0")
        void createKnowledgePoint_nullOrderIndex_shouldDefaultZero() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(knowledgePointMapper.insert(any(KnowledgePoint.class))).thenReturn(1);

            KnowledgePoint result = service.createKnowledgePoint(adminActor, 100L, null, "知识点", "描述", null);

            assertEquals(0, result.getOrderIndex());
        }

        @Test
        @DisplayName("更新知识点 - 成功")
        void updateKnowledgePoint_shouldUpdate() {
            KnowledgePoint kp = new KnowledgePoint();
            kp.setId(1L);
            kp.setCourseId(100L);
            kp.setName("旧名称");
            when(knowledgePointMapper.selectById(1L)).thenReturn(kp);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(knowledgePointMapper.updateById(any(KnowledgePoint.class))).thenReturn(1);

            KnowledgePoint result = service.updateKnowledgePoint(adminActor, 1L, 10L, "新名称", "新描述", 2);

            assertEquals("新名称", result.getName());
            assertEquals(10L, result.getParentId());
            assertEquals(2, result.getOrderIndex());
            verify(knowledgePointMapper).updateById(any(KnowledgePoint.class));
        }

        @Test
        @DisplayName("更新不存在的知识点 - 抛异常")
        void updateKnowledgePoint_nonExistent_shouldThrow() {
            when(knowledgePointMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.updateKnowledgePoint(adminActor, 999L, null, "名称", "描述", 0));
            assertTrue(ex.getMessage().contains("知识点不存在"));
        }

        @Test
        @DisplayName("删除知识点 - 同时删除子知识点")
        void deleteKnowledgePoint_shouldDeleteChildrenAndSelf() {
            KnowledgePoint kp = new KnowledgePoint();
            kp.setId(1L);
            kp.setCourseId(100L);
            when(knowledgePointMapper.selectById(1L)).thenReturn(kp);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(knowledgePointMapper.delete(any(QueryWrapper.class))).thenReturn(2);
            when(knowledgePointMapper.deleteById(1L)).thenReturn(1);

            service.deleteKnowledgePoint(adminActor, 1L);

            verify(knowledgePointMapper).delete(argThat(qw -> true));
            verify(knowledgePointMapper).deleteById(1L);
        }

        @Test
        @DisplayName("查询知识点列表 - 教师有权限可查看")
        void listKnowledgePointsForCourse_asTeacherWithPermission_shouldReturn() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(courseService.getTeacherIdsForCourse(100L)).thenReturn(List.of(2L));
            KnowledgePoint kp = new KnowledgePoint();
            kp.setId(1L);
            kp.setCourseId(100L);
            when(knowledgePointMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(kp));

            List<KnowledgePoint> result = service.listKnowledgePointsForCourse(teacherActor, 100L);

            assertEquals(1, result.size());
        }

        @Test
        @DisplayName("查询知识点列表 - 学生无权限抛异常")
        void listKnowledgePointsForCourse_asStudentNoPermission_shouldThrow() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.listKnowledgePointsForCourse(studentActor, 100L));
            assertTrue(ex.getMessage().contains("无权查看该课程知识点"));
        }
    }

    // ==================== 通知相关 ====================

    @Nested
    @DisplayName("课程通知管理")
    class NoticeTests {

        @Test
        @DisplayName("创建通知 - 成功，默认未发布")
        void createNotice_shouldInsertAsDraft() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(noticeMapper.insert(any(CourseNotice.class))).thenReturn(1);

            CourseNotice result = service.createNotice(adminActor, 100L, "通知标题", "通知内容",
                    "INFO", null, null);

            assertNotNull(result);
            assertEquals(100L, result.getCourseId());
            assertEquals("通知标题", result.getTitle());
            assertEquals("通知内容", result.getContent());
            assertEquals("INFO", result.getNoticeType());
            assertEquals("NORMAL", result.getPriority());
            assertEquals(0, result.getPublished());
            assertEquals(1L, result.getCreatedBy());
            verify(noticeMapper).insert(any(CourseNotice.class));
        }

        @Test
        @DisplayName("创建通知 - 指定优先级")
        void createNotice_withPriority_shouldUseGivenPriority() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(noticeMapper.insert(any(CourseNotice.class))).thenReturn(1);

            CourseNotice result = service.createNotice(adminActor, 100L, "紧急通知", "内容",
                    "URGENT", "HIGH", null);

            assertEquals("HIGH", result.getPriority());
        }

        @Test
        @DisplayName("创建通知 - 无权限抛异常")
        void createNotice_noPermission_shouldThrow() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.createNotice(studentActor, 100L, "标题", "内容", "INFO", null, null));
            assertTrue(ex.getMessage().contains("无权管理该课程"));
        }

        @Test
        @DisplayName("更新通知 - 成功")
        void updateNotice_shouldUpdate() {
            CourseNotice notice = new CourseNotice();
            notice.setId(1L);
            notice.setCourseId(100L);
            notice.setTitle("旧标题");
            when(noticeMapper.selectById(1L)).thenReturn(notice);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(noticeMapper.updateById(any(CourseNotice.class))).thenReturn(1);

            CourseNotice result = service.updateNotice(adminActor, 1L, "新标题", "新内容",
                    "URGENT", "HIGH", LocalDateTime.now());

            assertEquals("新标题", result.getTitle());
            assertEquals("新内容", result.getContent());
            assertEquals("URGENT", result.getNoticeType());
            assertEquals("HIGH", result.getPriority());
            verify(noticeMapper).updateById(any(CourseNotice.class));
        }

        @Test
        @DisplayName("更新不存在的通知 - 抛异常")
        void updateNotice_nonExistent_shouldThrow() {
            when(noticeMapper.selectById(999L)).thenReturn(null);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> service.updateNotice(adminActor, 999L, "标题", "内容", "INFO", null, null));
            assertTrue(ex.getMessage().contains("课程通知不存在"));
        }

        @Test
        @DisplayName("发布通知 - publishAt为null时设置为当前时间")
        void publishNotice_nullPublishAt_shouldSetNow() {
            CourseNotice notice = new CourseNotice();
            notice.setId(1L);
            notice.setCourseId(100L);
            notice.setPublished(0);
            notice.setPublishAt(null);
            when(noticeMapper.selectById(1L)).thenReturn(notice);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(noticeMapper.updateById(any(CourseNotice.class))).thenReturn(1);

            service.publishNotice(adminActor, 1L);

            verify(noticeMapper).updateById(argThat(n -> n.getPublished() == 1 && n.getPublishAt() != null));
        }

        @Test
        @DisplayName("发布通知 - publishAt已有值时保留原值")
        void publishNotice_existingPublishAt_shouldKeepOriginal() {
            LocalDateTime scheduledTime = LocalDateTime.of(2026, 6, 1, 10, 0);
            CourseNotice notice = new CourseNotice();
            notice.setId(1L);
            notice.setCourseId(100L);
            notice.setPublished(0);
            notice.setPublishAt(scheduledTime);
            when(noticeMapper.selectById(1L)).thenReturn(notice);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(noticeMapper.updateById(any(CourseNotice.class))).thenReturn(1);

            service.publishNotice(adminActor, 1L);

            verify(noticeMapper).updateById(argThat(n ->
                    n.getPublished() == 1 && n.getPublishAt().equals(scheduledTime)));
        }

        @Test
        @DisplayName("删除通知 - 成功")
        void deleteNotice_shouldDelete() {
            CourseNotice notice = new CourseNotice();
            notice.setId(1L);
            notice.setCourseId(100L);
            when(noticeMapper.selectById(1L)).thenReturn(notice);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(noticeMapper.deleteById(1L)).thenReturn(1);

            service.deleteNotice(adminActor, 1L);

            verify(noticeMapper).deleteById(1L);
        }

        @Test
        @DisplayName("查询通知列表 - 学生只能看已发布通知")
        void listNoticesForCourse_asStudent_shouldFilterPublished() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            ClassStudent cs = new ClassStudent();
            cs.setClassId(10L);
            cs.setStudentId(3L);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));
            when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            CourseNotice published = new CourseNotice();
            published.setId(1L);
            published.setPublished(1);
            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(published));

            List<CourseNotice> result = service.listNoticesForCourse(studentActor, 100L, null);

            assertEquals(1, result.size());
            verify(noticeMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("查询通知列表 - 按通知类型过滤")
        void listNoticesForCourse_withNoticeType_shouldFilter() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);

            CourseNotice n1 = new CourseNotice();
            n1.setId(1L);
            when(noticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(n1));

            List<CourseNotice> result = service.listNoticesForCourse(adminActor, 100L, "URGENT");

            assertEquals(1, result.size());
            verify(noticeMapper).selectList(any(QueryWrapper.class));
        }

        @Test
        @DisplayName("查询通知列表 - 学生无权限抛异常")
        void listNoticesForCourse_asStudentNoPermission_shouldThrow() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.listNoticesForCourse(studentActor, 100L, null));
            assertTrue(ex.getMessage().contains("无权查看该课程通知"));
        }
    }

    // ==================== 通知已读相关 ====================

    @Nested
    @DisplayName("通知已读标记")
    class NoticeReadTests {

        @Test
        @DisplayName("标记通知已读 - 首次标记插入记录")
        void markNoticeRead_firstTime_shouldInsert() {
            CourseNotice notice = new CourseNotice();
            notice.setId(1L);
            notice.setCourseId(100L);
            when(noticeMapper.selectById(1L)).thenReturn(notice);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            ClassStudent cs = new ClassStudent();
            cs.setClassId(10L);
            cs.setStudentId(3L);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));
            when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(noticeReadMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
            when(noticeReadMapper.insert(any(CourseNoticeRead.class))).thenReturn(1);

            service.markNoticeRead(studentActor, 1L);

            verify(noticeReadMapper).insert(argThat(read ->
                    read.getNoticeId().equals(1L) && read.getStudentId().equals(3L) && read.getReadAt() != null));
        }

        @Test
        @DisplayName("标记通知已读 - 已读过则不重复插入")
        void markNoticeRead_alreadyRead_shouldNotInsert() {
            CourseNotice notice = new CourseNotice();
            notice.setId(1L);
            notice.setCourseId(100L);
            when(noticeMapper.selectById(1L)).thenReturn(notice);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            ClassStudent cs = new ClassStudent();
            cs.setClassId(10L);
            cs.setStudentId(3L);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));
            when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(noticeReadMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

            service.markNoticeRead(studentActor, 1L);

            verify(noticeReadMapper, never()).insert(any(CourseNoticeRead.class));
        }

        @Test
        @DisplayName("标记通知已读 - 无权限抛异常")
        void markNoticeRead_noPermission_shouldThrow() {
            CourseNotice notice = new CourseNotice();
            notice.setId(1L);
            notice.setCourseId(100L);
            when(noticeMapper.selectById(1L)).thenReturn(notice);
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.markNoticeRead(studentActor, 1L));
            assertTrue(ex.getMessage().contains("无权查看该通知"));
        }
    }

    // ==================== 权限相关 ====================

    @Nested
    @DisplayName("权限控制")
    class PermissionTests {

        @Test
        @DisplayName("教师非课程教师 - 无权管理")
        void teacherNotInCourse_shouldThrowOnManage() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            when(courseService.getTeacherIdsForCourse(100L)).thenReturn(List.of(99L));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> service.createOutline(teacherActor, 100L, "标题", "内容", "v1"));
            assertTrue(ex.getMessage().contains("无权管理该课程"));
        }

        @Test
        @DisplayName("学生可以查看已加入课程的知识点")
        void studentEnrolled_canViewKnowledgePoints() {
            when(courseService.getByIdOrThrow(100L)).thenReturn(testCourse);
            ClassStudent cs = new ClassStudent();
            cs.setClassId(10L);
            cs.setStudentId(3L);
            when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));
            when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);
            when(knowledgePointMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

            List<KnowledgePoint> result = service.listKnowledgePointsForCourse(studentActor, 100L);

            assertNotNull(result);
            verify(knowledgePointMapper).selectList(any(QueryWrapper.class));
        }
    }
}
