package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.config.RateLimit;
import com.example.backend.debug.DebugCodeSave;
import com.example.backend.debug.DebugCodeSaveService;
import com.example.backend.judge.JudgingService;
import com.example.backend.judge.JudgingService.SingleRunResult;
import com.example.backend.security.ExamUserDetails;
import com.example.backend.security.SecurityUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/debug")
@PreAuthorize("hasAnyRole('TEACHER', 'SUPER_ADMIN')")
@RateLimit(permits = 15, seconds = 60)
public class DebugController {

    private final JudgingService judgingService;
    private final DebugCodeSaveService debugCodeSaveService;

    public DebugController(JudgingService judgingService, DebugCodeSaveService debugCodeSaveService) {
        this.judgingService = judgingService;
        this.debugCodeSaveService = debugCodeSaveService;
    }

    @PostMapping("/run")
    public Result<Map<String, Object>> debugRun(@RequestBody DebugRunRequest request) {
        if (request.getSourceCode() == null || request.getSourceCode().isBlank()) {
            return Result.fail("源代码不能为空");
        }
        if (request.getLanguageId() == null) {
            return Result.fail("编程语言不能为空");
        }

        int timeLimit = Math.min(
                request.getTimeLimitMs() != null ? request.getTimeLimitMs() : 5000,
                30000
        );
        int memoryLimit = Math.min(
                request.getMemoryLimitMb() != null ? request.getMemoryLimitMb() : 256,
                1024
        );

        SingleRunResult result = judgingService.runSingle(
                request.getSourceCode(),
                request.getStdin() != null ? request.getStdin() : "",
                request.getLanguageId(),
                timeLimit,
                memoryLimit
        );

        Map<String, Object> response = new HashMap<>();
        response.put("status", result.status());
        response.put("statusId", result.statusId());
        response.put("stdout", result.stdout());
        response.put("stderr", result.stderr());
        response.put("compileOutput", result.compileOutput());
        response.put("time", result.time());
        response.put("memory", result.memory());

        if (request.getExpectedOutput() != null && result.stdout() != null) {
            boolean match = result.stdout().trim().equals(request.getExpectedOutput().trim());
            response.put("matchExpected", match);
        }

        return Result.ok(response);
    }

    @PostMapping("/save")
    public Result<DebugCodeSave> saveCode(@RequestBody DebugSaveRequest request) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        if (request.getSourceCode() == null || request.getSourceCode().isBlank()) {
            return Result.fail("源代码不能为空");
        }
        DebugCodeSave save = debugCodeSaveService.save(
                user.getUserId(),
                request.getLanguageId(),
                request.getSourceCode(),
                request.getStdin(),
                request.getName()
        );
        return Result.ok(save);
    }

    @PutMapping("/save/{saveId}")
    public Result<DebugCodeSave> updateCode(@PathVariable Long saveId, @RequestBody DebugSaveRequest request) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        DebugCodeSave save = debugCodeSaveService.update(
                user.getUserId(), saveId,
                request.getLanguageId(),
                request.getSourceCode(),
                request.getStdin(),
                request.getName()
        );
        return Result.ok(save);
    }

    @GetMapping("/saves")
    public Result<List<DebugCodeSave>> listSaves() {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        List<DebugCodeSave> saves = debugCodeSaveService.listByUser(user.getUserId());
        return Result.ok(saves);
    }

    @GetMapping("/save/{saveId}")
    public Result<DebugCodeSave> getSave(@PathVariable Long saveId) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        DebugCodeSave save = debugCodeSaveService.getById(user.getUserId(), saveId);
        return Result.ok(save);
    }

    @DeleteMapping("/save/{saveId}")
    public Result<Void> deleteSave(@PathVariable Long saveId) {
        ExamUserDetails user = SecurityUtil.currentUserOrThrow();
        debugCodeSaveService.delete(user.getUserId(), saveId);
        return Result.ok(null);
    }

    public static class DebugRunRequest {
        private Integer languageId;
        private String sourceCode;
        private String stdin;
        private String expectedOutput;
        private Integer timeLimitMs;
        private Integer memoryLimitMb;

        public Integer getLanguageId() { return languageId; }
        public void setLanguageId(Integer languageId) { this.languageId = languageId; }
        public String getSourceCode() { return sourceCode; }
        public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
        public String getStdin() { return stdin; }
        public void setStdin(String stdin) { this.stdin = stdin; }
        public String getExpectedOutput() { return expectedOutput; }
        public void setExpectedOutput(String expectedOutput) { this.expectedOutput = expectedOutput; }
        public Integer getTimeLimitMs() { return timeLimitMs; }
        public void setTimeLimitMs(Integer timeLimitMs) { this.timeLimitMs = timeLimitMs; }
        public Integer getMemoryLimitMb() { return memoryLimitMb; }
        public void setMemoryLimitMb(Integer memoryLimitMb) { this.memoryLimitMb = memoryLimitMb; }
    }

    public static class DebugSaveRequest {
        private Integer languageId;
        private String sourceCode;
        private String stdin;
        private String name;

        public Integer getLanguageId() { return languageId; }
        public void setLanguageId(Integer languageId) { this.languageId = languageId; }
        public String getSourceCode() { return sourceCode; }
        public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
        public String getStdin() { return stdin; }
        public void setStdin(String stdin) { this.stdin = stdin; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
}
