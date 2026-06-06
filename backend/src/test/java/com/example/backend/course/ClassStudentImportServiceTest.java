package com.example.backend.course;

import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.dto.CreateUserRequest;
import com.example.backend.user.dto.UserResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("班级学生导入服务测试")
class ClassStudentImportServiceTest {

    @Mock
    private ClassService classService;
    @Mock
    private ExamUserService userService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private MultipartFile file;

    @InjectMocks
    private ClassStudentImportService importService;

    private ExamUserDetails teacherActor;
    private ExamUserDetails studentActor;

    @BeforeEach
    void setUp() {
        teacherActor = new ExamUserDetails(1L, "teacher1", "hash", Role.TEACHER, 1, null, List.of());
        studentActor = new ExamUserDetails(50L, "student1", "hash", Role.STUDENT, 1, null, List.of());
    }

    private ExamUser buildStudent(Long id, String username, String realName) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setRealName(realName);
        user.setRole(Role.STUDENT);
        return user;
    }

    private ExamUser buildTeacher(Long id, String username) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setRole(Role.TEACHER);
        return user;
    }

    private InputStream createExcelStream(String sheetName, String[][] data) throws IOException {
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            var sheet = workbook.createSheet(sheetName);
            // Header row
            var headerRow = sheet.createRow(0);
            headerRow.createCell(0).setCellValue("用户名");
            headerRow.createCell(1).setCellValue("密码");
            headerRow.createCell(2).setCellValue("姓名");
            headerRow.createCell(3).setCellValue("邮箱");
            // Data rows
            for (int i = 0; i < data.length; i++) {
                var row = sheet.createRow(i + 1);
                for (int j = 0; j < data[i].length; j++) {
                    if (data[i][j] != null) {
                        row.createCell(j).setCellValue(data[i][j]);
                    }
                }
            }
            var baos = new java.io.ByteArrayOutputStream();
            workbook.write(baos);
            return new ByteArrayInputStream(baos.toByteArray());
        }
    }

    @Nested
    @DisplayName("导入学生到班级")
    class ImportStudentsToClass {

        @Test
        @DisplayName("成功导入已存在的学生")
        void importExistingStudents() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());

            ExamUser student = buildStudent(10L, "stu1", "张三");
            when(userService.getByUsername("stu1")).thenReturn(student);
            doNothing().when(classService).addStudentToClass(anyLong(), anyLong());

            InputStream is = createExcelStream("学生", new String[][]{{"stu1", "123456", "张三", "zhang@test.com"}});
            when(file.getInputStream()).thenReturn(is);

            var result = importService.importStudentsToClass(teacherActor, 1L, file, false);

            assertEquals(1, result.total());
            assertEquals(1, result.successCount());
            assertEquals(0, result.failCount());
        }

        @Test
        @DisplayName("用户名为空时记录错误")
        void emptyUsernameRecordsError() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());

            InputStream is = createExcelStream("学生", new String[][]{{"", "123456", "张三", "zhang@test.com"}});
            when(file.getInputStream()).thenReturn(is);

            var result = importService.importStudentsToClass(teacherActor, 1L, file, false);

            assertEquals(1, result.total());
            assertEquals(0, result.successCount());
            assertTrue(result.errors().stream().anyMatch(e -> e.contains("用户名不能为空")));
        }

        @Test
        @DisplayName("用户不存在且不自动创建时记录错误")
        void userNotFoundWithoutAutoCreate() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());

            when(userService.getByUsername("unknown")).thenThrow(new RuntimeException("用户不存在"));

            InputStream is = createExcelStream("学生", new String[][]{{"unknown", "123456", "未知", "unknown@test.com"}});
            when(file.getInputStream()).thenReturn(is);

            var result = importService.importStudentsToClass(teacherActor, 1L, file, false);

            assertTrue(result.errors().stream().anyMatch(e -> e.contains("用户不存在")));
        }

        @Test
        @DisplayName("用户不存在且自动创建时创建新学生")
        void userNotFoundWithAutoCreate() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());

            when(userService.getByUsername("newstu")).thenThrow(new RuntimeException("用户不存在"));

            UserResponse userResp = new UserResponse(20L, "newstu", Role.STUDENT, "新学生", null, "new@test.com", null, null, 1);
            when(userService.createUser(any(CreateUserRequest.class))).thenReturn(userResp);
            ExamUser newStudent = buildStudent(20L, "newstu", "新学生");
            when(userService.getByIdOrThrow(20L)).thenReturn(newStudent);
            doNothing().when(classService).addStudentToClass(anyLong(), anyLong());

            InputStream is = createExcelStream("学生", new String[][]{{"newstu", "123456", "新学生", "new@test.com"}});
            when(file.getInputStream()).thenReturn(is);

            var result = importService.importStudentsToClass(teacherActor, 1L, file, true);

            assertEquals(1, result.total());
            assertEquals(1, result.successCount());
            assertEquals(1, result.createdCount());
        }

        @Test
        @DisplayName("非学生角色用户导入时记录错误")
        void nonStudentRoleRecordsError() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());

            ExamUser teacher = buildTeacher(10L, "teacher1");
            when(userService.getByUsername("teacher1")).thenReturn(teacher);

            InputStream is = createExcelStream("学生", new String[][]{{"teacher1", "123456", "老师", "t@test.com"}});
            when(file.getInputStream()).thenReturn(is);

            var result = importService.importStudentsToClass(teacherActor, 1L, file, false);

            assertTrue(result.errors().stream().anyMatch(e -> e.contains("不是学生角色")));
        }

        @Test
        @DisplayName("自动创建时密码为空使用默认密码123456")
        void autoCreateWithEmptyPassword() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());

            when(userService.getByUsername("newstu")).thenThrow(new RuntimeException("用户不存在"));

            UserResponse userResp = new UserResponse(20L, "newstu", Role.STUDENT, "新学生", null, null, null, null, 1);
            when(userService.createUser(any(CreateUserRequest.class))).thenReturn(userResp);
            ExamUser newStudent = buildStudent(20L, "newstu", "新学生");
            when(userService.getByIdOrThrow(20L)).thenReturn(newStudent);
            doNothing().when(classService).addStudentToClass(anyLong(), anyLong());

            // 密码列留空
            InputStream is = createExcelStream("学生", new String[][]{{"newstu", null, "新学生", null}});
            when(file.getInputStream()).thenReturn(is);

            var result = importService.importStudentsToClass(teacherActor, 1L, file, true);

            assertEquals(1, result.successCount());
            verify(userService).createUser(argThat(req -> "123456".equals(req.password())));
        }

        @Test
        @DisplayName("文件读取失败时记录错误")
        void fileReadFailure() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());
            when(file.getInputStream()).thenThrow(new IOException("文件损坏"));

            var result = importService.importStudentsToClass(teacherActor, 1L, file, false);

            assertTrue(result.errors().stream().anyMatch(e -> e.contains("文件读取失败")));
        }

        @Test
        @DisplayName("空Excel文件导入返回0条记录")
        void emptyExcelFile() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());

            InputStream is = createExcelStream("学生", new String[][]{});
            when(file.getInputStream()).thenReturn(is);

            var result = importService.importStudentsToClass(teacherActor, 1L, file, false);

            assertEquals(0, result.total());
            assertEquals(0, result.successCount());
        }

        @Test
        @DisplayName("多行数据混合成功和失败")
        void mixedSuccessAndFailure() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());

            ExamUser student = buildStudent(10L, "stu1", "张三");
            when(userService.getByUsername("stu1")).thenReturn(student);
            doNothing().when(classService).addStudentToClass(anyLong(), anyLong());

            when(userService.getByUsername("unknown")).thenThrow(new RuntimeException("用户不存在"));

            InputStream is = createExcelStream("学生", new String[][]{
                    {"stu1", "123456", "张三", "z@test.com"},
                    {"", "123456", "空名", "e@test.com"},
                    {"unknown", "123456", "未知", "u@test.com"}
            });
            when(file.getInputStream()).thenReturn(is);

            var result = importService.importStudentsToClass(teacherActor, 1L, file, false);

            assertEquals(3, result.total());
            assertEquals(1, result.successCount());
            assertEquals(2, result.failCount());
        }

        @Test
        @DisplayName("通过数字ID查找用户成功")
        void findUserByNumericId() throws IOException {
            Class clazz = new Class();
            clazz.setId(1L);
            when(classService.getByIdOrThrow(1L)).thenReturn(clazz);
            doNothing().when(classService).assertCanViewClass(any(), anyLong());

            ExamUser student = buildStudent(10L, "stu1", "张三");
            when(userService.getByIdOrThrow(10L)).thenReturn(student);
            doNothing().when(classService).addStudentToClass(anyLong(), anyLong());

            // 创建一个数字ID的Excel
            try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
                var sheet = workbook.createSheet("学生");
                var headerRow = sheet.createRow(0);
                headerRow.createCell(0).setCellValue("用户名");
                headerRow.createCell(1).setCellValue("密码");
                headerRow.createCell(2).setCellValue("姓名");
                headerRow.createCell(3).setCellValue("邮箱");
                var dataRow = sheet.createRow(1);
                dataRow.createCell(0).setCellValue(10); // 数字ID
                dataRow.createCell(1).setCellValue("123456");
                dataRow.createCell(2).setCellValue("张三");
                dataRow.createCell(3).setCellValue("z@test.com");
                var baos = new java.io.ByteArrayOutputStream();
                workbook.write(baos);
                when(file.getInputStream()).thenReturn(new ByteArrayInputStream(baos.toByteArray()));
            }

            var result = importService.importStudentsToClass(teacherActor, 1L, file, false);

            assertEquals(1, result.successCount());
        }
    }
}
