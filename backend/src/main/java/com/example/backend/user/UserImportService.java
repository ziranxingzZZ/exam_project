package com.example.backend.user;

import com.example.backend.mapper.ExamUserMapper;
import com.example.backend.user.dto.BatchImportResult;
import com.example.backend.user.dto.CreateUserRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class UserImportService {
    private final ExamUserMapper userMapper;
    private final ExamUserService userService;
    private final PasswordEncoder passwordEncoder;

    public UserImportService(ExamUserMapper userMapper, ExamUserService userService, 
                            PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public BatchImportResult importUsers(MultipartFile file, String defaultRole) {
        List<String> errors = new ArrayList<>();
        int successCount = 0;
        int total = 0;

        try (InputStream is = file.getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {

            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) {
                    continue;
                }
                total++;

                try {
                    String username = getCellValue(row, 0);
                    String password = getCellValue(row, 1);
                    String realName = getCellValue(row, 2);
                    String email = getCellValue(row, 3);
                    String role = getCellValue(row, 4);

                    if (username == null || username.trim().isEmpty()) {
                        errors.add("第 " + (i + 1) + " 行：用户名不能为空");
                        continue;
                    }

                    if (password == null || password.trim().isEmpty()) {
                        password = "123456";
                    }

                    if (role == null || role.trim().isEmpty()) {
                        role = defaultRole;
                    }

                    CreateUserRequest request = new CreateUserRequest(
                            username.trim(),
                            password,
                            role,
                            realName,
                            email
                    );

                    userService.createUser(request);
                    successCount++;
                } catch (Exception e) {
                    errors.add("第 " + (i + 1) + " 行：" + e.getMessage());
                }
            }
        } catch (IOException e) {
            log.error("Failed to read Excel file", e);
            errors.add("文件读取失败：" + e.getMessage());
        }

        return new BatchImportResult(total, successCount, total - successCount, errors);
    }

    private String getCellValue(Row row, int cellIndex) {
        Cell cell = row.getCell(cellIndex);
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.STRING) {
            return cell.getStringCellValue();
        } else if (cell.getCellType() == CellType.NUMERIC) {
            return String.valueOf((long) cell.getNumericCellValue());
        }
        return null;
    }
}
