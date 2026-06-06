package com.example.backend.util;

import com.example.backend.config.Judge0Config;
import com.example.backend.pojo.JudgeResult;
import org.apache.tomcat.util.codec.binary.Base64;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.Resource;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class Judge0Util {
    @Resource
    private RestTemplate restTemplate;
    @Resource
    private Judge0Config judge0Config;

    private final AtomicInteger roundRobinIndex = new AtomicInteger(0);

    // Map submission token -> the base URL that accepted it, so polling uses the same instance
    private final java.util.Map<String, String> tokenToBaseUrlMap = new java.util.concurrent.ConcurrentHashMap<>();

    private static final int MAX_POLL_ATTEMPTS = 30;
    private static final long INITIAL_POLL_INTERVAL_MS = 300;
    private static final long MAX_POLL_INTERVAL_MS = 3000;
    private static final long MAX_TOTAL_POLL_MS = 30000;

    private String getNextBaseUrl() {
        List<String> urls = judge0Config.getBaseUrls();
        if (urls == null || urls.isEmpty()) {
            return "http://localhost:2358";
        }
        if (urls.size() == 1) {
            return urls.get(0);
        }
        int index = Math.abs(roundRobinIndex.getAndIncrement() % urls.size());
        return urls.get(index);
    }

    private HttpHeaders createHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String token = judge0Config.getApiToken();
        if (token != null && !token.isBlank()) {
            headers.set("X-Auth-Token", token);
        }
        return headers;
    }

    public String submitCode(String code, String stdin, int languageId, int timeLimit, int memoryLimit) {
        List<String> urls = judge0Config.getBaseUrls();
        if (urls == null || urls.isEmpty()) {
            throw new RuntimeException("代码提交失败: 无可用的Judge0实例");
        }
        Exception lastException = null;
        for (int attempt = 0; attempt < urls.size(); attempt++) {
            String baseUrl = getNextBaseUrl();
            try {
                String encodedCode = Base64.encodeBase64String(code.getBytes(StandardCharsets.UTF_8));
                String encodedStdin = Base64.encodeBase64String(stdin.getBytes(StandardCharsets.UTF_8));

                Map<String, Object> requestBody = new HashMap<>();
                requestBody.put("source_code", encodedCode);
                requestBody.put("language_id", languageId);
                requestBody.put("stdin", encodedStdin);
                requestBody.put("cpu_time_limit", timeLimit / 1000.0);
                requestBody.put("memory_limit", memoryLimit * 1024);

                // Serialize manually so the JSON body is guaranteed correct
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                String jsonBody = mapper.writeValueAsString(requestBody);
                org.springframework.http.HttpHeaders jsonHeaders = new org.springframework.http.HttpHeaders();
                jsonHeaders.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                String authTok = judge0Config.getApiToken();
                if (authTok != null && !authTok.isBlank()) jsonHeaders.set("X-Auth-Token", authTok);
                HttpEntity<String> entity = new HttpEntity<>(jsonBody, jsonHeaders);
                ResponseEntity<Map> response = restTemplate.exchange(
                    baseUrl + judge0Config.getSubmitPath(),
                    HttpMethod.POST,
                    entity,
                    Map.class
                );
                // Store the base URL alongside the token so the same instance is used for polling
                String tokenValue = (String) response.getBody().get("token");
                tokenToBaseUrlMap.put(tokenValue, baseUrl);
                return tokenValue;
            } catch (Exception e) {
                lastException = e;
                System.err.println("Judge0实例提交失败(" + baseUrl + "): " + e.getMessage() + "，尝试下一个实例");
            }
        }
        throw new RuntimeException("代码提交失败: 所有Judge0实例均不可用 - " + lastException.getMessage(), lastException);
    }

    public JudgeResult getJudgeResult(String token) {
        // Use the same base URL the submission was sent to (each Judge0 instance has its own DB)
        String baseUrl = tokenToBaseUrlMap.getOrDefault(token, getNextBaseUrl());
        String url = baseUrl + judge0Config.getResultPath().replace("{token}", token);
        long startTime = System.currentTimeMillis();
        long interval = INITIAL_POLL_INTERVAL_MS;

        for (int i = 0; i < MAX_POLL_ATTEMPTS; i++) {
            long elapsed = System.currentTimeMillis() - startTime;
            if (elapsed > MAX_TOTAL_POLL_MS) {
                break;
            }
            HttpEntity<String> entity = new HttpEntity<>(createHeaders());
            ResponseEntity<JudgeResult> response = restTemplate.exchange(url, HttpMethod.GET, entity, JudgeResult.class);
            JudgeResult result = response.getBody();
            if (result.getStatusId() != 1 && result.getStatusId() != 2) {
                try {
                    if (result.getStdout() != null && !result.getStdout().isBlank()) {
                        result.setStdout(safeBase64Decode(result.getStdout()));
                    }
                    if (result.getStderr() != null && !result.getStderr().isBlank()) {
                        result.setStderr(safeBase64Decode(result.getStderr()));
                    }
                    if (result.getCompileOutput() != null && !result.getCompileOutput().isBlank()) {
                        result.setCompileOutput(safeBase64Decode(result.getCompileOutput()));
                    }
                } catch (Exception decodeError) {
                    System.err.println("Base64解码警告: " + decodeError.getMessage());
                    decodeError.printStackTrace();
                }
                return result;
            }
            try {
                Thread.sleep(interval);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            interval = Math.min(interval * 2, MAX_POLL_INTERVAL_MS);
        }
        JudgeResult timeoutResult = new JudgeResult();
        timeoutResult.setStatusId(5);
        timeoutResult.setStdout("");
        timeoutResult.setStderr("判题超时: 等待结果超过" + (MAX_TOTAL_POLL_MS / 1000) + "秒");
        timeoutResult.setCompileOutput("");
        timeoutResult.setTime("");
        timeoutResult.setMemory("");
        return timeoutResult;
    }

    private String safeBase64Decode(String base64String) {
        if (base64String == null || base64String.isBlank()) {
            return "";
        }

        try {
            byte[] decodedBytes = Base64.decodeBase64(base64String);

            String utf8Result = new String(decodedBytes, StandardCharsets.UTF_8);
            if (isValidUtf8(decodedBytes)) {
                return cleanOutput(utf8Result);
            }

            String latin1Result = new String(decodedBytes, Charset.forName("ISO-8859-1"));
            return cleanOutput(new String(latin1Result.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8));

        } catch (Exception e) {
            System.err.println("Base64解码失败，原始数据前50字符: " +
                (base64String.length() > 50 ? base64String.substring(0, 50) : base64String));

            try {
                return cleanOutput(base64String);
            } catch (Exception ex) {
                return "[解码失败]";
            }
        }
    }

    private boolean isValidUtf8(byte[] bytes) {
        try {
            String test = new String(bytes, StandardCharsets.UTF_8);
            byte[] reencoded = test.getBytes(StandardCharsets.UTF_8);
            return java.util.Arrays.equals(bytes, reencoded);
        } catch (Exception e) {
            return false;
        }
    }

    private String cleanOutput(String output) {
        if (output == null) {
            return "";
        }

        StringBuilder cleaned = new StringBuilder();
        for (int i = 0; i < output.length(); i++) {
            char c = output.charAt(i);
            if (c >= 32 || c == '\t' || c == '\n' || c == '\r') {
                cleaned.append(c);
            } else if (c == 0) {
            }
        }

        return cleaned.toString().trim();
    }

    public String getStatusText(int statusId) {
        switch (statusId) {
            case 0: return "提交失败(ERR)";
            case 3: return "答案正确(AC)";
            case 4: return "答案错误(WA)";
            case 5: return "时间超限(TLE)";
            case 6: return "内存超限(MLE)";
            case 7: return "编译错误(CE)";
            case 8: return "运行错误(RE)";
            default: return "判题异常";
        }
    }
}
