package com.example.backend.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.backend.common.PageResult;
import com.example.backend.course.dto.CreateClassRequest;
import com.example.backend.course.dto.UpdateClassRequest;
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
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClassServiceTest {

    @Mock private ClassMapper classMapper;
    @Mock private ClassStudentMapper classStudentMapper;
    @Mock private ClassGroupMapper classGroupMapper;
    @Mock private ClassGroupMemberMapper classGroupMemberMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseService courseService;

    @InjectMocks
    private ClassService classService;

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
    void create_asAdmin_shouldCreateClass() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.getByIdOrThrow(1L)).thenReturn(course);
        when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(classMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
        when(classMapper.insert(any(Class.class))).thenReturn(1);

        CreateClassRequest request = new CreateClassRequest("Class A", "CLS-A", 1L);
        Class result = classService.create(adminActor, request);

        assertNotNull(result);
        assertEquals("Class A", result.getName());
        assertEquals("CLS-A", result.getCode());
        assertEquals(1L, result.getCourseId());
        assertEquals(0, result.getDeleted());
        verify(classMapper).insert(any(Class.class));
    }

    @Test
    void create_asTeacher_shouldCreateIfAssigned() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.getByIdOrThrow(1L)).thenReturn(course);
        when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(2L));
        when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(classMapper.selectOne(any(QueryWrapper.class))).thenReturn(null);
        when(classMapper.insert(any(Class.class))).thenReturn(1);

        CreateClassRequest request = new CreateClassRequest("Class A", "CLS-A", 1L);
        Class result = classService.create(teacherActor, request);
        assertNotNull(result);
    }

    @Test
    void create_byStudent_shouldThrow() {
        CreateClassRequest request = new CreateClassRequest("Class A", "CLS-A", 1L);
        assertThrows(IllegalStateException.class, () -> classService.create(studentActor, request));
    }

    @Test
    void create_duplicateCode_shouldThrow() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.getByIdOrThrow(1L)).thenReturn(course);
        when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

        CreateClassRequest request = new CreateClassRequest("Class A", "CLS-A", 1L);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> classService.create(adminActor, request));
        assertTrue(ex.getMessage().contains("班级编码已存在"));
    }

    @Test
    void create_reviveDeletedClass_shouldDeleteOldFirst() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.getByIdOrThrow(1L)).thenReturn(course);
        when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

        Class deletedClass = new Class();
        deletedClass.setId(50L);
        deletedClass.setCode("CLS-A");
        deletedClass.setDeleted(1);
        when(classMapper.selectOne(any(QueryWrapper.class))).thenReturn(deletedClass);
        when(classMapper.deleteById(50L)).thenReturn(1);
        when(classMapper.insert(any(Class.class))).thenReturn(1);

        CreateClassRequest request = new CreateClassRequest("Class A", "CLS-A", 1L);
        classService.create(adminActor, request);

        verify(classMapper).deleteById(50L);
        verify(classMapper).insert(any(Class.class));
    }

    @Test
    void create_teacherNotAssignedToCourse_shouldThrow() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.getByIdOrThrow(1L)).thenReturn(course);
        when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(99L));

        CreateClassRequest request = new CreateClassRequest("Class A", "CLS-A", 1L);
        assertThrows(IllegalStateException.class, () -> classService.create(teacherActor, request));
    }

    // ---- update ----

    @Test
    void update_asAdmin_shouldUpdateFields() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(classMapper.updateById(any(Class.class))).thenReturn(1);

        UpdateClassRequest request = new UpdateClassRequest("Class B", null, null);
        Class result = classService.update(adminActor, 10L, request);

        assertEquals("Class B", result.getName());
        verify(classMapper).updateById(any(Class.class));
    }

    @Test
    void update_duplicateCode_shouldThrow() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(classMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

        UpdateClassRequest request = new UpdateClassRequest(null, "CLS-B", null);
        assertThrows(IllegalArgumentException.class,
                () -> classService.update(adminActor, 10L, request));
    }

    @Test
    void update_changeCourseWithStudents_shouldThrow() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(5L);

        UpdateClassRequest request = new UpdateClassRequest(null, null, 2L);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> classService.update(adminActor, 10L, request));
        assertTrue(ex.getMessage().contains("班级已有学生"));
    }

    @Test
    void update_changeCourseNoStudents_shouldSucceed() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        Course newCourse = buildCourse(2L, "Physics", "PHY101");
        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(courseService.getByIdOrThrow(2L)).thenReturn(newCourse);
        when(classMapper.updateById(any(Class.class))).thenReturn(1);

        UpdateClassRequest request = new UpdateClassRequest(null, null, 2L);
        Class result = classService.update(adminActor, 10L, request);

        assertEquals(2L, result.getCourseId());
    }

    @Test
    void update_byStudent_shouldThrow() {
        assertThrows(IllegalStateException.class,
                () -> classService.update(studentActor, 10L, new UpdateClassRequest("x", null, null)));
    }

    // ---- delete ----

    @Test
    void delete_asAdmin_shouldSoftDeleteClass() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(classGroupMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());
        when(classGroupMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(classMapper.updateById(any(Class.class))).thenReturn(1);

        classService.delete(adminActor, 10L);

        verify(classMapper).updateById(argThat(c -> c.getDeleted() == 1));
        verify(classStudentMapper).delete(any(QueryWrapper.class));
    }

    @Test
    void delete_withGroups_shouldDeleteGroupMembers() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        ClassGroup group = new ClassGroup();
        group.setId(100L);
        group.setClassId(10L);

        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(0);
        when(classGroupMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(group));
        when(classGroupMemberMapper.delete(any(QueryWrapper.class))).thenReturn(2);
        when(classGroupMapper.delete(any(QueryWrapper.class))).thenReturn(1);
        when(classMapper.updateById(any(Class.class))).thenReturn(1);

        classService.delete(adminActor, 10L);

        verify(classGroupMemberMapper).delete(any(QueryWrapper.class));
        verify(classGroupMapper).delete(any(QueryWrapper.class));
    }

    // ---- getByIdOrThrow ----

    @Test
    void getByIdOrThrow_existingClass_shouldReturn() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectById(10L)).thenReturn(clazz);

        Class result = classService.getByIdOrThrow(10L);
        assertEquals("Class A", result.getName());
    }

    @Test
    void getByIdOrThrow_nonExistent_shouldThrow() {
        when(classMapper.selectById(999L)).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> classService.getByIdOrThrow(999L));
    }

    @Test
    void getByIdOrThrow_deletedClass_shouldThrow() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        clazz.setDeleted(1);
        when(classMapper.selectById(10L)).thenReturn(clazz);

        assertThrows(IllegalArgumentException.class, () -> classService.getByIdOrThrow(10L));
    }

    // ---- listForActor ----

    @Test
    void listForActor_asAdmin_shouldReturnAllClasses() {
        Class c = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(c));

        List<Class> result = classService.listForActor(adminActor);
        assertEquals(1, result.size());
    }

    @Test
    void listForActor_asTeacher_shouldReturnClassesForAssignedCourses() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.listForActor(teacherActor)).thenReturn(List.of(course));

        Class c = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(c));

        List<Class> result = classService.listForActor(teacherActor);
        assertEquals(1, result.size());
    }

    @Test
    void listForActor_asTeacher_noCourses_shouldReturnEmpty() {
        when(courseService.listForActor(teacherActor)).thenReturn(List.of());

        List<Class> result = classService.listForActor(teacherActor);
        assertTrue(result.isEmpty());
    }

    @Test
    void listForActor_asStudent_shouldReturnEnrolledClasses() {
        ClassStudent cs = new ClassStudent();
        cs.setClassId(10L);
        cs.setStudentId(3L);
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));

        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        clazz.setDeleted(0);
        when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(clazz));

        List<Class> result = classService.listForActor(studentActor);
        assertEquals(1, result.size());
    }

    @Test
    void listForActor_asStudent_noEnrollments_shouldReturnEmpty() {
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        List<Class> result = classService.listForActor(studentActor);
        assertTrue(result.isEmpty());
    }

    // ---- addStudentToClass ----

    @Test
    void addStudentToClass_newStudent_shouldInsert() {
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

        classService.addStudentToClass(10L, 3L);
        verify(classStudentMapper).insert(any(ClassStudent.class));
    }

    @Test
    void addStudentToClass_alreadyExists_shouldNotInsert() {
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

        classService.addStudentToClass(10L, 3L);
        verify(classStudentMapper, never()).insert(any());
    }

    @Test
    void addStudentToClass_withActor_shouldCheckPermission() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(courseService.getByIdOrThrow(1L)).thenReturn(buildCourse(1L, "Math", "MATH101"));
        when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(2L));
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

        classService.addStudentToClass(teacherActor, 10L, 5L);
        verify(classStudentMapper).insert(any(ClassStudent.class));
    }

    // ---- removeStudentFromClass ----

    @Test
    void removeStudentFromClass_shouldDelete() {
        when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(1);

        classService.removeStudentFromClass(10L, 3L);
        verify(classStudentMapper).delete(any(QueryWrapper.class));
    }

    @Test
    void removeStudentFromClass_withActor_shouldCheckPermission() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(courseService.getByIdOrThrow(1L)).thenReturn(buildCourse(1L, "Math", "MATH101"));
        when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(2L));
        when(classStudentMapper.delete(any(QueryWrapper.class))).thenReturn(1);

        classService.removeStudentFromClass(teacherActor, 10L, 3L);
        verify(classStudentMapper).delete(any(QueryWrapper.class));
    }

    // ---- batchAddStudentsToClass ----

    @Test
    void batchAddStudentsToClass_shouldAddAll() {
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

        classService.batchAddStudentsToClass(10L, List.of(3L, 4L, 5L));
        verify(classStudentMapper, times(3)).insert(any(ClassStudent.class));
    }

    @Test
    void batchAddStudentsToClass_withActor_shouldCheckPermission() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(courseService.getByIdOrThrow(1L)).thenReturn(buildCourse(1L, "Math", "MATH101"));
        when(courseService.getTeacherIdsForCourse(1L)).thenReturn(List.of(2L));
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);
        when(classStudentMapper.insert(any(ClassStudent.class))).thenReturn(1);

        classService.batchAddStudentsToClass(teacherActor, 10L, List.of(3L, 4L));
        verify(classStudentMapper, times(2)).insert(any(ClassStudent.class));
    }

    // ---- getStudentIdsForClass ----

    @Test
    void getStudentIdsForClass_shouldReturnIds() {
        ClassStudent cs1 = new ClassStudent();
        cs1.setClassId(10L);
        cs1.setStudentId(3L);
        ClassStudent cs2 = new ClassStudent();
        cs2.setClassId(10L);
        cs2.setStudentId(4L);
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs1, cs2));

        List<Long> ids = classService.getStudentIdsForClass(10L);
        assertEquals(List.of(3L, 4L), ids);
    }

    @Test
    void getStudentIdsForClass_withActor_shouldCheckViewPermission() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectById(10L)).thenReturn(clazz);
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

        ClassStudent cs = new ClassStudent();
        cs.setClassId(10L);
        cs.setStudentId(3L);
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));

        List<Long> ids = classService.getStudentIdsForClass(studentActor, 10L);
        assertEquals(List.of(3L), ids);
    }

    // ---- canViewClass ----

    @Test
    void canViewClass_deletedClass_shouldReturnFalse() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        clazz.setDeleted(1);

        assertFalse(classService.canViewClass(adminActor, clazz));
    }

    @Test
    void canViewClass_admin_shouldReturnTrue() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        assertTrue(classService.canViewClass(adminActor, clazz));
    }

    @Test
    void canViewClass_teacherAssignedToCourse_shouldReturnTrue() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.getByIdOrThrow(1L)).thenReturn(course);
        when(courseService.canViewCourse(teacherActor, course)).thenReturn(true);

        assertTrue(classService.canViewClass(teacherActor, clazz));
    }

    @Test
    void canViewClass_studentEnrolled_shouldReturnTrue() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(1L);

        assertTrue(classService.canViewClass(studentActor, clazz));
    }

    @Test
    void canViewClass_studentNotEnrolled_shouldReturnFalse() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

        assertFalse(classService.canViewClass(studentActor, clazz));
    }

    // ---- assertCanViewClass ----

    @Test
    void assertCanViewClass_unauthorized_shouldThrow() {
        Class clazz = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classStudentMapper.selectCount(any(QueryWrapper.class))).thenReturn(0L);

        assertThrows(IllegalStateException.class,
                () -> classService.assertCanViewClass(studentActor, clazz));
    }

    // ---- listForActorPaged ----

    @Test
    void listForActorPaged_asAdmin_shouldReturnPaged() {
        Class c = buildClass(10L, "Class A", "CLS-A", 1L);
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<Class> page =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 10);
        page.setRecords(List.of(c));
        page.setTotal(1);
        when(classMapper.selectPage(any(), any(QueryWrapper.class))).thenReturn(page);

        PageResult<Class> result = classService.listForActorPaged(adminActor, 1, 10, null, null);
        assertTrue(result.isSuccess());
        assertEquals(1, result.getTotal());
    }

    @Test
    void listForActorPaged_asTeacher_noCourses_shouldReturnEmpty() {
        when(courseService.listForActor(teacherActor)).thenReturn(List.of());

        PageResult<Class> result = classService.listForActorPaged(teacherActor, 1, 10, null, null);
        assertTrue(result.getRecords().isEmpty());
        assertEquals(0, result.getTotal());
    }

    @Test
    void listForActorPaged_asStudent_noEnrollments_shouldReturnEmpty() {
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        PageResult<Class> result = classService.listForActorPaged(studentActor, 1, 10, null, null);
        assertTrue(result.getRecords().isEmpty());
        assertEquals(0, result.getTotal());
    }

    // ---- listByCourse ----

    @Test
    void listByCourse_asAdmin_shouldReturnAllClassesForCourse() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.getByIdOrThrow(1L)).thenReturn(course);

        Class c = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(c));

        List<Class> result = classService.listByCourse(adminActor, 1L);
        assertEquals(1, result.size());
    }

    @Test
    void listByCourse_asStudent_shouldReturnOnlyEnrolledClasses() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.getByIdOrThrow(1L)).thenReturn(course);

        ClassStudent cs = new ClassStudent();
        cs.setClassId(10L);
        cs.setStudentId(3L);
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(cs));

        Class c = buildClass(10L, "Class A", "CLS-A", 1L);
        when(classMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of(c));

        List<Class> result = classService.listByCourse(studentActor, 1L);
        assertEquals(1, result.size());
    }

    @Test
    void listByCourse_asStudent_noEnrollments_shouldReturnEmpty() {
        Course course = buildCourse(1L, "Math", "MATH101");
        when(courseService.getByIdOrThrow(1L)).thenReturn(course);
        when(classStudentMapper.selectList(any(QueryWrapper.class))).thenReturn(List.of());

        List<Class> result = classService.listByCourse(studentActor, 1L);
        assertTrue(result.isEmpty());
    }

    // ---- helpers ----

    private Course buildCourse(Long id, String name, String code) {
        Course course = new Course();
        course.setId(id);
        course.setName(name);
        course.setCode(code);
        course.setDeleted(0);
        course.setPublished(0);
        return course;
    }

    private Class buildClass(Long id, String name, String code, Long courseId) {
        Class clazz = new Class();
        clazz.setId(id);
        clazz.setName(name);
        clazz.setCode(code);
        clazz.setCourseId(courseId);
        clazz.setDeleted(0);
        return clazz;
    }
}
