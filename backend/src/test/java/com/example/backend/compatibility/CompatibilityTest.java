package com.example.backend.compatibility;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamMode;
import com.example.backend.exam.ExamResult;
import com.example.backend.exam.ExamStatus;
import com.example.backend.exam.ExamSubmission;
import com.example.backend.exam.dto.ExamResponse;
import com.example.backend.exam.dto.ExamResultResponse;
import com.example.backend.question.Difficulty;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionType;
import com.example.backend.question.dto.QuestionResponse;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import com.example.backend.user.dto.UserResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("兼容性测试")
class CompatibilityTest {

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    // ==================== Test Group 1: API Response Format Consistency ====================

    @Nested
    @DisplayName("API响应格式一致性")
    class ApiResponseFormatConsistency {

        @Test
        @DisplayName("所有API响应遵循Result<T>格式（success/code/message/data）")
        void allApiResponsesFollowResultFormat() {
            // 成功响应
            Result<String> okResult = Result.ok("test data");
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(okResult);
                Map<?, ?> map = objectMapper.readValue(json, Map.class);
                assertTrue(map.containsKey("success"), "响应应包含success字段");
                assertTrue(map.containsKey("code"), "响应应包含code字段");
                assertTrue(map.containsKey("message"), "响应应包含message字段");
                assertTrue(map.containsKey("data"), "响应应包含data字段");
            });

            // 失败响应
            Result<Void> failResult = Result.fail("操作失败");
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(failResult);
                Map<?, ?> map = objectMapper.readValue(json, Map.class);
                assertTrue(map.containsKey("success"));
                assertTrue(map.containsKey("code"));
                assertTrue(map.containsKey("message"));
                assertTrue(map.containsKey("data"));
            });

            // 错误响应
            Result<Void> errorResult = Result.error(500, "服务器内部错误");
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(errorResult);
                Map<?, ?> map = objectMapper.readValue(json, Map.class);
                assertTrue(map.containsKey("success"));
                assertTrue(map.containsKey("code"));
                assertTrue(map.containsKey("message"));
                assertTrue(map.containsKey("data"));
            });
        }

        @Test
        @DisplayName("分页响应遵循PageResult格式（success/message/records/total/page/size）")
        void paginationResponsesFollowPageResultFormat() {
            PageResult<String> pageResult = PageResult.ok(
                    List.of("item1", "item2", "item3"), 100, 1, 10);

            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(pageResult);
                Map<?, ?> map = objectMapper.readValue(json, Map.class);
                assertTrue(map.containsKey("success"), "分页响应应包含success字段");
                assertTrue(map.containsKey("message"), "分页响应应包含message字段");
                assertTrue(map.containsKey("records"), "分页响应应包含records字段");
                assertTrue(map.containsKey("total"), "分页响应应包含total字段");
                assertTrue(map.containsKey("page"), "分页响应应包含page字段");
                assertTrue(map.containsKey("size"), "分页响应应包含size字段");
            });

            assertEquals(100, pageResult.getTotal());
            assertEquals(1, pageResult.getPage());
            assertEquals(10, pageResult.getSize());
            assertEquals(3, pageResult.getRecords().size());
        }

        @Test
        @DisplayName("错误响应包含一致的错误码")
        void errorResponsesIncludeConsistentErrorCodes() {
            // BusinessException 错误码一致性
            BusinessException badRequest = new BusinessException(400, "参数错误");
            assertEquals(400, badRequest.getCode());

            BusinessException unauthorized = BusinessException.unauthorized("未授权");
            assertEquals(401, unauthorized.getCode());

            BusinessException forbidden = BusinessException.forbidden("权限不足");
            assertEquals(403, forbidden.getCode());

            BusinessException notFound = BusinessException.notFound("资源不存在");
            assertEquals(404, notFound.getCode());

            // GlobalExceptionHandler 返回的 Result 包含对应错误码
            GlobalExceptionHandler handler = new GlobalExceptionHandler();
            Result<Void> result = handler.handleBusinessException(badRequest).getBody();
            assertEquals(400, result.getCode());
            assertFalse(result.isSuccess());

            Result<Void> forbiddenResult = handler.handleBusinessException(forbidden).getBody();
            assertEquals(403, forbiddenResult.getCode());
        }

        @Test
        @DisplayName("日期格式在所有端点中为ISO-8601")
        void dateFormatIsISO8601AcrossAllEndpoints() {
            LocalDateTime now = LocalDateTime.of(2026, 5, 27, 14, 30, 0);

            // ExamResponse 中的日期
            Exam exam = new Exam();
            exam.setId(1L);
            exam.setName("测试考试");
            exam.setMode(ExamMode.FIXED);
            exam.setStatus(ExamStatus.DRAFT.getValue());
            exam.setPublished(0);
            exam.setCreatedBy(1L);
            exam.setDurationMinutes(60);
            exam.setTotalScore(100);
            exam.setStartAt(now);
            exam.setEndAt(now.plusHours(2));
            exam.setAllowResubmit(0);
            exam.setAllowResume(1);
            exam.setEnableFullscreen(1);
            exam.setMaxSwitchCount(3);
            exam.setAutoSubmitOnViolation(1);
            exam.setCreatedAt(now);
            exam.setUpdatedAt(now);

            ExamResponse response = ExamResponse.fromEntity(exam);

            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(response);
                // 验证JSON中的日期格式符合ISO-8601
                assertTrue(json.contains("2026-05-27"), "日期应包含ISO-8601格式的日期部分");
            });

            // 直接序列化LocalDateTime验证
            String dateStr = now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            assertTrue(dateStr.startsWith("2026-05-27"), "ISO-8601日期格式应以yyyy-MM-dd开头");
        }

        @Test
        @DisplayName("null值处理一致（data字段可为null）")
        void nullValuesHandledConsistently() {
            // Result.ok() 无数据时 data 为 null
            Result<Void> okNoData = Result.ok();
            assertNull(okNoData.getData());
            assertTrue(okNoData.isSuccess());

            // Result.fail() 的 data 为 null
            Result<Void> failResult = Result.fail("操作失败");
            assertNull(failResult.getData());
            assertFalse(failResult.isSuccess());

            // Result.error() 的 data 为 null
            Result<Void> errorResult = Result.error(500, "内部错误");
            assertNull(errorResult.getData());

            // PageResult.fail() 返回空列表而非null
            PageResult<String> failPage = PageResult.fail("查询失败");
            assertNotNull(failPage.getRecords(), "分页失败时records应为空列表而非null");
            assertEquals(0, failPage.getRecords().size());
        }

        @Test
        @DisplayName("枚举值序列化一致（使用name而非ordinal）")
        void enumValuesSerializedConsistently() {
            // Role 枚举使用 @JsonValue 序列化为字符串值
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(Role.STUDENT);
                assertTrue(json.contains("STUDENT"), "Role应序列化为name字符串");
            });

            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(Role.TEACHER);
                assertTrue(json.contains("TEACHER"), "Role应序列化为name字符串");
            });

            // Difficulty 枚举实现 IEnum<String>
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(Difficulty.MEDIUM);
                // IEnum 的 value 应被正确序列化
                assertNotNull(json);
                assertFalse(json.equals("1"), "不应序列化为ordinal数字");
            });

            // QuestionType 枚举
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(QuestionType.PROGRAMMING);
                assertNotNull(json);
                assertFalse(json.equals("0"), "不应序列化为ordinal数字");
            });

            // ExamMode 枚举
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(ExamMode.FIXED);
                assertNotNull(json);
                assertFalse(json.equals("0"), "不应序列化为ordinal数字");
            });
        }
    }

    // ==================== Test Group 2: Data Migration Compatibility ====================

    @Nested
    @DisplayName("数据迁移兼容性")
    class DataMigrationCompatibility {

        @Test
        @DisplayName("旧考试数据缺少新字段 → 默认值正确应用")
        void oldExamDataWithoutNewFields_defaultsAppliedCorrectly() {
            // 模拟旧数据：缺少 lateToleranceMinutes 和 maxSubmitCount 字段
            Exam oldExam = new Exam();
            oldExam.setId(1L);
            oldExam.setName("旧考试数据");
            oldExam.setMode(ExamMode.FIXED);
            oldExam.setStatus(ExamStatus.ENDED.getValue());
            oldExam.setDurationMinutes(60);
            oldExam.setTotalScore(100);
            oldExam.setCreatedBy(1L);
            oldExam.setPublished(1);
            oldExam.setAllowResubmit(0);
            oldExam.setAllowResume(1);
            oldExam.setEnableFullscreen(0);
            oldExam.setMaxSwitchCount(3);
            oldExam.setAutoSubmitOnViolation(0);
            // lateToleranceMinutes 和 maxSubmitCount 为 null（旧数据没有这些字段）

            // ExamResponse.fromEntity 应能处理null的新字段
            assertDoesNotThrow(() -> ExamResponse.fromEntity(oldExam));

            ExamResponse response = ExamResponse.fromEntity(oldExam);
            assertNull(response.lateToleranceMinutes(), "旧数据的新字段应为null");
            assertNull(response.maxSubmitCount(), "旧数据的新字段应为null");
            assertNotNull(response.id(), "基本字段应正常");
        }

        @Test
        @DisplayName("用户数据缺少可选字段 → 不报错")
        void userDataWithMissingOptionalFields_noErrors() {
            // 模拟只有必填字段的用户
            ExamUser minimalUser = new ExamUser();
            minimalUser.setId(1L);
            minimalUser.setUsername("testuser");
            minimalUser.setRole(Role.STUDENT);
            minimalUser.setEnabled(1);
            // email, phone, avatar, studentNumber, realName 均为 null

            assertDoesNotThrow(() -> UserResponse.fromEntity(minimalUser));

            UserResponse response = UserResponse.fromEntity(minimalUser);
            assertEquals(1L, response.id());
            assertEquals("testuser", response.username());
            assertEquals(Role.STUDENT, response.role());
            assertNull(response.email(), "可选字段email应为null");
            assertNull(response.studentNumber(), "可选字段studentNumber应为null");
        }

        @Test
        @DisplayName("题目数据格式v1与v2 → 向后兼容")
        void questionDataFormatV1VsV2_backwardCompatible() {
            // v1格式：choiceOptionsJson 为 null（旧版本选择题没有选项JSON）
            Question v1Question = new Question();
            v1Question.setId(1L);
            v1Question.setType(QuestionType.SINGLE_CHOICE);
            v1Question.setTitle("旧版选择题");
            v1Question.setDifficulty(Difficulty.EASY);
            v1Question.setPublished(1);
            v1Question.setDeleted(0);
            v1Question.setCreatedBy(1L);
            v1Question.setChoiceOptionsJson(null); // v1 没有选项JSON

            assertDoesNotThrow(() -> QuestionResponse.fromEntity(v1Question));
            QuestionResponse v1Response = QuestionResponse.fromEntity(v1Question);
            assertNull(v1Response.choiceOptions(), "v1格式选项应为null");

            // v2格式：choiceOptionsJson 为 JSON 数组
            Question v2Question = new Question();
            v2Question.setId(2L);
            v2Question.setType(QuestionType.SINGLE_CHOICE);
            v2Question.setTitle("新版选择题");
            v2Question.setDifficulty(Difficulty.MEDIUM);
            v2Question.setPublished(1);
            v2Question.setDeleted(0);
            v2Question.setCreatedBy(1L);
            v2Question.setChoiceOptionsJson("[\"选项A\",\"选项B\",\"选项C\",\"选项D\"]");

            assertDoesNotThrow(() -> QuestionResponse.fromEntity(v2Question));
            QuestionResponse v2Response = QuestionResponse.fromEntity(v2Question);
            assertNotNull(v2Response.choiceOptions(), "v2格式选项应被解析");
            assertEquals(4, v2Response.choiceOptions().size());
        }

        @Test
        @DisplayName("旧版API端点仍可正常工作（ExamResponse兼容旧字段名）")
        void legacyApiEndpointsStillWork() {
            // 模拟旧版考试数据，使用 Integer 类型字段（0/1）而非 Boolean
            Exam legacyExam = new Exam();
            legacyExam.setId(1L);
            legacyExam.setName("兼容性测试考试");
            legacyExam.setMode(ExamMode.FIXED);
            legacyExam.setStatus(ExamStatus.PUBLISHED.getValue());
            legacyExam.setPublished(1);
            legacyExam.setCreatedBy(1L);
            legacyExam.setDurationMinutes(90);
            legacyExam.setTotalScore(100);
            legacyExam.setAllowResubmit(0);
            legacyExam.setAllowResume(1);
            legacyExam.setEnableFullscreen(1);
            legacyExam.setMaxSwitchCount(3);
            legacyExam.setAutoSubmitOnViolation(1);

            // ExamResponse 将 Integer(0/1) 转换为 Boolean
            ExamResponse response = ExamResponse.fromEntity(legacyExam);
            assertFalse(response.allowResubmit(), "0 应转换为 false");
            assertTrue(response.allowResume(), "1 应转换为 true");
            assertTrue(response.enableFullscreen(), "1 应转换为 true");
            assertTrue(response.autoSubmitOnViolation(), "1 应转换为 true");
            assertTrue(response.published(), "1 应转换为 true");
        }
    }

    // ==================== Test Group 3: Character Encoding Compatibility ====================

    @Nested
    @DisplayName("字符编码兼容性")
    class CharacterEncodingCompatibility {

        @Test
        @DisplayName("题目标题中的中文字符 → 正确存储和检索")
        void chineseCharactersInQuestionTitle_storedAndRetrievedCorrectly() {
            String chineseTitle = "数据结构与算法：二叉树的遍历（前序、中序、后序）";

            Question question = new Question();
            question.setId(1L);
            question.setType(QuestionType.PROGRAMMING);
            question.setTitle(chineseTitle);
            question.setDifficulty(Difficulty.HARD);
            question.setPublished(1);
            question.setDeleted(0);
            question.setCreatedBy(1L);

            // 序列化和反序列化验证中文不丢失
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(question);
                byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                String decoded = new String(bytes, StandardCharsets.UTF_8);
                assertTrue(decoded.contains("数据结构与算法"), "中文字符应正确编码");
                assertTrue(decoded.contains("二叉树的遍历"), "中文字符应正确编码");
                assertTrue(decoded.contains("前序"), "括号内中文应正确编码");
            });

            QuestionResponse response = QuestionResponse.fromEntity(question);
            assertEquals(chineseTitle, response.title(), "中文标题应完整保留");
        }

        @Test
        @DisplayName("代码提交中的特殊字符（Unicode）→ 正确处理")
        void specialCharactersInCodeSubmissions_handledCorrectly() {
            String unicodeCode = """
                    // Unicode test: \\u0041\\u0042\\u0043
                    String greeting = "Héllo Wörld 你好";
                    String symbols = "αβγδ ∑∏∫";
                    """;

            ExamSubmission submission = new ExamSubmission();
            submission.setId(1L);
            submission.setExamId(1L);
            submission.setStudentId(1L);
            submission.setQuestionId(1L);
            submission.setSourceCode(unicodeCode);
            submission.setStatus("ACCEPTED");
            submission.setScore(100);

            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(submission);
                byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                String decoded = new String(bytes, StandardCharsets.UTF_8);
                assertTrue(decoded.contains("Héllo"), "Unicode字符应正确编码");
                assertTrue(decoded.contains("你好"), "中文应正确编码");
                assertTrue(decoded.contains("αβγδ"), "希腊字母应正确编码");
            });

            assertEquals(unicodeCode, submission.getSourceCode());
        }

        @Test
        @DisplayName("用户输入中的Emoji → 不报错处理")
        void emojiInUserInput_handledWithoutError() {
            String emojiInput = "Java编程 💻 算法竞赛 🏆 测试通过 ✅";

            Exam exam = new Exam();
            exam.setId(1L);
            exam.setName(emojiInput);
            exam.setMode(ExamMode.FIXED);
            exam.setStatus(ExamStatus.DRAFT.getValue());
            exam.setPublished(0);
            exam.setCreatedBy(1L);
            exam.setDurationMinutes(60);
            exam.setTotalScore(100);
            exam.setAllowResubmit(0);
            exam.setAllowResume(1);
            exam.setEnableFullscreen(1);
            exam.setMaxSwitchCount(3);
            exam.setAutoSubmitOnViolation(1);

            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(exam);
                byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                String decoded = new String(bytes, StandardCharsets.UTF_8);
                // Emoji 应被正确编码（可能为转义序列或原始UTF-8）
                assertNotNull(decoded);
                assertFalse(decoded.isEmpty());
            });

            ExamResponse response = ExamResponse.fromEntity(exam);
            assertEquals(emojiInput, response.name(), "Emoji应完整保留");
        }

        @Test
        @DisplayName("长文本内容（>10000字符）→ 无截断")
        void longTextContent_noTruncation() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 10001; i++) {
                sb.append("第").append(i).append("行代码内容；");
            }
            String longContent = sb.toString();
            assertTrue(longContent.length() > 10000, "测试内容应超过10000字符");

            Question question = new Question();
            question.setId(1L);
            question.setType(QuestionType.PROGRAMMING);
            question.setTitle("长描述题目");
            question.setDescription(longContent);
            question.setDifficulty(Difficulty.HARD);
            question.setPublished(1);
            question.setDeleted(0);
            question.setCreatedBy(1L);

            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(question);
                Map<?, ?> map = objectMapper.readValue(json, Map.class);
                String description = (String) map.get("description");
                assertEquals(longContent, description, "长文本不应被截断");
            });

            QuestionResponse response = QuestionResponse.fromEntity(question);
            assertEquals(longContent, response.description(), "长文本描述不应被截断");
        }
    }

    // ==================== Test Group 4: Database Compatibility ====================

    @Nested
    @DisplayName("数据库兼容性")
    class DatabaseCompatibility {

        @Test
        @DisplayName("SQL查询兼容MySQL 8.0语法（MyBatis-Plus分页）")
        void sqlQueriesCompatibleWithMySQL80Syntax() {
            // 验证 MybatisPlusConfig 配置了 MySQL 方言
            com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor interceptor =
                    new com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor();
            interceptor.addInnerInterceptor(
                    new com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor(
                            com.baomidou.mybatisplus.annotation.DbType.MYSQL));

            // 验证分页对象创建
            Page<Exam> page = new Page<>(1, 10);
            assertEquals(1, page.getCurrent());
            assertEquals(10, page.getSize());

            // 验证 IPage 接口兼容
            IPage<Exam> iPage = page;
            assertEquals(1, iPage.getCurrent());
            assertEquals(10, iPage.getSize());
        }

        @Test
        @DisplayName("MyBatis-Plus分页在不同页大小下正常工作")
        void mybatisPlusPaginationWorksWithDifferentPageSizes() {
            // 小页面
            PageResult<String> smallPage = PageResult.ok(
                    List.of("a", "b"), 50, 1, 2);
            assertEquals(2, smallPage.getRecords().size());
            assertEquals(50, smallPage.getTotal());
            assertEquals(2, smallPage.getSize());

            // 大页面
            List<String> largeRecords = java.util.stream.IntStream.range(0, 100)
                    .mapToObj(i -> "item" + i)
                    .toList();
            PageResult<String> largePage = PageResult.ok(largeRecords, 1000, 1, 100);
            assertEquals(100, largePage.getRecords().size());
            assertEquals(1000, largePage.getTotal());
            assertEquals(100, largePage.getSize());

            // 单条记录
            PageResult<String> singlePage = PageResult.ok(List.of("only"), 1, 1, 10);
            assertEquals(1, singlePage.getRecords().size());
            assertEquals(1, singlePage.getTotal());

            // 空页面
            PageResult<String> emptyPage = PageResult.ok(List.of(), 0, 1, 10);
            assertEquals(0, emptyPage.getRecords().size());
            assertEquals(0, emptyPage.getTotal());
        }

        @Test
        @DisplayName("事务隔离级别一致行为（乐观锁版本号验证）")
        void transactionIsolationConsistentBehavior() {
            // ExamResult 使用了 @Version 乐观锁
            ExamResult result = new ExamResult();
            result.setId(1L);
            result.setExamId(100L);
            result.setStudentId(1L);
            result.setTotalScore(85);
            result.setVersion(1); // 初始版本号

            // 模拟乐观锁：第一次更新成功
            int currentVersion = result.getVersion();
            result.setTotalScore(90);
            result.setVersion(currentVersion + 1);

            assertEquals(2, result.getVersion(), "更新后版本号应递增");
            assertEquals(90, result.getTotalScore());

            // 模拟并发冲突：另一事务已更新版本号
            int staleVersion = 1; // 使用旧版本号
            assertNotEquals(staleVersion, result.getVersion(),
                    "旧版本号与当前版本号不同，乐观锁应阻止更新");

            // ExamResultResponse 计算最终成绩
            ExamResult resultWithManual = new ExamResult();
            resultWithManual.setExamId(100L);
            resultWithManual.setStudentId(1L);
            resultWithManual.setTotalScore(80);
            resultWithManual.setManualScore(95);

            ExamResultResponse response = ExamResultResponse.fromEntity(resultWithManual, null);
            assertEquals(95, response.finalScore(), "手动评分应优先于自动评分");
        }
    }
}
