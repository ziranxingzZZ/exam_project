package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.course.dto.CreateCourseRequest;
import com.example.backend.course.dto.UpdateCourseRequest;
import com.example.backend.exam.ExamClass;
import com.example.backend.mapper.*;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock private CourseMapper courseMapper;
    @Mock private CourseTeacherMapper courseTeacherMapper;
    @Mock private ClassMapper classMapper;
    @Mock private ClassStudentMapper classStudentMapper;
    @Mock private ClassGroupMapper classGroupMapper;
    @Mock private ClassGroupMemberMapper classGroupMemberMapper;
    @Mock private CourseOutlineMapper courseOutlineMapper;
    @Mock private KnowledgePointMapper knowledgePointMapper;
    @Mock private CourseNoticeMapper courseNoticeMapper;
    @Mock private CourseNoticeReadMapper courseNoticeReadMapper;
    @Mock private ExamClassMapper examClassMapper;

    @InjectMocks
    private CourseService courseService;

    private ExamUserDetails adminActor;
    private ExamUserDetails teacherActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() {
        adminActor = new ExamUserDetails(1L, "admin", "hash", Role.SUPER_ADMIN, 1, null, List.of());
        teacherActor = new ExamUserDetails(2L, "teacher", "hash", Role.TEACHER, 1, null, List.of());
        studentActor = new ExamUserDetails(3L, "student", "hash", Role.STUDENT, 1, null, List.of());
    }

    // ---- create ----

    @Test
    void create_asAdmin_shouldCreateCourse() {
        CreateCourseRequest request = new CreateCourseRequest("Math", "MATH101", "desc", 3, true);
        when(courseMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(courseMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
        when(courseMapper.insert(any(Course.class))).thenReturn(1);

        Course result = courseService.create(adminActor, request);

        assertNotNull(result);
        assertEquals("Math", result.getName());
        assertEquals("MATH101", result.getCode());
        assertEquals(1, result.getPublished());
        assertEquals(0, result.getDeleted());
        verify(courseMapper).insert(any(Course.class));
        // Admin should NOT be added as teacher
        verify(courseTeacherMapper, never()).insert(any());
    }

    @Test
    void create_asTeacher_shouldAutoAssignTeacher() {
        CreateCourseRequest request = new CreateCourseRequest("Physics", "PHY101", "desc", 4, false);
        when(courseMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(courseMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
        when(courseMapper.insert(any(Course.class))).thenReturn(1);
        when(courseTeacherMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(courseTeacherMapper.insert(any(CourseTeacher.class))).thenReturn(1);

        Course result = courseService.create(teacherActor, request);

        assertNotNull(result);
        assertEquals(0, result.getPublished());
        verify(courseTeacherMapper).insert(any(CourseTeacher.class));
    }

    @Test
    void create_duplicateCode_shouldThrow() {
        CreateCourseRequest request = new CreateCourseRequest("Math", "MATH101", "desc", 3, null);
        when(courseMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> courseService.create(adminActor, request));
        assertTrue(ex.getMessage().contains("课程编码已存在"));
    }

    @Test
    void create_byStudent_shouldThrow() {
        CreateCourseRequest request = new CreateCourseRequest("Math", "MATH101", "desc", 3, null);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> courseService.create(studentActor, request));
        assertTrue(ex.getMessage().contains("权限不足"));
    }

    @Test
    void create_reviveDeletedCourse_shouldDeleteOldFirst() {
        CreateCourseRequest request = new CreateCourseRequest("Math", "MATH101", "desc", 3, null);
        Course deletedCourse = new Course();
        deletedCourse.setId(99L);
        deletedCourse.setCode("MATH101");
        deletedCourse.setDeleted(1);

        // First selectCount for code uniqueness check returns 0
        when(courseMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(courseMapper.selectOne(any(QueryWrapper.class))).thenReturn(deletedCourse);
        when(courseMapper.deleteById(99L)).thenReturn(1);
        when(courseMapper.insert(any(Course.class))).thenReturn(1);

        Course result = courseService.create(adminActor, request);

        verify(courseMapper).deleteById(99L);
        verify(courseMapper).insert(any(Course.class));
    }

    // ---- update ----

    @Test
    void update_asAdmin_shouldUpdateFields() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseMapper.selectById(1L)).thenReturn(course);
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);

        UpdateCourseRequest request = new UpdateCourseRequest("Advanced Math", null, "new desc", 4);
        Course result = courseService.update(adminActor, 1L, request);

        assertEquals("Advanced Math", result.getName());
        assertEquals("new desc", result.getDescription());
        assertEquals(4, result.getCredit());
        verify(courseMapper).updateById(any(Course.class));
    }

    @Test
    void update_duplicateCode_shouldThrow() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseMapper.selectById(1L)).thenReturn(course);
        when(courseMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

        UpdateCourseRequest request = new UpdateCourseRequest(null, "PHY101", null, null);
        assertThrows(IllegalArgumentException.class,
                () -> courseService.update(adminActor, 1L, request));
    }

    @Test
    void update_byStudent_shouldThrow() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> courseService.update(studentActor, 1L, new UpdateCourseRequest("x", null, null, null)));
        assertTrue(ex.getMessage().contains("权限不足"));
    }

    @Test
    void update_nonExistentCourse_shouldThrow() {
        when(courseMapper.selectById(999L)).thenReturn(null);

        assertThrows(IllegalArgumentException.class,
                () -> courseService.update(adminActor, 999L, new UpdateCourseRequest("x", null, null, null)));
    }

    // ---- delete ----

    @Test
    void delete_asAdmin_shouldSoftDeleteCourse() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseMapper.selectById(1L)).thenReturn(course);
        when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);
        when(courseOutlineMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(knowledgePointMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(courseNoticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
        when(courseNoticeMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(courseTeacherMapper.delete(any(QueryWrapper.class))).thenReturn(0);

        courseService.delete(adminActor, 1L);

        verify(courseMapper).updateById(argThat(c -> c.getDeleted() == 1));
        verify(courseTeacherMapper).delete(any(QueryWrapper.class));
    }

    @Test
    void delete_withClasses_shouldCascadeSoftDeleteClasses() {
        Course course = buildCourse(1L, "Math", "MATH101");
        Class clazz = new Class();
        clazz.setId(10L);
        clazz.setCourseId(1L);
        clazz.setDeleted(0);

        when(courseMapper.selectById(1L)).thenReturn(course);
        when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(clazz));
        when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(classGroupMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
        when(classGroupMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(examClassMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(classMapper.updateById(any(Class.class))).thenReturn(1);
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);
        when(courseOutlineMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(knowledgePointMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(courseNoticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
        when(courseNoticeMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(courseTeacherMapper.delete(any(QueryWrapper.class))).thenReturn(0);

        courseService.delete(adminActor, 1L);

        verify(classMapper).updateById(argThat(c -> c.getDeleted() == 1));
        verify(classStudentMapper).delete(any(QueryWrapper.class));
    }

    @Test
    void delete_withNotices_shouldDeleteNoticeReads() {
        Course course = buildCourse(1L, "Math", "MATH101");
        CourseNotice notice = new CourseNotice();
        notice.setId(50L);

        when(courseMapper.selectById(1L)).thenReturn(course);
        when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);
        when(courseOutlineMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(knowledgePointMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(courseNoticeMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(notice));
        when(courseNoticeReadMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(courseNoticeMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(courseTeacherMapper.delete(any(QueryWrapper.class))).thenReturn(0);

        courseService.delete(adminActor, 1L);

        verify(courseNoticeReadMapper).delete(any(QueryWrapper.class));
        verify(courseNoticeMapper).delete(any(QueryWrapper.class));
    }

    // ---- getByIdOrThrow ----

    @Test
    void getByIdOrThrow_existingCourse_shouldReturn() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseMapper.selectById(1L)).thenReturn(course);

        Course result = courseService.getByIdOrThrow(1L);
        assertEquals("Math", result.getName());
    }

    @Test
    void getByIdOrThrow_nonExistent_shouldThrow() {
        when(courseMapper.selectById(999L)).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> courseService.getByIdOrThrow(999L));
    }

    @Test
    void getByIdOrThrow_deletedCourse_shouldThrow() {
        Course course = buildCourse(1L, "Math", "MATH101");
        course.setDeleted(1);
        when(courseMapper.selectById(1L)).thenReturn(course);

        assertThrows(IllegalArgumentException.class, () -> courseService.getByIdOrThrow(1L));
    }

    // ---- listForActor ----

    @Test
    void listForActor_asAdmin_shouldReturnAllCourses() {
        Course c1 = buildCourse(1L, "Math", "MATH101");
        when(courseMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(c1));

        List<Course> result = courseService.listForActor(adminActor);
        assertEquals(1, result.size());
    }

    @Test
    void listForActor_asTeacher_shouldReturnOnlyAssignedCourses() {
        CourseTeacher ct = new CourseTeacher();
        ct.setCourseId(1L);
        ct.setTeacherId(2L);
        when(courseTeacherMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(ct));

        Course c1 = buildCourse(1L, "Math", "MATH101");
        when(courseMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(c1));

        List<Course> result = courseService.listForActor(teacherActor);
        assertEquals(1, result.size());
    }

    @Test
    void listForActor_asTeacher_noCourses_shouldReturnEmpty() {
        when(courseTeacherMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        List<Course> result = courseService.listForActor(teacherActor);
        assertTrue(result.isEmpty());
    }

    @Test
    void listForActor_asStudent_shouldReturnEnrolledCourses() {
        ClassStudent cs = new ClassStudent();
        cs.setClassId(10L);
        cs.setStudentId(3L);
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));

        Class clazz = new Class();
        clazz.setId(10L);
        clazz.setCourseId(1L);
        clazz.setDeleted(0);
        when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(clazz));

        Course c1 = buildCourse(1L, "Math", "MATH101");
        when(courseMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(c1));

        List<Course> result = courseService.listForActor(studentActor);
        assertEquals(1, result.size());
    }

    @Test
    void listForActor_asStudent_noEnrollments_shouldReturnEmpty() {
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        List<Course> result = courseService.listForActor(studentActor);
        assertTrue(result.isEmpty());
    }

    // ---- addTeacherToCourse ----

    @Test
    void addTeacherToCourse_newAssignment_shouldInsert() {
        when(courseTeacherMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(courseTeacherMapper.insert(any(CourseTeacher.class))).thenReturn(1);

        courseService.addTeacherToCourse(1L, 2L);
        verify(courseTeacherMapper).insert(any(CourseTeacher.class));
    }

    @Test
    void addTeacherToCourse_alreadyExists_shouldNotInsert() {
        when(courseTeacherMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

        courseService.addTeacherToCourse(1L, 2L);
        verify(courseTeacherMapper, never()).insert(any());
    }

    // ---- removeTeacherFromCourse ----

    @Test
    void removeTeacherFromCourse_shouldDelete() {
        when(courseTeacherMapper.delete(any(QueryWrapper.class))).thenReturn(1);

        courseService.removeTeacherFromCourse(1L, 2L);
        verify(courseTeacherMapper).delete(any(QueryWrapper.class));
    }

    // ---- getTeacherIdsForCourse ----

    @Test
    void getTeacherIdsForCourse_shouldReturnIds() {
        CourseTeacher ct1 = new CourseTeacher();
        ct1.setCourseId(1L);
        ct1.setTeacherId(10L);
        CourseTeacher ct2 = new CourseTeacher();
        ct2.setCourseId(1L);
        ct2.setTeacherId(20L);
        when(courseTeacherMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(ct1, ct2));

        List<Long> ids = courseService.getTeacherIdsForCourse(1L);
        assertEquals(List.of(10L, 20L), ids);
    }

    @Test
    void getTeacherIdsForCourse_nullCourseId_shouldReturnEmpty() {
        List<Long> ids = courseService.getTeacherIdsForCourse(null);
        assertTrue(ids.isEmpty());
    }

    // ---- publishCourse / unpublishCourse ----

    @Test
    void publishCourse_shouldSetPublished() {
        Course course = buildCourse(1L, "Math", "MATH101");
        course.setPublished(0);
        when(courseMapper.selectById(1L)).thenReturn(course);
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);

        courseService.publishCourse(adminActor, 1L);
        verify(courseMapper).updateById(argThat(c -> c.getPublished() == 1));
    }

    @Test
    void unpublishCourse_shouldSetUnpublished() {
        Course course = buildCourse(1L, "Math", "MATH101");
        course.setPublished(1);
        when(courseMapper.selectById(1L)).thenReturn(course);
        when(courseMapper.updateById(any(Course.class))).thenReturn(1);

        courseService.unpublishCourse(adminActor, 1L);
        verify(courseMapper).updateById(argThat(c -> c.getPublished() == 0));
    }

    // ---- canViewCourse ----

    @Test
    void canViewCourse_admin_shouldReturnTrue() {
        Course course = buildCourse(1L, "Math", "MATH101");
        assertTrue(courseService.canViewCourse(adminActor, course));
    }

    @Test
    void canViewCourse_teacherAssigned_shouldReturnTrue() {
        Course course = buildCourse(1L, "Math", "MATH101");
        CourseTeacher ct = new CourseTeacher();
        ct.setCourseId(1L);
        ct.setTeacherId(2L);
        when(courseTeacherMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(ct));

        assertTrue(courseService.canViewCourse(teacherActor, course));
    }

    @Test
    void canViewCourse_teacherNotAssigned_shouldReturnFalse() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseTeacherMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        assertFalse(courseService.canViewCourse(teacherActor, course));
    }

    @Test
    void canViewCourse_studentEnrolled_shouldReturnTrue() {
        Course course = buildCourse(1L, "Math", "MATH101");
        ClassStudent cs = new ClassStudent();
        cs.setClassId(10L);
        cs.setStudentId(3L);
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));
        when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

        assertTrue(courseService.canViewCourse(studentActor, course));
    }

    @Test
    void canViewCourse_studentNotEnrolled_shouldReturnFalse() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        assertFalse(courseService.canViewCourse(studentActor, course));
    }

    // ---- assertCanViewCourse ----

    @Test
    void assertCanViewCourse_unauthorized_shouldThrow() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseTeacherMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        assertThrows(IllegalStateException.class,
                () -> courseService.assertCanViewCourse(teacherActor, course));
    }

    // ---- assertCanEdit (via update) ----

    @Test
    void update_teacherNotAssignedToCourse_shouldThrow() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseMapper.selectById(1L)).thenReturn(course);
        when(courseTeacherMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        assertThrows(IllegalStateException.class,
                () -> courseService.update(teacherActor, 1L, new UpdateCourseRequest("x", null, null, null)));
    }

    // ---- listForActorPaged ----

    @Test
    void listForActorPaged_asAdmin_shouldReturnPaged() {
        Course c1 = buildCourse(1L, "Math", "MATH101");
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<Course> page =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 10);
        page.setRecords(List.of(c1));
        page.setTotal(1);
        when(courseMapper.selectPage(any(), any(QueryWrapper.class))).thenReturn(page);

        var result = courseService.listForActorPaged(adminActor, 1, 10, null);
        assertTrue(result.isSuccess());
        assertEquals(1, result.getTotal());
    }

    @Test
    void listForActorPaged_asTeacher_noCourses_shouldReturnEmpty() {
        when(courseTeacherMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        var result = courseService.listForActorPaged(teacherActor, 1, 10, null);
        assertTrue(result.getRecords().isEmpty());
        assertEquals(0, result.getTotal());
    }

    @Test
    void listForActorPaged_asStudent_noEnrollments_shouldReturnEmpty() {
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        var result = courseService.listForActorPaged(studentActor, 1, 10, null);
        assertTrue(result.getRecords().isEmpty());
        assertEquals(0, result.getTotal());
    }

    // ---- helper ----

    private Course buildCourse(Long id, String name, String code) {
        Course course = new Course();
        course.setId(id);
        course.setName(name);
        course.setCode(code);
        course.setDeleted(0);
        course.setPublished(0);
        return course;
    }
}
