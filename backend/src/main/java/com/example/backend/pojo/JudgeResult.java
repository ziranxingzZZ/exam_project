package com.example.backend.pojo;

import com.fasterxml.jackson.annotation.JsonProperty;

// 对应Judge0返回的判题结果
public class JudgeResult {
    // 判题状态ID（3=AC，4=WA，5=TLE等）
    @JsonProperty("status_id")
    private Integer statusId;
    // 程序标准输出
    private String stdout;
    // 程序标准错误输出
    private String stderr;
    // 编译错误信息
    @JsonProperty("compile_output")
    private String compileOutput;
    // 运行时间（字符串格式，比如"0.01"）
    private String time;
    // 运行内存（字符串格式，比如"2048"）
    private String memory;

    // ------------- 所有字段的getter/setter -------------
    @JsonProperty("status_id")
    public Integer getStatusId() {
        return statusId;
    }

    @JsonProperty("status_id")
    public void setStatusId(Integer statusId) {
        this.statusId = statusId;
    }

    public String getStdout() {
        return stdout;
    }

    public void setStdout(String stdout) {
        this.stdout = stdout;
    }

    public String getStderr() {
        return stderr;
    }

    public void setStderr(String stderr) {
        this.stderr = stderr;
    }

    @JsonProperty("compile_output")
    public String getCompileOutput() {
        return compileOutput;
    }

    @JsonProperty("compile_output")
    public void setCompileOutput(String compileOutput) {
        this.compileOutput = compileOutput;
    }

    public String getTime() {
        return time;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public String getMemory() {
        return memory;
    }

    public void setMemory(String memory) {
        this.memory = memory;
    }
}