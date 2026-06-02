package com.example.backend.common;

import java.util.List;

public class PracticeResult {
    private boolean success;
    private String status;
    private Integer score;
    private String message;
    private Object result;
    private Boolean correct;
    private String stdout;
    private String stderr;
    private String compileOutput;
    private String time;
    private String memory;
    private Integer passedCount;
    private Integer totalCount;
    private List<CaseDetail> cases;

    public PracticeResult() {
    }

    public static PracticeResult runOk(String status, String stdout, String stderr, String compileOutput, String time, String memory) {
        PracticeResult r = new PracticeResult();
        r.success = true;
        r.status = status;
        r.message = status;
        r.stdout = stdout;
        r.stderr = stderr;
        r.compileOutput = compileOutput;
        r.time = time;
        r.memory = memory;
        return r;
    }

    public static PracticeResult submitOk(String status, Integer score, Integer passedCount, Integer totalCount, List<CaseDetail> cases) {
        PracticeResult r = new PracticeResult();
        r.success = true;
        r.status = status;
        r.score = score;
        r.passedCount = passedCount;
        r.totalCount = totalCount;
        r.cases = cases;
        r.message = status + " (" + passedCount + "/" + totalCount + ")";
        return r;
    }

    public static PracticeResult choiceOk(boolean correct, int score) {
        PracticeResult r = new PracticeResult();
        r.success = true;
        r.correct = correct;
        r.score = score;
        return r;
    }

    public static class CaseDetail {
        private Integer index;
        private Boolean passed;
        private String input;
        private String expectedOutput;
        private String actualOutput;
        private String status;
        private String time;
        private String memory;

        public Integer getIndex() { return index; }
        public void setIndex(Integer index) { this.index = index; }
        public Boolean getPassed() { return passed; }
        public void setPassed(Boolean passed) { this.passed = passed; }
        public String getInput() { return input; }
        public void setInput(String input) { this.input = input; }
        public String getExpectedOutput() { return expectedOutput; }
        public void setExpectedOutput(String expectedOutput) { this.expectedOutput = expectedOutput; }
        public String getActualOutput() { return actualOutput; }
        public void setActualOutput(String actualOutput) { this.actualOutput = actualOutput; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getTime() { return time; }
        public void setTime(String time) { this.time = time; }
        public String getMemory() { return memory; }
        public void setMemory(String memory) { this.memory = memory; }
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Object getResult() {
        return result;
    }

    public void setResult(Object result) {
        this.result = result;
    }

    public Boolean getCorrect() {
        return correct;
    }

    public void setCorrect(Boolean correct) {
        this.correct = correct;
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

    public String getCompileOutput() {
        return compileOutput;
    }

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

    public Integer getPassedCount() {
        return passedCount;
    }

    public void setPassedCount(Integer passedCount) {
        this.passedCount = passedCount;
    }

    public Integer getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(Integer totalCount) {
        this.totalCount = totalCount;
    }

    public List<CaseDetail> getCases() {
        return cases;
    }

    public void setCases(List<CaseDetail> cases) {
        this.cases = cases;
    }
}