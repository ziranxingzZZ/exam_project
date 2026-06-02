package com.example.backend.controller;

import com.example.backend.common.Result;
import com.example.backend.config.RateLimit;
import com.example.backend.pojo.JudgeResult;
import com.example.backend.util.Judge0Util;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/judge")
public class JudgeController {

    @Resource
    private Judge0Util judge0Util;

    // 判题接口
    @PostMapping("/submit")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','SUPER_ADMIN')")
    @RateLimit(permits = 10, seconds = 60)
    public Result<Map<String, Object>> submitCode(@RequestBody Map<String, Object> request) {
        try {
            // 从前端请求里获取参数
            String code = (String) request.get("code");
            String stdin = (String) request.get("stdin");
            int languageId = (int) request.get("languageId");
            int timeLimit = request.get("timeLimit") == null ? 1000 : (int) request.get("timeLimit");
            int memoryLimit = request.get("memoryLimit") == null ? 64 : (int) request.get("memoryLimit");

            // 提交代码，获取结果
            String token = judge0Util.submitCode(code, stdin, languageId, timeLimit, memoryLimit);
            JudgeResult judgeResult = judge0Util.getJudgeResult(token);

            // 封装返回给前端的结果
            Map<String, Object> data = new HashMap<>();
            data.put("status", judge0Util.getStatusText(judgeResult.getStatusId()));
            data.put("statusId", judgeResult.getStatusId());
            data.put("stdout", judgeResult.getStdout());
            data.put("stderr", judgeResult.getStderr());
            data.put("compileOutput", judgeResult.getCompileOutput());
            data.put("runTime", judgeResult.getTime());
            data.put("runMemory", judgeResult.getMemory());
            return Result.ok(data);
        } catch (Exception e) {
            return Result.fail("判题失败：" + e.getMessage());
        }
    }
}
