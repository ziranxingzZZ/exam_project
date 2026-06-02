package com.example.backend.user;

import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.user.dto.BatchImportResult;
import com.example.backend.user.dto.CreateUserRequest;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserImportServiceTest {

    @Mock
    private ExamUserMapper userMapper;

    @Mock
    private ExamUserService userService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserImportService userImportService;

    // ════════════════════════════════════════════════════════════════════
    //  辅助方法
    // ════════════════════════════════════════════════════════════════════

    /**
     * 构建一个包含指定行数据的 Excel 文件（XLSX），返回 MockMultipartFile
     * 每行数据格式：[username, password, realName, email, role]
     */
    private MockMultipartFile buildExcelFile(List<List<String>> rows) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("用户导入");

            // 表头
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("用户名");
            header.createCell(1).setCellValue("密码");
            header.createCell(2).setCellValue("姓名");
            header.createCell(3).setCellValue("邮箱");
            header.createCell(4).setCellValue("角色");

            // 数据行
            for (int i = 0; i < rows.size(); i++) {
                Row row = sheet.createRow(i + 1);
                List<String> data = rows.get(i);
                for (int j = 0; j < data.size(); j++) {
                    String val = data.get(j);
                    if (val != null) {
                        row.createCell(j).setCellValue(val);
                    }
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return new MockMultipartFile(
                    "file", "import.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    out.toByteArray()
            );
        }
    }

    private List<String> row(String... values) {
        List<String> list = new ArrayList<>();
        Collections.addAll(list, values);
        return list;
    }

    /**
     * 构建一个包含数值型单元格的 Excel 文件，用于测试数值类型读取
     */
    private MockMultipartFile buildExcelFileWithNumericCell() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("用户导入");

            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("用户名");
            header.createCell(1).setCellValue("密码");
            header.createCell(2).setCellValue("姓名");
            header.createCell(3).setCellValue("邮箱");
            header.createCell(4).setCellValue("角色");

            Row dataRow = sheet.createRow(1);
            dataRow.createCell(0).setCellValue("user1");
            dataRow.createCell(1).setCellValue("pass123");
            dataRow.createCell(2).setCellValue("张三");
            dataRow.createCell(3).setCellValue("zhang@test.com");
            Cell roleCell = dataRow.createCell(4);
            roleCell.setCellValue(123);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return new MockMultipartFile(
                    "file", "import.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    out.toByteArray()
            );
        }
    }

    /**
     * 构建一个包含空行的 Excel 文件（行号不连续，中间跳过行号使getRow返回null）
     */
    private MockMultipartFile buildExcelFileWithNullRow() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("用户导入");

            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("用户名");

            // 跳过第1行（不创建），这样 sheet.getRow(1) 返回 null

            // 第2行（row index=2）数据有效
            Row row2 = sheet.createRow(2);
            row2.createCell(0).setCellValue("validUser");
            row2.createCell(1).setCellValue("pass123");
            row2.createCell(2).setCellValue("有效用户");
            row2.createCell(3).setCellValue("valid@test.com");
            row2.createCell(4).setCellValue("STUDENT");

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return new MockMultipartFile(
                    "file", "import.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    out.toByteArray()
            );
        }
    }

    // ════════════════════════════════════════════════════════════════════
    //  importUsers() 测试
    // ════════════════════════════════════════════════════════════════════

    @Nested
    @DisplayName("importUsers() - 正常导入场景")
    class ImportUsersNormalTests {

        @Test
        @DisplayName("应成功导入单条用户数据")
        void shouldImportSingleUser() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("user1", "pass123", "张三", "zhang@test.com", "STUDENT")
            ));

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(1, result.total());
            assertEquals(1, result.successCount());
            assertEquals(0, result.failureCount());
            assertTrue(result.errors().isEmpty());
            verify(userService).createUser(any(CreateUserRequest.class));
        }

        @Test
        @DisplayName("应成功导入多条用户数据")
        void shouldImportMultipleUsers() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("user1", "pass1", "张三", "zhang@test.com", "STUDENT"),
                    row("user2", "pass2", "李四", "li@test.com", "TEACHER"),
                    row("user3", "pass3", "王五", "wang@test.com", "STUDENT")
            ));

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(3, result.total());
            assertEquals(3, result.successCount());
            assertEquals(0, result.failureCount());
            verify(userService, times(3)).createUser(any(CreateUserRequest.class));
        }

        @Test
        @DisplayName("导入时应正确传递用户名、密码、角色、姓名和邮箱")
        void shouldPassCorrectFieldsToCreateUser() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("myuser", "mypass", "我的名字", "my@test.com", "TEACHER")
            ));

            userImportService.importUsers(file, "STUDENT");

            ArgumentCaptor<CreateUserRequest> captor = ArgumentCaptor.forClass(CreateUserRequest.class);
            verify(userService).createUser(captor.capture());

            CreateUserRequest req = captor.getValue();
            assertEquals("myuser", req.username());
            assertEquals("mypass", req.password());
            assertEquals("TEACHER", req.role());
            assertEquals("我的名字", req.realName());
            assertEquals("my@test.com", req.email());
        }

        @Test
        @DisplayName("用户名前后空格应被trim")
        void shouldTrimUsername() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("  spacedUser  ", "pass123", "空格用户", "spaced@test.com", "STUDENT")
            ));

            userImportService.importUsers(file, "STUDENT");

            ArgumentCaptor<CreateUserRequest> captor = ArgumentCaptor.forClass(CreateUserRequest.class);
            verify(userService).createUser(captor.capture());

            assertEquals("spacedUser", captor.getValue().username());
        }
    }

    @Nested
    @DisplayName("importUsers() - 密码默认值场景")
    class ImportUsersPasswordTests {

        @Test
        @DisplayName("密码为空时应使用默认密码123456")
        void shouldUseDefaultPasswordWhenEmpty() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("user1", "", "张三", "zhang@test.com", "STUDENT")
            ));

            userImportService.importUsers(file, "STUDENT");

            ArgumentCaptor<CreateUserRequest> captor = ArgumentCaptor.forClass(CreateUserRequest.class);
            verify(userService).createUser(captor.capture());

            assertEquals("123456", captor.getValue().password());
        }

        @Test
        @DisplayName("密码为null时应使用默认密码123456")
        void shouldUseDefaultPasswordWhenNull() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("user1", null, "张三", "zhang@test.com", "STUDENT")
            ));

            userImportService.importUsers(file, "STUDENT");

            ArgumentCaptor<CreateUserRequest> captor = ArgumentCaptor.forClass(CreateUserRequest.class);
            verify(userService).createUser(captor.capture());

            assertEquals("123456", captor.getValue().password());
        }

        @Test
        @DisplayName("密码为纯空格时应使用默认密码123456")
        void shouldUseDefaultPasswordWhenBlank() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("user1", "   ", "张三", "zhang@test.com", "STUDENT")
            ));

            userImportService.importUsers(file, "STUDENT");

            ArgumentCaptor<CreateUserRequest> captor = ArgumentCaptor.forClass(CreateUserRequest.class);
            verify(userService).createUser(captor.capture());

            assertEquals("123456", captor.getValue().password());
        }
    }

    @Nested
    @DisplayName("importUsers() - 角色默认值场景")
    class ImportUsersRoleTests {

        @Test
        @DisplayName("角色为空时应使用传入的defaultRole")
        void shouldUseDefaultRoleWhenEmpty() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("user1", "pass123", "张三", "zhang@test.com", "")
            ));

            userImportService.importUsers(file, "TEACHER");

            ArgumentCaptor<CreateUserRequest> captor = ArgumentCaptor.forClass(CreateUserRequest.class);
            verify(userService).createUser(captor.capture());

            assertEquals("TEACHER", captor.getValue().role());
        }

        @Test
        @DisplayName("角色为null时应使用传入的defaultRole")
        void shouldUseDefaultRoleWhenNull() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("user1", "pass123", "张三", "zhang@test.com", null)
            ));

            userImportService.importUsers(file, "STUDENT");

            ArgumentCaptor<CreateUserRequest> captor = ArgumentCaptor.forClass(CreateUserRequest.class);
            verify(userService).createUser(captor.capture());

            assertEquals("STUDENT", captor.getValue().role());
        }

        @Test
        @DisplayName("角色为纯空格时应使用传入的defaultRole")
        void shouldUseDefaultRoleWhenBlank() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("user1", "pass123", "张三", "zhang@test.com", "   ")
            ));

            userImportService.importUsers(file, "ADMIN");

            ArgumentCaptor<CreateUserRequest> captor = ArgumentCaptor.forClass(CreateUserRequest.class);
            verify(userService).createUser(captor.capture());

            assertEquals("ADMIN", captor.getValue().role());
        }
    }

    @Nested
    @DisplayName("importUsers() - 用户名校验场景")
    class ImportUsersUsernameValidationTests {

        @Test
        @DisplayName("用户名为空时应记录错误并跳过该行")
        void shouldRecordErrorWhenUsernameEmpty() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("", "pass123", "张三", "zhang@test.com", "STUDENT")
            ));

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(1, result.total());
            assertEquals(0, result.successCount());
            assertEquals(1, result.failureCount());
            assertEquals(1, result.errors().size());
            assertTrue(result.errors().get(0).contains("用户名不能为空"));
            verify(userService, never()).createUser(any());
        }

        @Test
        @DisplayName("用户名为纯空格时应记录错误并跳过该行")
        void shouldRecordErrorWhenUsernameBlank() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("   ", "pass123", "张三", "zhang@test.com", "STUDENT")
            ));

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(1, result.total());
            assertEquals(0, result.successCount());
            assertEquals(1, result.failureCount());
            assertTrue(result.errors().get(0).contains("用户名不能为空"));
        }

        @Test
        @DisplayName("用户名为null时应记录错误并跳过该行")
        void shouldRecordErrorWhenUsernameNull() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row(null, "pass123", "张三", "zhang@test.com", "STUDENT")
            ));

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(1, result.total());
            assertEquals(0, result.successCount());
            assertEquals(1, result.failureCount());
            assertTrue(result.errors().get(0).contains("用户名不能为空"));
        }
    }

    @Nested
    @DisplayName("importUsers() - 异常处理场景")
    class ImportUsersExceptionTests {

        @Test
        @DisplayName("createUser抛出异常时应记录错误并继续处理下一行")
        void shouldRecordErrorAndContinueWhenCreateUserThrows() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("badUser", "pass1", "坏用户", "bad@test.com", "STUDENT"),
                    row("goodUser", "pass2", "好用户", "good@test.com", "STUDENT")
            ));

            doThrow(new RuntimeException("用户名已存在"))
                    .when(userService).createUser(argThat(req -> "badUser".equals(req.username())));

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(2, result.total());
            assertEquals(1, result.successCount());
            assertEquals(1, result.failureCount());
            assertTrue(result.errors().get(0).contains("用户名已存在"));
            verify(userService, times(2)).createUser(any(CreateUserRequest.class));
        }

        @Test
        @DisplayName("文件读取失败时应记录IO错误")
        void shouldRecordIOErrorWhenFileReadFails() throws IOException {
            MockMultipartFile file = mock(MockMultipartFile.class);
            when(file.getInputStream()).thenThrow(new IOException("磁盘错误"));

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(0, result.total());
            assertEquals(0, result.successCount());
            assertEquals(0, result.failureCount());
            assertEquals(1, result.errors().size());
            assertTrue(result.errors().get(0).contains("文件读取失败"));
        }

        @Test
        @DisplayName("空Excel文件（仅表头无数据行）应返回零结果")
        void shouldReturnZeroResultForEmptyExcel() throws IOException {
            MockMultipartFile file = buildExcelFile(Collections.emptyList());

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(0, result.total());
            assertEquals(0, result.successCount());
            assertEquals(0, result.failureCount());
            assertTrue(result.errors().isEmpty());
            verify(userService, never()).createUser(any());
        }
    }

    @Nested
    @DisplayName("importUsers() - 空行跳过场景")
    class ImportUsersNullRowTests {

        @Test
        @DisplayName("遇到空行应跳过不计入总数")
        void shouldSkipNullRow() throws IOException {
            MockMultipartFile file = buildExcelFileWithNullRow();

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(1, result.total());
            assertEquals(1, result.successCount());
            assertEquals(0, result.failureCount());
            verify(userService, times(1)).createUser(any(CreateUserRequest.class));
        }
    }

    @Nested
    @DisplayName("importUsers() - 单元格类型场景")
    class ImportUsersCellTypeTests {

        @Test
        @DisplayName("数值型单元格应被正确读取为字符串")
        void shouldReadNumericCellAsString() throws IOException {
            MockMultipartFile file = buildExcelFileWithNumericCell();

            userImportService.importUsers(file, "STUDENT");

            ArgumentCaptor<CreateUserRequest> captor = ArgumentCaptor.forClass(CreateUserRequest.class);
            verify(userService).createUser(captor.capture());

            // 数值 123 应被转为 "123"
            assertEquals("123", captor.getValue().role());
        }
    }

    @Nested
    @DisplayName("importUsers() - 混合场景")
    class ImportUsersMixedTests {

        @Test
        @DisplayName("混合有效行、空用户名行、异常行应正确统计")
        void shouldHandleMixedRows() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("user1", "pass1", "张三", "z1@test.com", "STUDENT"),
                    row("", "pass2", "李四", "z2@test.com", "STUDENT"),
                    row("user3", "pass3", "王五", "z3@test.com", "STUDENT")
            ));

            doAnswer(invocation -> {
                CreateUserRequest req = invocation.getArgument(0);
                if ("user3".equals(req.username())) {
                    throw new RuntimeException("创建失败");
                }
                return null;
            }).when(userService).createUser(any(CreateUserRequest.class));

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            assertEquals(3, result.total());
            assertEquals(1, result.successCount());
            assertEquals(2, result.failureCount());
            assertTrue(result.errors().get(0).contains("用户名不能为空"));
            assertTrue(result.errors().get(1).contains("创建失败"));
        }

        @Test
        @DisplayName("错误信息应包含正确的行号")
        void shouldIncludeCorrectRowNumberInErrors() throws IOException {
            MockMultipartFile file = buildExcelFile(List.of(
                    row("", "pass1", "空用户", "z1@test.com", "STUDENT")
            ));

            BatchImportResult result = userImportService.importUsers(file, "STUDENT");

            // 第1行是表头，第2行是数据（i=1, i+1=2）
            assertTrue(result.errors().get(0).contains("第 2 行"));
        }
    }
}
