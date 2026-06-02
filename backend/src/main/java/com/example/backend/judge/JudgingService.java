package com.example.backend.judge;

import com.example.backend.pojo.JudgeResult;
import com.example.backend.question.Question;
import com.example.backend.question.QuestionTestCase;
import com.example.backend.util.Judge0Util;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

@Service
public class JudgingService {
    public record CaseDetail(
            Integer index,
            Boolean hidden,
            Integer statusId,
            String status,
            Boolean passed,
            String input,
            String expectedOutput,
            String stdout,
            String stderr,
            String compileOutput,
            String time,
            String memory
    ) {
    }

    public record JudgeOutcome(
            String status,
            Integer statusId,
            Integer passedCount,
            Integer totalCount,
            Integer earnedScore,
            List<CaseDetail> cases
    ) {
    }

    public record SingleRunResult(
            String status,
            Integer statusId,
            String stdout,
            String stderr,
            String compileOutput,
            String time,
            String memory
    ) {
    }

    private static final int DEFAULT_POOL_SIZE = Math.max(4, Runtime.getRuntime().availableProcessors() * 2);
    private static final int DEFAULT_QUEUE_CAPACITY = 500;
    private static final long JUDGE_TIMEOUT_SECONDS = 60;

    private final Judge0Util judge0Util;
    private final ObjectMapper objectMapper;
    private final ExecutorService executor;

    public JudgingService(Judge0Util judge0Util, ObjectMapper objectMapper) {
        this.judge0Util = judge0Util;
        this.objectMapper = objectMapper;
        String poolSizeStr = System.getProperty("judge.pool.size");
        int poolSize = DEFAULT_POOL_SIZE;
        if (poolSizeStr != null) {
            try {
                poolSize = Integer.parseInt(poolSizeStr);
                if (poolSize <= 0) poolSize = DEFAULT_POOL_SIZE;
            } catch (NumberFormatException ignored) {
            }
        }
        this.executor = new java.util.concurrent.ThreadPoolExecutor(
            poolSize, poolSize, 60L, java.util.concurrent.TimeUnit.SECONDS,
            new java.util.concurrent.LinkedBlockingQueue<>(DEFAULT_QUEUE_CAPACITY),
            new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public SingleRunResult runSingle(String sourceCode, String stdin, int languageId, int timeLimitMs, int memoryLimitMb) {
        JudgeResult jr = submitAndGet(sourceCode, stdin, languageId, timeLimitMs, memoryLimitMb);
        int statusId = jr.getStatusId();
        String status = judge0Util.getStatusText(statusId);
        return new SingleRunResult(
                status,
                statusId,
                jr.getStdout(),
                jr.getStderr(),
                jr.getCompileOutput(),
                jr.getTime(),
                jr.getMemory()
        );
    }

    public JudgeOutcome runOnlyPublic(Question question, List<QuestionTestCase> publicCases, String sourceCode, int languageId) {
        return judgeAgainstCases(question, publicCases, sourceCode, languageId, 0);
    }

    public JudgeOutcome judgeForScore(Question question, List<QuestionTestCase> allCases, String sourceCode, int languageId, int fullScore) {
        return judgeAgainstCases(question, allCases, sourceCode, languageId, fullScore);
    }

    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("序列化失败", e);
        }
    }

    public Object fromJson(String json, Class<?> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            return null;
        }
    }

    private JudgeOutcome judgeAgainstCases(Question question, List<QuestionTestCase> cases, String sourceCode, int languageId, int fullScore) {
        int total = cases.size();
        if (total == 0) {
            return new JudgeOutcome(judge0Util.getStatusText(4), 4, 0, 0, 0, List.of());
        }

        // 阶段1：并发提交所有测试用例，获取token
        List<CompletableFuture<String>> submitFutures = new ArrayList<>(total);
        for (QuestionTestCase tc : cases) {
            CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
                try {
                    return judge0Util.submitCode(sourceCode, tc.getInputData() == null ? "" : tc.getInputData(),
                            languageId, question.getTimeLimitMs(), question.getMemoryLimitMb());
                } catch (Exception e) {
                    return null; // 提交失败，标记为null
                }
            }, executor);
            submitFutures.add(future);
        }

        // 等待所有提交完成，收集token（保持顺序）
        List<String> tokens = new ArrayList<>(total);
        try {
            CompletableFuture.allOf(submitFutures.toArray(new CompletableFuture[0]))
                    .get(JUDGE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            // 超时，已提交的继续处理，未完成的记为异常
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            // 忽略，下面逐个检查
        }

        for (CompletableFuture<String> f : submitFutures) {
            try {
                tokens.add(f.isDone() ? f.get() : null);
            } catch (Exception e) {
                tokens.add(null);
            }
        }

        // 阶段2：并发获取所有判题结果
        List<CompletableFuture<JudgeResult>> resultFutures = new ArrayList<>(total);
        for (int i = 0; i < total; i++) {
            final String token = tokens.get(i);
            if (token == null) {
                // 提交失败的用例，直接返回异常结果
                resultFutures.add(CompletableFuture.completedFuture(errorResult()));
            } else {
                resultFutures.add(CompletableFuture.supplyAsync(() -> {
                    try {
                        return judge0Util.getJudgeResult(token);
                    } catch (Exception e) {
                        return errorResult();
                    }
                }, executor));
            }
        }

        // 等待所有结果，保持顺序
        List<JudgeResult> results = new ArrayList<>(total);
        try {
            CompletableFuture.allOf(resultFutures.toArray(new CompletableFuture[0]))
                    .get(JUDGE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            // 超时，已完成的继续处理
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            // 忽略，下面逐个检查
        }

        for (CompletableFuture<JudgeResult> f : resultFutures) {
            try {
                results.add(f.isDone() ? f.get() : errorResult());
            } catch (Exception e) {
                results.add(errorResult());
            }
        }

        // 阶段3：构建CaseDetail列表，保持原始顺序
        List<CaseDetail> details = new ArrayList<>(total);
        int passed = 0;
        int worstStatusId = 3;

        for (int i = 0; i < total; i++) {
            QuestionTestCase tc = cases.get(i);
            JudgeResult jr = results.get(i);
            int statusId = jr.getStatusId();
            String status = judge0Util.getStatusText(statusId);

            String stdout = safeString(jr.getStdout());
            String stderr = safeString(jr.getStderr());
            String compileOutput = safeString(jr.getCompileOutput());

            boolean isPassed = statusId == 3 && normalize(stdout).equals(normalize(tc.getExpectedOutput()));
            if (isPassed) {
                passed++;
            }
            worstStatusId = mergeWorstStatus(worstStatusId, statusId, isPassed);
            details.add(new CaseDetail(
                    i,
                    tc.getHidden() != null && tc.getHidden() == 1,
                    statusId,
                    status,
                    isPassed,
                    tc.getInputData(),
                    tc.getExpectedOutput(),
                    stdout,
                    stderr,
                    compileOutput,
                    jr.getTime(),
                    jr.getMemory()
            ));
        }

        int earnedScore = 0;
        if (fullScore > 0 && total > 0) {
            earnedScore = (int) Math.round(fullScore * (passed * 1.0 / total));
        }

        int finalStatusId = total == 0 ? 4 : (passed == total ? 3 : worstStatusId);
        String finalStatus = judge0Util.getStatusText(finalStatusId);

        return new JudgeOutcome(finalStatus, finalStatusId, passed, total, earnedScore, details);
    }

    private JudgeResult submitAndGet(String sourceCode, String stdin, int languageId, int timeLimitMs, int memoryLimitMb) {
        String token = judge0Util.submitCode(sourceCode, stdin == null ? "" : stdin, languageId, timeLimitMs, memoryLimitMb);
        return judge0Util.getJudgeResult(token);
    }

    private static JudgeResult errorResult() {
        JudgeResult jr = new JudgeResult();
        jr.setStatusId(0);
        jr.setStdout("");
        jr.setStderr("");
        jr.setCompileOutput("");
        jr.setTime("");
        jr.setMemory("");
        return jr;
    }

    private static String normalize(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("\r\n", "\n").trim();
    }

    /**
     * Safe string getter: prevent null and garbage characters
     */
    private static String safeString(String input) {
        if (input == null) {
            return "";
        }

        // Check for non-printable characters (possible garbage)
        StringBuilder cleaned = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            // Only keep printable chars and common control chars
            if (Character.isISOControl(c)) {
                // Keep newline, tab, carriage return
                if (c == '\n' || c == '\r' || c == '\t') {
                    cleaned.append(c);
                }
                // Ignore other control characters (including null)
            } else if (c >= 32 && c <= 126 || c >= 161) {
                // ASCII printable or extended ASCII
                cleaned.append(c);
            } else if (Character.isUnicodeIdentifierPart(c) ||
                       Character.isUnicodeIdentifierStart(c) ||
                       c > 127) {
                // Valid Unicode characters (Chinese etc.)
                cleaned.append(c);
            }
            // Other suspicious characters ignored
        }

        return cleaned.toString();
    }

    private static int mergeWorstStatus(int currentWorst, int newStatusId, boolean passed) {
        if (passed) {
            return currentWorst;
        }
        if (newStatusId == 7) {
            return 7;
        }
        if (currentWorst == 7) {
            return currentWorst;
        }
        if (newStatusId == 8) {
            return currentWorst == 7 ? 7 : 8;
        }
        if (currentWorst == 8) {
            return currentWorst;
        }
        if (newStatusId == 5) {
            return currentWorst == 7 || currentWorst == 8 ? currentWorst : 5;
        }
        if (currentWorst == 5) {
            return currentWorst;
        }
        if (newStatusId == 6) {
            return currentWorst == 7 || currentWorst == 8 || currentWorst == 5 ? currentWorst : 6;
        }
        if (currentWorst == 6) {
            return currentWorst;
        }
        return 4;
    }
}
