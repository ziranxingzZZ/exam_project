package com.example.backend.course;

import com.example.backend.course.Class;
import com.example.backend.course.ClassService;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.user.ExamUser;
import com.example.backend.user.ExamUserService;
import com.example.backend.user.Role;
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
public class ClassStudentImportService {
    private final ClassService classService;
    private final ExamUserService userService;
    private final PasswordEncoder passwordEncoder;

    public ClassStudentImportService(ClassService classService,
                                      ExamUserService userService,
                                      PasswordEncoder passwordEncoder) {
        this.classService = classService;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public ClassStudentImportResult importStudentsToClass(ExamUserDetails actor, Long classId, MultipartFile file, boolean createIfNotExists) {
        Class clazz = classService.getByIdOrThrow(classId);
        classService.assertCanViewClass(actor, classId);
        List<String> errors = new ArrayList<>();
        int successCount = 0;
        int createdCount = 0;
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

                    if (username == null || username.trim().isEmpty()) {
                        errors.add("第 " + (i + 1) + " 行：用户名不能为空");
                        continue;
                    }

                    ExamUser user = null;
                    try {
                        user = userService.getByIdOrThrow(Long.parseLong(username));
                    } catch (Exception e) {
                        try {
                            user = findUserByUsername(username);
                        } catch (Exception ex) {
                            if (createIfNotExists) {
                                user = createStudentUser(username, password, realName, email);
                                createdCount++;
                            } else {
                                errors.add("第 " + (i + 1) + " 行：用户不存在");
                                continue;
                            }
                        }
                    }

                    if (user.getRole() != Role.STUDENT) {
                        errors.add("第 " + (i + 1) + " 行：该用户不是学生角色");
                        continue;
                    }

                    classService.addStudentToClass(classId, user.getId());
                    successCount++;
                } catch (Exception e) {
                    errors.add("第 " + (i + 1) + " 行：" + e.getMessage());
                }
            }
        } catch (IOException e) {
            log.error("Failed to read Excel file", e);
            errors.add("文件读取失败：" + e.getMessage());
        }

        return new ClassStudentImportResult(total, successCount, createdCount, total - successCount, errors);
    }

    private ExamUser findUserByUsername(String username) {
        return userService.getByUsername(username);
    }

    private ExamUser createStudentUser(String username, String password, String realName, String email) {
        if (password == null || password.trim().isEmpty()) {
            password = "123456";
        }
        com.example.backend.user.dto.UserResponse userResp = userService.createUser(new com.example.backend.user.dto.CreateUserRequest(
                username.trim(),
                password,
                "STUDENT",
                realName,
                email
        ));
        return userService.getByIdOrThrow(userResp.id());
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

    public record ClassStudentImportResult(
            int total,
            int successCount,
            int createdCount,
            int failCount,
            List<String> errors
    ) {}
}
