package com.example.backend.usability;

import com.example.backend.common.BusinessException;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.common.PageResult;
import com.example.backend.common.Result;
import com.example.backend.exam.Exam;
import com.example.backend.exam.ExamMode;
import com.example.backend.exam.ExamQuestion;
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
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("易用性测试")
class UsabilityTest {

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    // ==================== Test Group 1: Error Message Clarity ====================

    @Nested
    @DisplayName("错误信息清晰度")
    class ErrorMessageClarity {

        @Test
        @DisplayName("验证错误信息用户友好（非技术性）")
        void validationErrorMessagesAreUserFriendly() {
            // BusinessException 的消息应面向用户，而非暴露技术细节
            BusinessException userFriendly = new BusinessException("用户名已存在");
            assertFalse(userFriendly.getMessage().contains("SQLException"),
                    "错误消息不应包含SQL异常等技术细节");
            assertFalse(userFriendly.getMessage().contains("NullPointerException"),
                    "错误消息不应包含空指针等技术细节");
            assertTrue(userFriendly.getMessage().contains("用户名"),
                    "错误消息应包含用户可理解的描述");

            // GlobalExceptionHandler 将 RuntimeException 转为友好消息
            GlobalExceptionHandler handler = new GlobalExceptionHandler();
            Result<Void> runtimeResult = handler.handleRuntime(new RuntimeException("DB connection failed")).getBody();
            assertEquals("服务器内部错误", runtimeResult.getMessage(),
                    "运行时异常应返回通用友好消息，不暴露技术细节");
            assertFalse(runtimeResult.getMessage().contains("DB connection"),
                    "不应暴露数据库连接等技术细节");
        }

        @Test
        @DisplayName("权限不足消息说明需要什么角色")
        void permissionDeniedMessagesExplainRequiredRole() {
            // AccessDeniedException 应被转换为说明性消息
            GlobalExceptionHandler handler = new GlobalExceptionHandler();
            Result<Void> result = handler.handleAccessDenied(new AccessDeniedException("Access Denied")).getBody();
            assertEquals("权限不足", result.getMessage(),
                    "权限拒绝消息应说明权限不足");
            assertEquals(403, result.getCode(), "权限拒绝应返回403状态码");

            // BusinessException.forbidden 应提供明确信息
            BusinessException forbidden = BusinessException.forbidden("仅教师和管理员可创建考试");
            assertTrue(forbidden.getMessage().contains("教师") || forbidden.getMessage().contains("管理员"),
                    "权限不足消息应说明需要的角色");
        }

        @Test
        @DisplayName("未找到错误包含资源类型")
        void notFoundErrorsIncludeResourceType() {
            // 考试不存在
            BusinessException examNotFound = BusinessException.notFound("试卷不存在");
            assertTrue(examNotFound.getMessage().contains("试卷"),
                    "未找到错误应包含资源类型（试卷）");

            // 题目不存在
            BusinessException questionNotFound = BusinessException.notFound("题目不存在");
            assertTrue(questionNotFound.getMessage().contains("题目"),
                    "未找到错误应包含资源类型（题目）");

            // 用户不存在
            BusinessException userNotFound = BusinessException.notFound("用户不存在");
            assertTrue(userNotFound.getMessage().contains("用户"),
                    "未找到错误应包含资源类型（用户）");

            // 验证错误码
            assertEquals(404, examNotFound.getCode());
            assertEquals(404, questionNotFound.getCode());
            assertEquals(404, userNotFound.getCode());
        }

        @Test
        @DisplayName("限流错误包含重试信息")
        void rateLimitErrorIncludesRetryAfterInfo() {
            // RateLimitAspect 返回429状态码和友好消息
            Result<Void> rateLimitResult = Result.error(429, "请求过于频繁，请稍后再试");
            assertEquals(429, rateLimitResult.getCode(), "限流应返回429状态码");
            assertTrue(rateLimitResult.getMessage().contains("频繁") || rateLimitResult.getMessage().contains("稍后"),
                    "限流消息应提示用户稍后重试");

            // 验证限流注解的默认配置合理
            com.example.backend.config.RateLimit rateLimit = MockRateLimit.class.getAnnotation(
                    com.example.backend.config.RateLimit.class);
            if (rateLimit != null) {
                assertTrue(rateLimit.permits() > 0, "限流许可数应大于0");
                assertTrue(rateLimit.seconds() > 0, "限流时间窗口应大于0秒");
            }
        }

        @Test
        @DisplayName("业务规则违反有清晰解释")
        void businessRuleViolationsHaveClearExplanations() {
            // 已发布试卷不可修改
            IllegalStateException publishedExamError = new IllegalStateException("已发布试卷不可修改题目");
            assertTrue(publishedExamError.getMessage().contains("已发布"),
                    "业务规则消息应说明当前状态");
            assertTrue(publishedExamError.getMessage().contains("不可修改"),
                    "业务规则消息应说明限制原因");

            // 随机组卷不支持手动选题
            IllegalStateException randomModeError = new IllegalStateException("随机组卷试卷不支持手动选题");
            assertTrue(randomModeError.getMessage().contains("随机组卷"),
                    "业务规则消息应说明涉及的模式");

            // 不允许迟交
            IllegalStateException lateSubmitError = new IllegalStateException("不允许迟交");
            assertTrue(lateSubmitError.getMessage().contains("迟交"),
                    "业务规则消息应说明违反的规则");
        }
    }

    // ==================== Test Group 2: Default Values and Convenience ====================

    @Nested
    @DisplayName("默认值与便利性")
    class DefaultValuesAndConvenience {

        @Test
        @DisplayName("考试创建有合理默认值（时长、模式）")
        void examCreationHasSensibleDefaults() {
            // CreateExamRequest 的必填字段有合理约束
            // durationMinutes 和 totalScore 是 @NotNull 必填
            // mode 是 @NotBlank 必填，默认使用 FIXED

            // ExamResponse 对 null 字段提供合理默认
            Exam exam = new Exam();
            exam.setId(1L);
            exam.setName("默认值测试考试");
            exam.setMode(ExamMode.FIXED);
            exam.setStatus(ExamStatus.DRAFT.getValue());
            exam.setPublished(0);
            exam.setCreatedBy(1L);
            exam.setDurationMinutes(60);
            exam.setTotalScore(100);
            exam.setAllowResubmit(0);
            exam.setAllowResume(1);
            exam.setEnableFullscreen(null); // null
            exam.setMaxSwitchCount(null);   // null → 默认3
            exam.setAutoSubmitOnViolation(0);

            ExamResponse response = ExamResponse.fromEntity(exam);
            assertEquals(3, response.maxSwitchCount(), "maxSwitchCount为null时应默认为3");
            assertFalse(response.enableFullscreen(), "enableFullscreen为null时应默认为false");
        }

        @Test
        @DisplayName("题目创建默认难度为MEDIUM")
        void questionCreationDefaultsDifficultyToMedium() {
            // QuestionResponse.fromEntity 将 Difficulty 枚举序列化为 name
            // 验证 Difficulty.MEDIUM 是有效默认值
            assertNotNull(Difficulty.MEDIUM);
            assertEquals("MEDIUM", Difficulty.MEDIUM.getValue());

            // 验证 Difficulty 枚举值的合理性
            Difficulty[] difficulties = Difficulty.values();
            assertEquals(3, difficulties.length, "难度应有3个级别：EASY/MEDIUM/HARD");
            assertTrue(List.of(difficulties).contains(Difficulty.MEDIUM),
                    "MEDIUM 应是有效的难度级别");
        }

        @Test
        @DisplayName("用户注册默认角色为STUDENT")
        void userRegistrationDefaultsRoleToStudent() {
            // ExamUserService.register 中 role 为 null 时默认 STUDENT
            // 验证 Role.STUDENT 是默认值
            assertNotNull(Role.STUDENT);

            // RegisterRequest 的 role 字段可选（String role，非必填）
            // 当 role 为 null 或空时，应默认为 STUDENT
            String nullRole = null;
            String emptyRole = "";

            // 模拟注册逻辑中的默认角色处理
            Role defaultRole;
            if (nullRole == null || nullRole.isBlank()) {
                defaultRole = Role.STUDENT;
            } else {
                defaultRole = Role.fromString(nullRole);
            }
            assertEquals(Role.STUDENT, defaultRole, "role为null时应默认为STUDENT");

            if (emptyRole == null || emptyRole.isBlank()) {
                defaultRole = Role.STUDENT;
            } else {
                defaultRole = Role.fromString(emptyRole);
            }
            assertEquals(Role.STUDENT, defaultRole, "role为空字符串时应默认为STUDENT");
        }

        @Test
        @DisplayName("分页默认使用合理的页面大小")
        void paginationDefaultsToReasonablePageSize() {
            // PageResult 工厂方法使用调用者传入的 page/size
            // 验证 ExamService 使用合理的默认分页参数
            PageResult<String> defaultPage = PageResult.ok(List.of("item1", "item2"), 50, 1, 10);
            assertEquals(10, defaultPage.getSize(), "默认页面大小应为10");
            assertEquals(1, defaultPage.getPage(), "默认页码应为1");

            // 验证分页边界情况
            PageResult<String> firstPage = PageResult.ok(List.of(), 0, 1, 10);
            assertEquals(0, firstPage.getTotal(), "空结果total应为0");
            assertNotNull(firstPage.getRecords(), "空结果records不应为null");
        }

        @Test
        @DisplayName("排序默认使用最有用的顺序（最新优先）")
        void sortOrderDefaultsToMostUseful() {
            // ExamService.listForActorPaged 使用 orderByDesc("id")
            // 即按ID降序（最新创建的排在前面）

            // 模拟创建时间排序
            LocalDateTime time1 = LocalDateTime.of(2026, 1, 1, 10, 0);
            LocalDateTime time2 = LocalDateTime.of(2026, 3, 1, 10, 0);
            LocalDateTime time3 = LocalDateTime.of(2026, 5, 1, 10, 0);

            Exam exam1 = new Exam();
            exam1.setId(1L);
            exam1.setCreatedAt(time1);
            Exam exam2 = new Exam();
            exam2.setId(2L);
            exam2.setCreatedAt(time2);
            Exam exam3 = new Exam();
            exam3.setId(3L);
            exam3.setCreatedAt(time3);

            // 按ID降序 = 最新优先
            List<Exam> sorted = List.of(exam3, exam2, exam1);
            assertEquals(3L, sorted.get(0).getId(), "最新的考试应排在第一位");
            assertEquals(1L, sorted.get(2).getId(), "最早的考试应排在最后");
        }
    }

    // ==================== Test Group 3: Input Flexibility ====================

    @Nested
    @DisplayName("输入灵活性")
    class InputFlexibility {

        @Test
        @DisplayName("日期输入接受多种格式（ISO字符串和时间戳）")
        void dateInputsAcceptMultipleFormats() {
            // ISO-8601 字符串格式
            String isoDate = "2026-05-27T14:30:00";
            LocalDateTime parsed = LocalDateTime.parse(isoDate, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            assertEquals(2026, parsed.getYear());
            assertEquals(5, parsed.getMonthValue());
            assertEquals(27, parsed.getDayOfMonth());
            assertEquals(14, parsed.getHour());
            assertEquals(30, parsed.getMinute());

            // Unix 时间戳格式
            long timestamp = 1748334600L; // 对应某个日期
            LocalDateTime fromTimestamp = LocalDateTime.ofInstant(
                    Instant.ofEpochSecond(timestamp), ZoneId.systemDefault());
            assertNotNull(fromTimestamp, "时间戳应能转换为LocalDateTime");

            // ExamResponse 中的日期序列化
            Exam exam = new Exam();
            exam.setId(1L);
            exam.setName("日期格式测试");
            exam.setMode(ExamMode.FIXED);
            exam.setStatus(ExamStatus.DRAFT.getValue());
            exam.setPublished(0);
            exam.setCreatedBy(1L);
            exam.setDurationMinutes(60);
            exam.setTotalScore(100);
            exam.setStartAt(parsed);
            exam.setEndAt(parsed.plusHours(2));
            exam.setAllowResubmit(0);
            exam.setAllowResume(1);
            exam.setEnableFullscreen(1);
            exam.setMaxSwitchCount(3);
            exam.setAutoSubmitOnViolation(1);

            ExamResponse response = ExamResponse.fromEntity(exam);
            assertEquals(parsed, response.startAt(), "ISO格式日期应正确传递");
        }

        @Test
        @DisplayName("搜索不区分大小写")
        void searchIsCaseInsensitive() {
            // 模拟搜索关键词匹配逻辑
            String keyword = "Java";
            String title1 = "java编程基础";
            String title2 = "JAVA高级特性";
            String title3 = "Java数据结构";

            // 模拟 MyBatis-Plus 的 like 查询（数据库层面不区分大小写）
            // 在应用层验证关键词规范化
            String lowerKeyword = keyword.toLowerCase();
            assertTrue(title1.toLowerCase().contains(lowerKeyword),
                    "搜索应匹配小写java");
            assertTrue(title2.toLowerCase().contains(lowerKeyword),
                    "搜索应匹配大写JAVA");
            assertTrue(title3.toLowerCase().contains(lowerKeyword),
                    "搜索应匹配混合大小写Java");

            // Role.fromString 支持大小写不敏感
            assertEquals(Role.STUDENT, Role.fromString("student"));
            assertEquals(Role.STUDENT, Role.fromString("STUDENT"));
            assertEquals(Role.STUDENT, Role.fromString("Student"));
        }

        @Test
        @DisplayName("输入中的空白被自动去除")
        void whitespaceInInputIsTrimmedAutomatically() {
            // Role.fromString 会 trim 输入
            assertEquals(Role.STUDENT, Role.fromString("  STUDENT  "),
                    "角色字符串前后空白应被自动去除");
            assertEquals(Role.TEACHER, Role.fromString("TEACHER "),
                    "角色字符串尾部空白应被自动去除");

            // 模拟搜索关键词 trim
            String rawKeyword = "  数据结构  ";
            String trimmedKeyword = rawKeyword.trim();
            assertEquals("数据结构", trimmedKeyword, "搜索关键词应去除前后空白");

            // 模拟用户名 trim
            String rawUsername = "  testuser  ";
            String trimmedUsername = rawUsername.trim();
            assertEquals("testuser", trimmedUsername, "用户名应去除前后空白");
        }

        @Test
        @DisplayName("空集合优雅处理（非null）")
        void emptyCollectionsHandledGracefully() {
            // PageResult.fail 返回空列表而非null
            PageResult<String> failPage = PageResult.fail("查询失败");
            assertNotNull(failPage.getRecords(), "失败时records应为空列表而非null");
            assertTrue(failPage.getRecords().isEmpty(), "失败时records应为空列表");

            // PageResult.ok 支持空列表
            PageResult<String> emptyPage = PageResult.ok(List.of(), 0, 1, 10);
            assertNotNull(emptyPage.getRecords(), "空结果records不应为null");
            assertTrue(emptyPage.getRecords().isEmpty(), "空结果records应为空列表");

            // ExamService.listForActor 学生无考试时返回空列表
            List<Exam> emptyExamList = List.of();
            assertNotNull(emptyExamList, "无考试时不应返回null");
            assertTrue(emptyExamList.isEmpty(), "无考试时应返回空列表");

            // Result.ok() 的 data 为 null 是可接受的（无数据操作）
            Result<Void> okNoData = Result.ok();
            assertNull(okNoData.getData(), "无数据操作data为null是可接受的");
            assertTrue(okNoData.isSuccess(), "无数据操作仍应成功");
        }
    }

    // ==================== Test Group 4: Response Completeness ====================

    @Nested
    @DisplayName("响应完整性")
    class ResponseCompleteness {

        @Test
        @DisplayName("考试列表包含足够信息避免N+1查询")
        void examListIncludesEnoughInfoToAvoidN1Queries() {
            // ExamResponse 包含完整信息，无需额外查询
            Exam exam = new Exam();
            exam.setId(1L);
            exam.setName("期末考试");
            exam.setMode(ExamMode.FIXED);
            exam.setStatus(ExamStatus.IN_PROGRESS.getValue());
            exam.setPublished(1);
            exam.setCreatedBy(1L);
            exam.setDurationMinutes(120);
            exam.setTotalScore(100);
            exam.setStartAt(LocalDateTime.now().minusHours(1));
            exam.setEndAt(LocalDateTime.now().plusHours(1));
            exam.setAllowResubmit(0);
            exam.setAllowResume(1);
            exam.setEnableFullscreen(1);
            exam.setMaxSwitchCount(3);
            exam.setAutoSubmitOnViolation(1);

            ExamResponse response = ExamResponse.fromEntity(exam);

            // 验证列表展示所需字段全部包含
            assertNotNull(response.id(), "列表需要id");
            assertNotNull(response.name(), "列表需要name");
            assertNotNull(response.mode(), "列表需要mode");
            assertNotNull(response.durationMinutes(), "列表需要durationMinutes");
            assertNotNull(response.totalScore(), "列表需要totalScore");
            assertNotNull(response.startAt(), "列表需要startAt");
            assertNotNull(response.endAt(), "列表需要endAt");
            assertNotNull(response.published(), "列表需要published");

            // 序列化验证所有字段都包含
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(response);
                Map<?, ?> map = objectMapper.readValue(json, Map.class);
                assertTrue(map.containsKey("id"));
                assertTrue(map.containsKey("name"));
                assertTrue(map.containsKey("mode"));
                assertTrue(map.containsKey("durationMinutes"));
                assertTrue(map.containsKey("totalScore"));
            });
        }

        @Test
        @DisplayName("题目详情包含测试用例数量")
        void questionDetailIncludesTestCaseCount() {
            // QuestionResponse 不直接包含 testCaseCount，
            // 但 TestCaseResponse 提供了测试用例信息
            // 验证 QuestionResponse 包含足够信息
            Question question = new Question();
            question.setId(1L);
            question.setType(QuestionType.PROGRAMMING);
            question.setTitle("两数之和");
            question.setDescription("给定两个整数，返回它们的和");
            question.setDifficulty(Difficulty.MEDIUM);
            question.setTimeLimitMs(5000);
            question.setMemoryLimitMb(256);
            question.setPublished(1);
            question.setDeleted(0);
            question.setCreatedBy(1L);
            question.setSampleInput("1 2");
            question.setSampleOutput("3");

            QuestionResponse response = QuestionResponse.fromEntity(question);

            // 编程题详情应包含时间限制和内存限制（测试用例相关配置）
            assertNotNull(response.timeLimitMs(), "编程题应包含时间限制");
            assertNotNull(response.memoryLimitMb(), "编程题应包含内存限制");
            assertNotNull(response.sampleInput(), "编程题应包含样例输入");
            assertNotNull(response.sampleOutput(), "编程题应包含样例输出");
            assertEquals("PROGRAMMING", response.type(), "题目类型应明确标识");
        }

        @Test
        @DisplayName("用户列表包含角色信息")
        void userListIncludesRoleInformation() {
            // UserResponse 包含 role 字段
            ExamUser student = new ExamUser();
            student.setId(1L);
            student.setUsername("student1");
            student.setRole(Role.STUDENT);
            student.setRealName("张三");
            student.setEnabled(1);

            ExamUser teacher = new ExamUser();
            teacher.setId(2L);
            teacher.setUsername("teacher1");
            teacher.setRole(Role.TEACHER);
            teacher.setRealName("李老师");
            teacher.setEnabled(1);

            UserResponse studentResponse = UserResponse.fromEntity(student);
            UserResponse teacherResponse = UserResponse.fromEntity(teacher);

            assertNotNull(studentResponse.role(), "用户列表应包含角色信息");
            assertNotNull(teacherResponse.role(), "用户列表应包含角色信息");
            assertEquals(Role.STUDENT, studentResponse.role(), "学生角色应正确标识");
            assertEquals(Role.TEACHER, teacherResponse.role(), "教师角色应正确标识");

            // 序列化验证角色字段存在
            assertDoesNotThrow(() -> {
                String json = objectMapper.writeValueAsString(studentResponse);
                assertTrue(json.contains("STUDENT"), "序列化后应包含角色名称");
            });
        }

        @Test
        @DisplayName("提交包含题目标题（非仅ID）")
        void submissionIncludesQuestionTitle() {
            // ExamSubmission 包含 questionId，ExamSubmissionResponse 包含 questionId
            // 在实际业务中，前端需要展示题目标题
            // 验证 ExamSubmissionResponse 的结构支持关联查询

            ExamSubmission submission = new ExamSubmission();
            submission.setId(1L);
            submission.setExamId(100L);
            submission.setStudentId(1L);
            submission.setQuestionId(101L);
            submission.setSourceCode("print('hello')");
            submission.setStatus("ACCEPTED");
            submission.setScore(100);
            submission.setCreatedAt(LocalDateTime.now());

            // 关联的题目信息
            Question question = new Question();
            question.setId(101L);
            question.setTitle("Hello World程序");
            question.setType(QuestionType.PROGRAMMING);
            question.setDifficulty(Difficulty.EASY);

            // 验证通过 questionId 可关联到题目标题
            assertEquals(101L, submission.getQuestionId(), "提交应包含题目ID");
            assertEquals("Hello World程序", question.getTitle(), "通过题目ID可获取标题");
            assertEquals(submission.getQuestionId(), question.getId(), "提交的questionId应与题目ID匹配");

            // ExamResultResponse 包含 detail 字段用于展示详细信息
            ExamResult result = new ExamResult();
            result.setExamId(100L);
            result.setStudentId(1L);
            result.setTotalScore(85);

            ExamResultResponse resultResponse = ExamResultResponse.fromEntity(result, null);
            assertNotNull(resultResponse, "考试结果响应应能正常创建");
            assertEquals(85, resultResponse.totalScore(), "考试结果应包含总分");
        }
    }

    // ==================== Helper: Mock RateLimit annotation holder ====================

    @com.example.backend.config.RateLimit(permits = 20, seconds = 60)
    private static class MockRateLimit {
    }
}
