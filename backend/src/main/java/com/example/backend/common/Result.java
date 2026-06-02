package com.example.backend.common;

public class Result<T> {
    private boolean success;
    private int code;
    private String message;
    private T data;

    public Result() {
    }

    public Result(boolean success, int code, String message, T data) {
        this.success = success;
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> ok() {
        return new Result<>(true, 200, "操作成功", null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(true, 200, "操作成功", data);
    }

    public static <T> Result<T> ok(String message, T data) {
        return new Result<>(true, 200, message, data);
    }

    public static <T> Result<T> fail() {
        return new Result<>(false, 400, "操作失败", null);
    }

    public static <T> Result<T> fail(String message) {
        return new Result<>(false, 400, message, null);
    }

    public static <T> Result<T> fail(String message, T data) {
        return new Result<>(false, 400, message, data);
    }

    public static <T> Result<T> error(int code, String message) {
        return new Result<>(false, code, message, null);
    }

    public static <T> Result<T> of(boolean success, String message, T data) {
        return new Result<>(success, success ? 200 : 400, message, data);
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}